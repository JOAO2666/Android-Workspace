package com.androidworkspace.runtime

import android.content.Context
import com.androidworkspace.service.ChatLogger
import com.androidworkspace.service.EngineType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * UI lifecycle states for headless in-app PTY OAuth/device-code sign-in
 * for external CLI engines (Codex and OpenCode).
 */
sealed class CliAuthPhase {
    data object Idle : CliAuthPhase()
    data class Starting(val statusLabel: String) : CliAuthPhase()
    data class AwaitingBrowser(
        val url: String,
        val deviceCode: String?,
        val statusLabel: String,
        val allowsCodePaste: Boolean = false
    ) : CliAuthPhase()
    data class Completed(val message: String) : CliAuthPhase()
    data class Error(val message: String) : CliAuthPhase()
}

/**
 * Runs `codex login --device-auth` or `opencode auth login` headlessly inside a PRoot PTY
 * so browser OAuth / device-code verification happens natively inside the Android UI without
 * forcing the user into the raw terminal screen.
 */
class CliAuthPtyManager(context: Context) {

    private val appContext = context.applicationContext
    private val logger = ChatLogger.getInstance(appContext)
    private val alpineManager = AlpineManager.getInstance(appContext)
    private val bootstrapper = EnvironmentBootstrapper(appContext)
    private val codexAuthManager = CodexAuthManager(appContext)
    private val openCodeAuthManager = OpenCodeAuthManager(appContext)

    private val sessionMutex = Mutex()
    private val generationCounter = AtomicLong(0L)
    private val bufferLock = Any()
    private val outputBuffer = StringBuilder()

    @Volatile
    private var activeSession: PtySession? = null
    private var launchJob: Job? = null
    private var outputJob: Job? = null
    private var watcherJob: Job? = null
    private var automationJob: Job? = null

    private val _phase = MutableStateFlow<CliAuthPhase>(CliAuthPhase.Idle)
    val phase: StateFlow<CliAuthPhase> = _phase.asStateFlow()

    @Volatile
    private var activeEngine: EngineType = EngineType.CODEX

    @Volatile
    private var openCodeProviderHint: String = ""

    @Volatile
    private var providerTyped = false

    @Volatile
    private var methodSelected = false

    fun resetToIdle() {
        terminate()
        _phase.value = CliAuthPhase.Idle
    }

    fun startCodexDeviceAuth(scope: CoroutineScope) {
        startSession(
            scope = scope,
            engine = EngineType.CODEX,
            command = listOf("/usr/local/bin/codex", "login", "--device-auth"),
            initialLabel = "Starting Codex device authentication...",
            providerHint = ""
        )
    }

    fun startOpenCodeOAuth(scope: CoroutineScope, providerQuery: String) {
        startSession(
            scope = scope,
            engine = EngineType.OPENCODE,
            command = listOf("/usr/local/bin/opencode", "auth", "login"),
            initialLabel = "Starting OpenCode sign-in for $providerQuery...",
            providerHint = providerQuery.trim()
        )
    }

    fun submitInput(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        activeSession?.write(trimmed + "\r")
    }

    fun terminate() {
        generationCounter.incrementAndGet()
        launchJob?.cancel()
        launchJob = null
        outputJob?.cancel()
        outputJob = null
        watcherJob?.cancel()
        watcherJob = null
        automationJob?.cancel()
        automationJob = null
        val sess = activeSession
        activeSession = null
        if (sess != null) {
            runCatching { sess.terminate(gracePeriodMs = 400L) }
        }
        synchronized(bufferLock) {
            outputBuffer.clear()
        }
        providerTyped = false
        methodSelected = false
    }

    private fun startSession(
        scope: CoroutineScope,
        engine: EngineType,
        command: List<String>,
        initialLabel: String,
        providerHint: String
    ) {
        terminate()
        val generation = generationCounter.incrementAndGet()
        activeEngine = engine
        openCodeProviderHint = providerHint
        providerTyped = false
        methodSelected = false
        _phase.value = CliAuthPhase.Starting(initialLabel)

        val codexAuthFile = codexAuthManager.getAuthFile()
        val codexBaselineMtime = if (codexAuthFile.exists()) codexAuthFile.lastModified() else 0L
        val openCodeAuthFile = openCodeAuthManager.getAuthFile()
        val openCodeBaselineMtime = if (openCodeAuthFile.exists()) openCodeAuthFile.lastModified() else 0L
        val openCodeBaselineCount = openCodeAuthManager.listEntries().size

        launchJob = scope.launch(Dispatchers.IO) {
            sessionMutex.withLock {
                try {
                    if (!isActive || generationCounter.get() != generation) return@withLock
                    alpineManager.ensureRootfsConfigured()
                    bootstrapper.setupFilesystem().getOrThrow()

                    val fullCommand = ProotRunner.buildProotArgs(
                        context = appContext,
                        alpineDir = alpineManager.alpineDir,
                        command = command,
                        workingDir = "/root"
                    )
                    val envMap = ProotRunner.getProotEnvironment(appContext, alpineManager.alpineDir).toMutableMap()
                    bootstrapper.clearedVars.forEach { envMap.remove(it) }
                    envMap.remove("LD_LIBRARY_PATH")
                    envMap["HOME"] = "/root"
                    envMap["TERM"] = "xterm-256color"
                    envMap["COLORTERM"] = "truecolor"
                    envMap["NO_BROWSER"] = "1"
                    envMap["BROWSER"] = "echo"

                    val argv = if (fullCommand.size > 1) fullCommand.drop(1).toTypedArray() else emptyArray()
                    val envp = envMap.map { "${it.key}=${it.value}" }.toTypedArray()

                    val pty = PtyNative.forkPty(
                        rows = 48,
                        cols = 120,
                        command = fullCommand.first(),
                        argv = argv,
                        envp = envp,
                        cwd = ProotRunner.getProotTmpDir(appContext).absolutePath
                    ) ?: throw IllegalStateException("Failed to allocate PTY for CLI sign-in")

                    val session = PtySession(
                        sessionId = UUID.randomUUID().toString(),
                        masterFd = pty[0],
                        pid = pty[1],
                        scope = scope,
                        onExit = { code ->
                            if (generationCounter.get() != generation) return@PtySession
                            val succeeded = checkCredentialsUpdated(
                                engine = engine,
                                codexBaselineMtime = codexBaselineMtime,
                                openCodeBaselineMtime = openCodeBaselineMtime,
                                openCodeBaselineCount = openCodeBaselineCount
                            )
                            if (succeeded) {
                                _phase.value = CliAuthPhase.Completed("${engine.displayName} signed in successfully.")
                            } else if (_phase.value !is CliAuthPhase.Completed) {
                                val tail = extractLastMeaningfulLine()
                                _phase.value = CliAuthPhase.Error(
                                    tail ?: "Sign-in exited (code $code) before credentials were saved. Try again or use Terminal login."
                                )
                            }
                        }
                    )

                    if (!isActive || generationCounter.get() != generation) {
                        session.terminate(gracePeriodMs = 400L)
                        return@withLock
                    }

                    activeSession = session

                    outputJob = scope.launch(Dispatchers.IO) {
                        session.outputFlow.collect { chunk ->
                            processChunk(chunk, generation)
                        }
                    }

                    // Fallback timer for OpenCode interactive TUI if prompts didn't trigger automatically
                    if (engine == EngineType.OPENCODE && providerHint.isNotBlank()) {
                        automationJob = scope.launch(Dispatchers.IO) {
                            delay(2400L)
                            if (isActive && generationCounter.get() == generation && !providerTyped && session.isAlive) {
                                providerTyped = true
                                logger.logProcess("CLI_AUTH_PTY", "OpenCode timer typing provider filter: $providerHint")
                                session.write(providerHint)
                                delay(450L)
                                session.write("\r")
                            }
                        }
                    }

                    // Watch credential files on disk so we auto-complete immediately on OAuth callback
                    watcherJob = scope.launch(Dispatchers.IO) {
                        while (isActive && generationCounter.get() == generation) {
                            delay(900L)
                            val updated = checkCredentialsUpdated(
                                engine = engine,
                                codexBaselineMtime = codexBaselineMtime,
                                openCodeBaselineMtime = openCodeBaselineMtime,
                                openCodeBaselineCount = openCodeBaselineCount
                            )
                            if (updated) {
                                logger.logProcess("CLI_AUTH_PTY", "${engine.displayName} credentials detected on disk.")
                                _phase.value = CliAuthPhase.Completed("${engine.displayName} connected successfully.")
                                session.terminate(gracePeriodMs = 400L)
                                break
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    logger.logError("CLI_AUTH_PTY", "Failed starting headless sign-in: ${e.message}", e)
                    if (generationCounter.get() == generation) {
                        _phase.value = CliAuthPhase.Error(e.message ?: "Failed to launch sign-in session.")
                    }
                }
            }
        }
    }

    private fun checkCredentialsUpdated(
        engine: EngineType,
        codexBaselineMtime: Long,
        openCodeBaselineMtime: Long,
        openCodeBaselineCount: Int
    ): Boolean {
        return when (engine) {
            EngineType.CODEX -> {
                val file = codexAuthManager.getAuthFile()
                val mtime = if (file.exists()) file.lastModified() else 0L
                codexAuthManager.hasCredentials() && mtime > codexBaselineMtime
            }
            EngineType.OPENCODE -> {
                val file = openCodeAuthManager.getAuthFile()
                val mtime = if (file.exists()) file.lastModified() else 0L
                val entries = openCodeAuthManager.listEntries()
                entries.isNotEmpty() && (mtime > openCodeBaselineMtime || entries.size > openCodeBaselineCount)
            }
            EngineType.AGY -> false
        }
    }

    private fun processChunk(chunk: String, generation: Long) {
        if (generationCounter.get() != generation) return
        val raw: String
        synchronized(bufferLock) {
            if (generationCounter.get() != generation) return
            outputBuffer.append(chunk)
            if (outputBuffer.length > 32_768) {
                outputBuffer.delete(0, 16_384)
            }
            raw = outputBuffer.toString()
        }

        val cleaned = cleanAnsi(raw)

        // Drive OpenCode interactive TUI prompts automatically if active
        if (activeEngine == EngineType.OPENCODE && openCodeProviderHint.isNotBlank()) {
            val lower = cleaned.lowercase()
            if (!providerTyped && (lower.contains("select provider") || lower.contains("add credential") || lower.contains("search"))) {
                providerTyped = true
                logger.logProcess("CLI_AUTH_PTY", "Detected OpenCode provider picker, selecting $openCodeProviderHint")
                activeSession?.write("$openCodeProviderHint\r")
                return
            }
            if (providerTyped && !methodSelected && (lower.contains("login method") || lower.contains("oauth") || lower.contains("chatgpt") || lower.contains("claude pro"))) {
                methodSelected = true
                logger.logProcess("CLI_AUTH_PTY", "Detected OpenCode login method prompt, confirming OAuth option")
                activeSession?.write("\r")
                return
            }
        }

        val url = extractAuthUrl(raw, cleaned)
        val deviceCode = extractDeviceCode(cleaned)
        if (!url.isNullOrBlank()) {
            val existing = _phase.value
            val currentUrl = (existing as? CliAuthPhase.AwaitingBrowser)?.url
            val currentCode = (existing as? CliAuthPhase.AwaitingBrowser)?.deviceCode
            if (url != currentUrl || deviceCode != currentCode) {
                val needsPaste = activeEngine == EngineType.OPENCODE && deviceCode == null &&
                    (cleaned.contains("paste", ignoreCase = true) || cleaned.contains("code:", ignoreCase = true))
                val label = when {
                    deviceCode != null -> "Copy code $deviceCode, then open the link in your browser to finish sign-in."
                    else -> "Complete verification in your browser. Android Workspace will detect sign-in automatically."
                }
                _phase.value = CliAuthPhase.AwaitingBrowser(
                    url = url,
                    deviceCode = deviceCode,
                    statusLabel = label,
                    allowsCodePaste = needsPaste
                )
            }
        }
    }

    private fun extractLastMeaningfulLine(): String? {
        val raw = synchronized(bufferLock) { outputBuffer.toString() }
        val lines = cleanAnsi(raw)
            .lines()
            .map { it.trim() }
            .filter {
                it.isNotBlank() &&
                    !it.startsWith("proot info", ignoreCase = true) &&
                    !it.startsWith("proot warning", ignoreCase = true)
            }
        return lines.lastOrNull()?.take(180)
    }

    companion object {
        private val OSC8_REGEX = Regex("""\x1b\]8;[^\x07;]*;([^\x07\x1b]+)\x07""")
        private val OSC_REGEX = Regex("""\x1b\][^\x07\x1b]*(?:\x07|\x1b\\)""")
        private val ANSI_CSI_REGEX = Regex("""\x1b(?:[@-Z\\-_]|\[[0-9;?]*[ -/]*[@-~])""")
        private val URL_REGEX = Regex("""https://[^\s"'<>()\[\]{}]+""")
        private val DEVICE_CODE_REGEX = Regex("""\b([A-Z0-9]{4,5}-[A-Z0-9]{4,5})\b""")

        internal fun cleanAnsi(input: String): String {
            val noOsc = OSC_REGEX.replace(input, "")
            return ANSI_CSI_REGEX.replace(noOsc, "")
        }

        internal fun extractAuthUrl(raw: String, cleaned: String = cleanAnsi(raw)): String? {
            OSC8_REGEX.findAll(raw).forEach { match ->
                val url = match.groupValues.getOrNull(1)?.trim().orEmpty()
                if (isUsefulAuthUrl(url)) return url
            }
            val candidates = URL_REGEX.findAll(cleaned)
                .map { it.value.trimEnd('.', ',', ';', ')') }
                .filter { isUsefulAuthUrl(it) }
                .toList()
            return candidates.lastOrNull()
        }

        private fun isUsefulAuthUrl(url: String): Boolean {
            if (!url.startsWith("https://")) return false
            val lower = url.lowercase()
            return !lower.contains("models.dev") &&
                !lower.contains("github.com/anomalyco") &&
                !lower.contains("github.com/openai/codex")
        }

        internal fun extractDeviceCode(cleaned: String): String? {
            // Prefer explicit device code patterns like XXXX-XXXX or XXXXX-XXXX
            return DEVICE_CODE_REGEX.findAll(cleaned)
                .map { it.groupValues[1] }
                .lastOrNull { code -> code.any { it.isDigit() } || code.length >= 9 }
        }
    }
}
