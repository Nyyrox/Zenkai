package com.nyyrox.aniverse.ui2.music

import android.graphics.Bitmap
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MusicCollectionKind { PLAYLIST, ALBUM, ARTIST }

data class MusicCollectionRequest(
    val id: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val kind: MusicCollectionKind,
)

/**
 * Pure monochrome Mochy-style Playlist / Album / Artist screen.
 * Stops playlists/albums/artists from trying to play as a single track,
 * with Play All, Shuffle, Play Next, and Add to Queue actions.
 */
@Composable
fun MusicCollectionScreen(
    request: MusicCollectionRequest,
    hasMiniPlayer: Boolean = false,
    onBack: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>, Int) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
    onOpenCollection: (MusicCollectionRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalZenkaiHaptics.current

    var isLoading by remember(request.id, request.kind) { mutableStateOf(true) }
    var errorMsg by remember(request.id, request.kind) { mutableStateOf<String?>(null) }
    var headerTitle by remember(request.id) { mutableStateOf(request.title) }
    var headerSubtitle by remember(request.id) { mutableStateOf(request.subtitle) }
    var headerArt by remember(request.id) { mutableStateOf(request.imageUrl) }
    var tracks by remember(request.id, request.kind) { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var relatedAlbums by remember(request.id, request.kind) { mutableStateOf<List<MusicCollectionRequest>>(emptyList()) }
    var washColor by remember(request.id) { mutableStateOf(Color(0xFF1A1A1A)) }

    LaunchedEffect(headerArt) {
        val url = headerArt ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val res = runCatching {
                ImageLoader(context).execute(ImageRequest.Builder(context).data(url).size(160).build())
            }.getOrNull()
            val bmp = (res as? SuccessResult)?.image?.toBitmap()?.copy(Bitmap.Config.ARGB_8888, false) ?: return@withContext
            val raw = Palette.from(bmp).maximumColorCount(6).generate()
                .getDarkMutedColor(0xFF1A1A1A.toInt())
            washColor = Color(ColorUtils.blendARGB(raw, 0xFF000000.toInt(), 0.45f))
        }
    }

    LaunchedEffect(request.id, request.kind) {
        isLoading = true
        errorMsg = null
        when (request.kind) {
            MusicCollectionKind.PLAYLIST -> {
                val res = MusicRepository.getPlaylist(request.id)
                val page = res.getOrNull()
                if (page != null) {
                    headerTitle = page.playlist.title.ifBlank { request.title }
                    headerSubtitle = page.playlist.author?.name ?: request.subtitle.ifBlank { "Playlist" }
                    headerArt = page.playlist.thumbnail?.takeIf { it.isNotBlank() } ?: request.imageUrl
                    tracks = page.items.items.filterIsInstance<SongItem>().map { it.toMusicTrack(headerArt) }
                } else {
                    errorMsg = "Couldn't load playlist."
                }
            }
            MusicCollectionKind.ALBUM -> {
                val res = MusicRepository.getAlbum(request.id)
                val page = res.getOrNull()
                if (page != null) {
                    headerTitle = page.album.title.ifBlank { request.title }
                    headerSubtitle = page.album.artists.joinToString(", ") { it.name }.ifBlank { request.subtitle.ifBlank { "Album" } }
                    headerArt = page.album.thumbnail?.takeIf { it.isNotBlank() } ?: request.imageUrl
                    tracks = page.songs.map { it.toMusicTrack(headerArt) }
                } else {
                    errorMsg = "Couldn't load album."
                }
            }
            MusicCollectionKind.ARTIST -> {
                val res = MusicRepository.getArtist(request.id)
                val page = res.getOrNull()
                if (page != null) {
                    headerTitle = page.artist.title.ifBlank { request.title }
                    headerSubtitle = "Artist"
                    headerArt = page.artist.thumbnail?.takeIf { it.isNotBlank() } ?: request.imageUrl
                    val songSection = page.sections.flatMap { it.items }.filterIsInstance<SongItem>()
                    tracks = songSection.map { it.toMusicTrack() }
                    val albumSection = page.sections.flatMap { it.items }.filterIsInstance<AlbumItem>()
                    relatedAlbums = albumSection.take(12).map { alb ->
                        MusicCollectionRequest(
                            id = alb.id,
                            title = alb.title,
                            subtitle = alb.year?.toString() ?: "Album",
                            imageUrl = alb.thumbnail,
                            kind = MusicCollectionKind.ALBUM,
                        )
                    }
                } else {
                    errorMsg = "Couldn't load artist."
                }
            }
        }
        isLoading = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to washColor,
                    0.38f to Color(0xFF0A0A0A),
                    0.75f to ZenkaiTokens.Background,
                    1.0f to ZenkaiTokens.Background,
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp,
            ),
        ) {
            item(key = "top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        haptics?.play(HapticCue.TAP)
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                        )
                    }
                }
            }

            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = headerArt,
                        contentDescription = headerTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (request.kind == MusicCollectionKind.ARTIST) 168.dp else 210.dp)
                            .clip(if (request.kind == MusicCollectionKind.ARTIST) CircleShape else RoundedCornerShape(18.dp))
                            .background(Color(0xFF181818)),
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = headerTitle,
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        letterSpacing = (-0.04).em,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(headerSubtitle)
                            if (tracks.isNotEmpty()) append(" · ${tracks.size} tracks")
                        },
                        color = ZenkaiTokens.TextSubtitle,
                        fontFamily = ZenkaiInterFontFamily,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))

                    if (tracks.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White)
                                    .clickable {
                                        haptics?.play(HapticCue.PLAY)
                                        onPlayTrack(tracks.first(), tracks, 0)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                                Text("Play", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        val shuffled = tracks.shuffled()
                                        onPlayTrack(shuffled.first(), shuffled, 0)
                                    }
                                    .padding(horizontal = 22.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text("Shuffle", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }

            if (isLoading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    }
                }
            } else if (errorMsg != null) {
                item(key = "error") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        Text(errorMsg.orEmpty(), color = ZenkaiTokens.TextIconMuted, fontSize = 14.sp)
                    }
                }
            } else {
                itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    CollectionTrackRow(
                        track = track,
                        onClick = {
                            haptics?.play(HapticCue.PLAY)
                            onPlayTrack(track, tracks, idx)
                        },
                        onPlayNext = {
                            haptics?.play(HapticCue.CONFIRM)
                            onPlayNext(track)
                        },
                        onAddToQueue = {
                            haptics?.play(HapticCue.CONFIRM)
                            onAddToQueue(track)
                        },
                    )
                }

                if (relatedAlbums.isNotEmpty()) {
                    item(key = "albums_header") {
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = "Albums & Singles",
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp),
                        )
                    }
                    item(key = "albums_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(relatedAlbums, key = { it.id }) { alb ->
                                Column(
                                    modifier = Modifier
                                        .width(124.dp)
                                        .clickable {
                                            haptics?.play(HapticCue.TAP)
                                            onOpenCollection(alb)
                                        },
                                ) {
                                    AsyncImage(
                                        model = alb.imageUrl,
                                        contentDescription = alb.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(124.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF181818)),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = alb.title,
                                        color = ZenkaiTokens.TextPrimaryCard,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = alb.subtitle,
                                        color = ZenkaiTokens.TextSubtitle,
                                        fontSize = 11.sp,
                                        maxLines = 1,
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
private fun CollectionTrackRow(
    track: MusicTrack,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = ZenkaiTokens.ScreenSidePadding, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = track.imageUrl,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF181818)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = ZenkaiTokens.TextPrimaryCard,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = ZenkaiTokens.TextSubtitle,
                fontFamily = ZenkaiInterFontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = Color(0xFF18181A),
            ) {
                DropdownMenuItem(
                    text = { Text("Play now", color = Color.White) },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White) },
                    onClick = { menuExpanded = false; onClick() },
                )
                DropdownMenuItem(
                    text = { Text("Play next", color = Color.White) },
                    leadingIcon = { Icon(Icons.Rounded.QueueMusic, null, tint = Color.White) },
                    onClick = { menuExpanded = false; onPlayNext() },
                )
                DropdownMenuItem(
                    text = { Text("Add to queue", color = Color.White) },
                    leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, null, tint = Color.White) },
                    onClick = { menuExpanded = false; onAddToQueue() },
                )
            }
        }
    }
}

private fun SongItem.toMusicTrack(fallbackArt: String? = null): MusicTrack = MusicTrack(
    id = id,
    title = title,
    artist = artists.joinToString(", ") { it.name }.ifBlank { "Artist" },
    imageUrl = upgradeMusicArtUrl(thumbnail?.takeIf { it.isNotBlank() } ?: fallbackArt, 1080),
    durationSeconds = durationSeconds,
)

fun detectMusicCollectionKind(id: String, subtitle: String): MusicCollectionKind? {
    val sub = subtitle.lowercase()
    return when {
        id.startsWith("VL") || id.startsWith("PL") || id.startsWith("OLAK") || id.startsWith("RD") || sub.contains("playlist") ->
            MusicCollectionKind.PLAYLIST
        id.startsWith("MPREb") || sub.contains("album") ->
            MusicCollectionKind.ALBUM
        (id.startsWith("UC") && id.length >= 20) || sub == "artist" ->
            MusicCollectionKind.ARTIST
        else -> null
    }
}
