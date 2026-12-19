package com.androidworkspace.ui.todo

data class TerminalErrorSnippet(
    val title: String,
    val notes: String
)

object TerminalErrorExtractor {

    private const val MAX_LINES = 50
    private const val MAX_NOTES_CHARS = 4000
    private const val MAX_TITLE_CHARS = 90

    // Matches CSI sequences, OSC sequences, and 2-char ESC sequences
    private val ANSI_REGEX = Regex(
        """\u001B(?:\[[0-9;?]*[ -/]*[@-~]|\][^\u0007\u001B]*(?:\u0007|\u001B\\)|[@-Z\\-_])"""
    )

    private val ERROR_LINE_REGEX = Regex(
        """\b(error|exception|fatal|failed|failure|panic|traceback|caused by|segmentation fault|permission denied|command not found|not found|exit code\s+[1-9]\d*|enoent|eacces|syntaxerror|typeerror|referenceerror|unresolved reference)\b""",
        RegexOption.IGNORE_CASE
    )

    fun stripAnsi(raw: String): String =
        raw.replace(ANSI_REGEX, "").replace("\r\n", "\n").replace("\r", "\n")

    fun extract(rawTranscript: String): TerminalErrorSnippet? {
        val cleaned = stripAnsi(rawTranscript)
        val lines = cleaned.lines()
            .map { it.trimEnd() }
            .dropLastWhile { it.isBlank() }

        if (lines.isEmpty()) return null

        val tailLines = if (lines.size > MAX_LINES) {
            lines.takeLast(MAX_LINES)
        } else {
            lines
        }

        val joined = tailLines.joinToString("\n").trim()
        if (joined.isEmpty()) return null

        val notes = if (joined.length > MAX_NOTES_CHARS) {
            joined.takeLast(MAX_NOTES_CHARS)
        } else {
            joined
        }

        val headlineCandidate = tailLines
            .asReversed()
            .firstOrNull { line ->
                val t = line.trim()
                t.isNotEmpty() && ERROR_LINE_REGEX.containsMatchIn(t)
            }
            ?: tailLines.lastOrNull { it.isNotBlank() }
            ?: "Terminal error"

        val normalizedHeadline = headlineCandidate
            .trim()
            .replace(Regex("""\s+"""), " ")

        val title = if (normalizedHeadline.length <= MAX_TITLE_CHARS) {
            normalizedHeadline
        } else {
            normalizedHeadline.take(MAX_TITLE_CHARS - 3).trimEnd() + "..."
        }

        return TerminalErrorSnippet(
            title = title,
            notes = notes
        )
    }
}
