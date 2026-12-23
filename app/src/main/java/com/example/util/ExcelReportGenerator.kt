package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeType
import java.io.BufferedOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates native OOXML Excel (.xlsx) reports with zero external dependencies.
 * Opens seamlessly in Microsoft Excel, Google Sheets, WPS Office, and LibreOffice.
 */
object ExcelReportGenerator {

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private const val STYLE_TEXT = 0
    private const val STYLE_TITLE = 1
    private const val STYLE_SUBTITLE = 2
    private const val STYLE_META = 3
    private const val STYLE_HEADER = 4
    private const val STYLE_CELL_TEXT = 5
    private const val STYLE_CELL_TEXT_ALT = 6
    private const val STYLE_CELL_CENTER = 7
    private const val STYLE_CELL_CENTER_ALT = 8
    private const val STYLE_CELL_INT = 9
    private const val STYLE_CELL_INT_ALT = 10
    private const val STYLE_CELL_PERCENT = 11
    private const val STYLE_CELL_PERCENT_ALT = 12
    private const val STYLE_CELL_DECIMAL = 13
    private const val STYLE_CELL_DECIMAL_ALT = 14
    private const val STYLE_TOTAL_TEXT = 15
    private const val STYLE_TOTAL_INT = 16
    private const val STYLE_TOTAL_PERCENT = 17
    private const val STYLE_TOTAL_DECIMAL = 18
    private const val STYLE_CELL_DECIMAL_RED = 19
    private const val STYLE_CELL_DECIMAL_RED_ALT = 20
    private const val STYLE_TOTAL_DECIMAL_RED = 21

    fun suggestedAttendanceFileName(periodLabel: String): String {
        val clean = periodLabel.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').take(24)
        return "Laporan_Absensi_eSmapa_${clean}_${DateUtils.fileTimestamp()}.xlsx"
    }

    fun suggestedGradeFileName(
        periodLabel: String,
        scope: GradeExportScope = GradeExportScope.SEMUA,
        scopeDetail: String = ""
    ): String {
        val cleanDetail = scopeDetail.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').take(20)
        val cleanPeriod = periodLabel.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').take(18)
        val detailPart = if (cleanDetail.isNotEmpty() && scope != GradeExportScope.SEMUA) "_$cleanDetail" else ""
        return "Rekap_Penilaian_${scope.fileTag}${detailPart}_${cleanPeriod}_${DateUtils.fileTimestamp()}.xlsx"
    }

    fun exportAttendanceReport(
        context: Context,
        uri: Uri,
        payload: PdfReportPayload
    ): Result<Unit> = runCatching {
        val sheetXml = buildAttendanceSheetXml(payload)
        writeWorkbook(context, uri, sheetName = "Rekap Absensi", sheetXml = sheetXml)
    }

    fun exportGradeReport(
        context: Context,
        uri: Uri,
        payload: GradePdfReportPayload
    ): Result<Unit> = runCatching {
        val isPerStudent = payload.scope == GradeExportScope.PER_SISWA
        val sheetXml = if (isPerStudent) buildPerStudentGradeSheetXml(payload) else buildGradeSheetXml(payload)
        val sheetName = when (payload.scope) {
            GradeExportScope.PER_SISWA -> "Nilai Per Siswa"
            GradeExportScope.PER_KELAS -> "Nilai Per Kelas"
            GradeExportScope.SEMUA -> "Rekap Nilai"
        }
        writeWorkbook(context, uri, sheetName = sheetName, sheetXml = sheetXml)
    }

    private fun buildAttendanceSheetXml(payload: PdfReportPayload): String {
        val sb = StringBuilder(8192)
        val colWidths = listOf(6.0, 16.0, 30.0, 6.0, 16.0, 11.0, 10.0, 10.0, 10.0, 10.0, 12.0)

        appendSheetHeader(sb, colWidths)
        sb.appendLine("<sheetData>")

        // Title & Metadata block
        appendSingleTextRow(sb, 1, "A", payload.settings.schoolName.uppercase(Locale.getDefault()), STYLE_TITLE, 26.0)
        appendSingleTextRow(sb, 2, "A", payload.title, STYLE_SUBTITLE, 20.0)
        appendSingleTextRow(sb, 3, "A", "Periode: ${payload.periodLabel}   |   Kelas: ${payload.classLabel}", STYLE_META, 17.0)
        appendSingleTextRow(sb, 4, "A", "Mata Pelajaran: ${payload.subjectLabel}   |   Guru: ${payload.teacherLabel}", STYLE_META, 17.0)
        sb.appendLine("""<row r="5" ht="10" customHeight="1"/>""")

        // Table Header (Row 6)
        val headers = listOf("No", "NISN", "Nama Siswa", "L/P", "Kelas", "Hadir (H)", "Izin (I)", "Sakit (S)", "Alpa (A)", "Total", "% Hadir")
        sb.appendLine("""<row r="6" ht="26" customHeight="1">""")
        headers.forEachIndexed { idx, title ->
            sb.appendLine(inlineStrCell(cellRef(idx, 6), title, STYLE_HEADER))
        }
        sb.appendLine("</row>")

        // Student rows
        var rowIndex = 7
        payload.rows.forEachIndexed { index, row ->
            val alt = index % 2 == 1
            val sText = if (alt) STYLE_CELL_TEXT_ALT else STYLE_CELL_TEXT
            val sCenter = if (alt) STYLE_CELL_CENTER_ALT else STYLE_CELL_CENTER
            val sInt = if (alt) STYLE_CELL_INT_ALT else STYLE_CELL_INT
            val sPct = if (alt) STYLE_CELL_PERCENT_ALT else STYLE_CELL_PERCENT

            sb.appendLine("""<row r="$rowIndex" ht="20" customHeight="1">""")
            sb.appendLine(numberCell(cellRef(0, rowIndex), (index + 1).toDouble(), sInt, isInt = true))
            sb.appendLine(inlineStrCell(cellRef(1, rowIndex), row.nisn, sCenter))
            sb.appendLine(inlineStrCell(cellRef(2, rowIndex), row.fullName, sText))
            sb.appendLine(inlineStrCell(cellRef(3, rowIndex), row.gender, sCenter))
            sb.appendLine(inlineStrCell(cellRef(4, rowIndex), row.className, sCenter))
            sb.appendLine(numberCell(cellRef(5, rowIndex), row.hadir.toDouble(), sInt, isInt = true))
            sb.appendLine(numberCell(cellRef(6, rowIndex), row.izin.toDouble(), sInt, isInt = true))
            sb.appendLine(numberCell(cellRef(7, rowIndex), row.sakit.toDouble(), sInt, isInt = true))
            sb.appendLine(numberCell(cellRef(8, rowIndex), row.alpa.toDouble(), sInt, isInt = true))
            sb.appendLine(numberCell(cellRef(9, rowIndex), row.total.toDouble(), sInt, isInt = true))
            sb.appendLine(numberCell(cellRef(10, rowIndex), (row.percentage / 100f).toDouble(), sPct, isInt = false))
            sb.appendLine("</row>")
            rowIndex++
        }

        // Summary / Total Row
        sb.appendLine("""<row r="$rowIndex" ht="23" customHeight="1">""")
        for (c in 0..4) {
            val label = if (c == 0) "TOTAL KESELURUHAN" else ""
            sb.appendLine(inlineStrCell(cellRef(c, rowIndex), label, STYLE_TOTAL_TEXT))
        }
        sb.appendLine(numberCell(cellRef(5, rowIndex), payload.summary.hadir.toDouble(), STYLE_TOTAL_INT, isInt = true))
        sb.appendLine(numberCell(cellRef(6, rowIndex), payload.summary.izin.toDouble(), STYLE_TOTAL_INT, isInt = true))
        sb.appendLine(numberCell(cellRef(7, rowIndex), payload.summary.sakit.toDouble(), STYLE_TOTAL_INT, isInt = true))
        sb.appendLine(numberCell(cellRef(8, rowIndex), payload.summary.alpa.toDouble(), STYLE_TOTAL_INT, isInt = true))
        sb.appendLine(numberCell(cellRef(9, rowIndex), payload.summary.total.toDouble(), STYLE_TOTAL_INT, isInt = true))
        sb.appendLine(numberCell(cellRef(10, rowIndex), (payload.summary.percentage / 100f).toDouble(), STYLE_TOTAL_PERCENT, isInt = false))
        sb.appendLine("</row>")

        // Footer note
        val noteRow = rowIndex + 2
        appendSingleTextRow(
            sb,
            noteRow,
            "A",
            "Dicetak melalui aplikasi e-Smapa pada ${DateUtils.formatTimestamp()}",
            STYLE_META,
            16.0
        )

        sb.appendLine("</sheetData>")

        // Merge title/metadata rows & total label
        sb.appendLine("""<mergeCells count="6">""")
        sb.appendLine("""<mergeCell ref="A1:K1"/>""")
        sb.appendLine("""<mergeCell ref="A2:K2"/>""")
        sb.appendLine("""<mergeCell ref="A3:K3"/>""")
        sb.appendLine("""<mergeCell ref="A4:K4"/>""")
        sb.appendLine("""<mergeCell ref="A$rowIndex:E$rowIndex"/>""")
        sb.appendLine("""<mergeCell ref="A$noteRow:K$noteRow"/>""")
        sb.appendLine("</mergeCells>")

        sb.appendLine("""<pageMargins left="0.5" right="0.5" top="0.5" bottom="0.5" header="0.3" footer="0.3"/>""")
        sb.appendLine("""<pageSetup orientation="landscape" paperSize="9" fitToWidth="1" fitToHeight="0"/>""")
        sb.appendLine("</worksheet>")
        return sb.toString()
    }

    private fun buildGradeSheetXml(payload: GradePdfReportPayload): String {
        val sb = StringBuilder(8192)
        val colWidths = listOf(6.0, 16.0, 32.0, 6.0, 16.0, 15.0, 13.0, 13.0, 14.0)

        appendSheetHeader(sb, colWidths)
        sb.appendLine("<sheetData>")

        // Title & Metadata block
        appendSingleTextRow(sb, 1, "A", payload.settings.schoolName.uppercase(Locale.getDefault()), STYLE_TITLE, 26.0)
        appendSingleTextRow(sb, 2, "A", payload.title, STYLE_SUBTITLE, 20.0)
        appendSingleTextRow(sb, 3, "A", "Periode: ${payload.periodLabel}   |   Jenis: ${payload.typeFilterLabel}", STYLE_META, 17.0)
        appendSingleTextRow(sb, 4, "A", "Kelas: ${payload.classLabel}   |   Mapel: ${payload.subjectLabel}   |   Guru: ${payload.teacherLabel}", STYLE_META, 17.0)
        sb.appendLine("""<row r="5" ht="10" customHeight="1"/>""")

        // Table Header (Row 6)
        val headers = listOf("No", "NISN", "Nama Siswa", "L/P", "Kelas", "Rata Tugas (T)", "Rata UH", "Rata Ujian", "Nilai Akhir")
        sb.appendLine("""<row r="6" ht="26" customHeight="1">""")
        headers.forEachIndexed { idx, title ->
            sb.appendLine(inlineStrCell(cellRef(idx, 6), title, STYLE_HEADER))
        }
        sb.appendLine("</row>")

        // Student rows
        var rowIndex = 7
        payload.rows.forEachIndexed { index, row ->
            val alt = index % 2 == 1
            val sText = if (alt) STYLE_CELL_TEXT_ALT else STYLE_CELL_TEXT
            val sCenter = if (alt) STYLE_CELL_CENTER_ALT else STYLE_CELL_CENTER
            val sInt = if (alt) STYLE_CELL_INT_ALT else STYLE_CELL_INT
            val sDec = if (alt) STYLE_CELL_DECIMAL_ALT else STYLE_CELL_DECIMAL

            sb.appendLine("""<row r="$rowIndex" ht="20" customHeight="1">""")
            sb.appendLine(numberCell(cellRef(0, rowIndex), (index + 1).toDouble(), sInt, isInt = true))
            sb.appendLine(inlineStrCell(cellRef(1, rowIndex), row.nisn, sCenter))
            sb.appendLine(inlineStrCell(cellRef(2, rowIndex), row.fullName, sText))
            sb.appendLine(inlineStrCell(cellRef(3, rowIndex), row.gender, sCenter))
            sb.appendLine(inlineStrCell(cellRef(4, rowIndex), row.className, sCenter))
            appendOptionalDecimalCell(sb, cellRef(5, rowIndex), row.avgTugas, sDec, sCenter)
            appendOptionalDecimalCell(sb, cellRef(6, rowIndex), row.avgUH, sDec, sCenter)
            appendOptionalDecimalCell(sb, cellRef(7, rowIndex), row.avgUjian, sDec, sCenter)
            val rowFinalScore = row.finalScore
            val finalStyle = if (rowFinalScore != null && rowFinalScore < 78.0) {
                if (alt) STYLE_CELL_DECIMAL_RED_ALT else STYLE_CELL_DECIMAL_RED
            } else {
                sDec
            }
            appendOptionalDecimalCell(sb, cellRef(8, rowIndex), rowFinalScore, finalStyle, sCenter)
            sb.appendLine("</row>")
            rowIndex++
        }

        // Summary / Average Row
        sb.appendLine("""<row r="$rowIndex" ht="23" customHeight="1">""")
        for (c in 0..4) {
            val label = if (c == 0) "RATA-RATA KESELURUHAN" else ""
            sb.appendLine(inlineStrCell(cellRef(c, rowIndex), label, STYLE_TOTAL_TEXT))
        }
        appendOptionalDecimalCell(sb, cellRef(5, rowIndex), payload.summary.avgTugas, STYLE_TOTAL_DECIMAL, STYLE_TOTAL_TEXT)
        appendOptionalDecimalCell(sb, cellRef(6, rowIndex), payload.summary.avgUH, STYLE_TOTAL_DECIMAL, STYLE_TOTAL_TEXT)
        appendOptionalDecimalCell(sb, cellRef(7, rowIndex), payload.summary.avgUjian, STYLE_TOTAL_DECIMAL, STYLE_TOTAL_TEXT)
        val overallAvg = payload.summary.avgOverall
        val totalFinalStyle = if (overallAvg != null && overallAvg < 78.0) {
            STYLE_TOTAL_DECIMAL_RED
        } else {
            STYLE_TOTAL_DECIMAL
        }
        appendOptionalDecimalCell(sb, cellRef(8, rowIndex), overallAvg, totalFinalStyle, STYLE_TOTAL_TEXT)
        sb.appendLine("</row>")

        // Footer note
        val noteRow = rowIndex + 2
        appendSingleTextRow(
            sb,
            noteRow,
            "A",
            "Dicetak melalui aplikasi e-Smapa pada ${DateUtils.formatTimestamp()}",
            STYLE_META,
            16.0
        )

        sb.appendLine("</sheetData>")

        sb.appendLine("""<mergeCells count="6">""")
        sb.appendLine("""<mergeCell ref="A1:I1"/>""")
        sb.appendLine("""<mergeCell ref="A2:I2"/>""")
        sb.appendLine("""<mergeCell ref="A3:I3"/>""")
        sb.appendLine("""<mergeCell ref="A4:I4"/>""")
        sb.appendLine("""<mergeCell ref="A$rowIndex:E$rowIndex"/>""")
        sb.appendLine("""<mergeCell ref="A$noteRow:I$noteRow"/>""")
        sb.appendLine("</mergeCells>")

        sb.appendLine("""<pageMargins left="0.5" right="0.5" top="0.5" bottom="0.5" header="0.3" footer="0.3"/>""")
        sb.appendLine("""<pageSetup orientation="landscape" paperSize="9" fitToWidth="1" fitToHeight="0"/>""")
        sb.appendLine("</worksheet>")
        return sb.toString()
    }

    private fun buildPerStudentGradeSheetXml(payload: GradePdfReportPayload): String {
        val sb = StringBuilder(8192)
        val colWidths = listOf(6.0, 15.0, 10.0, 24.0, 24.0, 22.0, 12.0, 26.0)

        appendSheetHeader(sb, colWidths)
        sb.appendLine("<sheetData>")

        appendSingleTextRow(sb, 1, "A", payload.settings.schoolName.uppercase(Locale.getDefault()), STYLE_TITLE, 26.0)
        appendSingleTextRow(sb, 2, "A", payload.title, STYLE_SUBTITLE, 20.0)
        appendSingleTextRow(sb, 3, "A", "Siswa: ${payload.studentLabel}   |   Kelas: ${payload.classLabel}", STYLE_META, 17.0)
        appendSingleTextRow(sb, 4, "A", "Periode: ${payload.periodLabel}   |   Jenis: ${payload.typeFilterLabel}", STYLE_META, 17.0)
        sb.appendLine("""<row r="5" ht="10" customHeight="1"/>""")

        val headers = listOf("No", "Tanggal", "Kode", "Nama Penilaian", "Mata Pelajaran", "Guru", "Nilai", "Catatan")
        sb.appendLine("""<row r="6" ht="26" customHeight="1">""")
        headers.forEachIndexed { idx, title ->
            sb.appendLine(inlineStrCell(cellRef(idx, 6), title, STYLE_HEADER))
        }
        sb.appendLine("</row>")

        val sorted = payload.detailRecords.sortedWith(
            compareByDescending<GradeDetailRecord> { it.date }.thenBy { it.type }.thenBy { it.title }
        )

        var rowIndex = 7
        sorted.forEachIndexed { index, rec ->
            val alt = index % 2 == 1
            val sText = if (alt) STYLE_CELL_TEXT_ALT else STYLE_CELL_TEXT
            val sCenter = if (alt) STYLE_CELL_CENTER_ALT else STYLE_CELL_CENTER
            val sInt = if (alt) STYLE_CELL_INT_ALT else STYLE_CELL_INT
            val sDec = if (rec.score < 78.0) {
                if (alt) STYLE_CELL_DECIMAL_RED_ALT else STYLE_CELL_DECIMAL_RED
            } else {
                if (alt) STYLE_CELL_DECIMAL_ALT else STYLE_CELL_DECIMAL
            }

            sb.appendLine("""<row r="$rowIndex" ht="20" customHeight="1">""")
            sb.appendLine(numberCell(cellRef(0, rowIndex), (index + 1).toDouble(), sInt, isInt = true))
            sb.appendLine(inlineStrCell(cellRef(1, rowIndex), DateUtils.isoToDisplayShort(rec.date), sCenter))
            sb.appendLine(inlineStrCell(cellRef(2, rowIndex), GradeType.fromNameOrCode(rec.type).code, sCenter))
            sb.appendLine(inlineStrCell(cellRef(3, rowIndex), rec.title, sText))
            sb.appendLine(inlineStrCell(cellRef(4, rowIndex), rec.subjectName, sText))
            sb.appendLine(inlineStrCell(cellRef(5, rowIndex), rec.teacherName, sText))
            sb.appendLine(numberCell(cellRef(6, rowIndex), rec.score, sDec, isInt = false))
            sb.appendLine(inlineStrCell(cellRef(7, rowIndex), rec.note.ifBlank { "-" }, sText))
            sb.appendLine("</row>")
            rowIndex++
        }

        // Summary Row for Per Siswa
        val avgOverall = payload.summary.avgOverall
        val totalFinalStyle = if (avgOverall != null && avgOverall < 78.0) STYLE_TOTAL_DECIMAL_RED else STYLE_TOTAL_DECIMAL
        sb.appendLine("""<row r="$rowIndex" ht="23" customHeight="1">""")
        for (c in 0..5) {
            val label = if (c == 0) "RATA-RATA NILAI AKHIR" else ""
            sb.appendLine(inlineStrCell(cellRef(c, rowIndex), label, STYLE_TOTAL_TEXT))
        }
        appendOptionalDecimalCell(sb, cellRef(6, rowIndex), avgOverall, totalFinalStyle, STYLE_TOTAL_TEXT)
        val statusText = when {
            avgOverall == null -> "-"
            avgOverall < 78.0 -> "Di bawah 78"
            else -> "Tuntas"
        }
        sb.appendLine(inlineStrCell(cellRef(7, rowIndex), statusText, STYLE_TOTAL_TEXT))
        sb.appendLine("</row>")

        val noteRow = rowIndex + 2
        appendSingleTextRow(
            sb,
            noteRow,
            "A",
            "Dicetak melalui aplikasi e-Smapa pada ${DateUtils.formatTimestamp()}",
            STYLE_META,
            16.0
        )

        sb.appendLine("</sheetData>")

        sb.appendLine("""<mergeCells count="6">""")
        sb.appendLine("""<mergeCell ref="A1:H1"/>""")
        sb.appendLine("""<mergeCell ref="A2:H2"/>""")
        sb.appendLine("""<mergeCell ref="A3:H3"/>""")
        sb.appendLine("""<mergeCell ref="A4:H4"/>""")
        sb.appendLine("""<mergeCell ref="A$rowIndex:F$rowIndex"/>""")
        sb.appendLine("""<mergeCell ref="A$noteRow:H$noteRow"/>""")
        sb.appendLine("</mergeCells>")

        sb.appendLine("""<pageMargins left="0.5" right="0.5" top="0.5" bottom="0.5" header="0.3" footer="0.3"/>""")
        sb.appendLine("""<pageSetup orientation="landscape" paperSize="9" fitToWidth="1" fitToHeight="0"/>""")
        sb.appendLine("</worksheet>")
        return sb.toString()
    }

    private fun appendSheetHeader(sb: StringBuilder, colWidths: List<Double>) {
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.appendLine("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        sb.appendLine("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="6" topLeftCell="A7" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        sb.appendLine("<cols>")
        colWidths.forEachIndexed { idx, width ->
            val col = idx + 1
            sb.appendLine(String.format(Locale.US, """<col min="%d" max="%d" width="%.1f" customWidth="1"/>""", col, col, width))
        }
        sb.appendLine("</cols>")
    }

    private fun appendSingleTextRow(
        sb: StringBuilder,
        rowNum: Int,
        colLetter: String,
        text: String,
        styleId: Int,
        height: Double
    ) {
        sb.appendLine(String.format(Locale.US, """<row r="%d" ht="%.1f" customHeight="1">""", rowNum, height))
        sb.appendLine(inlineStrCell("$colLetter$rowNum", text, styleId))
        sb.appendLine("</row>")
    }

    private fun appendOptionalDecimalCell(
        sb: StringBuilder,
        ref: String,
        value: Double?,
        decimalStyle: Int,
        dashStyle: Int
    ) {
        if (value != null && !value.isNaN() && !value.isInfinite()) {
            sb.appendLine(numberCell(ref, value, decimalStyle, isInt = false))
        } else {
            sb.appendLine(inlineStrCell(ref, "-", dashStyle))
        }
    }

    private fun inlineStrCell(ref: String, value: String, styleId: Int): String {
        val escaped = escapeXml(value)
        return """<c r="$ref" s="$styleId" t="inlineStr"><is><t xml:space="preserve">$escaped</t></is></c>"""
    }

    private fun numberCell(ref: String, value: Double, styleId: Int, isInt: Boolean): String {
        val formatted = if (isInt) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value)
        }
        return """<c r="$ref" s="$styleId" t="n"><v>$formatted</v></c>"""
    }

    private fun cellRef(colIndexZeroBased: Int, rowOneBased: Int): String {
        var n = colIndexZeroBased
        val col = StringBuilder()
        while (n >= 0) {
            col.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return col.reverse().toString() + rowOneBased
    }

    private fun escapeXml(input: String): String {
        val out = StringBuilder(input.length + 8)
        for (ch in input) {
            when (ch) {
                '&' -> out.append("&amp;")
                '<' -> out.append("&lt;")
                '>' -> out.append("&gt;")
                '"' -> out.append("&quot;")
                '\'' -> out.append("&apos;")
                '\t', '\n', '\r' -> out.append(ch)
                else -> if (ch.code >= 0x20) out.append(ch)
            }
        }
        return out.toString()
    }

    private fun writeWorkbook(
        context: Context,
        uri: Uri,
        sheetName: String,
        sheetXml: String
    ) {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi tujuan untuk menyimpan file Excel.")

        stream.use { rawOut ->
            ZipOutputStream(BufferedOutputStream(rawOut)).use { zip ->
                writeEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
                writeEntry(zip, "_rels/.rels", ROOT_RELS_XML)
                writeEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheetName))
                writeEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
                writeEntry(zip, "xl/styles.xml", STYLES_XML)
                writeEntry(zip, "xl/worksheets/sheet1.xml", sheetXml)
            }
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        val entry = ZipEntry(name)
        zip.putNextEntry(entry)
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildWorkbookXml(sheetName: String): String {
        val safeName = escapeXml(sheetName.take(31))
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeName" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="0.0%"/>
    <numFmt numFmtId="165" formatCode="0.0"/>
  </numFmts>
  <fonts count="6">
    <font><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FF0D356A"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
    <font><sz val="10"/><color rgb="FF475569"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFDC2626"/><name val="Calibri"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF154D96"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF3F6FB"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE2ECF8"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="22">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="1" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="1" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="3" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="1" fontId="3" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="3" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="3" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="5" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="5" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="5" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""
}
