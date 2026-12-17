package com.example.admin

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.ai.GeminiConnectionStatus
import com.example.ai.GeminiRepository
import com.example.ai.GeminiResult
import com.example.auth.AdminAuthManager
import com.example.auth.AdminSessionState
import com.example.auth.AdminVerifyResult
import com.example.auth.KeystoreCryptoManager
import com.example.data.AdminConfig
import com.example.data.ConversationRepository
import com.example.data.MemoryRepository
import com.example.data.PreferencesStore
import com.example.data.ZakPreferences
import com.example.utils.BatterySnapshot
import com.example.utils.DeviceToolPort
import com.example.utils.DeviceToolsRegistry
import com.example.utils.NetworkMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatStats(
    val conversationCount: Int = 0,
    val totalMessageCount: Int = 0,
    val userMessageCount: Int = 0,
    val errorCount: Int = 0,
    val memoryCount: Int = 0
)

data class AppDiagnostics(
    val appId: String = BuildConfig.APPLICATION_ID,
    val versionName: String = BuildConfig.VERSION_NAME,
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val keystoreAvailable: Boolean = false,
    val isOnline: Boolean = false,
    val batterySnapshot: BatterySnapshot = BatterySnapshot(-1, false, 0f),
    val deviceToolPorts: List<DeviceToolPort> = emptyList()
)

data class AdminUiState(
    val session: AdminSessionState = AdminSessionState(),
    val remainingSessionSeconds: Long = 0L,
    val loginError: String? = null,
    val lockoutRemainingSeconds: Long = 0L,
    val adminConfig: AdminConfig = AdminConfig(),
    val preferences: ZakPreferences = ZakPreferences(),
    val chatStats: ChatStats = ChatStats(),
    val diagnostics: AppDiagnostics = AppDiagnostics(),
    val connectionStatus: GeminiConnectionStatus = GeminiConnectionStatus.KEY_MISSING,
    val statusMessage: String? = null,
    val isTestingGemini: Boolean = false
)

class AdminViewModel(
    private val adminAuthManager: AdminAuthManager,
    private val preferencesStore: PreferencesStore,
    private val conversationRepository: ConversationRepository,
    private val memoryRepository: MemoryRepository,
    private val geminiRepository: GeminiRepository,
    private val cryptoManager: KeystoreCryptoManager,
    private val networkMonitor: NetworkMonitor,
    private val deviceToolsRegistry: DeviceToolsRegistry
) : ViewModel() {

    private data class AdminTransient(
        val loginError: String? = null,
        val lockoutRemainingSeconds: Long = 0L,
        val remainingSessionSeconds: Long = 0L,
        val statusMessage: String? = null,
        val isTestingGemini: Boolean = false,
        val lastTestStatus: GeminiConnectionStatus? = null
    )

    private val transient = MutableStateFlow(AdminTransient())

    init {
        viewModelScope.launch {
            preferencesStore.adminConfigFlow.collect { cfg ->
                adminAuthManager.setSessionTimeoutMinutes(cfg.adminTimeoutMinutes)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val sess = adminAuthManager.sessionState.value
                val lockoutLeft = if (sess.lockoutUntilMillis > now) {
                    ((sess.lockoutUntilMillis - now) / 1000L).coerceAtLeast(1L)
                } else {
                    0L
                }
                if (sess.isAuthenticated) {
                    val stillValid = adminAuthManager.checkSessionValidity(now)
                    val remaining = if (stillValid) adminAuthManager.sessionState.value.remainingSeconds(now) else 0L
                    transient.update {
                        it.copy(
                            remainingSessionSeconds = remaining,
                            lockoutRemainingSeconds = lockoutLeft,
                            loginError = if (!stillValid) "Admin session timed out for security." else it.loginError
                        )
                    }
                } else {
                    transient.update {
                        it.copy(
                            remainingSessionSeconds = 0L,
                            lockoutRemainingSeconds = lockoutLeft
                        )
                    }
                }
            }
        }
    }

    private val statsFlow = combine(
        conversationRepository.conversationCount,
        conversationRepository.totalMessageCount,
        conversationRepository.userMessageCount,
        conversationRepository.errorMessageCount,
        memoryRepository.memoryCount
    ) { convCount, msgCount, userCount, errCount, memCount ->
        ChatStats(
            conversationCount = convCount,
            totalMessageCount = msgCount,
            userMessageCount = userCount,
            errorCount = errCount,
            memoryCount = memCount
        )
    }

    val uiState: StateFlow<AdminUiState> = combine(
        adminAuthManager.sessionState,
        preferencesStore.adminConfigFlow,
        preferencesStore.preferencesFlow,
        statsFlow,
        networkMonitor.isOnline,
        transient
    ) { values ->
        val session = values[0] as AdminSessionState
        val adminConfig = values[1] as AdminConfig
        val prefs = values[2] as ZakPreferences
        val stats = values[3] as ChatStats
        val online = values[4] as Boolean
        val meta = values[5] as AdminTransient

        val hasBuildKey = BuildConfig.GEMINI_API_KEY.trim().let {
            it.isNotEmpty() && it != GeminiRepository.PLACEHOLDER_KEY
        }
        val hasKey = prefs.hasCustomEncryptedApiKey || hasBuildKey
        val connStatus = meta.lastTestStatus ?: when {
            !hasKey -> GeminiConnectionStatus.KEY_MISSING
            !online -> GeminiConnectionStatus.OFFLINE
            else -> GeminiConnectionStatus.CONNECTED
        }

        val diagnostics = AppDiagnostics(
            keystoreAvailable = cryptoManager.isKeystoreAvailable(),
            isOnline = online,
            batterySnapshot = deviceToolsRegistry.readBatterySnapshot(),
            deviceToolPorts = deviceToolsRegistry.getDeclaredPorts()
        )

        AdminUiState(
            session = session,
            remainingSessionSeconds = meta.remainingSessionSeconds,
            loginError = meta.loginError,
            lockoutRemainingSeconds = meta.lockoutRemainingSeconds,
            adminConfig = adminConfig,
            preferences = prefs,
            chatStats = stats,
            diagnostics = diagnostics,
            connectionStatus = connStatus,
            statusMessage = meta.statusMessage,
            isTestingGemini = meta.isTestingGemini
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AdminUiState()
    )

    fun login(passwordInput: String): Boolean {
        val result = adminAuthManager.verifyAndStartSession(passwordInput)
        return when (result) {
            is AdminVerifyResult.Success -> {
                transient.update {
                    it.copy(
                        loginError = null,
                        remainingSessionSeconds = adminAuthManager.sessionState.value.remainingSeconds()
                    )
                }
                true
            }
            is AdminVerifyResult.InvalidCredentials -> {
                transient.update {
                    it.copy(
                        loginError = "Access denied. Invalid credentials (${result.remainingAttempts} attempts remaining)."
                    )
                }
                false
            }
            is AdminVerifyResult.LockedOut -> {
                transient.update {
                    it.copy(
                        loginError = "Too many failed attempts. Locked for ${result.remainingSeconds}s.",
                        lockoutRemainingSeconds = result.remainingSeconds
                    )
                }
                false
            }
        }
    }

    fun touchActivity() {
        adminAuthManager.touchActivity()
    }

    fun logout() {
        adminAuthManager.logout()
        transient.update {
            it.copy(
                remainingSessionSeconds = 0L,
                statusMessage = null
            )
        }
    }

    fun clearLoginError() {
        transient.update { it.copy(loginError = null) }
    }

    fun updateAdminConfig(transform: (AdminConfig) -> AdminConfig) {
        if (!adminAuthManager.touchActivity()) return
        val next = transform(uiState.value.adminConfig)
        adminAuthManager.setSessionTimeoutMinutes(next.adminTimeoutMinutes)
        viewModelScope.launch {
            preferencesStore.updateAdminConfig(next)
            transient.update { it.copy(statusMessage = "Admin configuration saved locally.") }
        }
    }

    fun testGeminiDiagnostics() {
        if (!adminAuthManager.touchActivity()) return
        if (transient.value.isTestingGemini) return
        viewModelScope.launch {
            networkMonitor.refresh()
            transient.update { it.copy(isTestingGemini = true, statusMessage = "Testing Gemini API...") }
            val key = preferencesStore.resolveEffectiveGeminiApiKey()
            val modelId = uiState.value.preferences.selectedModel.modelId
            val online = networkMonitor.checkCurrentConnectivity()
            when (val res = geminiRepository.verifyConnectivity(key, modelId, online)) {
                is GeminiResult.Success -> {
                    transient.update {
                        it.copy(
                            isTestingGemini = false,
                            lastTestStatus = GeminiConnectionStatus.CONNECTED,
                            statusMessage = "Gemini API healthy ($modelId • ${res.latencyMs} ms)."
                        )
                    }
                }
                is GeminiResult.Failure.MissingApiKey -> {
                    transient.update {
                        it.copy(
                            isTestingGemini = false,
                            lastTestStatus = GeminiConnectionStatus.KEY_MISSING,
                            statusMessage = res.userMessage
                        )
                    }
                }
                is GeminiResult.Failure.NetworkOffline -> {
                    transient.update {
                        it.copy(
                            isTestingGemini = false,
                            lastTestStatus = GeminiConnectionStatus.OFFLINE,
                            statusMessage = res.userMessage
                        )
                    }
                }
                is GeminiResult.Failure -> {
                    transient.update {
                        it.copy(
                            isTestingGemini = false,
                            lastTestStatus = GeminiConnectionStatus.ERROR,
                            statusMessage = res.userMessage
                        )
                    }
                }
            }
        }
    }

    fun clearAllChats() {
        if (!adminAuthManager.touchActivity()) return
        viewModelScope.launch {
            conversationRepository.clearAllHistory()
            transient.update { it.copy(statusMessage = "All local conversations wiped.") }
        }
    }

    fun clearAllMemories() {
        if (!adminAuthManager.touchActivity()) return
        viewModelScope.launch {
            memoryRepository.clearAllMemories()
            transient.update { it.copy(statusMessage = "All local memories wiped.") }
        }
    }

    fun resetLocalPreferences() {
        if (!adminAuthManager.touchActivity()) return
        viewModelScope.launch {
            preferencesStore.resetAllPreferences()
            transient.update { it.copy(statusMessage = "Local preferences and encrypted key reset.") }
        }
    }

    class Factory(
        private val adminAuthManager: AdminAuthManager,
        private val preferencesStore: PreferencesStore,
        private val conversationRepository: ConversationRepository,
        private val memoryRepository: MemoryRepository,
        private val geminiRepository: GeminiRepository,
        private val cryptoManager: KeystoreCryptoManager,
        private val networkMonitor: NetworkMonitor,
        private val deviceToolsRegistry: DeviceToolsRegistry
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdminViewModel(
                adminAuthManager = adminAuthManager,
                preferencesStore = preferencesStore,
                conversationRepository = conversationRepository,
                memoryRepository = memoryRepository,
                geminiRepository = geminiRepository,
                cryptoManager = cryptoManager,
                networkMonitor = networkMonitor,
                deviceToolsRegistry = deviceToolsRegistry
            ) as T
        }
    }
}
