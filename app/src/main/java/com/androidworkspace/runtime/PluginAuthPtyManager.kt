package com.androidworkspace.runtime

import android.content.Context
import android.system.Os
import com.androidworkspace.service.ChatLogger
import com.androidworkspace.ui.i18n.AppLocalization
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
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream

sealed class PluginAuthPhase {
    data object Idle : PluginAuthPhase()
    data class Preparing(
        val pluginId: String,
        val pluginName: String,
        val statusLabel: String
    ) : PluginAuthPhase()
    data class AwaitingBrowser(
        val pluginId: String,
        val pluginName: String,
        val url: String,
        val deviceCode: String? = null,
        val statusLabel: String,
        val allowsCodePaste: Boolean = true,
        val lastCliLine: String? = null
    ) : PluginAuthPhase()
    data class SubmittingCode(
        val pluginId: String,
        val pluginName: String,
        val statusLabel: String
    ) : PluginAuthPhase()
    data class Completed(
        val pluginId: String,
        val pluginName: String,
        val message: String
    ) : PluginAuthPhase()
    data class Error(
        val pluginId: String,
        val pluginName: String,
        val message: String,
        val canRetry: Boolean = true
    ) : PluginAuthPhase()
}

internal data class McpRowMatch(
    val offsetFromSelected: Int,
    val isAlreadyAuthed: Boolean,
    val needsAuth: Boolean
)

/**
 * Orchestrates headless PTY-backed installation and OAuth / device-code authentication
 * for Antigravity Marketplace plugins (Google Workspace, GitHub, and partner MCP servers).
 */
class PluginAuthPtyManager(context: Context) {

    private val appContext = context.applicationContext
    private val logger = ChatLogger.getInstance(appContext)
    private val bootstrapper = EnvironmentBootstrapper(appContext)
    private val glibcManager = GlibcSymlinkManager(appContext)
    private val processManager = AgyProcessManager(glibcManager, bootstrapper)
    private val homeDir = bootstrapper.homeDir

    private val sessionMutex = Mutex()
    private val generationCounter = AtomicLong(0L)
    private val bufferLock = Any()
    private val outputBuffer = StringBuilder()

    @Volatile
    private var activeSession: PtySession? = null
    private var activePluginId: String = ""
    private var activePluginName: String = ""
    private var launchJob: Job? = null
    private var outputJob: Job? = null
    private var watcherJob: Job? = null
    private var submitJob: Job? = null
    private var automationJob: Job? = null

    private val _phase = MutableStateFlow<PluginAuthPhase>(PluginAuthPhase.Idle)
    val phase: StateFlow<PluginAuthPhase> = _phase.asStateFlow()

    @Volatile
    private var lastSubmittedUrl: String? = null

    @Volatile
    private var ghEnterSent = false

    @Volatile
    private var slashCommandSent = false

    @Volatile
    private var pluginFilterTyped = false

    @Volatile
    private var pluginExpanded = false

    @Volatile
    private var signInTriggered = false

    @Volatile
    private var mcpRowSelected = false

    @Volatile
    private var mcpAuthTriggered = false

    fun resetToIdle() {
        terminate()
        _phase.value = PluginAuthPhase.Idle
    }

    fun startConnect(
        scope: CoroutineScope,
        entry: MarketplacePluginEntry,
        isAlreadyInstalled: Boolean,
        onRefreshNeeded: () -> Unit
    ) {
        terminate()
        val generation = generationCounter.incrementAndGet()
        activePluginId = entry.id
        activePluginName = entry.displayName
        resetAutomationFlags()

        _phase.value = PluginAuthPhase.Preparing(
            pluginId = entry.id,
            pluginName = entry.displayName,
            statusLabel = tr(
                "Preparing ${entry.displayName}...",
                "Preparando ${entry.displayName}..."
            )
        )

        launchJob = scope.launch(Dispatchers.IO) {
            try {
                if (!glibcManager.isEngineInstalled()) {
                    emitError(
                        generation,
                        entry.id,
                        entry.displayName,
                        tr(
                            "Antigravity engine is not installed. Install it in Engine Hub first.",
                            "O motor Antigravity não está instalado. Instale-o primeiro no Hub de Motores."
                        )
                    )
                    return@launch
                }

                // Step A: Install plugin if missing
                if (!isAlreadyInstalled) {
                    updatePreparing(
                        generation,
                        entry.id,
                        entry.displayName,
                        tr(
                            "Installing ${entry.displayName}...",
                            "Instalando ${entry.displayName}..."
                        )
                    )
                    val installRes = processManager.executeWithTimeout(60_000L, "plugin", "install", entry.installTarget)
                    if (!isActive || generationCounter.get() != generation) return@launch
                    if (installRes.exitCode != 0) {
                        val rawErr = installRes.stderr.ifBlank { installRes.stdout }
                            .ifBlank { "exit ${installRes.exitCode}" }
                        emitError(
                            generation,
                            entry.id,
                            entry.displayName,
                            tr(
                                "Failed to install ${entry.displayName}: ${sanitizeForDisplay(rawErr)}",
                                "Falha ao instalar ${entry.displayName}: ${sanitizeForDisplay(rawErr)}"
                            )
                        )
                        return@launch
                    }
                    onRefreshNeeded()
                }

                if (entry.authMode == PluginAuthMode.NONE) {
                    emitCompleted(
                        generation,
                        entry.id,
                        entry.displayName,
                        tr(
                            "${entry.displayName} installed and ready.",
                            "${entry.displayName} instalado e pronto para uso."
                        )
                    )
                    return@launch
                }

                // Step B: Launch appropriate real auth flow
                when (entry.authMode) {
                    PluginAuthMode.GITHUB_DEVICE_FLOW ->
                        runGithubDeviceAuth(scope, generation, entry, onRefreshNeeded)
                    PluginAuthMode.AGY_PLUGIN_OAUTH ->
                        runAgyPluginOAuth(scope, generation, entry, onRefreshNeeded)
                    PluginAuthMode.AGY_MCP_OAUTH -> {
                        val targets = listOfNotNull(
                            entry.mcpServerKey,
                            entry.id,
                            entry.mcpServerKey?.let { "${entry.id}_$it" }
                        ).distinct()
                        runAgyMcpOAuth(scope, generation, entry.id, entry.displayName, targets, onRefreshNeeded)
                    }
                    PluginAuthMode.NONE -> Unit
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.logError("PLUGIN_AUTH", "Failed connecting ${entry.id}: ${e.message}", e)
                emitError(
                    generation,
                    entry.id,
                    entry.displayName,
                    sanitizeForDisplay(
                        e.message ?: tr(
                            "Unexpected error while connecting ${entry.displayName}.",
                            "Erro inesperado ao conectar ${entry.displayName}."
                        )
                    )
                )
            }
        }
    }

    fun startMcpServerAuth(
        scope: CoroutineScope,
        serverName: String,
        displayName: String = serverName,
        onRefreshNeeded: () -> Unit
    ) {
        terminate()
        val generation = generationCounter.incrementAndGet()
        activePluginId = serverName
        activePluginName = displayName
        resetAutomationFlags()

        _phase.value = PluginAuthPhase.Preparing(
            pluginId = serverName,
            pluginName = displayName,
            statusLabel = tr(
                "Starting OAuth sign-in for $displayName...",
                "Iniciando login OAuth para $displayName..."
            )
        )

        launchJob = scope.launch(Dispatchers.IO) {
            try {
                if (!glibcManager.isEngineInstalled()) {
                    emitError(
                        generation,
                        serverName,
                        displayName,
                        tr(
                            "Antigravity engine is not installed.",
                            "O motor Antigravity não está instalado."
                        )
                    )
                    return@launch
                }
                runAgyMcpOAuth(
                    scope = scope,
                    generation = generation,
                    pluginId = serverName,
                    displayName = displayName,
                    targetServerNames = listOf(serverName),
                    onRefreshNeeded = onRefreshNeeded
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                emitError(
                    generation,
                    serverName,
                    displayName,
                    sanitizeForDisplay(e.message ?: tr("OAuth failed.", "Falha no OAuth."))
                )
            }
        }
    }

    fun submitCode(rawInput: String) {
        val prepared = prepareSubmittedCode(rawInput)
        val generation = generationCounter.get()
        if (prepared.isEmpty()) {
            emitError(
                generation,
                activePluginId,
                activePluginName,
                tr(
                    "Authorization code cannot be empty.",
                    "O código de autorização não pode ficar vazio."
                )
            )
            return
        }

        val session = activeSession
        if (session == null || !session.isAlive) {
            emitError(
                generation,
                activePluginId,
                activePluginName,
                tr(
                    "Authentication session expired. Tap Try Again to start a new login.",
                    "A sessão de autenticação expirou. Toque em Tentar novamente."
                )
            )
            return
        }

        _phase.value = PluginAuthPhase.SubmittingCode(
            pluginId = activePluginId,
            pluginName = activePluginName,
            statusLabel = tr(
                "Verifying authorization code...",
                "Verificando código de autorização..."
            )
        )
        logger.logProcess("PLUGIN_AUTH", "Submitting auth code (${prepared.length} chars, [REDACTED]) for $activePluginId")

        // Best-effort loopback HTTP forwarding if the user pasted a local callback URL
        if (isLoopbackCallbackUrl(prepared)) {
            val callbackUrl = prepared
            Thread {
                runCatching {
                    val conn = (URL(callbackUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 2500
                        readTimeout = 2500
                        instanceFollowRedirects = false
                    }
                    try {
                        conn.responseCode
                    } finally {
                        conn.disconnect()
                    }
                }
            }.start()
        }

        session.write("$prepared\r")

        submitJob?.cancel()
        val waitingUrl = lastSubmittedUrl.orEmpty()
        val pluginId = activePluginId
        val pluginName = activePluginName
        val parentScope = launchJob
        submitJob = CoroutineScope(Dispatchers.IO).launch {
            delay(25_000L)
            if (generationCounter.get() == generation && _phase.value is PluginAuthPhase.SubmittingCode) {
                val tail = extractLastMeaningfulLine()
                if (waitingUrl.isNotBlank() && activeSession?.isAlive == true) {
                    _phase.value = PluginAuthPhase.AwaitingBrowser(
                        pluginId = pluginId,
                        pluginName = pluginName,
                        url = waitingUrl,
                        deviceCode = null,
                        statusLabel = tr(
                            "Still waiting for confirmation. Check the code or try opening the browser link again.",
                            "Ainda aguardando confirmação. Confira o código ou abra o link novamente."
                        ),
                        allowsCodePaste = true,
                        lastCliLine = tail
                    )
                } else {
                    emitError(
                        generation,
                        pluginId,
                        pluginName,
                        tail ?: tr(
                            "Authorization timed out or code was rejected. Try again.",
                            "Tempo esgotado ou código rejeitado. Tente novamente."
                        )
                    )
                }
            }
            if (parentScope?.isCancelled == true) return@launch
        }
    }

    fun terminate() {
        generationCounter.incrementAndGet()
        launchJob?.cancel()
        launchJob = null
        outputJob?.cancel()
        outputJob = null
        watcherJob?.cancel()
        watcherJob = null
        submitJob?.cancel()
        submitJob = null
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
        resetAutomationFlags()
    }

    private fun resetAutomationFlags() {
        lastSubmittedUrl = null
        ghEnterSent = false
        slashCommandSent = false
        pluginFilterTyped = false
        pluginExpanded = false
        signInTriggered = false
        mcpRowSelected = false
        mcpAuthTriggered = false
    }

    private suspend fun runGithubDeviceAuth(
        scope: CoroutineScope,
        generation: Long,
        entry: MarketplacePluginEntry,
        onRefreshNeeded: () -> Unit
    ) {
        updatePreparing(
            generation,
            entry.id,
            entry.displayName,
            tr("Preparing GitHub CLI (gh)...", "Preparando CLI do GitHub (gh)...")
        )
        val ghBinary = ensureGithubCliBinary().getOrElse { err ->
            emitError(
                generation,
                entry.id,
                entry.displayName,
                tr(
                    "Could not prepare GitHub CLI: ${err.message}",
                    "Não foi possível preparar a CLI do GitHub: ${err.message}"
                )
            )
            return
        }
        if (!scope.isActive || generationCounter.get() != generation) return

        val hostsFile = File(homeDir, ".config/gh/hosts.yml")
        val baselineMtime = if (hostsFile.exists()) hostsFile.lastModified() else 0L
        val baselineLen = if (hostsFile.exists()) hostsFile.length() else 0L

        updatePreparing(
            generation,
            entry.id,
            entry.displayName,
            tr("Starting GitHub device sign-in...", "Iniciando login via dispositivo GitHub...")
        )

        val command = ProotRunner.buildProotEngineCommand(
            context = appContext,
            loaderPath = "",
            libraryPath = "",
            enginePath = ghBinary.absolutePath,
            engineArgs = listOf("auth", "login", "--hostname", "github.com", "--git-protocol", "https", "--web"),
            workingDir = homeDir.absolutePath
        )

        val envMap = ProotRunner.getProotEngineEnvironment(appContext).toMutableMap()
        envMap["HOME"] = homeDir.absolutePath
        envMap["BROWSER"] = "echo"
        envMap["GH_BROWSER"] = "echo"
        envMap["GH_PROMPT_DISABLED"] = "0"
        envMap["GODEBUG"] = "netdns=go"

        spawnPtySession(
            scope = scope,
            generation = generation,
            command = command,
            envMap = envMap,
            onChunk = { raw, cleaned ->
                handleGithubOutput(raw, cleaned, generation, entry)
            },
            onExit = { code ->
                if (generationCounter.get() != generation) return@spawnPtySession
                val updated = isFileUpdated(hostsFile, baselineMtime, baselineLen) && hostsFile.length() > 0L
                val raw = synchronized(bufferLock) { outputBuffer.toString() }
                if (updated || (code == 0 && isAuthSuccessOutput(cleanAnsi(raw)))) {
                    emitCompleted(
                        generation,
                        entry.id,
                        entry.displayName,
                        tr("GitHub connected successfully!", "GitHub conectado com sucesso!")
                    )
                    onRefreshNeeded()
                } else if (_phase.value !is PluginAuthPhase.Completed) {
                    val tail = extractLastMeaningfulLine()
                    emitError(
                        generation,
                        entry.id,
                        entry.displayName,
                        tail ?: tr(
                            "GitHub login exited (code $code) before credentials were saved.",
                            "O login do GitHub encerrou (código $code) antes de salvar as credenciais."
                        )
                    )
                }
            },
            onWatchTick = {
                val updated = isFileUpdated(hostsFile, baselineMtime, baselineLen) &&
                    runCatching { hostsFile.readText(Charsets.UTF_8) }.getOrDefault("")
                        .let { it.contains("oauth_token:", ignoreCase = true) || it.contains("user:", ignoreCase = true) }
                if (updated) {
                    emitCompleted(
                        generation,
                        entry.id,
                        entry.displayName,
                        tr("GitHub connected successfully!", "GitHub conectado com sucesso!")
                    )
                    onRefreshNeeded()
                    activeSession?.terminate(gracePeriodMs = 400L)
                    true
                } else {
                    false
                }
            }
        )
    }

    private fun handleGithubOutput(
        raw: String,
        cleaned: String,
        generation: Long,
        entry: MarketplacePluginEntry
    ) {
        if (generationCounter.get() != generation) return
        val deviceCode = extractDeviceCode(cleaned)
        val url = extractOAuthUrl(raw, cleaned) ?: if (deviceCode != null) GITHUB_DEVICE_URL else null

        if (!ghEnterSent && cleaned.contains("Press Enter", ignoreCase = true)) {
            ghEnterSent = true
            activeSession?.write("\r")
        }

        if (!url.isNullOrBlank() && deviceCode != null) {
            val current = _phase.value as? PluginAuthPhase.AwaitingBrowser
            if (current == null || current.deviceCode != deviceCode || current.url != url) {
                lastSubmittedUrl = url
                _phase.value = PluginAuthPhase.AwaitingBrowser(
                    pluginId = entry.id,
                    pluginName = entry.displayName,
                    url = url,
                    deviceCode = deviceCode,
                    statusLabel = tr(
                        "Copy code $deviceCode, open GitHub in the browser, and paste it to connect.",
                        "Copie o código $deviceCode, abra o GitHub no navegador e cole para conectar."
                    ),
                    allowsCodePaste = false,
                    lastCliLine = extractLastMeaningfulLine()
                )
            }
        }
    }

    private suspend fun runAgyPluginOAuth(
        scope: CoroutineScope,
        generation: Long,
        entry: MarketplacePluginEntry,
        onRefreshNeeded: () -> Unit
    ) {
        val baseline = snapshotAuthFiles(homeDir)
        updatePreparing(
            generation,
            entry.id,
            entry.displayName,
            tr(
                "Opening ${entry.displayName} OAuth flow in Antigravity...",
                "Abrindo login OAuth de ${entry.displayName} no Antigravity..."
            )
        )

        val command = ProotRunner.buildProotEngineCommand(
            context = appContext,
            loaderPath = glibcManager.getLoaderPath(),
            libraryPath = glibcManager.getLibraryPath(),
            enginePath = glibcManager.getEnginePath(),
            engineArgs = emptyList(),
            workingDir = homeDir.absolutePath
        )
        val envMap = ProotRunner.getProotEngineEnvironment(appContext).toMutableMap()
        envMap["HOME"] = homeDir.absolutePath
        envMap["NO_BROWSER"] = "1"
        envMap["BROWSER"] = "echo"
        envMap["AGY_AUTO_UPDATE"] = "0"
        envMap["GODEBUG"] = "netdns=go"

        spawnPtySession(
            scope = scope,
            generation = generation,
            command = command,
            envMap = envMap,
            onChunk = { raw, cleaned ->
                handleAgyPluginOutput(scope, raw, cleaned, generation, entry, onRefreshNeeded)
            },
            onExit = { code ->
                if (generationCounter.get() != generation) return@spawnPtySession
                if (hasAuthFilesChanged(homeDir, baseline)) {
                    emitCompleted(
                        generation,
                        entry.id,
                        entry.displayName,
                        tr(
                            "${entry.displayName} connected successfully!",
                            "${entry.displayName} conectado com sucesso!"
                        )
                    )
                    onRefreshNeeded()
                } else if (_phase.value !is PluginAuthPhase.Completed) {
                    val tail = extractLastMeaningfulLine()
                    emitError(
                        generation,
                        entry.id,
                        entry.displayName,
                        tail ?: tr(
                            "Sign-in ended (code $code). You can retry or complete login in Terminal.",
                            "O login encerrou (código $code). Tente novamente ou use o Terminal."
                        )
                    )
                }
            },
            onWatchTick = {
                val raw = synchronized(bufferLock) { outputBuffer.toString() }
                if (hasAuthFilesChanged(homeDir, baseline) || isAuthSuccessOutput(cleanAnsi(raw))) {
                    emitCompleted(
                        generation,
                        entry.id,
                        entry.displayName,
                        tr(
                            "${entry.displayName} connected successfully!",
                            "${entry.displayName} conectado com sucesso!"
                        )
                    )
                    onRefreshNeeded()
                    activeSession?.terminate(gracePeriodMs = 400L)
                    true
                } else {
                    false
                }
            }
        )

        // Fallback timer if CLI prompt string wasn't matched automatically
        automationJob = scope.launch(Dispatchers.IO) {
            delay(3200L)
            if (isActive && generationCounter.get() == generation && !slashCommandSent && activeSession?.isAlive == true) {
                slashCommandSent = true
                activeSession?.write("/plugin\r")
            }
            delay(2800L)
            if (isActive && generationCounter.get() == generation && !pluginFilterTyped && activeSession?.isAlive == true) {
                pluginFilterTyped = true
                activeSession?.write(entry.id)
                delay(550L)
                pluginExpanded = true
                activeSession?.write("\r")
            }
        }
    }

    private fun handleAgyPluginOutput(
        scope: CoroutineScope,
        raw: String,
        cleaned: String,
        generation: Long,
        entry: MarketplacePluginEntry,
        onRefreshNeeded: () -> Unit
    ) {
        if (generationCounter.get() != generation) return

        // Always detect auth success immediately
        if (isAuthSuccessOutput(cleaned)) {
            emitCompleted(
                generation,
                entry.id,
                entry.displayName,
                tr("${entry.displayName} connected!", "${entry.displayName} conectado!")
            )
            onRefreshNeeded()
            activeSession?.terminate(gracePeriodMs = 400L)
            return
        }

        // Always inspect for OAuth URL first
        val url = extractOAuthUrl(raw, cleaned)
        if (!url.isNullOrBlank()) {
            if (url != lastSubmittedUrl) {
                lastSubmittedUrl = url
                submitJob?.cancel()
                _phase.value = PluginAuthPhase.AwaitingBrowser(
                    pluginId = entry.id,
                    pluginName = entry.displayName,
                    url = url,
                    deviceCode = null,
                    statusLabel = tr(
                        "Finish signing in to ${entry.authProviderLabelEn.ifBlank { entry.displayName }} in the browser. If it doesn't return automatically, paste the login code below.",
                        "Conclua o login de ${entry.authProviderLabelPt.ifBlank { entry.displayName }} no navegador. Se não voltar automaticamente, cole o código abaixo."
                    ),
                    allowsCodePaste = true,
                    lastCliLine = extractLastMeaningfulLine()
                )
            }
            return
        }

        val lower = cleaned.lowercase(Locale.ROOT)

        if (!slashCommandSent &&
            (lower.contains("type a message") || lower.contains("shortcuts") || lower.contains("? for help") ||
                cleaned.contains("> ") || cleaned.contains("❯"))
        ) {
            slashCommandSent = true
            scope.launch(Dispatchers.IO) {
                delay(250L)
                if (generationCounter.get() == generation) {
                    activeSession?.write("/plugin\r")
                }
            }
            return
        }

        if (slashCommandSent && !pluginFilterTyped &&
            (lower.contains("installed") || lower.contains("discover") || lower.contains("plugins"))
        ) {
            pluginFilterTyped = true
            scope.launch(Dispatchers.IO) {
                delay(450L)
                if (generationCounter.get() == generation) {
                    activeSession?.write(entry.id)
                    delay(550L)
                    pluginExpanded = true
                    activeSession?.write("\r")
                }
            }
            return
        }

        if (pluginExpanded && !signInTriggered &&
            (lower.contains("sign in") || lower.contains("needs sign-in") || lower.contains("not connected"))
        ) {
            signInTriggered = true
            scope.launch(Dispatchers.IO) {
                delay(350L)
                if (generationCounter.get() == generation) {
                    activeSession?.write("\r")
                    delay(2400L)
                    if (generationCounter.get() == generation && lastSubmittedUrl == null && activeSession?.isAlive == true) {
                        // Some layouts place Sign in one row below header inside expanded details
                        activeSession?.write("\u001b[B\r")
                    }
                }
            }
        }
    }

    private suspend fun runAgyMcpOAuth(
        scope: CoroutineScope,
        generation: Long,
        pluginId: String,
        displayName: String,
        targetServerNames: List<String>,
        onRefreshNeeded: () -> Unit
    ) {
        val baseline = snapshotAuthFiles(homeDir)
        updatePreparing(
            generation,
            pluginId,
            displayName,
            tr(
                "Opening $displayName MCP OAuth flow...",
                "Abrindo login OAuth MCP de $displayName..."
            )
        )

        val command = ProotRunner.buildProotEngineCommand(
            context = appContext,
            loaderPath = glibcManager.getLoaderPath(),
            libraryPath = glibcManager.getLibraryPath(),
            enginePath = glibcManager.getEnginePath(),
            engineArgs = emptyList(),
            workingDir = homeDir.absolutePath
        )
        val envMap = ProotRunner.getProotEngineEnvironment(appContext).toMutableMap()
        envMap["HOME"] = homeDir.absolutePath
        envMap["NO_BROWSER"] = "1"
        envMap["BROWSER"] = "echo"
        envMap["AGY_AUTO_UPDATE"] = "0"
        envMap["GODEBUG"] = "netdns=go"

        spawnPtySession(
            scope = scope,
            generation = generation,
            command = command,
            envMap = envMap,
            onChunk = { raw, cleaned ->
                handleAgyMcpOutput(scope, raw, cleaned, generation, pluginId, displayName, targetServerNames, onRefreshNeeded)
            },
            onExit = { code ->
                if (generationCounter.get() != generation) return@spawnPtySession
                if (hasAuthFilesChanged(homeDir, baseline)) {
                    emitCompleted(
                        generation,
                        pluginId,
                        displayName,
                        tr("$displayName connected successfully!", "$displayName conectado com sucesso!")
                    )
                    onRefreshNeeded()
                } else if (_phase.value !is PluginAuthPhase.Completed) {
                    val tail = extractLastMeaningfulLine()
                    emitError(
                        generation,
                        pluginId,
                        displayName,
                        tail ?: tr(
                            "MCP OAuth ended (code $code). You can retry or use Terminal.",
                            "O OAuth MCP encerrou (código $code). Tente novamente ou use o Terminal."
                        )
                    )
                }
            },
            onWatchTick = {
                val raw = synchronized(bufferLock) { outputBuffer.toString() }
                if (hasAuthFilesChanged(homeDir, baseline) || isAuthSuccessOutput(cleanAnsi(raw))) {
                    emitCompleted(
                        generation,
                        pluginId,
                        displayName,
                        tr("$displayName connected successfully!", "$displayName conectado com sucesso!")
                    )
                    onRefreshNeeded()
                    activeSession?.terminate(gracePeriodMs = 400L)
                    true
                } else {
                    false
                }
            }
        )

        automationJob = scope.launch(Dispatchers.IO) {
            delay(3200L)
            if (isActive && generationCounter.get() == generation && !slashCommandSent && activeSession?.isAlive == true) {
                slashCommandSent = true
                activeSession?.write("/mcp\r")
            }
        }
    }

    private fun handleAgyMcpOutput(
        scope: CoroutineScope,
        raw: String,
        cleaned: String,
        generation: Long,
        pluginId: String,
        displayName: String,
        targetServerNames: List<String>,
        onRefreshNeeded: () -> Unit
    ) {
        if (generationCounter.get() != generation) return

        if (isAuthSuccessOutput(cleaned)) {
            emitCompleted(
                generation,
                pluginId,
                displayName,
                tr("$displayName connected!", "$displayName conectado!")
            )
            onRefreshNeeded()
            activeSession?.terminate(gracePeriodMs = 400L)
            return
        }

        val url = extractOAuthUrl(raw, cleaned)
        if (!url.isNullOrBlank()) {
            if (url != lastSubmittedUrl) {
                lastSubmittedUrl = url
                submitJob?.cancel()
                _phase.value = PluginAuthPhase.AwaitingBrowser(
                    pluginId = pluginId,
                    pluginName = displayName,
                    url = url,
                    deviceCode = null,
                    statusLabel = tr(
                        "Authorize $displayName in the browser. If the app doesn't connect automatically, paste the login code below.",
                        "Autorize $displayName no navegador. Se não conectar automaticamente, cole o código abaixo."
                    ),
                    allowsCodePaste = true,
                    lastCliLine = extractLastMeaningfulLine()
                )
            }
            return
        }

        val lower = cleaned.lowercase(Locale.ROOT)
        if (!slashCommandSent &&
            (lower.contains("type a message") || lower.contains("shortcuts") || lower.contains("? for help") ||
                cleaned.contains("> ") || cleaned.contains("❯"))
        ) {
            slashCommandSent = true
            scope.launch(Dispatchers.IO) {
                delay(250L)
                if (generationCounter.get() == generation) {
                    activeSession?.write("/mcp\r")
                }
            }
            return
        }

        if (slashCommandSent && !mcpRowSelected &&
            (lower.contains("configured") || lower.contains("plugins") || lower.contains("auth needed") || lower.contains("authed"))
        ) {
            val match = findMcpServerRowOffset(cleaned, targetServerNames)
            if (match != null) {
                mcpRowSelected = true
                if (match.isAlreadyAuthed && !match.needsAuth) {
                    emitCompleted(
                        generation,
                        pluginId,
                        displayName,
                        tr("$displayName is already connected.", "$displayName já está conectado.")
                    )
                    onRefreshNeeded()
                    activeSession?.terminate(gracePeriodMs = 400L)
                    return
                }
                scope.launch(Dispatchers.IO) {
                    delay(200L)
                    if (match.offsetFromSelected > 0) {
                        repeat(match.offsetFromSelected) {
                            if (generationCounter.get() != generation) return@launch
                            activeSession?.write("\u001b[B")
                            delay(80L)
                        }
                    } else if (match.offsetFromSelected < 0) {
                        repeat(-match.offsetFromSelected) {
                            if (generationCounter.get() != generation) return@launch
                            activeSession?.write("\u001b[A")
                            delay(80L)
                        }
                    }
                    delay(250L)
                    if (generationCounter.get() == generation) {
                        activeSession?.write("\r")
                    }
                }
            }
            return
        }

        if (mcpRowSelected && !mcpAuthTriggered && lower.contains("authenticate")) {
            mcpAuthTriggered = true
            scope.launch(Dispatchers.IO) {
                delay(300L)
                // /mcp action strip typically lists: Restart | Disable/Enable | Authenticate | Sign Out
                val menuOffset = findAuthenticateActionOffset(cleaned)
                repeat(menuOffset) {
                    if (generationCounter.get() != generation) return@launch
                    activeSession?.write("\u001b[C")
                    delay(120L)
                }
                if (generationCounter.get() == generation) {
                    activeSession?.write("\r")
                }
            }
        }
    }

    private fun spawnPtySession(
        scope: CoroutineScope,
        generation: Long,
        command: List<String>,
        envMap: MutableMap<String, String>,
        onChunk: (raw: String, cleaned: String) -> Unit,
        onExit: (code: Int) -> Unit,
        onWatchTick: () -> Boolean
    ) {
        sessionMutex.tryLock()
        try {
            bootstrapper.setupFilesystem().getOrThrow()
            glibcManager.ensureSymlinks().getOrThrow()
            bootstrapper.clearedVars.forEach { envMap.remove(it) }
            envMap.remove("LD_LIBRARY_PATH")
            envMap["TERM"] = "xterm-256color"
            envMap["COLORTERM"] = "truecolor"

            val argv = if (command.size > 1) command.drop(1).toTypedArray() else emptyArray()
            val envp = envMap.map { "${it.key}=${it.value}" }.toTypedArray()

            val pty = PtyNative.forkPty(
                rows = 52,
                cols = 120,
                command = command.first(),
                argv = argv,
                envp = envp,
                cwd = homeDir.absolutePath
            ) ?: throw IllegalStateException("Failed to allocate PTY for plugin auth")

            val session = PtySession(
                sessionId = UUID.randomUUID().toString(),
                masterFd = pty[0],
                pid = pty[1],
                scope = scope,
                onExit = onExit
            )

            if (!scope.isActive || generationCounter.get() != generation) {
                session.terminate(gracePeriodMs = 400L)
                return
            }

            activeSession = session

            outputJob = scope.launch(Dispatchers.IO) {
                session.outputFlow.collect { chunk ->
                    if (generationCounter.get() != generation) return@collect
                    val raw = synchronized(bufferLock) {
                        outputBuffer.append(chunk)
                        if (outputBuffer.length > 49_152) {
                            outputBuffer.delete(0, 24_576)
                        }
                        outputBuffer.toString()
                    }
                    onChunk(raw, cleanAnsi(raw))
                }
            }

            watcherJob = scope.launch(Dispatchers.IO) {
                while (isActive && generationCounter.get() == generation) {
                    delay(900L)
                    if (onWatchTick()) break
                }
            }
        } finally {
            if (sessionMutex.isLocked) {
                runCatching { sessionMutex.unlock() }
            }
        }
    }

    private fun ensureGithubCliBinary(): Result<File> = runCatching {
        val binDir = File(homeDir, ".gemini/antigravity/plugin_data/github/bin")
        val target = File(binDir, "gh-$GH_VERSION")
        if (target.exists() && target.isFile && target.length() > 1_000_000L && target.canExecute()) {
            ensureGhSymlinks(target)
            return@runCatching target
        }
        binDir.mkdirs()
        val archiveFile = File(bootstrapper.tmpDir, "gh_${GH_VERSION}_linux_arm64.tar.gz")
        val tmpBinary = File(binDir, ".gh-$GH_VERSION.tmp")
        try {
            val conn = (URL(GH_DOWNLOAD_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            val digest = MessageDigest.getInstance("SHA-256")
            conn.inputStream.use { input ->
                FileOutputStream(archiveFile).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        digest.update(buf, 0, n)
                        out.write(buf, 0, n)
                    }
                }
            }
            conn.disconnect()
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            require(actualSha == GH_ARM64_SHA256) {
                "SHA-256 mismatch for gh archive (got $actualSha)"
            }
            extractEntryFromTarGz(archiveFile, "bin/gh", tmpBinary)
            tmpBinary.setReadable(true, true)
            tmpBinary.setWritable(true, true)
            tmpBinary.setExecutable(true, true)
            if (target.exists()) target.delete()
            check(tmpBinary.renameTo(target)) { "Failed moving gh binary into place" }
            ensureGhSymlinks(target)
            target
        } finally {
            runCatching { archiveFile.delete() }
            if (tmpBinary.exists()) runCatching { tmpBinary.delete() }
        }
    }

    private fun ensureGhSymlinks(target: File) {
        val candidates = listOf(
            File(homeDir, ".gemini/antigravity/bin/gh"),
            File(bootstrapper.binDir, "gh")
        )
        for (link in candidates) {
            runCatching {
                link.parentFile?.mkdirs()
                if (Files.isSymbolicLink(link.toPath()) || link.exists()) {
                    Files.deleteIfExists(link.toPath())
                }
                Os.symlink(target.absolutePath, link.absolutePath)
            }
        }
    }

    private fun extractEntryFromTarGz(archive: File, suffixPath: String, dest: File) {
        var found = false
        BufferedInputStream(archive.inputStream()).use { bis ->
            GZIPInputStream(bis).use { gzis ->
                val header = ByteArray(512)
                val skipBuf = ByteArray(32 * 1024)
                while (true) {
                    var readHeader = 0
                    while (readHeader < 512) {
                        val r = gzis.read(header, readHeader, 512 - readHeader)
                        if (r == -1) break
                        readHeader += r
                    }
                    if (readHeader < 512 || header.all { it == 0.toByte() }) break
                    val name = String(header, 0, 100, Charsets.US_ASCII).trim('\u0000', ' ')
                    val sizeStr = String(header, 124, 12, Charsets.US_ASCII).trim('\u0000', ' ')
                    val size = runCatching { sizeStr.toLong(8) }.getOrDefault(0L)
                    val padding = if (size % 512L != 0L) 512L - (size % 512L) else 0L
                    if (name.endsWith(suffixPath) && size > 1_000_000L && !name.contains("..")) {
                        var remaining = size
                        FileOutputStream(dest).use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (remaining > 0L) {
                                val n = gzis.read(buf, 0, minOf(remaining, buf.size.toLong()).toInt())
                                if (n == -1) break
                                out.write(buf, 0, n)
                                remaining -= n
                            }
                        }
                        check(remaining == 0L) { "Truncated gh binary in archive" }
                        found = true
                        break
                    } else {
                        var toSkip = size + padding
                        while (toSkip > 0L) {
                            val n = gzis.read(skipBuf, 0, minOf(toSkip, skipBuf.size.toLong()).toInt())
                            if (n == -1) break
                            toSkip -= n
                        }
                    }
                }
            }
        }
        check(found) { "Entry $suffixPath not found in gh archive" }
    }

    private fun extractLastMeaningfulLine(): String? {
        val raw = synchronized(bufferLock) { outputBuffer.toString() }
        return cleanAnsi(raw)
            .lines()
            .map { it.trim() }
            .filter {
                it.isNotBlank() &&
                    !it.startsWith("proot info", ignoreCase = true) &&
                    !it.startsWith("proot warning", ignoreCase = true)
            }
            .lastOrNull()
            ?.let { sanitizeForDisplay(it).take(160) }
    }

    private fun updatePreparing(generation: Long, pluginId: String, pluginName: String, label: String) {
        if (generationCounter.get() == generation) {
            _phase.value = PluginAuthPhase.Preparing(pluginId, pluginName, label)
        }
    }

    private fun emitCompleted(generation: Long, pluginId: String, pluginName: String, message: String) {
        submitJob?.cancel()
        if (generationCounter.get() == generation) {
            _phase.value = PluginAuthPhase.Completed(pluginId, pluginName, message)
        }
    }

    private fun emitError(generation: Long, pluginId: String, pluginName: String, message: String) {
        submitJob?.cancel()
        if (generationCounter.get() == generation) {
            _phase.value = PluginAuthPhase.Error(pluginId, pluginName, message)
        }
    }

    private fun tr(en: String, pt: String): String = AppLocalization.tr(appContext, en, pt)

    private fun isFileUpdated(file: File, baselineMtime: Long, baselineLen: Long): Boolean {
        if (!file.exists()) return false
        return file.lastModified() > baselineMtime || file.length() != baselineLen
    }

    private fun snapshotAuthFiles(home: File): Map<String, Pair<Long, Long>> {
        val map = LinkedHashMap<String, Pair<Long, Long>>()
        val roots = listOf(
            File(home, ".gemini/antigravity"),
            File(home, ".config/gh")
        )
        for (root in roots) {
            if (!root.exists()) continue
            root.walkTopDown().maxDepth(3).forEach { f ->
                if (!f.isFile) return@forEach
                val lower = f.name.lowercase(Locale.ROOT)
                if (lower.contains("token") || lower.contains("oauth") || lower.contains("cred") || lower == "hosts.yml") {
                    map[f.absolutePath] = f.lastModified() to f.length()
                }
            }
        }
        return map
    }

    private fun hasAuthFilesChanged(home: File, baseline: Map<String, Pair<Long, Long>>): Boolean {
        val current = snapshotAuthFiles(home)
        return current.any { (path, pair) ->
            val old = baseline[path]
            pair.second > 0L && (old == null || pair.first > old.first || pair.second != old.second)
        }
    }

    private fun findAuthenticateActionOffset(cleaned: String): Int {
        val actionLine = cleaned.lines().lastOrNull {
            it.contains("Authenticate", ignoreCase = true) && it.contains("Restart", ignoreCase = true)
        } ?: return 2
        val tokens = actionLine.split(Regex("""\s{2,}|\||\u00b7"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val idx = tokens.indexOfFirst { it.contains("Authenticate", ignoreCase = true) }
        return if (idx >= 0) idx else 2
    }

    companion object {
        const val GH_VERSION = "2.103.3"
        const val GH_DOWNLOAD_URL =
            "https://github.com/cli/cli/releases/download/v$GH_VERSION/gh_${GH_VERSION}_linux_arm64.tar.gz"
        const val GH_ARM64_SHA256 =
            "ee32df2323c8847f5fac6cb6b4b69ca75828e9329a8f22f677021f7b3306ce63"
        const val GITHUB_DEVICE_URL = "https://github.com/login/device"

        private val OSC8_REGEX = Regex("""\x1b\]8;[^\x07;]*;([^\x07\x1b]+)\x07""")
        private val OSC_REGEX = Regex("""\x1b\][^\x07\x1b]*(?:\x07|\x1b\\)""")
        private val ANSI_CSI_REGEX = Regex("""\x1b(?:[@-Z\\-_]|\[[0-9;?]*[ -/]*[@-~])""")
        private val WRAPPED_GOOGLE_OAUTH_REGEX = Regex(
            """https://accounts\.google\.com/o/oauth2/(?:v2/)?auth.*?(?:s[\r\n]*t[\r\n]*a[\r\n]*t[\r\n]*e[\r\n]*=[\r\n]*[a-zA-Z0-9_~.%+-]+(?:[\r\n]+[a-zA-Z0-9_~.%+-]+(?=(?:&|[\r\n]|$)))*)""",
            RegexOption.DOT_MATCHES_ALL
        )
        private val WHITESPACE_REGEX = Regex("""[\r\n\s]+""")
        private val GENERIC_URL_REGEX = Regex("""https://[^\s"'<>()\[\]{}]+""")
        private val DEVICE_CODE_CONTEXT_REGEX = Regex(
            """(?:one-time\s+code|code)\s*[:=]\s*([A-Z0-9]{4,5}-[A-Z0-9]{4,5})\b""",
            RegexOption.IGNORE_CASE
        )
        private val DEVICE_CODE_REGEX = Regex("""\b([A-Z0-9]{4,5}-[A-Z0-9]{4,5})\b""")

        internal fun cleanAnsi(input: String): String {
            val noOsc = OSC_REGEX.replace(input, "")
            return ANSI_CSI_REGEX.replace(noOsc, "")
        }

        internal fun extractOAuthUrl(raw: String, cleaned: String = cleanAnsi(raw)): String? {
            // 1. Prefer OSC-8 hyperlinks emitted cleanly by modern CLIs/TUIs
            OSC8_REGEX.findAll(raw).forEach { match ->
                val url = match.groupValues.getOrNull(1)?.trim().orEmpty()
                if (isUsefulOAuthUrl(url)) return url
            }

            // 2. Reassemble soft-wrapped Google OAuth URLs across line breaks
            val googlePos = cleaned.indexOf("https://accounts.google.com/o/oauth2/")
            if (googlePos != -1) {
                val window = cleaned.substring(googlePos, minOf(googlePos + 2400, cleaned.length))
                WRAPPED_GOOGLE_OAUTH_REGEX.find(window)?.let { match ->
                    val assembled = WHITESPACE_REGEX.replace(match.value, "")
                    if (isUsefulOAuthUrl(assembled)) return assembled
                }
            }

            // 3. Join wrapped query-string lines and scan for valid OAuth / login / device URLs
            val joined = joinWrappedUrlLines(cleaned)
            val candidates = GENERIC_URL_REGEX.findAll(joined)
                .map { it.value.trimEnd('.', ',', ';', ')') }
                .filter { isUsefulOAuthUrl(it) }
                .toList()
            return candidates.lastOrNull()
        }

        private fun joinWrappedUrlLines(text: String): String {
            val lines = text.lines()
            if (lines.size <= 1) return text
            val out = StringBuilder()
            for (i in lines.indices) {
                val cur = lines[i].trimEnd()
                out.append(cur)
                val next = lines.getOrNull(i + 1)?.trim().orEmpty()
                val looksWrapped = cur.contains("https://") &&
                    (cur.endsWith("&") || cur.endsWith("=") || cur.endsWith("%") || cur.endsWith("/")) &&
                    next.isNotEmpty() && !next.contains(" ")
                if (!looksWrapped && i < lines.lastIndex) {
                    out.append('\n')
                }
            }
            return out.toString()
        }

        internal fun isUsefulOAuthUrl(url: String): Boolean {
            if (!url.startsWith("https://", ignoreCase = true)) return false
            val lower = url.lowercase(Locale.ROOT)
            val excludedHostsOrPaths = listOf(
                "antigravity.google/docs",
                "antigravity.google/schemas",
                "github.com/cli/cli/releases",
                "github.com/anomalyco",
                "github.com/openai/codex",
                "models.dev",
                "agent-plugins.org"
            )
            if (excludedHostsOrPaths.any { lower.contains(it) }) return false
            if (lower.startsWith("https://accounts.google.com/")) return true
            if (lower.startsWith("https://github.com/login/device")) return true
            return listOf("oauth", "authorize", "/login", "/auth", "device", "connect", "client_id=", "mcp.")
                .any { lower.contains(it) }
        }

        internal fun extractDeviceCode(cleaned: String): String? {
            DEVICE_CODE_CONTEXT_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let {
                return it.uppercase(Locale.ROOT)
            }
            return DEVICE_CODE_REGEX.findAll(cleaned)
                .map { it.groupValues[1] }
                .lastOrNull { code -> code.any { it.isDigit() } }
        }

        internal fun prepareSubmittedCode(rawInput: String): String {
            var cleaned = rawInput.trim()
            if (cleaned.isEmpty()) return ""
            cleaned = cleaned.trim(' ', '\t', '\r', '\n', '"', '\'', '<', '>', '`')

            // Preserve full callback URL intact because `agy` validates state when pasted
            if ((cleaned.startsWith("http://", ignoreCase = true) ||
                    cleaned.startsWith("https://", ignoreCase = true)) &&
                cleaned.contains("code=", ignoreCase = true)
            ) {
                return cleaned.filter { it in '!'..'~' }
            }
            return AuthManager.extractAuthCode(cleaned)
        }

        internal fun isLoopbackCallbackUrl(url: String): Boolean {
            if (!url.startsWith("http://", ignoreCase = true)) return false
            val uri = runCatching { URI(url) }.getOrNull() ?: return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            val port = uri.port
            return (host == "localhost" || host == "127.0.0.1") && port in 1..65535
        }

        internal fun findMcpServerRowOffset(
            cleanedScreen: String,
            targetNames: List<String>
        ): McpRowMatch? {
            if (targetNames.isEmpty()) return null
            val normalizedTargets = targetNames.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
            if (normalizedTargets.isEmpty()) return null

            val ignorePrefixes = listOf(
                "configured", "plugins", "mcp ", "keyboard", "use ↑", "esc ", "press enter"
            )
            val rows = mutableListOf<String>()
            var selectedIdx = 0

            for (rawLine in cleanedScreen.lines()) {
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty()) continue
                val lower = trimmed.lowercase(Locale.ROOT)
                if (ignorePrefixes.any { lower.startsWith(it) }) continue
                val looksLikeServerRow = lower.contains("[authed]") ||
                    lower.contains("[auth needed]") ||
                    lower.contains("connected") ||
                    lower.contains("disabled") ||
                    lower.contains("initializing") ||
                    lower.contains("error") ||
                    trimmed.startsWith(">") ||
                    trimmed.startsWith("❯") ||
                    trimmed.startsWith("✓") ||
                    trimmed.startsWith("✗") ||
                    trimmed.startsWith("•") ||
                    trimmed.startsWith("-")
                if (!looksLikeServerRow) continue
                if (trimmed.startsWith(">") || trimmed.startsWith("❯")) {
                    selectedIdx = rows.size
                }
                rows.add(trimmed)
            }

            if (rows.isEmpty()) return null
            val matchIdx = rows.indexOfFirst { row ->
                val lower = row.lowercase(Locale.ROOT)
                normalizedTargets.any { target ->
                    Regex("""(^|[\s>_:•✓✗\-/])${Regex.escape(target)}([\s:(\[_]|$)""").containsMatchIn(lower)
                }
            }
            if (matchIdx == -1) return null
            val matchedRow = rows[matchIdx].lowercase(Locale.ROOT)
            val isAuthed = matchedRow.contains("[authed]")
            val needsAuth = matchedRow.contains("[auth needed]")
            return McpRowMatch(
                offsetFromSelected = matchIdx - selectedIdx,
                isAlreadyAuthed = isAuthed,
                needsAuth = needsAuth
            )
        }

        internal fun sanitizeForDisplay(raw: String): String {
            return raw
                .replace(
                    Regex("""([?&](?:code|state|client_secret|access_token|refresh_token|id_token)=)[^&\s"'<>]+""", RegexOption.IGNORE_CASE),
                    "$1[REDACTED]"
                )
                .replace(Regex("""Bearer\s+[A-Za-z0-9_\-.]+""", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
                .replace(Regex("""ya29\.[A-Za-z0-9_\-]+"""), "ya29.[REDACTED]")
                .replace(Regex("""gh[pousr]_[A-Za-z0-9_]+"""), "[REDACTED]")
                .replace(Regex("""github_pat_[A-Za-z0-9_]+"""), "[REDACTED]")
        }

        internal fun isAuthSuccessOutput(cleaned: String): Boolean {
            val lower = cleaned.lowercase(Locale.ROOT)
            return lower.contains("oauth: authenticated successfully") ||
                lower.contains("logged in to github.com") ||
                lower.contains("authentication complete") ||
                lower.contains("successfully authenticated") ||
                lower.contains("authenticated as ")
        }
    }
}
