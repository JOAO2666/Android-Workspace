package com.androidworkspace.runtime

import android.content.Context
import android.util.Log
import com.androidworkspace.service.AppSettings
import com.androidworkspace.service.ChatLogger
import com.androidworkspace.service.EngineType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

sealed class CodexInstallState {
    object NotInstalled : CodexInstallState()
    data class Downloading(
        val progress: Float,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val phaseLabel: String
    ) : CodexInstallState()
    data class Extracting(
        val progress: Float,
        val statusLabel: String
    ) : CodexInstallState()
    data class Ready(
        val version: String,
        val binaryPath: String
    ) : CodexInstallState()
    data class Error(
        val message: String
    ) : CodexInstallState()
}

/**
 * Manages on-demand installation and lifecycle of the OpenAI Codex CLI
 * (`codex-aarch64-unknown-linux-musl`) inside the Alpine Linux PRoot rootfs.
 */
class CodexInstallManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "CodexInstallManager"
        private const val RELEASES_LATEST_API_URL =
            "https://api.github.com/repos/openai/codex/releases/latest"
        private const val ASSET_NAME = "codex-aarch64-unknown-linux-musl.tar.gz"
        private const val VERSION_FILE_NAME = ".codex-version"
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val MAX_REDIRECTS = 5
        private const val MAX_DOWNLOAD_BYTES = 250L * 1024L * 1024L

        private val ALLOWED_DOWNLOAD_HOSTS = setOf(
            "api.github.com",
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )

        @Volatile
        private var INSTANCE: CodexInstallManager? = null

        fun getInstance(context: Context): CodexInstallManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CodexInstallManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        internal fun isAllowedDownloadUrl(rawUrl: String): Boolean {
            val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (uri.userInfo != null) return false
            if (uri.port != -1 && uri.port != 443) return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            return host in ALLOWED_DOWNLOAD_HOSTS
        }

        internal fun extractCodexBinaryFromTarGz(
            archiveFile: File,
            destinationFile: File
        ): Boolean {
            if (!OpenCodeInstallManager.extractBinaryFromTarGz(
                    archive = archiveFile,
                    destination = destinationFile,
                    allowedBinaryNames = setOf("codex", "codex-aarch64-unknown-linux-musl")
                )
            ) {
                return false
            }
            return OpenCodeInstallManager.validateElfBinary(destinationFile)
        }
    }

    private val logger = ChatLogger.getInstance(context)
    private val alpineManager = AlpineManager.getInstance(context)
    private val installMutex = Mutex()

    private val _installState = MutableStateFlow<CodexInstallState>(CodexInstallState.NotInstalled)
    val installState: StateFlow<CodexInstallState> = _installState.asStateFlow()

    init {
        refreshStatusSync()
    }

    fun getGuestBinaryPath(): String {
        val bin = getHostBinaryFile()
        if (bin.exists() && bin.isFile && bin.length() > 0L) {
            return "/usr/local/bin/codex"
        }
        val npmBin = File(alpineManager.alpineDir, "usr/local/lib/node_modules/@openai/codex/bin/codex.js")
        if (npmBin.exists() && npmBin.isFile) {
            return "/usr/local/lib/node_modules/@openai/codex/bin/codex.js"
        }
        return "/usr/local/bin/codex"
    }

    fun getHostBinaryFile(): File = File(alpineManager.alpineDir, "usr/local/bin/codex")

    private fun getVersionFile(): File = File(alpineManager.alpineDir, "usr/local/bin/$VERSION_FILE_NAME")

    fun isInstalled(): Boolean {
        val bin = getHostBinaryFile()
        if (bin.exists() && bin.isFile && bin.length() > 0L) return true
        val npmBin = File(alpineManager.alpineDir, "usr/local/lib/node_modules/@openai/codex/bin/codex.js")
        return npmBin.exists() && npmBin.isFile
    }

    fun getInstalledVersion(): String? {
        val vFile = getVersionFile()
        return if (vFile.exists() && vFile.isFile) {
            runCatching { vFile.readText().trim().ifBlank { null } }.getOrNull()
        } else null
    }

    fun refreshStatusSync() {
        if (isInstalled()) {
            val ver = getInstalledVersion() ?: "installed"
            _installState.value = CodexInstallState.Ready(ver, getGuestBinaryPath())
        } else if (_installState.value is CodexInstallState.Ready) {
            _installState.value = CodexInstallState.NotInstalled
        }
    }

    suspend fun refreshStatus() = withContext(Dispatchers.IO) {
        refreshStatusSync()
    }

    suspend fun install(): Result<Unit> = withContext(Dispatchers.IO) {
        installMutex.withLock {
            if (isInstalled()) {
                refreshStatusSync()
                return@withLock Result.success(Unit)
            }
            if (!alpineManager.isInstalled()) {
                _installState.value = CodexInstallState.Downloading(0f, 0L, 0L, "Installing Alpine Linux environment...")
                val alpineRes = alpineManager.install()
                if (alpineRes.isFailure) {
                    val msg = alpineRes.exceptionOrNull()?.message ?: "Failed to install Alpine Linux"
                    _installState.value = CodexInstallState.Error(msg)
                    return@withLock Result.failure(IllegalStateException(msg))
                }
                AppSettings.getInstance(context).setAlpineInstalled(true)
            }

            val archive = File(context.cacheDir, "codex_download_${System.currentTimeMillis()}.tar.gz")
            try {
                _installState.value = CodexInstallState.Downloading(0.05f, 0L, 0L, "Resolving latest Codex CLI release...")
                val (version, downloadUrl) = resolveLatestRelease()
                if (!isAllowedDownloadUrl(downloadUrl)) {
                    error("Blocked untrusted download URL")
                }

                downloadWithProgress(downloadUrl, archive) { downloaded, total ->
                    val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
                    _installState.value = CodexInstallState.Downloading(
                        progress = frac,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                        phaseLabel = "Downloading Codex $version..."
                    )
                }

                _installState.value = CodexInstallState.Extracting(0.6f, "Extracting Codex CLI binary...")
                val dest = getHostBinaryFile()
                val staged = File(dest.parentFile, "codex.staged.${System.nanoTime()}")
                if (!extractCodexBinaryFromTarGz(archive, staged)) {
                    staged.delete()
                    error("Failed to extract valid aarch64 Codex binary from archive")
                }
                staged.setExecutable(true, false)
                staged.setReadable(true, false)
                dest.parentFile?.mkdirs()
                Files.move(staged.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
                dest.setExecutable(true, false)
                getVersionFile().writeText(version)
                _installState.value = CodexInstallState.Ready(version, getGuestBinaryPath())
                logger.logSettings("CODEX_INSTALLED", "version=$version")
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Codex install failed", e)
                val msg = e.message ?: "Codex installation failed"
                _installState.value = CodexInstallState.Error(msg)
                Result.failure(e)
            } finally {
                if (archive.exists()) archive.delete()
            }
        }
    }

    suspend fun uninstall(): Unit = withContext(Dispatchers.IO) {
        installMutex.withLock {
            runCatching { getHostBinaryFile().delete() }
            runCatching { getVersionFile().delete() }
            val appSettings = AppSettings.getInstance(context)
            if (appSettings.selectedEngine.value == EngineType.CODEX) {
                appSettings.setSelectedEngine(EngineType.AGY)
            }
            _installState.value = CodexInstallState.NotInstalled
            logger.logSettings("CODEX_UNINSTALLED", "Removed Codex binary")
        }
    }

    private fun resolveLatestRelease(): Pair<String, String> {
        val conn = openConnectionFollowingRedirects(RELEASES_LATEST_API_URL)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("GitHub API returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").ifBlank { "latest" }
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    if (asset.optString("name") == ASSET_NAME) {
                        val url = asset.optString("browser_download_url")
                        if (url.isNotBlank()) return tag to url
                    }
                }
            }
            error("Release $tag does not contain $ASSET_NAME")
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECTS) {
            if (!isAllowedDownloadUrl(currentUrl)) {
                error("Blocked untrusted redirect URL: $currentUrl")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "AndroidWorkspace/1.0")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) error("Redirect without Location header")
                currentUrl = URI(currentUrl).resolve(loc).toString()
                continue
            }
            return conn
        }
        error("Too many HTTP redirects")
    }

    private fun downloadWithProgress(
        url: String,
        destination: File,
        onProgress: (Long, Long) -> Unit
    ) {
        val conn = openConnectionFollowingRedirects(url)
        try {
            if (conn.responseCode !in 200..299) {
                error("Download failed with HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong
            if (total > MAX_DOWNLOAD_BYTES) {
                error("Archive exceeds maximum allowed size")
            }
            var downloaded = 0L
            conn.inputStream.use { input: InputStream ->
                FileOutputStream(destination).use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        downloaded += read
                        if (downloaded > MAX_DOWNLOAD_BYTES) {
                            error("Archive exceeded maximum allowed size")
                        }
                        out.write(buf, 0, read)
                        onProgress(downloaded, total)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }
}
