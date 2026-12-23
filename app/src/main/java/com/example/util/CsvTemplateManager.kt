package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.ui.viewmodel.AttendanceDraftEntry

data class ImportedAttendanceRow(
    val rowNumber: Int,
    val studentId: Long,
    val nisn: String,
    val studentName: String,
    val status: AttendanceStatus,
    val note: String
)

data class AttendanceTemplatePreview(
    val classId: Long,
    val className: String,
    val teacherSubjectId: Long,
    val subjectLabel: String,
    val date: String,
    val session: String,
    val validRows: List<ImportedAttendanceRow>,
    val skippedRows: List<String>
) {
    val hadirCount: Int get() = validRows.count { it.status == AttendanceStatus.HADIR }
    val izinCount: Int get() = validRows.count { it.status == AttendanceStatus.IZIN }
    val sakitCount: Int get() = validRows.count { it.status == AttendanceStatus.SAKIT }
    val alpaCount: Int get() = validRows.count { it.status == AttendanceStatus.ALPA }
}

data class ImportedStudentRow(
    val rowNumber: Int,
    val nisn: String,
    val fullName: String,
    val gender: String,
    val className: String,
    val gradeLevel: String,
    val major: String,
    val homeroomTeacher: String
)

data class StudentTemplatePreview(
    val validRows: List<ImportedStudentRow>,
    val newClassNames: List<String>,
    val existingUpdateCount: Int,
    val skippedRows: List<String>
)

/**
 * Generates and parses Excel/Google Sheets compatible UTF-8 CSV templates (with BOM).
 * Automatically detects comma (,), semicolon (;), or tab delimiters on import.
 */
object CsvTemplateManager {

    private const val UTF8_BOM = "\uFEFF"

    fun suggestedAttendanceFileName(className: String, date: String): String {
        val cleanClass = className.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_')
        return "Template_Absensi_${cleanClass}_$date.csv"
    }

    fun suggestedStudentFileName(): String {
        return "Template_Daftar_Siswa_eSmapa_${DateUtils.fileTimestamp()}.csv"
    }

    fun suggestedStudentExcelFileName(): String {
        return "Template_Daftar_Siswa_eSmapa_${DateUtils.fileTimestamp()}.xlsx"
    }

    /**
     * Exports a pre-filled attendance template CSV for a given class/subject/date/session.
     */
    fun exportAttendanceTemplate(
        context: Context,
        uri: Uri,
        schoolName: String,
        schoolClass: SchoolClassEntity,
        teacherSubject: TeacherSubjectEntity,
        date: String,
        session: String,
        students: List<StudentEntity>,
        currentDrafts: Map<Long, AttendanceDraftEntry>
    ): Result<Int> = runCatching {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine("# e-Smapa Template Daftar Hadir")
        sb.appendLine("# Sekolah: ${sanitizeMeta(schoolName)}")
        sb.appendLine("# Kelas: ${sanitizeMeta(schoolClass.name)}")
        sb.appendLine("# Mata Pelajaran: ${sanitizeMeta(teacherSubject.subjectName)}")
        sb.appendLine("# Guru: ${sanitizeMeta(teacherSubject.teacherName)}")
        sb.appendLine("# Tanggal: $date")
        sb.appendLine("# Pertemuan: ${sanitizeMeta(session)}")
        sb.appendLine("# Petunjuk: Isi kolom Status dengan H (Hadir), I (Izin), S (Sakit), atau A (Alpa)")
        sb.appendLine("No,NISN,Nama Siswa,L/P,Status (H/I/S/A),Catatan")

        students.sortedBy { it.fullName }.forEachIndexed { idx, student ->
            val draft = currentDrafts[student.id]
            val statusCode = draft?.status?.code.orEmpty()
            val note = draft?.note.orEmpty()
            sb.appendLine(
                listOf(
                    (idx + 1).toString(),
                    csvEscape(student.nisn),
                    csvEscape(student.fullName),
                    csvEscape(student.gender),
                    csvEscape(statusCode),
                    csvEscape(note)
                ).joinToString(",")
            )
        }

        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi tujuan untuk menyimpan template.")
        stream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(sb.toString())
        }
        students.size
    }

    /**
     * Parses an uploaded attendance CSV and validates rows against the active class students.
     */
    fun parseAttendanceTemplate(
        context: Context,
        uri: Uri,
        activeClass: SchoolClassEntity,
        activeTs: TeacherSubjectEntity,
        activeDate: String,
        activeSession: String,
        allStudents: List<StudentEntity>
    ): Result<AttendanceTemplatePreview> = runCatching {
        val lines = readLinesFromUri(context, uri)
        require(lines.isNotEmpty()) { "File template kosong atau tidak dapat dibaca." }

        val dataLines = mutableListOf<Pair<Int, String>>()
        lines.forEachIndexed { idx, raw ->
            val cleaned = raw.removePrefix(UTF8_BOM).trim()
            if (cleaned.isNotEmpty() && !cleaned.startsWith("#")) {
                dataLines.add((idx + 1) to cleaned)
            }
        }
        require(dataLines.isNotEmpty()) { "Tidak ditemukan tabel daftar hadir dalam file." }

        val delimiter = detectDelimiter(dataLines.first().second)
        val headerCols = parseCsvLine(dataLines.first().second, delimiter).map { it.trim().lowercase() }
        val hasHeader = headerCols.any {
            it.contains("nisn") || it.contains("nama") || it.contains("status")
        }

        val nisnIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("nisn") || it.contains("nis") } else 1
        val nameIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("nama") } else 2
        val statusIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("status") || it.contains("hadir") || it.contains("ket") } else 4
        val noteIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("catatan") || it.contains("note") || it.contains("alasan") } else 5

        require(nisnIdx >= 0 || nameIdx >= 0) {
            "Header kolom tidak dikenali. Gunakan kolom minimal: NISN, Nama Siswa, Status (H/I/S/A)."
        }

        val classStudents = allStudents.filter { it.classId == activeClass.id }
        val byNisn = classStudents.associateBy { normalizeKey(it.nisn) }
        val byName = classStudents.associateBy { normalizeKey(it.fullName) }

        val startIndex = if (hasHeader) 1 else 0
        val validRows = mutableListOf<ImportedAttendanceRow>()
        val skippedRows = mutableListOf<String>()
        val seenStudentIds = mutableSetOf<Long>()

        for (i in startIndex until dataLines.size) {
            val (lineNum, text) = dataLines[i]
            val cols = parseCsvLine(text, delimiter)
            if (cols.all { it.isBlank() }) continue

            val nisn = cols.getOrNull(nisnIdx)?.trim().orEmpty()
            val name = if (nameIdx >= 0) cols.getOrNull(nameIdx)?.trim().orEmpty() else ""
            val rawStatus = if (statusIdx >= 0) cols.getOrNull(statusIdx)?.trim().orEmpty() else "H"
            val note = if (noteIdx >= 0) cols.getOrNull(noteIdx)?.trim().orEmpty() else ""

            val matchedStudent = byNisn[normalizeKey(nisn)] ?: byName[normalizeKey(name)]
            if (matchedStudent == null) {
                skippedRows.add("Baris $lineNum: Siswa \"${name.ifEmpty { nisn }}\" tidak ditemukan di kelas ${activeClass.name}.")
                continue
            }

            val parsedStatus = parseAttendanceStatusStrict(rawStatus)
            if (parsedStatus == null) {
                skippedRows.add("Baris $lineNum: Status \"$rawStatus\" tidak valid untuk ${matchedStudent.fullName} (gunakan H/I/S/A).")
                continue
            }

            if (!seenStudentIds.add(matchedStudent.id)) {
                skippedRows.add("Baris $lineNum: Duplikat NISN ${matchedStudent.nisn} (${matchedStudent.fullName}) diabaikan.")
                continue
            }

            validRows.add(
                ImportedAttendanceRow(
                    rowNumber = lineNum,
                    studentId = matchedStudent.id,
                    nisn = matchedStudent.nisn,
                    studentName = matchedStudent.fullName,
                    status = parsedStatus,
                    note = note
                )
            )
        }

        require(validRows.isNotEmpty()) {
            "Tidak ada baris absensi valid yang cocok dengan kelas ${activeClass.name}.\n" +
                skippedRows.take(2).joinToString("\n")
        }

        AttendanceTemplatePreview(
            classId = activeClass.id,
            className = activeClass.name,
            teacherSubjectId = activeTs.id,
            subjectLabel = "${activeTs.subjectName} — ${activeTs.teacherName}",
            date = activeDate,
            session = activeSession,
            validRows = validRows,
            skippedRows = skippedRows
        )
    }

    /**
     * Exports a reusable student roster CSV template in a clean tabular format (no comment rows)
     * so Excel / Google Sheets opens columns directly at Row 1.
     */
    fun exportStudentTemplate(
        context: Context,
        uri: Uri,
        classes: List<SchoolClassEntity>,
        existingStudents: List<StudentEntity>,
        includeExisting: Boolean
    ): Result<Int> = runCatching {
        val classMap = classes.associateBy { it.id }
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine("No,NISN,Nama Lengkap,Jenis Kelamin (L/P),Kelas,Tingkat,Jurusan,Wali Kelas")

        var count = 0
        if (includeExisting && existingStudents.isNotEmpty()) {
            existingStudents.sortedWith(compareBy({ classMap[it.classId]?.name.orEmpty() }, { it.fullName }))
                .forEachIndexed { idx, s ->
                    val cls = classMap[s.classId]
                    sb.appendLine(
                        listOf(
                            (idx + 1).toString(),
                            csvEscape(s.nisn),
                            csvEscape(s.fullName),
                            csvEscape(s.gender),
                            csvEscape(cls?.name ?: "X-E.1"),
                            csvEscape(cls?.gradeLevel ?: "X"),
                            csvEscape(cls?.major ?: "Umum"),
                            csvEscape(cls?.homeroomTeacher.orEmpty())
                        ).joinToString(",")
                    )
                    count++
                }
        } else {
            val defaultCls = classes.firstOrNull()
            val clsName = defaultCls?.name ?: "X-E.1"
            val grade = defaultCls?.gradeLevel ?: "X"
            val major = defaultCls?.major ?: "Merdeka"
            val homeroom = defaultCls?.homeroomTeacher.orEmpty().ifBlank { "Dra. Sri Wahyuni" }
            sb.appendLine(
                listOf("1", "0095001001", "Contoh Budi Santoso", "L", clsName, grade, major, homeroom)
                    .joinToString(",") { csvEscape(it) }
            )
            sb.appendLine(
                listOf("2", "0095001002", "Contoh Siti Aminah", "P", clsName, grade, major, homeroom)
                    .joinToString(",") { csvEscape(it) }
            )
            count = 2
        }

        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi tujuan untuk menyimpan template siswa.")
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(sb.toString()) }
        count
    }

    /**
     * Exports a formatted, bordered Excel (.xlsx) student template ready for manual entry.
     */
    fun exportStudentTemplateXlsx(
        context: Context,
        uri: Uri,
        classes: List<SchoolClassEntity>,
        existingStudents: List<StudentEntity>,
        includeExisting: Boolean
    ): Result<Int> = ExcelTemplateWorkbook.exportStudentTemplateXlsx(
        context = context,
        uri = uri,
        classes = classes,
        existingStudents = existingStudents,
        includeExisting = includeExisting
    )

    /**
     * Parses an uploaded student roster file (.xlsx or .csv) and validates columns + new classes.
     * Automatically detects the table header row regardless of title/instruction rows above it.
     */
    fun parseStudentTemplate(
        context: Context,
        uri: Uri,
        existingClasses: List<SchoolClassEntity>,
        existingStudents: List<StudentEntity>
    ): Result<StudentTemplatePreview> = runCatching {
        val rawRows: List<ExcelSheetRow> = if (ExcelTemplateWorkbook.isXlsxUri(context, uri)) {
            ExcelTemplateWorkbook.readXlsxRows(context, uri)
        } else {
            val lines = readLinesFromUri(context, uri)
            val nonEmpty = lines.mapIndexedNotNull { idx, raw ->
                val cleaned = raw.removePrefix(UTF8_BOM).trim()
                if (cleaned.isNotEmpty() && !cleaned.startsWith("#")) (idx + 1) to cleaned else null
            }
            require(nonEmpty.isNotEmpty()) { "Tidak ditemukan tabel siswa dalam file." }
            val sampleLine = nonEmpty.maxByOrNull { (_, line) ->
                line.count { it == ',' || it == ';' || it == '\t' }
            }?.second ?: nonEmpty.first().second
            val delimiter = detectDelimiter(sampleLine)
            nonEmpty.map { (num, text) ->
                ExcelSheetRow(num, parseCsvLine(text, delimiter).map { it.trim() })
            }
        }

        require(rawRows.isNotEmpty()) { "File template siswa kosong." }

        val headerRowIdx = rawRows.indexOfFirst { row ->
            val lower = row.cells.map { it.trim().lowercase() }
            val hasNisn = lower.any { it.contains("nisn") || it == "nis" || it.contains("nisn/nis") || it.contains("nisn / nis") }
            val hasName = lower.any { it.contains("nama") }
            val hasClass = lower.any { it.contains("kelas") && !it.contains("wali") }
            val hasGender = lower.any { it.contains("kelamin") || it == "l/p" || it == "jk" || it.contains("gender") }
            (hasNisn && hasName) || (hasName && (hasClass || hasGender))
        }

        val hasHeader = headerRowIdx >= 0
        val headerCols = if (hasHeader) rawRows[headerRowIdx].cells.map { it.trim().lowercase() } else emptyList()

        val nisnIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("nisn") || it.contains("nis") }.coerceAtLeast(0) else 1
        val nameIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("nama") }.coerceAtLeast(1) else 2
        val genderIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("kelamin") || it == "l/p" || it == "jk" || it.contains("gender") } else 3
        val classIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("kelas") && !it.contains("wali") } else 4
        val gradeIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("tingkat") } else 5
        val majorIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("jurusan") || it.contains("minat") } else 6
        val homeroomIdx = if (hasHeader) headerCols.indexOfFirst { it.contains("wali") } else 7

        val existingClassNames = existingClasses.map { normalizeKey(it.name) }.toSet()
        val existingNisnSet = existingStudents.map { normalizeKey(it.nisn) }.toSet()

        val validRows = mutableListOf<ImportedStudentRow>()
        val skippedRows = mutableListOf<String>()
        val newClassNamesSet = linkedSetOf<String>()
        val seenNisn = mutableSetOf<String>()
        var updateCount = 0

        val startIndex = if (hasHeader) headerRowIdx + 1 else 0
        for (i in startIndex until rawRows.size) {
            val row = rawRows[i]
            val lineNum = row.rowNumber
            val cols = row.cells

            val nisn = cols.getOrNull(nisnIdx)?.trim().orEmpty()
            val fullName = cols.getOrNull(nameIdx)?.trim().orEmpty()
            val rawGender = if (genderIdx >= 0) cols.getOrNull(genderIdx)?.trim().orEmpty() else "L"
            val className = if (classIdx >= 0) cols.getOrNull(classIdx)?.trim().orEmpty() else ""
            val gradeLevel = if (gradeIdx >= 0) cols.getOrNull(gradeIdx)?.trim().orEmpty() else ""
            val major = if (majorIdx >= 0) cols.getOrNull(majorIdx)?.trim().orEmpty() else ""
            val homeroom = if (homeroomIdx >= 0) cols.getOrNull(homeroomIdx)?.trim().orEmpty() else ""

            // Silently skip unused blank template rows (even when the "No" column is pre-numbered)
            if (nisn.isEmpty() && fullName.isEmpty() && className.isEmpty() && major.isEmpty() && homeroom.isEmpty()) {
                continue
            }

            if (nisn.isEmpty() || fullName.isEmpty() || className.isEmpty()) {
                skippedRows.add("Baris $lineNum: NISN, Nama Lengkap, dan Kelas wajib diisi.")
                continue
            }

            val normNisn = normalizeKey(nisn)
            if (!seenNisn.add(normNisn)) {
                skippedRows.add("Baris $lineNum: NISN $nisn duplikat di dalam file, dilewati.")
                continue
            }

            if (normNisn in existingNisnSet) updateCount++

            val inferredGrade = gradeLevel.ifEmpty {
                when {
                    className.startsWith("XII", ignoreCase = true) -> "XII"
                    className.startsWith("XI", ignoreCase = true) -> "XI"
                    else -> "X"
                }
            }
            val gender = when {
                rawGender.equals("P", ignoreCase = true) || rawGender.startsWith("perem", ignoreCase = true) -> "P"
                else -> "L"
            }

            if (normalizeKey(className) !in existingClassNames) {
                newClassNamesSet.add(className)
            }

            validRows.add(
                ImportedStudentRow(
                    rowNumber = lineNum,
                    nisn = nisn,
                    fullName = fullName,
                    gender = gender,
                    className = className,
                    gradeLevel = inferredGrade,
                    major = major.ifEmpty { "Umum" },
                    homeroomTeacher = homeroom
                )
            )
        }

        require(validRows.isNotEmpty()) {
            "Tidak ada baris data siswa yang valid ditemukan.\n" + skippedRows.take(2).joinToString("\n")
        }

        StudentTemplatePreview(
            validRows = validRows,
            newClassNames = newClassNamesSet.toList(),
            existingUpdateCount = updateCount,
            skippedRows = skippedRows
        )
    }

    private fun parseAttendanceStatusStrict(raw: String): AttendanceStatus? {
        val clean = raw.trim().lowercase()
        return when {
            clean.isEmpty() -> AttendanceStatus.HADIR
            clean in listOf("h", "hadir", "present", "masuk", "v", "✓") -> AttendanceStatus.HADIR
            clean in listOf("i", "izin", "ijin") -> AttendanceStatus.IZIN
            clean in listOf("s", "sakit") -> AttendanceStatus.SAKIT
            clean in listOf("a", "alpa", "alpha", "tidak hadir", "absen") -> AttendanceStatus.ALPA
            else -> null
        }
    }

    private fun readLinesFromUri(context: Context, uri: Uri): List<String> {
        val stream = context.contentResolver.openInputStream(uri)
            ?: error("Tidak dapat membuka file yang dipilih.")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readLines() }
    }

    private fun detectDelimiter(headerLine: String): Char {
        val semicolons = headerLine.count { it == ';' }
        val commas = headerLine.count { it == ',' }
        val tabs = headerLine.count { it == '\t' }
        return when {
            tabs > commas && tabs > semicolons -> '\t'
            semicolons > commas -> ';'
            else -> ','
        }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun csvEscape(value: String): String {
        val safe = value.replace("\r", " ").replace("\n", " ")
        return if (safe.contains(',') || safe.contains(';') || safe.contains('"')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    private fun sanitizeMeta(value: String): String {
        return value.replace("\r", " ").replace("\n", " ").trim()
    }

    private fun normalizeKey(value: String): String {
        return value.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    fun previewRowsToEntities(preview: AttendanceTemplatePreview): List<AttendanceEntity> {
        val now = System.currentTimeMillis()
        return preview.validRows.map { row ->
            AttendanceEntity(
                studentId = row.studentId,
                classId = preview.classId,
                teacherSubjectId = preview.teacherSubjectId,
                date = preview.date,
                session = preview.session,
                status = row.status.name,
                note = row.note,
                updatedAt = now
            )
        }
    }
}
