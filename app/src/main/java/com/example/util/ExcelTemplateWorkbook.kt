package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ExcelSheetRow(
    val rowNumber: Int,
    val cells: List<String>
)

/**
 * Zero-dependency pure-Kotlin OOXML Excel (.xlsx) template generator and reader.
 * Exports neat, bordered, ready-to-fill tables for Microsoft Excel, Google Sheets,
 * WPS Office, and LibreOffice, and reads uploaded .xlsx workbooks back cleanly.
 */
object ExcelTemplateWorkbook {

    private const val STYLE_DEFAULT = 0
    private const val STYLE_TITLE = 1
    private const val STYLE_SUBTITLE = 2
    private const val STYLE_META = 3
    private const val STYLE_HEADER = 4
    private const val STYLE_CELL_TEXT = 5
    private const val STYLE_CELL_TEXT_ALT = 6
    private const val STYLE_CELL_CENTER = 7
    private const val STYLE_CELL_CENTER_ALT = 8
    private const val STYLE_CELL_NISN = 9
    private const val STYLE_CELL_NISN_ALT = 10
    private const val STYLE_CELL_INPUT_TEXT = 11
    private const val STYLE_CELL_INPUT_CENTER = 12
    private const val STYLE_CELL_INPUT_NUM = 13
    private const val STYLE_GROUP_TUGAS = 14
    private const val STYLE_GROUP_UH = 15
    private const val STYLE_GROUP_UJIAN = 16
    private const val STYLE_GROUP_NOTE = 17
    private const val STYLE_INPUT_TUGAS_TEXT = 18
    private const val STYLE_INPUT_TUGAS_NUM = 19
    private const val STYLE_INPUT_UH_TEXT = 20
    private const val STYLE_INPUT_UH_NUM = 21
    private const val STYLE_INPUT_UJIAN_TEXT = 22
    private const val STYLE_INPUT_UJIAN_NUM = 23

    private const val BLANK_EXTRA_ROWS_WITH_EXISTING = 10
    private const val BLANK_ROWS_EMPTY_TEMPLATE = 25

    fun exportStudentTemplateXlsx(
        context: Context,
        uri: Uri,
        classes: List<SchoolClassEntity>,
        existingStudents: List<StudentEntity>,
        includeExisting: Boolean
    ): Result<Int> = runCatching {
        val classMap = classes.associateBy { it.id }
        val sortedStudents = if (includeExisting && existingStudents.isNotEmpty()) {
            existingStudents.sortedWith(
                compareBy({ classMap[it.classId]?.name.orEmpty() }, { it.fullName })
            )
        } else {
            emptyList()
        }

        val colWidths = listOf(6.0, 18.0, 32.0, 8.0, 15.0, 10.0, 18.0, 26.0)
        val headers = listOf(
            "No",
            "NISN / NIS",
            "Nama Lengkap",
            "L/P",
            "Kelas",
            "Tingkat",
            "Jurusan",
            "Wali Kelas"
        )

        val sb = StringBuilder(16384)
        appendWorksheetStart(sb, colWidths, freezeHeaderRow = 4, lastColLetter = "H")
        sb.appendLine("<sheetData>")

        // Title & instruction block
        appendMergedBannerRow(sb, 1, "TEMPLATE DAFTAR SISWA — e-Smapa", STYLE_TITLE, 26.0)
        appendMergedBannerRow(
            sb,
            2,
            "Petunjuk: Isi manual pada tabel di bawah (L/P = L atau P). Kelas yang belum ada dibuat otomatis saat diunggah kembali. NISN disimpan sebagai teks agar angka 0 di depan tidak hilang.",
            STYLE_META,
            20.0
        )
        sb.appendLine("""<row r="3" ht="8" customHeight="1"/>""")

        // Header Row (Row 4)
        sb.appendLine("""<row r="4" ht="28" customHeight="1">""")
        headers.forEachIndexed { idx, label ->
            sb.appendLine(inlineStrCell(cellRef(idx, 4), label, STYLE_HEADER))
        }
        sb.appendLine("</row>")

        var rowNum = 5
        var number = 1
        val exportedCount: Int

        if (sortedStudents.isNotEmpty()) {
            sortedStudents.forEachIndexed { idx, student ->
                val cls = classMap[student.classId]
                val alt = idx % 2 == 1
                val sText = if (alt) STYLE_CELL_TEXT_ALT else STYLE_CELL_TEXT
                val sCenter = if (alt) STYLE_CELL_CENTER_ALT else STYLE_CELL_CENTER
                val sNisn = if (alt) STYLE_CELL_NISN_ALT else STYLE_CELL_NISN

                sb.appendLine("""<row r="$rowNum" ht="22" customHeight="1">""")
                sb.appendLine(numberCell(cellRef(0, rowNum), number.toDouble(), sCenter))
                sb.appendLine(inlineStrCell(cellRef(1, rowNum), student.nisn, sNisn))
                sb.appendLine(inlineStrCell(cellRef(2, rowNum), student.fullName, sText))
                sb.appendLine(inlineStrCell(cellRef(3, rowNum), student.gender, sCenter))
                sb.appendLine(inlineStrCell(cellRef(4, rowNum), cls?.name ?: "X-E.1", sCenter))
                sb.appendLine(inlineStrCell(cellRef(5, rowNum), cls?.gradeLevel ?: "X", sCenter))
                sb.appendLine(inlineStrCell(cellRef(6, rowNum), cls?.major ?: "Umum", sCenter))
                sb.appendLine(inlineStrCell(cellRef(7, rowNum), cls?.homeroomTeacher.orEmpty(), sText))
                sb.appendLine("</row>")
                rowNum++
                number++
            }
            exportedCount = sortedStudents.size

            // Extra blank bordered rows for easy manual addition
            repeat(BLANK_EXTRA_ROWS_WITH_EXISTING) {
                appendBlankStudentRow(sb, rowNum, number)
                rowNum++
                number++
            }
        } else {
            val defaultClass = classes.firstOrNull()
            val sampleClassName = defaultClass?.name ?: "X-E.1"
            val sampleGrade = defaultClass?.gradeLevel ?: "X"
            val sampleMajor = defaultClass?.major ?: "Merdeka"
            val sampleHomeroom = defaultClass?.homeroomTeacher.orEmpty().ifBlank { "Dra. Sri Wahyuni" }

            val samples = listOf(
                listOf("0095001001", "Contoh Budi Santoso", "L", sampleClassName, sampleGrade, sampleMajor, sampleHomeroom),
                listOf("0095001002", "Contoh Siti Aminah", "P", sampleClassName, sampleGrade, sampleMajor, sampleHomeroom)
            )
            samples.forEachIndexed { idx, row ->
                val alt = idx % 2 == 1
                val sText = if (alt) STYLE_CELL_TEXT_ALT else STYLE_CELL_TEXT
                val sCenter = if (alt) STYLE_CELL_CENTER_ALT else STYLE_CELL_CENTER
                val sNisn = if (alt) STYLE_CELL_NISN_ALT else STYLE_CELL_NISN

                sb.appendLine("""<row r="$rowNum" ht="22" customHeight="1">""")
                sb.appendLine(numberCell(cellRef(0, rowNum), number.toDouble(), sCenter))
                sb.appendLine(inlineStrCell(cellRef(1, rowNum), row[0], sNisn))
                sb.appendLine(inlineStrCell(cellRef(2, rowNum), row[1], sText))
                sb.appendLine(inlineStrCell(cellRef(3, rowNum), row[2], sCenter))
                sb.appendLine(inlineStrCell(cellRef(4, rowNum), row[3], sCenter))
                sb.appendLine(inlineStrCell(cellRef(5, rowNum), row[4], sCenter))
                sb.appendLine(inlineStrCell(cellRef(6, rowNum), row[5], sCenter))
                sb.appendLine(inlineStrCell(cellRef(7, rowNum), row[6], sText))
                sb.appendLine("</row>")
                rowNum++
                number++
            }
            exportedCount = samples.size

            repeat(BLANK_ROWS_EMPTY_TEMPLATE) {
                appendBlankStudentRow(sb, rowNum, number)
                rowNum++
                number++
            }
        }

        val lastDataRow = (rowNum - 1).coerceAtLeast(4)
        sb.appendLine("</sheetData>")
        sb.appendLine("""<autoFilter ref="A4:H$lastDataRow"/>""")
        sb.appendLine("""<mergeCells count="2">""")
        sb.appendLine("""<mergeCell ref="A1:H1"/>""")
        sb.appendLine("""<mergeCell ref="A2:H2"/>""")
        sb.appendLine("</mergeCells>")
        sb.appendLine("""<pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.3" footer="0.3"/>""")
        sb.appendLine("""<pageSetup orientation="landscape" fitToWidth="1" fitToHeight="0" paperSize="9"/>""")
        sb.appendLine("</worksheet>")

        writeWorkbook(context, uri, sheetName = "Template Siswa", sheetXml = sb.toString())
        exportedCount
    }

    /**
     * Exports a formatted, color-coded wide Excel (.xlsx) grade template covering ALL assessment
     * types (Tugas/T, Ulangan Harian/UH, and Ujian) for the active class & subject.
     */
    fun exportAllGradesTemplateXlsx(
        context: Context,
        uri: Uri,
        schoolName: String,
        schoolClass: SchoolClassEntity,
        teacherSubject: TeacherSubjectEntity,
        defaultDate: String,
        students: List<StudentEntity>,
        columns: List<GradeTemplateColumn>,
        existingScores: Map<Triple<Long, GradeType, String>, Double>, // (studentId, type, normalizedTitle) -> score
        existingNotes: Map<Long, String>
    ): Result<Int> = runCatching {
        val sortedStudents = students.sortedBy { it.fullName }
        require(columns.isNotEmpty()) { "Tidak ada kolom penilaian yang dapat diekspor." }

        val identityColCount = 4 // No, NISN, Nama Siswa, L/P
        val noteColIndex = identityColCount + columns.size
        val totalCols = noteColIndex + 1
        val lastColLetter = colIndexToLetters(totalCols - 1)

        val colWidths = buildList {
            add(5.5) // No
            add(17.5) // NISN
            add(32.0) // Nama Siswa
            add(7.0) // L/P
            columns.forEach { col ->
                add(maxOf(10.5, (col.title.length + 4.5).coerceAtMost(18.0)))
            }
            add(26.0) // Catatan
        }

        val sb = StringBuilder(24576)
        appendWorksheetStart(sb, colWidths, freezeHeaderRow = 7, lastColLetter = lastColLetter)
        sb.appendLine("<sheetData>")

        // School & Metadata banner block
        appendMergedBannerRow(sb, 1, schoolName.ifBlank { "e-Smapa" }.uppercase(Locale.getDefault()), STYLE_TITLE, 26.0)
        appendMergedBannerRow(
            sb,
            2,
            "TEMPLATE DAFTAR NILAI — SEMUA JENIS PENILAIAN (T / UH / UJIAN)",
            STYLE_SUBTITLE,
            21.0
        )
        appendMergedBannerRow(
            sb,
            3,
            "Kelas: ${schoolClass.name}   |   Mata Pelajaran: ${teacherSubject.subjectName}   |   Guru: ${teacherSubject.teacherName}",
            STYLE_META,
            18.0
        )
        appendMergedBannerRow(
            sb,
            4,
            "Tanggal Acuan: $defaultDate   |   Petunjuk: Isi nilai 0–100 pada kolom berwarna sesuai jenis penilaian (T, UH, Ujian). Kolom kosong dilewati saat diunggah.",
            STYLE_META,
            19.0
        )
        sb.appendLine("""<row r="5" ht="8" customHeight="1"/>""")

        // Build contiguous type groups for merged Row 6 headers
        val mergeRefs = mutableListOf(
            "A1:${lastColLetter}1",
            "A2:${lastColLetter}2",
            "A3:${lastColLetter}3",
            "A4:${lastColLetter}4",
            "A6:D6"
        )

        // Row 6: Category Group Headers (IDENTITAS SISWA | TUGAS (T) | ULANGAN HARIAN (UH) | UJIAN | KETERANGAN)
        sb.appendLine("""<row r="6" ht="24" customHeight="1">""")
        sb.appendLine(inlineStrCell("A6", "IDENTITAS SISWA", STYLE_HEADER))
        sb.appendLine(inlineStrCell("B6", "", STYLE_HEADER))
        sb.appendLine(inlineStrCell("C6", "", STYLE_HEADER))
        sb.appendLine(inlineStrCell("D6", "", STYLE_HEADER))

        var groupIdx = 0
        while (groupIdx < columns.size) {
            val groupType = columns[groupIdx].type
            val startCol = identityColCount + groupIdx
            var endIdx = groupIdx
            while (endIdx + 1 < columns.size && columns[endIdx + 1].type == groupType) {
                endIdx++
            }
            val endCol = identityColCount + endIdx
            val groupStyle = when (groupType) {
                GradeType.TUGAS -> STYLE_GROUP_TUGAS
                GradeType.ULANGAN_HARIAN -> STYLE_GROUP_UH
                GradeType.UJIAN -> STYLE_GROUP_UJIAN
            }
            val groupLabel = when (groupType) {
                GradeType.TUGAS -> "TUGAS (T)"
                GradeType.ULANGAN_HARIAN -> "ULANGAN HARIAN (UH)"
                GradeType.UJIAN -> "UJIAN"
            }
            sb.appendLine(inlineStrCell(cellRef(startCol, 6), groupLabel, groupStyle))
            for (c in (startCol + 1)..endCol) {
                sb.appendLine(inlineStrCell(cellRef(c, 6), "", groupStyle))
            }
            if (endCol > startCol) {
                mergeRefs.add("${colIndexToLetters(startCol)}6:${colIndexToLetters(endCol)}6")
            }
            groupIdx = endIdx + 1
        }
        sb.appendLine(inlineStrCell(cellRef(noteColIndex, 6), "CATATAN", STYLE_GROUP_NOTE))
        sb.appendLine("</row>")

        // Row 7: Individual Column Headers (exact preset/title names)
        sb.appendLine("""<row r="7" ht="26" customHeight="1">""")
        listOf("No", "NISN", "Nama Siswa", "L/P").forEachIndexed { idx, label ->
            sb.appendLine(inlineStrCell(cellRef(idx, 7), label, STYLE_HEADER))
        }
        columns.forEachIndexed { idx, col ->
            val headerStyle = when (col.type) {
                GradeType.TUGAS -> STYLE_GROUP_TUGAS
                GradeType.ULANGAN_HARIAN -> STYLE_GROUP_UH
                GradeType.UJIAN -> STYLE_GROUP_UJIAN
            }
            sb.appendLine(inlineStrCell(cellRef(identityColCount + idx, 7), col.title, headerStyle))
        }
        sb.appendLine(inlineStrCell(cellRef(noteColIndex, 7), "Keterangan", STYLE_GROUP_NOTE))
        sb.appendLine("</row>")

        // Student rows starting Row 8
        var rowNum = 8
        sortedStudents.forEachIndexed { idx, student ->
            val alt = idx % 2 == 1
            val sText = if (alt) STYLE_CELL_TEXT_ALT else STYLE_CELL_TEXT
            val sCenter = if (alt) STYLE_CELL_CENTER_ALT else STYLE_CELL_CENTER
            val sNisn = if (alt) STYLE_CELL_NISN_ALT else STYLE_CELL_NISN

            sb.appendLine("""<row r="$rowNum" ht="22" customHeight="1">""")
            sb.appendLine(numberCell(cellRef(0, rowNum), (idx + 1).toDouble(), sCenter))
            sb.appendLine(inlineStrCell(cellRef(1, rowNum), student.nisn, sNisn))
            sb.appendLine(inlineStrCell(cellRef(2, rowNum), student.fullName, sText))
            sb.appendLine(inlineStrCell(cellRef(3, rowNum), student.gender, sCenter))

            columns.forEachIndexed { cIdx, col ->
                val colNum = identityColCount + cIdx
                val score = existingScores[Triple(student.id, col.type, col.normalizedKey)]
                val (textStyle, numStyle) = when (col.type) {
                    GradeType.TUGAS -> STYLE_INPUT_TUGAS_TEXT to STYLE_INPUT_TUGAS_NUM
                    GradeType.ULANGAN_HARIAN -> STYLE_INPUT_UH_TEXT to STYLE_INPUT_UH_NUM
                    GradeType.UJIAN -> STYLE_INPUT_UJIAN_TEXT to STYLE_INPUT_UJIAN_NUM
                }
                if (score != null) {
                    sb.appendLine(numberCell(cellRef(colNum, rowNum), score, numStyle))
                } else {
                    sb.appendLine(inlineStrCell(cellRef(colNum, rowNum), "", textStyle))
                }
            }

            val noteText = existingNotes[student.id].orEmpty()
            sb.appendLine(inlineStrCell(cellRef(noteColIndex, rowNum), noteText, STYLE_CELL_INPUT_TEXT))
            sb.appendLine("</row>")
            rowNum++
        }

        val lastDataRow = (rowNum - 1).coerceAtLeast(7)
        sb.appendLine("</sheetData>")
        sb.appendLine("""<autoFilter ref="A7:${lastColLetter}$lastDataRow"/>""")
        sb.appendLine("""<mergeCells count="${mergeRefs.size}">""")
        mergeRefs.forEach { ref ->
            sb.appendLine("""<mergeCell ref="$ref"/>""")
        }
        sb.appendLine("</mergeCells>")
        sb.appendLine("""<pageMargins left="0.3" right="0.3" top="0.4" bottom="0.4" header="0.2" footer="0.2"/>""")
        sb.appendLine("""<pageSetup orientation="landscape" fitToWidth="1" fitToHeight="0" paperSize="9"/>""")
        sb.appendLine("</worksheet>")

        writeWorkbook(context, uri, sheetName = "Nilai ${schoolClass.name}", sheetXml = sb.toString())
        sortedStudents.size
    }

    /**
     * Checks whether the picked document URI is an OOXML Excel (.xlsx) workbook.
     * Inspects ZIP magic bytes first so SAF providers that obscure extensions still work.
     */
    fun isXlsxUri(context: Context, uri: Uri): Boolean {
        val header = ByteArray(4)
        val bytesRead = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.read(header)
            } ?: 0
        }.getOrDefault(0)
        if (bytesRead >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()) {
            return true
        }

        val mime = runCatching { context.contentResolver.getType(uri).orEmpty() }.getOrDefault("").lowercase()
        if (mime.contains("spreadsheetml") || mime.contains("openxmlformats")) {
            return true
        }

        val name = queryDisplayName(context, uri).lowercase()
        return name.endsWith(".xlsx")
    }

    /**
     * Reads all rows from the first worksheet of an .xlsx file using pure Android XmlPullParser.
     */
    fun readXlsxRows(context: Context, uri: Uri): List<ExcelSheetRow> {
        val stream = context.contentResolver.openInputStream(uri)
            ?: error("Tidak dapat membuka file Excel (.xlsx) yang dipilih.")

        var sharedStringsBytes: ByteArray? = null
        var firstSheetBytes: ByteArray? = null
        var firstSheetName: String? = null

        stream.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name.replace('\\', '/')
                    when {
                        name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
                            sharedStringsBytes = zip.readBytes()
                        }
                        name.equals("xl/worksheets/sheet1.xml", ignoreCase = true) -> {
                            firstSheetBytes = zip.readBytes()
                            firstSheetName = name
                        }
                        firstSheetBytes == null &&
                            name.startsWith("xl/worksheets/", ignoreCase = true) &&
                            name.endsWith(".xml", ignoreCase = true) -> {
                            if (firstSheetName == null || name < firstSheetName!!) {
                                firstSheetBytes = zip.readBytes()
                                firstSheetName = name
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        val sheetBytes = firstSheetBytes
            ?: error("File Excel tidak valid atau lembar kerja (sheet) tidak ditemukan.")
        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(it) } ?: emptyList()
        return parseWorksheetRows(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var inSi = false
        var inT = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "si" -> {
                            inSi = true
                            current.setLength(0)
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "t" -> inT = false
                        "si" -> {
                            result.add(current.toString())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetRows(
        xmlBytes: ByteArray,
        sharedStrings: List<String>
    ): List<ExcelSheetRow> {
        val rows = mutableListOf<ExcelSheetRow>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRowNum = 0
        var rowCells: MutableMap<Int, String>? = null
        var nextFallbackCol = 0

        var inCell = false
        var cellColIndex = 0
        var cellType = ""
        var inValue = false
        var inInlineText = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "row" -> {
                            val rAttr = parser.getAttributeValue(null, "r")
                            currentRowNum = rAttr?.toIntOrNull() ?: (rows.size + 1)
                            rowCells = sortedMapOf()
                            nextFallbackCol = 0
                        }
                        "c" -> {
                            if (rowCells != null) {
                                inCell = true
                                val refAttr = parser.getAttributeValue(null, "r")
                                cellColIndex = if (!refAttr.isNullOrBlank()) {
                                    colRefToIndex(refAttr).also { nextFallbackCol = it + 1 }
                                } else {
                                    nextFallbackCol++
                                }
                                cellType = parser.getAttributeValue(null, "t").orEmpty()
                                valueBuf.setLength(0)
                            }
                        }
                        "v" -> if (inCell) inValue = true
                        "t" -> if (inCell) inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) {
                        valueBuf.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            if (inCell && rowCells != null) {
                                val raw = valueBuf.toString()
                                val decoded = decodeCellValue(cellType, raw, sharedStrings)
                                rowCells!![cellColIndex] = decoded
                                inCell = false
                            }
                        }
                        "row" -> {
                            val map = rowCells
                            if (map != null && map.isNotEmpty()) {
                                val maxCol = map.keys.maxOrNull() ?: 0
                                val list = MutableList(maxCol + 1) { "" }
                                map.forEach { (col, text) -> list[col] = text }
                                if (list.any { it.isNotBlank() }) {
                                    rows.add(ExcelSheetRow(currentRowNum, list))
                                }
                            }
                            rowCells = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun decodeCellValue(
        cellType: String,
        raw: String,
        sharedStrings: List<String>
    ): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return when (cellType) {
            "s" -> {
                val idx = trimmed.toIntOrNull()
                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx].trim() else ""
            }
            "inlineStr", "str" -> trimmed
            "b" -> if (trimmed == "1" || trimmed.equals("true", ignoreCase = true)) "TRUE" else "FALSE"
            "e" -> ""
            else -> formatNumericText(trimmed)
        }
    }

    private fun formatNumericText(raw: String): String {
        val bd = runCatching { BigDecimal(raw) }.getOrNull() ?: return raw
        return runCatching {
            val stripped = bd.stripTrailingZeros()
            if (stripped.compareTo(BigDecimal.ZERO) == 0) "0" else stripped.toPlainString()
        }.getOrDefault(raw)
    }

    private fun colRefToIndex(ref: String): Int {
        var index = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                index = index * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                index = index * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (index - 1).coerceAtLeast(0)
    }

    private fun localTagName(raw: String?): String {
        if (raw == null) return ""
        val idx = raw.indexOf(':')
        return if (idx >= 0) raw.substring(idx + 1) else raw
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
                }.orEmpty()
        }.getOrDefault("")
    }

    private fun appendBlankStudentRow(sb: StringBuilder, rowNum: Int, displayNumber: Int) {
        sb.appendLine("""<row r="$rowNum" ht="22" customHeight="1">""")
        sb.appendLine(numberCell(cellRef(0, rowNum), displayNumber.toDouble(), STYLE_CELL_CENTER))
        sb.appendLine(inlineStrCell(cellRef(1, rowNum), "", STYLE_CELL_NISN))
        sb.appendLine(inlineStrCell(cellRef(2, rowNum), "", STYLE_CELL_INPUT_TEXT))
        sb.appendLine(inlineStrCell(cellRef(3, rowNum), "", STYLE_CELL_INPUT_CENTER))
        sb.appendLine(inlineStrCell(cellRef(4, rowNum), "", STYLE_CELL_INPUT_CENTER))
        sb.appendLine(inlineStrCell(cellRef(5, rowNum), "", STYLE_CELL_INPUT_CENTER))
        sb.appendLine(inlineStrCell(cellRef(6, rowNum), "", STYLE_CELL_INPUT_CENTER))
        sb.appendLine(inlineStrCell(cellRef(7, rowNum), "", STYLE_CELL_INPUT_TEXT))
        sb.appendLine("</row>")
    }

    private fun appendWorksheetStart(
        sb: StringBuilder,
        colWidths: List<Double>,
        freezeHeaderRow: Int,
        lastColLetter: String
    ) {
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.appendLine(
            """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">"""
        )
        sb.appendLine("""<dimension ref="A1:${lastColLetter}1"/>""")
        sb.appendLine("<sheetViews>")
        sb.appendLine("""<sheetView tabSelected="1" workbookViewId="0">""")
        sb.appendLine(
            """<pane ySplit="$freezeHeaderRow" topLeftCell="A${freezeHeaderRow + 1}" """ +
                """activePane="bottomLeft" state="frozen"/>"""
        )
        sb.appendLine("</sheetView>")
        sb.appendLine("</sheetViews>")
        sb.appendLine("""<sheetFormatPr defaultRowHeight="20"/>""")
        sb.appendLine("<cols>")
        colWidths.forEachIndexed { idx, width ->
            val col = idx + 1
            sb.appendLine("""<col min="$col" max="$col" width="$width" customWidth="1"/>""")
        }
        sb.appendLine("</cols>")
    }

    private fun appendMergedBannerRow(
        sb: StringBuilder,
        rowNum: Int,
        text: String,
        styleId: Int,
        height: Double
    ) {
        sb.appendLine("""<row r="$rowNum" ht="$height" customHeight="1">""")
        sb.appendLine(inlineStrCell("A$rowNum", text, styleId))
        sb.appendLine("</row>")
    }

    private fun inlineStrCell(ref: String, text: String, styleId: Int): String {
        val escaped = escapeXml(text)
        return """<c r="$ref" s="$styleId" t="inlineStr"><is><t xml:space="preserve">$escaped</t></is></c>"""
    }

    private fun numberCell(ref: String, value: Double, styleId: Int): String {
        val formatted = if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        }
        return """<c r="$ref" s="$styleId"><v>$formatted</v></c>"""
    }

    private fun colIndexToLetters(colIndex: Int): String {
        var idx = colIndex
        val letters = StringBuilder()
        do {
            letters.insert(0, ('A' + (idx % 26)))
            idx = (idx / 26) - 1
        } while (idx >= 0)
        return letters.toString()
    }

    private fun cellRef(colIndex: Int, rowNum: Int): String {
        return "${colIndexToLetters(colIndex)}$rowNum"
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\r', '\n', '\t' -> append(' ')
                else -> if (ch.code >= 0x20) append(ch)
            }
        }
    }

    private fun writeWorkbook(
        context: Context,
        uri: Uri,
        sheetName: String,
        sheetXml: String
    ) {
        val safeName = escapeXml(sheetName.take(31).replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().ifEmpty { "Template" })
        val out = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi tujuan untuk menyimpan file Excel.")

        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            addEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            addEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            addEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            addEntry(zip, "xl/workbook.xml", workbookXml(safeName))
            addEntry(zip, "xl/styles.xml", STYLES_XML)
            addEntry(zip, "xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun addEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun workbookXml(sheetName: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="$sheetName" sheetId="1" r:id="rId1"/>
          </sheets>
        </workbook>
    """.trimIndent()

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

    /**
     * Style indices (must match STYLE_* constants above):
     * 0 default | 1 title | 2 subtitle | 3 meta | 4 header (navy)
     * 5 text | 6 text alt | 7 center | 8 center alt | 9 nisn text | 10 nisn text alt
     * 11 input text (cream) | 12 input center (cream) | 13 input number (cream)
     * 14 group tugas (sky) | 15 group uh (amber) | 16 group ujian (indigo) | 17 group note (slate)
     * 18 input tugas text | 19 input tugas num | 20 input uh text | 21 input uh num
     * 22 input ujian text | 23 input ujian num
     */
    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="@"/>
    <numFmt numFmtId="165" formatCode="0.#"/>
  </numFmts>
  <fonts count="5">
    <font><sz val="10"/><name val="Calibri"/><color rgb="FF0F172A"/></font>
    <font><b/><sz val="14"/><name val="Calibri"/><color rgb="FF0F172A"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/><color rgb="FF1E3A8A"/></font>
    <font><sz val="9.5"/><name val="Calibri"/><color rgb="FF475569"/></font>
    <font><b/><sz val="10"/><name val="Calibri"/><color rgb="FFFFFFFF"/></font>
  </fonts>
  <fills count="13">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1E3A8A"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF8FAFC"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEF9C3"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEFF6FF"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0369A1"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFB45309"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF4338CA"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF334155"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF0F9FF"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFFBEB"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEEF2FF"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FF94A3B8"/></left>
      <right style="thin"><color rgb="FF94A3B8"/></right>
      <top style="thin"><color rgb="FF94A3B8"/></top>
      <bottom style="thin"><color rgb="FF94A3B8"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="24">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="5" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="5" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="4" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="8" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="9" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="10" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="10" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="11" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="11" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="12" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="12" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
  </cellXfs>
  <cellStyles count="1">
    <cellStyle name="Normal" xfId="0" builtinId="0"/>
  </cellStyles>
</styleSheet>"""
}
