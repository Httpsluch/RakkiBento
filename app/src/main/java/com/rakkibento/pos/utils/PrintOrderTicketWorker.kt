package com.rakkibento.pos.utils

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.dantsu.escposprinter.EscPosPrinter
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.ui.add_order.RiceOption
import com.rakkibento.pos.utils.FirebaseUUIDGenerator.generateFirestoreId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PrintOrderTicketWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    companion object {
        const val KEY_SALE_ID = "sale_id"
        const val KEY_ERROR = "error"

        fun buildRequest(saleId: String): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<PrintOrderTicketWorker>()
                .setInputData(workDataOf(KEY_SALE_ID to saleId))
                .build()
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val sharedPrefs = applicationContext.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val printerAddress = sharedPrefs.getString("printer_address", null)
        val db = AppDatabase.getDatabase(applicationContext)
        val saleId = inputData.getString(KEY_SALE_ID) ?: ""
        val userId = db.userSessionDao().getActiveSessions().firstOrNull()?.firebaseUid ?: ""

        if (printerAddress == null) {
            val error = "No printer configured."
            Log.e("PrintWorker", "Failure: $error")
            
            db.auditLogDao().insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "PRINT_ORDER_FAILED",
                description = "Failed to print Order Ticket: $error",
                relatedTable = "sales",
                relatedId = saleId,
                lastUpdated = System.currentTimeMillis()
            ))
            
            return@withContext Result.failure(workDataOf(PrintSalesWorker.Companion.KEY_ERROR to error))
        }

        try {
            if (saleId.isBlank()) return@withContext Result.failure()

            val bluetoothManager = applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val device = bluetoothManager.adapter.getRemoteDevice(printerAddress)

            // Mandatory bond check to prevent "silent drops" by the OS
            if (device.bondState != BluetoothDevice.BOND_BONDED) {
                val error = "Printer not paired in System Settings."
                Log.e("PrintWorker", "Failure: Device $printerAddress is NOT PAIRED")
                
                db.auditLogDao().insertOrUpdate(AuditLogEntity(
                    logId = generateFirestoreId(),
                    userId = userId,
                    action = "PRINT_ORDER_FAILED",
                    description = "Failed to print Order Ticket: $error",
                    relatedTable = "sales",
                    relatedId = saleId,
                    lastUpdated = System.currentTimeMillis()
                ))
                
                return@withContext Result.failure(workDataOf(KEY_ERROR to error))
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
                val error = "Missing Bluetooth Permissions."
                
                db.auditLogDao().insertOrUpdate(AuditLogEntity(
                    logId = generateFirestoreId(),
                    userId = userId,
                    action = "PRINT_ORDER_FAILED",
                    description = "Failed to print Order Ticket: $error",
                    relatedTable = "sales",
                    relatedId = saleId,
                    lastUpdated = System.currentTimeMillis()
                ))
                
                return@withContext Result.failure(workDataOf(KEY_ERROR to error))
            }

            val saleDao = db.saleDao()
            val menuItemDao = db.menuItemDao()

            val sale = saleDao.getSaleById(saleId) ?: return@withContext Result.failure()
            val printerType = sharedPrefs.getString("printer_type", "58mm") ?: "58mm"

            val saleItems = saleDao.getSaleItemsForSale(saleId)
            val allMenuItems = menuItemDao.getAllMenuItems().first().associateBy { it.firebaseId }

            val connection = BluetoothConnection(device)

            // ── Print Formatting ─────────────────────────────────────────────
            val printer = EscPosPrinter(
                connection,
                203,
                if (printerType == "80mm") 72f else 48f,
                if (printerType == "80mm") 42 else 32
            )

            val dateFormat = SimpleDateFormat("MM/dd/yyyy hh:mm a", Locale.getDefault())

            val formattedText = buildString {
                append("[C]<b>RAKKI BENTO</b>\n")
                append("[C]Order Ticket\n")
                append("[L]\n")
                append("[L]Order #: ${sale.orderNumber}\n")
                append("[L]Date: ${dateFormat.format(Date(sale.createdAt))}\n")
                append("[L]Type: ${sale.serviceType.uppercase(Locale.getDefault())}\n")
                append("[L]Payment: ${sale.paymentMethod.uppercase(Locale.getDefault())}\n")
                append("[L]--------------------------------\n")

                saleItems.forEach { item ->
                    val menuItem = allMenuItems[item.itemId]
                    val itemName = menuItem?.name ?: "Unknown Item"
                    append("[L]<b>${item.quantity.toInt()} $itemName</b>[R]${String.format(Locale.getDefault(), "%.2f", item.unitPrice * item.quantity)}\n")

                    // Customizations
                    val customizations = saleDao.getCustomizationsForSaleItem(item.saleItemId)
                    customizations.forEach { cust ->
                        when (cust.action) {
                            "sauce" -> {
                                val sauceName = allMenuItems[cust.ingredientId]?.name ?: "Sauce"
                                append("[L]  - $sauceName\n")
                            }
                            "rice" -> {
                                if (cust.description != RiceOption.PLAIN_RICE.label) {
                                    append("[L]  - ${cust.description}")
                                    if (cust.priceChange != 0.0) {
                                        append("[R]${String.format(Locale.getDefault(), "%.2f", cust.priceChange * item.quantity)}\n")
                                    } else {
                                        append("\n")
                                    }
                                }
                            }
                            "extra" -> {
                                append("[L]  - ${cust.quantity.toInt()} ${cust.description}")
                                append("[R]${String.format(Locale.getDefault(), "%.2f", cust.priceChange * cust.quantity * item.quantity)}\n")
                            }
                        }
                    }
                    if (!item.notes.isNullOrBlank()) {
                        append("[L]  Note: ${item.notes}\n")
                    }
                }

                append("[L]--------------------------------\n")
                append("[L]<b>TOTAL:</b>[R]<b>₱${String.format(Locale.getDefault(), "%.2f", sale.totalAmount)}</b>\n")
                append("[L]\n")
                append("[C]Thank you for your order!\n")
                append("[L]\n")
                append("[L]\n")
                append("[L]\n")
            }

            // Using updated API: feedLines should be Int.
            printer.printFormattedTextAndCut(formattedText, 5)
            delay(1500) // Give some time for data transmission before disconnecting
            printer.disconnectPrinter()

            // Success Audit Log
            db.auditLogDao().insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "PRINT_ORDER",
                description = "Successfully printed Order Ticket for Order #${sale.orderNumber}",
                relatedTable = "sales",
                relatedId = saleId,
                lastUpdated = System.currentTimeMillis()
            ))

            Result.success()
        } catch (e: Exception) {
            val error = e.message ?: "Unknown error"
            Log.e("PrintWorker", "Hardware Error: $error", e)
            
            db.auditLogDao().insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "PRINT_ORDER_FAILED",
                description = "Failed to print Order Ticket: $error",
                relatedTable = "sales",
                relatedId = saleId,
                lastUpdated = System.currentTimeMillis()
            ))
            
            Result.failure(workDataOf(KEY_ERROR to error))
        }
    }
}
