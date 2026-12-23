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
import androidx.compose.material.icons.rounded.School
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchInputField

@Composable
fun TeacherSubjectScreen(
    teacherSubjects: List<TeacherSubjectEntity>,
    onAdd: (teacherName: String, subjectName: String, nip: String) -> Unit,
    onUpdate: (TeacherSubjectEntity) -> Unit,
    onDelete: (TeacherSubjectEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<TeacherSubjectEntity?>(null) }
    var deletingItem by remember { mutableStateOf<TeacherSubjectEntity?>(null) }

    val filtered = remember(teacherSubjects, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) teacherSubjects
        else teacherSubjects.filter {
            it.teacherName.lowercase().contains(q) ||
                it.subjectName.lowercase().contains(q) ||
                it.nip.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_teacher_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah guru dan mata pelajaran")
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
                SearchInputField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Cari nama guru, NIP, atau mata pelajaran...",
                    testTag = "teacher_search_input"
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.School,
                        title = if (teacherSubjects.isEmpty()) "Belum Ada Guru & Mata Pelajaran" else "Data Tidak Ditemukan",
                        description = if (teacherSubjects.isEmpty()) {
                            "Tekan tombol + untuk menambahkan guru beserta mata pelajaran yang diampu."
                        } else {
                            "Tidak ada data guru/mapel yang cocok dengan \"$searchQuery\"."
                        },
                        actionLabel = if (teacherSubjects.isEmpty()) "Tambah Guru/Mapel" else null,
                        onAction = if (teacherSubjects.isEmpty()) {
                            {
                                editingItem = null
                                showDialog = true
                            }
                        } else null
                    )
                }
            } else {
                items(items = filtered, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.subjectName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.teacherName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.nip.isNotBlank()) {
                                    Text(
                                        text = "NIP: ${item.nip}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    editingItem = item
                                    showDialog = true
                                },
                                modifier = Modifier.testTag("edit_teacher_${item.id}")
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Ubah ${item.subjectName}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { deletingItem = item },
                                modifier = Modifier.testTag("delete_teacher_${item.id}")
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus ${item.subjectName}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        TeacherSubjectDialog(
            initial = editingItem,
            onDismiss = { showDialog = false },
            onSave = { teacher, subject, nip ->
                val target = editingItem
                if (target == null) {
                    onAdd(teacher, subject, nip)
                } else {
                    onUpdate(target.copy(teacherName = teacher, subjectName = subject, nip = nip))
                }
                showDialog = false
            }
        )
    }

    deletingItem?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Guru / Mapel?",
            message = "Menghapus \"${target.subjectName}\" (${target.teacherName}) akan ikut menghapus riwayat absensi terkait.",
            onConfirm = {
                onDelete(target)
                deletingItem = null
            },
            onDismiss = { deletingItem = null }
        )
    }
}

@Composable
private fun TeacherSubjectDialog(
    initial: TeacherSubjectEntity?,
    onDismiss: () -> Unit,
    onSave: (teacherName: String, subjectName: String, nip: String) -> Unit
) {
    var teacherName by remember { mutableStateOf(initial?.teacherName.orEmpty()) }
    var subjectName by remember { mutableStateOf(initial?.subjectName.orEmpty()) }
    var nip by remember { mutableStateOf(initial?.nip.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Tambah Guru & Mapel" else "Ubah Guru & Mapel",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = teacherName,
                    onValueChange = {
                        teacherName = it
                        errorMsg = null
                    },
                    label = { Text("Nama Guru *") },
                    placeholder = { Text("Mis. Dra. Sri Wahyuni, M.Pd.") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_name_input")
                )
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = {
                        subjectName = it
                        errorMsg = null
                    },
                    label = { Text("Mata Pelajaran *") },
                    placeholder = { Text("Mis. Matematika Wajib") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_name_input")
                )
                OutlinedTextField(
                    value = nip,
                    onValueChange = { nip = it },
                    label = { Text("NIP (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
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
                        teacherName.trim().isEmpty() -> errorMsg = "Nama guru wajib diisi."
                        subjectName.trim().isEmpty() -> errorMsg = "Mata pelajaran wajib diisi."
                        else -> onSave(teacherName.trim(), subjectName.trim(), nip.trim())
                    }
                },
                modifier = Modifier.testTag("save_teacher_button")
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
