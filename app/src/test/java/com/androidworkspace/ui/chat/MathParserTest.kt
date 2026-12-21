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
    fun testBuildInlineMathHtml_emphasisAcrossKaTeX() {
        val segs = parseInlineMathSegments("*Calcule \$\\frac{1}{2}\$ agora*")
        val html = buildInlineMathHtml(
            segments = segs,
            textColorHex = "#FFFFFF",
            codeColorHex = "#00FFFF",
            codeBgRgba = "rgba(0,0,0,0.500)",
            fontSizeSp = 16f,
            isItalic = false,
            containerWidthCss = 300
        )
        assertTrue(
            html.contains("""<em>Calcule <span class="km" data-tex="\frac{1}{2}">\frac{1}{2}</span> agora</em>""")
        )
        assertFalse(html.contains("*Calcule"))
        assertFalse(html.contains("agora*"))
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
    }
}
