package com.nyyrox.aniverse.ui2.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.components.ZenkaiMediaOptionsSheet
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.delay

enum class MusicAppTab { HOME, SEARCH, LIBRARY }

private data class MoodTile(val title: String, val query: String, val tint: Color)

private val MoodTiles = listOf(
    MoodTile("Chill", "chill vibes playlist", Color(0xFF45546B)),
    MoodTile("Commute", "commute roadtrip songs", Color(0xFF6B5D2E)),
    MoodTile("Energize", "energize upbeat music", Color(0xFF5C583E)),
    MoodTile("Feel good", "feel good happy songs", Color(0xFF3E634D)),
    MoodTile("Focus", "deep focus lofi study", Color(0xFF44484F)),
    MoodTile("Gaming", "gaming edm phonk playlist", Color(0xFF3B5A49)),
    MoodTile("Party", "party dance hits", Color(0xFF5A4070)),
    MoodTile("Romance", "romantic love songs", Color(0xFF6E3B3B)),
    MoodTile("Sad", "sad emotional songs", Color(0xFF444447)),
    MoodTile("Sleep", "sleep ambient calm", Color(0xFF4D3F6B)),
    MoodTile("Workout", "workout gym music", Color(0xFF6E4B32)),
)

private val GenreTiles = listOf(
    MoodTile("African", "african afrobeats playlist", Color(0xFF3E633E)),
    MoodTile("Arabic", "arabic hits playlist", Color(0xFF6B4832)),
    MoodTile("Bengali", "bengali songs playlist", Color(0xFF636045)),
    MoodTile("Bhojpuri", "bhojpuri hits playlist", Color(0xFF5A3B6B)),
    MoodTile("Carnatic classical", "carnatic classical music", Color(0xFF6B4B3E)),
    MoodTile("Classical", "classical music playlist", Color(0xFF4F545C)),
    MoodTile("Country & Americana", "country americana playlist", Color(0xFF3E4B6E)),
    MoodTile("Dance & electronic", "dance electronic edm", Color(0xFF2E5461)),
    MoodTile("Decades", "90s 2000s greatest hits", Color(0xFF45664C)),
    MoodTile("Desi hip-hop", "desi hip hop rap", Color(0xFF4A4A4F)),
    MoodTile("Devotional", "devotional bhajan playlist", Color(0xFF6B5038)),
    MoodTile("Family", "family kids songs playlist", Color(0xFF3D5C6E)),
    MoodTile("Folk & acoustic", "folk acoustic songs", Color(0xFF3E6642)),
    MoodTile("Ghazal/sufi", "ghazal sufi music", Color(0xFF3B5A66)),
    MoodTile("Hip-hop", "hip hop rap hits", Color(0xFF6E432C)),
    MoodTile("Indian indie", "indian indie music", Color(0xFF4D5259)),
    MoodTile("Indian pop", "indian pop hits", Color(0xFF496649)),
    MoodTile("Indie & alternative", "indie alternative music", Color(0xFF4A594B)),
    MoodTile("J-Pop", "jpop hits playlist", Color(0xFF634270)),
    MoodTile("Jazz", "jazz classics playlist", Color(0xFF46526B)),
    MoodTile("K-Pop", "kpop hits playlist", Color(0xFF504875)),
    MoodTile("Kannada", "kannada hits playlist", Color(0xFF6E602E)),
    MoodTile("Latin", "latin reggaeton hits", Color(0xFF6B5D2E)),
    MoodTile("Malayalam", "malayalam hits playlist", Color(0xFF385E3D)),
    MoodTile("Marathi", "marathi hits playlist", Color(0xFF53406E)),
    MoodTile("Metal", "metal rock playlist", Color(0xFF454549)),
    MoodTile("Monsoon", "monsoon rain songs", Color(0xFF5E5A3E)),
    MoodTile("Pop", "pop top hits playlist", Color(0xFF613E6B)),
    MoodTile("Punjabi", "punjabi hits playlist", Color(0xFF6E482E)),
    MoodTile("R&B & soul", "rnb soul playlist", Color(0xFF573B6E)),
    MoodTile("Reggae & caribbean", "reggae caribbean hits", Color(0xFF5A593E)),
    MoodTile("Rock", "rock classics hits", Color(0xFF6E3535)),
    MoodTile("Tamil", "tamil hits playlist", Color(0xFF693535)),
    MoodTile("Telugu", "telugu hits playlist", Color(0xFF573D6B)),
    MoodTile("Anime OST", "anime ost openings", Color(0xFF4B4270)),
)

/**
 * Full standalone Music App mode inside Zenkai (Home, Search with Moods & Genres, Library).
 * Switches the bottom dock to Music tabs + Z icon to return to the main Zenkai app.
 */
@Composable
fun MusicAppModeScreen(
    activeTab: MusicAppTab,
    musicState: MusicPlayerState,
    hasMiniPlayer: Boolean,
    onPlayTrack: (MusicTrack, List<MusicTrack>, Int) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
    onOpenCollection: (MusicCollectionRequest) -> Unit,
    onOpenMusicSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = activeTab,
        modifier = modifier.fillMaxSize().background(ZenkaiTokens.Background),
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "music_app_tab",
    ) { tab ->
        when (tab) {
            MusicAppTab.HOME -> MusicAppHomeTab(
                musicState = musicState,
                hasMiniPlayer = hasMiniPlayer,
                onPlayTrack = onPlayTrack,
                onOpenCollection = onOpenCollection,
                onOpenMusicSettings = onOpenMusicSettings,
            )
            MusicAppTab.SEARCH -> MusicAppSearchTab(
                hasMiniPlayer = hasMiniPlayer,
                onPlayTrack = onPlayTrack,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onOpenCollection = onOpenCollection,
                onOpenMusicSettings = onOpenMusicSettings,
            )
            MusicAppTab.LIBRARY -> MusicAppLibraryTab(
                musicState = musicState,
                hasMiniPlayer = hasMiniPlayer,
                onPlayTrack = onPlayTrack,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onOpenMusicSettings = onOpenMusicSettings,
            )
        }
    }
}

private data class ModeSection(val title: String, val items: List<YTItem>)

private var cachedMusicHomeSections: List<ModeSection> = emptyList()

@Composable
private fun MusicAppHomeTab(
    musicState: MusicPlayerState,
    hasMiniPlayer: Boolean,
    onPlayTrack: (MusicTrack, List<MusicTrack>, Int) -> Unit,
    onOpenCollection: (MusicCollectionRequest) -> Unit,
    onOpenMusicSettings: () -> Unit,
) {
    val haptics = LocalZenkaiHaptics.current
    val monochromeVerified by MonochromeSessionManager.hasValidSession.collectAsState()
    var reloadToken by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(cachedMusicHomeSections.isEmpty()) }
    var sections by remember { mutableStateOf(cachedMusicHomeSections) }

    LaunchedEffect(reloadToken) {
        if (reloadToken == 0 && cachedMusicHomeSections.isNotEmpty()) {
            sections = cachedMusicHomeSections
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        val combined = mutableListOf<ModeSection>()
        MusicRepository.getHome().getOrNull()?.sections?.forEach { s ->
            if (s.items.isNotEmpty()) combined.add(ModeSection(s.title ?: "For you", s.items))
        }
        MusicRepository.getCharts().getOrNull()?.sections?.forEach { s ->
            if (s.items.isNotEmpty()) combined.add(ModeSection(s.title ?: "Charts", s.items))
        }
        if (combined.isNotEmpty()) {
            cachedMusicHomeSections = combined
            sections = combined
        }
        isLoading = false
    }

    val heroSong = sections.flatMap { it.items }.filterIsInstance<SongItem>().firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp),
    ) {
        item(key = "home_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        painter = painterResource(R.drawable.zenkai_mark),
                        contentDescription = "Zenkai Music",
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = "Music",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        letterSpacing = (-0.05).em,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { haptics?.play(HapticCue.TAP); onOpenMusicSettings() }) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = "Sources & Monochrome",
                            tint = if (monochromeVerified) Color.White else Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    IconButton(onClick = { haptics?.play(HapticCue.TAP); reloadToken++ }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                }
            }
        }

        if (heroSong != null) {
            item(key = "speed_dial_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp)
                        .height(220.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF141414))
                        .clickable {
                            haptics?.play(HapticCue.PLAY)
                            val t = heroSong.toTrack()
                            onPlayTrack(t, listOf(t), 0)
                        },
                ) {
                    AsyncImage(
                        model = upgradeMusicArtUrl(heroSong.thumbnail, 1080),
                        contentDescription = heroSong.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.45f to Color.Black.copy(alpha = 0.45f),
                                    1.0f to Color.Black.copy(alpha = 0.90f),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
                    ) {
                        Text(
                            text = if (monochromeVerified) "Monochrome FLAC ready" else "Featured pick",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = heroSong.title,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Text("Play", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (musicState.queue.isNotEmpty()) {
            item(key = "recent_header") {
                Text(
                    text = "Recently Played",
                    color = Color.White.copy(alpha = 0.88f),
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
                )
            }
            item(key = "recent_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(musicState.queue.distinctBy { it.id }.take(12), key = { "rp_${it.id}" }) { track ->
                        Column(
                            modifier = Modifier
                                .width(126.dp)
                                .clickable {
                                    val idx = musicState.queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    onPlayTrack(track, musicState.queue, idx)
                                },
                        ) {
                            AsyncImage(
                                model = track.highResImageUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(126.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF181818)),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(track.title, color = ZenkaiTokens.TextPrimaryCard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = ZenkaiTokens.TextSubtitle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }

        if (isLoading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
        } else {
            items(sections, key = { "sec_${it.title}_${it.items.firstOrNull()?.id}" }) { sec ->
                val secSongs = sec.items.filterIsInstance<SongItem>().map { it.toTrack() }
                Column(modifier = Modifier.padding(bottom = 18.dp)) {
                    Text(
                        text = sec.title,
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = (-0.03).em,
                        modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(sec.items, key = { it.id }) { item ->
                            val isArtist = item is ArtistItem
                            val sub = when (item) {
                                is SongItem -> item.artists.joinToString(", ") { it.name }.ifBlank { "Song" }
                                is PlaylistItem -> item.author?.name ?: "Playlist"
                                is AlbumItem -> item.artists.joinToString(", ") { it.name }.ifBlank { "Album" }
                                is ArtistItem -> "Artist"
                                else -> ""
                            }
                            Column(
                                modifier = Modifier
                                    .width(134.dp)
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        when (item) {
                                            is SongItem -> {
                                                val idx = secSongs.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                                val t = secSongs.getOrNull(idx) ?: item.toTrack()
                                                onPlayTrack(t, secSongs.ifEmpty { listOf(t) }, idx)
                                            }
                                            is PlaylistItem -> onOpenCollection(
                                                MusicCollectionRequest(item.playlistId.ifBlank { item.id }, item.title, sub, item.thumbnail, MusicCollectionKind.PLAYLIST),
                                            )
                                            is AlbumItem -> onOpenCollection(
                                                MusicCollectionRequest(item.id, item.title, sub, item.thumbnail, MusicCollectionKind.ALBUM),
                                            )
                                            is ArtistItem -> onOpenCollection(
                                                MusicCollectionRequest(item.id, item.title, "Artist", item.thumbnail, MusicCollectionKind.ARTIST),
                                            )
                                            else -> Unit
                                        }
                                    },
                            ) {
                                AsyncImage(
                                    model = upgradeMusicArtUrl(item.thumbnail, 600),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(134.dp)
                                        .clip(if (isArtist) CircleShape else RoundedCornerShape(14.dp))
                                        .background(Color(0xFF181818)),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(item.title, color = ZenkaiTokens.TextPrimaryCard, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (sub.isNotBlank()) {
                                    Text(sub, color = ZenkaiTokens.TextSubtitle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun MusicAppSearchTab(
    hasMiniPlayer: Boolean,
    onPlayTrack: (MusicTrack, List<MusicTrack>, Int) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
    onOpenCollection: (MusicCollectionRequest) -> Unit,
    onOpenMusicSettings: () -> Unit,
) {
    val haptics = LocalZenkaiHaptics.current
    var query by remember { mutableStateOf("") }
    var selectedMoodTile by remember { mutableStateOf<MoodTile?>(null) }
    var searching by remember { mutableStateOf(false) }
    var songResults by remember { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var playlistResults by remember { mutableStateOf<List<MusicCollectionRequest>>(emptyList()) }

    if (selectedMoodTile != null) {
        val tile = selectedMoodTile!!
        MusicMoodDetailScreen(
            title = tile.title,
            baseQuery = tile.query,
            tint = tile.tint,
            hasMiniPlayer = hasMiniPlayer,
            onBack = { selectedMoodTile = null },
            onOpenCollection = onOpenCollection,
        )
        return
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            songResults = emptyList()
            playlistResults = emptyList()
            searching = false
            return@LaunchedEffect
        }
        delay(280L)
        searching = true
        val sRes = MusicRepository.search(q, SearchFilter.SONGS).getOrNull()?.items.orEmpty()
        val pRes = MusicRepository.search(q, SearchFilter.COMMUNITY_PLAYLISTS).getOrNull()?.items.orEmpty()
        songResults = sRes.filterIsInstance<SongItem>().map { it.toTrack() }
        playlistResults = pRes.filterIsInstance<PlaylistItem>().map {
            MusicCollectionRequest(it.playlistId.ifBlank { it.id }, it.title, it.author?.name ?: "Playlist", it.thumbnail, MusicCollectionKind.PLAYLIST)
        }
        searching = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ZenkaiTokens.Background).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp),
    ) {
        item(key = "search_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Search",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = (-0.05).em,
                )
                IconButton(onClick = onOpenMusicSettings) {
                    Icon(Icons.Rounded.VerifiedUser, "Music sources", tint = Color.White.copy(alpha = 0.72f))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
                    .height(50.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1A1A1C))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search for tracks, albums, lyrics...", color = Color.White.copy(alpha = 0.45f), fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        cursorBrush = SolidColor(Color.White),
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = ZenkaiInterFontFamily),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, "Clear", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (query.trim().length >= 2) {
            if (searching) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                }
            } else {
                if (songResults.isNotEmpty()) {
                    item {
                        Text("Songs", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp))
                    }
                    items(songResults, key = { "sr_${it.id}" }) { track ->
                        MusicModeTrackRow(
                            track = track,
                            onPlay = { onPlayTrack(track, songResults, songResults.indexOf(track).coerceAtLeast(0)) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                        )
                    }
                }
                if (playlistResults.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(14.dp))
                        Text("Playlists", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp))
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(playlistResults, key = { it.id }) { pl ->
                                Column(
                                    modifier = Modifier.width(126.dp).clickable { onOpenCollection(pl) },
                                ) {
                                    AsyncImage(
                                        model = upgradeMusicArtUrl(pl.imageUrl, 600),
                                        contentDescription = pl.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(126.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF181818)),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(pl.title, color = ZenkaiTokens.TextPrimaryCard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "moods_title") {
                Text(
                    text = "Moods & moments",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp),
                )
            }
            items(MoodTiles.chunked(2), key = { "m_${it.first().title}" }) { pair ->
                MoodPairRow(pair) { tile ->
                    haptics?.play(HapticCue.TAP)
                    selectedMoodTile = tile
                }
            }
            item(key = "genres_title") {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Genres",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp),
                )
            }
            items(GenreTiles.chunked(2), key = { "g_${it.first().title}" }) { pair ->
                MoodPairRow(pair) { tile ->
                    haptics?.play(HapticCue.TAP)
                    selectedMoodTile = tile
                }
            }
        }
    }
}

@Composable
private fun MoodPairRow(pair: List<MoodTile>, onClick: (MoodTile) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        pair.forEach { tile ->
            val cachedPair = MusicExploreCache.tileCovers[tile.title]
            var cover1 by remember(tile.title) { mutableStateOf(cachedPair?.first) }
            var cover2 by remember(tile.title) { mutableStateOf(cachedPair?.second) }

            LaunchedEffect(tile.title) {
                if (cachedPair != null && (cachedPair.first != null || cachedPair.second != null)) return@LaunchedEffect
                val items = MusicRepository.search(tile.query, SearchFilter.COMMUNITY_PLAYLISTS)
                    .getOrNull()?.items.orEmpty()
                val c1 = items.getOrNull(0)?.thumbnail?.let { upgradeMusicArtUrl(it, 360) }
                val c2 = items.getOrNull(1)?.thumbnail?.let { upgradeMusicArtUrl(it, 360) }
                if (c1 != null || c2 != null) {
                    MusicExploreCache.tileCovers[tile.title] = c1 to c2
                    cover1 = c1
                    cover2 = c2
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(78.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(tile.tint, tile.tint.copy(alpha = 0.36f)),
                        ),
                    )
                    .clickable { onClick(tile) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = tile.title,
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    modifier = Modifier.padding(end = 56.dp),
                )
                // Back tilted cover
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = (-18).dp, y = (-2).dp)
                        .size(44.dp)
                        .rotate(-14f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.42f)),
                ) {
                    if (cover1 != null) {
                        AsyncImage(
                            model = cover1,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                // Front tilted cover
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = 2.dp, y = 4.dp)
                        .size(46.dp)
                        .rotate(10f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f)),
                ) {
                    if (cover2 != null) {
                        AsyncImage(
                            model = cover2,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun MusicAppLibraryTab(
    musicState: MusicPlayerState,
    hasMiniPlayer: Boolean,
    onPlayTrack: (MusicTrack, List<MusicTrack>, Int) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
    onOpenMusicSettings: () -> Unit,
) {
    var filter by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    val filters = listOf("All", "Queue", "History")

    val items = musicState.queue.filter {
        search.isBlank() || it.title.contains(search, true) || it.artist.contains(search, true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ZenkaiTokens.Background).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp),
    ) {
        item(key = "lib_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Library",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = (-0.05).em,
                )
                IconButton(onClick = onOpenMusicSettings) {
                    Icon(Icons.Rounded.VerifiedUser, "Music settings", tint = Color.White.copy(alpha = 0.72f))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
                    .height(48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1A1A1C))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (search.isEmpty()) Text("Search your library", color = Color.White.copy(alpha = 0.45f), fontSize = 14.sp)
                        inner()
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filters) { f ->
                    ZenkaiChip(label = f, selected = filter == f, onClick = { filter = f })
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (items.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(vertical = 80.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Nothing here yet. Play a track from Home or Search.",
                        color = ZenkaiTokens.TextIconMuted,
                        fontSize = 14.sp,
                    )
                }
            }
        } else {
            items(items, key = { "lib_${it.id}" }) { track ->
                MusicModeTrackRow(
                    track = track,
                    onPlay = {
                        val idx = musicState.queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                        onPlayTrack(track, musicState.queue, idx)
                    },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                )
            }
        }
    }
}

@Composable
private fun MusicModeTrackRow(
    track: MusicTrack,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(start = ZenkaiTokens.ScreenSidePadding, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = track.highResImageUrl,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF181818)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, color = ZenkaiTokens.TextPrimaryCard, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Rounded.MoreVert, "Options", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(20.dp))
        }
    }
    if (menu) {
        ZenkaiMediaOptionsSheet(
            title = track.title,
            subtitle = track.artist,
            artworkUrl = track.highResImageUrl,
            onDismiss = { menu = false },
            onPlayNext = onPlayNext,
            onPlayNow = onPlay,
            onAddToQueue = onAddToQueue,
            onStartRadio = onPlay,
            onAddToLibrary = onAddToQueue,
        )
    }
}

private fun SongItem.toTrack(): MusicTrack = MusicTrack(
    id = id,
    title = title,
    artist = artists.joinToString(", ") { it.name }.ifBlank { "Music" },
    imageUrl = upgradeMusicArtUrl(thumbnail, 1080),
    durationSeconds = durationSeconds,
)
