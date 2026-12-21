package com.nyyrox.aniverse.ui2.hub

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/**
 * Zenkai Hub / More tab (opened from the Zenkai mark in the 4th bottom nav slot).
 * Gives dedicated separate columns for Anime, Movies, Series, Manga, Novels, and Music,
 * plus quick access to Extensions, Profile, and Settings.
 */
@Composable
fun ZenkaiHubMoreScreen(
    hasMiniPlayer: Boolean = false,
    monochromeVerified: Boolean = false,
    hazeState: HazeState? = null,
    onOpenMedia: (Media) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMusicSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
            .background(ZenkaiTokens.Background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 18.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 20.dp,
        ),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.zenkai_mark),
                        contentDescription = "Zenkai",
                        modifier = Modifier.size(34.dp),
                    )
                    Column {
                        Text(
                            text = "Explore",
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            letterSpacing = (-0.05).em,
                        )
                        Text(
                            text = "All media in one place",
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1C1E))
                        .clickable {
                            haptics?.play(HapticCue.TAP)
                            onOpenSettings()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // Dedicated separate columns for every media type
        item(key = "media_label") {
            SettingsGroupLabel("Media")
            Spacer(Modifier.height(4.dp))
        }

        item(key = "media_grid_row_1") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MediaColumnCard(
                    title = "Anime",
                    subtitle = "Episodes & simulcasts",
                    icon = Icons.Outlined.Tv,
                    onClick = { onOpenMedia(Media.ANIME) },
                    modifier = Modifier.weight(1f),
                )
                MediaColumnCard(
                    title = "Music",
                    subtitle = if (monochromeVerified) "FLAC · Ready" else "Songs & playlists",
                    icon = Icons.Outlined.MusicNote,
                    onClick = { onOpenMedia(Media.MUSIC) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        item(key = "media_grid_row_2") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MediaColumnCard(
                    title = "Movies",
                    subtitle = "Cinema & specials",
                    icon = Icons.Outlined.Movie,
                    onClick = { onOpenMedia(Media.MOVIES) },
                    modifier = Modifier.weight(1f),
                )
                MediaColumnCard(
                    title = "Series",
                    subtitle = "TV shows & dramas",
                    icon = Icons.Outlined.LiveTv,
                    onClick = { onOpenMedia(Media.SERIES) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        item(key = "media_grid_row_3") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MediaColumnCard(
                    title = "Manga",
                    subtitle = "Chapters & manhwa",
                    icon = Icons.Outlined.AutoStories,
                    onClick = { onOpenMedia(Media.MANGA) },
                    modifier = Modifier.weight(1f),
                )
                MediaColumnCard(
                    title = "Novels",
                    subtitle = "Light & web novels",
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    onClick = { onOpenMedia(Media.NOVELS) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(18.dp))
        }

        item(key = "manage_label") {
            SettingsGroupLabel("Zenkai")
        }

        item(key = "row_library") {
            SettingsRow(
                title = "Complete Library",
                subtitle = "Watchlist, history & saved across all media",
                icon = Icons.Outlined.Tv,
                onClick = onOpenLibrary,
            )
        }
        item(key = "row_music_settings") {
            SettingsRow(
                title = "Music Sources & Lossless",
                subtitle = if (monochromeVerified) "Monochrome FLAC verified · JioSaavn · InnerTubeX" else "Verify Monochrome FLAC, JioSaavn & InnerTubeX",
                icon = Icons.Outlined.MusicNote,
                onClick = onOpenMusicSettings,
            )
        }
        item(key = "row_extensions") {
            SettingsRow(
                title = "Extensions & Sources",
                subtitle = "Manage Anime, MovieBox, Manga & Novel providers",
                icon = Icons.Outlined.Extension,
                onClick = onOpenExtensions,
            )
        }
        item(key = "row_settings") {
            SettingsRow(
                title = "Profile & Settings",
                subtitle = "Appearance, haptics, playback, language & about",
                icon = Icons.Outlined.Settings,
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun MediaColumnCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    Column(
        modifier = modifier
            .height(104.dp)
            .press3D(maxTilt = 5f, pressedScale = 0.97f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF161618))
            .clickable {
                haptics?.play(HapticCue.TAP)
                onClick()
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp),
            )
        }
        Column {
            Text(
                text = title,
                color = Color.White,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = (-0.02).em,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                color = ZenkaiTokens.TextSubtitle,
                fontFamily = ZenkaiInterFontFamily,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ZenkaiHubMoreScreenPreview() {
    ZenkaiTheme {
        ZenkaiHubMoreScreen(
            onOpenMedia = {},
            onOpenLibrary = {},
            onOpenExtensions = {},
            onOpenSettings = {},
            onOpenMusicSettings = {},
        )
    }
}
