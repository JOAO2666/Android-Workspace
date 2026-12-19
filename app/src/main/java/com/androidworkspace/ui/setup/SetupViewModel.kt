package com.androidworkspace.ui.setup

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.androidworkspace.runtime.AlpineInstallState
import com.androidworkspace.runtime.AlpineManager
import com.androidworkspace.runtime.AuthEvent
import com.androidworkspace.runtime.AuthManager
import com.androidworkspace.runtime.CodexAuthManager
import com.androidworkspace.runtime.CodexInstallManager
import com.androidworkspace.runtime.CodexInstallState
import com.androidworkspace.runtime.EnvironmentBootstrapper
import com.androidworkspace.runtime.GlibcSymlinkManager
import com.androidworkspace.runtime.OpenCodeAuthEntry
import com.androidworkspace.runtime.OpenCodeAuthManager
import com.androidworkspace.runtime.OpenCodeInstallManager
import com.androidworkspace.runtime.OpenCodeInstallState
import com.androidworkspace.runtime.PtyAuthManager
import com.androidworkspace.service.AppSettings
import com.androidworkspace.service.ChatLogger
import com.androidworkspace.service.EngineType
import com.androidworkspace.service.EngineUpdateManager
import com.androidworkspace.service.LogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

enum class SetupStage {
    ALPINE_SETUP,
    ENGINE_SELECT,
    AUTH_LOGIN,
    BATTERY_OPTIMIZATION,
    COMPLETED
}

internal data class SetupDiskState(
    val setupCompleted: Boolean,
    val useAlpineEnvironment: Boolean,
    val alpineInstalled: Boolean,
    val selectedEngine: EngineType,
    val agyaInstalled: Boolean,
    val openCodeInstalled: Boolean,
    val codexInstalled: Boolean,
    val hasAgyaAuth: Boolean,
    val hasOpenCodeAuth: Boolean,
    val hasCodexAuth: Boolean,
    val authStepSatisfied: Boolean = false
) {
    val anyEngineInstalled: Boolean
        get() = agyaInstalled || openCodeInstalled || codexInstalled

    fun isEngineInstalled(engine: EngineType): Boolean = when (engine) {
        EngineType.AGY -> agyaInstalled
        EngineType.OPENCODE -> openCodeInstalled
        EngineType.CODEX -> codexInstalled
    }

    fun isSelectedEngineInstalled(): Boolean = isEngineInstalled(selectedEngine)

    fun hasAuthForSelectedEngine(): Boolean = when (selectedEngine) {
        EngineType.AGY -> hasAgyaAuth
        EngineType.OPENCODE -> hasOpenCodeAuth
        EngineType.CODEX -> hasCodexAuth
    }
}

class SetupViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        internal fun resolveStage(state: SetupDiskState): SetupStage {
            if (state.setupCompleted && state.anyEngineInstalled) {
                return SetupStage.COMPLETED
            }
            if (!state.alpineInstalled) {
                return SetupStage.ALPINE_SETUP
            }
            if (!state.isSelectedEngineInstalled()) {
                return SetupStage.ENGINE_SELECT
            }
            if (!state.authStepSatisfied && !state.hasAuthForSelectedEngine()) {
                return SetupStage.AUTH_LOGIN
            }
            return SetupStage.BATTERY_OPTIMIZATION
        }

        internal fun resolveFallbackInstalledEngine(state: SetupDiskState): EngineType? {
            if (state.isSelectedEngineInstalled()) return state.selectedEngine
            return when {
                state.codexInstalled -> EngineType.CODEX
                state.openCodeInstalled -> EngineType.OPENCODE
                state.agyaInstalled -> EngineType.AGY
                else -> null
            }
        }
    }

    private val appSettings = AppSettings.getInstance(application)
    private val alpineManager = AlpineManager.getInstance(application)
    private val authManager = AuthManager(application)
    private val ptyAuthManager = PtyAuthManager(application)
    private val glibcManager = GlibcSymlinkManager(application)
    private val engineUpdateManager = EngineUpdateManager.getInstance(application)
    private val openCodeInstallManager = OpenCodeInstallManager.getInstance(application)
    private val openCodeAuthManager = OpenCodeAuthManager(application)
    private val codexInstallManager = CodexInstallManager.getInstance(application)
    private val codexAuthManager = CodexAuthManager(application)
    private val logger = ChatLogger.getInstance(application)
    private val homeDir = File(application.filesDir, "home")

    val alpineInstallState: StateFlow<AlpineInstallState> = alpineManager.installState
    val authEvent: StateFlow<AuthEvent?> = ptyAuthManager.authEvent
    val isGeneratingAuth: StateFlow<Boolean> = ptyAuthManager.isGenerating
    val isSubmittingCode: StateFlow<Boolean> = ptyAuthManager.isSubmitting
    val loginError: StateFlow<String?> = ptyAuthManager.authError
    val logs: StateFlow<List<LogEntry>> = logger.logs

    val selectedEngine: StateFlow<EngineType> = appSettings.selectedEngine
    val openCodeInstallState: StateFlow<OpenCodeInstallState> = openCodeInstallManager.installState
    val codexInstallState: StateFlow<CodexInstallState> = codexInstallManager.installState

    private val _isAgyaInstalled = MutableStateFlow(false)
    val isAgyaInstalled: StateFlow<Boolean> = _isAgyaInstalled.asStateFlow()

    private val _openCodeAuthEntries = MutableStateFlow<List<OpenCodeAuthEntry>>(emptyList())
    val openCodeAuthEntries: StateFlow<List<OpenCodeAuthEntry>> = _openCodeAuthEntries.asStateFlow()

    private val _codexAuthPreview = MutableStateFlow<String?>(null)
    val codexAuthPreview: StateFlow<String?> = _codexAuthPreview.asStateFlow()

    val isCheckingEngine: StateFlow<Boolean> = engineUpdateManager.isChecking
    val isDownloadingEngine: StateFlow<Boolean> = combine(
        engineUpdateManager.isChecking,
        engineUpdateManager.isDownloading
    ) { checking, downloading -> checking || downloading }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val engineDownloadProgress: StateFlow<Float> = engineUpdateManager.downloadProgress
    private val _engineDownloadError = MutableStateFlow<String?>(null)
    val engineDownloadError: StateFlow<String?> = _engineDownloadError.asStateFlow()

    private val _isBatteryOptimizationIgnored = MutableStateFlow(checkBatteryOptimizationIgnored())
    val isBatteryOptimizationIgnored: StateFlow<Boolean> = _isBatteryOptimizationIgnored.asStateFlow()

    val useAlpineEnvironment: StateFlow<Boolean> = appSettings.useAlpineEnvironment
    val isAlpineInstalled: StateFlow<Boolean> = appSettings.alpineInstalled

    private val _currentStage = MutableStateFlow(SetupStage.ALPINE_SETUP)
    val currentStage: StateFlow<SetupStage> = _currentStage.asStateFlow()

    private var credentialMonitorJob: Job? = null
    private val isStartingAuthSession = AtomicBoolean(false)
    private val isInstallingOpenCode = AtomicBoolean(false)
    private val isInstallingCodex = AtomicBoolean(false)
    private val stageSyncMutex = Mutex()

    @Volatile
    private var authStepSatisfied = false

    @Volatile
    private var codexBrowserAuthBaselineMtime: Long = 0L

    @Volatile
    private var openCodeBrowserAuthBaselineMtime: Long = 0L

    @Volatile
    private var openCodeBrowserAuthBaselineCount: Int = 0

    private val initJob: Job = viewModelScope.launch {
        val disk = readDiskState()
        _isAgyaInstalled.value = disk.agyaInstalled
        if (disk.setupCompleted && disk.anyEngineInstalled) {
            resolveFallbackInstalledEngine(disk)?.let { fallback ->
                if (fallback != appSettings.selectedEngine.value) {
                    appSettings.setSelectedEngine(fallback)
                }
            }
        }
        val initialStage = resolveStage(disk)
        _currentStage.value = initialStage
        logger.logProcess(
            "SETUP_INIT",
            "SetupViewModel initialized. Stage: $initialStage, Alpine: ${disk.alpineInstalled}, Engine: ${disk.selectedEngine}, Agya: ${disk.agyaInstalled}, OpenCode: ${disk.openCodeInstalled}, Codex: ${disk.codexInstalled}"
        )
        onStageEntered(initialStage)
    }

    private suspend fun readDiskState(): SetupDiskState = withContext(Dispatchers.IO) {
        val alpineInstalled = alpineManager.isInstalled()
        if (appSettings.alpineInstalled.value != alpineInstalled) {
            appSettings.setAlpineInstalled(alpineInstalled)
        }
        openCodeInstallManager.refreshStatus()
        codexInstallManager.refreshStatus()
        val ocEntries = openCodeAuthManager.listEntries()
        val codexPreview = codexAuthManager.getMaskedPreview()
        _openCodeAuthEntries.value = ocEntries
        _codexAuthPreview.value = codexPreview

        SetupDiskState(
            setupCompleted = appSettings.setupCompleted.value,
            useAlpineEnvironment = appSettings.useAlpineEnvironment.value,
            alpineInstalled = alpineInstalled,
            selectedEngine = appSettings.selectedEngine.value,
            agyaInstalled = glibcManager.isEngineInstalled(),
            openCodeInstalled = openCodeInstallManager.isInstalled(),
            codexInstalled = codexInstallManager.isInstalled(),
            hasAgyaAuth = authManager.hasSavedCredentials(homeDir),
            hasOpenCodeAuth = ocEntries.isNotEmpty(),
            hasCodexAuth = codexAuthManager.hasCredentials(),
            authStepSatisfied = authStepSatisfied
        )
    }

    private fun onStageEntered(stage: SetupStage) {
        when (stage) {
            SetupStage.AUTH_LOGIN -> prepareAuthForSelectedEngine()
            SetupStage.COMPLETED -> {
                credentialMonitorJob?.cancel()
                credentialMonitorJob = null
                ptyAuthManager.terminate()
            }
            else -> {
                credentialMonitorJob?.cancel()
                credentialMonitorJob = null
            }
        }
    }

    private fun prepareAuthForSelectedEngine() {
        when (appSettings.selectedEngine.value) {
            EngineType.AGY -> {
                if (authEvent.value == null && !isGeneratingAuth.value && !isStartingAuthSession.get()) {
                    triggerAuthSession()
                }
                startCredentialMonitor()
            }
            EngineType.CODEX, EngineType.OPENCODE -> {
                ptyAuthManager.terminate()
                refreshExternalAuthStatus()
            }
        }
    }

    /**
     * Re-synchronizes setup stage when SetupScreen enters composition or resumes
     * (e.g., after /logout, Thin-APK upgrade, or returning from Terminal login).
     */
    suspend fun syncStageOnEntry() {
        initJob.join()
        stageSyncMutex.withLock {
            refreshBatteryOptimizationStatus()
            val disk = readDiskState()
            _isAgyaInstalled.value = disk.agyaInstalled
            if (disk.setupCompleted && disk.anyEngineInstalled) {
                resolveFallbackInstalledEngine(disk)?.let { fallback ->
                    if (fallback != appSettings.selectedEngine.value) {
                        appSettings.setSelectedEngine(fallback)
                    }
                }
            }
            val resolved = resolveStage(disk)
            // Keep user on ENGINE_SELECT if they explicitly navigated back to switch/install engines,
            // as long as Alpine is installed or skipped.
            val current = _currentStage.value
            val targetStage = if (
                current == SetupStage.ENGINE_SELECT &&
                resolved != SetupStage.ALPINE_SETUP &&
                resolved != SetupStage.COMPLETED
            ) {
                SetupStage.ENGINE_SELECT
            } else {
                resolved
            }
            if (targetStage != current) {
                logger.logProcess("SETUP_REENTRY", "Synchronizing setup stage: $current -> $targetStage")
                _currentStage.value = targetStage
            }
            onStageEntered(targetStage)
        }
    }

    fun refreshExternalAuthStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            _openCodeAuthEntries.value = openCodeAuthManager.listEntries()
            _codexAuthPreview.value = codexAuthManager.getMaskedPreview()
        }
    }

    // ---- Step 1: Micro Linux Environment (Alpine PRoot) ----

    fun startAlpineInstall() {
        viewModelScope.launch {
            logger.logProcess("SETUP_ALPINE", "startAlpineInstall invoked")
            if (withContext(Dispatchers.IO) { alpineManager.isInstalled() }) {
                completeAlpineStageAndAdvance()
                return@launch
            }
            val result = alpineManager.install()
            if (result.isSuccess) {
                logger.logProcess("SETUP_ALPINE", "Alpine installation succeeded. Advancing to Step 2: ENGINE_SELECT.")
                withContext(Dispatchers.IO) {
                    runCatching { EnvironmentBootstrapper(getApplication()).setupFilesystem() }
                }
                completeAlpineStageAndAdvance()
            } else {
                val err = result.exceptionOrNull()?.message ?: "Installation failed"
                logger.logError("SETUP_ALPINE", "Alpine install error: $err", result.exceptionOrNull())
            }
        }
    }

    fun completeSetupFromAlpine() {
        viewModelScope.launch {
            completeAlpineStageAndAdvance()
        }
    }

    private suspend fun completeAlpineStageAndAdvance() {
        appSettings.setAlpineInstalled(true)
        appSettings.setUseAlpineEnvironment(true)
        withContext(Dispatchers.IO) {
            alpineManager.deployMuslBridgingLayer()
            alpineManager.syncAlpineBinaries()
        }
        val disk = readDiskState()
        _isAgyaInstalled.value = disk.agyaInstalled
        val next = if (disk.setupCompleted && disk.anyEngineInstalled) {
            SetupStage.COMPLETED
        } else {
            SetupStage.ENGINE_SELECT
        }
        _currentStage.value = next
        onStageEntered(next)
    }

    fun backToAlpineSetup() {
        credentialMonitorJob?.cancel()
        credentialMonitorJob = null
        ptyAuthManager.terminate()
        appSettings.setUseAlpineEnvironment(true)
        _currentStage.value = SetupStage.ALPINE_SETUP
    }

    // ---- Step 2: Engine Selection & Download ----

    fun selectSetupEngine(engine: EngineType) {
        appSettings.setSelectedEngine(engine)
        authStepSatisfied = false
    }

    fun installEngine(engine: EngineType, autoAdvance: Boolean = true) {
        appSettings.setSelectedEngine(engine)
        authStepSatisfied = false
        viewModelScope.launch {
            val installSuccess = when (engine) {
                EngineType.AGY -> installAgyaInternal()
                EngineType.OPENCODE -> installOpenCodeInternal()
                EngineType.CODEX -> installCodexInternal()
            }
            if (installSuccess && autoAdvance && _currentStage.value == SetupStage.ENGINE_SELECT) {
                continueFromEngineSelect()
            }
        }
    }

    private suspend fun installAgyaInternal(): Boolean {
        if (isCheckingEngine.value || isDownloadingEngine.value) return false
        _engineDownloadError.value = null
        logger.logProcess("SETUP_ENGINE", "Starting Agya engine download...")
        val result = engineUpdateManager.ensureEngineInstalled()
        return result.fold(
            onSuccess = { file ->
                logger.logProcess("SETUP_ENGINE", "Agya engine installed (${file.length()} bytes).")
                _isAgyaInstalled.value = true
                true
            },
            onFailure = { err ->
                val msg = err.message ?: "Failed to download Antigravity engine binary"
                logger.logError("SETUP_ENGINE", "Antigravity download failed: $msg", err)
                _engineDownloadError.value = msg
                _isAgyaInstalled.value = withContext(Dispatchers.IO) { glibcManager.isEngineInstalled() }
                false
            }
        )
    }

    private suspend fun installOpenCodeInternal(): Boolean {
        if (!isInstallingOpenCode.compareAndSet(false, true)) return false
        try {
            logger.logProcess("SETUP_ENGINE", "Starting OpenCode CLI download...")
            val res = openCodeInstallManager.install()
            if (res.isSuccess) {
                appSettings.setAlpineInstalled(true)
                appSettings.setUseAlpineEnvironment(true)
                logger.logProcess("SETUP_ENGINE", "OpenCode CLI installed (${res.getOrNull()}).")
                return true
            }
            val err = res.exceptionOrNull()
            logger.logError("SETUP_ENGINE", "OpenCode install failed: ${err?.message}", err)
            return false
        } finally {
            isInstallingOpenCode.set(false)
        }
    }

    private suspend fun installCodexInternal(): Boolean {
        if (!isInstallingCodex.compareAndSet(false, true)) return false
        try {
            logger.logProcess("SETUP_ENGINE", "Starting Codex CLI download...")
            val res = codexInstallManager.install()
            if (res.isSuccess) {
                appSettings.setAlpineInstalled(true)
                appSettings.setUseAlpineEnvironment(true)
                logger.logProcess("SETUP_ENGINE", "Codex CLI installed.")
                return true
            }
            val err = res.exceptionOrNull()
            logger.logError("SETUP_ENGINE", "Codex install failed: ${err?.message}", err)
            return false
        } finally {
            isInstallingCodex.set(false)
        }
    }

    fun continueFromEngineSelect() {
        viewModelScope.launch {
            val disk = readDiskState()
            _isAgyaInstalled.value = disk.agyaInstalled
            if (!disk.isSelectedEngineInstalled()) {
                return@launch
            }
            if (disk.setupCompleted) {
                _currentStage.value = SetupStage.COMPLETED
                onStageEntered(SetupStage.COMPLETED)
                return@launch
            }
            val next = if (disk.hasAuthForSelectedEngine()) {
                authStepSatisfied = true
                SetupStage.BATTERY_OPTIMIZATION
            } else {
                SetupStage.AUTH_LOGIN
            }
            _currentStage.value = next
            onStageEntered(next)
        }
    }

    fun backToEngineSelect() {
        credentialMonitorJob?.cancel()
        credentialMonitorJob = null
        ptyAuthManager.terminate()
        authStepSatisfied = false
        _currentStage.value = SetupStage.ENGINE_SELECT
    }

    // Legacy alias kept for compatibility
    fun startEngineDownload() {
        installEngine(EngineType.AGY, autoAdvance = true)
    }

    // ---- Step 3: Engine Authentication ----

    private fun advanceAfterAuthSuccess() {
        authStepSatisfied = true
        credentialMonitorJob?.cancel()
        credentialMonitorJob = null
        ptyAuthManager.terminate()
        val next = if (appSettings.setupCompleted.value) {
            SetupStage.COMPLETED
        } else {
            SetupStage.BATTERY_OPTIMIZATION
        }
        _currentStage.value = next
    }

    private fun startCredentialMonitor() {
        if (credentialMonitorJob?.isActive == true) return
        credentialMonitorJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(1000)
                if (_currentStage.value != SetupStage.AUTH_LOGIN) break
                val engine = appSettings.selectedEngine.value
                val authed = when (engine) {
                    EngineType.AGY -> authManager.hasSavedCredentials(homeDir)
                    EngineType.CODEX -> {
                        val file = codexAuthManager.getAuthFile()
                        val mtime = if (file.exists()) file.lastModified() else 0L
                        val hasCreds = codexAuthManager.hasCredentials()
                        if (hasCreds && mtime > codexBrowserAuthBaselineMtime) {
                            _codexAuthPreview.value = codexAuthManager.getMaskedPreview()
                            true
                        } else {
                            false
                        }
                    }
                    EngineType.OPENCODE -> {
                        val file = openCodeAuthManager.getAuthFile()
                        val mtime = if (file.exists()) file.lastModified() else 0L
                        val entries = openCodeAuthManager.listEntries()
                        if (entries.isNotEmpty() &&
                            (mtime > openCodeBrowserAuthBaselineMtime || entries.size > openCodeBrowserAuthBaselineCount)
                        ) {
                            _openCodeAuthEntries.value = entries
                            true
                        } else {
                            false
                        }
                    }
                }
                if (authed) {
                    logger.logProcess("SETUP_AUTH", "Credentials detected on disk for ${engine.displayName}.")
                    advanceAfterAuthSuccess()
                    break
                }
            }
        }
    }

    fun prepareCodexBrowserSignIn() {
        val file = codexAuthManager.getAuthFile()
        codexBrowserAuthBaselineMtime = if (file.exists()) file.lastModified() else 0L
        startCredentialMonitor()
    }

    fun prepareOpenCodeBrowserSignIn() {
        val file = openCodeAuthManager.getAuthFile()
        openCodeBrowserAuthBaselineMtime = if (file.exists()) file.lastModified() else 0L
        openCodeBrowserAuthBaselineCount = openCodeAuthManager.listEntries().size
        startCredentialMonitor()
    }

    fun saveCodexApiKey(apiKey: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val saveRes = codexAuthManager.saveApiKey(apiKey)
                if (saveRes.isFailure) return@withContext saveRes
                val verifyRes = codexAuthManager.verifySavedCredentials()
                if (verifyRes.isFailure) {
                    codexAuthManager.clearAuth()
                    return@withContext verifyRes
                }
                Result.success(Unit)
            }
            _codexAuthPreview.value = withContext(Dispatchers.IO) { codexAuthManager.getMaskedPreview() }
            if (res.isSuccess) {
                advanceAfterAuthSuccess()
            }
            onResult(res)
        }
    }

    fun clearCodexAuth(onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { codexAuthManager.clearAuth() }
            if (res.isSuccess) {
                _codexAuthPreview.value = null
            }
            onResult(res)
        }
    }

    fun saveOpenCodeApiKey(providerId: String, apiKey: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val saveRes = openCodeAuthManager.saveApiKey(providerId, apiKey)
                if (saveRes.isFailure) return@withContext saveRes
                val verifyRes = openCodeAuthManager.verifySavedCredentials(providerId)
                if (verifyRes.isFailure) {
                    openCodeAuthManager.removeProvider(providerId)
                    return@withContext verifyRes
                }
                Result.success(Unit)
            }
            _openCodeAuthEntries.value = withContext(Dispatchers.IO) { openCodeAuthManager.listEntries() }
            if (res.isSuccess) {
                advanceAfterAuthSuccess()
            }
            onResult(res)
        }
    }

    fun skipAuthToBatteryOptimization() {
        logger.logProcess("SETUP_AUTH", "Continuing without sign-in for ${appSettings.selectedEngine.value.displayName}.")
        advanceAfterAuthSuccess()
    }

    fun triggerAuthSession() {
        if (!isStartingAuthSession.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                logger.logProcess("SETUP_AUTH", "triggerAuthSession invoked (homeDir: ${homeDir.absolutePath})")
                if (authManager.hasSavedCredentials(homeDir)) {
                    logger.logProcess("SETUP_AUTH", "User already authenticated with saved Google credentials.")
                    advanceAfterAuthSuccess()
                    return@launch
                }
                ptyAuthManager.startAuthSession(viewModelScope)
            } finally {
                isStartingAuthSession.set(false)
            }
        }
    }

    fun retryAuthGeneration() {
        viewModelScope.launch(Dispatchers.IO) {
            logger.logProcess("SETUP_AUTH", "User clicked retry/regenerate auth link")
            ptyAuthManager.startAuthSession(viewModelScope)
        }
    }

    fun copyDiagnosticLogs(): Boolean {
        return logger.copyToClipboard()
    }

    fun submitAuthCode(code: String, onComplete: (Boolean) -> Unit) {
        logger.logProcess("SETUP_AUTH", "submitAuthCode called with input length ${code.length}")
        credentialMonitorJob?.cancel()
        credentialMonitorJob = null
        ptyAuthManager.submitAuthCode(code, viewModelScope) { success ->
            if (success) {
                logger.logProcess("SETUP_AUTH", "Authentication successful! Credentials confirmed on disk.")
                val streamManager = com.androidworkspace.chat.StreamJsonManager.getInstance(getApplication())
                viewModelScope.launch(Dispatchers.IO) {
                    streamManager.resetConversationSession()
                }
                advanceAfterAuthSuccess()
                onComplete(true)
            } else {
                logger.logError("SETUP_AUTH", "Authentication submission failed.", null)
                if (_currentStage.value == SetupStage.AUTH_LOGIN) {
                    startCredentialMonitor()
                }
                onComplete(false)
            }
        }
    }

    fun skipLoginAndComplete() {
        skipAuthToBatteryOptimization()
    }

    fun openBrowser(url: String) {
        val scheme = url.substringBefore("://", "https").ifBlank { "https" }
        val host = runCatching { java.net.URI(url).host }.getOrNull()
            ?: url.substringAfter("://", "").substringBefore("/").substringBefore("?").ifBlank { "unknown" }
        logger.logProcess("SETUP_AUTH", "Opening auth URL in browser: $scheme://$host (${url.length} chars)")
        authManager.launchCustomTab(url)
    }

    fun refreshExternalAuthState() {
        viewModelScope.launch {
            val disk = readDiskState()
            if (disk.hasAuthForSelectedEngine() && _currentStage.value == SetupStage.AUTH_LOGIN) {
                advanceAfterAuthSuccess()
            }
        }
    }

    // ---- Step 4: Background Execution Permission ----

    fun checkBatteryOptimizationIgnored(): Boolean {
        val powerManager = getApplication<Application>().getSystemService(Context.POWER_SERVICE) as? PowerManager
        val packageName = getApplication<Application>().packageName
        return powerManager?.isIgnoringBatteryOptimizations(packageName) == true
    }

    fun refreshBatteryOptimizationStatus() {
        _isBatteryOptimizationIgnored.value = checkBatteryOptimizationIgnored()
    }

    fun requestIgnoreBatteryOptimization(context: Context) {
        val packageName = context.packageName
        logger.logProcess("BATTERY_OPT", "Requesting unrestricted battery optimization for $packageName")
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            logger.logError("BATTERY_OPT", "ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS failed: ${e.message}, falling back to settings", e)
            try {
                val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            } catch (fallbackEx: Exception) {
                logger.logError("BATTERY_OPT", "ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS failed: ${fallbackEx.message}", fallbackEx)
                try {
                    val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(appDetailsIntent)
                } catch (appEx: Exception) {
                    logger.logError("BATTERY_OPT", "ACTION_APPLICATION_DETAILS_SETTINGS failed: ${appEx.message}", appEx)
                }
            }
        }
    }

    fun completeSetup() {
        logger.logProcess("SETUP", "Completing setup from BATTERY_OPTIMIZATION stage")
        appSettings.setSetupCompleted(true)
        _currentStage.value = SetupStage.COMPLETED
    }

    override fun onCleared() {
        super.onCleared()
        credentialMonitorJob?.cancel()
        ptyAuthManager.terminate()
    }
}
