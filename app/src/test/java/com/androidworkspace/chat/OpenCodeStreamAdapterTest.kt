package com.androidworkspace.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenCodeStreamAdapterTest {

    @Test
    fun testBuildRunArgs_defaultAndWithSessionAndModel() {
        val basic = OpenCodeStreamAdapter.buildRunArgs(
            prompt = "--help me check",
            sessionId = null,
            model = ""
        )
        assertEquals(
            listOf("/usr/local/bin/opencode", "run", "--format", "json", "--auto", "--", "--help me check"),
            basic
        )

        val full = OpenCodeStreamAdapter.buildRunArgs(
            prompt = "Fix bug",
            sessionId = "ses_abc123",
            model = "anthropic/claude-sonnet-4-5"
        )
        assertEquals(
            listOf(
                "/usr/local/bin/opencode",
                "run",
                "--format", "json",
                "--auto",
                "--session", "ses_abc123",
                "--model", "anthropic/claude-sonnet-4-5",
                "--",
                "Fix bug"
            ),
            full
        )
    }

    @Test
    fun testParseOpenCodeEvent_stepStart() {
        val line = """{"type":"step_start","timestamp":1733840000000,"sessionID":"ses_12345","part":{"id":"prt_1","type":"step-start"}}"""
        val event = OpenCodeStreamAdapter.parseOpenCodeEvent(line) as? OpenCodeStreamEvent.StepStart
        assertNotNull(event)
        assertEquals("ses_12345", event?.sessionId)
        assertEquals("prt_1", event?.partId)
    }

    @Test
    fun testParseOpenCodeEvent_textAndReasoning() {
        val textLine = """{"type":"text","sessionID":"ses_1","part":{"id":"prt_t1","type":"text","text":"Hello world"}}"""
        val textEvent = OpenCodeStreamAdapter.parseOpenCodeEvent(textLine) as? OpenCodeStreamEvent.Text
        assertNotNull(textEvent)
        assertEquals("ses_1", textEvent?.sessionId)
        assertEquals("prt_t1", textEvent?.partId)
        assertEquals("Hello world", textEvent?.text)
        assertFalse(textEvent?.isDelta ?: true)

        val deltaLine = """{"type":"text","sessionID":"ses_1","part":{"id":"prt_t1","delta":" more"}}"""
        val deltaEvent = OpenCodeStreamAdapter.parseOpenCodeEvent(deltaLine) as? OpenCodeStreamEvent.Text
        assertNotNull(deltaEvent)
        assertEquals(" more", deltaEvent?.text)
        assertTrue(deltaEvent?.isDelta ?: false)

        val reasoningLine = """{"type":"reasoning","sessionID":"ses_1","part":{"id":"prt_r1","text":"Analyzing files..."}}"""
        val reasoningEvent = OpenCodeStreamAdapter.parseOpenCodeEvent(reasoningLine) as? OpenCodeStreamEvent.Reasoning
        assertNotNull(reasoningEvent)
        assertEquals("Analyzing files...", reasoningEvent?.text)
    }

    @Test
    fun testParseOpenCodeEvent_toolUseRunningCompletedAndError() {
        val runningLine = """{"type":"tool_use","sessionID":"ses_1","part":{"callID":"call_1","tool":"bash","state":{"status":"running","input":{"command":"ls -la"}}}}"""
        val running = OpenCodeStreamAdapter.parseOpenCodeEvent(runningLine) as? OpenCodeStreamEvent.ToolUse
        assertNotNull(running)
        assertEquals("call_1", running?.callId)
        assertEquals("bash", running?.toolName)
        assertEquals("running", running?.status)
        assertTrue(running?.inputJson?.contains("ls -la") == true)

        val completedLine = """{"type":"tool-use","sessionID":"ses_1","part":{"callID":"call_1","tool":"bash","state":{"status":"completed","input":{"command":"ls -la"},"output":"README.md","metadata":{"exitCode":0},"time":{"start":1000,"end":2500}}}}"""
        val completed = OpenCodeStreamAdapter.parseOpenCodeEvent(completedLine) as? OpenCodeStreamEvent.ToolUse
        assertNotNull(completed)
        assertEquals("completed", completed?.status)
        assertEquals("README.md", completed?.output)
        assertEquals(0, completed?.exitCode)
        assertEquals(1.5, completed?.durationSeconds ?: 0.0, 0.001)

        val errorLine = """{"type":"tool_use","sessionID":"ses_1","part":{"callID":"call_2","tool":"bash","state":{"status":"error","input":{"command":"false"},"error":"Command failed","metadata":{"exitCode":1}}}}"""
        val errored = OpenCodeStreamAdapter.parseOpenCodeEvent(errorLine) as? OpenCodeStreamEvent.ToolUse
        assertNotNull(errored)
        assertEquals("error", errored?.status)
        assertEquals("Command failed", errored?.error)
        assertEquals(1, errored?.exitCode)
    }

    @Test
    fun testParseOpenCodeEvent_stepFinishTokens() {
        val line = """{"type":"step_finish","sessionID":"ses_1","part":{"reason":"stop","cost":0.0042,"tokens":{"input":120,"output":45,"reasoning":15,"cache":{"read":30,"write":0}}}}"""
        val finish = OpenCodeStreamAdapter.parseOpenCodeEvent(line) as? OpenCodeStreamEvent.StepFinish
        assertNotNull(finish)
        assertEquals("stop", finish?.reason)
        assertEquals(0.0042, finish?.cost ?: 0.0, 0.0001)
        assertEquals(120, finish?.usage?.inputTokens)
        assertEquals(45, finish?.usage?.outputTokens)
        assertEquals(15, finish?.usage?.thinkingTokens)
        assertEquals(180, finish?.usage?.totalTokens)

        val lineWithExplicitTotal = """{"type":"step_finish","sessionID":"ses_1","part":{"reason":"tool-calls","tokens":{"input":100,"output":20,"reasoning":0,"total":150}}}"""
        val finishExplicit = OpenCodeStreamAdapter.parseOpenCodeEvent(lineWithExplicitTotal) as? OpenCodeStreamEvent.StepFinish
        assertEquals(150, finishExplicit?.usage?.totalTokens)
    }

    @Test
    fun testParseOpenCodeEvent_errorAndInvalidLines() {
        val nestedError = """{"type":"error","sessionID":"ses_1","error":{"name":"APIError","data":{"message":"Invalid API key","statusCode":401}}}"""
        val ev1 = OpenCodeStreamAdapter.parseOpenCodeEvent(nestedError) as? OpenCodeStreamEvent.Error
        assertNotNull(ev1)
        assertEquals("Invalid API key", ev1?.message)

        val stringError = """{"type":"error","error":"Provider rate limited"}"""
        val ev2 = OpenCodeStreamAdapter.parseOpenCodeEvent(stringError) as? OpenCodeStreamEvent.Error
        assertNotNull(ev2)
        assertEquals("Provider rate limited", ev2?.message)

        assertNull(OpenCodeStreamAdapter.parseOpenCodeEvent(""))
        assertNull(OpenCodeStreamAdapter.parseOpenCodeEvent("   "))
        assertNull(OpenCodeStreamAdapter.parseOpenCodeEvent("not json"))
        assertNull(OpenCodeStreamAdapter.parseOpenCodeEvent("""{"type":"unknown_event"}"""))
    }

    @Test
    fun testParseOpenCodeEvent_jsonNullFieldsDoNotProduceLiteralNull() {
        val toolLine = """{"type":"tool_use","sessionID":null,"part":{"callID":"call_null","tool":"bash","state":{"status":"completed","input":{"command":"pwd"},"output":null,"error":null,"metadata":{"exitCode":0}}}}"""
        val toolEvent = OpenCodeStreamAdapter.parseOpenCodeEvent(toolLine) as? OpenCodeStreamEvent.ToolUse
        assertNotNull(toolEvent)
        assertNull(toolEvent?.sessionId)
        assertEquals("completed", toolEvent?.status)
        assertEquals("", toolEvent?.output)
        assertEquals("", toolEvent?.error)
        assertEquals(0, toolEvent?.exitCode)

        val textWithNullDelta = """{"type":"text","sessionID":"ses_1","part":{"id":"prt_1","delta":null,"text":"Actual text"}}"""
        val textEvent = OpenCodeStreamAdapter.parseOpenCodeEvent(textWithNullDelta) as? OpenCodeStreamEvent.Text
        assertNotNull(textEvent)
        assertFalse(textEvent?.isDelta ?: true)
        assertEquals("Actual text", textEvent?.text)

        val textAllNull = """{"type":"text","sessionID":"ses_1","part":{"id":"prt_1","delta":null,"text":null}}"""
        assertNull(OpenCodeStreamAdapter.parseOpenCodeEvent(textAllNull))

        val reasoningNullDelta = """{"type":"reasoning","sessionID":"ses_1","part":{"id":"prt_r","delta":null,"text":null,"thinking":"Plan step"}}"""
        val reasoningEvent = OpenCodeStreamAdapter.parseOpenCodeEvent(reasoningNullDelta) as? OpenCodeStreamEvent.Reasoning
        assertNotNull(reasoningEvent)
        assertFalse(reasoningEvent?.isDelta ?: true)
        assertEquals("Plan step", reasoningEvent?.text)

        val errorWithNullError = """{"type":"error","error":null,"message":"Real failure"}"""
        val errorEvent = OpenCodeStreamAdapter.parseOpenCodeEvent(errorWithNullError) as? OpenCodeStreamEvent.Error
        assertNotNull(errorEvent)
        assertEquals("Real failure", errorEvent?.message)
    }

    @Test
    fun testResolvePartDelta_cumulativeIncrementalShorterFinalAndNullPartId() {
        val seen = HashMap<String, String>()

        // Cumulative snapshots
        assertEquals("Hello", OpenCodeStreamAdapter.resolvePartDelta("prt_1", "Hello", isDelta = false, seen))
        assertEquals(" world", OpenCodeStreamAdapter.resolvePartDelta("prt_1", "Hello world", isDelta = false, seen))
        assertEquals("", OpenCodeStreamAdapter.resolvePartDelta("prt_1", "Hello world", isDelta = false, seen))

        // Shorter final snapshot must not duplicate or truncate already emitted text
        assertEquals("", OpenCodeStreamAdapter.resolvePartDelta("prt_1", "Hello", isDelta = false, seen))
        assertEquals("Hello world", seen["prt_1"])

        // Incremental deltas followed by cumulative snapshot
        assertEquals("First ", OpenCodeStreamAdapter.resolvePartDelta("prt_2", "First ", isDelta = true, seen))
        assertEquals("second", OpenCodeStreamAdapter.resolvePartDelta("prt_2", "second", isDelta = true, seen))
        assertEquals("!", OpenCodeStreamAdapter.resolvePartDelta("prt_2", "First second!", isDelta = false, seen))
        assertEquals("", OpenCodeStreamAdapter.resolvePartDelta("prt_2", "First", isDelta = false, seen))

        // Null partId passes incoming directly without tracking
        assertEquals("raw1", OpenCodeStreamAdapter.resolvePartDelta(null, "raw1", isDelta = false, seen))
        assertEquals("raw1", OpenCodeStreamAdapter.resolvePartDelta(null, "raw1", isDelta = false, seen))
        assertEquals("", OpenCodeStreamAdapter.resolvePartDelta(null, "", isDelta = false, seen))
    }
}
