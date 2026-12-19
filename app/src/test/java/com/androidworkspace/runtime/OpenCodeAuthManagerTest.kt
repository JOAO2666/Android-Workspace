package com.androidworkspace.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OpenCodeAuthManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testNormalizeAndValidateProviderId() {
        assertEquals("anthropic", OpenCodeAuthManager.normalizeAndValidateProviderId("anthropic"))
        assertEquals("anthropic", OpenCodeAuthManager.normalizeAndValidateProviderId("  Anthropic  "))
        assertEquals("github-copilot", OpenCodeAuthManager.normalizeAndValidateProviderId("github-copilot"))
        assertEquals("custom_v2.dev", OpenCodeAuthManager.normalizeAndValidateProviderId("custom_v2.dev"))

        assertNull(OpenCodeAuthManager.normalizeAndValidateProviderId(""))
        assertNull(OpenCodeAuthManager.normalizeAndValidateProviderId("   "))
        assertNull(OpenCodeAuthManager.normalizeAndValidateProviderId("-leading-dash"))
        assertNull(OpenCodeAuthManager.normalizeAndValidateProviderId("../escape"))
        assertNull(OpenCodeAuthManager.normalizeAndValidateProviderId("bad/slash"))
        assertNull(OpenCodeAuthManager.normalizeAndValidateProviderId("has space"))
    }

    @Test
    fun testNormalizeAndValidateApiKey() {
        assertEquals("sk-ant-12345678", OpenCodeAuthManager.normalizeAndValidateApiKey("  sk-ant-12345678  "))
        assertNull(OpenCodeAuthManager.normalizeAndValidateApiKey(""))
        assertNull(OpenCodeAuthManager.normalizeAndValidateApiKey("short"))
        assertNull(OpenCodeAuthManager.normalizeAndValidateApiKey("sk-ant-1234\n5678"))
        assertNull(OpenCodeAuthManager.normalizeAndValidateApiKey("sk-ant-1234\r5678"))
        assertNull(OpenCodeAuthManager.normalizeAndValidateApiKey("sk-ant-1234\u00005678"))
        assertNull(OpenCodeAuthManager.normalizeAndValidateApiKey("x".repeat(513)))
    }

    @Test
    fun testMaskSecret() {
        assertEquals("••••••••", OpenCodeAuthManager.maskSecret("shortkey"))
        assertEquals("••••••••", OpenCodeAuthManager.maskSecret("1234567890"))
        assertEquals("sk-a•••••wxyz", OpenCodeAuthManager.maskSecret("sk-ant-1234567890wxyz"))
    }

    @Test
    fun testParseAuthJson_handlesApiOAuthLegacyAndMalformed() {
        assertTrue(OpenCodeAuthManager.parseAuthJson("").isEmpty())
        assertTrue(OpenCodeAuthManager.parseAuthJson("{not-valid-json").isEmpty())

        val json = """
            {
              "openai": {
                "type": "oauth",
                "access": "tok-1234567890abcd",
                "expires": 1000
              },
              "anthropic": {
                "type": "api",
                "key": "sk-ant-secret9999"
              },
              "legacy": "leg-1234567890tail"
            }
        """.trimIndent()

        val entries = OpenCodeAuthManager.parseAuthJson(json, nowMs = 2000L)
        assertEquals(3, entries.size)
        assertEquals("anthropic", entries[0].providerId)
        assertEquals("api", entries[0].type)
        assertEquals("sk-a•••••9999", entries[0].maskedPreview)
        assertFalse(entries[0].isExpired)

        assertEquals("legacy", entries[1].providerId)
        assertEquals("api", entries[1].type)
        assertEquals("leg-•••••tail", entries[1].maskedPreview)

        assertEquals("openai", entries[2].providerId)
        assertEquals("oauth", entries[2].type)
        assertTrue(entries[2].isExpired)
    }

    @Test
    fun testSaveApiKey_preservesExistingAndRemovesCleanly() {
        val authFile = File(tempFolder.root, "root/.local/share/opencode/auth.json")
        assertFalse(OpenCodeAuthManager.hasAnyCredentials(authFile))

        val res1 = OpenCodeAuthManager.saveApiKey(authFile, "anthropic", "sk-ant-111122223333")
        assertTrue(res1.isSuccess)
        assertTrue(authFile.exists())
        assertTrue(OpenCodeAuthManager.hasAnyCredentials(authFile))

        val res2 = OpenCodeAuthManager.saveApiKey(authFile, "OpenAI", "sk-proj-aaaabbbbcccc")
        assertTrue(res2.isSuccess)

        val entries = OpenCodeAuthManager.parseAuthFile(authFile)
        assertEquals(2, entries.size)
        assertEquals(listOf("anthropic", "openai"), entries.map { it.providerId })

        val removeRes = OpenCodeAuthManager.removeProvider(authFile, "anthropic")
        assertTrue(removeRes.isSuccess)
        val remaining = OpenCodeAuthManager.parseAuthFile(authFile)
        assertEquals(1, remaining.size)
        assertEquals("openai", remaining.first().providerId)

        val invalidRes = OpenCodeAuthManager.saveApiKey(authFile, "bad/provider", "sk-valid-12345678")
        assertTrue(invalidRes.isFailure)
        assertNotNull(invalidRes.exceptionOrNull())

        val clearRes = OpenCodeAuthManager.clearAll(authFile)
        assertTrue(clearRes.isSuccess)
        assertFalse(authFile.exists())
    }

    @Test
    fun testSaveApiKey_refusesToOverwriteCorruptedAuthJson() {
        val authFile = File(tempFolder.root, "root/.local/share/opencode/auth.json")
        authFile.parentFile!!.mkdirs()
        authFile.writeText("{corrupted-json")

        val saveRes = OpenCodeAuthManager.saveApiKey(authFile, "anthropic", "sk-ant-111122223333")
        assertTrue(saveRes.isFailure)
        assertEquals("{corrupted-json", authFile.readText())
    }

    @Test
    fun testRemoveProvider_handlesMixedCaseKey() {
        val authFile = File(tempFolder.root, "root/.local/share/opencode/auth.json")
        authFile.parentFile!!.mkdirs()
        authFile.writeText("""{"Anthropic":{"type":"api","key":"sk-ant-111122223333"}}""")

        val removeRes = OpenCodeAuthManager.removeProvider(authFile, "Anthropic")
        assertTrue(removeRes.isSuccess)
        assertTrue(OpenCodeAuthManager.parseAuthFile(authFile).isEmpty())
    }
}
