package com.example.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.admin.AdminDashboardScreen
import com.example.admin.AdminLoginScreen
import com.example.admin.AdminViewModel
import com.example.chat.ChatViewModel
import com.example.settings.SettingsScreen
import com.example.settings.SettingsViewModel
import com.example.ui.components.VoiceArchitectureBottomSheet
import com.example.ui.components.ZakHolographicBackground
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.ZakAiTheme
import com.example.utils.LocalizationHelper

object ZakRoutes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val ADMIN_LOGIN = "admin_login"
    const val ADMIN_DASHBOARD = "admin_dashboard"
}

private data class TopLevelNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun ZakAppRoot(
    chatViewModel: ChatViewModel,
    settingsViewModel: SettingsViewModel,
    adminViewModel: AdminViewModel
) {
    val chatState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val adminState by adminViewModel.uiState.collectAsStateWithLifecycle()

    val prefs = chatState.preferences
    val strings = remember(prefs.language) { LocalizationHelper.getStrings(prefs.language) }
    val layoutDirection = if (strings.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var showVoiceSheet by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route ?: ZakRoutes.HOME

    val isAdminRoute = currentRoute == ZakRoutes.ADMIN_LOGIN || currentRoute == ZakRoutes.ADMIN_DASHBOARD

    val topLevelItems = remember(strings) {
        listOf(
            TopLevelNavItem(
                route = ZakRoutes.HOME,
                label = strings.navHome,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home
            ),
            TopLevelNavItem(
                route = ZakRoutes.CHAT,
                label = strings.navChat,
                selectedIcon = Icons.Rounded.ChatBubble,
                unselectedIcon = Icons.Outlined.ChatBubbleOutline
            ),
            TopLevelNavItem(
                route = ZakRoutes.HISTORY,
                label = strings.navHistory,
                selectedIcon = Icons.Rounded.History,
                unselectedIcon = Icons.Outlined.History
            ),
            TopLevelNavItem(
                route = ZakRoutes.SETTINGS,
                label = strings.navSettings,
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings
            )
        )
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        ZakAiTheme(themeMode = prefs.themeMode) {
            ZakHolographicBackground(
                themeMode = prefs.themeMode,
                particlesEnabled = prefs.holographicParticlesEnabled
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!isAdminRoute && !useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    topLevelItems.forEach { item ->
                                        val selected = currentDestination?.hierarchy?.any {
                                            it.route == item.route
                                        } == true
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTopLevel(item.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            },
                                            label = { Text(item.label) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .imePadding()
                        ) {
                            if (!isAdminRoute && useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                                ) {
                                    topLevelItems.forEach { item ->
                                        val selected = currentDestination?.hierarchy?.any {
                                            it.route == item.route
                                        } == true
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateTopLevel(item.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            },
                                            label = { Text(item.label) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ZakRoutes.HOME
                                ) {
                                    composable(ZakRoutes.HOME) {
                                        HomeScreen(
                                            uiState = chatState,
                                            strings = strings,
                                            enable3dAvatar = adminState.adminConfig.enable3dAvatar,
                                            onInputChange = chatViewModel::onInputChanged,
                                            onSend = { chatViewModel.sendMessage() },
                                            onRetry = chatViewModel::retryLastFailedMessage,
                                            onDismissError = chatViewModel::dismissError,
                                            onMicClick = { showVoiceSheet = true },
                                            onNewChat = {
                                                chatViewModel.startNewConversation()
                                            },
                                            onOpenChat = { navigateTopLevel(ZakRoutes.CHAT) },
                                            onOpenHistory = { navigateTopLevel(ZakRoutes.HISTORY) },
                                            onOpenSettings = { navigateTopLevel(ZakRoutes.SETTINGS) },
                                            onOpenAdminLogin = {
                                                if (adminState.session.isAuthenticated && !adminState.session.isExpired()) {
                                                    navController.navigate(ZakRoutes.ADMIN_DASHBOARD)
                                                } else {
                                                    navController.navigate(ZakRoutes.ADMIN_LOGIN)
                                                }
                                            },
                                            onSelectConversation = chatViewModel::selectConversation
                                        )
                                    }

                                    composable(ZakRoutes.CHAT) {
                                        ChatScreen(
                                            uiState = chatState,
                                            strings = strings,
                                            enable3dAvatar = adminState.adminConfig.enable3dAvatar,
                                            onBack = { navigateTopLevel(ZakRoutes.HOME) },
                                            onInputChange = chatViewModel::onInputChanged,
                                            onSend = { chatViewModel.sendMessage() },
                                            onRetry = chatViewModel::retryLastFailedMessage,
                                            onDismissError = chatViewModel::dismissError,
                                            onMicClick = { showVoiceSheet = true },
                                            onNewChat = chatViewModel::startNewConversation,
                                            onClearChat = chatViewModel::clearCurrentChat
                                        )
                                    }

                                    composable(ZakRoutes.HISTORY) {
                                        HistoryScreen(
                                            conversations = chatState.conversations,
                                            activeConversationId = chatState.activeConversationId,
                                            strings = strings,
                                            onNewConversation = {
                                                chatViewModel.startNewConversation()
                                                navigateTopLevel(ZakRoutes.CHAT)
                                            },
                                            onSelectConversation = { id ->
                                                chatViewModel.selectConversation(id)
                                                navigateTopLevel(ZakRoutes.CHAT)
                                            },
                                            onDeleteConversation = chatViewModel::deleteConversation,
                                            onClearAllHistory = chatViewModel::clearAllHistory
                                        )
                                    }

                                    composable(ZakRoutes.SETTINGS) {
                                        SettingsScreen(
                                            uiState = settingsState,
                                            strings = strings,
                                            onSaveApiKey = settingsViewModel::saveApiKey,
                                            onClearCustomApiKey = settingsViewModel::clearCustomApiKey,
                                            onTestConnection = settingsViewModel::testGeminiConnection,
                                            onSelectModel = settingsViewModel::setModel,
                                            onSelectTheme = settingsViewModel::setTheme,
                                            onSelectLanguage = settingsViewModel::setLanguage,
                                            onToggleSaveHistory = settingsViewModel::setSaveHistory,
                                            onToggleParticles = settingsViewModel::setParticlesEnabled,
                                            onClearAllHistory = settingsViewModel::clearAllHistory,
                                            onAddMemoryNote = settingsViewModel::addMemoryNote,
                                            onDeleteMemory = settingsViewModel::deleteMemory
                                        )
                                    }

                                    composable(ZakRoutes.ADMIN_LOGIN) {
                                        AdminLoginScreen(
                                            uiState = adminState,
                                            strings = strings,
                                            onBack = { navController.popBackStack() },
                                            onSubmitPassword = { password ->
                                                if (adminViewModel.login(password)) {
                                                    navController.navigate(ZakRoutes.ADMIN_DASHBOARD) {
                                                        popUpTo(ZakRoutes.ADMIN_LOGIN) { inclusive = true }
                                                    }
                                                }
                                            },
                                            onClearError = adminViewModel::clearLoginError
                                        )
                                    }

                                    composable(ZakRoutes.ADMIN_DASHBOARD) {
                                        if (adminState.session.isAuthenticated) {
                                            AdminDashboardScreen(
                                                uiState = adminState,
                                                strings = strings,
                                                onTouchActivity = adminViewModel::touchActivity,
                                                onLogout = {
                                                    adminViewModel.logout()
                                                    navController.navigate(ZakRoutes.HOME) {
                                                        popUpTo(ZakRoutes.HOME) { inclusive = false }
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onTestGemini = adminViewModel::testGeminiDiagnostics,
                                                onUpdateConfig = adminViewModel::updateAdminConfig,
                                                onClearAllChats = adminViewModel::clearAllChats,
                                                onClearAllMemories = adminViewModel::clearAllMemories,
                                                onResetPreferences = adminViewModel::resetLocalPreferences
                                            )
                                        } else {
                                            AdminLoginScreen(
                                                uiState = adminState,
                                                strings = strings,
                                                onBack = { navController.popBackStack() },
                                                onSubmitPassword = { password ->
                                                    adminViewModel.login(password)
                                                },
                                                onClearError = adminViewModel::clearLoginError
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showVoiceSheet) {
                        VoiceArchitectureBottomSheet(
                            strings = strings,
                            onDismiss = { showVoiceSheet = false }
                        )
                    }
                }
            }
        }
    }
}
