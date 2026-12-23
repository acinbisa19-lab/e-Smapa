package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.SettingsDataStore
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.AttendanceStatus
import com.example.data.local.entity.GradeEntity
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.SchoolClassEntity
import com.example.data.local.entity.StudentEntity
import com.example.data.local.entity.TeacherSubjectEntity
import com.example.data.repository.DatabaseSnapshot
import com.example.util.DateUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu.")
    }

    private fun userDocRef(uid: String): DocumentReference =
        db.collection("users").document(uid)

    fun observeUserProfile(expectedUid: String): Flow<CloudUserProfile?> = flow {
        if (expectedUid.isBlank() || auth.currentUser?.uid != expectedUid) {
            emit(null)
            return@flow
        }
        val path = "users/$expectedUid"
        emitAll(
            userDocRef(expectedUid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            CloudUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchUserProfile(): Result<CloudUserProfile?> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            val profile = if (snap.exists()) {
                snap.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfile(
        email: String,
        displayName: String,
        settings: AppSettings
    ): Result<CloudUserProfile?> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            val safeEmail = email.trim().ifEmpty { "user@example.com" }.take(160)
            val safeDisplay = displayName.trim().take(120)
            val safeTeacher = settings.teacherName.trim().ifEmpty { safeDisplay.ifEmpty { "Guru Pengampu" } }.take(120)
            val safeSchool = settings.schoolName.trim().ifEmpty { "SMA Negeri 4 Semarang" }.take(160)
            val safeAddress = settings.schoolAddress.trim().take(300)
            val safeYear = DateUtils.resolveAcademicYear(settings.academicYear).take(80)
            val safeNip = settings.teacherNip.trim().take(50)
            val safePresets = SettingsDataStore.encodeAllPresetsJson(settings.gradePresets).take(2000)
            val safeTheme = settings.themeMode.name

            if (!snap.exists()) {
                val createPayload = mapOf<String, Any?>(
                    "userId" to uid,
                    "email" to safeEmail,
                    "displayName" to safeDisplay,
                    "teacherName" to safeTeacher,
                    "schoolName" to safeSchool,
                    "schoolAddress" to safeAddress,
                    "academicYear" to safeYear,
                    "teacherNip" to safeNip,
                    "gradePresetsJson" to safePresets,
                    "themeMode" to safeTheme,
                    "classCount" to 0L,
                    "studentCount" to 0L,
                    "teacherSubjectCount" to 0L,
                    "attendanceCount" to 0L,
                    "gradeCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(createPayload).await()
                Result.success(null)
            } else {
                val profile = snap.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                ref.update(
                    mapOf(
                        "email" to safeEmail,
                        "displayName" to safeDisplay,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncProfileSettings(
        email: String,
        displayName: String,
        settings: AppSettings,
        profilePhotoBase64: String? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            val safeEmail = email.trim().ifEmpty { "user@example.com" }.take(160)
            val safeDisplay = displayName.trim().take(120)
            val safeTeacher = settings.teacherName.trim().ifEmpty { "Guru Pengampu" }.take(120)
            val safeSchool = settings.schoolName.trim().ifEmpty { "SMA Negeri 4 Semarang" }.take(160)
            val safeAddress = settings.schoolAddress.trim().take(300)
            val safeYear = DateUtils.resolveAcademicYear(settings.academicYear).take(80)
            val safeNip = settings.teacherNip.trim().take(50)
            val safePresets = SettingsDataStore.encodeAllPresetsJson(settings.gradePresets).take(2000)
            val safeTheme = settings.themeMode.name
            val safePhoto = profilePhotoBase64?.take(60_000)

            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "email" to safeEmail,
                    "displayName" to safeDisplay,
                    "teacherName" to safeTeacher,
                    "schoolName" to safeSchool,
                    "schoolAddress" to safeAddress,
                    "academicYear" to safeYear,
                    "teacherNip" to safeNip,
                    "gradePresetsJson" to safePresets,
                    "themeMode" to safeTheme,
                    "classCount" to 0L,
                    "studentCount" to 0L,
                    "teacherSubjectCount" to 0L,
                    "attendanceCount" to 0L,
                    "gradeCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) payload["profilePhotoBase64"] = safePhoto
                ref.set(payload).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "email" to safeEmail,
                    "displayName" to safeDisplay,
                    "teacherName" to safeTeacher,
                    "schoolName" to safeSchool,
                    "schoolAddress" to safeAddress,
                    "academicYear" to safeYear,
                    "teacherNip" to safeNip,
                    "gradePresetsJson" to safePresets,
                    "themeMode" to safeTheme,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) payload["profilePhotoBase64"] = safePhoto
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushBackupToCloud(
        snapshot: DatabaseSnapshot,
        settings: AppSettings,
        email: String,
        displayName: String,
        profilePhotoBase64: String? = null
    ): Result<CloudBackupSummary> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = userDocRef(uid)
            currentPath = userRef.path

            val classById = snapshot.classes.associateBy { it.id }
            val studentById = snapshot.students.associateBy { it.id }
            val tsById = snapshot.teacherSubjects.associateBy { it.id }

            val classOps = snapshot.classes
                .filter { it.name.isNotBlank() }
                .associate { cls ->
                    val name = cls.name.trim().take(100)
                    val docId = hashDocId("cls|${name.lowercase()}")
                    docId to mapOf<String, Any>(
                        "name" to name,
                        "gradeLevel" to cls.gradeLevel.trim().take(20),
                        "major" to cls.major.trim().ifEmpty { "Umum" }.take(80),
                        "homeroomTeacher" to cls.homeroomTeacher.trim().take(120),
                        "localCreatedAt" to cls.createdAt.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
                    )
                }

            val studentOps = snapshot.students
                .mapNotNull { stu ->
                    val cls = classById[stu.classId] ?: return@mapNotNull null
                    val nisn = stu.nisn.trim().take(50)
                    val fullName = stu.fullName.trim().take(150)
                    val clsName = cls.name.trim().take(100)
                    if (nisn.isEmpty() || fullName.isEmpty() || clsName.isEmpty()) return@mapNotNull null
                    val gender = if (stu.gender.trim().uppercase().startsWith("P")) "P" else "L"
                    val docId = hashDocId("stu|${nisn.lowercase()}")
                    docId to mapOf<String, Any>(
                        "nisn" to nisn,
                        "fullName" to fullName,
                        "gender" to gender,
                        "className" to clsName,
                        "localCreatedAt" to stu.createdAt.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
                    )
                }.toMap()

            val tsOps = snapshot.teacherSubjects
                .filter { it.teacherName.isNotBlank() && it.subjectName.isNotBlank() }
                .associate { ts ->
                    val tName = ts.teacherName.trim().take(120)
                    val sName = ts.subjectName.trim().take(120)
                    val docId = hashDocId("ts|${tName.lowercase()}|${sName.lowercase()}")
                    docId to mapOf<String, Any>(
                        "teacherName" to tName,
                        "subjectName" to sName,
                        "nip" to ts.nip.trim().take(50),
                        "localCreatedAt" to ts.createdAt.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
                    )
                }

            val attOps = snapshot.attendance
                .mapNotNull { att ->
                    val stu = studentById[att.studentId] ?: return@mapNotNull null
                    val cls = classById[att.classId] ?: return@mapNotNull null
                    val ts = tsById[att.teacherSubjectId] ?: return@mapNotNull null
                    val nisn = stu.nisn.trim().take(50)
                    val clsName = cls.name.trim().take(100)
                    val tName = ts.teacherName.trim().take(120)
                    val sName = ts.subjectName.trim().take(120)
                    val date = att.date.trim().take(20)
                    val session = att.session.trim().take(80)
                    if (nisn.isEmpty() || clsName.isEmpty() || tName.isEmpty() ||
                        sName.isEmpty() || date.isEmpty() || session.isEmpty()
                    ) return@mapNotNull null

                    val normalizedStatus = AttendanceStatus.fromNameOrCode(att.status).name
                    val docId = hashDocId(
                        "att|${nisn.lowercase()}|${clsName.lowercase()}|${tName.lowercase()}|${sName.lowercase()}|$date|${session.lowercase()}"
                    )
                    docId to mapOf<String, Any>(
                        "studentNisn" to nisn,
                        "className" to clsName,
                        "teacherName" to tName,
                        "subjectName" to sName,
                        "date" to date,
                        "session" to session,
                        "status" to normalizedStatus,
                        "note" to att.note.trim().take(300),
                        "localUpdatedAt" to att.updatedAt.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
                    )
                }.toMap()

            val gradeOps = snapshot.grades
                .mapNotNull { grd ->
                    val stu = studentById[grd.studentId] ?: return@mapNotNull null
                    val cls = classById[grd.classId] ?: return@mapNotNull null
                    val ts = tsById[grd.teacherSubjectId] ?: return@mapNotNull null
                    val nisn = stu.nisn.trim().take(50)
                    val clsName = cls.name.trim().take(100)
                    val tName = ts.teacherName.trim().take(120)
                    val sName = ts.subjectName.trim().take(120)
                    val typeName = GradeType.fromNameOrCode(grd.type).name
                    val title = grd.title.trim().take(100)
                    val date = grd.date.trim().take(20)
                    if (nisn.isEmpty() || clsName.isEmpty() || tName.isEmpty() ||
                        sName.isEmpty() || title.isEmpty() || date.isEmpty()
                    ) return@mapNotNull null

                    val clampedScore = grd.score.coerceIn(0.0, 100.0)
                    val docId = hashDocId(
                        "grd|${nisn.lowercase()}|${clsName.lowercase()}|${tName.lowercase()}|${sName.lowercase()}|$typeName|${title.lowercase()}|$date"
                    )
                    docId to mapOf<String, Any>(
                        "studentNisn" to nisn,
                        "className" to clsName,
                        "teacherName" to tName,
                        "subjectName" to sName,
                        "type" to typeName,
                        "title" to title,
                        "date" to date,
                        "score" to clampedScore,
                        "note" to grd.note.trim().take(300),
                        "localUpdatedAt" to grd.updatedAt.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
                    )
                }.toMap()

            syncSubcollection(uid, "classes", classOps)
            syncSubcollection(uid, "students", studentOps)
            syncSubcollection(uid, "teacherSubjects", tsOps)
            syncSubcollection(uid, "attendance", attOps)
            syncSubcollection(uid, "grades", gradeOps)

            val safeEmail = email.trim().ifEmpty { "user@example.com" }.take(160)
            val safeDisplay = displayName.trim().take(120)
            val safeTeacher = settings.teacherName.trim().ifEmpty { "Guru Pengampu" }.take(120)
            val safeSchool = settings.schoolName.trim().ifEmpty { "SMA Negeri 4 Semarang" }.take(160)
            val safeAddress = settings.schoolAddress.trim().take(300)
            val safeYear = DateUtils.resolveAcademicYear(settings.academicYear).take(80)
            val safeNip = settings.teacherNip.trim().take(50)
            val safePresets = SettingsDataStore.encodeAllPresetsJson(settings.gradePresets).take(2000)
            val safeTheme = settings.themeMode.name
            val safePhoto = profilePhotoBase64?.take(60_000)

            currentPath = userRef.path
            val existingProfile = userRef.get().await()
            if (!existingProfile.exists()) {
                val createProfile = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "email" to safeEmail,
                    "displayName" to safeDisplay,
                    "teacherName" to safeTeacher,
                    "schoolName" to safeSchool,
                    "schoolAddress" to safeAddress,
                    "academicYear" to safeYear,
                    "teacherNip" to safeNip,
                    "gradePresetsJson" to safePresets,
                    "themeMode" to safeTheme,
                    "classCount" to classOps.size.toLong(),
                    "studentCount" to studentOps.size.toLong(),
                    "teacherSubjectCount" to tsOps.size.toLong(),
                    "attendanceCount" to attOps.size.toLong(),
                    "gradeCount" to gradeOps.size.toLong(),
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) createProfile["profilePhotoBase64"] = safePhoto
                userRef.set(createProfile).await()
            } else {
                val updateProfile = mutableMapOf<String, Any>(
                    "email" to safeEmail,
                    "displayName" to safeDisplay,
                    "teacherName" to safeTeacher,
                    "schoolName" to safeSchool,
                    "schoolAddress" to safeAddress,
                    "academicYear" to safeYear,
                    "teacherNip" to safeNip,
                    "gradePresetsJson" to safePresets,
                    "themeMode" to safeTheme,
                    "classCount" to classOps.size.toLong(),
                    "studentCount" to studentOps.size.toLong(),
                    "teacherSubjectCount" to tsOps.size.toLong(),
                    "attendanceCount" to attOps.size.toLong(),
                    "gradeCount" to gradeOps.size.toLong(),
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) updateProfile["profilePhotoBase64"] = safePhoto
                userRef.update(updateProfile).await()
            }

            Result.success(
                CloudBackupSummary(
                    classCount = classOps.size,
                    studentCount = studentOps.size,
                    teacherSubjectCount = tsOps.size,
                    attendanceCount = attOps.size,
                    gradeCount = gradeOps.size,
                    syncedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    private suspend fun syncSubcollection(
        uid: String,
        subcollection: String,
        desiredDocs: Map<String, Map<String, Any>>
    ) {
        val colRef = userDocRef(uid).collection(subcollection)
        val existingSnap = colRef.get().await()
        val existingIds = existingSnap.documents.map { it.id }.toSet()

        val operations = mutableListOf<BatchOp>()
        // Delete stale docs not in current snapshot
        existingIds.filter { it !in desiredDocs.keys }.forEach { staleId ->
            operations.add(BatchOp.Delete(colRef.document(staleId)))
        }
        // Create new docs or update existing docs while keeping createdAt immutable
        desiredDocs.forEach { (docId, mutableFields) ->
            val docRef = colRef.document(docId)
            if (docId in existingIds) {
                val updatePayload = mutableFields.toMutableMap().apply {
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                operations.add(BatchOp.Update(docRef, updatePayload))
            } else {
                val createPayload = mutableFields.toMutableMap().apply {
                    put("userId", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                operations.add(BatchOp.Create(docRef, createPayload))
            }
        }

        operations.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { op ->
                when (op) {
                    is BatchOp.Create -> batch.set(op.ref, op.data)
                    is BatchOp.Update -> batch.update(op.ref, op.data)
                    is BatchOp.Delete -> batch.delete(op.ref)
                }
            }
            batch.commit().await()
        }
    }

    suspend fun pullBackupFromCloud(): Result<CloudRestoreResult> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = userDocRef(uid)
            path = userRef.path

            val profileSnap = userRef.get().await()
            val profile = if (profileSnap.exists()) {
                profileSnap.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            val classesSnap = userRef.collection("classes").get().await()
            val studentsSnap = userRef.collection("students").get().await()
            val tsSnap = userRef.collection("teacherSubjects").get().await()
            val attSnap = userRef.collection("attendance").get().await()
            val gradesSnap = userRef.collection("grades").get().await()

            var nextClassId = 1L
            val classNameToId = mutableMapOf<String, Long>()
            val classes = classesSnap.documents.mapNotNull { doc ->
                val name = doc.getString("name")?.trim().orEmpty()
                if (name.isEmpty()) return@mapNotNull null
                val key = name.lowercase()
                if (key in classNameToId) return@mapNotNull null
                val id = nextClassId++
                classNameToId[key] = id
                SchoolClassEntity(
                    id = id,
                    name = name,
                    gradeLevel = doc.getString("gradeLevel").orEmpty(),
                    major = doc.getString("major").orEmpty().ifEmpty { "Umum" },
                    homeroomTeacher = doc.getString("homeroomTeacher").orEmpty(),
                    createdAt = (doc.data?.get("localCreatedAt") as? Number)?.toLong()
                        ?: System.currentTimeMillis()
                )
            }

            var nextStudentId = 1L
            val nisnToStudentId = mutableMapOf<String, Long>()
            val students = studentsSnap.documents.mapNotNull { doc ->
                val nisn = doc.getString("nisn")?.trim().orEmpty()
                val fullName = doc.getString("fullName")?.trim().orEmpty()
                val clsName = doc.getString("className")?.trim().orEmpty()
                val classId = classNameToId[clsName.lowercase()] ?: return@mapNotNull null
                if (nisn.isEmpty() || fullName.isEmpty()) return@mapNotNull null
                val key = nisn.lowercase()
                if (key in nisnToStudentId) return@mapNotNull null
                val id = nextStudentId++
                nisnToStudentId[key] = id
                StudentEntity(
                    id = id,
                    nisn = nisn,
                    fullName = fullName,
                    gender = if (doc.getString("gender") == "P") "P" else "L",
                    classId = classId,
                    createdAt = (doc.data?.get("localCreatedAt") as? Number)?.toLong()
                        ?: System.currentTimeMillis()
                )
            }

            var nextTsId = 1L
            val tsKeyToId = mutableMapOf<String, Long>()
            val teacherSubjects = tsSnap.documents.mapNotNull { doc ->
                val teacherName = doc.getString("teacherName")?.trim().orEmpty()
                val subjectName = doc.getString("subjectName")?.trim().orEmpty()
                if (teacherName.isEmpty() || subjectName.isEmpty()) return@mapNotNull null
                val key = "${teacherName.lowercase()}|${subjectName.lowercase()}"
                if (key in tsKeyToId) return@mapNotNull null
                val id = nextTsId++
                tsKeyToId[key] = id
                TeacherSubjectEntity(
                    id = id,
                    teacherName = teacherName,
                    subjectName = subjectName,
                    nip = doc.getString("nip").orEmpty(),
                    createdAt = (doc.data?.get("localCreatedAt") as? Number)?.toLong()
                        ?: System.currentTimeMillis()
                )
            }

            val seenAttendanceKeys = mutableSetOf<String>()
            val attendance = attSnap.documents.mapNotNull { doc ->
                val stuNisn = doc.getString("studentNisn")?.trim().orEmpty()
                val clsName = doc.getString("className")?.trim().orEmpty()
                val tName = doc.getString("teacherName")?.trim().orEmpty()
                val sName = doc.getString("subjectName")?.trim().orEmpty()
                val date = doc.getString("date")?.trim().orEmpty()
                val session = doc.getString("session")?.trim().orEmpty()

                val studentId = nisnToStudentId[stuNisn.lowercase()] ?: return@mapNotNull null
                val classId = classNameToId[clsName.lowercase()] ?: return@mapNotNull null
                val tsId = tsKeyToId["${tName.lowercase()}|${sName.lowercase()}"] ?: return@mapNotNull null
                val uniqueKey = "$studentId|$classId|$tsId|$date|$session"
                if (!seenAttendanceKeys.add(uniqueKey)) return@mapNotNull null

                AttendanceEntity(
                    id = 0L,
                    studentId = studentId,
                    classId = classId,
                    teacherSubjectId = tsId,
                    date = date,
                    session = session,
                    status = AttendanceStatus.fromNameOrCode(doc.getString("status").orEmpty()).name,
                    note = doc.getString("note").orEmpty(),
                    updatedAt = (doc.data?.get("localUpdatedAt") as? Number)?.toLong()
                        ?: System.currentTimeMillis()
                )
            }

            val seenGradeKeys = mutableSetOf<String>()
            val grades = gradesSnap.documents.mapNotNull { doc ->
                val stuNisn = doc.getString("studentNisn")?.trim().orEmpty()
                val clsName = doc.getString("className")?.trim().orEmpty()
                val tName = doc.getString("teacherName")?.trim().orEmpty()
                val sName = doc.getString("subjectName")?.trim().orEmpty()
                val type = GradeType.fromNameOrCode(doc.getString("type").orEmpty()).name
                val title = doc.getString("title")?.trim().orEmpty()
                val date = doc.getString("date")?.trim().orEmpty()

                val studentId = nisnToStudentId[stuNisn.lowercase()] ?: return@mapNotNull null
                val classId = classNameToId[clsName.lowercase()] ?: return@mapNotNull null
                val tsId = tsKeyToId["${tName.lowercase()}|${sName.lowercase()}"] ?: return@mapNotNull null
                val uniqueKey = "$studentId|$classId|$tsId|$type|$title|$date"
                if (!seenGradeKeys.add(uniqueKey)) return@mapNotNull null

                val score = ((doc.data?.get("score") as? Number)?.toDouble() ?: 0.0).coerceIn(0.0, 100.0)
                GradeEntity(
                    id = 0L,
                    studentId = studentId,
                    classId = classId,
                    teacherSubjectId = tsId,
                    type = type,
                    title = title,
                    date = date,
                    score = score,
                    note = doc.getString("note").orEmpty(),
                    updatedAt = (doc.data?.get("localUpdatedAt") as? Number)?.toLong()
                        ?: System.currentTimeMillis()
                )
            }

            val snapshot = DatabaseSnapshot(
                classes = classes,
                students = students,
                teacherSubjects = teacherSubjects,
                attendance = attendance,
                grades = grades
            )

            Result.success(
                CloudRestoreResult(
                    snapshot = snapshot,
                    profile = profile,
                    classCount = classes.size,
                    studentCount = students.size,
                    teacherSubjectCount = teacherSubjects.size,
                    attendanceCount = attendance.size,
                    gradeCount = grades.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private sealed class BatchOp {
        data class Create(val ref: DocumentReference, val data: Map<String, Any>) : BatchOp()
        data class Update(val ref: DocumentReference, val data: Map<String, Any>) : BatchOp()
        data class Delete(val ref: DocumentReference) : BatchOp()
    }

    companion object {
        private const val BATCH_CHUNK_SIZE = 300
        private const val MAX_EPOCH_MS = 4_102_444_800_000L

        fun hashDocId(raw: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray(Charsets.UTF_8))
            return digest.take(16).joinToString("") { "%02x".format(it) }
        }
    }
}
