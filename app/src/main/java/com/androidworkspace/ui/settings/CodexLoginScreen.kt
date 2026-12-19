package com.androidworkspace.ui.settings

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidworkspace.runtime.CodexAuthManager
import com.androidworkspace.runtime.CodexInstallState
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import com.androidworkspace.ui.theme.semanticSuccessColor
import kotlinx.coroutines.launch

private tailrec fun Context.findCodexActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findCodexActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodexLoginScreen(
    codexInstallState: CodexInstallState,
    authPreview: String?,
    codexModel: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onInstallCodex: () -> Unit,
    onStartBrowserSignIn: () -> Unit,
    onSaveApiKey: (apiKey: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onClearAuth: (onResult: (Result<Unit>) -> Unit) -> Unit,
    onApiKeyVerified: () -> Unit,
    onBrowserAuthSuccess: () -> Unit = onApiKeyVerified,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showInAppBrowserAuth by rememberSaveable { mutableStateOf(false) }

    // Apply FLAG_SECURE while entering or viewing API keys/tokens.
    DisposableEffect(Unit) {
        val window = context.findCodexActivity()?.window
        val hadSecureFlag = window != null &&
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        if (window != null && !hadSecureFlag) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (window != null && !hadSecureFlag) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    var apiKeyInput by remember { mutableStateOf("") }
    var isKeyVisible by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var apiKeyError by rememberSaveable { mutableStateOf<String?>(null) }

    val isCodexReady = codexInstallState is CodexInstallState.Ready

    if (showInAppBrowserAuth) {
        com.androidworkspace.ui.components.InAppCliAuthSheet(
            engine = com.androidworkspace.service.EngineType.CODEX,
            onDismiss = { showInAppBrowserAuth = false },
            onAuthCompleted = {
                showInAppBrowserAuth = false
                onRefresh()
                onBrowserAuthSuccess()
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
                onApiKeyVerified()
            }.onFailure { err ->
                apiKeyError = err.message ?: "Failed to verify Codex credentials."
            }
        }
    }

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
                    Text(
                        text = "Codex Sign In",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh auth status"
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Codex binary check banner
            AnimatedVisibility(
                visible = !isCodexReady,
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = when (codexInstallState) {
                                    is CodexInstallState.Downloading -> "Downloading Codex CLI..."
                                    is CodexInstallState.Extracting -> "Extracting Codex CLI..."
                                    is CodexInstallState.Error -> "Codex installation issue"
                                    else -> "Codex CLI not installed yet"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = when (codexInstallState) {
                                is CodexInstallState.Downloading -> codexInstallState.phaseLabel
                                is CodexInstallState.Extracting -> codexInstallState.statusLabel
                                is CodexInstallState.Error -> codexInstallState.message
                                else -> "Install the Codex runtime to use browser sign-in or run prompts. You can also save an API key below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        when (codexInstallState) {
                            is CodexInstallState.Downloading -> {
                                LinearProgressIndicator(
                                    progress = { codexInstallState.progress },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is CodexInstallState.Extracting -> {
                                LinearProgressIndicator(
                                    progress = { codexInstallState.progress },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            else -> {
                                Button(
                                    onClick = onInstallCodex,
                                    shape = CircleShape,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Install Codex")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Auth status card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (!authPreview.isNullOrBlank()) Icons.Default.CheckCircle else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (!authPreview.isNullOrBlank()) {
                            semanticSuccessColor(isDark)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (!authPreview.isNullOrBlank()) "Signed in" else "Not signed in",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (!authPreview.isNullOrBlank()) {
                                authPreview
                            } else {
                                "Sign in with your ChatGPT account or save an OpenAI API key"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = if (!authPreview.isNullOrBlank()) FontFamily.Monospace else FontFamily.Default,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!authPreview.isNullOrBlank()) {
                        IconButton(
                            onClick = {
                                onClearAuth { res ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (res.isSuccess) "Signed out of Codex"
                                            else (res.exceptionOrNull()?.message ?: "Failed to clear credentials")
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Sign out",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // 3. Browser OAuth Sign In (ChatGPT Plus / Pro / Team)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        com.androidworkspace.ui.components.EngineLogo(
                            engine = com.androidworkspace.service.EngineType.CODEX,
                            size = 24.dp,
                            contentDescription = null
                        )
                        Text(
                            text = "Sign In with ChatGPT",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Opens in-app browser device verification for ChatGPT Plus, Pro, or Team. ChatGPT Free accounts must use an OpenAI API key below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isCodexReady) {
                        Button(
                            onClick = { showInAppBrowserAuth = true },
                            enabled = !isSaving,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign In via Browser")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { showInAppBrowserAuth = true },
                            enabled = false,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Install Codex first")
                        }
                    }
                }
            }

            // 4. API Key Sign In
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Or Connect with API Key",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Enter an OpenAI API key from platform.openai.com. Stored in ~/.codex/auth.json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        visualTransformation = if (isKeyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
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
                        shape = RoundedCornerShape(16.dp),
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
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isSaving) "Verifying..." else "Verify & Save API Key")
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (codexModel.isNotBlank()) {
                            "Active Codex model: $codexModel. Screen capture is disabled here for your security."
                        } else {
                            "Tip: Set your default Codex model (e.g. o3 or gpt-5) in the Engine Hub or model selector. Screen capture is disabled here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isCodexReady) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(
                        onClick = onStartBrowserSignIn,
                        enabled = !isSaving,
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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
