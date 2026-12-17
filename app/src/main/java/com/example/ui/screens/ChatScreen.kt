package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.avatar.AvatarState
import com.example.avatar.ZakAvatarStage
import com.example.chat.ChatUiState
import com.example.ui.components.ChatInputDock
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.ErrorRetryBanner
import com.example.ui.components.GlassmorphicPanel
import com.example.ui.theme.ElectricCyan
import com.example.utils.ZakStrings

@Composable
fun ChatScreen(
    uiState: ChatUiState,
    strings: ZakStrings,
    enable3dAvatar: Boolean,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onMicClick: () -> Unit,
    onNewChat: () -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val stateLabel = when (uiState.avatarState) {
        AvatarState.IDLE -> strings.stateIdle
        AvatarState.LISTENING -> strings.stateListening
        AvatarState.THINKING -> strings.stateThinking
        AvatarState.SPEAKING -> strings.stateSpeaking
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Chat Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Column {
                    Text(
                        text = "ZAK ${strings.navChat}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = uiState.preferences.selectedModel.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                ConnectionStatusPill(status = uiState.connectionStatus, strings = strings)
                IconButton(onClick = onNewChat, modifier = Modifier.testTag("chat_new_button")) {
                    Icon(
                        imageVector = Icons.Rounded.AddComment,
                        contentDescription = stringResource(R.string.cd_new_chat)
                    )
                }
                IconButton(
                    onClick = onClearChat,
                    enabled = uiState.messages.isNotEmpty(),
                    modifier = Modifier.testTag("chat_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = strings.clearChat
                    )
                }
            }
        }

        if (uiState.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = ElectricCyan
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 720.dp
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isWide) {
                    ZakAvatarStage(
                        avatarState = uiState.avatarState,
                        expression = uiState.avatarExpression,
                        lipSyncAmplitude = uiState.lipSyncAmplitude,
                        stateLabel = stateLabel,
                        enable3dAvatar = enable3dAvatar,
                        modifier = Modifier
                            .weight(0.36f)
                            .fillMaxHeight()
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(if (isWide) 0.64f else 1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isWide) {
                        // Compact live status ribbon on phones
                        GlassmorphicPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp),
                            cornerRadiusDp = 16
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ZAK • $stateLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                                uiState.lastLatencyMs?.let { ms ->
                                    Text(
                                        text = "${ms} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    GlassmorphicPanel(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        cornerRadiusDp = 20
                    ) {
                        if (uiState.messages.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = strings.homeWelcomeTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = strings.homeWelcomeBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(uiState.messages, key = { it.id }) { msg ->
                                    ChatMessageBubble(
                                        message = msg,
                                        onRetryClick = if (msg.isError && uiState.lastFailedPrompt != null) onRetry else null,
                                        retryLabel = strings.retry
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    AnimatedVisibility(visible = uiState.lastError != null) {
                        Column(modifier = Modifier.widthIn(max = 680.dp)) {
                            ErrorRetryBanner(
                                errorText = uiState.lastError.orEmpty(),
                                retryLabel = strings.retry,
                                onRetry = if (uiState.lastFailedPrompt != null) onRetry else null,
                                onDismiss = onDismissError
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    ChatInputDock(
                        value = uiState.inputDraft,
                        onValueChange = onInputChange,
                        onSend = onSend,
                        onMicClick = onMicClick,
                        isLoading = uiState.isLoading,
                        placeholder = strings.inputPlaceholder,
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}
