package com.example.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiConnectionStatus
import com.example.ai.GeminiContent
import com.example.ai.GeminiPart
import com.example.ai.GeminiRepository
import com.example.ai.GeminiResult
import com.example.ai.ZakPersonality
import com.example.avatar.AvatarExpression
import com.example.avatar.AvatarState
import com.example.avatar.LipSyncDriver
import com.example.data.AdminConfig
import com.example.data.ConversationRepository
import com.example.data.PreferencesStore
import com.example.data.ZakPreferences
import com.example.database.ConversationEntity
import com.example.database.MessageEntity
import com.example.utils.NetworkMonitor
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
    val activeConversationId: Long? = null,
    val conversations: List<ConversationEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val inputDraft: String = "",
    val isLoading: Boolean = false,
    val avatarState: AvatarState = AvatarState.IDLE,
    val avatarExpression: AvatarExpression = AvatarExpression.NEUTRAL,
    val lipSyncAmplitude: Float = 0f,
    val connectionStatus: GeminiConnectionStatus = GeminiConnectionStatus.KEY_MISSING,
    val lastError: String? = null,
    val lastFailedPrompt: String? = null,
    val lastLatencyMs: Long? = null,
    val lastTokenCount: Int? = null,
    val preferences: ZakPreferences = ZakPreferences(),
    val isOnline: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val conversationRepository: ConversationRepository,
    private val geminiRepository: GeminiRepository,
    private val preferencesStore: PreferencesStore,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val lipSyncDriver = LipSyncDriver()
    private val activeConversationId = MutableStateFlow<Long?>(null)
    private val transientMessages = MutableStateFlow<List<MessageEntity>>(emptyList())
    private val transientState = MutableStateFlow(TransientChatMeta())

    private var lipSyncJob: Job? = null

    private data class TransientChatMeta(
        val inputDraft: String = "",
        val isLoading: Boolean = false,
        val avatarState: AvatarState = AvatarState.IDLE,
        val avatarExpression: AvatarExpression = AvatarExpression.NEUTRAL,
        val lastError: String? = null,
        val lastFailedPrompt: String? = null,
        val lastLatencyMs: Long? = null,
        val lastTokenCount: Int? = null,
        val lastApiErrorOccurred: Boolean = false
    )

    private val activeMessagesFlow = activeConversationId.flatMapLatest { id ->
        if (id == null) transientMessages else conversationRepository.observeMessages(id)
    }

    val uiState: StateFlow<ChatUiState> = combine(
        activeConversationId,
        conversationRepository.conversations,
        activeMessagesFlow,
        transientState,
        lipSyncDriver.amplitude,
        preferencesStore.preferencesFlow,
        networkMonitor.isOnline
    ) { values ->
        val convId = values[0] as Long?
        @Suppress("UNCHECKED_CAST")
        val convList = values[1] as List<ConversationEntity>
        @Suppress("UNCHECKED_CAST")
        val msgs = values[2] as List<MessageEntity>
        val meta = values[3] as TransientChatMeta
        val lipAmp = values[4] as Float
        val prefs = values[5] as ZakPreferences
        val online = values[6] as Boolean

        val hasKey = prefs.hasCustomEncryptedApiKey || hasBuildFallbackKey()
        val connStatus = when {
            !hasKey -> GeminiConnectionStatus.KEY_MISSING
            !online -> GeminiConnectionStatus.OFFLINE
            meta.lastApiErrorOccurred -> GeminiConnectionStatus.ERROR
            else -> GeminiConnectionStatus.CONNECTED
        }

        ChatUiState(
            activeConversationId = convId,
            conversations = convList,
            messages = msgs,
            inputDraft = meta.inputDraft,
            isLoading = meta.isLoading,
            avatarState = meta.avatarState,
            avatarExpression = meta.avatarExpression,
            lipSyncAmplitude = lipAmp,
            connectionStatus = connStatus,
            lastError = meta.lastError,
            lastFailedPrompt = meta.lastFailedPrompt,
            lastLatencyMs = meta.lastLatencyMs,
            lastTokenCount = meta.lastTokenCount,
            preferences = prefs,
            isOnline = online
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChatUiState()
    )

    private val adminConfigState: StateFlow<AdminConfig> = preferencesStore.adminConfigFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AdminConfig()
        )

    private fun hasBuildFallbackKey(): Boolean {
        val key = com.example.BuildConfig.GEMINI_API_KEY.trim()
        return key.isNotEmpty() && key != GeminiRepository.PLACEHOLDER_KEY
    }

    fun onInputChanged(newText: String) {
        transientState.update { meta ->
            val nextAvatar = when {
                meta.isLoading -> AvatarState.THINKING
                newText.isNotBlank() -> AvatarState.LISTENING
                else -> AvatarState.IDLE
            }
            val nextExpr = if (newText.isNotBlank() && !meta.isLoading) {
                AvatarExpression.ATTENTIVE
            } else if (!meta.isLoading) {
                AvatarExpression.NEUTRAL
            } else {
                meta.avatarExpression
            }
            meta.copy(
                inputDraft = newText,
                avatarState = nextAvatar,
                avatarExpression = nextExpr
            )
        }
    }

    fun sendMessage(overridePrompt: String? = null) {
        val prompt = (overridePrompt ?: transientState.value.inputDraft).trim()
        if (prompt.isEmpty() || transientState.value.isLoading) return

        lipSyncJob?.cancel()
        lipSyncDriver.reset()

        viewModelScope.launch {
            networkMonitor.refresh()
            val prefs = uiState.value.preferences
            val adminCfg = adminConfigState.value
            val persistToRoom = prefs.saveConversationHistory

            transientState.update {
                it.copy(
                    inputDraft = if (overridePrompt == null) "" else it.inputDraft,
                    isLoading = true,
                    avatarState = AvatarState.THINKING,
                    avatarExpression = AvatarExpression.ANALYTICAL,
                    lastError = null,
                    lastFailedPrompt = null,
                    lastApiErrorOccurred = false
                )
            }

            var targetConvId = activeConversationId.value
            if (persistToRoom) {
                if (targetConvId == null) {
                    targetConvId = conversationRepository.createConversation(
                        title = buildConversationTitle(prompt),
                        languageCode = prefs.language.code,
                        modelId = prefs.selectedModel.modelId
                    )
                    activeConversationId.value = targetConvId
                }
                conversationRepository.addMessage(
                    conversationId = targetConvId,
                    role = "user",
                    content = prompt
                )
            } else {
                val localUserMsg = MessageEntity(
                    id = System.currentTimeMillis(),
                    conversationId = -1L,
                    role = "user",
                    content = prompt
                )
                transientMessages.update { it + localUserMsg }
            }

            // Build context window from saved or transient history
            val historyMessages = if (persistToRoom && targetConvId != null) {
                conversationRepository.getMessages(targetConvId)
            } else {
                transientMessages.value
            }

            val contextContents = historyMessages
                .filter { !it.isError }
                .takeLast(adminCfg.contextWindowMessages.coerceIn(2, 50))
                .map { msg ->
                    GeminiContent(
                        role = if (msg.role == "model") "model" else "user",
                        parts = listOf(GeminiPart(text = msg.content))
                    )
                }

            val apiKey = preferencesStore.resolveEffectiveGeminiApiKey()
            val systemPrompt = ZakPersonality.buildSystemPrompt(
                language = prefs.language,
                customToneNote = adminCfg.customToneDirective
            )

            val result = geminiRepository.generateReply(
                apiKey = apiKey,
                modelId = prefs.selectedModel.modelId,
                systemPrompt = systemPrompt,
                conversationHistory = contextContents,
                temperature = adminCfg.temperature,
                maxOutputTokens = adminCfg.maxOutputTokens,
                isOnline = networkMonitor.checkCurrentConnectivity()
            )

            when (result) {
                is GeminiResult.Success -> {
                    if (persistToRoom && targetConvId != null) {
                        conversationRepository.addMessage(
                            conversationId = targetConvId,
                            role = "model",
                            content = result.replyText
                        )
                    } else {
                        val replyMsg = MessageEntity(
                            id = System.currentTimeMillis() + 1L,
                            conversationId = -1L,
                            role = "model",
                            content = result.replyText
                        )
                        transientMessages.update { it + replyMsg }
                    }

                    transientState.update {
                        it.copy(
                            isLoading = false,
                            avatarState = AvatarState.SPEAKING,
                            avatarExpression = AvatarExpression.CONFIDENT,
                            lastError = null,
                            lastFailedPrompt = null,
                            lastLatencyMs = result.latencyMs,
                            lastTokenCount = result.totalTokens,
                            lastApiErrorOccurred = false
                        )
                    }
                    runSpeechCadenceEnvelope(result.replyText)
                }
                is GeminiResult.Failure -> {
                    if (persistToRoom && targetConvId != null) {
                        conversationRepository.addMessage(
                            conversationId = targetConvId,
                            role = "model",
                            content = result.userMessage,
                            isError = true
                        )
                    } else {
                        val errMsg = MessageEntity(
                            id = System.currentTimeMillis() + 1L,
                            conversationId = -1L,
                            role = "model",
                            content = result.userMessage,
                            isError = true
                        )
                        transientMessages.update { it + errMsg }
                    }

                    transientState.update {
                        it.copy(
                            isLoading = false,
                            avatarState = AvatarState.IDLE,
                            avatarExpression = AvatarExpression.ALERT,
                            lastError = result.userMessage,
                            lastFailedPrompt = prompt,
                            lastApiErrorOccurred = result !is GeminiResult.Failure.MissingApiKey
                        )
                    }
                }
            }
        }
    }

    fun retryLastFailedMessage() {
        val failedPrompt = transientState.value.lastFailedPrompt ?: return
        sendMessage(overridePrompt = failedPrompt)
    }

    fun dismissError() {
        transientState.update {
            it.copy(
                lastError = null,
                avatarExpression = AvatarExpression.NEUTRAL
            )
        }
    }

    fun startNewConversation() {
        lipSyncJob?.cancel()
        lipSyncDriver.reset()
        activeConversationId.value = null
        transientMessages.value = emptyList()
        transientState.update {
            TransientChatMeta()
        }
    }

    fun selectConversation(conversationId: Long) {
        lipSyncJob?.cancel()
        lipSyncDriver.reset()
        activeConversationId.value = conversationId
        transientMessages.value = emptyList()
        transientState.update {
            it.copy(
                lastError = null,
                lastFailedPrompt = null,
                avatarState = AvatarState.IDLE,
                avatarExpression = AvatarExpression.NEUTRAL
            )
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            conversationRepository.deleteConversation(conversationId)
            if (activeConversationId.value == conversationId) {
                activeConversationId.value = null
                transientMessages.value = emptyList()
            }
        }
    }

    fun clearCurrentChat() {
        val id = activeConversationId.value
        lipSyncJob?.cancel()
        lipSyncDriver.reset()
        if (id == null) {
            transientMessages.value = emptyList()
            transientState.update { it.copy(lastError = null, lastFailedPrompt = null) }
        } else {
            viewModelScope.launch {
                conversationRepository.deleteConversation(id)
                activeConversationId.value = null
            }
        }
    }

    fun clearAllHistory() {
        lipSyncJob?.cancel()
        lipSyncDriver.reset()
        viewModelScope.launch {
            conversationRepository.clearAllHistory()
            activeConversationId.value = null
            transientMessages.value = emptyList()
            transientState.update { TransientChatMeta() }
        }
    }

    fun refreshConnectivity() {
        networkMonitor.refresh()
    }

    private fun runSpeechCadenceEnvelope(replyText: String) {
        lipSyncJob?.cancel()
        lipSyncJob = viewModelScope.launch {
            val durationMs = (replyText.length * 22L).coerceIn(1400L, 4200L)
            val stepMs = 45L
            var elapsed = 0L
            while (elapsed < durationMs) {
                val t = elapsed / 1000f
                val envelope = (0.35f + 0.55f * abs(sin(t * 11.5f) * sin(t * 4.3f + 0.7f)))
                    .coerceIn(0.1f, 0.95f)
                lipSyncDriver.feedAudioAmplitude(envelope)
                delay(stepMs)
                elapsed += stepMs
            }
            lipSyncDriver.reset()
            transientState.update {
                if (!it.isLoading) {
                    it.copy(
                        avatarState = AvatarState.IDLE,
                        avatarExpression = AvatarExpression.FRIENDLY
                    )
                } else {
                    it
                }
            }
        }
    }

    private fun buildConversationTitle(prompt: String): String {
        val singleLine = prompt.replace("\n", " ").trim()
        return if (singleLine.length <= 42) singleLine else singleLine.take(39) + "..."
    }

    class Factory(
        private val conversationRepository: ConversationRepository,
        private val geminiRepository: GeminiRepository,
        private val preferencesStore: PreferencesStore,
        private val networkMonitor: NetworkMonitor
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(
                conversationRepository = conversationRepository,
                geminiRepository = geminiRepository,
                preferencesStore = preferencesStore,
                networkMonitor = networkMonitor
            ) as T
        }
    }
}
