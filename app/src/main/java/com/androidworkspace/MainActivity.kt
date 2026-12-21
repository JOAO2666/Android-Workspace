package com.androidworkspace

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.androidworkspace.service.AgySessionService
import com.androidworkspace.service.AppSettings
import com.androidworkspace.service.voice.LiveVoiceRuntimeBridge
import com.androidworkspace.ui.chat.ChatScreen
import com.androidworkspace.ui.chat.ChatViewModel
import com.androidworkspace.ui.chat.LiveVoiceOverlay
import com.androidworkspace.ui.chat.MinimizedVoiceFloatingPill
import com.androidworkspace.ui.components.EngineSwitchingOverlay
import com.androidworkspace.ui.settings.AboutDialog
import com.androidworkspace.ui.settings.MultiEngineScreen
import com.androidworkspace.ui.settings.SettingsScreen
import com.androidworkspace.ui.settings.SettingsViewModel
import com.androidworkspace.ui.settings.TosDialog
import com.androidworkspace.ui.setup.SetupScreen
import com.androidworkspace.ui.setup.SetupViewModel
import com.androidworkspace.ui.terminal.RawTerminalScreen
import com.androidworkspace.ui.terminal.TerminalViewModel
import com.androidworkspace.ui.workspaces.WorkspacesScreen
import com.androidworkspace.ui.workspaces.WorkspacesViewModel
import com.androidworkspace.ui.theme.AgyConsoleTheme
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.AppThemePalette
import androidx.compose.runtime.CompositionLocalProvider
import com.androidworkspace.ui.i18n.AppLocalization
import com.androidworkspace.ui.i18n.LocalAppLanguage
import com.androidworkspace.ui.i18n.t
import com.androidworkspace.ui.theme.LocalReducedMotion
import com.androidworkspace.ui.todo.TodoAiParsers
import com.androidworkspace.ui.todo.TodoCategory
import com.androidworkspace.ui.todo.TodoPriority
import com.androidworkspace.ui.todo.TodoScreen
import com.androidworkspace.ui.todo.TodoViewModel
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class AppTab(val title: String, val icon: ImageVector) {
    CHAT("Chat", Icons.Default.Forum),
    TODO("To-Do List", Icons.Default.Checklist),
    TERMINAL("Terminal", Icons.Default.Terminal),
    WORKSPACES("Workspaces", Icons.Default.FolderOpen),
    SETTINGS("Settings", Icons.Default.Tune)
}

@Composable
fun AppTab.localizedTitle(): String = when (this) {
    AppTab.CHAT -> t("Chat", "Chat")
    AppTab.TODO -> t("To-Do List", "Tarefas")
    AppTab.TERMINAL -> t("Terminal", "Terminal")
    AppTab.WORKSPACES -> t("Workspaces", "Projetos")
    AppTab.SETTINGS -> t("Settings", "Configurações")
}

class MainActivity : ComponentActivity() {

    private val chatViewModel: ChatViewModel by viewModels()
    private val terminalViewModel: TerminalViewModel by viewModels()
    private val workspacesViewModel: WorkspacesViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val setupViewModel: SetupViewModel by viewModels()
    private val todoViewModel: TodoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Parse widget deep links before ViewModels initialize so cold-start workspace switches
        // take effect before StreamJsonManager boots its initial session.
        val isFromHistory = (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromHistory) {
            com.androidworkspace.widget.WidgetDeepLinkRouter.enqueueFromIntent(intent)
        }
        val initialReq = com.androidworkspace.widget.WidgetDeepLinkRouter.pendingRequest.value
        if (initialReq is com.androidworkspace.widget.WidgetRequest.SwitchWorkspace) {
            AppSettings.getInstance(this).setActiveWorkspace(initialReq.path)
            AppSettings.getInstance(this).setTargetConversation(null)
        }
        handleVoiceOverlayIntent(intent)

        // Start foreground execution service safely without crashing on Android 12+ background restrictions (BUG-017)
        try {
            AgySessionService.startService(this)
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Failed starting AgySessionService: ${e.message}")
        }

        // Request notification permission on Android 13+ so the foreground service notification remains visible
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        setContent {
            val appSettings = remember { AppSettings.getInstance(this) }
            val themeMode by appSettings.themeMode.collectAsState()
            val themePaletteId by appSettings.themePalette.collectAsState()
            val appLanguageCode by appSettings.appLanguage.collectAsState()
            val config = LocalConfiguration.current
            val systemLocale = remember(config) {
                config.locales.get(0) ?: java.util.Locale.getDefault()
            }
            val resolvedAppLanguage = remember(appLanguageCode, systemLocale) {
                AppLocalization.resolve(appLanguageCode, systemLocale)
            }
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            CompositionLocalProvider(LocalAppLanguage provides resolvedAppLanguage) {
                AgyConsoleTheme(
                    darkTheme = darkTheme,
                    themePalette = AppThemePalette.fromId(themePaletteId)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppRoot(
                            chatViewModel = chatViewModel,
                            terminalViewModel = terminalViewModel,
                            workspacesViewModel = workspacesViewModel,
                            settingsViewModel = settingsViewModel,
                            setupViewModel = setupViewModel,
                            todoViewModel = todoViewModel
                        )
                        com.androidworkspace.ui.chat.MathJaxEngineHost()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.androidworkspace.widget.WidgetDeepLinkRouter.enqueueFromIntent(intent)
        handleVoiceOverlayIntent(intent)
    }

    private fun handleVoiceOverlayIntent(intent: Intent?) {
        if (intent == null) return
        val isFromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (!isFromHistory && intent.getBooleanExtra(LiveVoiceRuntimeBridge.EXTRA_EXPAND_LIVE_VOICE, false)) {
            intent.removeExtra(LiveVoiceRuntimeBridge.EXTRA_EXPAND_LIVE_VOICE)
            chatViewModel.expandLiveVoice()
        }
    }
}

@Composable
fun AppRoot(
    chatViewModel: ChatViewModel,
    terminalViewModel: TerminalViewModel,
    workspacesViewModel: WorkspacesViewModel,
    settingsViewModel: SettingsViewModel,
    setupViewModel: SetupViewModel,
    todoViewModel: TodoViewModel
) {
    val context = LocalContext.current
    val appSettings = remember { AppSettings.getInstance(context) }
    val alpineManager = remember { com.androidworkspace.runtime.AlpineManager.getInstance(context) }

    val tosAccepted by appSettings.tosAccepted.collectAsState()
    val setupCompleted by appSettings.setupCompleted.collectAsState()
    val alpineInstalled by appSettings.alpineInstalled.collectAsState()
    val glibcManager = remember { com.androidworkspace.runtime.GlibcSymlinkManager(context) }
    var anyEngineInstalled by remember { mutableStateOf(true) }

    // Reconcile disk state truth with preferences on startup and auto-sync bridging layer
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val (diskAnyEngineInstalled, diskAlpineInstalled) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val agya = glibcManager.isEngineInstalled()
            val openCode = com.androidworkspace.runtime.OpenCodeInstallManager.getInstance(context).isInstalled()
            val codex = com.androidworkspace.runtime.CodexInstallManager.getInstance(context).isInstalled()
            val anyInstalled = agya || openCode || codex
            if (appSettings.setupCompleted.value && anyInstalled) {
                val selected = appSettings.selectedEngine.value
                val activeInstalled = when (selected) {
                    com.androidworkspace.service.EngineType.AGY -> agya
                    com.androidworkspace.service.EngineType.OPENCODE -> openCode
                    com.androidworkspace.service.EngineType.CODEX -> codex
                }
                if (!activeInstalled) {
                    val fallback = when {
                        codex -> com.androidworkspace.service.EngineType.CODEX
                        openCode -> com.androidworkspace.service.EngineType.OPENCODE
                        else -> com.androidworkspace.service.EngineType.AGY
                    }
                    appSettings.setSelectedEngine(fallback)
                }
            }
            anyInstalled to alpineManager.isInstalled()
        }
        anyEngineInstalled = diskAnyEngineInstalled
        if (alpineInstalled != diskAlpineInstalled) {
            appSettings.setAlpineInstalled(diskAlpineInstalled)
        }
        if (diskAlpineInstalled) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                alpineManager.deployMuslBridgingLayer()
                alpineManager.syncAlpineBinaries()
            }
        }
    }

    var showTerminalFromSetup by rememberSaveable { mutableStateOf(false) }
    var setupAuthWatchEngine by rememberSaveable { mutableStateOf<String?>(null) }
    var setupCodexBaselineMtime by rememberSaveable { mutableStateOf(0L) }
    var setupOpenCodeBaselineMtime by rememberSaveable { mutableStateOf(0L) }
    var setupOpenCodeBaselineCount by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(showTerminalFromSetup, setupAuthWatchEngine) {
        val watchEngine = setupAuthWatchEngine ?: return@LaunchedEffect
        if (!showTerminalFromSetup) return@LaunchedEffect
        while (showTerminalFromSetup && setupAuthWatchEngine == watchEngine) {
            kotlinx.coroutines.delay(1200L)
            val detected = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                when (watchEngine) {
                    com.androidworkspace.service.EngineType.CODEX.id -> {
                        val mgr = com.androidworkspace.runtime.CodexAuthManager(context)
                        val file = mgr.getAuthFile()
                        val mtime = if (file.exists()) file.lastModified() else 0L
                        mgr.hasCredentials() && mtime > setupCodexBaselineMtime
                    }
                    com.androidworkspace.service.EngineType.OPENCODE.id -> {
                        val mgr = com.androidworkspace.runtime.OpenCodeAuthManager(context)
                        val file = mgr.getAuthFile()
                        val mtime = if (file.exists()) file.lastModified() else 0L
                        val entries = mgr.listEntries()
                        entries.isNotEmpty() && (mtime > setupOpenCodeBaselineMtime || entries.size > setupOpenCodeBaselineCount)
                    }
                    else -> false
                }
            }
            if (detected) {
                setupAuthWatchEngine = null
                showTerminalFromSetup = false
                setupViewModel.refreshExternalAuthStatus()
            }
        }
    }

    if (!tosAccepted) {
        TosDialog(
            onAccept = { appSettings.setTosAccepted(true) },
            onDecline = { (context as? ComponentActivity)?.finish() }
        )
    } else if (showTerminalFromSetup) {
        BackHandler {
            setupAuthWatchEngine = null
            showTerminalFromSetup = false
        }
        RawTerminalScreen(
            viewModel = terminalViewModel,
            onBack = {
                setupAuthWatchEngine = null
                showTerminalFromSetup = false
            }
        )
    } else if (!setupCompleted || !anyEngineInstalled) {
        // SetupScreen handles 4-step onboarding: Micro Linux -> Engine Select -> Auth -> Background Permission
        SetupScreen(
            viewModel = setupViewModel,
            onSetupComplete = {
                anyEngineInstalled = true
                appSettings.setSetupCompleted(true)
                settingsViewModel.refreshInstallStatus()
                settingsViewModel.refreshOpenCodeStatus()
            },
            onOpenTerminal = {
                setupAuthWatchEngine = null
                terminalViewModel.switchSession(com.androidworkspace.ui.terminal.TerminalSessionType.AGY_CLI)
                showTerminalFromSetup = true
            },
            onOpenAlpineCommand = { cmd ->
                when (cmd) {
                    com.androidworkspace.ui.terminal.AlpineQuickCommand.CODEX_LOGIN -> {
                        val file = com.androidworkspace.runtime.CodexAuthManager(context).getAuthFile()
                        setupCodexBaselineMtime = if (file.exists()) file.lastModified() else 0L
                        setupAuthWatchEngine = com.androidworkspace.service.EngineType.CODEX.id
                    }
                    com.androidworkspace.ui.terminal.AlpineQuickCommand.OPENCODE_AUTH,
                    com.androidworkspace.ui.terminal.AlpineQuickCommand.OPENCODE_AUTH_LOGIN -> {
                        val mgr = com.androidworkspace.runtime.OpenCodeAuthManager(context)
                        val file = mgr.getAuthFile()
                        setupOpenCodeBaselineMtime = if (file.exists()) file.lastModified() else 0L
                        setupOpenCodeBaselineCount = mgr.listEntries().size
                        setupAuthWatchEngine = com.androidworkspace.service.EngineType.OPENCODE.id
                    }
                    else -> setupAuthWatchEngine = null
                }
                terminalViewModel.launchAlpineCommand(cmd)
                showTerminalFromSetup = true
            }
        )
    } else {
        MainAppScaffold(
            chatViewModel = chatViewModel,
            terminalViewModel = terminalViewModel,
            workspacesViewModel = workspacesViewModel,
            settingsViewModel = settingsViewModel,
            todoViewModel = todoViewModel
        )
    }
}

@Composable
fun MainAppScaffold(
    chatViewModel: ChatViewModel,
    terminalViewModel: TerminalViewModel,
    workspacesViewModel: WorkspacesViewModel,
    settingsViewModel: SettingsViewModel,
    todoViewModel: TodoViewModel
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(AppTab.CHAT.ordinal) }
    val currentTab = AppTab.entries.getOrElse(selectedTabIndex) { AppTab.CHAT }
    var showEngineHub by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val appSettings = remember { AppSettings.getInstance(context) }
    val conversations by workspacesViewModel.conversations.collectAsState()
    val activeConversationId by chatViewModel.conversationId.collectAsState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isExpandedWidth = screenWidthDp >= 840
    val isMediumWidth = screenWidthDp in 600 until 840

    LaunchedEffect(drawerState.isOpen) {
        if (drawerState.isOpen) {
            workspacesViewModel.refresh()
        }
    }

    LaunchedEffect(activeConversationId, isExpandedWidth) {
        if (isExpandedWidth) {
            workspacesViewModel.refresh()
        }
    }

    // Hierarchical back handling: closes drawer first (on compact), or returns to Chat tab
    BackHandler(enabled = (!isExpandedWidth && !isMediumWidth && drawerState.isOpen) || (!showEngineHub && selectedTabIndex != AppTab.CHAT.ordinal)) {
        if (!isExpandedWidth && !isMediumWidth && drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            selectedTabIndex = AppTab.CHAT.ordinal
        }
    }

    val liveVoiceState by chatViewModel.liveVoiceState.collectAsState()
    var awaitingOpenCodeBrowserSignIn by rememberSaveable { mutableStateOf(false) }
    var openCodeAuthBaselineMtime by rememberSaveable { mutableStateOf(0L) }
    var openCodeAuthBaselineCount by rememberSaveable { mutableIntStateOf(0) }
    var awaitingCodexBrowserSignIn by rememberSaveable { mutableStateOf(false) }
    var codexAuthBaselineMtime by rememberSaveable { mutableStateOf(0L) }

    val activityContext = LocalContext.current
    LaunchedEffect(awaitingOpenCodeBrowserSignIn) {
        if (awaitingOpenCodeBrowserSignIn) {
            val authMgr = com.androidworkspace.runtime.OpenCodeAuthManager(activityContext)
            val authFile = authMgr.getAuthFile()
            while (awaitingOpenCodeBrowserSignIn) {
                kotlinx.coroutines.delay(1200L)
                val currentEntries = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    authMgr.listEntries()
                }
                val currentMtime = if (authFile.exists()) authFile.lastModified() else 0L
                val updated = currentEntries.isNotEmpty() && (
                    currentMtime > openCodeAuthBaselineMtime ||
                        currentEntries.size > openCodeAuthBaselineCount
                    )
                if (updated) {
                    awaitingOpenCodeBrowserSignIn = false
                    settingsViewModel.selectEngine(com.androidworkspace.service.EngineType.OPENCODE)
                    settingsViewModel.refreshOpenCodeStatus()
                    chatViewModel.showEngineSwitchPill(AppLocalization.tr(activityContext, "Switched to OpenCode", "Alterado para OpenCode"))
                    showEngineHub = false
                    selectedTabIndex = AppTab.CHAT.ordinal
                }
            }
        }
    }

    LaunchedEffect(awaitingCodexBrowserSignIn) {
        if (awaitingCodexBrowserSignIn) {
            val codexAuthMgr = com.androidworkspace.runtime.CodexAuthManager(activityContext)
            val authFile = codexAuthMgr.getAuthFile()
            while (awaitingCodexBrowserSignIn) {
                kotlinx.coroutines.delay(1200L)
                val (hasCreds, mtime) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    codexAuthMgr.hasCredentials() to (if (authFile.exists()) authFile.lastModified() else 0L)
                }
                if (hasCreds && mtime > codexAuthBaselineMtime) {
                    awaitingCodexBrowserSignIn = false
                    settingsViewModel.selectEngine(com.androidworkspace.service.EngineType.CODEX)
                    settingsViewModel.refreshOpenCodeStatus()
                    chatViewModel.showEngineSwitchPill(AppLocalization.tr(activityContext, "Switched to Codex", "Alterado para Codex"))
                    showEngineHub = false
                    selectedTabIndex = AppTab.CHAT.ordinal
                }
            }
        }
    }

    val startOpenCodeBrowserSignIn = {
        val authMgr = com.androidworkspace.runtime.OpenCodeAuthManager(activityContext)
        val authFile = authMgr.getAuthFile()
        openCodeAuthBaselineMtime = if (authFile.exists()) authFile.lastModified() else 0L
        openCodeAuthBaselineCount = authMgr.listEntries().size
        awaitingOpenCodeBrowserSignIn = true
        showEngineHub = false
        terminalViewModel.launchAlpineCommand(com.androidworkspace.ui.terminal.AlpineQuickCommand.OPENCODE_AUTH_LOGIN)
        selectedTabIndex = AppTab.TERMINAL.ordinal
    }

    val startCodexBrowserSignIn = {
        val codexAuthMgr = com.androidworkspace.runtime.CodexAuthManager(activityContext)
        val authFile = codexAuthMgr.getAuthFile()
        codexAuthBaselineMtime = if (authFile.exists()) authFile.lastModified() else 0L
        awaitingCodexBrowserSignIn = true
        showEngineHub = false
        terminalViewModel.launchAlpineCommand(com.androidworkspace.ui.terminal.AlpineQuickCommand.CODEX_LOGIN)
        selectedTabIndex = AppTab.TERMINAL.ordinal
    }

    val pendingWidgetReq by com.androidworkspace.widget.WidgetDeepLinkRouter.pendingRequest.collectAsState()

    LaunchedEffect(pendingWidgetReq) {
        val req = pendingWidgetReq ?: return@LaunchedEffect
        showEngineHub = false
        when (req) {
            com.androidworkspace.widget.WidgetRequest.OpenChat -> {
                selectedTabIndex = AppTab.CHAT.ordinal
            }
            com.androidworkspace.widget.WidgetRequest.NewChat -> {
                selectedTabIndex = AppTab.CHAT.ordinal
                chatViewModel.startNewChat()
            }
            com.androidworkspace.widget.WidgetRequest.OpenVoice -> {
                selectedTabIndex = AppTab.CHAT.ordinal
                chatViewModel.startLiveVoice()
            }
            com.androidworkspace.widget.WidgetRequest.OpenSwarm -> {
                selectedTabIndex = AppTab.CHAT.ordinal
                chatViewModel.requestOpenSwarmSheet()
            }
            com.androidworkspace.widget.WidgetRequest.StartSwarm -> {
                selectedTabIndex = AppTab.CHAT.ordinal
                chatViewModel.requestPrefillPrompt("/swarm ")
            }
            com.androidworkspace.widget.WidgetRequest.OpenUsage -> {
                selectedTabIndex = AppTab.CHAT.ordinal
                chatViewModel.openUsageSheet()
            }
            com.androidworkspace.widget.WidgetRequest.OpenWorkspaces -> {
                selectedTabIndex = AppTab.WORKSPACES.ordinal
                workspacesViewModel.refresh()
            }
            com.androidworkspace.widget.WidgetRequest.OpenTerminal -> {
                selectedTabIndex = AppTab.TERMINAL.ordinal
            }
            com.androidworkspace.widget.WidgetRequest.OpenSetup -> {
                selectedTabIndex = AppTab.SETTINGS.ordinal
            }
            is com.androidworkspace.widget.WidgetRequest.OpenTodo -> {
                selectedTabIndex = AppTab.TODO.ordinal
                if (req.openNewSheet) {
                    todoViewModel.requestOpenCreateSheet()
                }
            }
            is com.androidworkspace.widget.WidgetRequest.SwitchWorkspace -> {
                selectedTabIndex = AppTab.CHAT.ordinal
                if (appSettings.activeWorkspace.value != req.path) {
                    appSettings.setTargetConversation(null)
                    appSettings.setActiveWorkspace(req.path)
                }
            }
        }
        com.androidworkspace.widget.WidgetDeepLinkRouter.consume(req)
    }

    val drawerWindowInsets = DrawerDefaults.windowInsets.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Start)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (isExpandedWidth) {
        PermanentNavigationDrawer(
            drawerContent = {
                PermanentDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    drawerContentColor = MaterialTheme.colorScheme.onSurface,
                    windowInsets = drawerWindowInsets,
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    DrawerContentBody(
                        currentTab = currentTab,
                        conversations = conversations,
                        activeConversationId = activeConversationId,
                        showCloseButton = false,
                        onCloseDrawer = {},
                        onNewChat = {
                            chatViewModel.startNewChat()
                            showEngineHub = false
                            selectedTabIndex = AppTab.CHAT.ordinal
                        },
                        onSelectTab = { tab ->
                            showEngineHub = false
                            selectedTabIndex = tab.ordinal
                        },
                        onResumeConversation = { convId ->
                            chatViewModel.resumeConversation(convId)
                            showEngineHub = false
                            selectedTabIndex = AppTab.CHAT.ordinal
                        },
                        onOpenAbout = { showAboutDialog = true }
                    )
                }
            }
        ) {
            MainTabContent(
                currentTab = currentTab,
                chatViewModel = chatViewModel,
                terminalViewModel = terminalViewModel,
                workspacesViewModel = workspacesViewModel,
                settingsViewModel = settingsViewModel,
                todoViewModel = todoViewModel,
                isDrawerOpen = false,
                showEngineHub = showEngineHub,
                onOpenEngineHub = { showEngineHub = true },
                onCloseEngineHub = { showEngineHub = false },
                onSelectTab = { tab ->
                    showEngineHub = false
                    selectedTabIndex = tab.ordinal
                },
                onOpenAbout = { showAboutDialog = true },
                onOpenDrawer = null,
                onStartCodexBrowserSignIn = startCodexBrowserSignIn,
                onStartOpenCodeBrowserSignIn = startOpenCodeBrowserSignIn,
                modifier = Modifier.consumeWindowInsets(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Start)
                )
            )
        }
    } else if (isMediumWidth) {
        Row(modifier = Modifier.fillMaxSize()) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                windowInsets = NavigationRailDefaults.windowInsets.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Start)
                ),
                header = {
                    FloatingActionButton(
                        onClick = {
                            chatViewModel.startNewChat()
                            showEngineHub = false
                            selectedTabIndex = AppTab.CHAT.ordinal
                        },
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = t("New chat", "Novo chat")
                        )
                    }
                }
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val navTabs = listOf(
                        AppTab.CHAT,
                        AppTab.WORKSPACES,
                        AppTab.TODO,
                        AppTab.TERMINAL,
                        AppTab.SETTINGS
                    )
                    navTabs.forEach { tab ->
                        NavigationRailItem(
                            selected = !showEngineHub && currentTab == tab,
                            onClick = {
                                showEngineHub = false
                                selectedTabIndex = tab.ordinal
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = {
                                Text(
                                    text = tab.localizedTitle(),
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
                NavigationRailItem(
                    selected = false,
                    onClick = { showAboutDialog = true },
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    label = {
                        Text(
                            text = t("About", "Sobre"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                MainTabContent(
                    currentTab = currentTab,
                    chatViewModel = chatViewModel,
                    terminalViewModel = terminalViewModel,
                    workspacesViewModel = workspacesViewModel,
                    settingsViewModel = settingsViewModel,
                    todoViewModel = todoViewModel,
                    isDrawerOpen = false,
                    showEngineHub = showEngineHub,
                    onOpenEngineHub = { showEngineHub = true },
                    onCloseEngineHub = { showEngineHub = false },
                    onSelectTab = { tab ->
                        showEngineHub = false
                        selectedTabIndex = tab.ordinal
                    },
                    onOpenAbout = { showAboutDialog = true },
                    onOpenDrawer = null,
                    onStartCodexBrowserSignIn = startCodexBrowserSignIn,
                    onStartOpenCodeBrowserSignIn = startOpenCodeBrowserSignIn,
                    modifier = Modifier.consumeWindowInsets(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Start)
                    )
                )
            }
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    drawerContentColor = MaterialTheme.colorScheme.onSurface,
                    drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                    windowInsets = drawerWindowInsets,
                    modifier = Modifier.widthIn(max = 320.dp)
                ) {
                    DrawerContentBody(
                        currentTab = currentTab,
                        conversations = conversations,
                        activeConversationId = activeConversationId,
                        showCloseButton = true,
                        onCloseDrawer = { scope.launch { drawerState.close() } },
                        onNewChat = {
                            chatViewModel.startNewChat()
                            showEngineHub = false
                            selectedTabIndex = AppTab.CHAT.ordinal
                            scope.launch { drawerState.close() }
                        },
                        onSelectTab = { tab ->
                            showEngineHub = false
                            selectedTabIndex = tab.ordinal
                            scope.launch { drawerState.close() }
                        },
                        onResumeConversation = { convId ->
                            chatViewModel.resumeConversation(convId)
                            showEngineHub = false
                            selectedTabIndex = AppTab.CHAT.ordinal
                            scope.launch { drawerState.close() }
                        },
                        onOpenAbout = {
                            scope.launch { drawerState.close() }
                            showAboutDialog = true
                        }
                    )
                }
            }
        ) {
            MainTabContent(
                currentTab = currentTab,
                chatViewModel = chatViewModel,
                terminalViewModel = terminalViewModel,
                workspacesViewModel = workspacesViewModel,
                settingsViewModel = settingsViewModel,
                todoViewModel = todoViewModel,
                isDrawerOpen = drawerState.isOpen,
                showEngineHub = showEngineHub,
                onOpenEngineHub = { showEngineHub = true },
                onCloseEngineHub = { showEngineHub = false },
                onSelectTab = { tab ->
                    showEngineHub = false
                    selectedTabIndex = tab.ordinal
                },
                onOpenAbout = { showAboutDialog = true },
                onStartCodexBrowserSignIn = startCodexBrowserSignIn,
                onStartOpenCodeBrowserSignIn = startOpenCodeBrowserSignIn,
                onOpenDrawer = {
                    scope.launch { drawerState.open() }
                }
            )
        }
    }

        if (showAboutDialog) {
            AboutDialog(onDismiss = { showAboutDialog = false })
        }

        val overlayReducedMotion = LocalReducedMotion.current
        val overlayFadeSpec = AgyMotion.effectsDefaultSpec<Float>(overlayReducedMotion)
        val overlaySlideSpec = AgyMotion.spatialDefaultSpec<IntOffset>(overlayReducedMotion)

        var pillBoundsSize by remember { mutableStateOf(IntSize.Zero) }
        var pillSize by remember { mutableStateOf(IntSize.Zero) }
        var pillCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var pillOffsetX by remember { mutableFloatStateOf(0f) }
        var pillOffsetY by remember { mutableFloatStateOf(0f) }
        var isDraggingPill by remember { mutableStateOf(false) }

        val minPillOffsetX = -(pillBoundsSize.width - pillSize.width).coerceAtLeast(0).toFloat()
        val minPillOffsetY = -(pillBoundsSize.height - pillSize.height).coerceAtLeast(0).toFloat()
        val currentMinOffsetX by rememberUpdatedState(minPillOffsetX)
        val currentMinOffsetY by rememberUpdatedState(minPillOffsetY)

        LaunchedEffect(liveVoiceState.isActive) {
            if (!liveVoiceState.isActive) {
                pillOffsetX = 0f
                pillOffsetY = 0f
            }
        }
        LaunchedEffect(minPillOffsetX, minPillOffsetY) {
            pillOffsetX = pillOffsetX.coerceIn(minPillOffsetX, 0f)
            pillOffsetY = pillOffsetY.coerceIn(minPillOffsetY, 0f)
        }

        val animatedPillOffsetX by animateFloatAsState(
            targetValue = pillOffsetX,
            animationSpec = if (isDraggingPill || overlayReducedMotion) snap() else AgyMotion.spatialFast(),
            label = "floating_voice_pill_offset_x"
        )
        val animatedPillOffsetY by animateFloatAsState(
            targetValue = pillOffsetY,
            animationSpec = if (isDraggingPill || overlayReducedMotion) snap() else AgyMotion.spatialFast(),
            label = "floating_voice_pill_offset_y"
        )

        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val currentIsRtl by rememberUpdatedState(isRtl)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.systemBars
                        .union(WindowInsets.displayCutout)
                        .union(WindowInsets.ime)
                )
                .padding(16.dp)
                .onSizeChanged { pillBoundsSize = it }
        ) {
            AnimatedVisibility(
                visible = liveVoiceState.isActive && liveVoiceState.isMinimized && (showEngineHub || selectedTabIndex != AppTab.CHAT.ordinal),
                enter = if (overlayReducedMotion) EnterTransition.None else {
                    fadeIn(overlayFadeSpec) + slideInVertically(animationSpec = overlaySlideSpec) { it / 4 }
                },
                exit = if (overlayReducedMotion) ExitTransition.None else {
                    fadeOut(overlayFadeSpec) + slideOutVertically(animationSpec = overlaySlideSpec) { it / 4 }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset {
                        IntOffset(
                            animatedPillOffsetX.roundToInt(),
                            animatedPillOffsetY.roundToInt()
                        )
                    }
            ) {
                MinimizedVoiceFloatingPill(
                    state = liveVoiceState,
                    onExpand = { chatViewModel.expandLiveVoice() },
                    onToggleMute = { chatViewModel.toggleLiveVoiceMute() },
                    onEndSession = { chatViewModel.stopLiveVoice() },
                    modifier = Modifier
                        .onGloballyPositioned { pillCoords = it }
                        .onSizeChanged { pillSize = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                val startRootPos = pillCoords?.takeIf { it.isAttached }?.localToRoot(down.position) ?: down.position
                                var lastRootPos = startRootPos
                                var dragging = false
                                val pointerId = down.id

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (!change.pressed) {
                                            if (dragging) {
                                                change.consume()
                                            }
                                            break
                                        }
                                        val currentRootPos = pillCoords?.takeIf { it.isAttached }?.localToRoot(change.position) ?: change.position
                                        if (!dragging) {
                                            val dx = currentRootPos.x - startRootPos.x
                                            val dy = currentRootPos.y - startRootPos.y
                                            if (hypot(dx, dy) > viewConfiguration.touchSlop) {
                                                dragging = true
                                                isDraggingPill = true
                                                lastRootPos = currentRootPos
                                                change.consume()
                                            }
                                        } else {
                                            val rawStepX = currentRootPos.x - lastRootPos.x
                                            val stepX = if (currentIsRtl) -rawStepX else rawStepX
                                            val stepY = currentRootPos.y - lastRootPos.y
                                            lastRootPos = currentRootPos
                                            pillOffsetX = (pillOffsetX + stepX).coerceIn(currentMinOffsetX, 0f)
                                            pillOffsetY = (pillOffsetY + stepY).coerceIn(currentMinOffsetY, 0f)
                                            change.consume()
                                        }
                                    }
                                } finally {
                                    isDraggingPill = false
                                }
                            }
                        }
                )
            }
        }

        AnimatedVisibility(
            visible = liveVoiceState.isActive && !liveVoiceState.isMinimized,
            enter = if (overlayReducedMotion) EnterTransition.None else {
                fadeIn(overlayFadeSpec) + slideInVertically(animationSpec = overlaySlideSpec) { it / 12 }
            },
            exit = if (overlayReducedMotion) ExitTransition.None else {
                fadeOut(overlayFadeSpec) + slideOutVertically(animationSpec = overlaySlideSpec) { it / 12 }
            }
        ) {
            LiveVoiceOverlay(
                state = liveVoiceState,
                onToggleMute = { chatViewModel.toggleLiveVoiceMute() },
                onInterrupt = { chatViewModel.interruptLiveVoice() },
                onSelectRoute = { route -> chatViewModel.selectLiveVoiceRoute(route) },
                onToggleHandsFreeDuplex = { chatViewModel.toggleLiveVoiceHandsFree() },
                onToggleNarrateTools = { chatViewModel.toggleLiveVoiceNarrateTools() },
                onRetryStart = { chatViewModel.requestOpenLiveVoice() },
                onMinimize = { chatViewModel.minimizeLiveVoice() },
                onEndSession = { chatViewModel.stopLiveVoice() }
            )
        }
    }
}

@Composable
private fun ColumnScope.DrawerContentBody(
    currentTab: AppTab,
    conversations: List<com.androidworkspace.model.ConversationItem>,
    activeConversationId: String?,
    showCloseButton: Boolean,
    onCloseDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onResumeConversation: (String) -> Unit,
    onOpenAbout: () -> Unit
) {
    val drawerItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
        unselectedContainerColor = Color.Transparent,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val recentItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
        unselectedContainerColor = Color.Transparent,
        unselectedIconColor = MaterialTheme.colorScheme.primary,
        unselectedTextColor = MaterialTheme.colorScheme.onSurface
    )
    val drawerTabs = listOf(
        AppTab.CHAT,
        AppTab.WORKSPACES,
        AppTab.TODO,
        AppTab.TERMINAL,
        AppTab.SETTINGS
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        // Drawer Header
        item(key = "drawer_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    com.androidworkspace.ui.theme.AntigravityLogo(
                        size = 36.dp,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Android Workspace",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (showCloseButton) {
                    IconButton(onClick = onCloseDrawer) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = t("Close navigation menu", "Fechar menu"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Primary action separated from destinations per MD3 guidance
        item(key = "drawer_new_chat") {
            FilledTonalButton(
                onClick = onNewChat,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = t("New chat", "Novo chat"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Navigation section heading
        item(key = "drawer_nav_header") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = t("NAVIGATE", "NAVEGAR"),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 6.dp)
                    .semantics { heading() }
            )
        }

        // Navigation destinations
        items(drawerTabs, key = { "tab_${it.name}" }) { tab ->
            NavigationDrawerItem(
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.localizedTitle(), style = MaterialTheme.typography.labelLarge) },
                shape = CircleShape,
                selected = currentTab == tab,
                onClick = { onSelectTab(tab) },
                colors = drawerItemColors,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        // Recent Chats Section Header
        item(key = "drawer_recent_header") {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t("RECENT CHATS", "CHATS RECENTES"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }
                )
                if (conversations.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "${conversations.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (conversations.isEmpty()) {
            item(key = "drawer_recent_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = t("No previous chats yet", "Nenhum chat anterior ainda"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(conversations, key = { "conv_${it.id}" }) { conv ->
                val isActiveConv = conv.id == activeConversationId
                NavigationDrawerItem(
                    icon = {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = {
                        Column {
                            Text(
                                text = conv.title.ifBlank { t("Untitled Conversation", "Conversa sem título") },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActiveConv) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (conv.relativeTime.isNotBlank()) {
                                Text(
                                    text = conv.relativeTime,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isActiveConv) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    },
                    selected = isActiveConv,
                    onClick = { onResumeConversation(conv.id) },
                    shape = CircleShape,
                    colors = recentItemColors,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }

        item(key = "drawer_about") {
            Spacer(modifier = Modifier.height(6.dp))
            NavigationDrawerItem(
                icon = { Icon(Icons.Default.Info, contentDescription = null) },
                label = { Text(t("About", "Sobre"), style = MaterialTheme.typography.labelLarge) },
                shape = CircleShape,
                selected = false,
                onClick = onOpenAbout,
                colors = drawerItemColors,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun MainTabContent(
    currentTab: AppTab,
    chatViewModel: ChatViewModel,
    terminalViewModel: TerminalViewModel,
    workspacesViewModel: WorkspacesViewModel,
    settingsViewModel: SettingsViewModel,
    todoViewModel: TodoViewModel,
    isDrawerOpen: Boolean,
    showEngineHub: Boolean,
    onOpenEngineHub: () -> Unit,
    onCloseEngineHub: () -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onOpenAbout: () -> Unit,
    onStartOpenCodeBrowserSignIn: () -> Unit = {},
    onStartCodexBrowserSignIn: () -> Unit = {},
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        val openCodeLoginRequested by chatViewModel.openCodeLoginRequested.collectAsState()
        val codexLoginRequested by chatViewModel.codexLoginRequested.collectAsState()
        val engineSwitchState by chatViewModel.engineSwitchState.collectAsState()
        LaunchedEffect(openCodeLoginRequested, codexLoginRequested) {
            if (openCodeLoginRequested || codexLoginRequested) {
                onOpenEngineHub()
            }
        }
        BackHandler(enabled = showEngineHub && !isDrawerOpen) {
            onCloseEngineHub()
        }
        val reducedMotion = LocalReducedMotion.current
        val tabSpatialSpec = AgyMotion.spatialDefaultSpec<IntOffset>(reducedMotion)
        val tabEffectsSpec = AgyMotion.effectsDefaultSpec<Float>(reducedMotion)
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(
                        initialOffsetX = { fullWidth -> (fullWidth * 0.25f * direction).toInt() },
                        animationSpec = tabSpatialSpec
                    ) + fadeIn(animationSpec = tabEffectsSpec)) togetherWith
                    (slideOutHorizontally(
                        targetOffsetX = { fullWidth -> (-fullWidth * 0.25f * direction).toInt() },
                        animationSpec = tabSpatialSpec
                    ) + fadeOut(animationSpec = tabEffectsSpec))
                }
            },
            label = "tab_transition"
        ) { tab ->
            when (tab) {
                AppTab.CHAT -> {
                    ChatScreen(
                        viewModel = chatViewModel,
                        onSwitchToTerminal = { onSelectTab(AppTab.TERMINAL) },
                        onOpenDrawer = onOpenDrawer,
                        onMarkTodoDone = { todoId -> todoViewModel.markDone(todoId) },
                        onOpenEngineHub = onOpenEngineHub
                    )
                }
                AppTab.TERMINAL -> {
                    RawTerminalScreen(
                        viewModel = terminalViewModel,
                        onOpenDrawer = onOpenDrawer,
                        onSaveErrorToTodo = { title, notes ->
                            todoViewModel.addTodo(
                                title = title,
                                notes = notes,
                                priority = TodoPriority.HIGH,
                                category = TodoCategory.BUGFIX,
                                workspacePath = todoViewModel.activeWorkspace.value
                            )
                        }
                    )
                }
                AppTab.TODO -> {
                    TodoScreen(
                        todoViewModel = todoViewModel,
                        isDrawerOpen = isDrawerOpen,
                        onOpenDrawer = { onOpenDrawer?.invoke() },
                        onExecuteWithAi = { item ->
                            val prompt = TodoAiParsers.formatTodoExecutionPrompt(item)
                            chatViewModel.executeTodoPrompt(
                                todoId = item.id,
                                todoTitle = item.title,
                                prompt = prompt
                            )
                            onSelectTab(AppTab.CHAT)
                        }
                    )
                }
                AppTab.WORKSPACES -> {
                    WorkspacesScreen(
                        workspacesViewModel = workspacesViewModel,
                        onResumeConversation = { convId ->
                            chatViewModel.resumeConversation(convId)
                            onSelectTab(AppTab.CHAT)
                        },
                        onStartNewChat = {
                            chatViewModel.startNewChat()
                            onSelectTab(AppTab.CHAT)
                        },
                        onMentionInChat = { mention ->
                            chatViewModel.queuePendingMention(mention)
                            onSelectTab(AppTab.CHAT)
                        },
                        onOpenInTerminal = { path ->
                            terminalViewModel.openInDirectory(path)
                            onSelectTab(AppTab.TERMINAL)
                        },
                        isDrawerOpen = isDrawerOpen,
                        onOpenDrawer = onOpenDrawer
                    )
                }
                AppTab.SETTINGS -> {
                    SettingsScreen(
                        settingsViewModel = settingsViewModel,
                        onOpenAuth = {
                            chatViewModel.triggerAuthOrLogin()
                            onSelectTab(AppTab.CHAT)
                        },
                        onOpenAbout = onOpenAbout,
                        onOpenAlpineCommand = { cmd ->
                            terminalViewModel.launchAlpineCommand(cmd)
                            onSelectTab(AppTab.TERMINAL)
                        },
                        isDrawerOpen = isDrawerOpen,
                        onOpenDrawer = onOpenDrawer,
                        onOpenEngineHub = onOpenEngineHub,
                        onOpenTerminal = {
                            terminalViewModel.getOrCreateSession()
                            onSelectTab(AppTab.TERMINAL)
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showEngineHub,
            enter = if (reducedMotion) EnterTransition.None else {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth / 4 },
                    animationSpec = tabSpatialSpec
                ) + fadeIn(animationSpec = tabEffectsSpec)
            },
            exit = if (reducedMotion) ExitTransition.None else {
                slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth / 4 },
                    animationSpec = tabSpatialSpec
                ) + fadeOut(animationSpec = tabEffectsSpec)
            }
        ) {
            MultiEngineScreen(
                settingsViewModel = settingsViewModel,
                isDrawerOpen = isDrawerOpen,
                onBack = onCloseEngineHub,
                onOpenAgyaAuth = {
                    settingsViewModel.selectEngine(com.androidworkspace.service.EngineType.AGY)
                    chatViewModel.triggerGoogleAuth()
                    onCloseEngineHub()
                    onSelectTab(AppTab.CHAT)
                },
                onOpenAlpineCommand = { cmd ->
                    onCloseEngineHub()
                    terminalViewModel.launchAlpineCommand(cmd)
                    onSelectTab(AppTab.TERMINAL)
                },
                openOpenCodeLogin = openCodeLoginRequested,
                onOpenCodeLoginHandled = { chatViewModel.consumeOpenCodeLoginRequest() },
                openCodexLogin = codexLoginRequested,
                onOpenCodexLoginHandled = { chatViewModel.consumeCodexLoginRequest() },
                onSwitchToChatWithPill = { pillMsg ->
                    chatViewModel.showEngineSwitchPill(pillMsg)
                    onCloseEngineHub()
                    onSelectTab(AppTab.CHAT)
                },
                onStartOpenCodeBrowserSignIn = onStartOpenCodeBrowserSignIn,
                onStartCodexBrowserSignIn = onStartCodexBrowserSignIn
            )
        }

        EngineSwitchingOverlay(switchState = engineSwitchState)
    }
}
