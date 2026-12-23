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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.remote.CloudSyncUiState
import com.example.ui.components.ConnectivityStatusBadge
import com.example.ui.viewmodel.DashboardUiState
import com.example.util.DatabaseBackupManager
import com.example.util.DateUtils
import com.example.util.ValidatedBackupPreview

@Composable
fun BackupRestoreScreen(
    settings: AppSettings,
    dashboard: DashboardUiState,
    attendanceRecordCount: Int,
    gradeRecordCount: Int = 0,
    isConnected: Boolean,
    isBusy: Boolean,
    cloudSyncState: CloudSyncUiState = CloudSyncUiState(),
    pendingPreview: ValidatedBackupPreview?,
    onCloudBackup: () -> Unit = {},
    onCloudRestore: () -> Unit = {},
    onExportBackup: (Uri) -> Unit,
    onInspectBackupFile: (Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onDismissPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCloudRestoreConfirm by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInspectBackupFile(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isBusy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        // Current Database Summary Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Storage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Database Lokal Room", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Backup terakhir: ${settings.lastBackupInfo}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupCountChip("Kelas", dashboard.classCount, Modifier.weight(1f))
                            BackupCountChip("Siswa", dashboard.studentCount, Modifier.weight(1f))
                            BackupCountChip("Guru/Mapel", dashboard.teacherSubjectCount, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupCountChip("Absensi", attendanceRecordCount, Modifier.weight(1f))
                            BackupCountChip("Nilai (T/UH/Ujian)", gradeRecordCount, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Cloud Sync / Online Backup Card (tied to Google email)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (cloudSyncState.hasRemoteBackup) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Backup Cloud Akun Email",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = cloudSyncState.email.ifBlank { "Akun Google aktif" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ConnectivityStatusBadge(isConnected = isConnected, compact = true)
                    }

                    val remoteProfile = cloudSyncState.profile
                    val lastSyncText = cloudSyncState.lastSyncMillis?.let { DateUtils.formatTimestamp(it) }
                        ?: "Belum pernah dicadangkan ke cloud"
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sinkronisasi terakhir: $lastSyncText",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (remoteProfile != null && remoteProfile.totalRecords > 0L) {
                                    "Tersimpan di cloud: ${remoteProfile.classCount} kelas • ${remoteProfile.studentCount} siswa • ${remoteProfile.teacherSubjectCount} guru/mapel • ${remoteProfile.attendanceCount} absensi • ${remoteProfile.gradeCount} nilai"
                                } else {
                                    "Belum ada data backup di cloud untuk email ini."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "Saat Anda login dengan email Google yang sama di HP/tablet lain, seluruh data dapat langsung dipulihkan dari cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCloudBackup,
                            enabled = !isBusy && !cloudSyncState.isSyncing && isConnected,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cloud_backup_button")
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup Cloud", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showCloudRestoreConfirm = true },
                            enabled = !isBusy && !cloudSyncState.isSyncing && isConnected && cloudSyncState.hasRemoteBackup,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cloud_restore_button")
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pulihkan", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Backup Card (SAF / Google Drive manual file)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Cadangkan (Backup) Database", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Simpan seluruh data kelas, siswa, guru/mapel, absensi, dan nilai (T/UH/Ujian) ke file backup ber-checksum SHA-256. Gunakan pemilih file Android (SAF) untuk menyimpannya di perangkat atau langsung ke Google Drive Anda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            exportLauncher.launch(DatabaseBackupManager.suggestedFileName())
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("backup_export_button")
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Buat File Backup (Perangkat / Drive)")
                    }
                }
            }
        }

        // Restore Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Text("Pulihkan (Restore) Database", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Pilih file backup e-Smapa dari penyimpanan HP atau Google Drive. Sebelum data diganti, aplikasi akan memvalidasi format, relasi data, serta checksum keamanan dan menampilkan pratinjau untuk konfirmasi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("backup_import_button")
                    ) {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pilih File Backup untuk Restore")
                    }
                }
            }
        }

        // Safety & Google Drive Info Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Keamanan & Panduan", style = MaterialTheme.typography.titleSmall)
                        }
                        ConnectivityStatusBadge(isConnected = isConnected, compact = true)
                    }
                    SafetyTipRow("Backup Cloud otomatis terisolasi per akun email Google Anda sehingga aman digunakan di berbagai perangkat.")
                    SafetyTipRow("Database lokal Room tetap menyimpan salinan offline sehingga aplikasi cepat dan responsif.")
                    SafetyTipRow("Anda juga dapat menyimpan file JSON ke Google Drive melalui pemilih file Android (SAF) pada tombol Backup / Restore di atas.")
                    SafetyTipRow("Data lama hanya diganti setelah Anda mengonfirmasi Restore baik dari Cloud maupun dari file JSON.")
                    SafetyTipRow("Validasi SHA-256 mencegah file rusak atau bukan milik e-Smapa merusak database Anda.")
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    pendingPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissPreview,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Konfirmasi Restore Database", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "File backup valid dan lolos verifikasi SHA-256:",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "• Sekolah: ${preview.schoolName}\n" +
                            "• Waktu backup: ${if (preview.exportedAt > 0) DateUtils.formatTimestamp(preview.exportedAt) else "-"}\n" +
                            "• Isi data: ${preview.classCount} kelas, ${preview.studentCount} siswa, ${preview.teacherSubjectCount} guru/mapel, ${preview.attendanceCount} absensi, ${preview.gradeCount} nilai",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "PERHATIAN: Seluruh data saat ini di perangkat akan diganti dengan isi file backup di atas. Lanjutkan?",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRestore,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_restore_button")
                ) {
                    Text("Ya, Pulihkan Data")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPreview) {
                    Text("Batal")
                }
            }
        )
    }

    if (showCloudRestoreConfirm) {
        val remote = cloudSyncState.profile
        AlertDialog(
            onDismissRequest = { showCloudRestoreConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Pulihkan Data dari Cloud?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Data dari akun ${cloudSyncState.email} akan diunduh ke perangkat ini:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (remote != null) {
                        Text(
                            text = "• Sekolah: ${remote.schoolName}\n" +
                                "• Isi cloud: ${remote.classCount} kelas, ${remote.studentCount} siswa, ${remote.teacherSubjectCount} guru/mapel, ${remote.attendanceCount} absensi, ${remote.gradeCount} nilai",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "PERHATIAN: Data lokal saat ini akan diganti dengan data terbaru dari cloud.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCloudRestoreConfirm = false
                        onCloudRestore()
                    },
                    modifier = Modifier.testTag("confirm_cloud_restore_button")
                ) {
                    Text("Ya, Pulihkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloudRestoreConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun BackupCountChip(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SafetyTipRow(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
