package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

@Composable
fun ClassScreen(
    classes: List<SchoolClassEntity>,
    students: List<StudentEntity>,
    onAddClass: (name: String, gradeLevel: String, major: String, homeroom: String) -> Unit,
    onUpdateClass: (SchoolClassEntity) -> Unit,
    onDeleteClass: (SchoolClassEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<SchoolClassEntity?>(null) }
    var deletingClass by remember { mutableStateOf<SchoolClassEntity?>(null) }

    val studentCountByClass = remember(students) {
        students.groupingBy { it.classId }.eachCount()
    }

    val filteredClasses = remember(classes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) classes
        else classes.filter {
            it.name.lowercase().contains(q) ||
                it.major.lowercase().contains(q) ||
                it.gradeLevel.lowercase().contains(q) ||
                it.homeroomTeacher.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingClass = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_class_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah kelas baru")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SearchInputField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Cari nama kelas, jurusan, atau wali kelas...",
                    testTag = "class_search_input"
                )
            }

            if (filteredClasses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Class,
                        title = if (classes.isEmpty()) "Belum Ada Data Kelas" else "Kelas Tidak Ditemukan",
                        description = if (classes.isEmpty()) {
                            "Tekan tombol + untuk menambahkan kelas baru seperti X-E.1, XI-F.1, atau XII-MIPA 1."
                        } else {
                            "Tidak ada kelas yang cocok dengan pencarian \"$searchQuery\"."
                        },
                        actionLabel = if (classes.isEmpty()) "Tambah Kelas" else null,
                        onAction = if (classes.isEmpty()) {
                            {
                                editingClass = null
                                showFormDialog = true
                            }
                        } else null
                    )
                }
            } else {
                items(items = filteredClasses, key = { it.id }) { schoolClass ->
                    val count = studentCountByClass[schoolClass.id] ?: 0
                    ClassItemCard(
                        schoolClass = schoolClass,
                        studentCount = count,
                        onEdit = {
                            editingClass = schoolClass
                            showFormDialog = true
                        },
                        onDelete = { deletingClass = schoolClass }
                    )
                }
            }
        }
    }

    if (showFormDialog) {
        ClassFormDialog(
            initial = editingClass,
            onDismiss = { showFormDialog = false },
            onSave = { name, grade, major, homeroom ->
                val target = editingClass
                if (target == null) {
                    onAddClass(name, grade, major, homeroom)
                } else {
                    onUpdateClass(
                        target.copy(
                            name = name,
                            gradeLevel = grade,
                            major = major,
                            homeroomTeacher = homeroom
                        )
                    )
                }
                showFormDialog = false
            }
        )
    }

    deletingClass?.let { target ->
        val count = studentCountByClass[target.id] ?: 0
        ConfirmDeleteDialog(
            title = "Hapus Kelas ${target.name}?",
            message = if (count > 0) {
                "Kelas ini memiliki $count siswa terdaftar. Menghapus kelas akan ikut menghapus data siswa dan riwayat absensi terkait."
            } else {
                "Apakah Anda yakin ingin menghapus kelas \"${target.name}\"?"
            },
            onConfirm = {
                onDeleteClass(target)
                deletingClass = null
            },
            onDismiss = { deletingClass = null }
        )
    }
}

@Composable
private fun ClassItemCard(
    schoolClass: SchoolClassEntity,
    studentCount: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = schoolClass.gradeLevel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = schoolClass.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = schoolClass.major,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (schoolClass.homeroomTeacher.isNotBlank()) {
                    Text(
                        text = "Wali: ${schoolClass.homeroomTeacher}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$studentCount siswa",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_class_${schoolClass.id}")) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Ubah kelas ${schoolClass.name}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_class_${schoolClass.id}")) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Hapus kelas ${schoolClass.name}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ClassFormDialog(
    initial: SchoolClassEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, gradeLevel: String, major: String, homeroom: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var gradeLevel by remember { mutableStateOf(initial?.gradeLevel ?: "X") }
    var major by remember { mutableStateOf(initial?.major ?: "Merdeka") }
    var homeroom by remember { mutableStateOf(initial?.homeroomTeacher.orEmpty()) }
    var nameError by remember { mutableStateOf<String?>(null) }

    val grades = listOf("X", "XI", "XII")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Tambah Kelas Baru" else "Ubah Data Kelas",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text("Nama Kelas *") },
                    placeholder = { Text("Mis. X-E.1 atau XI-F.2") },
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("class_name_input")
                )
                DropdownPickerField(
                    label = "Tingkat",
                    selectedText = "Kelas $gradeLevel",
                    options = grades,
                    optionLabel = { "Kelas $it" },
                    onSelect = { gradeLevel = it },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = major,
                    onValueChange = { major = it },
                    label = { Text("Jurusan / Peminatan") },
                    placeholder = { Text("Mis. Merdeka, MIPA, IPS") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = homeroom,
                    onValueChange = { homeroom = it },
                    label = { Text("Wali Kelas (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = "Nama kelas tidak boleh kosong"
                    } else {
                        onSave(name.trim(), gradeLevel, major.trim().ifEmpty { "Umum" }, homeroom.trim())
                    }
                },
                modifier = Modifier.testTag("save_class_button")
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
