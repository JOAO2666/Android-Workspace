package com.androidworkspace.ui.theme

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {

    @Test
    fun appThemePalette_hasExactlyFiveDistinctPalePresets() {
        val palettes = AppThemePalette.entries
        assertEquals(5, palettes.size)
        assertEquals(5, palettes.map { it.id }.distinct().size)
        palettes.forEach { palette ->
            assertTrue(palette.lightScheme.background.luminance() > 0.9f)
            assertTrue(palette.darkScheme.background.luminance() < 0.05f)
            assertTrue(palette.lightScheme.primary.luminance() < palette.lightScheme.onPrimary.luminance())
            assertTrue(palette.darkScheme.primary.luminance() > palette.darkScheme.onPrimary.luminance())
        }
    }

    @Test
    fun fromId_fallsBackToPaleMistForUnknownIds() {
        assertEquals(AppThemePalette.PALE_MIST, AppThemePalette.fromId(null))
        assertEquals(AppThemePalette.PALE_MIST, AppThemePalette.fromId("unknown_theme"))
        assertEquals(AppThemePalette.PALE_SAGE, AppThemePalette.fromId("pale_sage"))
        assertEquals(AppThemePalette.PALE_LAVENDER, AppThemePalette.fromId("pale_lavender"))
        assertEquals(AppThemePalette.PALE_ROSE, AppThemePalette.fromId("pale_rose"))
        assertEquals(AppThemePalette.PALE_SAND, AppThemePalette.fromId("pale_sand"))
    }
}
