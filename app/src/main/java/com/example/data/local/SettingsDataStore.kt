package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.entity.GradeType
import com.example.ui.theme.ThemeMode
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "esmapa_settings")

data class ClassGradeTemplateCounts(
    val tugas: Int,
    val uh: Int,
    val ujian: Int,
    val tugasNames: List<String> = emptyList(),
    val uhNames: List<String> = emptyList(),
    val ujianNames: List<String> = emptyList()
) {
    val total: Int get() = tugas + uh + ujian
    fun countFor(type: GradeType): Int = when (type) {
        GradeType.TUGAS -> tugas
        GradeType.ULANGAN_HARIAN -> uh
        GradeType.UJIAN -> ujian
    }

    fun namesFor(type: GradeType): List<String> = when (type) {
        GradeType.TUGAS -> tugasNames
        GradeType.ULANGAN_HARIAN -> uhNames
        GradeType.UJIAN -> ujianNames
    }

    fun withNamesFor(type: GradeType, names: List<String>): ClassGradeTemplateCounts = when (type) {
        GradeType.TUGAS -> copy(tugasNames = names)
        GradeType.ULANGAN_HARIAN -> copy(uhNames = names)
        GradeType.UJIAN -> copy(ujianNames = names)
    }

    val hasCustomNames: Boolean
        get() = tugasNames.isNotEmpty() || uhNames.isNotEmpty() || ujianNames.isNotEmpty()
}

data class AppSettings(
    val teacherName: String = "Guru Pengampu",
    val teacherNip: String = "",
    val schoolName: String = "SMA Negeri 4 Semarang",
    val schoolAddress: String = "Jl. Karangrejo Raya No. 12A, Banyumanik, Kota Semarang",
    val academicYear: String = DateUtils.availableAcademicYears().first(),
    val logoPath: String = "",
    val profilePhotoPath: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastBackupInfo: String = "Belum pernah dicadangkan",
    val gradePresets: Map<GradeType, List<String>> = GradeType.defaultPresetsMap(),
    val classTemplateCounts: Map<Long, ClassGradeTemplateCounts> = emptyMap(),
    val lastActiveUid: String = "",
    val lastCloudSyncMillis: Long = 0L,
    val hasUnsyncedChanges: Boolean = false
) {
    fun presetsFor(type: GradeType): List<String> = gradePresets[type] ?: type.presets
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val TEACHER_NAME = stringPreferencesKey("teacher_name")
        val TEACHER_NIP = stringPreferencesKey("teacher_nip")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val SCHOOL_ADDRESS = stringPreferencesKey("school_address")
        val ACADEMIC_YEAR = stringPreferencesKey("academic_year")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_BACKUP = stringPreferencesKey("last_backup")
        val PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        val GRADE_PRESETS_TUGAS = stringPreferencesKey("grade_presets_tugas")
        val GRADE_PRESETS_UH = stringPreferencesKey("grade_presets_uh")
        val GRADE_PRESETS_UJIAN = stringPreferencesKey("grade_presets_ujian")
        val CLASS_TEMPLATE_COUNTS = stringPreferencesKey("class_grade_template_counts")
        val LAST_ACTIVE_UID = stringPreferencesKey("last_active_uid")
        val LAST_CLOUD_SYNC_MILLIS = longPreferencesKey("last_cloud_sync_millis")
        val HAS_UNSYNCED_CHANGES = booleanPreferencesKey("has_unsynced_changes")
    }

    private fun keyFor(type: GradeType): Preferences.Key<String> = when (type) {
        GradeType.TUGAS -> Keys.GRADE_PRESETS_TUGAS
        GradeType.ULANGAN_HARIAN -> Keys.GRADE_PRESETS_UH
        GradeType.UJIAN -> Keys.GRADE_PRESETS_UJIAN
    }

    private fun decodePresets(raw: String?, type: GradeType): List<String> {
        if (raw == null) return type.presets
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty() && !value.equals("Tugas Proyek", ignoreCase = true)) {
                        add(value)
                    }
                }
            }
        }.getOrElse { type.presets }
    }

    private fun encodePresets(names: List<String>): String {
        val array = JSONArray()
        names.forEach { array.put(it.trim()) }
        return array.toString()
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM

        val presets = mapOf(
            GradeType.TUGAS to decodePresets(prefs[Keys.GRADE_PRESETS_TUGAS], GradeType.TUGAS),
            GradeType.ULANGAN_HARIAN to decodePresets(prefs[Keys.GRADE_PRESETS_UH], GradeType.ULANGAN_HARIAN),
            GradeType.UJIAN to decodePresets(prefs[Keys.GRADE_PRESETS_UJIAN], GradeType.UJIAN)
        )

        AppSettings(
            teacherName = prefs[Keys.TEACHER_NAME] ?: "Guru Pengampu",
            teacherNip = prefs[Keys.TEACHER_NIP] ?: "",
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "SMA Negeri 4 Semarang",
            schoolAddress = prefs[Keys.SCHOOL_ADDRESS]
                ?: "Jl. Karangrejo Raya No. 12A, Banyumanik, Kota Semarang",
            academicYear = DateUtils.resolveAcademicYear(prefs[Keys.ACADEMIC_YEAR] ?: ""),
            logoPath = "",
            profilePhotoPath = prefs[Keys.PROFILE_PHOTO_PATH] ?: "",
            themeMode = mode,
            lastBackupInfo = prefs[Keys.LAST_BACKUP] ?: "Belum pernah dicadangkan",
            gradePresets = presets,
            classTemplateCounts = decodeClassTemplateCounts(prefs[Keys.CLASS_TEMPLATE_COUNTS]),
            lastActiveUid = prefs[Keys.LAST_ACTIVE_UID] ?: "",
            lastCloudSyncMillis = prefs[Keys.LAST_CLOUD_SYNC_MILLIS] ?: 0L,
            hasUnsyncedChanges = prefs[Keys.HAS_UNSYNCED_CHANGES] ?: false
        )
    }

    suspend fun updateProfile(
        teacherName: String,
        schoolName: String,
        schoolAddress: String,
        academicYear: String,
        teacherNip: String? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.TEACHER_NAME] = teacherName.trim()
            if (teacherNip != null) {
                prefs[Keys.TEACHER_NIP] = teacherNip.trim()
            }
            prefs[Keys.SCHOOL_NAME] = schoolName.trim()
            prefs[Keys.SCHOOL_ADDRESS] = schoolAddress.trim()
            prefs[Keys.ACADEMIC_YEAR] = DateUtils.resolveAcademicYear(academicYear)
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateLastBackupInfo(info: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP] = info
        }
    }

    suspend fun updateGradePresets(type: GradeType, names: List<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyFor(type)] = encodePresets(names)
        }
    }

    suspend fun updateClassTemplateCounts(classId: Long, counts: ClassGradeTemplateCounts) {
        if (classId <= 0L) return
        context.settingsDataStore.edit { prefs ->
            val current = decodeClassTemplateCounts(prefs[Keys.CLASS_TEMPLATE_COUNTS]).toMutableMap()
            current[classId] = ClassGradeTemplateCounts(
                tugas = counts.tugas.coerceIn(0, 20),
                uh = counts.uh.coerceIn(0, 20),
                ujian = counts.ujian.coerceIn(0, 20),
                tugasNames = counts.tugasNames.map { it.trim() }.filter { it.isNotEmpty() },
                uhNames = counts.uhNames.map { it.trim() }.filter { it.isNotEmpty() },
                ujianNames = counts.ujianNames.map { it.trim() }.filter { it.isNotEmpty() }
            )
            prefs[Keys.CLASS_TEMPLATE_COUNTS] = encodeClassTemplateCounts(current)
        }
    }

    suspend fun updateProfilePhotoPath(path: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PROFILE_PHOTO_PATH] = path
        }
    }

    suspend fun setHasUnsyncedChanges(unsynced: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HAS_UNSYNCED_CHANGES] = unsynced
        }
    }

    suspend fun updateCloudSyncMeta(
        uid: String,
        syncMillis: Long? = null,
        unsynced: Boolean? = null,
        lastBackupInfo: String? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            if (uid.isNotBlank()) prefs[Keys.LAST_ACTIVE_UID] = uid
            if (syncMillis != null) prefs[Keys.LAST_CLOUD_SYNC_MILLIS] = syncMillis
            if (unsynced != null) prefs[Keys.HAS_UNSYNCED_CHANGES] = unsynced
            if (lastBackupInfo != null) prefs[Keys.LAST_BACKUP] = lastBackupInfo
        }
    }

    suspend fun applyCloudProfile(
        uid: String,
        teacherName: String,
        teacherNip: String,
        schoolName: String,
        schoolAddress: String,
        academicYear: String,
        themeModeRaw: String,
        gradePresetsJson: String,
        restoredPhotoPath: String?,
        syncMillis: Long,
        lastBackupInfo: String
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_ACTIVE_UID] = uid
            prefs[Keys.TEACHER_NAME] = teacherName.trim().ifEmpty { "Guru Pengampu" }
            prefs[Keys.TEACHER_NIP] = teacherNip.trim()
            prefs[Keys.SCHOOL_NAME] = schoolName.trim().ifEmpty { "SMA Negeri 4 Semarang" }
            prefs[Keys.SCHOOL_ADDRESS] = schoolAddress.trim()
            prefs[Keys.ACADEMIC_YEAR] = DateUtils.resolveAcademicYear(academicYear)
            val parsedTheme = runCatching { ThemeMode.valueOf(themeModeRaw) }.getOrNull()
            if (parsedTheme != null) {
                prefs[Keys.THEME_MODE] = parsedTheme.name
            }
            if (gradePresetsJson.isNotBlank()) {
                val decoded = decodeAllPresetsJson(gradePresetsJson)
                decoded.forEach { (type, list) ->
                    prefs[keyFor(type)] = encodePresets(list)
                }
            }
            if (restoredPhotoPath != null) {
                prefs[Keys.PROFILE_PHOTO_PATH] = restoredPhotoPath
            }
            prefs[Keys.LAST_CLOUD_SYNC_MILLIS] = syncMillis
            prefs[Keys.HAS_UNSYNCED_CHANGES] = false
            prefs[Keys.LAST_BACKUP] = lastBackupInfo
        }
    }

    suspend fun resetForAccountSwitch(newUid: String, defaultTeacherName: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_ACTIVE_UID] = newUid
            prefs[Keys.TEACHER_NAME] = defaultTeacherName.trim().ifEmpty { "Guru Pengampu" }
            prefs[Keys.TEACHER_NIP] = ""
            prefs[Keys.SCHOOL_NAME] = "SMA Negeri 4 Semarang"
            prefs[Keys.SCHOOL_ADDRESS] = "Jl. Karangrejo Raya No. 12A, Banyumanik, Kota Semarang"
            prefs[Keys.ACADEMIC_YEAR] = DateUtils.resolveAcademicYear("")
            prefs[Keys.PROFILE_PHOTO_PATH] = ""
            prefs[Keys.GRADE_PRESETS_TUGAS] = encodePresets(GradeType.TUGAS.presets)
            prefs[Keys.GRADE_PRESETS_UH] = encodePresets(GradeType.ULANGAN_HARIAN.presets)
            prefs[Keys.GRADE_PRESETS_UJIAN] = encodePresets(GradeType.UJIAN.presets)
            prefs[Keys.CLASS_TEMPLATE_COUNTS] = "{}"
            prefs[Keys.LAST_CLOUD_SYNC_MILLIS] = 0L
            prefs[Keys.HAS_UNSYNCED_CHANGES] = false
            prefs[Keys.LAST_BACKUP] = "Belum pernah dicadangkan"
        }
    }

    companion object {
        fun encodeAllPresetsJson(presets: Map<GradeType, List<String>>): String {
            val root = JSONObject()
            GradeType.entries.forEach { type ->
                val arr = JSONArray()
                (presets[type] ?: type.presets).forEach { name ->
                    val cleaned = name.trim()
                    if (cleaned.isNotEmpty() && !cleaned.equals("Tugas Proyek", ignoreCase = true)) {
                        arr.put(cleaned)
                    }
                }
                root.put(type.name, arr)
            }
            return root.toString()
        }

        fun decodeAllPresetsJson(raw: String): Map<GradeType, List<String>> {
            return runCatching {
                val root = JSONObject(raw)
                buildMap {
                    GradeType.entries.forEach { type ->
                        val arr = root.optJSONArray(type.name) ?: return@forEach
                        val items = buildList {
                            for (i in 0 until arr.length()) {
                                val value = arr.optString(i).trim()
                                if (value.isNotEmpty() && !value.equals("Tugas Proyek", ignoreCase = true)) {
                                    add(value)
                                }
                            }
                        }
                        if (items.isNotEmpty()) put(type, items)
                    }
                }
            }.getOrDefault(emptyMap())
        }

        fun encodeClassTemplateCounts(map: Map<Long, ClassGradeTemplateCounts>): String {
            val root = JSONObject()
            map.forEach { (classId, counts) ->
                val obj = JSONObject()
                obj.put("t", counts.tugas.coerceIn(0, 20))
                obj.put("uh", counts.uh.coerceIn(0, 20))
                obj.put("u", counts.ujian.coerceIn(0, 20))
                if (counts.tugasNames.isNotEmpty()) obj.put("tn", JSONArray(counts.tugasNames))
                if (counts.uhNames.isNotEmpty()) obj.put("uhn", JSONArray(counts.uhNames))
                if (counts.ujianNames.isNotEmpty()) obj.put("un", JSONArray(counts.ujianNames))
                root.put(classId.toString(), obj)
            }
            return root.toString()
        }

        private fun readStringList(obj: JSONObject, key: String): List<String> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }

        fun decodeClassTemplateCounts(raw: String?): Map<Long, ClassGradeTemplateCounts> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                buildMap {
                    val keys = root.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val classId = key.toLongOrNull() ?: continue
                        val obj = root.optJSONObject(key) ?: continue
                        put(
                            classId,
                            ClassGradeTemplateCounts(
                                tugas = obj.optInt("t", 4).coerceIn(0, 20),
                                uh = obj.optInt("uh", 4).coerceIn(0, 20),
                                ujian = obj.optInt("u", 4).coerceIn(0, 20),
                                tugasNames = readStringList(obj, "tn"),
                                uhNames = readStringList(obj, "uhn"),
                                ujianNames = readStringList(obj, "un")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyMap())
        }
    }
}
