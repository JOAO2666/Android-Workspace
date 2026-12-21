package com.androidworkspace.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLocalizationTest {

    @Test
    fun testResolveExplicitPtBrAndEnglish() {
        assertEquals(AppLanguage.PT_BR, AppLocalization.resolve("pt-BR", Locale.US))
        assertEquals(AppLanguage.PT_BR, AppLocalization.resolve("pt_BR", Locale.US))
        assertEquals(AppLanguage.PT_BR, AppLocalization.resolve("pt", Locale.US))
        assertEquals(AppLanguage.EN, AppLocalization.resolve("en", Locale("pt", "BR")))
        assertEquals(AppLanguage.EN, AppLocalization.resolve("en-US", Locale("pt", "BR")))
    }

    @Test
    fun testResolveSystemLocale() {
        assertEquals(AppLanguage.PT_BR, AppLocalization.resolve("system", Locale("pt", "BR")))
        assertEquals(AppLanguage.PT_BR, AppLocalization.resolve("system", Locale("pt", "PT")))
        assertEquals(AppLanguage.EN, AppLocalization.resolve("system", Locale.US))
        assertEquals(AppLanguage.EN, AppLocalization.resolve("system", Locale.FRENCH))
    }

    @Test
    fun testResolveNullOrUnknownFallsBackToSystem() {
        assertEquals(AppLanguage.PT_BR, AppLocalization.resolve(null, Locale("pt", "BR")))
        assertEquals(AppLanguage.EN, AppLocalization.resolve("unknown", Locale.US))
    }
}
