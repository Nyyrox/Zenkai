package com.nyyrox.aniverse.ui2.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Security
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

enum class SettingsPageId {
    HOME,
    APPEARANCE,
    PLAYBACK,
    EXTENSIONS,
    LANGUAGE_SERVERS,
    DOWNLOADS_STORAGE,
    WATCHLIST_SYNC,
    NOTIFICATIONS_UPDATES,
    SECURITY,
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

object SettingsRegistry {
    val categories: List<SettingsItemSpec> = listOf(
        SettingsItemSpec(SettingsPageId.HOME, "Home", "Followed media and section order", Icons.Outlined.Home),
        SettingsItemSpec(SettingsPageId.APPEARANCE, "Appearance", "Haptics and reduced motion", Icons.Outlined.Palette),
        SettingsItemSpec(SettingsPageId.PLAYBACK, "Playback", "Player, music quality, lyrics & crossfade", Icons.Outlined.PlayCircleOutline),
        SettingsItemSpec(SettingsPageId.EXTENSIONS, "Extensions & Sources", "AniList, MAL, Kitsu, TMDB, MovieBox, Manga & Novels", Icons.Outlined.Extension),
        SettingsItemSpec(SettingsPageId.LANGUAGE_SERVERS, "Language and servers", "Sub/dub preference and default server", Icons.Outlined.Language),
        SettingsItemSpec(SettingsPageId.DOWNLOADS_STORAGE, "Downloads and storage", "Offline cache and storage limits", Icons.Outlined.Download),
        SettingsItemSpec(SettingsPageId.WATCHLIST_SYNC, "Watchlist sync", "AniList and tracker sync", Icons.Outlined.CloudSync),
        SettingsItemSpec(SettingsPageId.NOTIFICATIONS_UPDATES, "Notifications and updates", "Episode alerts and release checks", Icons.Outlined.Notifications),
        SettingsItemSpec(SettingsPageId.SECURITY, "Security", "App lock and privacy controls", Icons.Outlined.Security),
        SettingsItemSpec(SettingsPageId.SUPPORT, "Support Zenkai", "Help keep Zenkai running", Icons.Outlined.FavoriteBorder),
        SettingsItemSpec(SettingsPageId.ABOUT, "About", "Version, contributors, and credits", Icons.Outlined.Info),
    )
}
