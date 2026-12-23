package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.local.ClassGradeTemplateCounts
import com.example.data.local.SettingsDataStore
import com.example.data.local.entity.AttendanceDetailRecord
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.AttendanceSummary
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeEntity
import com.example.data.local.entity.GradeSessionSummary
import com.example.data.local.entity.GradeSummary
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.SessionSummary
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.StudentGradeRecapRow
import com.example.data.local.entity.StudentRecapRow
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.CloudSyncUiState
import com.example.data.repository.AttendanceRepository
import com.example.ui.theme.ThemeMode
import com.example.util.AttendanceTemplatePreview
import com.example.util.CsvTemplateManager
import com.example.util.DatabaseBackupManager
import com.example.util.DateUtils
import com.example.util.ExcelReportGenerator
import com.example.util.GradeCsvTemplateManager
import com.example.util.GradePdfReportGenerator
import com.example.util.GradePdfReportPayload
import com.example.util.GradeTemplatePreview
import com.example.util.PdfReportGenerator
import com.example.util.PdfReportPayload
import com.example.util.ProfilePhotoSyncUtils
import com.example.util.StudentTemplatePreview
import com.example.util.ValidatedBackupPreview
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DashboardUiState(
    val classCount: Int = 0,
    val studentCount: Int = 0,
    val teacherSubjectCount: Int = 0,
    val todaySummary: AttendanceSummary = AttendanceSummary(),
    val todaySessionsCount: Int = 0,
    val overallSummary: AttendanceSummary = AttendanceSummary(),
    val recentSessions: List<SessionSummary> = emptyList()
)

data class AttendanceDraftEntry(
    val status: AttendanceStatus? = null,
    val note: String = ""
)

data class AttendanceSessionUiState(
    val selectedClassId: Long = 0L,
    val selectedTeacherSubjectId: Long = 0L,
    val date: String = DateUtils.todayIso(),
    val session: String = "Harian",
    val isExistingSession: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val drafts: Map<Long, AttendanceDraftEntry> = emptyMap()
)

data class GradeDraftEntry(
    val scoreText: String = "",
    val note: String = ""
)

data class GradeSessionUiState(
    val selectedClassId: Long = 0L,
    val selectedTeacherSubjectId: Long = 0L,
    val type: GradeType = GradeType.TUGAS,
    val title: String = "T1",
    val date: String = DateUtils.todayIso(),
    val isExistingSession: Boolean = false,
    val editingOriginalSession: GradeSessionSummary? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val autoSaveStatus: String = "",
    val drafts: Map<Long, GradeDraftEntry> = emptyMap()
)

enum class ReportPeriod(val label: String) {
    HARIAN("Harian"),
    MINGGUAN("Mingguan"),
    BULANAN("Bulanan"),
    PER_SISWA("Siswa"),
    KUSTOM("Rentang")
}

class MainViewModel(
    private val repository: AttendanceRepository,
    private val settingsStore: SettingsDataStore,
    val isConnected: StateFlow<Boolean>,
    private val cloudSyncRepository: CloudSyncRepository? = null,
    private val currentUserId: String = "",
    private val userEmail: String = "",
    private val userDisplayName: String = "",
    private val appContext: Context? = null
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val classes: StateFlow<List<SchoolClassEntity>> = repository.classes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val students: StateFlow<List<StudentEntity>> = repository.students.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val teacherSubjects: StateFlow<List<TeacherSubjectEntity>> = repository.teacherSubjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val attendanceDetails: StateFlow<List<AttendanceDetailRecord>> = repository.attendanceDetails.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val gradeDetails: StateFlow<List<GradeDetailRecord>> = repository.gradeDetails.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val dashboardState: StateFlow<DashboardUiState> = combine(
        classes,
        students,
        teacherSubjects,
        attendanceDetails
    ) { classList, studentList, tsList, details ->
        val today = DateUtils.todayIso()
        val todayRecords = details.filter { it.date == today }
        val todaySummary = summarizeDetails(todayRecords)
        val overallSummary = summarizeDetails(details)
        val todaySessionKeys = todayRecords.map {
            "${it.classId}_${it.teacherSubjectId}_${it.date}_${it.session}"
        }.distinct()

        val recentSessions = buildSessionSummaries(details).take(5)

        DashboardUiState(
            classCount = classList.size,
            studentCount = studentList.size,
            teacherSubjectCount = tsList.size,
            todaySummary = todaySummary,
            todaySessionsCount = todaySessionKeys.size,
            overallSummary = overallSummary,
            recentSessions = recentSessions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _attendanceState = MutableStateFlow(AttendanceSessionUiState())
    val attendanceState: StateFlow<AttendanceSessionUiState> = _attendanceState.asStateFlow()

    private val _gradeState = MutableStateFlow(GradeSessionUiState())
    val gradeState: StateFlow<GradeSessionUiState> = _gradeState.asStateFlow()

    private val _pendingRestorePreview = MutableStateFlow<ValidatedBackupPreview?>(null)
    val pendingRestorePreview: StateFlow<ValidatedBackupPreview?> = _pendingRestorePreview.asStateFlow()

    private val _pendingAttendanceImport = MutableStateFlow<AttendanceTemplatePreview?>(null)
    val pendingAttendanceImport: StateFlow<AttendanceTemplatePreview?> = _pendingAttendanceImport.asStateFlow()

    private val _pendingStudentImport = MutableStateFlow<StudentTemplatePreview?>(null)
    val pendingStudentImport: StateFlow<StudentTemplatePreview?> = _pendingStudentImport.asStateFlow()

    private val _pendingGradeImport = MutableStateFlow<GradeTemplatePreview?>(null)
    val pendingGradeImport: StateFlow<GradeTemplatePreview?> = _pendingGradeImport.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(
        CloudSyncUiState(
            email = userEmail,
            displayName = userDisplayName
        )
    )
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private val _showAutoRestorePrompt = MutableStateFlow(false)
    val showAutoRestorePrompt: StateFlow<Boolean> = _showAutoRestorePrompt.asStateFlow()

    private var hasCheckedInitialCloud = false
    private var initialSyncCompleted = false
    private var isApplyingCloudData = false
    private var lastObservedFingerprint = ""
    private var autoBackupJob: Job? = null
    private val studentAutoSaveJobs = mutableMapOf<Long, Job>()

    init {
        if (cloudSyncRepository != null && currentUserId.isNotBlank()) {
            viewModelScope.launch {
                cloudSyncRepository.observeUserProfile(currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        _cloudSyncState.value = _cloudSyncState.value.copy(
                            lastError = rootError.message
                        )
                    }
                    .collect { profile ->
                        _cloudSyncState.value = _cloudSyncState.value.copy(
                            profile = profile,
                            lastSyncMillis = profile?.lastSyncAt?.toDate()?.time
                                ?: _cloudSyncState.value.lastSyncMillis,
                            lastError = null
                        )
                    }
            }
            viewModelScope.launch {
                if (hasCheckedInitialCloud) return@launch
                hasCheckedInitialCloud = true
                performInitialCloudSync()
            }
            // Automatically back up local DB changes after a short debounce whenever online
            viewModelScope.launch {
                combine(
                    classes,
                    students,
                    teacherSubjects,
                    attendanceDetails,
                    gradeDetails
                ) { cls, stu, ts, att, grd ->
                    buildLocalFingerprint(cls, stu, ts, att, grd)
                }
                    .distinctUntilChanged()
                    .collect { fp ->
                        if (!initialSyncCompleted || isApplyingCloudData) {
                            lastObservedFingerprint = fp
                            return@collect
                        }
                        if (fp == lastObservedFingerprint) return@collect
                        lastObservedFingerprint = fp
                        scheduleAutoBackup(includeProfilePhoto = false)
                    }
            }
            // Retry syncing pending offline edits as soon as connectivity returns
            viewModelScope.launch {
                var wasConnected = isConnected.value
                isConnected.collect { connected ->
                    if (connected && !wasConnected && initialSyncCompleted) {
                        val currentSettings = settingsStore.settingsFlow.first()
                        if (currentSettings.hasUnsyncedChanges) {
                            syncSilentToCloud(includeProfilePhoto = true)
                        }
                    }
                    wasConnected = connected
                }
            }
        }
    }

    private fun buildLocalFingerprint(
        cls: List<SchoolClassEntity>,
        stu: List<StudentEntity>,
        ts: List<TeacherSubjectEntity>,
        att: List<AttendanceDetailRecord>,
        grd: List<GradeDetailRecord>
    ): String {
        return buildString {
            append(cls.size).append(':').append(cls.sumOf { it.hashCode().toLong() }).append('|')
            append(stu.size).append(':').append(stu.sumOf { it.hashCode().toLong() }).append('|')
            append(ts.size).append(':').append(ts.sumOf { it.hashCode().toLong() }).append('|')
            append(att.size).append(':').append(att.sumOf { it.updatedAt }).append(':').append(att.sumOf { it.status.hashCode().toLong() }).append('|')
            append(grd.size).append(':').append(grd.sumOf { it.updatedAt }).append(':').append(grd.sumOf { it.score.toBits() })
        }
    }

    private suspend fun performInitialCloudSync() {
        val syncRepo = cloudSyncRepository ?: return
        _cloudSyncState.value = _cloudSyncState.value.copy(isCheckingBackup = true)

        val currentSettings = settingsStore.settingsFlow.first()
        val isDifferentAccount = currentSettings.lastActiveUid.isNotBlank() &&
            currentSettings.lastActiveUid != currentUserId
        val localSnapshot = repository.getSnapshot()
        val localHasData = localSnapshot.classes.isNotEmpty() ||
            localSnapshot.students.isNotEmpty() ||
            localSnapshot.teacherSubjects.isNotEmpty() ||
            localSnapshot.attendance.isNotEmpty() ||
            localSnapshot.grades.isNotEmpty()

        if (isConnected.value) {
            val remoteProfile = syncRepo.fetchUserProfile().getOrNull()
            val remoteSyncMs = remoteProfile?.lastSyncAt?.toDate()?.time
                ?: remoteProfile?.updatedAt?.toDate()?.time
                ?: 0L
            val remoteHasBackup = remoteProfile?.hasMeaningfulProfile == true

            when {
                // Switching to a different email on the same phone
                isDifferentAccount -> {
                    if (remoteHasBackup) {
                        applyCloudRestoreSilently(notifyUser = true)
                    } else {
                        isApplyingCloudData = true
                        repository.clearAllData()
                        appContext?.let { ProfilePhotoSyncUtils.clearAllLocalPhotos(it) }
                        settingsStore.resetForAccountSwitch(currentUserId, userDisplayName)
                        isApplyingCloudData = false
                        val freshSettings = settingsStore.settingsFlow.first()
                        syncRepo.ensureUserProfile(userEmail, userDisplayName, freshSettings)
                        loadAttendanceSession()
                        loadGradeSession()
                    }
                }
                // New device / fresh install / empty local DB: automatically restore everything!
                currentSettings.lastActiveUid.isBlank() || !localHasData -> {
                    if (remoteHasBackup) {
                        applyCloudRestoreSilently(notifyUser = true)
                    } else if (localHasData) {
                        settingsStore.updateCloudSyncMeta(uid = currentUserId)
                        syncSilentToCloud(includeProfilePhoto = true)
                    } else {
                        settingsStore.updateCloudSyncMeta(uid = currentUserId)
                        syncRepo.ensureUserProfile(userEmail, userDisplayName, currentSettings)
                    }
                }
                // Same account on same device: pull newer changes from another phone, or push local unsynced edits
                else -> {
                    val cloudIsNewer = remoteProfile != null &&
                        remoteHasBackup &&
                        remoteSyncMs > currentSettings.lastCloudSyncMillis
                    if (!currentSettings.hasUnsyncedChanges && cloudIsNewer) {
                        applyCloudRestoreSilently(notifyUser = true)
                    } else if (currentSettings.hasUnsyncedChanges || (localHasData && (remoteProfile == null || remoteProfile.totalRecords == 0L))) {
                        syncSilentToCloud(includeProfilePhoto = true)
                    } else {
                        syncRepo.ensureUserProfile(userEmail, userDisplayName, currentSettings)
                    }
                }
            }
        } else {
            // Offline: still isolate accounts if switching email on the same device
            if (isDifferentAccount) {
                isApplyingCloudData = true
                repository.clearAllData()
                appContext?.let { ProfilePhotoSyncUtils.clearAllLocalPhotos(it) }
                settingsStore.resetForAccountSwitch(currentUserId, userDisplayName)
                isApplyingCloudData = false
                loadAttendanceSession()
                loadGradeSession()
                emitMessage("Mode offline. Sambungkan internet untuk memulihkan data akun $userEmail.")
            } else if (currentSettings.lastActiveUid.isBlank()) {
                settingsStore.updateCloudSyncMeta(uid = currentUserId)
            }
        }

        // Snapshot final baseline fingerprint so initial load does not trigger a spurious upload
        lastObservedFingerprint = buildLocalFingerprint(
            classes.value,
            students.value,
            teacherSubjects.value,
            attendanceDetails.value,
            gradeDetails.value
        )
        initialSyncCompleted = true
        _cloudSyncState.value = _cloudSyncState.value.copy(isCheckingBackup = false)
    }

    private suspend fun applyCloudRestoreSilently(notifyUser: Boolean): Boolean {
        val syncRepo = cloudSyncRepository ?: return false
        isApplyingCloudData = true
        _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, lastError = null)
        return try {
            val result = syncRepo.pullBackupFromCloud()
            val restored = result.getOrNull()
            if (restored == null) {
                result.exceptionOrNull()?.let { err ->
                    _cloudSyncState.value = _cloudSyncState.value.copy(lastError = err.message)
                }
                return false
            }

            repository.replaceAllData(restored.snapshot)

            val prof = restored.profile
            val syncMs = prof?.lastSyncAt?.toDate()?.time
                ?: prof?.updatedAt?.toDate()?.time
                ?: System.currentTimeMillis()
            val formatted = DateUtils.formatTimestamp(syncMs)

            if (prof != null) {
                val restoredPhotoPath: String? = when {
                    prof.profilePhotoBase64.isNotBlank() && appContext != null -> {
                        withContext(Dispatchers.IO) {
                            ProfilePhotoSyncUtils.decodeToLocalFile(appContext, prof.profilePhotoBase64)
                        }.takeIf { it.isNotBlank() }
                    }
                    prof.profilePhotoBase64.isBlank() && appContext != null -> {
                        withContext(Dispatchers.IO) {
                            ProfilePhotoSyncUtils.clearAllLocalPhotos(appContext)
                        }
                        ""
                    }
                    else -> null
                }
                settingsStore.applyCloudProfile(
                    uid = currentUserId,
                    teacherName = prof.teacherName.ifBlank { userDisplayName.ifBlank { "Guru Pengampu" } },
                    teacherNip = prof.teacherNip,
                    schoolName = prof.schoolName.ifBlank { "SMA Negeri 4 Semarang" },
                    schoolAddress = prof.schoolAddress,
                    academicYear = prof.academicYear,
                    themeModeRaw = prof.themeMode,
                    gradePresetsJson = prof.gradePresetsJson,
                    restoredPhotoPath = restoredPhotoPath,
                    syncMillis = syncMs,
                    lastBackupInfo = "Cloud • $formatted"
                )
            } else {
                settingsStore.updateCloudSyncMeta(
                    uid = currentUserId,
                    syncMillis = syncMs,
                    unsynced = false,
                    lastBackupInfo = "Cloud • $formatted"
                )
            }

            loadAttendanceSession()
            loadGradeSession()
            _cloudSyncState.value = _cloudSyncState.value.copy(
                lastSyncMillis = syncMs,
                lastError = null
            )
            if (notifyUser) {
                emitMessage(
                    "Data akun $userEmail dipulihkan otomatis (${restored.classCount} kelas, ${restored.studentCount} siswa, ${restored.attendanceCount} absensi, ${restored.gradeCount} nilai)."
                )
            }
            true
        } finally {
            isApplyingCloudData = false
            _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = false)
        }
    }

    private fun scheduleAutoBackup(includeProfilePhoto: Boolean) {
        if (cloudSyncRepository == null || currentUserId.isBlank() || isApplyingCloudData) return
        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch {
            settingsStore.setHasUnsyncedChanges(true)
            delay(1800L)
            if (isConnected.value && !_cloudSyncState.value.isSyncing) {
                syncSilentToCloud(includeProfilePhoto = includeProfilePhoto)
            }
        }
    }

    private suspend fun encodeCurrentProfilePhoto(settings: AppSettings): String? {
        if (settings.profilePhotoPath.isBlank()) return ""
        return withContext(Dispatchers.IO) {
            ProfilePhotoSyncUtils.encodeToBase64(settings.profilePhotoPath)
        }.takeIf { it.isNotBlank() }
    }

    private suspend fun syncSilentToCloud(includeProfilePhoto: Boolean): Boolean {
        val syncRepo = cloudSyncRepository ?: return false
        if (currentUserId.isBlank() || !isConnected.value || _cloudSyncState.value.isSyncing) return false

        _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, lastError = null)
        return try {
            val snapshot = repository.getSnapshot()
            val currentSettings = settingsStore.settingsFlow.first()
            val photoB64 = if (includeProfilePhoto) encodeCurrentProfilePhoto(currentSettings) else null
            val result = syncRepo.pushBackupToCloud(
                snapshot = snapshot,
                settings = currentSettings,
                email = userEmail,
                displayName = userDisplayName,
                profilePhotoBase64 = photoB64
            )
            val summary = result.getOrNull()
            if (summary != null) {
                val formatted = DateUtils.formatTimestamp(summary.syncedAtMillis)
                settingsStore.updateCloudSyncMeta(
                    uid = currentUserId,
                    syncMillis = summary.syncedAtMillis,
                    unsynced = false,
                    lastBackupInfo = "Cloud • $formatted"
                )
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    lastSyncMillis = summary.syncedAtMillis,
                    lastError = null
                )
                true
            } else {
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    lastError = result.exceptionOrNull()?.message
                )
                false
            }
        } finally {
            _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = false)
        }
    }

    fun backupAndSignOut(onReadyToSignOut: () -> Unit) {
        autoBackupJob?.cancel()
        viewModelScope.launch {
            if (cloudSyncRepository != null && currentUserId.isNotBlank() && isConnected.value) {
                _isBusy.value = true
                _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, lastError = null)
                val snapshot = repository.getSnapshot()
                val currentSettings = settingsStore.settingsFlow.first()
                val photoB64 = encodeCurrentProfilePhoto(currentSettings)
                val result = cloudSyncRepository.pushBackupToCloud(
                    snapshot = snapshot,
                    settings = currentSettings,
                    email = userEmail,
                    displayName = userDisplayName,
                    profilePhotoBase64 = photoB64
                )
                result.onSuccess { summary ->
                    val formatted = DateUtils.formatTimestamp(summary.syncedAtMillis)
                    settingsStore.updateCloudSyncMeta(
                        uid = currentUserId,
                        syncMillis = summary.syncedAtMillis,
                        unsynced = false,
                        lastBackupInfo = "Cloud • $formatted"
                    )
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        lastSyncMillis = summary.syncedAtMillis,
                        lastError = null
                    )
                }.onFailure { err ->
                    settingsStore.updateCloudSyncMeta(uid = currentUserId, unsynced = true)
                    _cloudSyncState.value = _cloudSyncState.value.copy(lastError = err.message)
                }
                _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = false)
                _isBusy.value = false
            } else if (currentUserId.isNotBlank()) {
                settingsStore.updateCloudSyncMeta(uid = currentUserId, unsynced = true)
            }
            onReadyToSignOut()
        }
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun dismissAutoRestorePrompt() {
        _showAutoRestorePrompt.value = false
    }

    fun backupToCloud() {
        val syncRepo = cloudSyncRepository ?: run {
            emitMessage("Layanan backup cloud belum tersedia.")
            return
        }
        if (!isConnected.value) {
            emitMessage("Tidak ada koneksi internet. Sambungkan internet untuk backup ke cloud.")
            return
        }
        if (_cloudSyncState.value.isSyncing) return
        autoBackupJob?.cancel()
        viewModelScope.launch {
            _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, lastError = null)
            _isBusy.value = true
            val snapshot = repository.getSnapshot()
            val currentSettings = settingsStore.settingsFlow.first()
            val photoB64 = encodeCurrentProfilePhoto(currentSettings)
            val result = syncRepo.pushBackupToCloud(
                snapshot = snapshot,
                settings = currentSettings,
                email = userEmail,
                displayName = userDisplayName,
                profilePhotoBase64 = photoB64
            )
            _isBusy.value = false
            result.onSuccess { summary ->
                val formatted = DateUtils.formatTimestamp(summary.syncedAtMillis)
                settingsStore.updateCloudSyncMeta(
                    uid = currentUserId,
                    syncMillis = summary.syncedAtMillis,
                    unsynced = false,
                    lastBackupInfo = "Cloud • $formatted"
                )
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    lastSyncMillis = summary.syncedAtMillis
                )
                emitMessage(
                    "Backup cloud berhasil ke $userEmail (${summary.classCount} kelas, ${summary.studentCount} siswa, ${summary.attendanceCount} absensi, ${summary.gradeCount} nilai)."
                )
            }.onFailure { err ->
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    lastError = err.message
                )
                emitMessage(err.message ?: "Gagal mencadangkan data ke cloud.")
            }
        }
    }

    fun restoreFromCloud() {
        _showAutoRestorePrompt.value = false
        if (cloudSyncRepository == null) {
            emitMessage("Layanan backup cloud belum tersedia.")
            return
        }
        if (!isConnected.value) {
            emitMessage("Tidak ada koneksi internet. Sambungkan internet untuk memulihkan data dari cloud.")
            return
        }
        if (_cloudSyncState.value.isSyncing) return
        autoBackupJob?.cancel()
        viewModelScope.launch {
            _isBusy.value = true
            val ok = applyCloudRestoreSilently(notifyUser = true)
            _isBusy.value = false
            if (!ok) {
                emitMessage(_cloudSyncState.value.lastError ?: "Gagal mengunduh data dari cloud.")
            }
        }
    }

    // --- Class Actions ---
    fun addClass(name: String, gradeLevel: String, major: String, homeroom: String) {
        viewModelScope.launch {
            repository.addClass(name, gradeLevel, major, homeroom)
                .onSuccess { emitMessage("Kelas \"$name\" berhasil ditambahkan.") }
                .onFailure { emitMessage(it.message ?: "Gagal menambahkan kelas.") }
        }
    }

    fun updateClass(entity: SchoolClassEntity) {
        viewModelScope.launch {
            repository.updateClass(entity)
                .onSuccess { emitMessage("Data kelas berhasil diperbarui.") }
                .onFailure { emitMessage(it.message ?: "Gagal memperbarui kelas.") }
        }
    }

    fun deleteClass(entity: SchoolClassEntity) {
        viewModelScope.launch {
            repository.deleteClass(entity)
                .onSuccess { emitMessage("Kelas \"${entity.name}\" dihapus.") }
                .onFailure { emitMessage(it.message ?: "Gagal menghapus kelas.") }
        }
    }

    // --- Student Actions ---
    fun addStudent(nisn: String, fullName: String, gender: String, classId: Long) {
        viewModelScope.launch {
            repository.addStudent(nisn, fullName, gender, classId)
                .onSuccess { emitMessage("Siswa \"$fullName\" berhasil ditambahkan.") }
                .onFailure { emitMessage(it.message ?: "Gagal menambahkan siswa.") }
        }
    }

    fun updateStudent(entity: StudentEntity) {
        viewModelScope.launch {
            repository.updateStudent(entity)
                .onSuccess { emitMessage("Data siswa berhasil diperbarui.") }
                .onFailure { emitMessage(it.message ?: "Gagal memperbarui data siswa.") }
        }
    }

    fun deleteStudent(entity: StudentEntity) {
        viewModelScope.launch {
            repository.deleteStudent(entity)
                .onSuccess { emitMessage("Siswa \"${entity.fullName}\" dihapus.") }
                .onFailure { emitMessage(it.message ?: "Gagal menghapus siswa.") }
        }
    }

    fun deleteAllStudents() {
        viewModelScope.launch {
            repository.deleteAllStudents()
                .onSuccess { count ->
                    loadAttendanceSession()
                    loadGradeSession()
                    emitMessage("Semua data siswa ($count siswa) berhasil dihapus.")
                }
                .onFailure { emitMessage(it.message ?: "Gagal menghapus semua siswa.") }
        }
    }

    fun deleteStudentsByClass(classId: Long, className: String) {
        viewModelScope.launch {
            repository.deleteStudentsByClass(classId)
                .onSuccess { count ->
                    loadAttendanceSession()
                    loadGradeSession()
                    emitMessage("$count siswa di kelas $className berhasil dihapus.")
                }
                .onFailure { emitMessage(it.message ?: "Gagal menghapus siswa kelas $className.") }
        }
    }

    // --- Teacher / Subject Actions ---
    fun addTeacherSubject(teacherName: String, subjectName: String, nip: String) {
        viewModelScope.launch {
            repository.addTeacherSubject(teacherName, subjectName, nip)
                .onSuccess { emitMessage("Guru & mata pelajaran berhasil ditambahkan.") }
                .onFailure { emitMessage(it.message ?: "Gagal menambahkan data guru/mapel.") }
        }
    }

    fun updateTeacherSubject(entity: TeacherSubjectEntity) {
        viewModelScope.launch {
            repository.updateTeacherSubject(entity)
                .onSuccess { emitMessage("Data guru & mata pelajaran diperbarui.") }
                .onFailure { emitMessage(it.message ?: "Gagal memperbarui data guru/mapel.") }
        }
    }

    fun deleteTeacherSubject(entity: TeacherSubjectEntity) {
        viewModelScope.launch {
            repository.deleteTeacherSubject(entity)
                .onSuccess { emitMessage("Data \"${entity.subjectName}\" dihapus.") }
                .onFailure { emitMessage(it.message ?: "Gagal menghapus data guru/mapel.") }
        }
    }

    // --- Attendance Session Actions ---
    fun selectAttendanceClass(classId: Long) {
        _attendanceState.value = _attendanceState.value.copy(selectedClassId = classId)
        loadAttendanceSession()
    }

    fun selectAttendanceTeacherSubject(tsId: Long) {
        _attendanceState.value = _attendanceState.value.copy(selectedTeacherSubjectId = tsId)
        loadAttendanceSession()
    }

    fun selectAttendanceDate(isoDate: String) {
        _attendanceState.value = _attendanceState.value.copy(date = isoDate)
        loadAttendanceSession()
    }

    fun selectAttendanceSession(session: String) {
        _attendanceState.value = _attendanceState.value.copy(session = session)
        loadAttendanceSession()
    }

    fun openExistingSession(
        classId: Long,
        teacherSubjectId: Long,
        date: String,
        session: String
    ) {
        _attendanceState.value = _attendanceState.value.copy(
            selectedClassId = classId,
            selectedTeacherSubjectId = teacherSubjectId,
            date = date,
            session = session
        )
        loadAttendanceSession()
    }

    fun ensureAttendanceDefaults() {
        val current = _attendanceState.value
        var changed = false
        var cid = current.selectedClassId
        var tid = current.selectedTeacherSubjectId
        if (cid == 0L && classes.value.isNotEmpty()) {
            cid = classes.value.first().id
            changed = true
        } else if (cid != 0L && classes.value.none { it.id == cid }) {
            cid = classes.value.firstOrNull()?.id ?: 0L
            changed = true
        }
        if (tid == 0L && teacherSubjects.value.isNotEmpty()) {
            tid = teacherSubjects.value.first().id
            changed = true
        } else if (tid != 0L && teacherSubjects.value.none { it.id == tid }) {
            tid = teacherSubjects.value.firstOrNull()?.id ?: 0L
            changed = true
        }
        if (changed) {
            _attendanceState.value = current.copy(selectedClassId = cid, selectedTeacherSubjectId = tid)
        }
        loadAttendanceSession()
    }

    fun loadAttendanceSession() {
        val state = _attendanceState.value
        if (state.selectedClassId == 0L) {
            _attendanceState.value = state.copy(drafts = emptyMap(), isExistingSession = false)
            return
        }
        val classStudents = students.value.filter { it.classId == state.selectedClassId }
        if (state.selectedTeacherSubjectId == 0L || state.date.isBlank() || state.session.isBlank()) {
            val defaults = classStudents.associate { it.id to AttendanceDraftEntry(null) }
            _attendanceState.value = state.copy(drafts = defaults, isExistingSession = false)
            return
        }
        viewModelScope.launch {
            _attendanceState.value = _attendanceState.value.copy(isLoading = true)
            val existing = repository.getSessionRecords(
                classId = state.selectedClassId,
                teacherSubjectId = state.selectedTeacherSubjectId,
                date = state.date,
                session = state.session
            )
            val existingMap = existing.associateBy { it.studentId }
            val drafts = classStudents.associate { student ->
                val saved = existingMap[student.id]
                if (saved != null) {
                    student.id to AttendanceDraftEntry(
                        status = AttendanceStatus.fromNameOrCode(saved.status),
                        note = saved.note
                    )
                } else {
                    student.id to AttendanceDraftEntry(null)
                }
            }
            _attendanceState.value = _attendanceState.value.copy(
                drafts = drafts,
                isExistingSession = existing.isNotEmpty(),
                isLoading = false
            )
        }
    }

    fun setStudentStatus(studentId: Long, status: AttendanceStatus?) {
        val current = _attendanceState.value
        val existing = current.drafts[studentId] ?: AttendanceDraftEntry()
        _attendanceState.value = current.copy(
            drafts = current.drafts + (studentId to existing.copy(status = status))
        )
    }

    fun setStudentNote(studentId: Long, note: String) {
        val current = _attendanceState.value
        val existing = current.drafts[studentId] ?: AttendanceDraftEntry()
        _attendanceState.value = current.copy(
            drafts = current.drafts + (studentId to existing.copy(note = note))
        )
    }

    fun markAllPresent() {
        val current = _attendanceState.value
        val classStudents = students.value.filter { it.classId == current.selectedClassId }
        val updated = classStudents.associate { s ->
            val oldNote = current.drafts[s.id]?.note.orEmpty()
            s.id to AttendanceDraftEntry(AttendanceStatus.HADIR, if (oldNote.isBlank()) "" else oldNote)
        }
        _attendanceState.value = current.copy(drafts = updated)
        emitMessage("Semua siswa ditandai Hadir.")
    }

    fun saveCurrentAttendance() {
        val state = _attendanceState.value
        val classStudents = students.value.filter { it.classId == state.selectedClassId }
        val records = classStudents.mapNotNull { student ->
            val draft = state.drafts[student.id] ?: AttendanceDraftEntry()
            val status = draft.status ?: return@mapNotNull null
            AttendanceEntity(
                studentId = student.id,
                classId = state.selectedClassId,
                teacherSubjectId = state.selectedTeacherSubjectId,
                date = state.date,
                session = state.session,
                status = status.name,
                note = draft.note
            )
        }
        val pendingCount = (classStudents.size - records.size).coerceAtLeast(0)
        if (records.isEmpty()) {
            if (state.isExistingSession) {
                viewModelScope.launch {
                    _attendanceState.value = _attendanceState.value.copy(isSaving = true)
                    repository.deleteSession(
                        classId = state.selectedClassId,
                        teacherSubjectId = state.selectedTeacherSubjectId,
                        date = state.date,
                        session = state.session
                    ).onSuccess {
                        _attendanceState.value = _attendanceState.value.copy(
                            isSaving = false,
                            isExistingSession = false
                        )
                        emitMessage("Semua siswa diset Belum Hadir dan sesi dihapus.")
                    }.onFailure { err ->
                        _attendanceState.value = _attendanceState.value.copy(isSaving = false)
                        emitMessage(err.message ?: "Gagal memperbarui sesi absensi.")
                    }
                }
            } else {
                emitMessage("Belum ada siswa yang dipresensi. Pilih status Hadir/Izin/Sakit/Alpa minimal satu siswa.")
            }
            return
        }
        viewModelScope.launch {
            _attendanceState.value = _attendanceState.value.copy(isSaving = true)
            repository.saveSessionAttendance(
                classId = state.selectedClassId,
                teacherSubjectId = state.selectedTeacherSubjectId,
                date = state.date,
                session = state.session,
                records = records
            ).onSuccess { count ->
                val verb = if (state.isExistingSession) "diperbarui" else "disimpan"
                _attendanceState.value = _attendanceState.value.copy(
                    isSaving = false,
                    isExistingSession = true
                )
                val suffix = if (pendingCount > 0) " ($pendingCount masih Belum Hadir)." else " (tanpa duplikat)."
                emitMessage("Absensi $count siswa berhasil $verb$suffix")
            }.onFailure { err ->
                _attendanceState.value = _attendanceState.value.copy(isSaving = false)
                emitMessage(err.message ?: "Gagal menyimpan absensi.")
            }
        }
    }

    fun deleteSession(session: SessionSummary) {
        viewModelScope.launch {
            repository.deleteSession(
                classId = session.classId,
                teacherSubjectId = session.teacherSubjectId,
                date = session.date,
                session = session.session
            ).onSuccess {
                emitMessage("Riwayat sesi absensi berhasil dihapus.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal menghapus sesi absensi.")
            }
        }
    }

    // --- PDF & Excel Report Export ---
    fun exportReportPdf(context: Context, uri: Uri, payload: PdfReportPayload) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                PdfReportGenerator.exportToUri(context, uri, payload)
            }
            _isBusy.value = false
            result.onSuccess {
                emitMessage("Laporan PDF berhasil diekspor dan disimpan.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengekspor laporan PDF.")
            }
        }
    }

    fun exportReportExcel(context: Context, uri: Uri, payload: PdfReportPayload) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                ExcelReportGenerator.exportAttendanceReport(context, uri, payload)
            }
            _isBusy.value = false
            result.onSuccess {
                emitMessage("Laporan Excel (.xlsx) berhasil diekspor dan disimpan.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengekspor laporan Excel.")
            }
        }
    }

    // --- Backup & Restore ---
    fun exportBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val snapshot = repository.getSnapshot()
            val schoolName = settings.value.schoolName
            val result = withContext(Dispatchers.IO) {
                DatabaseBackupManager.exportToUri(context, uri, snapshot, schoolName)
            }
            _isBusy.value = false
            result.onSuccess { timestamp ->
                settingsStore.updateLastBackupInfo(timestamp)
                emitMessage("Backup berhasil disimpan (${snapshot.students.size} siswa, ${snapshot.attendance.size} absensi).")
            }.onFailure {
                emitMessage(it.message ?: "Gagal membuat backup database.")
            }
        }
    }

    fun inspectBackupFile(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                DatabaseBackupManager.readAndValidate(context, uri)
            }
            _isBusy.value = false
            result.onSuccess { preview ->
                _pendingRestorePreview.value = preview
            }.onFailure {
                emitMessage(it.message ?: "File backup tidak valid atau rusak.")
            }
        }
    }

    fun dismissRestorePreview() {
        _pendingRestorePreview.value = null
    }

    fun confirmRestoreBackup() {
        val preview = _pendingRestorePreview.value ?: return
        _pendingRestorePreview.value = null
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.replaceAllData(preview.snapshot)
            _isBusy.value = false
            result.onSuccess {
                emitMessage("Restore berhasil! ${preview.studentCount} siswa & ${preview.attendanceCount} data absensi dipulihkan.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal memulihkan database.")
            }
        }
    }

    // --- CSV Templates (Attendance & Student Bulk Import/Export) ---
    fun exportAttendanceTemplate(context: Context, uri: Uri) {
        val state = _attendanceState.value
        val activeClass = classes.value.firstOrNull { it.id == state.selectedClassId }
        val activeTs = teacherSubjects.value.firstOrNull { it.id == state.selectedTeacherSubjectId }
        if (activeClass == null || activeTs == null) {
            emitMessage("Pilih kelas dan guru/mata pelajaran terlebih dahulu.")
            return
        }
        val classStudents = students.value.filter { it.classId == activeClass.id }
        if (classStudents.isEmpty()) {
            emitMessage("Kelas ${activeClass.name} belum memiliki siswa untuk dibuat template.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                CsvTemplateManager.exportAttendanceTemplate(
                    context = context,
                    uri = uri,
                    schoolName = settings.value.schoolName,
                    schoolClass = activeClass,
                    teacherSubject = activeTs,
                    date = state.date,
                    session = state.session,
                    students = classStudents,
                    currentDrafts = state.drafts
                )
            }
            _isBusy.value = false
            result.onSuccess { count ->
                emitMessage("Template daftar hadir ${activeClass.name} ($count siswa) berhasil diunduh.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengunduh template daftar hadir.")
            }
        }
    }

    fun inspectAttendanceTemplate(context: Context, uri: Uri) {
        val state = _attendanceState.value
        val activeClass = classes.value.firstOrNull { it.id == state.selectedClassId }
        val activeTs = teacherSubjects.value.firstOrNull { it.id == state.selectedTeacherSubjectId }
        if (activeClass == null || activeTs == null) {
            emitMessage("Pilih kelas dan guru/mata pelajaran tujuan terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                CsvTemplateManager.parseAttendanceTemplate(
                    context = context,
                    uri = uri,
                    activeClass = activeClass,
                    activeTs = activeTs,
                    activeDate = state.date,
                    activeSession = state.session,
                    allStudents = students.value
                )
            }
            _isBusy.value = false
            result.onSuccess { preview ->
                _pendingAttendanceImport.value = preview
            }.onFailure {
                emitMessage(it.message ?: "Gagal membaca file daftar hadir.")
            }
        }
    }

    fun dismissAttendanceImport() {
        _pendingAttendanceImport.value = null
    }

    fun confirmAttendanceImport() {
        val preview = _pendingAttendanceImport.value ?: return
        _pendingAttendanceImport.value = null
        viewModelScope.launch {
            _isBusy.value = true
            val entities = CsvTemplateManager.previewRowsToEntities(preview)
            val result = repository.saveSessionAttendance(
                classId = preview.classId,
                teacherSubjectId = preview.teacherSubjectId,
                date = preview.date,
                session = preview.session,
                records = entities
            )
            _isBusy.value = false
            result.onSuccess { count ->
                loadAttendanceSession()
                emitMessage("Daftar hadir berhasil diimpor ($count siswa tersimpan tanpa duplikat).")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengimpor daftar hadir.")
            }
        }
    }

    fun exportStudentTemplate(
        context: Context,
        uri: Uri,
        includeExisting: Boolean,
        asExcel: Boolean = false
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                if (asExcel) {
                    CsvTemplateManager.exportStudentTemplateXlsx(
                        context = context,
                        uri = uri,
                        classes = classes.value,
                        existingStudents = students.value,
                        includeExisting = includeExisting
                    )
                } else {
                    CsvTemplateManager.exportStudentTemplate(
                        context = context,
                        uri = uri,
                        classes = classes.value,
                        existingStudents = students.value,
                        includeExisting = includeExisting
                    )
                }
            }
            _isBusy.value = false
            result.onSuccess { count ->
                val formatLabel = if (asExcel) "Excel (.xlsx)" else "CSV (.csv)"
                val label = if (includeExisting) "data $count siswa saat ini" else "format tabel contoh"
                emitMessage("Template siswa $formatLabel ($label) berhasil diunduh.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengunduh template daftar siswa.")
            }
        }
    }

    fun inspectStudentTemplate(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                CsvTemplateManager.parseStudentTemplate(
                    context = context,
                    uri = uri,
                    existingClasses = classes.value,
                    existingStudents = students.value
                )
            }
            _isBusy.value = false
            result.onSuccess { preview ->
                _pendingStudentImport.value = preview
            }.onFailure {
                emitMessage(it.message ?: "Gagal membaca file template siswa.")
            }
        }
    }

    fun dismissStudentImport() {
        _pendingStudentImport.value = null
    }

    fun confirmStudentImport() {
        val preview = _pendingStudentImport.value ?: return
        _pendingStudentImport.value = null
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.importStudentsBulk(preview.validRows)
            _isBusy.value = false
            result.onSuccess { (inserted, updated, newClasses) ->
                val extra = if (newClasses > 0) ", $newClasses kelas baru dibuat" else ""
                emitMessage("Impor selesai: $inserted siswa baru, $updated diperbarui$extra.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengimpor data siswa.")
            }
        }
    }

    // --- Grade Session Actions (Penilaian: T / UH / Ujian) ---
    fun ensureGradeDefaults() {
        val current = _gradeState.value
        var changed = false
        var cid = current.selectedClassId
        var tid = current.selectedTeacherSubjectId
        if (cid == 0L && classes.value.isNotEmpty()) {
            cid = classes.value.first().id
            changed = true
        } else if (cid != 0L && classes.value.none { it.id == cid }) {
            cid = classes.value.firstOrNull()?.id ?: 0L
            changed = true
        }
        if (tid == 0L && teacherSubjects.value.isNotEmpty()) {
            tid = teacherSubjects.value.first().id
            changed = true
        } else if (tid != 0L && teacherSubjects.value.none { it.id == tid }) {
            tid = teacherSubjects.value.firstOrNull()?.id ?: 0L
            changed = true
        }
        if (changed) {
            _gradeState.value = current.copy(selectedClassId = cid, selectedTeacherSubjectId = tid)
        }
        loadGradeSession()
    }

    fun selectGradeClass(classId: Long) {
        _gradeState.value = _gradeState.value.copy(
            selectedClassId = classId,
            editingOriginalSession = null
        )
        loadGradeSession()
    }

    fun selectGradeTeacherSubject(tsId: Long) {
        val current = _gradeState.value
        _gradeState.value = current.copy(selectedTeacherSubjectId = tsId)
        if (current.editingOriginalSession == null) {
            loadGradeSession()
        }
    }

    fun selectGradeType(type: GradeType) {
        val current = _gradeState.value
        val presets = settings.value.presetsFor(type)
        val nextTitle = if (current.editingOriginalSession != null) {
            current.title
        } else {
            presets.firstOrNull() ?: type.code
        }
        _gradeState.value = current.copy(
            type = type,
            title = nextTitle
        )
        if (current.editingOriginalSession == null) {
            loadGradeSession()
        }
    }

    fun addGradePreset(type: GradeType, rawName: String) {
        val clean = rawName.trim()
        if (clean.isEmpty()) {
            emitMessage("Nama ${type.label} tidak boleh kosong.")
            return
        }
        if (clean.length > 60) {
            emitMessage("Nama ${type.label} maksimal 60 karakter.")
            return
        }
        val currentList = settings.value.presetsFor(type)
        if (currentList.any { it.equals(clean, ignoreCase = true) }) {
            emitMessage("Nama \"$clean\" sudah ada di daftar ${type.code}.")
            return
        }
        viewModelScope.launch {
            settingsStore.updateGradePresets(type, currentList + clean)
            scheduleAutoBackup(includeProfilePhoto = false)
            if (_gradeState.value.type == type && _gradeState.value.editingOriginalSession == null) {
                _gradeState.value = _gradeState.value.copy(title = clean)
                loadGradeSession()
            }
            emitMessage("Nama \"$clean\" ditambahkan ke daftar ${type.code}.")
        }
    }

    fun renameGradePreset(type: GradeType, oldName: String, rawNewName: String) {
        val clean = rawNewName.trim()
        if (clean.isEmpty()) {
            emitMessage("Nama baru tidak boleh kosong.")
            return
        }
        if (clean.length > 60) {
            emitMessage("Nama ${type.label} maksimal 60 karakter.")
            return
        }
        val currentList = settings.value.presetsFor(type)
        if (!oldName.equals(clean, ignoreCase = true) &&
            currentList.any { it.equals(clean, ignoreCase = true) }
        ) {
            emitMessage("Nama \"$clean\" sudah digunakan di daftar ${type.code}.")
            return
        }
        val updatedList = currentList.map { if (it.equals(oldName, ignoreCase = true)) clean else it }
        viewModelScope.launch {
            settingsStore.updateGradePresets(type, updatedList)
            scheduleAutoBackup(includeProfilePhoto = false)
            if (_gradeState.value.type == type &&
                _gradeState.value.title.equals(oldName, ignoreCase = true)
            ) {
                _gradeState.value = _gradeState.value.copy(title = clean)
                if (_gradeState.value.editingOriginalSession == null) {
                    loadGradeSession()
                }
            }
            emitMessage("Nama \"$oldName\" diubah menjadi \"$clean\".")
        }
    }

    fun deleteGradePreset(type: GradeType, name: String) {
        val currentList = settings.value.presetsFor(type)
        val updatedList = currentList.filterNot { it.equals(name, ignoreCase = true) }
        viewModelScope.launch {
            settingsStore.updateGradePresets(type, updatedList)
            scheduleAutoBackup(includeProfilePhoto = false)
            if (_gradeState.value.type == type &&
                _gradeState.value.title.equals(name, ignoreCase = true) &&
                _gradeState.value.editingOriginalSession == null
            ) {
                val fallback = updatedList.firstOrNull().orEmpty()
                _gradeState.value = _gradeState.value.copy(title = fallback)
                loadGradeSession()
            }
            emitMessage("Nama \"$name\" dihapus dari daftar ${type.code}.")
        }
    }

    fun resetGradePresets(type: GradeType) {
        viewModelScope.launch {
            settingsStore.updateGradePresets(type, type.presets)
            scheduleAutoBackup(includeProfilePhoto = false)
            if (_gradeState.value.type == type &&
                _gradeState.value.title.isBlank() &&
                _gradeState.value.editingOriginalSession == null
            ) {
                _gradeState.value = _gradeState.value.copy(title = type.presets.firstOrNull() ?: type.code)
                loadGradeSession()
            }
            emitMessage("Daftar nama ${type.label} dikembalikan ke default.")
        }
    }

    fun selectGradeTitle(title: String) {
        val current = _gradeState.value
        _gradeState.value = current.copy(title = title)
        if (current.editingOriginalSession == null) {
            loadGradeSession()
        }
    }

    fun selectGradeDate(isoDate: String) {
        val current = _gradeState.value
        _gradeState.value = current.copy(date = isoDate)
        if (current.editingOriginalSession == null) {
            loadGradeSession()
        }
    }

    fun openExistingGradeSession(session: GradeSessionSummary) {
        _gradeState.value = _gradeState.value.copy(
            selectedClassId = session.classId,
            selectedTeacherSubjectId = session.teacherSubjectId,
            type = GradeType.fromNameOrCode(session.type),
            title = session.title,
            date = session.date,
            editingOriginalSession = session
        )
        loadGradeSession()
    }

    fun cancelEditingGradeSession() {
        _gradeState.value = _gradeState.value.copy(editingOriginalSession = null)
        loadGradeSession()
    }

    fun loadGradeSession() {
        val state = _gradeState.value
        val classStudents = students.value.filter { it.classId == state.selectedClassId }
        if (state.selectedClassId == 0L || state.selectedTeacherSubjectId == 0L || state.title.isBlank()) {
            _gradeState.value = state.copy(
                drafts = classStudents.associate { it.id to GradeDraftEntry() },
                isExistingSession = false
            )
            return
        }
        viewModelScope.launch {
            _gradeState.value = _gradeState.value.copy(isLoading = true)
            val existing = repository.getGradeSessionRecords(
                classId = state.selectedClassId,
                teacherSubjectId = state.selectedTeacherSubjectId,
                type = state.type.name,
                title = state.title,
                date = state.date
            )
            val map = existing.associateBy { it.studentId }
            val drafts = classStudents.associate { student ->
                val saved = map[student.id]
                if (saved != null) {
                    student.id to GradeDraftEntry(
                        scoreText = GradeCsvTemplateManager.formatScore(saved.score).replace(',', '.'),
                        note = saved.note
                    )
                } else {
                    student.id to GradeDraftEntry()
                }
            }
            _gradeState.value = _gradeState.value.copy(
                drafts = drafts,
                isExistingSession = existing.isNotEmpty(),
                isLoading = false,
                autoSaveStatus = ""
            )
        }
    }

    private fun canAutoSaveInCurrentState(state: GradeSessionUiState): Boolean {
        if (state.selectedClassId <= 0L || state.selectedTeacherSubjectId <= 0L) return false
        if (state.title.isBlank() || state.date.isBlank()) return false
        val orig = state.editingOriginalSession
        if (orig != null) {
            val sameSession = orig.classId == state.selectedClassId &&
                orig.teacherSubjectId == state.selectedTeacherSubjectId &&
                orig.type.equals(state.type.name, ignoreCase = true) &&
                orig.title.trim().equals(state.title.trim(), ignoreCase = true) &&
                orig.date.trim() == state.date.trim()
            if (!sameSession) return false
        }
        return true
    }

    private fun scheduleSingleGradeAutoSave(studentId: Long, requireNonEmptyScore: Boolean = false) {
        val snapshot = _gradeState.value
        if (!canAutoSaveInCurrentState(snapshot)) return
        val draft = snapshot.drafts[studentId] ?: GradeDraftEntry()
        val parsedScore: Double? = if (draft.scoreText.isBlank()) {
            if (requireNonEmptyScore) return
            null
        } else {
            val value = draft.scoreText.replace(',', '.').toDoubleOrNull()
            if (value == null || value !in 0.0..100.0) return
            value
        }

        val snapClassId = snapshot.selectedClassId
        val snapTeacherSubjectId = snapshot.selectedTeacherSubjectId
        val snapType = snapshot.type.name
        val snapTitle = snapshot.title.trim()
        val snapDate = snapshot.date.trim()
        val snapNote = draft.note.trim()

        studentAutoSaveJobs[studentId]?.cancel()
        _gradeState.value = snapshot.copy(autoSaveStatus = "Menyimpan otomatis...")

        studentAutoSaveJobs[studentId] = viewModelScope.launch {
            delay(550L)
            val result = repository.saveSingleGrade(
                studentId = studentId,
                classId = snapClassId,
                teacherSubjectId = snapTeacherSubjectId,
                type = snapType,
                title = snapTitle,
                date = snapDate,
                score = parsedScore,
                note = snapNote
            )
            result.onSuccess {
                val nowState = _gradeState.value
                val stillSameSession = nowState.selectedClassId == snapClassId &&
                    nowState.selectedTeacherSubjectId == snapTeacherSubjectId &&
                    nowState.type.name == snapType &&
                    nowState.title.trim().equals(snapTitle, ignoreCase = true) &&
                    nowState.date.trim() == snapDate
                if (stillSameSession) {
                    _gradeState.value = nowState.copy(
                        isExistingSession = if (parsedScore != null) true else nowState.isExistingSession,
                        autoSaveStatus = "Tersimpan otomatis"
                    )
                }
            }.onFailure {
                val nowState = _gradeState.value
                if (nowState.selectedClassId == snapClassId &&
                    nowState.selectedTeacherSubjectId == snapTeacherSubjectId &&
                    nowState.title.trim().equals(snapTitle, ignoreCase = true)
                ) {
                    _gradeState.value = nowState.copy(autoSaveStatus = "")
                }
            }
        }
    }

    fun setStudentScore(studentId: Long, scoreText: String) {
        val cleaned = scoreText.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
        val current = _gradeState.value
        val prev = current.drafts[studentId] ?: GradeDraftEntry()
        _gradeState.value = current.copy(
            drafts = current.drafts + (studentId to prev.copy(scoreText = cleaned))
        )
        scheduleSingleGradeAutoSave(studentId)
    }

    fun setStudentGradeNote(studentId: Long, note: String) {
        val current = _gradeState.value
        val prev = current.drafts[studentId] ?: GradeDraftEntry()
        _gradeState.value = current.copy(
            drafts = current.drafts + (studentId to prev.copy(note = note))
        )
        scheduleSingleGradeAutoSave(studentId, requireNonEmptyScore = true)
    }

    fun fillAllEmptyGrades(scoreText: String) {
        val current = _gradeState.value
        val classStudents = students.value.filter { it.classId == current.selectedClassId }
        val newlyFilled = mutableListOf<GradeEntity>()
        val parsedFill = scoreText.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
        val updated = classStudents.associate { student ->
            val prev = current.drafts[student.id] ?: GradeDraftEntry()
            val wasEmpty = prev.scoreText.isBlank()
            val nextScore = if (wasEmpty) scoreText else prev.scoreText
            if (wasEmpty && parsedFill != null && canAutoSaveInCurrentState(current)) {
                newlyFilled.add(
                    GradeEntity(
                        studentId = student.id,
                        classId = current.selectedClassId,
                        teacherSubjectId = current.selectedTeacherSubjectId,
                        type = current.type.name,
                        title = current.title.trim(),
                        date = current.date.trim(),
                        score = parsedFill,
                        note = prev.note.trim()
                    )
                )
            }
            student.id to prev.copy(scoreText = nextScore)
        }
        _gradeState.value = current.copy(drafts = updated)
        if (newlyFilled.isNotEmpty()) {
            val snapClassId = current.selectedClassId
            val snapSubjectId = current.selectedTeacherSubjectId
            val snapType = current.type.name
            val snapTitle = current.title.trim()
            val snapDate = current.date.trim()
            viewModelScope.launch {
                repository.saveGradeRecordsBatch(newlyFilled).onSuccess {
                    val nowState = _gradeState.value
                    if (nowState.selectedClassId == snapClassId &&
                        nowState.selectedTeacherSubjectId == snapSubjectId &&
                        nowState.type.name == snapType &&
                        nowState.title.trim().equals(snapTitle, ignoreCase = true) &&
                        nowState.date.trim() == snapDate
                    ) {
                        _gradeState.value = nowState.copy(
                            isExistingSession = true,
                            autoSaveStatus = "Tersimpan otomatis"
                        )
                    }
                }
            }
        }
        emitMessage("Nilai kosong berhasil diisi $scoreText.")
    }

    fun saveCurrentGrades() {
        studentAutoSaveJobs.values.forEach { it.cancel() }
        studentAutoSaveJobs.clear()
        val state = _gradeState.value
        val classStudents = students.value.filter { it.classId == state.selectedClassId }
        val validRecords = mutableListOf<GradeEntity>()
        var invalidName: String? = null
        classStudents.forEach { student ->
            val draft = state.drafts[student.id] ?: GradeDraftEntry()
            if (draft.scoreText.isNotBlank()) {
                val parsed = draft.scoreText.replace(',', '.').toDoubleOrNull()
                if (parsed == null || parsed !in 0.0..100.0) {
                    invalidName = student.fullName
                } else {
                    validRecords.add(
                        GradeEntity(
                            studentId = student.id,
                            classId = state.selectedClassId,
                            teacherSubjectId = state.selectedTeacherSubjectId,
                            type = state.type.name,
                            title = state.title.trim(),
                            date = state.date,
                            score = parsed,
                            note = draft.note
                        )
                    )
                }
            }
        }
        if (invalidName != null) {
            emitMessage("Nilai untuk $invalidName tidak valid (harus 0 - 100).")
            return
        }
        val editingOriginal = state.editingOriginalSession
        viewModelScope.launch {
            _gradeState.value = _gradeState.value.copy(isSaving = true)
            val result = if (editingOriginal != null) {
                repository.updateGradeSessionWithMetadata(
                    original = editingOriginal,
                    newClassId = state.selectedClassId,
                    newTeacherSubjectId = state.selectedTeacherSubjectId,
                    newType = state.type.name,
                    newTitle = state.title,
                    newDate = state.date,
                    records = validRecords
                )
            } else {
                repository.saveGradeSession(
                    classId = state.selectedClassId,
                    teacherSubjectId = state.selectedTeacherSubjectId,
                    type = state.type.name,
                    title = state.title,
                    date = state.date,
                    records = validRecords
                )
            }
            result.onSuccess { count ->
                val verb = if (editingOriginal != null || state.isExistingSession) "diperbarui" else "disimpan"
                _gradeState.value = _gradeState.value.copy(
                    isSaving = false,
                    isExistingSession = count > 0,
                    editingOriginalSession = null
                )
                if (count == 0 && editingOriginal != null) {
                    emitMessage("Semua nilai pada sesi ${editingOriginal.title} dikosongkan dan sesi dihapus.")
                } else {
                    emitMessage("Nilai ${state.type.code} (${state.title}) untuk $count siswa berhasil $verb.")
                }
            }.onFailure { err ->
                _gradeState.value = _gradeState.value.copy(isSaving = false)
                emitMessage(err.message ?: "Gagal menyimpan penilaian.")
            }
        }
    }

    fun updateGradeSessionMetadata(
        original: GradeSessionSummary,
        newType: GradeType,
        newTitle: String,
        newDate: String
    ) {
        viewModelScope.launch {
            repository.renameOrUpdateGradeSessionMetadata(
                original = original,
                newType = newType.name,
                newTitle = newTitle,
                newDate = newDate
            ).onSuccess { count ->
                val currentEdit = _gradeState.value.editingOriginalSession
                if (currentEdit != null &&
                    currentEdit.classId == original.classId &&
                    currentEdit.teacherSubjectId == original.teacherSubjectId &&
                    currentEdit.type == original.type &&
                    currentEdit.title.equals(original.title, ignoreCase = true) &&
                    currentEdit.date == original.date
                ) {
                    _gradeState.value = _gradeState.value.copy(
                        type = newType,
                        title = newTitle.trim(),
                        date = newDate.trim(),
                        editingOriginalSession = currentEdit.copy(
                            type = newType.name,
                            title = newTitle.trim(),
                            date = newDate.trim()
                        )
                    )
                }
                emitMessage("Sesi diubah menjadi ${newType.code} (${newTitle.trim()}) untuk $count siswa.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal memperbarui informasi sesi penilaian.")
            }
        }
    }

    fun deleteGradeSession(session: GradeSessionSummary) {
        viewModelScope.launch {
            repository.deleteGradeSession(
                classId = session.classId,
                teacherSubjectId = session.teacherSubjectId,
                type = session.type,
                title = session.title,
                date = session.date
            ).onSuccess {
                emitMessage("Riwayat penilaian ${session.title} dihapus.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal menghapus riwayat penilaian.")
            }
        }
    }

    fun exportGradeTemplate(
        context: Context,
        uri: Uri,
        asExcel: Boolean = false,
        customCounts: ClassGradeTemplateCounts? = null
    ) {
        val state = _gradeState.value
        val cls = classes.value.firstOrNull { it.id == state.selectedClassId }
        val ts = teacherSubjects.value.firstOrNull { it.id == state.selectedTeacherSubjectId }
        if (cls == null || ts == null) {
            emitMessage("Pilih kelas dan guru/mapel terlebih dahulu.")
            return
        }
        val classStudents = students.value.filter { it.classId == cls.id }
        if (classStudents.isEmpty()) {
            emitMessage("Kelas ${cls.name} belum memiliki siswa.")
            return
        }
        val existingForClassSubject = gradeDetails.value.filter {
            it.classId == cls.id && it.teacherSubjectId == ts.id
        }
        val draftPairs = state.drafts.mapValues { (_, v) -> v.scoreText to v.note }
        val resolvedTitle = state.title.ifBlank { settings.value.presetsFor(state.type).firstOrNull() ?: state.type.code }
        viewModelScope.launch {
            _isBusy.value = true
            if (customCounts != null) {
                settingsStore.updateClassTemplateCounts(cls.id, customCounts)
            }
            val result = withContext(Dispatchers.IO) {
                if (asExcel) {
                    GradeCsvTemplateManager.exportAllGradesExcel(
                        context = context,
                        uri = uri,
                        schoolName = settings.value.schoolName,
                        schoolClass = cls,
                        teacherSubject = ts,
                        defaultDate = state.date,
                        students = classStudents,
                        gradePresets = settings.value.gradePresets,
                        existingGradesForClassSubject = existingForClassSubject,
                        customCounts = customCounts,
                        activeType = state.type,
                        activeTitle = resolvedTitle,
                        activeDrafts = draftPairs
                    )
                } else {
                    GradeCsvTemplateManager.exportAllGradesCsv(
                        context = context,
                        uri = uri,
                        students = classStudents,
                        gradePresets = settings.value.gradePresets,
                        existingGradesForClassSubject = existingForClassSubject,
                        customCounts = customCounts,
                        activeType = state.type,
                        activeTitle = resolvedTitle,
                        activeDrafts = draftPairs
                    )
                }
            }
            _isBusy.value = false
            result.onSuccess { (studentCount, colCount) ->
                val formatLabel = if (asExcel) "Excel (.xlsx)" else "CSV (.csv)"
                emitMessage(
                    "Template nilai ${cls.name} $formatLabel ($studentCount siswa, $colCount kolom) berhasil diunduh."
                )
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengunduh template nilai.")
            }
        }
    }

    fun inspectGradeTemplate(context: Context, uri: Uri) {
        val state = _gradeState.value
        val cls = classes.value.firstOrNull { it.id == state.selectedClassId }
        val ts = teacherSubjects.value.firstOrNull { it.id == state.selectedTeacherSubjectId }
        if (cls == null || ts == null) {
            emitMessage("Pilih kelas dan guru/mapel tujuan terlebih dahulu.")
            return
        }
        val existingForClassSubject = gradeDetails.value.filter {
            it.classId == cls.id && it.teacherSubjectId == ts.id
        }
        val fallbackTitle = state.title.ifBlank { settings.value.presetsFor(state.type).firstOrNull() ?: state.type.code }
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                GradeCsvTemplateManager.parseGradeTemplate(
                    context = context,
                    uri = uri,
                    activeClass = cls,
                    activeTs = ts,
                    fallbackType = state.type,
                    fallbackTitle = fallbackTitle,
                    defaultDate = state.date,
                    allStudents = students.value,
                    gradePresets = settings.value.gradePresets,
                    existingGradesForClassSubject = existingForClassSubject,
                    classTemplateConfig = settings.value.classTemplateCounts[cls.id]
                )
            }
            _isBusy.value = false
            result.onSuccess { preview ->
                _pendingGradeImport.value = preview
            }.onFailure {
                emitMessage(it.message ?: "Gagal membaca file template nilai.")
            }
        }
    }

    fun dismissGradeImport() {
        _pendingGradeImport.value = null
    }

    fun confirmGradeImport() {
        val preview = _pendingGradeImport.value ?: return
        _pendingGradeImport.value = null
        viewModelScope.launch {
            _isBusy.value = true
            val entities = GradeCsvTemplateManager.previewToEntities(preview)
            val result = repository.saveGradeRecordsBatch(entities)
            _isBusy.value = false
            result.onSuccess { count ->
                loadGradeSession()
                emitMessage(
                    "Berhasil mengimpor $count nilai pada ${preview.distinctSessionCount} kolom penilaian (${preview.distinctStudentCount} siswa)."
                )
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengimpor nilai.")
            }
        }
    }

    fun exportGradeReportPdf(context: Context, uri: Uri, payload: GradePdfReportPayload) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                GradePdfReportGenerator.exportToUri(context, uri, payload)
            }
            _isBusy.value = false
            result.onSuccess {
                emitMessage("Laporan PDF Penilaian berhasil diekspor dan disimpan.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengekspor laporan PDF Penilaian.")
            }
        }
    }

    fun exportGradeReportExcel(context: Context, uri: Uri, payload: GradePdfReportPayload) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                ExcelReportGenerator.exportGradeReport(context, uri, payload)
            }
            _isBusy.value = false
            result.onSuccess {
                emitMessage("Laporan Excel Penilaian (.xlsx) berhasil diekspor dan disimpan.")
            }.onFailure {
                emitMessage(it.message ?: "Gagal mengekspor laporan Excel Penilaian.")
            }
        }
    }

    // --- Settings ---
    fun saveProfileSettings(
        teacherName: String,
        teacherNip: String,
        schoolName: String,
        academicYear: String
    ) {
        if (schoolName.isBlank()) {
            emitMessage("Nama sekolah wajib diisi.")
            return
        }
        viewModelScope.launch {
            val resolvedYear = DateUtils.resolveAcademicYear(academicYear)
            val updatedSettings = settings.value.copy(
                teacherName = teacherName.ifBlank { "Guru Pengampu" },
                teacherNip = teacherNip.trim(),
                schoolName = schoolName,
                academicYear = resolvedYear
            )
            settingsStore.updateProfile(
                teacherName = updatedSettings.teacherName,
                teacherNip = updatedSettings.teacherNip,
                schoolName = updatedSettings.schoolName,
                schoolAddress = updatedSettings.schoolAddress,
                academicYear = updatedSettings.academicYear
            )
            if (cloudSyncRepository != null && currentUserId.isNotBlank() && isConnected.value) {
                val photoB64 = encodeCurrentProfilePhoto(updatedSettings)
                val synced = cloudSyncRepository.syncProfileSettings(
                    email = userEmail,
                    displayName = userDisplayName,
                    settings = updatedSettings,
                    profilePhotoBase64 = photoB64
                ).isSuccess
                if (synced) {
                    settingsStore.updateCloudSyncMeta(uid = currentUserId, unsynced = false)
                } else {
                    settingsStore.setHasUnsyncedChanges(true)
                }
            } else {
                settingsStore.setHasUnsyncedChanges(true)
            }
            emitMessage("Pengaturan profil berhasil disimpan.")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsStore.updateThemeMode(mode)
            scheduleAutoBackup(includeProfilePhoto = false)
        }
    }

    fun updateProfilePhoto(context: Context, uri: Uri) {
        val localAppContext = context.applicationContext
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val filesDir = localAppContext.filesDir
                    val destFile = java.io.File(filesDir, "user_profile_photo_${System.currentTimeMillis()}.jpg")
                    localAppContext.contentResolver.openInputStream(uri)?.use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Tidak dapat membaca file foto yang dipilih.")

                    if (!destFile.exists() || destFile.length() == 0L) {
                        destFile.delete()
                        error("File foto kosong atau tidak valid.")
                    }

                    // Clean up previous saved profile photos to avoid leftover files
                    filesDir.listFiles()?.forEach { file ->
                        if (file.name.startsWith("user_profile_photo_") && file.absolutePath != destFile.absolutePath) {
                            file.delete()
                        }
                    }
                    destFile.absolutePath
                }
            }
            savedPath.onSuccess { path ->
                settingsStore.updateProfilePhotoPath(path)
                scheduleAutoBackup(includeProfilePhoto = true)
                emitMessage("Foto profil berhasil diperbarui.")
            }.onFailure { err ->
                emitMessage(err.message ?: "Gagal menyimpan foto profil.")
            }
        }
    }

    fun removeProfilePhoto(context: Context) {
        val localAppContext = context.applicationContext
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                ProfilePhotoSyncUtils.clearAllLocalPhotos(localAppContext)
            }
            settingsStore.updateProfilePhotoPath("")
            scheduleAutoBackup(includeProfilePhoto = true)
            emitMessage("Foto profil dihapus.")
        }
    }

    fun clearAllDatabaseData() {
        viewModelScope.launch {
            repository.clearAllData()
                .onSuccess { emitMessage("Seluruh data database lokal berhasil dikosongkan.") }
                .onFailure { emitMessage(it.message ?: "Gagal mengosongkan database.") }
        }
    }

    fun seedSampleData() {
        viewModelScope.launch {
            repository.seedSampleDataIfEmpty()
                .onSuccess { seeded ->
                    if (seeded) {
                        emitMessage("Data contoh SMA Negeri 4 Semarang berhasil dimuat.")
                    } else {
                        emitMessage("Database sudah berisi data. Kosongkan terlebih dahulu jika ingin memuat ulang data contoh.")
                    }
                }
                .onFailure { emitMessage(it.message ?: "Gagal memuat data contoh.") }
        }
    }

    companion object {
        fun summarizeDetails(records: List<AttendanceDetailRecord>): AttendanceSummary {
            var h = 0
            var i = 0
            var s = 0
            var a = 0
            records.forEach {
                when (AttendanceStatus.fromNameOrCode(it.status)) {
                    AttendanceStatus.HADIR -> h++
                    AttendanceStatus.IZIN -> i++
                    AttendanceStatus.SAKIT -> s++
                    AttendanceStatus.ALPA -> a++
                }
            }
            return AttendanceSummary(h, i, s, a)
        }

        fun buildStudentRecapRows(records: List<AttendanceDetailRecord>): List<StudentRecapRow> {
            return records.groupBy { it.studentId }
                .values
                .map { studentRecords ->
                    val first = studentRecords.first()
                    val sum = summarizeDetails(studentRecords)
                    StudentRecapRow(
                        studentId = first.studentId,
                        nisn = first.studentNisn,
                        fullName = first.studentName,
                        className = first.className,
                        gender = first.studentGender,
                        hadir = sum.hadir,
                        izin = sum.izin,
                        sakit = sum.sakit,
                        alpa = sum.alpa
                    )
                }
                .sortedWith(compareBy({ it.className }, { it.fullName }))
        }

        fun buildSessionSummaries(records: List<AttendanceDetailRecord>): List<SessionSummary> {
            return records.groupBy {
                "${it.classId}_${it.teacherSubjectId}_${it.date}_${it.session}"
            }.values.map { group ->
                val first = group.first()
                val sum = summarizeDetails(group)
                SessionSummary(
                    classId = first.classId,
                    className = first.className,
                    teacherSubjectId = first.teacherSubjectId,
                    teacherName = first.teacherName,
                    subjectName = first.subjectName,
                    date = first.date,
                    session = first.session,
                    hadir = sum.hadir,
                    izin = sum.izin,
                    sakit = sum.sakit,
                    alpa = sum.alpa,
                    updatedAt = group.maxOfOrNull { it.updatedAt } ?: first.updatedAt
                )
            }.sortedWith(compareByDescending<SessionSummary> { it.date }.thenByDescending { it.updatedAt })
        }

        fun summarizeGrades(records: List<GradeDetailRecord>): GradeSummary {
            val tugas = records.filter { GradeType.fromNameOrCode(it.type) == GradeType.TUGAS }
            val uh = records.filter { GradeType.fromNameOrCode(it.type) == GradeType.ULANGAN_HARIAN }
            val ujian = records.filter { GradeType.fromNameOrCode(it.type) == GradeType.UJIAN }
            return GradeSummary(
                avgTugas = if (tugas.isEmpty()) null else tugas.map { it.score }.average(),
                avgUH = if (uh.isEmpty()) null else uh.map { it.score }.average(),
                avgUjian = if (ujian.isEmpty()) null else ujian.map { it.score }.average(),
                countTugas = tugas.size,
                countUH = uh.size,
                countUjian = ujian.size
            )
        }

        fun buildStudentGradeRecapRows(records: List<GradeDetailRecord>): List<StudentGradeRecapRow> {
            return records.groupBy { it.studentId }
                .values
                .map { group ->
                    val first = group.first()
                    val sum = summarizeGrades(group)
                    StudentGradeRecapRow(
                        studentId = first.studentId,
                        nisn = first.studentNisn,
                        fullName = first.studentName,
                        className = first.className,
                        gender = first.studentGender,
                        avgTugas = sum.avgTugas,
                        avgUH = sum.avgUH,
                        avgUjian = sum.avgUjian,
                        countTotal = sum.totalCount
                    )
                }
                .sortedWith(compareBy({ it.className }, { it.fullName }))
        }

        fun buildGradeSessionSummaries(records: List<GradeDetailRecord>): List<GradeSessionSummary> {
            return records.groupBy {
                "${it.classId}_${it.teacherSubjectId}_${it.type}_${it.title.lowercase()}_${it.date}"
            }.values.map { group ->
                val first = group.first()
                val scores = group.map { it.score }
                GradeSessionSummary(
                    classId = first.classId,
                    className = first.className,
                    teacherSubjectId = first.teacherSubjectId,
                    teacherName = first.teacherName,
                    subjectName = first.subjectName,
                    type = first.type,
                    title = first.title,
                    date = first.date,
                    studentCount = group.size,
                    avgScore = scores.average(),
                    maxScore = scores.maxOrNull() ?: 0.0,
                    minScore = scores.minOrNull() ?: 0.0,
                    updatedAt = group.maxOfOrNull { it.updatedAt } ?: first.updatedAt
                )
            }.sortedWith(compareByDescending<GradeSessionSummary> { it.date }.thenByDescending { it.updatedAt })
        }

        fun provideFactory(
            repository: AttendanceRepository,
            settingsStore: SettingsDataStore,
            isConnected: StateFlow<Boolean>,
            cloudSyncRepository: CloudSyncRepository? = null,
            currentUserId: String = "",
            userEmail: String = "",
            userDisplayName: String = "",
            appContext: Context? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(
                    repository = repository,
                    settingsStore = settingsStore,
                    isConnected = isConnected,
                    cloudSyncRepository = cloudSyncRepository,
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                    appContext = appContext?.applicationContext
                ) as T
            }
        }
    }
}
