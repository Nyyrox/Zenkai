package com.nyyrox.aniverse.ui2.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nyyrox.aniverse.data.music.AudioSource
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.components.SettingsSwitch
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.music.MonochromeVerifyDialog
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

@Composable
fun SettingsMusicScreen(
    state: MusicSettingsState,
    onUpdate: ((MusicSettingsState) -> MusicSettingsState) -> Unit,
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val monochromeActive by MonochromeSessionManager.hasValidSession.collectAsState()
    var showVerifyDialog by remember { mutableStateOf(false) }

    if (showVerifyDialog) {
        MonochromeVerifyDialog(
            onDismiss = { showVerifyDialog = false },
            onVerified = { showVerifyDialog = false },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
        ),
    ) {
        item(key = "sources_header") {
            SettingsGroupLabel("Sources & Lossless")
        }
        item(key = "monochrome_verify") {
            SettingsRow(
                title = "Monochrome Lossless",
                subtitle = if (monochromeActive) "FLAC · Verified & active (tap to re-verify)" else "FLAC · Tap to verify Turnstile session",
                icon = Icons.Outlined.VerifiedUser,
                onClick = { showVerifyDialog = true },
            )
        }
        item(key = "source_priority_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val primarySources = listOf(AudioSource.MONOCHROME, AudioSource.JIOSAAVN, AudioSource.INNERTUBEX)
                val firstId = state.sourcePriority.firstOrNull() ?: AudioSource.MONOCHROME.id
                primarySources.forEach { src ->
                    ZenkaiChip(
                        label = when (src) {
                            AudioSource.MONOCHROME -> "Monochrome FLAC"
                            AudioSource.JIOSAAVN -> "JioSaavn 320k"
                            else -> "InnerTubeX"
                        },
                        selected = firstId == src.id,
                        onClick = {
                            val rest = AudioSource.defaultPriority.map { it.id }.filter { it != src.id }
                            onUpdate { it.copy(sourcePriority = listOf(src.id) + rest) }
                        },
                    )
                }
            }
        }
        item(key = "quality_header") {
            Spacer(Modifier.height(8.dp))
            SettingsGroupLabel("Audio quality")
        }
        item(key = "quality_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MusicQualityOption.entries.forEach { option ->
                    ZenkaiChip(
                        label = option.label,
                        selected = state.quality == option,
                        onClick = { onUpdate { it.copy(quality = option) } },
                    )
                }
            }
        }
        item(key = "crossfade_header") {
            Spacer(Modifier.height(8.dp))
            SettingsGroupLabel("Crossfade")
        }
        item(key = "crossfade_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0, 3, 6, 9).forEach { sec ->
                    ZenkaiChip(
                        label = if (sec == 0) "Off" else "${sec}s",
                        selected = state.crossfadeSeconds == sec,
                        onClick = { onUpdate { it.copy(crossfadeSeconds = sec) } },
                    )
                }
            }
        }

        item(key = "playback_header") {
            Spacer(Modifier.height(10.dp))
            SettingsGroupLabel("Playback")
        }
        item(key = "keep_playing") {
            SettingsSwitch(
                title = "Keep playing",
                subtitle = "Continue queue after current track ends",
                checked = state.keepPlaying,
                onCheckedChange = { v -> onUpdate { it.copy(keepPlaying = v) } },
                icon = Icons.Outlined.PlayArrow,
            )
        }
        item(key = "run_in_bg") {
            SettingsSwitch(
                title = "Run in background",
                subtitle = "Keep audio service active when app is minimised",
                checked = state.runInBackground,
                onCheckedChange = { v -> onUpdate { it.copy(runInBackground = v) } },
                icon = Icons.Outlined.MusicNote,
            )
        }
        item(key = "mix_other_apps") {
            SettingsSwitch(
                title = "Mix with other apps",
                subtitle = "Ignore audio focus interruptions from other apps",
                checked = state.mixWithOtherApps,
                onCheckedChange = { v -> onUpdate { it.copy(mixWithOtherApps = v) } },
                icon = Icons.Outlined.GraphicEq,
            )
        }
        item(key = "resume_bt") {
            SettingsSwitch(
                title = "Resume on Bluetooth",
                subtitle = "Auto-resume when headphones or car audio connect",
                checked = state.resumeBluetooth,
                onCheckedChange = { v -> onUpdate { it.copy(resumeBluetooth = v) } },
                icon = Icons.Outlined.BluetoothAudio,
            )
        }
        item(key = "pause_muted") {
            SettingsSwitch(
                title = "Pause when muted",
                subtitle = "Pause playback if media volume drops to zero",
                checked = state.pauseWhenMuted,
                onCheckedChange = { v -> onUpdate { it.copy(pauseWhenMuted = v) } },
                icon = Icons.Outlined.VolumeOff,
            )
        }
        item(key = "save_state") {
            SettingsSwitch(
                title = "Save playback state",
                subtitle = "Restore last track and queue position on launch",
                checked = state.savePlaybackState,
                onCheckedChange = { v -> onUpdate { it.copy(savePlaybackState = v) } },
                icon = Icons.Outlined.Save,
            )
        }
        item(key = "persistent_shuffle") {
            SettingsSwitch(
                title = "Persistent shuffle",
                subtitle = "Keep shuffle state across new queues",
                checked = state.persistentShuffle,
                onCheckedChange = { v -> onUpdate { it.copy(persistentShuffle = v) } },
                icon = Icons.Outlined.Shuffle,
            )
        }
        item(key = "skip_silence") {
            SettingsSwitch(
                title = "Skip silence",
                subtitle = "Trim silent intros and outros between tracks",
                checked = state.skipSilence,
                onCheckedChange = { v -> onUpdate { it.copy(skipSilence = v) } },
                icon = Icons.Outlined.SkipNext,
            )
        }
        item(key = "dont_skip_failure") {
            SettingsSwitch(
                title = "Don't skip on failure",
                subtitle = "Stay on track and retry instead of advancing",
                checked = state.dontSkipOnFailure,
                onCheckedChange = { v -> onUpdate { it.copy(dontSkipOnFailure = v) } },
                icon = Icons.Outlined.SkipNext,
            )
        }

        item(key = "now_playing_header") {
            Spacer(Modifier.height(10.dp))
            SettingsGroupLabel("Now Playing & Lyrics")
        }
        item(key = "format_badge") {
            SettingsSwitch(
                title = "Format badge",
                subtitle = "Show FLAC / Opus / AAC tag on player",
                checked = state.showFormatBadge,
                onCheckedChange = { v -> onUpdate { it.copy(showFormatBadge = v) } },
                icon = Icons.Outlined.HighQuality,
            )
        }
        item(key = "sample_rate") {
            SettingsSwitch(
                title = "Sample rate & bitrate",
                subtitle = "Display kHz and kbps in Now Playing",
                checked = state.showSampleRate,
                onCheckedChange = { v -> onUpdate { it.copy(showSampleRate = v) } },
                icon = Icons.Outlined.GraphicEq,
            )
        }
        item(key = "sync_lyrics_video") {
            SettingsSwitch(
                title = "Sync lyrics with video",
                subtitle = "Keep lyric timing locked when switching to video",
                checked = state.syncLyricsWithVideo,
                onCheckedChange = { v -> onUpdate { it.copy(syncLyricsWithVideo = v) } },
                icon = Icons.Outlined.Lyrics,
            )
        }
        item(key = "romanize_lyrics") {
            SettingsSwitch(
                title = "Romanize lyrics as main",
                subtitle = "Prefer romanized lines for non-Latin lyrics",
                checked = state.romanizeLyrics,
                onCheckedChange = { v -> onUpdate { it.copy(romanizeLyrics = v) } },
                icon = Icons.Outlined.Subtitles,
            )
        }
        item(key = "lyrics_translations") {
            SettingsSwitch(
                title = "Lyrics translations",
                subtitle = "Show translated lyric line underneath when available",
                checked = state.lyricsTranslations,
                onCheckedChange = { v -> onUpdate { it.copy(lyricsTranslations = v) } },
                icon = Icons.Outlined.Translate,
            )
        }
        item(key = "floating_lyrics") {
            SettingsSwitch(
                title = "Floating lyrics",
                subtitle = "Show live lyric overlay outside the player",
                checked = state.floatingLyrics,
                onCheckedChange = { v -> onUpdate { it.copy(floatingLyrics = v) } },
                icon = Icons.Outlined.Lyrics,
            )
        }
        item(key = "animated_canvas") {
            SettingsSwitch(
                title = "Animated canvas",
                subtitle = "Looping motion artwork on Now Playing",
                checked = state.animatedCanvas,
                onCheckedChange = { v -> onUpdate { it.copy(animatedCanvas = v) } },
                icon = Icons.Outlined.Album,
            )
        }
        item(key = "canvas_wifi") {
            SettingsSwitch(
                title = "Canvas on Wi-Fi only",
                subtitle = "Avoid loading motion artwork on mobile data",
                checked = state.canvasWifiOnly,
                onCheckedChange = { v -> onUpdate { it.copy(canvasWifiOnly = v) } },
                icon = Icons.Outlined.Wifi,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsMusicScreenPreview() {
    ZenkaiTheme {
        Column(Modifier.background(ZenkaiTokens.Background)) {
            SettingsMusicScreen(
                state = MusicSettingsState(),
                onUpdate = {},
            )
        }
    }
}
