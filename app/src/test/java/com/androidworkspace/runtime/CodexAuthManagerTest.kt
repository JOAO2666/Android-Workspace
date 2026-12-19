package com.androidworkspace.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.charset.StandardCharsets
import java.util.Base64

class CodexAuthManagerTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun testChatGptOAuthWithJsonNullApiKeyDoesNotLeakLiteralNullString() {
        val authFile = tempFolder.newFile("auth.json")
        val payloadJson = """{"https://api.openai.com/auth":{"chatgpt_plan_type":"free"}}"""
        val encodedPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payloadJson.toByteArray(StandardCharsets.UTF_8))
        val fakeJwt = "eyJhbGciOiJSUzI1NiJ9.$encodedPayload.sig"

        authFile.writeText(
            """
            {
              "auth_mode": "chatgpt",
              "OPENAI_API_KEY": null,
              "tokens": {
                "id_token": "$fakeJwt",
                "access_token": "$fakeJwt"
              }
            }
            """.trimIndent()
        )

        assertTrue(CodexAuthManager.hasCredentials(authFile))
        assertNull(CodexAuthManager.readApiKey(authFile))
        assertEquals("ChatGPT Free OAuth", CodexAuthManager.getMaskedPreview(authFile))
        assertTrue(CodexAuthManager.isFreeChatGptAccount(authFile))
    }

    @Test
    fun testEmptyOAuthAndJsonNullApiKeyIsNotCredentialed() {
        val authFile = tempFolder.newFile("auth_empty.json")
        authFile.writeText(
            """
            {
              "auth_mode": "chatgpt",
              "OPENAI_API_KEY": null,
              "tokens": {
                "access_token": null
              }
            }
            """.trimIndent()
        )

        assertFalse(CodexAuthManager.hasCredentials(authFile))
        assertNull(CodexAuthManager.readApiKey(authFile))
        assertNull(CodexAuthManager.getMaskedPreview(authFile))
    }

    @Test
    fun testApiKeyOverridesOAuthPreviewAndIsNotFreePlan() {
        val authFile = tempFolder.newFile("auth_api.json")
        val res = CodexAuthManager.saveApiKey(authFile, "sk-proj-1234567890abcdef")
        assertTrue(res.isSuccess)
        assertTrue(CodexAuthManager.hasCredentials(authFile))
        assertEquals("sk-proj-1234567890abcdef", CodexAuthManager.readApiKey(authFile))
        assertFalse(CodexAuthManager.isFreeChatGptAccount(authFile))
    }

    @Test
    fun testCliAuthPtyExtractionParsesDeviceUrlAndCode() {
        val esc = '\u001b'
        val bel = '\u0007'
        val rawTerminalOutput = """
            Welcome to Codex
            1. Open this link in your browser and sign in to your account
               ${esc}]8;;https://auth.openai.com/codex/device${bel}https://auth.openai.com/codex/device${esc}]8;;${bel}
            2. Enter this one-time code (expires in 15 minutes)
               ${esc}[1mW9K4-P7M2Q${esc}[0m
        """.trimIndent()
        val cleaned = CliAuthPtyManager.cleanAnsi(rawTerminalOutput)
        assertEquals("https://auth.openai.com/codex/device", CliAuthPtyManager.extractAuthUrl(rawTerminalOutput, cleaned))
        assertEquals("W9K4-P7M2Q", CliAuthPtyManager.extractDeviceCode(cleaned))
    }
}
