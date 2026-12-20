package com.nyyrox.aniverse.ui2.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

enum class SettingsPageId {
    HOME,
    APPEARANCE,
    PLAYER,
    MUSIC,
    LANGUAGE_SERVERS,
    WATCHLIST_SYNC,
    DOWNLOADS_STORAGE,
    PROFILE,
    NOTIFICATIONS,
    SUPPORT,
    ABOUT,
}

@Immutable
data class SettingsItemSpec(
    val id: SettingsPageId,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

@Immutable
data class SettingsGroupSpec(
    val title: String,
    val items: List<SettingsItemSpec>,
)

object SettingsRegistry {
    val groups: List<SettingsGroupSpec> = listOf(
        SettingsGroupSpec(
            title = "Personalise",
            items = listOf(
                SettingsItemSpec(SettingsPageId.HOME, "Home", "Followed media and section order", Icons.Outlined.Home),
                SettingsItemSpec(SettingsPageId.APPEARANCE, "Appearance", "Haptics and reduced motion", Icons.Outlined.Palette),
            ),
        ),
        SettingsGroupSpec(
            title = "Playback",
            items = listOf(
                SettingsItemSpec(SettingsPageId.PLAYER, "Player", "Speed, aspect ratio, upscaler", Icons.Outlined.PlayCircleOutline),
                SettingsItemSpec(SettingsPageId.MUSIC, "Music", "Audio quality, crossfade, lyrics & now playing", Icons.Outlined.MusicNote),
                SettingsItemSpec(SettingsPageId.LANGUAGE_SERVERS, "Language and servers", "Sub/dub preference and default server", Icons.Outlined.Language),
            ),
        ),
        SettingsGroupSpec(
            title = "Library and data",
            items = listOf(
                SettingsItemSpec(SettingsPageId.WATCHLIST_SYNC, "Watchlist sync", "AniList and tracker sync", Icons.Outlined.CloudSync),
                SettingsItemSpec(SettingsPageId.DOWNLOADS_STORAGE, "Downloads and storage", "Offline cache and storage limits", Icons.Outlined.Download),
            ),
        ),
        SettingsGroupSpec(
            title = "Account",
            items = listOf(
                SettingsItemSpec(SettingsPageId.PROFILE, "Profile", "Account details and sign-in", Icons.Outlined.Person),
                SettingsItemSpec(SettingsPageId.NOTIFICATIONS, "Notifications", "Episode and release alerts", Icons.Outlined.Notifications),
                SettingsItemSpec(SettingsPageId.SUPPORT, "Support Zenkai", "Help keep Zenkai running", Icons.Outlined.FavoriteBorder),
            ),
        ),
        SettingsGroupSpec(
            title = "About",
            items = listOf(
                SettingsItemSpec(SettingsPageId.ABOUT, "About and credits", "Version and attributions", Icons.Outlined.Info),
            ),
        ),
    )
}
