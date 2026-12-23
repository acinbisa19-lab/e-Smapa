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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.entity.AttendanceDetailRecord
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeSessionSummary
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.SessionSummary
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.StudentRecapRow
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.ui.components.AttendanceDonutChart
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPillChip
import com.example.ui.components.statusAccentColor
import com.example.ui.theme.HadirColor
import com.example.ui.theme.SakitColor
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReportPeriod
import com.example.util.DateUtils
import com.example.util.ExcelReportGenerator
import com.example.util.GradePdfReportPayload
import com.example.util.PdfReportGenerator
import com.example.util.PdfReportPayload

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    settings: AppSettings,
    classes: List<SchoolClassEntity>,
    students: List<StudentEntity>,
    teacherSubjects: List<TeacherSubjectEntity>,
    allDetails: List<AttendanceDetailRecord>,
    gradeDetails: List<GradeDetailRecord> = emptyList(),
    isBusy: Boolean,
    onExportPdf: (Uri, PdfReportPayload) -> Unit,
    onExportExcel: (Uri, PdfReportPayload) -> Unit = { _, _ -> },
    onExportGradePdf: (Uri, GradePdfReportPayload) -> Unit = { _, _ -> },
    onExportGradeExcel: (Uri, GradePdfReportPayload) -> Unit = { _, _ -> },
    onOpenSession: (SessionSummary) -> Unit,
    onDeleteSession: (SessionSummary) -> Unit,
    onOpenGradeSession: (GradeSessionSummary) -> Unit = {},
    onUpdateGradeSessionMeta: (GradeSessionSummary, GradeType, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteGradeSession: (GradeSessionSummary) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Absensi, 1 = Penilaian
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.BULANAN) }
    var selectedClassId by remember { mutableLongStateOf(0L) }
    var selectedTsId by remember { mutableLongStateOf(0L) }
    var selectedStudentId by remember { mutableLongStateOf(0L) }
    var startDate by remember { mutableStateOf(DateUtils.startOfMonthIso()) }
    var endDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(true) }
    var sessionToDelete by remember { mutableStateOf<SessionSummary?>(null) }

    val activeDateRange = remember(selectedPeriod, startDate, endDate) {
        val today = DateUtils.todayIso()
        when (selectedPeriod) {
            ReportPeriod.HARIAN -> today to today
            ReportPeriod.MINGGUAN -> DateUtils.startOfWeekIso() to today
            ReportPeriod.BULANAN -> DateUtils.startOfMonthIso() to today
            ReportPeriod.PER_SISWA -> "2000-01-01" to "2099-12-31"
            ReportPeriod.KUSTOM -> {
                if (startDate <= endDate) startDate to endDate else endDate to startDate
            }
        }
    }

    val filteredRecords = remember(
        allDetails,
        activeDateRange,
        selectedClassId,
        selectedTsId,
        selectedStudentId
    ) {
        allDetails.filter { rec ->
            val inRange = rec.date >= activeDateRange.first && rec.date <= activeDateRange.second
            val matchClass = selectedClassId == 0L || rec.classId == selectedClassId
            val matchTs = selectedTsId == 0L || rec.teacherSubjectId == selectedTsId
            val matchStudent = selectedStudentId == 0L || rec.studentId == selectedStudentId
            inRange && matchClass && matchTs && matchStudent
        }
    }

    val summary = remember(filteredRecords) { MainViewModel.summarizeDetails(filteredRecords) }
    val studentRows = remember(filteredRecords) { MainViewModel.buildStudentRecapRows(filteredRecords) }
    val sessionSummaries = remember(filteredRecords) { MainViewModel.buildSessionSummaries(filteredRecords) }

    val periodLabel = remember(selectedPeriod, activeDateRange) {
        when (selectedPeriod) {
            ReportPeriod.HARIAN -> "Harian (${DateUtils.isoToDisplayShort(activeDateRange.first)})"
            ReportPeriod.MINGGUAN -> "Mingguan (${DateUtils.isoToDisplayShort(activeDateRange.first)} - ${DateUtils.isoToDisplayShort(activeDateRange.second)})"
            ReportPeriod.BULANAN -> "Bulanan (${DateUtils.isoToDisplayShort(activeDateRange.first)} - ${DateUtils.isoToDisplayShort(activeDateRange.second)})"
            ReportPeriod.PER_SISWA -> "Semua Periode (Siswa)"
            ReportPeriod.KUSTOM -> "${DateUtils.isoToDisplayShort(activeDateRange.first)} - ${DateUtils.isoToDisplayShort(activeDateRange.second)}"
        }
    }

    val classOptions = remember(classes) {
        listOf(SchoolClassEntity(id = 0L, name = "Semua Kelas", gradeLevel = "-")) + classes
    }
    val tsOptions = remember(teacherSubjects) {
        listOf(TeacherSubjectEntity(id = 0L, teacherName = "Semua Guru", subjectName = "Semua Mapel")) + teacherSubjects
    }
    val studentOptions = remember(students, selectedClassId) {
        val scoped = if (selectedClassId == 0L) students else students.filter { it.classId == selectedClassId }
        listOf(StudentEntity(id = 0L, nisn = "-", fullName = "Semua Siswa", gender = "L", classId = 0L)) + scoped
    }

    val pdfPayload = remember(
        settings,
        selectedPeriod,
        periodLabel,
        selectedClassId,
        selectedTsId,
        summary,
        studentRows,
        classes,
        teacherSubjects
    ) {
        val cls = classes.firstOrNull { it.id == selectedClassId }
        val ts = teacherSubjects.firstOrNull { it.id == selectedTsId }
        PdfReportPayload(
            title = "Laporan Rekap Absensi Siswa",
            periodLabel = periodLabel,
            classLabel = cls?.name ?: "Semua Kelas",
            subjectLabel = ts?.subjectName ?: "Semua Mata Pelajaran",
            teacherLabel = ts?.teacherName ?: "Semua Guru",
            summary = summary,
            rows = studentRows,
            settings = settings
        )
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            onExportPdf(uri, pdfPayload)
        }
    }

    val createExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelReportGenerator.MIME_XLSX)
    ) { uri ->
        if (uri != null) {
            onExportExcel(uri, pdfPayload)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Segmented switcher: Absensi | Penilaian
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        ) {
            SegmentedButton(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = {
                    SegmentedButtonDefaults.Icon(active = activeTab == 0) {
                        Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                },
                modifier = Modifier.testTag("report_tab_absensi")
            ) {
                Text("Absensi", maxLines = 1)
            }
            SegmentedButton(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = {
                    SegmentedButtonDefaults.Icon(active = activeTab == 1) {
                        Icon(Icons.Rounded.Grading, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                },
                modifier = Modifier.testTag("report_tab_penilaian")
            ) {
                Text("Penilaian", maxLines = 1)
            }
        }

        if (activeTab == 1) {
            GradeReportContent(
                settings = settings,
                classes = classes,
                students = students,
                teacherSubjects = teacherSubjects,
                allGradeDetails = gradeDetails,
                isBusy = isBusy,
                onExportGradePdf = onExportGradePdf,
                onExportGradeExcel = onExportGradeExcel,
                onOpenGradeSession = onOpenGradeSession,
                onUpdateGradeSessionMeta = onUpdateGradeSessionMeta,
                onDeleteGradeSession = onDeleteGradeSession,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            if (isBusy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

        // Period Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportPeriod.entries) { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.label) },
                        modifier = Modifier.testTag("period_chip_${period.name}")
                    )
                }
            }
        }

        // Filter Panel Toggle & Card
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
                            Text("Filter Laporan", style = MaterialTheme.typography.titleSmall)
                        }
                        TextButton(onClick = { showFilters = !showFilters }) {
                            Text(if (showFilters) "Sembunyikan" else "Tampilkan")
                        }
                    }

                    if (showFilters) {
                        if (selectedPeriod == ReportPeriod.KUSTOM) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { pickingStartDate = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Dari: ${DateUtils.isoToDisplayShort(startDate)}", maxLines = 1)
                                }
                                TextButton(
                                    onClick = { pickingEndDate = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("S/d: ${DateUtils.isoToDisplayShort(endDate)}", maxLines = 1)
                                }
                            }
                        }

                        DropdownPickerField(
                            label = "Kelas",
                            selectedText = classOptions.firstOrNull { it.id == selectedClassId }?.name ?: "Semua Kelas",
                            options = classOptions,
                            optionLabel = { it.name },
                            onSelect = {
                                selectedClassId = it.id
                                selectedStudentId = 0L
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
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
                        DropdownPickerField(
                            label = "Siswa",
                            selectedText = studentOptions.firstOrNull { it.id == selectedStudentId }?.fullName ?: "Semua Siswa",
                            options = studentOptions,
                            optionLabel = { if (it.id == 0L) "Semua Siswa" else "${it.fullName} (${it.nisn})" },
                            onSelect = { selectedStudentId = it.id },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Export PDF Button & Stats Summary Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AttendanceDonutChart(summary = summary, size = 100.dp, strokeWidth = 12.dp)
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPillChip(AttendanceStatus.HADIR, summary.hadir, Modifier.weight(1f))
                                StatusPillChip(AttendanceStatus.IZIN, summary.izin, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPillChip(AttendanceStatus.SAKIT, summary.sakit, Modifier.weight(1f))
                                StatusPillChip(AttendanceStatus.ALPA, summary.alpa, Modifier.weight(1f))
                            }
                            Text(
                                text = "Total catatan: ${summary.total} • ${sessionSummaries.size} sesi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Unduh / Ekspor Laporan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                createPdfLauncher.launch(PdfReportGenerator.suggestedFileName(selectedPeriod.label))
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                createExcelLauncher.launch(ExcelReportGenerator.suggestedAttendanceFileName(selectedPeriod.label))
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HadirColor),
                            border = BorderStroke(1.dp, HadirColor.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_excel_button")
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel (.xlsx)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Student Recap Data Table
        item {
            Text(
                text = "Tabel Rekap Kehadiran Siswa (${studentRows.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (studentRows.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Assessment,
                    title = "Belum Ada Data pada Filter Ini",
                    description = "Ubah rentang tanggal atau filter kelas/guru/siswa, atau isi absensi baru terlebih dahulu."
                )
            }
        } else {
            item {
                RecapDataTable(rows = studentRows)
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Riwayat Sesi Absensi (${sessionSummaries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            items(
                items = sessionSummaries,
                key = { "${it.classId}_${it.teacherSubjectId}_${it.date}_${it.session}" }
            ) { session ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${session.className} • ${session.subjectName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${session.teacherName} • ${session.session}",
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
                            IconButton(onClick = { onOpenSession(session) }) {
                                Icon(
                                    Icons.Rounded.EditCalendar,
                                    contentDescription = "Buka dan ubah sesi ini",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { sessionToDelete = session }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus sesi ini",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPillChip(AttendanceStatus.HADIR, session.hadir)
                            StatusPillChip(AttendanceStatus.IZIN, session.izin)
                            StatusPillChip(AttendanceStatus.SAKIT, session.sakit)
                            StatusPillChip(AttendanceStatus.ALPA, session.alpa)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (pickingStartDate) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startDate = DateUtils.millisToIso(it) }
                    pickingStartDate = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { endDate = DateUtils.millisToIso(it) }
                    pickingEndDate = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }

    sessionToDelete?.let { session ->
        ConfirmDeleteDialog(
            title = "Hapus Riwayat Sesi?",
            message = "Hapus absensi kelas ${session.className} (${session.subjectName}) tanggal ${DateUtils.isoToDisplayShort(session.date)} ${session.session}?",
            onConfirm = {
                onDeleteSession(session)
                sessionToDelete = null
            },
            onDismiss = { sessionToDelete = null }
        )
    }
}

@Composable
private fun RecapDataTable(rows: List<StudentRecapRow>) {
    val scrollState = rememberScrollState()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            // Header
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableHeaderCell("No", 34)
                TableHeaderCell("NISN", 92)
                TableHeaderCell("Nama Siswa", 170, TextAlign.Start)
                TableHeaderCell("Kelas", 78)
                TableHeaderCell("H", 38)
                TableHeaderCell("I", 38)
                TableHeaderCell("S", 38)
                TableHeaderCell("A", 38)
                TableHeaderCell("%", 64)
            }
            // Body rows
            rows.forEachIndexed { index, row ->
                val bgColor = if (index % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow
                else MaterialTheme.colorScheme.surface
                Row(
                    modifier = Modifier
                        .background(bgColor)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableBodyCell("${index + 1}", 34)
                    TableBodyCell(row.nisn, 92)
                    TableBodyCell(row.fullName, 170, TextAlign.Start, bold = true)
                    TableBodyCell(row.className, 78)
                    TableBodyCell(row.hadir.toString(), 38, color = statusAccentColor(AttendanceStatus.HADIR), bold = true)
                    TableBodyCell(row.izin.toString(), 38, color = statusAccentColor(AttendanceStatus.IZIN))
                    TableBodyCell(row.sakit.toString(), 38, color = statusAccentColor(AttendanceStatus.SAKIT))
                    TableBodyCell(row.alpa.toString(), 38, color = statusAccentColor(AttendanceStatus.ALPA))
                    TableBodyCell(
                        DateUtils.formatPercent(row.percentage),
                        64,
                        bold = true,
                        color = if (row.percentage >= 85f) HadirColor else SakitColor
                    )
                }
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, widthDp: Int, align: TextAlign = TextAlign.Center) {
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
private fun TableBodyCell(
    text: String,
    widthDp: Int,
    align: TextAlign = TextAlign.Center,
    bold: Boolean = false,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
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
