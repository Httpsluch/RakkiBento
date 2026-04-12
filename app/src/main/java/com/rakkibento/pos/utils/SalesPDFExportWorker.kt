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
import android.widget.Toast
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.rakkibento.pos.data.local.AppDatabase
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.data.local.entities.DailyReportEntity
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
import kotlin.math.abs

/**
 * CoroutineWorker that generates a daily sales report PDF and saves it to the
 * public Documents/SalesReports folder.
 *
 * Supports multipage generation if content exceeds one page.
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
        val name:      String,
        val unitPrice: Double,
        val qtySold:   Int,
        val total:     Double
    )

    private data class CategoryGroup(
        val label: String,
        val items: List<ItemRow>
    )

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) {
            Toast.makeText(
                applicationContext,
                "Exporting PDF… saved to Documents/SalesReports",
                Toast.LENGTH_LONG
            ).show()
        }
        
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

            // ── Items Sold Aggregation ───────────────────────────────────────
            // Key: Triple(DisplayName, Category, UnitPrice)
            val detailMap = mutableMapOf<Triple<String, String, Double>, Pair<Int, Double>>()

            fun addToDetail(name: String, category: String, qty: Int, unitPrice: Double) {
                var displayName = name
                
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
                
                val key = Triple(displayName, normalizedCategory, unitPrice)
                val current = detailMap.getOrDefault(key, Pair(0, 0.0))
                detailMap[key] = Pair(current.first + qty, current.second + (unitPrice * qty))
            }

            saleItems.forEach { saleItem ->
                val menuItem = menuMap[saleItem.itemId] ?: return@forEach
                val itemCustomizations = customizations.filter { it.saleItemId == saleItem.saleItemId }
                
                val riceCust = itemCustomizations.find { it.action == "rice" }
                val isAlaCarte = riceCust?.description?.contains("Ala Carte", ignoreCase = true) == true
                
                val mainQty = saleItem.quantity.toInt()
                
                // FIX: Use historical unit price logic
                val customizationsRevenuePerUnit = itemCustomizations.sumOf { it.priceChange * it.quantity }
                val baseUnitPrice = (saleItem.unitPrice) - customizationsRevenuePerUnit
                
                val finalCategory = if (isAlaCarte) "Ala Carte" else (menuItem.category ?: "Unknown")
                addToDetail(menuItem.name, finalCategory, mainQty, baseUnitPrice)

                if (riceCust != null && !isAlaCarte && riceCust.priceChange != 0.0) {
                    addToDetail(riceCust.description ?: "Rice Adjustment", "Extra", mainQty, riceCust.priceChange)
                }

                itemCustomizations.forEach { cust ->
                    when (cust.action.lowercase()) {
                        "extra" -> {
                            val extraName = cust.description ?: "Extra"
                            val extraQtyTotal = (cust.quantity * mainQty).toInt()
                            addToDetail(extraName, "Extra", extraQtyTotal, cust.priceChange)
                        }
                        "sauce" -> {
                            val sauceName = cust.description ?: menuMap[cust.ingredientId]?.name ?: ingredientMap[cust.ingredientId]?.name ?: "Sauce"
                            addToDetail(sauceName, "Sauce", mainQty, cust.priceChange)
                        }
                    }
                }
            }

            // ── Building Groups ──────────────────────────────────────────────
            val allRowsRaw = detailMap.mapNotNull { (key, value) ->
                if (value.first <= 0) null
                else {
                    val (name, cat, price) = key
                    Triple(name, cat, ItemRow(name, price, value.first, value.second))
                }
            }

            val categoryPriority = listOf("Ala Carte", "Bento Bowls", "Donburi Bowls", "Extra", "Drinks", "Sauce")
            val groups = categoryPriority.mapNotNull { cat ->
                val items = allRowsRaw.filter { it.second == cat }.map { it.third }.sortedWith(compareBy({ it.name }, { it.unitPrice }))
                if (items.isNotEmpty()) CategoryGroup(cat, items) else null
            } + allRowsRaw.filter { it.second !in categoryPriority }
                .groupBy { it.second }
                .map { (cat, triples) -> CategoryGroup(cat, triples.map { it.third }.sortedWith(compareBy({ it.name }, { it.unitPrice }))) }

            // ── Totals ───────────────────────────────────────────────────────
            val cashTotal = completedSales
                .filter { it.paymentMethod.lowercase() == "cash" }
                .sumOf { it.totalAmount }
            val eWalletTotal = completedSales
                .filter { it.paymentMethod.lowercase() in listOf("e_wallet", "e-wallet", "ewallet") }
                .sumOf { it.totalAmount }
            val grandTotal = cashTotal + eWalletTotal

            val path = buildPdf(
                context      = applicationContext,
                date         = date,
                groups       = groups,
                cashTotal    = cashTotal,
                eWalletTotal = eWalletTotal
            )

            // ── Save to Daily Reports Table ──────────────────────────────────
            val existingReport = db.dailyReportDao().getReportByDate(dateStr)
            val reportId = existingReport?.reportId ?: FirebaseUUIDGenerator.generateFirestoreId()
            val now = System.currentTimeMillis()
            
            val dailyReport = DailyReportEntity(
                reportId = reportId,
                reportDate = dateStr,
                filePath = path,
                totalSales = grandTotal,
                googleDriveFileId = existingReport?.googleDriveFileId,
                generatedAt = existingReport?.generatedAt ?: now,
                lastUpdated = now,
                lastSynced = null,
                googleDriveLastBackedUp = existingReport?.googleDriveLastBackedUp
            )
            db.dailyReportDao().insertOrUpdate(dailyReport)

            // Trigger Google Drive Backup
            val backupRequest = OneTimeWorkRequestBuilder<SalesPDFBackupWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(applicationContext).enqueue(backupRequest)

            // ── Audit Log ────────────────────────────────────────────────────
            val userId = db.userSessionDao().getActiveSessions().firstOrNull()?.firebaseUid ?: ""
            val dateLabel = date.format(DateTimeFormatter.ofPattern("MMMM dd, yyyy"))
            
            db.auditLogDao().insertOrUpdate(AuditLogEntity(
                logId = FirebaseUUIDGenerator.generateFirestoreId(),
                userId = userId,
                action = "EXPORT_SALES_PDF",
                description = "Exported Sales Report for $dateLabel",
                relatedTable = "sales",
                relatedId = dateStr,
                lastUpdated = now
            ))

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
        val mB      = 50f // Bottom margin
        val rowH    = 23f

        val xA  = mL;            val wA = 220f
        val xB  = xA + wA;       val wB = 85f
        val xC  = xB + wB;       val wC = 110f
        val xD  = xC + wC;       val wD = 100f
        val xEnd = xD + wD

        val arialNormal = Typeface.create("arial", Typeface.NORMAL)
        val arialBold = Typeface.create("arial", Typeface.BOLD)

        val linePaint = Paint().apply {
            color       = Color.BLACK
            strokeWidth = 1f
            style       = Paint.Style.STROKE
        }
        val bold = Paint().apply {
            color       = Color.BLACK
            textSize    = 12f
            typeface    = arialBold
            isAntiAlias = true
            letterSpacing = 0.05f
        }
        val normal = Paint().apply {
            color       = Color.BLACK
            textSize    = 12f
            typeface    = arialNormal
            isAntiAlias = true
            letterSpacing = 0.05f
        }
        val title = Paint().apply {
            color       = Color.BLACK
            textSize    = 14f
            typeface    = arialBold
            isAntiAlias = true
            letterSpacing = 0.05f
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
            paints:     List<Paint>   = List(4) { normal },
            rightAlign: List<Boolean> = listOf(false, true, true, true)
        ) = gridRow(
            y          = y,
            colXs      = listOf(xA, xB, xC, xD),
            colWs      = listOf(wA, wB, wC, wD),
            texts      = listOf(a, b, c, d),
            paints     = paints,
            rightAlign = rightAlign
        )

        val pdfDoc   = PdfDocument()
        var pageNum  = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
        var page     = pdfDoc.startPage(pageInfo)
        var cv       = page.canvas
        var currentY = mT

        fun startNewPage(drawTableHeader: Boolean = true) {
            pdfDoc.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
            page = pdfDoc.startPage(pageInfo)
            cv = page.canvas
            currentY = mT

            if (drawTableHeader) {
                cv.tableRow(y = currentY, a = "Items:", b = "Price:", c = "Items Sold:", d = "Total:", paints = List(4) { bold }, rightAlign = List(4) { false })
                currentY += rowH
            }
        }

        fun ensureSpace(height: Float, isBody: Boolean = true) {
            if (currentY + height > pageH - mB) {
                startNewPage(drawTableHeader = isBody)
            }
        }

        // ── Header (Only on Page 1) ───────────────────────────────────────────
        ensureSpace(rowH + 10f, isBody = false)
        cv.drawText("DAILY SALES REPORT", xA, currentY, title)
        currentY += rowH

        ensureSpace(rowH * 3 + 10f, isBody = false)
        fun Canvas.infoRow(label: String, value: String = "") {
            gridRow(y = currentY, colXs = listOf(xA, xA + 150f), colWs = listOf(150f, xEnd - xA - 150f), texts = listOf(label, value), paints = listOf(bold, normal))
            currentY += rowH
        }
        cv.infoRow("Date:", date.format(dateFmt))
        cv.infoRow("Cash on Hand:")
        cv.infoRow("Total Cash Remitted:")
        currentY += rowH

        // ── Table Header ──────────────────────────────────────────────────────
        ensureSpace(rowH)
        cv.tableRow(y = currentY, a = "Items:", b = "Price", c = "Items Sold:", d = "Total:", paints = List(4) { bold }, rightAlign = List(4) { false })
        currentY += rowH

        // ── Body ──────────────────────────────────────────────────────────────
        groups.forEach { group ->
            ensureSpace(rowH)
            cv.tableRow(y = currentY, a = group.label, paints = listOf(bold, normal, normal, normal))
            currentY += rowH

            group.items.forEach { item ->
                ensureSpace(rowH)
                cv.tableRow(
                    y = currentY, 
                    a = item.name, 
                    b = fmt(item.unitPrice),
                    c = item.qtySold.toString(), 
                    d = fmt(item.total)
                )
                currentY += rowH
            }
            // Add a small spacer after category group
            ensureSpace(rowH / 2)
            currentY += rowH / 2
        }

        // ── Summary Footer ────────────────────────────────────────────────────
        ensureSpace(rowH)
        currentY += rowH // padding
        cv.tableRow(y = currentY, a = "", b = "", c = "Cash:",    d = fmt(cashTotal),    paints = listOf(normal, normal, bold, normal))
        currentY += rowH
        cv.tableRow(y = currentY, a = "", b = "", c = "E-Wallet:", d = fmt(eWalletTotal), paints = listOf(normal, normal, bold, normal))
        currentY += rowH
        cv.tableRow(y = currentY, a = "", b = "", c = "GRAND TOTAL:", d = fmt(cashTotal + eWalletTotal), paints = listOf(normal, normal, bold, bold))
        currentY += rowH

        pdfDoc.finishPage(page)

        val fileName = "SalesReport_${date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}.pdf"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = MediaStore.Files.getContentUri("external")

            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                arrayOf(fileName, Environment.DIRECTORY_DOCUMENTS + "/SalesReports/"),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    val existingUri = android.content.ContentUris.withAppendedId(collection, id)
                    resolver.delete(existingUri, null, null)
                }
            }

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
