package com.androidworkspace.runtime

import android.content.Context
import android.system.Os
import android.util.Log
import com.androidworkspace.service.AppSettings
import com.androidworkspace.service.EngineType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream

sealed class OpenCodeInstallState {
    object NotInstalled : OpenCodeInstallState()
    data class Downloading(
        val progress: Float,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val phaseLabel: String
    ) : OpenCodeInstallState()
    data class Extracting(
        val progress: Float,
        val statusLabel: String
    ) : OpenCodeInstallState()
    data class Ready(
        val version: String,
        val binaryPath: String
    ) : OpenCodeInstallState()
    data class Error(
        val message: String
    ) : OpenCodeInstallState()
}

/**
 * Manages on-demand installation, cryptographic verification, ELF validation,
 * and lifecycle of the OpenCode CLI binary inside the Alpine Linux PRoot rootfs.
 */
class OpenCodeInstallManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "OpenCodeInstallManager"
        private const val RELEASES_LATEST_API_URL = "https://api.github.com/repos/anomalyco/opencode/releases/latest"
        private const val ASSET_NAME = "opencode-linux-arm64-musl.tar.gz"
        private const val FALLBACK_TAG = "v2.5.1"
        private const val FALLBACK_DOWNLOAD_URL =
            "https://github.com/anomalyco/opencode/releases/download/v2.5.1/opencode-linux-arm64-musl.tar.gz"
        private const val FALLBACK_SHA256 =
            "befa94dd732dbb13cfc10c01bb5c84cba25885ee82b4fa8edf656d6958ff96d7"

        const val MIN_REQUIRED_SPACE_BYTES = 450L * 1024L * 1024L
        const val MIN_OPENCODE_BINARY_SIZE = 10L * 1024L * 1024L
        private const val MAX_CHECKSUMS_BYTES = 1L * 1024L * 1024L
        private const val MAX_ASSET_BYTES = 512L * 1024L * 1024L
        private const val VERSION_FILE_NAME = ".opencode-version"
        private const val MAX_REDIRECTS = 5

        private val SHA256_HEX_REGEX = Regex("^[0-9a-f]{64}$")
        private val GNU_CHECKSUM_LINE_REGEX = Regex("""^\s*([0-9a-fA-F]{64})\s+\*?(.+?)\s*$""")
        private val BSD_CHECKSUM_LINE_REGEX = Regex("""^SHA256\s*\((.+?)\)\s*=\s*([0-9a-fA-F]{64})\s*$""", RegexOption.IGNORE_CASE)

        @Volatile
        private var INSTANCE: OpenCodeInstallManager? = null

        fun getInstance(context: Context): OpenCodeInstallManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OpenCodeInstallManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        internal fun isAllowedDownloadUrl(urlString: String): Boolean {
            return try {
                val url = URL(urlString)
                if (!url.protocol.equals("https", ignoreCase = true)) return false
                if (!url.userInfo.isNullOrEmpty()) return false
                if (url.port != -1 && url.port != 443) return false
                val host = url.host.lowercase(Locale.US)
                host == "github.com" ||
                    host == "api.github.com" ||
                    (host.endsWith(".githubusercontent.com") && host.length > ".githubusercontent.com".length)
            } catch (_: Exception) {
                false
            }
        }

        internal fun parseSha256Digest(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim().lowercase(Locale.US).removePrefix("sha256:").trim()
            return if (SHA256_HEX_REGEX.matches(cleaned)) cleaned else null
        }

        internal fun parseSha256FromChecksums(checksumsText: String, assetName: String): String? {
            val targetName = assetName.trim().substringAfterLast('/')
            if (targetName.isEmpty()) return null

            for (rawLine in checksumsText.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue

                GNU_CHECKSUM_LINE_REGEX.matchEntire(line)?.let { match ->
                    val hash = match.groupValues[1].lowercase(Locale.US)
                    val filePart = match.groupValues[2].trim().removePrefix("./").substringAfterLast('/')
                    if (filePart == targetName) {
                        return hash
                    }
                }

                BSD_CHECKSUM_LINE_REGEX.matchEntire(line)?.let { match ->
                    val filePart = match.groupValues[1].trim().removePrefix("./").substringAfterLast('/')
                    val hash = match.groupValues[2].lowercase(Locale.US)
                    if (filePart == targetName) {
                        return hash
                    }
                }
            }
            return null
        }

        /**
         * Validates 64-bit little-endian AArch64 ELF binary header (e_machine == 0x00B7).
         */
        internal fun validateElfBinary(file: File): Boolean {
            if (!file.exists() || !file.isFile || file.length() < 20L) return false
            return try {
                file.inputStream().use { input ->
                    val header = ByteArray(20)
                    val read = input.read(header)
                    read >= 20 &&
                        header[0] == 0x7F.toByte() &&
                        header[1] == 'E'.code.toByte() &&
                        header[2] == 'L'.code.toByte() &&
                        header[3] == 'F'.code.toByte() &&
                        header[4] == 0x02.toByte() &&
                        header[5] == 0x01.toByte() &&
                        header[18] == 0xB7.toByte() &&
                        header[19] == 0x00.toByte()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed reading ELF header: ${e.message}")
                false
            }
        }

        /**
         * Extracts the `opencode` regular-file entry from a `.tar.gz` archive safely:
         * supports ustar prefix paths, guards against Tar-Slip traversal, verifies entry truncation,
         * and writes via an atomic temp file -> final move.
         */
        internal fun extractBinaryFromTarGz(
            archive: File,
            destination: File,
            allowedBinaryNames: Set<String> = setOf("opencode")
        ): Boolean {
            if (destination.path.split('/', '\\').any { it == ".." }) {
                Log.e(TAG, "Tar-Slip detected: unsafe destination path ${destination.path}")
                return false
            }
            val targetDir = destination.parentFile ?: return false
            if (!targetDir.exists()) {
                targetDir.mkdirs()
            }
            val canonicalTargetDir = runCatching { targetDir.canonicalPath }.getOrNull() ?: return false
            val canonicalTargetPrefix = if (canonicalTargetDir.endsWith(File.separator)) {
                canonicalTargetDir
            } else {
                canonicalTargetDir + File.separator
            }
            val canonicalDest = runCatching { destination.canonicalPath }.getOrNull() ?: return false
            if (!canonicalDest.startsWith(canonicalTargetPrefix)) {
                Log.e(TAG, "Tar-Slip detected on destination path: $canonicalDest")
                return false
            }

            val tempDest = File(targetDir, ".${destination.name}.${System.nanoTime()}.tmp")
            try {
                BufferedInputStream(archive.inputStream()).use { bis ->
                    GZIPInputStream(bis).use { gzis ->
                        val header = ByteArray(512)
                        val skipBuf = ByteArray(32 * 1024)

                        while (true) {
                            var headerRead = 0
                            while (headerRead < 512) {
                                val r = gzis.read(header, headerRead, 512 - headerRead)
                                if (r == -1) break
                                headerRead += r
                            }
                            if (headerRead < 512) break

                            if (header.all { it == 0.toByte() }) break

                            val rawName = String(header, 0, 100, Charsets.US_ASCII).trim('\u0000', ' ')
                            val prefix = String(header, 345, 155, Charsets.US_ASCII).trim('\u0000', ' ')
                            val name = if (prefix.isNotEmpty() && rawName.isNotEmpty()) {
                                "$prefix/$rawName"
                            } else {
                                rawName
                            }

                            val sizeStr = String(header, 124, 12, Charsets.US_ASCII).trim('\u0000', ' ')
                            val size = try {
                                if (sizeStr.isBlank()) 0L else sizeStr.toLong(8)
                            } catch (_: Exception) {
                                return false
                            }
                            if (size < 0L) return false

                            val typeFlag = header[156].toInt().toChar()
                            val isRegularFile = typeFlag == '0' || typeFlag == '\u0000'
                            val padding = if (size % 512 != 0L) 512 - (size % 512) else 0L

                            val hasUnsafePath = name.isBlank() ||
                                name.contains("..") ||
                                name.startsWith("/") ||
                                name.contains("\\") ||
                                name.contains('\u0000')

                            if (hasUnsafePath) {
                                if (!skipStreamBytes(gzis, size + padding, skipBuf)) {
                                    return false
                                }
                                continue
                            }

                            val baseName = name.trimEnd('/').substringAfterLast('/')
                            if (isRegularFile && baseName in allowedBinaryNames && size >= 20L) {
                                if (Files.isSymbolicLink(tempDest.toPath()) || tempDest.exists()) {
                                    Files.deleteIfExists(tempDest.toPath())
                                }

                                var remaining = size
                                FileOutputStream(tempDest).use { fos ->
                                    val buf = ByteArray(64 * 1024)
                                    while (remaining > 0L) {
                                        val toRead = minOf(remaining, buf.size.toLong()).toInt()
                                        val read = gzis.read(buf, 0, toRead)
                                        if (read == -1) break
                                        fos.write(buf, 0, read)
                                        remaining -= read
                                    }
                                }

                                if (remaining > 0L) {
                                    Log.e(TAG, "Truncated tar entry for $name: remaining $remaining bytes")
                                    return false
                                }

                                if (!skipStreamBytes(gzis, padding, skipBuf)) {
                                    return false
                                }

                                moveFileReplacing(tempDest, destination)
                                return true
                            } else {
                                if (!skipStreamBytes(gzis, size + padding, skipBuf)) {
                                    return false
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error extracting OpenCode binary from tar.gz: ${e.message}", e)
            } finally {
                if (tempDest.exists()) {
                    runCatching { tempDest.delete() }
                }
            }
            return false
        }

        private fun moveFileReplacing(source: File, destination: File) {
            if (Files.isSymbolicLink(destination.toPath())) {
                Files.deleteIfExists(destination.toPath())
            }
            try {
                Files.move(
                    source.toPath(),
                    destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: Exception) {
                if (destination.exists()) destination.delete()
                if (!source.renameTo(destination)) {
                    source.inputStream().use { src ->
                        FileOutputStream(destination).use { dst ->
                            src.copyTo(dst)
                        }
                    }
                    source.delete()
                }
            }
        }

        private fun skipStreamBytes(stream: GZIPInputStream, totalBytes: Long, skipBuf: ByteArray): Boolean {
            var toSkip = totalBytes
            while (toSkip > 0L) {
                val toRead = minOf(toSkip, skipBuf.size.toLong()).toInt()
                val read = stream.read(skipBuf, 0, toRead)
                if (read == -1) return false
                toSkip -= read
            }
            return true
        }

        private fun parseVersionOutput(stdout: String): String {
            val firstLine = stdout.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
            return firstLine
                .removePrefix("opencode")
                .trim()
                .ifBlank { firstLine }
        }
    }

    private data class ReleaseAssetSpec(
        val tag: String,
        val downloadUrl: String,
        val expectedSha256: String,
        val expectedSize: Long
    )

    private val alpineManager = AlpineManager.getInstance(context)
    private val appSettings = AppSettings.getInstance(context)
    private val installMutex = Mutex()
    private val statusScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _installState = MutableStateFlow<OpenCodeInstallState>(OpenCodeInstallState.NotInstalled)
    val installState: StateFlow<OpenCodeInstallState> = _installState.asStateFlow()

    init {
        statusScope.launch {
            refreshStatus()
        }
    }

    fun getGuestBinaryPath(): String = "/usr/local/bin/opencode"

    fun getHostBinaryFile(): File = File(alpineManager.alpineDir, "usr/local/bin/opencode")

    private fun getVersionFile(): File = File(alpineManager.alpineDir, "usr/local/bin/$VERSION_FILE_NAME")

    fun isInstalled(): Boolean {
        val binary = getHostBinaryFile()
        return binary.exists() &&
            binary.isFile &&
            binary.length() >= MIN_OPENCODE_BINARY_SIZE &&
            validateElfBinary(binary)
    }

    fun getInstalledVersion(): String? {
        if (!isInstalled()) return null
        val versionFile = getVersionFile()
        val stored = runCatching {
            if (versionFile.exists() && versionFile.isFile) {
                versionFile.readText().trim()
            } else {
                ""
            }
        }.getOrDefault("")
        return stored.ifBlank { "installed" }
    }

    private fun computeCurrentState(): OpenCodeInstallState {
        return if (isInstalled()) {
            OpenCodeInstallState.Ready(
                version = getInstalledVersion() ?: "installed",
                binaryPath = getHostBinaryFile().absolutePath
            )
        } else {
            OpenCodeInstallState.NotInstalled
        }
    }

    suspend fun refreshStatus(): OpenCodeInstallState = withContext(Dispatchers.IO) {
        if (installMutex.isLocked) {
            return@withContext _installState.value
        }
        val state = computeCurrentState()
        _installState.value = state
        state
    }

    suspend fun install(): Result<String> = withContext(Dispatchers.IO) {
        installMutex.withLock {
            var tempArchive: File? = null
            var stagedBinary: File? = null
            var backupBinary: File? = null
            val hostBinary = getHostBinaryFile()
            try {
                // 1. Storage pre-flight (450 MB minimum)
                val usableBytes = context.filesDir.usableSpace
                if (usableBytes < MIN_REQUIRED_SPACE_BYTES) {
                    val availMb = usableBytes / (1024L * 1024L)
                    val requiredMb = MIN_REQUIRED_SPACE_BYTES / (1024L * 1024L)
                    val msg = "Insufficient storage space (${availMb} MB available, ${requiredMb} MB needed for OpenCode)."
                    _installState.value = OpenCodeInstallState.Error(msg)
                    return@withLock Result.failure(IllegalStateException(msg))
                }

                // 2. Ensure Alpine base is installed
                if (!alpineManager.isInstalled()) {
                    _installState.value = OpenCodeInstallState.Downloading(
                        progress = -1f,
                        bytesDownloaded = 0L,
                        totalBytes = 0L,
                        phaseLabel = "Installing Alpine Linux base..."
                    )
                    alpineManager.install().getOrElse { err ->
                        val msg = "Failed to install Alpine Linux base: ${err.message ?: "unknown error"}"
                        _installState.value = OpenCodeInstallState.Error(msg)
                        return@withLock Result.failure(IllegalStateException(msg, err))
                    }
                    appSettings.setAlpineInstalled(true)
                }

                // 3. Configure rootfs
                alpineManager.ensureRootfsConfigured()

                // 4. Install libstdc++ and ca-certificates
                _installState.value = OpenCodeInstallState.Downloading(
                    progress = -1f,
                    bytesDownloaded = 0L,
                    totalBytes = 0L,
                    phaseLabel = "Installing libstdc++ and TLS certificates..."
                )
                val pkgResult = alpineManager.installPackages("libstdc++", "ca-certificates")
                if (pkgResult.exitCode != 0) {
                    val errDetail = pkgResult.stderr.ifBlank { pkgResult.stdout }
                        .ifBlank { "apk exited with code ${pkgResult.exitCode}" }
                    val msg = "Failed to install OpenCode Alpine dependencies: $errDetail"
                    _installState.value = OpenCodeInstallState.Error(msg)
                    return@withLock Result.failure(IllegalStateException(msg))
                }

                // 5. Resolve latest release + SHA-256 digest (fail-closed, fallback on 403/429 rate-limit)
                _installState.value = OpenCodeInstallState.Downloading(
                    progress = -1f,
                    bytesDownloaded = 0L,
                    totalBytes = 0L,
                    phaseLabel = "Checking latest OpenCode release..."
                )
                val release = resolveReleaseAsset()

                // 6. Download tar.gz to cacheDir
                val archive = File(context.cacheDir, "opencode_download_${System.currentTimeMillis()}.tar.gz")
                tempArchive = archive
                val downloadedSha256 = downloadAssetWithDigest(
                    downloadUrl = release.downloadUrl,
                    destination = archive,
                    tag = release.tag,
                    expectedSizeHint = release.expectedSize
                )

                // 7. Verify SHA-256 checksum
                _installState.value = OpenCodeInstallState.Extracting(
                    progress = -1f,
                    statusLabel = "Verifying SHA-256 checksum..."
                )
                if (!downloadedSha256.equals(release.expectedSha256, ignoreCase = true)) {
                    throw SecurityException("OpenCode archive SHA-256 checksum mismatch")
                }

                // 8. Extract binary safely to staging file + validate AArch64 ELF + chmod 0755 BEFORE replacing hostBinary
                _installState.value = OpenCodeInstallState.Extracting(
                    progress = -1f,
                    statusLabel = "Extracting OpenCode binary..."
                )
                val parentDir = hostBinary.parentFile
                    ?: throw IllegalStateException("Missing parent directory for OpenCode binary")
                parentDir.mkdirs()
                val staged = File(parentDir, "opencode.staged")
                stagedBinary = staged
                if (Files.isSymbolicLink(staged.toPath()) || staged.exists()) {
                    Files.deleteIfExists(staged.toPath())
                }
                val extracted = extractBinaryFromTarGz(archive, staged)
                if (!extracted || !staged.exists() || staged.length() < MIN_OPENCODE_BINARY_SIZE) {
                    runCatching { staged.delete() }
                    throw IllegalStateException("Failed to extract valid OpenCode binary from archive")
                }
                if (!validateElfBinary(staged)) {
                    runCatching { staged.delete() }
                    throw SecurityException("Extracted OpenCode binary failed AArch64 ELF validation")
                }
                applyExecutablePermissions0755(staged)

                val backup = File(parentDir, "opencode.bak")
                if (Files.isSymbolicLink(backup.toPath()) || backup.exists()) {
                    Files.deleteIfExists(backup.toPath())
                }
                if (Files.isSymbolicLink(hostBinary.toPath())) {
                    Files.deleteIfExists(hostBinary.toPath())
                } else if (hostBinary.exists()) {
                    moveFileReplacing(hostBinary, backup)
                    backupBinary = backup
                }
                moveFileReplacing(staged, hostBinary)
                applyExecutablePermissions0755(hostBinary)

                // 9. Sync Alpine binaries + verify inside PRoot
                alpineManager.syncAlpineBinaries()
                _installState.value = OpenCodeInstallState.Extracting(
                    progress = -1f,
                    statusLabel = "Verifying OpenCode inside PRoot..."
                )
                val verifyResult = ProotRunner.execute(
                    context = context,
                    alpineDir = alpineManager.alpineDir,
                    command = listOf(getGuestBinaryPath(), "--version")
                )
                if (verifyResult.exitCode != 0) {
                    val savedBackup = backupBinary
                    if (savedBackup != null && savedBackup.exists()) {
                        moveFileReplacing(savedBackup, hostBinary)
                        applyExecutablePermissions0755(hostBinary)
                        backupBinary = null
                    } else {
                        runCatching { hostBinary.delete() }
                    }
                    val errDetail = verifyResult.stderr.ifBlank { verifyResult.stdout }
                        .ifBlank { "exit code ${verifyResult.exitCode}" }
                    throw IllegalStateException("OpenCode verification inside PRoot failed: $errDetail")
                }

                backupBinary?.let { bak ->
                    if (bak.exists()) runCatching { bak.delete() }
                }
                backupBinary = null

                val version = parseVersionOutput(verifyResult.stdout).ifBlank { release.tag }
                getVersionFile().writeText(version)

                // 10. Emit Ready
                _installState.value = OpenCodeInstallState.Ready(
                    version = version,
                    binaryPath = hostBinary.absolutePath
                )
                Log.i(TAG, "OpenCode $version installed successfully at ${hostBinary.absolutePath}")
                Result.success(version)
            } catch (e: CancellationException) {
                _installState.value = computeCurrentState()
                throw e
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "OpenCode installation failed"
                Log.e(TAG, "OpenCode install failed: $msg", e)
                _installState.value = OpenCodeInstallState.Error(msg)
                Result.failure(e)
            } finally {
                stagedBinary?.let { file ->
                    if (file.exists() || Files.isSymbolicLink(file.toPath())) {
                        runCatching { Files.deleteIfExists(file.toPath()) }
                    }
                }
                backupBinary?.let { bak ->
                    if (bak.exists()) {
                        runCatching {
                            if (!hostBinary.exists()) {
                                moveFileReplacing(bak, hostBinary)
                            } else {
                                bak.delete()
                            }
                        }
                    }
                }
                tempArchive?.let { file ->
                    if (file.exists()) {
                        runCatching { file.delete() }
                    }
                }
            }
        }
    }

    suspend fun uninstall(): Result<Unit> = withContext(Dispatchers.IO) {
        installMutex.withLock {
            runCatching {
                val hostBinary = getHostBinaryFile()
                if (hostBinary.exists() || Files.isSymbolicLink(hostBinary.toPath())) {
                    Files.deleteIfExists(hostBinary.toPath())
                }
                val versionFile = getVersionFile()
                if (versionFile.exists() || Files.isSymbolicLink(versionFile.toPath())) {
                    Files.deleteIfExists(versionFile.toPath())
                }
                if (appSettings.selectedEngine.value == EngineType.OPENCODE) {
                    appSettings.setSelectedEngine(EngineType.AGY)
                }
                _installState.value = OpenCodeInstallState.NotInstalled
                Unit
            }
        }
    }

    private fun applyExecutablePermissions0755(file: File) {
        file.setReadable(true, false)
        file.setWritable(true, true)
        file.setExecutable(true, false)
        try {
            Os.chmod(file.absolutePath, 0x1ED) // 0755
        } catch (_: Throwable) {
            // Fallback already applied above
        }
    }

    private fun openValidatedConnection(
        initialUrl: String,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000,
        headers: Map<String, String> = emptyMap()
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (true) {
            if (!isAllowedDownloadUrl(currentUrl)) {
                throw SecurityException("Untrusted or non-HTTPS URL rejected: $currentUrl")
            }
            val url = URL(currentUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Agya-Android-Client")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = try {
                connection.responseCode
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("HTTP $code redirect missing Location header")
                }
                if (redirects >= MAX_REDIRECTS) {
                    throw IOException("Too many HTTP redirects (>$MAX_REDIRECTS)")
                }
                val resolvedUrl = URL(url, location).toString()
                if (!isAllowedDownloadUrl(resolvedUrl)) {
                    throw SecurityException("Untrusted redirect URL rejected: $resolvedUrl")
                }
                currentUrl = resolvedUrl
                redirects++
                continue
            }
            return connection
        }
    }

    private fun resolveReleaseAsset(): ReleaseAssetSpec {
        var activeConn: HttpURLConnection? = null
        try {
            val conn = openValidatedConnection(
                initialUrl = RELEASES_LATEST_API_URL,
                headers = mapOf("Accept" to "application/vnd.github+json")
            )
            activeConn = conn
            val code = conn.responseCode
            if (code == 403 || code == 429) {
                Log.w(TAG, "GitHub API returned HTTP $code; falling back to pinned release $FALLBACK_TAG")
                return ReleaseAssetSpec(
                    tag = FALLBACK_TAG,
                    downloadUrl = FALLBACK_DOWNLOAD_URL,
                    expectedSha256 = FALLBACK_SHA256,
                    expectedSize = 0L
                )
            }
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("Failed to fetch OpenCode release metadata: HTTP $code")
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim().ifBlank { "latest" }
            val assets = json.optJSONArray("assets")
                ?: throw IllegalStateException("OpenCode release response missing assets array")

            var targetUrl: String? = null
            var targetSize = 0L
            var directDigest: String? = null
            var checksumsUrl: String? = null

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "").trim()
                val dlUrl = asset.optString("browser_download_url", "").trim()
                when {
                    name == ASSET_NAME -> {
                        targetUrl = dlUrl
                        targetSize = asset.optLong("size", 0L).coerceAtLeast(0L)
                        directDigest = parseSha256Digest(asset.optString("digest", ""))
                    }
                    name.equals("SHA256SUMS", ignoreCase = true) ||
                        name.equals("SHA256SUMS.txt", ignoreCase = true) ||
                        name.equals("sha256sums.txt", ignoreCase = true) ||
                        name.equals("$ASSET_NAME.sha256", ignoreCase = true) -> {
                        if (checksumsUrl == null && dlUrl.isNotBlank()) {
                            checksumsUrl = dlUrl
                        }
                    }
                }
            }

            val resolvedUrl = targetUrl?.takeIf { isAllowedDownloadUrl(it) }
                ?: throw SecurityException("OpenCode release missing trusted $ASSET_NAME download URL")

            val sha256 = directDigest ?: checksumsUrl?.let { sumsUrl ->
                fetchChecksumsSha256(sumsUrl)
            } ?: throw SecurityException("No SHA-256 digest available for $ASSET_NAME; refusing unverified install")

            return ReleaseAssetSpec(
                tag = tag,
                downloadUrl = resolvedUrl,
                expectedSha256 = sha256,
                expectedSize = targetSize
            )
        } finally {
            activeConn?.disconnect()
        }
    }

    private fun fetchChecksumsSha256(checksumsUrl: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = openValidatedConnection(checksumsUrl)
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val contentLength = conn.contentLengthLong
            if (contentLength > MAX_CHECKSUMS_BYTES) {
                throw IOException("Checksums file exceeds 1 MB limit ($contentLength bytes)")
            }
            val baos = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val buf = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_CHECKSUMS_BYTES) {
                        throw IOException("Checksums file exceeds 1 MB limit")
                    }
                    baos.write(buf, 0, read)
                }
            }
            val text = baos.toString(Charsets.UTF_8.name())
            parseSha256FromChecksums(text, ASSET_NAME)
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun downloadAssetWithDigest(
        downloadUrl: String,
        destination: File,
        tag: String,
        expectedSizeHint: Long
    ): String {
        var conn: HttpURLConnection? = null
        try {
            conn = openValidatedConnection(
                initialUrl = downloadUrl,
                connectTimeoutMs = 15_000,
                readTimeoutMs = 60_000
            )
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("Failed to download OpenCode archive: HTTP $code")
            }

            if (conn.contentLengthLong > MAX_ASSET_BYTES) {
                throw IOException("OpenCode archive exceeds 512 MB limit (${conn.contentLengthLong} bytes)")
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSizeHint
            var downloaded = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            var lastEmitMs = 0L

            conn.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (currentCoroutineContext().isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        downloaded += read
                        if (downloaded > MAX_ASSET_BYTES) {
                            throw IOException("OpenCode archive exceeded 512 MB download limit")
                        }
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)

                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmitMs = now
                            val progress = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            _installState.value = OpenCodeInstallState.Downloading(
                                progress = progress,
                                bytesDownloaded = downloaded,
                                totalBytes = totalBytes,
                                phaseLabel = "Downloading OpenCode $tag..."
                            )
                        }
                    }
                }
            }

            if (!currentCoroutineContext().isActive) {
                throw CancellationException("OpenCode download cancelled")
            }

            if (conn.contentLengthLong > 0L && downloaded < conn.contentLengthLong) {
                throw IOException("Download truncated: received $downloaded of ${conn.contentLengthLong} bytes")
            }

            return digest.digest().joinToString("") { "%02x".format(it) }
        } finally {
            conn?.disconnect()
        }
    }
}
