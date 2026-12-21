package com.androidworkspace.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginAuthPtyManagerTest {

    @Test
    fun testExtractOAuthUrl_osc8Hyperlink() {
        val raw = "Open \u001b]8;;https://accounts.google.com/o/oauth2/v2/auth?client_id=123&state=abc\u0007this link\u001b]8;;\u0007 to sign in"
        val extracted = PluginAuthPtyManager.extractOAuthUrl(raw)
        assertEquals("https://accounts.google.com/o/oauth2/v2/auth?client_id=123&state=abc", extracted)
    }

    @Test
    fun testExtractOAuthUrl_wrappedGoogleOAuthUrl() {
        val wrapped = """
            Please authorize in your browser:
            https://accounts.google.com/o/oauth2/auth?client_id=123.apps.googleusercontent.com&
            redirect_uri=https://antigravity.google/oauth-callback&response_type=code&
            code_challenge=xyz&state=abc123
            Done.
        """.trimIndent()
        val extracted = PluginAuthPtyManager.extractOAuthUrl(wrapped)
        assertNotNull(extracted)
        assertTrue(extracted!!.startsWith("https://accounts.google.com/o/oauth2/auth?"))
        assertTrue(extracted.contains("state=abc123"))
        assertFalse(extracted.contains("\n"))
    }

    @Test
    fun testExtractOAuthUrl_partnerAndGithubDeviceAndIgnoresDocs() {
        val docsOnly = "Read https://antigravity.google/docs/plugins/ and https://github.com/cli/cli/releases/download/v2.103.3/gh.tar.gz"
        assertNull(PluginAuthPtyManager.extractOAuthUrl(docsOnly))

        val github = "Open https://github.com/login/device and enter code 1A2B-3C4D"
        assertEquals("https://github.com/login/device", PluginAuthPtyManager.extractOAuthUrl(github))

        val canva = "Visit https://www.canva.com/api/oauth/authorize?client_id=abc&response_type=code to connect"
        assertEquals("https://www.canva.com/api/oauth/authorize?client_id=abc&response_type=code", PluginAuthPtyManager.extractOAuthUrl(canva))
    }

    @Test
    fun testExtractDeviceCode() {
        val output = "! First copy your one-time code: AB12-CD34\nOpen this URL to continue in your web browser: https://github.com/login/device"
        assertEquals("AB12-CD34", PluginAuthPtyManager.extractDeviceCode(output))
        assertNull(PluginAuthPtyManager.extractDeviceCode("No device code here, just AUTO-SYNC"))
    }

    @Test
    fun testPrepareSubmittedCode_preservesFullCallbackUrlAndDecodesRaw() {
        val fullCallback = "https://antigravity.google/oauth-callback?code=4%2F0AX4Xf&state=xyz123"
        assertEquals(fullCallback, PluginAuthPtyManager.prepareSubmittedCode("  \"$fullCallback\"  "))

        val loopbackCallback = "http://127.0.0.1:41234/callback?code=abc123&state=s1"
        assertEquals(loopbackCallback, PluginAuthPtyManager.prepareSubmittedCode(loopbackCallback))
        assertTrue(PluginAuthPtyManager.isLoopbackCallbackUrl(loopbackCallback))
        assertFalse(PluginAuthPtyManager.isLoopbackCallbackUrl(fullCallback))

        assertEquals("4/0AX4Xf", PluginAuthPtyManager.prepareSubmittedCode("4%2F0AX4Xf"))
        assertEquals("", PluginAuthPtyManager.prepareSubmittedCode("   "))
    }

    @Test
    fun testFindMcpServerRowOffset() {
        val screen = """
            Configured
            > ✓ github-mcp [Authed]
              ✗ canva_canva [Auth Needed]
              ✗ vercel [Auth Needed]
            Keyboard: ↑/↓ Navigate  Enter Actions
        """.trimIndent()

        val canvaMatch = PluginAuthPtyManager.findMcpServerRowOffset(screen, listOf("canva", "canva_canva"))
        assertNotNull(canvaMatch)
        assertEquals(1, canvaMatch!!.offsetFromSelected)
        assertFalse(canvaMatch.isAlreadyAuthed)
        assertTrue(canvaMatch.needsAuth)

        val ghMatch = PluginAuthPtyManager.findMcpServerRowOffset(screen, listOf("github-mcp"))
        assertNotNull(ghMatch)
        assertEquals(0, ghMatch!!.offsetFromSelected)
        assertTrue(ghMatch.isAlreadyAuthed)
        assertFalse(ghMatch.needsAuth)

        assertNull(PluginAuthPtyManager.findMcpServerRowOffset(screen, listOf("notion")))
    }

    @Test
    fun testSanitizeForDisplay_redactsSecrets() {
        val raw = "GET ?code=4/secret&state=st123 Bearer abc.def ya29.a0AR gho_123456 github_pat_999"
        val sanitized = PluginAuthPtyManager.sanitizeForDisplay(raw)
        assertFalse(sanitized.contains("4/secret"))
        assertFalse(sanitized.contains("st123"))
        assertFalse(sanitized.contains("abc.def"))
        assertFalse(sanitized.contains("a0AR"))
        assertFalse(sanitized.contains("gho_123456"))
        assertFalse(sanitized.contains("github_pat_999"))
        assertTrue(sanitized.contains("[REDACTED]"))
    }

    @Test
    fun testIsAuthSuccessOutput() {
        assertTrue(PluginAuthPtyManager.isAuthSuccessOutput("OAuth: authenticated successfully as user@gmail.com"))
        assertTrue(PluginAuthPtyManager.isAuthSuccessOutput("✓ Logged in to github.com account JOAO2666"))
        assertFalse(PluginAuthPtyManager.isAuthSuccessOutput("Waiting for browser authorization..."))
    }
}
