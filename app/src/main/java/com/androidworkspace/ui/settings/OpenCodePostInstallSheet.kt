package com.androidworkspace.ui.settings

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidworkspace.runtime.OpenCodeAuthManager

private const val POST_INSTALL_CUSTOM_KEY = "__custom__"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OpenCodePostInstallSheet(
    onDismiss: () -> Unit,
    onChooseGuestMode: () -> Unit,
    onChooseBrowserSignIn: () -> Unit,
    onVerifyAndSaveApiKey: (providerId: String, apiKey: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onApiKeyVerified: (providerDisplayName: String) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Apply FLAG_SECURE while entering API keys or authenticating.
    DisposableEffect(context) {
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

    var showApiForm by rememberSaveable { mutableStateOf(false) }
    var showInAppBrowserAuth by rememberSaveable { mutableStateOf(false) }
    var selectedProviderId by rememberSaveable { mutableStateOf("anthropic") }
    var customProviderId by rememberSaveable { mutableStateOf("") }
    var apiKeyInput by remember { mutableStateOf("") }
    var isKeyVisible by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var customProviderError by rememberSaveable { mutableStateOf<String?>(null) }
    var apiKeyError by rememberSaveable { mutableStateOf<String?>(null) }

    val apiProviders = remember {
        OpenCodeAuthManager.PRESET_PROVIDERS.filter { it.supportsApiKey }
    }
    val isCustom = selectedProviderId == POST_INSTALL_CUSTOM_KEY
    val selectedPreset = remember(selectedProviderId) {
        apiProviders.firstOrNull { it.id == selectedProviderId }
    }

    fun submitApiKey() {
        val rawProvider = if (isCustom) customProviderId else selectedProviderId
        val validProvider = OpenCodeAuthManager.normalizeAndValidateProviderId(rawProvider)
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
        isVerifying = true
        onVerifyAndSaveApiKey(validProvider, validKey) { result ->
            isVerifying = false
            result.onSuccess {
                apiKeyInput = ""
                isKeyVisible = false
                onApiKeyVerified(OpenCodeAuthManager.displayNameFor(validProvider))
            }.onFailure { err ->
                apiKeyError = err.message ?: "Verification failed."
            }
        }
    }

    if (showInAppBrowserAuth) {
        com.androidworkspace.ui.components.InAppCliAuthSheet(
            engine = com.androidworkspace.service.EngineType.OPENCODE,
            onDismiss = { showInAppBrowserAuth = false },
            onAuthCompleted = {
                showInAppBrowserAuth = false
                onApiKeyVerified("OAuth")
            },
            onOpenTerminalFallback = {
                showInAppBrowserAuth = false
                onChooseBrowserSignIn()
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .animateContentSize(animationSpec = com.androidworkspace.ui.theme.AgyMotion.cardMorphIntSize()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showApiForm) {
                    IconButton(
                        enabled = !isVerifying,
                        onClick = {
                            showApiForm = false
                            customProviderError = null
                            apiKeyError = null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showApiForm) "Connect with API Key" else "OpenCode Installed",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (showApiForm) {
                            "Choose your provider and verify your API key"
                        } else {
                            "Choose how you want to start OpenCode"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!showApiForm) {
                OpenCodeModeOptionCard(
                    icon = Icons.Default.Person,
                    title = "Continue as Guest",
                    subtitle = "Use free built-in OpenCode models without signing in",
                    badge = "Guest",
                    onClick = onChooseGuestMode
                )

                OpenCodeModeOptionCard(
                    icon = Icons.Default.Key,
                    title = "API Key",
                    subtitle = "Verify & save an Anthropic, OpenAI, Google, or custom key",
                    badge = "Key",
                    onClick = { showApiForm = true }
                )

                OpenCodeModeOptionCard(
                    icon = Icons.Default.OpenInBrowser,
                    title = "Sign In",
                    subtitle = "Authenticate with your provider account in your browser",
                    badge = "OAuth",
                    onClick = { showInAppBrowserAuth = true }
                )

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.TextButton(
                        onClick = onChooseBrowserSignIn,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Terminal Login (Fallback)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    apiProviders.forEach { preset ->
                        val selected = selectedProviderId == preset.id
                        FilterChip(
                            selected = selected,
                            enabled = !isVerifying,
                            onClick = {
                                selectedProviderId = preset.id
                                customProviderError = null
                                apiKeyError = null
                            },
                            label = { Text(preset.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                    FilterChip(
                        selected = isCustom,
                        enabled = !isVerifying,
                        onClick = {
                            selectedProviderId = POST_INSTALL_CUSTOM_KEY
                            customProviderError = null
                            apiKeyError = null
                        },
                        label = { Text("Custom") },
                        leadingIcon = if (isCustom) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }

                AnimatedVisibility(visible = isCustom) {
                    OutlinedTextField(
                        value = customProviderId,
                        onValueChange = {
                            customProviderId = it
                            customProviderError = null
                        },
                        enabled = !isVerifying,
                        label = { Text("Provider ID") },
                        placeholder = { Text("e.g. mistral") },
                        isError = customProviderError != null,
                        supportingText = customProviderError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        apiKeyError = null
                    },
                    enabled = !isVerifying,
                    label = { Text("API Key") },
                    placeholder = { Text(selectedPreset?.keyHint?.ifBlank { "Paste your API key" } ?: "Paste your API key") },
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
                                    enabled = !isVerifying,
                                    onClick = { apiKeyInput = ""; apiKeyError = null }
                                ) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            } else {
                                IconButton(
                                    enabled = !isVerifying,
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val clipText = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                                        if (!clipText.isNullOrBlank()) {
                                            apiKeyInput = clipText.trim()
                                            apiKeyError = null
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
                                }
                            }
                            IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                Icon(
                                    imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isKeyVisible) "Hide" else "Show"
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { submitApiKey() },
                    enabled = !isVerifying && apiKeyInput.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isVerifying) "Verifying..." else "Verify & Switch to OpenCode")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun OpenCodeModeOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
