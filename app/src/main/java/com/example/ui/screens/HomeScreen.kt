package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.GeminiConnectionStatus
import com.example.avatar.AvatarState
import com.example.avatar.ZakAvatarStage
import com.example.chat.ChatUiState
import com.example.data.ZakLanguage
import com.example.ui.components.ChatInputDock
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.ErrorRetryBanner
import com.example.ui.components.GlassmorphicPanel
import com.example.ui.components.ZakTopBar
import com.example.ui.theme.ElectricCyan
import com.example.utils.ZakStrings

@Composable
fun HomeScreen(
    uiState: ChatUiState,
    strings: ZakStrings,
    enable3dAvatar: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onMicClick: () -> Unit,
    onNewChat: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdminLogin: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val stateLabel = when (uiState.avatarState) {
        AvatarState.IDLE -> strings.stateIdle
        AvatarState.LISTENING -> strings.stateListening
        AvatarState.THINKING -> strings.stateThinking
        AvatarState.SPEAKING -> strings.stateSpeaking
    }

    val quickPrompts = if (uiState.preferences.language == ZakLanguage.URDU) {
        listOf(
            "آج کے کاموں کی فہرست ترتیب دیں",
            "مصنوعی ذہانت کیا ہے؟ مختصر بتائیں",
            "انگریزی ای میل لکھنے میں مدد کریں"
        )
    } else {
        listOf(
            "Summarize my priorities for today",
            "Draft a crisp executive email",
            "Explain quantum computing simply"
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        ZakTopBar(
            strings = strings,
            connectionStatus = uiState.connectionStatus,
            onSettingsClick = onOpenSettings,
            onAdminEntryClick = onOpenAdminLogin
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWideScreen = maxWidth >= 720.dp

            if (isWideScreen) {
                // Tablet / Landscape Two-Pane Layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ZakAvatarStage(
                            avatarState = uiState.avatarState,
                            expression = uiState.avatarExpression,
                            lipSyncAmplitude = uiState.lipSyncAmplitude,
                            stateLabel = stateLabel,
                            enable3dAvatar = enable3dAvatar,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = uiState.preferences.selectedModel.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        HomeConversationPane(
                            uiState = uiState,
                            strings = strings,
                            quickPrompts = quickPrompts,
                            onPromptClick = {
                                onInputChange(it)
                                onSend()
                            },
                            onOpenChat = onOpenChat,
                            onOpenHistory = onOpenHistory,
                            onOpenSettings = onOpenSettings,
                            onNewChat = onNewChat,
                            onSelectConversation = {
                                onSelectConversation(it)
                                onOpenChat()
                            },
                            onRetry = onRetry,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        AnimatedVisibility(visible = uiState.lastError != null) {
                            Column {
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
                            placeholder = strings.inputPlaceholder
                        )
                    }
                }
            } else {
                // Phone Portrait Layout
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ZakAvatarStage(
                        avatarState = uiState.avatarState,
                        expression = uiState.avatarExpression,
                        lipSyncAmplitude = uiState.lipSyncAmplitude,
                        stateLabel = stateLabel,
                        enable3dAvatar = enable3dAvatar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.46f)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    HomeConversationPane(
                        uiState = uiState,
                        strings = strings,
                        quickPrompts = quickPrompts,
                        onPromptClick = {
                            onInputChange(it)
                            onSend()
                        },
                        onOpenChat = onOpenChat,
                        onOpenHistory = onOpenHistory,
                        onOpenSettings = onOpenSettings,
                        onNewChat = onNewChat,
                        onSelectConversation = {
                            onSelectConversation(it)
                            onOpenChat()
                        },
                        onRetry = onRetry,
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    AnimatedVisibility(visible = uiState.lastError != null) {
                        Column(modifier = Modifier.widthIn(max = 600.dp)) {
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
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeConversationPane(
    uiState: ChatUiState,
    strings: ZakStrings,
    quickPrompts: List<String>,
    onPromptClick: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick action bar: New Chat / History / Full Chat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(
                    onClick = onNewChat,
                    label = { Text(strings.newChat, style = MaterialTheme.typography.labelLarge) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AddComment,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier.testTag("home_new_chat_chip")
                )
                AssistChip(
                    onClick = onOpenHistory,
                    label = {
                        Text(
                            "${strings.navHistory} (${uiState.conversations.size})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier.testTag("home_history_chip")
                )
            }

            if (uiState.messages.isNotEmpty()) {
                TextButton(onClick = onOpenChat) {
                    Text(
                        text = strings.navChat,
                        color = ElectricCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (uiState.connectionStatus == GeminiConnectionStatus.KEY_MISSING) {
            GlassmorphicPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSettings),
                cornerRadiusDp = 16
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = ElectricCyan
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.statusKeyMissing,
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )
                        Text(
                            text = "Tap to configure your Gemini API key securely with Android Keystore.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Conversation response display or welcome & recent threads
        if (uiState.messages.isNotEmpty()) {
            GlassmorphicPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                cornerRadiusDp = 20
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
        } else {
            GlassmorphicPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                cornerRadiusDp = 20
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.homeWelcomeTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.homeWelcomeBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (uiState.conversations.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.navHistory.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(uiState.conversations.take(5), key = { it.id }) { conv ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .width(170.dp)
                                            .clickable { onSelectConversation(conv.id) }
                                    ) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPrompts) { prompt ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.clickable { onPromptClick(prompt) }
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
