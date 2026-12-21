package com.androidworkspace.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptInstructionFormatterTest {

    @Test
    fun wrapsNormalAndPhotoPromptsWhenEnabled() {
        val prompt = "Resolva essa lista\n![Attached Image](/tmp/foto1.jpg)"
        val wrapped = PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
            prompt = prompt,
            enabled = true,
            instructions = PromptInstructionFormatter.DEFAULT_STUDENT_RESPONSE_INSTRUCTIONS
        )
        assertTrue(wrapped.startsWith(PromptInstructionFormatter.CUSTOM_INSTRUCTIONS_MARKER))
        assertTrue(wrapped.contains("1. Identificação das questões"))
        assertTrue(wrapped.contains("Resposta final destacada"))
        assertTrue(wrapped.endsWith("[Mensagem do usuário]\n$prompt"))
    }

    @Test
    fun leavesPromptUnchangedWhenDisabledOrBlankInstructions() {
        val prompt = "Quanto é 2 + 2?"
        assertEquals(
            prompt,
            PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
                prompt = prompt,
                enabled = false,
                instructions = "Seja direto"
            )
        )
        assertEquals(
            prompt,
            PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
                prompt = prompt,
                enabled = true,
                instructions = "   \n  "
            )
        )
        assertEquals(
            "   ",
            PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
                prompt = "   ",
                enabled = true,
                instructions = "Seja direto"
            )
        )
    }

    @Test
    fun leavesSlashCommandsUnchanged() {
        val cmd = "/swarm status"
        assertEquals(
            cmd,
            PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
                prompt = cmd,
                enabled = true,
                instructions = PromptInstructionFormatter.DEFAULT_STUDENT_RESPONSE_INSTRUCTIONS
            )
        )
        val spacedCmd = "  /help"
        assertEquals(
            spacedCmd,
            PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
                prompt = spacedCmd,
                enabled = true,
                instructions = PromptInstructionFormatter.DEFAULT_STUDENT_RESPONSE_INSTRUCTIONS
            )
        )
    }

    @Test
    fun isIdempotentAgainstDoubleWrapping() {
        val prompt = "Calcule a derivada de x^2"
        val once = PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
            prompt = prompt,
            enabled = true,
            instructions = "Mostre todos os passos"
        )
        val twice = PromptInstructionFormatter.applyCustomInstructionsToWirePrompt(
            prompt = once,
            enabled = true,
            instructions = "Mostre todos os passos"
        )
        assertEquals(once, twice)
    }
}
