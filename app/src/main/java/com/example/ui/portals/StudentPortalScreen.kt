package com.example.ui.portals

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.BuildConfig
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceStatus
import com.example.data.model.Course
import com.example.data.model.CourseRegistration
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.AttendanceSubmissionResult
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.RiskBadge
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.FudEmerald
import com.example.ui.theme.FudGold
import com.example.ui.theme.FudRed
import com.example.ui.theme.RiskMediumContainer
import com.example.ui.theme.RiskMediumGold
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun StudentPortalScreen(
    profile: UserProfile,
    registrationsState: UiState<List<CourseRegistration>>,
    coursesState: UiState<List<Course>>,
    activeSessionsState: UiState<List<AttendanceSession>>,
    recordsState: UiState<List<AttendanceRecord>>,
    lastSubmission: AttendanceSubmissionResult?,
    isBusy: Boolean,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val registrations = (registrationsState as? UiState.Success)?.data.orEmpty()
    val allCourses = (coursesState as? UiState.Success)?.data.orEmpty()
    val activeSessions = (activeSessionsState as? UiState.Success)?.data.orEmpty()
    val records = (recordsState as? UiState.Success)?.data.orEmpty()

    val registeredCourseIds = remember(registrations) { registrations.map { it.courseId }.toSet() }
    val eligibleSessions = remember(activeSessions, registeredCourseIds) {
        activeSessions.filter { it.courseId in registeredCourseIds }
    }
    val attendedCount = records.count { it.parsedStatus() == AttendanceStatus.VERIFIED }
    val missedOrFlaggedCount = records.count { it.parsedStatus() != AttendanceStatus.VERIFIED }
    val attendancePct = if (records.isEmpty()) 100 else ((attendedCount * 100) / records.size)

    var scannerTargetSession by remember { mutableStateOf<AttendanceSession?>(null) }
    var devSimulateBle by remember { mutableStateOf(false) }

    val blePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Manifest.permission.BLUETOOTH_SCAN
    } else {
        Manifest.permission.ACCESS_COARSE_LOCATION
    }
    val blePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val targetSession = scannerTargetSession
    if (targetSession != null && activity != null) {
        QrScannerDialog(
            onDismiss = { scannerTargetSession = null },
            onTokenDetected = { rawToken ->
                scannerTargetSession = null
                viewModel.verifyAndSubmitAttendance(
                    activity = activity,
                    student = profile,
                    session = targetSession,
                    scannedRawToken = rawToken,
                    devSimulateBle = devSimulateBle,
                )
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Student Profile Summary Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, FudGold.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = profile.institutionalId,
                                style = MaterialTheme.typography.labelLarge,
                                color = FudEmerald,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FudGold.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "${profile.academicLevel} Level",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Text(
                        text = "${profile.facultyName} • ${profile.departmentName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Session ${profile.academicSession} • ${profile.semester} Semester • Device: ${viewModel.deviceLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatKpiCard(
                    title = "Registered",
                    value = "${registrations.size}",
                    subtitle = "Courses enrolled",
                    icon = Icons.Default.Book,
                    modifier = Modifier.weight(1f),
                )
                StatKpiCard(
                    title = "Attendance",
                    value = "$attendancePct%",
                    subtitle = "$attendedCount verified • $missedOrFlaggedCount other",
                    icon = Icons.Default.CheckCircle,
                    accentColor = if (attendancePct >= 75) FudEmerald else FudRed,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Last Submission 5-State Feedback Banner
        if (lastSubmission != null) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.2.dp, FudGold.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(lastSubmission.status)
                        RiskBadge(lastSubmission.riskLevel)
                        Text(
                            text = lastSubmission.message,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Mark Attendance Section (Active Lectures for Registered Courses)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, FudEmerald.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mark Lecture Attendance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Dynamic QR + Biometric + Classroom BLE Verification",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!viewModel.deviceHelper.hasBleScanPermission()) {
                            TextButton(onClick = { blePermLauncher.launch(blePermission) }) {
                                Text("Enable BLE")
                            }
                        }
                    }

                    // Debug-only BLE Simulation Indicator (strictly disabled in release builds)
                    if (BuildConfig.DEBUG) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (devSimulateBle) RiskMediumContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(0.8.dp, if (devSimulateBle) RiskMediumGold else MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.BluetoothSearching, contentDescription = null, tint = RiskMediumGold, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(
                                            text = if (devSimulateBle) "Safety Simulation Mode Active" else "Hardware BLE Beacon Mode",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                        Text(
                                            text = "Dev-only fallback when physical classroom iBeacon hardware is absent.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = devSimulateBle,
                                    onCheckedChange = { devSimulateBle = it },
                                    modifier = Modifier.testTag("ble_sim_switch"),
                                )
                            }
                        }
                    }

                    if (eligibleSessions.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.QrCodeScanner,
                            title = "No Active Registered Lectures",
                            description = if (registrations.isEmpty()) {
                                "Register for your Cyber Security courses below to see live lecture sessions."
                            } else {
                                "When your lecturer opens an attendance session, it will appear here in real time."
                            },
                        )
                    } else {
                        eligibleSessions.forEach { sess ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = FudEmerald.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, FudEmerald.copy(alpha = 0.35f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            "${sess.courseCode} • ${sess.classroomCode}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = FudEmerald,
                                        )
                                        Text(
                                            "LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FudEmerald,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(sess.topic, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Lecturer: ${sess.lecturerName} • Checks: QR${if (sess.requireBiometric) "+Biometric" else ""}${if (sess.requireBle) "+BLE" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(
                                        onClick = { scannerTargetSession = sess },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("scan_qr_button_${sess.id}"),
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Scan QR & Verify Presence")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Course Registration Section
        item {
            Text("My Courses & Registration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (allCourses.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.School,
                    title = "Course Catalog Empty",
                    description = "An administrator needs to initialize the Department of Cyber Security course catalog.",
                )
            }
        } else {
            items(allCourses, key = { it.id }) { course ->
                val isRegistered = course.id in registeredCourseIds
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isRegistered) FudEmerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${course.courseCode} — ${course.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${course.departmentCode} • ${course.academicLevel}L • ${course.creditUnits} Units • ${course.lecturerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isRegistered) {
                            OutlinedButton(
                                onClick = { viewModel.dropCourse(course.id, course.courseCode) },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("drop_course_${course.id}"),
                            ) {
                                Text("Enrolled")
                            }
                        } else {
                            Button(
                                onClick = { viewModel.registerCourse(profile, course) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
                                modifier = Modifier.testTag("enroll_course_${course.id}"),
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Enroll")
                            }
                        }
                    }
                }
            }
        }

        // Recent Attendance History
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = FudGold)
                Text("Recent Attendance History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (records.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Fingerprint,
                    title = "No Attendance History Yet",
                    description = "Your verified and reviewed attendance receipts will appear here.",
                )
            }
        } else {
            items(records, key = { it.id }) { rec ->
                val fmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }
                val timeText = rec.createdAt?.toDate()?.let { fmt.format(it) } ?: "Pending sync"
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${rec.courseCode} • ${rec.classroomCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusPill(rec.parsedStatus())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "$timeText • ${rec.verificationMethod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            RiskBadge(rec.parsedRisk())
                        }
                        if (!rec.reviewNote.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = FudGold, modifier = Modifier.size(14.dp))
                                Text("Note: ${rec.reviewNote}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
