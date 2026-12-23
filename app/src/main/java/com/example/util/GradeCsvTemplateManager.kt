package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.ClassGradeTemplateCounts
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeEntity
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import java.util.Locale

data class GradeTemplateColumn(
    val type: GradeType,
    val title: String
) {
    val normalizedKey: String get() = title.trim().lowercase().replace(Regex("\\s+"), " ")
    val csvHeader: String get() = "${type.code}: $title"
}

data class ImportedGradeRow(
    val rowNumber: Int,
    val studentId: Long,
    val nisn: String,
    val studentName: String,
    val type: GradeType,
    val title: String,
    val date: String,
    val score: Double,
    val note: String
)

data class GradeTemplatePreview(
    val classId: Long,
    val className: String,
    val teacherSubjectId: Long,
    val subjectLabel: String,
    val defaultDate: String,
    val detectedColumns: List<GradeTemplateColumn>,
    val validRows: List<ImportedGradeRow>,
    val skippedRows: List<String>
) {
    val avgScore: Double get() = if (validRows.isEmpty()) 0.0 else validRows.map { it.score }.average()
    val maxScore: Double get() = validRows.maxOfOrNull { it.score } ?: 0.0
    val minScore: Double get() = validRows.minOfOrNull { it.score } ?: 0.0
    val distinctStudentCount: Int get() = validRows.map { it.studentId }.distinct().size
    val distinctSessionCount: Int
        get() = validRows.map { it.type to it.title.trim().lowercase() }.distinct().size

    fun countByType(type: GradeType): Int = validRows.count { it.type == type }
    fun columnsForType(type: GradeType): Int =
        validRows.filter { it.type == type }.map { it.title.trim().lowercase() }.distinct().size
}

/**
 * Generates and parses wide Excel (.xlsx) and clean tabular CSV (.csv) templates covering
 * ALL assessment types (Tugas/T, Ulangan Harian/UH, and Ujian) in a single spreadsheet.
 * Also supports importing legacy single-column grade templates seamlessly.
 */
object GradeCsvTemplateManager {
    private const val UTF8_BOM = "\uFEFF"

    fun suggestedAllGradesCsvFileName(className: String, date: String): String {
        val c = className.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_')
        return "Template_Semua_Nilai_${c}_$date.csv"
    }

    fun suggestedAllGradesExcelFileName(className: String, date: String): String {
        val c = className.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_')
        return "Template_Semua_Nilai_${c}_$date.xlsx"
    }

    /**
     * Computes sensible default per-class counts based on saved assessment titles for that class.
     * Falls back to global preset counts when a type has no saved sessions yet.
     */
    fun resolveDefaultCountsForClass(
        gradePresets: Map<GradeType, List<String>>,
        existingGradesForClassSubject: List<GradeDetailRecord>
    ): ClassGradeTemplateCounts {
        fun countFor(type: GradeType): Int {
            val savedDistinct = existingGradesForClassSubject
                .filter { GradeType.fromNameOrCode(it.type) == type }
                .map { norm(it.title) }
                .filter { it.isNotEmpty() }
                .distinct()
                .size
            return if (savedDistinct > 0) savedDistinct.coerceIn(0, 20)
            else gradePresets[type].orEmpty().ifEmpty { type.presets }.size.coerceIn(0, 20)
        }
        return ClassGradeTemplateCounts(
            tugas = countFor(GradeType.TUGAS),
            uh = countFor(GradeType.ULANGAN_HARIAN),
            ujian = countFor(GradeType.UJIAN)
        )
    }

    /**
     * Builds ordered assessment columns strictly following each class's own naming:
     * 1. Explicit per-class custom names saved by the user (if any),
     * 2. Existing saved assessment titles for that class & subject (sorted naturally),
     * 3. Global presets only when a class has no saved titles yet for that type.
     * Any extra columns beyond the base list continue the class's own naming/numbering pattern
     * (e.g. "Tugas 1, Tugas 2" -> "Tugas 3, Tugas 4"; "PTS, PAS" -> "PAT, US").
     */
    fun buildAllAssessmentColumns(
        gradePresets: Map<GradeType, List<String>>,
        existingGradesForClassSubject: List<GradeDetailRecord>,
        customCounts: ClassGradeTemplateCounts? = null
    ): List<GradeTemplateColumn> {
        val result = mutableListOf<GradeTemplateColumn>()
        GradeType.entries.forEach { type ->
            val presets = gradePresets[type].orEmpty().ifEmpty { type.presets }
            val savedTitles = existingGradesForClassSubject
                .filter { GradeType.fromNameOrCode(it.type) == type }
                .map { it.title.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { norm(it) }
                .sortedWith(compareBy({ naturalTitleOrder(it) }, { it.lowercase() }))

            val explicitNames = customCounts?.namesFor(type)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()

            // Base naming strictly per class: custom class names -> saved class names -> global presets
            val baseTitles = when {
                explicitNames.isNotEmpty() -> explicitNames
                savedTitles.isNotEmpty() -> savedTitles
                else -> presets
            }

            val pool = mutableListOf<String>()
            val seen = mutableSetOf<String>()
            baseTitles.forEach { title ->
                val clean = title.trim()
                if (clean.isNotEmpty() && seen.add(norm(clean))) {
                    pool.add(clean)
                }
            }

            val target = customCounts?.countFor(type)?.coerceIn(0, 20) ?: pool.size
            if (pool.size < target) {
                fillWithClassPattern(pool, seen, target, presets, type)
            }

            pool.take(target).forEach { title ->
                result.add(GradeTemplateColumn(type = type, title = title))
            }
        }
        return result
    }

    /**
     * Continues a class's naming pattern when requested column count exceeds existing names.
     */
    private fun fillWithClassPattern(
        pool: MutableList<String>,
        seen: MutableSet<String>,
        target: Int,
        fallbackPresets: List<String>,
        type: GradeType
    ) {
        val trailingNumRegex = Regex("^(.*?)(\\d+)$")
        val numberedMatches = pool.mapNotNull { trailingNumRegex.find(it) }

        if (numberedMatches.isNotEmpty()) {
            // Use the most recent numbered pattern (e.g. "Tugas " from "Tugas 2", "UH-" from "UH-2")
            val lastMatch = numberedMatches.last()
            val prefix = lastMatch.groupValues[1]
            val sampleDigits = lastMatch.groupValues[2]
            val zeroPadWidth = if (sampleDigits.length > 1 && sampleDigits.startsWith("0")) sampleDigits.length else 0

            val maxNum = pool.mapNotNull { title ->
                val m = trailingNumRegex.find(title) ?: return@mapNotNull null
                if (m.groupValues[1].equals(prefix, ignoreCase = true)) {
                    m.groupValues[2].toIntOrNull()
                } else null
            }.maxOrNull() ?: 0

            var nextNum = maxNum + 1
            while (pool.size < target) {
                val formattedNum = if (zeroPadWidth > 0) {
                    nextNum.toString().padStart(zeroPadWidth, '0')
                } else {
                    nextNum.toString()
                }
                val candidate = "$prefix$formattedNum"
                if (seen.add(norm(candidate))) {
                    pool.add(candidate)
                }
                nextNum++
            }
            return
        }

        // For non-numbered names (e.g. PTS, PAS), append unused presets first (e.g. PAT, US)
        fallbackPresets.forEach { preset ->
            if (pool.size >= target) return
            val clean = preset.trim()
            if (clean.isNotEmpty() && seen.add(norm(clean))) {
                pool.add(clean)
            }
        }

        if (pool.size < target) {
            val presetNumbered = pool.mapNotNull { trailingNumRegex.find(it) }
            if (presetNumbered.isNotEmpty()) {
                val prefix = presetNumbered.last().groupValues[1]
                val maxNum = presetNumbered.mapNotNull { m ->
                    if (m.groupValues[1].equals(prefix, ignoreCase = true)) m.groupValues[2].toIntOrNull() else null
                }.maxOrNull() ?: 0
                var nextNum = maxNum + 1
                while (pool.size < target) {
                    val candidate = "$prefix$nextNum"
                    if (seen.add(norm(candidate))) pool.add(candidate)
                    nextNum++
                }
            } else {
                var seq = pool.size + 1
                while (pool.size < target) {
                    val candidate = when (type) {
                        GradeType.TUGAS -> "Tugas $seq"
                        GradeType.ULANGAN_HARIAN -> "UH $seq"
                        GradeType.UJIAN -> "Ujian $seq"
                    }
                    if (seen.add(norm(candidate))) pool.add(candidate)
                    seq++
                }
            }
        }
    }

    private fun naturalTitleOrder(title: String): Int {
        val match = Regex("(\\d+)").find(title)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
    }

    /**
     * Builds pre-filled score & note lookup maps from existing saved grades
     * (most recent updatedAt wins) overlaid with any unsaved active-session drafts.
     */
    private fun buildPrefillMaps(
        existingGradesForClassSubject: List<GradeDetailRecord>,
        activeType: GradeType?,
        activeTitle: String?,
        activeDrafts: Map<Long, Pair<String, String>>
    ): Pair<Map<Triple<Long, GradeType, String>, Double>, Map<Long, String>> {
        val scoreMap = mutableMapOf<Triple<Long, GradeType, String>, Double>()
        val noteMap = mutableMapOf<Long, String>()

        existingGradesForClassSubject
            .sortedBy { it.updatedAt } // ascending so latest record overwrites older ones
            .forEach { rec ->
                val t = GradeType.fromNameOrCode(rec.type)
                scoreMap[Triple(rec.studentId, t, norm(rec.title))] = rec.score
                if (rec.note.isNotBlank()) {
                    noteMap[rec.studentId] = rec.note.trim()
                }
            }

        if (activeType != null && !activeTitle.isNullOrBlank()) {
            val keyTitle = norm(activeTitle)
            activeDrafts.forEach { (studentId, pair) ->
                val parsed = pair.first.trim().replace(',', '.').toDoubleOrNull()
                if (parsed != null && parsed in 0.0..100.0) {
                    scoreMap[Triple(studentId, activeType, keyTitle)] = parsed
                }
                if (pair.second.isNotBlank()) {
                    noteMap[studentId] = pair.second.trim()
                }
            }
        }

        return scoreMap to noteMap
    }

    /**
     * Exports a clean wide CSV table (Row 1 = headers, no comment lines) with ALL assessment types.
     */
    fun exportAllGradesCsv(
        context: Context,
        uri: Uri,
        students: List<StudentEntity>,
        gradePresets: Map<GradeType, List<String>>,
        existingGradesForClassSubject: List<GradeDetailRecord>,
        customCounts: ClassGradeTemplateCounts? = null,
        activeType: GradeType? = null,
        activeTitle: String? = null,
        activeDrafts: Map<Long, Pair<String, String>> = emptyMap()
    ): Result<Pair<Int, Int>> = runCatching {
        val columns = buildAllAssessmentColumns(gradePresets, existingGradesForClassSubject, customCounts)
        require(columns.isNotEmpty()) { "Pilih minimal 1 kolom penilaian (Tugas / UH / Ujian)." }
        val (scoreMap, noteMap) = buildPrefillMaps(
            existingGradesForClassSubject,
            activeType,
            activeTitle,
            activeDrafts
        )

        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        val headers = buildList {
            add("No")
            add("NISN")
            add("Nama Siswa")
            add("L/P")
            columns.forEach { add(it.csvHeader) }
            add("Catatan")
        }
        sb.appendLine(headers.joinToString(",") { csvEscape(it) })

        val sorted = students.sortedBy { it.fullName }
        sorted.forEachIndexed { idx, s ->
            val rowValues = buildList {
                add((idx + 1).toString())
                add(s.nisn)
                add(s.fullName)
                add(s.gender)
                columns.forEach { col ->
                    val score = scoreMap[Triple(s.id, col.type, col.normalizedKey)]
                    add(score?.let { formatNumericPlain(it) }.orEmpty())
                }
                add(noteMap[s.id].orEmpty())
            }
            sb.appendLine(rowValues.joinToString(",") { csvEscape(it) })
        }

        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi tujuan untuk menyimpan template nilai.")
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(sb.toString()) }
        sorted.size to columns.size
    }

    /**
     * Exports a formatted, color-coded Excel (.xlsx) workbook with ALL assessment types.
     */
    fun exportAllGradesExcel(
        context: Context,
        uri: Uri,
        schoolName: String,
        schoolClass: SchoolClassEntity,
        teacherSubject: TeacherSubjectEntity,
        defaultDate: String,
        students: List<StudentEntity>,
        gradePresets: Map<GradeType, List<String>>,
        existingGradesForClassSubject: List<GradeDetailRecord>,
        customCounts: ClassGradeTemplateCounts? = null,
        activeType: GradeType? = null,
        activeTitle: String? = null,
        activeDrafts: Map<Long, Pair<String, String>> = emptyMap()
    ): Result<Pair<Int, Int>> = runCatching {
        val columns = buildAllAssessmentColumns(gradePresets, existingGradesForClassSubject, customCounts)
        require(columns.isNotEmpty()) { "Pilih minimal 1 kolom penilaian (Tugas / UH / Ujian)." }
        val (scoreMap, noteMap) = buildPrefillMaps(
            existingGradesForClassSubject,
            activeType,
            activeTitle,
            activeDrafts
        )

        val studentCount = ExcelTemplateWorkbook.exportAllGradesTemplateXlsx(
            context = context,
            uri = uri,
            schoolName = schoolName,
            schoolClass = schoolClass,
            teacherSubject = teacherSubject,
            defaultDate = defaultDate,
            students = students,
            columns = columns,
            existingScores = scoreMap,
            existingNotes = noteMap
        ).getOrThrow()

        studentCount to columns.size
    }

    /**
     * Parses an uploaded wide ALL-assessment-types template (.xlsx or .csv).
     * Also falls back seamlessly to legacy single-column ("Nilai (0-100)") files.
     * Existing (type, title) sessions preserve their saved date to avoid duplicate sessions.
     */
    fun parseGradeTemplate(
        context: Context,
        uri: Uri,
        activeClass: SchoolClassEntity,
        activeTs: TeacherSubjectEntity,
        fallbackType: GradeType,
        fallbackTitle: String,
        defaultDate: String,
        allStudents: List<StudentEntity>,
        gradePresets: Map<GradeType, List<String>>,
        existingGradesForClassSubject: List<GradeDetailRecord>,
        classTemplateConfig: ClassGradeTemplateCounts? = null
    ): Result<GradeTemplatePreview> = runCatching {
        val rawRows: List<ExcelSheetRow> = if (ExcelTemplateWorkbook.isXlsxUri(context, uri)) {
            ExcelTemplateWorkbook.readXlsxRows(context, uri)
        } else {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Tidak dapat membaca file template nilai.")
            val lines = stream.bufferedReader(Charsets.UTF_8).use { it.readLines() }
            require(lines.isNotEmpty()) { "File template nilai kosong." }

            val nonEmpty = lines.mapIndexedNotNull { idx, raw ->
                val cleaned = raw.removePrefix(UTF8_BOM).trim()
                if (cleaned.isNotEmpty() && !cleaned.startsWith("#")) (idx + 1) to cleaned else null
            }
            require(nonEmpty.isNotEmpty()) { "Tidak ditemukan tabel nilai di dalam file." }
            val sampleLine = nonEmpty.maxByOrNull { (_, line) ->
                line.count { it == ',' || it == ';' || it == '\t' }
            }?.second ?: nonEmpty.first().second
            val delimiter = detectDelimiter(sampleLine)
            nonEmpty.map { (num, text) ->
                ExcelSheetRow(num, parseCsvLine(text, delimiter).map { it.trim() })
            }
        }

        require(rawRows.isNotEmpty()) { "Tidak ditemukan tabel nilai di dalam file." }

        // Locate header row (contains NISN or Nama Siswa)
        val headerRowIdx = rawRows.indexOfFirst { row ->
            val lower = row.cells.map { it.trim().lowercase() }
            val hasIdentity = lower.any { it.contains("nisn") || it == "nis" } ||
                lower.any { it.contains("nama siswa") || it == "nama" || it.contains("nama lengkap") }
            val hasOtherCol = lower.size >= 4
            hasIdentity && hasOtherCol
        }
        require(headerRowIdx >= 0) {
            "Baris judul kolom tabel tidak ditemukan. Pastikan terdapat kolom NISN / Nama Siswa."
        }

        val headers = rawRows[headerRowIdx].cells.map { it.trim() }
        val lowerHeaders = headers.map { it.lowercase() }

        // Check if there is a category group row right above the header row (e.g. Row 6 in .xlsx)
        val groupRowCells = if (headerRowIdx > 0) {
            val candidate = rawRows[headerRowIdx - 1]
            if (candidate.rowNumber == rawRows[headerRowIdx].rowNumber - 1) {
                val hasKnownGroup = candidate.cells.any { parseGroupType(it) != null }
                if (hasKnownGroup) forwardFillGroupHeaders(candidate.cells, headers.size) else emptyList()
            } else emptyList()
        } else emptyList()

        val nisnIdx = lowerHeaders.indexOfFirst { it.contains("nisn") || it == "nis" }
        val nameIdx = lowerHeaders.indexOfFirst { it.contains("nama") }
        val noteIdx = lowerHeaders.indexOfFirst {
            it.contains("catatan") || it.contains("keterangan") || it == "note" || it == "ket"
        }

        // Known title lookup map for smart matching when columns have no prefix or group header
        val knownTitleToType = buildKnownTitleLookup(
            gradePresets = gradePresets,
            existingGrades = existingGradesForClassSubject,
            classTemplateConfig = classTemplateConfig
        )

        // Existing session date lookup to prevent creating duplicate sessions on re-upload
        val existingDateMap = existingGradesForClassSubject
            .sortedByDescending { it.updatedAt }
            .associateBy({ GradeType.fromNameOrCode(it.type) to norm(it.title) }, { it.date })

        val fixedIndices = setOf(
            lowerHeaders.indexOfFirst { it == "no" || it == "no." || it == "nomor" },
            nisnIdx,
            nameIdx,
            lowerHeaders.indexOfFirst { it == "l/p" || it == "jk" || it.contains("kelamin") || it == "gender" },
            noteIdx
        ).filter { it >= 0 }.toSet()

        // Detect all assessment columns (multi-column mode)
        val columnMappings = mutableListOf<Pair<Int, GradeTemplateColumn>>()
        headers.forEachIndexed { colIdx, rawHeader ->
            if (colIdx in fixedIndices) return@forEachIndexed
            val clean = rawHeader.trim()
            if (clean.isEmpty()) return@forEachIndexed
            val lower = clean.lowercase()

            // Legacy single-column mode check
            if (lower == "nilai" || lower.contains("nilai (0-100)") || lower == "skor" || lower == "score") {
                return@forEachIndexed
            }

            val groupType = groupRowCells.getOrNull(colIdx)?.let { parseGroupType(it) }
            val resolved = resolveAssessmentColumn(clean, groupType, knownTitleToType)
            if (resolved != null) {
                columnMappings.add(colIdx to resolved)
            }
        }

        // Fallback to legacy single-column format if no multi-column headers matched
        if (columnMappings.isEmpty()) {
            val singleScoreIdx = lowerHeaders.indexOfFirst {
                it.contains("nilai") || it.contains("skor") || it.contains("score")
            }
            require(singleScoreIdx >= 0) {
                "Tidak ditemukan kolom penilaian (T / UH / Ujian maupun Nilai 0-100) dalam file."
            }
            columnMappings.add(
                singleScoreIdx to GradeTemplateColumn(
                    type = fallbackType,
                    title = fallbackTitle.trim().ifEmpty { fallbackType.presets.first() }
                )
            )
        }

        val classStudents = allStudents.filter { it.classId == activeClass.id }
        val byNisn = classStudents.associateBy { norm(it.nisn) }
        val byName = classStudents.associateBy { norm(it.fullName) }

        val validRows = mutableListOf<ImportedGradeRow>()
        val skippedRows = mutableListOf<String>()
        val seenKeys = mutableSetOf<Triple<Long, GradeType, String>>()

        for (i in (headerRowIdx + 1) until rawRows.size) {
            val row = rawRows[i]
            val lineNum = row.rowNumber
            val cols = row.cells

            val nisn = if (nisnIdx >= 0) cols.getOrNull(nisnIdx)?.trim().orEmpty() else ""
            val name = if (nameIdx >= 0) cols.getOrNull(nameIdx)?.trim().orEmpty() else ""
            val note = if (noteIdx >= 0) cols.getOrNull(noteIdx)?.trim().orEmpty() else ""

            val anyScorePresent = columnMappings.any { (idx, _) ->
                cols.getOrNull(idx)?.trim().orEmpty().isNotEmpty()
            }
            if (nisn.isEmpty() && name.isEmpty() && !anyScorePresent) continue

            val matched = byNisn[norm(nisn)] ?: byName[norm(name)]
            if (matched == null) {
                if (nisn.isNotEmpty() || name.isNotEmpty()) {
                    skippedRows.add("Baris $lineNum: Siswa \"${name.ifEmpty { nisn }}\" tidak ada di kelas ${activeClass.name}.")
                }
                continue
            }

            columnMappings.forEach { (colIdx, targetCol) ->
                val rawScore = cols.getOrNull(colIdx)?.trim().orEmpty()
                if (rawScore.isBlank()) return@forEach

                val parsedScore = rawScore.replace(',', '.').toDoubleOrNull()
                if (parsedScore == null || parsedScore !in 0.0..100.0) {
                    skippedRows.add(
                        "Baris $lineNum (${targetCol.title}): Nilai \"$rawScore\" tidak valid untuk ${matched.fullName}."
                    )
                    return@forEach
                }

                val dedupKey = Triple(matched.id, targetCol.type, targetCol.normalizedKey)
                if (!seenKeys.add(dedupKey)) return@forEach

                val sessionDate = existingDateMap[targetCol.type to targetCol.normalizedKey] ?: defaultDate
                validRows.add(
                    ImportedGradeRow(
                        rowNumber = lineNum,
                        studentId = matched.id,
                        nisn = matched.nisn,
                        studentName = matched.fullName,
                        type = targetCol.type,
                        title = targetCol.title,
                        date = sessionDate,
                        score = parsedScore,
                        note = note
                    )
                )
            }
        }

        require(validRows.isNotEmpty()) {
            "Tidak ada nilai valid (0–100) yang terisi untuk kelas ${activeClass.name}."
        }

        val usedCols = columnMappings
            .map { it.second }
            .filter { col -> validRows.any { it.type == col.type && norm(it.title) == col.normalizedKey } }
            .distinctBy { it.type to it.normalizedKey }

        GradeTemplatePreview(
            classId = activeClass.id,
            className = activeClass.name,
            teacherSubjectId = activeTs.id,
            subjectLabel = "${activeTs.subjectName} — ${activeTs.teacherName}",
            defaultDate = defaultDate,
            detectedColumns = usedCols,
            validRows = validRows,
            skippedRows = skippedRows
        )
    }

    fun previewToEntities(preview: GradeTemplatePreview): List<GradeEntity> {
        val now = System.currentTimeMillis()
        return preview.validRows.map { row ->
            GradeEntity(
                studentId = row.studentId,
                classId = preview.classId,
                teacherSubjectId = preview.teacherSubjectId,
                type = row.type.name,
                title = row.title,
                date = row.date,
                score = row.score,
                note = row.note,
                updatedAt = now
            )
        }
    }

    fun formatScore(score: Double?): String {
        if (score == null) return "-"
        return if (score % 1.0 == 0.0) {
            score.toInt().toString()
        } else {
            String.format(Locale("id", "ID"), "%.1f", score)
        }
    }

    private fun formatNumericPlain(score: Double): String {
        return if (score % 1.0 == 0.0) {
            score.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", score)
        }
    }

    private fun buildKnownTitleLookup(
        gradePresets: Map<GradeType, List<String>>,
        existingGrades: List<GradeDetailRecord>,
        classTemplateConfig: ClassGradeTemplateCounts? = null
    ): Map<String, GradeType> {
        val map = mutableMapOf<String, GradeType>()
        GradeType.entries.forEach { type ->
            type.presets.forEach { map[norm(it)] = type }
            gradePresets[type].orEmpty().forEach { map[norm(it)] = type }
            classTemplateConfig?.namesFor(type).orEmpty().forEach { map[norm(it)] = type }
        }
        existingGrades.forEach { rec ->
            map.putIfAbsent(norm(rec.title), GradeType.fromNameOrCode(rec.type))
        }
        return map
    }

    private fun forwardFillGroupHeaders(cells: List<String>, targetSize: Int): List<String> {
        val result = MutableList(targetSize) { "" }
        var active = ""
        for (i in 0 until targetSize) {
            val raw = cells.getOrNull(i)?.trim().orEmpty()
            if (raw.isNotEmpty()) {
                active = if (parseGroupType(raw) != null) raw else ""
            }
            result[i] = active
        }
        return result
    }

    private fun parseGroupType(raw: String): GradeType? {
        val clean = raw.trim().lowercase()
        return when {
            clean.isEmpty() -> null
            clean.contains("identitas") || clean.contains("catatan") || clean.contains("keterangan") -> null
            clean.contains("ulangan") || clean == "uh" || clean.startsWith("uh ") || clean.contains("(uh)") ->
                GradeType.ULANGAN_HARIAN
            clean.contains("ujian") || clean.contains("pts") || clean.contains("pas") || clean.contains("pat") ->
                GradeType.UJIAN
            clean.contains("tugas") || clean == "t" || clean.startsWith("t ") || clean.contains("(t)") ->
                GradeType.TUGAS
            else -> null
        }
    }

    private fun resolveAssessmentColumn(
        rawHeader: String,
        groupType: GradeType?,
        knownTitleToType: Map<String, GradeType>
    ): GradeTemplateColumn? {
        val clean = rawHeader.trim()
        if (clean.isEmpty()) return null

        // Pattern 1: Explicit prefix such as "T: T1", "UH: Bab 1", "Ujian: PTS", "Tugas: PR 1"
        val colonIdx = clean.indexOf(':')
        if (colonIdx > 0 && colonIdx < clean.length - 1) {
            val prefix = clean.substring(0, colonIdx).trim().lowercase()
            val titlePart = clean.substring(colonIdx + 1).trim()
            val prefixType = when {
                prefix in listOf("t", "tugas") -> GradeType.TUGAS
                prefix in listOf("uh", "ulangan", "ulangan harian") -> GradeType.ULANGAN_HARIAN
                prefix in listOf("ujian", "uj", "exam") -> GradeType.UJIAN
                else -> null
            }
            if (prefixType != null && titlePart.isNotEmpty()) {
                return GradeTemplateColumn(prefixType, titlePart)
            }
        }

        // Pattern 2: Merged category group header above this column in .xlsx
        if (groupType != null) {
            return GradeTemplateColumn(groupType, clean)
        }

        // Pattern 3: Match against configured presets or existing saved titles
        val key = norm(clean)
        knownTitleToType[key]?.let { matchedType ->
            return GradeTemplateColumn(matchedType, clean)
        }

        // Pattern 4: Common Indonesian school naming heuristics (T1, UH2, PTS, PAS, PAT, US)
        val lower = clean.lowercase()
        val inferredType = when {
            Regex("^uh\\s*\\d*.*").matches(lower) || lower.contains("ulangan") -> GradeType.ULANGAN_HARIAN
            lower in listOf("pts", "pas", "pat", "us", "uts", "uas") || lower.contains("ujian") -> GradeType.UJIAN
            Regex("^t\\s*\\d+.*").matches(lower) || lower.contains("tugas") -> GradeType.TUGAS
            else -> null
        }
        return inferredType?.let { GradeTemplateColumn(it, clean) }
    }

    private fun detectDelimiter(line: String): Char {
        val semis = line.count { it == ';' }
        val commas = line.count { it == ',' }
        val tabs = line.count { it == '\t' }
        return when {
            tabs > commas && tabs > semis -> '\t'
            semis > commas -> ';'
            else -> ','
        }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    out.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }

    private fun csvEscape(value: String): String {
        val safe = value.replace("\r", " ").replace("\n", " ")
        return if (safe.contains(',') || safe.contains(';') || safe.contains('"')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else safe
    }

    private fun norm(value: String): String = value.trim().lowercase().replace(Regex("\\s+"), " ")
}
