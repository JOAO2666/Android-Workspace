package com.androidworkspace.ui.settings

import com.androidworkspace.ui.i18n.t
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidworkspace.R
import com.androidworkspace.runtime.CodexInstallState
import com.androidworkspace.runtime.OpenCodeInstallState
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.components.LoadingMorphIndicator
import com.androidworkspace.ui.terminal.AlpineQuickCommand
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import com.androidworkspace.ui.theme.onSemanticSuccessContainerColor
import com.androidworkspace.ui.theme.semanticSuccessColor
import com.androidworkspace.ui.theme.semanticSuccessContainerColor
import java.util.Locale
import kotlin.math.roundToInt

private val FirstGroupShape = RoundedCornerShape(
    topStart = 24.dp,
    topEnd = 24.dp,
    bottomStart = 6.dp,
    bottomEnd = 6.dp
)
private val MiddleGroupShape = RoundedCornerShape(6.dp)
private val LastGroupShape = RoundedCornerShape(
    topStart = 6.dp,
    topEnd = 6.dp,
    bottomStart = 24.dp,
    bottomEnd = 24.dp
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiEngineSection(
    selectedEngine: EngineType,
    hasGoogleCredentials: Boolean,
    cachedEngineVersion: String,
    openCodeModel: String,
    openCodeInstallState: OpenCodeInstallState,
    onSelectEngine: (EngineType) -> Unit,
    onOpenAgyaAuth: () -> Unit,
    onOpenCodeModelChange: (String) -> Unit,
    onInstallOpenCode: () -> Unit,
    onUninstallOpenCode: () -> Unit,
    onOpenAlpineCommand: (AlpineQuickCommand) -> Unit,
    onOpenOpenCodeLogin: () -> Unit = { onOpenAlpineCommand(AlpineQuickCommand.OPENCODE_AUTH) },
    openCodeAuthCount: Int = 0,
    codexModel: String = "",
    codexInstallState: CodexInstallState = CodexInstallState.NotInstalled,
    codexAuthPreview: String? = null,
    onCodexModelChange: (String) -> Unit = {},
    onInstallCodex: () -> Unit = {},
    onUninstallCodex: () -> Unit = {},
    onSaveCodexApiKey: (String, (Result<Unit>) -> Unit) -> Unit = { _, cb -> cb(Result.success(Unit)) },
    onClearCodexAuth: ((Result<Unit>) -> Unit) -> Unit = { cb -> cb(Result.success(Unit)) },
    onOpenCodexLogin: () -> Unit = {},
    isAgyaInstalled: Boolean = true,
    isDownloadingAgya: Boolean = false,
    agyaDownloadProgress: Float = 0f,
    agyaDownloadError: String? = null,
    onInstallAgya: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var showInstallGuidance by rememberSaveable { mutableStateOf(false) }
    var showRemoveConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showOpenCodePrivacyDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openCodeInstallState, codexInstallState, isAgyaInstalled) {
        if (openCodeInstallState is OpenCodeInstallState.Ready ||
            codexInstallState is CodexInstallState.Ready ||
            isAgyaInstalled
        ) {
            showInstallGuidance = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize()),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // 1. Active AI engine selector
        ActiveEngineSelectorCard(
            selectedEngine = selectedEngine,
            isAgyaInstalled = isAgyaInstalled,
            isDownloadingAgya = isDownloadingAgya,
            openCodeInstallState = openCodeInstallState,
            codexInstallState = codexInstallState,
            showInstallGuidance = showInstallGuidance,
            onSelectEngine = { engine ->
                val isReady = when (engine) {
                    EngineType.AGY -> isAgyaInstalled
                    EngineType.OPENCODE -> openCodeInstallState is OpenCodeInstallState.Ready
                    EngineType.CODEX -> codexInstallState is CodexInstallState.Ready
                }
                if (!isReady) {
                    showInstallGuidance = true
                } else {
                    showInstallGuidance = false
                    onSelectEngine(engine)
                }
            },
            onInstallAgya = {
                showInstallGuidance = false
                onInstallAgya()
            },
            onInstallOpenCode = {
                showInstallGuidance = false
                showOpenCodePrivacyDialog = true
            },
            onInstallCodex = {
                showInstallGuidance = false
                onInstallCodex()
            }
        )

        // 2. Agya built-in engine card
        AgyaEngineCard(
            isActive = selectedEngine == EngineType.AGY,
            isInstalled = isAgyaInstalled,
            isDownloading = isDownloadingAgya,
            downloadProgress = agyaDownloadProgress,
            errorMessage = agyaDownloadError,
            hasGoogleCredentials = hasGoogleCredentials,
            engineVersion = cachedEngineVersion,
            isDark = isDark,
            onInstall = onInstallAgya,
            onOpenAuth = onOpenAgyaAuth
        )

        // 3. OpenCode CLI runtime card
        OpenCodeRuntimeCard(
            isActive = selectedEngine == EngineType.OPENCODE,
            openCodeInstallState = openCodeInstallState,
            openCodeModel = openCodeModel,
            isDark = isDark,
            onOpenCodeModelChange = onOpenCodeModelChange,
            onInstallOpenCode = { showOpenCodePrivacyDialog = true },
            onRequestUninstall = { showRemoveConfirmDialog = true },
            onOpenAlpineCommand = onOpenAlpineCommand,
            onOpenOpenCodeLogin = onOpenOpenCodeLogin,
            openCodeAuthCount = openCodeAuthCount
        )

        // 4. Codex CLI runtime card
        SimpleCliRuntimeCard(
            isActive = selectedEngine == EngineType.CODEX,
            icon = Icons.Default.Terminal,
            title = "Codex",
            subtitle = "OpenAI coding agent (codex exec --json)",
            shape = LastGroupShape,
            isDark = isDark,
            isReady = codexInstallState is CodexInstallState.Ready,
            isInstalling = codexInstallState is CodexInstallState.Downloading || codexInstallState is CodexInstallState.Extracting,
            installProgress = when (codexInstallState) {
                is CodexInstallState.Downloading -> codexInstallState.progress
                is CodexInstallState.Extracting -> codexInstallState.progress
                else -> 0f
            },
            installStatusLabel = when (codexInstallState) {
                is CodexInstallState.Ready -> codexInstallState.version
                is CodexInstallState.Downloading -> codexInstallState.phaseLabel
                is CodexInstallState.Extracting -> codexInstallState.statusLabel
                is CodexInstallState.Error -> codexInstallState.message
                is CodexInstallState.NotInstalled -> "Not installed"
            },
            errorMessage = (codexInstallState as? CodexInstallState.Error)?.message,
            model = codexModel,
            modelPlaceholder = "e.g. o3 or gpt-5",
            authPreview = codexAuthPreview,
            authDialogTitle = "Codex API Key",
            authDialogHint = "Enter your OpenAI / Codex API key from platform.openai.com.",
            authKeyPlaceholder = "sk-...",
            onModelChange = onCodexModelChange,
            onInstall = onInstallCodex,
            onUninstall = onUninstallCodex,
            onSaveSecret = onSaveCodexApiKey,
            onClearSecret = onClearCodexAuth,
            onOpenAuthScreen = onOpenCodexLogin
        )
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
                        onInstallOpenCode()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(t("Install OpenCode", "Instalar OpenCode"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showOpenCodePrivacyDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(t("Cancel", "Cancelar"))
                }
            }
        )
    }

    if (showRemoveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmDialog = false },
            title = { Text("Remove OpenCode runtime?") },
            text = {
                Text("This deletes the local OpenCode CLI binary from your device. Workspace files and chat history remain intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveConfirmDialog = false
                        onUninstallOpenCode()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(t("Remove", "Remover"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRemoveConfirmDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(t("Cancel", "Cancelar"))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveEngineSelectorCard(
    selectedEngine: EngineType,
    isAgyaInstalled: Boolean,
    isDownloadingAgya: Boolean,
    openCodeInstallState: OpenCodeInstallState,
    codexInstallState: CodexInstallState,
    showInstallGuidance: Boolean,
    onSelectEngine: (EngineType) -> Unit,
    onInstallAgya: () -> Unit,
    onInstallOpenCode: () -> Unit,
    onInstallCodex: () -> Unit
) {
    val isOpenCodeReady = openCodeInstallState is OpenCodeInstallState.Ready
    val isCodexReady = codexInstallState is CodexInstallState.Ready
    Surface(
        shape = FirstGroupShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = t("ACTIVE ENGINE", "MOTOR ATIVO"),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            val engineOptions = listOf(
                EngineType.AGY to "Antigravity",
                EngineType.OPENCODE to "OpenCode",
                EngineType.CODEX to "Codex"
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                engineOptions.forEachIndexed { index, (engine, label) ->
                    SegmentedButton(
                        selected = selectedEngine == engine,
                        onClick = { onSelectEngine(engine) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = engineOptions.size
                        ),
                        icon = {
                            com.androidworkspace.ui.components.EngineLogo(
                                engine = engine,
                                size = 16.dp,
                                contentDescription = null
                            )
                        },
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

            AnimatedVisibility(
                visible = (showInstallGuidance && (!isAgyaInstalled || !isOpenCodeReady || !isCodexReady)) ||
                    (selectedEngine == EngineType.AGY && !isAgyaInstalled) ||
                    (selectedEngine == EngineType.OPENCODE && !isOpenCodeReady) ||
                    (selectedEngine == EngineType.CODEX && !isCodexReady),
                enter = expandVertically(AgyMotion.cardMorphIntSize()) + fadeIn(AgyMotion.subtleFadeSpec()),
                exit = shrinkVertically(AgyMotion.cardMorphIntSize()) + fadeOut(AgyMotion.subtleFadeSpec())
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        val guidanceText = when {
                            !isAgyaInstalled && isDownloadingAgya ->
                                "Antigravity is currently installing. You can select it once setup finishes."
                            !isOpenCodeReady && (openCodeInstallState is OpenCodeInstallState.Downloading ||
                                openCodeInstallState is OpenCodeInstallState.Extracting) ->
                                "OpenCode is currently installing. You can select it once setup finishes."
                            !isCodexReady && (codexInstallState is CodexInstallState.Downloading ||
                                codexInstallState is CodexInstallState.Extracting) ->
                                "Codex is currently installing. You can select it once setup finishes."
                            else ->
                                "Install the selected engine runtime below before switching to it."
                        }
                        Text(
                            text = guidanceText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isAgyaInstalled && !isDownloadingAgya && selectedEngine == EngineType.AGY) {
                            TextButton(
                                onClick = onInstallAgya,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(t("Install", "Instalar"))
                            }
                        } else if (!isOpenCodeReady && (openCodeInstallState is OpenCodeInstallState.NotInstalled ||
                            openCodeInstallState is OpenCodeInstallState.Error) &&
                            selectedEngine == EngineType.OPENCODE
                        ) {
                            TextButton(
                                onClick = onInstallOpenCode,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(t("Install", "Instalar"))
                            }
                        } else if (!isCodexReady && (codexInstallState is CodexInstallState.NotInstalled ||
                            codexInstallState is CodexInstallState.Error) &&
                            selectedEngine == EngineType.CODEX
                        ) {
                            TextButton(
                                onClick = onInstallCodex,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(t("Install", "Instalar"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgyaEngineCard(
    isActive: Boolean,
    isInstalled: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float,
    errorMessage: String?,
    hasGoogleCredentials: Boolean,
    engineVersion: String,
    isDark: Boolean,
    onInstall: () -> Unit,
    onOpenAuth: () -> Unit
) {
    Surface(
        shape = MiddleGroupShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.androidworkspace.ui.components.EngineLogo(
                    engine = EngineType.AGY,
                    size = 28.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Antigravity",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isActive) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = t("Active", "Ativo"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isInstalled && engineVersion.isNotBlank()) {
                            "Built-in Antigravity CLI (v$engineVersion)"
                        } else {
                            "Google Antigravity CLI"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isInstalled) {
                    val successColor = semanticSuccessColor(isDark)
                    val successBg = semanticSuccessContainerColor(isDark)
                    val onSuccessBg = onSemanticSuccessContainerColor(isDark)
                    Surface(
                        shape = CircleShape,
                        color = successBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = successColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = t("Ready", "Pronto"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = onSuccessBg
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = if (isDownloading) "Installing..." else "Not installed",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (isDownloading) {
                if (downloadProgress > 0f) {
                    LinearProgressIndicator(
                        progress = { downloadProgress.coerceIn(0f, 1f) },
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

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (!isInstalled) {
                if (isActive) {
                    Button(
                        onClick = onInstall,
                        enabled = !isDownloading,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isDownloading) "Installing Antigravity..." else "Install Antigravity",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    FilledTonalButton(
                        onClick = onInstall,
                        enabled = !isDownloading,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isDownloading) "Installing Antigravity..." else "Install Antigravity",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (hasGoogleCredentials) Icons.Default.CheckCircle else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (hasGoogleCredentials) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (hasGoogleCredentials) {
                            "Google account signed in"
                        } else {
                            "Sign in with Google to use cloud models"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }

                FilledTonalButton(
                    onClick = onOpenAuth,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasGoogleCredentials) "Re-authenticate Google" else "Sign In with Google",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenCodeRuntimeCard(
    isActive: Boolean,
    openCodeInstallState: OpenCodeInstallState,
    openCodeModel: String,
    isDark: Boolean,
    onOpenCodeModelChange: (String) -> Unit,
    onInstallOpenCode: () -> Unit,
    onRequestUninstall: () -> Unit,
    onOpenAlpineCommand: (AlpineQuickCommand) -> Unit,
    onOpenOpenCodeLogin: () -> Unit,
    openCodeAuthCount: Int
) {
    Surface(
        shape = MiddleGroupShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.androidworkspace.ui.components.EngineLogo(
                    engine = EngineType.OPENCODE,
                    size = 26.dp,
                    contentDescription = null
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "OpenCode CLI runtime",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isActive) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = t("Active", "Ativo"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Local coding agent executed inside Alpine Linux",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (openCodeInstallState) {
                OpenCodeInstallState.NotInstalled -> {
                    Text(
                        text = "Install the ARM64 OpenCode binary to run local coding sessions and custom providers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isActive) {
                        Button(
                            onClick = onInstallOpenCode,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = t("Install OpenCode", "Instalar OpenCode"),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onInstallOpenCode,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = t("Install OpenCode", "Instalar OpenCode"),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                is OpenCodeInstallState.Downloading -> {
                    val mbDownloaded = openCodeInstallState.bytesDownloaded / (1024f * 1024f)
                    val mbTotal = openCodeInstallState.totalBytes / (1024f * 1024f)
                    val pct = (openCodeInstallState.progress * 100f).roundToInt().coerceIn(0, 100)
                    val sizeReadout = if (openCodeInstallState.totalBytes > 0L) {
                        String.format(
                            Locale.US,
                            "%.1f MB / %.1f MB (%d%%)",
                            mbDownloaded,
                            mbTotal,
                            pct
                        )
                    } else {
                        String.format(Locale.US, "%.1f MB downloaded", mbDownloaded)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LoadingMorphIndicator(
                            size = 24.dp,
                            color = MaterialTheme.colorScheme.primary,
                            contentDescription = "Downloading OpenCode"
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = openCodeInstallState.phaseLabel.ifBlank { "Downloading OpenCode..." },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = sizeReadout,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (openCodeInstallState.totalBytes > 0L && openCodeInstallState.progress >= 0f) {
                        LinearProgressIndicator(
                            progress = { openCodeInstallState.progress.coerceIn(0f, 1f) },
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        LinearProgressIndicator(
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                is OpenCodeInstallState.Extracting -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LoadingMorphIndicator(
                            size = 24.dp,
                            color = MaterialTheme.colorScheme.primary,
                            contentDescription = "Extracting OpenCode"
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = openCodeInstallState.statusLabel.ifBlank { "Extracting OpenCode runtime..." },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (openCodeInstallState.progress > 0f) {
                                val pct = (openCodeInstallState.progress * 100f).roundToInt().coerceIn(0, 100)
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (openCodeInstallState.progress > 0f) {
                        LinearProgressIndicator(
                            progress = { openCodeInstallState.progress.coerceIn(0f, 1f) },
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        LinearProgressIndicator(
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                is OpenCodeInstallState.Ready -> {
                    val successColor = semanticSuccessColor(isDark)
                    val successBg = semanticSuccessContainerColor(isDark)
                    val onSuccessBg = onSemanticSuccessContainerColor(isDark)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = successBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = successColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = t("Ready", "Pronto"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = onSuccessBg
                                )
                            }
                        }

                        if (openCodeInstallState.version.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Text(
                                    text = openCodeInstallState.version,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    val focusManager = LocalFocusManager.current
                    var draftModel by rememberSaveable { mutableStateOf(openCodeModel) }
                    var lastSyncedModel by rememberSaveable { mutableStateOf(openCodeModel) }
                    var hadFocus by remember { mutableStateOf(false) }

                    LaunchedEffect(openCodeModel) {
                        if (openCodeModel != lastSyncedModel) {
                            lastSyncedModel = openCodeModel
                            if (openCodeModel != draftModel.trim()) {
                                draftModel = openCodeModel
                            }
                        }
                    }

                    val currentDraft by rememberUpdatedState(draftModel)
                    val currentSaved by rememberUpdatedState(openCodeModel)
                    val currentOnModelChange by rememberUpdatedState(onOpenCodeModelChange)

                    val commitDraftModel = {
                        val trimmed = currentDraft.trim()
                        if (trimmed != currentDraft) {
                            draftModel = trimmed
                        }
                        lastSyncedModel = trimmed
                        if (trimmed != currentSaved) {
                            currentOnModelChange(trimmed)
                        }
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            val trimmed = currentDraft.trim()
                            if (trimmed != currentSaved) {
                                currentOnModelChange(trimmed)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftModel,
                        onValueChange = { updated ->
                            draftModel = updated
                        },
                        label = { Text("Provider / model") },
                        placeholder = { Text("e.g. anthropic/claude-sonnet-4") },
                        supportingText = {
                            Text("Optional override passed to OpenCode")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                commitDraftModel()
                                focusManager.clearFocus()
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = if (draftModel.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = {
                                        draftModel = ""
                                        lastSyncedModel = ""
                                        onOpenCodeModelChange("")
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .semantics {
                                            contentDescription = "Clear provider and model"
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = null
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (hadFocus && !focusState.isFocused) {
                                    commitDraftModel()
                                }
                                hadFocus = focusState.isFocused
                            }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                commitDraftModel()
                                onOpenAlpineCommand(AlpineQuickCommand.OPENCODE)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = t("Launch OpenCode", "Abrir OpenCode"),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                commitDraftModel()
                                onOpenOpenCodeLogin()
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (openCodeAuthCount > 0) {
                                    "Sign In ($openCodeAuthCount)"
                                } else {
                                    "Sign In / Auth"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRequestUninstall,
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = t("Remove OpenCode", "Remover OpenCode"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                is OpenCodeInstallState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = openCodeInstallState.message.ifBlank {
                                    "OpenCode installation failed."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (isActive) {
                        Button(
                            onClick = onInstallOpenCode,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = t("Retry install", "Tentar novamente"),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onInstallOpenCode,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = t("Retry install", "Tentar novamente"),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleCliRuntimeCard(
    isActive: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: RoundedCornerShape,
    isDark: Boolean,
    isReady: Boolean,
    isInstalling: Boolean,
    installProgress: Float,
    installStatusLabel: String,
    errorMessage: String?,
    model: String,
    modelPlaceholder: String,
    authPreview: String?,
    authDialogTitle: String,
    authDialogHint: String,
    authKeyPlaceholder: String,
    onModelChange: (String) -> Unit,
    onInstall: () -> Unit,
    onUninstall: () -> Unit,
    onSaveSecret: (String, (Result<Unit>) -> Unit) -> Unit,
    onClearSecret: ((Result<Unit>) -> Unit) -> Unit,
    onOpenAuthScreen: (() -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    var showAuthDialog by rememberSaveable { mutableStateOf(false) }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.androidworkspace.ui.components.EngineLogo(
                    engine = EngineType.CODEX,
                    size = 26.dp,
                    contentDescription = null
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isActive) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = t("Active", "Ativo"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = when {
                        isReady -> semanticSuccessContainerColor(isDark)
                        errorMessage != null -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = when {
                            isReady -> "Ready"
                            isInstalling -> "Installing"
                            errorMessage != null -> "Error"
                            else -> "Not installed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            isReady -> onSemanticSuccessContainerColor(isDark)
                            errorMessage != null -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (isInstalling) {
                if (installProgress >= 0f) {
                    LinearProgressIndicator(
                        progress = { installProgress.coerceIn(0f, 1f) },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = installStatusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!isReady) {
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (isActive) {
                    Button(
                        onClick = onInstall,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (errorMessage != null) "Retry install" else "Install $title")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onInstall,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (errorMessage != null) "Retry install" else "Install $title")
                    }
                }
            } else {
                var draftModel by rememberSaveable { mutableStateOf(model) }
                var lastSyncedModel by rememberSaveable { mutableStateOf(model) }
                var hadFocus by remember { mutableStateOf(false) }

                LaunchedEffect(model) {
                    if (model != lastSyncedModel) {
                        lastSyncedModel = model
                        if (model != draftModel.trim()) {
                            draftModel = model
                        }
                    }
                }

                val currentDraft by rememberUpdatedState(draftModel)
                val currentSaved by rememberUpdatedState(model)
                val currentOnModelChange by rememberUpdatedState(onModelChange)

                val commitDraftModel = {
                    val trimmed = currentDraft.trim()
                    if (trimmed != currentDraft) {
                        draftModel = trimmed
                    }
                    lastSyncedModel = trimmed
                    if (trimmed != currentSaved) {
                        currentOnModelChange(trimmed)
                    }
                }

                DisposableEffect(Unit) {
                    onDispose {
                        val trimmed = currentDraft.trim()
                        if (trimmed != currentSaved) {
                            currentOnModelChange(trimmed)
                        }
                    }
                }

                OutlinedTextField(
                    value = draftModel,
                    onValueChange = { draftModel = it },
                    label = { Text("Default model (optional)") },
                    placeholder = { Text(modelPlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            commitDraftModel()
                            focusManager.clearFocus()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { state ->
                            if (hadFocus && !state.isFocused) {
                                commitDraftModel()
                            }
                            hadFocus = state.isFocused
                        }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            commitDraftModel()
                            if (onOpenAuthScreen != null) {
                                onOpenAuthScreen()
                            } else {
                                showAuthDialog = true
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (authPreview != null) "Signed In ($authPreview)" else "Sign In / API",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onUninstall,
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove $title",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAuthDialog) {
        CliTokenAuthDialog(
            title = authDialogTitle,
            hint = authDialogHint,
            placeholder = authKeyPlaceholder,
            existingPreview = authPreview,
            onDismiss = { showAuthDialog = false },
            onSave = { secret, onDone ->
                onSaveSecret(secret) { res ->
                    if (res.isSuccess) showAuthDialog = false
                    onDone(res)
                }
            },
            onClear = { onDone ->
                onClearSecret { res ->
                    if (res.isSuccess) showAuthDialog = false
                    onDone(res)
                }
            }
        )
    }
}

@Composable
private fun CliTokenAuthDialog(
    title: String,
    hint: String,
    placeholder: String,
    existingPreview: String?,
    onDismiss: () -> Unit,
    onSave: (String, (Result<Unit>) -> Unit) -> Unit,
    onClear: ((Result<Unit>) -> Unit) -> Unit
) {
    var secretInput by remember { mutableStateOf("") }
    var isVisible by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!existingPreview.isNullOrBlank()) {
                    Text(
                        text = "Current: $existingPreview",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = secretInput,
                    onValueChange = {
                        secretInput = it
                        errorText = null
                    },
                    enabled = !isBusy,
                    label = { Text("API Key / Token") },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    trailingIcon = {
                        IconButton(onClick = { isVisible = !isVisible }) {
                            Icon(
                                imageVector = if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isVisible) "Hide" else "Show"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && secretInput.isNotBlank(),
                onClick = {
                    isBusy = true
                    onSave(secretInput) { res ->
                        isBusy = false
                        res.onFailure { errorText = it.message ?: "Failed to save" }
                    }
                }
            ) {
                Text(t("Save", "Salvar"))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!existingPreview.isNullOrBlank()) {
                    TextButton(
                        enabled = !isBusy,
                        onClick = {
                            isBusy = true
                            onClear { res ->
                                isBusy = false
                                res.onFailure { errorText = it.message ?: "Failed to clear" }
                            }
                        }
                    ) {
                        Text(t("Sign Out", "Sair"), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(enabled = !isBusy, onClick = onDismiss) {
                    Text(t("Cancel", "Cancelar"))
                }
            }
        }
    )
}
