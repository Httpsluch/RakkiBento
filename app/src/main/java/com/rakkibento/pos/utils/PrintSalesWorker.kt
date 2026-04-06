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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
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

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val dateStr = inputData.getString(KEY_DATE) ?: LocalDate.now().toString()
            val date = LocalDate.parse(dateStr)

            val db = AppDatabase.getDatabase(applicationContext)
            val settingDao = db.settingDao()

            val printerAddress = settingDao.getSetting("printer_address")?.value
            val printerType = settingDao.getSetting("printer_type")?.value ?: "58mm"

            if (printerAddress == null) {
                return@withContext Result.failure(workDataOf(KEY_ERROR to "Printer not configured"))
            }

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
                append("[L]Cash:[R]${String.format(Locale.getDefault(), "%.2f", cashTotal)}\n")
                append("[L]E-Wallet:[R]${String.format(Locale.getDefault(), "%.2f", eWalletTotal)}\n")
                append("[L]<b>GRAND TOTAL:</b>[R]<b>${String.format(Locale.getDefault(), "%.2f", grandTotal)}</b>\n")
                append("[L]\n")
                append("[C]${DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(java.time.LocalDateTime.now())}\n")
                append("[L]\n")
                append("[L]\n")
                append("[L]\n")
            }

            // Using updated API: printFormattedTextAndCut requires feedLines (Float)
            printer.printFormattedTextAndCut(formattedText, 10f)
            printer.disconnectPrinter()

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Unknown error")))
        }
    }
}
