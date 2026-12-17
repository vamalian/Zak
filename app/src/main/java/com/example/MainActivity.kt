package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.admin.AdminViewModel
import com.example.chat.ChatViewModel
import com.example.data.AppContainer
import com.example.navigation.ZakAppRoot
import com.example.settings.SettingsViewModel

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        appContainer = AppContainer(applicationContext)

        val chatViewModel = ViewModelProvider(
            this,
            ChatViewModel.Factory(
                conversationRepository = appContainer.conversationRepository,
                geminiRepository = appContainer.geminiRepository,
                preferencesStore = appContainer.preferencesStore,
                networkMonitor = appContainer.networkMonitor
            )
        )[ChatViewModel::class.java]

        val settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModel.Factory(
                preferencesStore = appContainer.preferencesStore,
                conversationRepository = appContainer.conversationRepository,
                memoryRepository = appContainer.memoryRepository,
                geminiRepository = appContainer.geminiRepository,
                cryptoManager = appContainer.cryptoManager,
                networkMonitor = appContainer.networkMonitor
            )
        )[SettingsViewModel::class.java]

        val adminViewModel = ViewModelProvider(
            this,
            AdminViewModel.Factory(
                adminAuthManager = appContainer.adminAuthManager,
                preferencesStore = appContainer.preferencesStore,
                conversationRepository = appContainer.conversationRepository,
                memoryRepository = appContainer.memoryRepository,
                geminiRepository = appContainer.geminiRepository,
                cryptoManager = appContainer.cryptoManager,
                networkMonitor = appContainer.networkMonitor,
                deviceToolsRegistry = appContainer.deviceToolsRegistry
            )
        )[AdminViewModel::class.java]

        setContent {
            ZakAppRoot(
                chatViewModel = chatViewModel,
                settingsViewModel = settingsViewModel,
                adminViewModel = adminViewModel
            )
        }
    }
}
