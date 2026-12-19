package com.androidworkspace.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidworkspace.runtime.CliAuthPhase
import com.androidworkspace.runtime.CliAuthPtyManager
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import com.androidworkspace.ui.theme.onSemanticSuccessContainerColor
import com.androidworkspace.ui.theme.semanticSuccessColor
import com.androidworkspace.ui.theme.semanticSuccessContainerColor

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private data class OpenCodeOAuthProviderOption(
    val id: String,
    val label: String,
    val queryText: String
)

private val OPENCODE_OAUTH_OPTIONS = listOf(
    OpenCodeOAuthProviderOption("openai", "OpenAI / ChatGPT", "OpenAI"),
    OpenCodeOAuthProviderOption("anthropic", "Anthropic / Claude", "Anthropic"),
    OpenCodeOAuthProviderOption("github-copilot", "GitHub Copilot", "GitHub Copilot"),
    OpenCodeOAuthProviderOption("google", "Google Gemini", "Google")
)

/**
 * Native Material 3 Expressive bottom sheet for browser OAuth / device-code sign-in
 * for Codex and OpenCode, keeping Terminal Login strictly secondary.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InAppCliAuthSheet(
    engine: EngineType,
    onDismiss: () -> Unit,
    onAuthCompleted: () -> Unit,
    onOpenTerminalFallback: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    val manager = remember(engine) { CliAuthPtyManager(context) }
    val phase by manager.phase.collectAsState()
    var selectedOpenCodeProvider by remember { mutableStateOf(OPENCODE_OAUTH_OPTIONS.first()) }
    var codePasteInput by remember { mutableStateOf("") }
    var autoLaunchedUrl by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Apply FLAG_SECURE while viewing or entering verification codes / OAuth state.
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

    fun copySensitiveCode(code: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText("Device Code", code).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        cm?.setPrimaryClip(clip)
    }

    fun openUrlInBrowser(url: String) {
        val uri = Uri.parse(url)
        val launchedCustomTab = runCatching {
            CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
            true
        }.getOrDefault(false)
        if (!launchedCustomTab) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                Toast.makeText(context, "Unable to open browser. Copy the link below.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(engine) {
        if (engine == EngineType.CODEX) {
            manager.startCodexDeviceAuth(scope)
        }
    }

    LaunchedEffect(phase) {
        val current = phase
        if (current is CliAuthPhase.AwaitingBrowser && current.url != autoLaunchedUrl && current.deviceCode == null) {
            // Auto-open browser once when OAuth URL arrives (without a pre-copy code step)
            autoLaunchedUrl = current.url
            openUrlInBrowser(current.url)
        } else if (current is CliAuthPhase.Completed) {
            kotlinx.coroutines.delay(550L)
            onAuthCompleted()
        }
    }

    DisposableEffect(manager) {
        onDispose {
            manager.terminate()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            manager.terminate()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                EngineLogo(engine = engine, size = 36.dp, contentDescription = null)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (engine == EngineType.CODEX) "Sign In with ChatGPT" else "Sign In to OpenCode",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (engine == EngineType.CODEX) {
                            "Browser device authorization (ChatGPT Plus / Pro / Team)"
                        } else {
                            "Browser OAuth sign-in for your provider"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (val current = phase) {
                CliAuthPhase.Idle -> {
                    Text(
                        text = "Choose which provider account you want to sign in with:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OPENCODE_OAUTH_OPTIONS.forEach { option ->
                            val selected = selectedOpenCodeProvider.id == option.id
                            FilterChip(
                                selected = selected,
                                onClick = { selectedOpenCodeProvider = option },
                                label = { Text(option.label) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }
                    Button(
                        onClick = {
                            manager.startOpenCodeOAuth(scope, selectedOpenCodeProvider.queryText)
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Continue in Browser", fontWeight = FontWeight.SemiBold)
                    }
                }

                is CliAuthPhase.Starting -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LoadingMorphIndicator(size = 24.dp, contentDescription = null)
                            Text(
                                text = current.statusLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is CliAuthPhase.AwaitingBrowser -> {
                    if (!current.deviceCode.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "One-Time Verification Code",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = current.deviceCode,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        copySensitiveCode(current.deviceCode)
                                        Toast.makeText(context, "Code copied: ${current.deviceCode}", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy")
                                }
                            }
                        }
                    }

                    Text(
                        text = current.statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            if (!current.deviceCode.isNullOrBlank()) {
                                copySensitiveCode(current.deviceCode)
                                Toast.makeText(context, "Code copied — paste in browser", Toast.LENGTH_SHORT).show()
                            }
                            openUrlInBrowser(current.url)
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (!current.deviceCode.isNullOrBlank()) {
                                "Copy Code & Open Browser"
                            } else {
                                "Open Browser Sign-In"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (current.allowsCodePaste) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = codePasteInput,
                                onValueChange = { codePasteInput = it },
                                label = { Text("Paste callback code (if shown)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        manager.submitInput(codePasteInput)
                                        codePasteInput = ""
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    manager.submitInput(codePasteInput)
                                    codePasteInput = ""
                                },
                                enabled = codePasteInput.isNotBlank(),
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(Icons.Default.Send, contentDescription = "Submit code")
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LoadingMorphIndicator(size = 16.dp, contentDescription = null)
                        Text(
                            text = "Waiting for browser verification...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                is CliAuthPhase.Completed -> {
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
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = onSemanticSuccessContainerColor(isDark)
                            )
                        }
                    }
                }

                is CliAuthPhase.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (engine == EngineType.CODEX) {
                                manager.startCodexDeviceAuth(scope)
                            } else {
                                manager.startOpenCodeOAuth(scope, selectedOpenCodeProvider.queryText)
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Retry Sign-In")
                    }
                }
            }

            if (engine == EngineType.CODEX) {
                Text(
                    text = "Note: ChatGPT Free accounts cannot run non-interactive `codex exec` turns. ChatGPT Plus/Pro/Team or an OpenAI API key is required.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Strictly secondary fallback: Terminal login
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = {
                        manager.terminate()
                        onOpenTerminalFallback()
                    },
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

                TextButton(
                    onClick = {
                        manager.terminate()
                        onDismiss()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Close")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
