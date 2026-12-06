package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    STUDENT,
    LECTURER,
    ADMIN;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

enum class AttendanceStatus {
    VERIFIED,
    PENDING_VERIFICATION,
    UNDER_REVIEW,
    REJECTED,
    SESSION_EXPIRED;

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_VERIFICATION
    }
}

enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH;

    companion object {
        fun fromRaw(raw: String?): RiskLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class BleConfidence {
    HIGH,
    MODERATE,
    NONE,
    SIMULATED_DEV;

    companion object {
        fun fromRaw(raw: String?): BleConfidence =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class SessionStatus {
    ACTIVE,
    CLOSED,
    EXPIRED;

    companion object {
        fun fromRaw(raw: String?): SessionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CLOSED
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val institutionalId: String = "",
    val role: String = "STUDENT",
    val facultyCode: String = "FCP",
    val facultyName: String = "Faculty of Computing",
    val departmentCode: String = "CYB",
    val departmentName: String = "Department of Cyber Security",
    val academicLevel: Long = 300L,
    val academicSession: String = "2026/2027",
    val semester: String = "FIRST",
    val trustedDeviceId: String? = null,
    val trustedDeviceLabel: String? = null,
    val biometricBound: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedRole(): UserRole = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val code: String = "",
    val name: String = "",
    val facultyCode: String = "FCP",
    val facultyName: String = "Faculty of Computing",
    val hodName: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val courseCode: String = "",
    val title: String = "",
    val departmentCode: String = "CYB",
    val departmentName: String = "Department of Cyber Security",
    val academicLevel: Long = 300L,
    val creditUnits: Long = 3L,
    val semester: String = "FIRST",
    val lecturerId: String = "",
    val lecturerName: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CourseRegistration(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentMatric: String = "",
    val studentName: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val courseTitle: String = "",
    val departmentCode: String = "CYB",
    val lecturerId: String = "",
    val semester: String = "FIRST",
    val academicSession: String = "2026/2027",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Classroom(
    @DocumentId val id: String = "",
    val code: String = "",
    val name: String = "",
    val building: String = "",
    val capacity: Long = 100L,
    val beaconUuid: String = "",
    val beaconMajor: Long = 101L,
    val beaconMinor: Long = 1L,
    val expectedRssiMin: Long = -88L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AttendanceSession(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val courseTitle: String = "",
    val departmentCode: String = "CYB",
    val lecturerId: String = "",
    val lecturerName: String = "",
    val classroomId: String = "",
    val classroomCode: String = "",
    val classroomName: String = "",
    val beaconUuid: String = "",
    val beaconMajor: Long = 101L,
    val beaconMinor: Long = 1L,
    val expectedRssiMin: Long = -88L,
    val topic: String = "",
    val activeTokenHash: String = "",
    val previousTokenHash: String = "",
    val currentEpoch: Long = 0L,
    val qrRotationSeconds: Long = 15L,
    val requireBle: Boolean = true,
    val requireBiometric: Boolean = true,
    val status: String = "ACTIVE",
    val verifiedCount: Long = 0L,
    val flaggedCount: Long = 0L,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): SessionStatus = SessionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentMatric: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val lecturerId: String = "",
    val classroomCode: String = "",
    val tokenHash: String = "",
    val tokenNonce: String = "",
    val deviceFingerprint: String = "",
    val verificationMethod: String = "",
    val status: String = "PENDING_VERIFICATION",
    val riskLevel: String = "LOW",
    val riskScore: Long = 0L,
    val bleDetected: Boolean = false,
    val bleRssi: Long = -120L,
    val bleConfidence: String = "NONE",
    val biometricVerified: Boolean = false,
    val reviewedBy: String? = null,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): AttendanceStatus = AttendanceStatus.fromRaw(status)
    fun parsedRisk(): RiskLevel = RiskLevel.fromRaw(riskLevel)
    fun parsedBleConfidence(): BleConfidence = BleConfidence.fromRaw(bleConfidence)
}

@Keep
@IgnoreExtraProperties
data class RegisteredDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fingerprintHash: String = "",
    val deviceLabel: String = "",
    val platform: String = "Android",
    val biometricCapable: Boolean = false,
    val trusted: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SecurityEvent(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorLabel: String = "",
    val sessionId: String? = null,
    val lecturerId: String? = null,
    val eventType: String = "",
    val riskLevel: String = "MEDIUM",
    val signalSummary: String = "",
    val deviceFingerprint: String = "",
    val resolved: Boolean = false,
    val resolvedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedRisk(): RiskLevel = RiskLevel.fromRaw(riskLevel)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetEntity: String = "",
    val targetId: String = "",
    val outcome: String = "SUCCESS",
    val deviceIdentifier: String = "",
    val details: String = "",
    val prevHash: String = "",
    val entryHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val category: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "INFO",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
