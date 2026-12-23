package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.GradeEntity
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.data.repository.DatabaseSnapshot
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class ValidatedBackupPreview(
    val appId: String,
    val schemaVersion: Int,
    val exportedAt: Long,
    val classCount: Int,
    val studentCount: Int,
    val teacherSubjectCount: Int,
    val attendanceCount: Int,
    val gradeCount: Int = 0,
    val schoolName: String,
    val snapshot: DatabaseSnapshot
)

/**
 * Exports and validates/restores e-Smapa databases through Android Storage Access Framework (SAF).
 * Users can choose local device storage OR Google Drive directly in the system document picker.
 */
object DatabaseBackupManager {
    private const val BACKUP_FORMAT_ID = "esmapa_backup_v1"
    private const val SCHEMA_VERSION = 2

    fun suggestedFileName(): String = "eSmapa_Backup_${DateUtils.fileTimestamp()}.json"

    fun exportToUri(
        context: Context,
        uri: Uri,
        snapshot: DatabaseSnapshot,
        schoolName: String
    ): Result<String> = runCatching {
        val payload = JSONObject().apply {
            put("classes", JSONArray().apply {
                snapshot.classes.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("gradeLevel", c.gradeLevel)
                        put("major", c.major)
                        put("homeroomTeacher", c.homeroomTeacher)
                        put("createdAt", c.createdAt)
                    })
                }
            })
            put("students", JSONArray().apply {
                snapshot.students.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("nisn", s.nisn)
                        put("fullName", s.fullName)
                        put("gender", s.gender)
                        put("classId", s.classId)
                        put("createdAt", s.createdAt)
                    })
                }
            })
            put("teacherSubjects", JSONArray().apply {
                snapshot.teacherSubjects.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("teacherName", t.teacherName)
                        put("subjectName", t.subjectName)
                        put("nip", t.nip)
                        put("createdAt", t.createdAt)
                    })
                }
            })
            put("attendance", JSONArray().apply {
                snapshot.attendance.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("studentId", a.studentId)
                        put("classId", a.classId)
                        put("teacherSubjectId", a.teacherSubjectId)
                        put("date", a.date)
                        put("session", a.session)
                        put("status", a.status)
                        put("note", a.note)
                        put("updatedAt", a.updatedAt)
                    })
                }
            })
            put("grades", JSONArray().apply {
                snapshot.grades.forEach { g ->
                    put(JSONObject().apply {
                        put("id", g.id)
                        put("studentId", g.studentId)
                        put("classId", g.classId)
                        put("teacherSubjectId", g.teacherSubjectId)
                        put("type", g.type)
                        put("title", g.title)
                        put("date", g.date)
                        put("score", g.score)
                        put("note", g.note)
                        put("updatedAt", g.updatedAt)
                    })
                }
            })
        }

        val payloadString = payload.toString()
        val checksum = sha256(payloadString)
        val exportedAt = System.currentTimeMillis()

        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT_ID)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", exportedAt)
            put("schoolName", schoolName)
            put("checksum", checksum)
            put("payload", payload)
        }

        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi penyimpanan untuk menulis backup.")
        stream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(root.toString(2))
        }
        DateUtils.formatTimestamp(exportedAt)
    }

    fun readAndValidate(context: Context, uri: Uri): Result<ValidatedBackupPreview> = runCatching {
        val stream = context.contentResolver.openInputStream(uri)
            ?: error("Tidak dapat membaca file backup yang dipilih.")
        val rawText = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        require(rawText.isNotBlank()) { "File backup kosong atau rusak." }

        val root = runCatching { JSONObject(rawText) }
            .getOrElse { error("Format file tidak valid. Pastikan file berasal dari Backup e-Smapa.") }

        val format = root.optString("format", "")
        require(format == BACKUP_FORMAT_ID) {
            "File ini bukan file backup e-Smapa yang kompatibel."
        }
        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion in 1..SCHEMA_VERSION) {
            "Versi skema backup ($schemaVersion) tidak didukung oleh aplikasi ini."
        }

        val payload = root.optJSONObject("payload")
            ?: error("Isi data backup tidak ditemukan.")

        val expectedChecksum = root.optString("checksum", "")
        val actualChecksum = sha256(payload.toString())
        require(expectedChecksum.isNotEmpty() && expectedChecksum == actualChecksum) {
            "Validasi integritas gagal (checksum tidak cocok). File mungkin telah berubah atau rusak."
        }

        val classesArr = payload.optJSONArray("classes")
            ?: error("Tabel kelas tidak ditemukan dalam file backup.")
        val studentsArr = payload.optJSONArray("students")
            ?: error("Tabel siswa tidak ditemukan dalam file backup.")
        val teachersArr = payload.optJSONArray("teacherSubjects")
            ?: error("Tabel guru/mata pelajaran tidak ditemukan dalam file backup.")
        val attendanceArr = payload.optJSONArray("attendance")
            ?: error("Tabel absensi tidak ditemukan dalam file backup.")

        val classes = (0 until classesArr.length()).map { i ->
            val obj = classesArr.getJSONObject(i)
            val name = obj.optString("name").trim()
            require(name.isNotEmpty()) { "Ditemukan data kelas tanpa nama." }
            SchoolClassEntity(
                id = obj.getLong("id"),
                name = name,
                gradeLevel = obj.optString("gradeLevel", "X"),
                major = obj.optString("major", "Umum"),
                homeroomTeacher = obj.optString("homeroomTeacher", ""),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }
        val classIds = classes.map { it.id }.toSet()

        val students = (0 until studentsArr.length()).map { i ->
            val obj = studentsArr.getJSONObject(i)
            val cid = obj.getLong("classId")
            require(cid in classIds) {
                "Data siswa \"${obj.optString("fullName")}\" merujuk ke kelas yang tidak ada."
            }
            StudentEntity(
                id = obj.getLong("id"),
                nisn = obj.getString("nisn").trim(),
                fullName = obj.getString("fullName").trim(),
                gender = obj.optString("gender", "L"),
                classId = cid,
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }
        val studentIds = students.map { it.id }.toSet()

        val teacherSubjects = (0 until teachersArr.length()).map { i ->
            val obj = teachersArr.getJSONObject(i)
            TeacherSubjectEntity(
                id = obj.getLong("id"),
                teacherName = obj.getString("teacherName").trim(),
                subjectName = obj.getString("subjectName").trim(),
                nip = obj.optString("nip", ""),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }
        val tsIds = teacherSubjects.map { it.id }.toSet()

        val attendance = (0 until attendanceArr.length()).map { i ->
            val obj = attendanceArr.getJSONObject(i)
            val sid = obj.getLong("studentId")
            val cid = obj.getLong("classId")
            val tid = obj.getLong("teacherSubjectId")
            require(sid in studentIds && cid in classIds && tid in tsIds) {
                "Ditemukan data absensi dengan relasi yang tidak valid."
            }
            AttendanceEntity(
                id = obj.getLong("id"),
                studentId = sid,
                classId = cid,
                teacherSubjectId = tid,
                date = obj.getString("date"),
                session = obj.getString("session"),
                status = AttendanceStatus.fromNameOrCode(obj.getString("status")).name,
                note = obj.optString("note", ""),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val gradesArr = payload.optJSONArray("grades")
        val grades = if (gradesArr == null) emptyList() else (0 until gradesArr.length()).map { i ->
            val obj = gradesArr.getJSONObject(i)
            val sid = obj.getLong("studentId")
            val cid = obj.getLong("classId")
            val tid = obj.getLong("teacherSubjectId")
            require(sid in studentIds && cid in classIds && tid in tsIds) {
                "Ditemukan data penilaian dengan relasi yang tidak valid."
            }
            val score = obj.getDouble("score")
            require(score in 0.0..100.0) {
                "Ditemukan nilai di luar rentang 0-100 pada file backup."
            }
            GradeEntity(
                id = obj.getLong("id"),
                studentId = sid,
                classId = cid,
                teacherSubjectId = tid,
                type = GradeType.fromNameOrCode(obj.getString("type")).name,
                title = obj.getString("title").trim(),
                date = obj.getString("date"),
                score = score,
                note = obj.optString("note", ""),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        ValidatedBackupPreview(
            appId = format,
            schemaVersion = schemaVersion,
            exportedAt = root.optLong("exportedAt", 0L),
            classCount = classes.size,
            studentCount = students.size,
            teacherSubjectCount = teacherSubjects.size,
            attendanceCount = attendance.size,
            gradeCount = grades.size,
            schoolName = root.optString("schoolName", "e-Smapa"),
            snapshot = DatabaseSnapshot(
                classes = classes,
                students = students,
                teacherSubjects = teacherSubjects,
                attendance = attendance,
                grades = grades
            )
        )
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
