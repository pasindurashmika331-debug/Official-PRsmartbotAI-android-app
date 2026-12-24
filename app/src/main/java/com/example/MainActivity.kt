package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.data.ThemeMode
import com.example.data.configureAppCheck
import com.example.ui.SmartBotViewModel
import com.example.ui.components.rememberTtsController
import com.example.ui.screens.BotAvatarImage
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.SmartBotTheme
import com.example.ui.theme.SpaceGroteskFamily

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: SmartBotViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val isDark = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            SmartBotTheme(darkTheme = isDark) {
                SmartBotApp(viewModel = viewModel)
            }
        }
    }
}

private data class NavItem(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val navItems = listOf(
    NavItem(AppTab.CHAT, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    NavItem(AppTab.TOOLS, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavItem(AppTab.HISTORY, Icons.Rounded.History, Icons.Outlined.History),
    NavItem(AppTab.SETTINGS, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

@Composable
private fun SmartBotApp(viewModel: SmartBotViewModel) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val messages by viewModel.currentMessages.collectAsStateWithLifecycle()
    val toolState by viewModel.toolState.collectAsStateWithLifecycle()
    val conversations by viewModel.filteredConversations.collectAsStateWithLifecycle()
    val historyQuery by viewModel.historyQuery.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activeDoc by viewModel.activePolicyDoc.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val ttsController = rememberTtsController()

    LaunchedEffect(chatState.statusSnackbar) {
        val msg = chatState.statusSnackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets(0, 0, 0, 0),
                        ) {
                            navItems.forEach { item ->
                                val selected = activeTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.tab.label,
                                        )
                                    },
                                    label = { Text(item.tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                    CreatorCreditFooter()
                }
            },
        ) { innerPadding ->
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                Spacer(modifier = Modifier.height(6.dp))
                                BotAvatarImage(sizeDp = 44, cornerDp = 12)
                                Spacer(modifier = Modifier.height(8.dp))
                            },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            navItems.forEach { item ->
                                val selected = activeTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.tab.label,
                                        )
                                    },
                                    label = { Text(item.tab.label) },
                                    modifier = Modifier.testTag("rail_${item.tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp),
                        ) {
                            when (activeTab) {
                                AppTab.CHAT -> ChatScreen(
                                    state = chatState,
                                    messages = messages,
                                    ttsController = ttsController,
                                    onInputChange = viewModel::updateInputText,
                                    onPersonaSelect = viewModel::selectPersona,
                                    onSend = { viewModel.sendMessage() },
                                    onStarterClick = { prompt, persona ->
                                        viewModel.sendMessage(
                                            overridePrompt = prompt,
                                            overridePersona = persona,
                                        )
                                    },
                                    onStop = viewModel::stopStreaming,
                                    onRegenerate = viewModel::regenerateLastReply,
                                    onImagePicked = viewModel::attachImage,
                                    onRemoveImage = viewModel::removeAttachedImage,
                                    onReportMessage = viewModel::reportMessage,
                                    onNewChat = viewModel::startNewChat,
                                    onDismissError = viewModel::clearError,
                                    onNotify = viewModel::showMessage,
                                )

                                AppTab.TOOLS -> ToolsScreen(
                                    state = toolState,
                                    onSelectTool = viewModel::openTool,
                                    onSelectOption = viewModel::selectToolOption,
                                    onInputChange = viewModel::updateToolInput,
                                    onRunTool = viewModel::runActiveTool,
                                    onContinueInChat = viewModel::continueToolResultInChat,
                                    onNotify = viewModel::showMessage,
                                )

                                AppTab.HISTORY -> HistoryScreen(
                                    conversations = conversations,
                                    searchQuery = historyQuery,
                                    onSearchChange = viewModel::updateHistoryQuery,
                                    onOpenConversation = viewModel::openConversation,
                                    onTogglePin = viewModel::togglePin,
                                    onRename = viewModel::renameConversation,
                                    onDelete = viewModel::deleteConversation,
                                    onClearAll = viewModel::clearAllHistory,
                                    onStartNewChat = viewModel::startNewChat,
                                )

                                AppTab.SETTINGS -> SettingsScreen(
                                    preferences = prefs,
                                    activeDoc = activeDoc,
                                    onOpenDoc = viewModel::openPolicyDoc,
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onLanguageChange = viewModel::setLanguage,
                                    onResponseLengthChange = viewModel::setResponseLength,
                                    onAutoSaveChange = viewModel::setAutoSaveHistory,
                                    onBuildExportText = viewModel::getExportText,
                                    onClearAllHistory = viewModel::clearAllHistory,
                                    onNotify = viewModel::showMessage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorCreditFooter() {
    val creditBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF38BDF8),
                Color(0xFF2DD4BF),
                Color(0xFFFBBF24),
            )
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.creator_credit),
            style = TextStyle(
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                letterSpacing = 0.4.sp,
                brush = creditBrush,
                textAlign = TextAlign.Center,
            ),
            maxLines = 2,
            modifier = Modifier.testTag("creator_credit_footer"),
        )
    }
}

