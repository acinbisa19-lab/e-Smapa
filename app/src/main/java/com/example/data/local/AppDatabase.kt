package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AttendanceDao
import com.example.data.local.dao.ClassDao
import com.example.data.local.dao.GradeDao
import com.example.data.local.dao.StudentDao
import com.example.data.local.dao.TeacherSubjectDao
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.GradeEntity
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        SchoolClassEntity::class,
        StudentEntity::class,
        TeacherSubjectEntity::class,
        AttendanceEntity::class,
        GradeEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun studentDao(): StudentDao
    abstract fun teacherSubjectDao(): TeacherSubjectDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun gradeDao(): GradeDao

    companion object {
        const val DATABASE_NAME = "esmapa_attendance.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grades` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `studentId` INTEGER NOT NULL,
                        `classId` INTEGER NOT NULL,
                        `teacherSubjectId` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `score` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`studentId`) REFERENCES `students`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`classId`) REFERENCES `classes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`teacherSubjectId`) REFERENCES `teacher_subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_grades_studentId_classId_teacherSubjectId_type_title_date` ON `grades` (`studentId`, `classId`, `teacherSubjectId`, `type`, `title`, `date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grades_classId` ON `grades` (`classId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grades_teacherSubjectId` ON `grades` (`teacherSubjectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grades_date` ON `grades` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grades_type` ON `grades` (`type`)")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(SeedCallback(context.applicationContext))
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedSampleData(db: AppDatabase) {
            val classDao = db.classDao()
            if (classDao.getAllNow().isNotEmpty()) return

            val class1Id = classDao.insert(
                SchoolClassEntity(
                    name = "X-E.1",
                    gradeLevel = "X",
                    major = "Merdeka",
                    homeroomTeacher = "Dra. Sri Wahyuni, M.Pd."
                )
            )
            val class2Id = classDao.insert(
                SchoolClassEntity(
                    name = "XI-F.1",
                    gradeLevel = "XI",
                    major = "Sains & Teknologi",
                    homeroomTeacher = "Drs. Budi Santoso"
                )
            )
            val class3Id = classDao.insert(
                SchoolClassEntity(
                    name = "XII-MIPA 1",
                    gradeLevel = "XII",
                    major = "MIPA",
                    homeroomTeacher = "Rina Kurniawati, S.Pd., M.Si."
                )
            )

            val studentDao = db.studentDao()
            val class1Students = listOf(
                StudentEntity(nisn = "0094120101", fullName = "Aditya Pratama Putra", gender = "L", classId = class1Id),
                StudentEntity(nisn = "0094120102", fullName = "Aulia Rahma Safitri", gender = "P", classId = class1Id),
                StudentEntity(nisn = "0094120103", fullName = "Bagas Mahendra", gender = "L", classId = class1Id),
                StudentEntity(nisn = "0094120104", fullName = "Citra Kirana Dewi", gender = "P", classId = class1Id),
                StudentEntity(nisn = "0094120105", fullName = "Dimas Arya Wibowo", gender = "L", classId = class1Id),
                StudentEntity(nisn = "0094120106", fullName = "Firda Nabila Azahra", gender = "P", classId = class1Id)
            ).map { studentDao.insert(it) }

            val class2Students = listOf(
                StudentEntity(nisn = "0084120201", fullName = "Galih Setiawan", gender = "L", classId = class2Id),
                StudentEntity(nisn = "0084120202", fullName = "Hana Permata Sari", gender = "P", classId = class2Id),
                StudentEntity(nisn = "0084120203", fullName = "Ilham Ramadhan", gender = "L", classId = class2Id),
                StudentEntity(nisn = "0084120204", fullName = "Jasmine Kartika Putri", gender = "P", classId = class2Id),
                StudentEntity(nisn = "0084120205", fullName = "Kevin Wijaya Kusuma", gender = "L", classId = class2Id)
            ).map { studentDao.insert(it) }

            listOf(
                StudentEntity(nisn = "0074120301", fullName = "Lestari Wulandari", gender = "P", classId = class3Id),
                StudentEntity(nisn = "0074120302", fullName = "Muhammad Rafi Akbar", gender = "L", classId = class3Id),
                StudentEntity(nisn = "0074120303", fullName = "Nadia Ayu Larasati", gender = "P", classId = class3Id),
                StudentEntity(nisn = "0074120304", fullName = "Rendra Kurniawan", gender = "L", classId = class3Id)
            ).forEach { studentDao.insert(it) }

            val tsDao = db.teacherSubjectDao()
            val ts1 = tsDao.insert(
                TeacherSubjectEntity(
                    teacherName = "Dra. Sri Wahyuni, M.Pd.",
                    subjectName = "Matematika Wajib",
                    nip = "197405121999032004"
                )
            )
            val ts2 = tsDao.insert(
                TeacherSubjectEntity(
                    teacherName = "Drs. Budi Santoso",
                    subjectName = "Fisika",
                    nip = "196911031995121002"
                )
            )
            val ts3 = tsDao.insert(
                TeacherSubjectEntity(
                    teacherName = "Siti Nurhaliza, S.Pd.",
                    subjectName = "Bahasa Indonesia",
                    nip = "198603202011012011"
                )
            )
            tsDao.insert(
                TeacherSubjectEntity(
                    teacherName = "Agus Priyanto, S.Kom.",
                    subjectName = "Informatika",
                    nip = "198907142015021003"
                )
            )

            val today = DateUtils.todayIso()
            val yesterday = DateUtils.daysAgoIso(1)
            val twoDaysAgo = DateUtils.daysAgoIso(2)

            val seedAttendance = mutableListOf<AttendanceEntity>()
            class1Students.forEachIndexed { idx, sid ->
                val status = when (idx) {
                    2 -> AttendanceStatus.IZIN
                    4 -> AttendanceStatus.SAKIT
                    else -> AttendanceStatus.HADIR
                }
                seedAttendance.add(
                    AttendanceEntity(
                        studentId = sid,
                        classId = class1Id,
                        teacherSubjectId = ts1,
                        date = today,
                        session = "Jam ke 1-2",
                        status = status.name,
                        note = if (status == AttendanceStatus.IZIN) "Lomba OSN" else if (status == AttendanceStatus.SAKIT) "Surat dokter" else ""
                    )
                )
                seedAttendance.add(
                    AttendanceEntity(
                        studentId = sid,
                        classId = class1Id,
                        teacherSubjectId = ts3,
                        date = yesterday,
                        session = "Jam ke 3-4",
                        status = if (idx == 5) AttendanceStatus.ALPA.name else AttendanceStatus.HADIR.name
                    )
                )
            }
            class2Students.forEachIndexed { idx, sid ->
                val status = when (idx) {
                    1 -> AttendanceStatus.HADIR
                    3 -> AttendanceStatus.IZIN
                    else -> AttendanceStatus.HADIR
                }
                seedAttendance.add(
                    AttendanceEntity(
                        studentId = sid,
                        classId = class2Id,
                        teacherSubjectId = ts2,
                        date = today,
                        session = "Jam ke 3-4",
                        status = status.name
                    )
                )
                seedAttendance.add(
                    AttendanceEntity(
                        studentId = sid,
                        classId = class2Id,
                        teacherSubjectId = ts2,
                        date = twoDaysAgo,
                        session = "Jam ke 5-6",
                        status = if (idx == 4) AttendanceStatus.SAKIT.name else AttendanceStatus.HADIR.name
                    )
                )
            }
            db.attendanceDao().upsertAll(seedAttendance)

            val seedGrades = mutableListOf<GradeEntity>()
            val tugasScores = listOf(88.0, 92.0, 79.0, 95.0, 84.0, 90.0)
            val uhScores = listOf(82.0, 86.0, 76.0, 91.0, 80.0, 85.0)
            val ujianScores = listOf(85.0, 90.0, 78.0, 94.0, 82.0, 87.0)
            class1Students.forEachIndexed { idx, sid ->
                seedGrades.add(
                    GradeEntity(
                        studentId = sid,
                        classId = class1Id,
                        teacherSubjectId = ts1,
                        type = GradeType.TUGAS.name,
                        title = "T1",
                        date = twoDaysAgo,
                        score = tugasScores[idx % tugasScores.size]
                    )
                )
                seedGrades.add(
                    GradeEntity(
                        studentId = sid,
                        classId = class1Id,
                        teacherSubjectId = ts1,
                        type = GradeType.ULANGAN_HARIAN.name,
                        title = "UH1",
                        date = yesterday,
                        score = uhScores[idx % uhScores.size]
                    )
                )
                seedGrades.add(
                    GradeEntity(
                        studentId = sid,
                        classId = class1Id,
                        teacherSubjectId = ts1,
                        type = GradeType.UJIAN.name,
                        title = "PTS",
                        date = today,
                        score = ujianScores[idx % ujianScores.size]
                    )
                )
            }
            val c2Tugas = listOf(90.0, 85.0, 88.0, 92.0, 80.0)
            class2Students.forEachIndexed { idx, sid ->
                seedGrades.add(
                    GradeEntity(
                        studentId = sid,
                        classId = class2Id,
                        teacherSubjectId = ts2,
                        type = GradeType.TUGAS.name,
                        title = "T1",
                        date = yesterday,
                        score = c2Tugas[idx % c2Tugas.size]
                    )
                )
            }
            db.gradeDao().upsertAll(seedGrades)
        }
    }

    private class SeedCallback(private val appContext: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                seedSampleData(getInstance(appContext))
            }
        }
    }
}
