// UserPreferences.kt - utility for persisting player and user preferences
package com.nyyrox.aniverse.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val DATASTORE_NAME = "user_preferences"

val Context.userPrefsDataStore by preferencesDataStore(name = DATASTORE_NAME)

data class SavedCaptionConfig(
    val fontSizeSp: Float = 18f,
    val textColorArgb: Int = 0xFFFFFFFF.toInt(),
    val bgAlpha: Float = 0.55f,
    val hasShadow: Boolean = true,
    val isBold: Boolean = true,
    val hasStroke: Boolean = true,
    val strokeColorArgb: Int = 0xFF000000.toInt(),
    val strokeWidth: Float = 3.0f,
    val fontFamilyName: String = "Roboto",
    val activePreset: String = "Crunchyroll",
    val hasBgBox: Boolean = false,
    val bgColorArgb: Int = 0xFF000000.toInt(),
    val isItalic: Boolean = false,
    val isUppercase: Boolean = false,
    val letterSpacingSp: Float = 0f,
    val bottomPaddingDp: Float = 18f,
    val sizeScale: Float = 1.0f
) {
    val textColorLong: Long get() = textColorArgb.toLong() and 0xFFFFFFFFL
    val strokeColorLong: Long get() = strokeColorArgb.toLong() and 0xFFFFFFFFL
}

object UserPreferences {
    private val AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
    private val SUB_LANGUAGE = stringPreferencesKey("preferred_sub_language")
    private val QUALITY_HEIGHT = intPreferencesKey("preferred_quality_height")
    private val QUALITY_LABEL = stringPreferencesKey("preferred_quality_label")
    private val AUTO_SERVER_ENABLED = booleanPreferencesKey("auto_server_enabled")

    private val CAPTIONS_ENABLED = booleanPreferencesKey("captions_enabled")
    private val CAPTION_FONT_SIZE = floatPreferencesKey("caption_font_size")
    private val CAPTION_TEXT_COLOR = intPreferencesKey("caption_text_color_argb")
    private val CAPTION_BG_ALPHA = floatPreferencesKey("caption_bg_alpha")
    private val CAPTION_HAS_SHADOW = booleanPreferencesKey("caption_has_shadow")
    private val CAPTION_IS_BOLD = booleanPreferencesKey("caption_is_bold")
    private val CAPTION_HAS_STROKE = booleanPreferencesKey("caption_has_stroke")
    private val CAPTION_STROKE_COLOR = intPreferencesKey("caption_stroke_color_argb")
    private val CAPTION_STROKE_WIDTH = floatPreferencesKey("caption_stroke_width")
    private val CAPTION_FONT_FAMILY = stringPreferencesKey("caption_font_family")
    private val CAPTION_ACTIVE_PRESET = stringPreferencesKey("caption_active_preset")
    private val CAPTION_HAS_BG_BOX = booleanPreferencesKey("caption_has_bg_box")
    private val CAPTION_BG_COLOR = intPreferencesKey("caption_bg_color_argb")
    private val CAPTION_IS_ITALIC = booleanPreferencesKey("caption_is_italic")
    private val CAPTION_IS_UPPERCASE = booleanPreferencesKey("caption_is_uppercase")
    private val CAPTION_LETTER_SPACING = floatPreferencesKey("caption_letter_spacing")
    private val CAPTION_BOTTOM_PADDING = floatPreferencesKey("caption_bottom_padding")
    private val CAPTION_SIZE_SCALE = floatPreferencesKey("caption_size_scale")

    // --- Audio Language ---
    suspend fun saveAudioLanguage(context: Context, language: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[AUDIO_LANGUAGE] = language
        }
    }

    fun getAudioLanguage(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[AUDIO_LANGUAGE] ?: "" }

    suspend fun getAudioLanguageSync(context: Context): String =
        try { getAudioLanguage(context).first() } catch (_: Exception) { "" }

    // --- Subtitle Language ---
    suspend fun saveSubLanguage(context: Context, language: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[SUB_LANGUAGE] = language
        }
    }

    fun getSubLanguage(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[SUB_LANGUAGE] ?: "English" }

    suspend fun getSubLanguageSync(context: Context): String =
        try { getSubLanguage(context).first() } catch (_: Exception) { "English" }

    // --- Video Quality ---
    suspend fun savePreferredQuality(context: Context, height: Int, label: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[QUALITY_HEIGHT] = height
            prefs[QUALITY_LABEL] = label
        }
    }

    fun getPreferredQualityHeight(context: Context): Flow<Int> =
        context.userPrefsDataStore.data.map { prefs -> prefs[QUALITY_HEIGHT] ?: 0 }

    suspend fun getPreferredQualityHeightSync(context: Context): Int =
        try { getPreferredQualityHeight(context).first() } catch (_: Exception) { 0 }

    fun getPreferredQualityLabel(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[QUALITY_LABEL] ?: "" }

    // --- Auto Server Setting ---
    suspend fun saveAutoServerEnabled(context: Context, enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[AUTO_SERVER_ENABLED] = enabled
        }
    }

    fun getAutoServerEnabled(context: Context): Flow<Boolean> =
        context.userPrefsDataStore.data.map { prefs -> prefs[AUTO_SERVER_ENABLED] ?: true }

    suspend fun getAutoServerEnabledSync(context: Context): Boolean =
        try { getAutoServerEnabled(context).first() } catch (_: Exception) { true }

    // --- Caption Settings ---
    suspend fun saveCaptionsEnabled(context: Context, enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[CAPTIONS_ENABLED] = enabled
        }
    }

    fun getCaptionsEnabled(context: Context): Flow<Boolean> =
        context.userPrefsDataStore.data.map { prefs -> prefs[CAPTIONS_ENABLED] ?: true }

    fun getCaptionConfig(context: Context): Flow<SavedCaptionConfig> =
        context.userPrefsDataStore.data.map { prefs ->
            SavedCaptionConfig(
                fontSizeSp = prefs[CAPTION_FONT_SIZE] ?: 18f,
                textColorArgb = prefs[CAPTION_TEXT_COLOR] ?: 0xFFFFFFFF.toInt(),
                bgAlpha = prefs[CAPTION_BG_ALPHA] ?: 0.55f,
                hasShadow = prefs[CAPTION_HAS_SHADOW] ?: true,
                isBold = prefs[CAPTION_IS_BOLD] ?: true,
                hasStroke = prefs[CAPTION_HAS_STROKE] ?: true,
                strokeColorArgb = prefs[CAPTION_STROKE_COLOR] ?: 0xFF000000.toInt(),
                strokeWidth = prefs[CAPTION_STROKE_WIDTH] ?: 3.0f,
                fontFamilyName = prefs[CAPTION_FONT_FAMILY] ?: "Roboto",
                activePreset = prefs[CAPTION_ACTIVE_PRESET] ?: "Crunchyroll",
                hasBgBox = prefs[CAPTION_HAS_BG_BOX] ?: false,
                bgColorArgb = prefs[CAPTION_BG_COLOR] ?: 0xFF000000.toInt(),
                isItalic = prefs[CAPTION_IS_ITALIC] ?: false,
                isUppercase = prefs[CAPTION_IS_UPPERCASE] ?: false,
                letterSpacingSp = prefs[CAPTION_LETTER_SPACING] ?: 0f,
                bottomPaddingDp = prefs[CAPTION_BOTTOM_PADDING] ?: 18f,
                sizeScale = prefs[CAPTION_SIZE_SCALE] ?: 1.0f
            )
        }

    suspend fun saveCaptionConfig(
        context: Context,
        fontSizeSp: Float,
        textColorArgb: Int,
        bgAlpha: Float,
        hasShadow: Boolean,
        isBold: Boolean,
        hasStroke: Boolean = true,
        strokeColorArgb: Int = 0xFF000000.toInt(),
        strokeWidth: Float = 3.0f,
        fontFamilyName: String = "Roboto",
        activePreset: String = "Crunchyroll",
        hasBgBox: Boolean = false,
        bgColorArgb: Int = 0xFF000000.toInt(),
        isItalic: Boolean = false,
        isUppercase: Boolean = false,
        letterSpacingSp: Float = 0f,
        bottomPaddingDp: Float = 18f,
        sizeScale: Float = 1.0f
    ) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[CAPTION_FONT_SIZE] = fontSizeSp
            prefs[CAPTION_TEXT_COLOR] = textColorArgb
            prefs[CAPTION_BG_ALPHA] = bgAlpha
            prefs[CAPTION_HAS_SHADOW] = hasShadow
            prefs[CAPTION_IS_BOLD] = isBold
            prefs[CAPTION_HAS_STROKE] = hasStroke
            prefs[CAPTION_STROKE_COLOR] = strokeColorArgb
            prefs[CAPTION_STROKE_WIDTH] = strokeWidth
            prefs[CAPTION_FONT_FAMILY] = fontFamilyName
            prefs[CAPTION_ACTIVE_PRESET] = activePreset
            prefs[CAPTION_HAS_BG_BOX] = hasBgBox
            prefs[CAPTION_BG_COLOR] = bgColorArgb
            prefs[CAPTION_IS_ITALIC] = isItalic
            prefs[CAPTION_IS_UPPERCASE] = isUppercase
            prefs[CAPTION_LETTER_SPACING] = letterSpacingSp
            prefs[CAPTION_BOTTOM_PADDING] = bottomPaddingDp
            prefs[CAPTION_SIZE_SCALE] = sizeScale
        }
    }

    // --- Manga Reader Settings ---
    private val MANGA_READER_MODE = stringPreferencesKey("manga_reader_mode")
    private val MANGA_BG_COLOR_INDEX = intPreferencesKey("manga_bg_color_index")
    private val MANGA_PAGE_GAP_INDEX = intPreferencesKey("manga_page_gap_index")
    private val MANGA_PAGE_FLIP_ANIM = booleanPreferencesKey("manga_page_flip_anim")
    private val MANGA_SHOW_PAGE_NUM = booleanPreferencesKey("manga_show_page_num")
    private val MANGA_FULLSCREEN = booleanPreferencesKey("manga_fullscreen")
    private val MANGA_KEEP_SCREEN_ON = booleanPreferencesKey("manga_keep_screen_on")
    private val MANGA_TAP_ZONES = stringPreferencesKey("manga_tap_zones")
    private val MANGA_SCALE_TYPE = stringPreferencesKey("manga_scale_type")
    private val MANGA_FILTER_MODE = stringPreferencesKey("manga_filter_mode")
    private val MANGA_BRIGHTNESS = floatPreferencesKey("manga_brightness")

    suspend fun saveMangaReaderSettings(context: Context, mode: String, bgColorIdx: Int, gapIdx: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[MANGA_READER_MODE] = mode
            prefs[MANGA_BG_COLOR_INDEX] = bgColorIdx
            prefs[MANGA_PAGE_GAP_INDEX] = gapIdx
        }
    }

    suspend fun saveMangaReaderExtras(
        context: Context,
        pageFlipAnim: Boolean? = null,
        showPageNum: Boolean? = null,
        fullscreen: Boolean? = null,
        keepScreenOn: Boolean? = null,
        tapZones: String? = null,
        scaleType: String? = null,
        filterMode: String? = null,
        brightness: Float? = null
    ) {
        context.userPrefsDataStore.edit { prefs ->
            pageFlipAnim?.let { prefs[MANGA_PAGE_FLIP_ANIM] = it }
            showPageNum?.let { prefs[MANGA_SHOW_PAGE_NUM] = it }
            fullscreen?.let { prefs[MANGA_FULLSCREEN] = it }
            keepScreenOn?.let { prefs[MANGA_KEEP_SCREEN_ON] = it }
            tapZones?.let { prefs[MANGA_TAP_ZONES] = it }
            scaleType?.let { prefs[MANGA_SCALE_TYPE] = it }
            filterMode?.let { prefs[MANGA_FILTER_MODE] = it }
            brightness?.let { prefs[MANGA_BRIGHTNESS] = it }
        }
    }

    fun getMangaReaderMode(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_READER_MODE] ?: "VERTICAL_WEBTOON" }

    fun getMangaBgColorIndex(context: Context): Flow<Int> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_BG_COLOR_INDEX] ?: 0 }

    fun getMangaPageGapIndex(context: Context): Flow<Int> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_PAGE_GAP_INDEX] ?: 1 }

    fun getMangaPageFlipAnim(context: Context): Flow<Boolean> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_PAGE_FLIP_ANIM] ?: true }

    fun getMangaShowPageNum(context: Context): Flow<Boolean> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_SHOW_PAGE_NUM] ?: true }

    fun getMangaFullscreen(context: Context): Flow<Boolean> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_FULLSCREEN] ?: true }

    fun getMangaKeepScreenOn(context: Context): Flow<Boolean> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_KEEP_SCREEN_ON] ?: false }

    fun getMangaTapZones(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_TAP_ZONES] ?: "DEFAULT" }

    fun getMangaScaleType(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_SCALE_TYPE] ?: "FIT_SCREEN" }

    fun getMangaFilterMode(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_FILTER_MODE] ?: "NONE" }

    fun getMangaBrightness(context: Context): Flow<Float> =
        context.userPrefsDataStore.data.map { prefs -> prefs[MANGA_BRIGHTNESS] ?: 1.0f }

    // --- Active Novel Source ---
    private val ACTIVE_NOVEL_SOURCE = stringPreferencesKey("active_novel_source")

    suspend fun saveActiveNovelSource(context: Context, sourceId: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[ACTIVE_NOVEL_SOURCE] = sourceId
        }
    }

    fun getActiveNovelSource(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[ACTIVE_NOVEL_SOURCE] ?: "novelfull" }

    // --- Active Manga Source ---
    private val ACTIVE_MANGA_SOURCE = stringPreferencesKey("active_manga_source")

    suspend fun saveActiveMangaSource(context: Context, sourceId: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[ACTIVE_MANGA_SOURCE] = sourceId
        }
    }

    fun getActiveMangaSource(context: Context): Flow<String> =
        context.userPrefsDataStore.data.map { prefs -> prefs[ACTIVE_MANGA_SOURCE] ?: "weebcentral" }

    // --- Age Gate & NSFW (18+) ---
    private const val AGE_PREFS = "zk_age_prefs"
    private const val KEY_BIRTH_YEAR = "birth_year"
    private const val KEY_NSFW = "nsfw_enabled"

    fun saveBirthYearSync(context: Context, year: Int) {
        context.getSharedPreferences(AGE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BIRTH_YEAR, year)
            .apply()
        val nowYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        if (nowYear - year < 18) {
            saveNsfwEnabledSync(context, false)
        }
    }

    fun getBirthYearCached(context: Context): Int? {
        val y = context.getSharedPreferences(AGE_PREFS, Context.MODE_PRIVATE).getInt(KEY_BIRTH_YEAR, 0)
        return if (y >= 1900) y else null
    }

    fun isAdultCached(context: Context): Boolean {
        val y = getBirthYearCached(context) ?: return false
        val nowYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        return (nowYear - y) >= 18
    }

    fun saveNsfwEnabledSync(context: Context, enabled: Boolean) {
        val allow = enabled && isAdultCached(context)
        context.getSharedPreferences(AGE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NSFW, allow)
            .apply()
    }

    fun canViewNsfwCached(context: Context): Boolean {
        if (!isAdultCached(context)) return false
        return context.getSharedPreferences(AGE_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_NSFW, false)
    }
}
