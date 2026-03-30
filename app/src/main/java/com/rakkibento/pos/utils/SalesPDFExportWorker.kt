package com.rakkibento.pos.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.work.*
import com.rakkibento.pos.data.local.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * CoroutineWorker that generates a daily sales report PDF and saves it to the
 * public Documents/SalesReports folder.
 *
 * Uses the same "Items Sold" aggregation logic as SalesViewModel.
 */
class SalesPDFExportWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    companion object {
        const val KEY_DATE        = "date"
        const val KEY_OUTPUT_PATH = "output_path"
        const val KEY_ERROR       = "error"

        fun buildRequest(date: LocalDate): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<SalesPDFExportWorker>()
                .setInputData(workDataOf(KEY_DATE to date.toString()))
                .build()
    }

    private data class ItemRow(
        val name:    String,
        val category: String,
        val qtySold: Int,
        val total:   Double
    )

    private data class CategoryGroup(
        val label: String,
        val items: List<ItemRow>
    )

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val dateStr = inputData.getString(KEY_DATE) ?: LocalDate.now().toString()
            val date    = LocalDate.parse(dateStr)

            val db = AppDatabase.getDatabase(applicationContext)

            val zone      = ZoneId.systemDefault()
            val startOfDay = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val endOfDay   = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

            // ── Data Fetching ────────────────────────────────────────────────
            val sales          = db.saleDao().getSalesForDay(startOfDay, endOfDay).first()
            val saleItems      = db.saleItemDao().getCompletedSaleItemsForDay(startOfDay, endOfDay)
            val menuItems      = db.menuItemDao().getAllMenuItems().first()
            val customizations = db.saleItemCustomizationDao().getCompletedCustomizationsForDay(startOfDay, endOfDay)
            val ingredients    = db.ingredientDao().getAllIngredientsFlow().first()

            val completedSales = sales.filter { it.fulfillmentStatus.lowercase() == "completed" }
            val menuMap        = menuItems.associateBy { it.firebaseId }
            val ingredientMap  = ingredients.associateBy { it.firebaseId }

            // ── Items Sold Aggregation (Same as SalesViewModel) ──────────────
            val detailMap = mutableMapOf<Pair<String, String>, Pair<Int, Double>>()

            fun addToDetail(name: String, category: String, qty: Int, revenue: Double) {
                var displayName = name
                val unitPrice = if (qty > 0) revenue / qty else 0.0
                
                // If chowfan == 20 then name it "Up Chowfan"
                if (displayName.contains("chowfan", ignoreCase = true) && Math.abs(unitPrice - 20.0) < 0.01) {
                    displayName = "Up Chowfan"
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
            // Filter out items with 0 revenue (price is 0)
            val allRows = detailMap.mapNotNull { (key, value) ->
                if (value.second <= 0.0) null
                else ItemRow(
                    name = key.first,
                    category = key.second,
                    qtySold = value.first,
                    total = value.second
                )
            }

            val categoryPriority = listOf("Ala Carte", "Bento Bowls", "Donburi Bowls", "Extra", "Drinks", "Sauce")
            val groups = categoryPriority.mapNotNull { cat ->
                val items = allRows.filter { it.category == cat }.sortedByDescending { it.qtySold }
                if (items.isNotEmpty()) CategoryGroup(cat, items) else null
            } + allRows.filter { it.category !in categoryPriority }
                .groupBy { it.category }
                .map { (cat, items) -> CategoryGroup(cat, items.sortedByDescending { it.qtySold }) }

            // ── Totals ───────────────────────────────────────────────────────
            val cashTotal = completedSales
                .filter { it.paymentMethod.lowercase() == "cash" }
                .sumOf { it.totalAmount }
            val eWalletTotal = completedSales
                .filter { it.paymentMethod.lowercase() in listOf("e_wallet", "e-wallet", "ewallet") }
                .sumOf { it.totalAmount }

            val path = buildPdf(
                context      = applicationContext,
                date         = date,
                groups       = groups,
                cashTotal    = cashTotal,
                eWalletTotal = eWalletTotal
            )

            Result.success(workDataOf(KEY_OUTPUT_PATH to path))

        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Unknown error")))
        }
    }

    private fun buildPdf(
        context:      Context,
        date:         LocalDate,
        groups:       List<CategoryGroup>,
        cashTotal:    Double,
        eWalletTotal: Double
    ): String {

        val pageW   = 595
        val pageH   = 842
        val mL      = 40f
        val mT      = 50f
        val rowH    = 26f

        val xA  = mL;            val wA = 200f
        val xB  = xA + wA;       val wB = 75f
        val xC  = xB + wB;       val wC = 90f
        val xD  = xC + wC;       val wD = 75f
        val xE  = xD + wD;       val wE = 75f
        val xEnd = xE + wE

        val linePaint = Paint().apply {
            color       = Color.BLACK
            strokeWidth = 1f
            style       = Paint.Style.STROKE
        }
        val bold = Paint().apply {
            color       = Color.BLACK
            textSize    = 10f
            typeface    = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val normal = Paint().apply {
            color       = Color.BLACK
            textSize    = 10f
            typeface    = Typeface.DEFAULT
            isAntiAlias = true
        }
        val title = Paint().apply {
            color       = Color.BLACK
            textSize    = 13f
            typeface    = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        fun fmt(v: Double) = String.format(Locale.getDefault(), "%.2f", v)
        val dateFmt = DateTimeFormatter.ofPattern("MMMM dd, yyyy", Locale.ENGLISH)

        fun Canvas.gridRow(
            y:          Float,
            colXs:      List<Float>,
            colWs:      List<Float>,
            texts:      List<String>,
            paints:     List<Paint>   = List(colXs.size) { normal },
            rightAlign: List<Boolean> = List(colXs.size) { false }
        ) {
            val rowRight = colXs.last() + colWs.last()
            val textBaseY = y + rowH / 2f + normal.textSize / 2f - 1f
            drawRect(colXs.first(), y, rowRight, y + rowH, linePaint)
            for (i in 1 until colXs.size) {
                drawLine(colXs[i], y, colXs[i], y + rowH, linePaint)
            }
            texts.forEachIndexed { i, text ->
                if (text.isBlank()) return@forEachIndexed
                val p = paints[i]
                if (rightAlign[i]) {
                    val tw = p.measureText(text)
                    drawText(text, colXs[i] + colWs[i] - tw - 5f, textBaseY, p)
                } else {
                    drawText(text, colXs[i] + 5f, textBaseY, p)
                }
            }
        }

        fun Canvas.tableRow(
            y:          Float,
            a:          String,
            b:          String = "",
            c:          String = "",
            d:          String = "",
            e:          String = "",
            paints:     List<Paint>   = List(5) { normal },
            rightAlign: List<Boolean> = listOf(false, true, true, false, true)
        ) = gridRow(
            y          = y,
            colXs      = listOf(xA, xB, xC, xD, xE),
            colWs      = listOf(wA, wB, wC, wD, wE),
            texts      = listOf(a, b, c, d, e),
            paints     = paints,
            rightAlign = rightAlign
        )

        val pdfDoc   = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page     = pdfDoc.startPage(pageInfo)
        val cv       = page.canvas

        var y = mT
        cv.drawText("DAILY SALES REPORT", xA, y, title)
        y += rowH + 6f

        fun Canvas.infoRow(label: String, value: String = "") {
            val lw = 150f
            gridRow(y = y, colXs = listOf(xA, xA + lw), colWs = listOf(lw, xEnd - xA - lw), texts = listOf(label, value), paints = listOf(bold, normal))
        }

        cv.infoRow("Date:", date.format(dateFmt));                y += rowH
        cv.infoRow("Cash on Hand:");                              y += rowH
        cv.infoRow("Total Cash Remitted:");                       y += rowH
        y += rowH

        cv.tableRow(y = y, a = "Items:", b = "Price", c = "Items Sold:", d = "Category", e = "Total:", paints = List(5) { bold }, rightAlign = List(5) { false })
        y += rowH

        groups.forEach { group ->
            group.items.forEach { item ->
                cv.tableRow(y = y, a = item.name, b = fmt(item.total / item.qtySold), c = item.qtySold.toString(), d = item.category, e = fmt(item.total))
                y += rowH
            }
            y += rowH
        }

        // Summary footer
        cv.tableRow(y = y, a = "", b = "", c = "", d = "Cash:",    e = fmt(cashTotal),    paints = listOf(normal, normal, normal, bold, normal))
        y += rowH
        cv.tableRow(y = y, a = "", b = "", c = "", d = "E-Wallet:", e = fmt(eWalletTotal), paints = listOf(normal, normal, normal, bold, normal))
        y += rowH
        y += rowH

        cv.tableRow(y = y, a = "", b = "", c = "", d = "GRAND TOTAL:", e = fmt(cashTotal + eWalletTotal), paints = listOf(normal, normal, normal, bold, bold))
        y += rowH

        pdfDoc.finishPage(page)

        val fileName = "SalesReport_${date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}.pdf"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/SalesReports")
            }

            val uri = resolver.insert(MediaStore.Files.getContentUri("external"), contentValues)
            uri?.let {
                resolver.openOutputStream(it).use { outputStream ->
                    pdfDoc.writeTo(outputStream!!)
                }
                pdfDoc.close()
                it.toString()
            } ?: run {
                pdfDoc.close()
                throw IOException("Failed to create MediaStore entry")
            }
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SalesReports")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { pdfDoc.writeTo(it) }
            pdfDoc.close()
            file.absolutePath
        }
    }
}
