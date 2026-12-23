package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AttendanceStatus(
    val code: String,
    val label: String,
    val shortLabel: String
) {
    HADIR("H", "Hadir", "H"),
    IZIN("I", "Izin", "I"),
    SAKIT("S", "Sakit", "S"),
    ALPA("A", "Alpa", "A");

    companion object {
        fun fromNameOrCode(raw: String): AttendanceStatus {
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) ||
                    it.code.equals(raw, ignoreCase = true) ||
                    it.label.equals(raw, ignoreCase = true)
            } ?: HADIR
        }
    }
}

@Entity(
    tableName = "classes",
    indices = [Index(value = ["name"], unique = true)]
)
data class SchoolClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val gradeLevel: String, // e.g., "X", "XI", "XII"
    val major: String = "Umum", // e.g., "MIPA", "IPS", "Merdeka"
    val homeroomTeacher: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "students",
    foreignKeys = [
        ForeignKey(
            entity = SchoolClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["nisn"], unique = true),
        Index(value = ["classId"])
    ]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nisn: String,
    val fullName: String,
    val gender: String, // "L" or "P"
    val classId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "teacher_subjects",
    indices = [Index(value = ["teacherName", "subjectName"], unique = true)]
)
data class TeacherSubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val teacherName: String,
    val subjectName: String,
    val nip: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Unique composite index guarantees no duplicate attendance record for the same
 * student + class + teacher/subject + date + session/period.
 */
@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SchoolClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TeacherSubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherSubjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["studentId", "classId", "teacherSubjectId", "date", "session"],
            unique = true
        ),
        Index(value = ["classId"]),
        Index(value = ["teacherSubjectId"]),
        Index(value = ["date"])
    ]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val classId: Long,
    val teacherSubjectId: Long,
    val date: String, // ISO format yyyy-MM-dd
    val session: String, // e.g., "Jam ke 1-2", "Pertemuan 1"
    val status: String, // AttendanceStatus.name
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class AttendanceDetailRecord(
    val id: Long,
    val studentId: Long,
    val studentNisn: String,
    val studentName: String,
    val studentGender: String,
    val classId: Long,
    val className: String,
    val teacherSubjectId: Long,
    val teacherName: String,
    val subjectName: String,
    val date: String,
    val session: String,
    val status: String,
    val note: String,
    val updatedAt: Long
)

data class AttendanceSummary(
    val hadir: Int = 0,
    val izin: Int = 0,
    val sakit: Int = 0,
    val alpa: Int = 0
) {
    val total: Int get() = hadir + izin + sakit + alpa
    val percentage: Float
        get() = if (total == 0) 0f else (hadir.toFloat() / total.toFloat()) * 100f
}

data class StudentRecapRow(
    val studentId: Long,
    val nisn: String,
    val fullName: String,
    val className: String,
    val gender: String,
    val hadir: Int,
    val izin: Int,
    val sakit: Int,
    val alpa: Int
) {
    val total: Int get() = hadir + izin + sakit + alpa
    val percentage: Float
        get() = if (total == 0) 0f else (hadir.toFloat() / total.toFloat()) * 100f
}

data class SessionSummary(
    val classId: Long,
    val className: String,
    val teacherSubjectId: Long,
    val teacherName: String,
    val subjectName: String,
    val date: String,
    val session: String,
    val hadir: Int,
    val izin: Int,
    val sakit: Int,
    val alpa: Int,
    val updatedAt: Long
)

enum class GradeType(
    val code: String,
    val label: String,
    val presets: List<String>
) {
    TUGAS("T", "Tugas", listOf("T1", "T2", "T3", "T4")),
    ULANGAN_HARIAN("UH", "Ulangan Harian", listOf("UH1", "UH2", "UH3", "UH4")),
    UJIAN("Ujian", "Ujian", listOf("PTS", "PAS", "PAT", "US"));

    companion object {
        fun defaultPresetsMap(): Map<GradeType, List<String>> = entries.associateWith { it.presets }

        fun fromNameOrCode(raw: String): GradeType {
            val clean = raw.trim()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) ||
                    it.code.equals(clean, ignoreCase = true) ||
                    it.label.equals(clean, ignoreCase = true)
            } ?: TUGAS
        }
    }
}

/**
 * Unique composite index prevents duplicate grade records for the same
 * student + class + teacher/subject + grade type + title + date.
 */
@Entity(
    tableName = "grades",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SchoolClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TeacherSubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherSubjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["studentId", "classId", "teacherSubjectId", "type", "title", "date"],
            unique = true
        ),
        Index(value = ["classId"]),
        Index(value = ["teacherSubjectId"]),
        Index(value = ["date"]),
        Index(value = ["type"])
    ]
)
data class GradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val classId: Long,
    val teacherSubjectId: Long,
    val type: String, // GradeType.name: TUGAS, ULANGAN_HARIAN, UJIAN
    val title: String, // e.g. "T1", "UH1", "PTS"
    val date: String, // ISO yyyy-MM-dd
    val score: Double, // 0.0 - 100.0
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class GradeDetailRecord(
    val id: Long,
    val studentId: Long,
    val studentNisn: String,
    val studentName: String,
    val studentGender: String,
    val classId: Long,
    val className: String,
    val teacherSubjectId: Long,
    val teacherName: String,
    val subjectName: String,
    val type: String,
    val title: String,
    val date: String,
    val score: Double,
    val note: String,
    val updatedAt: Long
)

data class GradeSummary(
    val avgTugas: Double? = null,
    val avgUH: Double? = null,
    val avgUjian: Double? = null,
    val countTugas: Int = 0,
    val countUH: Int = 0,
    val countUjian: Int = 0
) {
    val totalCount: Int get() = countTugas + countUH + countUjian
    val avgOverall: Double?
        get() {
            val parts = listOfNotNull(avgTugas, avgUH, avgUjian)
            return if (parts.isEmpty()) null else parts.average()
        }
}

data class StudentGradeRecapRow(
    val studentId: Long,
    val nisn: String,
    val fullName: String,
    val className: String,
    val gender: String,
    val avgTugas: Double?,
    val avgUH: Double?,
    val avgUjian: Double?,
    val countTotal: Int
) {
    val finalScore: Double?
        get() {
            val parts = listOfNotNull(avgTugas, avgUH, avgUjian)
            return if (parts.isEmpty()) null else parts.average()
        }
}

data class GradeSessionSummary(
    val classId: Long,
    val className: String,
    val teacherSubjectId: Long,
    val teacherName: String,
    val subjectName: String,
    val type: String,
    val title: String,
    val date: String,
    val studentCount: Int,
    val avgScore: Double,
    val maxScore: Double,
    val minScore: Double,
    val updatedAt: Long
)
