package com.androidworkspace.runtime

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class OpenCodeModelInfo(
    val id: String,
    val displayName: String,
    val providerId: String = "opencode",
    val status: String = "active",
    val isFree: Boolean = false,
    val contextLimit: Int = 0,
    val reasoning: Boolean = false
)

/**
 * Fetches and caches live OpenCode provider models from https://models.dev/api.json
 * (the same upstream catalog used by `opencode models --refresh`).
 */
class OpenCodeModelRepository private constructor(private val context: Context) {

    companion object {
        private const val TAG = "OpenCodeModelRepo"
        private const val MODELS_DEV_API_URL = "https://models.dev/api.json"
        private const val CACHE_FILE_NAME = "opencode_models_cache.json"
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val MAX_RESPONSE_BYTES = 16 * 1024 * 1024

        @Volatile
        private var INSTANCE: OpenCodeModelRepository? = null

        fun getInstance(context: Context): OpenCodeModelRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OpenCodeModelRepository(context.applicationContext).also { INSTANCE = it }
            }
        }

        internal fun parseModelsDevJson(
            jsonText: String,
            providerId: String = "opencode"
        ): List<OpenCodeModelInfo> {
            val trimmed = jsonText.trim()
            if (trimmed.isEmpty()) return emptyList()
            val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return emptyList()
            val providerObj = root.optJSONObject(providerId) ?: return emptyList()
            val modelsObj = providerObj.optJSONObject("models") ?: return emptyList()

            val result = mutableListOf<OpenCodeModelInfo>()
            val keys = modelsObj.keys()
            while (keys.hasNext()) {
                val modelKey = keys.next().trim()
                if (modelKey.isEmpty()) continue
                val m = modelsObj.optJSONObject(modelKey) ?: continue
                val status = m.optString("status", "").trim().lowercase(Locale.ROOT).ifBlank { "active" }
                if (status == "deprecated") continue

                val costObj = m.optJSONObject("cost")
                val isFree = costObj != null &&
                    costObj.optDouble("input", 1.0) == 0.0 &&
                    costObj.optDouble("output", 1.0) == 0.0

                val displayName = m.optString("name", "").trim().ifBlank { modelKey }
                val contextLimit = m.optJSONObject("limit")?.optInt("context", 0) ?: 0
                val reasoning = m.optBoolean("reasoning", false)
                val fullId = if (modelKey.contains("/")) modelKey else "$providerId/$modelKey"

                result += OpenCodeModelInfo(
                    id = fullId,
                    displayName = displayName,
                    providerId = providerId,
                    status = status,
                    isFree = isFree,
                    contextLimit = contextLimit,
                    reasoning = reasoning
                )
            }

            return result.sortedWith(
                compareByDescending<OpenCodeModelInfo> { it.isFree }
                    .thenBy { if (it.status == "active") 0 else 1 }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
        }
    }

    private val mutex = Mutex()
    private val cacheFile = File(context.filesDir, CACHE_FILE_NAME)

    private val _models = MutableStateFlow<List<OpenCodeModelInfo>>(emptyList())
    val models: StateFlow<List<OpenCodeModelInfo>> = _models.asStateFlow()

    private val _freeModels = MutableStateFlow<List<OpenCodeModelInfo>>(emptyList())
    val freeModels: StateFlow<List<OpenCodeModelInfo>> = _freeModels.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _lastUpdatedMs = MutableStateFlow<Long?>(null)
    val lastUpdatedMs: StateFlow<Long?> = _lastUpdatedMs.asStateFlow()

    init {
        loadFromDiskCacheSync()
    }

    private fun loadFromDiskCacheSync() {
        if (!cacheFile.exists() || !cacheFile.isFile) return
        val text = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        val parsed = parseModelsDevJson(text)
        if (parsed.isNotEmpty()) {
            _models.value = parsed
            _freeModels.value = parsed.filter { it.isFree }
            _lastUpdatedMs.value = cacheFile.lastModified()
        }
    }

    suspend fun refreshModels(forceRefresh: Boolean = false): Result<List<OpenCodeModelInfo>> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val now = System.currentTimeMillis()
                val last = _lastUpdatedMs.value
                if (!forceRefresh && _models.value.isNotEmpty() && last != null && (now - last) < CACHE_TTL_MS) {
                    return@withLock Result.success(_models.value)
                }

                _isRefreshing.value = true
                _lastError.value = null
                try {
                    val rawJson = fetchModelsDevJson()
                    val root = JSONObject(rawJson)
                    val openCodeObj = root.optJSONObject("opencode")
                        ?: error("OpenCode provider catalog missing in models.dev response")

                    // Persist only the opencode provider slice to keep cache small
                    val compactRoot = JSONObject().apply { put("opencode", openCodeObj) }
                    val compactText = compactRoot.toString()
                    val parsed = parseModelsDevJson(compactText)
                    if (parsed.isEmpty()) {
                        error("No active OpenCode models returned")
                    }

                    runCatching {
                        cacheFile.writeText(compactText, Charsets.UTF_8)
                    }
                    _models.value = parsed
                    _freeModels.value = parsed.filter { it.isFree }
                    _lastUpdatedMs.value = System.currentTimeMillis()
                    Result.success(parsed)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed fetching live OpenCode models: ${e.message}")
                    val msg = e.message ?: "Failed to fetch OpenCode models"
                    _lastError.value = msg
                    Result.failure(e)
                } finally {
                    _isRefreshing.value = false
                }
            }
        }

    private fun fetchModelsDevJson(): String {
        val conn = (URL(MODELS_DEV_API_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "AndroidWorkspace/1.0")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("models.dev returned HTTP $code")
            }
            val bytes = conn.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RESPONSE_BYTES) error("Catalog exceeds max size")
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
            return bytes.toString(Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }
}
