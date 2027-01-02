package com.zenkai.v2.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.zenkai.v2.security.ZenkaiKeystoreCrypto
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

data class PlayerPrefs(
    val preferredQuality: String = "",
    val preferredSubtitleLang: String = "English",
    val subtitleFontSizeSp: Float = 18f,
    val subtitleTextColor: Int = android.graphics.Color.WHITE,
    val subtitleEdgeType: Int = 1,
    val subtitleBgMode: Int = 1,
    val subtitleBottomPadding: Float = 0.08f,
    val aspectOption: String = "FIT",
    val gesturesEnabled: Boolean = true,
    val doubleTapSeek: Boolean = true,
    val swipeSeek: Boolean = true,
    val brightnessGesture: Boolean = true,
    val volumeGesture: Boolean = true,
    val longPress2x: Boolean = true
)

object AppPreferences {
    private const val PREFS = "zenkai_v2_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_LANG = "app_language"
    private const val KEY_CONTINUE_WATCHING = "continue_watching_v2"
    private const val KEY_LIBRARY = "library_watchlist_v2"
    private const val KEY_PREF_QUALITY = "pref_quality"
    private const val KEY_PREF_SUB_LANG = "pref_sub_lang"
    private const val KEY_SUB_FONT_SP = "sub_font_sp"
    private const val KEY_SUB_COLOR = "sub_color"
    private const val KEY_SUB_EDGE = "sub_edge"
    private const val KEY_SUB_BG = "sub_bg"
    private const val KEY_SUB_POS = "sub_pos"
    private const val KEY_ASPECT = "pref_aspect"
    private const val KEY_GESTURES = "gestures_enabled"
    private const val KEY_GESTURE_DTAP = "gesture_dtap"
    private const val KEY_GESTURE_SEEK = "gesture_seek"
    private const val KEY_GESTURE_BRIGHT = "gesture_bright"
    private const val KEY_GESTURE_VOL = "gesture_vol"
    private const val KEY_GESTURE_2X = "gesture_2x"

    private val json = Json { ignoreUnknownKeys = true }

    val supportedLanguages = listOf(
        AppLanguageOption("en", "English", "English"),
        AppLanguageOption("hi", "हिन्दी", "Hindi"),
        AppLanguageOption("ja", "日本語", "Japanese"),
        AppLanguageOption("es", "Español", "Spanish"),
        AppLanguageOption("ar", "العربية", "Arabic"),
        AppLanguageOption("fr", "Français", "French"),
        AppLanguageOption("pt", "Português", "Portuguese"),
        AppLanguageOption("id", "Bahasa Indonesia", "Indonesian")
    )

    fun getThemeMode(context: Context): ThemeMode {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME, ThemeMode.DARK.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.DARK.name) }
            .getOrDefault(ThemeMode.DARK)
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, mode.name)
            .apply()
    }

    fun getLanguageCode(context: Context): String {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANG, null)
        if (!saved.isNullOrBlank() && supportedLanguages.any { it.code == saved }) {
            return saved
        }
        val sys = Locale.getDefault().language.lowercase(Locale.ROOT)
        return supportedLanguages.firstOrNull { it.code == sys }?.code ?: "en"
    }

    fun setLanguage(context: Context, code: String) {
        val valid = supportedLanguages.firstOrNull { it.code == code }?.code ?: "en"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, valid)
            .apply()
        applyLocale(context, valid)
        
        context.findActivity()?.recreate()
    }

    fun wrapContext(base: Context): Context {
        val code = getLanguageCode(base)
        val locale = Locale.forLanguageTag(code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun applyLocale(context: Context, code: String = getLanguageCode(context)) {
        val locale = Locale.forLanguageTag(code)
        Locale.setDefault(locale)
        val res = context.resources
        val config = Configuration(res.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        @Suppress("DEPRECATION")
        res.updateConfiguration(config, res.displayMetrics)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun getPlayerPrefs(context: Context): PlayerPrefs {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PlayerPrefs(
            preferredQuality = p.getString(KEY_PREF_QUALITY, "").orEmpty(),
            preferredSubtitleLang = p.getString(KEY_PREF_SUB_LANG, "English") ?: "English",
            subtitleFontSizeSp = p.getFloat(KEY_SUB_FONT_SP, 18f),
            subtitleTextColor = p.getInt(KEY_SUB_COLOR, android.graphics.Color.WHITE),
            subtitleEdgeType = p.getInt(KEY_SUB_EDGE, 1),
            subtitleBgMode = p.getInt(KEY_SUB_BG, 1),
            subtitleBottomPadding = p.getFloat(KEY_SUB_POS, 0.08f),
            aspectOption = p.getString(KEY_ASPECT, "FIT") ?: "FIT",
            gesturesEnabled = p.getBoolean(KEY_GESTURES, true),
            doubleTapSeek = p.getBoolean(KEY_GESTURE_DTAP, true),
            swipeSeek = p.getBoolean(KEY_GESTURE_SEEK, true),
            brightnessGesture = p.getBoolean(KEY_GESTURE_BRIGHT, true),
            volumeGesture = p.getBoolean(KEY_GESTURE_VOL, true),
            longPress2x = p.getBoolean(KEY_GESTURE_2X, true)
        )
    }

    fun savePlayerPrefs(context: Context, prefs: PlayerPrefs) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PREF_QUALITY, prefs.preferredQuality)
            .putString(KEY_PREF_SUB_LANG, prefs.preferredSubtitleLang)
            .putFloat(KEY_SUB_FONT_SP, prefs.subtitleFontSizeSp)
            .putInt(KEY_SUB_COLOR, prefs.subtitleTextColor)
            .putInt(KEY_SUB_EDGE, prefs.subtitleEdgeType)
            .putInt(KEY_SUB_BG, prefs.subtitleBgMode)
            .putFloat(KEY_SUB_POS, prefs.subtitleBottomPadding)
            .putString(KEY_ASPECT, prefs.aspectOption)
            .putBoolean(KEY_GESTURES, prefs.gesturesEnabled)
            .putBoolean(KEY_GESTURE_DTAP, prefs.doubleTapSeek)
            .putBoolean(KEY_GESTURE_SEEK, prefs.swipeSeek)
            .putBoolean(KEY_GESTURE_BRIGHT, prefs.brightnessGesture)
            .putBoolean(KEY_GESTURE_VOL, prefs.volumeGesture)
            .putBoolean(KEY_GESTURE_2X, prefs.longPress2x)
            .apply()
    }

    fun getContinueWatching(context: Context): List<ContinueWatchingItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CONTINUE_WATCHING, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        val plain = ZenkaiKeystoreCrypto.decryptString(raw).orEmpty()
        if (plain.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<ContinueWatchingItem>>(plain) }
            .getOrDefault(emptyList())
    }

    fun saveContinueWatching(context: Context, items: List<ContinueWatchingItem>) {
        val trimmed = items.sortedByDescending { it.updatedAt }.take(20)
        runCatching {
            val encoded = json.encodeToString(trimmed)
            val encrypted = ZenkaiKeystoreCrypto.encryptString(encoded)
            if (encrypted.isNotBlank()) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_CONTINUE_WATCHING, encrypted)
                    .apply()
            }
        }
    }

    fun getLibrary(context: Context): List<LibraryEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LIBRARY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        val plain = ZenkaiKeystoreCrypto.decryptString(raw).orEmpty()
        if (plain.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<LibraryEntry>>(plain) }
            .getOrDefault(emptyList())
    }

    fun saveLibrary(context: Context, items: List<LibraryEntry>) {
        val sorted = items.sortedByDescending { it.updatedAt }
        runCatching {
            val encoded = json.encodeToString(sorted)
            val encrypted = ZenkaiKeystoreCrypto.encryptString(encoded)
            if (encrypted.isNotBlank()) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_LIBRARY, encrypted)
                    .apply()
            }
        }
    }
}
