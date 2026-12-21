package com.androidworkspace.ui.chat

/**
 * Pure Kotlin LaTeX/MathJax parser and readable Unicode formatter.
 * Has zero Android/Compose dependencies so it can be unit-tested directly with JUnit.
 */
sealed class InlineMathSegment {
    data class Text(val text: String) : InlineMathSegment()
    data class Math(val latex: String) : InlineMathSegment()
}

sealed class ParsedMathBlock {
    data class Text(val text: String) : ParsedMathBlock()
    data class DisplayMath(val latex: String) : ParsedMathBlock()
}

private val SUPPORTED_MATH_ENVS = setOf(
    "equation", "equation*",
    "align", "align*",
    "aligned",
    "gather", "gather*",
    "cases",
    "pmatrix", "bmatrix", "vmatrix", "Bmatrix", "Vmatrix", "matrix",
    "eqnarray", "eqnarray*"
)

private val BEGIN_ENV_REGEX = Regex("""\\begin\{([a-zA-Z]+\*?)\}""")

private val RICH_KATEX_COMMAND_REGEX = Regex(
    """\\(?:frac|dfrac|tfrac|cfrac|sqrt|sum|prod|int|iint|iiint|oint|lim|begin|binom|overset|underset|stackrel|matrix|cases)(?![a-zA-Z])|\\\\"""
)

private val BRACED_SCRIPT_REGEX = Regex("""[\^_]\{(?:[^}]*\\[^}]*|[^}]{8,})\}""")

private val CURRENCY_MATH_CHARS = setOf('\\', '^', '_', '=', '<', '>', '+', '-', '*', '/')

private fun isAsciiLetter(ch: Char): Boolean = (ch in 'a'..'z') || (ch in 'A'..'Z')

private fun isInsideInlineCode(line: String, index: Int): Boolean {
    var inCode = false
    var i = 0
    while (i < index && i < line.length) {
        if (line[i] == '\\' && i + 1 < line.length) {
            i += 2
            continue
        }
        if (line[i] == '`') {
            inCode = !inCode
        }
        i++
    }
    return inCode
}

private fun looksLikeCurrencySpan(inner: String): Boolean {
    if (inner.isEmpty()) return true
    if (inner[0].isDigit() && inner.any { it.isWhitespace() } && inner.none { it in CURRENCY_MATH_CHARS }) {
        return true
    }
    return false
}

private val HEADING_LINE_REGEX = Regex("""^\s*#{1,6}\s+""")
private val BLANK_LINE_REGEX = Regex("""\n[ \t]*\n""")
private val THREE_PROSE_WORDS_REGEX = Regex("""[\p{L}]{2,}\s+[\p{L}]{2,}\s+[\p{L}]{2,}""")
private val TEXT_CMD_STRIP_REGEX = Regex("""\\(?:text|textbf|textit|textrm|textsf|texttt|mbox|operatorname)\{[^{}]*\}""")

/**
 * Validates that a candidate `$$ ... $$` or `\[ ... \]` body is genuine display math rather
 * than prose accidentally captured between an orphaned delimiter (e.g. from truncation) and the
 * opening delimiter of a later formula.
 */
internal fun isValidDisplayMathBody(rawBody: String): Boolean {
    if (rawBody.isBlank()) return false
    if (rawBody.contains("<truncated ", ignoreCase = true)) return false
    if (rawBody.contains("**")) return false

    var i = 0
    val len = rawBody.length
    while (i < len) {
        val ch = rawBody[i]
        if (ch == '\\' && i + 1 < len) {
            i += 2
            continue
        }
        if (ch == '$') {
            return false
        }
        i++
    }

    val lines = rawBody.lines()
    for (line in lines) {
        if (HEADING_LINE_REGEX.containsMatchIn(line)) return false
        if (line.trimStart().startsWith("```")) return false
    }

    val trimmed = rawBody.trim()
    if (BLANK_LINE_REGEX.containsMatchIn(trimmed) && !trimmed.contains("\\begin{")) {
        val stripped = TEXT_CMD_STRIP_REGEX.replace(trimmed, " ")
        if (stripped.lines().any { THREE_PROSE_WORDS_REGEX.containsMatchIn(it) }) {
            return false
        }
    }
    return true
}

/**
 * Splits text into alternating plain text blocks and display LaTeX/MathJax math blocks.
 * Supports:
 * - `$$ ... $$` (single-line and multi-line)
 * - `\[ ... \]` (single-line and multi-line)
 * - Standalone `\begin{env} ... \end{env}` for standard math environments
 * Respects inline code spans (`...`) on single lines and guards against orphaned delimiters.
 */
fun splitTextIntoMathBlocks(text: String): List<ParsedMathBlock> {
    if (!text.contains("$$") && !text.contains("\\[") && !text.contains("\\begin{")) {
        return if (text.isBlank()) emptyList() else listOf(ParsedMathBlock.Text(text))
    }

    val result = mutableListOf<ParsedMathBlock>()
    val textBuf = StringBuilder()

    fun flushText() {
        val cleaned = textBuf.toString().trim('\n')
        textBuf.setLength(0)
        if (cleaned.isNotBlank()) {
            result.add(ParsedMathBlock.Text(cleaned))
        }
    }

    val len = text.length
    var i = 0
    var inInlineCode = false

    while (i < len) {
        val ch = text[i]

        // Reset inline code tracking across newlines
        if (ch == '\n') {
            inInlineCode = false
            textBuf.append(ch)
            i++
            continue
        }

        if (ch == '`') {
            inInlineCode = !inInlineCode
            textBuf.append(ch)
            i++
            continue
        }

        if (!inInlineCode) {
            // Check escaped delimiters
            if (ch == '\\' && i + 1 < len && text[i + 1] == '$') {
                textBuf.append("\\$")
                i += 2
                continue
            }

            // 1. Display math: $$ ... $$
            if (ch == '$' && i + 1 < len && text[i + 1] == '$') {
                val closeIdx = findClosingDoubleDollar(text, i + 2)
                if (closeIdx >= 0) {
                    val rawInner = text.substring(i + 2, closeIdx)
                    if (isValidDisplayMathBody(rawInner)) {
                        val latex = rawInner.trim()
                        if (latex.isNotEmpty()) {
                            flushText()
                            result.add(ParsedMathBlock.DisplayMath(latex))
                            i = closeIdx + 2
                            // Consume single trailing newline right after display math block
                            if (i < len && text[i] == '\n') i++
                            continue
                        }
                    } else {
                        // Orphaned opening $$: skip it so subsequent prose and valid $$ ... $$ stay in phase
                        i += 2
                        if (i < len && text[i] == '\n') i++
                        continue
                    }
                }
            }

            // 2. Display math: \[ ... \]
            if (ch == '\\' && i + 1 < len && text[i + 1] == '[') {
                val closeIdx = findClosingBracketMath(text, i + 2)
                if (closeIdx >= 0) {
                    val rawInner = text.substring(i + 2, closeIdx)
                    if (isValidDisplayMathBody(rawInner)) {
                        val latex = rawInner.trim()
                        if (latex.isNotEmpty()) {
                            flushText()
                            result.add(ParsedMathBlock.DisplayMath(latex))
                            i = closeIdx + 2
                            if (i < len && text[i] == '\n') i++
                            continue
                        }
                    } else {
                        // Orphaned opening \[: skip it so subsequent prose and valid \[ ... \] stay in phase
                        i += 2
                        if (i < len && text[i] == '\n') i++
                        continue
                    }
                }
            }

            // 3. Standalone \begin{env} ... \end{env}
            val atLineStart = (i == 0 || text[i - 1] == '\n' || text.substring(text.lastIndexOf('\n', i - 1) + 1, i).isBlank())
            if (ch == '\\' && atLineStart && text.startsWith("\\begin{", i)) {
                val match = BEGIN_ENV_REGEX.matchAt(text, i)
                if (match != null) {
                    val envName = match.groupValues[1]
                    if (envName in SUPPORTED_MATH_ENVS) {
                        val endTag = "\\end{$envName}"
                        val closeIdx = findMatchingEnvEnd(text, match.range.last + 1, envName, endTag)
                        if (closeIdx >= 0) {
                            val blockEnd = closeIdx + endTag.length
                            val latex = text.substring(i, blockEnd).trim()
                            flushText()
                            result.add(ParsedMathBlock.DisplayMath(latex))
                            i = blockEnd
                            if (i < len && text[i] == '\n') i++
                            continue
                        }
                    }
                }
            }
        }

        textBuf.append(ch)
        i++
    }

    flushText()
    return result
}

private fun findClosingDoubleDollar(text: String, start: Int): Int {
    var i = start
    while (i + 1 < text.length) {
        if (text[i] == '\\' && i + 1 < text.length) {
            i += 2
            continue
        }
        if (text[i] == '$' && text[i + 1] == '$') {
            return i
        }
        i++
    }
    return -1
}

private fun findClosingBracketMath(text: String, start: Int): Int {
    var i = start
    while (i + 1 < text.length) {
        if (text[i] == '\\' && text[i + 1] == ']') {
            return i
        }
        if (text[i] == '\\' && text[i + 1] == '\\') {
            i += 2
            continue
        }
        i++
    }
    return -1
}

private fun findMatchingEnvEnd(text: String, start: Int, envName: String, endTag: String): Int {
    val beginTag = "\\begin{$envName}"
    var depth = 1
    var i = start
    while (i < text.length) {
        if (text[i] == '\\') {
            if (text.startsWith(beginTag, i)) {
                depth++
                i += beginTag.length
                continue
            }
            if (text.startsWith(endTag, i)) {
                depth--
                if (depth == 0) return i
                i += endTag.length
                continue
            }
        }
        i++
    }
    return -1
}

/**
 * Convenience adapter returning MarkdownBlock items for MarkdownContent.kt.
 */
fun splitTextAndMathBlocks(text: String): List<MarkdownBlock> {
    return splitTextIntoMathBlocks(text).map { parsed ->
        when (parsed) {
            is ParsedMathBlock.Text -> MarkdownBlock.TextBlock(parsed.text)
            is ParsedMathBlock.DisplayMath -> MarkdownBlock.MathBlock(parsed.latex)
        }
    }
}

/**
 * Checks if an inline LaTeX math span (`\(...\)` or `$...$`) starts at [start] in [line].
 * Returns `(endExclusive, trimmedLatex)` when matched, or `null` otherwise.
 */
internal fun matchInlineMathAt(line: String, start: Int): Pair<Int, String>? {
    val len = line.length
    if (start < 0 || start >= len) return null
    val ch = line[start]

    // Inline \( ... \)
    if (ch == '\\' && start + 1 < len && line[start + 1] == '(') {
        var closeIdx = -1
        var j = start + 2
        while (j + 1 < len) {
            if (line[j] == '\\' && line[j + 1] == ')') {
                closeIdx = j
                break
            }
            if (line[j] == '\\' && line[j + 1] == '\\') {
                j += 2
                continue
            }
            j++
        }
        if (closeIdx > start + 2) {
            val latex = line.substring(start + 2, closeIdx).trim()
            if (latex.isNotEmpty()) {
                return (closeIdx + 2) to latex
            }
        }
    }

    // Inline $ ... $ with strict currency guards
    if (ch == '$') {
        val prevChar = if (start > 0) line[start - 1] else null
        val nextChar = if (start + 1 < len) line[start + 1] else null
        val validOpen = (prevChar == null || (prevChar != '\\' && !isAsciiLetter(prevChar))) &&
            nextChar != null && !nextChar.isWhitespace() && nextChar != '$' && nextChar != '\n'
        if (validOpen) {
            val closeIdx = findClosingInlineDollar(line, start + 1)
            if (closeIdx > start + 1) {
                val inner = line.substring(start + 1, closeIdx)
                if (!looksLikeCurrencySpan(inner) && !inner.contains('\n')) {
                    return (closeIdx + 1) to inner.trim()
                }
            }
        }
    }

    return null
}

/**
 * Parses a single line into plain text and inline LaTeX math segments.
 * Recognizes `\(...\)` and `$...$` while protecting inline code (`...`), escaped `\$`,
 * and currency expressions such as `R$ 50 e R$ 100` or `$50 and $100`.
 */
fun parseInlineMathSegments(line: String): List<InlineMathSegment> {
    if (!line.contains('$') && !line.contains("\\(")) {
        return listOf(InlineMathSegment.Text(line))
    }

    val segments = mutableListOf<InlineMathSegment>()
    val textBuf = StringBuilder()

    fun flushText() {
        if (textBuf.isNotEmpty()) {
            segments.add(InlineMathSegment.Text(textBuf.toString()))
            textBuf.setLength(0)
        }
    }

    val len = line.length
    var i = 0
    var inCode = false

    while (i < len) {
        val ch = line[i]

        if (ch == '`') {
            inCode = !inCode
            textBuf.append(ch)
            i++
            continue
        }

        if (!inCode) {
            val mathMatch = matchInlineMathAt(line, i)
            if (mathMatch != null) {
                flushText()
                segments.add(InlineMathSegment.Math(mathMatch.second))
                i = mathMatch.first
                continue
            }
        }

        textBuf.append(ch)
        i++
    }

    flushText()
    return segments.ifEmpty { listOf(InlineMathSegment.Text(line)) }
}

private fun findClosingInlineDollar(line: String, start: Int): Int {
    var i = start
    while (i < line.length) {
        val ch = line[i]
        if (ch == '\n') return -1
        if (ch == '\\' && i + 1 < line.length) {
            i += 2
            continue
        }
        if (ch == '`') return -1
        if (ch == '$') {
            val prev = line[i - 1]
            val next = if (i + 1 < line.length) line[i + 1] else null
            val validClose = !prev.isWhitespace() && (next == null || (!next.isDigit() && next != '$'))
            if (validClose) return i
        }
        i++
    }
    return -1
}

/**
 * Returns true if any inline math segment uses structural LaTeX that benefits
 * from full KaTeX WebView typesetting instead of lightweight Unicode spans.
 */
fun needsRichKaTeXWebView(segments: List<InlineMathSegment>): Boolean {
    return segments.any { seg ->
        seg is InlineMathSegment.Math &&
            (RICH_KATEX_COMMAND_REGEX.containsMatchIn(seg.latex) ||
                BRACED_SCRIPT_REGEX.containsMatchIn(seg.latex))
    }
}

/**
 * Checks whether a raw markdown string has unclosed `$$` or `\[` display math delimiters
 * (used by streaming split detection so formulas are never cut in half).
 */
fun hasUnclosedDisplayMath(text: String): Boolean {
    var inDoubleDollar = false
    var inBracket = false
    var inFence = false
    for (line in text.lines()) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            inFence = !inFence
            continue
        }
        if (inFence) continue
        var i = 0
        var inCode = false
        while (i < line.length) {
            val ch = line[i]
            if (ch == '`') {
                inCode = !inCode
                i++
                continue
            }
            if (!inCode) {
                if (ch == '\\' && i + 1 < line.length) {
                    if (line[i + 1] == '[' && !inDoubleDollar) {
                        inBracket = true
                        i += 2
                        continue
                    }
                    if (line[i + 1] == ']' && inBracket) {
                        inBracket = false
                        i += 2
                        continue
                    }
                    i += 2
                    continue
                }
                if (ch == '$' && i + 1 < line.length && line[i + 1] == '$' && !inBracket) {
                    inDoubleDollar = !inDoubleDollar
                    i += 2
                    continue
                }
            }
            i++
        }
    }
    return inDoubleDollar || inBracket
}

/**
 * Converts common LaTeX expressions into clean, human-readable Unicode math text
 * (used for streaming previews, simple inline math, tables, and WebView fallback).
 */
object LatexUnicodeFormatter {

    internal const val LBRACE_PLACEHOLDER = "\uE001"
    internal const val RBRACE_PLACEHOLDER = "\uE002"
    internal const val UNDERSCORE_PLACEHOLDER = "\uE003"
    internal const val AMP_PLACEHOLDER = "\uE004"

    private val MATHBB_SYMBOLS = mapOf(
        "R" to "ℝ", "N" to "ℕ", "Z" to "ℤ", "Q" to "ℚ",
        "C" to "ℂ", "P" to "ℙ", "E" to "𝔼", "F" to "𝔽"
    )

    private val SYMBOLS = mapOf(
        // Greek lowercase
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "rho" to "ρ", "sigma" to "σ", "tau" to "τ",
        "upsilon" to "υ", "phi" to "φ", "varphi" to "φ", "chi" to "χ",
        "psi" to "ψ", "omega" to "ω",
        // Greek uppercase
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
        "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        // Separators, bars, delimiters
        "mid" to "|", "nmid" to "∤", "vert" to "|", "lvert" to "|", "rvert" to "|",
        "Vert" to "‖", "lVert" to "‖", "rVert" to "‖",
        "langle" to "⟨", "rangle" to "⟩",
        "lfloor" to "⌊", "rfloor" to "⌋", "lceil" to "⌈", "rceil" to "⌉",
        // Operators & relations
        "pm" to "±", "mp" to "∓", "times" to "×", "div" to "÷",
        "cdot" to "·", "ast" to "∗", "star" to "⋆", "circ" to "∘",
        "oplus" to "⊕", "otimes" to "⊗", "ominus" to "⊖", "odot" to "⊙",
        "bullet" to "•", "diamond" to "⋄", "prime" to "′",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "cong" to "≅", "asymp" to "≍", "doteq" to "≐",
        "coloneqq" to "≔", "triangleq" to "≜",
        "prec" to "≺", "succ" to "≻", "preceq" to "≼", "succeq" to "≽",
        "sim" to "∼", "simeq" to "≃", "propto" to "∝", "ll" to "≪", "gg" to "≫",
        "infty" to "∞", "in" to "∈", "notin" to "∉", "ni" to "∋",
        "subset" to "⊂", "subseteq" to "⊆", "subsetneq" to "⊊", "nsubseteq" to "⊈",
        "supset" to "⊃", "supseteq" to "⊇", "supsetneq" to "⊋", "nsupseteq" to "⊉",
        "cup" to "∪", "cap" to "∩", "bigcup" to "⋃", "bigcap" to "⋂",
        "setminus" to "∖", "emptyset" to "∅", "varnothing" to "∅",
        // Arrows
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←",
        "leftrightarrow" to "↔", "longrightarrow" to "⟶", "longleftarrow" to "⟵",
        "longleftrightarrow" to "⟷", "Longrightarrow" to "⟹", "Longleftarrow" to "⟸",
        "Longleftrightarrow" to "⟺", "Rightarrow" to "⇒", "Leftarrow" to "⇐",
        "Leftrightarrow" to "⇔", "iff" to "⇔", "implies" to "⇒",
        "mapsto" to "↦", "longmapsto" to "⟼",
        "uparrow" to "↑", "downarrow" to "↓", "updownarrow" to "↕",
        // Logic & turnstiles
        "forall" to "∀", "exists" to "∃", "nexists" to "∄",
        "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨",
        "bigvee" to "⋁", "bigwedge" to "⋀",
        "neg" to "¬", "lnot" to "¬", "therefore" to "∴", "because" to "∵",
        "vdash" to "⊢", "models" to "⊨", "vDash" to "⊨", "dashv" to "⊣",
        "top" to "⊤", "bot" to "⊥",
        // Calculus & miscellaneous
        "partial" to "∂", "nabla" to "∇", "sum" to "∑", "prod" to "∏",
        "int" to "∫", "iint" to "∬", "iiint" to "∭", "oint" to "∮",
        "dots" to "…", "ldots" to "…", "dotsc" to "…",
        "cdots" to "⋯", "dotsb" to "⋯", "dotsm" to "⋯",
        "vdots" to "⋮", "ddots" to "⋱",
        "angle" to "∠", "perp" to "⊥", "parallel" to "∥", "degree" to "°",
        "ell" to "ℓ", "hbar" to "ℏ", "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ",
        "bmod" to " mod ",
        "quad" to "  ", "qquad" to "    ",
        // No-op sizing / style / spacing commands
        "displaystyle" to "", "textstyle" to "", "scriptstyle" to "", "scriptscriptstyle" to "",
        "limits" to "", "nolimits" to "",
        "big" to "", "Big" to "", "bigg" to "", "Bigg" to "",
        "bigl" to "", "bigr" to "", "Bigl" to "", "Bigr" to "",
        "biggl" to "", "biggr" to "", "Biggl" to "", "Biggr" to "",
        "bigm" to "", "Bigm" to "", "biggm" to "", "Biggm" to "",
        "middle" to "", "mathstrut" to "", "strut" to "", "allowbreak" to "",
        "nonumber" to "", "notag" to "",
        "rm" to "", "bf" to "", "it" to "", "sf" to "", "tt" to "",
        "enspace" to " ", "thinspace" to " ", "medspace" to " ", "thickspace" to " ", "space" to " ",
        // Number sets
        "R" to "ℝ", "N" to "ℕ", "Z" to "ℤ", "Q" to "ℚ", "C" to "ℂ"
    )

    private val SUPERSCRIPTS = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ', 'x' to 'ˣ', 'y' to 'ʸ'
    )

    private val SUBSCRIPTS = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'a' to 'ₐ', 'e' to 'ₑ', 'h' to 'ₕ', 'i' to 'ᵢ', 'j' to 'ⱼ',
        'k' to 'ₖ', 'l' to 'ₗ', 'm' to 'ₘ', 'n' to 'ₙ', 'o' to 'ₒ',
        'p' to 'ₚ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ', 'u' to 'ᵤ',
        'v' to 'ᵥ', 'x' to 'ₓ'
    )

    private val ARRAY_BEGIN_REGEX = Regex("""\\begin\{(?:array|tabular)\}(?:\[[^\]]*\])?\{[^}]*\}""")
    private val BEGIN_ENV_WRAP_REGEX = Regex("""\\begin\{[^}]*\}(?:\[[^\]]*\])?""")
    private val END_ENV_WRAP_REGEX = Regex("""\\end\{[^}]*\}""")
    private val LINE_BREAK_OPT_REGEX = Regex("""\\\\\s*\[[^\]]*\]""")
    private val LBRACE_CMD_REGEX = Regex("""\\lbrace(?![a-zA-Z])""")
    private val RBRACE_CMD_REGEX = Regex("""\\rbrace(?![a-zA-Z])""")
    private val LEFT_RIGHT_DOT_REGEX = Regex("""\\(?:left|right)\.""")
    private val LEFT_RIGHT_REGEX = Regex("""\\(?:left|right)(?![a-zA-Z])\s*""")
    private val LAYOUT_DISCARD_REGEX = Regex("""\\(?:hspace|vspace|phantom|color)\{[^{}]*\}""")
    private val MATHBB_REGEX = Regex("""\\mathbb\{([A-Z])\}""")
    private val TEXT_WRAPPER_REGEX = Regex(
        """\\(?:text|textbf|textit|texttt|textrm|textsf|mathrm|mathbf|mathit|mathsf|mathtt|operatorname|boldsymbol|bm|mathcal|mathscr|mathfrak|boxed|underline|cancel)\{([^{}]*)\}"""
    )
    private val PMOD_REGEX = Regex("""\\pmod\{([^{}]*)\}""")
    private val XRIGHTARROW_REGEX = Regex("""\\xrightarrow(?:\[[^\]]*\])?\{([^{}]*)\}""")
    private val XLEFTARROW_REGEX = Regex("""\\xleftarrow(?:\[[^\]]*\])?\{([^{}]*)\}""")
    private val XRIGHTARROW_DOUBLE_REGEX = Regex("""\\xRightarrow(?:\[[^\]]*\])?\{([^{}]*)\}""")
    private val XLEFTARROW_DOUBLE_REGEX = Regex("""\\xLeftarrow(?:\[[^\]]*\])?\{([^{}]*)\}""")
    private val STACKREL_OVERSET_REGEX = Regex("""\\(?:stackrel|overset)\{([^{}]*)\}\{([^{}]*)\}""")
    private val SIMPLE_FRAC_REGEX = Regex("""\\(?:d|t|c)?frac\{([^{}]+)\}\{([^{}]+)\}""")
    private val NTH_SQRT_REGEX = Regex("""\\sqrt\[([^\]]+)\]\{([^{}]+)\}""")
    private val SIMPLE_SQRT_REGEX = Regex("""\\sqrt\{([^{}]+)\}""")
    private val ACCENT_REGEX = Regex("""\\(hat|widehat|bar|overline|tilde|widetilde|vec|dot|ddot)\{([^{}]+)\}""")
    private val CMD_REGEX = Regex("""\\([a-zA-Z]+)""")
    private val SCRIPT_BRACED_REGEX = Regex("""([\^_])\{([^{}]+)\}""")
    private val SCRIPT_SINGLE_REGEX = Regex("""([\^_])([0-9a-zA-Z+\-])""")

    private fun formatArrowLabel(raw: String): String {
        val label = raw.trim()
        return if (label.length <= 4 && label.none { it.isWhitespace() }) label else "($label)"
    }

    fun formatToReadableUnicode(
        rawLatex: String,
        keepEscapedUnderscorePlaceholder: Boolean = false
    ): String {
        // 1. Trim
        var s = rawLatex.trim()

        // 2. Strip \begin{array}/{tabular} column specs and \begin/\end wrappers
        s = ARRAY_BEGIN_REGEX.replace(s, "")
        s = BEGIN_ENV_WRAP_REGEX.replace(s, "")
        s = END_ENV_WRAP_REGEX.replace(s, "")

        // 3. Convert \\[opt] and \\ to newlines
        s = LINE_BREAK_OPT_REGEX.replace(s, "\n")
            .replace("\\\\", "\n")

        // 4. Protect escaped literal characters BEFORE alignment &, scripts, and brace stripping
        s = s.replace("\\{", LBRACE_PLACEHOLDER)
            .replace("\\}", RBRACE_PLACEHOLDER)
        s = LBRACE_CMD_REGEX.replace(s, LBRACE_PLACEHOLDER)
        s = RBRACE_CMD_REGEX.replace(s, RBRACE_PLACEHOLDER)
        s = s.replace("\\|", "‖")
            .replace("\\_", UNDERSCORE_PLACEHOLDER)
            .replace("\\&", AMP_PLACEHOLDER)
            .replace("\\%", "%")
            .replace("\\$", "$")
            .replace("\\#", "#")

        // 5. Replace unescaped & and math spacing escapes
        s = s.replace("&", " ")
            .replace("\\,", " ")
            .replace("\\;", " ")
            .replace("\\:", " ")
            .replace("\\!", "")
            .replace("\\ ", " ")

        // 6. Strip invisible \left./\right. and \left/\right
        s = LEFT_RIGHT_DOT_REGEX.replace(s, "")
        s = LEFT_RIGHT_REGEX.replace(s, "")

        // 7. Strip layout commands that discard their argument
        s = LAYOUT_DISCARD_REGEX.replace(s, "")

        // 8. Replace \mathbb{R} -> ℝ
        s = MATHBB_REGEX.replace(s) { m ->
            val key = m.groupValues[1]
            MATHBB_SYMBOLS[key] ?: SYMBOLS[key] ?: key
        }

        // 9. Unwrap text, font, and box commands
        repeat(3) {
            val next = TEXT_WRAPPER_REGEX.replace(s) { it.groupValues[1] }
            if (next == s) return@repeat
            s = next
        }

        // 10. Convert \pmod{m} -> (mod m)
        s = PMOD_REGEX.replace(s) { "(mod ${it.groupValues[1].trim()})" }

        // 11. Convert labeled arrows
        s = XRIGHTARROW_REGEX.replace(s) { "—${formatArrowLabel(it.groupValues[1])}→" }
        s = XLEFTARROW_REGEX.replace(s) { "←${formatArrowLabel(it.groupValues[1])}—" }
        s = XRIGHTARROW_DOUBLE_REGEX.replace(s) { "=${formatArrowLabel(it.groupValues[1])}⇒" }
        s = XLEFTARROW_DOUBLE_REGEX.replace(s) { "⇐${formatArrowLabel(it.groupValues[1])}=" }
        s = STACKREL_OVERSET_REGEX.replace(s) { m ->
            val above = m.groupValues[1].trim()
            val base = m.groupValues[2].trim()
            when (base) {
                "\\to", "\\rightarrow", "→" -> "—${formatArrowLabel(above)}→"
                "\\Rightarrow", "⇒" -> "=${formatArrowLabel(above)}⇒"
                else -> "$base^($above)"
            }
        }

        // 12. Replace nested simple \frac{a}{b} -> a/b
        repeat(4) {
            val next = SIMPLE_FRAC_REGEX.replace(s) { m ->
                val num = m.groupValues[1].trim()
                val den = m.groupValues[2].trim()
                val nStr = if (num.length <= 2 && !num.contains(' ')) num else "($num)"
                val dStr = if (den.length <= 2 && !den.contains(' ')) den else "($den)"
                "$nStr/$dStr"
            }
            if (next == s) return@repeat
            s = next
        }

        // 13. Replace nth roots \sqrt[n]{x} and simple \sqrt{x}
        s = NTH_SQRT_REGEX.replace(s) { m ->
            val n = m.groupValues[1].trim()
            val inner = m.groupValues[2].trim()
            val radical = when (n) {
                "3" -> "∛"
                "4" -> "∜"
                else -> "${toSuperscriptUnicode(n) ?: n}√"
            }
            if (inner.length == 1) "$radical$inner" else "$radical($inner)"
        }
        repeat(3) {
            val next = SIMPLE_SQRT_REGEX.replace(s) { m ->
                val inner = m.groupValues[1].trim()
                if (inner.length == 1) "√$inner" else "√($inner)"
            }
            if (next == s) return@repeat
            s = next
        }

        // 14. Convert combining accents on short tokens
        s = ACCENT_REGEX.replace(s) { m ->
            val cmd = m.groupValues[1]
            val inner = CMD_REGEX.replace(m.groupValues[2]) { cm ->
                val name = cm.groupValues[1]
                SYMBOLS[name] ?: name
            }.trim()
            val combining = when (cmd) {
                "hat", "widehat" -> "\u0302"
                "bar", "overline" -> "\u0304"
                "tilde", "widetilde" -> "\u0303"
                "vec" -> "\u20D7"
                "dot" -> "\u0307"
                "ddot" -> "\u0308"
                else -> ""
            }
            if (inner.length in 1..3 && combining.isNotEmpty()) "$inner$combining" else inner
        }

        // 15. Replace named LaTeX symbols
        s = CMD_REGEX.replace(s) { m ->
            val name = m.groupValues[1]
            SYMBOLS[name] ?: name
        }

        // 16. Convert superscripts and subscripts where Unicode glyphs exist
        repeat(2) {
            val next = SCRIPT_BRACED_REGEX.replace(s) { m ->
                val op = m.groupValues[1]
                val inner = m.groupValues[2]
                val table = if (op == "^") SUPERSCRIPTS else SUBSCRIPTS
                if (inner.all { it in table }) {
                    inner.map { table[it]!! }.joinToString("")
                } else {
                    "$op($inner)"
                }
            }
            if (next == s) return@repeat
            s = next
        }
        s = SCRIPT_SINGLE_REGEX.replace(s) { m ->
            val op = m.groupValues[1]
            val ch = m.groupValues[2][0]
            val table = if (op == "^") SUPERSCRIPTS else SUBSCRIPTS
            table[ch]?.toString() ?: m.value
        }

        // 17. Strip remaining grouping braces, THEN restore protected escaped literals
        s = s.replace("{", "").replace("}", "")
            .replace(LBRACE_PLACEHOLDER, "{")
            .replace(RBRACE_PLACEHOLDER, "}")
            .replace(AMP_PLACEHOLDER, "&")
        if (!keepEscapedUnderscorePlaceholder) {
            s = s.replace(UNDERSCORE_PLACEHOLDER, "_")
        }

        // 18. Collapse horizontal whitespace and trim lines
        s = s.replace(Regex("""[ \t]+"""), " ")
            .lines().joinToString("\n") { it.trim() }
            .trim()
        return s
    }

    /**
     * Checks if a single character has a Unicode superscript glyph.
     */
    fun toSuperscriptUnicode(text: String): String? =
        if (text.isNotEmpty() && text.all { it in SUPERSCRIPTS }) {
            text.map { SUPERSCRIPTS[it]!! }.joinToString("")
        } else null

    /**
     * Checks if a single character has a Unicode subscript glyph.
     */
    fun toSubscriptUnicode(text: String): String? =
        if (text.isNotEmpty() && text.all { it in SUBSCRIPTS }) {
            text.map { SUBSCRIPTS[it]!! }.joinToString("")
        } else null
}
