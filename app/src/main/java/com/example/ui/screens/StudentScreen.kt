package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchInputField
import com.example.util.CsvTemplateManager
import com.example.util.ExcelReportGenerator
import com.example.util.StudentTemplatePreview

@Composable
fun StudentScreen(
    classes: List<SchoolClassEntity>,
    students: List<StudentEntity>,
    onAddStudent: (nisn: String, fullName: String, gender: String, classId: Long) -> Unit,
    onUpdateStudent: (StudentEntity) -> Unit,
    onDeleteStudent: (StudentEntity) -> Unit,
    onDeleteAllStudents: () -> Unit = {},
    onDeleteStudentsByClass: (classId: Long, className: String) -> Unit = { _, _ -> },
    onGoToClasses: () -> Unit,
    pendingImportPreview: StudentTemplatePreview? = null,
    onExportStudentTemplate: (Uri, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onImportStudentTemplateUri: (Uri) -> Unit = {},
    onConfirmStudentImport: () -> Unit = {},
    onDismissStudentImport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedClassFilter by remember { mutableLongStateOf(0L) } // 0 = all classes
    var showFormDialog by remember { mutableStateOf(false) }
    var showExportChoiceDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var exportIncludeExisting by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var deletingStudent by remember { mutableStateOf<StudentEntity?>(null) }

    val classMap = remember(classes) { classes.associateBy { it.id } }

    val exportStudentXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelReportGenerator.MIME_XLSX)
    ) { uri ->
        if (uri != null) onExportStudentTemplate(uri, exportIncludeExisting, true)
    }

    val exportStudentCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportStudentTemplate(uri, exportIncludeExisting, false)
    }

    val importStudentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportStudentTemplateUri(uri)
    }

    val filteredStudents = remember(students, searchQuery, selectedClassFilter) {
        val q = searchQuery.trim().lowercase()
        students.filter { student ->
            val matchClass = selectedClassFilter == 0L || student.classId == selectedClassFilter
            val matchQuery = q.isEmpty() ||
                student.fullName.lowercase().contains(q) ||
                student.nisn.lowercase().contains(q) ||
                (classMap[student.classId]?.name?.lowercase()?.contains(q) == true)
            matchClass && matchQuery
        }.sortedWith(compareBy({ classMap[it.classId]?.name.orEmpty() }, { it.fullName }))
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (classes.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        editingStudent = null
                        showFormDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_student_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah siswa baru")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                                    text = "Impor Massal Daftar Siswa (Excel / CSV)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Unduh template tabel Excel (.xlsx) atau CSV, ketik manual, lalu unggah kembali (kelas baru dibuat otomatis).",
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
                                    exportIncludeExisting = students.isNotEmpty()
                                    showExportChoiceDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("download_student_template_button")
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Unduh Template", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    importStudentLauncher.launch(arrayOf("*/*"))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("upload_student_template_button")
                            ) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Siswa", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (classes.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Class,
                        title = "Belum Ada Kelas Terdaftar",
                        description = "Buat kelas secara manual di menu Kelas, atau langsung unggah file template siswa di atas untuk membuat kelas dan siswa otomatis.",
                        actionLabel = "Buka Menu Kelas",
                        onAction = onGoToClasses
                    )
                }
            } else {
                item {
                    SearchInputField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Cari nama siswa, NISN/NIS, atau kelas...",
                        testTag = "student_search_input"
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedClassFilter == 0L,
                                onClick = { selectedClassFilter = 0L },
                                label = { Text("Semua (${students.size})") }
                            )
                        }
                        items(classes, key = { it.id }) { schoolClass ->
                            val cnt = students.count { it.classId == schoolClass.id }
                            FilterChip(
                                selected = selectedClassFilter == schoolClass.id,
                                onClick = { selectedClassFilter = schoolClass.id },
                                label = { Text("${schoolClass.name} ($cnt)") }
                            )
                        }
                    }
                }

                if (students.isNotEmpty()) {
                    item {
                        val activeClass = classMap[selectedClassFilter]
                        val classCount = if (activeClass != null) students.count { it.classId == activeClass.id } else students.size
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Menampilkan ${filteredStudents.size} siswa",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { showDeleteAllDialog = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("delete_all_students_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "Hapus semua siswa",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (activeClass != null && classCount > 0) "Hapus Kelas ${activeClass.name}"
                                    else "Hapus Semua Siswa",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (filteredStudents.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = if (students.isEmpty()) "Belum Ada Data Siswa" else "Siswa Tidak Ditemukan",
                            description = if (students.isEmpty()) {
                                "Tekan tombol + untuk menambahkan siswa beserta NISN/NIS, jenis kelamin, dan kelasnya."
                            } else {
                                "Tidak ada siswa yang sesuai dengan filter atau pencarian saat ini."
                            },
                            actionLabel = if (students.isEmpty()) "Tambah Siswa" else null,
                            onAction = if (students.isEmpty()) {
                                {
                                    editingStudent = null
                                    showFormDialog = true
                                }
                            } else null
                        )
                    }
                } else {
                    items(items = filteredStudents, key = { it.id }) { student ->
                        StudentItemCard(
                            student = student,
                            className = classMap[student.classId]?.name ?: "-",
                            onEdit = {
                                editingStudent = student
                                showFormDialog = true
                            },
                            onDelete = { deletingStudent = student }
                        )
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        StudentFormDialog(
            classes = classes,
            defaultClassId = if (selectedClassFilter > 0L) selectedClassFilter else classes.first().id,
            initial = editingStudent,
            onDismiss = { showFormDialog = false },
            onSave = { nisn, fullName, gender, classId ->
                val target = editingStudent
                if (target == null) {
                    onAddStudent(nisn, fullName, gender, classId)
                } else {
                    onUpdateStudent(
                        target.copy(
                            nisn = nisn,
                            fullName = fullName,
                            gender = gender,
                            classId = classId
                        )
                    )
                }
                showFormDialog = false
            }
        )
    }

    deletingStudent?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Siswa?",
            message = "Menghapus \"${target.fullName}\" (NISN ${target.nisn}) juga akan menghapus riwayat absensi dan nilai siswa tersebut.",
            onConfirm = {
                onDeleteStudent(target)
                deletingStudent = null
            },
            onDismiss = { deletingStudent = null }
        )
    }

    if (showDeleteAllDialog) {
        val activeClass = classMap[selectedClassFilter]
        val classStudentCount = if (activeClass != null) students.count { it.classId == activeClass.id } else 0
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = if (activeClass != null && classStudentCount > 0) "Hapus Siswa Kelas ${activeClass.name}?"
                    else "Hapus Semua Siswa?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (activeClass != null && classStudentCount > 0) {
                            "Anda akan menghapus $classStudentCount siswa di kelas ${activeClass.name} beserta riwayat absensi & nilai mereka."
                        } else {
                            "PERHATIAN: Seluruh ${students.size} siswa dari semua kelas akan dihapus beserta riwayat absensi & nilai mereka."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (activeClass != null && classStudentCount > 0 && students.size > classStudentCount) {
                        OutlinedButton(
                            onClick = {
                                onDeleteAllStudents()
                                selectedClassFilter = 0L
                                showDeleteAllDialog = false
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("confirm_delete_entire_students_button")
                        ) {
                            Text("Hapus Semua (${students.size} Siswa Seluruh Kelas)")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (activeClass != null && classStudentCount > 0) {
                            onDeleteStudentsByClass(activeClass.id, activeClass.name)
                        } else {
                            onDeleteAllStudents()
                            selectedClassFilter = 0L
                        }
                        showDeleteAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_all_students_button")
                ) {
                    Text(
                        text = if (activeClass != null && classStudentCount > 0) "Hapus Kelas Ini"
                        else "Ya, Hapus Semua"
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showExportChoiceDialog) {
        AlertDialog(
            onDismissRequest = { showExportChoiceDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Unduh Template Siswa", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (students.isNotEmpty()) {
                        Text(
                            text = "Isi tabel template:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = exportIncludeExisting,
                                onClick = { exportIncludeExisting = true },
                                label = { Text("Data Saat Ini", maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("student_template_include_existing_chip")
                            )
                            FilterChip(
                                selected = !exportIncludeExisting,
                                onClick = { exportIncludeExisting = false },
                                label = { Text("Tabel Kosong", maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("student_template_empty_chip")
                            )
                        }
                    }
                    Text(
                        text = "Pilih format file tabel yang mudah diisi:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showExportChoiceDialog = false
                            exportStudentXlsxLauncher.launch(
                                CsvTemplateManager.suggestedStudentExcelFileName()
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_student_template_xlsx_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TableChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Excel (.xlsx) — Tabel Rapi")
                    }
                    OutlinedButton(
                        onClick = {
                            showExportChoiceDialog = false
                            exportStudentCsvLauncher.launch(
                                CsvTemplateManager.suggestedStudentFileName()
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_student_template_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("CSV (.csv) — Tabel Polos")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportChoiceDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    pendingImportPreview?.let { preview ->
        val newCount = preview.validRows.size - preview.existingUpdateCount
        AlertDialog(
            onDismissRequest = onDismissStudentImport,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Konfirmasi Impor Siswa", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "• Siswa baru ditambahkan: $newCount\n" +
                            "• Siswa diperbarui (NISN cocok): ${preview.existingUpdateCount}\n" +
                            "• Kelas baru dibuat otomatis: ${preview.newClassNames.size}" +
                            if (preview.newClassNames.isNotEmpty()) " (${preview.newClassNames.joinToString(", ")})" else "",
                        style = MaterialTheme.typography.bodyMedium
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
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmStudentImport,
                    modifier = Modifier.testTag("confirm_import_students_button")
                ) {
                    Text("Impor Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissStudentImport) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun StudentItemCard(
    student: StudentEntity,
    className: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isFemale = student.gender.equals("P", ignoreCase = true)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isFemale) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = student.fullName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isFemale) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "NISN/NIS: ${student.nisn}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = className,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (isFemale) "Perempuan" else "Laki-laki",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_student_${student.id}")) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = "Ubah data ${student.fullName}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_student_${student.id}")) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Hapus ${student.fullName}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun StudentFormDialog(
    classes: List<SchoolClassEntity>,
    defaultClassId: Long,
    initial: StudentEntity?,
    onDismiss: () -> Unit,
    onSave: (nisn: String, fullName: String, gender: String, classId: Long) -> Unit
) {
    var nisn by remember { mutableStateOf(initial?.nisn.orEmpty()) }
    var fullName by remember { mutableStateOf(initial?.fullName.orEmpty()) }
    var gender by remember { mutableStateOf(initial?.gender ?: "L") }
    var classId by remember { mutableLongStateOf(initial?.classId ?: defaultClassId) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedClass = classes.firstOrNull { it.id == classId } ?: classes.first()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Tambah Siswa Baru" else "Ubah Data Siswa",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nisn,
                    onValueChange = {
                        nisn = it
                        errorMessage = null
                    },
                    label = { Text("NISN / NIS *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_nisn_input")
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        errorMessage = null
                    },
                    label = { Text("Nama Lengkap *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_name_input")
                )
                DropdownPickerField(
                    label = "Kelas *",
                    selectedText = selectedClass.name,
                    options = classes,
                    optionLabel = { "${it.name} (${it.major})" },
                    onSelect = { classId = it.id },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = gender == "L",
                        onClick = { gender = "L" },
                        label = { Text("Laki-laki (L)") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = gender == "P",
                        onClick = { gender = "P" },
                        label = { Text("Perempuan (P)") },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        nisn.trim().isEmpty() -> errorMessage = "NISN/NIS wajib diisi."
                        fullName.trim().isEmpty() -> errorMessage = "Nama lengkap siswa wajib diisi."
                        else -> onSave(nisn.trim(), fullName.trim(), gender, selectedClass.id)
                    }
                },
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
