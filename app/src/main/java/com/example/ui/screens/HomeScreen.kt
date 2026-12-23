package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.SessionSummary
import com.example.ui.components.AttendanceDonutChart
import com.example.ui.components.ConnectivityStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineStorageNotice
import com.example.ui.components.SchoolLogoImage
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPillChip
import com.example.ui.components.statusAccentColor
import com.example.ui.navigation.AppDestination
import com.example.ui.theme.SmapaBlue
import com.example.ui.theme.SmapaBlueDark
import com.example.ui.theme.SmapaGreen
import com.example.ui.theme.SmapaSky
import com.example.ui.viewmodel.DashboardUiState
import com.example.util.DateUtils

@Composable
fun HomeScreen(
    settings: AppSettings,
    dashboard: DashboardUiState,
    isConnected: Boolean,
    onNavigate: (AppDestination) -> Unit,
    onOpenSession: (SessionSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Branded Hero Banner Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(SmapaBlueDark, SmapaBlue, SmapaSky)
                        )
                    )
                    .padding(18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConnectivityStatusBadge(isConnected = isConnected, darkSurface = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.94f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_smapa_inspiratif),
                                    contentDescription = stringResource(R.string.cd_smapa_logo),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "e-Smapa",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = SmapaBlueDark
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SchoolLogoImage(logoPath = settings.logoPath, size = 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Halo, ${settings.teacherName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = settings.schoolName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = DateUtils.isoToDisplayFull(DateUtils.todayIso()),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onNavigate(AppDestination.ABSENSI) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = SmapaBlueDark
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hero_start_attendance_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.FactCheck,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Mulai Absensi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .clickable { onNavigate(AppDestination.REKAP) }
                                .testTag("hero_report_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Assessment,
                                    contentDescription = "Rekap & PDF",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Rekap PDF",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // KPI Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardKpiCard(
                        title = "Total Kelas",
                        value = dashboard.classCount.toString(),
                        subtitle = "Rombel aktif",
                        icon = Icons.Rounded.Class,
                        accent = SmapaBlue,
                        onClick = { onNavigate(AppDestination.KELAS) },
                        modifier = Modifier.weight(1f)
                    )
                    DashboardKpiCard(
                        title = "Total Siswa",
                        value = dashboard.studentCount.toString(),
                        subtitle = "Siswa terdaftar",
                        icon = Icons.Rounded.Groups,
                        accent = SmapaSky,
                        onClick = { onNavigate(AppDestination.SISWA) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardKpiCard(
                        title = "Guru & Mapel",
                        value = dashboard.teacherSubjectCount.toString(),
                        subtitle = "Pengampu aktif",
                        icon = Icons.Rounded.School,
                        accent = SmapaGreen,
                        onClick = { onNavigate(AppDestination.GURU_MAPEL) },
                        modifier = Modifier.weight(1f)
                    )
                    DashboardKpiCard(
                        title = "Absensi Hari Ini",
                        value = dashboard.todaySummary.total.toString(),
                        subtitle = "${dashboard.todaySessionsCount} sesi tercatat",
                        icon = Icons.AutoMirrored.Rounded.FactCheck,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigate(AppDestination.ABSENSI) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Today's Summary Chart & Breakdown
        item {
            val activeSummary = if (dashboard.todaySummary.total > 0) dashboard.todaySummary else dashboard.overallSummary
            val summaryTitle = if (dashboard.todaySummary.total > 0) "Ringkasan Hari Ini" else "Ringkasan Keseluruhan"
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeaderRow(
                        title = summaryTitle,
                        actionLabel = "Lihat Rekap",
                        onAction = { onNavigate(AppDestination.REKAP) }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AttendanceDonutChart(summary = activeSummary, size = 108.dp, strokeWidth = 13.dp)
                        Spacer(Modifier.width(18.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryBarRow(AttendanceStatus.HADIR, activeSummary.hadir, activeSummary.total)
                            SummaryBarRow(AttendanceStatus.IZIN, activeSummary.izin, activeSummary.total)
                            SummaryBarRow(AttendanceStatus.SAKIT, activeSummary.sakit, activeSummary.total)
                            SummaryBarRow(AttendanceStatus.ALPA, activeSummary.alpa, activeSummary.total)
                        }
                    }
                }
            }
        }

        // Quick Shortcut Menu Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Menu Cepat",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        label = "Penilaian",
                        icon = Icons.Rounded.Grading,
                        onClick = { onNavigate(AppDestination.PENILAIAN) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = "Guru/Mapel",
                        icon = Icons.Rounded.School,
                        onClick = { onNavigate(AppDestination.GURU_MAPEL) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = "Backup",
                        icon = Icons.Rounded.Backup,
                        onClick = { onNavigate(AppDestination.BACKUP) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = "Pengaturan",
                        icon = Icons.Rounded.Settings,
                        onClick = { onNavigate(AppDestination.PENGATURAN) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Recent Attendance Sessions
        item {
            SectionHeaderRow(
                title = "Sesi Absensi Terbaru",
                actionLabel = "Semua",
                onAction = { onNavigate(AppDestination.REKAP) }
            )
        }

        if (dashboard.recentSessions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "Belum Ada Absensi Tercatat",
                    description = "Pilih kelas dan mata pelajaran di menu Absensi untuk mulai mencatat kehadiran siswa.",
                    actionLabel = "Isi Absensi Pertama",
                    onAction = { onNavigate(AppDestination.ABSENSI) }
                )
            }
        } else {
            items(
                items = dashboard.recentSessions,
                key = { "${it.classId}_${it.teacherSubjectId}_${it.date}_${it.session}" }
            ) { session ->
                RecentSessionCard(session = session, onClick = { onOpenSession(session) })
            }
        }

        item {
            OfflineStorageNotice(isConnected = isConnected)
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SummaryBarRow(
    status: AttendanceStatus,
    count: Int,
    total: Int
) {
    val accent = statusAccentColor(status)
    val fraction = if (total == 0) 0f else (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = status.label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count (${if (total == 0) "0%" else DateUtils.formatPercent(fraction * 100f)})",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
        Spacer(Modifier.height(4.dp))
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
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentSessionCard(
    session: SessionSummary,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${session.className} • ${session.subjectName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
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
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = session.session,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = DateUtils.isoToDisplayShort(session.date),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
