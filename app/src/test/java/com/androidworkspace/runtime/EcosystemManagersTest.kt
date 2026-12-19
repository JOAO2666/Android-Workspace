package com.androidworkspace.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EcosystemManagersTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testOpenCodeMcpCrudPreservesExistingSettings() {
        val file = tempFolder.newFile("opencode.json")
        file.writeText(
            """
            {
              // Keep user model setting intact even with JSONC comments
              "model": "anthropic/claude-sonnet-4"
            }
            """.trimIndent()
        )

        McpConfigManager.addOpenCodeServer(
            file = file,
            name = "filesystem",
            transport = "stdio",
            commandOrUrl = "npx",
            extraArgs = listOf("-y", "@modelcontextprotocol/server-filesystem", "/root/workspace"),
            envOrHeaders = listOf("DEBUG" to "1")
        )
        McpConfigManager.addOpenCodeServer(
            file = file,
            name = "context7",
            transport = "http",
            commandOrUrl = "https://mcp.context7.com/mcp",
            extraArgs = emptyList(),
            envOrHeaders = listOf("Authorization" to "Bearer secret")
        )

        val listed = McpConfigManager.listOpenCodeServers(file)
        assertEquals(2, listed.size)
        val ctx = listed.first { it.name == "context7" }
        assertEquals("http", ctx.transport)
        assertEquals("https://mcp.context7.com/mcp", ctx.target)
        assertTrue(ctx.enabled)

        val fs = listed.first { it.name == "filesystem" }
        assertEquals("stdio", fs.transport)
        assertTrue(fs.target.contains("npx -y @modelcontextprotocol/server-filesystem"))

        McpConfigManager.toggleOpenCodeServer(file, "filesystem", false)
        assertFalse(McpConfigManager.listOpenCodeServers(file).first { it.name == "filesystem" }.enabled)

        McpConfigManager.removeOpenCodeServer(file, "filesystem")
        assertEquals(1, McpConfigManager.listOpenCodeServers(file).size)
        assertTrue(file.readText().contains("anthropic/claude-sonnet-4"))
    }

    @Test
    fun testCodexTomlMcpCrudPreservesOtherSections() {
        val file = tempFolder.newFile("config.toml")
        file.writeText(
            """
            model = "o3"

            [projects."/root/workspace"]
            trust_level = "trusted"
            """.trimIndent()
        )

        McpConfigManager.addCodexServer(
            file = file,
            name = "filesystem",
            transport = "stdio",
            commandOrUrl = "npx",
            extraArgs = listOf("-y", "@modelcontextprotocol/server-filesystem"),
            envOrHeaders = listOf("MY_VAR" to "val\"1")
        )
        McpConfigManager.addCodexServer(
            file = file,
            name = "remote.api",
            transport = "http",
            commandOrUrl = "https://example.com/mcp",
            extraArgs = emptyList(),
            envOrHeaders = listOf("X-Api-Key" to "abc123")
        )

        val listed = McpConfigManager.listCodexServers(file)
        assertEquals(2, listed.size)
        assertEquals("stdio", listed.first { it.name == "filesystem" }.transport)
        assertEquals("http", listed.first { it.name == "remote.api" }.transport)
        assertEquals("https://example.com/mcp", listed.first { it.name == "remote.api" }.target)

        McpConfigManager.toggleCodexServer(file, "filesystem", false)
        assertFalse(McpConfigManager.listCodexServers(file).first { it.name == "filesystem" }.enabled)

        McpConfigManager.removeCodexServer(file, "remote.api")
        val remaining = McpConfigManager.listCodexServers(file)
        assertEquals(1, remaining.size)
        val raw = file.readText()
        assertTrue(raw.contains("model = \"o3\""))
        assertTrue(raw.contains("[projects.\"/root/workspace\"]"))
    }

    @Test
    fun testPortableEcosystemBridgeMountsSkillsAndSyncsAgentsMd() {
        val homeDir = tempFolder.newFolder("home")
        val alpineDir = tempFolder.newFolder("alpine")
        File(alpineDir, "root").mkdirs()

        // Create a canonical global skill
        val skillMd = File(homeDir, ".agents/skills/my-skill/SKILL.md")
        skillMd.parentFile!!.mkdirs()
        skillMd.writeText("# My Skill")

        val mounts = PortableEcosystemBridge.prepareSkillBindMounts(homeDir, alpineDir)
        assertTrue(mounts.any { it.second == "/root/.agents/skills" })
        assertTrue(mounts.any { it.second == "/root/.config/opencode/skills" })

        // Sync global AGENTS.md across all engines
        val globalAgents = File(homeDir, ".agents/AGENTS.md")
        globalAgents.writeText("Always write concise Kotlin tests.")
        PortableEcosystemBridge.syncGlobalAgentsMd(homeDir, alpineDir)

        assertEquals("Always write concise Kotlin tests.", File(alpineDir, "root/.codex/AGENTS.md").readText())
        assertEquals("Always write concise Kotlin tests.", File(alpineDir, "root/.config/opencode/AGENTS.md").readText())

        // Removing canonical AGENTS.md removes managed synced copies cleanly
        globalAgents.delete()
        PortableEcosystemBridge.syncGlobalAgentsMd(homeDir, alpineDir)
        assertFalse(File(alpineDir, "root/.codex/AGENTS.md").exists())
        assertFalse(File(alpineDir, "root/.config/opencode/AGENTS.md").exists())
    }

    @Test
    fun testPortableEcosystemBridgeSyncsAlpineInstructionToCodexAndOpenCode() {
        val homeDir = tempFolder.newFolder("home_alpine")
        val alpineDir = tempFolder.newFolder("alpine_inst")
        File(alpineDir, "root").mkdirs()

        // 1. Without user AGENTS.md, Codex and OpenCode still receive Alpine apk add instruction
        PortableEcosystemBridge.syncGlobalAgentsMd(
            homeDir = homeDir,
            alpineDir = alpineDir,
            alpineInstruction = EnvironmentBootstrapper.ALPINE_ENVIRONMENT_BODY
        )
        val codexOnly = File(alpineDir, "root/.codex/AGENTS.md").readText()
        val openCodeOnly = File(alpineDir, "root/.config/opencode/AGENTS.md").readText()
        assertTrue(codexOnly.contains("Alpine Linux"))
        assertTrue(codexOnly.contains("apk add"))
        assertTrue(openCodeOnly.contains("Alpine Linux"))
        assertTrue(openCodeOnly.contains("apk add"))

        // 2. With user AGENTS.md, both user instructions and Alpine apk add rule are preserved
        val globalAgents = File(homeDir, ".agents/AGENTS.md")
        globalAgents.parentFile!!.mkdirs()
        globalAgents.writeText("Prefer concise answers.")
        PortableEcosystemBridge.syncGlobalAgentsMd(
            homeDir = homeDir,
            alpineDir = alpineDir,
            alpineInstruction = EnvironmentBootstrapper.ALPINE_ENVIRONMENT_BODY
        )
        val codexCombined = File(alpineDir, "root/.codex/AGENTS.md").readText()
        val openCodeCombined = File(alpineDir, "root/.config/opencode/AGENTS.md").readText()
        assertTrue(codexCombined.contains("Prefer concise answers."))
        assertTrue(codexCombined.contains("apk add"))
        assertTrue(openCodeCombined.contains("Prefer concise answers."))
        assertTrue(openCodeCombined.contains("apk add"))
    }
}
