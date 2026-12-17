package com.example.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.GlassmorphicPanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusWarning
import com.example.utils.ZakStrings
import kotlin.math.roundToInt

@Composable
fun AdminDashboardScreen(
    uiState: AdminUiState,
    strings: ZakStrings,
    onTouchActivity: () -> Unit,
    onLogout: () -> Unit,
    onTestGemini: () -> Unit,
    onUpdateConfig: ((com.example.data.AdminConfig) -> com.example.data.AdminConfig) -> Unit,
    onClearAllChats: () -> Unit,
    onClearAllMemories: () -> Unit,
    onResetPreferences: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Auto-exit dashboard immediately if session is no longer authenticated
    LaunchedEffect(uiState.session.isAuthenticated) {
        if (!uiState.session.isAuthenticated) {
            onLogout()
        }
    }

    BackHandler {
        onLogout()
    }

    var toneDraft by remember(uiState.adminConfig.customToneDirective) {
        mutableStateOf(uiState.adminConfig.customToneDirective)
    }
    var pendingDestructiveAction by remember { mutableStateOf<String?>(null) }

    val mins = uiState.remainingSessionSeconds / 60L
    val secs = uiState.remainingSessionSeconds % 60L
    val timeoutLabel = "%02d:%02d".format(mins, secs)

    Column(modifier = modifier.fillMaxSize()) {
        // Admin Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = strings.adminDashboardTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ElectricCyan
                )
                Text(
                    text = "Offline Session • Auto-lock in $timeoutLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (uiState.remainingSessionSeconds < 45L) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.testTag("admin_logout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Logout")
            }
        }

        uiState.statusMessage?.let { msg ->
            GlassmorphicPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadiusDp = 12
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. App Overview & Gemini Status
            item {
                AdminSectionCard(
                    icon = Icons.Rounded.Dashboard,
                    title = "App Overview & Gemini Status"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ZAK AI v${uiState.diagnostics.versionName}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Package: ${uiState.diagnostics.appId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ConnectionStatusPill(status = uiState.connectionStatus, strings = strings)
                    }
                    Text(
                        text = "Active Model: ${uiState.preferences.selectedModel.label} (${uiState.preferences.selectedModel.modelId})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            onTouchActivity()
                            onTestGemini()
                        },
                        enabled = !uiState.isTestingGemini,
                        modifier = Modifier.testTag("admin_test_gemini_button")
                    ) {
                        if (uiState.isTestingGemini) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Run Gemini Connectivity Probe")
                        }
                    }
                }
            }

            // 2. Chat Statistics
            item {
                AdminSectionCard(
                    icon = Icons.Rounded.Analytics,
                    title = "Chat Statistics (Room Local)"
                ) {
                    StatRow("Saved Conversations", uiState.chatStats.conversationCount.toString())
                    StatRow("Total Messages", uiState.chatStats.totalMessageCount.toString())
                    StatRow("User Prompts", uiState.chatStats.userMessageCount.toString())
                    StatRow("Recorded Error Responses", uiState.chatStats.errorCount.toString())
                    StatRow("Local Memory Entries", uiState.chatStats.memoryCount.toString())
                }
            }

            // 3. Application Diagnostics & Device Tools Stage 5 Matrix
            item {
                AdminSectionCard(
                    icon = Icons.Rounded.Build,
                    title = "Application Diagnostics"
                ) {
                    StatRow("OS", uiState.diagnostics.androidVersion)
                    StatRow("Device", uiState.diagnostics.deviceModel)
                    StatRow("Network", if (uiState.diagnostics.isOnline) "Online (Validated)" else "Offline")
                    StatRow(
                        "Android Keystore",
                        if (uiState.diagnostics.keystoreAvailable) "Hardware/System Ready" else "Unavailable"
                    )
                    val bat = uiState.diagnostics.batterySnapshot
                    StatRow(
                        "Battery Telemetry",
                        if (bat.levelPercent >= 0) "${bat.levelPercent}% (${if (bat.isCharging) "Charging" else "Discharging"}, ${bat.temperatureCelsius}°C)" else "Unavailable"
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Stage 5 Device Tools Architecture:",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    uiState.diagnostics.deviceToolPorts.forEach { port ->
                        StatRow(port.capability.label, port.capability.stageLabel)
                    }
                }
            }

            // 4. AI Settings & Session Timeout
            item {
                AdminSectionCard(
                    icon = Icons.Rounded.Tune,
                    title = "AI & Session Configuration"
                ) {
                    val cfg = uiState.adminConfig
                    Text("Temperature: ${((cfg.temperature * 100).roundToInt() / 100f)}")
                    Slider(
                        value = cfg.temperature,
                        onValueChange = { value ->
                            onUpdateConfig { it.copy(temperature = value) }
                        },
                        valueRange = 0.0f..1.5f
                    )

                    Text("Max Output Tokens: ${cfg.maxOutputTokens}")
                    Slider(
                        value = cfg.maxOutputTokens.toFloat(),
                        onValueChange = { value ->
                            onUpdateConfig { it.copy(maxOutputTokens = value.roundToInt()) }
                        },
                        valueRange = 256f..4096f
                    )

                    Text("Context Window Messages: ${cfg.contextWindowMessages}")
                    Slider(
                        value = cfg.contextWindowMessages.toFloat(),
                        onValueChange = { value ->
                            onUpdateConfig { it.copy(contextWindowMessages = value.roundToInt()) }
                        },
                        valueRange = 2f..40f
                    )

                    Text("Admin Session Timeout: ${cfg.adminTimeoutMinutes} min")
                    Slider(
                        value = cfg.adminTimeoutMinutes.toFloat(),
                        onValueChange = { value ->
                            onUpdateConfig { it.copy(adminTimeoutMinutes = value.roundToInt().coerceIn(1, 30)) }
                        },
                        valueRange = 1f..30f
                    )

                    OutlinedTextField(
                        value = toneDraft,
                        onValueChange = {
                            onTouchActivity()
                            toneDraft = it
                        },
                        label = { Text("Custom Operator Directive (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onUpdateConfig { it.copy(customToneDirective = toneDraft.trim()) }
                        }
                    ) {
                        Text("Save Directive")
                    }
                }
            }

            // 5. Feature Configuration
            item {
                AdminSectionCard(
                    icon = Icons.Rounded.Memory,
                    title = "Feature Configuration"
                ) {
                    val cfg = uiState.adminConfig
                    FeatureToggleRow(
                        label = "3D GLB Avatar Renderer",
                        checked = cfg.enable3dAvatar,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(enable3dAvatar = v) } }
                    )
                    FeatureToggleRow(
                        label = "Voice Module Preview (Stage 2)",
                        checked = cfg.enableVoiceModulePreview,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(enableVoiceModulePreview = v) } }
                    )
                    FeatureToggleRow(
                        label = "Memory Architecture Preview (Stage 4)",
                        checked = cfg.enableMemoryArchitecturePreview,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(enableMemoryArchitecturePreview = v) } }
                    )
                    FeatureToggleRow(
                        label = "Device Tools Architecture (Stage 5)",
                        checked = cfg.enableDeviceToolsPreview,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(enableDeviceToolsPreview = v) } }
                    )
                }
            }

            // 6. Local Data Management
            item {
                AdminSectionCard(
                    icon = Icons.Rounded.Storage,
                    title = "Local Data Management"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pendingDestructiveAction = "chats" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusError)
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Wipe Chats", color = StatusError)
                        }
                        OutlinedButton(
                            onClick = { pendingDestructiveAction = "memories" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Wipe Memories", color = StatusError)
                        }
                    }
                    Button(
                        onClick = { pendingDestructiveAction = "prefs" },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reset Local Preferences & Encrypted Key")
                    }
                }
            }

            // 7. Security Transparency Note
            item {
                AdminSectionCard(
                    icon = Icons.Rounded.Security,
                    title = "Security Architecture Note"
                ) {
                    Text(
                        text = "Admin authentication runs 100% offline using salted PBKDF2-HMAC-SHA256 verification and automatic session timeouts. Gemini API credentials are encrypted at rest with Android Keystore AES-256-GCM. Note: client-side verification embedded inside an APK is designed for local privacy control and cannot prevent determined static reverse engineering.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    pendingDestructiveAction?.let { action ->
        val (title, body) = when (action) {
            "chats" -> "Wipe All Conversations" to "Permanently delete all local Room conversations and messages?"
            "memories" -> "Wipe Local Memories" to "Delete all entries from the Stage 4 memory table?"
            else -> "Reset Preferences" to "Clear all local DataStore settings and Keystore-encrypted API key?"
        }
        AlertDialog(
            onDismissRequest = { pendingDestructiveAction = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (action) {
                            "chats" -> onClearAllChats()
                            "memories" -> onClearAllMemories()
                            else -> onResetPreferences()
                        }
                        pendingDestructiveAction = null
                    }
                ) {
                    Text("Confirm", color = StatusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDestructiveAction = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    GlassmorphicPanel(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 780.dp),
        cornerRadiusDp = 20
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = ElectricCyan)
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FeatureToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
