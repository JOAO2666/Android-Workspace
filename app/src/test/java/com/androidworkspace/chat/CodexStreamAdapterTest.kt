package com.androidworkspace.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodexStreamAdapterTest {

    @Test
    fun testBuildExecArgs_newAndResume() {
        val newArgs = CodexStreamAdapter.buildExecArgs("fix bug", threadId = null, model = "o3")
        assertEquals(
            listOf(
                "/usr/local/bin/codex",
                "exec",
                "--json",
                "--dangerously-bypass-approvals-and-sandbox",
                "--skip-git-repo-check",
                "--model",
                "o3",
                "--",
                "fix bug"
            ),
            newArgs
        )

        val resumeArgs = CodexStreamAdapter.buildExecArgs("-continue", threadId = "0199a213", model = "")
        assertEquals(
            listOf(
                "/usr/local/bin/codex",
                "exec",
                "--json",
                "--dangerously-bypass-approvals-and-sandbox",
                "--skip-git-repo-check",
                "resume",
                "0199a213",
                "--",
                "-continue"
            ),
            resumeArgs
        )
    }

    @Test
    fun testParseEventLine_handlesThreadMessageToolUsageAndErrors() {
        assertNull(CodexStreamAdapter.parseEventLine(""))
        assertNull(CodexStreamAdapter.parseEventLine("non-json log line"))

        val threadEvt = CodexStreamAdapter.parseEventLine(
            """{"type":"thread.started","thread_id":"thr_123"}"""
        ) as CodexStreamEvent.ThreadStarted
        assertEquals("thr_123", threadEvt.threadId)

        val msgEvt = CodexStreamAdapter.parseEventLine(
            """{"type":"item.completed","item":{"id":"item_1","type":"agent_message","text":"All done"}}"""
        ) as CodexStreamEvent.Text
        assertEquals("All done", msgEvt.text)

        val cmdEvt = CodexStreamAdapter.parseEventLine(
            """{"type":"item.completed","item":{"id":"item_2","type":"command_execution","command":"ls","aggregated_output":"a.txt","exit_code":0}}"""
        ) as CodexStreamEvent.ToolUse
        assertEquals("shell", cmdEvt.toolName)
        assertEquals(0, cmdEvt.exitCode)

        val completedEvt = CodexStreamAdapter.parseEventLine(
            """{"type":"turn.completed","usage":{"input_tokens":100,"cached_input_tokens":40,"output_tokens":25}}"""
        ) as CodexStreamEvent.TurnCompleted
        assertNotNull(completedEvt.usage)
        assertEquals(100, completedEvt.usage!!.inputTokens)
        assertEquals(25, completedEvt.usage!!.outputTokens)
        assertEquals(125, completedEvt.usage!!.totalTokens)

        val failedEvt = CodexStreamAdapter.parseEventLine(
            """{"type":"turn.failed","error":{"message":"rate limit"}}"""
        ) as CodexStreamEvent.Error
        assertTrue(failedEvt.message.contains("rate limit"))

        val deltaEvt = CodexStreamAdapter.parseEventLine(
            """{"type":"item.updated","item":{"id":"item_3","type":"agent_message","text":"Partial..."}}"""
        ) as CodexStreamEvent.Text
        assertEquals("Partial...", deltaEvt.text)
    }

    @Test
    fun testClassifyCodexFailure_freeChatGptPlan() {
        val msg = CodexStreamAdapter.classifyCodexFailure(
            rawError = "HTTP 403 usage limit reached",
            isFreeChatGptAccount = true
        )
        assertTrue(msg.contains("ChatGPT Free"))
        assertTrue(msg.contains("OpenCode"))

        val paidMsg = CodexStreamAdapter.classifyCodexFailure(
            rawError = "invalid_api_key",
            isFreeChatGptAccount = false
        )
        assertTrue(paidMsg.contains("Invalid OpenAI API key"))
    }
}
