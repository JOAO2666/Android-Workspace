package com.androidworkspace.ui.todo

import java.util.Calendar

data class ParsedTodoInput(
    val title: String,
    val priority: TodoPriority = TodoPriority.MEDIUM,
    val category: TodoCategory = TodoCategory.GENERAL,
    val dueDateMillis: Long? = null
)

/**
 * Pure Kotlin parser for quick-add task strings supporting inline priority (`!high`),
 * category (`#bugfix`), and due date (`@today`) tokens.
 */
object TodoQuickInputParser {

    fun parse(rawInput: String, nowMillis: Long = System.currentTimeMillis()): ParsedTodoInput {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedTodoInput(title = "")

        val tokens = trimmed.split(Regex("\\s+"))
        val titleTokens = ArrayList<String>(tokens.size)
        var priority = TodoPriority.MEDIUM
        var category = TodoCategory.GENERAL
        var dueDateMillis: Long? = null

        for (token in tokens) {
            val normalized = token.trimEnd(',', '.', ';', ':').lowercase()
            var consumed = false

            if (normalized.startsWith("!")) {
                when (normalized) {
                    "!low" -> {
                        priority = TodoPriority.LOW
                        consumed = true
                    }
                    "!med", "!medium" -> {
                        priority = TodoPriority.MEDIUM
                        consumed = true
                    }
                    "!high" -> {
                        priority = TodoPriority.HIGH
                        consumed = true
                    }
                    "!urgent" -> {
                        priority = TodoPriority.URGENT
                        consumed = true
                    }
                }
            } else if (normalized.startsWith("#")) {
                when (normalized) {
                    "#general" -> {
                        category = TodoCategory.GENERAL
                        consumed = true
                    }
                    "#coding" -> {
                        category = TodoCategory.CODING
                        consumed = true
                    }
                    "#bugfix" -> {
                        category = TodoCategory.BUGFIX
                        consumed = true
                    }
                    "#review" -> {
                        category = TodoCategory.REVIEW
                        consumed = true
                    }
                    "#ideas" -> {
                        category = TodoCategory.IDEAS
                        consumed = true
                    }
                }
            } else if (normalized.startsWith("@")) {
                when (normalized) {
                    "@today" -> {
                        dueDateMillis = endOfLocalDay(nowMillis, 0)
                        consumed = true
                    }
                    "@tomorrow" -> {
                        dueDateMillis = endOfLocalDay(nowMillis, 1)
                        consumed = true
                    }
                    "@nextweek" -> {
                        dueDateMillis = endOfLocalDay(nowMillis, 7)
                        consumed = true
                    }
                }
            }

            if (!consumed) {
                titleTokens.add(token)
            }
        }

        return ParsedTodoInput(
            title = titleTokens.joinToString(" "),
            priority = priority,
            category = category,
            dueDateMillis = dueDateMillis
        )
    }

    private fun endOfLocalDay(nowMillis: Long, daysOffset: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, daysOffset)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
