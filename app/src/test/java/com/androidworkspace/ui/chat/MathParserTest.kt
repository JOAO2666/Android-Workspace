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
}
