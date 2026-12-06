package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.UserRole
import com.example.ui.components.FudBrandHeader
import com.example.ui.theme.FudEmerald
import com.example.ui.theme.FudGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileOnboardingScreen(
    authEmail: String,
    initialName: String,
    deviceLabel: String,
    deviceFingerprint: String,
    isBusy: Boolean,
    onSubmitProfile: (
        fullName: String,
        institutionalId: String,
        role: UserRole,
        departmentCode: String,
        departmentName: String,
        academicLevel: Long,
        bindDevice: Boolean,
    ) -> Unit,
    onSignOut: () -> Unit,
) {
    val isBootstrapAdmin = authEmail.equals("ishakuumaryakubu@gmail.com", ignoreCase = true)
    var fullName by remember { mutableStateOf(initialName.ifBlank { "FUD Cyber Security Scholar" }) }
    var institutionalId by remember {
        mutableStateOf(if (isBootstrapAdmin) "FUD/ADM/CYB/001" else "FCP/CYB/23/1001")
    }
    var selectedDept by remember { mutableStateOf("CYB" to "Department of Cyber Security") }
    var deptMenuExpanded by remember { mutableStateOf(false) }
    var academicLevel by remember { mutableLongStateOf(300L) }
    var bindDevice by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val departments = listOf(
        "CYB" to "Department of Cyber Security",
        "CSC" to "Department of Computer Science",
        "SWE" to "Department of Software Engineering",
        "IFT" to "Department of Information Technology",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FudBrandHeader(subtitle = "Institutional Onboarding • Faculty of Computing")

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, FudGold.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = if (isBootstrapAdmin) "Administrator & Academic Profile" else "Complete Student Academic Profile",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Signed in as $authEmail. Bind your FUD registration credentials and trusted Android device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input"),
                    )

                    OutlinedTextField(
                        value = institutionalId,
                        onValueChange = { institutionalId = it },
                        label = { Text(if (isBootstrapAdmin) "Staff / Admin ID" else "Matriculation Number") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_matric_input"),
                    )

                    ExposedDropdownMenuBox(
                        expanded = deptMenuExpanded,
                        onExpandedChange = { deptMenuExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = "${selectedDept.first} — ${selectedDept.second}",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Department (Faculty of Computing)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = deptMenuExpanded,
                            onDismissRequest = { deptMenuExpanded = false },
                        ) {
                            departments.forEach { dept ->
                                DropdownMenuItem(
                                    text = { Text("${dept.first} — ${dept.second}") },
                                    onClick = {
                                        selectedDept = dept
                                        deptMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(100L, 200L, 300L, 400L).forEach { lvl ->
                            OutlinedButton(
                                onClick = { academicLevel = lvl },
                                border = BorderStroke(
                                    1.dp,
                                    if (academicLevel == lvl) FudEmerald else MaterialTheme.colorScheme.outline,
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (academicLevel == lvl) FudEmerald.copy(alpha = 0.12f)
                                    else androidx.compose.ui.graphics.Color.Transparent,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("${lvl}L", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(checked = bindDevice, onCheckedChange = { bindDevice = it })
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = FudGold)
                        Spacer(Modifier.padding(4.dp))
                        Column {
                            Text("Register Trusted Device", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "$deviceLabel • ${deviceFingerprint.take(12)}...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Button(
                        onClick = {
                            if (fullName.trim().length < 2 || institutionalId.trim().length < 3) {
                                validationError = "Please enter a valid full name and matriculation/staff ID."
                            } else {
                                validationError = null
                                onSubmitProfile(
                                    fullName.trim(),
                                    institutionalId.trim().uppercase(),
                                    if (isBootstrapAdmin) UserRole.ADMIN else UserRole.STUDENT,
                                    selectedDept.first,
                                    selectedDept.second,
                                    academicLevel,
                                    bindDevice,
                                )
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = FudEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("complete_onboarding_button"),
                    ) {
                        if (isBusy) CircularProgressIndicator()
                        else Text("Activate FUD Portal Account")
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Switch Google Account")
                    }
                }
            }
        }
    }
}
