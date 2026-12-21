package com.androidworkspace.ui.chat

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.androidworkspace.ui.components.LoadingMorphIndicator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.saveable.listSaver
import com.androidworkspace.ui.i18n.AppLocalization
import com.androidworkspace.ui.i18n.t
import java.util.UUID
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardCommandKey
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.LocalReducedMotion
import com.androidworkspace.model.ChatMessage
import com.androidworkspace.model.ChecklistStep
import com.androidworkspace.model.SubagentTranscriptEntry
import com.androidworkspace.model.TimelineItem
import com.androidworkspace.model.TokenUsage
import com.androidworkspace.model.clusterAdjacentTools
import com.androidworkspace.runtime.CodexInstallState
import com.androidworkspace.runtime.DynamicModelRepository
import com.androidworkspace.runtime.OpenCodeInstallState
import com.androidworkspace.service.AppSettings
import com.androidworkspace.service.EngineType
import com.androidworkspace.service.FileOpener
import com.androidworkspace.service.VoiceInputManager
import com.androidworkspace.service.VoiceRecorder
import com.androidworkspace.ui.theme.AntigravityLogo
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AntigravityCommand(
    val command: String,
    val description: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

val ANTIGRAVITY_COMMANDS = listOf(
    AntigravityCommand("/clear", "Reset current chat session transcript and engine", Icons.Default.DeleteSweep),
    AntigravityCommand("/reset", "Reset session and start fresh conversation", Icons.Default.DeleteSweep),
    AntigravityCommand("/status", "Show current model, workspace, and engine status", Icons.Default.Info),
    AntigravityCommand("/model", "Switch or view active AI reasoning model", Icons.Default.AutoAwesome),
    AntigravityCommand("/boost", "Turbocharge reasoning depth and compute", Icons.Default.Bolt),
    AntigravityCommand("/cost", "View session token usage statistics", Icons.Default.AutoAwesome),
    AntigravityCommand("/compact", "Summarize conversation to compact context", Icons.Default.Architecture),
    AntigravityCommand("/thinking", "Toggle live model thinking streaming in transcript", Icons.Default.AutoAwesome),
    AntigravityCommand("/terminal", "Execute interactive shell command", Icons.Default.Terminal),
    AntigravityCommand("/login", "Sign in with Google OAuth", Icons.Default.Key),
    AntigravityCommand("/logout", "Revoke OAuth token and sign out", Icons.Default.Logout),
    AntigravityCommand("/voice", "Start Live Duplex Voice or /voice [live|dictate|tts|off]", Icons.Rounded.GraphicEq),
    AntigravityCommand("/help", "Show Antigravity CLI manual and commands", Icons.Default.HelpOutline),
    AntigravityCommand("/teamwork", "Coordinate multi-agent teamwork swarm", Icons.Default.Groups),
    AntigravityCommand("/workflow", "Run dynamic subagent orchestration workflow", Icons.Default.Architecture),
    AntigravityCommand("/swarm", "Collaborate with parallel native agent swarm", Icons.Default.Groups),
    AntigravityCommand("/goal", "Define objective and target milestones", Icons.Default.Flag),
    AntigravityCommand("/plan", "Generate execution plan and architecture", Icons.Default.Architecture),
    AntigravityCommand("/schedule", "Manage background cron or one-shot jobs", Icons.Default.Schedule),
    AntigravityCommand("/browser", "Launch headless browser search and scrape", Icons.Default.Language),
    AntigravityCommand("/grill-me", "Interactive interview to align on design decisions", Icons.Default.HelpOutline),
    AntigravityCommand("/learn", "Persist corrections and setup to GEMINI.md", Icons.Default.Info),
    AntigravityCommand("/btw", "Ask a non-blocking side question", Icons.Default.HelpOutline),
    AntigravityCommand("/context", "Show context window token breakdown", Icons.Default.Info),
    AntigravityCommand("/usage", "Show quota and usage breakdown", Icons.Default.AutoAwesome),
    AntigravityCommand("/diff", "Inspect uncommitted git and agent file diffs", Icons.Default.Difference),
    AntigravityCommand("/codesearch", "Search workspace files and code (/cs, /search)", Icons.Default.Search),
    AntigravityCommand("/effort", "Set or pick reasoning effort level", Icons.Default.Tune),
    AntigravityCommand("/copy", "Copy latest agent or /btw response to clipboard", Icons.Default.ContentCopy),
    AntigravityCommand("/rename", "Rename current conversation title", Icons.Default.Edit)
)

@Composable
fun TwoLineMenuIcon(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    contentDescription: String = "Open navigation menu"
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Button
        }
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val strokeWidth = 2.2.dp.toPx()
            val startX = 3.dp.toPx()
            val endX = size.width - 3.dp.toPx()
            val line1Y = size.height * 0.38f
            val line2Y = size.height * 0.62f

            drawLine(
                color = tint,
                start = Offset(startX, line1Y),
                end = Offset(endX, line1Y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = tint,
                start = Offset(startX, line2Y),
                end = Offset(endX, line2Y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

private enum class ComposerActionMode {
    STOP_GENERATING,
    STOP_VOICE,
    SEND,
    LIVE_VOICE
}

private enum class PendingAudioPermissionAction {
    DICTATE,
    LIVE_VOICE
}

private data class MentionCandidate(
    val handle: String,
    val subtitle: String,
    val isWorkspaceEntry: Boolean = false,
    val isFolder: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onSwitchToTerminal: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDrawer: (() -> Unit)? = null,
    onMarkTodoDone: ((String) -> Unit)? = null,
    onOpenEngineHub: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val appSettings = remember { AppSettings.getInstance(context) }
    val messages by viewModel.messages.collectAsState()
    val timelineItems = remember(messages) {
        messages.clusterAdjacentTools()
    }
    val isGenerating by viewModel.isGenerating.collectAsState()
    val statusText by viewModel.statusText.collectAsState()
    val authEvent by viewModel.authEvent.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val isAuthSubmitting by viewModel.isSubmitting.collectAsState()
    val isOfflineMode by viewModel.isOfflineMode.collectAsState()
    val conversationId by viewModel.conversationId.collectAsState()
    val selectedModel by viewModel.selectedModel.collectAsState()
    val selectedEngine by viewModel.selectedEngine.collectAsState()
    val openCodeModel by viewModel.openCodeModel.collectAsState()
    val codexModel by viewModel.codexModel.collectAsState()
    val openCodeInstallState by viewModel.openCodeInstallState.collectAsState()
    val openCodeFreeModels by viewModel.openCodeFreeModels.collectAsState()
    val openCodeAllModels by viewModel.openCodeAllModels.collectAsState()
    val isRefreshingOpenCodeModels by viewModel.isRefreshingOpenCodeModels.collectAsState()
    val openCodeModelError by viewModel.openCodeModelError.collectAsState()
    val codexInstallState by viewModel.codexInstallState.collectAsState()
    val isAgyaInstalled by viewModel.isAgyaInstalled.collectAsState()
    val engineSwitchPill by viewModel.engineSwitchPill.collectAsState()

    LaunchedEffect(engineSwitchPill) {
        if (engineSwitchPill != null) {
            kotlinx.coroutines.delay(3800L)
            viewModel.dismissEngineSwitchPill()
        }
    }
    val reasoningEffort by appSettings.reasoningEffort.collectAsState()
    val showLoggerButton by viewModel.showLoggerButton.collectAsState()
    val showTerminalButton by viewModel.showTerminalButton.collectAsState()
    val engineError by viewModel.engineError.collectAsState()
    val swarmSession by viewModel.swarmSession.collectAsState()
    val liveSteps by viewModel.liveSteps.collectAsState()
    val executionMode by viewModel.executionMode.collectAsState()
    val activeModel by viewModel.activeModel.collectAsState()
    val activeEffort by viewModel.activeEffort.collectAsState()
    val activeExecutionMode by viewModel.activeExecutionMode.collectAsState()
    val artifacts by viewModel.artifacts.collectAsState()
    val latestTurnTokenUsage by viewModel.latestTurnTokenUsage.collectAsState()
    val sessionTokenUsage by viewModel.sessionTokenUsage.collectAsState()
    val showContextSheet by viewModel.showContextSheet.collectAsState()
    val showUsageSheet by viewModel.showUsageSheet.collectAsState()
    val openSwarmSheetEvent by viewModel.openSwarmSheetEvent.collectAsState()
    val prefillPromptEvent by viewModel.prefillPromptEvent.collectAsState()
    val showDiffSheet by viewModel.showDiffSheet.collectAsState()
    val codeSearchQuery by viewModel.codeSearchQuery.collectAsState()
    val showRenameDialog by viewModel.showRenameDialog.collectAsState()
    val showEffortDialog by viewModel.showEffortDialog.collectAsState()
    val conversationTitle by viewModel.conversationTitle.collectAsState()
    val transcriptWorkerName by viewModel.transcriptWorkerName.collectAsState()
    val transcriptEntries by viewModel.transcriptEntries.collectAsState()
    val isLoadingTranscript by viewModel.isLoadingTranscript.collectAsState()
    val queuedPrompts by viewModel.queuedPrompts.collectAsState()
    val activeWorkspace by viewModel.activeWorkspace.collectAsState()
    val pluginCommands by viewModel.pluginCommands.collectAsState()
    val pendingMentions by viewModel.pendingMentions.collectAsState()
    val liveVoiceState by viewModel.liveVoiceState.collectAsState()
    val voiceAutoReadAloud by viewModel.voiceAutoReadAloud.collectAsState()
    val setupCompleted by appSettings.setupCompleted.collectAsState()

    // Dynamic model picker state
    val dynamicAvailableModels by viewModel.availableModels.collectAsState()
    val dynamicUnavailableModels by viewModel.unavailableModels.collectAsState()
    val quotaInfo by viewModel.quotaInfo.collectAsState()
    val isRefreshingModels by viewModel.isRefreshingModels.collectAsState()
    val modelRefreshError by viewModel.modelRefreshError.collectAsState()

    var inputText by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    var showLoggerSheet by rememberSaveable { mutableStateOf(false) }
    var showSwarmSheet by rememberSaveable { mutableStateOf(false) }
    var swarmSheetInitialTab by rememberSaveable { mutableStateOf(0) }
    var showModelSheet by rememberSaveable { mutableStateOf(false) }
    var showArtifactsSheet by rememberSaveable { mutableStateOf(false) }
    var selectedArtifactPath by rememberSaveable { mutableStateOf<String?>(null) }
    var showTopOverflowMenu by remember { mutableStateOf(false) }
    var showQuickTools by rememberSaveable { mutableStateOf(false) }
    var attachedImagePaths by rememberSaveable(
        stateSaver = listSaver(
            save = { it.toList() },
            restore = { it.toList() }
        )
    ) { mutableStateOf<List<String>>(emptyList()) }
    var previewImagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var isCopyingImages by remember { mutableStateOf(false) }
    var quotedPassage by rememberSaveable { mutableStateOf<String?>(null) }
    var isQueueExpanded by rememberSaveable { mutableStateOf(false) }
    var workspaceMentions by remember(activeWorkspace) { mutableStateOf<List<MentionCandidate>>(emptyList()) }
    val composerFocusRequester = remember { FocusRequester() }

    LaunchedEffect(openSwarmSheetEvent) {
        if (openSwarmSheetEvent) {
            showSwarmSheet = true
            viewModel.consumeOpenSwarmSheet()
        }
    }

    LaunchedEffect(prefillPromptEvent) {
        val pending = prefillPromptEvent
        if (pending != null) {
            inputText = TextFieldValue(
                text = pending,
                selection = androidx.compose.ui.text.TextRange(pending.length)
            )
            viewModel.consumePrefillPrompt()
            runCatching { composerFocusRequester.requestFocus() }
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = LocalReducedMotion.current

    val currentOnMarkTodoDone by rememberUpdatedState(onMarkTodoDone)
    LaunchedEffect(viewModel) {
        viewModel.completedTodoTurnEvents.collect { (todoId, todoTitle) ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = AppLocalization.tr(context, "Completed task: $todoTitle", "Tarefa concluída: $todoTitle"),
                actionLabel = AppLocalization.tr(context, "Mark Done", "Concluir"),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                currentOnMarkTodoDone?.invoke(todoId)
            }
        }
    }

    fun showComposerSnackbar(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel
            )
            if (result == SnackbarResult.ActionPerformed) {
                onAction?.invoke()
            }
        }
    }

    // Multi-photo picker launcher (unlimited selection, appends, unique filenames)
    var imageCopyJob by remember { mutableStateOf<Job?>(null) }
    var imageCopyToken by remember { mutableStateOf(0L) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = PickMultipleImagesContract()
    ) { pickedUris: List<Uri> ->
        if (pickedUris.isEmpty()) return@rememberLauncherForActivityResult
        val token = ++imageCopyToken
        isCopyingImages = true
        imageCopyJob = scope.launch {
            try {
                val (copiedPaths, failedCount) = withContext(Dispatchers.IO) {
                    val attachmentsDir = File(context.filesDir, "home/attachments").apply {
                        if (!exists()) mkdirs()
                    }
                    val okPaths = mutableListOf<String>()
                    var failed = 0
                    val ts = System.currentTimeMillis()
                    pickedUris.forEachIndexed { idx, pickedUri ->
                        try {
                            val mimeType = runCatching { context.contentResolver.getType(pickedUri) }.getOrNull()
                            val ext = when {
                                mimeType?.contains("png", ignoreCase = true) == true -> "png"
                                mimeType?.contains("webp", ignoreCase = true) == true -> "webp"
                                mimeType?.contains("gif", ignoreCase = true) == true -> "gif"
                                else -> "jpg"
                            }
                            val suffix = UUID.randomUUID().toString().take(6)
                            val baseName = "attached_img_${ts}_${idx}_$suffix.$ext"
                            val attachmentFile = File(attachmentsDir, baseName)
                            val tempFile = File(attachmentsDir, "$baseName.tmp")

                            val copiedBytes = if (pickedUri.scheme == "file" && !pickedUri.path.isNullOrBlank()) {
                                val srcFile = File(pickedUri.path!!)
                                srcFile.inputStream().use { input ->
                                    java.io.FileOutputStream(tempFile).use { fos ->
                                        val bos = java.io.BufferedOutputStream(fos, 32 * 1024)
                                        val count = input.copyTo(bos, 32 * 1024)
                                        bos.flush()
                                        fos.flush()
                                        runCatching { fos.fd.sync() }
                                        count
                                    }
                                }
                            } else {
                                val afd = runCatching { context.contentResolver.openAssetFileDescriptor(pickedUri, "r") }.getOrNull()
                                val expectedLength = afd?.length ?: -1L
                                val count = try {
                                    val inputStream = afd?.createInputStream()
                                        ?: context.contentResolver.openInputStream(pickedUri)
                                        ?: throw IllegalStateException("Unable to open image stream")
                                    inputStream.use { input ->
                                        java.io.FileOutputStream(tempFile).use { fos ->
                                            val bos = java.io.BufferedOutputStream(fos, 32 * 1024)
                                            val c = input.copyTo(bos, 32 * 1024)
                                            bos.flush()
                                            fos.flush()
                                            runCatching { fos.fd.sync() }
                                            c
                                        }
                                    }
                                } finally {
                                    runCatching { afd?.close() }
                                }
                                if (expectedLength > 0L && count < expectedLength) {
                                    tempFile.delete()
                                    throw IllegalStateException("Copied image file is incomplete")
                                }
                                count
                            }

                            if (!tempFile.exists() || tempFile.length() == 0L || copiedBytes <= 0L) {
                                tempFile.delete()
                                throw IllegalStateException("Copied image file is empty")
                            }
                            if (!tempFile.renameTo(attachmentFile)) {
                                tempFile.copyTo(attachmentFile, overwrite = true)
                                tempFile.delete()
                            }
                            okPaths.add(attachmentFile.absolutePath)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            failed++
                        }
                    }
                    okPaths to failed
                }
                if (copiedPaths.isNotEmpty()) {
                    if (liveVoiceState.isActive) {
                        val promptText = if (copiedPaths.size == 1) {
                            "Analyze this attached image"
                        } else {
                            "Analyze these ${copiedPaths.size} attached images"
                        }
                        viewModel.sendComposerMessage(
                            text = promptText,
                            attachedImagePaths = copiedPaths
                        )
                        val sentMsg = if (copiedPaths.size == 1) {
                            AppLocalization.tr(context, "Image sent to chat", "Foto enviada ao chat")
                        } else {
                            AppLocalization.tr(
                                context,
                                "${copiedPaths.size} images sent to chat",
                                "${copiedPaths.size} fotos enviadas ao chat"
                            )
                        }
                        showComposerSnackbar(sentMsg)
                    } else {
                        attachedImagePaths = attachedImagePaths + copiedPaths
                        if (failedCount > 0) {
                            showComposerSnackbar(
                                AppLocalization.tr(
                                    context,
                                    "Added ${copiedPaths.size} photos ($failedCount failed)",
                                    "${copiedPaths.size} fotos anexadas ($failedCount falharam)"
                                )
                            )
                        } else if (copiedPaths.size > 1) {
                            showComposerSnackbar(
                                AppLocalization.tr(
                                    context,
                                    "Added ${copiedPaths.size} photos",
                                    "${copiedPaths.size} fotos anexadas"
                                )
                            )
                        }
                    }
                } else if (failedCount > 0) {
                    showComposerSnackbar(
                        AppLocalization.tr(
                            context,
                            "Failed to load selected images",
                            "Falha ao carregar as fotos selecionadas"
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (token == imageCopyToken) {
                    isCopyingImages = false
                }
            }
        }
    }

    // Speech-to-Text Dictation & Native Voice Recorder
    val appContext = remember(context) { context.applicationContext ?: context }
    val voiceInputManager = remember { VoiceInputManager(appContext) }
    val isListeningVoice by voiceInputManager.isListening.collectAsState()
    val isProcessingVoice by voiceInputManager.isProcessingSpeech.collectAsState()
    val isVoiceDictating = isListeningVoice || isProcessingVoice
    val isSpeechAvailable = remember { VoiceInputManager.isSpeechRecognitionAvailable(appContext) }

    var attachedAudioPath by rememberSaveable { mutableStateOf<String?>(null) }
    var attachedAudioDurationSeconds by rememberSaveable { mutableStateOf(0) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingDurationSeconds by remember { mutableStateOf(0) }
    val voiceRecorder = remember { VoiceRecorder(appContext) }

    LaunchedEffect(attachedImagePaths) {
        if (attachedImagePaths.isNotEmpty()) {
            val valid = withContext(Dispatchers.IO) {
                attachedImagePaths.filter { File(it).exists() }
            }
            if (valid.size != attachedImagePaths.size) {
                attachedImagePaths = valid
            }
            if (previewImagePath != null && previewImagePath !in valid) {
                previewImagePath = null
            }
        } else {
            previewImagePath = null
        }
    }

    LaunchedEffect(attachedAudioPath) {
        val path = attachedAudioPath
        if (path != null) {
            val exists = withContext(Dispatchers.IO) { File(path).exists() }
            if (!exists) {
                attachedAudioPath = null
                attachedAudioDurationSeconds = 0
            }
        }
    }

    fun formatAudioDuration(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return String.format(java.util.Locale.US, "%d:%02d", m, s)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAuthStatus()
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            recordingDurationSeconds = 0
            while (isRecordingVoice) {
                delay(1000)
                recordingDurationSeconds++
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                voiceInputManager.cancel()
                if (voiceRecorder.isRecording) {
                    scope.launch(Dispatchers.IO) {
                        voiceRecorder.cancelRecording()
                    }
                }
                isRecordingVoice = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            imageCopyJob?.cancel()
            voiceInputManager.cancel()
            if (voiceRecorder.isRecording) {
                CoroutineScope(Dispatchers.IO).launch {
                    voiceRecorder.cancelRecording()
                }
            }
            isRecordingVoice = false
        }
    }

    fun startAudioRecorderFallback() {
        if (attachedImagePaths.isNotEmpty()) {
            val isSingle = attachedImagePaths.size == 1
            showComposerSnackbar(
                message = if (isSingle) {
                    AppLocalization.tr(context, "Remove the attached photo before recording a voice note", "Remova a foto anexada antes de gravar áudio")
                } else {
                    AppLocalization.tr(context, "Remove the attached photos before recording a voice note", "Remova as fotos anexadas antes de gravar áudio")
                },
                actionLabel = if (isSingle) {
                    AppLocalization.tr(context, "Remove photo", "Remover foto")
                } else {
                    AppLocalization.tr(context, "Clear photos", "Limpar fotos")
                }
            ) {
                val toDelete = attachedImagePaths
                attachedImagePaths = emptyList()
                scope.launch(Dispatchers.IO) { toDelete.forEach { File(it).delete() } }
            }
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                voiceRecorder.startRecording()
            }
            if (result.isSuccess) {
                isRecordingVoice = true
                recordingDurationSeconds = 0
            } else {
                showComposerSnackbar("Could not start recording: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun startListeningSession() {
        if (isSpeechAvailable) {
            val currentText = inputText.text
            val prefix = when {
                currentText.isBlank() -> ""
                currentText.last().isWhitespace() -> currentText
                else -> "$currentText "
            }
            voiceInputManager.startListening(
                onPartial = { partial ->
                    val updatedText = prefix + partial
                    val safeComposition = inputText.composition?.takeIf {
                        it.start <= updatedText.length && it.end <= updatedText.length
                    }
                    inputText = inputText.copy(
                        text = updatedText,
                        selection = TextRange(updatedText.length),
                        composition = safeComposition
                    )
                },
                onFinal = { finalResult ->
                    val updatedText = prefix + finalResult
                    val safeComposition = inputText.composition?.takeIf {
                        it.start <= updatedText.length && it.end <= updatedText.length
                    }
                    inputText = inputText.copy(
                        text = updatedText,
                        selection = TextRange(updatedText.length),
                        composition = safeComposition
                    )
                },
                onError = { err ->
                    showComposerSnackbar(err)
                },
                onFeedback = { feedback ->
                    showComposerSnackbar(feedback)
                },
                onServiceUnavailable = { _ ->
                    showComposerSnackbar("Speech recognition unavailable — recording voice note instead")
                    startAudioRecorderFallback()
                }
            )
        } else {
            startAudioRecorderFallback()
        }
    }

    var pendingAudioAction by remember { mutableStateOf(PendingAudioPermissionAction.DICTATE) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            when (pendingAudioAction) {
                PendingAudioPermissionAction.DICTATE -> startListeningSession()
                PendingAudioPermissionAction.LIVE_VOICE -> viewModel.startLiveVoice()
            }
        } else {
            showComposerSnackbar("Microphone permission required for voice features")
        }
    }

    fun cancelOrClearVoice() {
        if (isVoiceDictating) {
            voiceInputManager.cancel()
        } else {
            voiceInputManager.clearCallbacks()
        }
    }

    LaunchedEffect(selectedEngine.isExternalCli) {
        if (selectedEngine.isExternalCli) {
            showQuickTools = false
            cancelOrClearVoice()
            if (isRecordingVoice) {
                isRecordingVoice = false
                withContext(Dispatchers.IO) {
                    voiceRecorder.cancelRecording()
                }
            }
        }
    }

    LaunchedEffect(pendingMentions) {
        if (pendingMentions.isEmpty()) return@LaunchedEffect
        var insertedAny = false
        while (true) {
            val mention = viewModel.consumeNextPendingMention() ?: break
            cancelOrClearVoice()
            val text = inputText.text
            val rawStart = inputText.selection.start.coerceIn(0, text.length)
            val rawEnd = inputText.selection.end.coerceIn(0, text.length)
            val selStart = minOf(rawStart, rawEnd)
            val selEnd = maxOf(rawStart, rawEnd)
            val before = text.substring(0, selStart)
            val after = text.substring(selEnd)
            val leadingSpace = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
            val trailingSpace = if (after.isEmpty() || !after.first().isWhitespace()) " " else ""
            val inserted = "$leadingSpace$mention$trailingSpace"
            val updatedText = before + inserted + after
            val insertEnd = before.length + inserted.length
            inputText = inputText.copy(
                text = updatedText,
                selection = TextRange(insertEnd),
                composition = null
            )
            insertedAny = true
        }
        if (insertedAny && !isRecordingVoice) {
            scope.launch {
                runCatching {
                    kotlinx.coroutines.yield()
                    composerFocusRequester.requestFocus()
                }
            }
        }
    }

    fun launchLiveVoice() {
        cancelOrClearVoice()
        val wasRecording = isRecordingVoice
        if (wasRecording) {
            isRecordingVoice = false
        }
        val proceed: () -> Unit = {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                viewModel.startLiveVoice()
            } else {
                pendingAudioAction = PendingAudioPermissionAction.LIVE_VOICE
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        if (wasRecording) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    voiceRecorder.cancelRecording()
                }
                proceed()
            }
        } else {
            proceed()
        }
    }

    fun toggleVoiceInput() {
        if (liveVoiceState.isActive) {
            showComposerSnackbar("Stop Live Voice before using dictation or voice notes")
            return
        }
        if (isVoiceDictating) {
            voiceInputManager.stopListening()
            return
        }
        if (isRecordingVoice) {
            val durationSnapshot = recordingDurationSeconds
            isRecordingVoice = false
            scope.launch {
                val file = withContext(Dispatchers.IO) {
                    voiceRecorder.stopRecording()
                }
                if (file != null && withContext(Dispatchers.IO) { file.exists() && file.length() > 500 }) {
                    attachedAudioPath = file.absolutePath
                    attachedAudioDurationSeconds = durationSnapshot
                    val durationText = formatAudioDuration(durationSnapshot)
                    showComposerSnackbar("Voice note ready ($durationText)")
                } else {
                    withContext(Dispatchers.IO) {
                        file?.delete()
                    }
                    showComposerSnackbar("Recording too short — hold or speak longer")
                }
            }
            return
        }

        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPerm) {
            startListeningSession()
        } else {
            pendingAudioAction = PendingAudioPermissionAction.DICTATE
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.voiceUiActions.collect { action ->
            when (action) {
                ChatViewModel.VoiceUiAction.OPEN_LIVE -> launchLiveVoice()
                ChatViewModel.VoiceUiAction.START_DICTATION -> toggleVoiceInput()
            }
        }
    }

    // Running thinking elapsed timer (for long-running reasoning status)
    var thinkingSeconds by remember { mutableStateOf(0) }
    LaunchedEffect(isGenerating) {
        if (isGenerating) {
            thinkingSeconds = 0
            while (isGenerating) {
                delay(1000)
                thinkingSeconds++
            }
        }
    }

    // Sticky anchored auto-scroll logic (never fights active user scroll inside tall messages)
    val isNearBottomNow by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            if (total == 0) {
                true
            } else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                if (lastVisible == null) {
                    false
                } else {
                    val isAnchorOrLast = lastVisible.key == "bottom_anchor" || lastVisible.index >= total - 1
                    val distanceToBottom = (lastVisible.offset + lastVisible.size) - layoutInfo.viewportEndOffset
                    isAnchorOrLast && distanceToBottom <= 120
                }
            }
        }
    }
    var shouldAutoScroll by remember { mutableStateOf(true) }
    LaunchedEffect(listState.isScrollInProgress, isNearBottomNow) {
        if (isNearBottomNow) {
            shouldAutoScroll = true
        } else if (listState.isScrollInProgress) {
            shouldAutoScroll = false
        }
    }

    var previousItemCount by remember { mutableStateOf(timelineItems.size) }
    val totalLayoutItems by remember {
        derivedStateOf { listState.layoutInfo.totalItemsCount }
    }
    LaunchedEffect(timelineItems.size, isGenerating, totalLayoutItems) {
        val total = totalLayoutItems
        if (timelineItems.size > previousItemCount) {
            if (total > 0) {
                val lastIsUser = messages.lastOrNull() is ChatMessage.User
                if (lastIsUser) {
                    shouldAutoScroll = true
                }
                if ((shouldAutoScroll || lastIsUser) && !listState.isScrollInProgress) {
                    listState.animateScrollToItem((total - 1).coerceAtLeast(0))
                }
                previousItemCount = timelineItems.size
            }
        } else {
            previousItemCount = timelineItems.size
        }
    }

    // Only scroll streaming text when sticky auto-scroll is active and user is not scrolling
    val lastItemStreamKey = remember(messages, isGenerating) {
        val last = messages.lastOrNull()
        when (last) {
            is com.androidworkspace.model.ChatMessage.Agent ->
                "agent_${last.content.length}_${last.thinking?.length ?: 0}_$isGenerating"
            is com.androidworkspace.model.ChatMessage.Tool ->
                "tool_${last.toolCall.output.length}_$isGenerating"
            else -> "other_${messages.size}_$isGenerating"
        }
    }
    val latestStreamKey by rememberUpdatedState(lastItemStreamKey)
    val latestIsGenerating by rememberUpdatedState(isGenerating)
    val latestShouldAutoScroll by rememberUpdatedState(shouldAutoScroll)

    LaunchedEffect(Unit) {
        snapshotFlow { latestStreamKey }
            .conflate()
            .collect {
                val total = listState.layoutInfo.totalItemsCount
                if (latestIsGenerating && latestShouldAutoScroll && !listState.isScrollInProgress && total > 0) {
                    listState.scrollToItem((total - 1).coerceAtLeast(0))
                    delay(80L)
                }
            }
    }

    var wasGenerating by remember { mutableStateOf(isGenerating) }
    LaunchedEffect(isGenerating) {
        if (wasGenerating && !isGenerating && shouldAutoScroll) {
            val total = listState.layoutInfo.totalItemsCount
            if (total > 0 && !listState.isScrollInProgress) {
                listState.scrollToItem((total - 1).coerceAtLeast(0))
            }
        }
        wasGenerating = isGenerating
    }

    LaunchedEffect(liveVoiceState.isActive, liveVoiceState.isMinimized) {
        if (liveVoiceState.isActive && liveVoiceState.isMinimized) {
            shouldAutoScroll = true
            val total = listState.layoutInfo.totalItemsCount
            if (total > 0 && !listState.isScrollInProgress) {
                listState.animateScrollToItem((total - 1).coerceAtLeast(0))
            }
        }
    }

    val isScrolledUp by remember {
        derivedStateOf {
            listState.canScrollForward
        }
    }
    val belowCount by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            (total - 1 - lastVisible).coerceAtLeast(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    event.isCtrlPressed &&
                    event.key == Key.O
                ) {
                    showSwarmSheet = !showSwarmSheet
                    true
                } else if (event.type == KeyEventType.KeyDown &&
                    event.key == Key.Tab &&
                    event.isShiftPressed &&
                    !event.isCtrlPressed &&
                    !event.isAltPressed &&
                    !selectedEngine.isExternalCli
                ) {
                    viewModel.cycleExecutionMode()
                    true
                } else {
                    false
                }
            }
    ) {
        // --- Start-Aligned Top App Bar (full remaining width for model selector) ---
        TopAppBar(
            windowInsets = WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal),
            navigationIcon = {
                if (onOpenDrawer != null) {
                    TwoLineMenuIcon(onClick = onOpenDrawer)
                }
            },
            title = {
                val activeModelLabel = (dynamicAvailableModels + dynamicUnavailableModels)
                    .firstOrNull { it.id == selectedModel }?.displayName ?: selectedModel
                val activeCliModel = when (selectedEngine) {
                    EngineType.OPENCODE -> openCodeModel
                    EngineType.CODEX -> codexModel
                    EngineType.AGY -> ""
                }
                val isExternalEngine = selectedEngine.isExternalCli
                val pillPrimaryText = if (isExternalEngine) {
                    activeCliModel.ifBlank { selectedEngine.displayName }
                } else {
                    activeModelLabel
                }
                val pillDescription = if (isExternalEngine) {
                    if (activeCliModel.isNotBlank()) {
                        "AI Engine: ${selectedEngine.displayName}, Model: $activeCliModel"
                    } else {
                        "AI Engine: ${selectedEngine.displayName}"
                    }
                } else {
                    "AI Model: $activeModelLabel"
                }
                Surface(
                    onClick = { showModelSheet = true },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = pillDescription
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                            .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        com.androidworkspace.ui.components.EngineLogo(
                            engine = selectedEngine,
                            size = 20.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = pillPrimaryText,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val hasPendingSwitch = !isExternalEngine && isGenerating && activeModel != null && (
                                selectedModel != activeModel ||
                                (DynamicModelRepository.supportsEffortFlag(selectedModel) && activeEffort != null && reasoningEffort != activeEffort) ||
                                (activeExecutionMode != null && executionMode != activeExecutionMode)
                            )
                            if (isExternalEngine && activeCliModel.isNotBlank()) {
                                Text(
                                    text = selectedEngine.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else if (hasPendingSwitch) {
                                Text(
                                    text = t("Pending switch next turn", "Troca pendente no próximo turno"),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            ),
            actions = {
                // Multi-Engine Install & Sign-In Hub Trigger (Aw Logo)
                val isEngineInstalling = openCodeInstallState is OpenCodeInstallState.Downloading ||
                    openCodeInstallState is OpenCodeInstallState.Extracting ||
                    codexInstallState is CodexInstallState.Downloading ||
                    codexInstallState is CodexInstallState.Extracting
                val hasEngineBadge = isEngineInstalling || selectedEngine.isExternalCli
                val engineHubContentDescription = "AI Engines: ${selectedEngine.displayName}. Open multi-engine install and sign-in hub."
                IconButton(
                    onClick = { onOpenEngineHub?.invoke() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics {
                            contentDescription = engineHubContentDescription
                        }
                ) {
                    BadgedBox(
                        badge = {
                            if (hasEngineBadge) {
                                Badge(
                                    containerColor = if (isEngineInstalling) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(8.dp)
                                )
                            }
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerLowest
                                    else MaterialTheme.colorScheme.primary
                                )
                                .border(
                                    width = if (hasEngineBadge) 1.5.dp else 1.dp,
                                    color = if (hasEngineBadge) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    },
                                    shape = RoundedCornerShape(11.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = com.androidworkspace.R.drawable.ic_agya_logo),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                if (artifacts.isNotEmpty()) {
                    val pendingCount = artifacts.count { !it.isReviewed }
                    val badgeCount = if (pendingCount > 0) pendingCount else artifacts.size
                    IconButton(
                        onClick = {
                            selectedArtifactPath = null
                            showArtifactsSheet = true
                        },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = if (pendingCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = if (pendingCount > 0) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                ) {
                                    Text(text = badgeCount.toString())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = "Artifacts ($badgeCount)",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val foldSecondaryActions = (showLoggerButton && showTerminalButton) ||
                    (artifacts.isNotEmpty() && (showLoggerButton || showTerminalButton))
                if (foldSecondaryActions) {
                    Box {
                        IconButton(onClick = { showTopOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = t("More options", "Mais opções"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showTopOverflowMenu,
                            onDismissRequest = { showTopOverflowMenu = false }
                        ) {
                            if (showTerminalButton) {
                                DropdownMenuItem(
                                    text = { Text("Terminal") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Terminal,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showTopOverflowMenu = false
                                        onSwitchToTerminal()
                                    }
                                )
                            }
                            if (showLoggerButton) {
                                DropdownMenuItem(
                                    text = { Text(t("Chat Logs", "Logs do chat")) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.BugReport,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    },
                                    onClick = {
                                        showTopOverflowMenu = false
                                        showLoggerSheet = true
                                    }
                                )
                            }
                        }
                    }
                } else if (showLoggerButton) {
                    IconButton(onClick = { showLoggerSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Chat Logs",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                } else if (showTerminalButton) {
                    IconButton(onClick = onSwitchToTerminal) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "Switch to Terminal",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        )

        // --- Engine Switch Notification Pill ---
        AnimatedVisibility(
            visible = engineSwitchPill != null,
            enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
            exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize()),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.inverseSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                onClick = { viewModel.dismissEngineSwitchPill() },
                modifier = Modifier
                    .padding(top = 6.dp, bottom = 2.dp, start = 16.dp, end = 16.dp)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.inversePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = engineSwitchPill.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // --- Docked Swarm Activity Pill Slot ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.displayCutout
                        .union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .padding(
                    horizontal = 16.dp,
                    vertical = if (swarmSession != null) 4.dp else 0.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            SwarmActivityPill(
                swarmSession = swarmSession,
                onClick = {
                    swarmSheetInitialTab = 0
                    showSwarmSheet = true
                }
            )
        }

        // --- Message Timeline or Empty State ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.displayCutout
                        .union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
        ) {
            if (timelineItems.isEmpty() && !isGenerating) {
                // Production Pro Empty State
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AntigravityLogo(
                        size = 76.dp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = t("How can I help you today?", "Como posso ajudar hoje?"),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = t("Autonomous AI coding, terminal control, and workspace agent", "Agente autônomo de código, terminal e projetos"),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StarterChip(
                            icon = Icons.Default.Image,
                            label = "Generate an image",
                            onClick = {
                                val prompt = "generate an image of a futuristic cyberpunk city skyline"
                                cancelOrClearVoice()
                                inputText = TextFieldValue(prompt, TextRange(prompt.length))
                                composerFocusRequester.requestFocus()
                            }
                        )
                        StarterChip(
                            icon = Icons.Default.Terminal,
                            label = "Check git status",
                            onClick = {
                                val prompt = "check git status and recent commits"
                                cancelOrClearVoice()
                                inputText = TextFieldValue(prompt, TextRange(prompt.length))
                                composerFocusRequester.requestFocus()
                            }
                        )
                        StarterChip(
                            icon = Icons.Default.FolderOpen,
                            label = "Inspect workspace",
                            onClick = {
                                val prompt = "list files and describe project structure"
                                cancelOrClearVoice()
                                inputText = TextFieldValue(prompt, TextRange(prompt.length))
                                composerFocusRequester.requestFocus()
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 8.dp,
                        bottom = if (isScrolledUp) 68.dp else 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = timelineItems,
                        key = { it.id }
                    ) { item ->
                        TimelineBubble(
                            item = item,
                            onSendResponse = { viewModel.sendInteractiveResponse(it) },
                            artifacts = artifacts,
                            onOpenArtifact = { artifact ->
                                selectedArtifactPath = artifact.path
                                showArtifactsSheet = true
                            },
                            onProceedArtifact = { artifact ->
                                viewModel.sendArtifactProceed(artifact)
                            },
                            onQuoteMessage = { quoted ->
                                quotedPassage = quoted
                                composerFocusRequester.requestFocus()
                            },
                            onDismissBtw = { btwId ->
                                viewModel.dismissBtw(btwId)
                            }
                        )
                    }

                    val lastMsg = messages.lastOrNull()
                    val lastAgent = lastMsg as? com.androidworkspace.model.ChatMessage.Agent
                    if (isGenerating && (messages.isEmpty() || lastMsg is com.androidworkspace.model.ChatMessage.User || (lastAgent != null && lastAgent.content.isBlank() && lastAgent.thinking.isNullOrBlank()))) {
                        item(key = "deep_thinking_indicator") {
                            ThinkingIndicatorBubble(
                                modelName = if (selectedEngine.isExternalCli) {
                                    when (selectedEngine) {
                                        EngineType.OPENCODE -> openCodeModel.ifBlank { "OpenCode" }
                                        EngineType.CODEX -> codexModel.ifBlank { "Codex" }
                                        EngineType.AGY -> selectedModel
                                    }
                                } else {
                                    selectedModel
                                },
                                statusText = statusText,
                                durationSeconds = thinkingSeconds
                            )
                        }
                    }

                    item(key = "bottom_anchor") {
                        Spacer(Modifier.height(1.dp))
                    }
                }
            }

            // Scroll to bottom FAB with item count indicator
            val fabFadeSpec = AgyMotion.effectsFastSpec<Float>(reducedMotion)
            val fabBounceSpec = AgyMotion.quickBounce()
            androidx.compose.animation.AnimatedVisibility(
                visible = isScrolledUp,
                enter = if (reducedMotion) EnterTransition.None else {
                    fadeIn(fabFadeSpec) + scaleIn(initialScale = 0.8f, animationSpec = fabBounceSpec)
                },
                exit = if (reducedMotion) ExitTransition.None else {
                    fadeOut(fabFadeSpec) + scaleOut(targetScale = 0.8f, animationSpec = fabFadeSpec)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 16.dp, end = 16.dp)
            ) {
                val fabLabel = if (isGenerating && belowCount == 0) {
                    "Streaming below"
                } else {
                    "$belowCount below"
                }
                ExtendedFloatingActionButton(
                    onClick = {
                        shouldAutoScroll = true
                        scope.launch {
                            val total = listState.layoutInfo.totalItemsCount
                            if (total > 0) {
                                listState.animateScrollToItem((total - 1).coerceAtLeast(0))
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = t("Scroll down", "Rolar para baixo"),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = {
                        Text(
                            text = fabLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    elevation = FloatingActionButtonDefaults.elevation(4.dp)
                )
            }
        }

        // --- Floating Input Bar & Overlays ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.ime
                        .union(WindowInsets.navigationBars)
                        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                )
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
        ) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (snackbarHostState.currentSnackbarData != null) 6.dp else 0.dp)
            )

            // Engine Disconnect & Recovery Banner (UX-001)
            val isDisconnected = statusText.startsWith("Disconnected", ignoreCase = true) ||
                statusText.contains("Failed", ignoreCase = true) ||
                !engineError.isNullOrBlank()
            AnimatedVisibility(
                visible = isDisconnected && !isGenerating,
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    onClick = { showLoggerSheet = true },
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Engine Warning",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = engineError ?: statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { viewModel.restartEngine() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Restart", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !selectedEngine.isExternalCli && isOfflineMode && conversationId.isNullOrBlank(),
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Offline",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = t("Offline Mode • Sign-in required for AI models", "Modo offline • Entre para usar os modelos de IA"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.sendMessage("/login") },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = t("Sign In", "Entrar"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            val isSelectedCliReady = when (selectedEngine) {
                EngineType.AGY -> isAgyaInstalled
                EngineType.OPENCODE -> openCodeInstallState is OpenCodeInstallState.Ready
                EngineType.CODEX -> codexInstallState is com.androidworkspace.runtime.CodexInstallState.Ready
            }
            AnimatedVisibility(
                visible = !isSelectedCliReady,
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        val isCurrentEngineInstalling = (selectedEngine == EngineType.OPENCODE &&
                            (openCodeInstallState is OpenCodeInstallState.Downloading ||
                                openCodeInstallState is OpenCodeInstallState.Extracting)) ||
                            (selectedEngine == EngineType.CODEX &&
                                (codexInstallState is CodexInstallState.Downloading ||
                                    codexInstallState is CodexInstallState.Extracting))
                        if (isCurrentEngineInstalling) {
                            LoadingMorphIndicator(
                                size = 20.dp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                contentDescription = null
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val cliBannerText = when (selectedEngine) {
                            EngineType.OPENCODE -> when (val state = openCodeInstallState) {
                                is OpenCodeInstallState.Downloading ->
                                    state.phaseLabel.ifBlank { "Installing OpenCode runtime..." }
                                is OpenCodeInstallState.Extracting ->
                                    state.statusLabel.ifBlank { "Extracting OpenCode runtime..." }
                                is OpenCodeInstallState.Error ->
                                    "OpenCode setup needs attention in Engine Hub."
                                OpenCodeInstallState.NotInstalled ->
                                    "OpenCode runtime is not installed yet."
                                is OpenCodeInstallState.Ready -> ""
                            }
                            EngineType.CODEX -> when (val state = codexInstallState) {
                                is CodexInstallState.Downloading ->
                                    state.phaseLabel.ifBlank { "Installing Codex runtime..." }
                                is CodexInstallState.Extracting ->
                                    state.statusLabel.ifBlank { "Extracting Codex runtime..." }
                                is CodexInstallState.Error ->
                                    "Codex setup needs attention in Engine Hub."
                                CodexInstallState.NotInstalled ->
                                    "Codex runtime is not installed yet."
                                is CodexInstallState.Ready -> ""
                            }
                            EngineType.AGY -> "Antigravity runtime is not installed yet."
                        }
                        Text(
                            text = cliBannerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (onOpenEngineHub != null) {
                            TextButton(
                                onClick = onOpenEngineHub,
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    text = t("Engine Hub", "Central de Motores"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Auto Read-Aloud TTS status banner (when /voice tts on is active outside Live Voice)
            AnimatedVisibility(
                visible = voiceAutoReadAloud && !liveVoiceState.isActive && !isVoiceDictating,
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Auto Read-Aloud active (/voice tts off)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.sendMessage("/voice tts off") },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = t("Turn Off", "Desativar"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Real-time voice listening indicator banner
            AnimatedVisibility(
                visible = isVoiceDictating,
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = t("Listening... Transcribing speech into prompt", "Ouvindo... transcrevendo voz para o chat"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { voiceInputManager.stopListening() },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = t("Done", "Pronto"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Slash command autocomplete overlay
            val allCommands = remember(pluginCommands) {
                val dynamic = pluginCommands.map { (cmd, desc) ->
                    val normalized = if (cmd.startsWith("/")) cmd else "/$cmd"
                    AntigravityCommand(
                        command = normalized,
                        description = desc.ifBlank { "Plugin command" },
                        icon = Icons.Default.Extension
                    )
                }
                (ANTIGRAVITY_COMMANDS + dynamic).distinctBy { it.command }
            }
            val trimmedInput = inputText.text.trimStart()
            val showCommands = trimmedInput.startsWith("/") && !trimmedInput.any(Char::isWhitespace)
            val filteredCommands = if (showCommands) {
                val query = trimmedInput.lowercase()
                allCommands.filter { it.command.lowercase().startsWith(query) }
            } else emptyList()

            AnimatedVisibility(
                visible = showCommands && filteredCommands.isNotEmpty(),
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .padding(vertical = 4.dp)
                    ) {
                        items(
                            items = filteredCommands,
                            key = { it.command }
                        ) { cmd ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable {
                                        when (cmd.command) {
                                            "/voice" -> {
                                                inputText = TextFieldValue("")
                                                launchLiveVoice()
                                            }
                                            "/model" -> {
                                                cancelOrClearVoice()
                                                inputText = TextFieldValue("")
                                                showModelSheet = true
                                            }
                                            "/status", "/cost", "/context", "/usage", "/diff", "/codesearch", "/effort", "/copy", "/rename" -> {
                                                cancelOrClearVoice()
                                                inputText = TextFieldValue("")
                                                viewModel.sendMessage(cmd.command)
                                            }
                                            else -> {
                                                cancelOrClearVoice()
                                                val nextText = "${cmd.command} "
                                                inputText = TextFieldValue(nextText, TextRange(nextText.length))
                                                composerFocusRequester.requestFocus()
                                            }
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = cmd.icon,
                                    contentDescription = cmd.command,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cmd.command,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = cmd.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // @ Mention autocomplete overlay (swarm workers + @all/@coordinator + lazy workspace files/folders/rules/skills)
            val cursorPos = inputText.selection.end.coerceIn(0, inputText.text.length)
            var mentionTokenStart = cursorPos
            while (mentionTokenStart > 0 && !inputText.text[mentionTokenStart - 1].isWhitespace()) {
                mentionTokenStart--
            }
            val activeToken = inputText.text.substring(mentionTokenStart, cursorPos)
            val showMentions = !showCommands && activeToken.startsWith("@")

            LaunchedEffect(showMentions, activeWorkspace) {
                if (showMentions) {
                    val loaded = withContext(Dispatchers.IO) {
                        val homeDir = File(context.filesDir, "home")
                        val globalRulesDir = File(homeDir, ".gemini/config/rules")
                        val globalSkillsDir = File(homeDir, ".gemini/config/skills")
                        val root = activeWorkspace.takeIf { it.isNotBlank() }?.let { File(it) }
                            ?.takeIf { it.exists() && it.isDirectory }
                        val items = mutableListOf<MentionCandidate>()

                        val hasRules = (root != null && (
                            File(root, ".agents/rules").isDirectory ||
                                File(root, ".gemini/rules").isDirectory ||
                                File(root, "GEMINI.md").exists() ||
                                File(root, "AGENTS.md").exists()
                            )) || globalRulesDir.isDirectory
                        if (hasRules) {
                            items.add(MentionCandidate("rules", "Workspace & global rules & instructions", isWorkspaceEntry = true))
                        }

                        val skillSources = buildList {
                            if (root != null) {
                                add(File(root, ".agents/skills") to "Workspace skill")
                                add(File(root, ".gemini/skills") to "Workspace skill")
                            }
                            add(globalSkillsDir to "Global skill")
                        }
                        if (skillSources.any { it.first.isDirectory }) {
                            items.add(MentionCandidate("skills", "Workspace & global skills", isWorkspaceEntry = true))
                            val seenSkills = mutableSetOf<String>()
                            for ((skillsDir, label) in skillSources) {
                                if (!skillsDir.isDirectory) continue
                                skillsDir.listFiles()
                                    ?.filter {
                                        it.isDirectory &&
                                            !runCatching { Files.isSymbolicLink(it.toPath()) }.getOrDefault(true)
                                    }
                                    ?.forEach { skillDir ->
                                        if (seenSkills.size < 20 && seenSkills.add(skillDir.name)) {
                                            items.add(MentionCandidate("skills/${skillDir.name}", label, isWorkspaceEntry = true, isFolder = true))
                                        }
                                    }
                            }
                        }

                        if (root == null) return@withContext items

                        val excluded = setOf(
                            ".git", "build", "node_modules", ".gradle", ".idea",
                            ".gemini", ".config", ".agents", ".agy_token", ".antigravity_token"
                        )
                        val rootCanonical = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath)
                        val rootPrefix = if (rootCanonical.endsWith(File.separator)) {
                            rootCanonical
                        } else {
                            rootCanonical + File.separator
                        }
                        root.walkTopDown()
                            .onEnter { dir ->
                                dir == root || (
                                    dir.name !in excluded &&
                                        !runCatching { Files.isSymbolicLink(dir.toPath()) }.getOrDefault(true) &&
                                        runCatching { dir.canonicalPath.startsWith(rootPrefix) }.getOrDefault(false)
                                )
                            }
                            .drop(1)
                            .filter { file ->
                                !runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(true)
                            }
                            .take(200)
                            .forEach { file ->
                                val rel = runCatching {
                                    file.relativeTo(root).path.replace(File.separatorChar, '/')
                                }.getOrNull()?.trim() ?: return@forEach
                                if (rel.isNotEmpty() && runCatching { file.canonicalPath.startsWith(rootPrefix) }.getOrDefault(false)) {
                                    items.add(
                                        MentionCandidate(
                                            handle = rel,
                                            subtitle = if (file.isDirectory) "Workspace folder" else "Workspace file",
                                            isWorkspaceEntry = true,
                                            isFolder = file.isDirectory
                                        )
                                    )
                                }
                            }
                        items
                    }
                    workspaceMentions = loaded
                }
            }

            val mentionCandidates = remember(swarmSession.workers, workspaceMentions) {
                val seen = HashSet<String>()
                val result = mutableListOf<MentionCandidate>()
                val builtins = listOf(
                    MentionCandidate("all", "Broadcast to all swarm agents"),
                    MentionCandidate("coordinator", "Address the swarm coordinator")
                )
                for (candidate in builtins) {
                    if (seen.add(candidate.handle.lowercase())) {
                        result.add(candidate)
                    }
                }
                for (worker in swarmSession.workers) {
                    val cleanName = worker.name.trim().removePrefix("@")
                    if (cleanName.isNotEmpty() && seen.add(cleanName.lowercase())) {
                        result.add(
                            MentionCandidate(
                                handle = cleanName,
                                subtitle = worker.role.ifBlank { "Swarm agent" }
                            )
                        )
                    }
                }
                for (wsItem in workspaceMentions) {
                    if (seen.add(wsItem.handle.lowercase())) {
                        result.add(wsItem)
                    }
                }
                result
            }
            val filteredMentions = if (showMentions) {
                val mentionQuery = activeToken.substring(1).lowercase()
                if (mentionQuery.isEmpty()) {
                    mentionCandidates.take(40)
                } else {
                    val filePrefixMatches = mutableListOf<MentionCandidate>()
                    val fileSubstringMatches = mutableListOf<MentionCandidate>()
                    val pathPrefixMatches = mutableListOf<MentionCandidate>()
                    val pathSubstringMatches = mutableListOf<MentionCandidate>()
                    for (candidate in mentionCandidates) {
                        val lowerHandle = candidate.handle.lowercase()
                        val fileName = lowerHandle.substringAfterLast('/')
                        when {
                            fileName.startsWith(mentionQuery) -> filePrefixMatches.add(candidate)
                            fileName.contains(mentionQuery) -> fileSubstringMatches.add(candidate)
                            lowerHandle.startsWith(mentionQuery) -> pathPrefixMatches.add(candidate)
                            lowerHandle.contains(mentionQuery) -> pathSubstringMatches.add(candidate)
                        }
                    }
                    (filePrefixMatches + fileSubstringMatches + pathPrefixMatches + pathSubstringMatches).take(40)
                }
            } else {
                emptyList()
            }

            AnimatedVisibility(
                visible = showMentions && filteredMentions.isNotEmpty(),
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .padding(vertical = 4.dp)
                    ) {
                        items(
                            items = filteredMentions,
                            key = { it.handle.lowercase() }
                        ) { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable {
                                        val insertion = "@${candidate.handle} "
                                        val before = inputText.text.substring(0, mentionTokenStart)
                                        val after = inputText.text.substring(cursorPos)
                                        val newText = before + insertion + after
                                        val newCursor = before.length + insertion.length
                                        cancelOrClearVoice()
                                        inputText = TextFieldValue(
                                            text = newText,
                                            selection = TextRange(newCursor)
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when {
                                        candidate.isFolder -> Icons.Default.FolderOpen
                                        candidate.isWorkspaceEntry -> Icons.Default.Description
                                        else -> Icons.Default.Groups
                                    },
                                    contentDescription = "@${candidate.handle}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${candidate.handle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = candidate.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Attached Images & Audio State
            val currentImagePaths = attachedImagePaths
            val thumbnailSizePx = with(LocalDensity.current) { 56.dp.roundToPx() }.coerceAtLeast(1)

            // If the latest agent message offers skip-interview, approval, or status check, provide a one-tap direct action chip
            val latestAgentText = remember(messages) {
                messages.filterIsInstance<ChatMessage.Agent>().lastOrNull()?.content ?: ""
            }
            val offersSkipInterview = !isGenerating && latestAgentText.contains("skip-interview", ignoreCase = true)
            val offersApproval = !isGenerating && (
                latestAgentText.contains("reply \"Approve\"", ignoreCase = true) ||
                latestAgentText.contains("reply **\"Approve\"**", ignoreCase = true) ||
                latestAgentText.contains("reply approve", ignoreCase = true) ||
                latestAgentText.contains("approve the draft", ignoreCase = true)
            )
            val offersStatusCheck = !isGenerating && latestAgentText.contains("ask for a status update", ignoreCase = true)

            AnimatedVisibility(
                visible = offersSkipInterview || offersApproval || offersStatusCheck,
                enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
                exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
            ) {
                if (offersSkipInterview) {
                    AssistChip(
                        onClick = { viewModel.sendMessage("skip-interview") },
                        label = {
                            Text(
                                text = t("Skip Interview & Start Autonomously", "Pular entrevista e iniciar"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(AssistChipDefaults.IconSize)
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            leadingIconContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .defaultMinSize(minHeight = 48.dp)
                    )
                } else if (offersApproval) {
                    AssistChip(
                        onClick = { viewModel.sendMessage("Approve") },
                        label = {
                            Text(
                                text = t("Approve Draft & Launch Team", "Aprovar plano e iniciar equipe"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(AssistChipDefaults.IconSize)
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            leadingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .defaultMinSize(minHeight = 48.dp)
                    )
                } else if (offersStatusCheck) {
                    AssistChip(
                        onClick = { viewModel.sendMessage("Please give a status update on the team's progress.") },
                        label = {
                            Text(
                                text = t("Check Teamwork Status", "Verificar status da equipe"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.size(AssistChipDefaults.IconSize)
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .defaultMinSize(minHeight = 48.dp)
                    )
                }
            }

            LiveStepChecklistBar(
                steps = liveSteps,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            val trayEnter = if (reducedMotion) {
                fadeIn(tween(120))
            } else {
                fadeIn(AgyMotion.effectsFast()) + expandVertically(AgyMotion.spatialDefault())
            }
            val trayExit = if (reducedMotion) {
                fadeOut(tween(120))
            } else {
                fadeOut(AgyMotion.effectsFast()) + shrinkVertically(AgyMotion.spatialDefault())
            }

            // Expandable Quick Teamwork & Swarm Commands Toolbar (Agya only)
            AnimatedVisibility(
                visible = !selectedEngine.isExternalCli && showQuickTools,
                enter = trayEnter,
                exit = trayExit
            ) {
                SwarmQuickBar(
                    onCommandClick = { cmd ->
                        val existing = inputText.text.trimStart()
                        val nextText = when {
                            existing.isEmpty() -> cmd
                            existing.startsWith("/") -> {
                                val spaceIdx = existing.indexOfFirst { it.isWhitespace() }
                                val rest = if (spaceIdx >= 0) existing.substring(spaceIdx).trimStart() else ""
                                if (rest.isNotEmpty()) "${cmd.trim()} $rest" else cmd
                            }
                            else -> "${cmd.trim()} $existing"
                        }
                        cancelOrClearVoice()
                        inputText = TextFieldValue(nextText, TextRange(nextText.length))
                        composerFocusRequester.requestFocus()
                    },
                    onOpenSwarmBoard = {
                        swarmSheetInitialTab = 1
                        showSwarmSheet = true
                    },
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            fun submitComposer() {
                val trimmed = inputText.text.trim()
                val audioPath = attachedAudioPath
                val imagePaths = attachedImagePaths
                val currentQuote = quotedPassage?.trim()
                if (trimmed.equals("/voice", ignoreCase = true)) {
                    inputText = TextFieldValue("")
                    if (isVoiceDictating) {
                        voiceInputManager.cancel()
                    } else {
                        voiceInputManager.clearCallbacks()
                    }
                    launchLiveVoice()
                } else if (trimmed.equals("/model", ignoreCase = true)) {
                    cancelOrClearVoice()
                    inputText = TextFieldValue("")
                    showModelSheet = true
                } else if (audioPath != null && imagePaths.isNotEmpty()) {
                    showComposerSnackbar(
                        message = AppLocalization.tr(context, "Send or remove the attached photos before sending a voice note", "Envie ou remova as fotos antes de enviar áudio"),
                        actionLabel = AppLocalization.tr(context, "Clear photos", "Limpar fotos")
                    ) {
                        val toDelete = attachedImagePaths
                        attachedImagePaths = emptyList()
                        scope.launch(Dispatchers.IO) { toDelete.forEach { File(it).delete() } }
                    }
                } else if (audioPath != null) {
                    val audioFile = File(audioPath)
                    val dur = attachedAudioDurationSeconds
                    cancelOrClearVoice()
                    attachedAudioPath = null
                    attachedAudioDurationSeconds = 0
                    inputText = TextFieldValue("")
                    quotedPassage = null
                    val body = if (!currentQuote.isNullOrBlank()) {
                        val quotedBlock = currentQuote.lines().joinToString("\n") { "> $it" }
                        if (trimmed.isNotEmpty()) "$quotedBlock\n\n$trimmed" else quotedBlock
                    } else {
                        trimmed
                    }
                    if (isGenerating) {
                        viewModel.sendComposerMessage(body, attachedAudioPath = audioPath)
                    } else {
                        viewModel.sendVoiceNote(audioFile, dur, body)
                    }
                } else if (trimmed.startsWith("/")) {
                    if (trimmed.isNotEmpty()) {
                        cancelOrClearVoice()
                        inputText = TextFieldValue("")
                        attachedImagePaths = emptyList()
                        quotedPassage = null
                        viewModel.sendMessage(trimmed)
                    }
                } else {
                    val quotedPrefix = if (!currentQuote.isNullOrBlank()) {
                        currentQuote.lines().joinToString("\n") { "> $it" } + "\n\n"
                    } else {
                        ""
                    }
                    val bodyWithQuote = (quotedPrefix + trimmed).trim()
                    if (bodyWithQuote.isNotEmpty() || imagePaths.isNotEmpty()) {
                        cancelOrClearVoice()
                        inputText = TextFieldValue("")
                        attachedImagePaths = emptyList()
                        quotedPassage = null
                        viewModel.sendComposerMessage(
                            text = bodyWithQuote,
                            attachedImagePaths = imagePaths
                        )
                    }
                }
            }

            // Collapsible Queued Prompts Bar
            AnimatedVisibility(
                visible = queuedPrompts.isNotEmpty(),
                enter = trayEnter,
                exit = trayExit
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { isQueueExpanded = !isQueueExpanded }
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    stateDescription = if (isQueueExpanded) "Expanded" else "Collapsed"
                                }
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = t("Queued (${queuedPrompts.size})", "Na fila (${queuedPrompts.size})"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { viewModel.clearQueuedPrompts() },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(t("Clear all", "Limpar tudo"))
                            }
                            Icon(
                                imageVector = if (isQueueExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isQueueExpanded) t("Collapse queue", "Recolher fila") else t("Expand queue", "Expandir fila"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = isQueueExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                queuedPrompts.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.text.ifBlank {
                                                when {
                                                    item.attachedAudioPath != null -> t("[Voice Note]", "[Áudio]")
                                                    item.attachedImagePaths.size > 1 -> t("[${item.attachedImagePaths.size} Images]", "[${item.attachedImagePaths.size} fotos]")
                                                    item.attachedImagePaths.isNotEmpty() -> t("[Image]", "[Foto]")
                                                    else -> t("(empty)", "(vazio)")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { viewModel.cancelQueuedPrompt(item.id) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = t("Cancel queued prompt", "Cancelar mensagem da fila"),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Unified Material 3 Expressive Tonal Composer Surface
            var isComposerFocused by remember { mutableStateOf(false) }
            val isComposerHighlighted = isComposerFocused || isVoiceDictating || isRecordingVoice
            val composerShape = RoundedCornerShape(28.dp)
            val composerContainerColor by animateColorAsState(
                targetValue = if (isComposerHighlighted) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = AgyMotion.effectsDefault(),
                label = "composer_container_color"
            )
            Surface(
                shape = composerShape,
                color = composerContainerColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = AgyMotion.spatialDefault())
            ) {
                if (liveVoiceState.isActive && liveVoiceState.isMinimized) {
                    MinimizedVoiceComposerDock(
                        state = liveVoiceState,
                        onExpand = { viewModel.expandLiveVoice() },
                        onToggleMute = { viewModel.toggleLiveVoiceMute() },
                        onUploadImage = {
                            photoPickerLauncher.launch(Unit)
                        },
                        onEndSession = { viewModel.stopLiveVoice() }
                    )
                } else if (isRecordingVoice) {
                    val recAlpha = if (reducedMotion) {
                        1f
                    } else {
                        val infiniteTransition = rememberInfiniteTransition(label = "rec_pulse")
                        infiniteTransition.animateFloat(
                            initialValue = 0.35f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(600),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "rec_alpha"
                        ).value
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .graphicsLayer { alpha = recAlpha }
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val minutes = recordingDurationSeconds / 60
                        val seconds = recordingDurationSeconds % 60
                        Text(
                            text = "${t("Recording", "Gravando")} ${String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)}",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                isRecordingVoice = false
                                scope.launch(Dispatchers.IO) {
                                    voiceRecorder.cancelRecording()
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = t("Cancel recording", "Cancelar gravação"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        val finishInteractionSource = remember { MutableInteractionSource() }
                        val isFinishPressed by finishInteractionSource.collectIsPressedAsState()
                        val finishCorner by animateDpAsState(
                            targetValue = if (isFinishPressed) 14.dp else 22.dp,
                            animationSpec = AgyMotion.spatialFast(),
                            label = "finish_recording_corner"
                        )
                        val finishShape = RoundedCornerShape(finishCorner)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(finishShape)
                                .clickable(
                                    interactionSource = finishInteractionSource,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClick = { toggleVoiceInput() }
                                )
                                .semantics {
                                    contentDescription = AppLocalization.tr(context, "Finish recording", "Concluir gravação")
                                }
                        ) {
                            Surface(
                                shape = finishShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = AgyMotion.spatialDefault())
                            .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 8.dp)
                    ) {
                        // Top Tier: Inline Quote & Attachment Previews
                        AnimatedVisibility(
                            visible = quotedPassage != null,
                            enter = trayEnter,
                            exit = trayExit
                        ) {
                            val activeQuote = quotedPassage.orEmpty()
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = activeQuote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { quotedPassage = null },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = t("Remove quoted passage", "Remover citação"),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = currentImagePaths.isNotEmpty() || isCopyingImages,
                            enter = trayEnter,
                            exit = trayExit
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isCopyingImages) {
                                                t("Loading photos...", "Carregando fotos...")
                                            } else if (currentImagePaths.size == 1) {
                                                t("1 photo attached", "1 foto anexada")
                                            } else {
                                                t("${currentImagePaths.size} photos attached", "${currentImagePaths.size} fotos anexadas")
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = { photoPickerLauncher.launch(Unit) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = t("Add", "Mais"),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        if (currentImagePaths.isNotEmpty()) {
                                            TextButton(
                                                onClick = {
                                                    val toDelete = attachedImagePaths
                                                    attachedImagePaths = emptyList()
                                                    scope.launch(Dispatchers.IO) {
                                                        toDelete.forEach { File(it).delete() }
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text(
                                                    text = t("Clear", "Limpar"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                    if (currentImagePaths.isNotEmpty()) {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(horizontal = 2.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(
                                                items = currentImagePaths,
                                                key = { it }
                                            ) { path ->
                                                ComposerImageThumbnailTile(
                                                    imagePath = path,
                                                    thumbnailSizePx = thumbnailSizePx,
                                                    onClick = { previewImagePath = path },
                                                    onRemove = {
                                                        attachedImagePaths = attachedImagePaths.filterNot { it == path }
                                                        scope.launch(Dispatchers.IO) {
                                                            File(path).delete()
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = attachedAudioPath != null,
                            enter = trayEnter,
                            exit = trayExit
                        ) {
                            val currentAudioPath = attachedAudioPath
                            if (currentAudioPath != null) {
                                val audioFile = remember(currentAudioPath) { File(currentAudioPath) }
                                val durationText = formatAudioDuration(attachedAudioDurationSeconds)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Audiotrack,
                                            contentDescription = "Recorded Audio",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${t("Voice Note", "Áudio")} • $durationText",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { FileOpener.openFile(context, audioFile) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Play recording",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val pathToDelete = attachedAudioPath
                                                attachedAudioPath = null
                                                attachedAudioDurationSeconds = 0
                                                if (pathToDelete != null) {
                                                    scope.launch(Dispatchers.IO) {
                                                        File(pathToDelete).delete()
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove recording",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Middle Tier: Borderless BasicTextField
                        BasicTextField(
                            value = inputText,
                            onValueChange = { newValue ->
                                if (newValue.text != inputText.text) {
                                    if (isVoiceDictating) {
                                        voiceInputManager.cancel()
                                    } else {
                                        voiceInputManager.clearCallbacks()
                                    }
                                }
                                inputText = newValue
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences
                            ),
                            maxLines = 6,
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 44.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (inputText.text.isEmpty()) {
                                        Text(
                                            text = if (selectedEngine.isExternalCli) {
                                                t("Ask ${selectedEngine.displayName}...", "Perguntar ao ${selectedEngine.displayName}...")
                                            } else {
                                                t("Ask Agy...", "Perguntar ao Agy...")
                                            },
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .focusRequester(composerFocusRequester)
                                .onFocusChanged { isComposerFocused = it.isFocused }
                                .semantics {
                                    contentDescription = "Message prompt"
                                }
                                .onPreviewKeyEvent { event ->
                                    val canSubmit = (inputText.text.isNotBlank() ||
                                        attachedImagePaths.isNotEmpty() ||
                                        attachedAudioPath != null ||
                                        quotedPassage != null) &&
                                        !isVoiceDictating &&
                                        !isRecordingVoice
                                    if (event.type == KeyEventType.KeyDown &&
                                        (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                                        !event.isShiftPressed &&
                                        !event.isCtrlPressed &&
                                        !event.isAltPressed &&
                                        canSubmit
                                    ) {
                                        submitComposer()
                                        true
                                    } else {
                                        false
                                    }
                                }
                        )

                        // Bottom Tier: Engine-Aware Action Toolbar Row
                        val isAgyEngine = !selectedEngine.isExternalCli
                        val toolbarEnter = if (reducedMotion) {
                            fadeIn(tween(120))
                        } else {
                            fadeIn(AgyMotion.effectsFast()) +
                                expandHorizontally(AgyMotion.spatialDefault()) +
                                scaleIn(initialScale = 0.85f, animationSpec = AgyMotion.spatialFast())
                        }
                        val toolbarExit = if (reducedMotion) {
                            fadeOut(tween(120))
                        } else {
                            fadeOut(AgyMotion.effectsFast()) +
                                shrinkHorizontally(AgyMotion.spatialDefault()) +
                                scaleOut(targetScale = 0.85f, animationSpec = AgyMotion.effectsFast())
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(animationSpec = AgyMotion.spatialDefault()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // '+' Attach Image (disabled when voice note is attached)
                            val canAttachImage = attachedAudioPath == null
                            IconButton(
                                onClick = {
                                    photoPickerLauncher.launch(Unit)
                                },
                                enabled = canAttachImage,
                                modifier = Modifier.size(48.dp)
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (attachedImagePaths.isNotEmpty()) {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ) {
                                                Text(
                                                    text = "${attachedImagePaths.size}",
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = if (canAttachImage) {
                                            t("Attach photos", "Anexar fotos")
                                        } else {
                                            t("Remove voice note to attach photos", "Remova o áudio para anexar fotos")
                                        },
                                        tint = if (canAttachImage) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            // Commands & Swarm Tools Toggle (Agya engine only)
                            AnimatedVisibility(
                                visible = isAgyEngine,
                                enter = toolbarEnter,
                                exit = toolbarExit
                            ) {
                                val commandsInteractionSource = remember { MutableInteractionSource() }
                                val commandsCorner by animateDpAsState(
                                    targetValue = if (showQuickTools) 12.dp else 20.dp,
                                    animationSpec = AgyMotion.spatialFast(),
                                    label = "quick_tools_corner"
                                )
                                val commandsShape = RoundedCornerShape(commandsCorner)
                                val commandsContainerColor by animateColorAsState(
                                    targetValue = if (showQuickTools) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                    animationSpec = AgyMotion.effectsFast(),
                                    label = "quick_tools_bg"
                                )
                                val commandsIconTint by animateColorAsState(
                                    targetValue = if (showQuickTools) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    animationSpec = AgyMotion.effectsFast(),
                                    label = "quick_tools_tint"
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(commandsShape)
                                        .toggleable(
                                            value = showQuickTools,
                                            interactionSource = commandsInteractionSource,
                                            indication = LocalIndication.current,
                                            role = Role.Switch,
                                            onValueChange = { next ->
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showQuickTools = next
                                            }
                                        )
                                        .semantics {
                                            contentDescription = "Quick commands and swarm tools"
                                            stateDescription = if (showQuickTools) "Expanded" else "Collapsed"
                                        }
                                ) {
                                    Surface(
                                        shape = commandsShape,
                                        color = commandsContainerColor,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardCommandKey,
                                                contentDescription = null,
                                                tint = commandsIconTint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            // Right: Morphing Mic / Send / Stop Button (+ adjacent Stop when generating with content)
                            val hasContent = inputText.text.isNotBlank() ||
                                attachedImagePaths.isNotEmpty() ||
                                attachedAudioPath != null ||
                                quotedPassage != null
                            AnimatedVisibility(
                                visible = isGenerating && hasContent && !isVoiceDictating,
                                enter = toolbarEnter,
                                exit = toolbarExit
                            ) {
                                val stopShape = RoundedCornerShape(14.dp)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .size(48.dp)
                                        .clip(stopShape)
                                        .clickable(
                                            role = Role.Button,
                                            onClick = { viewModel.stopGeneration() }
                                        )
                                        .semantics {
                                            contentDescription = AppLocalization.tr(context, "Stop generation", "Parar geração")
                                        }
                                ) {
                                    Surface(
                                        shape = stopShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(28.dp),
                                                strokeWidth = 2.5.dp,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.22f)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Stop,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Voice dictation Mic (Agya engine only)
                            AnimatedVisibility(
                                visible = isAgyEngine && !hasContent && !isGenerating && !isVoiceDictating,
                                enter = toolbarEnter,
                                exit = toolbarExit
                            ) {
                                IconButton(
                                    onClick = { toggleVoiceInput() },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Voice dictation",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            val actionMode = when {
                                isVoiceDictating -> ComposerActionMode.STOP_VOICE
                                hasContent -> ComposerActionMode.SEND
                                isGenerating -> ComposerActionMode.STOP_GENERATING
                                isAgyEngine -> ComposerActionMode.LIVE_VOICE
                                else -> ComposerActionMode.SEND
                            }
                            val isPrimaryActionEnabled = when (actionMode) {
                                ComposerActionMode.SEND -> hasContent
                                ComposerActionMode.LIVE_VOICE -> isAgyEngine
                                ComposerActionMode.STOP_GENERATING,
                                ComposerActionMode.STOP_VOICE -> true
                            }
                            val actionInteractionSource = remember { MutableInteractionSource() }
                            val isActionPressed by actionInteractionSource.collectIsPressedAsState()
                            val actionCornerRadius by animateDpAsState(
                                targetValue = when (actionMode) {
                                    ComposerActionMode.STOP_GENERATING,
                                    ComposerActionMode.STOP_VOICE -> if (isActionPressed) 12.dp else 14.dp
                                    ComposerActionMode.SEND,
                                    ComposerActionMode.LIVE_VOICE -> if (isActionPressed && isPrimaryActionEnabled) 14.dp else 22.dp
                                },
                                animationSpec = AgyMotion.spatialFast(),
                                label = "composer_action_corner"
                            )
                            val actionShape = RoundedCornerShape(actionCornerRadius)
                            val actionContainerColor by animateColorAsState(
                                targetValue = when (actionMode) {
                                    ComposerActionMode.SEND -> if (hasContent) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                    }
                                    ComposerActionMode.LIVE_VOICE -> MaterialTheme.colorScheme.primaryContainer
                                    ComposerActionMode.STOP_GENERATING -> MaterialTheme.colorScheme.secondaryContainer
                                    ComposerActionMode.STOP_VOICE -> MaterialTheme.colorScheme.tertiaryContainer
                                },
                                animationSpec = AgyMotion.effectsFast(),
                                label = "composer_action_bg"
                            )
                            val actionContentColor by animateColorAsState(
                                targetValue = when (actionMode) {
                                    ComposerActionMode.SEND -> if (hasContent) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                    }
                                    ComposerActionMode.LIVE_VOICE -> MaterialTheme.colorScheme.onPrimaryContainer
                                    ComposerActionMode.STOP_GENERATING -> MaterialTheme.colorScheme.onSecondaryContainer
                                    ComposerActionMode.STOP_VOICE -> MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                animationSpec = AgyMotion.effectsFast(),
                                label = "composer_action_content"
                            )
                            val actionContentDescription = when (actionMode) {
                                ComposerActionMode.SEND -> "Send message"
                                ComposerActionMode.LIVE_VOICE -> "Start Live Voice"
                                ComposerActionMode.STOP_GENERATING -> "Stop generation"
                                ComposerActionMode.STOP_VOICE -> "Stop voice dictation"
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(actionShape)
                                    .clickable(
                                        interactionSource = actionInteractionSource,
                                        indication = LocalIndication.current,
                                        enabled = isPrimaryActionEnabled,
                                        role = Role.Button,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            when (actionMode) {
                                                ComposerActionMode.STOP_GENERATING -> viewModel.stopGeneration()
                                                ComposerActionMode.STOP_VOICE -> toggleVoiceInput()
                                                ComposerActionMode.SEND -> if (hasContent) submitComposer()
                                                ComposerActionMode.LIVE_VOICE -> launchLiveVoice()
                                            }
                                        }
                                    )
                                    .semantics {
                                        contentDescription = actionContentDescription
                                    }
                            ) {
                                Surface(
                                    shape = actionShape,
                                    color = actionContainerColor,
                                    contentColor = actionContentColor,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        val actionFadeSpec = AgyMotion.effectsFastSpec<Float>(reducedMotion)
                                        val actionScaleSpec = AgyMotion.spatialFastSpec<Float>(reducedMotion)
                                        AnimatedContent(
                                            targetState = actionMode,
                                            transitionSpec = {
                                                if (reducedMotion) {
                                                    fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                                                } else {
                                                    (fadeIn(actionFadeSpec) + scaleIn(initialScale = 0.85f, animationSpec = actionScaleSpec)) togetherWith
                                                        (fadeOut(actionFadeSpec) + scaleOut(targetScale = 0.85f, animationSpec = actionFadeSpec))
                                                }
                                            },
                                            label = "composer_action_icon"
                                        ) { mode ->
                                            when (mode) {
                                                ComposerActionMode.STOP_GENERATING,
                                                ComposerActionMode.STOP_VOICE -> Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(30.dp),
                                                        strokeWidth = 2.5.dp,
                                                        color = actionContentColor,
                                                        trackColor = actionContentColor.copy(alpha = 0.22f)
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.Stop,
                                                        contentDescription = null,
                                                        tint = actionContentColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                ComposerActionMode.SEND -> Icon(
                                                    imageVector = Icons.Rounded.ArrowUpward,
                                                    contentDescription = null,
                                                    tint = actionContentColor,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                ComposerActionMode.LIVE_VOICE -> Icon(
                                                    imageVector = Icons.Rounded.GraphicEq,
                                                    contentDescription = null,
                                                    tint = actionContentColor,
                                                    modifier = Modifier.size(22.dp)
                                                )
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
    }

    // Dynamic Model Picker ModalBottomSheet
    LaunchedEffect(showModelSheet) {
        if (showModelSheet) {
            viewModel.refreshModelsForPicker()
        }
    }
    if (showModelSheet) {
        ModelPickerSheet(
            availableModels = dynamicAvailableModels,
            unavailableModels = dynamicUnavailableModels,
            selectedModel = selectedModel,
            quotaInfo = quotaInfo,
            isRefreshing = isRefreshingModels,
            lastError = modelRefreshError,
            isGenerating = isGenerating,
            onSelectModel = { modelId ->
                appSettings.setModel(modelId)
                showModelSheet = false
            },
            reasoningEffort = reasoningEffort,
            onSelectEffort = { effort ->
                appSettings.setReasoningEffort(effort)
            },
            executionMode = executionMode,
            onSelectExecutionMode = { viewModel.setExecutionMode(it) },
            selectedEngine = selectedEngine,
            openCodeModel = openCodeModel,
            onUpdateOpenCodeModel = { viewModel.setOpenCodeModel(it) },
            openCodeInstallState = openCodeInstallState,
            openCodeFreeModels = openCodeFreeModels,
            openCodeAllModels = openCodeAllModels,
            isRefreshingOpenCodeModels = isRefreshingOpenCodeModels,
            openCodeModelError = openCodeModelError,
            onRefreshOpenCodeModels = { force -> viewModel.refreshOpenCodeModels(force) },
            codexModel = codexModel,
            onUpdateCodexModel = { viewModel.setCodexModel(it) },
            codexInstallState = codexInstallState,
            onOpenEngineHub = onOpenEngineHub,
            onRefresh = { viewModel.refreshModels() },
            onDismissRequest = { showModelSheet = false }
        )
    }

    val previewPath = previewImagePath
    if (previewPath != null) {
        val currentIdx = attachedImagePaths.indexOf(previewPath).coerceAtLeast(0)
        val totalImgs = attachedImagePaths.size
        val previewBitmap by produceState<ImageBitmap?>(
            initialValue = null,
            previewPath
        ) {
            value = decodeSampledImageBitmap(previewPath, 1280)
        }
        Dialog(
            onDismissRequest = { previewImagePath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .clickable { previewImagePath = null }
            ) {
                val fullBitmap = previewBitmap
                if (fullBitmap != null) {
                    Image(
                        bitmap = fullBitmap,
                        contentDescription = t("Full size attached photo preview", "Prévia da foto anexada"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                if (totalImgs > 1) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "${currentIdx + 1} / $totalImgs",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val prevIdx = if (currentIdx > 0) currentIdx - 1 else totalImgs - 1
                                previewImagePath = attachedImagePaths.getOrNull(prevIdx)
                            },
                            enabled = totalImgs > 1
                        ) {
                            Text(t("Prev", "Anterior"))
                        }
                        FilledTonalButton(
                            onClick = {
                                val nextIdx = (currentIdx + 1) % totalImgs
                                previewImagePath = attachedImagePaths.getOrNull(nextIdx)
                            },
                            enabled = totalImgs > 1
                        ) {
                            Text(t("Next", "Próxima"))
                        }
                    }
                }
                IconButton(
                    onClick = { previewImagePath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = t("Close image preview", "Fechar prévia"),
                        tint = Color.White
                    )
                }
            }
        }
    }

    if (showLoggerSheet) {
        ChatLoggerSheet(onDismiss = { showLoggerSheet = false })
    }

    if (showDiffSheet) {
        val toolCalls = remember(messages) {
            messages.filterIsInstance<ChatMessage.Tool>().map { it.toolCall }
        }
        DiffViewerDialog(
            workspacePath = activeWorkspace,
            toolCalls = toolCalls,
            isGenerating = isGenerating,
            onSendReviewComments = { comments ->
                viewModel.dismissDiffSheet()
                viewModel.sendMessage(comments)
            },
            onDismiss = { viewModel.dismissDiffSheet() }
        )
    }

    if (codeSearchQuery != null) {
        CodeSearchSheet(
            workspacePath = activeWorkspace,
            initialQuery = codeSearchQuery ?: "",
            onInsertMention = { mention ->
                val current = inputText.text
                val next = if (current.isBlank()) "$mention " else "$current $mention "
                inputText = TextFieldValue(next, TextRange(next.length))
                viewModel.dismissCodeSearchSheet()
                composerFocusRequester.requestFocus()
            },
            onDismiss = { viewModel.dismissCodeSearchSheet() }
        )
    }

    if (showRenameDialog) {
        var renameText by remember(conversationTitle) {
            mutableStateOf(conversationTitle.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { viewModel.dismissRenameDialog() },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            viewModel.renameCurrentConversation(renameText)
                        }
                    },
                    enabled = renameText.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissRenameDialog() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEffortDialog) {
        val supportedTiers = remember(selectedModel) {
            DynamicModelRepository.supportedEffortTiers(selectedModel)
        }
        AlertDialog(
            onDismissRequest = { viewModel.dismissEffortDialog() },
            title = { Text("Reasoning Effort") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    supportedTiers.forEach { tier ->
                        val isSelected = reasoningEffort.equals(tier, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    appSettings.setReasoningEffort(tier)
                                    viewModel.dismissEffortDialog()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tier.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.dismissEffortDialog() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }

    val activeTranscriptWorker = transcriptWorkerName
    if (activeTranscriptWorker != null) {
        val transcriptSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissSubagentTranscript() },
            sheetState = transcriptSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Subagent Transcript • $activeTranscriptWorker",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.dismissSubagentTranscript() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close transcript"
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                if (isLoadingTranscript) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingMorphIndicator(size = 28.dp, contentDescription = "Loading transcript")
                    }
                } else if (transcriptEntries.isEmpty()) {
                    Text(
                        text = "No transcript entries found for this subagent.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(
                            items = transcriptEntries,
                            key = { index, entry ->
                                val kind = when (entry) {
                                    is SubagentTranscriptEntry.Thought -> "thought"
                                    is SubagentTranscriptEntry.ToolDispatch -> "dispatch_${entry.toolName}"
                                    is SubagentTranscriptEntry.ToolExecutionResult -> "result_${entry.isError}"
                                    is SubagentTranscriptEntry.AgentNarration -> "narration"
                                }
                                "${kind}_${entry.stepIndex}_${entry.timestamp}_$index"
                            }
                        ) { _, entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    when (entry) {
                                        is SubagentTranscriptEntry.Thought -> {
                                            Text(
                                                text = "Thinking (Step ${entry.stepIndex})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = entry.thoughtText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        is SubagentTranscriptEntry.ToolDispatch -> {
                                            Text(
                                                text = "Tool: ${entry.toolName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (entry.argsJson.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = entry.argsJson,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 4,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        is SubagentTranscriptEntry.ToolExecutionResult -> {
                                            Text(
                                                text = if (entry.isError) "Tool Error" else "Tool Result",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (entry.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = entry.output,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 6,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        is SubagentTranscriptEntry.AgentNarration -> {
                                            Text(
                                                text = "Response",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = entry.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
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

    // Google Sign-In / OAuth Interception Sheet (Phase 4)
    authEvent?.let { event ->
        AuthBottomSheet(
            authEvent = event,
            onOpenBrowser = { url -> viewModel.openAuthBrowser(url) },
            onSubmitCode = { code -> viewModel.submitAuthCode(code) },
            onDismiss = { viewModel.dismissAuth() },
            isSubmitting = isAuthSubmitting,
            errorMessage = authError,
            onRegenerateLink = {
                viewModel.dismissAuth()
                viewModel.sendMessage("/login")
            }
        )
    }

    // Swarm & Multi-Agent Teamwork Overview Bottom Sheet
    if (showSwarmSheet) {
        val swarmSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        SwarmOverviewSheet(
            swarmSession = swarmSession,
            onDismissRequest = { showSwarmSheet = false },
            sheetState = swarmSheetState,
            onSteerAgent = { name, instr -> viewModel.steerSwarmAgent(name, instr) },
            onCancelAgent = { name -> viewModel.cancelSwarmAgent(name) },
            initialTabIndex = swarmSheetInitialTab,
            isGenerating = isGenerating,
            isOffline = isOfflineMode
        )
    }

    // Artifacts Drawer Bottom Sheet (ULT-B2-05)
    if (showArtifactsSheet) {
        val selectedArtifact = remember(artifacts, selectedArtifactPath) {
            selectedArtifactPath?.let { path -> artifacts.firstOrNull { it.path == path } }
        }
        ArtifactsSheet(
            artifacts = artifacts,
            selectedArtifact = selectedArtifact,
            onProceed = { viewModel.sendArtifactProceed(it) },
            onDismissRequest = { showArtifactsSheet = false }
        )
    }

    // Context Breakdown Bottom Sheet (ULT-B2-04)
    if (showContextSheet) {
        val toolCallCount = remember(messages) {
            messages.count { it is ChatMessage.Tool }
        }
        ContextBreakdownSheet(
            latestTurnUsage = latestTurnTokenUsage,
            sessionUsage = sessionTokenUsage,
            messageCount = messages.size,
            toolCallCount = toolCallCount,
            onDismissRequest = { viewModel.dismissContextSheet() }
        )
    }

    // Usage & Quota Bottom Sheet (ULT-B2-04)
    if (showUsageSheet) {
        UsageBreakdownSheet(
            quotaInfo = quotaInfo,
            isRefreshing = isRefreshingModels,
            lastError = modelRefreshError,
            isUnauthenticated = !setupCompleted || (isOfflineMode && conversationId.isNullOrBlank()),
            onRefresh = { viewModel.refreshModels() },
            onSignIn = {
                viewModel.dismissUsageSheet()
                viewModel.sendMessage("/login")
            },
            onDismissRequest = { viewModel.dismissUsageSheet() }
        )
    }
}

@Composable
private fun StarterChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(AssistChipDefaults.IconSize)
            )
        },
        shape = CircleShape,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurface
        ),
        border = null,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    )
}

private suspend fun decodeSampledImageBitmap(
    path: String,
    maxDimensionPx: Int
): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(path, boundsOpts)
        val outWidth = boundsOpts.outWidth
        val outHeight = boundsOpts.outHeight
        if (outWidth <= 0 || outHeight <= 0) return@withContext null
        val target = maxDimensionPx.coerceAtLeast(1)
        var inSampleSize = 1
        while ((outHeight / inSampleSize) > target || (outWidth / inSampleSize) > target) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        BitmapFactory.decodeFile(path, decodeOpts)?.asImageBitmap()
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}

@Composable
fun ThinkingIndicatorBubble(
    modelName: String,
    statusText: String,
    durationSeconds: Int = 0,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val pulseAlphaState: State<Float>? = if (reducedMotion) {
        null
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = AgyMotion.EmphasizedEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )
    }
    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier
            .padding(vertical = 4.dp)
            .drawWithContent {
                drawContent()
                val currentAlpha = pulseAlphaState?.value ?: 1f
                val strokeWidth = 1.dp.toPx()
                val halfStroke = strokeWidth / 2f
                val radius = (16.dp.toPx() - halfStroke).coerceAtLeast(0f)
                drawRoundRect(
                    color = primaryColor.copy(alpha = currentAlpha * 0.45f),
                    topLeft = Offset(halfStroke, halfStroke),
                    size = Size(
                        width = (size.width - strokeWidth).coerceAtLeast(0f),
                        height = (size.height - strokeWidth).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = strokeWidth)
                )
            },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LoadingMorphIndicator(
                size = 16.dp,
                color = MaterialTheme.colorScheme.primary,
                contentDescription = "Generating response"
            )
            val displayText = when {
                durationSeconds > 0 -> "Thinking (${durationSeconds}s)..."
                statusText.isNotBlank() && statusText != "Ready" -> statusText
                else -> "Thinking..."
            }
            val thinkingReducedMotion = LocalReducedMotion.current
            val thinkingFadeSpec = AgyMotion.effectsFastSpec<Float>(thinkingReducedMotion)
            val thinkingSlideSpec = AgyMotion.spatialFastSpec<androidx.compose.ui.unit.IntOffset>(thinkingReducedMotion)
            AnimatedContent(
                targetState = displayText,
                transitionSpec = {
                    if (thinkingReducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(thinkingFadeSpec) + slideInVertically(animationSpec = thinkingSlideSpec) { it / 3 }) togetherWith
                            (fadeOut(thinkingFadeSpec) + slideOutVertically(animationSpec = thinkingSlideSpec) { -it / 3 })
                    }
                },
                label = "thinking_status_text"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LiveStepChecklistBar(
    steps: List<ChecklistStep>,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    var userDismissed by rememberSaveable { mutableStateOf(false) }
    val doneCount = steps.count {
        it.status.equals("done", ignoreCase = true) || it.status.equals("skipped", ignoreCase = true)
    }
    val allDone = steps.isNotEmpty() && doneCount == steps.size
    val currentTitle = steps.firstOrNull { it.status.equals("in_progress", ignoreCase = true) }?.title
        ?: steps.firstOrNull {
            !it.status.equals("done", ignoreCase = true) && !it.status.equals("skipped", ignoreCase = true)
        }?.title
        ?: "All steps complete"

    LaunchedEffect(steps) {
        if (steps.isEmpty()) {
            dismissed = false
            userDismissed = false
        } else if (!allDone) {
            dismissed = false
        } else {
            delay(3500L)
            dismissed = true
        }
    }

    AnimatedVisibility(
        visible = steps.isNotEmpty() && !dismissed && !userDismissed,
        enter = fadeIn(AgyMotion.subtleFadeSpec()) + expandVertically(AgyMotion.cardMorphIntSize()),
        exit = fadeOut(AgyMotion.subtleFadeSpec()) + shrinkVertically(AgyMotion.cardMorphIntSize())
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { expanded = !expanded }
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$doneCount/${steps.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = currentTitle,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse steps" else "Expand steps",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    IconButton(
                        onClick = { userDismissed = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss checklist",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { if (steps.isNotEmpty()) doneCount.toFloat() / steps.size else 0f },
                    modifier = Modifier.fillMaxWidth()
                )

                if (expanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        steps.forEach { step ->
                            val (icon, tint) = when (step.status.lowercase()) {
                                "done" -> Icons.Default.CheckCircle to MaterialTheme.colorScheme.primary
                                "in_progress" -> Icons.Default.Autorenew to MaterialTheme.colorScheme.tertiary
                                "failed" -> Icons.Default.Error to MaterialTheme.colorScheme.error
                                else -> Icons.Default.RadioButtonUnchecked to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = step.status,
                                    tint = tint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextBreakdownSheet(
    latestTurnUsage: TokenUsage,
    sessionUsage: TokenUsage,
    messageCount: Int,
    toolCallCount: Int,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = BottomSheetDefaults.ContainerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.displayCutout
                        .union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Context Breakdown",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close context breakdown"
                    )
                }
            }

            // Latest Turn Context Fill
            val contextWindowCapacity = 1_000_000f
            val fillFraction = (latestTurnUsage.inputTokens / contextWindowCapacity).coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Latest Turn Context Fill",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${latestTurnUsage.inputTokens} tokens",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fillFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = "Latest turn context fill ${(fillFraction * 100).toInt()} percent"
                            }
                    )
                    Text(
                        text = "Turn output: ${latestTurnUsage.outputTokens} • Turn thinking: ${latestTurnUsage.thinkingTokens}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Cumulative Session Totals & Transcript Counts
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Session Totals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ContextStatRow("Input Tokens", sessionUsage.inputTokens.toString())
                    ContextStatRow("Output Tokens", sessionUsage.outputTokens.toString())
                    ContextStatRow("Thinking Tokens", sessionUsage.thinkingTokens.toString())
                    ContextStatRow("Total Tokens", sessionUsage.totalTokens.toString())
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ContextStatRow("Messages", messageCount.toString())
                    ContextStatRow("Tool Calls", toolCallCount.toString())
                }
            }
        }
    }
}

@Composable
private fun ContextStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UsageBreakdownSheet(
    quotaInfo: com.androidworkspace.runtime.QuotaInfo,
    isRefreshing: Boolean,
    lastError: String?,
    isUnauthenticated: Boolean,
    onRefresh: () -> Unit,
    onSignIn: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = BottomSheetDefaults.ContainerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.displayCutout
                        .union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Usage & Quota",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh quota"
                            )
                        }
                    }
                    IconButton(onClick = onDismissRequest) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close usage sheet"
                        )
                    }
                }
            }

            if (quotaInfo.groups.isNotEmpty()) {
                SlideableUsageSection(quotaInfo = quotaInfo)
            } else if (isUnauthenticated) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Offline / Unauthenticated",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sign in with your Google account to view live model quota and usage windows.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onSignIn,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Sign In (/login)")
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isRefreshing) "Refreshing quota data..." else "No quota data available yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!lastError.isNullOrBlank()) {
                            Text(
                                text = lastError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerImageThumbnailTile(
    imagePath: String,
    thumbnailSizePx: Int,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val thumb by produceState<ImageBitmap?>(
        initialValue = null,
        imagePath,
        thumbnailSizePx
    ) {
        value = decodeSampledImageBitmap(imagePath, thumbnailSizePx)
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
    ) {
        val bmp = thumb
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = t("Attached photo preview", "Prévia da foto anexada"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(20.dp)
                    .align(Alignment.Center)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = t("Remove photo", "Remover foto"),
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}
