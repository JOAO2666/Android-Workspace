package com.androidworkspace.ui.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalErrorExtractorTest {

    @Test
    fun stripAnsiRemovesColorAndOscSequences() {
        val raw = "\u001B]0;bash\u0007\u001B[31mError:\u001B[0m build failed\r\n"
        assertEquals("Error: build failed\n", TerminalErrorExtractor.stripAnsi(raw))
    }

    @Test
    fun extractReturnsNullForBlankTranscript() {
        assertNull(TerminalErrorExtractor.extract("\u001B[0m   \n\n  "))
    }

    @Test
    fun extractPicksErrorHeadlineAndPreservesTailNotes() {
        val transcript = buildString {
            appendLine("$ ./gradlew testDebugUnitTest")
            appendLine("> Task :app:compileDebugKotlin")
            appendLine("\u001B[31merror: Unresolved reference: FooBar\u001B[0m")
            appendLine("BUILD FAILED in 3s")
        }
        val snippet = TerminalErrorExtractor.extract(transcript)
        assertNotNull(snippet)
        assertEquals("BUILD FAILED in 3s", snippet!!.title)
        assertTrue(snippet.notes.contains("error: Unresolved reference: FooBar"))
        assertTrue(!snippet.notes.contains("\u001B"))
    }

    @Test
    fun extractCapsLinesAt50AndNotesAt4000Chars() {
        val longLine = "x".repeat(200)
        val transcript = (1..80).joinToString("\n") { idx ->
            if (idx == 79) "Fatal: out of memory $longLine" else "line $idx $longLine"
        }
        val snippet = TerminalErrorExtractor.extract(transcript)
        assertNotNull(snippet)
        assertTrue(snippet!!.notes.length <= 4000)
        assertTrue(snippet.title.length <= 90)
        assertTrue(snippet.title.startsWith("Fatal: out of memory"))
        assertTrue(!snippet.notes.contains("line 1 "))
    }
}
