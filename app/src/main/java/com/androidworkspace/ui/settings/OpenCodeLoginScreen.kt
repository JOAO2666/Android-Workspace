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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import com.androidworkspace.runtime.OpenCodeAuthEntry
import com.androidworkspace.runtime.OpenCodeAuthManager
import com.androidworkspace.runtime.OpenCodeInstallState
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import com.androidworkspace.ui.theme.onSemanticSuccessContainerColor
import com.androidworkspace.ui.theme.semanticSuccessColor
import com.androidworkspace.ui.theme.semanticSuccessContainerColor
import kotlinx.coroutines.launch

private const val CUSTOM_PROVIDER_KEY = "__custom__"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OpenCodeLoginScreen(
    openCodeInstallState: OpenCodeInstallState,
    authEntries: List<OpenCodeAuthEntry>,
    openCodeModel: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onInstallOpenCode: () -> Unit,
    onSaveApiKey: (providerId: String, apiKey: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onRemoveProvider: (providerId: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onClearAllProviders: (onResult: (Result<Unit>) -> Unit) -> Unit,
    onOpenTerminalAuth: () -> Unit,
    onContinueAsGuest: () -> Unit = onBack,
    onBrowserAuthSuccess: () -> Unit = onRefresh,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showInAppBrowserAuth by rememberSaveable { mutableStateOf(false) }

    // Apply FLAG_SECURE while entering or viewing API keys/credentials.
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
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

    var selectedPresetId by rememberSaveable { mutableStateOf("anthropic") }
    var customProviderId by rememberSaveable { mutableStateOf("") }
    // Keep secret inputs in memory only (never in rememberSaveable / savedInstanceState Bundle).
    var apiKeyInput by remember { mutableStateOf("") }
    var isKeyVisible by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var customProviderError by rememberSaveable { mutableStateOf<String?>(null) }
    var apiKeyError by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearAllDialog by rememberSaveable { mutableStateOf(false) }

    if (showInAppBrowserAuth) {
        com.androidworkspace.ui.components.InAppCliAuthSheet(
            engine = com.androidworkspace.service.EngineType.OPENCODE,
            onDismiss = { showInAppBrowserAuth = false },
            onAuthCompleted = {
                showInAppBrowserAuth = false
                onRefresh()
                onBrowserAuthSuccess()
            },
            onOpenTerminalFallback = {
                showInAppBrowserAuth = false
                onOpenTerminalAuth()
            }
        )
    }

    val selectedPreset = remember(selectedPresetId) {
        OpenCodeAuthManager.PRESET_PROVIDERS.firstOrNull { it.id == selectedPresetId }
    }
    val isCustomProvider = selectedPresetId == CUSTOM_PROVIDER_KEY
    val isOpenCodeReady = openCodeInstallState is OpenCodeInstallState.Ready
    val effectiveProviderId = if (isCustomProvider) customProviderId else selectedPresetId
    val showApiKeyForm = isCustomProvider || (selectedPreset?.supportsApiKey == true)
    val showTerminalOAuthButton = isOpenCodeReady && (isCustomProvider || (selectedPreset?.supportsOAuthInTerminal == true))

    fun submitApiKey() {
        val validProvider = OpenCodeAuthManager.normalizeAndValidateProviderId(effectiveProviderId)
        if (validProvider == null) {
            if (isCustomProvider) {
                customProviderError = "Enter a valid provider ID (lowercase letters, numbers, '.', '-', or '_')."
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
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Connected ${OpenCodeAuthManager.displayNameFor(validProvider)}"
                    )
                }
            }.onFailure { err ->
                apiKeyError = err.message ?: "Failed to save credentials."
            }
        }
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Sign out all OpenCode providers?") },
            text = {
                Text("This removes all saved OpenCode API keys and OAuth sessions from this device.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllDialog = false
                        onClearAllProviders { res ->
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (res.isSuccess) "All OpenCode credentials removed"
                                    else (res.exceptionOrNull()?.message ?: "Failed to clear credentials")
                                )
                            }
                        }
                    }
                ) {
                    Text("Sign Out All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Cancel")
                }
            }
        )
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
                        text = "OpenCode Sign In",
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
                .animateContentSize(animationSpec = com.androidworkspace.ui.theme.AgyMotion.cardMorphIntSize()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. OpenCode binary check banner (AC1)
            AnimatedVisibility(
                visible = !isOpenCodeReady,
                enter = fadeIn(com.androidworkspace.ui.theme.AgyMotion.subtleFadeSpec()) +
                    expandVertically(com.androidworkspace.ui.theme.AgyMotion.cardMorphIntSize()),
                exit = fadeOut(com.androidworkspace.ui.theme.AgyMotion.subtleFadeSpec()) +
                    shrinkVertically(com.androidworkspace.ui.theme.AgyMotion.cardMorphIntSize())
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
                                text = when (openCodeInstallState) {
                                    is OpenCodeInstallState.Downloading -> "Downloading OpenCode CLI..."
                                    is OpenCodeInstallState.Extracting -> "Extracting OpenCode CLI..."
                                    is OpenCodeInstallState.Error -> "OpenCode installation issue"
                                    else -> "OpenCode CLI not installed yet"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = when (openCodeInstallState) {
                                is OpenCodeInstallState.Downloading -> openCodeInstallState.phaseLabel
                                is OpenCodeInstallState.Extracting -> openCodeInstallState.statusLabel
                                is OpenCodeInstallState.Error -> openCodeInstallState.message
                                else -> "Install the OpenCode runtime to run prompts or use interactive OAuth login. You can install it now or pre-configure API keys below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        when (openCodeInstallState) {
                            is OpenCodeInstallState.Downloading -> {
                                LinearProgressIndicator(
                                    progress = { openCodeInstallState.progress },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is OpenCodeInstallState.Extracting -> {
                                LinearProgressIndicator(
                                    progress = { openCodeInstallState.progress },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            else -> {
                                FilledTonalButton(
                                    onClick = onInstallOpenCode,
                                    shape = CircleShape,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Install OpenCode")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Guest Mode & Browser Sign-In Options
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
                            engine = com.androidworkspace.service.EngineType.OPENCODE,
                            size = 24.dp
                        )
                        Text(
                            text = "OpenCode Access Options",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Continue as Guest with free built-in OpenCode models, sign in via browser OAuth, or enter an API key below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onContinueAsGuest,
                            enabled = !isSaving,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Continue as Guest", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { showInAppBrowserAuth = true },
                            enabled = isOpenCodeReady && !isSaving,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign In", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 3. Connected Providers Card (AC3)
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
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (authEntries.isNotEmpty()) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.Lock
                                },
                                contentDescription = null,
                                tint = if (authEntries.isNotEmpty()) {
                                    semanticSuccessColor(isDark)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Column {
                                Text(
                                    text = if (authEntries.isEmpty()) {
                                        "No providers connected"
                                    } else {
                                        "${authEntries.size} provider${if (authEntries.size == 1) "" else "s"} connected"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Stored locally in OpenCode auth.json",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (authEntries.size > 1) {
                            TextButton(onClick = { showClearAllDialog = true }) {
                                Text("Sign Out All", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    if (authEntries.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        authEntries.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = OpenCodeAuthManager.displayNameFor(entry.providerId),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = if (entry.isExpired) {
                                                    MaterialTheme.colorScheme.errorContainer
                                                } else {
                                                    semanticSuccessContainerColor(isDark)
                                                }
                                            ) {
                                                Text(
                                                    text = when {
                                                        entry.isExpired -> "Expired"
                                                        entry.type == "oauth" -> "OAuth"
                                                        else -> "API Key"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (entry.isExpired) {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    } else {
                                                        onSemanticSuccessContainerColor(isDark)
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${entry.providerId} • ${entry.maskedPreview}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onRemoveProvider(entry.providerId) { res ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        if (res.isSuccess) {
                                                            "Removed ${OpenCodeAuthManager.displayNameFor(entry.providerId)}"
                                                        } else {
                                                            res.exceptionOrNull()?.message ?: "Failed to remove provider"
                                                        }
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Remove ${entry.providerId}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Add / Update Provider Sign-In Card (AC2, AC4)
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
                            text = "Connect a Provider",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OpenCodeAuthManager.PRESET_PROVIDERS.forEach { preset ->
                            val selected = selectedPresetId == preset.id
                            FilterChip(
                                selected = selected,
                                enabled = !isSaving,
                                onClick = {
                                    selectedPresetId = preset.id
                                    customProviderError = null
                                    apiKeyError = null
                                },
                                label = {
                                    Text(
                                        text = preset.displayName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                        FilterChip(
                            selected = isCustomProvider,
                            enabled = !isSaving,
                            onClick = {
                                selectedPresetId = CUSTOM_PROVIDER_KEY
                                customProviderError = null
                                apiKeyError = null
                            },
                            label = { Text("Custom") },
                            leadingIcon = if (isCustomProvider) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }

                    Text(
                        text = if (isCustomProvider) {
                            "Enter any OpenCode provider ID (e.g. bedrock, together, mistral, fireworks-ai)."
                        } else {
                            selectedPreset?.authHint.orEmpty()
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedVisibility(visible = isCustomProvider) {
                        OutlinedTextField(
                            value = customProviderId,
                            onValueChange = {
                                customProviderId = it
                                customProviderError = null
                            },
                            enabled = !isSaving,
                            label = { Text("Provider ID") },
                            placeholder = { Text("e.g. mistral") },
                            isError = customProviderError != null,
                            supportingText = customProviderError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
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
                            label = { Text("API Key") },
                            placeholder = {
                                val hint = selectedPreset?.keyHint?.ifBlank { "Paste your API key" } ?: "Paste your API key"
                                Text(hint)
                            },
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
                            keyboardActions = KeyboardActions(
                                onDone = { submitApiKey() }
                            ),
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
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Clear key"
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            enabled = !isSaving,
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                val clip = cm?.primaryClip
                                                val clipText = clip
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
                                            Icon(
                                                imageVector = Icons.Default.ContentPaste,
                                                contentDescription = "Paste API key"
                                            )
                                        }
                                    }
                                    IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                        Icon(
                                            imageVector = if (isKeyVisible) {
                                                Icons.Default.VisibilityOff
                                            } else {
                                                Icons.Default.Visibility
                                            },
                                            contentDescription = if (isKeyVisible) "Hide key" else "Show key"
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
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
                            Text(if (isSaving) "Saving..." else "Save & Connect")
                        }
                    }

                    if (showTerminalOAuthButton) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(
                                onClick = onOpenTerminalAuth,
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
                }
            }

            // 4. Helpful footer note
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
                        text = if (openCodeModel.isNotBlank()) {
                            "Active OpenCode model: $openCodeModel. Screen capture is disabled here for your security."
                        } else {
                            "Tip: Set your default model (e.g. anthropic/claude-sonnet-4) in the Engine Hub or model selector. Screen capture is disabled here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
