package com.androidworkspace.ui.setup

import com.androidworkspace.ui.i18n.t
import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.androidworkspace.R
import com.androidworkspace.runtime.AlpineInstallState
import com.androidworkspace.runtime.CodexAuthManager
import com.androidworkspace.runtime.CodexInstallState
import com.androidworkspace.runtime.OpenCodeAuthEntry
import com.androidworkspace.runtime.OpenCodeAuthManager
import com.androidworkspace.runtime.OpenCodeInstallState
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.components.LoadingMorphIndicator
import com.androidworkspace.ui.terminal.AlpineQuickCommand
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.AntigravityLogo
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import com.androidworkspace.ui.theme.LocalReducedMotion
import com.androidworkspace.ui.theme.onSemanticSuccessContainerColor
import com.androidworkspace.ui.theme.semanticSuccessColor
import com.androidworkspace.ui.theme.semanticSuccessContainerColor
import kotlinx.coroutines.delay

private const val SETUP_CUSTOM_PROVIDER_KEY = "__custom__"

private tailrec fun Context.findSetupActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSetupActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    viewModel: SetupViewModel,
    onSetupComplete: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenTerminal: () -> Unit = {},
    onOpenAlpineCommand: (AlpineQuickCommand) -> Unit = {}
) {
    val stage by viewModel.currentStage.collectAsState()
    val alpineState by viewModel.alpineInstallState.collectAsState()
    val selectedEngine by viewModel.selectedEngine.collectAsState()
    val isAgyaInstalled by viewModel.isAgyaInstalled.collectAsState()
    val openCodeInstallState by viewModel.openCodeInstallState.collectAsState()
    val openCodeAuthEntries by viewModel.openCodeAuthEntries.collectAsState()
    val codexInstallState by viewModel.codexInstallState.collectAsState()
    val codexAuthPreview by viewModel.codexAuthPreview.collectAsState()

    val authEvent by viewModel.authEvent.collectAsState()
    val isGeneratingAuth by viewModel.isGeneratingAuth.collectAsState()
    val isSubmittingCode by viewModel.isSubmittingCode.collectAsState()
    val loginError by viewModel.loginError.collectAsState()
    val isCheckingEngine by viewModel.isCheckingEngine.collectAsState()
    val isDownloadingEngine by viewModel.isDownloadingEngine.collectAsState()
    val engineDownloadProgress by viewModel.engineDownloadProgress.collectAsState()
    val engineDownloadError by viewModel.engineDownloadError.collectAsState()
    val isBatteryOptimizationIgnored by viewModel.isBatteryOptimizationIgnored.collectAsState()
    val useAlpineEnvironment by viewModel.useAlpineEnvironment.collectAsState()
    val isAlpineInstalled by viewModel.isAlpineInstalled.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBatteryOptimizationStatus()
                viewModel.refreshExternalAuthStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Enable FLAG_SECURE while entering API keys or auth codes on Step 3
    DisposableEffect(stage) {
        val window = context.findSetupActivity()?.window
        val needsSecure = stage == SetupStage.AUTH_LOGIN
        val hadSecureFlag = window != null &&
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        if (needsSecure && window != null && !hadSecureFlag) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (needsSecure && window != null && !hadSecureFlag) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    var hasSyncedEntry by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.syncStageOnEntry()
        hasSyncedEntry = true
    }

    LaunchedEffect(stage, hasSyncedEntry) {
        if (hasSyncedEntry && stage == SetupStage.COMPLETED) {
            onSetupComplete()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            AntigravityLogo(
                size = if (isLandscape) 44.dp else 76.dp,
                modifier = Modifier.padding(bottom = if (isLandscape) 4.dp else 8.dp)
            )

            Text(
                text = "Android Workspace",
                style = if (isLandscape) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 8.dp))

            // 4-step segmented progress pills
            val currentStepIndex = when (stage) {
                SetupStage.ALPINE_SETUP -> 0
                SetupStage.ENGINE_SELECT -> 1
                SetupStage.AUTH_LOGIN -> 2
                SetupStage.BATTERY_OPTIMIZATION -> 3
                SetupStage.COMPLETED -> 4
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .padding(bottom = if (isLandscape) 4.dp else 8.dp)
            ) {
                repeat(4) { idx ->
                    val filled = idx <= currentStepIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                    )
                }
            }

            // Step Indicator Badge
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.padding(vertical = if (isLandscape) 2.dp else 4.dp)
            ) {
                Text(
                    text = when (stage) {
                        SetupStage.ALPINE_SETUP -> "Step 1 of 4: Micro Linux Environment"
                        SetupStage.ENGINE_SELECT -> "Step 2 of 4: Choose AI Engine"
                        SetupStage.AUTH_LOGIN -> "Step 3 of 4: Sign In (${selectedEngine.displayName})"
                        SetupStage.BATTERY_OPTIMIZATION -> "Step 4 of 4: Background Execution"
                        SetupStage.COMPLETED -> "Setup Complete"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = if (isLandscape) 3.dp else 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 16.dp))

            val reducedMotion = LocalReducedMotion.current
            val stageSpatialSpec = AgyMotion.spatialDefaultSpec<IntOffset>(reducedMotion)
            val stageEffectsSpec = AgyMotion.effectsDefaultSpec<Float>(reducedMotion)
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (slideInHorizontally(animationSpec = stageSpatialSpec) { width -> (width / 2) * direction } +
                            fadeIn(stageEffectsSpec)) togetherWith
                            (slideOutHorizontally(animationSpec = stageSpatialSpec) { width -> (-width / 2) * direction } +
                                fadeOut(stageEffectsSpec))
                    }
                },
                label = "setup_stage_transition"
            ) { currentStage ->
                when (currentStage) {
                    SetupStage.ALPINE_SETUP -> {
                        AlpineSetupCard(
                            state = alpineState,
                            onInstall = { viewModel.startAlpineInstall() },
                            onContinue = { viewModel.completeSetupFromAlpine() }
                        )
                    }

                    SetupStage.ENGINE_SELECT -> {
                        EngineSelectionCard(
                            selectedEngine = selectedEngine,
                            isAlpineInstalled = isAlpineInstalled,
                            isAgyaInstalled = isAgyaInstalled,
                            isCheckingAgya = isCheckingEngine,
                            isDownloadingAgya = isDownloadingEngine,
                            agyaDownloadProgress = engineDownloadProgress,
                            agyaError = engineDownloadError,
                            openCodeInstallState = openCodeInstallState,
                            codexInstallState = codexInstallState,
                            onSelectEngine = { viewModel.selectSetupEngine(it) },
                            onInstallEngine = { engine -> viewModel.installEngine(engine, autoAdvance = true) },
                            onContinue = { viewModel.continueFromEngineSelect() },
                            onBackToAlpine = { viewModel.backToAlpineSetup() }
                        )
                    }

                    SetupStage.AUTH_LOGIN -> {
                        when (selectedEngine) {
                            EngineType.CODEX -> {
                                CodexSetupAuthCard(
                                    authPreview = codexAuthPreview,
                                    onStartBrowserSignIn = {
                                        viewModel.prepareCodexBrowserSignIn()
                                        onOpenAlpineCommand(AlpineQuickCommand.CODEX_LOGIN)
                                    },
                                    onRefreshAuth = { viewModel.refreshExternalAuthState() },
                                    onSaveApiKey = { key, onResult ->
                                        viewModel.saveCodexApiKey(key, onResult)
                                    },
                                    onClearAuth = { onResult ->
                                        viewModel.clearCodexAuth(onResult)
                                    },
                                    onContinue = { viewModel.skipAuthToBatteryOptimization() },
                                    onChangeEngine = { viewModel.backToEngineSelect() }
                                )
                            }

                            EngineType.OPENCODE -> {
                                OpenCodeSetupAuthCard(
                                    authEntries = openCodeAuthEntries,
                                    onUseFreeModels = { viewModel.skipAuthToBatteryOptimization() },
                                    onSaveApiKey = { providerId, apiKey, onResult ->
                                        viewModel.saveOpenCodeApiKey(providerId, apiKey, onResult)
                                    },
                                    onOpenTerminalAuth = {
                                        viewModel.prepareOpenCodeBrowserSignIn()
                                        onOpenAlpineCommand(AlpineQuickCommand.OPENCODE_AUTH_LOGIN)
                                    },
                                    onRefreshAuth = { viewModel.refreshExternalAuthState() },
                                    onContinue = { viewModel.skipAuthToBatteryOptimization() },
                                    onChangeEngine = { viewModel.backToEngineSelect() }
                                )
                            }

                            EngineType.AGY -> {
                                AuthLoginCard(
                                    authUrl = authEvent?.url,
                                    isGenerating = isGeneratingAuth,
                                    isSubmitting = isSubmittingCode,
                                    errorMessage = loginError,
                                    onOpenBrowser = { url -> viewModel.openBrowser(url) },
                                    onRetryGeneration = { viewModel.retryAuthGeneration() },
                                    onSubmitCode = { code ->
                                        viewModel.submitAuthCode(code) { success ->
                                            if (success) {
                                                Toast.makeText(context, "Sign-in successful!", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onOpenTerminal = onOpenTerminal,
                                    onChangeEngine = { viewModel.backToEngineSelect() },
                                    onSkip = { viewModel.skipAuthToBatteryOptimization() }
                                )
                            }
                        }
                    }

                    SetupStage.BATTERY_OPTIMIZATION -> {
                        BatteryOptimizationCard(
                            isIgnored = isBatteryOptimizationIgnored,
                            onRequestPermission = { viewModel.requestIgnoreBatteryOptimization(context) },
                            onContinue = { viewModel.completeSetup() }
                        )
                    }

                    SetupStage.COMPLETED -> {
                        SetupCompletedCard(
                            alpineConfigured = isAlpineInstalled && useAlpineEnvironment,
                            selectedEngine = selectedEngine,
                            onGetStarted = onSetupComplete
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlpineSetupCard(
    state: AlpineInstallState,
    onInstall: () -> Unit,
    onContinue: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (state) {
                is AlpineInstallState.NotInstalled -> {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = "Install Linux",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = t("Micro Linux Environment", "Ambiente Micro Linux"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = t("Download the lightweight rootless Alpine Linux runtime (~3.8 MB) inside an isolated PRoot sandbox. Required for Codex, OpenCode, and local terminal tools.", "Baixe o ambiente leve Alpine Linux (~3,8 MB) dentro do sandbox PRoot. Necessário para Codex, OpenCode e terminal local."),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp)
                    ) {
                        SetupInfoChip("Rootless")
                        SetupInfoChip("~3.8 MB")
                        SetupInfoChip("PRoot Sandbox")
                    }
                    Button(
                        onClick = onInstall,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(t("Download Micro Linux Env", "Baixar Micro Linux"), fontWeight = FontWeight.SemiBold)
                    }
                }

                is AlpineInstallState.Downloading -> {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = "Downloading",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = t("Downloading Micro Linux Env", "Baixando Micro Linux"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (state.totalBytes > 0) {
                            "%.1f MB / %.1f MB (%d%%)".format(
                                state.bytesDownloaded / 1_048_576.0,
                                state.totalBytes / 1_048_576.0,
                                (state.progress * 100).toInt()
                            )
                        } else {
                            "Downloading Alpine Linux micro-environment..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    if (state.totalBytes <= 0L) {
                        LinearProgressIndicator(
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                    }
                }

                is AlpineInstallState.Extracting -> {
                    LoadingMorphIndicator(size = 44.dp, contentDescription = "Extracting")
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = t("Verifying & Extracting", "Verificando e extraindo"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "SHA-256 verified. Unpacking rootfs to secure private directory...",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is AlpineInstallState.Configuring -> {
                    LoadingMorphIndicator(size = 44.dp, contentDescription = "Configuring")
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Configuring PRoot",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Setting up fake /proc, DNS resolver, and SSL CA certificates...",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is AlpineInstallState.Ready -> {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Ready",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = t("Micro Linux Ready", "Micro Linux pronto"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = t("Rootless Alpine Linux runtime is installed and verified.", "Alpine Linux instalado e verificado."),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onContinue,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(t("Continue to Step 2: Choose Engine", "Continuar: Escolher Motor"), fontWeight = FontWeight.SemiBold)
                    }
                }

                is AlpineInstallState.Error -> {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = t("Installation Failed", "Falha na instalação"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onInstall,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(t("Retry Download", "Tentar novamente"), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupInfoChip(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EngineSelectionCard(
    selectedEngine: EngineType,
    isAlpineInstalled: Boolean,
    isAgyaInstalled: Boolean,
    isCheckingAgya: Boolean,
    isDownloadingAgya: Boolean,
    agyaDownloadProgress: Float,
    agyaError: String?,
    openCodeInstallState: OpenCodeInstallState,
    codexInstallState: CodexInstallState,
    onSelectEngine: (EngineType) -> Unit,
    onInstallEngine: (EngineType) -> Unit,
    onContinue: () -> Unit,
    onBackToAlpine: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var showOpenCodePrivacyDialog by rememberSaveable { mutableStateOf(false) }

    val isSelectedInstalled = when (selectedEngine) {
        EngineType.CODEX -> codexInstallState is CodexInstallState.Ready
        EngineType.OPENCODE -> openCodeInstallState is OpenCodeInstallState.Ready
        EngineType.AGY -> isAgyaInstalled
    }
    val isSelectedInstalling = when (selectedEngine) {
        EngineType.CODEX -> codexInstallState is CodexInstallState.Downloading || codexInstallState is CodexInstallState.Extracting
        EngineType.OPENCODE -> openCodeInstallState is OpenCodeInstallState.Downloading || openCodeInstallState is OpenCodeInstallState.Extracting
        EngineType.AGY -> isCheckingAgya || isDownloadingAgya
    }
    val selectedError = when (selectedEngine) {
        EngineType.CODEX -> (codexInstallState as? CodexInstallState.Error)?.message
        EngineType.OPENCODE -> (openCodeInstallState as? OpenCodeInstallState.Error)?.message
        EngineType.AGY -> agyaError
    }

    if (showOpenCodePrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showOpenCodePrivacyDialog = false },
            title = { Text("OpenCode Data & Privacy Notice") },
            text = {
                Text(
                    "Some OpenCode free-tier models may log or use prompts and code to improve models, while paid/BYOK providers follow their own zero-retention policies. Avoid sending confidential or proprietary code on free-tier models."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOpenCodePrivacyDialog = false
                        onInstallEngine(EngineType.OPENCODE)
                    }
                ) {
                    Text(t("Accept & Download", "Aceitar e baixar"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOpenCodePrivacyDialog = false }) {
                    Text(t("Cancel", "Cancelar"))
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = t("Choose Your AI Engine", "Escolha seu Motor de IA"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = t("Pick the coding agent you want to download first. You can install or switch between engines anytime in Engine Hub.", "Escolha qual agente instalar primeiro. Você pode trocar ou adicionar outros depois."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 1. Codex
            SetupEngineOptionTile(
                title = "Codex",
                badge = "OpenAI",
                description = "OpenAI coding agent (`codex exec`). Sign in with a free or paid ChatGPT account, or an OpenAI API key.",
                isSelected = selectedEngine == EngineType.CODEX,
                isInstalled = codexInstallState is CodexInstallState.Ready,
                isInstalling = codexInstallState is CodexInstallState.Downloading || codexInstallState is CodexInstallState.Extracting,
                progress = when (codexInstallState) {
                    is CodexInstallState.Downloading -> codexInstallState.progress
                    is CodexInstallState.Extracting -> codexInstallState.progress
                    else -> 0f
                },
                statusText = when (codexInstallState) {
                    is CodexInstallState.Ready -> "Installed (${codexInstallState.version})"
                    is CodexInstallState.Downloading -> codexInstallState.phaseLabel.ifBlank { "Downloading Codex..." }
                    is CodexInstallState.Extracting -> codexInstallState.statusLabel.ifBlank { "Extracting Codex..." }
                    is CodexInstallState.Error -> codexInstallState.message
                    CodexInstallState.NotInstalled -> if (isAlpineInstalled) "Ready to download" else "Downloads Micro Linux + Codex"
                },
                isError = codexInstallState is CodexInstallState.Error,
                isDark = isDark,
                icon = {
                    com.androidworkspace.ui.components.EngineLogo(
                        engine = EngineType.CODEX,
                        size = 28.dp
                    )
                },
                onClick = { onSelectEngine(EngineType.CODEX) }
            )

            // 2. OpenCode
            SetupEngineOptionTile(
                title = "OpenCode",
                badge = "Free / BYOK",
                description = "Open-source coding agent with free built-in models, OpenRouter, Anthropic, OpenAI, Gemini, and Copilot.",
                isSelected = selectedEngine == EngineType.OPENCODE,
                isInstalled = openCodeInstallState is OpenCodeInstallState.Ready,
                isInstalling = openCodeInstallState is OpenCodeInstallState.Downloading || openCodeInstallState is OpenCodeInstallState.Extracting,
                progress = when (openCodeInstallState) {
                    is OpenCodeInstallState.Downloading -> openCodeInstallState.progress
                    is OpenCodeInstallState.Extracting -> openCodeInstallState.progress
                    else -> 0f
                },
                statusText = when (openCodeInstallState) {
                    is OpenCodeInstallState.Ready -> "Installed (${openCodeInstallState.version})"
                    is OpenCodeInstallState.Downloading -> openCodeInstallState.phaseLabel.ifBlank { "Downloading OpenCode..." }
                    is OpenCodeInstallState.Extracting -> openCodeInstallState.statusLabel.ifBlank { "Extracting OpenCode..." }
                    is OpenCodeInstallState.Error -> openCodeInstallState.message
                    OpenCodeInstallState.NotInstalled -> if (isAlpineInstalled) "Ready to download" else "Downloads Micro Linux + OpenCode"
                },
                isError = openCodeInstallState is OpenCodeInstallState.Error,
                isDark = isDark,
                icon = {
                    com.androidworkspace.ui.components.EngineLogo(
                        engine = EngineType.OPENCODE,
                        size = 28.dp
                    )
                },
                onClick = { onSelectEngine(EngineType.OPENCODE) }
            )

            // 3. Antigravity
            SetupEngineOptionTile(
                title = "Antigravity",
                badge = "Google",
                description = "Google Antigravity CLI with live duplex voice, /boost, and quota telemetry. Requires a Google account.",
                isSelected = selectedEngine == EngineType.AGY,
                isInstalled = isAgyaInstalled,
                isInstalling = isCheckingAgya || isDownloadingAgya,
                progress = if (isCheckingAgya) -1f else agyaDownloadProgress,
                statusText = when {
                    isAgyaInstalled -> "Installed"
                    isCheckingAgya -> "Checking latest Antigravity release..."
                    isDownloadingAgya && agyaDownloadProgress > 0f -> "Downloading Antigravity ${(agyaDownloadProgress * 100).toInt()}%"
                    isDownloadingAgya -> "Downloading & verifying Antigravity..."
                    agyaError != null -> agyaError
                    else -> "Ready to download"
                },
                isError = agyaError != null,
                isDark = isDark,
                icon = {
                    com.androidworkspace.ui.components.EngineLogo(
                        engine = EngineType.AGY,
                        size = 28.dp
                    )
                },
                onClick = { onSelectEngine(EngineType.AGY) }
            )

            if (!selectedError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = selectedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = {
                    when {
                        isSelectedInstalled -> onContinue()
                        selectedEngine == EngineType.OPENCODE -> showOpenCodePrivacyDialog = true
                        else -> onInstallEngine(selectedEngine)
                    }
                },
                enabled = !isSelectedInstalling,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
            ) {
                if (isSelectedInstalling) {
                    LoadingMorphIndicator(
                        size = 18.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Installing ${selectedEngine.displayName}...", fontWeight = FontWeight.SemiBold)
                } else if (isSelectedInstalled) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continue with ${selectedEngine.displayName}", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedError != null) "Retry ${selectedEngine.displayName} Download"
                        else "Download & Continue (${selectedEngine.displayName})",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!isAlpineInstalled) {
                TextButton(
                    onClick = onBackToAlpine,
                    enabled = !isSelectedInstalling,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(t("Back to Micro Linux Setup", "Voltar ao Micro Linux"))
                }
            }
        }
    }
}

@Composable
private fun SetupEngineOptionTile(
    title: String,
    badge: String,
    description: String,
    isSelected: Boolean,
    isInstalled: Boolean,
    isInstalling: Boolean,
    progress: Float,
    statusText: String,
    isError: Boolean,
    isDark: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = BorderStroke(
        width = if (isSelected) 1.5.dp else 1.dp,
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
    val successColor = semanticSuccessColor(isDark)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .selectable(
                selected = isSelected,
                enabled = !isInstalling,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics {
                stateDescription = buildString {
                    append(if (isSelected) "Selected" else "Not selected")
                    if (isInstalled) append(", Installed")
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                icon()
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (isInstalled) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Installed",
                        tint = successColor,
                        modifier = Modifier.size(20.dp)
                    )
                } else if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isInstalling) {
                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isError -> MaterialTheme.colorScheme.error
                    isInstalled -> successColor
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodexSetupAuthCard(
    authPreview: String?,
    onStartBrowserSignIn: () -> Unit,
    onRefreshAuth: () -> Unit,
    onSaveApiKey: (String, (Result<Unit>) -> Unit) -> Unit,
    onClearAuth: ((Result<Unit>) -> Unit) -> Unit,
    onContinue: () -> Unit,
    onChangeEngine: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isDark = LocalIsDarkTheme.current
    var apiKeyInput by remember { mutableStateOf("") }
    var isKeyVisible by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var apiKeyError by rememberSaveable { mutableStateOf<String?>(null) }
    var showInAppBrowserAuth by rememberSaveable { mutableStateOf(false) }

    if (showInAppBrowserAuth) {
        com.androidworkspace.ui.components.InAppCliAuthSheet(
            engine = EngineType.CODEX,
            onDismiss = { showInAppBrowserAuth = false },
            onAuthCompleted = {
                showInAppBrowserAuth = false
                onRefreshAuth()
            },
            onOpenTerminalFallback = {
                showInAppBrowserAuth = false
                onStartBrowserSignIn()
            }
        )
    }

    fun submitApiKey() {
        val validKey = CodexAuthManager.normalizeAndValidateApiKey(apiKeyInput)
        if (validKey == null) {
            apiKeyError = "Enter a valid OpenAI / Codex API key (8–512 characters, no line breaks)."
            return
        }
        focusManager.clearFocus()
        apiKeyError = null
        isSaving = true
        onSaveApiKey(validKey) { result ->
            isSaving = false
            result.onSuccess {
                apiKeyInput = ""
                isKeyVisible = false
                Toast.makeText(context, "Codex API key verified!", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                apiKeyError = err.message ?: "Failed to verify Codex credentials."
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = t("Sign In to Codex", "Entrar no Codex"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Connect your ChatGPT account (Free, Plus, Pro, or Team) or enter an OpenAI API key.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!authPreview.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = semanticSuccessContainerColor(isDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = semanticSuccessColor(isDark)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t("Codex Connected", "Codex conectado"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = onSemanticSuccessContainerColor(isDark)
                            )
                            Text(
                                text = authPreview,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = onSemanticSuccessContainerColor(isDark)
                            )
                        }
                        TextButton(onClick = { onClearAuth {} }) {
                            Text(t("Clear", "Limpar"))
                        }
                    }
                }
                Button(
                    onClick = onContinue,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                ) {
                    Text("Continue to Step 4: Background Execution", fontWeight = FontWeight.Bold)
                }
            } else {
                // Browser device-auth sign in
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sign In with ChatGPT",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Opens in-app device verification for ChatGPT Plus, Pro, or Team accounts. ChatGPT Free accounts should connect an OpenAI API key below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showInAppBrowserAuth = true },
                            enabled = !isSaving,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign In via Browser", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // API Key sign in
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Or Connect with OpenAI API Key",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = {
                                apiKeyInput = it
                                apiKeyError = null
                            },
                            enabled = !isSaving,
                            label = { Text("OpenAI / Codex API Key") },
                            placeholder = { Text("sk-proj-...") },
                            singleLine = true,
                            isError = apiKeyError != null,
                            supportingText = apiKeyError?.let { msg -> { Text(msg) } },
                            visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitApiKey() }),
                            trailingIcon = {
                                Row {
                                    if (apiKeyInput.isNotEmpty()) {
                                        IconButton(
                                            enabled = !isSaving,
                                            onClick = {
                                                apiKeyInput = ""
                                                apiKeyError = null
                                            }
                                        ) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear key")
                                        }
                                    } else {
                                        IconButton(
                                            enabled = !isSaving,
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                val clipText = cm?.primaryClip
                                                    ?.takeIf { it.itemCount > 0 }
                                                    ?.getItemAt(0)
                                                    ?.coerceToText(context)
                                                    ?.toString()
                                                if (!clipText.isNullOrBlank()) {
                                                    apiKeyInput = clipText.trim()
                                                    apiKeyError = null
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.ContentPaste, contentDescription = "Paste API key")
                                        }
                                    }
                                    IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                        Icon(
                                            imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (isKeyVisible) "Hide key" else "Show key"
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        FilledTonalButton(
                            onClick = { submitApiKey() },
                            enabled = !isSaving && apiKeyInput.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isSaving) "Verifying..." else "Verify & Save API Key")
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = onChangeEngine,
                    enabled = !isSaving,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Change Engine")
                }
                if (authPreview.isNullOrBlank()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(
                            onClick = onStartBrowserSignIn,
                            enabled = !isSaving,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                Icons.Default.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Terminal Login",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onContinue,
                            enabled = !isSaving,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Skip for now")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenCodeSetupAuthCard(
    authEntries: List<OpenCodeAuthEntry>,
    onUseFreeModels: () -> Unit,
    onSaveApiKey: (providerId: String, apiKey: String, (Result<Unit>) -> Unit) -> Unit,
    onOpenTerminalAuth: () -> Unit,
    onRefreshAuth: () -> Unit,
    onContinue: () -> Unit,
    onChangeEngine: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isDark = LocalIsDarkTheme.current

    var selectedPresetId by rememberSaveable { mutableStateOf("anthropic") }
    var customProviderId by rememberSaveable { mutableStateOf("") }
    var apiKeyInput by remember { mutableStateOf("") }
    var isKeyVisible by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showInAppBrowserAuth by rememberSaveable { mutableStateOf(false) }
    var customProviderError by rememberSaveable { mutableStateOf<String?>(null) }
    var apiKeyError by rememberSaveable { mutableStateOf<String?>(null) }

    if (showInAppBrowserAuth) {
        com.androidworkspace.ui.components.InAppCliAuthSheet(
            engine = EngineType.OPENCODE,
            onDismiss = { showInAppBrowserAuth = false },
            onAuthCompleted = {
                showInAppBrowserAuth = false
                onRefreshAuth()
            },
            onOpenTerminalFallback = {
                showInAppBrowserAuth = false
                onOpenTerminalAuth()
            }
        )
    }

    val isCustom = selectedPresetId == SETUP_CUSTOM_PROVIDER_KEY
    val selectedPreset = remember(selectedPresetId) {
        OpenCodeAuthManager.PRESET_PROVIDERS.firstOrNull { it.id == selectedPresetId }
    }
    val effectiveProviderId = if (isCustom) customProviderId else selectedPresetId
    val showApiKeyForm = isCustom || (selectedPreset?.supportsApiKey == true)
    val showTerminalOAuth = isCustom || (selectedPreset?.supportsOAuthInTerminal == true)

    fun submitApiKey() {
        val validProvider = OpenCodeAuthManager.normalizeAndValidateProviderId(effectiveProviderId)
        if (validProvider == null) {
            if (isCustom) {
                customProviderError = "Enter a valid provider ID (lowercase letters, numbers, '.', '-', '_')."
            } else {
                apiKeyError = "Select a valid provider."
            }
            return
        }
        val validKey = OpenCodeAuthManager.normalizeAndValidateApiKey(apiKeyInput)
        if (validKey == null) {
            apiKeyError = "Enter a valid API key (8–512 characters, no line breaks)."
            return
        }
        focusManager.clearFocus()
        customProviderError = null
        apiKeyError = null
        isSaving = true
        onSaveApiKey(validProvider, validKey) { result ->
            isSaving = false
            result.onSuccess {
                apiKeyInput = ""
                isKeyVisible = false
                Toast.makeText(
                    context,
                    "Connected ${OpenCodeAuthManager.displayNameFor(validProvider)}",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                apiKeyError = err.message ?: "Failed to save credentials."
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Connect OpenCode",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Use free built-in OpenCode models immediately without an API key, or connect your preferred provider.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (authEntries.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = semanticSuccessContainerColor(isDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = semanticSuccessColor(isDark)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${authEntries.size} provider${if (authEntries.size == 1) "" else "s"} connected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = onSemanticSuccessContainerColor(isDark)
                            )
                            Text(
                                text = authEntries.joinToString(", ") {
                                    OpenCodeAuthManager.displayNameFor(it.providerId)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = onSemanticSuccessContainerColor(isDark)
                            )
                        }
                    }
                }
                Button(
                    onClick = onContinue,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                ) {
                    Text("Continue to Step 4: Background Execution", fontWeight = FontWeight.Bold)
                }
            } else {
                // Hero Free Models option
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Start with Free Models or Browser Sign-In",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Continue as Guest to use built-in free OpenCode models immediately, sign in with your provider via browser, or connect an API key below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Button(
                            onClick = onUseFreeModels,
                            enabled = !isSaving,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Continue as Guest", fontWeight = FontWeight.SemiBold)
                        }
                        FilledTonalButton(
                            onClick = { showInAppBrowserAuth = true },
                            enabled = !isSaving,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign In (Browser OAuth)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "Or Connect with API Key",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OpenCodeAuthManager.PRESET_PROVIDERS.forEach { preset ->
                        FilterChip(
                            selected = selectedPresetId == preset.id,
                            onClick = {
                                selectedPresetId = preset.id
                                apiKeyError = null
                                customProviderError = null
                            },
                            label = { Text(preset.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = isCustom,
                        onClick = {
                            selectedPresetId = SETUP_CUSTOM_PROVIDER_KEY
                            apiKeyError = null
                            customProviderError = null
                        },
                        label = { Text("Custom", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                if (isCustom) {
                    OutlinedTextField(
                        value = customProviderId,
                        onValueChange = {
                            customProviderId = it
                            customProviderError = null
                        },
                        enabled = !isSaving,
                        label = { Text("Provider ID") },
                        placeholder = { Text("e.g. mistral, xai") },
                        singleLine = true,
                        isError = customProviderError != null,
                        supportingText = customProviderError?.let { msg -> { Text(msg) } },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (showApiKeyForm) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            apiKeyError = null
                        },
                        enabled = !isSaving,
                        label = { Text("${selectedPreset?.displayName ?: "Provider"} API Key") },
                        placeholder = { Text(selectedPreset?.keyHint?.ifBlank { "sk-..." } ?: "sk-...") },
                        singleLine = true,
                        isError = apiKeyError != null,
                        supportingText = apiKeyError?.let { msg -> { Text(msg) } },
                        visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitApiKey() }),
                        trailingIcon = {
                            Row {
                                if (apiKeyInput.isNotEmpty()) {
                                    IconButton(
                                        enabled = !isSaving,
                                        onClick = {
                                            apiKeyInput = ""
                                            apiKeyError = null
                                        }
                                    ) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear key")
                                    }
                                } else {
                                    IconButton(
                                        enabled = !isSaving,
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            val clipText = cm?.primaryClip
                                                ?.takeIf { it.itemCount > 0 }
                                                ?.getItemAt(0)
                                                ?.coerceToText(context)
                                                ?.toString()
                                            if (!clipText.isNullOrBlank()) {
                                                apiKeyInput = clipText.trim()
                                                apiKeyError = null
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.ContentPaste, contentDescription = "Paste API key")
                                    }
                                }
                                IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                    Icon(
                                        imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (isKeyVisible) "Hide key" else "Show key"
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = { submitApiKey() },
                        enabled = !isSaving && apiKeyInput.isNotBlank(),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isSaving) "Verifying..." else "Verify & Connect")
                    }
                }

                if (showTerminalOAuth) {
                    TextButton(
                        onClick = onOpenTerminalAuth,
                        enabled = !isSaving,
                        modifier = Modifier.align(Alignment.CenterHorizontally).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            Icons.Default.Terminal,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Terminal Login (Fallback)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                TextButton(
                    onClick = onChangeEngine,
                    enabled = !isSaving,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Change Engine")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthLoginCard(
    authUrl: String?,
    isGenerating: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onOpenBrowser: (String) -> Unit,
    onRetryGeneration: () -> Unit,
    onSubmitCode: (String) -> Unit,
    onOpenTerminal: () -> Unit = {},
    onChangeEngine: () -> Unit = {},
    onSkip: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var codeInput by rememberSaveable { mutableStateOf("") }
    val currentIsSubmitting by rememberUpdatedState(isSubmitting)
    val currentCodeInput by rememberUpdatedState(codeInput)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !currentIsSubmitting) {
                val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val primaryClip = sysClipboard?.primaryClip
                if (sysClipboard?.hasPrimaryClip() == true &&
                    sysClipboard.primaryClipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true &&
                    (primaryClip?.itemCount ?: 0) > 0
                ) {
                    val clipText = primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                    if (!clipText.isNullOrBlank()) {
                        val extracted = com.androidworkspace.runtime.AuthManager(context).extractAuthCode(clipText)
                        if (extracted.startsWith("4/") && extracted.length > 20 && extracted != currentCodeInput.trim()) {
                            codeInput = extracted
                            Toast.makeText(context, "Authorization code detected from clipboard!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Sign in to Antigravity",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Sign in with your Google account to enable Antigravity models, live voice, and quota sync.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(22.dp))

            if (authUrl.isNullOrBlank()) {
                var showRetry by remember { mutableStateOf(false) }
                LaunchedEffect(showRetry, isGenerating) {
                    if (!showRetry && isGenerating) {
                        delay(5000)
                        showRetry = true
                    }
                }

                Column(
                    modifier = Modifier.padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isGenerating && errorMessage == null) {
                        CircularProgressIndicator(modifier = Modifier.size(44.dp), strokeWidth = 3.5.dp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Preparing your sign-in link...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Starting the Antigravity engine. This usually takes a few seconds.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.Error,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (showRetry || errorMessage != null || !isGenerating) {
                        Spacer(modifier = Modifier.height(18.dp))
                        OutlinedButton(
                            onClick = {
                                showRetry = false
                                onRetryGeneration()
                            },
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Retry / Generate Link", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Secure Link",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Step 1: Open Google Sign-In",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authUrl,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val openButtonModifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                            if (codeInput.isBlank()) {
                                Button(
                                    onClick = { onOpenBrowser(authUrl) },
                                    enabled = !isSubmitting,
                                    shape = CircleShape,
                                    modifier = openButtonModifier
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Sign-In", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { onOpenBrowser(authUrl) },
                                    enabled = !isSubmitting,
                                    shape = CircleShape,
                                    modifier = openButtonModifier
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Sign-In", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    val clip = ClipData.newPlainText("Auth URL", authUrl).apply {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            description.extras = PersistableBundle().apply {
                                                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                            }
                                        }
                                    }
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(clip)
                                    Toast.makeText(context, "URL copied to clipboard!", Toast.LENGTH_SHORT).show()
                                },
                                enabled = !isSubmitting,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = onRetryGeneration,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Regenerate Fresh Link", fontSize = 13.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Step 2: Paste the code from your browser",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    enabled = !isSubmitting,
                    isError = !errorMessage.isNullOrBlank(),
                    label = { Text("Authorization Code") },
                    placeholder = { Text("4/0A...") },
                    leadingIcon = {
                        Icon(Icons.Default.Key, contentDescription = "Auth Key", modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        IconButton(
                            enabled = !isSubmitting,
                            onClick = {
                                val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val primaryClip = sysClipboard?.primaryClip
                                val clipText = if ((primaryClip?.itemCount ?: 0) > 0) {
                                    primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                } else {
                                    null
                                } ?: clipboardManager.getText()?.text?.toString()?.trim()
                                if (!clipText.isNullOrBlank()) {
                                    val extracted = com.androidworkspace.runtime.AuthManager(context).extractAuthCode(clipText)
                                    codeInput = if (extracted.isNotBlank()) extracted else clipText
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Paste from clipboard",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (codeInput.isNotBlank() && !isSubmitting) {
                                onSubmitCode(codeInput.trim())
                            }
                        }
                    )
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Default.Error,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onRetryGeneration,
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Regenerate Fresh Link", fontSize = 13.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        if (codeInput.isNotBlank()) {
                            onSubmitCode(codeInput.trim())
                        } else {
                            Toast.makeText(context, "Please paste the authorization code first", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = codeInput.isNotBlank() && !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Authorizing...", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Complete Sign-In", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onChangeEngine,
                    enabled = !isSubmitting,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Change Engine")
                }
                TextButton(
                    onClick = onSkip,
                    enabled = !isSubmitting,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Skip for now")
                }
            }

            // Strictly secondary fallback: Terminal login
            TextButton(
                onClick = onOpenTerminal,
                enabled = !isSubmitting,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Terminal Login (Fallback)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SetupCompletedCard(
    alpineConfigured: Boolean,
    selectedEngine: EngineType,
    onGetStarted: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Success",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(54.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Setup Completed!",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Micro Linux environment and ${selectedEngine.displayName} are configured. You're ready to start building with Android Workspace.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onGetStarted,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Get Started", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BatteryOptimizationCard(
    isIgnored: Boolean,
    onRequestPermission: () -> Unit,
    onContinue: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val isDark = LocalIsDarkTheme.current
            val successTint = semanticSuccessColor(isDark)
            val successBg = semanticSuccessContainerColor(isDark)
            val onSuccessBg = onSemanticSuccessContainerColor(isDark)
            Icon(
                imageVector = if (isIgnored) Icons.Default.CheckCircle else Icons.Default.Bolt,
                contentDescription = "Background Execution",
                tint = if (isIgnored) successTint else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(52.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Background Execution",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Allow Unrestricted Background Battery Usage",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Android Workspace runs local agent workflows and developer environments. Granting unrestricted battery usage prevents Android and Xiaomi MIUI/HyperOS from killing long-running tasks or cutting off network streaming when the app is placed in the background.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = CircleShape,
                color = if (isIgnored) successBg else MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(
                    1.dp,
                    if (isIgnored) successTint.copy(alpha = 0.5f) else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isIgnored) onSuccessBg else MaterialTheme.colorScheme.onErrorContainer)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isIgnored) "Status: Unrestricted (Active)" else "Status: Restricted / Optimized",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isIgnored) onSuccessBg else MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (!isIgnored) {
                Button(
                    onClick = onRequestPermission,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Grant Unrestricted Access", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onContinue,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Continue to Android Workspace", fontWeight = FontWeight.Medium)
                }
            } else {
                Button(
                    onClick = onContinue,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continue to Android Workspace", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
