package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val showInBottomBar: Boolean = false
) {
    BERANDA(
        route = "beranda",
        label = "Beranda",
        shortLabel = "Beranda",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        showInBottomBar = true
    ),
    ABSENSI(
        route = "absensi",
        label = "Absensi Siswa",
        shortLabel = "Absensi",
        selectedIcon = Icons.AutoMirrored.Rounded.FactCheck,
        unselectedIcon = Icons.AutoMirrored.Outlined.FactCheck,
        showInBottomBar = true
    ),
    PENILAIAN(
        route = "penilaian",
        label = "Penilaian Siswa",
        shortLabel = "Nilai",
        selectedIcon = Icons.Rounded.Grading,
        unselectedIcon = Icons.Outlined.Grading,
        showInBottomBar = true
    ),
    REKAP(
        route = "rekap",
        label = "Rekap & Laporan",
        shortLabel = "Rekap",
        selectedIcon = Icons.Rounded.Assessment,
        unselectedIcon = Icons.Outlined.Assessment,
        showInBottomBar = true
    ),
    SISWA(
        route = "siswa",
        label = "Data Siswa",
        shortLabel = "Siswa",
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        showInBottomBar = true
    ),
    KELAS(
        route = "kelas",
        label = "Data Kelas",
        shortLabel = "Kelas",
        selectedIcon = Icons.Rounded.Class,
        unselectedIcon = Icons.Outlined.Class
    ),
    GURU_MAPEL(
        route = "guru_mapel",
        label = "Guru & Mata Pelajaran",
        shortLabel = "Guru/Mapel",
        selectedIcon = Icons.Rounded.School,
        unselectedIcon = Icons.Outlined.School
    ),
    BACKUP(
        route = "backup",
        label = "Backup & Restore",
        shortLabel = "Backup",
        selectedIcon = Icons.Rounded.Backup,
        unselectedIcon = Icons.Outlined.Backup
    ),
    PENGATURAN(
        route = "pengaturan",
        label = "Pengaturan",
        shortLabel = "Pengaturan",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings
    );

    companion object {
        val exitIcon: ImageVector = Icons.AutoMirrored.Outlined.Logout
        fun fromRoute(route: String?): AppDestination {
            return entries.firstOrNull { it.route == route } ?: BERANDA
        }
    }
}
