package com.androidworkspace.ui.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoAiParsersTest {

    @Test
    fun parseBreakdownResultParsesJsonAndCapsAtSevenSubtasks() {
        val raw = """
            ```json
            {
              "subtasks": [
                "Step 1",
                "Step 2",
                "Step 3",
                "Step 4",
                "Step 5",
                "Step 6",
                "Step 7",
                "Step 8",
                "Step 2"
              ],
              "priority": "URGENT",
              "category": "BUGFIX"
            }
            ```
        """.trimIndent()

        val result = TodoAiParsers.parseBreakdownResult(raw)
        assertEquals(7, result.subtasks.size)
        assertEquals("Step 1", result.subtasks.first())
        assertEquals("Step 7", result.subtasks.last())
        assertEquals(TodoPriority.URGENT, result.suggestedPriority)
        assertEquals(TodoCategory.BUGFIX, result.suggestedCategory)
    }

    @Test
    fun parseBreakdownResultFallsBackToBulletsWithoutOptionalFields() {
        val raw = """
            1. Reproduce crash in terminal
            2. Add ANSI stripper
            3. Write unit tests
        """.trimIndent()

        val result = TodoAiParsers.parseBreakdownResult(raw)
        assertEquals(listOf("Reproduce crash in terminal", "Add ANSI stripper", "Write unit tests"), result.subtasks)
        assertNull(result.suggestedPriority)
        assertNull(result.suggestedCategory)
    }

    @Test
    fun deriveTodoTitleFromMessageStripsMarkdownAndCapsAt80Chars() {
        val md = "\n\n### **Fix `StreamJsonManager` race condition** when draining queued prompts in Wave 2 implementation\nMore details below."
        val title = TodoAiParsers.deriveTodoTitleFromMessage(md)
        assertTrue(title.length <= 80)
        assertTrue(title.startsWith("Fix StreamJsonManager race condition"))
        assertTrue(title.endsWith("..."))
    }

    @Test
    fun deriveTodoTitleFromMessageHandlesEmptyContent() {
        assertEquals("Follow-up task", TodoAiParsers.deriveTodoTitleFromMessage("   \n```kotlin\n"))
    }

    @Test
    fun formatTodoExecutionPromptIncludesUncheckedSubtasksOnly() {
        val item = TodoItem(
            id = "t1",
            title = "Ship Wave 2",
            notes = "Check all screens",
            workspacePath = "/data/project",
            subtasks = listOf(
                TodoSubtask(id = "s1", title = "Already done", isDone = true),
                TodoSubtask(id = "s2", title = "Run unit tests", isDone = false)
            )
        )
        val prompt = TodoAiParsers.formatTodoExecutionPrompt(item)
        assertTrue(prompt.contains("Execute this task: Ship Wave 2"))
        assertTrue(prompt.contains("Workspace: /data/project"))
        assertTrue(prompt.contains("Notes:\nCheck all screens"))
        assertTrue(prompt.contains("- [ ] Run unit tests"))
        assertTrue(!prompt.contains("Already done"))
    }
}
