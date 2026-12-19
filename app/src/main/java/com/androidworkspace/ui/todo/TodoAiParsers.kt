package com.androidworkspace.ui.todo

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

data class AiBreakdownResult(
    val subtasks: List<String>,
    val suggestedPriority: TodoPriority? = null,
    val suggestedCategory: TodoCategory? = null
)

object TodoAiParsers {

    private const val MAX_TITLE_CHARS = 80
    private const val MAX_BREAKDOWN_SUBTASKS = 7

    private val FENCE_REGEX = Regex("""```(?:json)?\s*([\s\S]*?)\s*```""", RegexOption.IGNORE_CASE)
    private val BULLET_PREFIX_REGEX = Regex("""^\s*(?:[-*+•]\s*(?:\[[ xX]\]\s*)?|\d+[.)]\s+)""")
    private val MARKDOWN_PREFIX_REGEX = Regex("""^\s*(?:#{1,6}\s+|>\s+|[-*+•]\s+(?:\[[ xX]\]\s*)?|\d+[.)]\s+)""")

    internal fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        val match = FENCE_REGEX.find(trimmed)
        return match?.groupValues?.getOrNull(1)?.trim() ?: trimmed
    }

    fun parseBreakdownResult(rawOutput: String): AiBreakdownResult {
        val cleaned = stripCodeFences(rawOutput)
        if (cleaned.isBlank()) return AiBreakdownResult(subtasks = emptyList())

        val jsonResult = parseBreakdownFromJson(cleaned)
        if (jsonResult != null && jsonResult.subtasks.isNotEmpty()) {
            return jsonResult
        }

        // Fallback: extract bullet / numbered lines
        val seen = HashSet<String>()
        val subtasks = mutableListOf<String>()
        for (line in cleaned.lineSequence()) {
            val trimmedLine = line.trim()
            if (trimmedLine.isEmpty()) continue
            if (!BULLET_PREFIX_REGEX.containsMatchIn(trimmedLine)) continue
            val step = trimmedLine.replace(BULLET_PREFIX_REGEX, "").trim()
            if (step.isBlank()) continue
            if (seen.add(step.lowercase())) {
                subtasks.add(step)
                if (subtasks.size >= MAX_BREAKDOWN_SUBTASKS) break
            }
        }
        return AiBreakdownResult(subtasks = subtasks)
    }

    private fun JSONObject.optNonNullString(key: String): String =
        if (isNull(key)) "" else optString(key, "")

    private fun parseBreakdownFromJson(cleaned: String): AiBreakdownResult? {
        val obj = runCatching {
            when (val parsed = JSONTokener(cleaned).nextValue()) {
                is JSONObject -> parsed
                is JSONArray -> JSONObject().put("subtasks", parsed)
                else -> null
            }
        }.getOrNull() ?: run {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start in 0 until end) {
                runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull()
            } else {
                null
            }
        } ?: return null

        val subtasksArray = obj.optJSONArray("subtasks")
            ?: obj.optJSONArray("steps")
            ?: obj.optJSONArray("items")
            ?: return null

        val seen = HashSet<String>()
        val subtasks = mutableListOf<String>()
        for (i in 0 until subtasksArray.length()) {
            val entry = subtasksArray.opt(i) ?: continue
            val text = when (entry) {
                is String -> entry.trim()
                is JSONObject -> entry.optNonNullString("title")
                    .ifBlank { entry.optNonNullString("text") }
                    .ifBlank { entry.optNonNullString("step") }
                    .trim()
                else -> ""
            }
            if (text.isBlank()) continue
            if (seen.add(text.lowercase())) {
                subtasks.add(text)
                if (subtasks.size >= MAX_BREAKDOWN_SUBTASKS) break
            }
        }

        val rawPriority = obj.optNonNullString("priority").trim()
        val suggestedPriority = if (rawPriority.isNotBlank()) {
            TodoPriority.entries.firstOrNull { it.name.equals(rawPriority, ignoreCase = true) }
        } else {
            null
        }

        val rawCategory = obj.optNonNullString("category").trim()
        val suggestedCategory = if (rawCategory.isNotBlank()) {
            TodoCategory.entries.firstOrNull { it.name.equals(rawCategory, ignoreCase = true) }
        } else {
            null
        }

        return AiBreakdownResult(
            subtasks = subtasks,
            suggestedPriority = suggestedPriority,
            suggestedCategory = suggestedCategory
        )
    }

    fun deriveTodoTitleFromMessage(content: String): String {
        val firstNonBlank = content.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("```") }
            ?: return "Follow-up task"

        var cleaned = firstNonBlank.replace(MARKDOWN_PREFIX_REGEX, "").trim()
        cleaned = cleaned
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (cleaned.isEmpty()) return "Follow-up task"
        return if (cleaned.length <= MAX_TITLE_CHARS) {
            cleaned
        } else {
            cleaned.take(MAX_TITLE_CHARS - 3).trimEnd() + "..."
        }
    }

    fun formatTodoExecutionPrompt(item: TodoItem): String {
        val sb = StringBuilder()
        sb.append("Execute this task: ").append(item.title.trim())
        val ws = item.workspacePath?.trim()
        if (!ws.isNullOrEmpty()) {
            sb.append("\nWorkspace: ").append(ws)
        }
        val notes = item.notes.trim()
        if (notes.isNotEmpty()) {
            sb.append("\n\nNotes:\n").append(notes)
        }
        val unchecked = item.subtasks.filter { !it.isDone }
        if (unchecked.isNotEmpty()) {
            sb.append("\n\nSubtasks:")
            for (sub in unchecked) {
                sb.append("\n- [ ] ").append(sub.title.trim())
            }
        }
        return sb.toString()
    }
}
