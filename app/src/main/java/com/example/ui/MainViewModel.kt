package com.example.ui

import android.util.Log
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.model.SecurityEvent
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.remote.AttendanceSubmissionResult
import com.example.data.remote.FudAttendanceRepository
import com.example.data.security.BleScanOutcome
import com.example.data.security.DeviceSecurityHelper
import com.example.data.security.DynamicQrToken
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: FudAttendanceRepository,
    val currentUserId: String,
    val authEmail: String,
    val authDisplayName: String,
    val deviceHelper: DeviceSecurityHelper,
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _liveQrToken = MutableStateFlow<DynamicQrToken?>(null)
    val liveQrToken: StateFlow<DynamicQrToken?> = _liveQrToken.asStateFlow()

    private val _qrSecondsRemaining = MutableStateFlow(15)
    val qrSecondsRemaining: StateFlow<Int> = _qrSecondsRemaining.asStateFlow()

    private val _selectedSessionId = MutableStateFlow<String?>(null)
    val selectedSessionId: StateFlow<String?> = _selectedSessionId.asStateFlow()

    private val _lastSubmission = MutableStateFlow<AttendanceSubmissionResult?>(null)
    val lastSubmission: StateFlow<AttendanceSubmissionResult?> = _lastSubmission.asStateFlow()

    private var qrRotationJob: Job? = null

    val deviceFingerprint: String = deviceHelper.computeDeviceFingerprintHash()
    val deviceLabel: String = deviceHelper.deviceLabel()

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error in $tag", root)
                emit(UiState.Error(root.message ?: "Unable to sync $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("userProfile")

    val departmentsState: StateFlow<UiState<List<Department>>> =
        repository.observeDepartments().toUiState("departments")

    val coursesState: StateFlow<UiState<List<Course>>> =
        repository.observeCourses().toUiState("courses")

    val classroomsState: StateFlow<UiState<List<Classroom>>> =
        repository.observeClassrooms().toUiState("classrooms")

    val studentRegistrationsState: StateFlow<UiState<List<CourseRegistration>>> =
        repository.observeStudentRegistrations(currentUserId).toUiState("registrations")

    val activeSessionsState: StateFlow<UiState<List<AttendanceSession>>> =
        repository.observeActiveSessions().toUiState("activeSessions")

    val studentRecordsState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeStudentRecords(currentUserId).toUiState("studentRecords")

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        repository.observeNotifications(currentUserId).toUiState("notifications")

    val registeredDevicesState: StateFlow<UiState<List<RegisteredDevice>>> =
        repository.observeRegisteredDevices(currentUserId).toUiState("devices")

    val lecturerSessionsState: StateFlow<UiState<List<AttendanceSession>>> =
        userProfileState.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            when (profile?.parsedRole()) {
                UserRole.ADMIN -> repository.observeAllSessionsForAdmin()
                UserRole.LECTURER -> repository.observeLecturerSessions(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiState("lecturerSessions")

    val selectedSessionRecordsState: StateFlow<UiState<List<AttendanceRecord>>> =
        selectedSessionId.flatMapLatest { sid ->
            if (sid.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                val isAdmin = (userProfileState.value as? UiState.Success)?.data?.parsedRole() == UserRole.ADMIN
                repository.observeSessionRecords(sid, currentUserId, isAdmin)
            }
        }.toUiState("sessionRecords")

    val securityEventsState: StateFlow<UiState<List<SecurityEvent>>> =
        userProfileState.flatMapLatest { state ->
            val role = (state as? UiState.Success)?.data?.parsedRole() ?: UserRole.STUDENT
            repository.observeSecurityEvents(currentUserId, role)
        }.toUiState("securityEvents")

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        userProfileState.flatMapLatest { state ->
            val role = (state as? UiState.Success)?.data?.parsedRole()
            if (role == UserRole.ADMIN) repository.observeAllUsersForAdmin() else flowOf(emptyList())
        }.toUiState("adminUsers")

    val adminAuditLogsState: StateFlow<UiState<List<AuditLog>>> =
        userProfileState.flatMapLatest { state ->
            val role = (state as? UiState.Success)?.data?.parsedRole()
            if (role == UserRole.ADMIN) repository.observeAuditLogs() else flowOf(emptyList())
        }.toUiState("auditLogs")

    val adminAllRecordsState: StateFlow<UiState<List<AttendanceRecord>>> =
        userProfileState.flatMapLatest { state ->
            val role = (state as? UiState.Success)?.data?.parsedRole()
            if (role == UserRole.ADMIN) repository.observeAllRecordsForAdmin() else flowOf(emptyList())
        }.toUiState("adminRecords")

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showMessage(message: String) {
        _toastMessage.value = message
    }

    fun selectSession(sessionId: String?) {
        _selectedSessionId.value = sessionId
    }

    fun saveProfile(
        fullName: String,
        institutionalId: String,
        role: UserRole,
        departmentCode: String,
        departmentName: String,
        academicLevel: Long,
        bindDevice: Boolean,
        isExisting: Boolean,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveUserProfile(
                fullName = fullName,
                email = authEmail,
                institutionalId = institutionalId,
                role = role,
                departmentCode = departmentCode,
                departmentName = departmentName,
                academicLevel = academicLevel,
                trustedDeviceId = if (bindDevice) deviceFingerprint else null,
                trustedDeviceLabel = if (bindDevice) deviceLabel else null,
                biometricBound = bindDevice && deviceHelper.isBiometricAvailable(),
                isExistingProfile = isExisting,
            )
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "FUD academic profile saved." },
                onFailure = { it.localizedMessage ?: "Failed to save profile." },
            )
        }
    }

    fun registerCourse(student: UserProfile, course: Course) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.registerCourse(student, course)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Registered for ${course.courseCode}." },
                onFailure = { it.localizedMessage ?: "Course registration failed." },
            )
        }
    }

    fun dropCourse(courseId: String, courseCode: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.dropCourse(courseId)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Dropped $courseCode." },
                onFailure = { it.localizedMessage ?: "Unable to drop course." },
            )
        }
    }

    fun initializeCatalog(adminProfile: UserProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.initializeCyberSecurityCatalog(adminProfile)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Cyber Security & Faculty of Computing catalog initialized." },
                onFailure = { it.localizedMessage ?: "Catalog initialization failed." },
            )
        }
    }

    fun createCourse(
        courseCode: String,
        title: String,
        departmentCode: String,
        departmentName: String,
        academicLevel: Long,
        creditUnits: Long,
        lecturerId: String,
        lecturerName: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createCourse(
                courseCode,
                title,
                departmentCode,
                departmentName,
                academicLevel,
                creditUnits,
                lecturerId,
                lecturerName,
            )
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Course $courseCode created." },
                onFailure = { it.localizedMessage ?: "Failed to create course." },
            )
        }
    }

    fun assignUserRole(targetUid: String, newRole: UserRole) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.assignUserRole(targetUid, newRole)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "User role updated to ${newRole.name}." },
                onFailure = { it.localizedMessage ?: "Role update failed." },
            )
        }
    }

    fun startSessionAndRotateQr(
        lecturer: UserProfile,
        course: Course,
        classroom: Classroom,
        topic: String,
        durationMinutes: Long,
        rotationSeconds: Long,
        requireBle: Boolean,
        requireBiometric: Boolean,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.startAttendanceSession(
                lecturer = lecturer,
                course = course,
                classroom = classroom,
                topic = topic,
                durationMinutes = durationMinutes,
                rotationSeconds = rotationSeconds,
                requireBle = requireBle,
                requireBiometric = requireBiometric,
            )
            _isBusy.value = false
            res.onSuccess { (session, firstToken) ->
                _selectedSessionId.value = session.id
                _liveQrToken.value = firstToken
                startQrRotationLoop(session)
                _toastMessage.value = "Live session opened for ${course.courseCode}."
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to start session."
            }
        }
    }

    fun resumeQrProjection(session: AttendanceSession) {
        _selectedSessionId.value = session.id
        startQrRotationLoop(session)
    }

    private fun startQrRotationLoop(session: AttendanceSession) {
        qrRotationJob?.cancel()
        val interval = session.qrRotationSeconds.coerceIn(10L, 60L).toInt()
        qrRotationJob = viewModelScope.launch {
            while (isActive) {
                repository.rotateSessionQrToken(session)
                    .onSuccess { _liveQrToken.value = it }
                for (sec in interval downTo 1) {
                    _qrSecondsRemaining.value = sec
                    delay(1000L)
                }
            }
        }
    }

    fun closeSession(sessionId: String) {
        qrRotationJob?.cancel()
        _liveQrToken.value = null
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.closeAttendanceSession(sessionId)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Attendance session closed." },
                onFailure = { it.localizedMessage ?: "Failed to close session." },
            )
        }
    }

    fun verifyAndSubmitAttendance(
        activity: FragmentActivity,
        student: UserProfile,
        session: AttendanceSession,
        scannedRawToken: String,
        devSimulateBle: Boolean,
    ) {
        val runSubmission: (Boolean) -> Unit = { biometricPassed ->
            viewModelScope.launch {
                _isBusy.value = true
                val bleOutcome: BleScanOutcome = if (session.requireBle) {
                    deviceHelper.scanForClassroomBeacon(
                        expectedUuid = session.beaconUuid,
                        expectedMajor = session.beaconMajor.toInt(),
                        expectedMinor = session.beaconMinor.toInt(),
                        expectedRssiMin = session.expectedRssiMin.toInt(),
                        devSimulationEnabled = devSimulateBle,
                    )
                } else {
                    BleScanOutcome(
                        detected = false,
                        rssi = -120,
                        confidence = com.example.data.model.BleConfidence.NONE,
                        diagnosticNote = "BLE not required for this session.",
                    )
                }

                val res = repository.submitAttendance(
                    student = student,
                    session = session,
                    scannedRawToken = scannedRawToken,
                    deviceFingerprint = deviceFingerprint,
                    biometricVerified = biometricPassed,
                    bleOutcome = bleOutcome,
                )
                _isBusy.value = false
                res.onSuccess { submission ->
                    _lastSubmission.value = submission
                    _toastMessage.value = submission.message
                }.onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Attendance verification failed."
                }
            }
        }

        if (session.requireBiometric && deviceHelper.isBiometricAvailable()) {
            deviceHelper.authenticateDevice(
                activity = activity,
                title = "FUD Device Verification",
                subtitle = "Confirm device possession for ${session.courseCode}",
                onSuccess = { runSubmission(true) },
                onError = { err ->
                    _toastMessage.value = "Biometric prompt failed ($err); submitting flagged check."
                    runSubmission(false)
                },
            )
        } else {
            runSubmission(false)
        }
    }

    fun reviewRecord(recordId: String, decision: AttendanceStatus, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.reviewAttendanceRecord(recordId, decision, note)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Attendance record updated to ${decision.name}." },
                onFailure = { it.localizedMessage ?: "Review update failed." },
            )
        }
    }

    fun resolveSecurityEvent(eventId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resolveSecurityEvent(eventId)
            _isBusy.value = false
            _toastMessage.value = res.fold(
                onSuccess = { "Security incident marked resolved." },
                onFailure = { it.localizedMessage ?: "Failed to resolve incident." },
            )
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        qrRotationJob?.cancel()
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
