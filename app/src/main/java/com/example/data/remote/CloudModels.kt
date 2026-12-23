package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.repository.DatabaseSnapshot
import com.example.util.DateUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val teacherName: String = "Guru Pengampu",
    val schoolName: String = "SMA Negeri 4 Semarang",
    val schoolAddress: String = "Jl. Karangrejo Raya No. 12A, Banyumanik, Kota Semarang",
    val academicYear: String = DateUtils.availableAcademicYears().first(),
    val teacherNip: String = "",
    val gradePresetsJson: String = "",
    val themeMode: String = "SYSTEM",
    val profilePhotoBase64: String = "",
    val classCount: Long = 0L,
    val studentCount: Long = 0L,
    val teacherSubjectCount: Long = 0L,
    val attendanceCount: Long = 0L,
    val gradeCount: Long = 0L,
    @ServerTimestamp val lastSyncAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalRecords: Long
        get() = classCount + studentCount + teacherSubjectCount + attendanceCount + gradeCount

    val hasMeaningfulProfile: Boolean
        get() = teacherNip.isNotBlank() ||
            profilePhotoBase64.isNotBlank() ||
            gradePresetsJson.isNotBlank() ||
            lastSyncAt != null ||
            totalRecords > 0L
}

data class CloudBackupSummary(
    val classCount: Int = 0,
    val studentCount: Int = 0,
    val teacherSubjectCount: Int = 0,
    val attendanceCount: Int = 0,
    val gradeCount: Int = 0,
    val syncedAtMillis: Long = System.currentTimeMillis()
)

data class CloudRestoreResult(
    val snapshot: DatabaseSnapshot,
    val profile: CloudUserProfile?,
    val classCount: Int,
    val studentCount: Int,
    val teacherSubjectCount: Int,
    val attendanceCount: Int,
    val gradeCount: Int
)

data class CloudSyncUiState(
    val email: String = "",
    val displayName: String = "",
    val isSyncing: Boolean = false,
    val isCheckingBackup: Boolean = false,
    val profile: CloudUserProfile? = null,
    val lastSyncMillis: Long? = null,
    val lastError: String? = null
) {
    val hasRemoteBackup: Boolean
        get() = (profile?.totalRecords ?: 0L) > 0L || profile?.lastSyncAt != null
}
