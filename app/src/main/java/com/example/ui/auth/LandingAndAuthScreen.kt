package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.FudBrandHeader
import com.example.ui.theme.FudCharcoal
import com.example.ui.theme.FudEmerald
import com.example.ui.theme.FudForest
import com.example.ui.theme.FudForestDeep
import com.example.ui.theme.FudGold
import com.example.ui.theme.FudIvory
import com.example.ui.theme.FudRed
import kotlinx.coroutines.launch

@Composable
fun LandingAndAuthScreen(
    darkMode: Boolean,
    onToggleTheme: () -> Unit,
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val listState = rememberLazyListState()

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var openFaqIndex by remember { mutableIntStateOf(0) }

    val triggerGoogleSignIn = {
        authError = null
        isSigningIn = true
        GoogleAuthHelper.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isSigningIn = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isSigningIn = false
                authError = msg
            },
            scope = scope,
            onAuthCancelled = { isSigningIn = false },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            // Top Institutional Header
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 2.dp,
                    border = BorderStroke(0.5.dp, FudGold.copy(alpha = 0.3f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            FudBrandHeader(compact = true)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("landing_theme_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Toggle theme",
                                    tint = FudGold,
                                )
                            }
                            Button(
                                onClick = triggerGoogleSignIn,
                                enabled = !isSigningIn,
                                colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("header_login_button"),
                            ) {
                                Text("Sign In", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Hero Section (Emerald & Gold Luxury Institutional Treatment)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(FudForestDeep, FudForest, FudEmerald),
                            ),
                        )
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 720.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, FudGold.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = FudGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Federal University Dutse • Dept. of Cyber Security",
                                    color = FudGold,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }

                        Text(
                            text = "Smarter Attendance. Stronger Accountability. A More Secure Academic Experience.",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )

                        Text(
                            text = "An intelligent attendance management platform designed to simplify classroom attendance, strengthen academic accountability, and provide reliable attendance verification at the Federal University Dutse.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = FudIvory.copy(alpha = 0.9f),
                        )

                        if (authError != null) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = FudRed.copy(alpha = 0.9f),
                            ) {
                                Text(
                                    text = authError ?: "",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        // Primary Interactive Google Sign-In & Portal Actions
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = triggerGoogleSignIn,
                                enabled = !isSigningIn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FudGold,
                                    contentColor = FudCharcoal,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("google_sign_in_button"),
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = FudCharcoal,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(
                                        text = "Sign in with Google (Student / Lecturer / Admin)",
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = triggerGoogleSignIn,
                                    enabled = !isSigningIn,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("student_login_button"),
                                ) {
                                    Text("Student Login")
                                }
                                OutlinedButton(
                                    onClick = triggerGoogleSignIn,
                                    enabled = !isSigningIn,
                                    border = BorderStroke(1.dp, FudGold.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FudGold),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("lecturer_login_button"),
                                ) {
                                    Text("Lecturer Login")
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch { listState.animateScrollToItem(2) }
                                },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = FudIvory),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("explore_platform_button"),
                            ) {
                                Text("Explore Platform Architecture")
                            }
                        }

                        // Institutional Metric Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HeroStatChip("15s", "Rotating QR", Modifier.weight(1f))
                            HeroStatChip("3-Tier", "Anti-Proxy Risk", Modifier.weight(1f))
                            HeroStatChip("SHA-256", "Audit Chain", Modifier.weight(1f))
                        }

                        // Dashboard Preview Card with Preserved FUD Emblem
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = FudCharcoal.copy(alpha = 0.92f)),
                            border = BorderStroke(1.dp, FudGold.copy(alpha = 0.45f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.fud_logo),
                                            contentDescription = "FUD Emblem",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .padding(2.dp),
                                        )
                                        Column {
                                            Text(
                                                "LIVE SECURITY TELEMETRY",
                                                color = FudGold,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                            Text(
                                                "Faculty of Computing • Cyber Security",
                                                color = Color.White,
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = FudEmerald.copy(alpha = 0.25f),
                                    ) {
                                        Text(
                                            "ZERO TRUST",
                                            color = Color(0xFF7BE4A7),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Text(
                                    "Multi-layer verification combines HMAC-SHA256 rotating QR codes, device fingerprint binding, Android BiometricPrompt, and classroom BLE beacon proximity.",
                                    color = FudIvory.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }

            // Section 1 & 2: About & How the System Works
            item {
                SectionContainer(
                    eyebrow = "01 • ABOUT & WORKFLOW",
                    title = "How FUD Smart Attendance Works",
                ) {
                    val steps = listOf(
                        "1. Lecturer Opens Session" to "Server-backed session mints rotating HMAC-SHA256 QR tokens with configurable 10-60s windows.",
                        "2. Student Scans Live QR" to "CameraX scanner reads the short-lived token; expired or screenshot tokens fail commitment checks.",
                        "3. Biometric & BLE Check" to "Device BiometricPrompt confirms device possession while BLE scans the approved classroom beacon.",
                        "4. Instant Risk Classification" to "Low-risk check-ins verify immediately; incomplete signals queue fairly for Lecturer/Admin review.",
                    )
                    steps.forEach { (heading, desc) ->
                        FeatureCard(icon = Icons.Default.CheckCircle, title = heading, body = desc, accent = FudEmerald)
                    }
                }
            }

            // Section 3 & 4: Student & Lecturer Features
            item {
                SectionContainer(
                    eyebrow = "02 • PORTAL CAPABILITIES",
                    title = "Student, Lecturer & Admin Portals",
                ) {
                    FeatureCard(
                        icon = Icons.Default.School,
                        title = "Student Portal",
                        body = "Registered courses only, real-time attendance percentage vs. 75% exam threshold, live QR check-in, and clear 5-state receipts.",
                        accent = FudEmerald,
                    )
                    FeatureCard(
                        icon = Icons.Default.QrCode2,
                        title = "Lecturer Control Panel",
                        body = "Dynamic rotating QR projector, live real-time student verification feed, flagged record review, and PDF/CSV/Print exports.",
                        accent = FudGold,
                    )
                    FeatureCard(
                        icon = Icons.Default.Analytics,
                        title = "Administrator Governance",
                        body = "Manage Cyber Security & additional FUD departments, courses, classrooms, user roles, security incidents, and audit logs.",
                        accent = FudForest,
                    )
                }
            }

            // Section 5, 6, 7: Advanced Security, Monitoring & Analytics
            item {
                SectionContainer(
                    eyebrow = "03 • ANTI-PROXY SECURITY ENGINE",
                    title = "Defense-in-Depth Architecture",
                ) {
                    FeatureCard(
                        icon = Icons.Default.Fingerprint,
                        title = "Hardware Biometric & Device Binding",
                        body = "Uses Android BiometricPrompt for local device verification without ever storing raw fingerprint images.",
                        accent = FudEmerald,
                    )
                    FeatureCard(
                        icon = Icons.AutoMirrored.Filled.BluetoothSearching,
                        title = "BLE Classroom Proximity Signals",
                        body = "Validates classroom iBeacon UUID/Major/Minor and RSSI strength as a weighted signal—never as sole absolute proof.",
                        accent = FudGold,
                    )
                    FeatureCard(
                        icon = Icons.Default.Lock,
                        title = "Tamper-Resistant Audit Chain",
                        body = "Every check-in, anomaly, and administrative action writes a SHA-256 hash-chained log restricted to authorized admins.",
                        accent = FudRed,
                    )
                }
            }

            // Section 8: FAQ Accordion
            item {
                val faqs = listOf(
                    "Can a matriculation number alone mark attendance?" to
                        "No. Students must authenticate with their account, scan the live rotating QR token, and pass device/biometric/BLE checks.",
                    "Are raw fingerprints stored on FUD servers?" to
                        "Never. Android BiometricPrompt performs verification strictly on the device's secure hardware.",
                    "What happens if Bluetooth or camera is unavailable?" to
                        "Incomplete proximity signals place the submission in Under Review (Medium Risk) for fair lecturer verification rather than falsely accusing the student.",
                    "Can this expand beyond Cyber Security?" to
                        "Yes. Faculty of Computing departments (CSC, SWE, IFT) and other FUD faculties can be added directly from the Admin Portal.",
                )
                SectionContainer(
                    eyebrow = "04 • FREQUENTLY ASKED QUESTIONS",
                    title = "Institutional Policy & Privacy",
                ) {
                    faqs.forEachIndexed { idx, (q, a) ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openFaqIndex = if (openFaqIndex == idx) -1 else idx },
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = q,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = if (openFaqIndex == idx) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = FudGold,
                                    )
                                }
                                AnimatedVisibility(visible = openFaqIndex == idx) {
                                    Text(
                                        text = a,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 9 & 10: Contact & Institutional Footer
            item {
                Surface(
                    color = FudCharcoal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .widthIn(max = 720.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FudBrandHeader(subtitle = "Knowledge, Excellence & Service")
                        HorizontalDivider(color = FudGold.copy(alpha = 0.3f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Place, contentDescription = null, tint = FudGold, modifier = Modifier.size(16.dp))
                            Text(
                                "Faculty of Computing, Federal University Dutse, Jigawa State, Nigeria",
                                color = FudIvory.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Mail, contentDescription = null, tint = FudGold, modifier = Modifier.size(16.dp))
                            Text(
                                "cybersec.attendance@fud.edu.ng",
                                color = FudIvory.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            text = "FUD SMART ATTENDANCE SYSTEM — Intelligent Attendance. Verified Presence. Academic Excellence.",
                            color = FudGold,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.1f),
        border = BorderStroke(0.8.dp, FudGold.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(value, color = FudGold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SectionContainer(
    eyebrow: String,
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = eyebrow,
            style = MaterialTheme.typography.labelMedium,
            color = FudEmerald,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        content()
    }
}

@Composable
private fun FeatureCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    accent: Color,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
