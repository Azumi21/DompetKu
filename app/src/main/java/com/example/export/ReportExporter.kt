package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.DebtRecord
import com.example.data.model.FinanceTransaction
import com.example.data.model.FormatUtils
import com.example.data.model.Profile
import com.example.data.model.TransactionType
import com.example.data.model.Wallet
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ReportExportBundle(
    val profile: Profile,
    val periodLabel: String,
    val wallets: List<Wallet>,
    val transactions: List<FinanceTransaction>,
    val debts: List<DebtRecord>
)

object ReportExporter {

    fun writePdf(outputStream: OutputStream, bundle: ReportExportBundle) {
        val document = PdfDocument()
        val pageWidth = 595 // A4 width in pt
        val pageHeight = 842 // A4 height in pt
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.rgb(11, 61, 46)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(75, 85, 99)
            textSize = 10.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(14, 124, 91)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(232, 245, 239)
        }
        val headerTextPaint = Paint().apply {
            color = Color.rgb(11, 61, 46)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rowTextPaint = Paint().apply {
            color = Color.rgb(31, 41, 55)
            textSize = 9.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(220, 224, 228)
            strokeWidth = 0.8f
        }

        val totalIncome = bundle.transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = bundle.transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val totalBalance = bundle.wallets.sumOf { it.balance }
        val walletNames = bundle.wallets.associate { it.id to it.name }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas
        var y = margin + 12f

        fun startNewPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin + 12f
        }

        // Header
        canvas.drawText("DompetKu - Laporan Keuangan", margin, y, titlePaint)
        y += 18f
        canvas.drawText(
            "Akun: ${bundle.profile.name}  |  Periode: ${bundle.periodLabel}  |  Dicetak: ${FormatUtils.formatDateTime(System.currentTimeMillis())}",
            margin,
            y,
            subtitlePaint
        )
        y += 14f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 22f

        // Summary box
        canvas.drawText("Ringkasan Keuangan", margin, y, sectionPaint)
        y += 16f
        canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 48f, headerBgPaint)
        canvas.drawText("Total Saldo Rekening: ${FormatUtils.formatRupiah(totalBalance)}", margin + 10f, y + 6f, headerTextPaint)
        canvas.drawText("Total Pemasukan: ${FormatUtils.formatRupiah(totalIncome)}", margin + 10f, y + 22f, rowTextPaint)
        canvas.drawText("Total Pengeluaran: ${FormatUtils.formatRupiah(totalExpense)}", margin + 275f, y + 22f, rowTextPaint)
        canvas.drawText("Arus Kas Bersih: ${FormatUtils.formatRupiah(totalIncome - totalExpense)}", margin + 10f, y + 38f, headerTextPaint)
        y += 68f

        // Wallets Table
        canvas.drawText("Daftar Rekening (${bundle.wallets.size})", margin, y, sectionPaint)
        y += 14f
        canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 8f, headerBgPaint)
        canvas.drawText("Nama Rekening", margin + 6f, y + 2f, headerTextPaint)
        canvas.drawText("Jenis", margin + 220f, y + 2f, headerTextPaint)
        canvas.drawText("Saldo", margin + 380f, y + 2f, headerTextPaint)
        y += 18f
        if (bundle.wallets.isEmpty()) {
            canvas.drawText("Belum ada rekening tercatat.", margin + 6f, y, rowTextPaint)
            y += 16f
        } else {
            bundle.wallets.forEach { w ->
                if (y > pageHeight - margin - 24f) startNewPage()
                canvas.drawText(w.name.take(30), margin + 6f, y, rowTextPaint)
                canvas.drawText(w.type.label, margin + 220f, y, rowTextPaint)
                canvas.drawText(FormatUtils.formatRupiah(w.balance), margin + 380f, y, rowTextPaint)
                y += 14f
                canvas.drawLine(margin, y - 4f, pageWidth - margin, y - 4f, linePaint)
            }
        }
        y += 14f

        // Transactions Table
        if (y > pageHeight - margin - 60f) startNewPage()
        canvas.drawText("Rincian Transaksi (${bundle.transactions.size})", margin, y, sectionPaint)
        y += 14f

        fun drawTxHeader() {
            canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 8f, headerBgPaint)
            canvas.drawText("Tanggal", margin + 4f, y + 2f, headerTextPaint)
            canvas.drawText("Tipe", margin + 88f, y + 2f, headerTextPaint)
            canvas.drawText("Kategori", margin + 162f, y + 2f, headerTextPaint)
            canvas.drawText("Rekening", margin + 275f, y + 2f, headerTextPaint)
            canvas.drawText("Nominal", margin + 415f, y + 2f, headerTextPaint)
            y += 18f
        }
        drawTxHeader()

        if (bundle.transactions.isEmpty()) {
            canvas.drawText("Tidak ada transaksi pada periode ini.", margin + 6f, y, rowTextPaint)
            y += 18f
        } else {
            bundle.transactions.forEach { tx ->
                if (y > pageHeight - margin - 24f) {
                    startNewPage()
                    drawTxHeader()
                }
                val walletText = if (tx.type == TransactionType.TRANSFER) {
                    "${walletNames[tx.walletId] ?: "-"} -> ${walletNames[tx.targetWalletId] ?: "-"}"
                } else {
                    walletNames[tx.walletId] ?: "-"
                }
                canvas.drawText(FormatUtils.formatDate(tx.timestamp), margin + 4f, y, rowTextPaint)
                canvas.drawText(tx.type.label, margin + 88f, y, rowTextPaint)
                canvas.drawText(tx.category.take(18), margin + 162f, y, rowTextPaint)
                canvas.drawText(walletText.take(22), margin + 275f, y, rowTextPaint)
                canvas.drawText(FormatUtils.formatRupiah(tx.amount), margin + 415f, y, rowTextPaint)
                y += 15f
                canvas.drawLine(margin, y - 4f, pageWidth - margin, y - 4f, linePaint)
            }
        }

        // Debts summary
        if (bundle.debts.isNotEmpty()) {
            y += 14f
            if (y > pageHeight - margin - 60f) startNewPage()
            canvas.drawText("Utang & Piutang (${bundle.debts.size})", margin, y, sectionPaint)
            y += 16f
            bundle.debts.forEach { d ->
                if (y > pageHeight - margin - 24f) startNewPage()
                val status = if (d.isSettled) "Lunas" else "Sisa ${FormatUtils.formatRupiah(d.remainingAmount)}"
                canvas.drawText(
                    "${d.type.label}: ${d.personName.take(24)} | Total ${FormatUtils.formatRupiah(d.totalAmount)} | $status",
                    margin + 4f,
                    y,
                    rowTextPaint
                )
                y += 15f
            }
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    /**
     * Generates a standards-compliant Office Open XML (.xlsx) workbook with 3 sheets:
     * Ringkasan, Transaksi, Rekening.
     */
    fun writeExcelXlsx(outputStream: OutputStream, bundle: ReportExportBundle) {
        val totalIncome = bundle.transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = bundle.transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val totalBalance = bundle.wallets.sumOf { it.balance }
        val walletNames = bundle.wallets.associate { it.id to it.name }

        val summaryRows = listOf(
            listOf("DompetKu - Laporan Keuangan", ""),
            listOf("Akun", bundle.profile.name),
            listOf("Periode", bundle.periodLabel),
            listOf("Tanggal Ekspor", FormatUtils.formatDateTime(System.currentTimeMillis())),
            listOf("", ""),
            listOf("Metrik", "Nilai (IDR)"),
            listOf("Total Saldo Rekening", totalBalance.toString()),
            listOf("Total Pemasukan", totalIncome.toString()),
            listOf("Total Pengeluaran", totalExpense.toString()),
            listOf("Arus Kas Bersih", (totalIncome - totalExpense).toString())
        )

        val txRows = mutableListOf(
            listOf("Tanggal", "Tipe", "Kategori", "Rekening", "Nominal (IDR)", "Biaya Admin", "Catatan")
        )
        bundle.transactions.forEach { tx ->
            val walletDesc = if (tx.type == TransactionType.TRANSFER) {
                "${walletNames[tx.walletId] ?: "-"} -> ${walletNames[tx.targetWalletId] ?: "-"}"
            } else {
                walletNames[tx.walletId] ?: "-"
            }
            txRows.add(
                listOf(
                    FormatUtils.formatDateTime(tx.timestamp),
                    tx.type.label,
                    tx.category,
                    walletDesc,
                    tx.amount.toString(),
                    tx.adminFee.toString(),
                    tx.note
                )
            )
        }

        val walletRows = mutableListOf(
            listOf("Nama Rekening", "Jenis", "Saldo (IDR)", "Catatan")
        )
        bundle.wallets.forEach { w ->
            walletRows.add(listOf(w.name, w.type.label, w.balance.toString(), w.notes))
        }

        val debtRows = mutableListOf(
            listOf("Jenis", "Nama Pihak", "Total (IDR)", "Terbayar (IDR)", "Sisa (IDR)", "Jatuh Tempo", "Status")
        )
        bundle.debts.forEach { d ->
            debtRows.add(
                listOf(
                    d.type.label,
                    d.personName,
                    d.totalAmount.toString(),
                    d.paidAmount.toString(),
                    d.remainingAmount.toString(),
                    FormatUtils.formatDate(d.dueDateMillis),
                    if (d.isSettled) "Lunas" else "Belum Lunas"
                )
            )
        }

        ZipOutputStream(outputStream).use { zip ->
            fun putEntry(name: String, xml: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            putEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/worksheets/sheet4.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>""".trimIndent()
            )

            putEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent()
            )

            putEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets>
                    <sheet name="Ringkasan" sheetId="1" r:id="rId1"/>
                    <sheet name="Transaksi" sheetId="2" r:id="rId2"/>
                    <sheet name="Rekening" sheetId="3" r:id="rId3"/>
                    <sheet name="Utang_Piutang" sheetId="4" r:id="rId4"/>
                  </sheets>
                </workbook>""".trimIndent()
            )

            putEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
                  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
                  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet4.xml"/>
                  <Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                </Relationships>""".trimIndent()
            )

            putEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <fonts count="2">
                    <font><sz val="11"/><name val="Calibri"/></font>
                    <font><b/><sz val="11"/><color rgb="FF0B3D2E"/><name val="Calibri"/></font>
                  </fonts>
                  <fills count="2">
                    <fill><patternFill patternType="none"/></fill>
                    <fill><patternFill patternType="solid"><fgColor rgb="FFE8F5EF"/></patternFill></fill>
                  </fills>
                  <borders count="1"><border/></borders>
                  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                  <cellXfs count="2">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                    <xf numFmtId="0" fontId="1" fillId="1" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
                  </cellXfs>
                </styleSheet>""".trimIndent()
            )

            putEntry("xl/worksheets/sheet1.xml", buildWorksheetXml(summaryRows))
            putEntry("xl/worksheets/sheet2.xml", buildWorksheetXml(txRows))
            putEntry("xl/worksheets/sheet3.xml", buildWorksheetXml(walletRows))
            putEntry("xl/worksheets/sheet4.xml", buildWorksheetXml(debtRows))
        }
    }

    private fun buildWorksheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIdx, cols ->
            val rNum = rowIdx + 1
            sb.append("""<row r="$rNum">""")
            cols.forEachIndexed { colIdx, value ->
                val colRef = colName(colIdx) + rNum
                val styleAttr = if (rowIdx == 0) """ s="1"""" else ""
                val numeric = value.toLongOrNull()
                if (numeric != null && rowIdx > 0) {
                    sb.append("""<c r="$colRef" t="n"><v>$numeric</v></c>""")
                } else {
                    sb.append("""<c r="$colRef" t="inlineStr"$styleAttr><is><t>${escapeXml(value)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colName(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    fun exportToCacheAndShare(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, fileName)
        FileOutputStream(outFile).use { writer(it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Bagikan Laporan DompetKu"))
        return uri
    }
}
