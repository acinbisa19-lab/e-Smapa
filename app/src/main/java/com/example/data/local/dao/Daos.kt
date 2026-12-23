package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AttendanceDetailRecord
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeEntity
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassDao {
    @Query("SELECT * FROM classes ORDER BY gradeLevel ASC, name ASC")
    fun observeAll(): Flow<List<SchoolClassEntity>>

    @Query("SELECT * FROM classes ORDER BY gradeLevel ASC, name ASC")
    suspend fun getAllNow(): List<SchoolClassEntity>

    @Query("SELECT * FROM classes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SchoolClassEntity?

    @Query("SELECT * FROM classes WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): SchoolClassEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SchoolClassEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SchoolClassEntity>)

    @Update
    suspend fun update(entity: SchoolClassEntity)

    @Delete
    suspend fun delete(entity: SchoolClassEntity)

    @Query("DELETE FROM classes")
    suspend fun deleteAll()
}

@Dao
interface StudentDao {
    @Query("SELECT * FROM students ORDER BY fullName ASC")
    fun observeAll(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students ORDER BY fullName ASC")
    suspend fun getAllNow(): List<StudentEntity>

    @Query("SELECT * FROM students WHERE classId = :classId ORDER BY fullName ASC")
    fun observeByClass(classId: Long): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE nisn = :nisn LIMIT 1")
    suspend fun getByNisn(nisn: String): StudentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<StudentEntity>)

    @Update
    suspend fun update(entity: StudentEntity)

    @Delete
    suspend fun delete(entity: StudentEntity)

    @Query("DELETE FROM students WHERE classId = :classId")
    suspend fun deleteByClass(classId: Long)

    @Query("DELETE FROM students")
    suspend fun deleteAll()
}

@Dao
interface TeacherSubjectDao {
    @Query("SELECT * FROM teacher_subjects ORDER BY teacherName ASC, subjectName ASC")
    fun observeAll(): Flow<List<TeacherSubjectEntity>>

    @Query("SELECT * FROM teacher_subjects ORDER BY teacherName ASC, subjectName ASC")
    suspend fun getAllNow(): List<TeacherSubjectEntity>

    @Query("SELECT * FROM teacher_subjects WHERE LOWER(teacherName) = LOWER(:teacherName) AND LOWER(subjectName) = LOWER(:subjectName) LIMIT 1")
    suspend fun getByTeacherAndSubject(teacherName: String, subjectName: String): TeacherSubjectEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: TeacherSubjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<TeacherSubjectEntity>)

    @Update
    suspend fun update(entity: TeacherSubjectEntity)

    @Delete
    suspend fun delete(entity: TeacherSubjectEntity)

    @Query("DELETE FROM teacher_subjects")
    suspend fun deleteAll()
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance ORDER BY date DESC, updatedAt DESC")
    fun observeAll(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance ORDER BY date DESC, updatedAt DESC")
    suspend fun getAllNow(): List<AttendanceEntity>

    @Query(
        """
        SELECT a.id, a.studentId, s.nisn AS studentNisn, s.fullName AS studentName,
               s.gender AS studentGender, a.classId, c.name AS className,
               a.teacherSubjectId, t.teacherName, t.subjectName,
               a.date, a.session, a.status, a.note, a.updatedAt
        FROM attendance a
        INNER JOIN students s ON s.id = a.studentId
        INNER JOIN classes c ON c.id = a.classId
        INNER JOIN teacher_subjects t ON t.id = a.teacherSubjectId
        ORDER BY a.date DESC, a.updatedAt DESC, s.fullName ASC
        """
    )
    fun observeAllDetails(): Flow<List<AttendanceDetailRecord>>

    @Query(
        """
        SELECT * FROM attendance
        WHERE classId = :classId
          AND teacherSubjectId = :teacherSubjectId
          AND date = :date
          AND session = :session
        """
    )
    suspend fun getSessionRecords(
        classId: Long,
        teacherSubjectId: Long,
        date: String,
        session: String
    ): List<AttendanceEntity>

    @Query(
        """
        DELETE FROM attendance
        WHERE classId = :classId
          AND teacherSubjectId = :teacherSubjectId
          AND date = :date
          AND session = :session
        """
    )
    suspend fun deleteSession(
        classId: Long,
        teacherSubjectId: Long,
        date: String,
        session: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<AttendanceEntity>)

    @Delete
    suspend fun delete(entity: AttendanceEntity)

    @Query("DELETE FROM attendance")
    suspend fun deleteAll()
}

@Dao
interface GradeDao {
    @Query("SELECT * FROM grades ORDER BY date DESC, updatedAt DESC")
    fun observeAll(): Flow<List<GradeEntity>>

    @Query("SELECT * FROM grades ORDER BY date DESC, updatedAt DESC")
    suspend fun getAllNow(): List<GradeEntity>

    @Query(
        """
        SELECT g.id, g.studentId, s.nisn AS studentNisn, s.fullName AS studentName,
               s.gender AS studentGender, g.classId, c.name AS className,
               g.teacherSubjectId, t.teacherName, t.subjectName,
               g.type, g.title, g.date, g.score, g.note, g.updatedAt
        FROM grades g
        INNER JOIN students s ON s.id = g.studentId
        INNER JOIN classes c ON c.id = g.classId
        INNER JOIN teacher_subjects t ON t.id = g.teacherSubjectId
        ORDER BY g.date DESC, g.updatedAt DESC, s.fullName ASC
        """
    )
    fun observeAllDetails(): Flow<List<GradeDetailRecord>>

    @Query(
        """
        SELECT * FROM grades
        WHERE classId = :classId
          AND teacherSubjectId = :teacherSubjectId
          AND type = :type
          AND LOWER(title) = LOWER(:title)
          AND date = :date
        """
    )
    suspend fun getSessionRecords(
        classId: Long,
        teacherSubjectId: Long,
        type: String,
        title: String,
        date: String
    ): List<GradeEntity>

    @Query(
        """
        DELETE FROM grades
        WHERE classId = :classId
          AND teacherSubjectId = :teacherSubjectId
          AND type = :type
          AND LOWER(title) = LOWER(:title)
          AND date = :date
        """
    )
    suspend fun deleteSession(
        classId: Long,
        teacherSubjectId: Long,
        type: String,
        title: String,
        date: String
    )

    @Query(
        """
        DELETE FROM grades
        WHERE studentId = :studentId
          AND classId = :classId
          AND teacherSubjectId = :teacherSubjectId
          AND type = :type
          AND LOWER(title) = LOWER(:title)
          AND date = :date
        """
    )
    suspend fun deleteSingleGrade(
        studentId: Long,
        classId: Long,
        teacherSubjectId: Long,
        type: String,
        title: String,
        date: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<GradeEntity>)

    @Delete
    suspend fun delete(entity: GradeEntity)

    @Query("DELETE FROM grades")
    suspend fun deleteAll()
}
