package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeSessionSummary
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.StudentGradeRecapRow
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AlpaColor
import com.example.ui.theme.HadirColor
import com.example.ui.theme.SakitColor
import com.example.ui.theme.TugasColor
import com.example.ui.theme.UHColor
import com.example.ui.theme.UjianColor
import com.example.ui.viewmodel.MainViewModel
import com.example.util.DateUtils
import com.example.util.ExcelReportGenerator
import com.example.util.GradeCsvTemplateManager
import com.example.util.GradeExportScope
import com.example.util.GradePdfReportGenerator
import com.example.util.GradePdfReportPayload

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradeReportContent(
    settings: AppSettings,
    classes: List<SchoolClassEntity>,
    students: List<StudentEntity>,
    teacherSubjects: List<TeacherSubjectEntity>,
    allGradeDetails: List<GradeDetailRecord>,
    isBusy: Boolean,
    onExportGradePdf: (Uri, GradePdfReportPayload) -> Unit,
    onExportGradeExcel: (Uri, GradePdfReportPayload) -> Unit = { _, _ -> },
    onOpenGradeSession: (GradeSessionSummary) -> Unit,
    onUpdateGradeSessionMeta: (GradeSessionSummary, GradeType, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteGradeSession: (GradeSessionSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedScope by remember { mutableStateOf(GradeExportScope.SEMUA) }
    var selectedTypeFilter by remember { mutableStateOf<GradeType?>(null) } // null = Semua
    var selectedClassId by remember { mutableLongStateOf(0L) }
    var selectedTsId by remember { mutableLongStateOf(0L) }
    var selectedStudentId by remember { mutableLongStateOf(0L) }
    var studentFilterClassId by remember { mutableLongStateOf(0L) } // 0L = Semua Kelas
    var showFilters by remember { mutableStateOf(true) }
    var sessionToEditMeta by remember { mutableStateOf<GradeSessionSummary?>(null) }
    var sessionToDelete by remember { mutableStateOf<GradeSessionSummary?>(null) }

    val sortedStudents = remember(students) {
        students.sortedBy { it.fullName }
    }

    val studentFilterClassOptions = remember(classes) {
        listOf(SchoolClassEntity(id = 0L, name = "Semua Kelas", gradeLevel = "-")) + classes
    }

    val filteredStudentsForPicker = remember(sortedStudents, studentFilterClassId) {
        if (studentFilterClassId == 0L) {
            sortedStudents
        } else {
            sortedStudents.filter { it.classId == studentFilterClassId }
        }
    }

    LaunchedEffect(classes) {
        if (selectedClassId == 0L && classes.isNotEmpty()) {
            selectedClassId = classes.first().id
        } else if (selectedClassId != 0L && classes.none { it.id == selectedClassId }) {
            selectedClassId = classes.firstOrNull()?.id ?: 0L
        }
        if (studentFilterClassId != 0L && classes.none { it.id == studentFilterClassId }) {
            studentFilterClassId = 0L
        }
    }

    LaunchedEffect(filteredStudentsForPicker) {
        if (selectedStudentId == 0L && filteredStudentsForPicker.isNotEmpty()) {
            selectedStudentId = filteredStudentsForPicker.first().id
        } else if (selectedStudentId != 0L && filteredStudentsForPicker.none { it.id == selectedStudentId }) {
            selectedStudentId = filteredStudentsForPicker.firstOrNull()?.id ?: 0L
        }
    }

    val selectedClassEntity = remember(classes, selectedClassId) {
        classes.firstOrNull { it.id == selectedClassId }
    }
    val selectedStudentEntity = remember(filteredStudentsForPicker, selectedStudentId) {
        filteredStudentsForPicker.firstOrNull { it.id == selectedStudentId }
    }
    val selectedStudentClassName = remember(classes, selectedStudentEntity) {
        selectedStudentEntity?.let { st -> classes.firstOrNull { it.id == st.classId }?.name }.orEmpty()
    }

    val filteredRecords = remember(
        allGradeDetails,
        selectedScope,
        selectedTypeFilter,
        selectedClassId,
        selectedTsId,
        selectedStudentId
    ) {
        allGradeDetails.filter { rec ->
            val matchType = selectedTypeFilter == null || GradeType.fromNameOrCode(rec.type) == selectedTypeFilter
            val matchTs = selectedTsId == 0L || rec.teacherSubjectId == selectedTsId
            val matchScope = when (selectedScope) {
                GradeExportScope.PER_SISWA -> rec.studentId == selectedStudentId
                GradeExportScope.PER_KELAS -> rec.classId == selectedClassId
                GradeExportScope.SEMUA -> true
            }
            matchType && matchTs && matchScope
        }
    }

    val summary = remember(filteredRecords) { MainViewModel.summarizeGrades(filteredRecords) }
    val studentRows = remember(filteredRecords) { MainViewModel.buildStudentGradeRecapRows(filteredRecords) }
    val sessionSummaries = remember(filteredRecords) { MainViewModel.buildGradeSessionSummaries(filteredRecords) }

    val scopeLabel = remember(selectedScope, selectedClassEntity, selectedStudentEntity) {
        when (selectedScope) {
            GradeExportScope.PER_SISWA -> selectedStudentEntity?.fullName?.let { "Siswa: $it" } ?: "Siswa"
            GradeExportScope.PER_KELAS -> selectedClassEntity?.name?.let { "Kelas: $it" } ?: "Kelas"
            GradeExportScope.SEMUA -> "Semua Kelas & Siswa"
        }
    }

    val typeFilterLabel = selectedTypeFilter?.let { "${it.label} (${it.code})" } ?: "Semua (T, UH, Ujian)"

    val tsOptions = remember(teacherSubjects) {
        listOf(TeacherSubjectEntity(id = 0L, teacherName = "Semua Guru", subjectName = "Semua Mapel")) + teacherSubjects
    }

    val exportScopeDetail = remember(selectedScope, selectedClassEntity, selectedStudentEntity) {
        when (selectedScope) {
            GradeExportScope.PER_SISWA -> selectedStudentEntity?.fullName.orEmpty()
            GradeExportScope.PER_KELAS -> selectedClassEntity?.name.orEmpty()
            GradeExportScope.SEMUA -> ""
        }
    }

    val pdfPayload = remember(
        settings,
        typeFilterLabel,
        selectedTsId,
        teacherSubjects,
        selectedScope,
        selectedClassEntity,
        selectedStudentEntity,
        selectedStudentClassName,
        summary,
        studentRows,
        filteredRecords
    ) {
        val ts = teacherSubjects.firstOrNull { it.id == selectedTsId }
        val title = when (selectedScope) {
            GradeExportScope.PER_SISWA -> "Laporan Rincian Nilai Siswa"
            GradeExportScope.PER_KELAS -> "Laporan Rekap Nilai Kelas"
            GradeExportScope.SEMUA -> "Laporan Rekap Nilai Keseluruhan"
        }
        val classLbl = when (selectedScope) {
            GradeExportScope.PER_SISWA -> selectedStudentClassName.ifBlank { "-" }
            GradeExportScope.PER_KELAS -> selectedClassEntity?.name ?: "Belum dipilih"
            GradeExportScope.SEMUA -> "Semua Kelas"
        }
        val studentLbl = when (selectedScope) {
            GradeExportScope.PER_SISWA -> selectedStudentEntity?.let { "${it.fullName} (${it.nisn})" } ?: "Belum dipilih"
            else -> "Semua Siswa"
        }
        GradePdfReportPayload(
            title = title,
            periodLabel = "Semua Periode",
            classLabel = classLbl,
            subjectLabel = ts?.subjectName ?: "Semua Mata Pelajaran",
            teacherLabel = ts?.teacherName ?: "Semua Guru",
            typeFilterLabel = typeFilterLabel,
            summary = summary,
            rows = studentRows,
            settings = settings,
            scope = selectedScope,
            studentLabel = studentLbl,
            detailRecords = if (selectedScope == GradeExportScope.PER_SISWA) filteredRecords else emptyList()
        )
    }

    val canExport = when (selectedScope) {
        GradeExportScope.PER_SISWA -> selectedStudentEntity != null
        GradeExportScope.PER_KELAS -> selectedClassEntity != null
        GradeExportScope.SEMUA -> true
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) onExportGradePdf(uri, pdfPayload)
    }

    val createExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelReportGenerator.MIME_XLSX)
    ) { uri ->
        if (uri != null) onExportGradeExcel(uri, pdfPayload)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isBusy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        // Scope Chips: Siswa / Kelas / Semua
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradeExportScope.entries.forEach { scope ->
                    FilterChip(
                        selected = selectedScope == scope,
                        onClick = { selectedScope = scope },
                        label = {
                            Text(
                                text = scope.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grade_scope_chip_${scope.name}")
                    )
                }
            }
        }

        // Grade Type Filter Chips: Semua / T / UH / Ujian
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedTypeFilter == null,
                        onClick = { selectedTypeFilter = null },
                        label = { Text("Semua Nilai") },
                        modifier = Modifier.testTag("grade_filter_ALL")
                    )
                }
                items(GradeType.entries) { type ->
                    FilterChip(
                        selected = selectedTypeFilter == type,
                        onClick = { selectedTypeFilter = type },
                        label = { Text("${type.code} • ${type.label}") },
                        modifier = Modifier.testTag("grade_filter_${type.code}")
                    )
                }
            }
        }

        // Filter Panel
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FilterAlt, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Filter Laporan Nilai", style = MaterialTheme.typography.titleSmall)
                        }
                        TextButton(onClick = { showFilters = !showFilters }) {
                            Text(if (showFilters) "Sembunyikan" else "Tampilkan")
                        }
                    }

                    if (showFilters) {
                        when (selectedScope) {
                            GradeExportScope.PER_SISWA -> {
                                if (classes.isNotEmpty()) {
                                    DropdownPickerField(
                                        label = "Kelas",
                                        selectedText = studentFilterClassOptions.firstOrNull { it.id == studentFilterClassId }?.name ?: "Semua Kelas",
                                        options = studentFilterClassOptions,
                                        optionLabel = { if (it.id == 0L) "Semua Kelas" else "${it.name} (${it.major})" },
                                        onSelect = { cls ->
                                            studentFilterClassId = cls.id
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("grade_student_filter_class_picker")
                                    )
                                }
                                if (sortedStudents.isEmpty()) {
                                    Text(
                                        text = "Belum ada data siswa untuk dipilih.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else if (filteredStudentsForPicker.isEmpty()) {
                                    Text(
                                        text = "Belum ada siswa di kelas yang dipilih.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    DropdownPickerField(
                                        label = "Pilih Siswa",
                                        selectedText = selectedStudentEntity?.let { st ->
                                            val clsName = classes.firstOrNull { it.id == st.classId }?.name.orEmpty()
                                            if (clsName.isNotBlank()) "${st.fullName} — $clsName" else st.fullName
                                        } ?: "Pilih siswa",
                                        options = filteredStudentsForPicker,
                                        optionLabel = { st ->
                                            val clsName = classes.firstOrNull { it.id == st.classId }?.name.orEmpty()
                                            if (studentFilterClassId == 0L && clsName.isNotBlank()) {
                                                "${st.fullName} (${st.nisn} • $clsName)"
                                            } else {
                                                "${st.fullName} (${st.nisn})"
                                            }
                                        },
                                        onSelect = { selectedStudentId = it.id },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("grade_student_picker")
                                    )
                                }
                            }
                            GradeExportScope.PER_KELAS -> {
                                if (classes.isEmpty()) {
                                    Text(
                                        text = "Belum ada data kelas untuk dipilih.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    DropdownPickerField(
                                        label = "Pilih Kelas",
                                        selectedText = selectedClassEntity?.name ?: "Pilih kelas",
                                        options = classes,
                                        optionLabel = { "${it.name} (${it.major})" },
                                        onSelect = { selectedClassId = it.id },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            GradeExportScope.SEMUA -> Unit
                        }

                        DropdownPickerField(
                            label = "Guru & Mata Pelajaran",
                            selectedText = tsOptions.firstOrNull { it.id == selectedTsId }?.let {
                                if (it.id == 0L) "Semua Guru & Mapel" else "${it.subjectName} — ${it.teacherName}"
                            } ?: "Semua Guru & Mapel",
                            options = tsOptions,
                            optionLabel = { if (it.id == 0L) "Semua Guru & Mapel" else "${it.subjectName} — ${it.teacherName}" },
                            onSelect = { selectedTsId = it.id },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // KPI Summary & Export PDF Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "$scopeLabel • $typeFilterLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GradeKpiBox(
                            code = "T",
                            value = GradeCsvTemplateManager.formatScore(summary.avgTugas),
                            accent = TugasColor,
                            container = gradeTypeContainerColor(GradeType.TUGAS),
                            modifier = Modifier.weight(1f)
                        )
                        GradeKpiBox(
                            code = "UH",
                            value = GradeCsvTemplateManager.formatScore(summary.avgUH),
                            accent = UHColor,
                            container = gradeTypeContainerColor(GradeType.ULANGAN_HARIAN),
                            modifier = Modifier.weight(1f)
                        )
                        GradeKpiBox(
                            code = "Ujian",
                            value = GradeCsvTemplateManager.formatScore(summary.avgUjian),
                            accent = UjianColor,
                            container = gradeTypeContainerColor(GradeType.UJIAN),
                            modifier = Modifier.weight(1f)
                        )
                        val avgOverall = summary.avgOverall
                        val overallAccent = if (avgOverall != null && avgOverall < 78.0) {
                            AlpaColor
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        GradeKpiBox(
                            code = "Akhir",
                            value = GradeCsvTemplateManager.formatScore(avgOverall),
                            accent = overallAccent,
                            container = if (avgOverall != null && avgOverall < 78.0) {
                                AlpaColor.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GradeAvgBar("Tugas (T)", summary.avgTugas, summary.countTugas, TugasColor)
                        GradeAvgBar("Ulangan Harian (UH)", summary.avgUH, summary.countUH, UHColor)
                        GradeAvgBar("Ujian", summary.avgUjian, summary.countUjian, UjianColor)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Total catatan nilai: ${summary.totalCount} • ${sessionSummaries.size} sesi penilaian",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Unduh / Ekspor Laporan Penilaian",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when (selectedScope) {
                            GradeExportScope.PER_SISWA -> "Siap unduh rincian ${selectedStudentEntity?.fullName ?: "siswa"} • ${filteredRecords.size} catatan nilai"
                            GradeExportScope.PER_KELAS -> "Siap unduh kelas ${selectedClassEntity?.name ?: "-"} • ${studentRows.size} siswa (${filteredRecords.size} catatan nilai)"
                            GradeExportScope.SEMUA -> "Siap unduh semua kelas & siswa • ${studentRows.size} siswa (${filteredRecords.size} catatan nilai)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                createPdfLauncher.launch(
                                    GradePdfReportGenerator.suggestedFileName(
                                        periodLabel = "Penilaian",
                                        scope = selectedScope,
                                        scopeDetail = exportScopeDetail
                                    )
                                )
                            },
                            enabled = !isBusy && canExport,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_grade_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                createExcelLauncher.launch(
                                    ExcelReportGenerator.suggestedGradeFileName(
                                        periodLabel = "Penilaian",
                                        scope = selectedScope,
                                        scopeDetail = exportScopeDetail
                                    )
                                )
                            },
                            enabled = !isBusy && canExport,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HadirColor),
                            border = BorderStroke(1.dp, HadirColor.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_grade_excel_button")
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel (.xlsx)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Student Grade Recap Table
        item {
            Text(
                text = "Tabel Rekap Nilai Siswa (${studentRows.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (studentRows.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Assessment,
                    title = "Belum Ada Nilai pada Filter Ini",
                    description = "Ubah filter jenis nilai atau cakupan (Siswa/Kelas/Semua) atau input nilai baru melalui menu Penilaian."
                )
            }
        } else {
            item {
                GradeRecapDataTable(rows = studentRows)
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Riwayat Sesi Penilaian (${sessionSummaries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            items(
                items = sessionSummaries,
                key = { "${it.classId}_${it.teacherSubjectId}_${it.type}_${it.title}_${it.date}" }
            ) { session ->
                val gradeType = GradeType.fromNameOrCode(session.type)
                val accent = gradeTypeAccentColor(gradeType)
                val container = gradeTypeContainerColor(gradeType)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = container
                            ) {
                                Text(
                                    text = gradeType.code,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${session.title} • ${session.className} (${session.subjectName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = session.teacherName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = DateUtils.isoToDisplayFull(session.date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onOpenGradeSession(session) }) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Buka dan ubah nilai sesi ini",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { sessionToEditMeta = session }) {
                                Icon(
                                    Icons.Rounded.CalendarToday,
                                    contentDescription = "Edit jenis, judul, atau tanggal sesi ini",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { sessionToDelete = session }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus sesi penilaian ini",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SessionMetricPill("Siswa: ${session.studentCount}", MaterialTheme.colorScheme.onSurfaceVariant)
                            SessionMetricPill("Rata²: ${GradeCsvTemplateManager.formatScore(session.avgScore)}", accent)
                            SessionMetricPill("Maks: ${GradeCsvTemplateManager.formatScore(session.maxScore)}", HadirColor)
                            SessionMetricPill("Min: ${GradeCsvTemplateManager.formatScore(session.minScore)}", SakitColor)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    sessionToEditMeta?.let { session ->
        EditGradeSessionMetaDialog(
            session = session,
            gradePresets = settings.gradePresets,
            onSave = { newType, newTitle, newDate ->
                onUpdateGradeSessionMeta(session, newType, newTitle, newDate)
                sessionToEditMeta = null
            },
            onDismiss = { sessionToEditMeta = null }
        )
    }

    sessionToDelete?.let { session ->
        val t = GradeType.fromNameOrCode(session.type)
        ConfirmDeleteDialog(
            title = "Hapus Riwayat Penilaian?",
            message = "Hapus nilai ${t.code} (${session.title}) kelas ${session.className} (${session.subjectName}) tanggal ${DateUtils.isoToDisplayShort(session.date)}?",
            onConfirm = {
                onDeleteGradeSession(session)
                sessionToDelete = null
            },
            onDismiss = { sessionToDelete = null }
        )
    }
}

@Composable
private fun GradeKpiBox(
    code: String,
    value: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = container
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
            Text(
                text = code,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GradeAvgBar(
    label: String,
    avg: Double?,
    count: Int,
    accent: Color
) {
    val fraction = ((avg ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$label ($count nilai)",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = GradeCsvTemplateManager.formatScore(avg),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

@Composable
private fun SessionMetricPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun GradeRecapDataTable(rows: List<StudentGradeRecapRow>) {
    val scrollState = rememberScrollState()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GradeTableHeader("No", 34)
                GradeTableHeader("NISN", 92)
                GradeTableHeader("Nama Siswa", 170, TextAlign.Start)
                GradeTableHeader("Kelas", 78)
                GradeTableHeader("T", 54)
                GradeTableHeader("UH", 54)
                GradeTableHeader("Ujian", 58)
                GradeTableHeader("Akhir", 60)
            }
            rows.forEachIndexed { index, row ->
                val bg = if (index % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow
                else MaterialTheme.colorScheme.surface
                val finalVal = row.finalScore
                Row(
                    modifier = Modifier
                        .background(bg)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GradeTableCell("${index + 1}", 34)
                    GradeTableCell(row.nisn, 92)
                    GradeTableCell(row.fullName, 170, TextAlign.Start, bold = true)
                    GradeTableCell(row.className, 78)
                    GradeTableCell(GradeCsvTemplateManager.formatScore(row.avgTugas), 54, color = TugasColor)
                    GradeTableCell(GradeCsvTemplateManager.formatScore(row.avgUH), 54, color = UHColor)
                    GradeTableCell(GradeCsvTemplateManager.formatScore(row.avgUjian), 58, color = UjianColor)
                    GradeTableCell(
                        GradeCsvTemplateManager.formatScore(finalVal),
                        60,
                        bold = true,
                        color = when {
                            finalVal == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            finalVal < 78.0 -> AlpaColor
                            else -> HadirColor
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GradeTableHeader(text: String, widthDp: Int, align: TextAlign = TextAlign.Center) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onPrimary,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier.width(widthDp.dp)
    )
}

@Composable
private fun GradeTableCell(
    text: String,
    widthDp: Int,
    align: TextAlign = TextAlign.Center,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        ),
        color = color,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(widthDp.dp)
    )
}
