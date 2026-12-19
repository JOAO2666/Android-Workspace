package com.androidworkspace.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenCodeModelRepositoryTest {

    @Test
    fun testParseModelsDevJson_filtersDeprecatedAndDetectsFreeModels() {
        val json = """
            {
              "opencode": {
                "models": {
                  "minimax-m2.1-free": {
                    "name": "MiniMax-M2.1 Free",
                    "status": "deprecated",
                    "cost": { "input": 0, "output": 0, "cache_read": 0 }
                  },
                  "claude-haiku-4-5": {
                    "name": "Claude Haiku 4.5",
                    "cost": { "input": 1, "output": 5 }
                  },
                  "subq-savant-1.4-free": {
                    "name": "SubQ Savant 1.4 Free",
                    "status": "beta",
                    "cost": { "input": 0, "output": 0, "cache_read": 0 },
                    "limit": { "context": 128000 }
                  },
                  "muse-ember-1.1-free": {
                    "name": "Muse Ember 1.1 Free",
                    "cost": { "input": 0, "output": 0, "cache_read": 0 },
                    "reasoning": true,
                    "limit": { "context": 200000 }
                  }
                }
              }
            }
        """.trimIndent()

        val parsed = OpenCodeModelRepository.parseModelsDevJson(json)
        assertEquals(3, parsed.size)

        // Free active first, then free beta, then paid
        assertEquals("opencode/muse-ember-1.1-free", parsed[0].id)
        assertTrue(parsed[0].isFree)
        assertEquals("active", parsed[0].status)
        assertTrue(parsed[0].reasoning)
        assertEquals(200000, parsed[0].contextLimit)

        assertEquals("opencode/subq-savant-1.4-free", parsed[1].id)
        assertTrue(parsed[1].isFree)
        assertEquals("beta", parsed[1].status)

        assertEquals("opencode/claude-haiku-4-5", parsed[2].id)
        assertFalse(parsed[2].isFree)
    }

    @Test
    fun testParseModelsDevJson_handlesEmptyAndMalformed() {
        assertTrue(OpenCodeModelRepository.parseModelsDevJson("").isEmpty())
        assertTrue(OpenCodeModelRepository.parseModelsDevJson("{invalid").isEmpty())
        assertTrue(OpenCodeModelRepository.parseModelsDevJson("""{"other":{}}""").isEmpty())
    }
}
