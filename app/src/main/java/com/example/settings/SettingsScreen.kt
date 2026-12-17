package com.example.settings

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.avatar.VoiceArchitectureCatalog
import com.example.data.ZakLanguage
import com.example.data.ZakModelOption
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.GlassmorphicPanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.ZakThemeMode
import com.example.utils.ZakStrings

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    strings: ZakStrings,
    onSaveApiKey: (String) -> Unit,
    onClearCustomApiKey: () -> Unit,
    onTestConnection: () -> Unit,
    onSelectModel: (ZakModelOption) -> Unit,
    onSelectTheme: (ZakThemeMode) -> Unit,
    onSelectLanguage: (ZakLanguage) -> Unit,
    onToggleSaveHistory: (Boolean) -> Unit,
    onToggleParticles: (Boolean) -> Unit,
    onClearAllHistory: () -> Unit,
    onAddMemoryNote: (String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var memoryTitle by remember { mutableStateOf("") }
    var memoryContent by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium
                )
                ConnectionStatusPill(status = uiState.connectionStatus, strings = strings)
            }
        }

        // 1. Gemini API Configuration & Connection Status
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Key,
                title = "Gemini API & Connection Status"
            ) {
                Text(
                    text = if (uiState.preferences.hasCustomEncryptedApiKey) {
                        "Custom API key is encrypted with Android Keystore and stored locally."
                    } else {
                        "Enter a Gemini API key to activate ZAK AI chat. Stored encrypted via Android Keystore."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Gemini API Key") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(R.string.cd_toggle_password)
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_api_key_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveApiKey(apiKeyInput)
                            apiKeyInput = ""
                        },
                        enabled = apiKeyInput.isNotBlank(),
                        modifier = Modifier.testTag("settings_save_api_key_button")
                    ) {
                        Text("Save Encrypted")
                    }
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = !uiState.isTestingConnection,
                        modifier = Modifier.testTag("settings_test_connection_button")
                    ) {
                        if (uiState.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Test Link")
                        }
                    }
                    if (uiState.preferences.hasCustomEncryptedApiKey) {
                        TextButton(onClick = onClearCustomApiKey) {
                            Text("Remove", color = StatusError)
                        }
                    }
                }

                uiState.apiKeyFeedback?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
                uiState.connectionMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // 2. Model Selection
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Psychology,
                title = "Gemini Model Selection"
            ) {
                ZakModelOption.entries.forEach { option ->
                    val selected = option == uiState.preferences.selectedModel
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(option.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                option.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectModel(option) },
                            label = { Text(if (selected) "Active" else "Select") }
                        )
                    }
                }
            }
        }

        // 3. Language (English & Urdu)
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Language,
                title = "Language / زبان"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZakLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = lang == uiState.preferences.language,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text("${lang.displayName} (${lang.nativeName})") },
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
                        )
                    }
                }
            }
        }

        // 4. Theme & Visual Atmosphere
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Palette,
                title = "Theme & Holographic FX"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZakThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ZakThemeMode.MIDNIGHT_CYBER -> "Midnight"
                            ZakThemeMode.DEEP_OBSIDIAN -> "Obsidian"
                            ZakThemeMode.DAYLIGHT_TECH -> "Daylight"
                        }
                        FilterChip(
                            selected = mode == uiState.preferences.themeMode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Subtle Holographic Particles", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = uiState.preferences.holographicParticlesEnabled,
                        onCheckedChange = onToggleParticles
                    )
                }
            }
        }

        // 5. Privacy Controls
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Security,
                title = "Privacy & Local Storage"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Save Conversation History", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Persist chats locally on-device using Room SQLite.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.preferences.saveConversationHistory,
                        onCheckedChange = onToggleSaveHistory
                    )
                }
                OutlinedButton(onClick = onClearAllHistory) {
                    Text(strings.clearAllHistory, color = StatusError)
                }
            }
        }

        // 6. Voice Settings Placeholder (Stage 2)
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.GraphicEq,
                title = "Voice Settings (Stage 2 Architecture)"
            ) {
                VoiceArchitectureCatalog.getOverview().forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(item.title, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            item.stage,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }

        // 7. Memory Settings Placeholder (Stage 4 Room Schema)
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Memory,
                title = "Memory Architecture (Stage 4 Preview)"
            ) {
                Text(
                    text = "Local Room memory table is prepared for approved preferences & facts (${uiState.memories.size} stored).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = memoryTitle,
                        onValueChange = { memoryTitle = it },
                        label = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.weight(0.4f)
                    )
                    OutlinedTextField(
                        value = memoryContent,
                        onValueChange = { memoryContent = it },
                        label = { Text("Preference / Note") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Button(
                    onClick = {
                        onAddMemoryNote(memoryTitle, memoryContent)
                        memoryTitle = ""
                        memoryContent = ""
                    },
                    enabled = memoryTitle.isNotBlank() && memoryContent.isNotBlank()
                ) {
                    Text("Save Local Memory")
                }
                uiState.memories.forEach { mem ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mem.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                mem.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteMemory(mem.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete memory",
                                tint = StatusError
                            )
                        }
                    }
                }
            }
        }

        // 8. About ZAK
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Info,
                title = "About ZAK AI"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricCyan)
                    Text(
                        text = "ZAK AI — Stage 1 Foundation (v1.0)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "Native Kotlin & Jetpack Compose personal assistant with OpenGL ES 3.0 GLB 3D hologram, Gemini API integration, Room local storage, and offline operator controls.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Keystore Encryption Available: ${if (uiState.keystoreSupported) "Hardware/System Active" else "Unavailable"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    GlassmorphicPanel(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp),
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
