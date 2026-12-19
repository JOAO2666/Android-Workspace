package com.androidworkspace.runtime

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Manages OpenAI Codex CLI credentials stored in `$HOME/.codex/auth.json`
 * inside the Alpine rootfs.
 */
class CodexAuthManager(private val context: Context) {

    fun getAuthFile(): File {
        val alpineDir = AlpineManager.getInstance(context).alpineDir
        return File(alpineDir, RELATIVE_AUTH_PATH)
    }

    fun hasCredentials(): Boolean = hasCredentials(getAuthFile())

    fun getMaskedPreview(): String? = getMaskedPreview(getAuthFile())

    fun isFreeChatGptAccount(): Boolean = isFreeChatGptAccount(getAuthFile())

    fun saveApiKey(apiKey: String): Result<Unit> = saveApiKey(getAuthFile(), apiKey)

    fun readApiKey(): String? = readApiKey(getAuthFile())

    fun clearAuth(): Result<Unit> = clearAuth(getAuthFile())

    fun verifySavedCredentials(): Result<Unit> {
        if (!hasCredentials()) {
            return Result.failure(IllegalStateException("Codex credentials were not found after saving."))
        }
        if (!CodexInstallManager.getInstance(context).isInstalled()) {
            return Result.success(Unit)
        }
        return runCatching {
            val alpineManager = AlpineManager.getInstance(context)
            alpineManager.ensureRootfsConfigured()
            val fullCmd = ProotRunner.buildProotArgs(
                context = context,
                alpineDir = alpineManager.alpineDir,
                command = listOf("/usr/local/bin/codex", "login", "status"),
                workingDir = "/root"
            )
            val prootEnv = ProotRunner.getProotEnvironment(context, alpineManager.alpineDir)
            val pb = ProcessBuilder(fullCmd)
            pb.directory(ProotRunner.getProotTmpDir(context))
            val env = pb.environment()
            EnvironmentBootstrapper(context).clearedVars.forEach { env.remove(it) }
            env.remove("LD_LIBRARY_PATH")
            for ((k, v) in prootEnv) env[k] = v
            readApiKey()?.let { key ->
                env["OPENAI_API_KEY"] = key
                env["CODEX_API_KEY"] = key
            }
            pb.redirectErrorStream(true)
            val proc = pb.start()
            runCatching { proc.outputStream.close() }
            val captured = ByteArrayOutputStreamCap(64 * 1024)
            val readerThread = Thread({
                runCatching {
                    val buf = ByteArray(2048)
                    proc.inputStream.use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read < 0) break
                            captured.append(buf, read)
                        }
                    }
                }
            }, "codex-auth-verify-reader").apply {
                isDaemon = true
                start()
            }
            val finished = proc.waitFor(12L, java.util.concurrent.TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                runCatching { proc.waitFor(2L, java.util.concurrent.TimeUnit.SECONDS) }
                runCatching { proc.inputStream.close() }
                runCatching { readerThread.join(1000L) }
                error("Timed out verifying Codex credentials")
            }
            runCatching { readerThread.join(1000L) }
            val output = captured.asUtf8String()
            if (proc.exitValue() != 0) {
                error("Codex verification failed: ${output.trim().take(120)}")
            }
            Unit
        }
    }

    companion object {
        private class ByteArrayOutputStreamCap(private val maxBytes: Int) {
            private val out = java.io.ByteArrayOutputStream()
            @Synchronized
            fun append(buf: ByteArray, len: Int) {
                val remaining = maxBytes - out.size()
                if (remaining > 0) {
                    out.write(buf, 0, minOf(len, remaining))
                }
            }
            @Synchronized
            fun asUtf8String(): String = out.toString(Charsets.UTF_8.name())
        }

        const val RELATIVE_AUTH_PATH = "root/.codex/auth.json"
        private const val MIN_API_KEY_LENGTH = 8
        private const val MAX_API_KEY_LENGTH = 512
        private val lock = Any()

        fun normalizeAndValidateApiKey(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.length < MIN_API_KEY_LENGTH || trimmed.length > MAX_API_KEY_LENGTH) return null
            if (trimmed.any { it == '\n' || it == '\r' || it == '\u0000' || it.isISOControl() }) {
                return null
            }
            return trimmed
        }

        private fun JSONObject.optNonNullString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            val v = optString(key, "").trim()
            return if (v.isEmpty() || v.equals("null", ignoreCase = true)) null else v
        }

        fun hasCredentials(authFile: File): Boolean = synchronized(lock) {
            if (!authFile.exists() || !authFile.isFile) return false
            val text = runCatching { authFile.readText(Charsets.UTF_8).trim() }.getOrNull().orEmpty()
            if (text.isEmpty()) return false
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return false
            json.optNonNullString("OPENAI_API_KEY") != null ||
                json.optJSONObject("tokens")?.optNonNullString("access_token") != null
        }

        fun readApiKey(authFile: File): String? = synchronized(lock) {
            if (!authFile.exists() || !authFile.isFile) return null
            val text = runCatching { authFile.readText(Charsets.UTF_8).trim() }.getOrNull().orEmpty()
            if (text.isEmpty()) return null
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
            json.optNonNullString("OPENAI_API_KEY")
        }

        fun getMaskedPreview(authFile: File): String? = synchronized(lock) {
            if (!authFile.exists() || !authFile.isFile) return null
            val text = runCatching { authFile.readText(Charsets.UTF_8).trim() }.getOrNull().orEmpty()
            if (text.isEmpty()) return null
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
            val apiKey = json.optNonNullString("OPENAI_API_KEY")
            if (apiKey != null) return OpenCodeAuthManager.maskSecret(apiKey)
            val oauthToken = json.optJSONObject("tokens")?.optNonNullString("access_token")
            if (oauthToken != null) {
                return if (extractPlanTypeFromTokens(json.optJSONObject("tokens")).equals("free", ignoreCase = true)) {
                    "ChatGPT Free OAuth"
                } else {
                    "ChatGPT OAuth"
                }
            }
            return null
        }

        fun isFreeChatGptAccount(authFile: File): Boolean = synchronized(lock) {
            if (!authFile.exists() || !authFile.isFile) return false
            val text = runCatching { authFile.readText(Charsets.UTF_8).trim() }.getOrNull().orEmpty()
            if (text.isEmpty()) return false
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return false
            if (json.optNonNullString("OPENAI_API_KEY") != null) return false
            extractPlanTypeFromTokens(json.optJSONObject("tokens")).equals("free", ignoreCase = true)
        }

        internal fun extractPlanTypeFromTokens(tokens: JSONObject?): String? {
            if (tokens == null) return null
            val jwt = tokens.optNonNullString("id_token")
                ?: tokens.optNonNullString("access_token")
                ?: return null
            return extractPlanTypeFromJwt(jwt)
        }

        internal fun extractPlanTypeFromJwt(jwt: String): String? {
            val parts = jwt.split('.')
            if (parts.size < 2) return null
            return runCatching {
                val payloadBytes = java.util.Base64.getUrlDecoder().decode(parts[1])
                val payloadJson = JSONObject(String(payloadBytes, Charsets.UTF_8))
                payloadJson.optJSONObject("https://api.openai.com/auth")
                    ?.optNonNullString("chatgpt_plan_type")
                    ?: payloadJson.optNonNullString("chatgpt_plan_type")
            }.getOrNull()
        }

        fun saveApiKey(authFile: File, apiKey: String): Result<Unit> {
            val validKey = normalizeAndValidateApiKey(apiKey)
                ?: return Result.failure(
                    IllegalArgumentException("Invalid API key. Key must be $MIN_API_KEY_LENGTH–$MAX_API_KEY_LENGTH characters with no line breaks.")
                )
            return synchronized(lock) {
                runCatching {
                    val root = if (authFile.exists() && authFile.isFile) {
                        val text = authFile.readText(Charsets.UTF_8).trim()
                        if (text.isEmpty()) JSONObject() else JSONObject(text)
                    } else {
                        JSONObject()
                    }
                    root.put("OPENAI_API_KEY", validKey)
                    writeAtomically(authFile, root)
                }
            }
        }

        fun clearAuth(authFile: File): Result<Unit> = synchronized(lock) {
            runCatching {
                if (authFile.exists() && !authFile.delete()) {
                    error("Failed to remove Codex credentials")
                }
            }
        }

        private fun writeAtomically(authFile: File, root: JSONObject) {
            val parent = authFile.parentFile ?: error("Auth file has no parent")
            if (!parent.exists() && !parent.mkdirs()) {
                error("Failed to create Codex auth directory")
            }
            parent.setReadable(false, false); parent.setReadable(true, true)
            parent.setWritable(false, false); parent.setWritable(true, true)
            parent.setExecutable(false, false); parent.setExecutable(true, true)

            val tmp = File(parent, "${authFile.name}.tmp.${System.nanoTime()}")
            try {
                tmp.writeText(root.toString(2) + "\n", Charsets.UTF_8)
                tmp.setReadable(false, false); tmp.setReadable(true, true)
                tmp.setWritable(false, false); tmp.setWritable(true, true)
                try {
                    Files.move(tmp.toPath(), authFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(tmp.toPath(), authFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
                authFile.setReadable(false, false); authFile.setReadable(true, true)
                authFile.setWritable(false, false); authFile.setWritable(true, true)
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }
    }
}
