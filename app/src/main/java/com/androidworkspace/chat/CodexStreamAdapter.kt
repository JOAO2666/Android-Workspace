package com.androidworkspace.chat

import android.content.Context
import android.util.Log
import com.androidworkspace.model.TokenUsage
import com.androidworkspace.runtime.AlpineManager
import com.androidworkspace.runtime.CodexAuthManager
import com.androidworkspace.runtime.CodexInstallManager
import com.androidworkspace.runtime.EnvironmentBootstrapper
import com.androidworkspace.runtime.ProotRunner
import com.androidworkspace.service.ChatLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed class CodexStreamEvent {
    abstract val threadId: String?

    data class ThreadStarted(override val threadId: String) : CodexStreamEvent()
    data class TurnStarted(override val threadId: String? = null) : CodexStreamEvent()
    data class Text(
        override val threadId: String? = null,
        val text: String,
        val itemId: String = "codex_text"
    ) : CodexStreamEvent()
    data class Reasoning(
        override val threadId: String? = null,
        val text: String,
        val itemId: String = "codex_reasoning"
    ) : CodexStreamEvent()
    data class ToolUse(
        override val threadId: String? = null,
        val callId: String,
        val toolName: String,
        val status: String,
        val inputJson: String,
        val output: String,
        val error: String,
        val exitCode: Int? = null
    ) : CodexStreamEvent()
    data class TurnCompleted(
        override val threadId: String? = null,
        val usage: TokenUsage? = null
    ) : CodexStreamEvent()
    data class Error(
        override val threadId: String? = null,
        val message: String
    ) : CodexStreamEvent()
}

data class CodexTurnResult(
    val threadId: String?,
    val finalResponse: String,
    val usage: TokenUsage?,
    val isError: Boolean,
    val errorMessage: String?
)

/**
 * Streams and parses `codex exec --json` inside Alpine PRoot.
 * Stderr is read separately so diagnostic lines never corrupt the stdout JSONL stream.
 */
class CodexStreamAdapter(private val context: Context) {

    companion object {
        private const val TAG = "CodexStreamAdapter"
        private const val ONE_SHOT_TIMEOUT_MS = 60_000L

        internal fun buildExecArgs(
            prompt: String,
            threadId: String? = null,
            model: String = "",
            executablePath: String = "/usr/local/bin/codex"
        ): List<String> {
            val args = mutableListOf(
                executablePath,
                "exec",
                "--json",
                "--dangerously-bypass-approvals-and-sandbox",
                "--skip-git-repo-check"
            )
            val trimmedModel = model.trim()
            if (trimmedModel.isNotEmpty()) {
                args.add("--model")
                args.add(trimmedModel)
            }
            if (!threadId.isNullOrBlank()) {
                args.add("resume")
                args.add(threadId.trim())
            }
            args.add("--")
            args.add(prompt)
            return args
        }

        internal fun parseEventLine(rawLine: String): CodexStreamEvent? {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("{")) return null
            val json = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
            val type = json.optString("type", "").trim()
            return when (type) {
                "thread.started" -> {
                    val tid = json.optString("thread_id", "").trim()
                    if (tid.isNotEmpty()) CodexStreamEvent.ThreadStarted(tid) else null
                }
                "turn.started" -> CodexStreamEvent.TurnStarted()
                "item.started", "item.updated", "item.completed" -> {
                    val item = json.optJSONObject("item") ?: return null
                    val itemType = item.optString("type", "").trim()
                    val itemId = item.optString("id", "").ifBlank { "codex_item" }
                    val status = when (type) {
                        "item.started" -> "running"
                        "item.updated" -> "running"
                        else -> item.optString("status", "").ifBlank { "completed" }
                    }
                    when (itemType) {
                        "agent_message" -> {
                            val text = item.optString("text", "")
                            if (text.isNotEmpty() && (type == "item.updated" || type == "item.completed")) {
                                CodexStreamEvent.Text(text = text, itemId = itemId)
                            } else null
                        }
                        "reasoning" -> {
                            val text = item.optString("text", "")
                            if (text.isNotEmpty() && (type == "item.updated" || type == "item.completed")) {
                                CodexStreamEvent.Reasoning(text = text, itemId = itemId)
                            } else null
                        }
                        "command_execution" -> {
                            val command = item.optString("command", "")
                            val output = item.optString("aggregated_output", "")
                            val exitCode = if (item.has("exit_code") && !item.isNull("exit_code")) {
                                item.optInt("exit_code")
                            } else null
                            CodexStreamEvent.ToolUse(
                                callId = itemId,
                                toolName = "shell",
                                status = if (exitCode != null && exitCode != 0) "error" else status,
                                inputJson = JSONObject().apply { put("command", command) }.toString(),
                                output = output,
                                error = if (exitCode != null && exitCode != 0) "Exit code $exitCode" else "",
                                exitCode = exitCode
                            )
                        }
                        "file_change" -> {
                            val changes = item.optJSONArray("changes")?.toString() ?: ""
                            CodexStreamEvent.ToolUse(
                                callId = itemId,
                                toolName = "file_change",
                                status = status,
                                inputJson = changes,
                                output = if (type == "item.completed") "Applied file changes" else "",
                                error = ""
                            )
                        }
                        "mcp_tool_call", "web_search" -> {
                            val toolName = item.optString("tool", itemType)
                            val args = item.optJSONObject("arguments")?.toString()
                                ?: item.optString("query", "")
                            CodexStreamEvent.ToolUse(
                                callId = itemId,
                                toolName = toolName,
                                status = status,
                                inputJson = args,
                                output = item.optString("result", ""),
                                error = item.optString("error", "")
                            )
                        }
                        else -> null
                    }
                }
                "turn.completed" -> {
                    val usageObj = json.optJSONObject("usage")
                    val usage = usageObj?.let {
                        val input = it.optInt("input_tokens", 0)
                        val output = it.optInt("output_tokens", 0)
                        TokenUsage(
                            inputTokens = input,
                            outputTokens = output,
                            totalTokens = input + output
                        )
                    }
                    CodexStreamEvent.TurnCompleted(usage = usage)
                }
                "turn.failed" -> {
                    val msg = json.optJSONObject("error")?.optString("message", "")
                        ?.ifBlank { null }
                        ?: "Codex turn failed"
                    CodexStreamEvent.Error(message = msg)
                }
                "error" -> {
                    val msg = json.optString("message", "").ifBlank { "Codex stream error" }
                    CodexStreamEvent.Error(message = msg)
                }
                else -> null
            }
        }

        internal fun classifyCodexFailure(rawError: String, isFreeChatGptAccount: Boolean): String {
            val trimmed = rawError.trim()
            val lower = trimmed.lowercase()
            val looksEntitlementOrQuota = lower.contains("free plan") ||
                lower.contains("plus") ||
                lower.contains("subscription") ||
                lower.contains("plan does not") ||
                lower.contains("usage_limit") ||
                lower.contains("usage limit") ||
                lower.contains("insufficient_quota") ||
                lower.contains("exceeded your current quota") ||
                lower.contains("billing") ||
                lower.contains("upgrade") ||
                lower.contains("payment") ||
                lower.contains("status 402") ||
                lower.contains("http 402") ||
                lower.contains("status 403") ||
                lower.contains("http 403") ||
                (isFreeChatGptAccount && (lower.contains("401") || lower.contains("403") || lower.contains("unauthorized") || lower.contains("exited with code")))

            if (looksEntitlementOrQuota && isFreeChatGptAccount) {
                return "ChatGPT Free accounts cannot run Codex CLI requests ($trimmed). Use an OpenAI API key or ChatGPT Plus/Pro/Team account in Engine Hub, or switch to OpenCode (free models)."
            }
            if (lower.contains("invalid_api_key") || lower.contains("incorrect api key")) {
                return "Invalid OpenAI API key for Codex. Update your API key in Engine Hub."
            }
            if (lower.contains("not logged in") || lower.contains("authentication") || lower.contains("401 unauthorized")) {
                return "Codex sign-in required or expired. Sign in again via Engine Hub."
            }
            return trimmed.ifBlank { "Codex execution failed" }
        }
    }

    private val logger = ChatLogger.getInstance(context)

    private class TurnControl(val process: Process) {
        val manuallyStopped = AtomicBoolean(false)
    }

    @Volatile
    private var activeTurn: TurnControl? = null

    fun stop() {
        val turn = activeTurn
        activeTurn = null
        if (turn != null) {
            turn.manuallyStopped.set(true)
            runCatching { turn.process.destroy() }
            runCatching {
                if (!turn.process.waitFor(400L, TimeUnit.MILLISECONDS)) {
                    turn.process.destroyForcibly()
                }
            }
        }
    }

    private fun buildProotProcessBuilder(
        prompt: String,
        threadId: String?,
        model: String,
        workingDir: String
    ): ProcessBuilder {
        val prootBin = ProotRunner.getProotBinary(context)
        if (!prootBin.exists() || !prootBin.canExecute()) {
            error("PRoot runtime binary is missing or not executable.")
        }
        val bootstrapper = EnvironmentBootstrapper(context)
        bootstrapper.setupFilesystem().getOrThrow()
        val alpineManager = AlpineManager.getInstance(context)
        alpineManager.ensureRootfsConfigured()
        val resolvedWorkDir = File(workingDir).let { dir ->
            if (dir.exists() && dir.isDirectory) dir.absolutePath else "/root"
        }
        val executablePath = CodexInstallManager.getInstance(context).getGuestBinaryPath()
        val args = buildExecArgs(
            prompt = prompt,
            threadId = threadId,
            model = model,
            executablePath = executablePath
        )
        val fullCommand = ProotRunner.buildProotArgs(
            context = context,
            alpineDir = alpineManager.alpineDir,
            command = args,
            workingDir = resolvedWorkDir
        )
        val prootEnv = ProotRunner.getProotEnvironment(context, alpineManager.alpineDir)
        val pb = ProcessBuilder(fullCommand)
        pb.directory(ProotRunner.getProotTmpDir(context))
        runCatching {
            val devNull = File("/dev/null")
            if (devNull.exists()) {
                pb.redirectInput(devNull)
            }
        }
        val env = pb.environment()
        bootstrapper.clearedVars.forEach { env.remove(it) }
        env.remove("LD_LIBRARY_PATH")
        for ((k, v) in prootEnv) {
            env[k] = v
        }
        val savedKey = CodexAuthManager(context).readApiKey()
        if (!savedKey.isNullOrBlank()) {
            env["OPENAI_API_KEY"] = savedKey
            env["CODEX_API_KEY"] = savedKey
        }
        return pb
    }

    private fun destroyProcessCleanly(proc: Process) {
        runCatching { proc.outputStream.close() }
        runCatching { proc.inputStream.close() }
        runCatching { proc.errorStream.close() }
        runCatching { proc.destroy() }
        runCatching {
            if (!proc.waitFor(300L, TimeUnit.MILLISECONDS)) {
                proc.destroyForcibly()
            }
        }
    }

    suspend fun executeTurn(
        prompt: String,
        threadId: String? = null,
        model: String = "",
        workingDir: String,
        onThreadId: (String) -> Unit = {},
        onTextDelta: (String) -> Unit = {},
        onReasoningDelta: (String) -> Unit = {},
        onToolUse: (CodexStreamEvent.ToolUse) -> Unit = {},
        onTurnCompleted: (CodexStreamEvent.TurnCompleted) -> Unit = {},
        onError: (String) -> Unit = {}
    ): CodexTurnResult = withContext(Dispatchers.IO) {
        val installManager = CodexInstallManager.getInstance(context)
        if (!installManager.isInstalled()) {
            val msg = "Codex CLI is not installed. Tap the Aw logo in Chat to install Codex."
            onError(msg)
            return@withContext CodexTurnResult(threadId, "", null, true, msg)
        }

        val codexAuth = CodexAuthManager(context)
        if (!codexAuth.hasCredentials()) {
            val msg = "Codex sign-in required. Sign in with ChatGPT Plus/Pro/Team or add an OpenAI API key in Engine Hub."
            onError(msg)
            return@withContext CodexTurnResult(threadId, "", null, true, msg)
        }
        val isFreePlanAccount = codexAuth.isFreeChatGptAccount()

        logger.logProcess("CODEX_SPAWN", "Starting Codex turn (thread=${threadId ?: "<new>"}, model=${model.ifBlank { "<default>" }}, freePlan=$isFreePlanAccount)")
        val pb = buildProotProcessBuilder(prompt, threadId, model, workingDir)
        val proc = pb.start()
        val turnControl = TurnControl(proc)
        activeTurn = turnControl
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                turnControl.manuallyStopped.set(true)
                runCatching { proc.destroyForcibly() }
            }
        }

        var capturedThreadId = threadId
        val fullText = StringBuilder()
        var lastUsage: TokenUsage? = null
        var firstError: String? = null
        var turnCompletedSeen = false
        val streamedTextByItem = HashMap<String, String>()
        val streamedReasoningByItem = HashMap<String, String>()

        try {
            // Immediately close stdin pipe so codex exec never blocks waiting for EOF
            runCatching { proc.outputStream.close() }

            coroutineScope {
                val stderrDeferred = async {
                    val errLines = mutableListOf<String>()
                    runCatching {
                        BufferedReader(InputStreamReader(proc.errorStream, Charsets.UTF_8)).use { reader ->
                            while (isActive) {
                                val errLine = reader.readLine() ?: break
                                logger.logStderr(errLine)
                                val l = errLine.trim()
                                if (l.isNotEmpty() &&
                                    !l.startsWith("proot info", ignoreCase = true) &&
                                    !l.startsWith("proot warning", ignoreCase = true) &&
                                    errLines.size < 25
                                ) {
                                    errLines.add(l)
                                }
                            }
                        }
                    }
                    errLines.joinToString("\n")
                }

                try {
                    BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                        while (isActive) {
                            val line = reader.readLine() ?: break
                            logger.logStdout(line)
                            val event = parseEventLine(line) ?: continue
                            when (event) {
                                is CodexStreamEvent.ThreadStarted -> {
                                    capturedThreadId = event.threadId
                                    onThreadId(event.threadId)
                                }
                                is CodexStreamEvent.TurnStarted -> Unit
                                is CodexStreamEvent.Text -> {
                                    val prev = streamedTextByItem[event.itemId].orEmpty()
                                    val delta = if (event.text.startsWith(prev)) {
                                        event.text.substring(prev.length)
                                    } else if (prev.isEmpty()) {
                                        if (fullText.isNotEmpty()) "\n\n" + event.text else event.text
                                    } else {
                                        ""
                                    }
                                    streamedTextByItem[event.itemId] = event.text
                                    if (delta.isNotEmpty()) {
                                        fullText.append(delta)
                                        onTextDelta(delta)
                                    }
                                }
                                is CodexStreamEvent.Reasoning -> {
                                    val prev = streamedReasoningByItem[event.itemId].orEmpty()
                                    val delta = if (event.text.startsWith(prev)) {
                                        event.text.substring(prev.length)
                                    } else if (prev.isEmpty()) {
                                        event.text
                                    } else {
                                        ""
                                    }
                                    streamedReasoningByItem[event.itemId] = event.text
                                    if (delta.isNotEmpty()) {
                                        onReasoningDelta(delta)
                                    }
                                }
                                is CodexStreamEvent.ToolUse -> {
                                    onToolUse(event)
                                }
                                is CodexStreamEvent.TurnCompleted -> {
                                    turnCompletedSeen = true
                                    lastUsage = event.usage
                                    onTurnCompleted(event)
                                }
                                is CodexStreamEvent.Error -> {
                                    val classified = classifyCodexFailure(event.message, isFreePlanAccount)
                                    if (firstError == null) firstError = classified
                                    onError(classified)
                                }
                            }
                        }
                    }
                } finally {
                    if (!isActive || turnControl.manuallyStopped.get()) {
                        stderrDeferred.cancel()
                    }
                }

                val exitCode = proc.waitFor()
                val stderrText = withTimeoutOrNull(2000L) {
                    stderrDeferred.await()
                } ?: run {
                    runCatching { proc.errorStream.close() }
                    stderrDeferred.cancel()
                    ""
                }
                if (turnControl.manuallyStopped.get()) {
                    return@coroutineScope CodexTurnResult(
                        threadId = capturedThreadId,
                        finalResponse = fullText.toString(),
                        usage = lastUsage,
                        isError = false,
                        errorMessage = null
                    )
                }
                if (exitCode != 0 && firstError == null) {
                    val rawErr = stderrText.ifBlank { "Codex exited with code $exitCode" }
                    val err = classifyCodexFailure(rawErr, isFreePlanAccount)
                    firstError = err
                    onError(err)
                } else if (!turnCompletedSeen && fullText.isEmpty() && firstError == null) {
                    if (stderrText.isNotBlank()) {
                        val err = classifyCodexFailure(stderrText, isFreePlanAccount)
                        firstError = err
                        onError(err)
                    } else if (isFreePlanAccount) {
                        val err = classifyCodexFailure("empty response on free account", true)
                        firstError = err
                        onError(err)
                    }
                }
                CodexTurnResult(
                    threadId = capturedThreadId,
                    finalResponse = fullText.toString(),
                    usage = lastUsage,
                    isError = firstError != null,
                    errorMessage = firstError
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Codex execution failed", e)
            val msg = classifyCodexFailure(e.message ?: "Codex execution failed", isFreePlanAccount)
            onError(msg)
            CodexTurnResult(capturedThreadId, fullText.toString(), lastUsage, true, msg)
        } finally {
            cancelHandle?.dispose()
            destroyProcessCleanly(proc)
            if (activeTurn === turnControl) activeTurn = null
        }
    }

    suspend fun runOneShot(prompt: String, model: String = "", workingDir: String): String =
        withContext(Dispatchers.IO) {
            withTimeout(ONE_SHOT_TIMEOUT_MS) {
                val res = executeTurn(prompt = prompt, model = model, workingDir = workingDir)
                if (res.isError && res.finalResponse.isBlank()) {
                    "Codex error: ${res.errorMessage ?: "Unknown error"}"
                } else {
                    res.finalResponse
                }
            }
        }
}
