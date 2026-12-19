package com.androidworkspace.chat

import android.content.Context
import android.util.Log
import com.androidworkspace.model.TokenUsage
import com.androidworkspace.runtime.AlpineManager
import com.androidworkspace.runtime.EnvironmentBootstrapper
import com.androidworkspace.runtime.OpenCodeInstallManager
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed class OpenCodeStreamEvent {
    abstract val sessionId: String?

    data class StepStart(
        override val sessionId: String? = null,
        val partId: String? = null
    ) : OpenCodeStreamEvent()

    data class Text(
        override val sessionId: String? = null,
        val partId: String? = null,
        val text: String,
        val isDelta: Boolean = false
    ) : OpenCodeStreamEvent()

    data class Reasoning(
        override val sessionId: String? = null,
        val partId: String? = null,
        val text: String,
        val isDelta: Boolean = false
    ) : OpenCodeStreamEvent()

    data class ToolUse(
        override val sessionId: String? = null,
        val callId: String,
        val toolName: String,
        val status: String,
        val inputJson: String,
        val output: String,
        val error: String,
        val exitCode: Int? = null,
        val durationSeconds: Double = 0.0
    ) : OpenCodeStreamEvent()

    data class StepFinish(
        override val sessionId: String? = null,
        val reason: String = "",
        val usage: TokenUsage? = null,
        val cost: Double = 0.0
    ) : OpenCodeStreamEvent()

    data class Error(
        override val sessionId: String? = null,
        val message: String
    ) : OpenCodeStreamEvent()
}

data class OpenCodeTurnResult(
    val sessionId: String?,
    val finalResponse: String,
    val usage: TokenUsage?,
    val isError: Boolean,
    val errorMessage: String?
)

/**
 * Streams and parses `opencode run --format json --auto` inside Alpine PRoot.
 */
class OpenCodeStreamAdapter(private val context: Context) {

    companion object {
        private const val TAG = "OpenCodeStreamAdapter"
        private const val ONE_SHOT_TIMEOUT_MS = 60_000L

        internal fun buildRunArgs(
            prompt: String,
            sessionId: String? = null,
            model: String? = null
        ): List<String> {
            val args = mutableListOf(
                "/usr/local/bin/opencode",
                "run",
                "--format", "json",
                "--auto"
            )
            val cleanSession = sessionId?.trim().orEmpty()
            if (cleanSession.isNotEmpty()) {
                args.addAll(listOf("--session", cleanSession))
            }
            val cleanModel = model?.trim().orEmpty()
            if (cleanModel.isNotEmpty()) {
                args.addAll(listOf("--model", cleanModel))
            }
            args.add("--")
            args.add(prompt)
            return args
        }

        private fun JSONObject.optNonNullString(key: String): String {
            if (!has(key) || isNull(key) || opt(key) === JSONObject.NULL) {
                return ""
            }
            return optString(key, "")
        }

        internal fun resolvePartDelta(
            partId: String?,
            incoming: String,
            isDelta: Boolean,
            seenMap: MutableMap<String, String>
        ): String {
            if (incoming.isEmpty()) return ""
            if (partId == null) return incoming
            if (isDelta) {
                val prev = seenMap[partId].orEmpty()
                seenMap[partId] = prev + incoming
                return incoming
            }
            val prev = seenMap[partId].orEmpty()
            return when {
                prev.isNotEmpty() && prev.startsWith(incoming) -> ""
                incoming.startsWith(prev) -> {
                    seenMap[partId] = incoming
                    incoming.removePrefix(prev)
                }
                else -> {
                    seenMap[partId] = prev + incoming
                    incoming
                }
            }
        }

        internal fun parseOpenCodeEvent(line: String): OpenCodeStreamEvent? {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("{")) return null

            val json = try {
                JSONObject(trimmed)
            } catch (_: Exception) {
                return null
            }

            val type = json.optNonNullString("type").trim().lowercase()
            if (type.isEmpty()) return null

            val part = json.optJSONObject("part")
            val sessionId = json.optNonNullString("sessionID")
                .ifBlank { json.optNonNullString("sessionId") }
                .ifBlank { part?.optNonNullString("sessionID").orEmpty() }
                .ifBlank { part?.optNonNullString("sessionId").orEmpty() }
                .trim()
                .ifBlank { null }

            return when (type) {
                "step_start", "step-start" -> {
                    val partId = part?.optNonNullString("id")?.trim()?.ifBlank { null }
                    OpenCodeStreamEvent.StepStart(sessionId = sessionId, partId = partId)
                }

                "text" -> {
                    val partId = part?.optNonNullString("id")?.trim()?.ifBlank { null }
                    val deltaText = part?.optNonNullString("delta")?.ifEmpty {
                        json.optNonNullString("delta")
                    } ?: json.optNonNullString("delta")
                    val fullText = part?.optNonNullString("text")?.ifEmpty {
                        json.optNonNullString("text")
                    } ?: json.optNonNullString("text")
                    if (deltaText.isNotEmpty()) {
                        OpenCodeStreamEvent.Text(
                            sessionId = sessionId,
                            partId = partId,
                            text = deltaText,
                            isDelta = true
                        )
                    } else if (fullText.isNotEmpty()) {
                        OpenCodeStreamEvent.Text(
                            sessionId = sessionId,
                            partId = partId,
                            text = fullText,
                            isDelta = false
                        )
                    } else {
                        null
                    }
                }

                "reasoning" -> {
                    val partId = part?.optNonNullString("id")?.trim()?.ifBlank { null }
                    val deltaText = part?.optNonNullString("delta")?.ifEmpty {
                        json.optNonNullString("delta")
                    } ?: json.optNonNullString("delta")
                    val fullText = listOfNotNull(
                        part?.optNonNullString("text")?.takeIf { it.isNotEmpty() },
                        part?.optNonNullString("reasoning")?.takeIf { it.isNotEmpty() },
                        part?.optNonNullString("thinking")?.takeIf { it.isNotEmpty() },
                        json.optNonNullString("text").takeIf { it.isNotEmpty() }
                    ).firstOrNull().orEmpty()
                    if (deltaText.isNotEmpty()) {
                        OpenCodeStreamEvent.Reasoning(
                            sessionId = sessionId,
                            partId = partId,
                            text = deltaText,
                            isDelta = true
                        )
                    } else if (fullText.isNotEmpty()) {
                        OpenCodeStreamEvent.Reasoning(
                            sessionId = sessionId,
                            partId = partId,
                            text = fullText,
                            isDelta = false
                        )
                    } else {
                        null
                    }
                }

                "tool_use", "tool-use" -> {
                    val source = part ?: json
                    val callId = source.optNonNullString("callID")
                        .ifBlank { source.optNonNullString("callId") }
                        .ifBlank { source.optNonNullString("id") }
                        .trim()
                    val toolName = source.optNonNullString("tool")
                        .ifBlank { source.optNonNullString("tool_name") }
                        .ifBlank { source.optNonNullString("name") }
                        .trim()
                    val state = source.optJSONObject("state")
                    val status = state?.optNonNullString("status")?.trim()?.lowercase().orEmpty()
                    val rawInput = state?.opt("input")?.takeUnless { it === JSONObject.NULL }
                        ?: source.opt("input")?.takeUnless { it === JSONObject.NULL }
                    val inputJson = when (rawInput) {
                        is JSONObject -> rawInput.toString(2)
                        is JSONArray -> rawInput.toString(2)
                        is String -> rawInput
                        null -> ""
                        else -> rawInput.toString()
                    }
                    val output = state?.optNonNullString("output") ?: ""
                    val error = state?.optNonNullString("error") ?: ""
                    val metadata = state?.optJSONObject("metadata")
                    val exitCode = when {
                        metadata == null -> null
                        metadata.has("exitCode") && !metadata.isNull("exitCode") -> metadata.optInt("exitCode")
                        metadata.has("exit") && !metadata.isNull("exit") -> metadata.optInt("exit")
                        metadata.has("exit_code") && !metadata.isNull("exit_code") -> metadata.optInt("exit_code")
                        else -> null
                    }
                    val durationSeconds = extractToolDurationSeconds(state, metadata)
                    OpenCodeStreamEvent.ToolUse(
                        sessionId = sessionId,
                        callId = callId,
                        toolName = toolName,
                        status = status,
                        inputJson = inputJson,
                        output = output,
                        error = error,
                        exitCode = exitCode,
                        durationSeconds = durationSeconds
                    )
                }

                "step_finish", "step-finish" -> {
                    val source = part ?: json
                    val reason = source.optNonNullString("reason").trim()
                    val cost = source.optDouble("cost", 0.0).let { if (it.isNaN()) 0.0 else it }
                    val tokens = source.optJSONObject("tokens")
                    val usage = tokens?.let { tok ->
                        val input = if (tok.has("input")) tok.optInt("input", 0) else tok.optInt("input_tokens", 0)
                        val output = if (tok.has("output")) tok.optInt("output", 0) else tok.optInt("output_tokens", 0)
                        val reasoning = when {
                            tok.has("reasoning") -> tok.optInt("reasoning", 0)
                            tok.has("thinking") -> tok.optInt("thinking", 0)
                            tok.has("thinking_tokens") -> tok.optInt("thinking_tokens", 0)
                            else -> tok.optInt("reasoning_tokens", 0)
                        }
                        val total = if (tok.has("total")) {
                            tok.optInt("total", 0)
                        } else {
                            input + output + reasoning
                        }
                        TokenUsage(
                            inputTokens = input,
                            outputTokens = output,
                            thinkingTokens = reasoning,
                            totalTokens = total
                        )
                    }
                    OpenCodeStreamEvent.StepFinish(
                        sessionId = sessionId,
                        reason = reason,
                        usage = usage,
                        cost = cost
                    )
                }

                "error" -> {
                    val message = extractErrorMessage(json, part)
                    OpenCodeStreamEvent.Error(sessionId = sessionId, message = message)
                }

                else -> null
            }
        }

        private fun extractToolDurationSeconds(state: JSONObject?, metadata: JSONObject?): Double {
            val timeObj = state?.optJSONObject("time")
            if (timeObj != null && timeObj.has("start") && timeObj.has("end")) {
                val start = timeObj.optDouble("start", 0.0)
                val end = timeObj.optDouble("end", 0.0)
                if (!start.isNaN() && !end.isNaN() && end >= start) {
                    return (end - start) / 1000.0
                }
            }
            if (metadata != null && metadata.has("duration")) {
                val durMs = metadata.optDouble("duration", 0.0)
                if (!durMs.isNaN() && durMs > 0.0) {
                    return durMs / 1000.0
                }
            }
            return 0.0
        }

        private fun extractErrorMessage(json: JSONObject, part: JSONObject?): String {
            val errObj = json.optJSONObject("error") ?: part?.optJSONObject("error")
            if (errObj != null) {
                val dataMsg = errObj.optJSONObject("data")?.optNonNullString("message")?.trim().orEmpty()
                if (dataMsg.isNotEmpty()) return dataMsg
                val msg = errObj.optNonNullString("message").trim()
                if (msg.isNotEmpty()) return msg
                val name = errObj.optNonNullString("name").trim()
                if (name.isNotEmpty()) return name
            }
            val rawErr = json.optNonNullString("error").trim()
            if (rawErr.isNotEmpty() && !rawErr.startsWith("{")) return rawErr
            val partErr = part?.optNonNullString("error")?.trim().orEmpty()
            if (partErr.isNotEmpty()) return partErr
            val msg = json.optNonNullString("message").trim()
                .ifEmpty { part?.optNonNullString("message")?.trim().orEmpty() }
            return msg.ifBlank { "OpenCode returned an error" }
        }

        private fun isProcessAlive(proc: Process?): Boolean {
            if (proc == null) return false
            return try {
                proc.exitValue()
                false
            } catch (_: IllegalThreadStateException) {
                true
            }
        }

        private fun destroyProcessNonBlocking(proc: Process?) {
            if (proc == null) return
            runCatching {
                if (proc.isAlive) {
                    proc.destroy()
                    if (proc.isAlive) {
                        proc.destroyForcibly()
                    }
                }
            }
        }

        private fun destroyProcessCleanly(proc: Process?) {
            if (proc == null) return
            runCatching {
                if (isProcessAlive(proc)) {
                    proc.destroy()
                    if (!proc.waitFor(300, TimeUnit.MILLISECONDS) && isProcessAlive(proc)) {
                        proc.destroyForcibly()
                    }
                }
            }
        }
    }

    private data class TurnControl(
        val process: Process,
        val manuallyStopped: AtomicBoolean = AtomicBoolean(false)
    )

    private val logger = ChatLogger.getInstance(context)
    @Volatile
    private var activeTurn: TurnControl? = null

    fun stop() {
        val turn = activeTurn
        activeTurn = null
        if (turn != null) {
            turn.manuallyStopped.set(true)
            destroyProcessCleanly(turn.process)
        }
    }

    private fun buildProotProcessBuilder(
        prompt: String,
        sessionId: String?,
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
        val runArgs = buildRunArgs(prompt = prompt, sessionId = sessionId, model = model)
        val fullCommand = ProotRunner.buildProotArgs(
            context = context,
            alpineDir = alpineManager.alpineDir,
            command = runArgs,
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
        return pb
    }

    suspend fun executeTurn(
        prompt: String,
        sessionId: String? = null,
        model: String = "",
        workingDir: String,
        onSessionId: (String) -> Unit = {},
        onTextDelta: (String) -> Unit = {},
        onReasoningDelta: (String) -> Unit = {},
        onToolUse: (OpenCodeStreamEvent.ToolUse) -> Unit = {},
        onStepFinish: (OpenCodeStreamEvent.StepFinish) -> Unit = {},
        onError: (String) -> Unit = {}
    ): OpenCodeTurnResult = withContext(Dispatchers.IO) {
        val installManager = OpenCodeInstallManager.getInstance(context)
        if (!installManager.isInstalled()) {
            val msg = "OpenCode is not installed. Tap the Aw logo in Chat to install OpenCode."
            onError(msg)
            return@withContext OpenCodeTurnResult(
                sessionId = sessionId,
                finalResponse = "",
                usage = null,
                isError = true,
                errorMessage = msg
            )
        }

        logger.logProcess("OPENCODE_SPAWN", "Starting OpenCode turn (session=${sessionId ?: "<new>"}, model=${model.ifBlank { "<default>" }})")
        val pb = buildProotProcessBuilder(prompt = prompt, sessionId = sessionId, model = model, workingDir = workingDir)

        val proc = pb.start()
        val turnControl = TurnControl(process = proc)
        activeTurn = turnControl
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                turnControl.manuallyStopped.set(true)
                destroyProcessNonBlocking(proc)
            }
        }

        val capturedSessionId = StringBuilder(sessionId.orEmpty())
        val finalText = StringBuilder()
        val seenTextByPartId = HashMap<String, String>()
        val seenReasoningByPartId = HashMap<String, String>()
        var totalInput = 0
        var totalOutput = 0
        var totalThinking = 0
        var totalTokens = 0
        var hasUsage = false
        var errorMessage: String? = null

        try {
            runCatching { proc.outputStream.close() }

            coroutineScope {
                val stderrDeferred = async(Dispatchers.IO) {
                    val sb = StringBuilder()
                    runCatching {
                        BufferedReader(InputStreamReader(proc.errorStream, Charsets.UTF_8)).use { reader ->
                            while (isActive) {
                                val errLine = reader.readLine() ?: break
                                logger.logStderr(errLine)
                                val trimmed = errLine.trim()
                                if (trimmed.isNotEmpty() &&
                                    !trimmed.startsWith("proot info:") &&
                                    !trimmed.startsWith("proot warning:")
                                ) {
                                    if (sb.isNotEmpty()) sb.append('\n')
                                    sb.append(errLine)
                                    if (sb.length > 8192) {
                                        sb.delete(0, sb.length - 8192)
                                    }
                                }
                            }
                        }
                    }
                    sb.toString().trim()
                }

                BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                    while (currentCoroutineContext().isActive) {
                        val line = reader.readLine() ?: break
                        logger.logStdout(line)
                        val event = parseOpenCodeEvent(line) ?: continue

                        event.sessionId?.let { sid ->
                            if (sid.isNotBlank() && capturedSessionId.toString() != sid) {
                                capturedSessionId.setLength(0)
                                capturedSessionId.append(sid)
                                onSessionId(sid)
                            }
                        }

                        when (event) {
                            is OpenCodeStreamEvent.StepStart -> Unit

                            is OpenCodeStreamEvent.Text -> {
                                val delta = resolvePartDelta(
                                    partId = event.partId,
                                    incoming = event.text,
                                    isDelta = event.isDelta,
                                    seenMap = seenTextByPartId
                                )
                                if (delta.isNotEmpty()) {
                                    finalText.append(delta)
                                    onTextDelta(delta)
                                }
                            }

                            is OpenCodeStreamEvent.Reasoning -> {
                                val delta = resolvePartDelta(
                                    partId = event.partId,
                                    incoming = event.text,
                                    isDelta = event.isDelta,
                                    seenMap = seenReasoningByPartId
                                )
                                if (delta.isNotEmpty()) {
                                    onReasoningDelta(delta)
                                }
                            }

                            is OpenCodeStreamEvent.ToolUse -> {
                                onToolUse(event)
                            }

                            is OpenCodeStreamEvent.StepFinish -> {
                                event.usage?.let { u ->
                                    hasUsage = true
                                    totalInput += u.inputTokens
                                    totalOutput += u.outputTokens
                                    totalThinking += u.thinkingTokens
                                    totalTokens += u.totalTokens
                                }
                                onStepFinish(event)
                            }

                            is OpenCodeStreamEvent.Error -> {
                                errorMessage = event.message
                                onError(event.message)
                            }
                        }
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

                if (exitCode != 0 && errorMessage == null && !turnControl.manuallyStopped.get()) {
                    val fallbackErr = stderrText.ifBlank { "OpenCode exited with code $exitCode" }
                    errorMessage = fallbackErr
                    onError(fallbackErr)
                }
            }

            val resolvedSessionId = capturedSessionId.toString().ifBlank { null }
            val aggregatedUsage = if (hasUsage) {
                TokenUsage(
                    inputTokens = totalInput,
                    outputTokens = totalOutput,
                    thinkingTokens = totalThinking,
                    totalTokens = totalTokens
                )
            } else null

            OpenCodeTurnResult(
                sessionId = resolvedSessionId,
                finalResponse = finalText.toString().trim(),
                usage = aggregatedUsage,
                isError = errorMessage != null,
                errorMessage = errorMessage
            )
        } catch (e: CancellationException) {
            destroyProcessNonBlocking(proc)
            throw e
        } finally {
            cancelHandle?.dispose()
            if (activeTurn === turnControl) {
                activeTurn = null
            }
            destroyProcessCleanly(proc)
        }
    }

    suspend fun runOneShot(
        prompt: String,
        model: String = "",
        workingDir: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val installManager = OpenCodeInstallManager.getInstance(context)
            if (!installManager.isInstalled()) {
                throw IllegalStateException("OpenCode is not installed. Tap the Aw logo in Chat to install it.")
            }

            val pb = buildProotProcessBuilder(prompt = prompt, sessionId = null, model = model, workingDir = workingDir)

            withTimeout(ONE_SHOT_TIMEOUT_MS) {
                val proc = pb.start()
                val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                    if (cause != null) {
                        destroyProcessNonBlocking(proc)
                    }
                }
                val textBuilder = StringBuilder()
                val seenByPartId = HashMap<String, String>()
                var eventError: String? = null

                try {
                    runCatching { proc.outputStream.close() }

                    coroutineScope {
                        val stderrDeferred = async(Dispatchers.IO) {
                            val sb = StringBuilder()
                            runCatching {
                                BufferedReader(InputStreamReader(proc.errorStream, Charsets.UTF_8)).use { r ->
                                    val buf = CharArray(1024)
                                    while (isActive) {
                                        val read = r.read(buf)
                                        if (read < 0) break
                                        sb.append(buf, 0, read)
                                        if (sb.length > 8192) {
                                            sb.delete(0, sb.length - 8192)
                                        }
                                    }
                                }
                            }
                            sb.toString().trim()
                        }

                        BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                            while (currentCoroutineContext().isActive) {
                                val line = reader.readLine() ?: break
                                val event = parseOpenCodeEvent(line) ?: continue
                                when (event) {
                                    is OpenCodeStreamEvent.Text -> {
                                        val delta = resolvePartDelta(
                                            partId = event.partId,
                                            incoming = event.text,
                                            isDelta = event.isDelta,
                                            seenMap = seenByPartId
                                        )
                                        if (delta.isNotEmpty()) textBuilder.append(delta)
                                    }
                                    is OpenCodeStreamEvent.Error -> {
                                        eventError = event.message
                                    }
                                    else -> Unit
                                }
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
                        if (eventError != null) {
                            throw IllegalStateException(eventError)
                        }
                        if (exitCode != 0) {
                            throw IllegalStateException(stderrText.ifBlank { "OpenCode exited with code $exitCode" })
                        }
                    }

                    textBuilder.toString().trim().ifBlank {
                        throw IllegalStateException("OpenCode returned an empty response")
                    }
                } finally {
                    cancelHandle?.dispose()
                    destroyProcessCleanly(proc)
                }
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "runOneShot failed: ${err.message}")
        }
    }
}
