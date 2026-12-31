package com.nyyrox.aniverse.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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

    private fun resolveInitialLanguage(prefs: android.content.SharedPreferences): String {
        val saved = prefs.getString(KEY_APP_LANG, null)?.takeIf { code ->
            supportedLanguages.any { it.code == code }
        }
        if (saved != null) return saved
        val sysLang = Locale.getDefault().language.lowercase(Locale.ROOT)
        return supportedLanguages.firstOrNull { it.code == sysLang }?.code ?: "en"
    }

    fun wrapContext(base: Context): Context {
        val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = resolveInitialLanguage(prefs)
        currentLanguageCode = saved
        val locale = Locale.forLanguageTag(saved)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = resolveInitialLanguage(prefs)
        currentLanguageCode = saved
        applyLocaleResources(context, saved)
    }

    fun setLanguage(context: Context, code: String) {
        val valid = supportedLanguages.firstOrNull { it.code == code }?.code ?: "en"
        val changed = currentLanguageCode != valid
        currentLanguageCode = valid
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANG, valid)
            .commit()
        applyLocaleResources(context, valid)
        runCatching {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(valid))
        }
        if (changed) {
            findActivity(context)?.recreate()
        }
    }

    private fun findActivity(context: Context): Activity? {
        var ctx: Context? = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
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
