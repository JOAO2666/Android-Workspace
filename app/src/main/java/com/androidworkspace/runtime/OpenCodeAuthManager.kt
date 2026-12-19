package com.androidworkspace.runtime

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

data class OpenCodeProviderPreset(
    val id: String,
    val displayName: String,
    val keyHint: String,
    val authHint: String,
    val supportsApiKey: Boolean = true,
    val supportsOAuthInTerminal: Boolean = false
)

data class OpenCodeAuthEntry(
    val providerId: String,
    val type: String,
    val maskedPreview: String,
    val isExpired: Boolean = false
)

/**
 * Manages OpenCode CLI provider credentials stored in
 * `$HOME/.local/share/opencode/auth.json` inside the Alpine rootfs.
 */
class OpenCodeAuthManager(private val context: Context) {

    fun getAuthFile(): File {
        val alpineDir = AlpineManager.getInstance(context).alpineDir
        return File(alpineDir, RELATIVE_AUTH_PATH)
    }

    fun listEntries(): List<OpenCodeAuthEntry> = parseAuthFile(getAuthFile())

    fun hasAnyCredentials(): Boolean = hasAnyCredentials(getAuthFile())

    fun saveApiKey(providerId: String, apiKey: String): Result<Unit> =
        saveApiKey(getAuthFile(), providerId, apiKey)

    fun removeProvider(providerId: String): Result<Unit> =
        removeProvider(getAuthFile(), providerId)

    fun clearAll(): Result<Unit> = clearAll(getAuthFile())

    fun verifySavedCredentials(providerId: String): Result<Unit> {
        val validId = normalizeAndValidateProviderId(providerId)
            ?: return Result.failure(IllegalArgumentException("Invalid provider ID."))
        val entries = listEntries()
        if (entries.none { it.providerId.equals(validId, ignoreCase = true) }) {
            return Result.failure(IllegalStateException("Credentials were not found after saving."))
        }
        if (!OpenCodeInstallManager.getInstance(context).isInstalled()) {
            return Result.success(Unit)
        }
        return runCatching {
            val alpineManager = AlpineManager.getInstance(context)
            alpineManager.ensureRootfsConfigured()
            val fullCmd = ProotRunner.buildProotArgs(
                context = context,
                alpineDir = alpineManager.alpineDir,
                command = listOf("/usr/local/bin/opencode", "auth", "list"),
                workingDir = "/root"
            )
            val prootEnv = ProotRunner.getProotEnvironment(context, alpineManager.alpineDir)
            val pb = ProcessBuilder(fullCmd)
            pb.directory(ProotRunner.getProotTmpDir(context))
            val env = pb.environment()
            EnvironmentBootstrapper(context).clearedVars.forEach { env.remove(it) }
            env.remove("LD_LIBRARY_PATH")
            for ((k, v) in prootEnv) env[k] = v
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
            }, "opencode-auth-verify-reader").apply {
                isDaemon = true
                start()
            }
            val finished = proc.waitFor(12L, java.util.concurrent.TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                runCatching { proc.waitFor(2L, java.util.concurrent.TimeUnit.SECONDS) }
                runCatching { proc.inputStream.close() }
                runCatching { readerThread.join(1000L) }
                error("Timed out verifying OpenCode credentials")
            }
            runCatching { readerThread.join(1000L) }
            val output = captured.asUtf8String()
            val code = proc.exitValue()
            if (code != 0) {
                error("OpenCode verification failed (exit $code): ${output.trim().take(120)}")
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

        const val RELATIVE_AUTH_PATH = "root/.local/share/opencode/auth.json"
        private const val MIN_API_KEY_LENGTH = 8
        private const val MAX_API_KEY_LENGTH = 512
        private val PROVIDER_ID_REGEX = Regex("^[a-z0-9][a-z0-9._-]{0,63}$")
        private val lock = Any()

        val PRESET_PROVIDERS: List<OpenCodeProviderPreset> = listOf(
            OpenCodeProviderPreset(
                id = "anthropic",
                displayName = "Anthropic (Claude)",
                keyHint = "sk-ant-api03-...",
                authHint = "Enter an API key from console.anthropic.com, or use Terminal login for Claude Pro/Max OAuth.",
                supportsApiKey = true,
                supportsOAuthInTerminal = true
            ),
            OpenCodeProviderPreset(
                id = "openai",
                displayName = "OpenAI",
                keyHint = "sk-proj-...",
                authHint = "Enter an API key from platform.openai.com, or use Terminal login for ChatGPT Plus/Pro OAuth.",
                supportsApiKey = true,
                supportsOAuthInTerminal = true
            ),
            OpenCodeProviderPreset(
                id = "google",
                displayName = "Google (Gemini)",
                keyHint = "AIza...",
                authHint = "Enter a Gemini API key from aistudio.google.com.",
                supportsApiKey = true,
                supportsOAuthInTerminal = false
            ),
            OpenCodeProviderPreset(
                id = "openrouter",
                displayName = "OpenRouter",
                keyHint = "sk-or-v1-...",
                authHint = "Enter an OpenRouter API key from openrouter.ai/keys.",
                supportsApiKey = true,
                supportsOAuthInTerminal = false
            ),
            OpenCodeProviderPreset(
                id = "opencode",
                displayName = "OpenCode Zen",
                keyHint = "oc-...",
                authHint = "Enter your OpenCode Zen API key from opencode.ai/auth.",
                supportsApiKey = true,
                supportsOAuthInTerminal = true
            ),
            OpenCodeProviderPreset(
                id = "github-copilot",
                displayName = "GitHub Copilot",
                keyHint = "",
                authHint = "GitHub Copilot uses interactive OAuth device login. Tap 'Interactive Login in Terminal' below.",
                supportsApiKey = false,
                supportsOAuthInTerminal = true
            ),
            OpenCodeProviderPreset(
                id = "groq",
                displayName = "Groq",
                keyHint = "gsk_...",
                authHint = "Enter a Groq API key from console.groq.com.",
                supportsApiKey = true,
                supportsOAuthInTerminal = false
            ),
            OpenCodeProviderPreset(
                id = "deepseek",
                displayName = "DeepSeek",
                keyHint = "sk-...",
                authHint = "Enter a DeepSeek API key from platform.deepseek.com.",
                supportsApiKey = true,
                supportsOAuthInTerminal = false
            ),
            OpenCodeProviderPreset(
                id = "xai",
                displayName = "xAI (Grok)",
                keyHint = "xai-...",
                authHint = "Enter an xAI API key from console.x.ai.",
                supportsApiKey = true,
                supportsOAuthInTerminal = false
            )
        )

        fun displayNameFor(providerId: String): String {
            val normalized = providerId.trim().lowercase(Locale.ROOT)
            return PRESET_PROVIDERS.firstOrNull { it.id == normalized }?.displayName
                ?: providerId.trim()
        }

        fun normalizeAndValidateProviderId(raw: String): String? {
            val normalized = raw.trim().lowercase(Locale.ROOT)
            if (normalized.isEmpty()) return null
            return if (PROVIDER_ID_REGEX.matches(normalized)) normalized else null
        }

        fun normalizeAndValidateApiKey(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.length < MIN_API_KEY_LENGTH || trimmed.length > MAX_API_KEY_LENGTH) return null
            if (trimmed.any { it == '\n' || it == '\r' || it == '\u0000' || it.isISOControl() }) {
                return null
            }
            return trimmed
        }

        fun maskSecret(secret: String): String {
            val trimmed = secret.trim()
            if (trimmed.length <= 10) return "••••••••"
            return "${trimmed.take(4)}•••••${trimmed.takeLast(4)}"
        }

        fun parseAuthFile(authFile: File, nowMs: Long = System.currentTimeMillis()): List<OpenCodeAuthEntry> {
            synchronized(lock) {
                if (!authFile.exists() || !authFile.isFile) return emptyList()
                val content = runCatching { authFile.readText(Charsets.UTF_8) }.getOrNull() ?: return emptyList()
                return parseAuthJson(content, nowMs)
            }
        }

        fun parseAuthJson(jsonText: String, nowMs: Long = System.currentTimeMillis()): List<OpenCodeAuthEntry> {
            val trimmed = jsonText.trim()
            if (trimmed.isEmpty()) return emptyList()
            val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return emptyList()
            val entries = mutableListOf<OpenCodeAuthEntry>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val providerId = keys.next()
                if (providerId.isBlank()) continue
                val value = root.opt(providerId)
                when (value) {
                    is JSONObject -> {
                        val type = value.optString("type", "").ifBlank { "unknown" }
                        val key = value.optString("key", "")
                        val access = value.optString("access", "")
                        val token = value.optString("token", "")
                        val expires = value.optLong("expires", -1L)
                        val isExpired = type == "oauth" && expires > 0L && expires < nowMs
                        val preview = when {
                            key.isNotBlank() -> maskSecret(key)
                            access.isNotBlank() -> maskSecret(access)
                            token.isNotBlank() -> maskSecret(token)
                            type == "oauth" -> "OAuth session"
                            else -> "Configured"
                        }
                        entries += OpenCodeAuthEntry(
                            providerId = providerId,
                            type = type,
                            maskedPreview = preview,
                            isExpired = isExpired
                        )
                    }
                    is String -> {
                        if (value.isNotBlank()) {
                            entries += OpenCodeAuthEntry(
                                providerId = providerId,
                                type = "api",
                                maskedPreview = maskSecret(value),
                                isExpired = false
                            )
                        }
                    }
                }
            }
            return entries.sortedBy { it.providerId.lowercase(Locale.ROOT) }
        }

        fun hasAnyCredentials(authFile: File): Boolean = parseAuthFile(authFile).isNotEmpty()

        fun saveApiKey(authFile: File, providerId: String, apiKey: String): Result<Unit> {
            val validId = normalizeAndValidateProviderId(providerId)
                ?: return Result.failure(IllegalArgumentException("Invalid provider ID. Use lowercase letters, numbers, '.', '-', or '_'."))
            val validKey = normalizeAndValidateApiKey(apiKey)
                ?: return Result.failure(IllegalArgumentException("Invalid API key. Key must be $MIN_API_KEY_LENGTH–$MAX_API_KEY_LENGTH characters with no line breaks."))

            return synchronized(lock) {
                runCatching {
                    val root = readExistingJsonOrThrow(authFile)
                    val entry = JSONObject().apply {
                        put("type", "api")
                        put("key", validKey)
                    }
                    root.put(validId, entry)
                    writeAuthJsonAtomically(authFile, root)
                }
            }
        }

        fun removeProvider(authFile: File, providerId: String): Result<Unit> {
            val rawId = providerId.trim()
            if (rawId.isEmpty()) {
                return Result.failure(IllegalArgumentException("Invalid provider ID."))
            }
            return synchronized(lock) {
                runCatching {
                    if (!authFile.exists()) {
                        throw IllegalStateException("No OpenCode credentials file found.")
                    }
                    val root = readExistingJsonOrThrow(authFile)
                    val matchingKey = when {
                        root.has(rawId) -> rawId
                        else -> root.keys().asSequence().firstOrNull { it.equals(rawId, ignoreCase = true) }
                    } ?: throw IllegalStateException("Provider '$rawId' was not found.")
                    root.remove(matchingKey)
                    writeAuthJsonAtomically(authFile, root)
                }
            }
        }

        fun clearAll(authFile: File): Result<Unit> = synchronized(lock) {
            runCatching {
                if (authFile.exists()) {
                    if (!authFile.delete()) {
                        error("Failed to delete ${authFile.name}")
                    }
                }
            }
        }

        private fun readExistingJsonOrThrow(authFile: File): JSONObject {
            if (!authFile.exists() || !authFile.isFile) return JSONObject()
            val text = authFile.readText(Charsets.UTF_8).trim()
            if (text.isEmpty()) return JSONObject()
            return runCatching { JSONObject(text) }.getOrElse { err ->
                throw IllegalStateException(
                    "Existing auth.json is malformed and was not overwritten: ${err.message}",
                    err
                )
            }
        }

        private fun writeAuthJsonAtomically(authFile: File, root: JSONObject) {
            val parent = authFile.parentFile
                ?: throw IllegalStateException("Auth file has no parent directory")
            if (!parent.exists() && !parent.mkdirs()) {
                throw IllegalStateException("Failed to create OpenCode auth directory")
            }
            applyOwnerOnlyDirPermissions(parent)
            val tmpFile = File(parent, "${authFile.name}.tmp.${System.nanoTime()}")
            try {
                tmpFile.writeText(root.toString(2) + "\n", Charsets.UTF_8)
                applyOwnerOnlyPermissions(tmpFile)
                try {
                    Files.move(
                        tmpFile.toPath(),
                        authFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(
                        tmpFile.toPath(),
                        authFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                }
                applyOwnerOnlyPermissions(authFile)
            } finally {
                if (tmpFile.exists()) {
                    tmpFile.delete()
                }
            }
        }

        private fun applyOwnerOnlyDirPermissions(dir: File) {
            dir.setReadable(false, false)
            dir.setReadable(true, true)
            dir.setWritable(false, false)
            dir.setWritable(true, true)
            dir.setExecutable(false, false)
            dir.setExecutable(true, true)
        }

        private fun applyOwnerOnlyPermissions(file: File) {
            file.setReadable(false, false)
            file.setReadable(true, true)
            file.setWritable(false, false)
            file.setWritable(true, true)
            file.setExecutable(false, false)
        }
    }
}
