package com.nyyrox.aniverse.util

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat
import java.util.Locale

data class AppLanguageOption(
    val code: String,
    val nativeName: String,
    val englishName: String,
)

/**
 * Manages locally bundled in-app languages without external downloads.
 */
object ZenkaiLocaleManager {
    private const val PREFS_NAME = "aniverse_storage"
    private const val KEY_APP_LANG = "app_language"

    val supportedLanguages = listOf(
        AppLanguageOption("en", "English", "English"),
        AppLanguageOption("hi", "हिन्दी", "Hindi"),
        AppLanguageOption("ja", "日本語", "Japanese"),
        AppLanguageOption("es", "Español", "Spanish"),
        AppLanguageOption("ar", "العربية", "Arabic"),
        AppLanguageOption("fr", "Français", "French"),
        AppLanguageOption("pt", "Português", "Portuguese"),
        AppLanguageOption("id", "Bahasa Indonesia", "Indonesian"),
    )

    var currentLanguageCode by mutableStateOf("en")
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_APP_LANG, "en")?.takeIf { code ->
            supportedLanguages.any { it.code == code }
        } ?: "en"
        currentLanguageCode = saved
        applyLocaleResources(context, saved)
    }

    fun setLanguage(context: Context, code: String) {
        val valid = supportedLanguages.firstOrNull { it.code == code }?.code ?: "en"
        currentLanguageCode = valid
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANG, valid)
            .apply()
        applyLocaleResources(context, valid)
        runCatching {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(valid))
        }
    }

    @Suppress("DEPRECATION")
    fun applyLocaleResources(context: Context, code: String = currentLanguageCode) {
        val locale = Locale.forLanguageTag(code)
        Locale.setDefault(locale)
        val res = context.resources
        val config = Configuration(res.configuration)
        config.setLocale(locale)
        res.updateConfiguration(config, res.displayMetrics)
    }
}
