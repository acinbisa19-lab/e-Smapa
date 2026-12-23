package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AttendanceDetailRecord
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeEntity
import com.example.data.local.entity.GradeSessionSummary
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.util.ImportedStudentRow
import kotlinx.coroutines.flow.Flow

data class DatabaseSnapshot(
    val classes: List<SchoolClassEntity>,
    val students: List<StudentEntity>,
    val teacherSubjects: List<TeacherSubjectEntity>,
    val attendance: List<AttendanceEntity>,
    val grades: List<GradeEntity> = emptyList()
)

class AttendanceRepository(private val database: AppDatabase) {
    private val classDao = database.classDao()
    private val studentDao = database.studentDao()
    private val teacherSubjectDao = database.teacherSubjectDao()
    private val attendanceDao = database.attendanceDao()
    private val gradeDao = database.gradeDao()

    val classes: Flow<List<SchoolClassEntity>> = classDao.observeAll()
    val students: Flow<List<StudentEntity>> = studentDao.observeAll()
    val teacherSubjects: Flow<List<TeacherSubjectEntity>> = teacherSubjectDao.observeAll()
    val attendanceDetails: Flow<List<AttendanceDetailRecord>> = attendanceDao.observeAllDetails()
    val gradeDetails: Flow<List<GradeDetailRecord>> = gradeDao.observeAllDetails()

    // --- Class CRUD ---
    suspend fun addClass(
        name: String,
        gradeLevel: String,
        major: String,
        homeroomTeacher: String
    ): Result<Long> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Nama kelas wajib diisi." }
        if (classDao.getByName(cleanName) != null) {
            error("Kelas \"$cleanName\" sudah terdaftar.")
        }
        classDao.insert(
            SchoolClassEntity(
                name = cleanName,
                gradeLevel = gradeLevel.trim(),
                major = major.trim().ifEmpty { "Umum" },
                homeroomTeacher = homeroomTeacher.trim()
            )
        )
    }

    suspend fun updateClass(entity: SchoolClassEntity): Result<Unit> = runCatching {
        val cleanName = entity.name.trim()
        require(cleanName.isNotEmpty()) { "Nama kelas wajib diisi." }
        val existing = classDao.getByName(cleanName)
        if (existing != null && existing.id != entity.id) {
            error("Nama kelas \"$cleanName\" sudah digunakan kelas lain.")
        }
        classDao.update(entity.copy(name = cleanName, major = entity.major.trim().ifEmpty { "Umum" }, homeroomTeacher = entity.homeroomTeacher.trim()))
    }

    suspend fun deleteClass(entity: SchoolClassEntity): Result<Unit> = runCatching {
        classDao.delete(entity)
    }

    // --- Student CRUD ---
    suspend fun addStudent(
        nisn: String,
        fullName: String,
        gender: String,
        classId: Long
    ): Result<Long> = runCatching {
        val cleanNisn = nisn.trim()
        val cleanName = fullName.trim()
        require(cleanNisn.isNotEmpty()) { "NISN/NIS wajib diisi." }
        require(cleanName.isNotEmpty()) { "Nama lengkap siswa wajib diisi." }
        require(classId > 0L) { "Silakan pilih kelas siswa." }
        if (studentDao.getByNisn(cleanNisn) != null) {
            error("Siswa dengan NISN/NIS \"$cleanNisn\" sudah terdaftar.")
        }
        studentDao.insert(
            StudentEntity(
                nisn = cleanNisn,
                fullName = cleanName,
                gender = gender.uppercase().take(1).ifEmpty { "L" },
                classId = classId
            )
        )
    }

    suspend fun updateStudent(entity: StudentEntity): Result<Unit> = runCatching {
        val cleanNisn = entity.nisn.trim()
        val cleanName = entity.fullName.trim()
        require(cleanNisn.isNotEmpty()) { "NISN/NIS wajib diisi." }
        require(cleanName.isNotEmpty()) { "Nama lengkap siswa wajib diisi." }
        val existing = studentDao.getByNisn(cleanNisn)
        if (existing != null && existing.id != entity.id) {
            error("NISN/NIS \"$cleanNisn\" sudah dipakai siswa lain.")
        }
        studentDao.update(entity.copy(nisn = cleanNisn, fullName = cleanName))
    }

    suspend fun deleteStudent(entity: StudentEntity): Result<Unit> = runCatching {
        studentDao.delete(entity)
    }

    suspend fun deleteAllStudents(): Result<Int> = runCatching {
        database.withTransaction {
            val count = studentDao.getAllNow().size
            studentDao.deleteAll()
            count
        }
    }

    suspend fun deleteStudentsByClass(classId: Long): Result<Int> = runCatching {
        database.withTransaction {
            val count = studentDao.getAllNow().count { it.classId == classId }
            studentDao.deleteByClass(classId)
            count
        }
    }

    // --- Teacher & Subject CRUD ---
    suspend fun addTeacherSubject(
        teacherName: String,
        subjectName: String,
        nip: String
    ): Result<Long> = runCatching {
        val cleanTeacher = teacherName.trim()
        val cleanSubject = subjectName.trim()
        require(cleanTeacher.isNotEmpty()) { "Nama guru wajib diisi." }
        require(cleanSubject.isNotEmpty()) { "Nama mata pelajaran wajib diisi." }
        if (teacherSubjectDao.getByTeacherAndSubject(cleanTeacher, cleanSubject) != null) {
            error("Kombinasi guru dan mata pelajaran tersebut sudah ada.")
        }
        teacherSubjectDao.insert(
            TeacherSubjectEntity(
                teacherName = cleanTeacher,
                subjectName = cleanSubject,
                nip = nip.trim()
            )
        )
    }

    suspend fun updateTeacherSubject(entity: TeacherSubjectEntity): Result<Unit> = runCatching {
        val cleanTeacher = entity.teacherName.trim()
        val cleanSubject = entity.subjectName.trim()
        require(cleanTeacher.isNotEmpty()) { "Nama guru wajib diisi." }
        require(cleanSubject.isNotEmpty()) { "Nama mata pelajaran wajib diisi." }
        val existing = teacherSubjectDao.getByTeacherAndSubject(cleanTeacher, cleanSubject)
        if (existing != null && existing.id != entity.id) {
            error("Kombinasi guru dan mata pelajaran tersebut sudah ada.")
        }
        teacherSubjectDao.update(entity.copy(teacherName = cleanTeacher, subjectName = cleanSubject, nip = entity.nip.trim()))
    }

    suspend fun deleteTeacherSubject(entity: TeacherSubjectEntity): Result<Unit> = runCatching {
        teacherSubjectDao.delete(entity)
    }

    // --- Attendance ---
    suspend fun getSessionRecords(
        classId: Long,
        teacherSubjectId: Long,
        date: String,
        session: String
    ): List<AttendanceEntity> {
        return attendanceDao.getSessionRecords(classId, teacherSubjectId, date, session)
    }

    suspend fun saveSessionAttendance(
        classId: Long,
        teacherSubjectId: Long,
        date: String,
        session: String,
        records: List<AttendanceEntity>
    ): Result<Int> = runCatching {
        require(classId > 0L) { "Pilih kelas terlebih dahulu." }
        require(teacherSubjectId > 0L) { "Pilih guru & mata pelajaran terlebih dahulu." }
        require(date.isNotBlank()) { "Tanggal absensi wajib dipilih." }
        require(session.isNotBlank()) { "Jam / pertemuan wajib diisi." }
        require(records.isNotEmpty()) { "Tidak ada siswa pada kelas ini untuk diabsen." }

        val now = System.currentTimeMillis()
        val normalized = records
            .distinctBy { it.studentId }
            .map {
                it.copy(
                    id = 0, // replace atomically by deleting old session first
                    classId = classId,
                    teacherSubjectId = teacherSubjectId,
                    date = date.trim(),
                    session = session.trim(),
                    note = it.note.trim(),
                    updatedAt = now
                )
            }

        database.withTransaction {
            // Prevents duplicates even if student set changed for the exact same session key
            attendanceDao.deleteSession(classId, teacherSubjectId, date.trim(), session.trim())
            attendanceDao.upsertAll(normalized)
        }
        normalized.size
    }

    suspend fun deleteSession(
        classId: Long,
        teacherSubjectId: Long,
        date: String,
        session: String
    ): Result<Unit> = runCatching {
        attendanceDao.deleteSession(classId, teacherSubjectId, date, session)
    }

    // --- Grades (Penilaian: T / UH / Ujian) ---
    suspend fun getGradeSessionRecords(
        classId: Long,
        teacherSubjectId: Long,
        type: String,
        title: String,
        date: String
    ): List<GradeEntity> {
        return gradeDao.getSessionRecords(classId, teacherSubjectId, type, title.trim(), date)
    }

    suspend fun saveGradeSession(
        classId: Long,
        teacherSubjectId: Long,
        type: String,
        title: String,
        date: String,
        records: List<GradeEntity>
    ): Result<Int> = runCatching {
        val cleanTitle = title.trim()
        require(classId > 0L) { "Pilih kelas terlebih dahulu." }
        require(teacherSubjectId > 0L) { "Pilih guru & mata pelajaran terlebih dahulu." }
        require(cleanTitle.isNotEmpty()) { "Judul penilaian wajib diisi (mis. T1, UH1, PTS)." }
        require(date.isNotBlank()) { "Tanggal penilaian wajib dipilih." }
        require(records.isNotEmpty()) { "Isi minimal satu nilai siswa sebelum menyimpan." }

        val now = System.currentTimeMillis()
        val normalized = records
            .distinctBy { it.studentId }
            .map {
                require(it.score in 0.0..100.0) { "Nilai harus berada pada rentang 0 - 100." }
                it.copy(
                    id = 0,
                    classId = classId,
                    teacherSubjectId = teacherSubjectId,
                    type = type,
                    title = cleanTitle,
                    date = date.trim(),
                    note = it.note.trim(),
                    updatedAt = now
                )
            }

        database.withTransaction {
            gradeDao.deleteSession(classId, teacherSubjectId, type, cleanTitle, date.trim())
            gradeDao.upsertAll(normalized)
        }
        normalized.size
    }

    /**
     * Upserts multiple grade records across different assessment types/titles/dates atomically
     * without removing existing scores for other students or unfilled columns.
     */
    suspend fun saveGradeRecordsBatch(
        records: List<GradeEntity>
    ): Result<Int> = runCatching {
        require(records.isNotEmpty()) { "Tidak ada nilai valid untuk disimpan." }
        val now = System.currentTimeMillis()
        val normalized = records
            .distinctBy {
                Triple(
                    Triple(it.studentId, it.classId, it.teacherSubjectId),
                    it.type.trim().uppercase() to it.title.trim().lowercase(),
                    it.date.trim()
                )
            }
            .map {
                require(it.classId > 0L && it.teacherSubjectId > 0L && it.studentId > 0L) {
                    "Referensi siswa/kelas/mapel tidak valid."
                }
                val cleanTitle = it.title.trim()
                require(cleanTitle.isNotEmpty()) { "Nama kolom penilaian tidak boleh kosong." }
                require(it.score in 0.0..100.0) { "Nilai harus berada pada rentang 0 - 100." }
                it.copy(
                    id = 0,
                    title = cleanTitle,
                    date = it.date.trim(),
                    note = it.note.trim(),
                    updatedAt = now
                )
            }

        database.withTransaction {
            gradeDao.upsertAll(normalized)
        }
        normalized.size
    }

    /**
     * Persists a single student's grade change immediately (upsert when score is present,
     * delete only that student's entry when cleared). Keeps all other students untouched.
     */
    suspend fun saveSingleGrade(
        studentId: Long,
        classId: Long,
        teacherSubjectId: Long,
        type: String,
        title: String,
        date: String,
        score: Double?,
        note: String
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim()
        val cleanDate = date.trim()
        require(studentId > 0L && classId > 0L && teacherSubjectId > 0L) {
            "Referensi siswa/kelas/mapel tidak valid."
        }
        require(cleanTitle.isNotEmpty()) { "Judul penilaian wajib diisi." }
        require(cleanDate.isNotBlank()) { "Tanggal penilaian wajib dipilih." }

        if (score == null) {
            gradeDao.deleteSingleGrade(
                studentId = studentId,
                classId = classId,
                teacherSubjectId = teacherSubjectId,
                type = type,
                title = cleanTitle,
                date = cleanDate
            )
        } else {
            require(score in 0.0..100.0) { "Nilai harus berada pada rentang 0 - 100." }
            gradeDao.upsertAll(
                listOf(
                    GradeEntity(
                        id = 0,
                        studentId = studentId,
                        classId = classId,
                        teacherSubjectId = teacherSubjectId,
                        type = type,
                        title = cleanTitle,
                        date = cleanDate,
                        score = score,
                        note = note.trim(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
            )
        }
    }

    suspend fun updateGradeSessionWithMetadata(
        original: GradeSessionSummary,
        newClassId: Long,
        newTeacherSubjectId: Long,
        newType: String,
        newTitle: String,
        newDate: String,
        records: List<GradeEntity>
    ): Result<Int> = runCatching {
        val cleanTitle = newTitle.trim()
        val cleanDate = newDate.trim()
        require(newClassId > 0L) { "Pilih kelas terlebih dahulu." }
        require(newTeacherSubjectId > 0L) { "Pilih guru & mata pelajaran terlebih dahulu." }
        require(cleanTitle.isNotEmpty()) { "Judul penilaian wajib diisi (mis. T1, UH1, PTS)." }
        require(cleanDate.isNotBlank()) { "Tanggal penilaian wajib dipilih." }

        val now = System.currentTimeMillis()
        val normalized = records
            .distinctBy { it.studentId }
            .map {
                require(it.score in 0.0..100.0) { "Nilai harus berada pada rentang 0 - 100." }
                it.copy(
                    id = 0,
                    classId = newClassId,
                    teacherSubjectId = newTeacherSubjectId,
                    type = newType,
                    title = cleanTitle,
                    date = cleanDate,
                    note = it.note.trim(),
                    updatedAt = now
                )
            }

        database.withTransaction {
            gradeDao.deleteSession(
                original.classId,
                original.teacherSubjectId,
                original.type,
                original.title.trim(),
                original.date
            )
            gradeDao.deleteSession(newClassId, newTeacherSubjectId, newType, cleanTitle, cleanDate)
            if (normalized.isNotEmpty()) {
                gradeDao.upsertAll(normalized)
            }
        }
        normalized.size
    }

    suspend fun renameOrUpdateGradeSessionMetadata(
        original: GradeSessionSummary,
        newType: String,
        newTitle: String,
        newDate: String
    ): Result<Int> = runCatching {
        val cleanTitle = newTitle.trim()
        val cleanDate = newDate.trim()
        require(cleanTitle.isNotEmpty()) { "Judul penilaian wajib diisi." }
        require(cleanDate.isNotBlank()) { "Tanggal penilaian wajib dipilih." }

        val existing = gradeDao.getSessionRecords(
            original.classId,
            original.teacherSubjectId,
            original.type,
            original.title.trim(),
            original.date
        )
        require(existing.isNotEmpty()) { "Sesi penilaian tidak ditemukan." }

        val targetExists = !(original.type == newType &&
            original.title.trim().equals(cleanTitle, ignoreCase = true) &&
            original.date == cleanDate) &&
            gradeDao.getSessionRecords(
                original.classId,
                original.teacherSubjectId,
                newType,
                cleanTitle,
                cleanDate
            ).isNotEmpty()
        if (targetExists) {
            error("Sesi \"$cleanTitle\" pada tanggal tersebut sudah ada. Gunakan judul atau tanggal lain.")
        }

        val now = System.currentTimeMillis()
        val updated = existing.map {
            it.copy(
                id = 0,
                type = newType,
                title = cleanTitle,
                date = cleanDate,
                updatedAt = now
            )
        }

        database.withTransaction {
            gradeDao.deleteSession(
                original.classId,
                original.teacherSubjectId,
                original.type,
                original.title.trim(),
                original.date
            )
            gradeDao.upsertAll(updated)
        }
        updated.size
    }

    suspend fun deleteGradeSession(
        classId: Long,
        teacherSubjectId: Long,
        type: String,
        title: String,
        date: String
    ): Result<Unit> = runCatching {
        gradeDao.deleteSession(classId, teacherSubjectId, type, title.trim(), date)
    }

    // --- Backup / Restore / Maintenance ---
    suspend fun getSnapshot(): DatabaseSnapshot {
        return database.withTransaction {
            DatabaseSnapshot(
                classes = classDao.getAllNow(),
                students = studentDao.getAllNow(),
                teacherSubjects = teacherSubjectDao.getAllNow(),
                attendance = attendanceDao.getAllNow(),
                grades = gradeDao.getAllNow()
            )
        }
    }

    suspend fun replaceAllData(snapshot: DatabaseSnapshot): Result<Unit> = runCatching {
        database.withTransaction {
            attendanceDao.deleteAll()
            gradeDao.deleteAll()
            studentDao.deleteAll()
            teacherSubjectDao.deleteAll()
            classDao.deleteAll()

            if (snapshot.classes.isNotEmpty()) classDao.insertAll(snapshot.classes)
            if (snapshot.students.isNotEmpty()) studentDao.insertAll(snapshot.students)
            if (snapshot.teacherSubjects.isNotEmpty()) teacherSubjectDao.insertAll(snapshot.teacherSubjects)
            if (snapshot.attendance.isNotEmpty()) attendanceDao.upsertAll(snapshot.attendance)
            if (snapshot.grades.isNotEmpty()) gradeDao.upsertAll(snapshot.grades)
        }
    }

    suspend fun clearAllData(): Result<Unit> = runCatching {
        database.withTransaction {
            attendanceDao.deleteAll()
            gradeDao.deleteAll()
            studentDao.deleteAll()
            teacherSubjectDao.deleteAll()
            classDao.deleteAll()
        }
    }

    suspend fun seedSampleDataIfEmpty(): Result<Boolean> = runCatching {
        if (classDao.getAllNow().isNotEmpty()) return@runCatching false
        AppDatabase.seedSampleData(database)
        true
    }

    /**
     * Atomically imports student rows from a CSV template.
     * Creates any missing classes and updates existing students matched by NISN
     * while preserving their primary key IDs (and attendance history).
     */
    suspend fun importStudentsBulk(rows: List<ImportedStudentRow>): Result<Triple<Int, Int, Int>> =
        runCatching {
            database.withTransaction {
                val classMap = classDao.getAllNow()
                    .associateBy { it.name.trim().lowercase() }
                    .toMutableMap()
                val existingByNisn = studentDao.getAllNow()
                    .associateBy { it.nisn.trim().lowercase() }

                var createdClasses = 0
                var insertedStudents = 0
                var updatedStudents = 0

                rows.forEach { row ->
                    val classKey = row.className.trim().lowercase()
                    val targetClass = classMap[classKey] ?: run {
                        val newEntity = SchoolClassEntity(
                            name = row.className.trim(),
                            gradeLevel = row.gradeLevel.trim().ifEmpty { "X" },
                            major = row.major.trim().ifEmpty { "Umum" },
                            homeroomTeacher = row.homeroomTeacher.trim()
                        )
                        val newId = classDao.insert(newEntity)
                        val saved = newEntity.copy(id = newId)
                        classMap[classKey] = saved
                        createdClasses++
                        saved
                    }

                    val existingStudent = existingByNisn[row.nisn.trim().lowercase()]
                    if (existingStudent != null) {
                        studentDao.update(
                            existingStudent.copy(
                                fullName = row.fullName.trim(),
                                gender = row.gender.uppercase().take(1).ifEmpty { "L" },
                                classId = targetClass.id
                            )
                        )
                        updatedStudents++
                    } else {
                        studentDao.insert(
                            StudentEntity(
                                nisn = row.nisn.trim(),
                                fullName = row.fullName.trim(),
                                gender = row.gender.uppercase().take(1).ifEmpty { "L" },
                                classId = targetClass.id
                            )
                        )
                        insertedStudents++
                    }
                }
                Triple(insertedStudents, updatedStudents, createdClasses)
            }
        }
}
