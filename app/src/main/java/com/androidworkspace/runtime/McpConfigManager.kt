package com.androidworkspace.runtime

import android.content.Context
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.settings.McpServerItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Manages Model Context Protocol (MCP) server configurations natively per AI engine:
 * - OpenCode: `/root/.config/opencode/opencode.json` (`"mcp"` object)
 * - Codex: `/root/.codex/config.toml` (`[mcp_servers.<name>]` TOML sections)
 * Antigravity continues using `agy mcp ...` CLI via SettingsViewModel.
 */
class McpConfigManager(context: Context) {

    private val appContext = context.applicationContext ?: context

    fun openCodeConfigFile(): File =
        File(AlpineManager.getInstance(appContext).alpineDir, "root/.config/opencode/opencode.json")

    fun codexConfigFile(): File =
        File(AlpineManager.getInstance(appContext).alpineDir, "root/.codex/config.toml")

    fun listServers(engine: EngineType): Result<List<McpServerItem>> = runCatching {
        when (engine) {
            EngineType.OPENCODE -> listOpenCodeServers(openCodeConfigFile())
            EngineType.CODEX -> listCodexServers(codexConfigFile())
            EngineType.AGY -> emptyList()
        }
    }

    fun addServer(
        engine: EngineType,
        name: String,
        transport: String,
        commandOrUrl: String,
        extraArgs: List<String>,
        envOrHeaders: List<Pair<String, String>>
    ): Result<Unit> = runCatching {
        synchronized(configLock) {
            when (engine) {
                EngineType.OPENCODE -> addOpenCodeServer(
                    file = openCodeConfigFile(),
                    name = name,
                    transport = transport,
                    commandOrUrl = commandOrUrl,
                    extraArgs = extraArgs,
                    envOrHeaders = envOrHeaders
                )
                EngineType.CODEX -> addCodexServer(
                    file = codexConfigFile(),
                    name = name,
                    transport = transport,
                    commandOrUrl = commandOrUrl,
                    extraArgs = extraArgs,
                    envOrHeaders = envOrHeaders
                )
                EngineType.AGY -> error("Antigravity MCP uses agy CLI")
            }
        }
    }

    fun toggleServer(engine: EngineType, name: String, enable: Boolean): Result<Unit> = runCatching {
        synchronized(configLock) {
            when (engine) {
                EngineType.OPENCODE -> toggleOpenCodeServer(openCodeConfigFile(), name, enable)
                EngineType.CODEX -> toggleCodexServer(codexConfigFile(), name, enable)
                EngineType.AGY -> error("Antigravity MCP uses agy CLI")
            }
        }
    }

    fun removeServer(engine: EngineType, name: String): Result<Unit> = runCatching {
        synchronized(configLock) {
            when (engine) {
                EngineType.OPENCODE -> removeOpenCodeServer(openCodeConfigFile(), name)
                EngineType.CODEX -> removeCodexServer(codexConfigFile(), name)
                EngineType.AGY -> error("Antigravity MCP uses agy CLI")
            }
        }
    }

    companion object {
        private val BARE_TOML_KEY_REGEX = Regex("""^[A-Za-z0-9_-]+$""")
        private val SECTION_HEADER_REGEX = Regex("""^\s*(?:\[\[([^\[\]]+)]]|\[([^\[\]]+)])\s*(?:#.*)?$""")
        private val configLock = Any()

        // =====================================================================
        // OpenCode (`opencode.json`)
        // =====================================================================

        fun listOpenCodeServers(file: File): List<McpServerItem> {
            val root = runCatching { readJsonObjectOrEmpty(file) }.getOrNull() ?: return emptyList()
            val mcpObj = root.optJSONObject("mcp") ?: return emptyList()

            val items = mutableListOf<McpServerItem>()
            val keys = mcpObj.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val srv = mcpObj.optJSONObject(name) ?: continue
                val type = srv.optString("type", "local").lowercase()
                val enabled = if (srv.has("enabled") && !srv.isNull("enabled")) {
                    srv.optBoolean("enabled", true)
                } else {
                    true
                }
                if (type == "remote" || type == "http" || type == "sse") {
                    items += McpServerItem(
                        name = name,
                        transport = "http",
                        target = srv.optString("url", ""),
                        enabled = enabled,
                        statusText = if (enabled) "opencode.json • remote" else "opencode.json • disabled"
                    )
                } else {
                    val cmdArr = srv.optJSONArray("command")
                    val cmdParts = buildList {
                        if (cmdArr != null) {
                            for (i in 0 until cmdArr.length()) {
                                val part = cmdArr.optString(i, "")
                                if (part.isNotBlank()) add(part)
                            }
                        } else {
                            val single = srv.optString("command", "")
                            if (single.isNotBlank()) add(single)
                        }
                    }
                    items += McpServerItem(
                        name = name,
                        transport = "stdio",
                        target = cmdParts.joinToString(" "),
                        enabled = enabled,
                        statusText = if (enabled) "opencode.json • local" else "opencode.json • disabled"
                    )
                }
            }
            return items.sortedBy { it.name.lowercase() }
        }

        fun addOpenCodeServer(
            file: File,
            name: String,
            transport: String,
            commandOrUrl: String,
            extraArgs: List<String>,
            envOrHeaders: List<Pair<String, String>>
        ) {
            val root = readJsonObjectOrEmpty(file)
            if (!root.has("\$schema")) {
                root.put("\$schema", "https://opencode.ai/config.json")
            }
            val mcpObj = root.optJSONObject("mcp") ?: JSONObject().also { root.put("mcp", it) }

            val entry = JSONObject()
            val cleanPairs = envOrHeaders
                .map { (k, v) -> k.trim() to v.trim() }
                .filter { (k, _) -> k.isNotEmpty() }

            if (transport.equals("http", ignoreCase = true)) {
                entry.put("type", "remote")
                entry.put("url", commandOrUrl.trim())
                entry.put("enabled", true)
                if (cleanPairs.isNotEmpty()) {
                    val headersObj = JSONObject()
                    cleanPairs.forEach { (k, v) -> headersObj.put(k, v) }
                    entry.put("headers", headersObj)
                }
            } else {
                entry.put("type", "local")
                val cmdArr = JSONArray().apply {
                    put(commandOrUrl.trim())
                    extraArgs.filter { it.isNotBlank() }.forEach { put(it) }
                }
                entry.put("command", cmdArr)
                entry.put("enabled", true)
                if (cleanPairs.isNotEmpty()) {
                    val envObj = JSONObject()
                    cleanPairs.forEach { (k, v) -> envObj.put(k, v) }
                    entry.put("environment", envObj)
                }
            }

            mcpObj.put(name.trim(), entry)
            writeSecureAtomically(file, root.toString(2) + "\n")
        }

        fun toggleOpenCodeServer(file: File, name: String, enable: Boolean) {
            val root = readJsonObjectOrEmpty(file)
            val mcpObj = root.optJSONObject("mcp") ?: return
            val entry = mcpObj.optJSONObject(name) ?: return
            entry.put("enabled", enable)
            writeSecureAtomically(file, root.toString(2) + "\n")
        }

        fun removeOpenCodeServer(file: File, name: String) {
            if (!file.exists()) return
            val root = readJsonObjectOrEmpty(file)
            val mcpObj = root.optJSONObject("mcp") ?: return
            if (mcpObj.has(name)) {
                mcpObj.remove(name)
                writeSecureAtomically(file, root.toString(2) + "\n")
            }
        }

        private fun readJsonObjectOrEmpty(file: File): JSONObject {
            if (!file.exists() || !file.isFile) return JSONObject()
            val raw = runCatching { file.readText(Charsets.UTF_8).trim() }.getOrNull().orEmpty()
            val text = stripJsonComments(raw).trim()
            if (text.isEmpty()) return JSONObject()
            return JSONObject(text)
        }

        internal fun stripJsonComments(input: String): String {
            val sb = StringBuilder(input.length)
            var i = 0
            var inString = false
            var escaped = false
            while (i < input.length) {
                val ch = input[i]
                if (inString) {
                    sb.append(ch)
                    if (escaped) {
                        escaped = false
                    } else if (ch == '\\') {
                        escaped = true
                    } else if (ch == '"') {
                        inString = false
                    }
                    i++
                    continue
                }
                if (ch == '"') {
                    inString = true
                    sb.append(ch)
                    i++
                    continue
                }
                if (ch == '/' && i + 1 < input.length) {
                    val next = input[i + 1]
                    if (next == '/') {
                        i += 2
                        while (i < input.length && input[i] != '\n') i++
                        continue
                    } else if (next == '*') {
                        i += 2
                        while (i + 1 < input.length && !(input[i] == '*' && input[i + 1] == '/')) i++
                        i = minOf(i + 2, input.length)
                        continue
                    }
                }
                sb.append(ch)
                i++
            }
            return sb.toString()
        }

        // =====================================================================
        // Codex (`config.toml`)
        // =====================================================================

        fun listCodexServers(file: File): List<McpServerItem> {
            if (!file.exists() || !file.isFile) return emptyList()
            val lines = file.readLines(Charsets.UTF_8)

            data class MutableCodexServer(
                var command: String = "",
                var args: List<String> = emptyList(),
                var url: String = "",
                var enabled: Boolean = true
            )

            val servers = linkedMapOf<String, MutableCodexServer>()
            var currentServer: MutableCodexServer? = null
            var inSubTable = false

            for (rawLine in lines) {
                val sectionMatch = SECTION_HEADER_REGEX.matchEntire(rawLine)
                if (sectionMatch != null) {
                    val segments = parseTomlTablePath(sectionMatch.groupValues[1].ifEmpty { sectionMatch.groupValues[2] })
                    if (segments.size == 2 && segments[0] == "mcp_servers") {
                        currentServer = servers.getOrPut(segments[1]) { MutableCodexServer() }
                        inSubTable = false
                    } else if (segments.size >= 3 && segments[0] == "mcp_servers") {
                        currentServer = servers.getOrPut(segments[1]) { MutableCodexServer() }
                        inSubTable = true
                    } else {
                        currentServer = null
                        inSubTable = false
                    }
                    continue
                }

                val active = currentServer ?: continue
                if (inSubTable) continue

                val trimmed = stripInlineComment(rawLine).trim()
                if (trimmed.isEmpty() || !trimmed.contains('=')) continue
                val key = trimmed.substringBefore('=').trim().unquoteTomlKey()
                val value = trimmed.substringAfter('=').trim()
                when (key) {
                    "command" -> active.command = unquoteTomlString(value)
                    "url" -> active.url = unquoteTomlString(value)
                    "enabled" -> active.enabled = value.equals("true", ignoreCase = true)
                    "args" -> active.args = parseTomlStringArray(value)
                }
            }

            return servers.entries.map { (name, s) ->
                val isHttp = s.url.isNotBlank() && s.command.isBlank()
                val target = if (isHttp) {
                    s.url
                } else {
                    (listOf(s.command) + s.args).filter { it.isNotBlank() }.joinToString(" ")
                }
                McpServerItem(
                    name = name,
                    transport = if (isHttp) "http" else "stdio",
                    target = target,
                    enabled = s.enabled,
                    statusText = if (s.enabled) "config.toml" else "config.toml • disabled"
                )
            }.sortedBy { it.name.lowercase() }
        }

        fun addCodexServer(
            file: File,
            name: String,
            transport: String,
            commandOrUrl: String,
            extraArgs: List<String>,
            envOrHeaders: List<Pair<String, String>>
        ) {
            val cleanName = name.trim()
            val strippedLines = if (file.exists() && file.isFile) {
                removeCodexServerLines(file.readLines(Charsets.UTF_8), cleanName)
            } else {
                emptyList()
            }

            val tomlName = formatTomlKey(cleanName)
            val cleanPairs = envOrHeaders
                .map { (k, v) -> k.trim() to v.trim() }
                .filter { (k, _) -> k.isNotEmpty() }

            val newBlock = buildList {
                add("[mcp_servers.$tomlName]")
                if (transport.equals("http", ignoreCase = true)) {
                    add("url = ${quoteTomlString(commandOrUrl.trim())}")
                } else {
                    add("command = ${quoteTomlString(commandOrUrl.trim())}")
                    val filteredArgs = extraArgs.filter { it.isNotBlank() }
                    if (filteredArgs.isNotEmpty()) {
                        add("args = [${filteredArgs.joinToString(", ") { quoteTomlString(it) }}]")
                    }
                }
                add("enabled = true")

                if (cleanPairs.isNotEmpty()) {
                    add("")
                    val subSection = if (transport.equals("http", ignoreCase = true)) "http_headers" else "env"
                    add("[mcp_servers.$tomlName.$subSection]")
                    cleanPairs.forEach { (k, v) ->
                        add("${formatTomlKey(k)} = ${quoteTomlString(v)}")
                    }
                }
            }

            val outputLines = strippedLines.dropLastWhile { it.isBlank() }.toMutableList()
            if (outputLines.isNotEmpty()) outputLines.add("")
            outputLines.addAll(newBlock)
            writeSecureAtomically(file, outputLines.joinToString("\n") + "\n")
        }

        fun toggleCodexServer(file: File, name: String, enable: Boolean) {
            if (!file.exists() || !file.isFile) return
            val lines = file.readLines(Charsets.UTF_8)
            val result = mutableListOf<String>()
            var inTargetSection = false
            var sawEnabled = false
            var foundTarget = false

            for (line in lines) {
                val sectionMatch = SECTION_HEADER_REGEX.matchEntire(line)
                if (sectionMatch != null) {
                    if (inTargetSection && !sawEnabled) {
                        result.add("enabled = $enable")
                    }
                    val segments = parseTomlTablePath(sectionMatch.groupValues[1].ifEmpty { sectionMatch.groupValues[2] })
                    inTargetSection = segments.size == 2 && segments[0] == "mcp_servers" && segments[1] == name
                    if (inTargetSection) {
                        foundTarget = true
                        sawEnabled = false
                    }
                    result.add(line)
                    continue
                }
                if (inTargetSection) {
                    val stripped = stripInlineComment(line).trim()
                    if (stripped.startsWith("enabled") && stripped.substringAfter("enabled").trimStart().startsWith("=")) {
                        result.add("enabled = $enable")
                        sawEnabled = true
                        continue
                    }
                }
                result.add(line)
            }

            if (inTargetSection && !sawEnabled) {
                result.add("enabled = $enable")
            }
            if (foundTarget) {
                writeSecureAtomically(file, result.joinToString("\n") + "\n")
            }
        }

        fun removeCodexServer(file: File, name: String) {
            if (!file.exists() || !file.isFile) return
            val updated = removeCodexServerLines(file.readLines(Charsets.UTF_8), name)
                .dropLastWhile { it.isBlank() }
            val text = if (updated.isEmpty()) "" else updated.joinToString("\n") + "\n"
            writeSecureAtomically(file, text)
        }

        private fun removeCodexServerLines(lines: List<String>, name: String): List<String> {
            val out = mutableListOf<String>()
            var skipping = false
            for (line in lines) {
                val sectionMatch = SECTION_HEADER_REGEX.matchEntire(line)
                if (sectionMatch != null) {
                    val segments = parseTomlTablePath(sectionMatch.groupValues[1].ifEmpty { sectionMatch.groupValues[2] })
                    skipping = segments.size >= 2 && segments[0] == "mcp_servers" && segments[1] == name
                }
                if (!skipping) {
                    out.add(line)
                }
            }
            return out
        }

        internal fun parseTomlTablePath(headerContent: String): List<String> {
            val segments = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var quoteChar = '"'
            var escaped = false

            for (ch in headerContent.trim()) {
                when {
                    escaped -> {
                        current.append(ch)
                        escaped = false
                    }
                    inQuotes -> {
                        if (ch == '\\' && quoteChar == '"') {
                            escaped = true
                        } else if (ch == quoteChar) {
                            inQuotes = false
                        } else {
                            current.append(ch)
                        }
                    }
                    ch == '"' || ch == '\'' -> {
                        inQuotes = true
                        quoteChar = ch
                    }
                    ch == '.' -> {
                        segments.add(current.toString().trim())
                        current.clear()
                    }
                    else -> current.append(ch)
                }
            }
            if (current.isNotEmpty() || segments.isNotEmpty()) {
                segments.add(current.toString().trim())
            }
            return segments.filter { it.isNotEmpty() }
        }

        private fun String.unquoteTomlKey(): String {
            val t = trim()
            return if ((t.startsWith("\"") && t.endsWith("\"")) || (t.startsWith("'") && t.endsWith("'"))) {
                t.substring(1, t.length - 1)
            } else {
                t
            }
        }

        private fun formatTomlKey(key: String): String {
            return if (BARE_TOML_KEY_REGEX.matches(key)) key else quoteTomlString(key)
        }

        private fun quoteTomlString(value: String): String {
            val escaped = buildString(value.length + 4) {
                for (ch in value) {
                    when (ch) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '\b' -> append("\\b")
                        '\u000C' -> append("\\f")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        else -> if (ch.code in 0x00..0x1F || ch.code == 0x7F) {
                            append("\\u%04x".format(ch.code))
                        } else {
                            append(ch)
                        }
                    }
                }
            }
            return "\"$escaped\""
        }

        private fun unquoteTomlString(value: String): String {
            val t = value.trim()
            if (t.length >= 2 && t.startsWith("\"") && t.endsWith("\"")) {
                val inner = t.substring(1, t.length - 1)
                return buildString {
                    var i = 0
                    while (i < inner.length) {
                        val ch = inner[i]
                        if (ch == '\\' && i + 1 < inner.length) {
                            when (val next = inner[i + 1]) {
                                '\\' -> append('\\')
                                '"' -> append('"')
                                'n' -> append('\n')
                                'r' -> append('\r')
                                't' -> append('\t')
                                else -> append(next)
                            }
                            i += 2
                        } else {
                            append(ch)
                            i++
                        }
                    }
                }
            }
            if (t.length >= 2 && t.startsWith("'") && t.endsWith("'")) {
                return t.substring(1, t.length - 1)
            }
            return t
        }

        private fun stripInlineComment(line: String): String {
            var inQuotes = false
            var quoteChar = '"'
            var escaped = false
            for (i in line.indices) {
                val ch = line[i]
                when {
                    escaped -> escaped = false
                    inQuotes -> {
                        if (ch == '\\' && quoteChar == '"') escaped = true
                        else if (ch == quoteChar) inQuotes = false
                    }
                    ch == '"' || ch == '\'' -> {
                        inQuotes = true
                        quoteChar = ch
                    }
                    ch == '#' -> return line.substring(0, i)
                }
            }
            return line
        }

        private fun parseTomlStringArray(raw: String): List<String> {
            val t = raw.trim()
            if (!t.startsWith("[") || !t.endsWith("]")) return emptyList()
            val inner = t.substring(1, t.length - 1)
            val result = mutableListOf<String>()
            val token = StringBuilder()
            var inQuotes = false
            var quoteChar = '"'
            var escaped = false

            for (ch in inner) {
                when {
                    escaped -> {
                        token.append('\\').append(ch)
                        escaped = false
                    }
                    inQuotes -> {
                        token.append(ch)
                        if (ch == '\\' && quoteChar == '"') {
                            escaped = true
                        } else if (ch == quoteChar) {
                            inQuotes = false
                        }
                    }
                    ch == '"' || ch == '\'' -> {
                        inQuotes = true
                        quoteChar = ch
                        token.append(ch)
                    }
                    ch == ',' -> {
                        val parsed = unquoteTomlString(token.toString())
                        if (parsed.isNotBlank()) result.add(parsed)
                        token.clear()
                    }
                    else -> token.append(ch)
                }
            }
            val tail = unquoteTomlString(token.toString())
            if (tail.isNotBlank()) result.add(tail)
            return result
        }

        private fun writeSecureAtomically(file: File, content: String) {
            val parent = file.parentFile ?: error("Target file has no parent")
            if (!parent.exists() && !parent.mkdirs()) {
                error("Failed to create parent directory: ${parent.absolutePath}")
            }
            parent.setReadable(false, false); parent.setReadable(true, true)
            parent.setWritable(false, false); parent.setWritable(true, true)
            parent.setExecutable(false, false); parent.setExecutable(true, true)

            val tmp = File(parent, "${file.name}.tmp.${System.nanoTime()}")
            try {
                tmp.writeText(content, Charsets.UTF_8)
                tmp.setReadable(false, false); tmp.setReadable(true, true)
                tmp.setWritable(false, false); tmp.setWritable(true, true)
                try {
                    Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
                file.setReadable(false, false); file.setReadable(true, true)
                file.setWritable(false, false); file.setWritable(true, true)
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }
    }
}
