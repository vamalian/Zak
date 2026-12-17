package com.example.data

import android.content.Context
import com.example.ai.GeminiRepository
import com.example.auth.AdminAuthManager
import com.example.auth.KeystoreCryptoManager
import com.example.database.ZakDatabase
import com.example.utils.DeviceToolsRegistry
import com.example.utils.NetworkMonitor

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val cryptoManager: KeystoreCryptoManager by lazy { KeystoreCryptoManager() }
    val adminAuthManager: AdminAuthManager by lazy { AdminAuthManager() }
    val preferencesStore: PreferencesStore by lazy {
        PreferencesStore(appContext, cryptoManager)
    }
    val database: ZakDatabase by lazy { ZakDatabase.getInstance(appContext) }
    val conversationRepository: ConversationRepository by lazy {
        ConversationRepository(database.conversationDao(), database.messageDao())
    }
    val memoryRepository: MemoryRepository by lazy {
        MemoryRepository(database.memoryDao())
    }
    val geminiRepository: GeminiRepository by lazy { GeminiRepository() }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(appContext) }
    val deviceToolsRegistry: DeviceToolsRegistry by lazy { DeviceToolsRegistry(appContext) }
}
