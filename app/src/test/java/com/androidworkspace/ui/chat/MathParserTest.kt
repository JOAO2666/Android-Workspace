package com.androidworkspace.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MathParserTest {

    @Test
    fun testSplitDisplayMath_doubleDollarMultiLine() {
        val text = "Resultado:\n$$\nx = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}\n$$\nFim."
        val blocks = splitTextIntoMathBlocks(text)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is ParsedMathBlock.Text)
        assertEquals("Resultado:", (blocks[0] as ParsedMathBlock.Text).text)
        assertTrue(blocks[1] is ParsedMathBlock.DisplayMath)
        assertEquals("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}", (blocks[1] as ParsedMathBlock.DisplayMath).latex)
        assertTrue(blocks[2] is ParsedMathBlock.Text)
        assertEquals("Fim.", (blocks[2] as ParsedMathBlock.Text).text)
    }

    @Test
    fun testSplitDisplayMath_bracketDelimiters() {
        val text = "Veja:\n\\[\n\\int_0^1 x^2 \\, dx = \\frac{1}{3}\n\\]"
        val blocks = splitTextIntoMathBlocks(text)
        assertEquals(2, blocks.size)
        assertTrue(blocks[1] is ParsedMathBlock.DisplayMath)
        assertEquals("\\int_0^1 x^2 \\, dx = \\frac{1}{3}", (blocks[1] as ParsedMathBlock.DisplayMath).latex)
    }

    @Test
    fun testSplitDisplayMath_alignedEnvironment() {
        val text = "\\begin{aligned}\na &= b + c \\\\\nd &= e + f\n\\end{aligned}"
        val blocks = splitTextIntoMathBlocks(text)
        assertEquals(1, blocks.size)
        assertTrue(blocks[0] is ParsedMathBlock.DisplayMath)
        assertTrue((blocks[0] as ParsedMathBlock.DisplayMath).latex.contains("\\begin{aligned}"))
    }

    @Test
    fun testSplitDisplayMath_skipsInlineCode() {
        val text = "Use `\$\$x^2\$\$` no markdown."
        val blocks = splitTextIntoMathBlocks(text)
        assertEquals(1, blocks.size)
        assertTrue(blocks[0] is ParsedMathBlock.Text)
    }

    @Test
    fun testInlineMath_dollarAndParen() {
        val segs1 = parseInlineMathSegments("A energia é \$E = mc^2\$ e \\(\\alpha + \\beta\\).")
        assertEquals(5, segs1.size)
        assertEquals(InlineMathSegment.Math("E = mc^2"), segs1[1])
        assertEquals(InlineMathSegment.Math("\\alpha + \\beta"), segs1[3])
    }

    @Test
    fun testInlineMath_currencyProtection() {
        val pt = "Custa R\$ 50 ou R\$ 100 hoje."
        val ptSegs = parseInlineMathSegments(pt)
        assertEquals(1, ptSegs.size)
        assertEquals(InlineMathSegment.Text(pt), ptSegs[0])

        val en = "It costs \$50 and \$100 today."
        val enSegs = parseInlineMathSegments(en)
        assertEquals(1, enSegs.size)
        assertEquals(InlineMathSegment.Text(en), enSegs[0])

        val escaped = "Literal \\\$x^2\\\$ stays text."
        val escSegs = parseInlineMathSegments(escaped)
        assertTrue(escSegs.none { it is InlineMathSegment.Math })
    }

    @Test
    fun testInlineMath_skipsInlineCode() {
        val segs = parseInlineMathSegments("Variável `\$HOME` e `\$x + y\$` não são fórmulas.")
        assertTrue(segs.none { it is InlineMathSegment.Math })
    }

    @Test
    fun testNeedsRichKaTeXWebView() {
        val simple = parseInlineMathSegments("Dado \$x^2 + y^2 = r^2\$")
        assertFalse(needsRichKaTeXWebView(simple))

        val richFrac = parseInlineMathSegments("Valor \$\\frac{1}{2}\$")
        assertTrue(needsRichKaTeXWebView(richFrac))

        val richSqrt = parseInlineMathSegments("Raiz \\(\\sqrt{x + 1}\\)")
        assertTrue(needsRichKaTeXWebView(richSqrt))

        val richScript = parseInlineMathSegments("Potência \$e^{i\\pi + 1}\$")
        assertTrue(needsRichKaTeXWebView(richScript))
    }

    @Test
    fun testHasUnclosedDisplayMath() {
        assertTrue(hasUnclosedDisplayMath("Intro\n$$\nx = 1"))
        assertFalse(hasUnclosedDisplayMath("Intro\n$$\nx = 1\n$$"))
        assertTrue(hasUnclosedDisplayMath("Intro\n\\[\nx = 1"))
        assertFalse(hasUnclosedDisplayMath("Intro\n\\[\nx = 1\n\\]"))
        assertFalse(hasUnclosedDisplayMath("```\n$$\n```"))
    }

    @Test
    fun testLatexUnicodeFormatter() {
        assertEquals("α + β ≤ γ", LatexUnicodeFormatter.formatToReadableUnicode("\\alpha + \\beta \\leq \\gamma"))
        assertEquals("a/b", LatexUnicodeFormatter.formatToReadableUnicode("\\frac{a}{b}"))
        assertEquals("√x", LatexUnicodeFormatter.formatToReadableUnicode("\\sqrt{x}"))
        assertEquals("x² + y₂", LatexUnicodeFormatter.formatToReadableUnicode("x^2 + y_2"))
        assertEquals("ℝ", LatexUnicodeFormatter.formatToReadableUnicode("\\mathbb{R}"))
    }

    @Test
    fun testScreenshot1_automatonTupleEscapedBraces() {
        val raw = "**Resposta:** \$M = (\\{q_0, q_1, q_2, q_3, q_4\\}, \\{a, b\\}, \\delta, q_0, \\{q_4\\})\$, com:"
        val annotated = buildInlineMarkdown(
            text = raw,
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertEquals("Resposta: M = ({q₀, q₁, q₂, q₃, q₄}, {a, b}, δ, q₀, {q₄}), com:", annotated.text)
        assertFalse(annotated.text.contains("\\"))
        assertFalse(annotated.text.contains("$"))
    }

    @Test
    fun testScreenshot2_enunciadoItalicWithMathAndMid() {
        val raw = "**Enunciado:** *(1,5 pontos) Obtenha um autômato finito determinístico que reconheça a linguagem \$(a \\mid b)^+ ab (a \\mid b)^+\$ sobre \$\\Sigma = \\{a, b\\}\$.*"
        val annotated = buildInlineMarkdown(
            text = raw,
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertTrue(annotated.text.contains("(a | b)⁺ ab (a | b)⁺"))
        assertTrue(annotated.text.contains("Σ = {a, b}"))
        assertFalse(annotated.text.contains("$"))
        assertFalse(annotated.text.contains("\\mid"))
        assertFalse(annotated.text.contains("\\{"))
        assertFalse(annotated.text.contains("\\Sigma"))
        assertFalse(annotated.text.contains("*"))

        val boldStart = annotated.text.indexOf("Enunciado:")
        assertTrue(
            annotated.spanStyles.any {
                it.start <= boldStart && it.end >= boldStart + "Enunciado:".length &&
                    it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold
            }
        )
        val mathStart = annotated.text.indexOf("(a | b)⁺")
        assertTrue(
            annotated.spanStyles.any {
                it.start <= mathStart && it.end >= mathStart + "(a | b)⁺".length &&
                    it.item.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic
            }
        )
        val sigmaStart = annotated.text.indexOf("Σ = {a, b}")
        assertTrue(
            annotated.spanStyles.any {
                it.start <= sigmaStart && it.end >= sigmaStart + "Σ = {a, b}".length &&
                    it.item.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic
            }
        )
    }

    @Test
    fun testScreenshot2_item1MidSymbol() {
        val raw = "Analisando a expressão \$(a \\mid b)^+ ab (a \\mid b)^+\$, temos:"
        val annotated = buildInlineMarkdown(
            text = raw,
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertTrue(annotated.text.contains("(a | b)⁺ ab (a | b)⁺"))
        assertFalse(annotated.text.contains("mid"))
    }

    @Test
    fun testKleeneStarInsideItalicAndStandalone() {
        val raw = "*Reconheça \$(a \\mid b)^* ab (a \\mid b)^*\$ sobre \$\\Sigma = \\{a, b\\}\$.*"
        val annotated = buildInlineMarkdown(
            text = raw,
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertEquals("Reconheça (a | b)* ab (a | b)* sobre Σ = {a, b}.", annotated.text)
        assertTrue(
            annotated.spanStyles.any {
                it.start == 0 && it.end == annotated.text.length &&
                    it.item.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic
            }
        )
        val firstStar = annotated.text.indexOf('*')
        assertTrue(
            annotated.spanStyles.any {
                it.start <= firstStar && it.end > firstStar &&
                    it.item.baselineShift == androidx.compose.ui.text.style.BaselineShift.Superscript
            }
        )
    }

    @Test
    fun testBoldWrappingMathAndCode() {
        val raw = "**Resposta: \$x = 5\$ e `code`**"
        val annotated = buildInlineMarkdown(
            text = raw,
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertEquals("Resposta: x = 5 e code", annotated.text)
        assertTrue(
            annotated.spanStyles.any {
                it.start == 0 && it.end == annotated.text.length &&
                    it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold
            }
        )
        val codeStart = annotated.text.indexOf("code")
        assertTrue(
            annotated.spanStyles.any {
                it.start <= codeStart && it.end >= codeStart + 4 &&
                    it.item.fontFamily == androidx.compose.ui.text.font.FontFamily.Monospace
            }
        )
    }

    @Test
    fun testAutomataAndAdvancedLatexConstructs() {
        assertEquals(
            "{ x ∈ ℕ | x ≥ 0 }",
            LatexUnicodeFormatter.formatToReadableUnicode("\\left\\{ x \\in \\mathbb{N} \\mid x \\geq 0 \\right\\}")
        )
        assertEquals("q₀ —a/0→ q₁", LatexUnicodeFormatter.formatToReadableUnicode("q_0 \\xrightarrow{a/0} q_1"))
        assertEquals("δ\u0302(q₀, w)", LatexUnicodeFormatter.formatToReadableUnicode("\\hat{\\delta}(q_0, w)"))
        assertEquals("∛(27)", LatexUnicodeFormatter.formatToReadableUnicode("\\sqrt[3]{27}"))
        assertEquals("a_b", LatexUnicodeFormatter.formatToReadableUnicode("a\\_b"))
        assertEquals("⊢", LatexUnicodeFormatter.formatToReadableUnicode("\\vdash"))
        assertEquals("⊨", LatexUnicodeFormatter.formatToReadableUnicode("\\models"))
        assertEquals("(a)", LatexUnicodeFormatter.formatToReadableUnicode("\\bigl(a\\bigr)"))
        assertFalse(needsRichKaTeXWebView(parseInlineMathSegments("Transição \$q_0 \\xrightarrow{a/0} q_1\$")))
        assertFalse(needsRichKaTeXWebView(parseInlineMathSegments("Conjunto \$\\mathbb{R}\$ e \$\\text{ou}\$ e \$\\left(a\\right)\$ e \$q_{01}\$")))
        assertTrue(needsRichKaTeXWebView(parseInlineMathSegments("Soma \$\\sum_{i=1}^n i\$")))
        assertTrue(needsRichKaTeXWebView(parseInlineMathSegments("Integral \$\\int_0^1 x\\,dx\$")))

        val escapedUnderscore = androidx.compose.ui.text.buildAnnotatedString {
            appendInlineLatexToAnnotatedString(this, "a\\_b")
        }
        assertEquals("a_b", escapedUnderscore.text)
        assertTrue(escapedUnderscore.spanStyles.none { it.item.baselineShift != null })

        val balancedSup = androidx.compose.ui.text.buildAnnotatedString {
            appendInlineLatexToAnnotatedString(this, "e^{-(a+1)}")
        }
        assertEquals("e-(a+1)", balancedSup.text)
        assertTrue(
            balancedSup.spanStyles.any {
                it.start == 1 && it.end == balancedSup.text.length &&
                    it.item.baselineShift == androidx.compose.ui.text.style.BaselineShift.Superscript
            }
        )

        val arithmetic = buildInlineMarkdown(
            text = "2 * 3 + 4 * 5",
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertEquals("2 * 3 + 4 * 5", arithmetic.text)
        assertTrue(arithmetic.spanStyles.none { it.item.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic })

        val loneStar = buildInlineMarkdown(
            text = "*q_4",
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray
        )
        assertEquals("*q_4", loneStar.text)
        assertTrue(loneStar.spanStyles.none { it.item.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic })
    }

    @Test
    fun testBuildInlineMarkdownWithMath_emphasisAcrossMathPlaceholder() {
        val raw = "*Calcule \$\\frac{1}{2}\$ agora*"
        val (annotated, placeholders) = buildInlineMarkdownWithMath(
            text = raw,
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray,
            richMathLatexSet = setOf("\\frac{1}{2}")
        )
        assertEquals(1, placeholders.size)
        assertEquals("\\frac{1}{2}", placeholders[0].latex)
        assertEquals("1/2", placeholders[0].altText)
        assertFalse(annotated.text.contains("*Calcule"))
        assertFalse(annotated.text.contains("agora*"))
        assertTrue(
            annotated.spanStyles.any {
                it.start == 0 && it.end == annotated.text.length &&
                    it.item.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic
            }
        )

        val (fallbackAnnotated, fallbackPlaceholders) = buildInlineMarkdownWithMath(
            text = raw,
            primaryColor = androidx.compose.ui.graphics.Color.Cyan,
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray,
            richMathLatexSet = emptySet()
        )
        assertTrue(fallbackPlaceholders.isEmpty())
        assertEquals("Calcule 1/2 agora", fallbackAnnotated.text)
    }

    @Test
    fun testBuildMathJaxRendererHtml_configuration() {
        val html = buildMathJaxRendererHtml()
        assertTrue(html.contains("tex-svg-full.js"))
        assertTrue(html.contains("fontCache: 'none'"))
        assertTrue(html.contains("AndroidMathBridge"))
        assertTrue(html.contains("window.renderFormula"))
        assertFalse(html.contains("'physics'"))
        assertFalse(html.contains("\"physics\""))
        assertFalse(html.contains("setAttribute('stroke'"))
    }

    @Test
    fun testOrphanedDoubleDollar_withTruncationMarkerDoesNotInvertFormulas() {
        val sample = """
            3. **Substituí I = 1/3ML² e isolei ω:**
            $$
            MgL/2 =
            <truncated 9319 bytes>
            plano ${'$'}xy${'$'}, com lado ${'$'}L = 2,00 m${'$'}.
            - O eixo ${'$'}z${'$'} é perpendicular ao plano do quadrado.
            **Resolução:**
            1. **Escrevi a fórmula do momento de inércia:**
            $$
            I_z = m_1 r_1^2 + m_2 r_2^2 + m_3 r_3^2 + m_4 r_4^2
            $$
            onde ${'$'}r_i${'$'} é a distância perpendicular de cada partícula.
            $$
            r_1 = L = 2,00\text{ m} \implies r_1^2 = 4,00\text{ m}^2
            $$
        """.trimIndent()

        val blocks = splitTextIntoMathBlocks(sample)
        val mathBlocks = blocks.filterIsInstance<ParsedMathBlock.DisplayMath>()
        val textBlocks = blocks.filterIsInstance<ParsedMathBlock.Text>()

        assertEquals(2, mathBlocks.size)
        assertTrue(mathBlocks[0].latex.startsWith("I_z = m_1 r_1^2"))
        assertTrue(mathBlocks[1].latex.startsWith("r_1 = L = 2,00"))
        assertTrue(textBlocks.any { it.text.contains("**Resolução:**") })
        assertTrue(textBlocks.any { it.text.contains("onde \$r_i\$") })
        assertTrue(mathBlocks.none { it.latex.contains("<truncated") || it.latex.contains("**Resolução:**") })
    }

    @Test
    fun testOrphanedDelimiters_withoutTruncationKeepValidMultiLineMath() {
        val orphanedDollar = "Intro\n$$\nEste é um parágrafo normal de texto explicativo.\n\nOutro trecho com várias palavras.\n$$\nE = mc^2\n$$"
        val blocks = splitTextIntoMathBlocks(orphanedDollar)
        val mathBlocks = blocks.filterIsInstance<ParsedMathBlock.DisplayMath>()
        assertEquals(1, mathBlocks.size)
        assertEquals("E = mc^2", mathBlocks[0].latex)

        val orphanedBracket = "Intro\n\\[\n# Título\nTexto explicativo aqui.\n\\[\nF = ma\n\\]"
        val bracketBlocks = splitTextIntoMathBlocks(orphanedBracket)
        val bracketMath = bracketBlocks.filterIsInstance<ParsedMathBlock.DisplayMath>()
        assertEquals(1, bracketMath.size)
        assertEquals("F = ma", bracketMath[0].latex)

        val validMultiLine = "$$\nx = 1\n\ny = 2\n$$"
        val validBlocks = splitTextIntoMathBlocks(validMultiLine)
        assertEquals(1, validBlocks.size)
        assertTrue(validBlocks[0] is ParsedMathBlock.DisplayMath)

        val validAligned = "$$\n\\begin{aligned}\na &= b \\\\\n\nc &= d\n\\end{aligned}\n$$"
        val alignedBlocks = splitTextIntoMathBlocks(validAligned)
        assertEquals(1, alignedBlocks.size)
        assertTrue(alignedBlocks[0] is ParsedMathBlock.DisplayMath)

        val validCases = "$$\nf(x) = \\begin{cases}\n1 & x > 0 \\\\\n0 & x \\le 0\n\\end{cases}\n$$"
        val casesBlocks = splitTextIntoMathBlocks(validCases)
        assertEquals(1, casesBlocks.size)
        assertTrue(casesBlocks[0] is ParsedMathBlock.DisplayMath)
    }

    @Test
    fun testFindStreamingSplitIndex_respectsDisplayMathAndMultiParagraph() {
        val unclosedDollar = "Intro\n\n$$\nx = 1\n\ny = 2"
        assertEquals("Intro\n\n".length, findStreamingSplitIndex(unclosedDollar))

        val closedDollar = "Intro\n\n$$\nx = 1\n\ny = 2\n$$\n\nOutro"
        assertEquals(closedDollar.indexOf("Outro"), findStreamingSplitIndex(closedDollar))

        val unclosedBracket = "Inicio\n\n\\[\na = 1\n\nb = 2"
        assertEquals("Inicio\n\n".length, findStreamingSplitIndex(unclosedBracket))

        val closedBracket = "Inicio\n\n\\[\na = 1\n\nb = 2\n\\]\n\nFim"
        assertEquals(closedBracket.indexOf("Fim"), findStreamingSplitIndex(closedBracket))

        val truncatedRecovery = "Intro\n\n$$\nMgL/2 =\n<truncated 100 bytes>\n\nDepois"
        assertEquals(truncatedRecovery.indexOf("Depois"), findStreamingSplitIndex(truncatedRecovery))

        val headingRecovery = "Intro\n\n$$\n# Questão 2\n\nCorpo"
        assertEquals(headingRecovery.indexOf("Corpo"), findStreamingSplitIndex(headingRecovery))
    }
}
