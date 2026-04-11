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
import com.rakkibento.pos.utils.FirebaseUUIDGenerator.generateFirestoreId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

class PrintSalesWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    companion object {
        const val KEY_DATE = "date"
        const val KEY_ERROR = "error"

        fun buildRequest(date: LocalDate): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<PrintSalesWorker>()
                .setInputData(workDataOf(KEY_DATE to date.toString()))
                .build()
    }

    private data class ItemRow(
        val name: String,
        val qtySold: Int,
        val total: Double
    )

    private data class CategoryGroup(
        val label: String,
        val items: List<ItemRow>
    )

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) @RequiresPermission(
        Manifest.permission.BLUETOOTH_CONNECT
    ) {
        val sharedPrefs = applicationContext.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val printerAddress = sharedPrefs.getString("printer_address", null)
        val db = AppDatabase.getDatabase(applicationContext)
        val dateString = inputData.getString(KEY_DATE) ?: ""
        val userId = db.userSessionDao().getActiveSessions().firstOrNull()?.firebaseUid ?: ""

        if (printerAddress == null) {
            val error = "No printer configured."
            Log.e("PrintWorker", "Failure: $error")
            
            db.auditLogDao().insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "PRINT_SALES_FAILED",
                description = "Failed to print Sales Report: $error",
                relatedTable = "sales",
                relatedId = dateString,
                lastUpdated = System.currentTimeMillis()
            ))
            
            return@withContext Result.failure(workDataOf(KEY_ERROR to error))
        }

        var connection: BluetoothConnection? = null
        try {
            if (dateString.isBlank()) return@withContext Result.failure()
            val date = LocalDate.parse(dateString)

            Log.d("PrintWorker", "Starting sales report print for date: $date")

            // ── Bluetooth Connection ─────────────────────────────────────────
            val bluetoothManager = applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val device = bluetoothManager.adapter.getRemoteDevice(printerAddress)

            if (device.bondState != BluetoothDevice.BOND_BONDED) {
                val error = "Printer not paired in System Settings."
                Log.e("PrintWorker", "Failure: Device $printerAddress is NOT PAIRED")
                
                db.auditLogDao().insertOrUpdate(AuditLogEntity(
                    logId = generateFirestoreId(),
                    userId = userId,
                    action = "PRINT_SALES_FAILED",
                    description = "Failed to print Sales Report: $error",
                    relatedTable = "sales",
                    relatedId = dateString,
                    lastUpdated = System.currentTimeMillis()
                ))
                
                return@withContext Result.failure(workDataOf(KEY_ERROR to error))
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
                val error = "Missing Bluetooth Permissions."
                Log.e("PrintWorker", "Failure: $error")
                
                db.auditLogDao().insertOrUpdate(AuditLogEntity(
                    logId = generateFirestoreId(),
                    userId = userId,
                    action = "PRINT_SALES_FAILED",
                    description = "Failed to print Sales Report: $error",
                    relatedTable = "sales",
                    relatedId = dateString,
                    lastUpdated = System.currentTimeMillis()
                ))
                
                return@withContext Result.failure(workDataOf(KEY_ERROR to error))
            }

            val printerType = sharedPrefs.getString("printer_type", "58mm") ?: "58mm"
            
            Log.d("PrintWorker", "Connecting to printer at $printerAddress...")
            connection = BluetoothConnection(device)
            connection.connect()
            delay(2000) // Added stabilization delay

            val zone = ZoneId.systemDefault()
            val startOfDay = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val endOfDay = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

            // ── Data Fetching ──────────────────────────────────────────────
            val sales = db.saleDao().getSalesForDay(startOfDay, endOfDay).first()
            val saleItems = db.saleItemDao().getCompletedSaleItemsForDay(startOfDay, endOfDay)
            val menuItems = db.menuItemDao().getAllMenuItems().first()
            val customizations = db.saleItemCustomizationDao().getCompletedCustomizationsForDay(startOfDay, endOfDay)
            val ingredients = db.ingredientDao().getAllIngredientsFlow().first()

            val completedSales = sales.filter { it.fulfillmentStatus.lowercase() == "completed" }
            val menuMap = menuItems.associateBy { it.firebaseId }
            val ingredientMap = ingredients.associateBy { it.firebaseId }

            // ── Items Sold Aggregation ───────────────────────────────────────
            val detailMap = mutableMapOf<Pair<String, String>, Pair<Int, Double>>()

            fun addToDetail(name: String, category: String, qty: Int, revenue: Double) {
                var displayName = name
                val unitPrice = if (qty > 0) revenue / qty else 0.0

                if (displayName.contains("chowfan", ignoreCase = true) && abs(unitPrice - 20.0) < 0.01) {
                    displayName = "Up $displayName"
                }

                val normalizedCategory = when (category.trim().lowercase()) {
                    "sauce", "sauces" -> "Sauce"
                    "extra", "extras" -> "Extra"
                    "drinks", "drink" -> "Drinks"
                    "bento bowls", "bento bowl" -> "Bento Bowls"
                    "donburi bowls", "donburi bowl" -> "Donburi Bowls"
                    "ala carte" -> "Ala Carte"
                    else -> category.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                }
                val key = Pair(displayName, normalizedCategory)
                val current = detailMap.getOrDefault(key, Pair(0, 0.0))
                detailMap[key] = Pair(current.first + qty, current.second + revenue)
            }

            saleItems.forEach { saleItem ->
                val menuItem = menuMap[saleItem.itemId] ?: return@forEach
                val itemCustomizations = customizations.filter { it.saleItemId == saleItem.saleItemId }

                val riceCust = itemCustomizations.find { it.action == "rice" }
                val isAlaCarte = riceCust?.description?.contains("Ala Carte", ignoreCase = true) == true

                val mainQty = saleItem.quantity.toInt()

                val finalCategory = if (isAlaCarte) "Ala Carte" else (menuItem.category ?: "Unknown")
                val mainRevenue = if (isAlaCarte) {
                    (menuItem.price + (riceCust?.priceChange ?: 0.0)) * mainQty
                } else {
                    menuItem.price * mainQty
                }

                addToDetail(menuItem.name, finalCategory, mainQty, mainRevenue)

                if (riceCust != null && !isAlaCarte && riceCust.priceChange != 0.0) {
                    addToDetail(riceCust.description ?: "Rice Adjustment", "Extra", mainQty, riceCust.priceChange * mainQty)
                }

                itemCustomizations.forEach { cust ->
                    when (cust.action.lowercase()) {
                        "extra" -> {
                            val extraName = cust.description ?: "Extra"
                            addToDetail(extraName, "Extra", cust.quantity.toInt() * mainQty, cust.priceChange * cust.quantity * mainQty)
                        }
                        "sauce" -> {
                            val sauceName = cust.description ?: menuMap[cust.ingredientId]?.name ?: ingredientMap[cust.ingredientId]?.name ?: "Sauce"
                            addToDetail(sauceName, "Sauce", mainQty, cust.priceChange * mainQty)
                        }
                    }
                }
            }

            // ── Building Groups ──────────────────────────────────────────────
            val allRowsRaw = detailMap.mapNotNull { (key, value) ->
                if (value.second <= 0.0) null
                else Triple(key.first, key.second, ItemRow(key.first, value.first, value.second))
            }

            val categoryPriority = listOf("Ala Carte", "Bento Bowls", "Donburi Bowls", "Extra", "Drinks", "Sauce")
            val groups = categoryPriority.mapNotNull { cat ->
                val items = allRowsRaw.filter { it.second == cat }.map { it.third }.sortedByDescending { it.qtySold }
                if (items.isNotEmpty()) CategoryGroup(cat, items) else null
            } + allRowsRaw.filter { it.second !in categoryPriority }
                .groupBy { it.second }
                .map { (cat, triples) -> CategoryGroup(cat, triples.map { it.third }.sortedByDescending { it.qtySold }) }

            // ── Totals ───────────────────────────────────────────────────────
            val cashTotal = completedSales
                .filter { it.paymentMethod.lowercase() == "cash" }
                .sumOf { it.totalAmount }
            val eWalletTotal = completedSales
                .filter { it.paymentMethod.lowercase() in listOf("e_wallet", "e-wallet", "ewallet") }
                .sumOf { it.totalAmount }
            val grandTotal = cashTotal + eWalletTotal


            // ── Print Formatting ─────────────────────────────────────────────
            val printer = EscPosPrinter(
                connection,
                203,
                if (printerType == "80mm") 72f else 48f,
                if (printerType == "80mm") 42 else 32
            )

            val dateFmt = DateTimeFormatter.ofPattern("MMMM dd, yyyy", Locale.ENGLISH)

            val formattedText = buildString {
                append("[C]<b>RAKKI BENTO</b>\n")
                append("[C]<b>DAILY SALES REPORT</b>\n")
                append("[C]${date.format(dateFmt)}\n")
                append("[L]\n")
                append("[L]<b>Item</b>[R]<b>Qty</b>[R]<b>Total</b>\n")
                append("[L]--------------------------------\n")

                groups.forEach { group ->
                    append("[L]<b>${group.label}</b>\n")
                    group.items.forEach { item ->
                        val name = if (item.name.length > 20) item.name.substring(0, 17) + "..." else item.name
                        append("[L]${name}[R]${item.qtySold}[R]${String.format(Locale.getDefault(), "%.2f", item.total)}\n")
                    }
                    append("[L]\n")
                }

                append("[L]--------------------------------\n")
                append("[L]Cash:[R]PHP ${String.format(Locale.getDefault(), "%.2f", cashTotal)}\n")
                append("[L]E-Wallet:[R]PHP ${String.format(Locale.getDefault(), "%.2f", eWalletTotal)}\n")
                append("[L]<b>GRAND TOTAL:</b>[R]<b>PHP ${String.format(Locale.getDefault(), "%.2f", grandTotal)}</b>\n")
                append("[L]\n")
                append("[C]${DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(LocalDateTime.now())}\n")
                append("[L]\n")
                append("[L]\n")
                append("[L]\n")
            }.replace("₱", "PHP")

            Log.d("PrintWorker", "Sending print command...")
            printer.printFormattedTextAndCut(formattedText, 5)
            
            delay(5000) // Post-print delay for buffer
            
            // Success Audit Log
            db.auditLogDao().insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "PRINT_SALES",
                description = "Successfully printed Daily Sales Report for $dateString",
                relatedTable = "sales",
                relatedId = dateString,
                lastUpdated = System.currentTimeMillis()
            ))

            Result.success()
        } catch (e: Exception) {
            val error = e.message ?: "Unknown error"
            Log.e("PrintWorker", "Hardware Error: $error", e)
            
            db.auditLogDao().insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "PRINT_SALES_FAILED",
                description = "Failed to print Sales Report: $error",
                relatedTable = "sales",
                relatedId = dateString,
                lastUpdated = System.currentTimeMillis()
            ))
            
            Result.failure(workDataOf(KEY_ERROR to error))
        } finally {
            try {
                connection?.disconnect()
                Log.d("PrintWorker", "Disconnected from printer.")
            } catch (e: Exception) {
                Log.e("PrintWorker", "Error while disconnecting: ${e.message}")
            }
        }
    }
}
