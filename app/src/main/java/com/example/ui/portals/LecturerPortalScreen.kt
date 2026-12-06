package com.example.ui.portals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceStatus
import com.example.data.model.Classroom
import com.example.data.model.Course
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.security.DynamicQrToken
import com.example.data.security.QrCryptoEngine
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RiskBadge
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.FudEmerald
import com.example.ui.theme.FudForest
import com.example.ui.theme.FudGold
import com.example.ui.theme.FudIvory
import com.example.ui.theme.FudRed
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LecturerPortalScreen(
    profile: UserProfile,
    coursesState: UiState<List<Course>>,
    classroomsState: UiState<List<Classroom>>,
    sessionsState: UiState<List<AttendanceSession>>,
    selectedSessionId: String?,
    sessionRecordsState: UiState<List<AttendanceRecord>>,
    liveQrToken: DynamicQrToken?,
    qrSecondsRemaining: Int,
    isBusy: Boolean,
    viewModel: MainViewModel,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val courses = (coursesState as? UiState.Success)?.data.orEmpty()
    val classrooms = (classroomsState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val records = (sessionRecordsState as? UiState.Success)?.data.orEmpty()

    val activeSession = sessions.firstOrNull { it.id == selectedSessionId }
        ?: sessions.firstOrNull { it.status == "ACTIVE" }

    var showStartDialog by remember { mutableStateOf(false) }
    var statusFilter by remember { mutableStateOf("ALL") }
    var reviewTarget by remember { mutableStateOf<AttendanceRecord?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            ReportExporter.writeAttendanceCsv(context, uri, records)
                .onSuccess { onFeedback("CSV attendance sheet exported.") }
                .onFailure { onFeedback(it.localizedMessage ?: "CSV export failed.") }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            ReportExporter.writeAttendancePdf(
                context = context,
                uri = uri,
                reportTitle = activeSession?.courseCode ?: "FUD Course Attendance",
                subtitle = activeSession?.topic ?: "Session Report",
                records = records,
            )
                .onSuccess { onFeedback("PDF attendance sheet exported.") }
                .onFailure { onFeedback(it.localizedMessage ?: "PDF export failed.") }
        }
    }

    if (showStartDialog) {
        StartSessionDialog(
            courses = courses,
            classrooms = classrooms,
            isBusy = isBusy,
            onDismiss = { showStartDialog = false },
            onStart = { course, room, topic, duration, rotation, reqBle, reqBio ->
                showStartDialog = false
                viewModel.startSessionAndRotateQr(
                    lecturer = profile,
                    course = course,
                    classroom = room,
                    topic = topic,
                    durationMinutes = duration,
                    rotationSeconds = rotation,
                    requireBle = reqBle,
                    requireBiometric = reqBio,
                )
            },
        )
    }

    val currentReviewTarget = reviewTarget
    if (currentReviewTarget != null) {
        ReviewRecordDialog(
            record = currentReviewTarget,
            onDismiss = { reviewTarget = null },
            onDecision = { decision, note ->
                viewModel.reviewRecord(currentReviewTarget.id, decision, note)
                reviewTarget = null
            },
        )
    }

    val filteredRecords = remember(records, statusFilter) {
        when (statusFilter) {
            "VERIFIED" -> records.filter { it.status == "VERIFIED" }
            "UNDER_REVIEW" -> records.filter { it.status == "UNDER_REVIEW" || it.status == "PENDING_VERIFICATION" }
            "REJECTED" -> records.filter { it.status == "REJECTED" }
            else -> records
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Lecturer Command Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Lecturer Control Panel", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${profile.fullName} • ${profile.departmentName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { showStartDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
                    modifier = Modifier.testTag("start_session_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("New Session")
                }
            }
        }

        // KPIs
        item {
            val verifiedTotal = records.count { it.status == "VERIFIED" }
            val flaggedTotal = records.count { it.riskLevel != "LOW" }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatKpiCard(
                    title = "Verified Now",
                    value = "$verifiedTotal",
                    subtitle = activeSession?.courseCode ?: "No active class",
                    icon = Icons.Default.CheckCircle,
                    modifier = Modifier.weight(1f),
                )
                StatKpiCard(
                    title = "Flagged",
                    value = "$flaggedTotal",
                    subtitle = "Suspicious / Review",
                    icon = Icons.Default.Shield,
                    accentColor = if (flaggedTotal > 0) FudRed else FudGold,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Live Dynamic QR Projector Card
        if (activeSession != null) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = FudForest),
                    border = BorderStroke(1.2.dp, FudGold.copy(alpha = 0.65f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    "${activeSession.courseCode} • ${activeSession.classroomCode}",
                                    color = FudGold,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    activeSession.topic,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            if (activeSession.status == "ACTIVE") {
                                OutlinedButton(
                                    onClick = { viewModel.closeSession(activeSession.id) },
                                    border = BorderStroke(1.dp, FudGold),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FudGold),
                                    modifier = Modifier.testTag("close_session_button"),
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Close")
                                }
                            }
                        }

                        if (activeSession.status == "ACTIVE" && liveQrToken != null) {
                            val qrBitmap = remember(liveQrToken.rawToken) {
                                QrCryptoEngine.renderQrBitmap(liveQrToken.rawToken, 480)
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = FudIvory,
                                modifier = Modifier.padding(4.dp),
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Dynamic Rotating Attendance QR Code",
                                    modifier = Modifier
                                        .size(210.dp)
                                        .padding(10.dp),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = FudGold, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Rotates in ${qrSecondsRemaining}s • Epoch #${liveQrToken.epoch}",
                                    color = FudGold,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(liveQrToken.rawToken))
                                    onFeedback("Live QR token copied for accessibility/testing.")
                                },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            ) {
                                Text("Copy Live Token")
                            }
                        } else if (activeSession.status == "ACTIVE") {
                            Button(
                                onClick = { viewModel.resumeQrProjection(activeSession) },
                                colors = ButtonDefaults.buttonColors(containerColor = FudGold, contentColor = Color.Black),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Resume Dynamic QR Stream")
                            }
                        }
                    }
                }
            }
        }

        // Live Attendance Monitoring & Export Toolbar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Live Attendance Stream", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { csvLauncher.launch("fud_attendance_${activeSession?.courseCode ?: "session"}.csv") },
                            enabled = records.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Export CSV", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { pdfLauncher.launch("fud_attendance_${activeSession?.courseCode ?: "session"}.pdf") },
                            enabled = records.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.printAttendanceSheet(
                                    context = context,
                                    jobName = "FUD_${activeSession?.courseCode ?: "Attendance"}",
                                    title = "${activeSession?.courseCode ?: ""} — ${activeSession?.topic ?: ""}",
                                    records = records,
                                )
                            },
                            enabled = records.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.Print, contentDescription = "Print Sheet", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "VERIFIED", "UNDER_REVIEW", "REJECTED").forEach { tag ->
                        FilterChip(
                            selected = statusFilter == tag,
                            onClick = { statusFilter = tag },
                            label = { Text(tag.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.QrCode2,
                    title = "Awaiting Student Check-Ins",
                    description = "Verified and flagged student check-ins for the selected session stream here in real time.",
                )
            }
        } else {
            items(filteredRecords, key = { it.id }) { rec ->
                val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
                val timeStr = rec.createdAt?.toDate()?.let { fmt.format(it) } ?: "Pending"
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${rec.studentMatric} • $timeStr • ${rec.verificationMethod}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(rec.parsedStatus())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RiskBadge(rec.parsedRisk())
                            TextButton(onClick = { reviewTarget = rec }) {
                                Text("Review / Override")
                            }
                        }
                    }
                }
            }
        }

        // Recent Sessions Switcher
        if (sessions.isNotEmpty()) {
            item {
                Text("Recent Attendance Sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(sessions.take(10), key = { it.id }) { sess ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (sess.id == activeSession?.id) FudEmerald.copy(alpha = 0.08f)
                        else MaterialTheme.colorScheme.surface,
                    ),
                    onClick = { viewModel.selectSession(sess.id) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sess.courseCode} • ${sess.topic}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${sess.classroomCode} • Verified: ${sess.verifiedCount} • Flagged: ${sess.flaggedCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (sess.status == "ACTIVE") FudEmerald.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                sess.status,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartSessionDialog(
    courses: List<Course>,
    classrooms: List<Classroom>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onStart: (Course, Classroom, String, Long, Long, Boolean, Boolean) -> Unit,
) {
    var selectedCourse by remember(courses) { mutableStateOf(courses.firstOrNull()) }
    var selectedRoom by remember(classrooms) { mutableStateOf(classrooms.firstOrNull()) }
    var courseExpanded by remember { mutableStateOf(false) }
    var roomExpanded by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf("Zero Trust & Anti-Proxy Security Lab") }
    var rotationSec by remember { mutableLongStateOf(15L) }
    var requireBle by remember { mutableStateOf(true) }
    var requireBiometric by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Attendance Session") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (courses.isEmpty() || classrooms.isEmpty()) {
                    Text("Initialize courses and classrooms in the Admin Portal first.")
                } else {
                    ExposedDropdownMenuBox(
                        expanded = courseExpanded,
                        onExpandedChange = { courseExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = selectedCourse?.let { "${it.courseCode} — ${it.title}" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Course") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = courseExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = courseExpanded,
                            onDismissRequest = { courseExpanded = false },
                        ) {
                            courses.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.courseCode} — ${c.title}") },
                                    onClick = {
                                        selectedCourse = c
                                        courseExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = roomExpanded,
                        onExpandedChange = { roomExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = selectedRoom?.let { "${it.code} (${it.name})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Classroom & BLE Beacon") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = roomExpanded,
                            onDismissRequest = { roomExpanded = false },
                        ) {
                            classrooms.forEach { r ->
                                DropdownMenuItem(
                                    text = { Text("${r.code} — ${r.name}") },
                                    onClick = {
                                        selectedRoom = r
                                        roomExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Lecture Topic") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(10L, 15L, 30L).forEach { sec ->
                            FilterChip(
                                selected = rotationSec == sec,
                                onClick = { rotationSec = sec },
                                label = { Text("QR ${sec}s") },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Require Classroom BLE Beacon", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = requireBle, onCheckedChange = { requireBle = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Require Biometric Device Check", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = requireBiometric, onCheckedChange = { requireBiometric = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val c = selectedCourse
                    val r = selectedRoom
                    if (c != null && r != null && topic.isNotBlank()) {
                        onStart(c, r, topic, 60L, rotationSec, requireBle, requireBiometric)
                    }
                },
                enabled = !isBusy && selectedCourse != null && selectedRoom != null && topic.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
                modifier = Modifier.testTag("confirm_start_session_button"),
            ) {
                Text("Launch Session")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun ReviewRecordDialog(
    record: AttendanceRecord,
    onDismiss: () -> Unit,
    onDecision: (AttendanceStatus, String) -> Unit,
) {
    var note by remember { mutableStateOf(record.reviewNote ?: "Reviewed by lecturer") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review ${record.studentMatric}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${record.studentName} • ${record.verificationMethod}")
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Review Note") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecision(AttendanceStatus.VERIFIED, note) },
                colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
            ) {
                Text("Approve")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onDecision(AttendanceStatus.REJECTED, note) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FudRed),
                ) {
                    Text("Reject")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}
