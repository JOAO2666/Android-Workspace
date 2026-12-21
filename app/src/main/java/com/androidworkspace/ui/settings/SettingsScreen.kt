package com.androidworkspace.ui.settings

import androidx.activity.compose.BackHandler
import com.androidworkspace.ui.diagnostics.DiagnosticsScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import com.androidworkspace.ui.i18n.AppLocalization
import com.androidworkspace.ui.i18n.t
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import com.androidworkspace.runtime.AlpineInstallState
import com.androidworkspace.ui.terminal.AlpineQuickCommand
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import com.androidworkspace.ui.theme.onSemanticSuccessContainerColor
import com.androidworkspace.ui.theme.semanticSuccessColor
import com.androidworkspace.ui.theme.semanticSuccessContainerColor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    isDrawerOpen: Boolean = false,
    onOpenDrawer: (() -> Unit)? = null,
    onOpenAuth: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenAlpineCommand: (AlpineQuickCommand) -> Unit = {},
    openOpenCodeLogin: Boolean = false,
    onOpenCodeLoginHandled: () -> Unit = {},
    onOpenEngineHub: () -> Unit = {},
    onOpenTerminal: () -> Unit = {}
) {
    val context = LocalContext.current
    val permissionMode by settingsViewModel.permissionMode.collectAsState()
    val executionMode by settingsViewModel.executionMode.collectAsState()
    val queuedMessagesMode by settingsViewModel.queuedMessagesMode.collectAsState()
    val sandboxMode by settingsViewModel.sandboxMode.collectAsState()
    val showLoggerButton by settingsViewModel.showLoggerButton.collectAsState()
    val showTerminalButton by settingsViewModel.showTerminalButton.collectAsState()
    val showThinking by settingsViewModel.showThinking.collectAsState()
    val terminalFontSizeSp by settingsViewModel.terminalFontSizeSp.collectAsState()
    val themeMode by settingsViewModel.themeMode.collectAsState()
    val themePalette by settingsViewModel.themePalette.collectAsState()
    val appLanguage by settingsViewModel.appLanguage.collectAsState()
    val customInstructionsEnabled by settingsViewModel.customInstructionsEnabled.collectAsState()
    val customInstructionsText by settingsViewModel.customInstructionsText.collectAsState()
    val voiceAutoReadAloud by settingsViewModel.voiceAutoReadAloud.collectAsState()
    val voiceNarrateToolSteps by settingsViewModel.voiceNarrateToolSteps.collectAsState()
    val voiceTtsSpeechRate by settingsViewModel.voiceTtsSpeechRate.collectAsState()
    val voiceHandsFreeDuplex by settingsViewModel.voiceHandsFreeDuplex.collectAsState()
    val hasGoogleCredentials by settingsViewModel.hasGoogleCredentials.collectAsState()
    val storage by settingsViewModel.storageBreakdown.collectAsState()
    val engineVersion by settingsViewModel.cachedEngineVersion.collectAsState()

    val isCheckingUpdate by settingsViewModel.isCheckingUpdate.collectAsState()
    val isDownloadingUpdate by settingsViewModel.isDownloadingUpdate.collectAsState()
    val downloadProgress by settingsViewModel.downloadProgress.collectAsState()
    val latestUpdateInfo by settingsViewModel.latestUpdateInfo.collectAsState()

    val useAlpineEnvironment by settingsViewModel.useAlpineEnvironment.collectAsState()
    val alpineInstallState by settingsViewModel.alpineInstallState.collectAsState()

    val isAlpineInstalled by settingsViewModel.isAlpineInstalled.collectAsState()
    val isBatteryOptimizationIgnored by settingsViewModel.isBatteryOptimizationIgnored.collectAsState()
    val isMaintenanceInProgress by settingsViewModel.isMaintenanceInProgress.collectAsState()
    val selectedEngine by settingsViewModel.selectedEngine.collectAsState()
    val openCodeModel by settingsViewModel.openCodeModel.collectAsState()
    val openCodeInstallState by settingsViewModel.openCodeInstallState.collectAsState()
    val openCodeAuthEntries by settingsViewModel.openCodeAuthEntries.collectAsState()
    val codexAuthPreview by settingsViewModel.codexAuthPreview.collectAsState()

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                settingsViewModel.refreshBatteryOptimizationStatus()
                settingsViewModel.refreshAuthStatus()
                settingsViewModel.refreshOpenCodeStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        settingsViewModel.refreshInstallStatus()
        settingsViewModel.refreshBatteryOptimizationStatus()
        settingsViewModel.refreshStorageInfo()
        settingsViewModel.refreshAuthStatus()
        settingsViewModel.refreshOpenCodeStatus()
    }

    var showLicensesSheet by rememberSaveable { mutableStateOf(false) }
    var showMcpServersSheet by rememberSaveable { mutableStateOf(false) }
    var showPluginsSheet by rememberSaveable { mutableStateOf(false) }
    var showEcosystemConfigSheet by rememberSaveable { mutableStateOf(false) }
    var showResetConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showClearCacheConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showAlpineResetDialog by rememberSaveable { mutableStateOf(false) }
    var showDiagnosticsScreen by rememberSaveable { mutableStateOf(false) }
    var showOpenCodeLoginScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openOpenCodeLogin) {
        if (openOpenCodeLogin) {
            showOpenCodeLoginScreen = true
            onOpenCodeLoginHandled()
        }
    }

    if (showDiagnosticsScreen) {
        BackHandler(enabled = !isDrawerOpen) { showDiagnosticsScreen = false }
        DiagnosticsScreen(
            modifier = modifier,
            onBack = { showDiagnosticsScreen = false }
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
            },
            onOpenTerminalAuth = {
                showOpenCodeLoginScreen = false
                onOpenAlpineCommand(AlpineQuickCommand.OPENCODE_AUTH)
            },
            modifier = modifier
        )
        return
    }

    val scrollState = rememberScrollState()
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
                navigationIcon = {
                    if (onOpenDrawer != null) {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = t("Open navigation menu", "Abrir menu de navegação")
                            )
                        }
                    }
                },
                title = {
                    Text(
                        text = t("Settings & Configuration", "Configurações"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                windowInsets = TopAppBarDefaults.windowInsets.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                ),
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        val settingsLayoutDir = androidx.compose.ui.platform.LocalLayoutDirection.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    start = innerPadding.calculateStartPadding(settingsLayoutDir) + 16.dp,
                    end = innerPadding.calculateEndPadding(settingsLayoutDir) + 16.dp,
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 28.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 0: Account & Authentication
            SettingsSectionHeader(
                icon = Icons.Default.Lock,
                title = t("Account & Authentication", "Conta e Autenticação")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isOpenCodeActive = selectedEngine == EngineType.OPENCODE
                    val isCodexActive = selectedEngine == EngineType.CODEX
                    val isSignedInForActiveEngine = when (selectedEngine) {
                        EngineType.OPENCODE -> openCodeAuthEntries.isNotEmpty()
                        EngineType.CODEX -> !codexAuthPreview.isNullOrBlank()
                        EngineType.AGY -> hasGoogleCredentials
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isSignedInForActiveEngine) Icons.Default.CheckCircle else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isSignedInForActiveEngine) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSignedInForActiveEngine) t("Signed in", "Conectado") else t("Not signed in", "Desconectado"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    isOpenCodeActive && openCodeAuthEntries.isNotEmpty() ->
                                        "${openCodeAuthEntries.size} OpenCode provider${if (openCodeAuthEntries.size == 1) "" else "s"} connected"
                                    isOpenCodeActive ->
                                        t("Connect an AI provider to authenticate OpenCode", "Conecte um provedor de IA para autenticar o OpenCode")
                                    isCodexActive && !codexAuthPreview.isNullOrBlank() ->
                                        "Codex connected ($codexAuthPreview)"
                                    isCodexActive ->
                                        t("Configure your Codex sign-in or API key in the Engine Hub", "Configure seu login ou chave de API do Codex na Central de Motores")
                                    hasGoogleCredentials ->
                                        t("Google credentials are saved on this device", "Credenciais do Google salvas neste dispositivo")
                                    else ->
                                        t("Sign in with your Google account to authenticate the CLI", "Entre com sua conta Google para autenticar a CLI")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            when {
                                isOpenCodeActive -> showOpenCodeLoginScreen = true
                                isCodexActive -> onOpenEngineHub()
                                else -> onOpenAuth()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = when {
                                isOpenCodeActive -> t("Manage OpenCode Sign In", "Gerenciar Login do OpenCode")
                                isCodexActive -> t("Manage Codex in Engine Hub", "Gerenciar Codex na Central")
                                else -> t("Sign In / Re-authenticate", "Entrar / Reautenticar")
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Language / Idioma
            SettingsSectionHeader(
                icon = Icons.Default.Language,
                title = t("Language / Idioma", "Idioma")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = t("App Language", "Idioma do aplicativo"),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t(
                            "Changes menus, buttons, and speech language immediately without restarting.",
                            "Altera menus, botões e idioma de voz imediatamente sem reiniciar o app."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val languageOptions = listOf(
                        "system" to t("System", "Sistema"),
                        "pt-BR" to "Português (BR)",
                        "en" to "English"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        languageOptions.forEachIndexed { index, (code, label) ->
                            SegmentedButton(
                                selected = appLanguage == code,
                                onClick = { settingsViewModel.setAppLanguage(code) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = languageOptions.size
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Response Instructions / Instruções de Resposta
            SettingsSectionHeader(
                icon = Icons.Default.Description,
                title = t("Response Instructions", "Instruções de Resposta")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                var draftInstructions by remember(customInstructionsText) {
                    mutableStateOf(customInstructionsText)
                }
                val hasUnsavedChanges = draftInstructions != customInstructionsText

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Apply custom instructions", "Aplicar instruções personalizadas"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = t(
                                    "Sent automatically with your messages and photos without cluttering chat bubbles.",
                                    "Enviadas automaticamente com suas mensagens e fotos sem poluir o balão do chat."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = customInstructionsEnabled,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = customInstructionsEnabled,
                                onValueChange = { settingsViewModel.setCustomInstructionsEnabled(it) },
                                role = Role.Switch
                            )
                    )

                    OutlinedTextField(
                        value = draftInstructions,
                        onValueChange = { draftInstructions = it },
                        label = { Text(t("Response prompt rules", "Regras de resposta")) },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                settingsViewModel.setCustomInstructionsText(draftInstructions)
                                val msg = AppLocalization.tr(
                                    context,
                                    "Response instructions saved",
                                    "Instruções de resposta salvas"
                                )
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            enabled = hasUnsavedChanges,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = t("Save", "Salvar"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                settingsViewModel.resetCustomInstructions()
                                val msg = AppLocalization.tr(
                                    context,
                                    "Default student instructions restored",
                                    "Instruções padrão de aluno restauradas"
                                )
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = t("Default", "Padrão"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Appearance & Theme
            SettingsSectionHeader(
                icon = Icons.Default.Palette,
                title = t("Appearance", "Aparência")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = t("App Theme", "Tema do aplicativo"),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t("Choose between System default, Light, or Dark theme", "Escolha entre o padrão do sistema, claro ou escuro"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val themeOptions = listOf(
                        Triple("system", t("System", "Sistema"), Icons.Default.BrightnessAuto),
                        Triple("light", t("Light", "Claro"), Icons.Default.LightMode),
                        Triple("dark", t("Dark", "Escuro"), Icons.Default.DarkMode)
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        themeOptions.forEachIndexed { index, (value, label, icon) ->
                            SegmentedButton(
                                selected = themeMode == value,
                                onClick = { settingsViewModel.setThemeMode(value) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = themeOptions.size
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = t("Color Palette", "Paleta de cores"),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t("Soft, light-pale Material 3 palettes", "Paletas suaves do Material 3"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.androidworkspace.ui.theme.AppThemePalette.entries.forEach { palette ->
                            val isSelected = themePalette == palette.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.RadioButton,
                                        onClick = { settingsViewModel.setThemePalette(palette.id) }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(palette.swatchColor, CircleShape)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = palette.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = palette.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 1: Permission Modes & Sandbox
            SettingsSectionHeader(
                icon = Icons.Default.Security,
                title = t("Tool Permission & Sandbox", "Permissões e Sandbox")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    val modes = listOf(
                        Triple(
                            "auto-approve",
                            t("Auto-approve Tools (Recommended)", "Aprovar ferramentas automaticamente (Recomendado)"),
                            "Runs all tool calls autonomously without pausing (fastest & best for PDF/code generation; required for headless stream-json mode)"
                        ),
                        Triple(
                            "accept-edits",
                            "Accept Edits Only (Terminal Interactive)",
                            "Automatically approves file edits in Terminal. Note: Chat stream runs autonomously to prevent headless stdin deadlock"
                        ),
                        Triple(
                            "manual",
                            "Interactive Prompts (Terminal Interactive)",
                            "Prompts for interactive approval in Terminal. Note: Chat stream runs autonomously to prevent headless stdin deadlock"
                        )
                    )

                    Column(modifier = Modifier.selectableGroup()) {
                        modes.forEach { (modeId, title, desc) ->
                            val isSelected = permissionMode == modeId
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                leadingContent = {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = isSelected,
                                        onClick = { settingsViewModel.selectPermissionMode(modeId) },
                                        role = Role.RadioButton
                                    )
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Permission Notice",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Stream chat engine operates non-blocking over NDJSON pipes. Terminal tab provides full interactive TTY controls.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        text = t("Execution Mode", "Modo de execução"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )

                    val executionModes = listOf(
                        Triple(
                            "",
                            t("Default", "Padrão"),
                            "Standard interactive CLI mode; note Chat uses autonomous headless mode"
                        ),
                        Triple(
                            "accept-edits",
                            t("Accept Edits", "Aceitar edições"),
                            "Automatically approves file edits in interactive sessions"
                        ),
                        Triple(
                            "auto",
                            t("Auto", "Automático"),
                            "Runs all tool calls autonomously without pausing"
                        ),
                        Triple(
                            "plan",
                            t("Plan", "Planejar"),
                            "Read-only planning mode; proposes changes before editing"
                        )
                    )

                    Column(modifier = Modifier.selectableGroup()) {
                        executionModes.forEach { (modeId, title, desc) ->
                            val isSelected = executionMode == modeId
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                leadingContent = {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .selectable(
                                        selected = isSelected,
                                        onClick = { settingsViewModel.setExecutionMode(modeId) },
                                        role = Role.RadioButton
                                    )
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Sandbox Switch
                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Strict Sandbox Mode (--sandbox)", "Modo Sandbox estrito (--sandbox)"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Isolates execution to read-only temporary workspace boundaries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = sandboxMode,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = sandboxMode,
                                onValueChange = { settingsViewModel.setSandboxMode(it) },
                                role = Role.Switch
                            )
                    )
                }
            }

            // Section: Chat Controls & Developer Shortcuts
            SettingsSectionHeader(
                icon = Icons.Default.Tune,
                title = t("Chat Controls & Quick Shortcuts", "Controles do Chat e Atalhos")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Show Logger Button Toggle
                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Show Logger Button in Chat", "Mostrar botão de Log no chat"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Display the chat logger and diagnostics bug icon in the chat header",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = showLoggerButton,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = showLoggerButton,
                                onValueChange = { settingsViewModel.setShowLoggerButton(it) },
                                role = Role.Switch
                            )
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Show Terminal Button Toggle
                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Show Terminal Button in Chat", "Mostrar botão do Terminal no chat"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Display the quick terminal shortcut icon in the chat header",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = showTerminalButton,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = showTerminalButton,
                                onValueChange = { settingsViewModel.setShowTerminalButton(it) },
                                role = Role.Switch
                            )
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Show Thinking Process Toggle
                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Show Thinking Process", "Mostrar processo de raciocínio"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = t("Display collapsible AI reasoning blocks in chat responses", "Exibir blocos recolhíveis de raciocínio da IA nas respostas"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = showThinking,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .toggleable(
                                value = showThinking,
                                onValueChange = { settingsViewModel.setShowThinking(it) },
                                role = Role.Switch
                            )
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Queued Messages Mode
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = t("Queued Messages", "Mensagens na fila"),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Controls mid-turn behavior when you send a message while the AI is replying: Queue waits for the current turn to finish, while Send Now sends immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val queueOptions = listOf(
                            "queue" to t("Queue", "Enfileirar"),
                            "send-immediately" to t("Send Now", "Enviar agora")
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            queueOptions.forEachIndexed { index, (optionId, optionLabel) ->
                                SegmentedButton(
                                    selected = queuedMessagesMode == optionId,
                                    onClick = { settingsViewModel.setQueuedMessagesMode(optionId) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = queueOptions.size
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    label = {
                                        Text(
                                            text = optionLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Terminal Font Size Slider (8..28 sp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = t("Terminal Font Size", "Tamanho da fonte do terminal"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${terminalFontSizeSp} sp",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Adjust the text size used in the interactive terminal (8–28 sp)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = terminalFontSizeSp.toFloat(),
                            onValueChange = { settingsViewModel.setTerminalFontSizeSp(it.roundToInt()) },
                            valueRange = 8f..28f,
                            steps = 19,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }

            // Section: Voice & Audio
            SettingsSectionHeader(
                icon = Icons.Default.Mic,
                title = t("Voice & Audio", "Voz e Áudio")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Hands-Free Full Duplex", "Viva-voz Full Duplex"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Allow interrupting Agy while speaking; turn off if speaker-to-mic echo occurs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = voiceHandsFreeDuplex,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = voiceHandsFreeDuplex,
                                onValueChange = { settingsViewModel.setVoiceHandsFreeDuplex(it) },
                                role = Role.Switch
                            )
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Auto Read-Aloud Responses", "Ler respostas em voz alta automaticamente"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Automatically speak text chat replies via Android TTS when Live Voice is off",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = voiceAutoReadAloud,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = voiceAutoReadAloud,
                                onValueChange = { settingsViewModel.setVoiceAutoReadAloud(it) },
                                role = Role.Switch
                            )
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Narrate Tool Steps", "Narrar etapas das ferramentas"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Briefly announce tool execution progress while working on tasks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = voiceNarrateToolSteps,
                                onCheckedChange = null
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = voiceNarrateToolSteps,
                                onValueChange = { settingsViewModel.setVoiceNarrateToolSteps(it) },
                                role = Role.Switch
                            )
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = t("TTS Speech Rate", "Velocidade da fala (TTS)"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${"%.2f".format(voiceTtsSpeechRate)}x",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Playback speed for standalone read-aloud responses (0.75x–2.0x)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = voiceTtsSpeechRate.coerceIn(0.75f, 2.0f),
                            onValueChange = { settingsViewModel.setVoiceTtsSpeechRate(it) },
                            valueRange = 0.75f..2.0f,
                            steps = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }

            // Section: Alpine Linux Micro-Environment & Developer Runtime
            SettingsSectionHeader(
                icon = Icons.Default.Terminal,
                title = t("Alpine Linux & Developer Runtime", "Alpine Linux e Ambiente")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val isInstalled = isAlpineInstalled

                    if (!isInstalled) {
                        Text(
                            text = "Alpine Linux Micro-Environment (ARM64)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Installs a rootless Linux environment (~3.8 MB download) powered by PRoot for isolated runtime execution.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        when (val state = alpineInstallState) {
                            is AlpineInstallState.Downloading -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (state.totalBytes <= 0L) {
                                        LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            progress = { state.progress },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    val mbDownloaded = state.bytesDownloaded / (1024 * 1024f)
                                    val mbTotal = state.totalBytes / (1024 * 1024f)
                                    val mbDownStr = String.format(java.util.Locale.US, "%.1f", mbDownloaded)
                                    val mbTotStr = String.format(java.util.Locale.US, "%.1f", mbTotal)
                                    val percent = (state.progress * 100).toInt()
                                    val label = if (state.totalBytes > 0) {
                                        "Downloading rootfs: $percent% ($mbDownStr MB / $mbTotStr MB)"
                                    } else {
                                        "Downloading rootfs: $mbDownStr MB"
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            is AlpineInstallState.Extracting -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Text(
                                        text = "Extracting rootfs (${state.currentFile})...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            is AlpineInstallState.Configuring -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Text(
                                        text = "Configuring DNS, SSL certificates, and APK repositories...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            is AlpineInstallState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Installation error: ${state.message}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { settingsViewModel.installAlpine() },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Retry", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry Alpine Linux Installation", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            else -> {
                                FilledTonalButton(
                                    onClick = { settingsViewModel.installAlpine() },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = "Download", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download & Install Alpine Linux (~3.8 MB)", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        // Installed State
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Ready",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Alpine Linux v3.21 Ready",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "PRoot sandbox active • Storage: ${storage.alpineMb} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        // Route Agent Shell Toggle
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = t("Route Agent Shell via Alpine", "Executar shell do agente via Alpine"),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "Executes agent tool calls inside rootless Alpine Linux environment",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingContent = {
                                Switch(
                                    checked = useAlpineEnvironment,
                                    onCheckedChange = null
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = useAlpineEnvironment,
                                    onValueChange = { settingsViewModel.setUseAlpineEnvironment(it) },
                                    role = Role.Switch
                                )
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        // Reinstall / Reset Alpine Environment
                        OutlinedButton(
                            onClick = { showAlpineResetDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = "Reset", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(t("Reset Alpine Environment", "Redefinir ambiente Alpine"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Section: Background Execution & Battery Optimization
            SettingsSectionHeader(
                icon = Icons.Default.Bolt,
                title = t("Background Execution & Battery", "Segundo plano e Bateria")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val isDark = LocalIsDarkTheme.current
                    val successTint = semanticSuccessColor(isDark)
                    val successBg = semanticSuccessContainerColor(isDark)
                    val onSuccessBg = onSemanticSuccessContainerColor(isDark)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (isBatteryOptimizationIgnored) Icons.Default.CheckCircle else Icons.Default.Bolt,
                            contentDescription = "Battery Optimization",
                            tint = if (isBatteryOptimizationIgnored) successTint else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBatteryOptimizationIgnored) t("Unrestricted Background Execution", "Execução sem restrições") else t("Battery Optimization Restricted", "Otimização de bateria ativa"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isBatteryOptimizationIgnored) {
                                    "App is exempt from Doze mode and background network cutoffs"
                                } else {
                                    "System may freeze process or cut network sockets when minimized"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isBatteryOptimizationIgnored) successBg else MaterialTheme.colorScheme.errorContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isBatteryOptimizationIgnored) successTint.copy(alpha = 0.5f) else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isBatteryOptimizationIgnored) onSuccessBg else MaterialTheme.colorScheme.onErrorContainer)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBatteryOptimizationIgnored) "Active (Unrestricted)" else "Restricted / Optimized",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isBatteryOptimizationIgnored) onSuccessBg else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    Text(
                        text = "To allow Antigravity agents, chat streams, and terminal sessions to continue working when you switch apps or lock your screen, grant Unrestricted Battery Usage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FilledTonalButton(
                        onClick = { settingsViewModel.requestIgnoreBatteryOptimization(context) },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isBatteryOptimizationIgnored) t("Manage Battery Settings", "Gerenciar bateria") else t("Grant Unrestricted Battery Access", "Permitir uso irrestrito de bateria"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Section: Antigravity Ecosystem
            SettingsSectionHeader(
                icon = Icons.Default.Extension,
                title = t("Antigravity Ecosystem", "Ecossistema Antigravity")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("MCP Servers", "Servidores MCP"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Configure MCP servers for Antigravity, OpenCode, and Codex",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { showMcpServersSheet = true }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Plugins & Marketplaces", "Plugins e Marketplaces"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Antigravity CLI plugins & marketplaces",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Default.Extension,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { showPluginsSheet = true }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    ListItem(
                        headlineContent = {
                            Text(
                                text = t("Skills, Rules & Hooks", "Skills, Regras e Hooks"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Shared Skills & AGENTS.md, plus Antigravity Rules & Hooks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { showEcosystemConfigSheet = true }
                    )
                }
            }

            // Section 3: Engine In-App Updates
            SettingsSectionHeader(
                icon = Icons.Default.SystemUpdate,
                title = t("Engine Upgrades & Releases", "Atualizações do Motor")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val hasBundledEngine = remember(context) {
                        java.io.File(context.applicationInfo.nativeLibraryDir, "libagy_engine.so").exists()
                    }
                    SystemInfoRow(
                        label = if (hasBundledEngine) "Bundled Engine" else "Engine Packaging",
                        value = if (hasBundledEngine) {
                            "AgyO Official Engine ${com.androidworkspace.service.EngineUpdateManager.CURRENT_ENGINE_VERSION}"
                        } else {
                            "Thin-APK (Single Copy)"
                        }
                    )
                    SystemInfoRow(label = "Active Engine Version", value = engineVersion)

                    if (latestUpdateInfo?.hasUpdate == true) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Update Available: v${latestUpdateInfo?.latestVersion}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = latestUpdateInfo?.releaseNotes?.ifBlank { "New features and performance improvements." } ?: "New release available on GitHub",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    modifier = Modifier.padding(top = 4.dp)
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                if (isDownloadingUpdate) {
                                    Column {
                                        if (downloadProgress < 0f) {
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "Downloading & installing...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                progress = { downloadProgress },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "Downloading & installing: ${(downloadProgress * 100).toInt()}%",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                } else {
                                    val downloadUrl = latestUpdateInfo?.downloadUrl
                                    if (!downloadUrl.isNullOrBlank()) {
                                        Button(
                                            onClick = {
                                                settingsViewModel.downloadAndInstallUpdate(downloadUrl) { success ->
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            if (success) "Engine successfully updated!" else "Failed to download engine update"
                                                        )
                                                    }
                                                }
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.CloudDownload, contentDescription = "Download", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Download & Apply In-App Update", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                settingsViewModel.openUpdateInBrowser()
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Code, contentDescription = "GitHub", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("View Release on GitHub", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasBundledEngine && storage.engineUpdatesMb > 0) {
                        OutlinedButton(
                            onClick = {
                                settingsViewModel.revertToBundledEngine { success ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (success) {
                                                "Reverted to bundled engine (v${com.androidworkspace.service.EngineUpdateManager.CURRENT_ENGINE_VERSION})"
                                            } else {
                                                "Failed to remove updated engine"
                                            }
                                        )
                                    }
                                }
                            },
                            enabled = !isDownloadingUpdate && !isCheckingUpdate,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = "Revert", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Revert to Bundled Engine (${storage.engineUpdatesMb} MB)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                        }
                    } else if (!hasBundledEngine && !isDownloadingUpdate) {
                        OutlinedButton(
                            onClick = {
                                settingsViewModel.reinstallEngine { success ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (success) "Engine reinstalled successfully!" else "Failed to reinstall engine"
                                        )
                                    }
                                }
                            },
                            enabled = !isCheckingUpdate && !isDownloadingUpdate,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reinstall", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reinstall / Repair Engine (${storage.engineUpdatesMb} MB)", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            settingsViewModel.checkForUpdates { info ->
                                if (info == null) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Could not reach official Antigravity CLI manifest")
                                    }
                                } else if (!info.hasUpdate) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Engine is up to date (v${info.currentVersion})")
                                    }
                                }
                            }
                        },
                        enabled = !isCheckingUpdate && !isDownloadingUpdate,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        if (isCheckingUpdate) {
                            com.androidworkspace.ui.components.LoadingMorphIndicator(size = 16.dp, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking official updater...", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Check for Updates", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(t("Check for Engine Updates", "Verificar atualizações do motor"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Section 4: Storage Breakdown & Disk Management
            SettingsSectionHeader(
                icon = Icons.Default.Storage,
                title = t("Storage Breakdown & Maintenance", "Armazenamento e Manutenção")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SystemInfoRow(label = "App & Core Binaries", value = "${storage.appBinariesMb} MB")
                    SystemInfoRow(label = "In-App Updates", value = "${storage.engineUpdatesMb} MB")
                    SystemInfoRow(label = "Alpine Linux Environment", value = "${storage.alpineMb} MB")
                    SystemInfoRow(label = "Brain & Transcripts", value = "${storage.conversationsMb} MB")
                    SystemInfoRow(label = "Workspaces", value = "${storage.workspacesMb} MB")
                    SystemInfoRow(label = "Cache & Temp", value = "${storage.cacheMb} MB")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SystemInfoRow(label = t("Total Disk Usage", "Uso total de disco"), value = "${storage.totalMb} MB")

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showClearCacheConfirmDialog = true },
                            enabled = !isMaintenanceInProgress,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.CleaningServices, contentDescription = "Clear Cache", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(t("Clear Cache", "Limpar cache"), style = MaterialTheme.typography.labelMedium)
                        }

                        FilledTonalButton(
                            onClick = { showResetConfirmDialog = true },
                            enabled = !isMaintenanceInProgress,
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = "Reset All", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(t("Reset Data", "Redefinir dados"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Section 5: Legal & System Info
            SettingsSectionHeader(
                icon = Icons.Default.Info,
                title = t("App Info & Compliance", "Sobre o App e Informações")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SystemInfoRow(label = t("Application Version", "Versão do aplicativo"), value = "Android Workspace v${com.androidworkspace.BuildConfig.VERSION_NAME}")
                    SystemInfoRow(label = "Dynamic Linker", value = "glibc 2.39-4 (ARM64)")
                    SystemInfoRow(label = "Terminal Emulator", value = "Termux PTY Engine")
                    SystemInfoRow(label = "Linux Environment", value = if (isAlpineInstalled) "Alpine Linux v3.21 (PRoot)" else "Host / Not Installed")

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    FilledTonalButton(
                        onClick = { showDiagnosticsScreen = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = "Diagnostics", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(t("System Diagnostics & PTY Layer", "Diagnóstico do sistema e PTY"), style = MaterialTheme.typography.labelMedium)
                    }

                    FilledTonalButton(
                        onClick = { showLicensesSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = "Licenses", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(t("Open Source", "Licenças Open Source"), style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = onOpenAbout,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(t("About Android Workspace", "Sobre o Android WorkSpace"), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }

    if (showLicensesSheet) {
        LicensesSheet(onDismiss = { showLicensesSheet = false })
    }

    if (showMcpServersSheet) {
        McpServersSheet(
            settingsViewModel = settingsViewModel,
            onOpenTerminalFallback = {
                showMcpServersSheet = false
                onOpenTerminal()
            },
            onDismiss = { showMcpServersSheet = false }
        )
    }

    if (showPluginsSheet) {
        PluginsSheet(
            settingsViewModel = settingsViewModel,
            onOpenTerminalFallback = {
                showPluginsSheet = false
                onOpenTerminal()
            },
            onDismiss = { showPluginsSheet = false }
        )
    }

    if (showEcosystemConfigSheet) {
        EcosystemConfigSheet(
            settingsViewModel = settingsViewModel,
            onDismiss = { showEcosystemConfigSheet = false }
        )
    }

    if (showClearCacheConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirmDialog = false },
            title = { Text(t("Clear Brain & Cache?", "Limpar histórico e cache?")) },
            text = { Text("This will permanently delete all conversation transcripts, brain state, and temporary cache files. Workspaces and credentials will remain intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCacheConfirmDialog = false
                        settingsViewModel.clearBrainCache {
                            scope.launch {
                                snackbarHostState.showSnackbar("Conversation & temporary cache purged")
                            }
                        }
                    },
                    enabled = !isMaintenanceInProgress,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(t("Clear Cache", "Limpar cache"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheConfirmDialog = false }) {
                    Text(t("Cancel", "Cancelar"))
                }
            }
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text(t("Reset All Application Data?", "Redefinir todos os dados?")) },
            text = { Text("This will delete all local workspaces, session histories, credentials, and downloaded updates. Bundled engine remains intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        settingsViewModel.resetAllData {
                            scope.launch {
                                snackbarHostState.showSnackbar("All application data reset")
                            }
                        }
                    },
                    enabled = !isMaintenanceInProgress,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(t("Confirm Reset", "Confirmar redefinição"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text(t("Cancel", "Cancelar"))
                }
            }
        )
    }

    if (showAlpineResetDialog) {
        AlertDialog(
            onDismissRequest = { showAlpineResetDialog = false },
            title = { Text(t("Reset Alpine Linux Environment?", "Redefinir Alpine Linux?")) },
            text = { Text("This will delete the Alpine Linux rootfs and any packages or files installed inside it. You can reinstall it anytime from Settings.") },
            confirmButton = {
                Button(
                    onClick = {
                        showAlpineResetDialog = false
                        settingsViewModel.uninstallAlpine {
                            scope.launch {
                                snackbarHostState.showSnackbar("Alpine Linux environment reset")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(t("Delete & Reset", "Apagar e redefinir"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAlpineResetDialog = false }) {
                    Text(t("Cancel", "Cancelar"))
                }
            }
        )
    }
}

@Composable
fun SettingsSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun SystemInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}
