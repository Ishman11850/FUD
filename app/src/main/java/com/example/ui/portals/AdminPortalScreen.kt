package com.example.ui.portals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.Course
import com.example.data.model.Department
import com.example.data.model.SecurityEvent
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.security.QrCryptoEngine
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RiskBadge
import com.example.ui.components.StatKpiCard
import com.example.ui.theme.FudEmerald
import com.example.ui.theme.FudForest
import com.example.ui.theme.FudGold
import com.example.ui.theme.FudRed
import com.example.util.ReportExporter

@Composable
fun AdminPortalScreen(
    profile: UserProfile,
    departmentsState: UiState<List<Department>>,
    coursesState: UiState<List<Course>>,
    usersState: UiState<List<UserProfile>>,
    recordsState: UiState<List<AttendanceRecord>>,
    securityEventsState: UiState<List<SecurityEvent>>,
    auditLogsState: UiState<List<AuditLog>>,
    isBusy: Boolean,
    viewModel: MainViewModel,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val departments = (departmentsState as? UiState.Success)?.data.orEmpty()
    val courses = (coursesState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val records = (recordsState as? UiState.Success)?.data.orEmpty()
    val incidents = (securityEventsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    val openIncidents = incidents.count { !it.resolved }
    val verifiedRecords = records.count { it.status == "VERIFIED" }
    val avgPct = if (records.isEmpty()) 0 else (verifiedRecords * 100) / records.size

    var showNewCourseDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf("INCIDENTS") }
    var chainStatus by remember { mutableStateOf<String?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            ReportExporter.writeAttendanceCsv(context, uri, records)
                .onSuccess { onFeedback("Institutional CSV report exported.") }
                .onFailure { onFeedback(it.localizedMessage ?: "Export failed.") }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            ReportExporter.writeAttendancePdf(
                context = context,
                uri = uri,
                reportTitle = "Faculty of Computing — Institutional Report",
                subtitle = "Departments: ${departments.size} • Avg Attendance: $avgPct%",
                records = records,
            )
                .onSuccess { onFeedback("Institutional PDF report exported.") }
                .onFailure { onFeedback(it.localizedMessage ?: "Export failed.") }
        }
    }

    if (showNewCourseDialog) {
        CreateCourseDialog(
            onDismiss = { showNewCourseDialog = false },
            onCreate = { code, title, deptCode, deptName, level ->
                showNewCourseDialog = false
                viewModel.createCourse(
                    courseCode = code,
                    title = title,
                    departmentCode = deptCode,
                    departmentName = deptName,
                    academicLevel = level,
                    creditUnits = 3L,
                    lecturerId = profile.userId,
                    lecturerName = profile.fullName,
                )
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Admin Header + Export Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("FUD Departmental Governance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Faculty of Computing • Initial Scope: Department of Cyber Security (${departments.size} active depts)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.initializeCatalog(profile) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
                        modifier = Modifier.testTag("bootstrap_catalog_button"),
                    ) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (courses.isEmpty()) "Initialize CYB Catalog" else "Sync CYB Catalog")
                    }
                    OutlinedButton(
                        onClick = { showNewCourseDialog = true },
                        modifier = Modifier.testTag("admin_add_course_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Course")
                    }
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatKpiCard(
                        title = "Users",
                        value = "${users.size}",
                        subtitle = "${users.count { it.role == "STUDENT" }} students • ${users.count { it.role == "LECTURER" }} lecturers",
                        icon = Icons.Default.Group,
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        title = "Courses",
                        value = "${courses.size}",
                        subtitle = "$avgPct% avg attendance",
                        icon = Icons.Default.Book,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatKpiCard(
                        title = "Open Incidents",
                        value = "$openIncidents",
                        subtitle = "${incidents.size} total security alerts",
                        icon = Icons.Default.Security,
                        accentColor = if (openIncidents > 0) FudRed else FudEmerald,
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        title = "Audit Chain",
                        value = "${auditLogs.size}",
                        subtitle = "SHA-256 immutable logs",
                        icon = Icons.Default.VerifiedUser,
                        accentColor = FudGold,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Institutional Attendance Trend Chart + Report Export
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, FudGold.copy(alpha = 0.3f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Course Attendance Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { csvLauncher.launch("fud_institutional_report.csv") },
                                enabled = records.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { pdfLauncher.launch("fud_institutional_report.pdf") },
                                enabled = records.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    val courseGroups = records.groupBy { it.courseCode }.entries.take(5).toList()
                    if (courseGroups.isEmpty()) {
                        Text(
                            "Attendance trend bars populate automatically as sessions record verified check-ins.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .padding(top = 8.dp),
                        ) {
                            val maxVal = courseGroups.maxOf { it.value.size }.coerceAtLeast(1).toFloat()
                            val slotWidth = size.width / courseGroups.size.coerceAtLeast(1)
                            courseGroups.forEachIndexed { idx, (_, list) ->
                                val totalH = (list.size / maxVal) * (size.height - 16f)
                                val verifiedCount = list.count { it.status == "VERIFIED" }
                                val verifiedH = (verifiedCount / maxVal) * (size.height - 16f)
                                val barW = (slotWidth * 0.42f).coerceAtMost(44f)
                                val x = idx * slotWidth + (slotWidth - barW) / 2f
                                drawRoundRect(
                                    color = FudGold.copy(alpha = 0.35f),
                                    topLeft = Offset(x, size.height - totalH),
                                    size = Size(barW, totalH),
                                    cornerRadius = CornerRadius(10f, 10f),
                                )
                                drawRoundRect(
                                    color = FudEmerald,
                                    topLeft = Offset(x, size.height - verifiedH),
                                    size = Size(barW, verifiedH),
                                    cornerRadius = CornerRadius(10f, 10f),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround,
                        ) {
                            courseGroups.forEach { (code, list) ->
                                Text(
                                    text = "$code (${list.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Governance Sub-Tab Switcher
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("INCIDENTS", "AUDIT LOGS", "USERS & ROLES").forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }

        when (activeTab) {
            "INCIDENTS" -> {
                if (incidents.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Shield,
                            title = "No Flagged Security Events",
                            description = "Replay attempts, device switches, and proximity mismatches appear here.",
                        )
                    }
                } else {
                    items(incidents, key = { it.id }) { ev ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (ev.resolved) MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                else FudRed.copy(alpha = 0.4f),
                            ),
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
                                    Text(ev.eventType, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    RiskBadge(ev.parsedRisk())
                                }
                                Text(ev.actorLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(ev.signalSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (ev.resolved) "Resolved" else "Pending Investigation",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ev.resolved) FudEmerald else FudRed,
                                    )
                                    if (!ev.resolved) {
                                        Button(
                                            onClick = { viewModel.resolveSecurityEvent(ev.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = FudForest),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Resolve", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "AUDIT LOGS" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("SHA-256 Tamper-Resistant Logs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = {
                                val broken = auditLogs.firstOrNull { log ->
                                    val expected = QrCryptoEngine.sha256Hex(
                                        "${log.prevHash}|${log.actorId}|${log.action}|${log.targetEntity}|${log.targetId}|${log.outcome}|${log.details}",
                                    )
                                    expected != log.entryHash
                                }
                                chainStatus = if (broken == null) {
                                    "Verified ${auditLogs.size} audit entries: SHA-256 integrity intact."
                                } else {
                                    "Hash mismatch detected at audit log ${broken.id}!"
                                }
                            },
                        ) {
                            Text("Verify Integrity")
                        }
                    }
                    if (chainStatus != null) {
                        Text(
                            text = chainStatus ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = FudEmerald,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                if (auditLogs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.History,
                            title = "No Audit Entries Yet",
                            description = "All administrative and attendance verification actions are logged immutably.",
                        )
                    }
                } else {
                    items(auditLogs.take(40), key = { it.id }) { log ->
                        Card(
                            shape = MaterialTheme.shapes.small,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("${log.action} (${log.actorRole})", style = MaterialTheme.typography.labelLarge)
                                    Text(log.outcome, style = MaterialTheme.typography.labelSmall, color = FudEmerald)
                                }
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "SHA-256: ${log.entryHash.take(24)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            "USERS & ROLES" -> {
                items(users, key = { it.id }) { usr ->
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
                                    Text(usr.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${usr.institutionalId} • ${usr.departmentCode} • ${usr.email}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = FudGold.copy(alpha = 0.18f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(14.dp), tint = FudForest)
                                        Text(usr.role, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                UserRole.entries.forEach { targetRole ->
                                    if (usr.parsedRole() != targetRole) {
                                        OutlinedButton(
                                            onClick = { viewModel.assignUserRole(usr.userId, targetRole) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text("Set ${targetRole.name}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateCourseDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, Long) -> Unit,
) {
    var code by remember { mutableStateOf("CYB 309") }
    var title by remember { mutableStateOf("Ethical Hacking & Penetration Testing") }
    var deptCode by remember { mutableStateOf("CYB") }
    var level by remember { mutableLongStateOf(300L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Department Course") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Course Code") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Course Title") }, singleLine = true)
                OutlinedTextField(value = deptCode, onValueChange = { deptCode = it.uppercase() }, label = { Text("Dept Code (CYB/CSC/SWE/IFT)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(100L, 200L, 300L, 400L).forEach { lvl ->
                        FilterChip(
                            selected = level == lvl,
                            onClick = { level = lvl },
                            label = { Text("${lvl}L") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val deptName = when (deptCode) {
                        "CSC" -> "Department of Computer Science"
                        "SWE" -> "Department of Software Engineering"
                        "IFT" -> "Department of Information Technology"
                        else -> "Department of Cyber Security"
                    }
                    if (code.isNotBlank() && title.isNotBlank()) {
                        onCreate(code, title, deptCode, deptName, level)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
            ) {
                Text("Save Course")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
