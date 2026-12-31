package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.BusinessSettingsEntity
import com.example.data.SaleEntity
import com.example.data.SaleItemEntity
import com.example.data.SalePaymentEntity
import java.io.File
import java.io.FileOutputStream

object ExportUtils {
    const val CSV_TEMPLATE = "name,sku,barcode,category,unit_code,cost_bdt,retail_bdt,wholesale_bdt,opening_stock,min_stock\n" +
        "Miniket Rice 5kg,SKU-RICE-5,8941100001001,Grocery,pcs,360,410,395,25,5\n" +
        "Soybean Oil 1L,SKU-OIL-1,8941100001002,Grocery,ltr,162,175,170,40,10\n"

    data class CsvImportRow(
        val rowNumber: Int,
        val name: String,
        val sku: String,
        val barcode: String,
        val categoryName: String,
        val unitCode: String,
        val costPaisa: Long,
        val retailPricePaisa: Long,
        val wholesalePricePaisa: Long,
        val openingStockMilli: Long,
        val minStockMilli: Long,
        val errors: List<String>
    ) {
        val isValid: Boolean get() = errors.isEmpty()
    }

    fun parseCsvProducts(
        csvText: String,
        existingBarcodes: Set<String>
    ): List<CsvImportRow> {
        val lines = csvText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) return emptyList()
        val startIndex = if (lines.first().lowercase().contains("name") && lines.first().lowercase().contains("retail")) 1 else 0
        val seenBarcodes = mutableSetOf<String>()
        val results = mutableListOf<CsvImportRow>()

        for (i in startIndex until lines.size) {
            val cols = splitCsvLine(lines[i])
            val errors = mutableListOf<String>()
            val name = cols.getOrNull(0)?.trim().orEmpty()
            val sku = cols.getOrNull(1)?.trim().orEmpty()
            val barcode = cols.getOrNull(2)?.trim().orEmpty()
            val category = cols.getOrNull(3)?.trim().orEmpty().ifEmpty { "General" }
            val unitCode = cols.getOrNull(4)?.trim()?.lowercase().orEmpty().ifEmpty { "pcs" }
            val costRaw = cols.getOrNull(5)?.trim().orEmpty()
            val retailRaw = cols.getOrNull(6)?.trim().orEmpty()
            val wholesaleRaw = cols.getOrNull(7)?.trim().orEmpty()
            val openingRaw = cols.getOrNull(8)?.trim().orEmpty().ifEmpty { "0" }
            val minRaw = cols.getOrNull(9)?.trim().orEmpty().ifEmpty { "0" }

            if (name.isEmpty()) errors.add("Missing product name")
            val costPaisa = Accounting.parseMoneyToPaisa(costRaw)
            if (costPaisa == null || costPaisa < 0L) errors.add("Invalid cost: '$costRaw'")
            val retailPaisa = Accounting.parseMoneyToPaisa(retailRaw)
            if (retailPaisa == null || retailPaisa <= 0L) errors.add("Invalid retail price: '$retailRaw'")
            val wholesalePaisa = if (wholesaleRaw.isEmpty()) {
                retailPaisa ?: 0L
            } else {
                Accounting.parseMoneyToPaisa(wholesaleRaw) ?: run {
                    errors.add("Invalid wholesale price: '$wholesaleRaw'")
                    0L
                }
            }
            val openingMilli = Accounting.parseQtyToMilli(openingRaw)
            if (openingMilli == null || openingMilli < 0L) errors.add("Invalid opening stock: '$openingRaw'")
            val minMilli = Accounting.parseQtyToMilli(minRaw)
            if (minMilli == null || minMilli < 0L) errors.add("Invalid min stock: '$minRaw'")

            if (barcode.isNotEmpty()) {
                if (existingBarcodes.contains(barcode)) {
                    errors.add("Duplicate barcode (already exists): $barcode")
                } else if (!seenBarcodes.add(barcode)) {
                    errors.add("Duplicate barcode inside CSV: $barcode")
                }
            }

            results.add(
                CsvImportRow(
                    rowNumber = i + 1,
                    name = name,
                    sku = sku,
                    barcode = barcode,
                    categoryName = category,
                    unitCode = unitCode,
                    costPaisa = costPaisa ?: 0L,
                    retailPricePaisa = retailPaisa ?: 0L,
                    wholesalePricePaisa = wholesalePaisa,
                    openingStockMilli = openingMilli ?: 0L,
                    minStockMilli = minMilli ?: 0L,
                    errors = errors
                )
            )
        }
        return results
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }

    /** Generates a clean invoice PDF (58mm/80mm thermal style or wide invoice) and launches Android share sheet. */
    fun generateAndShareInvoicePdf(
        context: Context,
        settings: BusinessSettingsEntity,
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        payments: List<SalePaymentEntity>,
        customerName: String,
        language: AppLanguage
    ): File {
        val paperWidthPt = if (settings.printerWidthMm == 58) 220 else 300
        val estimatedHeightPt = (320 + items.size * 34 + payments.size * 18).coerceAtLeast(420)
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(paperWidthPt, estimatedHeightPt, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            textAlign = Paint.Align.LEFT
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
        }
        val boldLeft = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldRight = Paint(rightPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.DKGRAY
            strokeWidth = 0.8f
        }

        val cx = paperWidthPt / 2f
        val left = 12f
        val right = paperWidthPt - 12f
        var y = 26f

        canvas.drawText(settings.shopName.ifBlank { "Universal POS" }, cx, y, titlePaint)
        y += 14f
        bodyPaint.textAlign = Paint.Align.CENTER
        if (settings.address.isNotBlank()) {
            canvas.drawText(settings.address, cx, y, bodyPaint)
            y += 12f
        }
        if (settings.phone.isNotBlank()) {
            canvas.drawText(settings.phone, cx, y, bodyPaint)
            y += 12f
        }
        bodyPaint.textAlign = Paint.Align.LEFT

        canvas.drawLine(left, y, right, y, linePaint)
        y += 14f

        canvas.drawText("Invoice: ${sale.invoiceNumber}", left, y, boldLeft)
        canvas.drawText(Accounting.formatDateTime(sale.createdAtUtc, language), right, y, rightPaint)
        y += 13f
        canvas.drawText("Customer: $customerName", left, y, bodyPaint)
        canvas.drawText(sale.status, right, y, rightPaint)
        y += 8f
        canvas.drawLine(left, y, right, y, linePaint)
        y += 13f

        items.forEach { item ->
            canvas.drawText(item.productNameSnapshot.take(26), left, y, boldLeft)
            canvas.drawText(Accounting.formatMoney(item.lineTotalPaisa, language), right, y, rightPaint)
            y += 12f
            val qtyStr = "${Accounting.milliToString(item.qtyMilli, language)} ${item.unitCodeSnapshot} x ${Accounting.formatMoney(item.unitPricePaisa, language)}"
            canvas.drawText(qtyStr, left, y, bodyPaint)
            if (item.discountPaisa > 0L) {
                canvas.drawText("-${Accounting.formatMoney(item.discountPaisa, language)}", right, y, rightPaint)
            }
            y += 14f
        }

        canvas.drawLine(left, y, right, y, linePaint)
        y += 13f

        fun drawPair(label: String, value: String, bold: Boolean = false) {
            canvas.drawText(label, left, y, if (bold) boldLeft else bodyPaint)
            canvas.drawText(value, right, y, if (bold) boldRight else rightPaint)
            y += 13f
        }

        drawPair("Subtotal", Accounting.formatMoney(sale.subtotalPaisa, language))
        val totalDisc = sale.itemDiscountTotalPaisa + sale.billDiscountPaisa
        if (totalDisc > 0L) drawPair("Discount", "-${Accounting.formatMoney(totalDisc, language)}")
        if (sale.taxPaisa > 0L) drawPair("Tax", Accounting.formatMoney(sale.taxPaisa, language))
        if (sale.roundingPaisa != 0L) drawPair("Rounding", Accounting.formatMoney(sale.roundingPaisa, language))
        drawPair("Grand Total", Accounting.formatMoney(sale.grandTotalPaisa, language), bold = true)
        drawPair("Paid", Accounting.formatMoney(sale.paidPaisa, language))
        if (sale.duePaisa > 0L) drawPair("Due", Accounting.formatMoney(sale.duePaisa, language), bold = true)

        if (payments.isNotEmpty()) {
            y += 3f
            canvas.drawLine(left, y, right, y, linePaint)
            y += 12f
            payments.forEach { p ->
                drawPair(p.method, Accounting.formatMoney(p.amountPaisa, language))
            }
        }

        y += 12f
        bodyPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            settings.receiptFooter.ifBlank { "Thank you for shopping with us!" },
            cx,
            y,
            bodyPaint
        )

        doc.finishPage(page)

        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "${sale.invoiceNumber.replace('/', '_')}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${sale.invoiceNumber}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Invoice PDF"))
        return file
    }

    /** Generates a downloadable CSV template file and launches share/save sheet. */
    fun shareCsvTemplate(context: Context): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "universal_pos_product_template.csv")
        file.writeText(CSV_TEMPLATE, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Universal POS Product Import Template")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share CSV Template"))
        return file
    }

    /** Builds a clean plain-text thermal receipt preview string. */
    fun buildThermalReceiptText(
        settings: BusinessSettingsEntity,
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        payments: List<SalePaymentEntity>,
        customerName: String,
        language: AppLanguage
    ): String {
        val width = if (settings.printerWidthMm == 58) 32 else 42
        val rule = "-".repeat(width)
        val sb = StringBuilder()
        fun row(l: String, r: String) {
            val space = (width - l.length - r.length).coerceAtLeast(1)
            sb.appendLine(l + " ".repeat(space) + r)
        }
        sb.appendLine(settings.shopName.ifBlank { "Universal POS" })
        if (settings.address.isNotBlank()) sb.appendLine(settings.address)
        if (settings.phone.isNotBlank()) sb.appendLine(settings.phone)
        sb.appendLine(rule)
        row("Inv:", sale.invoiceNumber)
        row("Date:", Accounting.formatDateTime(sale.createdAtUtc, language))
        row("Cust:", customerName)
        sb.appendLine(rule)
        items.forEach { item ->
            row(item.productNameSnapshot.take(width - 12), Accounting.formatMoney(item.lineTotalPaisa, language, false))
            sb.appendLine("  ${Accounting.milliToString(item.qtyMilli, language)} ${item.unitCodeSnapshot} x ${Accounting.formatMoney(item.unitPricePaisa, language, false)}")
        }
        sb.appendLine(rule)
        row("Subtotal", Accounting.formatMoney(sale.subtotalPaisa, language))
        val disc = sale.itemDiscountTotalPaisa + sale.billDiscountPaisa
        if (disc > 0) row("Discount", "-${Accounting.formatMoney(disc, language)}")
        if (sale.taxPaisa > 0) row("Tax", Accounting.formatMoney(sale.taxPaisa, language))
        if (sale.roundingPaisa != 0L) row("Rounding", Accounting.formatMoney(sale.roundingPaisa, language))
        row("TOTAL", Accounting.formatMoney(sale.grandTotalPaisa, language))
        row("Paid", Accounting.formatMoney(sale.paidPaisa, language))
        if (sale.duePaisa > 0) row("DUE", Accounting.formatMoney(sale.duePaisa, language))
        if (payments.isNotEmpty()) {
            sb.appendLine(rule)
            payments.forEach { p -> row(p.method, Accounting.formatMoney(p.amountPaisa, language)) }
        }
        sb.appendLine(rule)
        sb.appendLine(settings.receiptFooter.ifBlank { "Thank you!" })
        return sb.toString()
    }
}
