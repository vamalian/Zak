package com.example.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiConnectionStatus
import com.example.ai.GeminiRepository
import com.example.ai.GeminiResult
import com.example.auth.KeystoreCryptoManager
import com.example.data.ConversationRepository
import com.example.data.MemoryRepository
import com.example.data.PreferencesStore
import com.example.data.ZakLanguage
import com.example.data.ZakModelOption
import com.example.data.ZakPreferences
import com.example.database.MemoryEntity
import com.example.ui.theme.ZakThemeMode
import com.example.utils.NetworkMonitor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: ZakPreferences = ZakPreferences(),
    val memories: List<MemoryEntity> = emptyList(),
    val isOnline: Boolean = true,
    val keystoreSupported: Boolean = true,
    val isTestingConnection: Boolean = false,
    val connectionMessage: String? = null,
    val connectionStatus: GeminiConnectionStatus = GeminiConnectionStatus.KEY_MISSING,
    val apiKeyFeedback: String? = null
)

class SettingsViewModel(
    private val preferencesStore: PreferencesStore,
    private val conversationRepository: ConversationRepository,
    private val memoryRepository: MemoryRepository,
    private val geminiRepository: GeminiRepository,
    private val cryptoManager: KeystoreCryptoManager,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private data class SettingsActionState(
        val isTesting: Boolean = false,
        val connectionMessage: String? = null,
        val lastTestStatus: GeminiConnectionStatus? = null,
        val apiKeyFeedback: String? = null
    )

    private val actionState = MutableStateFlow(SettingsActionState())

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesStore.preferencesFlow,
        memoryRepository.allMemories,
        networkMonitor.isOnline,
        actionState
    ) { prefs, memories, online, actions ->
        val hasBuildKey = com.example.BuildConfig.GEMINI_API_KEY.trim().let {
            it.isNotEmpty() && it != GeminiRepository.PLACEHOLDER_KEY
        }
        val hasKey = prefs.hasCustomEncryptedApiKey || hasBuildKey
        val derivedStatus = actions.lastTestStatus ?: when {
            !hasKey -> GeminiConnectionStatus.KEY_MISSING
            !online -> GeminiConnectionStatus.OFFLINE
            else -> GeminiConnectionStatus.CONNECTED
        }

        SettingsUiState(
            preferences = prefs,
            memories = memories,
            isOnline = online,
            keystoreSupported = cryptoManager.isKeystoreAvailable(),
            isTestingConnection = actions.isTesting,
            connectionMessage = actions.connectionMessage,
            connectionStatus = derivedStatus,
            apiKeyFeedback = actions.apiKeyFeedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun saveApiKey(rawKey: String) {
        viewModelScope.launch {
            val result = preferencesStore.saveGeminiApiKey(rawKey)
            if (result.isSuccess) {
                actionState.update {
                    it.copy(
                        apiKeyFeedback = if (rawKey.isBlank()) {
                            "Custom encrypted API key cleared."
                        } else {
                            "API key encrypted with Android Keystore and saved locally."
                        },
                        lastTestStatus = null,
                        connectionMessage = null
                    )
                }
            } else {
                actionState.update {
                    it.copy(
                        apiKeyFeedback = "Unable to encrypt API key on this device Keystore."
                    )
                }
            }
        }
    }

    fun clearCustomApiKey() {
        viewModelScope.launch {
            preferencesStore.clearCustomGeminiApiKey()
            actionState.update {
                it.copy(
                    apiKeyFeedback = "Stored custom API key removed.",
                    lastTestStatus = null,
                    connectionMessage = null
                )
            }
        }
    }

    fun testGeminiConnection() {
        if (actionState.value.isTesting) return
        viewModelScope.launch {
            networkMonitor.refresh()
            actionState.update {
                it.copy(isTesting = true, connectionMessage = "Verifying Gemini API link...")
            }
            val apiKey = preferencesStore.resolveEffectiveGeminiApiKey()
            val modelId = uiState.value.preferences.selectedModel.modelId
            val online = networkMonitor.checkCurrentConnectivity()

            when (val res = geminiRepository.verifyConnectivity(apiKey, modelId, online)) {
                is GeminiResult.Success -> {
                    actionState.update {
                        it.copy(
                            isTesting = false,
                            lastTestStatus = GeminiConnectionStatus.CONNECTED,
                            connectionMessage = "Verified ($modelId • ${res.latencyMs} ms)"
                        )
                    }
                }
                is GeminiResult.Failure.MissingApiKey -> {
                    actionState.update {
                        it.copy(
                            isTesting = false,
                            lastTestStatus = GeminiConnectionStatus.KEY_MISSING,
                            connectionMessage = res.userMessage
                        )
                    }
                }
                is GeminiResult.Failure.NetworkOffline -> {
                    actionState.update {
                        it.copy(
                            isTesting = false,
                            lastTestStatus = GeminiConnectionStatus.OFFLINE,
                            connectionMessage = res.userMessage
                        )
                    }
                }
                is GeminiResult.Failure -> {
                    actionState.update {
                        it.copy(
                            isTesting = false,
                            lastTestStatus = GeminiConnectionStatus.ERROR,
                            connectionMessage = res.userMessage
                        )
                    }
                }
            }
        }
    }

    fun setModel(model: ZakModelOption) {
        viewModelScope.launch {
            preferencesStore.setModel(model)
            actionState.update { it.copy(lastTestStatus = null, connectionMessage = null) }
        }
    }

    fun setTheme(mode: ZakThemeMode) {
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun setLanguage(language: ZakLanguage) {
        viewModelScope.launch { preferencesStore.setLanguage(language) }
    }

    fun setSaveHistory(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setSaveConversationHistory(enabled) }
    }

    fun setParticlesEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setParticlesEnabled(enabled) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { conversationRepository.clearAllHistory() }
    }

    fun addMemoryNote(title: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            memoryRepository.saveMemory(
                category = "preference",
                title = title.trim(),
                content = content.trim()
            )
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { memoryRepository.deleteMemory(id) }
    }

    fun clearFeedback() {
        actionState.update { it.copy(apiKeyFeedback = null) }
    }

    class Factory(
        private val preferencesStore: PreferencesStore,
        private val conversationRepository: ConversationRepository,
        private val memoryRepository: MemoryRepository,
        private val geminiRepository: GeminiRepository,
        private val cryptoManager: KeystoreCryptoManager,
        private val networkMonitor: NetworkMonitor
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                preferencesStore = preferencesStore,
                conversationRepository = conversationRepository,
                memoryRepository = memoryRepository,
                geminiRepository = geminiRepository,
                cryptoManager = cryptoManager,
                networkMonitor = networkMonitor
            ) as T
        }
    }
}
