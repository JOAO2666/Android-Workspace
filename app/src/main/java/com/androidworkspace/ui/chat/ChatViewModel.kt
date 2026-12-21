package com.androidworkspace.ui.chat

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.androidworkspace.chat.CodexStreamAdapter
import com.androidworkspace.chat.OpenCodeStreamAdapter
import com.androidworkspace.chat.StreamJsonManager
import com.androidworkspace.runtime.CodexInstallManager
import com.androidworkspace.runtime.CodexInstallState
import com.androidworkspace.chat.SubagentTranscriptReader
import com.androidworkspace.model.ArtifactItem
import com.androidworkspace.model.ChatMessage
import com.androidworkspace.model.ChecklistStep
import com.androidworkspace.model.QueuedPrompt
import com.androidworkspace.model.SubagentTranscriptEntry
import com.androidworkspace.model.TokenUsage
import com.androidworkspace.model.ModelOption
import com.androidworkspace.runtime.AgyProcessManager
import com.androidworkspace.runtime.AuthEvent
import com.androidworkspace.runtime.AuthManager
import com.androidworkspace.runtime.DynamicModelRepository
import com.androidworkspace.runtime.EnvironmentBootstrapper
import com.androidworkspace.runtime.GlibcSymlinkManager
import com.androidworkspace.runtime.OpenCodeInstallManager
import com.androidworkspace.runtime.OpenCodeInstallState
import com.androidworkspace.runtime.OpenCodeModelInfo
import com.androidworkspace.runtime.OpenCodeModelRepository
import com.androidworkspace.runtime.PtyAuthManager
import com.androidworkspace.runtime.QuotaInfo
import com.androidworkspace.service.AppSettings
import com.androidworkspace.service.EngineType
import com.androidworkspace.service.voice.LiveVoiceCoordinator
import com.androidworkspace.service.voice.LiveVoiceUiState
import com.androidworkspace.service.voice.VoiceAudioRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val streamManager = StreamJsonManager.getInstance(application)
    private val appSettings = AppSettings.getInstance(application)
    private val openCodeInstallManager = OpenCodeInstallManager.getInstance(application)
    private val openCodeModelRepo = OpenCodeModelRepository.getInstance(application)
    private val codexInstallManager = CodexInstallManager.getInstance(application)
    private val authManager = AuthManager(application)
    private val dynamicModelRepo = DynamicModelRepository.getInstance(application)
    // BUG-004: Route interactive OAuth login through PtyAuthManager rather than broken stream-json pipes
    private val ptyAuthManager = PtyAuthManager(application)
    private val glibcManager = GlibcSymlinkManager(application)
    private val bootstrapper = EnvironmentBootstrapper(application)
    private val processManager = AgyProcessManager(glibcManager, bootstrapper)
    private val homeDir = File(application.filesDir, "home")
    private val titlePrefs = application.getSharedPreferences("agy_conversation_titles", Context.MODE_PRIVATE)

    private val _dismissedBtwIds = MutableStateFlow<Set<String>>(emptySet())
    val messages: StateFlow<List<ChatMessage>> = combine(
        streamManager.messages,
        _dismissedBtwIds
    ) { msgs, dismissed ->
        if (dismissed.isEmpty()) msgs else msgs.filterNot { it is ChatMessage.Btw && it.id in dismissed }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = streamManager.messages.value
    )
    val isGenerating: StateFlow<Boolean> = streamManager.isGenerating
    val statusText: StateFlow<String> = streamManager.statusText
    val conversationId: StateFlow<String?> = streamManager.conversationId
    val engineError: StateFlow<String?> = streamManager.engineError
    val queuedPrompts: StateFlow<List<QueuedPrompt>> = streamManager.queuedPrompts
    val queuedMessagesMode: StateFlow<String> = appSettings.queuedMessagesMode
    val completedTodoTurnEvents = streamManager.completedTodoTurnEvents
    val authEvent: StateFlow<AuthEvent?> = combine(
        ptyAuthManager.authEvent,
        streamManager.authEvent
    ) { ptyEvent, streamEvent ->
        ptyEvent ?: streamEvent
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ptyAuthManager.authEvent.value ?: streamManager.authEvent.value
    )
    private val _streamAuthSubmitting = MutableStateFlow(false)
    private val _streamAuthError = MutableStateFlow<String?>(null)
    private val _openCodeLoginRequested = MutableStateFlow(false)
    val openCodeLoginRequested: StateFlow<Boolean> = _openCodeLoginRequested.asStateFlow()

    private val _codexLoginRequested = MutableStateFlow(false)
    val codexLoginRequested: StateFlow<Boolean> = _codexLoginRequested.asStateFlow()

    fun consumeCodexLoginRequest() {
        _codexLoginRequested.value = false
    }

    private val _engineSwitchPill = MutableStateFlow<String?>(null)
    val engineSwitchPill: StateFlow<String?> = _engineSwitchPill.asStateFlow()

    fun showEngineSwitchPill(message: String) {
        _engineSwitchPill.value = message
    }

    fun dismissEngineSwitchPill() {
        _engineSwitchPill.value = null
    }

    fun consumeOpenCodeLoginRequest() {
        _openCodeLoginRequested.value = false
    }

    val authError: StateFlow<String?> = combine(
        ptyAuthManager.authError,
        _streamAuthError
    ) { ptyErr, streamErr ->
        ptyErr ?: streamErr
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ptyAuthManager.authError.value ?: _streamAuthError.value
    )
    val isSubmitting: StateFlow<Boolean> = combine(
        ptyAuthManager.isSubmitting,
        _streamAuthSubmitting
    ) { ptySub, streamSub ->
        ptySub || streamSub
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ptyAuthManager.isSubmitting.value || _streamAuthSubmitting.value
    )
    val selectedModel: StateFlow<String> = appSettings.selectedModel
    val selectedEngine: StateFlow<EngineType> = appSettings.selectedEngine
    val openCodeModel: StateFlow<String> = appSettings.openCodeModel
    val codexModel: StateFlow<String> = appSettings.codexModel
    val openCodeInstallState: StateFlow<OpenCodeInstallState> = openCodeInstallManager.installState
    val openCodeFreeModels: StateFlow<List<OpenCodeModelInfo>> = openCodeModelRepo.freeModels
    val openCodeAllModels: StateFlow<List<OpenCodeModelInfo>> = openCodeModelRepo.models
    val isRefreshingOpenCodeModels: StateFlow<Boolean> = openCodeModelRepo.isRefreshing
    val openCodeModelError: StateFlow<String?> = openCodeModelRepo.lastError
    val codexInstallState: StateFlow<CodexInstallState> = codexInstallManager.installState
    private val _isAgyaInstalled = MutableStateFlow(false)
    val isAgyaInstalled: StateFlow<Boolean> = _isAgyaInstalled.asStateFlow()
    val engineSwitchState: StateFlow<StreamJsonManager.EngineSwitchState> = streamManager.engineSwitchState
    val activeWorkspace: StateFlow<String> = appSettings.activeWorkspace
    val showLoggerButton: StateFlow<Boolean> = appSettings.showLoggerButton
    val showTerminalButton: StateFlow<Boolean> = appSettings.showTerminalButton
    val sessionTokenUsage: StateFlow<TokenUsage> = streamManager.sessionTokenUsage
    val latestTurnTokenUsage: StateFlow<TokenUsage> = streamManager.latestTurnTokenUsage
    val artifacts: StateFlow<List<ArtifactItem>> = streamManager.artifacts
    val swarmSession: StateFlow<com.androidworkspace.model.SwarmSession> = streamManager.swarmSession
    val liveSteps: StateFlow<List<ChecklistStep>> = streamManager.liveSteps
    val executionMode: StateFlow<String> = appSettings.executionMode
    val activeModel: StateFlow<String?> = streamManager.activeModel
    val activeEffort: StateFlow<String?> = streamManager.activeEffort
    val activeExecutionMode: StateFlow<String?> = streamManager.activeExecutionMode

    // Dynamic model picker state
    val availableModels: StateFlow<List<ModelOption>> = dynamicModelRepo.availableModels
    val unavailableModels: StateFlow<List<ModelOption>> = dynamicModelRepo.unavailableModels
    val quotaInfo: StateFlow<QuotaInfo> = dynamicModelRepo.quotaInfo
    val isRefreshingModels: StateFlow<Boolean> = dynamicModelRepo.isRefreshing
    val modelRefreshError: StateFlow<String?> = dynamicModelRepo.lastError

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private val _isRestartingEngine = MutableStateFlow(false)
    val isRestartingEngine: StateFlow<Boolean> = _isRestartingEngine.asStateFlow()

    private val _isSwitchingConversation = MutableStateFlow(false)
    val isSwitchingConversation: StateFlow<Boolean> = _isSwitchingConversation.asStateFlow()

    private val _showContextSheet = MutableStateFlow(false)
    val showContextSheet: StateFlow<Boolean> = _showContextSheet.asStateFlow()

    private val _showUsageSheet = MutableStateFlow(false)
    val showUsageSheet: StateFlow<Boolean> = _showUsageSheet.asStateFlow()

    private val _openSwarmSheetEvent = MutableStateFlow(false)
    val openSwarmSheetEvent: StateFlow<Boolean> = _openSwarmSheetEvent.asStateFlow()

    private val _prefillPromptEvent = MutableStateFlow<String?>(null)
    val prefillPromptEvent: StateFlow<String?> = _prefillPromptEvent.asStateFlow()

    private val _showDiffSheet = MutableStateFlow(false)
    val showDiffSheet: StateFlow<Boolean> = _showDiffSheet.asStateFlow()

    private val _codeSearchQuery = MutableStateFlow<String?>(null)
    val codeSearchQuery: StateFlow<String?> = _codeSearchQuery.asStateFlow()

    private val _showRenameDialog = MutableStateFlow(false)
    val showRenameDialog: StateFlow<Boolean> = _showRenameDialog.asStateFlow()

    private val _showEffortDialog = MutableStateFlow(false)
    val showEffortDialog: StateFlow<Boolean> = _showEffortDialog.asStateFlow()

    private val _conversationTitle = MutableStateFlow<String?>(null)
    val conversationTitle: StateFlow<String?> = _conversationTitle.asStateFlow()

    private val _transcriptWorkerName = MutableStateFlow<String?>(null)
    val transcriptWorkerName: StateFlow<String?> = _transcriptWorkerName.asStateFlow()

    private val _transcriptEntries = MutableStateFlow<List<SubagentTranscriptEntry>>(emptyList())
    val transcriptEntries: StateFlow<List<SubagentTranscriptEntry>> = _transcriptEntries.asStateFlow()

    private val _isLoadingTranscript = MutableStateFlow(false)
    val isLoadingTranscript: StateFlow<Boolean> = _isLoadingTranscript.asStateFlow()

    private val _pluginCommands = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val pluginCommands: StateFlow<List<Pair<String, String>>> = _pluginCommands.asStateFlow()

    private val _pendingMentions = MutableStateFlow<List<String>>(emptyList())
    val pendingMentions: StateFlow<List<String>> = _pendingMentions.asStateFlow()
    val pendingMention: StateFlow<String?> = _pendingMentions
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    enum class VoiceUiAction {
        OPEN_LIVE,
        START_DICTATION
    }

    private val _voiceUiActions = MutableSharedFlow<VoiceUiAction>(extraBufferCapacity = 8)
    val voiceUiActions: SharedFlow<VoiceUiAction> = _voiceUiActions.asSharedFlow()

    private val liveVoiceCoordinator = LiveVoiceCoordinator(
        context = application,
        streamManager = streamManager,
        appSettings = appSettings,
        onSendPrompt = { spokenPrompt -> sendMessage(spokenPrompt) }
    )
    val liveVoiceState: StateFlow<LiveVoiceUiState> = liveVoiceCoordinator.uiState
    val voiceAutoReadAloud: StateFlow<Boolean> = appSettings.voiceAutoReadAloud

    fun startLiveVoice() {
        if (appSettings.selectedEngine.value.isExternalCli) {
            streamManager.addSystemNotice(
                "Live Duplex Voice (/voice live) is only supported on the Antigravity engine. Use /voice dictate or /voice tts on.",
                isError = false
            )
            return
        }
        liveVoiceCoordinator.startLiveSession()
    }

    fun requestOpenLiveVoice() {
        if (appSettings.selectedEngine.value.isExternalCli) {
            streamManager.addSystemNotice(
                "Live Duplex Voice (/voice live) is only supported on the Antigravity engine. Use /voice dictate or /voice tts on.",
                isError = false
            )
            return
        }
        val current = liveVoiceState.value
        if (!current.isActive) {
            _voiceUiActions.tryEmit(VoiceUiAction.OPEN_LIVE)
        } else if (current.isMinimized) {
            liveVoiceCoordinator.setMinimized(false)
        }
    }

    fun minimizeLiveVoice() {
        liveVoiceCoordinator.setMinimized(true)
    }

    fun expandLiveVoice() {
        liveVoiceCoordinator.setMinimized(false)
    }

    fun stopLiveVoice() {
        liveVoiceCoordinator.stopLiveSession()
    }

    fun toggleLiveVoiceMute() {
        liveVoiceCoordinator.toggleMute()
    }

    fun interruptLiveVoice() {
        liveVoiceCoordinator.manualInterrupt()
    }

    fun selectLiveVoiceRoute(route: VoiceAudioRoute) {
        liveVoiceCoordinator.selectAudioRoute(route)
    }

    fun toggleLiveVoiceHandsFree() {
        liveVoiceCoordinator.toggleHandsFreeDuplex()
    }

    fun toggleLiveVoiceNarrateTools() {
        liveVoiceCoordinator.toggleNarrateToolSteps()
    }

    fun stopAutoReadSpeaking() {
        liveVoiceCoordinator.stopAutoReadSpeaking()
    }

    fun queuePendingMention(mention: String) {
        val trimmed = mention.trim()
        if (trimmed.isEmpty()) return
        _pendingMentions.update { it + trimmed }
    }

    fun consumeNextPendingMention(): String? {
        var next: String? = null
        _pendingMentions.update { current ->
            if (current.isEmpty()) {
                next = null
                current
            } else {
                next = current.first()
                current.drop(1)
            }
        }
        return next
    }

    fun consumePendingMention() {
        consumeNextPendingMention()
    }

    private var btwJob: Job? = null
    private var postTurnQuotaRefreshJob: Job? = null
    private var lastModeCycleMs: Long = 0L

    init {
        viewModelScope.launch {
            refreshPluginCommands()
        }
        viewModelScope.launch {
            appSettings.setupCompleted.collect { completed ->
                val agyaReady = withContext(Dispatchers.IO) { glibcManager.isEngineInstalled() }
                _isAgyaInstalled.value = agyaReady
                if (appSettings.selectedEngine.value.isExternalCli) {
                    _isOfflineMode.value = false
                    return@collect
                }
                val hasCreds = checkSavedCredentials()
                val hasActiveConv = !streamManager.conversationId.value.isNullOrBlank()
                _isOfflineMode.value = !hasCreds && !hasActiveConv
                if (completed && hasCreds && agyaReady) {
                    streamManager.ensureSessionStarted()
                    // Auto-refresh dynamic models when session starts
                    dynamicModelRepo.refreshModelsAndQuota()
                }
            }
        }
        viewModelScope.launch {
            appSettings.selectedEngine.collect { engine ->
                _isAgyaInstalled.value = withContext(Dispatchers.IO) { glibcManager.isEngineInstalled() }
                if (engine.isExternalCli) {
                    _isOfflineMode.value = false
                } else {
                    refreshAuthStatus()
                }
            }
        }

        viewModelScope.launch {
            var previousConvId: String? = null
            var hasCollected = false
            streamManager.conversationId.collect { convId ->
                btwJob?.cancel()
                btwJob = null
                _dismissedBtwIds.value = emptySet()
                val pendingTitle = _conversationTitle.value?.trim()
                if (!hasCollected) {
                    hasCollected = true
                    if (!convId.isNullOrBlank()) {
                        val saved = titlePrefs.getString(convId, null)
                        if (saved.isNullOrBlank() && !pendingTitle.isNullOrBlank()) {
                            titlePrefs.edit().putString(convId, pendingTitle).apply()
                            _conversationTitle.value = pendingTitle
                        } else {
                            _conversationTitle.value = saved
                        }
                    }
                } else if (previousConvId.isNullOrBlank() && !convId.isNullOrBlank()) {
                    if (!pendingTitle.isNullOrBlank()) {
                        titlePrefs.edit().putString(convId, pendingTitle).apply()
                        _conversationTitle.value = pendingTitle
                    } else {
                        _conversationTitle.value = titlePrefs.getString(convId, null)
                    }
                } else {
                    _conversationTitle.value = convId?.let { titlePrefs.getString(it, null) }
                }
                previousConvId = convId
                if (!convId.isNullOrBlank()) {
                    _isOfflineMode.value = false
                } else {
                    refreshAuthStatus()
                }
            }
        }

        viewModelScope.launch {
            var wasGenerating = streamManager.isGenerating.value
            streamManager.isGenerating.collect { generating ->
                if (generating) {
                    postTurnQuotaRefreshJob?.cancel()
                } else if (wasGenerating && !generating) {
                    postTurnQuotaRefreshJob?.cancel()
                    if (appSettings.selectedEngine.value == EngineType.AGY) {
                        postTurnQuotaRefreshJob = viewModelScope.launch {
                            delay(800L)
                            if (!streamManager.isGenerating.value && appSettings.selectedEngine.value == EngineType.AGY) {
                                dynamicModelRepo.refreshQuotaOnly(
                                    forceRefresh = false,
                                    isAgentRunning = false
                                )
                            }
                        }
                    }
                }
                wasGenerating = generating
            }
        }
    }

    private suspend fun checkSavedCredentials(): Boolean = withContext(Dispatchers.IO) {
        authManager.hasSavedCredentials(homeDir)
    }

    fun refreshModels() {
        viewModelScope.launch {
            when (appSettings.selectedEngine.value) {
                EngineType.OPENCODE -> openCodeModelRepo.refreshModels(forceRefresh = true)
                EngineType.CODEX -> Unit
                EngineType.AGY -> {
                    if (withContext(Dispatchers.IO) { glibcManager.isEngineInstalled() }) {
                        dynamicModelRepo.refreshModelsAndQuota(forceRefresh = true)
                    }
                }
            }
        }
    }

    fun refreshModelsForPicker() {
        viewModelScope.launch {
            if (appSettings.selectedEngine.value.isExternalCli) return@launch
            if (!withContext(Dispatchers.IO) { glibcManager.isEngineInstalled() }) return@launch
            dynamicModelRepo.refreshQuotaOnly(
                forceRefresh = false,
                isAgentRunning = isGenerating.value
            )
        }
    }

    fun refreshAuthStatus() {
        viewModelScope.launch {
            if (appSettings.selectedEngine.value.isExternalCli) {
                _isOfflineMode.value = false
                return@launch
            }
            val hasCreds = checkSavedCredentials()
            val hasActiveConv = !streamManager.conversationId.value.isNullOrBlank()
            _isOfflineMode.value = !hasCreds && !hasActiveConv
        }
    }

    fun selectEngine(engine: EngineType) {
        appSettings.setSelectedEngine(engine)
    }

    fun setOpenCodeModel(model: String) {
        appSettings.setOpenCodeModel(model)
    }

    fun refreshOpenCodeModels(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            openCodeModelRepo.refreshModels(forceRefresh = forceRefresh)
        }
    }

    fun setCodexModel(model: String) {
        appSettings.setCodexModel(model)
    }

    fun installCodex() {
        viewModelScope.launch { codexInstallManager.install() }
    }

    private fun isExternalCliInstalled(engine: EngineType): Boolean = when (engine) {
        EngineType.OPENCODE -> openCodeInstallManager.isInstalled()
        EngineType.CODEX -> codexInstallManager.isInstalled()
        EngineType.AGY -> glibcManager.isEngineInstalled()
    }

    /**
     * Gracefully restarts the active stream-json engine session (UX-001 recovery).
     */
    fun restartEngine() {
        if (_isRestartingEngine.value) return
        _isRestartingEngine.value = true
        viewModelScope.launch {
            try {
                streamManager.restartSession()
            } finally {
                _isRestartingEngine.value = false
            }
        }
    }

    fun setExecutionMode(mode: String) {
        appSettings.setExecutionMode(mode)
    }

    fun cycleExecutionMode() {
        val now = System.currentTimeMillis()
        if (now - lastModeCycleMs < 200L) return
        lastModeCycleMs = now
        val modes = listOf("", "accept-edits", "auto", "plan")
        val current = appSettings.executionMode.value
        val idx = modes.indexOf(current)
        val next = if (idx < 0) modes.first() else modes[(idx + 1) % modes.size]
        appSettings.setExecutionMode(next)
    }

    fun dismissContextSheet() {
        _showContextSheet.value = false
    }

    fun dismissUsageSheet() {
        _showUsageSheet.value = false
    }

    fun openUsageSheet() {
        _showUsageSheet.value = true
        viewModelScope.launch {
            if (!appSettings.selectedEngine.value.isExternalCli &&
                withContext(Dispatchers.IO) { glibcManager.isEngineInstalled() }
            ) {
                dynamicModelRepo.refreshModelsAndQuota(forceRefresh = false)
            }
        }
    }

    fun requestOpenSwarmSheet() {
        _openSwarmSheetEvent.value = true
    }

    fun consumeOpenSwarmSheet() {
        _openSwarmSheetEvent.value = false
    }

    fun requestPrefillPrompt(text: String) {
        _prefillPromptEvent.value = text
    }

    fun consumePrefillPrompt() {
        _prefillPromptEvent.value = null
    }

    fun dismissDiffSheet() {
        _showDiffSheet.value = false
    }

    fun dismissCodeSearchSheet() {
        _codeSearchQuery.value = null
    }

    fun dismissRenameDialog() {
        _showRenameDialog.value = false
    }

    fun dismissEffortDialog() {
        _showEffortDialog.value = false
    }

    fun renameCurrentConversation(newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        val convId = streamManager.conversationId.value
        if (!convId.isNullOrBlank()) {
            titlePrefs.edit().putString(convId, cleaned).apply()
        }
        _conversationTitle.value = cleaned
        _showRenameDialog.value = false
        streamManager.addSystemNotice("Conversation renamed to: $cleaned")
    }

    fun dismissBtw(id: String) {
        _dismissedBtwIds.update { it + id }
    }

    fun cancelQueuedPrompt(id: String) {
        streamManager.cancelQueuedPrompt(id)
    }

    fun clearQueuedPrompts() {
        streamManager.clearQueuedPrompts()
    }

    private var transcriptJob: Job? = null

    fun openSubagentTranscript(workerName: String, logUri: String) {
        transcriptJob?.cancel()
        _transcriptWorkerName.value = workerName
        _transcriptEntries.value = emptyList()
        _isLoadingTranscript.value = true
        transcriptJob = viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) {
                val file = SubagentTranscriptReader.resolveTranscriptFile(logUri, homeDir)
                SubagentTranscriptReader.readTranscriptEntries(file)
            }
            if (_transcriptWorkerName.value == workerName) {
                _transcriptEntries.value = entries
                _isLoadingTranscript.value = false
            }
        }
    }

    fun dismissSubagentTranscript() {
        transcriptJob?.cancel()
        transcriptJob = null
        _transcriptWorkerName.value = null
        _transcriptEntries.value = emptyList()
        _isLoadingTranscript.value = false
    }

    fun sendArtifactProceed(artifact: ArtifactItem) {
        viewModelScope.launch {
            runCatching {
                streamManager.sendInteractiveResponse("Proceed").getOrThrow()
            }.onSuccess {
                streamManager.markArtifactReviewed(artifact.path, true)
            }.onFailure { error ->
                streamManager.addSystemNotice(
                    "Failed to send Proceed response: ${error.message ?: "unknown error"}",
                    isError = true
                )
            }
        }
    }

    fun refreshPluginCommands() {
        viewModelScope.launch(Dispatchers.IO) {
            val discovered = linkedMapOf<String, String>()

            // 1. Scan ~/.gemini/config/plugins, ~/.gemini/plugins, and <activeWorkspace>/.agents/plugins
            val pluginRoots = buildList {
                add(File(homeDir, ".gemini/config/plugins"))
                add(File(homeDir, ".gemini/plugins"))
                val ws = appSettings.activeWorkspace.value
                if (ws.isNotBlank()) {
                    add(File(ws, ".agents/plugins"))
                }
            }
            for (pluginsRoot in pluginRoots) {
                if (!pluginsRoot.isDirectory) continue
                pluginsRoot.listFiles()?.filter { it.isDirectory }?.forEach { pluginDir ->
                    val pluginName = pluginDir.name.trim()
                    if (pluginName.isBlank() || pluginName.startsWith(".")) return@forEach
                    val commandsDir = File(pluginDir, "commands")
                    if (commandsDir.isDirectory) {
                        commandsDir.listFiles()
                            ?.filter { it.isFile && it.extension.equals("md", ignoreCase = true) }
                            ?.forEach { cmdFile ->
                                val cmdName = cmdFile.nameWithoutExtension.trim()
                                if (cmdName.isNotBlank()) {
                                    val fullCmd = "/$pluginName:$cmdName"
                                    val desc = extractCommandDescription(cmdFile)
                                        .ifBlank { "Plugin command ($pluginName)" }
                                    discovered.putIfAbsent(fullCmd, desc)
                                }
                            }
                    }
                }
            }

            // 2. Query `agy plugin list --json` only when setup is completed and Antigravity engine is installed
            if (appSettings.setupCompleted.value &&
                !appSettings.selectedEngine.value.isExternalCli &&
                glibcManager.isEngineInstalled()
            ) {
                runCatching {
                    processManager.executeWithTimeout(15_000L, "plugin", "list", "--json")
                }.onSuccess { result ->
                    if (result.exitCode == 0 && result.stdout.isNotBlank()) {
                        val plugins = com.androidworkspace.ui.settings.parsePluginListJson(result.stdout)
                        plugins.filter { it.enabled }.forEach { plugin ->
                            val prefix = "/${plugin.name}:"
                            if (discovered.keys.none { it.startsWith(prefix) }) {
                                val desc = plugin.description.ifBlank { "Installed plugin (${plugin.name})" }
                                discovered.putIfAbsent("/${plugin.name}:help", desc)
                            }
                        }
                    }
                }
            }

            // 3. Scan global and workspace skills so bundled Antigravity Web skills autocomplete via `/`
            val skillRoots = buildList {
                add(File(homeDir, ".agents/skills"))
                add(File(homeDir, ".gemini/config/skills"))
                val ws = appSettings.activeWorkspace.value
                if (ws.isNotBlank()) {
                    add(File(ws, ".agents/skills"))
                }
            }
            for (skillsRoot in skillRoots) {
                if (!skillsRoot.isDirectory) continue
                skillsRoot.listFiles()?.sortedBy { it.name }?.forEach { skillDir ->
                    if (!skillDir.isDirectory || skillDir.name.startsWith(".")) return@forEach
                    val skillFile = File(skillDir, "SKILL.md")
                    if (!skillFile.isFile) return@forEach
                    val meta = extractSkillMetadata(skillFile, skillDir.name)
                    val safeName = meta.first.trim()
                    if (safeName.isNotBlank() && safeName.none { it.isWhitespace() || it == '/' }) {
                        val desc = meta.second.ifBlank { "Skill ($safeName)" }
                        discovered.putIfAbsent("/$safeName", desc)
                    }
                }
            }

            _pluginCommands.value = discovered.entries.map { it.key to it.value }
        }
    }

    private fun extractSkillMetadata(file: File, fallbackName: String): Pair<String, String> {
        return runCatching {
            val lines = file.readLines().take(40)
            if (lines.firstOrNull()?.trim() != "---") {
                return@runCatching fallbackName to extractCommandDescription(file)
            }
            var name = fallbackName
            var description = ""
            var i = 1
            while (i < lines.size) {
                val raw = lines[i]
                val trimmed = raw.trim()
                if (trimmed == "---") break
                when {
                    trimmed.startsWith("name:", ignoreCase = true) -> {
                        val value = trimmed.substringAfter(":").trim().trim('"', '\'')
                        if (value.isNotBlank()) name = value
                    }
                    trimmed.startsWith("description:", ignoreCase = true) -> {
                        val inline = trimmed.substringAfter(":").trim()
                        if (inline == ">" || inline == ">-" || inline == "|" || inline == "|-") {
                            val parts = mutableListOf<String>()
                            var j = i + 1
                            while (j < lines.size) {
                                val nextRaw = lines[j]
                                val nextTrimmed = nextRaw.trim()
                                if (nextTrimmed == "---") break
                                if (nextRaw.isNotEmpty() && !nextRaw[0].isWhitespace()) break
                                if (nextTrimmed.isNotEmpty()) parts.add(nextTrimmed)
                                j++
                            }
                            description = parts.joinToString(" ")
                            i = j - 1
                        } else {
                            description = inline.trim('"', '\'')
                        }
                    }
                }
                i++
            }
            name to description
        }.getOrDefault(fallbackName to "")
    }

    private fun extractCommandDescription(file: File): String {
        return runCatching {
            val lines = file.readLines().take(20)
            var inFrontmatter = false
            for ((index, rawLine) in lines.withIndex()) {
                val line = rawLine.trim()
                if (index == 0 && line == "---") {
                    inFrontmatter = true
                    continue
                }
                if (inFrontmatter) {
                    if (line == "---") {
                        inFrontmatter = false
                        continue
                    }
                    if (line.startsWith("description:", ignoreCase = true)) {
                        return@runCatching line.substringAfter(":").trim().trim('"', '\'')
                    }
                } else if (line.isNotBlank() && !line.startsWith("#")) {
                    return@runCatching line
                }
            }
            ""
        }.getOrDefault("")
    }

    fun sendInteractiveResponse(response: String) {
        viewModelScope.launch {
            runCatching {
                streamManager.sendInteractiveResponse(response).getOrThrow()
            }.onFailure { error ->
                streamManager.addSystemNotice(
                    "Failed to send interactive response: ${error.message ?: "unknown error"}",
                    isError = true
                )
            }
        }
    }

    fun sendMessage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return

        // Intercept slash commands locally rather than sending them as raw prompts to the LLM (AUD-016)
        if (trimmed.startsWith("/")) {
            handleSlashCommand(trimmed)
            return
        }

        if (isGenerating.value) {
            val accepted = streamManager.enqueueOrSendPrompt(
                text = trimmed,
                mode = appSettings.queuedMessagesMode.value
            )
            if (!accepted) {
                streamManager.addSystemNotice(
                    "Prompt queue is full (max 10). Wait for a turn to finish or clear queued prompts.",
                    isError = true
                )
            }
            return
        }

        forwardToEngine(trimmed)
    }

    fun sendComposerMessage(
        text: String,
        attachedImagePaths: List<String> = emptyList(),
        attachedAudioPath: String? = null
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachedImagePaths.isEmpty() && attachedAudioPath == null) return

        if (trimmed.startsWith("/") && attachedImagePaths.isEmpty() && attachedAudioPath == null) {
            handleSlashCommand(trimmed)
            return
        }

        if (isGenerating.value) {
            val accepted = streamManager.enqueueOrSendPrompt(
                text = trimmed,
                attachedImagePaths = attachedImagePaths,
                attachedAudioPath = attachedAudioPath,
                mode = appSettings.queuedMessagesMode.value
            )
            if (!accepted) {
                streamManager.addSystemNotice(
                    "Prompt queue is full (max 10). Wait for a turn to finish or clear queued prompts.",
                    isError = true
                )
            }
            return
        }

        val effectivePrompt = if (attachedImagePaths.isNotEmpty()) {
            val tags = attachedImagePaths.joinToString("\n") { "![Attached Image]($it)" }
            if (trimmed.isNotEmpty()) "$tags\n$trimmed" else tags
        } else {
            trimmed
        }
        if (!attachedAudioPath.isNullOrBlank()) {
            sendVoiceNote(File(attachedAudioPath), durationSeconds = 0, userPrompt = effectivePrompt)
            return
        }
        forwardToEngine(effectivePrompt)
    }

    fun executeTodoPrompt(todoId: String, todoTitle: String, prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return

        if (isGenerating.value) {
            val accepted = streamManager.enqueueOrSendPrompt(
                text = trimmed,
                mode = appSettings.queuedMessagesMode.value,
                linkedTodoId = todoId,
                linkedTodoTitle = todoTitle
            )
            if (!accepted) {
                streamManager.addSystemNotice(
                    "Prompt queue is full (max 10). Wait for a turn to finish or clear queued prompts.",
                    isError = true
                )
            }
            return
        }

        forwardToEngine(trimmed, linkedTodoId = todoId, linkedTodoTitle = todoTitle)
    }

    private fun forwardToEngine(
        prompt: String,
        linkedTodoId: String? = null,
        linkedTodoTitle: String? = null
    ) {
        viewModelScope.launch {
            val currentEngine = appSettings.selectedEngine.value
            if (currentEngine.isExternalCli) {
                _isOfflineMode.value = false
                val installed = withContext(Dispatchers.IO) { isExternalCliInstalled(currentEngine) }
                if (!installed) {
                    streamManager.addMessage(ChatMessage.User(content = prompt))
                    streamManager.addSystemNotice(
                        "${currentEngine.displayName} is not installed. Tap the Aw logo in Chat to install ${currentEngine.displayName}.",
                        isError = true
                    )
                    liveVoiceCoordinator.notifyExternalTurnError("${currentEngine.displayName} is not installed. Tap the Aw logo in Chat to install it first.")
                    return@launch
                }
                streamManager.sendUserPrompt(prompt, linkedTodoId = linkedTodoId, linkedTodoTitle = linkedTodoTitle)
                return@launch
            }

            // If in offline mode, do not spawn engine blindly
            val hasCreds = checkSavedCredentials()
            val hasActiveConv = !streamManager.conversationId.value.isNullOrBlank()
            if (!hasCreds && !hasActiveConv) {
                _isOfflineMode.value = true
                streamManager.addMessage(ChatMessage.User(content = prompt))
                streamManager.addSystemNotice("Offline Mode: Sign-in is required to prompt cloud models. Type /login to authenticate with Google.")
                liveVoiceCoordinator.notifyExternalTurnError("Sign-in required to prompt AI models. Close Live Voice and tap Sign In.")
                return@launch
            }

            _isOfflineMode.value = false
            streamManager.sendUserPrompt(prompt, linkedTodoId = linkedTodoId, linkedTodoTitle = linkedTodoTitle)
        }
    }

    fun steerSwarmAgent(agentName: String, instruction: String) {
        val trimmedInstruction = instruction.trim()
        if (trimmedInstruction.isEmpty()) return
        dispatchSwarmControl(agentName, "/swarm send \"$agentName\" $trimmedInstruction")
    }

    fun cancelSwarmAgent(agentName: String) {
        dispatchSwarmControl(agentName, "/swarm kill \"$agentName\"")
    }

    private fun dispatchSwarmControl(agentName: String, prompt: String) {
        if (agentName.isBlank()) return
        if (appSettings.selectedEngine.value.isExternalCli) {
            streamManager.addSystemNotice(
                "/swarm controls are only supported with the Antigravity engine.",
                isError = true
            )
            return
        }
        if (isGenerating.value) {
            streamManager.addSystemNotice(
                "Engine is currently generating a response. Wait for the current turn to finish before managing \"$agentName\".",
                isError = true
            )
            return
        }

        viewModelScope.launch {
            val hasCreds = checkSavedCredentials()
            val hasActiveConv = !streamManager.conversationId.value.isNullOrBlank()
            if (!hasCreds && !hasActiveConv) {
                _isOfflineMode.value = true
                streamManager.addSystemNotice(
                    "Offline Mode: Sign-in is required to manage swarm agents. Type /login to authenticate with Google.",
                    isError = true
                )
                return@launch
            }

            val worker = swarmSession.value.workers.firstOrNull {
                it.name.equals(agentName, ignoreCase = true)
            }
            if (worker != null && worker.isSubagent) {
                streamManager.addSystemNotice(
                    "Worker \"$agentName\" was launched via invoke_subagent and is not a native /swarm roster member.",
                    isError = true
                )
                return@launch
            }

            sendMessage(prompt)
        }
    }

    fun sendVoiceNote(audioFile: File, durationSeconds: Int, userPrompt: String = "") {
        val m = durationSeconds / 60
        val s = durationSeconds % 60
        val durationFormatted = String.format(java.util.Locale.US, "%d:%02d", m, s)
        val placeholder = if (userPrompt.isNotBlank()) {
            "[Voice Note • $durationFormatted]\n$userPrompt"
        } else {
            "[Voice Note • $durationFormatted]"
        }

        viewModelScope.launch {
            val currentEngine = appSettings.selectedEngine.value
            if (currentEngine.isExternalCli) {
                _isOfflineMode.value = false
                val installed = withContext(Dispatchers.IO) { isExternalCliInstalled(currentEngine) }
                if (!installed) {
                    streamManager.addMessage(ChatMessage.User(content = placeholder))
                    streamManager.addSystemNotice(
                        "${currentEngine.displayName} is not installed. Tap the Aw logo in Chat to install ${currentEngine.displayName}.",
                        isError = true
                    )
                    return@launch
                }
                streamManager.sendVoicePrompt(audioFile, placeholder, userPrompt)
                return@launch
            }

            val hasCreds = checkSavedCredentials()
            val hasActiveConv = !streamManager.conversationId.value.isNullOrBlank()
            if (!hasCreds && !hasActiveConv) {
                _isOfflineMode.value = true
                streamManager.addMessage(ChatMessage.User(content = placeholder))
                streamManager.addSystemNotice("Offline Mode: Sign-in is required to prompt cloud models. Type /login to authenticate with Google.")
                return@launch
            }

            _isOfflineMode.value = false
            streamManager.sendVoicePrompt(audioFile, placeholder, userPrompt)
        }
    }

    private fun handleSlashCommand(command: String) {
        val parsed = ChatSlashCommandParser.parse(command) ?: return
        when (parsed) {
            is SlashCommand.ClearOrReset -> {
                if (_isSwitchingConversation.value) return
                _isSwitchingConversation.value = true
                viewModelScope.launch {
                    try {
                        _conversationTitle.value = null
                        streamManager.resetConversationSession()
                        streamManager.addSystemNotice("Chat transcript cleared and engine session reset.")
                    } finally {
                        _isSwitchingConversation.value = false
                    }
                }
            }

            is SlashCommand.Help -> {
                streamManager.addSystemNotice(
                    "Available Slash Commands:\n" +
                    "• /clear or /reset — Reset session and clear chat history\n" +
                    "• /model [name] [prompt] — Switch model or run a one-shot prompt\n" +
                    "• /effort [level] — Set or pick reasoning effort level\n" +
                    "• /diff — Inspect uncommitted git & agent file diffs\n" +
                    "• /codesearch <query> — Search workspace code (/cs, /search)\n" +
                    "• /copy [n|btw] — Copy latest agent or /btw response to clipboard\n" +
                    "• /rename [title] — Rename current conversation\n" +
                    "• /btw <question> — Ask a non-blocking side question\n" +
                    "• /status — Show current model, workspace, and engine status\n" +
                    "• /cost — View token usage statistics for this session\n" +
                    "• /compact — Summarize conversation to compact context\n" +
                    "• /boost — Set reasoning effort to maximum\n" +
                    "• /thinking [on|off] — Toggle live model thinking streaming in transcript\n" +
                    "• /voice [live|dictate|tts on|tts off|off] — Launch Live Duplex Voice, dictation, or read-aloud TTS\n" +
                    "• /terminal [cmd] — Execute interactive shell command\n" +
                    "• /teamwork [task] — Coordinate multi-agent teamwork swarm\n" +
                    "• /goal [milestone] — Define objective and target milestones\n" +
                    "• /plan [arch] — Generate execution plan and architecture\n" +
                    "• /schedule [cron] — Manage background cron or one-shot jobs\n" +
                    "• /browser [query] — Launch headless browser search and scrape\n" +
                    "• /grill-me — Interactive interview to align on design decisions\n" +
                    "• /learn — Persist corrections and setup to GEMINI.md\n" +
                    "• /workflow [script] — Run dynamic subagent orchestration workflow\n" +
                    "• /swarm [task] — Collaborate with parallel native agent swarm\n" +
                    (if (appSettings.selectedEngine.value.isExternalCli) {
                        "• /login — Configure ${appSettings.selectedEngine.value.displayName} provider credentials\n"
                    } else {
                        "• /login — Start Google sign-in session\n"
                    }) +
                    "• /logout — Revoke authentication and sign out\n" +
                    "• /help — Show this help message"
                )
            }

            is SlashCommand.Status -> {
                viewModelScope.launch {
                    val activeEngine = appSettings.selectedEngine.value
                    if (activeEngine.isExternalCli) {
                        val installed = withContext(Dispatchers.IO) { isExternalCliInstalled(activeEngine) }
                        val cliVersion = withContext(Dispatchers.IO) {
                            when (activeEngine) {
                                EngineType.OPENCODE -> openCodeInstallManager.getInstalledVersion()
                                EngineType.CODEX -> codexInstallManager.getInstalledVersion()
                                EngineType.AGY -> null
                            }
                        } ?: "not installed"
                        val cliModel = appSettings.modelForEngine(activeEngine).ifBlank { "default (${activeEngine.displayName} config)" }
                        val ws = appSettings.activeWorkspace.value
                        val sessionId = streamManager.conversationId.value ?: "none"
                        streamManager.addSystemNotice(
                            "Session Status:\n" +
                            "• Engine: ${activeEngine.displayName} ($cliVersion)\n" +
                            "• Install Status: ${if (installed) "Installed" else "Not Installed"}\n" +
                            "• Active Model: $cliModel\n" +
                            "• Session ID: $sessionId\n" +
                            "• Workspace: $ws"
                        )
                        return@launch
                    }
                    val model = appSettings.selectedModel.value
                    val effort = appSettings.reasoningEffort.value
                    val perm = appSettings.permissionMode.value
                    val ws = appSettings.activeWorkspace.value
                    val engine = appSettings.cachedEngineVersion.value
                    val authStatus = if (checkSavedCredentials()) "Authenticated" else "Offline / Not Signed In"
                    streamManager.addSystemNotice(
                        "Session Status:\n" +
                        "• Engine: Antigravity CLI v$engine\n" +
                        "• Auth Status: $authStatus\n" +
                        "• Active Model: $model\n" +
                        "• Reasoning Effort: $effort\n" +
                        "• Permission Mode: $perm\n" +
                        "• Workspace: $ws"
                    )
                }
            }

            is SlashCommand.Model -> {
                val rawArg = parsed.modelId.trim()
                val activeEngine = appSettings.selectedEngine.value
                if (activeEngine.isExternalCli) {
                    if (rawArg.isEmpty()) {
                        val current = appSettings.modelForEngine(activeEngine).ifBlank { "default (${activeEngine.displayName} config)" }
                        streamManager.addSystemNotice("Current ${activeEngine.displayName} model: $current")
                    } else {
                        val parts = rawArg.split(Regex("""\s+"""), limit = 2)
                        val modelSlug = parts[0]
                        val oneShotPrompt = parts.getOrNull(1)?.trim().orEmpty()
                        if (oneShotPrompt.isNotEmpty()) {
                            viewModelScope.launch {
                                val installed = withContext(Dispatchers.IO) { isExternalCliInstalled(activeEngine) }
                                if (!installed) {
                                    streamManager.addSystemNotice(
                                        "${activeEngine.displayName} is not installed. Tap the Aw logo in Chat to install it.",
                                        isError = true
                                    )
                                    return@launch
                                }
                                streamManager.runOneShotModelPrompt(modelSlug, oneShotPrompt)
                            }
                        } else {
                            when (activeEngine) {
                                EngineType.OPENCODE -> appSettings.setOpenCodeModel(modelSlug)
                                EngineType.CODEX -> appSettings.setCodexModel(modelSlug)
                                EngineType.AGY -> Unit
                            }
                            streamManager.addSystemNotice("Active ${activeEngine.displayName} model switched to: $modelSlug")
                        }
                    }
                    return
                }
                if (rawArg.isEmpty()) {
                    streamManager.addSystemNotice("Current model: ${appSettings.selectedModel.value}")
                } else {
                    val parts = rawArg.split(Regex("""\s+"""), limit = 2)
                    val modelSlug = parts[0]
                    val oneShotPrompt = parts.getOrNull(1)?.trim().orEmpty()
                    if (oneShotPrompt.isNotEmpty()) {
                        viewModelScope.launch {
                            val hasCreds = checkSavedCredentials()
                            val hasActiveConv = !streamManager.conversationId.value.isNullOrBlank()
                            if (!hasCreds && !hasActiveConv) {
                                _isOfflineMode.value = true
                                streamManager.addSystemNotice(
                                    "Offline Mode: Sign-in is required to run one-shot model prompts. Type /login to authenticate with Google.",
                                    isError = true
                                )
                                return@launch
                            }
                            streamManager.runOneShotModelPrompt(modelSlug, oneShotPrompt)
                        }
                    } else {
                        appSettings.setModel(modelSlug)
                        streamManager.addSystemNotice("Active model switched to: $modelSlug")
                    }
                }
            }

            is SlashCommand.Cost -> {
                val usage = streamManager.recalculateSessionTokenUsage()
                streamManager.addSystemNotice(
                    "Session Token Usage:\n" +
                    "• Input Tokens: ${usage.inputTokens}\n" +
                    "• Output Tokens: ${usage.outputTokens}\n" +
                    "• Thinking Tokens: ${usage.thinkingTokens}\n" +
                    "• Total Tokens: ${usage.totalTokens}"
                )
            }

            is SlashCommand.Compact -> {
                val parts = command.trim().split(Regex("""\s+"""), limit = 2)
                val extraPrompt = if (parts.size > 1) parts[1].trim() else ""
                val prompt = if (extraPrompt.isNotEmpty()) {
                    "Please summarize the conversation so far to compact our context. Note: $extraPrompt"
                } else {
                    "Please summarize the conversation so far to compact our context."
                }
                forwardToEngine(prompt)
            }

            is SlashCommand.Boost -> {
                if (selectedEngine.value.isExternalCli) {
                    streamManager.addSystemNotice(
                        "Boost mode (/boost) applies to the Antigravity engine. ${selectedEngine.value.displayName} reasoning settings are configured via its provider/model config."
                    )
                    return
                }
                val arg = command.trim().split(Regex("\\s+"), limit = 2).getOrNull(1)?.trim().orEmpty()
                val effortLevels = setOf("low", "medium", "high", "xhigh", "max")
                if (arg.lowercase() in effortLevels) {
                    val level = arg.lowercase()
                    appSettings.setReasoningEffort(level)
                    streamManager.addSystemNotice("Reasoning effort set to $level.")
                } else {
                    appSettings.setReasoningEffort("max")
                    if (arg.isNotBlank()) {
                        forwardToEngine(command)
                    } else {
                        streamManager.addSystemNotice("Reasoning effort boosted to maximum (max).")
                    }
                }
            }

            is SlashCommand.Context -> {
                _showContextSheet.value = true
                val latest = latestTurnTokenUsage.value
                val session = sessionTokenUsage.value
                streamManager.addSystemNotice(
                    "Context: ${latest.inputTokens} turn input tokens • ${session.totalTokens} session total tokens."
                )
            }

            is SlashCommand.Usage -> {
                val activeEngine = appSettings.selectedEngine.value
                if (activeEngine.isExternalCli) {
                    val usage = streamManager.recalculateSessionTokenUsage()
                    streamManager.addSystemNotice(
                        "${activeEngine.displayName} Session Usage:\n" +
                        "• Input Tokens: ${usage.inputTokens}\n" +
                        "• Output Tokens: ${usage.outputTokens}\n" +
                        "• Reasoning Tokens: ${usage.thinkingTokens}\n" +
                        "• Total Tokens: ${usage.totalTokens}\n" +
                        "Provider quota is managed in your ${activeEngine.displayName} provider console."
                    )
                    return
                }
                _showUsageSheet.value = true
                viewModelScope.launch {
                    val hasCreds = checkSavedCredentials()
                    val unauthenticated = !appSettings.setupCompleted.value || !hasCreds
                    if (unauthenticated && quotaInfo.value.groups.isEmpty()) {
                        _isOfflineMode.value = true
                        streamManager.addSystemNotice(
                            "Offline / Unauthenticated: Sign in with /login to view live usage & quota.",
                            isError = true
                        )
                    } else {
                        dynamicModelRepo.refreshModelsAndQuota(forceRefresh = true)
                    }
                }
            }

            is SlashCommand.Btw -> {
                val question = parsed.question.trim()
                if (question.isBlank()) {
                    streamManager.addSystemNotice("Usage: /btw <side question>")
                } else {
                    btwJob?.cancel()
                    val targetConvId = streamManager.conversationId.value
                    val activeEngine = appSettings.selectedEngine.value
                    btwJob = viewModelScope.launch {
                        if (activeEngine.isExternalCli) {
                            _isOfflineMode.value = false
                            val installed = withContext(Dispatchers.IO) { isExternalCliInstalled(activeEngine) }
                            if (!installed) {
                                streamManager.addSystemNotice(
                                    "${activeEngine.displayName} is not installed. Tap the Aw logo in Chat to install it.",
                                    isError = true
                                )
                                return@launch
                            }
                        } else {
                            refreshAuthStatus()
                            val hasCreds = checkSavedCredentials()
                            val hasActiveConv = !targetConvId.isNullOrBlank()
                            if (!hasCreds && !hasActiveConv) {
                                _isOfflineMode.value = true
                                streamManager.addSystemNotice(
                                    "Offline Mode: Sign-in is required to ask /btw questions. Type /login to authenticate with Google.",
                                    isError = true
                                )
                                return@launch
                            }
                        }

                        val btwId = UUID.randomUUID().toString()
                        streamManager.addMessage(
                            ChatMessage.Btw(
                                id = btwId,
                                question = question,
                                isLoading = true
                            )
                        )

                        val workingDir = File(appSettings.activeWorkspace.value).let { dir ->
                            if (dir.exists() && dir.isDirectory) dir else homeDir
                        }

                        withContext(Dispatchers.IO) {
                            try {
                                val output: String
                                val isErr: Boolean
                                if (activeEngine.isExternalCli) {
                                    val cliModel = appSettings.modelForEngine(activeEngine)
                                    val resPair: Pair<String, Boolean> = when (activeEngine) {
                                        EngineType.OPENCODE -> {
                                            val result = OpenCodeStreamAdapter(getApplication()).runOneShot(
                                                prompt = question,
                                                model = cliModel,
                                                workingDir = workingDir.absolutePath
                                            )
                                            result.getOrElse { err ->
                                                err.message?.takeIf { it.isNotBlank() } ?: "OpenCode request failed."
                                            } to result.isFailure
                                        }
                                        EngineType.CODEX -> {
                                            val out = CodexStreamAdapter(getApplication()).runOneShot(
                                                prompt = question,
                                                model = cliModel,
                                                workingDir = workingDir.absolutePath
                                            )
                                            out to out.startsWith("Codex error:")
                                        }
                                        EngineType.AGY -> "" to false
                                    }
                                    if (streamManager.conversationId.value != targetConvId) {
                                        return@withContext
                                    }
                                    output = resPair.first
                                    isErr = resPair.second
                                } else {
                                    val result = processManager.runPrintPrompt(
                                        prompt = question,
                                        model = appSettings.selectedModel.value,
                                        conversationId = targetConvId,
                                        workingDir = workingDir,
                                        timeoutMs = 60_000L
                                    )
                                    if (streamManager.conversationId.value != targetConvId) {
                                        return@withContext
                                    }
                                    output = result.stdout.trim().ifBlank { result.stderr.trim() }
                                    isErr = result.exitCode != 0
                                }
                                streamManager.updateMessageById(btwId) { msg ->
                                    if (msg is ChatMessage.Btw) {
                                        msg.copy(
                                            answer = output.ifBlank { "No response received." },
                                            isLoading = false,
                                            isError = isErr
                                        )
                                    } else {
                                        msg
                                    }
                                }
                            } catch (e: CancellationException) {
                                streamManager.updateMessageById(btwId) { msg ->
                                    if (msg is ChatMessage.Btw && msg.isLoading) {
                                        msg.copy(
                                            answer = "Request cancelled.",
                                            isLoading = false,
                                            isError = true
                                        )
                                    } else {
                                        msg
                                    }
                                }
                                throw e
                            } catch (error: Exception) {
                                if (streamManager.conversationId.value == targetConvId) {
                                    streamManager.updateMessageById(btwId) { msg ->
                                        if (msg is ChatMessage.Btw) {
                                            msg.copy(
                                                answer = "Failed: ${error.message ?: "unknown error"}",
                                                isLoading = false,
                                                isError = true
                                            )
                                        } else {
                                            msg
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is SlashCommand.Diff -> {
                _showDiffSheet.value = true
            }

            is SlashCommand.CodeSearch -> {
                _codeSearchQuery.value = parsed.query
            }

            is SlashCommand.Effort -> {
                if (selectedEngine.value.isExternalCli) {
                    streamManager.addSystemNotice(
                        "Reasoning effort (/effort) applies to the Antigravity engine. ${selectedEngine.value.displayName} model reasoning is configured in its provider/model config."
                    )
                    return
                }
                val active = appSettings.selectedModel.value
                val supported = DynamicModelRepository.supportedEffortTiers(active)
                if (supported.isEmpty()) {
                    streamManager.addSystemNotice(
                        "Model \"$active\" does not support configurable reasoning effort tiers.",
                        isError = true
                    )
                } else {
                    val requested = parsed.level.trim().lowercase()
                    if (requested.isEmpty()) {
                        _showEffortDialog.value = true
                    } else if (requested in supported) {
                        appSettings.setReasoningEffort(requested)
                        streamManager.addSystemNotice("Reasoning effort set to $requested.")
                    } else {
                        streamManager.addSystemNotice(
                            "Unsupported effort \"$requested\" for $active. Supported: ${supported.joinToString(", ")}",
                            isError = true
                        )
                    }
                }
            }

            is SlashCommand.Copy -> {
                copyResponseToClipboard(parsed.target)
            }

            is SlashCommand.Rename -> {
                val newTitle = parsed.newTitle.trim()
                if (newTitle.isEmpty()) {
                    _showRenameDialog.value = true
                } else {
                    renameCurrentConversation(newTitle)
                }
            }

            is SlashCommand.Login -> {
                triggerAuthOrLogin()
            }

            is SlashCommand.Logout -> {
                logout { success ->
                    if (success) {
                        _isOfflineMode.value = true
                        streamManager.addSystemNotice("You have signed out. OAuth credentials revoked.")
                    } else {
                        streamManager.addSystemNotice("Could not revoke credentials.")
                    }
                }
            }

            is SlashCommand.Voice -> {
                val mode = parsed.mode.trim().lowercase()
                com.androidworkspace.service.ChatLogger.getInstance(getApplication()).logVoice("SLASH_CMD", "/voice $mode")
                when {
                    mode.isEmpty() || mode == "live" -> {
                        if (appSettings.selectedEngine.value.isExternalCli) {
                            streamManager.addSystemNotice(
                                "Live Duplex Voice (/voice live) is only supported on the Antigravity engine. Use /voice dictate or /voice tts on."
                            )
                        } else {
                            _voiceUiActions.tryEmit(VoiceUiAction.OPEN_LIVE)
                        }
                    }
                    mode == "duplex" || mode.startsWith("duplex ") -> {
                        if (appSettings.selectedEngine.value.isExternalCli) {
                            streamManager.addSystemNotice(
                                "Live Voice duplex is only supported on the Antigravity engine."
                            )
                            return
                        }
                        val sub = mode.removePrefix("duplex").trim()
                        val next = when (sub) {
                            "on", "true", "1" -> true
                            "off", "false", "0" -> false
                            "" -> !liveVoiceState.value.handsFreeDuplex
                            else -> {
                                streamManager.addSystemNotice(
                                    "Usage: /voice duplex [on|off]",
                                    isError = true
                                )
                                return
                            }
                        }
                        if (liveVoiceState.value.handsFreeDuplex != next) {
                            toggleLiveVoiceHandsFree()
                        }
                        streamManager.addSystemNotice(
                            "Live Voice duplex ${if (next) "enabled" else "disabled"}."
                        )
                    }
                    mode == "dictate" -> {
                        if (liveVoiceState.value.isActive) {
                            streamManager.addSystemNotice(
                                "Stop Live Voice before starting dictation.",
                                isError = true
                            )
                        } else {
                            _voiceUiActions.tryEmit(VoiceUiAction.START_DICTATION)
                        }
                    }
                    mode == "off" || mode == "stop" -> {
                        val wasLive = liveVoiceState.value.isActive
                        stopLiveVoice()
                        stopAutoReadSpeaking()
                        if (wasLive) {
                            streamManager.addSystemNotice("Live Voice session ended.")
                        } else {
                            streamManager.addSystemNotice("Voice playback stopped.")
                        }
                    }
                    mode == "tts" || mode.startsWith("tts ") -> {
                        val sub = mode.removePrefix("tts").trim()
                        val next = when (sub) {
                            "on", "true", "1" -> true
                            "off", "false", "0" -> false
                            "" -> !appSettings.voiceAutoReadAloud.value
                            else -> {
                                streamManager.addSystemNotice(
                                    "Usage: /voice [live|dictate|tts on|tts off|off]",
                                    isError = true
                                )
                                return
                            }
                        }
                        appSettings.setVoiceAutoReadAloud(next)
                        if (!next) {
                            stopAutoReadSpeaking()
                        }
                        streamManager.addSystemNotice(
                            "Auto Read-Aloud TTS ${if (next) "enabled" else "disabled"}."
                        )
                    }
                    else -> {
                        streamManager.addSystemNotice(
                            "Unknown /voice mode \"$mode\". Use: /voice [live|dictate|tts on|tts off|off]",
                            isError = true
                        )
                    }
                }
            }

            is SlashCommand.Terminal -> {
                if (parsed.command.isNotBlank()) {
                    forwardToEngine(command)
                } else {
                    streamManager.addSystemNotice(
                        "Terminal:\n" +
                        "Execute shell commands via '/terminal <command>' or tap the terminal button in the top bar to open the interactive terminal."
                    )
                }
            }

            is SlashCommand.Thinking -> {
                val mode = parsed.mode.lowercase().trim()
                when (mode) {
                    "on", "true", "1" -> {
                        appSettings.setShowThinking(true)
                        streamManager.addSystemNotice("Live thinking display enabled (showThinking: on).")
                    }
                    "off", "false", "0" -> {
                        appSettings.setShowThinking(false)
                        streamManager.addSystemNotice("Live thinking display disabled (showThinking: off).")
                    }
                    else -> {
                        val toggled = !appSettings.showThinking.value
                        appSettings.setShowThinking(toggled)
                        streamManager.addSystemNotice("Live thinking display toggled to: ${if (toggled) "on" else "off"}.")
                    }
                }
            }

            is SlashCommand.Teamwork,
            is SlashCommand.Goal,
            is SlashCommand.Plan,
            is SlashCommand.Schedule,
            is SlashCommand.Browser,
            is SlashCommand.GrillMe,
            is SlashCommand.Learn,
            is SlashCommand.Workflow,
            is SlashCommand.Swarm,
            is SlashCommand.PluginCommand,
            is SlashCommand.Unknown -> {
                forwardToEngine(command)
            }
        }
    }

    fun triggerAuthOrLogin() {
        val currentEngine = appSettings.selectedEngine.value
        if (currentEngine == EngineType.OPENCODE) {
            _openCodeLoginRequested.value = true
            return
        }
        if (currentEngine == EngineType.CODEX) {
            _codexLoginRequested.value = true
            return
        }
        triggerGoogleAuth()
    }

    fun triggerGoogleAuth() {
        if (ptyAuthManager.isAlreadyAuthenticated()) {
            streamManager.addSystemNotice(
                "You are already signed in with saved OAuth credentials. Use /logout first if you want to switch accounts."
            )
        } else {
            // BUG-004: Spawn interactive PTY OAuth session instead of dead pipe probe
            streamManager.addSystemNotice("Starting Google OAuth login session...")
            ptyAuthManager.startAuthSession(viewModelScope)
        }
    }

    fun openAuthBrowser(url: String) {
        authManager.launchCustomTab(url)
    }

    fun submitAuthCode(code: String) {
        if (ptyAuthManager.authEvent.value == null) {
            val trimmed = code.trim()
            if (trimmed.isEmpty()) {
                _streamAuthError.value = "Authorization code cannot be empty"
                return
            }
            _streamAuthSubmitting.value = true
            _streamAuthError.value = null
            streamManager.submitAuthCode(trimmed)
            viewModelScope.launch {
                try {
                    withTimeoutOrNull(5000L) {
                        streamManager.authEvent.first { it == null }
                    }
                } finally {
                    _streamAuthSubmitting.value = false
                }
            }
            return
        }
        _streamAuthError.value = null
        // BUG-004: Pass code directly to PtyAuthManager PTY session rather than broken stream-json stdin
        ptyAuthManager.submitAuthCode(code, viewModelScope) { success ->
            if (success) {
                _isOfflineMode.value = false
                streamManager.addSystemNotice("Authentication succeeded! You are now signed in.")
                viewModelScope.launch {
                    streamManager.restartSession()
                    dynamicModelRepo.refreshModelsAndQuota(forceRefresh = true)
                }
            } else {
                streamManager.addSystemNotice("Authentication failed or cancelled.")
            }
        }
    }

    fun dismissAuth() {
        _streamAuthSubmitting.value = false
        _streamAuthError.value = null
        ptyAuthManager.terminate()
        streamManager.dismissAuth()
    }

    fun logout(onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = streamManager.logout()
            if (success) {
                _isOfflineMode.value = true
            } else {
                refreshAuthStatus()
            }
            onComplete(success)
        }
    }

    fun stopGeneration() {
        streamManager.stopSession()
    }

    fun clearMessages() {
        startNewChat()
    }

    fun resumeConversation(conversationId: String) {
        if (_isSwitchingConversation.value) return
        _isSwitchingConversation.value = true
        liveVoiceCoordinator.stopLiveSession()
        liveVoiceCoordinator.stopAutoReadSpeaking()
        viewModelScope.launch {
            try {
                streamManager.switchConversation(conversationId)
            } finally {
                _isSwitchingConversation.value = false
            }
        }
    }

    fun startNewChat() {
        if (_isSwitchingConversation.value) return
        _isSwitchingConversation.value = true
        liveVoiceCoordinator.stopLiveSession()
        liveVoiceCoordinator.stopAutoReadSpeaking()
        viewModelScope.launch {
            try {
                _conversationTitle.value = null
                streamManager.resetConversationSession()
            } finally {
                _isSwitchingConversation.value = false
            }
        }
    }

    private fun copyResponseToClipboard(target: String) {
        val cleaned = target.trim()
        val currentMessages = messages.value
        val textToCopy: String?
        val label: String

        if (cleaned.equals("btw", ignoreCase = true)) {
            val btwMsg = currentMessages
                .filterIsInstance<ChatMessage.Btw>()
                .lastOrNull { !it.isLoading && it.answer.isNotBlank() }
            if (btwMsg == null) {
                streamManager.addSystemNotice("No /btw answer found to copy.", isError = true)
                return
            }
            textToCopy = btwMsg.answer
            label = "latest /btw answer"
        } else {
            val agentMessages = currentMessages
                .filterIsInstance<ChatMessage.Agent>()
                .filter { it.content.isNotBlank() }
            if (agentMessages.isEmpty()) {
                streamManager.addSystemNotice("No agent response found to copy.", isError = true)
                return
            }
            if (cleaned.isEmpty()) {
                textToCopy = agentMessages.last().content
                label = "latest agent response"
            } else {
                val index = cleaned.toIntOrNull()
                if (index == null || index < 1 || index > agentMessages.size) {
                    streamManager.addSystemNotice(
                        "Invalid /copy target \"$cleaned\". Available agent responses: 1..${agentMessages.size} (1 = latest).",
                        isError = true
                    )
                    return
                }
                textToCopy = agentMessages[agentMessages.size - index].content
                label = if (index == 1) "latest agent response" else "agent response #$index from latest"
            }
        }

        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard == null) {
            streamManager.addSystemNotice("Clipboard service unavailable.", isError = true)
            return
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Agy Response", textToCopy))
        streamManager.addSystemNotice("Copied $label to clipboard (${textToCopy.length} chars).")
    }

    override fun onCleared() {
        btwJob?.cancel()
        postTurnQuotaRefreshJob?.cancel()
        liveVoiceCoordinator.release()
        ptyAuthManager.terminate()
        super.onCleared()
    }
}
