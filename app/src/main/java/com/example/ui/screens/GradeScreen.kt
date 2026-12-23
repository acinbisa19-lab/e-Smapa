package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.GradeSessionSummary
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchInputField
import com.example.ui.theme.HadirColor
import com.example.ui.theme.SakitColor
import com.example.ui.theme.TugasColor
import com.example.ui.theme.TugasContainerDark
import com.example.ui.theme.TugasContainerLight
import com.example.ui.theme.UHColor
import com.example.ui.theme.UHContainerDark
import com.example.ui.theme.UHContainerLight
import com.example.ui.theme.UjianColor
import com.example.ui.theme.UjianContainerDark
import com.example.ui.theme.UjianContainerLight
import com.example.ui.viewmodel.GradeDraftEntry
import com.example.ui.viewmodel.GradeSessionUiState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Remove
import com.example.data.local.ClassGradeTemplateCounts
import com.example.data.local.entity.GradeDetailRecord
import com.example.util.DateUtils
import com.example.util.ExcelReportGenerator
import com.example.util.GradeCsvTemplateManager
import com.example.util.GradeTemplatePreview

@Composable
fun gradeTypeAccentColor(type: GradeType): Color = when (type) {
    GradeType.TUGAS -> TugasColor
    GradeType.ULANGAN_HARIAN -> UHColor
    GradeType.UJIAN -> UjianColor
}

@Composable
fun gradeTypeContainerColor(
    type: GradeType,
    darkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
): Color = when (type) {
    GradeType.TUGAS -> if (darkTheme) TugasContainerDark else TugasContainerLight
    GradeType.ULANGAN_HARIAN -> if (darkTheme) UHContainerDark else UHContainerLight
    GradeType.UJIAN -> if (darkTheme) UjianContainerDark else UjianContainerLight
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradeScreen(
    classes: List<SchoolClassEntity>,
    students: List<StudentEntity>,
    teacherSubjects: List<TeacherSubjectEntity>,
    state: GradeSessionUiState,
    onEnsureDefaults: () -> Unit,
    onSelectClass: (Long) -> Unit,
    onSelectTeacherSubject: (Long) -> Unit,
    onSelectType: (GradeType) -> Unit,
    onSelectTitle: (String) -> Unit,
    onSelectDate: (String) -> Unit,
    onSetStudentScore: (Long, String) -> Unit,
    onSetStudentNote: (Long, String) -> Unit,
    onFillAllEmpty: (String) -> Unit,
    onSaveGrades: () -> Unit,
    onGoToClasses: () -> Unit,
    onGoToTeachers: () -> Unit,
    savedSessions: List<GradeSessionSummary> = emptyList(),
    onOpenSavedSession: (GradeSessionSummary) -> Unit = {},
    onUpdateSessionMetadata: (GradeSessionSummary, GradeType, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteSavedSession: (GradeSessionSummary) -> Unit = {},
    onCancelEdit: () -> Unit = {},
    gradePresets: Map<GradeType, List<String>> = GradeType.defaultPresetsMap(),
    classTemplateCounts: Map<Long, ClassGradeTemplateCounts> = emptyMap(),
    allGradeDetails: List<GradeDetailRecord> = emptyList(),
    onAddGradePreset: (GradeType, String) -> Unit = { _, _ -> },
    onRenameGradePreset: (GradeType, String, String) -> Unit = { _, _, _ -> },
    onDeleteGradePreset: (GradeType, String) -> Unit = { _, _ -> },
    onResetGradePresets: (GradeType) -> Unit = {},
    isBusy: Boolean = false,
    pendingImportPreview: GradeTemplatePreview? = null,
    onExportTemplate: (Uri, Boolean, ClassGradeTemplateCounts?) -> Unit = { _, _, _ -> },
    onImportTemplateUri: (Uri) -> Unit = {},
    onConfirmImport: () -> Unit = {},
    onDismissImport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(classes, teacherSubjects) {
        onEnsureDefaults()
    }

    var searchQuery by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showFillDialog by remember { mutableStateOf(false) }
    var showExportFormatDialog by remember { mutableStateOf(false) }
    var showSavedSessionsDialog by remember { mutableStateOf(false) }
    var showManagePresetsDialog by remember { mutableStateOf(false) }
    var managePresetsInitialType by remember { mutableStateOf(state.type) }
    var sessionToEditMeta by remember { mutableStateOf<GradeSessionSummary?>(null) }
    var sessionToDelete by remember { mutableStateOf<GradeSessionSummary?>(null) }
    var noteEditingStudent by remember { mutableStateOf<StudentEntity?>(null) }

    val activePresets = remember(gradePresets, state.type) {
        gradePresets[state.type] ?: state.type.presets
    }

    val selectedClass = classes.firstOrNull { it.id == state.selectedClassId }
    val selectedTs = teacherSubjects.firstOrNull { it.id == state.selectedTeacherSubjectId }
    val classStudents = remember(students, state.selectedClassId) {
        students.filter { it.classId == state.selectedClassId }.sortedBy { it.fullName }
    }
    val filteredStudents = remember(classStudents, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) classStudents
        else classStudents.filter {
            it.fullName.lowercase().contains(q) || it.nisn.lowercase().contains(q)
        }
    }

    var pendingExportCounts by remember { mutableStateOf<ClassGradeTemplateCounts?>(null) }

    val exportTemplateXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelReportGenerator.MIME_XLSX)
    ) { uri ->
        if (uri != null) onExportTemplate(uri, true, pendingExportCounts)
    }

    val exportTemplateCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportTemplate(uri, false, pendingExportCounts)
    }

    val importTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportTemplateUri(uri)
    }

    val stats = remember(classStudents, state.drafts) {
        val validScores = mutableListOf<Double>()
        var invalidCount = 0
        classStudents.forEach { student ->
            val raw = state.drafts[student.id]?.scoreText.orEmpty()
            if (raw.isNotBlank()) {
                val parsed = raw.replace(',', '.').toDoubleOrNull()
                if (parsed == null || parsed !in 0.0..100.0) {
                    invalidCount++
                } else {
                    validScores.add(parsed)
                }
            }
        }
        GradeDraftStats(
            filledCount = validScores.size,
            totalCount = classStudents.size,
            invalidCount = invalidCount,
            avg = if (validScores.isEmpty()) null else validScores.average(),
            max = validScores.maxOrNull(),
            min = validScores.minOrNull()
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (classes.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Class,
                        title = "Belum Ada Data Kelas",
                        description = "Tambahkan minimal satu kelas terlebih dahulu sebelum mengisi nilai siswa.",
                        actionLabel = "Kelola Kelas",
                        onAction = onGoToClasses
                    )
                }
            } else if (teacherSubjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.School,
                        title = "Belum Ada Guru & Mapel",
                        description = "Tambahkan data guru dan mata pelajaran agar setiap penilaian tercatat lengkap.",
                        actionLabel = "Kelola Guru & Mapel",
                        onAction = onGoToTeachers
                    )
                }
            } else {
                // Session Selector Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pengaturan Sesi Penilaian",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FilledTonalButton(
                                    onClick = { showSavedSessionsDialog = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_edit_grade_sessions_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Edit (${savedSessions.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                            DropdownPickerField(
                                label = "Kelas",
                                selectedText = selectedClass?.name ?: "Pilih kelas",
                                options = classes,
                                optionLabel = { "${it.name} (${it.major})" },
                                onSelect = { onSelectClass(it.id) },
                                leadingIcon = Icons.Rounded.Class,
                                modifier = Modifier.fillMaxWidth()
                            )
                            DropdownPickerField(
                                label = "Guru & Mata Pelajaran",
                                selectedText = selectedTs?.let { "${it.subjectName} — ${it.teacherName}" }
                                    ?: "Pilih guru/mapel",
                                options = teacherSubjects,
                                optionLabel = { "${it.subjectName} — ${it.teacherName}" },
                                onSelect = { onSelectTeacherSubject(it.id) },
                                leadingIcon = Icons.Rounded.School,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Jenis Penilaian selector: T / UH / Ujian
                            Text(
                                text = "Jenis Penilaian",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GradeType.entries.forEach { option ->
                                    val selected = state.type == option
                                    val accent = gradeTypeAccentColor(option)
                                    val container = gradeTypeContainerColor(option)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectType(option) }
                                            .testTag("grade_type_${option.code}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) accent else container.copy(alpha = 0.6f),
                                        border = if (selected) null else BorderStroke(1.dp, accent.copy(alpha = 0.3f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = option.code,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) Color.White else accent,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) Color.White.copy(alpha = 0.9f) else accent.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Quick Title Presets header + Manage button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Nama ${state.type.label} (${state.type.code})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        managePresetsInitialType = state.type
                                        showManagePresetsDialog = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("manage_grade_presets_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Kelola Nama",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(activePresets, key = { it }) { preset ->
                                    FilterChip(
                                        selected = state.title.equals(preset, ignoreCase = true),
                                        onClick = { onSelectTitle(preset) },
                                        label = { Text(preset) },
                                        modifier = Modifier.testTag("grade_preset_$preset")
                                    )
                                }
                                item(key = "add_preset_chip") {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            managePresetsInitialType = state.type
                                            showManagePresetsDialog = true
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Tambah") },
                                        modifier = Modifier.testTag("add_grade_preset_chip")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.title,
                                    onValueChange = onSelectTitle,
                                    label = { Text("Kode / Judul") },
                                    placeholder = { Text("Mis. ${activePresets.firstOrNull() ?: state.type.code}") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("grade_title_input")
                                )

                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = DateUtils.isoToDisplayShort(state.date),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Tanggal") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.CalendarToday,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { showDatePicker = true }
                                            .testTag("grade_date_picker")
                                    )
                                }
                            }
                        }
                    }
                }

                // Template Download & Upload Card
                if (classStudents.isNotEmpty() && selectedClass != null && selectedTs != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.TableChart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Template Daftar Nilai (Semua Jenis)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Unduh 1 tabel lengkap Tugas (T), Ulangan Harian (UH), dan Ujian kelas ${selectedClass.name} format Excel (.xlsx) atau CSV, isi nilai 0–100, lalu unggah kembali.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showExportFormatDialog = true },
                                        enabled = !isBusy && !state.isSaving,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("download_grade_template_button")
                                    ) {
                                        Icon(
                                            Icons.Outlined.FileDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Unduh Template", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            importTemplateLauncher.launch(arrayOf("*/*"))
                                        },
                                        enabled = !isBusy && !state.isSaving,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("upload_grade_template_button")
                                    ) {
                                        Icon(
                                            Icons.Outlined.FileUpload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Upload File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Edit Mode / Existing Session banner
                item {
                    val editingOriginal = state.editingOriginalSession
                    AnimatedVisibility(visible = editingOriginal != null) {
                        editingOriginal?.let { orig ->
                            val origType = GradeType.fromNameOrCode(orig.type)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EditNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Mode Edit: ${origType.code} • ${orig.title} (${DateUtils.isoToDisplayShort(orig.date)})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Anda dapat mengubah jenis (T/UH/Ujian), judul, tanggal, nilai, maupun catatan siswa lalu tekan Simpan Perubahan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    IconButton(
                                        onClick = onCancelEdit,
                                        modifier = Modifier.testTag("cancel_edit_grade_session_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Batalkan mode edit",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = editingOriginal == null && state.isExistingSession) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Nilai ${state.type.code} (${state.title}) sesi ini sudah pernah disimpan. Menyimpan kembali akan memperbarui data yang sama tanpa duplikat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                if (state.isLoading || isBusy) {
                    item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                }

                // Search & Fill Empty Bar
                if (classStudents.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SearchInputField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = "Cari nama / NISN siswa...",
                                modifier = Modifier.weight(1f),
                                testTag = "grade_search_input"
                            )
                            FilledTonalButton(
                                onClick = { showFillDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fill_empty_grades_button")
                            ) {
                                Icon(
                                    Icons.Rounded.AutoFixHigh,
                                    contentDescription = "Isi nilai kosong sekaligus",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Isi Kosong", maxLines = 1)
                            }
                        }
                    }

                    if (filteredStudents.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Groups,
                                title = "Siswa Tidak Ditemukan",
                                description = "Tidak ada siswa di kelas ${selectedClass?.name.orEmpty()} yang cocok dengan kata kunci \"$searchQuery\"."
                            )
                        }
                    } else {
                        items(items = filteredStudents, key = { it.id }) { student ->
                            val draft = state.drafts[student.id] ?: GradeDraftEntry()
                            GradeStudentRowCard(
                                student = student,
                                gradeType = state.type,
                                draft = draft,
                                onScoreChange = { onSetStudentScore(student.id, it) },
                                onEditNote = { noteEditingStudent = student }
                            )
                        }
                    }
                } else {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = "Kelas Ini Belum Memiliki Siswa",
                            description = "Tambahkan siswa ke kelas ${selectedClass?.name.orEmpty()} melalui menu Siswa untuk mulai menilai."
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        // Sticky Bottom Summary & Save Bar
        if (classes.isNotEmpty() && teacherSubjects.isNotEmpty() && classStudents.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GradeStatPill(
                            label = "Rata²",
                            value = GradeCsvTemplateManager.formatScore(stats.avg),
                            accent = gradeTypeAccentColor(state.type),
                            container = gradeTypeContainerColor(state.type)
                        )
                        GradeStatPill(
                            label = "Maks",
                            value = GradeCsvTemplateManager.formatScore(stats.max),
                            accent = HadirColor,
                            container = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        GradeStatPill(
                            label = "Min",
                            value = GradeCsvTemplateManager.formatScore(stats.min),
                            accent = SakitColor,
                            container = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (stats.invalidCount > 0) "${stats.invalidCount} tidak valid"
                                else "Terisi ${stats.filledCount}/${stats.totalCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (stats.invalidCount > 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (state.autoSaveStatus.isNotBlank() && stats.invalidCount == 0) {
                                Text(
                                    text = state.autoSaveStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.autoSaveStatus.contains("Tersimpan")) HadirColor
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("grade_auto_save_status")
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onSaveGrades,
                        enabled = !state.isSaving && !state.isLoading && state.title.isNotBlank() && stats.invalidCount == 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_grades_button")
                    ) {
                        Icon(
                            imageVector = if (state.isExistingSession) Icons.Rounded.CheckCircle else Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                state.isSaving -> "Menyimpan..."
                                state.editingOriginalSession != null -> "Simpan Perubahan ${state.type.code} (${state.title})"
                                state.isExistingSession -> "Perbarui Nilai ${state.type.code} (${state.title})"
                                else -> "Simpan Nilai ${state.type.code}"
                            }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onSelectDate(DateUtils.millisToIso(millis))
                    }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = pickerState) }
    }

    if (showExportFormatDialog && selectedClass != null) {
        val existingForClassSubject = remember(allGradeDetails, selectedClass.id, state.selectedTeacherSubjectId) {
            allGradeDetails.filter {
                it.classId == selectedClass.id && it.teacherSubjectId == state.selectedTeacherSubjectId
            }
        }
        val autoCounts = remember(gradePresets, existingForClassSubject) {
            GradeCsvTemplateManager.resolveDefaultCountsForClass(gradePresets, existingForClassSubject)
        }
        val initialCounts = remember(selectedClass.id, classTemplateCounts, autoCounts) {
            classTemplateCounts[selectedClass.id] ?: autoCounts
        }
        var tugasCount by remember(selectedClass.id, showExportFormatDialog) { mutableStateOf(initialCounts.tugas) }
        var uhCount by remember(selectedClass.id, showExportFormatDialog) { mutableStateOf(initialCounts.uh) }
        var ujianCount by remember(selectedClass.id, showExportFormatDialog) { mutableStateOf(initialCounts.ujian) }
        var tugasCustomNames by remember(selectedClass.id, showExportFormatDialog) { mutableStateOf(initialCounts.tugasNames) }
        var uhCustomNames by remember(selectedClass.id, showExportFormatDialog) { mutableStateOf(initialCounts.uhNames) }
        var ujianCustomNames by remember(selectedClass.id, showExportFormatDialog) { mutableStateOf(initialCounts.ujianNames) }

        val activeCounts = ClassGradeTemplateCounts(
            tugas = tugasCount,
            uh = uhCount,
            ujian = ujianCount,
            tugasNames = tugasCustomNames,
            uhNames = uhCustomNames,
            ujianNames = ujianCustomNames
        )
        val previewCols = remember(gradePresets, existingForClassSubject, activeCounts) {
            GradeCsvTemplateManager.buildAllAssessmentColumns(
                gradePresets = gradePresets,
                existingGradesForClassSubject = existingForClassSubject,
                customCounts = activeCounts
            )
        }
        val tugasCols = remember(previewCols) {
            previewCols.filter { it.type == GradeType.TUGAS }.map { it.title }
        }
        val uhCols = remember(previewCols) {
            previewCols.filter { it.type == GradeType.ULANGAN_HARIAN }.map { it.title }
        }
        val ujianCols = remember(previewCols) {
            previewCols.filter { it.type == GradeType.UJIAN }.map { it.title }
        }
        val savedTugasCount = remember(existingForClassSubject) {
            existingForClassSubject.filter { GradeType.fromNameOrCode(it.type) == GradeType.TUGAS }
                .map { it.title.trim().lowercase() }.distinct().size
        }
        val savedUhCount = remember(existingForClassSubject) {
            existingForClassSubject.filter { GradeType.fromNameOrCode(it.type) == GradeType.ULANGAN_HARIAN }
                .map { it.title.trim().lowercase() }.distinct().size
        }
        val savedUjianCount = remember(existingForClassSubject) {
            existingForClassSubject.filter { GradeType.fromNameOrCode(it.type) == GradeType.UJIAN }
                .map { it.title.trim().lowercase() }.distinct().size
        }
        val hasSavedData = savedTugasCount > 0 || savedUhCount > 0 || savedUjianCount > 0
        val hasOmittedSaved = (savedTugasCount > tugasCount) ||
            (savedUhCount > uhCount) ||
            (savedUjianCount > ujianCount)

        AlertDialog(
            onDismissRequest = { showExportFormatDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Template Nilai ${selectedClass.name}", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Jumlah dan penamaan kolom otomatis menyesuaikan data Tugas (T), UH, dan Ujian di kelas ${selectedClass.name}. Ketuk ikon pensil jika ingin mengubah nama khusus kelas ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (hasSavedData || activeCounts.hasCustomNames) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (hasSavedData) {
                                    "Data kelas: T $savedTugasCount • UH $savedUhCount • Ujian $savedUjianCount"
                                } else {
                                    "Menggunakan nama khusus kelas"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    tugasCount = autoCounts.tugas
                                    uhCount = autoCounts.uh
                                    ujianCount = autoCounts.ujian
                                    tugasCustomNames = emptyList()
                                    uhCustomNames = emptyList()
                                    ujianCustomNames = emptyList()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("reset_class_template_counts_button")
                            ) {
                                Text("Sesuai Data", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    TemplateCountStepperRow(
                        label = "Tugas (T)",
                        count = tugasCount,
                        previewNames = tugasCols,
                        accent = TugasColor,
                        container = gradeTypeContainerColor(GradeType.TUGAS),
                        testTagPrefix = "template_count_tugas",
                        onChange = { tugasCount = it },
                        onNamesChange = { parsedNames ->
                            tugasCustomNames = parsedNames
                            if (parsedNames.isNotEmpty()) tugasCount = parsedNames.size.coerceIn(0, 20)
                        }
                    )
                    TemplateCountStepperRow(
                        label = "Ulangan Harian (UH)",
                        count = uhCount,
                        previewNames = uhCols,
                        accent = UHColor,
                        container = gradeTypeContainerColor(GradeType.ULANGAN_HARIAN),
                        testTagPrefix = "template_count_uh",
                        onChange = { uhCount = it },
                        onNamesChange = { parsedNames ->
                            uhCustomNames = parsedNames
                            if (parsedNames.isNotEmpty()) uhCount = parsedNames.size.coerceIn(0, 20)
                        }
                    )
                    TemplateCountStepperRow(
                        label = "Ujian",
                        count = ujianCount,
                        previewNames = ujianCols,
                        accent = UjianColor,
                        container = gradeTypeContainerColor(GradeType.UJIAN),
                        testTagPrefix = "template_count_ujian",
                        onChange = { ujianCount = it },
                        onNamesChange = { parsedNames ->
                            ujianCustomNames = parsedNames
                            if (parsedNames.isNotEmpty()) ujianCount = parsedNames.size.coerceIn(0, 20)
                        }
                    )

                    if (hasOmittedSaved) {
                        Text(
                            text = "Catatan: Sebagian kolom nilai yang sudah tersimpan tidak ikut diunduh, namun data di aplikasi tetap aman.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Total ${activeCounts.total} kolom penilaian akan dibuat dalam 1 file tabel.",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (activeCounts.total == 0) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )

                    Button(
                        onClick = {
                            pendingExportCounts = activeCounts
                            showExportFormatDialog = false
                            exportTemplateXlsxLauncher.launch(
                                GradeCsvTemplateManager.suggestedAllGradesExcelFileName(
                                    selectedClass.name,
                                    state.date
                                )
                            )
                        },
                        enabled = activeCounts.total > 0,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_grade_template_xlsx_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TableChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Unduh Excel (.xlsx)")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingExportCounts = activeCounts
                            showExportFormatDialog = false
                            exportTemplateCsvLauncher.launch(
                                GradeCsvTemplateManager.suggestedAllGradesCsvFileName(
                                    selectedClass.name,
                                    state.date
                                )
                            )
                        },
                        enabled = activeCounts.total > 0,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_grade_template_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Unduh CSV (.csv)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportFormatDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showFillDialog) {
        var customValue by remember { mutableStateOf("80") }
        AlertDialog(
            onDismissRequest = { showFillDialog = false },
            title = { Text("Isi Nilai Kosong Sekaligus", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pilih nilai standar untuk mengisi semua kolom siswa yang masih kosong (nilai yang sudah diisi tidak diubah).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("75", "80", "85", "90").forEach { preset ->
                            OutlinedButton(
                                onClick = { customValue = preset },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text(preset)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customValue,
                        onValueChange = { raw ->
                            customValue = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                        },
                        label = { Text("Nilai (0 - 100)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val parsed = customValue.replace(',', '.').toDoubleOrNull()
                Button(
                    enabled = parsed != null && parsed in 0.0..100.0,
                    onClick = {
                        onFillAllEmpty(customValue.replace(',', '.'))
                        showFillDialog = false
                    }
                ) {
                    Text("Terapkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFillDialog = false }) { Text("Batal") }
            }
        )
    }

    noteEditingStudent?.let { student ->
        var noteText by remember(student.id) {
            mutableStateOf(state.drafts[student.id]?.note.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { noteEditingStudent = null },
            title = { Text("Catatan Penilaian", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${student.fullName} (${student.nisn})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Keterangan (opsional)") },
                        placeholder = { Text("Mis. Remedial, nilai tambahan, tepat waktu...") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetStudentNote(student.id, noteText)
                    noteEditingStudent = null
                }) {
                    Text("Simpan Catatan")
                }
            },
            dismissButton = {
                TextButton(onClick = { noteEditingStudent = null }) { Text("Batal") }
            }
        )
    }

    pendingImportPreview?.let { preview ->
        val tugasCount = preview.countByType(GradeType.TUGAS)
        val uhCount = preview.countByType(GradeType.ULANGAN_HARIAN)
        val ujianCount = preview.countByType(GradeType.UJIAN)
        AlertDialog(
            onDismissRequest = onDismissImport,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Konfirmasi Upload Nilai", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kelas ${preview.className} • ${preview.subjectLabel}\n" +
                            "Tanggal acuan kolom baru: ${DateUtils.isoToDisplayShort(preview.defaultDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GradeStatPill(
                            label = "Tugas",
                            value = tugasCount.toString(),
                            accent = TugasColor,
                            container = gradeTypeContainerColor(GradeType.TUGAS),
                            modifier = Modifier.weight(1f)
                        )
                        GradeStatPill(
                            label = "UH",
                            value = uhCount.toString(),
                            accent = UHColor,
                            container = gradeTypeContainerColor(GradeType.ULANGAN_HARIAN),
                            modifier = Modifier.weight(1f)
                        )
                        GradeStatPill(
                            label = "Ujian",
                            value = ujianCount.toString(),
                            accent = UjianColor,
                            container = gradeTypeContainerColor(GradeType.UJIAN),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GradeStatPill(
                            label = "Rata²",
                            value = GradeCsvTemplateManager.formatScore(preview.avgScore),
                            accent = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.weight(1f)
                        )
                        GradeStatPill(
                            label = "Maks",
                            value = GradeCsvTemplateManager.formatScore(preview.maxScore),
                            accent = HadirColor,
                            container = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f)
                        )
                        GradeStatPill(
                            label = "Min",
                            value = GradeCsvTemplateManager.formatScore(preview.minScore),
                            accent = SakitColor,
                            container = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (preview.detectedColumns.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Kolom terdeteksi (${preview.distinctSessionCount}): " +
                                    preview.detectedColumns.joinToString(", ") { "${it.type.code}:${it.title}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Text(
                        text = "Total ${preview.validRows.size} nilai untuk ${preview.distinctStudentCount} siswa siap disimpan/diperbarui (tanpa duplikat).",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (preview.skippedRows.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${preview.skippedRows.size} data dilewati:",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                preview.skippedRows.take(3).forEach { msg ->
                                    Text(
                                        text = "• $msg",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                if (preview.skippedRows.size > 3) {
                                    Text(
                                        text = "...dan ${preview.skippedRows.size - 3} lainnya.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmImport,
                    modifier = Modifier.testTag("confirm_import_grades_button")
                ) {
                    Text("Simpan Nilai")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissImport) { Text("Batal") }
            }
        )
    }

    if (showSavedSessionsDialog) {
        var filterType by remember { mutableStateOf<GradeType?>(null) }
        val filteredList = remember(savedSessions, filterType) {
            if (filterType == null) savedSessions
            else savedSessions.filter { GradeType.fromNameOrCode(it.type) == filterType }
        }
        AlertDialog(
            onDismissRequest = { showSavedSessionsDialog = false },
            title = { Text("Pilih Sesi Penilaian untuk Diedit", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = filterType == null,
                                onClick = { filterType = null },
                                label = { Text("Semua") }
                            )
                        }
                        items(GradeType.entries) { t ->
                            FilterChip(
                                selected = filterType == t,
                                onClick = { filterType = t },
                                label = { Text(t.code) }
                            )
                        }
                    }
                    if (filteredList.isEmpty()) {
                        Text(
                            text = "Belum ada sesi penilaian tersimpan untuk kategori ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = filteredList,
                                key = { "${it.classId}_${it.teacherSubjectId}_${it.type}_${it.title}_${it.date}" }
                            ) { session ->
                                val t = GradeType.fromNameOrCode(session.type)
                                val accent = gradeTypeAccentColor(t)
                                val container = gradeTypeContainerColor(t)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            onOpenSavedSession(session)
                                            showSavedSessionsDialog = false
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = container
                                        ) {
                                            Text(
                                                text = t.code,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${session.title} • ${session.className}",
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${session.subjectName} • ${DateUtils.isoToDisplayShort(session.date)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { sessionToEditMeta = session }) {
                                            Icon(
                                                Icons.Outlined.Edit,
                                                contentDescription = "Ubah jenis/judul/tanggal ${session.title}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = { sessionToDelete = session }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Hapus sesi ${session.title}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSavedSessionsDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showManagePresetsDialog) {
        ManageGradePresetsDialog(
            initialType = managePresetsInitialType,
            gradePresets = gradePresets,
            onSelectPreset = { type, name ->
                if (state.type != type) onSelectType(type)
                onSelectTitle(name)
                showManagePresetsDialog = false
            },
            onAddPreset = onAddGradePreset,
            onRenamePreset = onRenameGradePreset,
            onDeletePreset = onDeleteGradePreset,
            onResetPresets = onResetGradePresets,
            onDismiss = { showManagePresetsDialog = false }
        )
    }

    sessionToEditMeta?.let { session ->
        EditGradeSessionMetaDialog(
            session = session,
            gradePresets = gradePresets,
            onSave = { newType, newTitle, newDate ->
                onUpdateSessionMetadata(session, newType, newTitle, newDate)
                sessionToEditMeta = null
            },
            onDismiss = { sessionToEditMeta = null }
        )
    }

    sessionToDelete?.let { session ->
        val t = GradeType.fromNameOrCode(session.type)
        ConfirmDeleteDialog(
            title = "Hapus Sesi Penilaian?",
            message = "Hapus seluruh nilai ${t.code} (${session.title}) kelas ${session.className} (${session.subjectName}) tanggal ${DateUtils.isoToDisplayShort(session.date)}?",
            onConfirm = {
                onDeleteSavedSession(session)
                sessionToDelete = null
            },
            onDismiss = { sessionToDelete = null }
        )
    }
}

@Composable
private fun ManageGradePresetsDialog(
    initialType: GradeType,
    gradePresets: Map<GradeType, List<String>>,
    onSelectPreset: (GradeType, String) -> Unit,
    onAddPreset: (GradeType, String) -> Unit,
    onRenamePreset: (GradeType, String, String) -> Unit,
    onDeletePreset: (GradeType, String) -> Unit,
    onResetPresets: (GradeType) -> Unit,
    onDismiss: () -> Unit
) {
    var activeType by remember { mutableStateOf(initialType) }
    var newPresetText by remember { mutableStateOf("") }
    var presetToRename by remember { mutableStateOf<String?>(null) }
    var presetToDelete by remember { mutableStateOf<String?>(null) }
    val currentList = gradePresets[activeType] ?: activeType.presets

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kelola Nama Penilaian", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tambah, ubah, atau hapus daftar nama Tugas (T), Ulangan Harian (UH), dan Ujian sesuai kebutuhan Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GradeType.entries.forEach { option ->
                        val selected = activeType == option
                        val accent = gradeTypeAccentColor(option)
                        val container = gradeTypeContainerColor(option)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    activeType = option
                                    newPresetText = ""
                                }
                                .testTag("manage_preset_tab_${option.code}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent else container.copy(alpha = 0.6f),
                            border = if (selected) null else BorderStroke(1.dp, accent.copy(alpha = 0.3f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = option.code,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else accent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Add new name row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newPresetText,
                        onValueChange = { if (it.length <= 60) newPresetText = it },
                        label = { Text("Nama ${activeType.code} baru") },
                        placeholder = { Text("Mis. ${activeType.code}5") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_grade_preset_input")
                    )
                    Button(
                        onClick = {
                            onAddPreset(activeType, newPresetText)
                            newPresetText = ""
                        },
                        enabled = newPresetText.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_grade_preset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Tambah nama ${activeType.label}",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (currentList.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "Daftar nama ${activeType.label} kosong. Tambahkan nama baru di atas atau tekan Reset Default.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(items = currentList, key = { "${activeType.name}_$it" }) { name ->
                            val accent = gradeTypeAccentColor(activeType)
                            val container = gradeTypeContainerColor(activeType)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPreset(activeType, name) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = container
                                    ) {
                                        Text(
                                            text = activeType.code,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { presetToRename = name },
                                        modifier = Modifier.testTag("edit_preset_$name")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Ubah nama $name",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { presetToDelete = name },
                                        modifier = Modifier.testTag("delete_preset_$name")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus nama $name",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        },
        dismissButton = {
            TextButton(
                onClick = { onResetPresets(activeType) },
                modifier = Modifier.testTag("reset_grade_presets_button")
            ) {
                Text("Reset Default")
            }
        }
    )

    presetToRename?.let { oldName ->
        var editedText by remember(oldName) { mutableStateOf(oldName) }
        AlertDialog(
            onDismissRequest = { presetToRename = null },
            title = { Text("Ubah Nama ${activeType.label}", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { if (it.length <= 60) editedText = it },
                    label = { Text("Nama Baru") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_grade_preset_input")
                )
            },
            confirmButton = {
                Button(
                    enabled = editedText.trim().isNotEmpty(),
                    onClick = {
                        onRenamePreset(activeType, oldName, editedText)
                        presetToRename = null
                    },
                    modifier = Modifier.testTag("confirm_rename_grade_preset_button")
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { presetToRename = null }) { Text("Batal") }
            }
        )
    }

    presetToDelete?.let { name ->
        ConfirmDeleteDialog(
            title = "Hapus Nama ${activeType.label}?",
            message = "Hapus \"$name\" dari daftar pilihan cepat ${activeType.code}? Nilai yang sudah pernah tersimpan dengan nama ini tidak ikut terhapus.",
            onConfirm = {
                onDeletePreset(activeType, name)
                presetToDelete = null
            },
            onDismiss = { presetToDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditGradeSessionMetaDialog(
    session: GradeSessionSummary,
    gradePresets: Map<GradeType, List<String>> = GradeType.defaultPresetsMap(),
    onSave: (GradeType, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember(session) { mutableStateOf(GradeType.fromNameOrCode(session.type)) }
    var titleText by remember(session) { mutableStateOf(session.title) }
    var dateIso by remember(session) { mutableStateOf(session.date) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Info Penilaian", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Kelas ${session.className} • ${session.subjectName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Jenis Penilaian",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GradeType.entries.forEach { option ->
                        val selected = selectedType == option
                        val accent = gradeTypeAccentColor(option)
                        val container = gradeTypeContainerColor(option)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedType = option },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent else container.copy(alpha = 0.6f),
                            border = if (selected) null else BorderStroke(1.dp, accent.copy(alpha = 0.3f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = option.code,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else accent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                val dialogPresets = gradePresets[selectedType] ?: selectedType.presets
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dialogPresets) { preset ->
                        FilterChip(
                            selected = titleText.equals(preset, ignoreCase = true),
                            onClick = { titleText = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Kode / Judul Penilaian") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = DateUtils.isoToDisplayShort(dateIso),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tanggal") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = titleText.trim().isNotEmpty(),
                onClick = { onSave(selectedType, titleText.trim(), dateIso) },
                modifier = Modifier.testTag("confirm_edit_grade_meta_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { dateIso = DateUtils.millisToIso(it) }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = pickerState) }
    }
}

private data class GradeDraftStats(
    val filledCount: Int,
    val totalCount: Int,
    val invalidCount: Int,
    val avg: Double?,
    val max: Double?,
    val min: Double?
)

@Composable
private fun GradeStatPill(
    label: String,
    value: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = container
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun GradeStudentRowCard(
    student: StudentEntity,
    gradeType: GradeType,
    draft: GradeDraftEntry,
    onScoreChange: (String) -> Unit,
    onEditNote: () -> Unit
) {
    val parsed = draft.scoreText.replace(',', '.').toDoubleOrNull()
    val isInvalid = draft.scoreText.isNotBlank() && (parsed == null || parsed !in 0.0..100.0)
    val accent = gradeTypeAccentColor(gradeType)
    val container = gradeTypeContainerColor(gradeType)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isInvalid) MaterialTheme.colorScheme.errorContainer else container
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = student.fullName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isInvalid) MaterialTheme.colorScheme.error else accent
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "NISN ${student.nisn} • ${if (student.gender == "P") "P" else "L"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (draft.note.isNotBlank()) {
                    Text(
                        text = draft.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onEditNote,
                modifier = Modifier.testTag("grade_note_student_${student.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.NoteAdd,
                    contentDescription = "Catatan nilai untuk ${student.fullName}",
                    tint = if (draft.note.isNotBlank()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(
                value = draft.scoreText,
                onValueChange = onScoreChange,
                placeholder = {
                    Text(
                        text = "0-100",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                textStyle = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = when {
                        isInvalid -> MaterialTheme.colorScheme.error
                        parsed != null && parsed >= 75.0 -> HadirColor
                        parsed != null -> SakitColor
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                ),
                isError = isInvalid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(82.dp)
                    .testTag("grade_score_${student.id}")
            )
        }
    }
}

@Composable
private fun TemplateCountStepperRow(
    label: String,
    count: Int,
    previewNames: List<String>,
    accent: Color,
    container: Color,
    testTagPrefix: String,
    onChange: (Int) -> Unit,
    onNamesChange: (List<String>) -> Unit = {}
) {
    var editingNames by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 6.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = accent
                    )
                    Text(
                        text = if (previewNames.isEmpty()) "Tidak disertakan"
                        else previewNames.joinToString(", "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        if (!editingNames) {
                            draftText = previewNames.joinToString(", ")
                            editingNames = true
                        } else {
                            editingNames = false
                        }
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_edit_names")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Ubah nama kolom $label",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        onChange((count - 1).coerceAtLeast(0))
                        editingNames = false
                    },
                    enabled = count > 0,
                    modifier = Modifier.testTag("${testTagPrefix}_minus")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Kurangi jumlah $label",
                        tint = if (count > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(26.dp)
                )
                IconButton(
                    onClick = {
                        onChange((count + 1).coerceAtMost(20))
                        editingNames = false
                    },
                    enabled = count < 20,
                    modifier = Modifier.testTag("${testTagPrefix}_plus")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah jumlah $label",
                        tint = if (count < 20) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }
            }
            AnimatedVisibility(visible = editingNames) {
                Column(
                    modifier = Modifier.padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        label = { Text("Nama kolom (pisahkan koma)") },
                        placeholder = { Text("Mis. Tugas 1, Tugas 2, Tugas 3") },
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_names_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { editingNames = false },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Batal")
                        }
                        Spacer(Modifier.width(4.dp))
                        Button(
                            onClick = {
                                val parsed = draftText.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinctBy { it.lowercase() }
                                onNamesChange(parsed)
                                editingNames = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("${testTagPrefix}_names_save")
                        ) {
                            Text("Terapkan")
                        }
                    }
                }
            }
        }
    }
}

