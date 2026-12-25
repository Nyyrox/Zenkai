package com.nyyrox.aniverse.data.music

/**
 * Every on/off music setting lives here so the settings screen, the repository and the
 * downloader all agree on one list. Add a flag = add one line.
 */
enum class MusicFlag(val key: String, val default: Boolean) {
    // Downloads
    DownloadWifiOnly("dl_wifi_only", true),
    AutoDownloadWifi("auto_dl_wifi", false),
    SmartOfflinePlayback("smart_offline", true),

    // Playback
    SkipSilence("skip_silence", false),
    PersistentQueue("persist_queue", true),
    SkipOnError("skip_on_error", false),
    HideExplicit("hide_explicit", false),

    // Content preferences
    HideRecents("hide_recents", false),
    HideContinueArtist("hide_top_artist", false),
    HideHomeVideos("hide_home_videos", false),
    HideCategoryChips("hide_chips", false),
    SquareThumbnails("square_thumbs", false),

    // Appearance
    FullScreenCover("fullscreen_cover", true),
    ShowTotalDuration("show_total_duration", true),
    HideLyricsPreview("hide_lyrics_preview", false),
    BlurBackdrop("blur_backdrop", true),

    // Performance
    ReduceMotion("reduce_motion", false),
    LightBackdrop("light_backdrop", false),
}

/** True when [flag] is enabled (falls back to the flag's default if never touched). */
fun MusicPlayerState.on(flag: MusicFlag): Boolean = flags[flag] ?: flag.default
