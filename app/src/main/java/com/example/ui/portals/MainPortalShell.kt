package com.example.ui.portals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CastForEducation
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.MainViewModel
import com.example.ui.auth.ProfileOnboardingScreen
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FudBrandHeader
import com.example.ui.components.NotificationsDialog
import com.example.ui.theme.FudEmerald
import com.example.ui.theme.FudForest
import com.example.ui.theme.FudGold

private enum class PortalDestination(val label: String, val icon: ImageVector) {
    STUDENT("Student", Icons.Default.School),
    LECTURER("Lecturer", Icons.Default.CastForEducation),
    ADMIN("Admin", Icons.Default.AdminPanelSettings),
}

@Composable
fun MainPortalShell(
    viewModel: MainViewModel,
    darkMode: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
) {
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val departmentsState by viewModel.departmentsState.collectAsStateWithLifecycle()
    val coursesState by viewModel.coursesState.collectAsStateWithLifecycle()
    val classroomsState by viewModel.classroomsState.collectAsStateWithLifecycle()
    val registrationsState by viewModel.studentRegistrationsState.collectAsStateWithLifecycle()
    val activeSessionsState by viewModel.activeSessionsState.collectAsStateWithLifecycle()
    val studentRecordsState by viewModel.studentRecordsState.collectAsStateWithLifecycle()
    val lecturerSessionsState by viewModel.lecturerSessionsState.collectAsStateWithLifecycle()
    val selectedSessionId by viewModel.selectedSessionId.collectAsStateWithLifecycle()
    val sessionRecordsState by viewModel.selectedSessionRecordsState.collectAsStateWithLifecycle()
    val liveQrToken by viewModel.liveQrToken.collectAsStateWithLifecycle()
    val qrSecondsRemaining by viewModel.qrSecondsRemaining.collectAsStateWithLifecycle()
    val securityEventsState by viewModel.securityEventsState.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val adminAuditLogsState by viewModel.adminAuditLogsState.collectAsStateWithLifecycle()
    val adminAllRecordsState by viewModel.adminAllRecordsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val lastSubmission by viewModel.lastSubmission.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showNotifications by remember { mutableStateOf(false) }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    when (val state = profileState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FudEmerald)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateCard(
                    icon = Icons.Default.AdminPanelSettings,
                    title = "Unable to Load Profile",
                    description = state.message,
                )
            }
        }

        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                ProfileOnboardingScreen(
                    authEmail = viewModel.authEmail,
                    initialName = viewModel.authDisplayName,
                    deviceLabel = viewModel.deviceLabel,
                    deviceFingerprint = viewModel.deviceFingerprint,
                    isBusy = isBusy,
                    onSubmitProfile = { fullName, instId, role, deptCode, deptName, level, bindDevice ->
                        viewModel.saveProfile(
                            fullName = fullName,
                            institutionalId = instId,
                            role = role,
                            departmentCode = deptCode,
                            departmentName = deptName,
                            academicLevel = level,
                            bindDevice = bindDevice,
                            isExisting = false,
                        )
                    },
                    onSignOut = onSignOut,
                )
            } else {
                val allowedTabs = remember(profile.role) {
                    when (profile.parsedRole()) {
                        UserRole.ADMIN -> listOf(PortalDestination.ADMIN, PortalDestination.LECTURER, PortalDestination.STUDENT)
                        UserRole.LECTURER -> listOf(PortalDestination.LECTURER, PortalDestination.STUDENT)
                        UserRole.STUDENT -> listOf(PortalDestination.STUDENT)
                    }
                }
                var activeTab by remember(profile.role) { mutableStateOf(allowedTabs.first()) }
                val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
                val unreadCount = notifications.count { !it.read }

                if (showNotifications) {
                    NotificationsDialog(
                        notifications = notifications,
                        onMarkRead = { viewModel.markNotificationRead(it) },
                        onDismiss = { showNotifications = false },
                    )
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            Surface(
                                color = FudForest,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                border = BorderStroke(0.5.dp, FudGold.copy(alpha = 0.4f)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        FudBrandHeader(
                                            subtitle = "${profile.parsedRole().name} • ${profile.departmentCode}",
                                            compact = true,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { showNotifications = true }) {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadCount > 0) {
                                                        Badge(containerColor = FudGold) {
                                                            Text("$unreadCount")
                                                        }
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    Icons.Default.Notifications,
                                                    contentDescription = "Notifications",
                                                    tint = FudGold,
                                                )
                                            }
                                        }
                                        IconButton(onClick = onToggleTheme) {
                                            Icon(
                                                imageVector = if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                                contentDescription = "Toggle theme",
                                                tint = FudGold,
                                            )
                                        }
                                        IconButton(
                                            onClick = onSignOut,
                                            modifier = Modifier.testTag("sign_out_button"),
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Logout,
                                                contentDescription = "Sign out",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        bottomBar = {
                            if (!useRail && allowedTabs.size > 1) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.navigationBarsPadding(),
                                ) {
                                    allowedTabs.forEach { dest ->
                                        NavigationBarItem(
                                            selected = activeTab == dest,
                                            onClick = { activeTab = dest },
                                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                                            label = { Text(dest.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = FudEmerald,
                                                selectedTextColor = FudEmerald,
                                                indicatorColor = FudEmerald.copy(alpha = 0.14f),
                                            ),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .then(if (useRail || allowedTabs.size <= 1) Modifier.navigationBarsPadding() else Modifier),
                        ) {
                            if (useRail && allowedTabs.size > 1) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight(),
                                ) {
                                    allowedTabs.forEach { dest ->
                                        NavigationRailItem(
                                            selected = activeTab == dest,
                                            onClick = { activeTab = dest },
                                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                                            label = { Text(dest.label) },
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                when (activeTab) {
                                    PortalDestination.STUDENT -> StudentPortalScreen(
                                        profile = profile,
                                        registrationsState = registrationsState,
                                        coursesState = coursesState,
                                        activeSessionsState = activeSessionsState,
                                        recordsState = studentRecordsState,
                                        lastSubmission = lastSubmission,
                                        isBusy = isBusy,
                                        viewModel = viewModel,
                                    )

                                    PortalDestination.LECTURER -> LecturerPortalScreen(
                                        profile = profile,
                                        coursesState = coursesState,
                                        classroomsState = classroomsState,
                                        sessionsState = lecturerSessionsState,
                                        selectedSessionId = selectedSessionId,
                                        sessionRecordsState = sessionRecordsState,
                                        liveQrToken = liveQrToken,
                                        qrSecondsRemaining = qrSecondsRemaining,
                                        isBusy = isBusy,
                                        viewModel = viewModel,
                                        onFeedback = { viewModel.showMessage(it) },
                                    )

                                    PortalDestination.ADMIN -> AdminPortalScreen(
                                        profile = profile,
                                        departmentsState = departmentsState,
                                        coursesState = coursesState,
                                        usersState = adminUsersState,
                                        recordsState = adminAllRecordsState,
                                        securityEventsState = securityEventsState,
                                        auditLogsState = adminAuditLogsState,
                                        isBusy = isBusy,
                                        viewModel = viewModel,
                                        onFeedback = { viewModel.showMessage(it) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
