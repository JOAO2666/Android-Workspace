package com.androidworkspace.runtime

import com.androidworkspace.ui.settings.isValidEcosystemName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MarketplacePluginCatalogTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testCatalogContainsCoreWorkspaceDevAndPartnerPlugins() {
        val ids = MarketplacePluginCatalog.entries.map { it.id }
        assertEquals("Catalog plugin IDs must be unique", ids.size, ids.toSet().size)

        listOf("gdrive", "gdocs", "gsheets", "gslides", "gcalendar", "gmail").forEach { id ->
            val entry = MarketplacePluginCatalog.findById(id)
            assertNotNull("Missing Workspace plugin $id", entry)
            assertEquals(MarketplaceCategory.GOOGLE_WORKSPACE, entry!!.category)
            assertEquals(PluginAuthMode.AGY_PLUGIN_OAUTH, entry.authMode)
            assertTrue(entry.requiresAuth)
        }

        val github = MarketplacePluginCatalog.findById("github")
        assertNotNull(github)
        assertEquals(PluginAuthMode.GITHUB_DEVICE_FLOW, github!!.authMode)

        listOf("firebase", "google-cloud-developer", "gemini-api").forEach { id ->
            assertNotNull("Missing Google Dev plugin $id", MarketplacePluginCatalog.findById(id))
        }

        listOf("canva", "vercel-plugin", "figma", "notion", "linear", "stripe", "supabase").forEach { id ->
            val entry = MarketplacePluginCatalog.findById(id)
            assertNotNull("Missing Partner plugin $id", entry)
            assertEquals(MarketplaceCategory.PARTNERS, entry!!.category)
            assertEquals(PluginAuthMode.AGY_MCP_OAUTH, entry.authMode)
        }

        MarketplacePluginCatalog.entries.forEach { entry ->
            assertTrue(
                "installTarget must be valid CLI arg: ${entry.installTarget}",
                isValidEcosystemName(entry.installTarget)
            )
            assertTrue(entry.displayName.isNotBlank())
            assertTrue(entry.descriptionEn.isNotBlank())
            assertTrue(entry.descriptionPt.isNotBlank())
        }
    }

    @Test
    fun testFilterByCategoryAndSearchInEnAndPt() {
        val workspaceOnly = MarketplacePluginCatalog.filter("", MarketplaceCategory.GOOGLE_WORKSPACE)
        assertEquals(6, workspaceOnly.size)

        val ptSearch = MarketplacePluginCatalog.filter("planilhas", MarketplaceCategory.ALL)
        assertTrue(ptSearch.any { it.id == "gsheets" })

        val enSearch = MarketplacePluginCatalog.filter("spreadsheets", MarketplaceCategory.GOOGLE_WORKSPACE)
        assertTrue(enSearch.any { it.id == "gsheets" })

        val partnerSearch = MarketplacePluginCatalog.filter("canva", MarketplaceCategory.PARTNERS)
        assertEquals(listOf("canva"), partnerSearch.map { it.id })

        val emptySearch = MarketplacePluginCatalog.filter("nonexistent-xyz-999", MarketplaceCategory.ALL)
        assertTrue(emptySearch.isEmpty())
    }

    @Test
    fun testDetectConnectedPlugins_readsDiskStoresSafely() {
        val homeDir = tempFolder.newFolder("home")
        val initial = MarketplacePluginCatalog.detectConnectedPlugins(homeDir, setOf("gdrive", "github", "canva"))
        assertTrue(initial.isEmpty())

        // GitHub hosts.yml
        val ghHosts = File(homeDir, ".config/gh/hosts.yml")
        ghHosts.parentFile!!.mkdirs()
        ghHosts.writeText("github.com:\n  oauth_token: gho_fake\n  user: joao\n")

        // MCP OAuth tokens file for Canva
        val mcpTokens = File(homeDir, ".gemini/antigravity/mcp_oauth_tokens.json")
        mcpTokens.parentFile!!.mkdirs()
        mcpTokens.writeText("""{"canva_canva": {"access_token": "tok_123"}}""")

        // Workspace plugin_data credential file for gdrive
        val gdriveCred = File(homeDir, ".gemini/antigravity/plugin_data/gdrive/token.json")
        gdriveCred.parentFile!!.mkdirs()
        gdriveCred.writeText("""{"refresh_token": "ref_123"}""")

        // Empty file should NOT mark gdocs connected
        val emptyGdocs = File(homeDir, ".gemini/antigravity/plugin_data/gdocs/token.json")
        emptyGdocs.parentFile!!.mkdirs()
        emptyGdocs.writeText("")

        val connected = MarketplacePluginCatalog.detectConnectedPlugins(
            homeDir,
            setOf("github", "canva", "gdrive", "gdocs", "vercel-plugin")
        )
        assertTrue(connected["github"] == true)
        assertTrue(connected["canva"] == true)
        assertTrue(connected["gdrive"] == true)
        assertFalse(connected["gdocs"] == true)
        assertFalse(connected["vercel-plugin"] == true)
    }
}
