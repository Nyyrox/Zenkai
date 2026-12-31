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

enum class MusicPlayerDesign(val title: String, val subtitle: String) {
    OBSIDIAN("Cover", "Large album art"),
    IMMERSIVE("Immersive Canvas", "Full-bleed art & frosted glass"),
    CANVAS("Canvas", "Looping video or poster behind the controls"),
    SLEEVE("Sleeve", "Record slides out while playing"),
    CASSETTE("Cassette", "Spinning reels, cover as the label"),
    BLOOM("Bloom", "Turning scalloped cover"),
    STUDIO("Studio Audiophile", "Live audio telemetry & EQ focus"),
}

enum class AudioEffectMode(
    val label: String,
    val subtitle: String,
    val speed: Float,
    val pitch: Float,
    val reverbPreset: Short = 0,
    val is8d: Boolean = false,
) {
    NORMAL("Normal", "Original studio mix", 1.0f, 1.0f),
    SLOWED_REVERB("Slowed + Reverb", "0.84x + large hall", 0.84f, 0.84f, reverbPreset = 5),
    VAPORWAVE("Vaporwave", "Deep 0.78x + hall", 0.78f, 0.78f, reverbPreset = 5),
    SPEED_UP("Speed Up", "Crisp 1.18x tempo", 1.18f, 1.14f),
    NIGHTCORE("Nightcore", "1.26x + bright pitch", 1.26f, 1.24f),
    EIGHT_D("8D Audio", "360° headphone pan", 1.0f, 1.0f, reverbPreset = 3, is8d = true),
    LOFI("Lo-Fi Room", "Warm muffled vibe", 0.96f, 0.98f, reverbPreset = 2),
    DREAMY("Dreamy", "Soft 0.94x + plate", 0.94f, 0.96f, reverbPreset = 6),
}

enum class EqPreset(
    val label: String,
    val bandsMb: List<Int>,
    val bassBoostStrength: Short = 0,
    val virtualizerStrength: Short = 0,
) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0)),
    BASS_BOOST("Bass Boost", listOf(700, 500, 100, 0, 50), bassBoostStrength = 650),
    PHONK("Phonk / Club", listOf(800, 450, -100, 350, 600), bassBoostStrength = 750),
    VOCAL("Vocal Boost", listOf(-250, 100, 550, 450, 150)),
    SURROUND_3D("3D Surround", listOf(250, 100, 0, 250, 450), virtualizerStrength = 750),
    ACOUSTIC("Acoustic", listOf(200, 300, 150, 200, 100)),
    LOFI_EQ("Lo-Fi Warm", listOf(350, 250, 100, -450, -850)),
    ELECTRONIC("Electronic", listOf(450, 200, -100, 250, 450)),
    ROCK("Rock", listOf(400, 150, -150, 250, 400)),
    CUSTOM("Custom", listOf(0, 0, 0, 0, 0)),
}

data class MusicAudioDetails(
    val codec: String = "",
    val sampleRateHz: Int = 0,
    val channelCount: Int = 0,
    val bitrateBps: Int = 0,
)

/** True when [flag] is enabled (falls back to the flag's default if never touched). */
fun MusicPlayerState.on(flag: MusicFlag): Boolean = flags[flag] ?: flag.default
