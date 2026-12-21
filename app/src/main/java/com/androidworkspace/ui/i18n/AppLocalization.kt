package com.androidworkspace.ui.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.androidworkspace.service.AppSettings
import java.util.Locale

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    PT_BR("pt-BR"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            val normalized = code?.trim()?.lowercase(Locale.ROOT) ?: return SYSTEM
            return when {
                normalized == "pt-br" || normalized == "pt_br" || normalized == "pt" -> PT_BR
                normalized == "en" || normalized.startsWith("en-") || normalized.startsWith("en_") -> EN
                else -> SYSTEM
            }
        }
    }
}

object AppLocalization {
    fun resolve(code: String?, systemLocale: Locale = Locale.getDefault()): AppLanguage {
        return when (AppLanguage.fromCode(code)) {
            AppLanguage.PT_BR -> AppLanguage.PT_BR
            AppLanguage.EN -> AppLanguage.EN
            AppLanguage.SYSTEM -> {
                if (systemLocale.language.equals("pt", ignoreCase = true)) {
                    AppLanguage.PT_BR
                } else {
                    AppLanguage.EN
                }
            }
        }
    }

    fun isPortuguese(context: Context): Boolean {
        val code = runCatching { AppSettings.getInstance(context).appLanguage.value }.getOrDefault("system")
        return resolve(code) == AppLanguage.PT_BR
    }

    fun effectiveLocale(context: Context): Locale {
        val code = runCatching { AppSettings.getInstance(context).appLanguage.value }.getOrDefault("system")
        return when (AppLanguage.fromCode(code)) {
            AppLanguage.PT_BR -> Locale("pt", "BR")
            AppLanguage.EN -> Locale.US
            AppLanguage.SYSTEM -> Locale.getDefault()
        }
    }

    fun tr(context: Context, en: String, pt: String): String {
        return if (isPortuguese(context)) pt else en
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.EN }

@Composable
fun isPtBr(): Boolean = LocalAppLanguage.current == AppLanguage.PT_BR

@Composable
fun t(en: String, pt: String): String = if (LocalAppLanguage.current == AppLanguage.PT_BR) pt else en
