package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a native Microsoft Excel (.xlsx) OOXML workbook with right-to-left (RTL)
 * Arabic worksheets, styled emerald headers, formatted numbers, a dynamic SUM row,
 * and a dedicated Summary sheet. Zero external library bloat.
 */
object ExcelExporter {

    private const val XLSX_MIME =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    suspend fun exportExpensesToXlsx(
        context: Context,
        workspaceName: String,
        exportedBy: String,
        expenses: List<Expense>,
        filterSummary: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val file = File(exportDir, "wakili_expenses_$stamp.xlsx")

            val generatedAt =
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

            val sheet1Xml = buildExpensesSheetXml(expenses)
            val sheet2Xml = buildSummarySheetXml(
                workspaceName = workspaceName,
                exportedBy = exportedBy,
                generatedAt = generatedAt,
                filterSummary = filterSummary,
                expenses = expenses
            )

            FileOutputStream(file).use { fos ->
                ZipOutputStream(fos).use { zip ->
                    writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
                    writeZipEntry(zip, "_rels/.rels", rootRelsXml())
                    writeZipEntry(zip, "xl/workbook.xml", workbookXml())
                    writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
                    writeZipEntry(zip, "xl/styles.xml", stylesXml())
                    writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheet1Xml)
                    writeZipEntry(zip, "xl/worksheets/sheet2.xml", sheet2Xml)
                }
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareXlsxFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = XLSX_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "تقرير المصاريف التفصيلي - وكيلي")
            putExtra(Intent.EXTRA_TEXT, "مرفق شيت إكسيل تفصيلي بجميع المصاريف المسجلة.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "مشاركة أو حفظ ملف إكسيل (.xlsx)")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun xmlEscape(value: String): String {
        val sanitized = value.replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
        return sanitized
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun inlineStrCell(ref: String, text: String, styleIndex: Int): String =
        "<c r=\"$ref\" t=\"inlineStr\" s=\"$styleIndex\"><is><t xml:space=\"preserve\">${xmlEscape(text)}</t></is></c>"

    private fun numCell(ref: String, number: Double, styleIndex: Int): String =
        "<c r=\"$ref\" s=\"$styleIndex\"><v>${String.format(Locale.US, "%.2f", number)}</v></c>"

    private fun formulaCell(ref: String, formula: String, styleIndex: Int): String =
        "<c r=\"$ref\" s=\"$styleIndex\"><f>$formula</f></c>"

    private fun buildExpensesSheetXml(expenses: List<Expense>): String {
        val headers = listOf(
            "م",
            "تاريخ التنفيذ",
            "بيان المصروف",
            "المبلغ",
            "العملة",
            "نوعية الأعمال",
            "المشروع / العقار",
            "الجهة / الموكّل",
            "طريقة الدفع",
            "المسجّل بواسطة",
            "التفاصيل والملاحظات"
        )
        val colWidths = listOf(6, 15, 28, 16, 10, 20, 22, 22, 16, 18, 38)

        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetViews><sheetView rightToLeft=\"1\" workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
        sb.append("<cols>")
        colWidths.forEachIndexed { idx, width ->
            val colNum = idx + 1
            sb.append("<col min=\"$colNum\" max=\"$colNum\" width=\"$width\" customWidth=\"1\"/>")
        }
        sb.append("</cols>")
        sb.append("<sheetData>")

        // Header Row (row 1)
        sb.append("<row r=\"1\" ht=\"28\" customHeight=\"1\">")
        headers.forEachIndexed { idx, header ->
            val col = ('A' + idx).toString()
            sb.append(inlineStrCell("${col}1", header, 1))
        }
        sb.append("</row>")

        // Data Rows
        expenses.forEachIndexed { i, exp ->
            val rowNum = i + 2
            val isAlt = i % 2 == 1
            val textStyle = if (isAlt) 3 else 2
            val numStyle = if (isAlt) 5 else 4
            sb.append("<row r=\"$rowNum\" ht=\"22\" customHeight=\"1\">")
            sb.append("<c r=\"A$rowNum\" s=\"$textStyle\"><v>${i + 1}</v></c>")
            val dateKey = exp.executionDateKey.ifBlank {
                if (exp.executionDateMillis > 0L) {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(exp.executionDateMillis))
                } else "-"
            }
            sb.append(inlineStrCell("B$rowNum", dateKey, textStyle))
            sb.append(inlineStrCell("C$rowNum", exp.title, textStyle))
            sb.append(numCell("D$rowNum", exp.amount, numStyle))
            sb.append(inlineStrCell("E$rowNum", exp.currencyEnum().arabicName, textStyle))
            sb.append(inlineStrCell("F$rowNum", exp.categoryEnum().arabicLabel, textStyle))
            sb.append(inlineStrCell("G$rowNum", exp.projectName.ifBlank { "-" }, textStyle))
            sb.append(inlineStrCell("H$rowNum", exp.beneficiary.ifBlank { "-" }, textStyle))
            sb.append(inlineStrCell("I$rowNum", exp.paymentEnum().arabicLabel, textStyle))
            sb.append(inlineStrCell("J$rowNum", exp.authorName, textStyle))
            sb.append(inlineStrCell("K$rowNum", exp.notes.ifBlank { "-" }, textStyle))
            sb.append("</row>")
        }

        // Totals Row
        val totalRow = expenses.size + 2
        sb.append("<row r=\"$totalRow\" ht=\"26\" customHeight=\"1\">")
        sb.append(inlineStrCell("A$totalRow", "", 6))
        sb.append(inlineStrCell("B$totalRow", "الإجمالي", 6))
        sb.append(inlineStrCell("C$totalRow", "عدد العمليات: ${expenses.size}", 6))
        if (expenses.isNotEmpty()) {
            sb.append(formulaCell("D$totalRow", "SUM(D2:D${totalRow - 1})", 7))
        } else {
            sb.append(numCell("D$totalRow", 0.0, 7))
        }
        val currencies = expenses.map { it.currency }.distinct()
        val currencyNote = if (currencies.size == 1) CurrencyOption.fromCode(currencies.first()).arabicName else "عملات متعددة"
        sb.append(inlineStrCell("E$totalRow", currencyNote, 6))
        for (c in 'F'..'K') {
            sb.append(inlineStrCell("$c$totalRow", "", 6))
        }
        sb.append("</row>")

        sb.append("</sheetData>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun buildSummarySheetXml(
        workspaceName: String,
        exportedBy: String,
        generatedAt: String,
        filterSummary: String,
        expenses: List<Expense>
    ): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetViews><sheetView rightToLeft=\"1\" workbookViewId=\"0\"/></sheetViews>")
        sb.append("<cols>")
        sb.append("<col min=\"1\" max=\"1\" width=\"28\" customWidth=\"1\"/>")
        sb.append("<col min=\"2\" max=\"2\" width=\"22\" customWidth=\"1\"/>")
        sb.append("<col min=\"3\" max=\"3\" width=\"16\" customWidth=\"1\"/>")
        sb.append("<col min=\"4\" max=\"4\" width=\"16\" customWidth=\"1\"/>")
        sb.append("</cols>")
        sb.append("<sheetData>")

        var r = 1
        fun addMetaRow(label: String, value: String) {
            sb.append("<row r=\"$r\" ht=\"22\" customHeight=\"1\">")
            sb.append(inlineStrCell("A$r", label, 1))
            sb.append(inlineStrCell("B$r", value, 2))
            sb.append("</row>")
            r++
        }

        addMetaRow("اسم السجل / مساحة العمل", workspaceName)
        addMetaRow("تم التصدير بواسطة", exportedBy)
        addMetaRow("تاريخ التصدير", generatedAt)
        addMetaRow("نطاق الفلتر", filterSummary)
        addMetaRow("إجمالي عدد المصاريف", expenses.size.toString())

        r++ // Blank spacer
        sb.append("<row r=\"$r\" ht=\"26\" customHeight=\"1\">")
        sb.append(inlineStrCell("A$r", "الملخص حسب نوعية الأعمال", 1))
        sb.append(inlineStrCell("B$r", "إجمالي المبلغ", 1))
        sb.append(inlineStrCell("C$r", "العملة", 1))
        sb.append(inlineStrCell("D$r", "عدد العمليات", 1))
        sb.append("</row>")
        r++

        val byCatCurrency = expenses.groupBy { it.categoryEnum() to it.currencyEnum() }
        if (byCatCurrency.isEmpty()) {
            sb.append("<row r=\"$r\" ht=\"22\" customHeight=\"1\">")
            sb.append(inlineStrCell("A$r", "لا توجد مصاريف", 2))
            sb.append(numCell("B$r", 0.0, 4))
            sb.append(inlineStrCell("C$r", "-", 2))
            sb.append("<c r=\"D$r\" s=\"2\"><v>0</v></c>")
            sb.append("</row>")
            r++
        } else {
            byCatCurrency.entries
                .sortedByDescending { it.value.sumOf { e -> e.amount } }
                .forEachIndexed { idx, (key, list) ->
                    val (cat, curr) = key
                    val tStyle = if (idx % 2 == 1) 3 else 2
                    val nStyle = if (idx % 2 == 1) 5 else 4
                    sb.append("<row r=\"$r\" ht=\"22\" customHeight=\"1\">")
                    sb.append(inlineStrCell("A$r", cat.arabicLabel, tStyle))
                    sb.append(numCell("B$r", list.sumOf { it.amount }, nStyle))
                    sb.append(inlineStrCell("C$r", curr.arabicName, tStyle))
                    sb.append("<c r=\"D$r\" s=\"$tStyle\"><v>${list.size}</v></c>")
                    sb.append("</row>")
                    r++
                }
        }

        r++
        sb.append("<row r=\"$r\" ht=\"26\" customHeight=\"1\">")
        sb.append(inlineStrCell("A$r", "الملخص حسب المشروع / العقار", 1))
        sb.append(inlineStrCell("B$r", "إجمالي المبلغ", 1))
        sb.append(inlineStrCell("C$r", "العملة", 1))
        sb.append(inlineStrCell("D$r", "عدد العمليات", 1))
        sb.append("</row>")
        r++

        val byProject = expenses.groupBy { (it.projectName.ifBlank { "غير محدد" }) to it.currencyEnum() }
        if (byProject.isEmpty()) {
            sb.append("<row r=\"$r\" ht=\"22\" customHeight=\"1\">")
            sb.append(inlineStrCell("A$r", "لا توجد مصاريف", 2))
            sb.append(numCell("B$r", 0.0, 4))
            sb.append(inlineStrCell("C$r", "-", 2))
            sb.append("<c r=\"D$r\" s=\"2\"><v>0</v></c>")
            sb.append("</row>")
        } else {
            byProject.entries
                .sortedByDescending { it.value.sumOf { e -> e.amount } }
                .forEachIndexed { idx, (key, list) ->
                    val (proj, curr) = key
                    val tStyle = if (idx % 2 == 1) 3 else 2
                    val nStyle = if (idx % 2 == 1) 5 else 4
                    sb.append("<row r=\"$r\" ht=\"22\" customHeight=\"1\">")
                    sb.append(inlineStrCell("A$r", proj, tStyle))
                    sb.append(numCell("B$r", list.sumOf { it.amount }, nStyle))
                    sb.append(inlineStrCell("C$r", curr.arabicName, tStyle))
                    sb.append("<c r=\"D$r\" s=\"$tStyle\"><v>${list.size}</v></c>")
                    sb.append("</row>")
                    r++
                }
        }

        sb.append("</sheetData>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="المصاريف التفصيلية" sheetId="1" r:id="rId1"/>
            <sheet name="ملخص التقرير" sheetId="2" r:id="rId2"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
          <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    // Styles index map:
    // 0 = default
    // 1 = Header (deep emerald fill #0F4C4C, bold white font)
    // 2 = Data text (white)
    // 3 = Data text (alt soft sage #F2F7F6)
    // 4 = Data number #,##0.00 (white)
    // 5 = Data number #,##0.00 (alt soft sage #F2F7F6)
    // 6 = Total row text (soft sage fill #D6ECE9, bold emerald)
    // 7 = Total row number #,##0.00 (soft sage fill #D6ECE9, bold emerald)
    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <numFmts count="1">
            <numFmt numFmtId="164" formatCode="#,##0.00"/>
          </numFmts>
          <fonts count="3">
            <font><sz val="11"/><name val="Arial"/><color rgb="FF162120"/></font>
            <font><b/><sz val="11"/><name val="Arial"/><color rgb="FFFFFFFF"/></font>
            <font><b/><sz val="11"/><name val="Arial"/><color rgb="FF062828"/></font>
          </fonts>
          <fills count="5">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF0F4C4C"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFF2F7F6"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFD6ECE9"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border>
              <left style="thin"><color rgb="FFD2DDD9"/></left>
              <right style="thin"><color rgb="FFD2DDD9"/></right>
              <top style="thin"><color rgb="FFD2DDD9"/></top>
              <bottom style="thin"><color rgb="FFD2DDD9"/></bottom>
              <diagonal/>
            </border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="8">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center" wrapText="1"/>
            </xf>
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1">
              <alignment horizontal="right" vertical="center" wrapText="1"/>
            </xf>
            <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="right" vertical="center" wrapText="1"/>
            </xf>
            <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
            <xf numFmtId="164" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFill="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
            <xf numFmtId="0" fontId="2" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
            <xf numFmtId="164" fontId="2" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
          </cellXfs>
        </styleSheet>
    """.trimIndent()
}
