package com.nyyrox.aniverse.ui2.player

import android.content.Context
import androidx.compose.runtime.Immutable

@Immutable
data class PlayerCustomizationState(
    val hdrSurfaceEnabled: Boolean = false,
    val autoPlayNext: Boolean = true,
    val subPresetIdx: Int = 0,          // 0=Classic, 1=Minimal, 2=High Contrast, 3=Cinema
    val subSizePercent: Int = 100,      // 60..180
    val subBgOpacityPercent: Int = 62,  // 0..100
    val subOffsetPercent: Int = 25,     // 0..100
    val subBold: Boolean = false,
    val subShadow: Boolean = true,
    val gestureDoubleTap: Boolean = true,
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val gestureSeek: Boolean = true,
    val gestureLongPress2x: Boolean = true,
    val lastAnimeServerFamily: String = "flixcloud", // flixcloud | megaplay | vidstream | animesalt
)

object PlayerPrefs {
    private const val PREF_NAME = "zenkai_player_custom_v1"

    fun load(context: Context): PlayerCustomizationState {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return PlayerCustomizationState(
            hdrSurfaceEnabled = p.getBoolean("hdr", false),
            autoPlayNext = p.getBoolean("autoplay", true),
            subPresetIdx = p.getInt("sub_preset", 0),
            subSizePercent = p.getInt("sub_size_pct", 100),
            subBgOpacityPercent = p.getInt("sub_bg_pct", 62),
            subOffsetPercent = p.getInt("sub_off_pct", 25),
            subBold = p.getBoolean("sub_bold", false),
            subShadow = p.getBoolean("sub_shadow", true),
            gestureDoubleTap = p.getBoolean("g_dtap", true),
            gestureBrightness = p.getBoolean("g_bright", true),
            gestureVolume = p.getBoolean("g_vol", true),
            gestureSeek = p.getBoolean("g_seek", true),
            gestureLongPress2x = p.getBoolean("g_2x", true),
            lastAnimeServerFamily = p.getString("last_anime_srv", "flixcloud") ?: "flixcloud",
        )
    }

    fun save(context: Context, s: PlayerCustomizationState) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("hdr", s.hdrSurfaceEnabled)
            .putBoolean("autoplay", s.autoPlayNext)
            .putInt("sub_preset", s.subPresetIdx)
            .putInt("sub_size_pct", s.subSizePercent)
            .putInt("sub_bg_pct", s.subBgOpacityPercent)
            .putInt("sub_off_pct", s.subOffsetPercent)
            .putBoolean("sub_bold", s.subBold)
            .putBoolean("sub_shadow", s.subShadow)
            .putBoolean("g_dtap", s.gestureDoubleTap)
            .putBoolean("g_bright", s.gestureBrightness)
            .putBoolean("g_vol", s.gestureVolume)
            .putBoolean("g_seek", s.gestureSeek)
            .putBoolean("g_2x", s.gestureLongPress2x)
            .putString("last_anime_srv", s.lastAnimeServerFamily)
            .apply()
    }
}
