package com.nyyrox.aniverse.ui2.music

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistItem
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.YTItem
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/**
 * Dedicated Music Explore page powered by MusicRepository.getHome() & getCharts().
 * Songs play straight into the Music Player; playlists, albums, and artists open MusicCollectionScreen.
 */
private data class MusicExploreSection(
    val title: String,
    val items: List<YTItem>,
)

private val MusicGenres = listOf(
    "All",
    "Chill",
    "Workout",
    "Focus",
    "Party",
    "Sad",
    "Romance",
    "Radio",
    "Anime OST",
    "J-Pop",
    "Hip-Hop",
    "Lo-Fi",
    "Pop",
    "R&B",
    "Rock",
    "Bollywood",
)

@Composable
fun MusicExploreScreen(
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    onBack: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>, Int) -> Unit,
    onOpenCollection: (MusicCollectionRequest) -> Unit,
    onOpenMusicSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val monochromeVerified by MonochromeSessionManager.hasValidSession.collectAsState()

    var reloadToken by remember { mutableIntStateOf(0) }
    var selectedGenre by remember { mutableStateOf("All") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var sections by remember { mutableStateOf<List<MusicExploreSection>>(emptyList()) }

    LaunchedEffect(reloadToken, selectedGenre) {
        isLoading = true
        errorMsg = null
        val combined = mutableListOf<MusicExploreSection>()
        if (selectedGenre == "All") {
            val homeRes = MusicRepository.getHome()
            val chartsRes = MusicRepository.getCharts()
            homeRes.getOrNull()?.sections?.forEach { s ->
                if (s.items.isNotEmpty()) combined.add(MusicExploreSection(s.title ?: "Featured", s.items))
            }
            chartsRes.getOrNull()?.sections?.forEach { s ->
                if (s.items.isNotEmpty()) combined.add(MusicExploreSection(s.title ?: "Charts", s.items))
            }
        } else {
            val songRes = MusicRepository.search("$selectedGenre songs", SearchFilter.SONGS)
            val playlistRes = MusicRepository.search("$selectedGenre playlist", SearchFilter.COMMUNITY_PLAYLISTS)
            songRes.getOrNull()?.items?.takeIf { it.isNotEmpty() }?.let {
                combined.add(MusicExploreSection("$selectedGenre Songs", it))
            }
            playlistRes.getOrNull()?.items?.takeIf { it.isNotEmpty() }?.let {
                combined.add(MusicExploreSection("$selectedGenre Playlists", it))
            }
        }
        if (combined.isEmpty()) {
            errorMsg = "Couldn't load music explore feed."
        } else {
            sections = combined
        }
        isLoading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
            .background(ZenkaiTokens.Background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { haptics?.play(HapticCue.TAP); onBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text(
                        text = "Music",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        letterSpacing = (-0.05).em,
                    )
                    Text(
                        text = if (monochromeVerified) "Monochrome FLAC active" else "Explore songs, playlists & charts",
                        color = ZenkaiTokens.TextSubtitle,
                        fontSize = 11.sp,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { haptics?.play(HapticCue.TAP); onOpenMusicSettings() }) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "Music sources",
                        tint = if (monochromeVerified) Color.White else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = { haptics?.play(HapticCue.TAP); reloadToken++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                }
            }
        }

        // Genre filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(MusicGenres, key = { it }) { genre ->
                ZenkaiChip(
                    label = genre,
                    selected = selectedGenre == genre,
                    onClick = {
                        haptics?.play(HapticCue.TAP)
                        selectedGenre = genre
                    },
                )
            }
        }

        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
            errorMsg != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "$errorMsg Tap refresh to retry.",
                        color = ZenkaiTokens.TextIconMuted,
                        fontSize = 14.sp,
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 6.dp,
                        bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    items(sections, key = { "${it.title}_${it.items.firstOrNull()?.id}" }) { section ->
                        Column {
                            Text(
                                text = section.title,
                                color = Color.White.copy(alpha = 0.85f),
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                letterSpacing = (-0.03).em,
                                modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                            )
                            val songsInSection = section.items.filterIsInstance<SongItem>().map { s ->
                                MusicTrack(
                                    id = s.id,
                                    title = s.title,
                                    artist = s.artists.joinToString(", ") { it.name }.ifBlank { "Music" },
                                    imageUrl = s.thumbnail,
                                    durationSeconds = s.durationSeconds,
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(section.items, key = { it.id }) { item ->
                                    MusicExploreCard(
                                        item = item,
                                        onClick = {
                                            haptics?.play(HapticCue.TAP)
                                            when (item) {
                                                is SongItem -> {
                                                    val idx = songsInSection.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                                    val track = songsInSection.getOrNull(idx) ?: MusicTrack(
                                                        id = item.id,
                                                        title = item.title,
                                                        artist = item.artists.joinToString(", ") { it.name }.ifBlank { "Music" },
                                                        imageUrl = item.thumbnail,
                                                        durationSeconds = item.durationSeconds,
                                                    )
                                                    onPlayTrack(track, songsInSection.ifEmpty { listOf(track) }, idx)
                                                }
                                                is PlaylistItem -> onOpenCollection(
                                                    MusicCollectionRequest(
                                                        id = item.playlistId.ifBlank { item.id },
                                                        title = item.title,
                                                        subtitle = item.author?.name ?: "Playlist",
                                                        imageUrl = item.thumbnail,
                                                        kind = MusicCollectionKind.PLAYLIST,
                                                    ),
                                                )
                                                is AlbumItem -> onOpenCollection(
                                                    MusicCollectionRequest(
                                                        id = item.id,
                                                        title = item.title,
                                                        subtitle = item.artists.joinToString(", ") { it.name }.ifBlank { "Album" },
                                                        imageUrl = item.thumbnail,
                                                        kind = MusicCollectionKind.ALBUM,
                                                    ),
                                                )
                                                is ArtistItem -> onOpenCollection(
                                                    MusicCollectionRequest(
                                                        id = item.id,
                                                        title = item.title,
                                                        subtitle = "Artist",
                                                        imageUrl = item.thumbnail,
                                                        kind = MusicCollectionKind.ARTIST,
                                                    ),
                                                )
                                                else -> Unit
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicExploreCard(
    item: YTItem,
    onClick: () -> Unit,
) {
    val isArtist = item is ArtistItem
    val subtitle = when (item) {
        is SongItem -> item.artists.joinToString(", ") { it.name }.ifBlank { "Song" }
        is PlaylistItem -> item.author?.name ?: "Playlist"
        is AlbumItem -> item.artists.joinToString(", ") { it.name }.ifBlank { "Album" }
        is ArtistItem -> "Artist"
        else -> ""
    }

    Column(
        modifier = Modifier
            .width(136.dp)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = upgradeMusicArtUrl(item.thumbnail, 600),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(136.dp)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(14.dp))
                .background(Color(0xFF181818)),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = item.title,
            color = ZenkaiTokens.TextPrimaryCard,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = ZenkaiTokens.TextSubtitle,
                fontFamily = ZenkaiInterFontFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
