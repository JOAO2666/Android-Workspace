package com.androidworkspace.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.androidworkspace.R
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.terminal.AlpineQuickCommand
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch

/**
 * Multi-Engine Install, Switch & Sign-In Hub opened from the Aw logo in Chat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiEngineScreen(
    settingsViewModel: SettingsViewModel,
    isDrawerOpen: Boolean = false,
    onBack: () -> Unit = {},
    onOpenAgyaAuth: () -> Unit = {},
    onOpenAlpineCommand: (AlpineQuickCommand) -> Unit = {},
    openOpenCodeLogin: Boolean = false,
    onOpenCodeLoginHandled: () -> Unit = {},
    openCodexLogin: Boolean = false,
    onOpenCodexLoginHandled: () -> Unit = {},
    onSwitchToChatWithPill: (String) -> Unit = {},
    onStartOpenCodeBrowserSignIn: () -> Unit = {},
    onStartCodexBrowserSignIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedEngine by settingsViewModel.selectedEngine.collectAsState()
    val hasGoogleCredentials by settingsViewModel.hasGoogleCredentials.collectAsState()
    val cachedEngineVersion by settingsViewModel.cachedEngineVersion.collectAsState()
    val isAgyaInstalled by settingsViewModel.isAgyaInstalled.collectAsState()
    val isDownloadingAgya by settingsViewModel.isDownloadingAgya.collectAsState()
    val agyaDownloadProgress by settingsViewModel.agyaDownloadProgress.collectAsState()
    val agyaDownloadError by settingsViewModel.agyaDownloadError.collectAsState()
    val openCodeModel by settingsViewModel.openCodeModel.collectAsState()
    val openCodeInstallState by settingsViewModel.openCodeInstallState.collectAsState()
    val openCodeAuthEntries by settingsViewModel.openCodeAuthEntries.collectAsState()
    val codexModel by settingsViewModel.codexModel.collectAsState()
    val codexInstallState by settingsViewModel.codexInstallState.collectAsState()
    val codexAuthPreview by settingsViewModel.codexAuthPreview.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                settingsViewModel.refreshOpenCodeStatus()
                settingsViewModel.refreshAuthStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        settingsViewModel.refreshOpenCodeStatus()
        settingsViewModel.refreshAuthStatus()
    }

    var showOpenCodeLoginScreen by rememberSaveable { mutableStateOf(false) }
    var showCodexLoginScreen by rememberSaveable { mutableStateOf(false) }
    var showPostInstallSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openOpenCodeLogin) {
        if (openOpenCodeLogin) {
            showOpenCodeLoginScreen = true
            onOpenCodeLoginHandled()
        }
    }

    LaunchedEffect(openCodexLogin) {
        if (openCodexLogin) {
            showCodexLoginScreen = true
            onOpenCodexLoginHandled()
        }
    }

    if (showCodexLoginScreen) {
        BackHandler(enabled = !isDrawerOpen) { showCodexLoginScreen = false }
        CodexLoginScreen(
            codexInstallState = codexInstallState,
            authPreview = codexAuthPreview,
            codexModel = codexModel,
            onBack = { showCodexLoginScreen = false },
            onRefresh = { settingsViewModel.refreshOpenCodeStatus() },
            onInstallCodex = { settingsViewModel.installCodex() },
            onStartBrowserSignIn = {
                showCodexLoginScreen = false
                onStartCodexBrowserSignIn()
            },
            onSaveApiKey = { apiKey, onResult ->
                settingsViewModel.saveCodexApiKey(apiKey, onResult)
            },
            onClearAuth = { onResult ->
                settingsViewModel.clearCodexAuth(onResult)
            },
            onApiKeyVerified = {
                showCodexLoginScreen = false
                settingsViewModel.selectEngine(EngineType.CODEX)
                onSwitchToChatWithPill("Switched to Codex API")
            },
            modifier = modifier
        )
        return
    }

    if (showOpenCodeLoginScreen) {
        BackHandler(enabled = !isDrawerOpen) { showOpenCodeLoginScreen = false }
        OpenCodeLoginScreen(
            openCodeInstallState = openCodeInstallState,
            authEntries = openCodeAuthEntries,
            openCodeModel = openCodeModel,
            onBack = { showOpenCodeLoginScreen = false },
            onRefresh = { settingsViewModel.refreshOpenCodeStatus() },
            onInstallOpenCode = { settingsViewModel.installOpenCode() },
            onContinueAsGuest = {
                showOpenCodeLoginScreen = false
                settingsViewModel.selectEngine(EngineType.OPENCODE)
                onSwitchToChatWithPill("Switched to OpenCode Guest mode")
            },
            onSaveApiKey = { providerId, apiKey, onResult ->
                settingsViewModel.saveOpenCodeApiKey(providerId, apiKey, onResult)
            },
            onRemoveProvider = { providerId, onResult ->
                settingsViewModel.removeOpenCodeProvider(providerId, onResult)
            },
            onClearAllProviders = { onResult ->
                settingsViewModel.clearAllOpenCodeProviders(onResult)
            },
            onBrowserAuthSuccess = {
                showOpenCodeLoginScreen = false
                settingsViewModel.selectEngine(EngineType.OPENCODE)
                onSwitchToChatWithPill("Switched to OpenCode")
            },
            onOpenTerminalAuth = {
                showOpenCodeLoginScreen = false
                onOpenAlpineCommand(AlpineQuickCommand.OPENCODE_AUTH)
            },
            modifier = modifier
        )
        return
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.displayCutout),
        topBar = {
            TopAppBar(
                windowInsets = TopAppBarDefaults.windowInsets.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerLowest
                                    else MaterialTheme.colorScheme.primary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_agya_logo),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "AI Engines",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Install, switch & sign in",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to chat"
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 20.dp
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MultiEngineSection(
                selectedEngine = selectedEngine,
                hasGoogleCredentials = hasGoogleCredentials,
                cachedEngineVersion = cachedEngineVersion,
                isAgyaInstalled = isAgyaInstalled,
                isDownloadingAgya = isDownloadingAgya,
                agyaDownloadProgress = agyaDownloadProgress,
                agyaDownloadError = agyaDownloadError,
                onInstallAgya = {
                    settingsViewModel.installAgya { success ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (success) "Antigravity engine installed" else "Antigravity installation failed"
                            )
                        }
                    }
                },
                openCodeModel = openCodeModel,
                openCodeInstallState = openCodeInstallState,
                onSelectEngine = { settingsViewModel.selectEngine(it) },
                onOpenAgyaAuth = onOpenAgyaAuth,
                onOpenCodeModelChange = { settingsViewModel.setOpenCodeModel(it) },
                onInstallOpenCode = {
                    settingsViewModel.installOpenCode { success ->
                        if (success) {
                            showPostInstallSheet = true
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("OpenCode installation failed")
                            }
                        }
                    }
                },
                onUninstallOpenCode = {
                    settingsViewModel.uninstallOpenCode {
                        scope.launch {
                            snackbarHostState.showSnackbar("OpenCode runtime removed")
                        }
                    }
                },
                onOpenAlpineCommand = onOpenAlpineCommand,
                onOpenOpenCodeLogin = { showOpenCodeLoginScreen = true },
                openCodeAuthCount = openCodeAuthEntries.size,
                codexModel = codexModel,
                codexInstallState = codexInstallState,
                codexAuthPreview = codexAuthPreview,
                onCodexModelChange = { settingsViewModel.setCodexModel(it) },
                onInstallCodex = {
                    settingsViewModel.installCodex { success ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (success) "Codex CLI installed" else "Codex installation failed"
                            )
                        }
                    }
                },
                onUninstallCodex = {
                    settingsViewModel.uninstallCodex {
                        scope.launch { snackbarHostState.showSnackbar("Codex CLI removed") }
                    }
                },
                onSaveCodexApiKey = { key, onResult -> settingsViewModel.saveCodexApiKey(key, onResult) },
                onClearCodexAuth = { onResult -> settingsViewModel.clearCodexAuth(onResult) },
                onOpenCodexLogin = { showCodexLoginScreen = true }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showPostInstallSheet) {
        OpenCodePostInstallSheet(
            onDismiss = { showPostInstallSheet = false },
            onChooseGuestMode = {
                showPostInstallSheet = false
                settingsViewModel.selectEngine(EngineType.OPENCODE)
                onSwitchToChatWithPill("Switched to OpenCode Guest mode")
            },
            onChooseBrowserSignIn = {
                showPostInstallSheet = false
                onStartOpenCodeBrowserSignIn()
            },
            onVerifyAndSaveApiKey = { providerId, apiKey, onResult ->
                settingsViewModel.verifyAndSaveOpenCodeApiKey(providerId, apiKey, onResult)
            },
            onApiKeyVerified = { providerDisplayName ->
                showPostInstallSheet = false
                settingsViewModel.selectEngine(EngineType.OPENCODE)
                onSwitchToChatWithPill("Switched to OpenCode $providerDisplayName")
            }
        )
    }
}
