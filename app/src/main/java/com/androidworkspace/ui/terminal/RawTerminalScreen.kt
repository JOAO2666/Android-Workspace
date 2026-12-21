package com.androidworkspace.ui.terminal

import com.androidworkspace.ui.i18n.t
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.androidworkspace.service.AgySessionService
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.LocalReducedMotion
import com.androidworkspace.ui.todo.TerminalErrorExtractor
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import java.io.File

// Modern Terminal Dark Palette (scoped strictly to the inner terminal card)
private val TerminalBackgroundColor = Color(0xFF0D1117)
private val TerminalHeaderColor = Color(0xFF161B22)
private val TerminalBorderColor = Color(0xFF30363D)
private val TerminalTextColor = Color(0xFFE6EDF3)
private val TerminalMutedTextColor = Color(0xFF8B949E)
private val TerminalRunningColor = Color(0xFF3FB950)
private val TerminalExitedColor = Color(0xFFF85149)

private data class GuidedCommandItem(
    val category: String,
    val title: String,
    val description: String,
    val command: String,
    val needsArgument: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RawTerminalScreen(
    viewModel: TerminalViewModel,
    modifier: Modifier = Modifier,
    onOpenDrawer: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onSaveErrorToTodo: ((title: String, notes: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current

    val session by viewModel.sessionFlow.collectAsState()
    val isCurrentSessionRunning by viewModel.currentSessionRunningFlow.collectAsState()
    val isCtrlActive by viewModel.isCtrlActive.collectAsState()
    val isAltActive by viewModel.isAltActive.collectAsState()
    val ctrlState by viewModel.ctrlState.collectAsState()
    val altState by viewModel.altState.collectAsState()
    val fontSizeSp by viewModel.fontSizeSp.collectAsState()
    val sessionType by viewModel.sessionTypeFlow.collectAsState()
    val selectedEngine by viewModel.selectedEngine.collectAsState()
    val pendingMultilinePaste by viewModel.pendingMultilinePaste.collectAsState()
    val pendingDirectorySwitch by viewModel.pendingDirectorySwitch.collectAsState()
    val textSizePx = with(density) { fontSizeSp.sp.roundToPx() }

    var terminalViewRef by remember { mutableStateOf<TerminalView?>(null) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showCommandsSheet by rememberSaveable { mutableStateOf(false) }
    var showTipsDialog by rememberSaveable { mutableStateOf(false) }
    var showKillConfirmDialog by remember { mutableStateOf(false) }
    var isCopyMode by remember { mutableStateOf(false) }
    var showCommandBar by rememberSaveable { mutableStateOf(false) }
    var commandInput by rememberSaveable { mutableStateOf("") }
    var showHistoryMenu by remember { mutableStateOf(false) }
    val commandHistory = remember { mutableStateListOf<String>() }
    val snackbarHostState = remember { SnackbarHostState() }

    val guidedCommands = remember {
        listOf(
            GuidedCommandItem(
                category = "Files & Navigation",
                title = "List files & details",
                description = "Shows all files, hidden items, and permissions in the current folder",
                command = "ls -la"
            ),
            GuidedCommandItem(
                category = "Files & Navigation",
                title = "Current folder path",
                description = "Prints the full directory path you are currently inside",
                command = "pwd"
            ),
            GuidedCommandItem(
                category = "Files & Navigation",
                title = "Open folder",
                description = "Switch into a folder (insert and type folder name)",
                command = "cd ",
                needsArgument = true
            ),
            GuidedCommandItem(
                category = "Files & Navigation",
                title = "Clear screen",
                description = "Wipes visible scrollback clutter cleanly",
                command = "clear"
            ),
            GuidedCommandItem(
                category = "Git & Code",
                title = "Check Git status",
                description = "See modified, staged, or untracked files in your repo",
                command = "git status"
            ),
            GuidedCommandItem(
                category = "Git & Code",
                title = "View code changes",
                description = "Inspect summary of uncommitted file diffs",
                command = "git diff --stat"
            ),
            GuidedCommandItem(
                category = "Git & Code",
                title = "Recent commits",
                description = "View the latest 8 commits on the current branch",
                command = "git log -n 8 --oneline"
            ),
            GuidedCommandItem(
                category = "Packages & Runtimes",
                title = "Update Alpine packages",
                description = "Refresh Alpine Linux apk package index",
                command = "apk update"
            ),
            GuidedCommandItem(
                category = "Packages & Runtimes",
                title = "Install Alpine package",
                description = "Install a Linux tool via apk (insert and add package name)",
                command = "apk add ",
                needsArgument = true
            ),
            GuidedCommandItem(
                category = "Packages & Runtimes",
                title = "Check Node & Python",
                description = "Verify installed Node.js, npm, and Python versions",
                command = "node -v && npm -v && python3 --version"
            ),
            GuidedCommandItem(
                category = "System",
                title = "Disk usage",
                description = "Check available storage space",
                command = "df -h"
            )
        )
    }

    val runCommandLine: (String) -> Unit = { rawCmd ->
        val cmd = rawCmd.trimEnd('\r', '\n')
        if (cmd.isNotBlank()) {
            try {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } catch (_: Exception) {}
            commandHistory.remove(cmd)
            commandHistory.add(0, cmd)
            if (commandHistory.size > 15) {
                commandHistory.removeAt(commandHistory.lastIndex)
            }
            viewModel.sendText("$cmd\r")
        }
    }

    val copyTerminalLog: () -> Unit = {
        val transcript = try {
            session?.emulator?.screen?.transcriptText ?: ""
        } catch (_: Exception) {
            ""
        }

        if (transcript.isBlank()) {
            viewModel.emitFeedback("No terminal output to copy")
        } else {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard != null) {
                val trimmed = transcript.trimEnd()
                try {
                    val clip = ClipData.newPlainText("Antigravity Terminal Log", trimmed)
                    clipboard.setPrimaryClip(clip)
                    viewModel.emitFeedback("Terminal transcript copied to clipboard")
                } catch (_: Exception) {
                    val maxChars = 80_000
                    val truncated = if (trimmed.length > maxChars) {
                        trimmed.takeLast(maxChars)
                    } else {
                        trimmed
                    }
                    try {
                        val fallbackClip = ClipData.newPlainText("Antigravity Terminal Log", truncated)
                        clipboard.setPrimaryClip(fallbackClip)
                        viewModel.emitFeedback("Copied last ${truncated.length} chars (log truncated)")
                    } catch (_: Exception) {
                        viewModel.emitFeedback("Failed to copy terminal log to clipboard")
                    }
                }
            }
        }
    }

    LaunchedEffect(snackbarHostState) {
        viewModel.feedbackEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                duration = if (event.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && event.isRestartAction) {
                viewModel.restartSession()
            }
        }
    }

    // Ensure session and foreground service are initiated, and observe screen updates via SharedFlow
    LaunchedEffect(Unit) {
        AgySessionService.startService(context)
        viewModel.getOrCreateSession()
        viewModel.screenUpdates.collect {
            terminalViewRef?.let { view ->
                view.post {
                    view.onScreenUpdated()
                }
            }
        }
    }

    LaunchedEffect(session) {
        isCopyMode = false
    }

    val isAlpine = sessionType == TerminalSessionType.ALPINE_SHELL

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = TopAppBarDefaults.windowInsets.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                ),
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = t("Back", "Voltar"),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else if (onOpenDrawer != null) {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = t("Open navigation menu", "Abrir menu"),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                title = {
                    val pulseAlpha = if (isCurrentSessionRunning && !reducedMotion) {
                        val inf = rememberInfiniteTransition(label = "term_status_pulse")
                        inf.animateFloat(
                            initialValue = 0.45f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(900),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "term_dot_alpha"
                        ).value
                    } else {
                        1f
                    }
                    val isDarkTheme = com.androidworkspace.ui.theme.LocalIsDarkTheme.current
                    val statusColor = if (isCurrentSessionRunning) {
                        com.androidworkspace.ui.theme.semanticSuccessColor(isDarkTheme)
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                    val statusSuffix = if (isCurrentSessionRunning) "Running" else "Stopped"
                    Column {
                        Text(
                            text = t("Terminal", "Terminal"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer { alpha = pulseAlpha }
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = if (isAlpine) {
                                    "Alpine Shell • $statusSuffix"
                                } else {
                                    "Current Engine (${selectedEngine.displayName}) • $statusSuffix"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                actions = {
                    IconButton(onClick = { showCommandsSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = t("Command guide & snippets", "Guia de comandos"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box {
                        IconButton(onClick = { showOptionsMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = t("More terminal actions", "Mais ações do terminal"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (showCommandBar) "Hide Easy Command Bar" else "Show Easy Command Bar") },
                                leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showOptionsMenu = false
                                    showCommandBar = !showCommandBar
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Copy Full Log") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showOptionsMenu = false
                                    copyTerminalLog()
                                }
                            )

                            if (onSaveErrorToTodo != null) {
                                DropdownMenuItem(
                                    text = { Text("Save Error to To-Do") },
                                    leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showOptionsMenu = false
                                        val transcript = try {
                                            session?.emulator?.screen?.transcriptText ?: ""
                                        } catch (_: Exception) {
                                            ""
                                        }
                                        val snippet = TerminalErrorExtractor.extract(transcript)
                                        if (snippet == null) {
                                            viewModel.emitFeedback("No terminal output to save")
                                        } else {
                                            onSaveErrorToTodo(snippet.title, snippet.notes)
                                            viewModel.emitFeedback("Saved error to To-Do list")
                                        }
                                    }
                                )
                            }

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (fontSizeSp < 28) "Larger Text (${fontSizeSp + 1}sp)"
                                        else "Larger Text (${fontSizeSp}sp Max)"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.TextIncrease, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                enabled = fontSizeSp < 28,
                                onClick = { viewModel.increaseFontSize() }
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (fontSizeSp > 8) "Smaller Text (${fontSizeSp - 1}sp)"
                                        else "Smaller Text (${fontSizeSp}sp Min)"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.TextDecrease, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                enabled = fontSizeSp > 8,
                                onClick = { viewModel.decreaseFontSize() }
                            )

                            DropdownMenuItem(
                                text = { Text("Restart Session") },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showOptionsMenu = false
                                    viewModel.restartSession()
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Quick Tips") },
                                leadingIcon = { Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showOptionsMenu = false
                                    showTipsDialog = true
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Stop Process", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) },
                                enabled = isCurrentSessionRunning,
                                onClick = {
                                    showOptionsMenu = false
                                    showKillConfirmDialog = true
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                    .windowInsetsPadding(
                        WindowInsets.ime
                            .union(WindowInsets.navigationBars)
                            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    )
            ) {
                // Easy Command Bar: normal mobile text input with autocorrect, paste, history & Run button
                AnimatedVisibility(
                    visible = showCommandBar,
                    enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                    exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
                ) {
                    val canRunCommand = session != null && isCurrentSessionRunning
                    val hasTypedCommand = commandInput.isNotBlank()
                    val runColorSpec = AgyMotion.specOrSnap(tween<Color>(200), reducedMotion)
                    val runButtonColor by animateColorAsState(
                        targetValue = if (canRunCommand && hasTypedCommand) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        animationSpec = runColorSpec,
                        label = "cmd_run_bg"
                    )
                    val runIconColor by animateColorAsState(
                        targetValue = if (canRunCommand && hasTypedCommand) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                        animationSpec = runColorSpec,
                        label = "cmd_run_fg"
                    )

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = ">_",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }

                            BasicTextField(
                                value = commandInput,
                                onValueChange = { commandInput = it },
                                enabled = canRunCommand,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (canRunCommand && commandInput.isNotBlank()) {
                                            runCommandLine(commandInput)
                                            commandInput = ""
                                        }
                                    }
                                ),
                                decorationBox = { inner ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (commandInput.isEmpty()) {
                                            Text(
                                                text = if (canRunCommand) {
                                                    "Type a command (e.g. ls, git status)..."
                                                } else {
                                                    "Restart session to run commands"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )

                            if (commandHistory.isNotEmpty()) {
                                Box {
                                    IconButton(
                                        onClick = { showHistoryMenu = true },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = "Recent commands",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showHistoryMenu,
                                        onDismissRequest = { showHistoryMenu = false }
                                    ) {
                                        commandHistory.forEach { pastCmd ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = pastCmd,
                                                        fontFamily = FontFamily.Monospace,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.widthIn(max = 240.dp)
                                                    )
                                                },
                                                onClick = {
                                                    commandInput = pastCmd
                                                    showHistoryMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (commandInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { commandInput = "" },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = t("Clear command", "Limpar comando"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            FilledIconButton(
                                onClick = {
                                    if (canRunCommand && hasTypedCommand) {
                                        runCommandLine(commandInput)
                                        commandInput = ""
                                    }
                                },
                                enabled = canRunCommand && hasTypedCommand,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = runButtonColor,
                                    contentColor = runIconColor,
                                    disabledContainerColor = runButtonColor,
                                    disabledContentColor = runIconColor
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = t("Run command", "Executar comando"),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Extra Keys Toolbar
                ExtraKeysToolbar(
                    isCtrlActive = isCtrlActive,
                    onCtrlToggle = { viewModel.toggleCtrl() },
                    onKey = { key -> viewModel.sendSpecialKey(key) },
                    onCopyLog = copyTerminalLog,
                    onToggleKeyboard = {
                        terminalViewRef?.let { view ->
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            val isImeVisible = ViewCompat.getRootWindowInsets(view)
                                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                            if (isImeVisible) {
                                imm?.hideSoftInputFromWindow(view.windowToken, 0)
                            } else {
                                if (isCopyMode) {
                                    view.stopTextSelectionMode()
                                    isCopyMode = false
                                }
                                view.requestFocus()
                                imm?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
                            }
                        }
                    },
                    isAltActive = isAltActive,
                    onAltToggle = { viewModel.toggleAlt() },
                    onPaste = {
                        if (!viewModel.pasteFromClipboard()) {
                            viewModel.emitFeedback("Clipboard is empty")
                        }
                    },
                    showCommandBar = showCommandBar,
                    onToggleCommandBar = { showCommandBar = !showCommandBar },
                    ctrlState = ctrlState,
                    altState = altState,
                    enabled = session != null && isCurrentSessionRunning,
                    canCopyLog = session != null
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // --- Compact Session Switcher ---
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                SegmentedButton(
                    selected = !isAlpine,
                    onClick = { viewModel.switchSession(TerminalSessionType.AGY_CLI) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = !isAlpine) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                            )
                        }
                    },
                    label = {
                        Text(
                            text = t("Current Engine", "Motor atual"),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                SegmentedButton(
                    selected = isAlpine,
                    onClick = { viewModel.switchSession(TerminalSessionType.ALPINE_SHELL) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = isAlpine) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                            )
                        }
                    },
                    label = {
                        Text(
                            text = "Alpine Shell",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            // --- Terminal Window Container ---
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                shape = RoundedCornerShape(12.dp),
                color = TerminalBackgroundColor,
                border = BorderStroke(1.dp, TerminalBorderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                ) {

                    // Copy-Mode Feedback Banner
                    AnimatedVisibility(
                        visible = isCopyMode,
                        enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                        exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = t("Select text to copy — tap Done when finished", "Selecione o texto para copiar e toque em Pronto"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    terminalViewRef?.stopTextSelectionMode()
                                    isCopyMode = false
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Text(
                                    text = t("Done", "Pronto"),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Inline Restart Banner on Exited Sessions
                    AnimatedVisibility(
                        visible = session != null && !isCurrentSessionRunning,
                        enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                        exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = t("Session stopped. Output preserved.", "Sessão encerrada. Saída preservada."),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (onSaveErrorToTodo != null) {
                                TextButton(
                                    onClick = {
                                        val transcript = try {
                                            session?.emulator?.screen?.transcriptText ?: ""
                                        } catch (_: Exception) {
                                            ""
                                        }
                                        val snippet = TerminalErrorExtractor.extract(transcript)
                                        if (snippet == null) {
                                            viewModel.emitFeedback("No terminal output to save")
                                        } else {
                                            onSaveErrorToTodo(snippet.title, snippet.notes)
                                            viewModel.emitFeedback("Saved error to To-Do list")
                                        }
                                    }
                                ) {
                                    Text(t("Save Error", "Salvar erro"), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            FilledTonalButton(
                                onClick = { viewModel.restartSession() },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = t("Restart", "Reiniciar"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Native Terminal View
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                TerminalView(ctx, null).apply {
                                    isFocusable = true
                                    isFocusableInTouchMode = true
                                    setTextSize(textSizePx)
                                    tag = textSizePx
                                    setTypeface(Typeface.MONOSPACE)

                                    session?.let { attachSession(it) }

                                    setTerminalViewClient(object : TerminalViewClient {
                                        private var scaleAccumulator = 1.0f

                                        override fun onScale(scale: Float): Float {
                                            scaleAccumulator *= scale
                                            return when {
                                                scaleAccumulator >= 1.15f -> {
                                                    viewModel.increaseFontSize()
                                                    scaleAccumulator = 1.0f
                                                    1.0f
                                                }
                                                scaleAccumulator <= 0.85f -> {
                                                    viewModel.decreaseFontSize()
                                                    scaleAccumulator = 1.0f
                                                    1.0f
                                                }
                                                else -> scale
                                            }
                                        }

                                        override fun onSingleTapUp(e: MotionEvent) {
                                            requestFocus()
                                            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                            imm?.showSoftInput(this@apply, InputMethodManager.SHOW_IMPLICIT)
                                        }

                                        override fun shouldBackButtonBeMappedToEscape(): Boolean = false
                                        override fun shouldEnforceCharBasedInput(): Boolean = true
                                        override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
                                        override fun isTerminalViewSelected(): Boolean = true
                                        override fun copyModeChanged(copyMode: Boolean) {
                                            isCopyMode = copyMode
                                        }
                                        override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TerminalSession?): Boolean {
                                            if (!KeyEvent.isModifierKey(keyCode)) {
                                                post {
                                                    viewModel.unlatchCtrl()
                                                    viewModel.unlatchAlt()
                                                }
                                            }
                                            return false
                                        }
                                        override fun onKeyUp(keyCode: Int, e: KeyEvent?): Boolean = false
                                        override fun onLongPress(event: MotionEvent): Boolean = false

                                        override fun readControlKey(): Boolean =
                                            viewModel.ctrlState.value != ModifierState.OFF

                                        override fun readAltKey(): Boolean =
                                            viewModel.altState.value != ModifierState.OFF
                                        override fun readShiftKey(): Boolean = false
                                        override fun readFnKey(): Boolean = false
                                        override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession?): Boolean {
                                            viewModel.unlatchCtrl()
                                            viewModel.unlatchAlt()
                                            return false
                                        }
                                        override fun onEmulatorSet() {}
                                        override fun logError(tag: String, message: String) {}
                                        override fun logWarn(tag: String, message: String) {}
                                        override fun logInfo(tag: String, message: String) {}
                                        override fun logDebug(tag: String, message: String) {}
                                        override fun logVerbose(tag: String, message: String) {}
                                        override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) {}
                                        override fun logStackTrace(tag: String, e: Exception) {}
                                    })

                                    terminalViewRef = this
                                    post {
                                        requestFocus()
                                        onScreenUpdated()
                                    }
                                }
                            },
                            update = { view ->
                                if (view.tag != textSizePx) {
                                    view.setTextSize(textSizePx)
                                    view.tag = textSizePx
                                }
                                if (session != null) {
                                    if (view.currentSession != session) {
                                        view.stopTextSelectionMode()
                                        view.attachSession(session)
                                        view.post { view.onScreenUpdated() }
                                    }
                                } else if (view.currentSession != null) {
                                    view.stopTextSelectionMode()
                                    view.attachSession(null)
                                }
                            },
                            onRelease = { view ->
                                if (terminalViewRef === view) {
                                    terminalViewRef = null
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Command Guide & Quick Snippets Bottom Sheet
    if (showCommandsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val groupedCommands = remember(guidedCommands) {
            guidedCommands.groupBy { it.category }
        }
        val canRunSheetCommand = session != null && isCurrentSessionRunning

        ModalBottomSheet(
            onDismissRequest = { showCommandsSheet = false },
            sheetState = sheetState,
            containerColor = BottomSheetDefaults.ContainerColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "sheet_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = t("Command Guide", "Guia de Comandos"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = t("Tap Run to execute immediately, or Insert to edit in the Command Bar first.", "Toque em Executar ou em Inserir para editar antes."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                groupedCommands.forEach { (category, itemsInCategory) ->
                    item(key = "cat_$category") {
                        Text(
                            text = category.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    items(itemsInCategory, key = { "${it.category}_${it.command}" }) { item ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                                    ) {
                                        Text(
                                            text = item.command.trimEnd(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            commandInput = item.command
                                            showCommandBar = true
                                            showCommandsSheet = false
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(t("Insert", "Inserir"), style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (!item.needsArgument) {
                                        FilledTonalButton(
                                            onClick = {
                                                runCommandLine(item.command)
                                                showCommandsSheet = false
                                            },
                                            enabled = canRunSheetCommand,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(t("Run", "Executar"), style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTipsDialog) {
        AlertDialog(
            onDismissRequest = { showTipsDialog = false },
            title = { Text("Terminal Quick Tips") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "• Easy Command Bar: Type commands at the bottom with normal autocorrect & paste, then tap Run (↑). Tap the terminal icon in the toolbar to hide it anytime.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• Quick Commands (</>): Open the Command Guide for common file, Git, and Alpine commands with plain-English explanations.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• Stop a Command: Tap the red Stop button (Ctrl+C) in the bottom-right toolbar to cancel a running task.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• Zoom & Copy: Pinch the terminal screen (or tap - / + in the header) to resize text, and long-press on output to select and copy.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTipsDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }

    if (pendingMultilinePaste != null) {
        val pastePreview = pendingMultilinePaste.orEmpty().let { text ->
            if (text.length > 200) "${text.take(200)}…" else text
        }
        AlertDialog(
            onDismissRequest = { viewModel.dismissMultilinePaste() },
            title = { Text("Paste Multi-line Text?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("The clipboard contains newlines, which may execute commands immediately in the shell:")
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = pastePreview,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmMultilinePaste(flattenNewlines = false) }) {
                    Text("Paste Anyway", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { viewModel.dismissMultilinePaste() }) {
                        Text("Cancel")
                    }
                    TextButton(onClick = { viewModel.confirmMultilinePaste(flattenNewlines = true) }) {
                        Text("Single Line")
                    }
                }
            }
        )
    }

    if (showKillConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showKillConfirmDialog = false },
            title = { Text("Stop Session?") },
            text = {
                Text(
                    "This will stop the running ${if (isAlpine) "Alpine Linux Shell" else "Current Engine (${selectedEngine.displayName})"} process."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showKillConfirmDialog = false
                        viewModel.killSession()
                    }
                ) {
                    Text("Stop", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showKillConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDirectorySwitch?.let { targetPath ->
        val folderName = remember(targetPath) {
            File(targetPath).name.ifBlank { targetPath }
        }
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingDirectorySwitch() },
            title = { Text("Restart terminal in $folderName?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("An active terminal session is currently running. Restart it in this directory?")
                    Text(
                        text = targetPath,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmOpenInDirectory() }) {
                    Text("Restart")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingDirectorySwitch() }) {
                    Text("Keep Current")
                }
            }
        )
    }
}
