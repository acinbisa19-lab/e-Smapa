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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchInputField
import com.example.ui.components.StatusPillChip
import com.example.ui.components.statusAccentColor
import com.example.ui.components.statusContainerColor
import com.example.ui.viewmodel.AttendanceDraftEntry
import com.example.ui.viewmodel.AttendanceSessionUiState
import com.example.util.AttendanceTemplatePreview
import com.example.util.CsvTemplateManager
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    classes: List<SchoolClassEntity>,
    students: List<StudentEntity>,
    teacherSubjects: List<TeacherSubjectEntity>,
    state: AttendanceSessionUiState,
    onEnsureDefaults: () -> Unit,
    onSelectClass: (Long) -> Unit,
    onSelectTeacherSubject: (Long) -> Unit,
    onSelectDate: (String) -> Unit,
    onSetStudentStatus: (Long, AttendanceStatus?) -> Unit,
    onSetStudentNote: (Long, String) -> Unit,
    onMarkAllPresent: () -> Unit,
    onSaveAttendance: () -> Unit,
    onGoToClasses: () -> Unit,
    onGoToTeachers: () -> Unit,
    isBusy: Boolean = false,
    pendingImportPreview: AttendanceTemplatePreview? = null,
    onExportTemplate: (Uri) -> Unit = {},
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
    var noteEditingStudent by remember { mutableStateOf<StudentEntity?>(null) }

    val selectedClass = classes.firstOrNull { it.id == state.selectedClassId }
    val selectedTs = teacherSubjects.firstOrNull { it.id == state.selectedTeacherSubjectId }
    val classStudents = remember(students, state.selectedClassId) {
        students.filter { it.classId == state.selectedClassId }.sortedBy { it.fullName }
    }

    val exportTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportTemplate(uri)
    }

    val importTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportTemplateUri(uri)
    }
    val filteredStudents = remember(classStudents, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) classStudents
        else classStudents.filter {
            it.fullName.lowercase().contains(q) || it.nisn.lowercase().contains(q)
        }
    }

    val counts = remember(classStudents, state.drafts) {
        var pending = 0
        var h = 0
        var i = 0
        var s = 0
        var a = 0
        classStudents.forEach { student ->
            when (state.drafts[student.id]?.status) {
                null -> pending++
                AttendanceStatus.HADIR -> h++
                AttendanceStatus.IZIN -> i++
                AttendanceStatus.SAKIT -> s++
                AttendanceStatus.ALPA -> a++
            }
        }
        intArrayOf(pending, h, i, s, a)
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
                        description = "Tambahkan minimal satu kelas terlebih dahulu sebelum melakukan absensi siswa.",
                        actionLabel = "Kelola Kelas",
                        onAction = onGoToClasses
                    )
                }
            } else if (teacherSubjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.School,
                        title = "Belum Ada Guru & Mapel",
                        description = "Tambahkan data guru dan mata pelajaran agar setiap sesi absensi tercatat lengkap.",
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
                            Text(
                                text = "Pengaturan Sesi Absensi",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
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
                                selectedText = selectedTs?.let { "${it.subjectName} — ${it.teacherName}" } ?: "Pilih guru/mapel",
                                options = teacherSubjects,
                                optionLabel = { "${it.subjectName} — ${it.teacherName}" },
                                onSelect = { onSelectTeacherSubject(it.id) },
                                leadingIcon = Icons.Rounded.School,
                                modifier = Modifier.fillMaxWidth()
                            )
                            // Date Selector
                            Box(modifier = Modifier.fillMaxWidth()) {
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
                                        .testTag("attendance_date_picker")
                                )
                            }
                        }
                    }
                }

                // Download & Upload Attendance Template Card (CSV / Excel / Google Sheets)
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
                                            text = "Template Daftar Hadir (Excel / CSV)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Unduh daftar siswa kelas ${selectedClass.name}, isi H/I/S/A di Excel/Sheets, lalu unggah kembali.",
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
                                        onClick = {
                                            exportTemplateLauncher.launch(
                                                CsvTemplateManager.suggestedAttendanceFileName(
                                                    selectedClass.name,
                                                    state.date
                                                )
                                            )
                                        },
                                        enabled = !isBusy && !state.isSaving,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("download_attendance_template_button")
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
                                            importTemplateLauncher.launch(
                                                arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/csv", "*/*")
                                            )
                                        },
                                        enabled = !isBusy && !state.isSaving,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("upload_attendance_template_button")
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

                // Existing session indicator (prevents duplicates transparently)
                item {
                    AnimatedVisibility(visible = state.isExistingSession) {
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
                                    text = "Absensi sesi ini sudah pernah disimpan. Menyimpan kembali akan memperbarui data yang sama tanpa membuat duplikat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                if (state.isLoading) {
                    item {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                // Search & Mark All Present bar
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
                                testTag = "attendance_search_input"
                            )
                            FilledTonalButton(
                                onClick = onMarkAllPresent,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("mark_all_present_button")
                            ) {
                                Icon(
                                    Icons.Rounded.DoneAll,
                                    contentDescription = "Tandai semua hadir",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Semua H", maxLines = 1)
                            }
                        }
                    }

                    // Student Attendance Cards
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
                            val draft = state.drafts[student.id] ?: AttendanceDraftEntry()
                            AttendanceStudentRowCard(
                                student = student,
                                draft = draft,
                                onStatusChange = { onSetStudentStatus(student.id, it) },
                                onEditNote = { noteEditingStudent = student }
                            )
                        }
                    }
                } else {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = "Kelas Ini Belum Memiliki Siswa",
                            description = "Tambahkan siswa ke kelas ${selectedClass?.name.orEmpty()} melalui menu Siswa untuk mulai absensi."
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        // Sticky Bottom Save Bar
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Belum: ${counts[0]}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                        StatusPillChip(AttendanceStatus.HADIR, counts[1])
                        StatusPillChip(AttendanceStatus.IZIN, counts[2])
                        StatusPillChip(AttendanceStatus.SAKIT, counts[3])
                        StatusPillChip(AttendanceStatus.ALPA, counts[4])
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${classStudents.size} siswa",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onSaveAttendance,
                        enabled = !state.isSaving && !state.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_attendance_button")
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
                                state.isExistingSession -> "Perbarui Absensi Sesi Ini"
                                else -> "Simpan Absensi"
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
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(DateUtils.millisToIso(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    noteEditingStudent?.let { student ->
        var noteText by remember(student.id) {
            mutableStateOf(state.drafts[student.id]?.note.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { noteEditingStudent = null },
            title = { Text("Catatan Absensi", style = MaterialTheme.typography.titleLarge) },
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
                        placeholder = { Text("Mis. Surat dokter, izin lomba...") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetStudentNote(student.id, noteText)
                        noteEditingStudent = null
                    }
                ) {
                    Text("Simpan Catatan")
                }
            },
            dismissButton = {
                TextButton(onClick = { noteEditingStudent = null }) {
                    Text("Batal")
                }
            }
        )
    }

    pendingImportPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissImport,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Konfirmasi Upload Daftar Hadir", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kelas ${preview.className} • ${preview.subjectLabel}\n" +
                            DateUtils.isoToDisplayShort(preview.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPillChip(AttendanceStatus.HADIR, preview.hadirCount, Modifier.weight(1f))
                        StatusPillChip(AttendanceStatus.IZIN, preview.izinCount, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPillChip(AttendanceStatus.SAKIT, preview.sakitCount, Modifier.weight(1f))
                        StatusPillChip(AttendanceStatus.ALPA, preview.alpaCount, Modifier.weight(1f))
                    }
                    Text(
                        text = "Total ${preview.validRows.size} siswa siap disimpan ke sesi ini (tanpa duplikat).",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (preview.skippedRows.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${preview.skippedRows.size} baris dilewati:",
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
                    modifier = Modifier.testTag("confirm_import_attendance_button")
                ) {
                    Text("Simpan Daftar Hadir")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissImport) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun AttendanceStudentRowCard(
    student: StudentEntity,
    draft: AttendanceDraftEntry,
    onStatusChange: (AttendanceStatus?) -> Unit,
    onEditNote: () -> Unit
) {
    val currentStatus = draft.status
    val avatarBg = if (currentStatus != null) statusContainerColor(currentStatus) else MaterialTheme.colorScheme.surfaceVariant
    val avatarFg = if (currentStatus != null) statusAccentColor(currentStatus) else MaterialTheme.colorScheme.onSurfaceVariant
    val isPendingSelected = currentStatus == null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(avatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = student.fullName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = avatarFg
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "NISN ${student.nisn} • ${if (student.gender == "P") "P" else "L"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (draft.note.isNotBlank()) {
                            Text(
                                text = " • ${draft.note}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (isPendingSelected) {
                            Text(
                                text = " • Belum hadir",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onEditNote,
                    modifier = Modifier.testTag("note_student_${student.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.NoteAdd,
                        contentDescription = "Tambah catatan untuk ${student.fullName}",
                        tint = if (draft.note.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Default / Belum Hadir button placed before Hadir
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onStatusChange(null) }
                        .testTag("status_${student.id}_BELUM"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isPendingSelected) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    },
                    border = if (isPendingSelected) {
                        null
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = "Belum",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isPendingSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isPendingSelected) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AttendanceStatus.entries.forEach { option ->
                    val selected = currentStatus == option
                    val accent = statusAccentColor(option)
                    val container = statusContainerColor(option)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onStatusChange(option) }
                            .testTag("status_${student.id}_${option.code}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) accent else container.copy(alpha = 0.55f),
                        border = if (selected) null else BorderStroke(1.dp, accent.copy(alpha = 0.25f))
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) Color.White else accent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
