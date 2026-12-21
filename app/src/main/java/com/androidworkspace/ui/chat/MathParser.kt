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
    """\\(?:frac|dfrac|tfrac|cfrac|sqrt|sum|prod|int|iint|iiint|oint|lim|begin|binom|vec|hat|bar|overline|underline|tilde|dot|ddot|overset|underset|stackrel|left|right|boxed|cancel|text|mathrm|mathbf|mathbb|mathcal|color|displaystyle|matrix|cases)(?![a-zA-Z])|\\\\"""
)

private val BRACED_SCRIPT_REGEX = Regex("""[\^_]\{([^}]{3,})\}""")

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

/**
 * Splits text into alternating plain text blocks and display LaTeX/MathJax math blocks.
 * Supports:
 * - `$$ ... $$` (single-line and multi-line)
 * - `\[ ... \]` (single-line and multi-line)
 * - Standalone `\begin{env} ... \end{env}` for standard math environments
 * Respects inline code spans (`...`) on single lines.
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
                    val latex = text.substring(i + 2, closeIdx).trim()
                    if (latex.isNotEmpty()) {
                        flushText()
                        result.add(ParsedMathBlock.DisplayMath(latex))
                        i = closeIdx + 2
                        // Consume single trailing newline right after display math block
                        if (i < len && text[i] == '\n') i++
                        continue
                    }
                }
            }

            // 2. Display math: \[ ... \]
            if (ch == '\\' && i + 1 < len && text[i + 1] == '[') {
                val closeIdx = findClosingBracketMath(text, i + 2)
                if (closeIdx >= 0) {
                    val latex = text.substring(i + 2, closeIdx).trim()
                    if (latex.isNotEmpty()) {
                        flushText()
                        result.add(ParsedMathBlock.DisplayMath(latex))
                        i = closeIdx + 2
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
            // Inline \( ... \)
            if (ch == '\\' && i + 1 < len && line[i + 1] == '(') {
                var closeIdx = -1
                var j = i + 2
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
                if (closeIdx > i + 2) {
                    val latex = line.substring(i + 2, closeIdx).trim()
                    if (latex.isNotEmpty()) {
                        flushText()
                        segments.add(InlineMathSegment.Math(latex))
                        i = closeIdx + 2
                        continue
                    }
                }
            }

            // Inline $ ... $ with strict currency guards
            if (ch == '$') {
                val prevChar = if (i > 0) line[i - 1] else null
                val nextChar = if (i + 1 < len) line[i + 1] else null
                val validOpen = (prevChar == null || (prevChar != '\\' && !isAsciiLetter(prevChar))) &&
                    nextChar != null && !nextChar.isWhitespace() && nextChar != '$' && nextChar != '\n'
                if (validOpen) {
                    val closeIdx = findClosingInlineDollar(line, i + 1)
                    if (closeIdx > i + 1) {
                        val inner = line.substring(i + 1, closeIdx)
                        if (!looksLikeCurrencySpan(inner) && !inner.contains('\n')) {
                            flushText()
                            segments.add(InlineMathSegment.Math(inner.trim()))
                            i = closeIdx + 1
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
        // Operators & relations
        "pm" to "±", "mp" to "∓", "times" to "×", "div" to "÷",
        "cdot" to "·", "ast" to "∗", "star" to "⋆", "circ" to "∘",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "sim" to "∼", "simeq" to "≃", "propto" to "∝", "ll" to "≪", "gg" to "≫",
        "infty" to "∞", "in" to "∈", "notin" to "∉", "ni" to "∋",
        "subset" to "⊂", "subseteq" to "⊆", "supset" to "⊃", "supseteq" to "⊇",
        "cup" to "∪", "cap" to "∩", "setminus" to "∖", "emptyset" to "∅", "varnothing" to "∅",
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "leftrightarrow" to "↔",
        "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "iff" to "⇔",
        "implies" to "⇒", "mapsto" to "↦",
        "forall" to "∀", "exists" to "∃", "nexists" to "∄",
        "land" to "∧", "lor" to "∨", "neg" to "¬", "therefore" to "∴", "because" to "∵",
        "partial" to "∂", "nabla" to "∇", "sum" to "∑", "prod" to "∏",
        "int" to "∫", "iint" to "∬", "iiint" to "∭", "oint" to "∮",
        "dots" to "…", "ldots" to "…", "cdots" to "⋯", "vdots" to "⋮",
        "angle" to "∠", "perp" to "⊥", "parallel" to "∥", "degree" to "°",
        "ell" to "ℓ", "hbar" to "ℏ", "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ",
        "quad" to "  ", "qquad" to "    ",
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

    private val TEXT_WRAPPER_REGEX = Regex("""\\(?:text|mathrm|mathbf|mathit|operatorname|mathsf|mathtt)\{([^}]*)\}""")
    private val MATHBB_REGEX = Regex("""\\mathbb\{([A-Z])\}""")
    private val SIMPLE_FRAC_REGEX = Regex("""\\(?:d|t|c)?frac\{([^{}]+)\}\{([^{}]+)\}""")
    private val SIMPLE_SQRT_REGEX = Regex("""\\sqrt\{([^{}]+)\}""")
    private val LEFT_RIGHT_REGEX = Regex("""\\(?:left|right)(?=[(\[{|.)\]}])|\\(?:left|right)\s*""")
    private val CMD_REGEX = Regex("""\\([a-zA-Z]+)""")
    private val SCRIPT_BRACED_REGEX = Regex("""([\^_])\{([^{}]+)\}""")
    private val SCRIPT_SINGLE_REGEX = Regex("""([\^_])([0-9a-zA-Z+\-])""")

    fun formatToReadableUnicode(rawLatex: String): String {
        var s = rawLatex.trim()
        // Convert \begin{env} / \end{env} wrappers cleanly
        s = s.replace(Regex("""\\begin\{[^}]*\}"""), "")
            .replace(Regex("""\\end\{[^}]*\}"""), "")
            .replace("\\\\", "\n")
            .replace("&", " ")
            .replace("\\,", " ")
            .replace("\\;", " ")
            .replace("\\:", " ")
            .replace("\\!", "")
            .replace("\\ ", " ")

        // Replace \mathbb{R} -> ℝ
        s = MATHBB_REGEX.replace(s) { m ->
            val key = m.groupValues[1]
            SYMBOLS[key] ?: key
        }

        // Unwrap text commands
        repeat(2) {
            s = TEXT_WRAPPER_REGEX.replace(s) { it.groupValues[1] }
        }

        // Strip \left and \right
        s = LEFT_RIGHT_REGEX.replace(s, "")

        // Replace nested simple \frac{a}{b} -> (a)/(b)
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

        // Replace simple \sqrt{x} -> √(x)
        repeat(3) {
            val next = SIMPLE_SQRT_REGEX.replace(s) { m ->
                val inner = m.groupValues[1].trim()
                if (inner.length == 1) "√$inner" else "√($inner)"
            }
            if (next == s) return@repeat
            s = next
        }

        // Replace named LaTeX symbols
        s = CMD_REGEX.replace(s) { m ->
            val name = m.groupValues[1]
            SYMBOLS[name] ?: name
        }

        // Convert superscripts and subscripts where Unicode glyphs exist
        s = SCRIPT_BRACED_REGEX.replace(s) { m ->
            val op = m.groupValues[1]
            val inner = m.groupValues[2]
            val table = if (op == "^") SUPERSCRIPTS else SUBSCRIPTS
            if (inner.all { it in table }) {
                inner.map { table[it]!! }.joinToString("")
            } else {
                "$op($inner)"
            }
        }
        s = SCRIPT_SINGLE_REGEX.replace(s) { m ->
            val op = m.groupValues[1]
            val ch = m.groupValues[2][0]
            val table = if (op == "^") SUPERSCRIPTS else SUBSCRIPTS
            table[ch]?.toString() ?: m.value
        }

        // Clean remaining standalone braces around single tokens
        s = s.replace("{", "").replace("}", "")
            .replace(Regex("""[ \t]+"""), " ")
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
