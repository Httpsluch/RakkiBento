package com.rakkibento.pos.utils

import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.dantsu.escposprinter.EscPosPrinter
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.ui.add_order.RiceOption
import kotlinx.coroutines.Dispatchers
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
        try {
            val saleId = inputData.getString(KEY_SALE_ID) ?: return@withContext Result.failure()

            val db = AppDatabase.getDatabase(applicationContext)
            val saleDao = db.saleDao()
            val settingDao = db.settingDao()
            val menuItemDao = db.menuItemDao()

            val sale = saleDao.getSaleById(saleId) ?: return@withContext Result.failure()
            val printerAddress = settingDao.getSetting("printer_address")?.value
            val printerType = settingDao.getSetting("printer_type")?.value ?: "58mm"

            if (printerAddress == null) {
                return@withContext Result.failure(workDataOf(KEY_ERROR to "Printer not configured"))
            }

            val saleItems = saleDao.getSaleItemsForSale(saleId)
            val allMenuItems = menuItemDao.getAllMenuItems().first().associateBy { it.firebaseId }

            // ── Bluetooth Connection ─────────────────────────────────────────
            val bluetoothManager = applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val bluetoothAdapter = bluetoothManager.adapter
            val device = bluetoothAdapter?.getRemoteDevice(printerAddress)
                ?: return@withContext Result.failure(workDataOf(KEY_ERROR to "Bluetooth device not found"))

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

            printer.printFormattedTextAndCut(formattedText, 10f)
            printer.disconnectPrinter()

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Unknown error")))
        }
    }
}
