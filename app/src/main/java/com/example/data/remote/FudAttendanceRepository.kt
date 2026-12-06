package com.example.data.remote

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLog
import com.example.data.model.Classroom
import com.example.data.model.Course
import com.example.data.model.CourseRegistration
import com.example.data.model.Department
import com.example.data.model.NotificationItem
import com.example.data.model.RegisteredDevice
import com.example.data.model.RiskLevel
import com.example.data.model.SecurityEvent
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.security.BleScanOutcome
import com.example.data.security.DynamicQrToken
import com.example.data.security.QrCryptoEngine
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

data class AttendanceSubmissionResult(
    val status: AttendanceStatus,
    val riskLevel: RiskLevel,
    val riskScore: Int,
    val message: String,
)

class FudAttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun <T> safeSnapshotsFlow(
        path: String,
        uid: String,
        upstream: Flow<T>,
    ): Flow<T> = upstream.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw firestoreError ?: error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile listener." }
        val path = "users/$userId"
        emitAll(
            safeSnapshotsFlow(
                path = path,
                uid = uid,
                upstream = db.collection("users").document(userId).snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                },
            ),
        )
    }

    fun observeDepartments(): Flow<List<Department>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "departments",
                uid = uid,
                upstream = db.collection("departments")
                    .whereEqualTo("active", true)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Department::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.code }
                    },
            ),
        )
    }

    fun observeCourses(): Flow<List<Course>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "courses",
                uid = uid,
                upstream = db.collection("courses")
                    .whereEqualTo("active", true)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Course::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.courseCode }
                    },
            ),
        )
    }

    fun observeClassrooms(): Flow<List<Classroom>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "classrooms",
                uid = uid,
                upstream = db.collection("classrooms")
                    .whereEqualTo("active", true)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Classroom::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.code }
                    },
            ),
        )
    }

    fun observeStudentRegistrations(studentId: String): Flow<List<CourseRegistration>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "course_registrations",
                uid = uid,
                upstream = db.collection("course_registrations")
                    .whereEqualTo("studentId", studentId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(CourseRegistration::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.courseCode }
                    },
            ),
        )
    }

    fun observeActiveSessions(): Flow<List<AttendanceSession>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "attendance_sessions",
                uid = uid,
                upstream = db.collection("attendance_sessions")
                    .whereEqualTo("status", "ACTIVE")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AttendanceSession::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeLecturerSessions(lecturerId: String): Flow<List<AttendanceSession>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "attendance_sessions",
                uid = uid,
                upstream = db.collection("attendance_sessions")
                    .whereEqualTo("lecturerId", lecturerId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AttendanceSession::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeAllSessionsForAdmin(): Flow<List<AttendanceSession>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "attendance_sessions",
                uid = uid,
                upstream = db.collection("attendance_sessions")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AttendanceSession::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeSessionRecords(sessionId: String, lecturerId: String, isAdmin: Boolean): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("attendance_records").whereEqualTo("sessionId", sessionId)
        } else {
            db.collection("attendance_records")
                .whereEqualTo("sessionId", sessionId)
                .whereEqualTo("lecturerId", lecturerId)
        }
        emitAll(
            safeSnapshotsFlow(
                path = "attendance_records",
                uid = uid,
                upstream = query.snapshots().map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                },
            ),
        )
    }

    fun observeStudentRecords(studentId: String): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "attendance_records",
                uid = uid,
                upstream = db.collection("attendance_records")
                    .whereEqualTo("studentId", studentId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AttendanceRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeAllRecordsForAdmin(): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "attendance_records",
                uid = uid,
                upstream = db.collection("attendance_records")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AttendanceRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeSecurityEvents(userId: String, role: UserRole): Flow<List<SecurityEvent>> = flow {
        val uid = requireUserId()
        val query: Query = when (role) {
            UserRole.ADMIN -> db.collection("security_events")
            UserRole.LECTURER -> db.collection("security_events").whereEqualTo("lecturerId", userId)
            UserRole.STUDENT -> db.collection("security_events").whereEqualTo("actorId", userId)
        }
        emitAll(
            safeSnapshotsFlow(
                path = "security_events",
                uid = uid,
                upstream = query.snapshots().map { snap ->
                    snap.toObjects(SecurityEvent::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                },
            ),
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "audit_logs",
                uid = uid,
                upstream = db.collection("audit_logs")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeRegisteredDevices(userId: String): Flow<List<RegisteredDevice>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "registered_devices",
                uid = uid,
                upstream = db.collection("registered_devices")
                    .whereEqualTo("userId", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(RegisteredDevice::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "notifications",
                uid = uid,
                upstream = db.collection("notifications")
                    .whereEqualTo("recipientId", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(NotificationItem::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
            ),
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            safeSnapshotsFlow(
                path = "users",
                uid = uid,
                upstream = db.collection("users")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.fullName }
                    },
            ),
        )
    }

    // --- MUTATIONS ---

    suspend fun saveUserProfile(
        fullName: String,
        email: String,
        institutionalId: String,
        role: UserRole,
        departmentCode: String,
        departmentName: String,
        academicLevel: Long,
        trustedDeviceId: String?,
        trustedDeviceLabel: String?,
        biometricBound: Boolean,
        isExistingProfile: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val safeName = fullName.trim().take(120)
            val safeId = institutionalId.trim().uppercase().take(40)
            require(safeName.length >= 2) { "Full name must be at least 2 characters." }
            require(safeId.length >= 3) { "Matriculation or Staff ID must be at least 3 characters." }

            val docRef = db.collection("users").document(uid)
            if (isExistingProfile) {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to safeName,
                    "institutionalId" to safeId,
                    "departmentCode" to departmentCode,
                    "departmentName" to departmentName,
                    "academicLevel" to academicLevel,
                    "biometricBound" to biometricBound,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!trustedDeviceId.isNullOrBlank()) updates["trustedDeviceId"] = trustedDeviceId
                if (!trustedDeviceLabel.isNullOrBlank()) updates["trustedDeviceLabel"] = trustedDeviceLabel
                docRef.update(updates).await()
            } else {
                val safeEmail = email.trim().ifBlank { "member@fud.edu.ng" }.take(180)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("fullName", safeName)
                    put("email", safeEmail)
                    put("institutionalId", safeId)
                    put("role", role.name)
                    put("facultyCode", "FCP")
                    put("facultyName", "Faculty of Computing")
                    put("departmentCode", departmentCode)
                    put("departmentName", departmentName)
                    put("academicLevel", academicLevel)
                    put("academicSession", "2026/2027")
                    put("semester", "FIRST")
                    trustedDeviceId?.takeIf { it.isNotBlank() }?.let { put("trustedDeviceId", it) }
                    trustedDeviceLabel?.takeIf { it.isNotBlank() }?.let { put("trustedDeviceLabel", it) }
                    put("biometricBound", biometricBound)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }

            if (!trustedDeviceId.isNullOrBlank() && !trustedDeviceLabel.isNullOrBlank()) {
                registerTrustedDevice(trustedDeviceId, trustedDeviceLabel, biometricBound)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun registerTrustedDevice(
        fingerprintHash: String,
        deviceLabel: String,
        biometricCapable: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "${uid}_${fingerprintHash.take(16)}"
        val path = "registered_devices/$docId"
        return try {
            val existingDevices = db.collection("registered_devices")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            val alreadyExists = existingDevices.documents.any { it.id == docId }
            if (alreadyExists) {
                db.collection("registered_devices").document(docId).update(
                    mapOf(
                        "deviceLabel" to deviceLabel.take(120),
                        "biometricCapable" to biometricCapable,
                        "trusted" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                db.collection("registered_devices").document(docId).set(
                    mapOf(
                        "userId" to uid,
                        "fingerprintHash" to fingerprintHash,
                        "deviceLabel" to deviceLabel.take(120),
                        "platform" to "Android",
                        "biometricCapable" to biometricCapable,
                        "trusted" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun registerCourse(student: UserProfile, course: Course): Result<Unit> {
        val uid = requireUserId()
        val regId = "${uid}_${course.id}"
        val path = "course_registrations/$regId"
        return try {
            db.collection("course_registrations").document(regId).set(
                mapOf(
                    "studentId" to uid,
                    "studentMatric" to student.institutionalId,
                    "studentName" to student.fullName,
                    "courseId" to course.id,
                    "courseCode" to course.courseCode,
                    "courseTitle" to course.title,
                    "departmentCode" to course.departmentCode,
                    "lecturerId" to course.lecturerId,
                    "semester" to course.semester,
                    "academicSession" to student.academicSession,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun dropCourse(courseId: String): Result<Unit> {
        val uid = requireUserId()
        val regId = "${uid}_$courseId"
        val path = "course_registrations/$regId"
        return try {
            db.collection("course_registrations").document(regId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun initializeCyberSecurityCatalog(adminProfile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        return try {
            val batch = db.batch()
            val depts = listOf(
                Triple("dept_cyb", "CYB", "Department of Cyber Security") to "Dr. A. Suleiman",
                Triple("dept_csc", "CSC", "Department of Computer Science") to "Dr. M. Ibrahim",
                Triple("dept_swe", "SWE", "Department of Software Engineering") to "Dr. H. Yusuf",
                Triple("dept_ift", "IFT", "Department of Information Technology") to "Dr. Z. Abdullahi",
            )
            depts.forEach { (idCodeName, hod) ->
                val (id, code, name) = idCodeName
                batch.set(
                    db.collection("departments").document(id),
                    mapOf(
                        "code" to code,
                        "name" to name,
                        "facultyCode" to "FCP",
                        "facultyName" to "Faculty of Computing",
                        "hodName" to hod,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            val classrooms = listOf(
                listOf("fcp_cyb_lab1", "FCP-CYB-LAB1", "Cyber Security Forensics Lab 1", "Faculty of Computing", 120L, 1),
                listOf("fcp_lt_a", "FCP-LT-A", "Computing Lecture Theatre A", "Faculty of Computing", 250L, 2),
            )
            classrooms.forEach { room ->
                batch.set(
                    db.collection("classrooms").document(room[0] as String),
                    mapOf(
                        "code" to room[1],
                        "name" to room[2],
                        "building" to room[3],
                        "capacity" to room[4],
                        "beaconUuid" to "e2c56db5-dffb-48d2-b060-d0f5a71096e0",
                        "beaconMajor" to 101L,
                        "beaconMinor" to (room[5] as Int).toLong(),
                        "expectedRssiMin" to -88L,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            val courses = listOf(
                Triple("cyb_301", "CYB 301", "Network & Systems Security") to 300L,
                Triple("cyb_305", "CYB 305", "Applied Cryptography & PKI") to 300L,
                Triple("cyb_403", "CYB 403", "Digital Forensics & Incident Response") to 400L,
            )
            courses.forEach { (idCodeTitle, level) ->
                val (id, code, title) = idCodeTitle
                batch.set(
                    db.collection("courses").document(id),
                    mapOf(
                        "courseCode" to code,
                        "title" to title,
                        "departmentCode" to "CYB",
                        "departmentName" to "Department of Cyber Security",
                        "academicLevel" to level,
                        "creditUnits" to 3L,
                        "semester" to "FIRST",
                        "lecturerId" to uid,
                        "lecturerName" to adminProfile.fullName,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()
            appendAuditLog(
                actorId = uid,
                actorRole = adminProfile.role,
                action = "INITIALIZE_CYB_CATALOG",
                targetEntity = "departments",
                targetId = "dept_cyb",
                outcome = "SUCCESS",
                deviceIdentifier = adminProfile.trustedDeviceId?.takeIf { it.length >= 4 } ?: "admin-console",
                details = "Bootstrapped Faculty of Computing departments, CYB courses, and BLE classrooms.",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "departments/courses/classrooms")
            Result.failure(e)
        }
    }

    suspend fun createCourse(
        courseCode: String,
        title: String,
        departmentCode: String,
        departmentName: String,
        academicLevel: Long,
        creditUnits: Long,
        lecturerId: String,
        lecturerName: String,
    ): Result<Unit> {
        val uid = requireUserId()
        val id = courseCode.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val path = "courses/$id"
        return try {
            db.collection("courses").document(id).set(
                mapOf(
                    "courseCode" to courseCode.trim().uppercase(),
                    "title" to title.trim(),
                    "departmentCode" to departmentCode,
                    "departmentName" to departmentName,
                    "academicLevel" to academicLevel,
                    "creditUnits" to creditUnits,
                    "semester" to "FIRST",
                    "lecturerId" to lecturerId.ifBlank { uid },
                    "lecturerName" to lecturerName,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignUserRole(targetUid: String, newRole: UserRole): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$targetUid"
        return try {
            db.collection("users").document(targetUid).update(
                mapOf(
                    "role" to newRole.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            if (newRole == UserRole.ADMIN) {
                val targetSnap = db.collection("users").document(targetUid).get().await()
                val email = targetSnap.getString("email") ?: ""
                db.collection("admins").document(targetUid).set(
                    mapOf(
                        "uid" to targetUid,
                        "email" to email,
                        "assignedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            appendAuditLog(
                actorId = uid,
                actorRole = "ADMIN",
                action = "ASSIGN_USER_ROLE",
                targetEntity = "users",
                targetId = targetUid,
                outcome = "SUCCESS",
                deviceIdentifier = "admin-portal",
                details = "Updated user role to ${newRole.name}.",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startAttendanceSession(
        lecturer: UserProfile,
        course: Course,
        classroom: Classroom,
        topic: String,
        durationMinutes: Long,
        rotationSeconds: Long,
        requireBle: Boolean,
        requireBiometric: Boolean,
    ): Result<Pair<AttendanceSession, DynamicQrToken>> {
        val uid = requireUserId()
        val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "attendance_sessions/$sessionId"
        return try {
            val salt = QrCryptoEngine.generateRandomSalt()
            val firstToken = QrCryptoEngine.generateDynamicToken(sessionId, salt, rotationSeconds)
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + durationMinutes * 60_000L))

            val sessionData = mapOf(
                "courseId" to course.id,
                "courseCode" to course.courseCode,
                "courseTitle" to course.title,
                "departmentCode" to course.departmentCode,
                "lecturerId" to uid,
                "lecturerName" to lecturer.fullName,
                "classroomId" to classroom.id,
                "classroomCode" to classroom.code,
                "classroomName" to classroom.name,
                "beaconUuid" to classroom.beaconUuid,
                "beaconMajor" to classroom.beaconMajor,
                "beaconMinor" to classroom.beaconMinor,
                "expectedRssiMin" to classroom.expectedRssiMin,
                "topic" to topic.trim(),
                "activeTokenHash" to firstToken.tokenHash,
                "previousTokenHash" to "",
                "currentEpoch" to firstToken.epoch,
                "qrRotationSeconds" to rotationSeconds,
                "requireBle" to requireBle,
                "requireBiometric" to requireBiometric,
                "status" to "ACTIVE",
                "verifiedCount" to 0L,
                "flaggedCount" to 0L,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val secretData = mapOf(
                "lecturerId" to uid,
                "sessionSalt" to salt,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(db.collection("attendance_sessions").document(sessionId), sessionData)
            batch.set(
                db.collection("attendance_sessions").document(sessionId)
                    .collection("secrets").document("qr"),
                secretData,
            )
            batch.commit().await()

            val createdSnap = db.collection("attendance_sessions").document(sessionId).get().await()
            val session = createdSnap.toObject(AttendanceSession::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: AttendanceSession(id = sessionId, courseCode = course.courseCode, topic = topic)

            appendAuditLog(
                actorId = uid,
                actorRole = lecturer.role,
                action = "START_ATTENDANCE_SESSION",
                targetEntity = "attendance_sessions",
                targetId = sessionId,
                outcome = "SUCCESS",
                deviceIdentifier = lecturer.trustedDeviceId ?: "lecturer-device",
                details = "Opened ${course.courseCode} in ${classroom.code}.",
            )
            Result.success(session to firstToken)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun rotateSessionQrToken(session: AttendanceSession): Result<DynamicQrToken> {
        val path = "attendance_sessions/${session.id}"
        return try {
            val secretSnap = db.collection("attendance_sessions").document(session.id)
                .collection("secrets").document("qr").get().await()
            val salt = secretSnap.getString("sessionSalt")
                ?: error("Session cryptographic salt unavailable.")
            val nextToken = QrCryptoEngine.generateDynamicToken(
                sessionId = session.id,
                sessionSalt = salt,
                rotationSeconds = session.qrRotationSeconds,
            )
            db.collection("attendance_sessions").document(session.id).update(
                mapOf(
                    "previousTokenHash" to session.activeTokenHash,
                    "activeTokenHash" to nextToken.tokenHash,
                    "currentEpoch" to nextToken.epoch,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(nextToken)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun closeAttendanceSession(sessionId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "attendance_sessions/$sessionId"
        return try {
            db.collection("attendance_sessions").document(sessionId).update(
                mapOf(
                    "status" to "CLOSED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            appendAuditLog(
                actorId = uid,
                actorRole = "LECTURER",
                action = "CLOSE_ATTENDANCE_SESSION",
                targetEntity = "attendance_sessions",
                targetId = sessionId,
                outcome = "SUCCESS",
                deviceIdentifier = "lecturer-device",
                details = "Closed attendance session $sessionId.",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitAttendance(
        student: UserProfile,
        session: AttendanceSession,
        scannedRawToken: String,
        deviceFingerprint: String,
        biometricVerified: Boolean,
        bleOutcome: BleScanOutcome,
    ): Result<AttendanceSubmissionResult> {
        val uid = requireUserId()
        val recordId = "${session.id}_$uid"
        val path = "attendance_records/$recordId"

        return try {
            // 0. Prevent duplicate submission for the same session (uses owner-scoped list query)
            val priorRecords = db.collection("attendance_records")
                .whereEqualTo("studentId", uid)
                .get()
                .await()
            if (priorRecords.documents.any { it.id == recordId }) {
                return Result.success(
                    AttendanceSubmissionResult(
                        status = AttendanceStatus.VERIFIED,
                        riskLevel = RiskLevel.LOW,
                        riskScore = 0,
                        message = "Attendance already recorded for ${session.courseCode} in this session.",
                    ),
                )
            }

            // 1. Check session validity
            val liveSessionSnap = db.collection("attendance_sessions").document(session.id).get().await()
            val liveSession = liveSessionSnap.toObject(
                AttendanceSession::class.java,
                ServerTimestampBehavior.ESTIMATE,
            ) ?: error("Attendance session no longer exists.")

            val now = Date()
            if (liveSession.status != "ACTIVE" || (liveSession.expiresAt != null && liveSession.expiresAt.toDate().before(now))) {
                logSecurityEvent(
                    actorId = uid,
                    actorLabel = "${student.fullName} (${student.institutionalId})",
                    sessionId = liveSession.id,
                    lecturerId = liveSession.lecturerId,
                    eventType = "EXPIRED_SESSION_ATTEMPT",
                    riskLevel = RiskLevel.MEDIUM,
                    signalSummary = "Attendance attempted after session expiry for ${liveSession.courseCode}.",
                    deviceFingerprint = deviceFingerprint,
                )
                return Result.success(
                    AttendanceSubmissionResult(
                        status = AttendanceStatus.SESSION_EXPIRED,
                        riskLevel = RiskLevel.MEDIUM,
                        riskScore = 40,
                        message = "Session expired before verification completed.",
                    ),
                )
            }

            // 2. Parse QR & check cryptographic commitment against active/previous hash
            val parsed = QrCryptoEngine.parseToken(scannedRawToken).getOrElse {
                logSecurityEvent(
                    actorId = uid,
                    actorLabel = "${student.fullName} (${student.institutionalId})",
                    sessionId = liveSession.id,
                    lecturerId = liveSession.lecturerId,
                    eventType = "MALFORMED_QR_SUBMISSION",
                    riskLevel = RiskLevel.HIGH,
                    signalSummary = "Submitted invalid QR token format for ${liveSession.courseCode}.",
                    deviceFingerprint = deviceFingerprint,
                )
                return Result.failure(it)
            }

            val nowSec = System.currentTimeMillis() / 1000L
            val tokenMatched = parsed.sessionId == liveSession.id &&
                parsed.expiresAtEpochSec >= nowSec &&
                (parsed.tokenHash == liveSession.activeTokenHash || parsed.tokenHash == liveSession.previousTokenHash)

            if (!tokenMatched) {
                logSecurityEvent(
                    actorId = uid,
                    actorLabel = "${student.fullName} (${student.institutionalId})",
                    sessionId = liveSession.id,
                    lecturerId = liveSession.lecturerId,
                    eventType = "EXPIRED_OR_REPLAYED_QR",
                    riskLevel = RiskLevel.HIGH,
                    signalSummary = "QR token expired or did not match active projector epoch for ${liveSession.courseCode}.",
                    deviceFingerprint = deviceFingerprint,
                )
                return Result.failure(
                    IllegalStateException("Dynamic QR token expired or mismatched. Scan the live QR code again."),
                )
            }

            // 3. Anti-Proxy Risk Scoring Engine
            var riskScore = 0
            val signals = mutableListOf<String>()

            if (!student.trustedDeviceId.isNullOrBlank() && student.trustedDeviceId != deviceFingerprint) {
                riskScore += 35
                signals += "Device mismatch vs registered primary device"
            }
            if (liveSession.requireBiometric && !biometricVerified) {
                riskScore += 35
                signals += "Device biometric check incomplete"
            }
            if (liveSession.requireBle && !bleOutcome.detected) {
                riskScore += 30
                signals += bleOutcome.diagnosticNote
            }

            val cappedScore = riskScore.coerceIn(0, 100)
            val riskLevel = when {
                cappedScore >= 60 -> RiskLevel.HIGH
                cappedScore >= 25 -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            }
            val finalStatus = when (riskLevel) {
                RiskLevel.LOW -> AttendanceStatus.VERIFIED
                RiskLevel.MEDIUM -> AttendanceStatus.UNDER_REVIEW
                RiskLevel.HIGH -> AttendanceStatus.REJECTED
            }

            val method = buildList {
                add("QR")
                if (biometricVerified) add("BIOMETRIC")
                if (bleOutcome.detected) add("BLE")
            }.joinToString("+")

            val recordPayload = mapOf(
                "sessionId" to liveSession.id,
                "studentId" to uid,
                "studentName" to student.fullName,
                "studentMatric" to student.institutionalId,
                "courseId" to liveSession.courseId,
                "courseCode" to liveSession.courseCode,
                "lecturerId" to liveSession.lecturerId,
                "classroomCode" to liveSession.classroomCode,
                "tokenHash" to parsed.tokenHash,
                "tokenNonce" to parsed.nonce,
                "deviceFingerprint" to deviceFingerprint,
                "verificationMethod" to method,
                "status" to finalStatus.name,
                "riskLevel" to riskLevel.name,
                "riskScore" to cappedScore.toLong(),
                "bleDetected" to bleOutcome.detected,
                "bleRssi" to bleOutcome.rssi.coerceIn(-120, 0).toLong(),
                "bleConfidence" to bleOutcome.confidence.name,
                "biometricVerified" to biometricVerified,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            db.collection("attendance_records").document(recordId).set(recordPayload).await()

            val counterField = if (finalStatus == AttendanceStatus.VERIFIED) "verifiedCount" else "flaggedCount"
            db.collection("attendance_sessions").document(liveSession.id).update(
                mapOf(
                    counterField to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()

            if (riskLevel != RiskLevel.LOW) {
                logSecurityEvent(
                    actorId = uid,
                    actorLabel = "${student.fullName} (${student.institutionalId})",
                    sessionId = liveSession.id,
                    lecturerId = liveSession.lecturerId,
                    eventType = "ANTI_PROXY_FLAG_${riskLevel.name}",
                    riskLevel = riskLevel,
                    signalSummary = signals.joinToString(" • ").ifBlank { "Incomplete verification signals." },
                    deviceFingerprint = deviceFingerprint,
                )
            }

            appendAuditLog(
                actorId = uid,
                actorRole = student.role,
                action = "SUBMIT_ATTENDANCE",
                targetEntity = "attendance_records",
                targetId = recordId,
                outcome = if (finalStatus == AttendanceStatus.VERIFIED) "SUCCESS" else "FLAGGED",
                deviceIdentifier = deviceFingerprint,
                details = "${liveSession.courseCode}: ${finalStatus.name} (${riskLevel.name}, score=$cappedScore)",
            )

            sendNotification(
                recipientId = uid,
                category = "ATTENDANCE_RECEIPT",
                title = "${liveSession.courseCode}: ${finalStatus.name.replace('_', ' ')}",
                message = if (finalStatus == AttendanceStatus.VERIFIED) {
                    "Verified in ${liveSession.classroomCode} via $method."
                } else {
                    "Flagged for review (${signals.joinToString("; ")})."
                },
                severity = if (finalStatus == AttendanceStatus.VERIFIED) "INFO" else "WARNING",
            )

            Result.success(
                AttendanceSubmissionResult(
                    status = finalStatus,
                    riskLevel = riskLevel,
                    riskScore = cappedScore,
                    message = if (finalStatus == AttendanceStatus.VERIFIED) {
                        "Attendance verified in ${liveSession.classroomCode}."
                    } else {
                        "Submitted with ${riskLevel.name} risk (${signals.joinToString("; ")})."
                    },
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewAttendanceRecord(
        recordId: String,
        decision: AttendanceStatus,
        note: String,
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "attendance_records/$recordId"
        return try {
            val newRisk = if (decision == AttendanceStatus.VERIFIED) RiskLevel.LOW else RiskLevel.HIGH
            db.collection("attendance_records").document(recordId).update(
                mapOf(
                    "status" to decision.name,
                    "riskLevel" to newRisk.name,
                    "reviewedBy" to uid,
                    "reviewNote" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            appendAuditLog(
                actorId = uid,
                actorRole = "LECTURER",
                action = "REVIEW_ATTENDANCE_RECORD",
                targetEntity = "attendance_records",
                targetId = recordId,
                outcome = "SUCCESS",
                deviceIdentifier = "lecturer-console",
                details = "Set status=${decision.name}: $note",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveSecurityEvent(eventId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "security_events/$eventId"
        return try {
            db.collection("security_events").document(eventId).update(
                mapOf(
                    "resolved" to true,
                    "resolvedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            appendAuditLog(
                actorId = uid,
                actorRole = "ADMIN",
                action = "RESOLVE_SECURITY_EVENT",
                targetEntity = "security_events",
                targetId = eventId,
                outcome = "SUCCESS",
                deviceIdentifier = "admin-console",
                details = "Marked security incident $eventId resolved.",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val path = "notifications/$notifId"
        return try {
            db.collection("notifications").document(notifId).update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun logSecurityEvent(
        actorId: String,
        actorLabel: String,
        sessionId: String?,
        lecturerId: String?,
        eventType: String,
        riskLevel: RiskLevel,
        signalSummary: String,
        deviceFingerprint: String,
    ) {
        val eventId = "sec_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = buildMap<String, Any> {
            put("actorId", actorId)
            put("actorLabel", actorLabel.take(120))
            sessionId?.let { put("sessionId", it) }
            lecturerId?.let { put("lecturerId", it) }
            put("eventType", eventType.take(64))
            put("riskLevel", riskLevel.name)
            put("signalSummary", signalSummary.take(500))
            put("deviceFingerprint", deviceFingerprint.take(128))
            put("resolved", false)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        db.collection("security_events").document(eventId).set(payload).await()
    }

    private suspend fun appendAuditLog(
        actorId: String,
        actorRole: String,
        action: String,
        targetEntity: String,
        targetId: String,
        outcome: String,
        deviceIdentifier: String,
        details: String,
    ) {
        val logId = "aud_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val prevHash = QrCryptoEngine.sha256Hex("FUD_CHAIN:$actorId:$targetId")
        val entryHash = QrCryptoEngine.sha256Hex("$prevHash|$actorId|$action|$targetEntity|$targetId|$outcome|$details")
        db.collection("audit_logs").document(logId).set(
            mapOf(
                "actorId" to actorId,
                "actorRole" to actorRole.take(32),
                "action" to action.take(80),
                "targetEntity" to targetEntity.take(80),
                "targetId" to targetId.take(128),
                "outcome" to outcome,
                "deviceIdentifier" to deviceIdentifier.take(128),
                "details" to details.take(500),
                "prevHash" to prevHash,
                "entryHash" to entryHash,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    private suspend fun sendNotification(
        recipientId: String,
        category: String,
        title: String,
        message: String,
        severity: String,
    ) {
        val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        db.collection("notifications").document(notifId).set(
            mapOf(
                "recipientId" to recipientId,
                "category" to category,
                "title" to title.take(140),
                "message" to message.take(500),
                "severity" to severity,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }
}
