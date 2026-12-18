package com.nyyrox.aniverse.ui.screens

import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import com.nyyrox.aniverse.data.music.DlStatus
import com.nyyrox.aniverse.data.music.DownloadRepository
import com.nyyrox.aniverse.data.music.MusicPlaylist
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.pages.*
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.music.MusicRepository
import kotlinx.coroutines.launch

private val MusicUiFont = FontFamily(Font(R.font.outfit))

private val SuggestedGenres = listOf(
    "Anime OST",
    "J-Pop",
    "Lo-Fi",
    "Bollywood",
    "Hip-Hop",
    "Phonk",
    "Chill",
    "Rock",
    "K-Pop",
    "Electronic",
    "Late Night",
    "Workout",
    "Romance",
    "Devotional",
    "Punjabi",
    "Indie",
    "Focus",
    "Party",
    "Sad Songs",
    "90s Hits",
)

private val TileColors = listOf(0xFF1DB954, 0xFFF28500, 0xFF2539B0, 0xFFE83520, 0xFF2FB0F2, 0xFF8E44AD).map { Color(it) }

private val pageCache = LruCache<String, Any>(24)

/** Loads once per key, keeps successful results, cancels when you leave or change key. */
@Suppress("UNCHECKED_CAST")
@Composable
private fun <T> Loader(
    key: String,
    fetch: suspend () -> Result<T>,
    skeleton: @Composable () -> Unit = { SkeletonFeedPlaceholder() },
    content: @Composable (T) -> Unit,
) {
    var attempt by remember(key) { mutableIntStateOf(0) }
    var result by remember(key) { mutableStateOf<Result<T>?>(pageCache.get(key)?.let { Result.success(it as T) }) }
    LaunchedEffect(key, attempt) {
        if (result?.isSuccess == true) return@LaunchedEffect
        result = null
        result = fetch().also { r -> r.getOrNull()?.let { pageCache.put(key, it) } }
    }
    val r = result
    when {
        r == null -> skeleton()
        r.isFailure -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Couldn't load. Check your connection.")
            TextButton(onClick = { attempt++ }) { Text("Retry") }
        }
        else -> content(r.getOrNull() as T)
    }
}

@Composable
private fun SkeletonBox(
    modifier: Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp),
) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.20f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = alpha)),
    )
}

@Composable
private fun SkeletonFeedPlaceholder() {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SkeletonBox(Modifier.width(160.dp).height(22.dp), RoundedCornerShape(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Column(Modifier.width(120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.size(120.dp), RoundedCornerShape(12.dp))
                    SkeletonBox(Modifier.fillMaxWidth(0.85f).height(12.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.fillMaxWidth(0.55f).height(10.dp), RoundedCornerShape(4.dp))
                }
            }
        }
        SkeletonBox(Modifier.width(140.dp).height(20.dp), RoundedCornerShape(6.dp))
        repeat(5) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.size(48.dp), RoundedCornerShape(8.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBox(Modifier.fillMaxWidth(0.65f).height(14.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.fillMaxWidth(0.4f).height(11.dp), RoundedCornerShape(4.dp))
                }
            }
        }
    }
}

@Composable
private fun ArtistSkeletonPlaceholder() {
    Column(Modifier.fillMaxSize().background(Color(0xFF000000))) {
        SkeletonBox(Modifier.fillMaxWidth().height(340.dp), RoundedCornerShape(0.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                SkeletonBox(Modifier.size(56.dp), CircleShape)
            }
            SkeletonBox(Modifier.fillMaxWidth().height(84.dp), RoundedCornerShape(16.dp))
            repeat(4) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBox(Modifier.size(48.dp), RoundedCornerShape(8.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonBox(Modifier.fillMaxWidth(0.6f).height(14.dp), RoundedCornerShape(4.dp))
                        SkeletonBox(Modifier.fillMaxWidth(0.35f).height(11.dp), RoundedCornerShape(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, onBack: (() -> Unit)? = null, action: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (onBack == null) 16.dp else 4.dp, end = 8.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Text(
            title,
            Modifier.weight(1f),
            fontFamily = MusicUiFont,
            fontSize = if (onBack == null) 28.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        action()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListenNowScreen(onExit: () -> Unit, open: (YTItem, List<SongItem>) -> Unit) {
    var settings by remember { mutableStateOf(false) }
    var isShuffling by remember { mutableStateOf(false) }
    var loadingMood by remember { mutableStateOf<String?>(null) }
    val recentSongs = playerValue { it.recentSongs }
    val favoriteSongs = playerValue { it.favoriteSongs }
    val playlists = playerValue { it.playlists }
    val recentSearches = playerValue { it.recentSearches }
    val topArtist = playerValue { it.topArtist }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val playlistSongs = remember(playlists) { playlists.flatMap { it.songs } }
    val tasteText = remember(favoriteSongs, playlists, recentSongs, recentSearches, topArtist) {
        buildString {
            favoriteSongs.forEach { append(it.title).append(' ').append(it.artists.joinToString { a -> a.name }).append(' ') }
            playlists.forEach { append(it.name).append(' ') }
            playlistSongs.forEach { append(it.title).append(' ').append(it.artists.joinToString { a -> a.name }).append(' ') }
            recentSongs.take(8).forEach { append(it.title).append(' ').append(it.artists.joinToString { a -> a.name }).append(' ') }
            recentSearches.forEach { append(it).append(' ') }
            if (!topArtist.isNullOrBlank()) append(topArtist)
        }.lowercase()
    }
    val personalizedMoods = remember(tasteText) {
        if (tasteText.isBlank()) CuratedMoodSpecs
        else CuratedMoodSpecs.sortedByDescending { mood ->
            val words = (mood.title + " " + mood.query).lowercase().split(" ").filter { it.length >= 3 }
            words.count { tasteText.contains(it) }
        }
    }

    fun playMood(mood: MoodSpec) {
        if (loadingMood != null) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            loadingMood = mood.title
            MusicRepository.search(mood.query, SearchFilter.SONGS)
                .onSuccess { page ->
                    val songs = page.items.filterIsInstance<SongItem>().shuffled()
                    if (songs.isNotEmpty()) MusicRepository.playSong(songs.first(), songs)
                }
            loadingMood = null
        }
    }

    var topArtistSongs by remember(topArtist) { mutableStateOf<List<SongItem>>(emptyList()) }
    LaunchedEffect(topArtist) {
        if (!topArtist.isNullOrBlank()) {
            MusicRepository.search("$topArtist top songs", SearchFilter.SONGS)
                .onSuccess { page ->
                    topArtistSongs = page.items.filterIsInstance<SongItem>().take(8)
                }
        } else {
            topArtistSongs = emptyList()
        }
    }

    var recommendedSongs by remember(favoriteSongs.size, playlistSongs.size, recentSongs.size, topArtist) {
        mutableStateOf<List<SongItem>>(emptyList())
    }
    LaunchedEffect(favoriteSongs.size, playlistSongs.size, recentSongs.size, topArtist) {
        val seedSongs = (favoriteSongs + playlistSongs + recentSongs).distinctBy { it.id }
        val seedQuery = when {
            seedSongs.isNotEmpty() -> {
                val pick = seedSongs.first()
                val art = pick.artists.firstOrNull()?.name.orEmpty()
                listOf(art, pick.title, "mix").filter { it.isNotBlank() }.joinToString(" ")
            }
            !topArtist.isNullOrBlank() -> "$topArtist similar songs"
            else -> null
        }
        if (seedQuery != null) {
            MusicRepository.search(seedQuery, SearchFilter.SONGS).onSuccess { page ->
                val seenIds = seedSongs.map { it.id }.toSet()
                val fetched = page.items.filterIsInstance<SongItem>()
                val fresh = fetched.filter { it.id !in seenIds }
                recommendedSongs = (fresh + fetched).distinctBy { it.id }.take(10)
            }
        }
    }

    fun playRandomShuffle(homeSections: List<Section>) {
        if (isShuffling) return
        scope.launch {
            isShuffling = true
            val homeSongs = homeSections.flatMap { it.items }.filterIsInstance<SongItem>()
            val personalPool = (favoriteSongs + playlistSongs + recentSongs + recommendedSongs + topArtistSongs)
                .distinctBy { it.id }
            val pool = (if (personalPool.size >= 4) personalPool else (personalPool + homeSongs))
                .distinctBy { it.id }
                .shuffled()
            if (pool.isNotEmpty()) {
                MusicRepository.playSong(pool.first(), pool)
            } else {
                val moodQuery = personalizedMoods.take(4).randomOrNull()?.query ?: "${SuggestedGenres.random()} top songs"
                MusicRepository.search(moodQuery, SearchFilter.SONGS).onSuccess { page ->
                    val fetched = page.items.filterIsInstance<SongItem>().shuffled()
                    if (fetched.isNotEmpty()) MusicRepository.playSong(fetched.first(), fetched)
                }
            }
            isShuffling = false
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF000000))) {
        Header("Music", onExit) {
            IconButton({ settings = true }) { Icon(Icons.Default.Tune, "Music settings") }
        }
        // Top Genre Chips on Home (Apple Music style, pure OLED, no gradients)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SuggestedGenres) { genre ->
                val isLoadingThis = loadingMood == genre
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF161618))
                        .clickable {
                            if (loadingMood == null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    loadingMood = genre
                                    MusicRepository.search("$genre top songs", SearchFilter.SONGS)
                                        .onSuccess { page ->
                                            val songs = page.items.filterIsInstance<SongItem>().shuffled()
                                            if (songs.isNotEmpty()) MusicRepository.playSong(songs.first(), songs)
                                        }
                                    loadingMood = null
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = if (isLoadingThis) "Loading..." else genre,
                        color = Color.White,
                        fontFamily = MusicUiFont,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
        Loader("home", { MusicRepository.getHome() }) { home ->
            val currentId = playerValue { it.currentSong?.id }
            val sections = home.sections
            LazyColumn(Modifier.fillMaxSize().background(Color(0xFF000000)), contentPadding = PaddingValues(bottom = 16.dp)) {
                // Quick Random Shuffle + Continue Listening
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { playRandomShuffle(sections) },
                            enabled = !isShuffling,
                        ) {
                            if (isShuffling) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Shuffle, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Random Shuffle", fontSize = 13.sp)
                        }
                        if (recentSongs.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { MusicRepository.playSong(recentSongs.first(), recentSongs) },
                            ) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Resume", fontSize = 13.sp)
                            }
                        }
                    }
                }

                // Apple Music-style Tall "Moods for You" Cards (solid colors, no gradients)
                item {
                    Column {
                        Text(
                            "Moods for You",
                            Modifier.padding(16.dp, 12.dp, 16.dp, 10.dp),
                            fontFamily = MusicUiFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(personalizedMoods) { mood ->
                                val isLoadingThis = loadingMood == mood.title
                                Box(
                                    modifier = Modifier
                                        .width(172.dp)
                                        .height(228.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(mood.bgColor)
                                        .clickable { playMood(mood) },
                                ) {
                                    MoodArtwork(
                                        artType = mood.artType,
                                        lineColor = mood.lineColor,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(164.dp)
                                            .align(Alignment.TopCenter),
                                        showCornerWave = false,
                                    )
                                    if (isLoadingThis) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(26.dp).align(Alignment.Center),
                                            strokeWidth = 2.5.dp,
                                            color = Color.White,
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                    ) {
                                        Text(
                                            text = "Mood for You",
                                            fontSize = 11.sp,
                                            color = Color(0xCCFFFFFF),
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = mood.title,
                                            color = Color.White,
                                            fontFamily = MusicUiFont,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = mood.subtitle,
                                            fontSize = 11.5.sp,
                                            color = Color(0xCCFFFFFF),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (recentSongs.isNotEmpty()) {
                    item {
                        Text(
                            "Continue Listening",
                            Modifier.padding(16.dp, 14.dp, 16.dp, 8.dp),
                            fontFamily = MusicUiFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(recentSongs.take(10)) { song ->
                                Column(
                                    Modifier
                                        .width(136.dp)
                                        .clickable { MusicRepository.playSong(song, recentSongs) },
                                ) {
                                    Art(song.thumbnail, Modifier.size(136.dp), RoundedCornerShape(10.dp))
                                    Text(
                                        song.title,
                                        Modifier.padding(top = 6.dp),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (song.id == currentId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        subtitle(song),
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (recommendedSongs.isNotEmpty()) {
                    item {
                        Text(
                            "Recommended for You",
                            Modifier.padding(16.dp, 18.dp, 16.dp, 8.dp),
                            fontFamily = MusicUiFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    items(recommendedSongs.take(6)) { song ->
                        SongRow(song, song.id == currentId) { MusicRepository.playSong(song, recommendedSongs) }
                    }
                }

                if (!topArtist.isNullOrBlank() && topArtistSongs.isNotEmpty()) {
                    item {
                        Text(
                            "Top Songs · $topArtist",
                            Modifier.padding(16.dp, 18.dp, 16.dp, 8.dp),
                            fontFamily = MusicUiFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    items(topArtistSongs.take(5)) { song ->
                        SongRow(song, song.id == currentId) { MusicRepository.playSong(song, topArtistSongs) }
                    }
                }

                sections.forEach { section ->
                    val songs = section.items.filterIsInstance<SongItem>()
                    val links = section.items.filterIsInstance<BrowseLink>()
                    section.title?.takeIf { it.isNotBlank() }?.let {
                        item {
                            Text(
                                it,
                                Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp),
                                fontFamily = MusicUiFont,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    when (section.items.size) {
                        links.size -> item { Chips(links, open) }
                        songs.size -> items(songs.take(10)) { s -> SongRow(s, s.id == currentId) { open(s, songs) } }
                        else -> item {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(section.items) { item ->
                                    Column(Modifier.width(144.dp).clickable { open(item, songs) }) {
                                        Art(item.thumbnail, Modifier.size(144.dp), if (item is ArtistItem) CircleShape else RoundedCornerShape(10.dp))
                                        Text(item.title, Modifier.padding(top = 6.dp), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(subtitle(item), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (settings) MusicSettingsScreen(onDismiss = { settings = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MusicSettingsSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        val currentQuality = playerValue { it.audioQuality }
        val extraMotion = playerValue { it.extraMotionEffects }
        val autoQueue = playerValue { it.autoPlayRelated }
        val sleepRem = playerValue { it.sleepTimerRemainingSec }
        val speed = playerValue { it.playbackSpeed }

        LazyColumn(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            item {
                Text(
                    "Music Settings",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    fontFamily = MusicUiFont,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            item {
                Text(
                    "SLEEP TIMER",
                    Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val timerOptions = listOf(null to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m")
                    items(timerOptions) { (mins, label) ->
                        val active = if (mins == null) sleepRem == null else sleepRem != null && kotlin.math.abs((sleepRem / 60) - mins) <= 1
                        FilterChip(
                            selected = active,
                            onClick = { MusicRepository.setSleepTimerMinutes(mins) },
                            label = {
                                Text(if (mins != null && active && sleepRem != null) "${(sleepRem + 59) / 60}m" else label)
                            },
                        )
                    }
                }
            }

            item {
                Text(
                    "PLAYBACK SPEED",
                    Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(listOf(0.75f, 1.0f, 1.25f, 1.5f)) { spd ->
                        FilterChip(
                            selected = kotlin.math.abs(speed - spd) < 0.05f,
                            onClick = { MusicRepository.setPlaybackSpeed(spd) },
                            label = { Text("${spd}x") },
                        )
                    }
                }
            }

            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(
                    "AUDIO QUALITY",
                    Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            items(
                listOf(
                    AudioQuality.AUTO to "Adaptive bitrate",
                    AudioQuality.HIGH to "Highest Opus / AAC stream",
                    AudioQuality.LOW to "Data saver audio",
                    AudioQuality.MP4 to "Prefer MP4 / M4A container",
                )
            ) { (q, desc) ->
                ListItem(
                    headlineContent = { Text(q.name) },
                    supportingContent = { Text(desc, fontSize = 12.sp) },
                    trailingContent = { if (q == currentQuality) Icon(Icons.Default.Check, "Selected", tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { MusicRepository.setAudioQuality(q) },
                )
            }

            item {
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                ListItem(
                    headlineContent = { Text("Beat & Motion Effects") },
                    supportingContent = { Text("Dynamic poster gradient pulse & ambient motion", fontSize = 12.sp) },
                    trailingContent = {
                        Switch(checked = extraMotion, onCheckedChange = { MusicRepository.setExtraMotionEffects(it) })
                    },
                    modifier = Modifier.clickable { MusicRepository.setExtraMotionEffects(!extraMotion) },
                )
                ListItem(
                    headlineContent = { Text("Auto-Play Similar Tracks") },
                    supportingContent = { Text("Queue related songs when playing a single track", fontSize = 12.sp) },
                    trailingContent = {
                        Switch(checked = autoQueue, onCheckedChange = { MusicRepository.setAutoPlayRelated(it) })
                    },
                    modifier = Modifier.clickable { MusicRepository.setAutoPlayRelated(!autoQueue) },
                )
                ListItem(
                    headlineContent = { Text("Clear Listening History", color = MaterialTheme.colorScheme.error) },
                    supportingContent = { Text("Reset Continue Listening & Top Artist", fontSize = 12.sp) },
                    leadingContent = { Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        MusicRepository.clearHistory()
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
internal fun DownloadsLibraryScreen(open: (YTItem, List<SongItem>) -> Unit) {
    val dlMap by DownloadRepository.state.collectAsState()
    val favorites = playerValue { it.favoriteSongs }
    val playlists = playerValue { it.playlists }
    val currentId = playerValue { it.currentSong?.id }
    val haptic = LocalHapticFeedback.current
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0=Downloads, 1=Favorites, 2=Playlists
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var expandedPlaylistId by remember { mutableStateOf<String?>(null) }

    val activeDownloads = remember(dlMap) {
        dlMap.values.filter { it.status == DlStatus.RUNNING || it.status == DlStatus.QUEUED }
    }
    val completedSongs = remember(dlMap) {
        dlMap.values.filter { it.status == DlStatus.DONE }.map { it.song }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF000000))) {
        Header("Library") {
            IconButton({ showCreateDialog = true }) {
                Icon(Icons.Default.Add, "New playlist", tint = Color.White)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("Downloads (${completedSongs.size})") },
                )
            }
            item {
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("Favorites (${favorites.size})") },
                )
            }
            item {
                FilterChip(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    label = { Text("Playlists (${playlists.size})") },
                )
            }
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            when (tab) {
                0 -> {
                    if (activeDownloads.isNotEmpty()) {
                        item {
                            Text(
                                "Downloading",
                                Modifier.padding(16.dp, 12.dp, 16.dp, 6.dp),
                                fontFamily = MusicUiFont,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        items(activeDownloads, key = { it.song.id }) { dl ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Art(dl.song.thumbnail, Modifier.size(48.dp))
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(dl.song.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { dl.progress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                                        color = Color.White,
                                        trackColor = Color(0x28FFFFFF),
                                    )
                                }
                                IconButton({ DownloadRepository.cancel(dl.song.id) }) {
                                    Icon(Icons.Default.Close, "Cancel", tint = Color(0xAAFFFFFF))
                                }
                            }
                        }
                    }
                    if (completedSongs.isNotEmpty()) {
                        item {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        MusicRepository.playSong(completedSongs.first(), completedSongs)
                                    },
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play Offline")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val sh = completedSongs.shuffled()
                                        MusicRepository.playSong(sh.first(), sh)
                                    },
                                ) {
                                    Icon(Icons.Default.Shuffle, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                            }
                        }
                        items(completedSongs, key = { it.id }) { song ->
                            SongRow(song, song.id == currentId) { open(song, completedSongs) }
                        }
                    } else if (activeDownloads.isEmpty()) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Default.Download, null, Modifier.size(42.dp), tint = Color(0x55FFFFFF))
                                Spacer(Modifier.height(10.dp))
                                Text("No offline downloads yet", color = Color(0xCCFFFFFF), fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Use the 3-dot menu on any track or enable Auto-Download on Wi-Fi in Settings.",
                                    color = Color(0x77FFFFFF),
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (favorites.isNotEmpty()) {
                        item {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(onClick = { MusicRepository.playSong(favorites.first(), favorites) }) {
                                    Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play Liked")
                                }
                                OutlinedButton(onClick = {
                                    val sh = favorites.shuffled()
                                    MusicRepository.playSong(sh.first(), sh)
                                }) {
                                    Icon(Icons.Default.Shuffle, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                            }
                        }
                        items(favorites, key = { it.id }) { song ->
                            SongRow(song, song.id == currentId) { open(song, favorites) }
                        }
                    } else {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Default.FavoriteBorder, null, Modifier.size(42.dp), tint = Color(0x55FFFFFF))
                                Spacer(Modifier.height(10.dp))
                                Text("No liked songs yet", color = Color(0xCCFFFFFF), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        OutlinedButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create New Playlist")
                        }
                    }
                    if (playlists.isEmpty()) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Default.QueueMusic, null, Modifier.size(42.dp), tint = Color(0x55FFFFFF))
                                Spacer(Modifier.height(10.dp))
                                Text("No playlists yet", color = Color(0xCCFFFFFF), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        playlists.forEach { pl ->
                            item(key = "pl-${pl.id}") {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF0A0A0C))
                                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                                        .clickable {
                                            expandedPlaylistId = if (expandedPlaylistId == pl.id) null else pl.id
                                        }
                                        .padding(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val cover = pl.songs.firstOrNull()?.thumbnail
                                        if (cover != null) {
                                            Art(cover, Modifier.size(52.dp), RoundedCornerShape(8.dp))
                                        } else {
                                            Box(
                                                Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x18FFFFFF)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Default.QueueMusic, null, tint = Color(0xAAFFFFFF))
                                            }
                                        }
                                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                            Text(pl.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            Text("${pl.songs.size} tracks", color = Color(0x88FFFFFF), fontSize = 12.sp)
                                        }
                                        if (pl.songs.isNotEmpty()) {
                                            IconButton({ MusicRepository.playSong(pl.songs.first(), pl.songs) }) {
                                                Icon(Icons.Default.PlayArrow, "Play", tint = Color.White)
                                            }
                                        }
                                        IconButton({ MusicRepository.deletePlaylist(pl.id) }) {
                                            Icon(Icons.Default.DeleteOutline, "Delete", tint = Color(0x88FFFFFF))
                                        }
                                    }
                                    if (expandedPlaylistId == pl.id && pl.songs.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        pl.songs.forEach { s ->
                                            SongRow(s, s.id == currentId) { open(s, pl.songs) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            MusicRepository.createPlaylist(newPlaylistName.trim())
                            newPlaylistName = ""
                            showCreateDialog = false
                            tab = 2
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
internal fun BrowseScreen(open: (YTItem, List<SongItem>) -> Unit) {
    var charts by rememberSaveable { mutableStateOf(true) }
    var selectedMoodTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedMoodQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var isPlayingRandom by remember { mutableStateOf(false) }
    var moodCovers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (moodCovers.isEmpty()) {
            CuratedMoodSpecs.forEach { mood ->
                launch {
                    MusicRepository.search(mood.query, SearchFilter.SONGS).onSuccess { page ->
                        val thumb = page.items.filterIsInstance<SongItem>().firstOrNull()?.thumbnail
                        val hd = MusicRepository.highResArtworkUrl(thumb)
                        if (!hd.isNullOrBlank()) {
                            moodCovers = moodCovers + (mood.title to hd)
                        }
                    }
                }
            }
        }
    }

    fun playRandomForQuery(query: String) {
        if (isPlayingRandom) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            isPlayingRandom = true
            MusicRepository.search(query, SearchFilter.SONGS)
                .onSuccess { page ->
                    val songs = page.items.filterIsInstance<SongItem>().shuffled()
                    if (songs.isNotEmpty()) {
                        MusicRepository.playSong(songs.first(), songs)
                    }
                }
            isPlayingRandom = false
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF000000))) {
        Header(
            selectedMoodTitle ?: "Explore",
            onBack = if (selectedMoodTitle != null) ({ selectedMoodTitle = null; selectedMoodQuery = null }) else null,
        ) {
            FilledTonalButton(
                onClick = {
                    val mood = CuratedMoodSpecs.random()
                    val q = selectedMoodQuery ?: mood.query
                    if (selectedMoodTitle == null) {
                        selectedMoodTitle = mood.title
                        selectedMoodQuery = mood.query
                    }
                    playRandomForQuery(q)
                },
                enabled = !isPlayingRandom,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                if (isPlayingRandom) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Shuffle, null, Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(selectedMoodTitle?.let { "Random $it" } ?: "Random Mix", fontSize = 12.sp)
            }
        }

        val activeQuery = selectedMoodQuery
        if (activeQuery != null) {
            InfiniteGenreSongsList(query = activeQuery, open = open)
        } else {
            LazyColumn(Modifier.fillMaxSize().background(Color(0xFF000000)), contentPadding = PaddingValues(bottom = 24.dp)) {
                // Apple Music-style 2-column square Mood & Activity grid on Dark OLED
                item {
                    val rows = CuratedMoodSpecs.chunked(2)
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { mood ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedMoodTitle = mood.title
                                                selectedMoodQuery = mood.query
                                            },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(mood.bgColor)
                                                .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(14.dp)),
                                        ) {
                                            val cover = moodCovers[mood.title]
                                            if (!cover.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = cover,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            // Lighter solid semi-transparent tint over cover artwork (no gradient, no overlay icon)
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(mood.bgColor.copy(alpha = 0.42f)),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color(0x22000000)),
                                            )
                                        }
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            text = mood.title,
                                            color = Color.White,
                                            fontFamily = MusicUiFont,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                item {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(charts, { charts = true }, { Text("Charts") })
                        FilterChip(!charts, { charts = false }, { Text("Moods & Genres") })
                    }
                }

                item {
                    Box(Modifier.fillMaxWidth().heightIn(min = 320.dp, max = 900.dp)) {
                        if (charts) Loader("charts", { MusicRepository.getCharts() }) {
                            InlineSections(it.sections, open, it.chips, ranked = true)
                        } else Loader("genres", { MusicRepository.getMoodsAndGenres() }) {
                            InlineSections(it.sections, open, it.chips)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineSections(
    sections: List<Section>,
    open: (YTItem, List<SongItem>) -> Unit,
    chips: List<BrowseLink> = emptyList(),
    ranked: Boolean = false,
) {
    val currentId = playerValue { it.currentSong?.id }
    Column(Modifier.fillMaxWidth()) {
        if (chips.isNotEmpty()) Chips(chips, open)
        sections.forEach { section ->
            val songs = section.items.filterIsInstance<SongItem>()
            val links = section.items.filterIsInstance<BrowseLink>()
            section.title?.takeIf { it.isNotBlank() }?.let {
                Text(it, Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp), fontFamily = MusicUiFont, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            when (section.items.size) {
                links.size -> Chips(links, open)
                songs.size -> songs.take(10).forEachIndexed { idx, s ->
                    SongRow(s, s.id == currentId, rank = if (ranked) idx + 1 else null) { open(s, songs) }
                }
                else -> LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(section.items) { item ->
                        Column(Modifier.width(144.dp).clickable { open(item, songs) }) {
                            Art(item.thumbnail, Modifier.size(144.dp), if (item is ArtistItem) CircleShape else RoundedCornerShape(10.dp))
                            Text(item.title, Modifier.padding(top = 6.dp), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(subtitle(item), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfiniteGenreSongsList(
    query: String,
    open: (YTItem, List<SongItem>) -> Unit,
) {
    var songs by remember(query) { mutableStateOf<List<SongItem>>(emptyList()) }
    var continuation by remember(query) { mutableStateOf<PageContinuation?>(null) }
    var isInitialLoading by remember(query) { mutableStateOf(true) }
    var isLoadingMore by remember(query) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val currentId = playerValue { it.currentSong?.id }

    LaunchedEffect(query) {
        isInitialLoading = true
        MusicRepository.search(query, SearchFilter.SONGS).onSuccess { page ->
            songs = page.items.filterIsInstance<SongItem>()
            continuation = page.continuation
        }
        isInitialLoading = false
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            songs.isNotEmpty() && lastVisible >= songs.size - 4
        }
    }

    LaunchedEffect(shouldLoadMore, continuation) {
        val token = continuation ?: return@LaunchedEffect
        if (!shouldLoadMore || isLoadingMore) return@LaunchedEffect
        isLoadingMore = true
        MusicRepository.moreSearchResults(token).onSuccess { more ->
            val newSongs = more.items.filterIsInstance<SongItem>()
            songs = (songs + newSongs).distinctBy { it.id }
            continuation = more.continuation
        }
        isLoadingMore = false
    }

    when {
        isInitialLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        songs.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Nothing found.") }
        else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(songs) { s -> SongRow(s, s.id == currentId) { open(s, songs) } }
            if (isLoadingMore) {
                item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun GenreScreen(link: BrowseLink, onBack: () -> Unit, open: (YTItem, List<SongItem>) -> Unit) {
    var isShuffling by remember { mutableStateOf(false) }
    var sections by remember(link.id, link.params) { mutableStateOf<List<Section>>(emptyList()) }
    var chips by remember(link.id, link.params) { mutableStateOf<List<BrowseLink>>(emptyList()) }
    var continuation by remember(link.id, link.params) { mutableStateOf<PageContinuation?>(null) }
    var isLoading by remember(link.id, link.params) { mutableStateOf(true) }
    var isLoadingMore by remember(link.id, link.params) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(link.id, link.params) {
        isLoading = true
        MusicRepository.browse(link.id, link.params).onSuccess { page ->
            sections = page.sections
            chips = page.chips
            continuation = page.continuation
        }
        isLoading = false
    }

    Column {
        Header(link.title, onBack) {
            FilledTonalButton(
                onClick = {
                    if (isShuffling) return@FilledTonalButton
                    scope.launch {
                        isShuffling = true
                        MusicRepository.search("${link.title} mix", SearchFilter.SONGS)
                            .onSuccess { page ->
                                val songs = page.items.filterIsInstance<SongItem>().shuffled()
                                if (songs.isNotEmpty()) MusicRepository.playSong(songs.first(), songs)
                            }
                        isShuffling = false
                    }
                },
                enabled = !isShuffling,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                if (isShuffling) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Shuffle, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Random", fontSize = 12.sp)
            }
        }
        if (isLoading) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        } else {
            Sections(
                sections = sections,
                open = open,
                chips = chips,
                hasMore = continuation != null,
                isLoadingMore = isLoadingMore,
                onLoadMore = {
                    val token = continuation ?: return@Sections
                    if (isLoadingMore) return@Sections
                    scope.launch {
                        isLoadingMore = true
                        MusicRepository.moreSections(token).onSuccess { more ->
                            sections = sections + more.sections
                            continuation = more.continuation
                        }
                        isLoadingMore = false
                    }
                },
            )
        }
    }
}

private val TrendingSearchQueries = listOf(
    "Anime Openings 2025",
    "Ado",
    "YOASOBI",
    "Jujutsu Kaisen OST",
    "Lo-Fi Beats",
    "Phonk Mix",
    "Chainsaw Man",
    "Atif Aslam",
)

@Composable
internal fun SearchScreen(open: (YTItem, List<SongItem>) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val recentSearches = playerValue { it.recentSearches }
    val focus = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val filters = listOf(
        "All" to null,
        "Songs" to SearchFilter.SONGS,
        "Albums" to SearchFilter.ALBUMS,
        "Artists" to SearchFilter.ARTISTS,
        "Playlists" to SearchFilter.FEATURED_PLAYLISTS,
    )

    fun submitQuery(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        text = q
        query = q
        MusicRepository.recordSearch(q)
        focus.clearFocus()
    }

    Column {
        Header("Search")
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(12.dp)),
            placeholder = { Text("Songs, anime OSTs, artists") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (text.isNotEmpty()) IconButton({ text = ""; query = "" }) { Icon(Icons.Default.Close, "Clear") } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submitQuery(text) }),
        )
        if (query.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(filters) { i, f -> FilterChip(filter == i, { filter = i }, { Text(f.first) }) }
            }
            Loader("search-$filter-$query", { MusicRepository.search(query, filters[filter].second) }) {
                Sections(it?.sections.orEmpty(), open)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (recentSearches.isNotEmpty()) {
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Recent Searches",
                                fontFamily = MusicUiFont,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            TextButton(onClick = { MusicRepository.clearSearchHistory() }) {
                                Text("Clear", fontSize = 12.5.sp)
                            }
                        }
                    }
                    items(recentSearches, key = { "hist-$it" }) { item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { submitQuery(item) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.History, null, Modifier.size(19.dp), tint = Color(0x88FFFFFF))
                            Text(
                                item,
                                Modifier.weight(1f).padding(horizontal = 12.dp),
                                color = Color.White,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = { MusicRepository.removeSearchHistory(item) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Default.Close, "Remove", Modifier.size(16.dp), tint = Color(0x77FFFFFF))
                            }
                        }
                    }
                }
                item {
                    Text(
                        "Trending & Related",
                        Modifier.padding(16.dp, 14.dp, 16.dp, 10.dp),
                        fontFamily = MusicUiFont,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                item {
                    Column(
                        Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TrendingSearchQueries.chunked(2).forEach { pair ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { trend ->
                                    Row(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF0A0A0C))
                                            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                                            .clickable { submitQuery(trend) }
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Default.TrendingUp, null, Modifier.size(16.dp), tint = Color(0xAAFFFFFF))
                                        Text(
                                            trend,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CollectionScreen(
    item: YTItem,
    onBack: () -> Unit,
    open: (YTItem, List<SongItem>) -> Unit = { s, q -> if (s is SongItem) MusicRepository.playSong(s, q) },
) {
    if (item is ArtistItem) {
        ArtistHeroScreen(artist = item, onBack = onBack, open = open)
        return
    }
    val id = if (item is PlaylistItem) item.playlistId else (item as? AlbumItem)?.id.orEmpty()
    val playlists = playerValue { it.playlists }
    val context = LocalContext.current
    var playlistTargetSong by remember { mutableStateOf<SongItem?>(null) }
    val hdThumb = remember(item.thumbnail) { MusicRepository.highResArtworkUrl(item.thumbnail) }
    var tintColor by remember(hdThumb) { mutableStateOf(Color(0xFF1A1A22)) }
    LaunchedEffect(hdThumb) {
        if (!hdThumb.isNullOrBlank()) {
            tintColor = extractPosterColors(context, hdThumb).first
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to tintColor.copy(alpha = 0.34f),
                        0.38f to Color(0xFF0A0A0D),
                        0.72f to Color(0xFF000000),
                        1.00f to tintColor.copy(alpha = 0.14f),
                    )
                )
            ),
    ) {
        Header("", onBack)
        Loader("col-$id", {
            when (item) {
                is AlbumItem -> MusicRepository.getAlbum(item.id).map { it?.songs.orEmpty() }
                is PlaylistItem -> MusicRepository.getPlaylist(item.playlistId).map { it?.items?.items?.filterIsInstance<SongItem>().orEmpty() }
                else -> Result.success(emptyList<SongItem>())
            }
        }) { songs ->
            LaunchedEffect(songs) {
                if (songs.isNotEmpty()) MusicRepository.preloadSongs(songs.take(3))
            }
            val currentId = playerValue { it.currentSong?.id }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                item {
                    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Art(item.thumbnail, Modifier.size(220.dp), RoundedCornerShape(14.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(item.title, fontFamily = MusicUiFont, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        Text(subtitle(item), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (songs.isNotEmpty()) Row(
                            Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button({ MusicRepository.playSong(songs.first(), songs) }) { Text("Play") }
                            FilledTonalButton({ songs.shuffled().let { MusicRepository.playSong(it.first(), it) } }) { Text("Shuffle") }
                            IconButton({ playlistTargetSong = songs.first() }) {
                                Icon(Icons.Default.PlaylistAdd, "Add to playlist", tint = Color.White)
                            }
                        } else Text("No playable tracks here.", Modifier.padding(top = 24.dp))
                    }
                }
                items(songs) { s -> SongRow(s, s.id == currentId) { MusicRepository.playSong(s, songs) } }
            }
        }
    }

    playlistTargetSong?.let { song ->
        AddToPlaylistSheet(
            song = song,
            playlists = playlists,
            onDismiss = { playlistTargetSong = null },
        )
    }
}

@Composable
private fun ArtistHeroScreen(
    artist: ArtistItem,
    onBack: () -> Unit,
    open: (YTItem, List<SongItem>) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val playlists = playerValue { it.playlists }
    var playlistTargetSong by remember { mutableStateOf<SongItem?>(null) }
    val hdArtistThumb = remember(artist.thumbnail) { MusicRepository.highResArtworkUrl(artist.thumbnail) }
    var artistTint by remember(hdArtistThumb) { mutableStateOf(Color(0xFF1A1A22)) }
    LaunchedEffect(hdArtistThumb) {
        if (!hdArtistThumb.isNullOrBlank()) {
            artistTint = extractPosterColors(context, hdArtistThumb).first
        }
    }

    Loader(
        key = "artist-${artist.id}",
        fetch = { MusicRepository.getArtist(artist.id) },
        skeleton = { ArtistSkeletonPlaceholder() },
    ) { page ->
        val resolvedArtist = page?.artist ?: artist
        val allSongs = remember(page) {
            page?.sections?.flatMap { it.items }?.filterIsInstance<SongItem>().orEmpty()
        }
        LaunchedEffect(allSongs) {
            if (allSongs.isNotEmpty()) MusicRepository.preloadSongs(allSongs.take(3))
        }
        val recentAlbum = remember(page) {
            page?.sections?.flatMap { it.items }?.filterIsInstance<AlbumItem>()?.firstOrNull()
        }
        val currentId = playerValue { it.currentSong?.id }
        var isFav by remember { mutableStateOf(false) }

        val subsText = page?.subscriberCountText?.takeIf { it.isNotBlank() }
        val listenersText = resolvedArtist.subtitle?.takeIf {
            it.isNotBlank() && !it.equals("Artist", ignoreCase = true) && it != subsText
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF000000),
                            0.65f to Color(0xFF000000),
                            1.00f to artistTint.copy(alpha = 0.22f),
                        )
                    )
                ),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                // Full-bleed edge-to-edge Hero Portrait + smooth blend into #0A0A0A
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(380.dp)) {
                        Art(resolvedArtist.thumbnail, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color(0x55000000),
                                            0.35f to Color.Transparent,
                                            0.72f to Color(0xAA000000),
                                            1.0f to Color(0xFF000000),
                                        )
                                    )
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = resolvedArtist.title,
                                fontFamily = MusicUiFont,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (subsText != null || listenersText != null) {
                                Row(
                                    modifier = Modifier.padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    subsText?.let { subs ->
                                        Text(
                                            text = if (subs.contains("subscriber", ignoreCase = true)) subs else "$subs subscribers",
                                            fontSize = 12.sp,
                                            color = Color(0xCCFFFFFF),
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    if (subsText != null && listenersText != null) {
                                        Text("·", fontSize = 12.sp, color = Color(0x88FFFFFF))
                                    }
                                    listenersText?.let { list ->
                                        Text(
                                            text = if (list.contains("listener", ignoreCase = true) || list.contains("audience", ignoreCase = true)) list else "$list monthly listeners",
                                            fontSize = 12.sp,
                                            color = Color(0xCCFFFFFF),
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        if (allSongs.isNotEmpty()) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val sh = allSongs.shuffled()
                                            MusicRepository.playSong(sh.first(), sh)
                                        }
                                    },
                                ) {
                                    Icon(Icons.Default.Shuffle, "Shuffle", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable {
                                            if (allSongs.isNotEmpty()) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                MusicRepository.playSong(allSongs.first(), allSongs)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        "Play",
                                        tint = Color(0xFF0A0A0A),
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isFav = !isFav
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Favorite",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (allSongs.isNotEmpty()) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            playlistTargetSong = allSongs.first()
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlaylistAdd,
                                        contentDescription = "Add to playlist",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }
                }

            // Recent Album blended cleanly with screen (no boxed background)
            recentAlbum?.let { alb ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { open(alb, allSongs) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Art(alb.thumbnail, Modifier.size(64.dp), RoundedCornerShape(10.dp))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(
                                text = listOfNotNull("Album", alb.year?.toString()).joinToString(" · "),
                                fontSize = 11.5.sp,
                                color = Color(0xAAFFFFFF),
                            )
                            Text(
                                text = alb.title,
                                fontFamily = MusicUiFont,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Recent Album",
                                fontSize = 12.sp,
                                color = Color(0x88FFFFFF),
                            )
                        }
                    }
                }
            }

            // Artist Sections (Top songs, Albums, Singles & EPs, Videos, Featured on, Fans might also like)
            page?.sections?.forEach { section ->
                val songs = section.items.filterIsInstance<SongItem>()
                section.title?.takeIf { it.isNotBlank() }?.let { title ->
                    item {
                        Text(
                            text = title,
                            fontFamily = MusicUiFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(16.dp, 18.dp, 16.dp, 8.dp),
                        )
                    }
                }
                if (songs.size == section.items.size && songs.isNotEmpty()) {
                    items(songs.take(8)) { s ->
                        SongRow(s, s.id == currentId) { MusicRepository.playSong(s, songs) }
                    }
                } else {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(section.items) { secItem ->
                                Column(Modifier.width(142.dp).clickable { open(secItem, allSongs) }) {
                                    Art(
                                        secItem.thumbnail,
                                        Modifier.size(142.dp),
                                        if (secItem is ArtistItem) CircleShape else RoundedCornerShape(10.dp),
                                    )
                                    Text(
                                        secItem.title,
                                        Modifier.padding(top = 6.dp),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        subtitle(secItem),
                                        fontSize = 11.5.sp,
                                        color = Color(0x99FFFFFF),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // About the artist + Subscribers & Monthly Listeners
            if (!page?.description.isNullOrBlank() || subsText != null || listenersText != null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp)) {
                        Text(
                            "About the artist",
                            fontFamily = MusicUiFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        page?.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = desc,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = Color(0xBBFFFFFF),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (subsText != null || listenersText != null) {
                            Spacer(Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                subsText?.let { subs ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Color(0x18FFFFFF))
                                            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(20.dp))
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text(
                                            if (subs.contains("subscriber", ignoreCase = true)) subs else "$subs subscribers",
                                            fontSize = 12.sp,
                                            color = Color.White,
                                        )
                                    }
                                }
                                listenersText?.let { list ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Color(0x18FFFFFF))
                                            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(20.dp))
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Default.GraphicEq, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text(
                                            if (list.contains("listener", ignoreCase = true) || list.contains("audience", ignoreCase = true)) list else "$list monthly listeners",
                                            fontSize = 12.sp,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

            // Floating translucent top bar (bare icon, no circle background)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x99000000), Color(0x44000000), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
            }
        }

        playlistTargetSong?.let { song ->
            AddToPlaylistSheet(
                song = song,
                playlists = playlists,
                onDismiss = { playlistTargetSong = null },
            )
        }
    }
}

@Composable
private fun Sections(
    sections: List<Section>,
    open: (YTItem, List<SongItem>) -> Unit,
    chips: List<BrowseLink> = emptyList(),
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: (() -> Unit)? = null,
    ranked: Boolean = false,
) {
    val currentId = playerValue { it.currentSong?.id }
    val listState = rememberLazyListState()
    val shouldLoadMore by remember(hasMore) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            hasMore && total > 0 && last >= total - 3
        }
    }
    LaunchedEffect(sections) {
        val topSongs = sections.flatMap { it.items }.filterIsInstance<SongItem>().take(3)
        if (topSongs.isNotEmpty()) MusicRepository.preloadSongs(topSongs)
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore?.invoke()
    }

    if (sections.isEmpty() && chips.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Nothing found.") }
    else LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        if (chips.isNotEmpty()) item { Chips(chips, open) }
        sections.forEach { section ->
            val songs = section.items.filterIsInstance<SongItem>()
            val links = section.items.filterIsInstance<BrowseLink>()
            section.title?.takeIf { it.isNotBlank() }?.let {
                item { Text(it, Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
            when (section.items.size) {
                links.size -> item { Chips(links, open) }
                songs.size -> item {
                    val rows = songs.size.coerceIn(1, 4)
                    LazyHorizontalGrid(GridCells.Fixed(rows), Modifier.height(68.dp * rows)) {
                        gridItemsIndexed(songs) { i, s ->
                            Row(Modifier.width(320.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (ranked) Text("${i + 1}", Modifier.padding(start = 16.dp).width(24.dp), fontWeight = FontWeight.Bold)
                                SongRow(s, s.id == currentId) { open(s, songs) }
                            }
                        }
                    }
                }
                else -> item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(section.items) { item ->
                            Column(Modifier.width(144.dp).clickable { open(item, songs) }) {
                                Art(item.thumbnail, Modifier.size(144.dp), if (item is ArtistItem) CircleShape else RoundedCornerShape(10.dp))
                                Text(item.title, Modifier.padding(top = 6.dp), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(subtitle(item), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if (isLoadingMore) {
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun Chips(links: List<BrowseLink>, open: (YTItem, List<SongItem>) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(links) { link -> AssistChip({ open(link, emptyList()) }, { Text(link.title) }) }
    }
}

@Composable
internal fun Art(url: Any?, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp)) {
    val resolved = remember(url) { (url as? String)?.let { MusicRepository.highResArtworkUrl(it) } ?: url }
    AsyncImage(resolved, null, modifier.clip(shape), contentScale = ContentScale.Crop)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongRow(song: SongItem, current: Boolean, rank: Int? = null, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val swipeX = remember(song.id) { Animatable(0f) }
    var showMenu by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    val playlists = playerValue { it.playlists }
    val dlState = downloadStateOf(song.id)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp)),
    ) {
        // Swipe background: Right = Play next, Left = Add to queue
        if (swipeX.value > 8f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF1A2A1E))
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(Icons.AutoMirrored.Filled.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play next", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        } else if (swipeX.value < -8f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF1F232B))
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Queue", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeX.value.roundToInt(), 0) }
                .background(Color.Transparent)
                .pointerInput(song.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val threshold = 110f
                            when {
                                swipeX.value >= threshold -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    MusicRepository.playNext(song)
                                }
                                swipeX.value <= -threshold -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    MusicRepository.addToQueue(song)
                                }
                            }
                            scope.launch {
                                swipeX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                        onDragCancel = {
                            scope.launch { swipeX.animateTo(0f, spring()) }
                        },
                    ) { change, dx ->
                        change.consume()
                        scope.launch {
                            swipeX.snapTo((swipeX.value + dx).coerceIn(-180f, 180f))
                        }
                    }
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (rank != null) {
                Text(
                    text = rank.toString(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(24.dp),
                )
            }
            Art(song.thumbnail, Modifier.size(48.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    song.title,
                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle(song),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            song.durationSeconds?.let {
                Text(
                    formatDuration(it * 1000L),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showMenu = true
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.Default.MoreVert, "Options", tint = Color(0xAAFFFFFF), modifier = Modifier.size(19.dp))
            }
        }
    }

    if (showMenu) {
        val itemColors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = Color.White,
            supportingColor = Color(0x88FFFFFF),
            leadingIconColor = Color(0xCCFFFFFF),
        )
        ModalBottomSheet(
            onDismissRequest = { showMenu = false },
            containerColor = Color(0xFF060608),
            dragHandle = null,
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Art(song.thumbnail, Modifier.size(46.dp), RoundedCornerShape(8.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(song.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle(song), color = Color(0x88FFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                ListItem(
                    headlineContent = { Text("Start radio") },
                    leadingContent = { Icon(Icons.Default.Sensors, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        MusicRepository.startRadio(song)
                        showMenu = false
                    },
                )
                ListItem(
                    headlineContent = { Text("Play next") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        MusicRepository.playNext(song)
                        showMenu = false
                    },
                )
                ListItem(
                    headlineContent = { Text("Add to queue") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        MusicRepository.addToQueue(song)
                        showMenu = false
                    },
                )
                ListItem(
                    headlineContent = {
                        Text(
                            when (dlState?.status) {
                                DlStatus.DONE -> "Downloaded (tap to remove)"
                                DlStatus.RUNNING -> "Downloading ${(dlState.progress * 100).toInt()}% (tap to cancel)"
                                DlStatus.QUEUED -> "Queued for download (tap to cancel)"
                                else -> "Download"
                            }
                        )
                    },
                    leadingContent = { Icon(Icons.Default.Download, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        when (dlState?.status) {
                            null, DlStatus.FAILED -> DownloadRepository.download(song)
                            DlStatus.QUEUED, DlStatus.RUNNING -> DownloadRepository.cancel(song.id)
                            DlStatus.DONE -> DownloadRepository.remove(song.id)
                        }
                        showMenu = false
                    },
                )
                ListItem(
                    headlineContent = { Text("Add to playlist") },
                    leadingContent = { Icon(Icons.Default.PlaylistAdd, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        showMenu = false
                        showPlaylistPicker = true
                    },
                )
            }
        }
    }

    if (showPlaylistPicker) {
        AddToPlaylistSheet(
            song = song,
            playlists = playlists,
            onDismiss = { showPlaylistPicker = false },
        )
    }
}

private fun subtitle(item: YTItem): String = when (item) {
    is SongItem -> item.artists.joinToString { it.name }
    is AlbumItem -> item.artists.joinToString { it.name }.ifBlank { "Album" }
    is PlaylistItem -> item.author?.name ?: item.subtitle ?: "Playlist"
    is ArtistItem -> item.subtitle ?: "Artist"
    else -> ""
}
