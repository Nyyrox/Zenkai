package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip as unusedDuplicateClipFix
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
    "Desi Hip-Hop",
    "Ghazal & Sufi",
    "R&B & Soul",
    "Tamil",
    "Telugu",
    "Malayalam",
    "Metal",
    "Classical",
)

private data class ExploreTileSpec(
    val title: String,
    val query: String,
    val tint: Color,
)

private val ExploreMoodTiles = listOf(
    ExploreTileSpec("Chill", "chill lo-fi acoustic relax", Color(0xFF1E222B)),
    ExploreTileSpec("Commute", "commute feel good drive hits", Color(0xFF282315)),
    ExploreTileSpec("Energize", "energize pump up pop workout", Color(0xFF242419)),
    ExploreTileSpec("Feel good", "feel good upbeat indie pop", Color(0xFF1A281E)),
    ExploreTileSpec("Focus", "focus deep lofi instrumental", Color(0xFF1D2225)),
    ExploreTileSpec("Gaming", "gaming phonk electronic ost", Color(0xFF1A2422)),
    ExploreTileSpec("Party", "party dance club bollywood", Color(0xFF251E2E)),
    ExploreTileSpec("Romance", "bollywood romantic love songs", Color(0xFF2E1C1E)),
    ExploreTileSpec("Sad", "sad melancholy heartbreak songs", Color(0xFF222022)),
    ExploreTileSpec("Sleep", "sleep classical ambient calm", Color(0xFF211C2C)),
    ExploreTileSpec("Workout", "hiit workout gym phonk", Color(0xFF2A2018)),
)

private val ExploreGenreTiles = listOf(
    ExploreTileSpec("African", "afrobeats african hits", Color(0xFF1A2920)),
    ExploreTileSpec("Arabic", "arabic pop hits", Color(0xFF292019)),
    ExploreTileSpec("Bengali", "bengali modern hits", Color(0xFF25241A)),
    ExploreTileSpec("Bhojpuri", "bhojpuri hits", Color(0xFF271B2A)),
    ExploreTileSpec("Carnatic classical", "carnatic classical vocal", Color(0xFF291D1A)),
    ExploreTileSpec("Classical", "classical piano orchestra", Color(0xFF202226)),
    ExploreTileSpec("Country & Americana", "country americana hits", Color(0xFF1C2330)),
    ExploreTileSpec("Dance & electronic", "dance electronic edm hits", Color(0xFF19272B)),
    ExploreTileSpec("Decades", "90s 80s retro hits", Color(0xFF1B281E)),
    ExploreTileSpec("Desi hip-hop", "desi hip hop rap india", Color(0xFF222123)),
    ExploreTileSpec("Devotional", "devotional bhakti mantra", Color(0xFF1D2426)),
    ExploreTileSpec("Family", "family kids singalong", Color(0xFF1B272B)),
    ExploreTileSpec("Folk & acoustic", "folk acoustic indie", Color(0xFF1A291C)),
    ExploreTileSpec("Ghazal/sufi", "ghazal sufi nusrat jagjit", Color(0xFF1B2428)),
    ExploreTileSpec("Gujarati", "gujarati garba hits", Color(0xFF282018)),
    ExploreTileSpec("Haryanvi", "haryanvi hitlist", Color(0xFF1F2429)),
    ExploreTileSpec("K-Pop", "kpop top hits", Color(0xFF241E2C)),
    ExploreTileSpec("Kannada", "kannada film hits", Color(0xFF262316)),
    ExploreTileSpec("Latin", "latin reggaeton hits", Color(0xFF272216)),
    ExploreTileSpec("Malayalam", "malayalam hits", Color(0xFF1A2A1E)),
    ExploreTileSpec("Marathi", "marathi hits", Color(0xFF241D29)),
    ExploreTileSpec("Metal", "metal rock linkin park", Color(0xFF202124)),
    ExploreTileSpec("Monsoon", "monsoon rain bollywood", Color(0xFF22241C)),
    ExploreTileSpec("Pop", "pop top charts", Color(0xFF271E2A)),
    ExploreTileSpec("Punjabi", "punjabi top hits", Color(0xFF2A1D16)),
    ExploreTileSpec("R&B & soul", "rnb soul smooth", Color(0xFF231D2B)),
    ExploreTileSpec("Reggae & caribbean", "reggae caribbean hits", Color(0xFF22241A)),
    ExploreTileSpec("Rock", "rock classic alternative", Color(0xFF2B1C1C)),
    ExploreTileSpec("Tamil", "tamil anirudh hits", Color(0xFF291D1D)),
    ExploreTileSpec("Telugu", "telugu tollywood hits", Color(0xFF261E2B)),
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
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp),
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
                    SkeletonBox(Modifier.size(120.dp), RoundedCornerShape(14.dp))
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
            SkeletonBox(Modifier.fillMaxWidth().height(84.dp), RoundedCornerShape(14.dp))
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
        if (onBack != null) androidx.compose.material3.FilledTonalIconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Text(
            title,
            Modifier.weight(1f),
            fontFamily = MusicUiFont,
            fontSize = if (onBack == null) 34.sp else 24.sp,
            fontWeight = FontWeight.ExtraBold,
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
    val followedArtists = playerValue { it.followedArtists }
    val recentSearches = playerValue { it.recentSearches }
    val topArtist = playerValue { it.topArtist }
    var showTopPicksSheet by remember { mutableStateOf(false) }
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

    var recommendedSongs by remember(favoriteSongs.size, playlistSongs.size, recentSongs.size, topArtist, followedArtists.size) {
        mutableStateOf<List<SongItem>>(emptyList())
    }
    LaunchedEffect(favoriteSongs.size, playlistSongs.size, recentSongs.size, topArtist, followedArtists) {
        val seedSongs = (favoriteSongs + playlistSongs + recentSongs).distinctBy { it.id }
        val seenIds = seedSongs.map { it.id }.toSet()
        val collected = mutableListOf<SongItem>()
        followedArtists.take(3).forEach { fa ->
            MusicRepository.search("${fa.title} top songs", SearchFilter.SONGS).onSuccess { page ->
                collected += page.items.filterIsInstance<SongItem>().take(6)
            }
            MusicRepository.search("${fa.title} similar artists songs", SearchFilter.SONGS).onSuccess { page ->
                collected += page.items.filterIsInstance<SongItem>().take(5)
            }
        }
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
                collected += page.items.filterIsInstance<SongItem>()
            }
        }
        if (collected.isNotEmpty()) {
            val fresh = collected.filter { it.id !in seenIds }
            recommendedSongs = (fresh + collected).distinctBy { it.id }.take(24)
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
            IconButton({ settings = true }) { Icon(Icons.Rounded.Tune, "Music settings") }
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
                        .clip(RoundedCornerShape(14.dp))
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
                // Hero banner: random mix, your taste, then playlist shelves from the home feed
                item {
                    val personal = (favoriteSongs + recentSongs + recommendedSongs + topArtistSongs).distinctBy { it.id }
                    val homeSongs = sections.flatMap { it.items }.filterIsInstance<SongItem>()
                    val randomPool = (personal + homeSongs).distinctBy { it.id }
                    val randomCovers = randomPool.take(6)
                    val topPicks = (recommendedSongs + topArtistSongs + personal).distinctBy { it.id }.take(24)
                    val slides = buildList {
                        add(
                            HeroSlide(
                                title = "Random",
                                subtitle = "A surprise mix from your library",
                                covers = randomCovers.map { it.thumbnail },
                                tint = Color(0xFF5B3FD6),
                                dice = true,
                                items = randomCovers,
                                onItemClick = { item ->
                                    val s = item as? SongItem
                                    if (s != null) open(s, (listOf(s) + randomPool).distinctBy { it.id })
                                    else open(item, emptyList())
                                },
                                onRandomPick = { picked ->
                                    val s = (picked as? SongItem) ?: randomPool.firstOrNull()
                                    if (s != null) {
                                        open(s, (listOf(s) + randomPool.shuffled()).distinctBy { it.id })
                                    } else {
                                        playRandomShuffle(sections)
                                    }
                                },
                            ) {
                                playRandomShuffle(sections)
                            }
                        )
                        if (topPicks.isNotEmpty()) {
                            add(
                                HeroSlide(
                                    title = "Picked for you",
                                    subtitle = if (followedArtists.isNotEmpty()) {
                                        "Inspired by ${followedArtists.first().title} & your taste"
                                    } else "Based on what you play",
                                    covers = topPicks.take(6).map { it.thumbnail },
                                    tint = Color(0xFF0E7C66),
                                    items = topPicks.take(6),
                                    onItemClick = { item -> open(item, topPicks) },
                                ) {
                                    showTopPicksSheet = true
                                }
                            )
                        }
                        val tints = listOf(Color(0xFFB03A5B), Color(0xFFB5651D), Color(0xFF1F5FA8), Color(0xFF6B7A1F))
                        sections.mapNotNull { sec ->
                            val lists = sec.items.filter { it !is SongItem && it !is ArtistItem && it !is BrowseLink }
                            if (lists.isEmpty()) null else (sec.title ?: "Trending playlists") to lists
                        }.take(4).forEachIndexed { n, (name, lists) ->
                            val topLists = lists.take(6)
                            add(
                                HeroSlide(
                                    title = name,
                                    subtitle = lists.first().title,
                                    covers = topLists.map { it.thumbnail },
                                    tint = tints[n],
                                    items = topLists,
                                    onItemClick = { item -> open(item, emptyList()) },
                                ) {
                                    open(lists.first(), emptyList())
                                }
                            )
                        }
                    }
                    HeroBanner(slides, busy = isShuffling)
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
                                        .clickable { MusicRepository.playSong(song) },
                                ) {
                                    Art(song.thumbnail, Modifier.size(136.dp), RoundedCornerShape(14.dp))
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
                        SongRow(song, song.id == currentId) { MusicRepository.playSong(song) }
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
                        SongRow(song, song.id == currentId) { MusicRepository.playSong(song) }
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
                                        Art(item.thumbnail, Modifier.size(144.dp), if (item is ArtistItem) CircleShape else RoundedCornerShape(14.dp))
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
    if (showTopPicksSheet) {
        val topPicksList = remember(recommendedSongs, topArtistSongs, favoriteSongs, recentSongs) {
            (recommendedSongs + topArtistSongs + favoriteSongs + recentSongs).distinctBy { it.id }.take(25)
        }
        val currentId = playerValue { it.currentSong?.id }
        ModalBottomSheet(
            onDismissRequest = { showTopPicksSheet = false },
            containerColor = Color(0xFF0B0B0F),
            dragHandle = null,
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Picked for you", fontFamily = MusicUiFont, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Top picks from your taste & followed artists", fontSize = 12.sp, color = Color(0x88FFFFFF))
                    }
                    if (topPicksList.isNotEmpty()) {
                        Button(
                            onClick = {
                                showTopPicksSheet = false
                                open(topPicksList.first(), topPicksList)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = CircleShape,
                        ) {
                            Text("Play All", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    items(topPicksList, key = { "tp-${it.id}" }) { s ->
                        SongRow(s, s.id == currentId) {
                            showTopPicksSheet = false
                            open(s, topPicksList)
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
                    trailingContent = { if (q == currentQuality) Icon(Icons.Rounded.Check, "Selected", tint = MaterialTheme.colorScheme.primary) },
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
                    leadingContent = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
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
    var filterChip by rememberSaveable { mutableIntStateOf(0) } // 0=All, 1=Offline, 2=Favorites, 3=Playlists, 4=Imported
    var libQuery by rememberSaveable { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    val activeDownloads = remember(dlMap) {
        dlMap.values.filter { it.status == DlStatus.RUNNING || it.status == DlStatus.QUEUED }
    }
    val completedSongs = remember(dlMap) {
        dlMap.values.filter { it.status == DlStatus.DONE }.map { it.song }
    }
    val q = libQuery.trim().lowercase()
    val filteredOffline = remember(completedSongs, q) {
        if (q.isBlank()) completedSongs
        else completedSongs.filter {
            it.title.lowercase().contains(q) || it.artists.any { a -> a.name.lowercase().contains(q) }
        }
    }
    val filteredFavs = remember(favorites, q) {
        if (q.isBlank()) favorites
        else favorites.filter {
            it.title.lowercase().contains(q) || it.artists.any { a -> a.name.lowercase().contains(q) }
        }
    }
    val filteredPlaylists = remember(playlists, q) {
        if (q.isBlank()) playlists
        else playlists.filter { it.name.lowercase().contains(q) }
    }

    androidx.compose.animation.AnimatedContent(
        targetState = selectedPlaylist,
        transitionSpec = {
            if (targetState != null) {
                (androidx.compose.animation.fadeIn(tween(420, easing = FastOutSlowInEasing)) + androidx.compose.animation.slideInHorizontally(tween(480, easing = FastOutSlowInEasing)) { it / 6 }) togetherWith
                    (androidx.compose.animation.fadeOut(tween(260, easing = FastOutSlowInEasing)) + androidx.compose.animation.slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { -it / 10 })
            } else {
                (androidx.compose.animation.fadeIn(tween(420, easing = FastOutSlowInEasing)) + androidx.compose.animation.slideInHorizontally(tween(480, easing = FastOutSlowInEasing)) { -it / 6 }) togetherWith
                    (androidx.compose.animation.fadeOut(tween(260, easing = FastOutSlowInEasing)) + androidx.compose.animation.slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { it / 10 })
            }
        },
        label = "libraryPlaylistTransition",
    ) { activePl ->
        if (activePl != null) {
            PlaylistDetailPage(
                playlist = activePl,
                currentSongId = currentId,
                onBack = { selectedPlaylistId = null },
                onPlay = { song, queue -> open(song, queue) },
                onDeletePlaylist = {
                    MusicRepository.deletePlaylist(activePl.id)
                    selectedPlaylistId = null
                },
            )
        } else {
            Column(Modifier.fillMaxSize().background(Color(0xFF000000))) {
        val context = LocalContext.current
        var showImport by remember { mutableStateOf(false) }
        var pendingImportName by remember { mutableStateOf("") }
        var pendingImportContent by remember { mutableStateOf("") }
        val filePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull().orEmpty()
                val rawName = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull() ?: uri.lastPathSegment ?: "Imported Playlist"
                val cleanName = rawName.substringBeforeLast('.').ifBlank { "Imported Playlist" }
                if (text.isNotBlank()) {
                    pendingImportName = cleanName
                    pendingImportContent = text
                    showImport = true
                }
            }
        }
        if (showImport) {
            ImportPlaylistDialog(
                initialName = pendingImportName,
                initialInput = pendingImportContent,
                onDismiss = {
                    showImport = false
                    pendingImportName = ""
                    pendingImportContent = ""
                },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Library",
                color = Color.White,
                fontFamily = MusicUiFont,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
            )
            IconButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF161618))
                    .border(1.dp, Color(0x14FFFFFF), CircleShape),
            ) {
                Icon(Icons.Rounded.Add, "New playlist", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        TextField(
            value = libQuery,
            onValueChange = { libQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(CircleShape)
                .border(1.dp, Color(0x12FFFFFF), CircleShape),
            placeholder = { Text("Search your library", color = Color(0x88FFFFFF), fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0x88FFFFFF)) },
            trailingIcon = {
                if (libQuery.isNotEmpty()) {
                    IconButton({ libQuery = "" }) { Icon(Icons.Rounded.Close, "Clear", tint = Color(0xAAFFFFFF)) }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF161618),
                unfocusedContainerColor = Color(0xFF161618),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
            ),
            singleLine = true,
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val pills = listOf(
                "All",
                "Offline (${completedSongs.size})",
                "Favorites (${favorites.size})",
                "Playlists (${playlists.size})",
                "Imported",
            )
            itemsIndexed(pills) { idx, label ->
                val sel = filterChip == idx
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) Color(0xFF2C2C30) else Color(0xFF131315))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            filterChip = idx
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = label,
                        color = if (sel) Color.White else Color(0xAAFFFFFF),
                        fontSize = 12.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        val logoTransition = rememberInfiniteTransition(label = "importLogoFloat")

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "import_hub_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF17171B), Color(0xFF101013)),
                            ),
                        )
                        .clickable { showImport = true }
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val specs = listOf(
                            Triple(ImportPlatformSvg.YouTubeMusic, Color(0xFFFF0033), "YouTube Music"),
                            Triple(ImportPlatformSvg.Spotify, Color(0xFF1DB954), "Spotify"),
                            Triple(ImportPlatformSvg.AppleMusic, Color(0xFFFC3C44), "Apple Music"),
                            Triple(ImportPlatformSvg.PlaylistFile, Color(0xFFFFFFFF), "Import File"),
                        )
                        specs.forEachIndexed { idx, (svg, brandColor, label) ->
                            val bob by logoTransition.animateFloat(
                                initialValue = -4f,
                                targetValue = 4f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(
                                        durationMillis = 1900 + idx * 240,
                                        easing = FastOutSlowInEasing,
                                    ),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                                label = "bob_$idx",
                            )
                            val tilt by logoTransition.animateFloat(
                                initialValue = if (idx % 2 == 0) -3.5f else 3.5f,
                                targetValue = if (idx % 2 == 0) 3.5f else -3.5f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(
                                        durationMillis = 2300 + idx * 200,
                                        easing = FastOutSlowInEasing,
                                    ),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                                label = "tilt_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .graphicsLayer {
                                        translationY = bob * density * 0.45f
                                        rotationZ = tilt
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(brandColor.copy(alpha = 0.16f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (idx == 3) {
                                            filePickerLauncher.launch(
                                                arrayOf(
                                                    "audio/x-mpegurl",
                                                    "application/vnd.apple.mpegurl",
                                                    "text/csv",
                                                    "text/comma-separated-values",
                                                    "application/json",
                                                    "text/plain",
                                                    "*/*",
                                                ),
                                            )
                                        } else {
                                            showImport = true
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = svg,
                                    contentDescription = label,
                                    tint = if (idx == 3) Color.White else brandColor,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "Import your music here!",
                                color = Color.White,
                                fontFamily = MusicUiFont,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Paste YouTube, Spotify, Apple link or tap file icon for M3U, CSV, JSON",
                                color = Color(0x99FFFFFF),
                                fontSize = 12.sp,
                            )
                        }
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                filePickerLauncher.launch(arrayOf("*/*"))
                            },
                            shape = CircleShape,
                            color = Color(0x22FFFFFF),
                        ) {
                            Text(
                                text = "File",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            if (activeDownloads.isNotEmpty() && (filterChip == 0 || filterChip == 1)) {
                item(key = "dl_active_hdr") {
                    Text(
                        "Downloading",
                        Modifier.padding(18.dp, 16.dp, 18.dp, 6.dp),
                        fontFamily = MusicUiFont,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                items(activeDownloads, key = { it.song.id }) { dl ->
                    val progress by androidx.compose.animation.core.animateFloatAsState(
                        dl.progress.coerceIn(0f, 1f), tween(600, easing = FastOutSlowInEasing), label = "dl",
                    )
                    Row(
                        Modifier
                            .animateItem(tween(450), tween(450), tween(300))
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF121215))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Art(dl.song.thumbnail, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(dl.song.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (dl.status == DlStatus.QUEUED) "Waiting" else "Downloading ${(progress * 100).toInt()}%",
                                color = Color(0x88FFFFFF), fontSize = 12.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = Color(0xFF4ADE80),
                                trackColor = Color(0x22FFFFFF),
                            )
                        }
                        IconButton({ DownloadRepository.cancel(dl.song.id) }) {
                            Icon(Icons.Rounded.Close, "Cancel", tint = Color(0xAAFFFFFF))
                        }
                    }
                }
            }

            if ((filterChip == 0 || filterChip == 3 || filterChip == 4) && filteredPlaylists.isNotEmpty()) {
                item(key = "pl_hdr") {
                    Row(
                        Modifier.fillMaxWidth().padding(18.dp, 16.dp, 18.dp, 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Playlists",
                            fontFamily = MusicUiFont,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            "${filteredPlaylists.size}",
                            color = Color(0x88FFFFFF),
                            fontSize = 12.sp,
                        )
                    }
                }
                items(filteredPlaylists, key = { "pl-${it.id}" }) { pl ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF131315))
                            .clickable { selectedPlaylistId = pl.id }
                            .padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val cover = pl.songs.firstOrNull()?.thumbnail
                            if (cover != null) {
                                Art(cover, Modifier.size(52.dp), RoundedCornerShape(10.dp))
                            } else {
                                Box(
                                    Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x18FFFFFF)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.QueueMusic, null, tint = Color(0xAAFFFFFF))
                                }
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(pl.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("${pl.songs.size} tracks", color = Color(0x88FFFFFF), fontSize = 12.sp)
                            }
                            if (pl.songs.isNotEmpty()) {
                                IconButton({ MusicRepository.playSong(pl.songs.first(), pl.songs) }) {
                                    Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.White)
                                }
                            }
                            IconButton({ MusicRepository.deletePlaylist(pl.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = Color(0x88FFFFFF))
                            }
                        }
                    }
                }
            }

            if ((filterChip == 0 || filterChip == 2) && filteredFavs.isNotEmpty()) {
                item(key = "fav_hdr") {
                    Row(
                        Modifier.fillMaxWidth().padding(18.dp, 16.dp, 18.dp, 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Liked Songs",
                            fontFamily = MusicUiFont,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        TextButton({ MusicRepository.playSong(filteredFavs.first(), filteredFavs) }) {
                            Text("Play all", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
                items(filteredFavs, key = { "fav-${it.id}" }) { song ->
                    SongRow(song, song.id == currentId) { open(song, filteredFavs) }
                }
            }

            if ((filterChip == 0 || filterChip == 1) && filteredOffline.isNotEmpty()) {
                item(key = "off_hdr") {
                    Row(
                        Modifier.fillMaxWidth().padding(18.dp, 16.dp, 18.dp, 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Offline Downloads",
                            fontFamily = MusicUiFont,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        TextButton({ MusicRepository.playSong(filteredOffline.first(), filteredOffline) }) {
                            Text("Play offline", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
                items(filteredOffline, key = { "off-${it.id}" }) { song ->
                    SongRow(song, song.id == currentId) { open(song, filteredOffline) }
                }
            }

            if (filteredOffline.isEmpty() && filteredFavs.isEmpty() && filteredPlaylists.isEmpty() && activeDownloads.isEmpty()) {
                item(key = "lib_empty") {
                    Column(
                        Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "Nothing here yet. Import your music above to fill your library.",
                            color = Color(0x88FFFFFF),
                            fontSize = 13.sp,
                        )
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
                            filterChip = 3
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
private fun PlaylistDetailPage(
    playlist: MusicPlaylist,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlay: (YTItem, List<SongItem>) -> Unit,
    onDeletePlaylist: () -> Unit,
) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    val filtered = remember(playlist.songs, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) playlist.songs
        else playlist.songs.filter {
            it.title.lowercase().contains(q) || it.artists.any { a -> a.name.lowercase().contains(q) }
        }
    }
    val totalMin = remember(playlist.songs) {
        playlist.songs.sumOf { it.durationSeconds ?: 0 } / 60
    }
    val thumbs = remember(playlist.songs) {
        playlist.songs.mapNotNull { it.thumbnail?.takeIf { t -> t.isNotBlank() } }.distinct().take(4)
    }
    val plTransition = rememberInfiniteTransition(label = "playlistGlow")
    val plGlow by plTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "plGlow",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF000000)),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item(key = "pl_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = plGlow * 0.45f), Color(0xFF151519), Color(0xFF000000)))
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                    }
                    IconButton(onClick = onDeletePlaylist) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete Playlist", tint = Color(0xAAFFFFFF))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(232.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(Color(0xFF151519))
                        .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(36.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        thumbs.size >= 4 -> {
                            Column(Modifier.fillMaxSize()) {
                                Row(Modifier.weight(1f).fillMaxWidth()) {
                                    Art(thumbs[0], Modifier.weight(1f).fillMaxHeight(), RoundedCornerShape(0.dp))
                                    Art(thumbs[1], Modifier.weight(1f).fillMaxHeight(), RoundedCornerShape(0.dp))
                                }
                                Row(Modifier.weight(1f).fillMaxWidth()) {
                                    Art(thumbs[2], Modifier.weight(1f).fillMaxHeight(), RoundedCornerShape(0.dp))
                                    Art(thumbs[3], Modifier.weight(1f).fillMaxHeight(), RoundedCornerShape(0.dp))
                                }
                            }
                        }
                        thumbs.isNotEmpty() -> Art(thumbs.first(), Modifier.fillMaxSize(), RoundedCornerShape(36.dp))
                        else -> Icon(Icons.Rounded.QueueMusic, null, tint = Color(0x66FFFFFF), modifier = Modifier.size(56.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = playlist.name,
                    fontFamily = MusicUiFont,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${playlist.songs.size} tracks${if (totalMin > 0) " · ${totalMin}m" else ""}",
                    fontSize = 12.5.sp,
                    color = Color(0x99FFFFFF),
                )
                Spacer(Modifier.height(16.dp))
                if (playlist.songs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { onPlay(playlist.songs.first(), playlist.songs) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play All", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val shuffled = playlist.songs.shuffled()
                                onPlay(shuffled.first(), shuffled)
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33FFFFFF)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter tracks in playlist…", color = Color(0x77FFFFFF), fontSize = 13.sp) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0x88FFFFFF), modifier = Modifier.size(18.dp)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0x44FFFFFF),
                        unfocusedBorderColor = Color(0x1EFFFFFF),
                        focusedContainerColor = Color(0xFF101014),
                        unfocusedContainerColor = Color(0xFF101014),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (filtered.isEmpty()) {
            item(key = "pl_empty") {
                Text(
                    text = if (playlist.songs.isEmpty()) "No tracks in this playlist yet." else "No tracks match \"$query\"",
                    color = Color(0x88FFFFFF),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            items(filtered, key = { "plitem-${playlist.id}-${it.id}" }) { s ->
                Row(
                    modifier = Modifier.animateItem(tween(450), tween(450), tween(300)).fillMaxWidth().padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        SongRow(s, s.id == currentSongId) { onPlay(s, playlist.songs) }
                    }
                    IconButton(onClick = { MusicRepository.removeSongFromPlaylist(playlist.id, s.id) }) {
                        Icon(Icons.Rounded.Close, "Remove", tint = Color(0x77FFFFFF), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowseScreen(open: (YTItem, List<SongItem>) -> Unit) {
    var searchText by rememberSaveable { mutableStateOf("") }
    var submittedQuery by rememberSaveable { mutableStateOf("") }
    var searchFilter by rememberSaveable { mutableIntStateOf(0) }
    var selectedMoodTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedMoodQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var tileCovers by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current

    val allTiles = remember { ExploreMoodTiles + ExploreGenreTiles }
    LaunchedEffect(Unit) {
        if (tileCovers.isEmpty()) {
            allTiles.forEach { tile ->
                launch {
                    MusicRepository.search(tile.query, SearchFilter.SONGS).onSuccess { page ->
                        val thumbs = page.items.filterIsInstance<SongItem>()
                            .mapNotNull { MusicRepository.highResArtworkUrl(it.thumbnail) }
                            .distinct()
                            .take(2)
                        if (thumbs.isNotEmpty()) {
                            tileCovers = tileCovers + (tile.title to thumbs)
                        }
                    }
                }
            }
        }
    }

    val searchFilters = listOf(
        "All" to null,
        "Songs" to SearchFilter.SONGS,
        "Albums" to SearchFilter.ALBUMS,
        "Artists" to SearchFilter.ARTISTS,
        "Playlists" to SearchFilter.FEATURED_PLAYLISTS,
    )

    Column(Modifier.fillMaxSize().background(Color(0xFF000000))) {
        val activeQuery = selectedMoodQuery
        if (activeQuery != null) {
            MoodGenreDetailScreen(
                title = selectedMoodTitle ?: "Explore",
                query = activeQuery,
                onBack = { selectedMoodTitle = null; selectedMoodQuery = null },
                open = open,
            )
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text(
                text = "Search",
                color = Color.White,
                fontFamily = MusicUiFont,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            )
            TextField(
                value = searchText,
                onValueChange = {
                    searchText = it
                    if (it.isBlank()) submittedQuery = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color(0x12FFFFFF), CircleShape),
                placeholder = { Text("Search tracks, albums, lyrics...", color = Color(0x88FFFFFF), fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0x88FFFFFF)) },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton({ searchText = ""; submittedQuery = "" }) {
                            Icon(Icons.Rounded.Close, "Clear", tint = Color(0xAAFFFFFF))
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF161618),
                    unfocusedContainerColor = Color(0xFF161618),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    val q = searchText.trim()
                    if (q.isNotEmpty()) {
                        submittedQuery = q
                        MusicRepository.recordSearch(q)
                        focus.clearFocus()
                    }
                }),
            )

            if (submittedQuery.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(searchFilters) { i, f ->
                        val sel = searchFilter == i
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) Color.White else Color(0xFF161618))
                                .clickable { searchFilter = i }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = f.first,
                                color = if (sel) Color.Black else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Loader("explore-search-$searchFilter-$submittedQuery", { MusicRepository.search(submittedQuery, searchFilters[searchFilter].second) }) {
                    Sections(it?.sections.orEmpty(), open)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().background(Color(0xFF000000)),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "moods_hdr") {
                        Text(
                            text = "Moods & moments",
                            color = Color.White,
                            fontFamily = MusicUiFont,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    items(ExploreMoodTiles.chunked(2), key = { "m_${it.first().title}" }) { pair ->
                        ExploreStackedTileRow(pair, tileCovers) { tile ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedMoodTitle = tile.title
                            selectedMoodQuery = tile.query
                        }
                    }
                    item(key = "genres_hdr") {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Genres",
                            color = Color.White,
                            fontFamily = MusicUiFont,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    items(ExploreGenreTiles.chunked(2), key = { "g_${it.first().title}" }) { pair ->
                        ExploreStackedTileRow(pair, tileCovers) { tile ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedMoodTitle = tile.title
                            selectedMoodQuery = tile.query
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ExploreStackedTileRow(
    pair: List<ExploreTileSpec>,
    covers: Map<String, List<String>>,
    onClick: (ExploreTileSpec) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        pair.forEach { tile ->
            val arts = covers[tile.title].orEmpty()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(76.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(tile.tint, Color(0xFF141418))))
                    .clickable { onClick(tile) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = tile.title,
                    color = Color.White,
                    fontFamily = MusicUiFont,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.56f),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(68.dp)
                        .height(54.dp),
                ) {
                    if (arts.isNotEmpty()) {
                        Art(
                            arts.first(),
                            Modifier
                                .size(42.dp)
                                .align(Alignment.TopStart)
                                .graphicsLayer { rotationZ = -10f },
                            RoundedCornerShape(8.dp),
                        )
                    } else {
                        Box(
                            Modifier
                                .size(42.dp)
                                .align(Alignment.TopStart)
                                .graphicsLayer { rotationZ = -10f }
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x22FFFFFF)),
                        )
                    }
                    if (arts.size > 1) {
                        Art(
                            arts[1],
                            Modifier
                                .size(44.dp)
                                .align(Alignment.BottomEnd)
                                .graphicsLayer { rotationZ = 6f },
                            RoundedCornerShape(8.dp),
                        )
                    } else {
                        Box(
                            Modifier
                                .size(44.dp)
                                .align(Alignment.BottomEnd)
                                .graphicsLayer { rotationZ = 6f }
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x33FFFFFF)),
                        )
                    }
                }
            }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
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
                            Art(item.thumbnail, Modifier.size(144.dp), if (item is ArtistItem) CircleShape else RoundedCornerShape(14.dp))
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
private fun MoodGenreDetailScreen(
    title: String,
    query: String,
    onBack: () -> Unit,
    open: (YTItem, List<SongItem>) -> Unit,
) {
    var playlists by remember(title, query) { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    var songs by remember(title, query) { mutableStateOf<List<SongItem>>(emptyList()) }
    var albums by remember(title, query) { mutableStateOf<List<AlbumItem>>(emptyList()) }
    var loading by remember(title, query) { mutableStateOf(true) }

    LaunchedEffect(title, query) {
        loading = true
        val pJob = launch {
            MusicRepository.search("$title playlist", SearchFilter.FEATURED_PLAYLISTS).onSuccess { res ->
                playlists = res.items.filterIsInstance<PlaylistItem>()
                    .ifEmpty { res.sections.flatMap { it.items }.filterIsInstance<PlaylistItem>() }
                    .distinctBy { it.id }
            }
        }
        val sJob = launch {
            MusicRepository.search(query, SearchFilter.SONGS).onSuccess { res ->
                songs = res.items.filterIsInstance<SongItem>()
                    .ifEmpty { res.sections.flatMap { it.items }.filterIsInstance<SongItem>() }
                    .distinctBy { it.id }
            }
        }
        val aJob = launch {
            MusicRepository.search(title, SearchFilter.ALBUMS).onSuccess { res ->
                albums = res.items.filterIsInstance<AlbumItem>()
                    .ifEmpty { res.sections.flatMap { it.items }.filterIsInstance<AlbumItem>() }
                    .distinctBy { it.id }
            }
        }
        pJob.join(); sJob.join(); aJob.join()
        loading = false
    }

    val heroCover = playlists.firstOrNull()?.thumbnail ?: songs.firstOrNull()?.thumbnail
    val collagePool = remember(playlists, songs, albums) {
        (playlists.mapNotNull { it.thumbnail } +
            songs.mapNotNull { it.thumbnail } +
            albums.mapNotNull { it.thumbnail }).distinct()
    }
    val description = remember(title) { moodEditorialDescription(title) }
    val currentId = playerValue { it.currentSong?.id }
    val listState = rememberLazyListState()
    val collapseProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 220f).coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF000000))) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 110.dp),
        ) {
            // Blurred Edge-to-Edge Editorial Hero Header (matches status bar gradient)
            item(key = "mood_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                ) {
                    if (!heroCover.isNullOrBlank()) {
                        AsyncImage(
                            model = heroCover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .blur(46.dp)
                                .graphicsLayer { alpha = 0.62f },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0x33000000),
                                    0.65f to Color(0xBB000000),
                                    1f to Color(0xFF000000),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 18.dp, end = 18.dp, top = 58.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontFamily = MusicUiFont,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.6).sp,
                            modifier = Modifier.graphicsLayer {
                                alpha = (1f - collapseProgress * 1.35f).coerceIn(0f, 1f)
                                translationY = -collapseProgress * 18f
                            },
                        )
                        Text(
                            text = description,
                            color = Color(0xCCFFFFFF),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

        if (loading && playlists.isEmpty() && songs.isEmpty()) {
            item(key = "mood_loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
        }

        // Shelf 1: Curated Playlists
        if (playlists.isNotEmpty()) {
            item(key = "mood_playlists_hdr") {
                Text(
                    text = "$title blends",
                    color = Color.White,
                    fontFamily = MusicUiFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
            item(key = "mood_playlists_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(playlists.take(10), key = { "mpl_${it.id}" }) { pl ->
                        Column(Modifier.width(148.dp).clickable { open(pl, songs) }) {
                            Art(pl.thumbnail, Modifier.size(148.dp), RoundedCornerShape(14.dp))
                            Text(
                                pl.title,
                                Modifier.padding(top = 6.dp),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                subtitle(pl),
                                color = Color(0x88FFFFFF),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Shelf 2: "From the community" — Big Square 4-5 Cover Collage Cards
        if (playlists.isNotEmpty() || collagePool.size >= 4) {
            val communityItems = if (playlists.size > 3) playlists.drop(2).take(8) else playlists
            item(key = "community_hdr") {
                Text(
                    text = "From the community",
                    color = Color.White,
                    fontFamily = MusicUiFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 10.dp),
                )
            }
            item(key = "community_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(communityItems, key = { i, pl -> "comm_${pl.id}_$i" }) { cardIdx, pl ->
                        val cardCovers = remember(pl.id, collagePool) {
                            val rotated = if (collagePool.isEmpty()) emptyList()
                            else List(5) { offset -> collagePool[(cardIdx * 2 + offset) % collagePool.size] }
                            (listOfNotNull(pl.thumbnail) + rotated).distinct().take(5)
                        }
                        CommunityPlaylistCollageCard(
                            playlist = pl,
                            covers = cardCovers,
                            onClick = { open(pl, songs) },
                        )
                    }
                }
            }
        }

        // Shelf 3: Albums & Mixes
        if (albums.isNotEmpty()) {
            item(key = "mood_albums_hdr") {
                Text(
                    text = "Unwind + explore",
                    color = Color.White,
                    fontFamily = MusicUiFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 10.dp),
                )
            }
            item(key = "mood_albums_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(albums.take(10), key = { "malb_${it.id}" }) { alb ->
                        Column(Modifier.width(148.dp).clickable { open(alb, songs) }) {
                            Art(alb.thumbnail, Modifier.size(148.dp), RoundedCornerShape(14.dp))
                            Text(
                                alb.title,
                                Modifier.padding(top = 6.dp),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                subtitle(alb),
                                color = Color(0x88FFFFFF),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Shelf 4: Top Tracks in Mood/Genre
        if (songs.isNotEmpty()) {
            item(key = "mood_tracks_hdr") {
                Text(
                    text = "Popular in $title",
                    color = Color.White,
                    fontFamily = MusicUiFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp),
                )
            }
            items(songs.take(25), key = { "ms_${it.id}" }) { s ->
                SongRow(s, s.id == currentId) { open(s, songs) }
            }
        }
        }

        // Pinned Collapsing Top Bar with Blurred Backdrop & Sliding Title
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            if (collapseProgress > 0.02f) {
                if (!heroCover.isNullOrBlank()) {
                    AsyncImage(
                        model = heroCover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .blur(32.dp)
                            .graphicsLayer { alpha = (collapseProgress * 0.45f).coerceIn(0f, 0.45f) },
                    )
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0xEE000000).copy(alpha = (collapseProgress * 0.92f).coerceIn(0f, 0.92f)),
                                0.78f to Color(0xCC000000).copy(alpha = (collapseProgress * 0.80f).coerceIn(0f, 0.80f)),
                                1f to Color.Transparent,
                            ),
                        ),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color(0x44FFFFFF),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = MusicUiFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = collapseProgress
                        translationY = (1f - collapseProgress) * 16f
                    },
                )
            }
        }
    }
}

@Composable
private fun CommunityPlaylistCollageCard(
    playlist: PlaylistItem,
    covers: List<String>,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF131315),
        modifier = Modifier.width(236.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // 4-5 Tilted Overlapping Collage Images
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0B0B0D)),
            ) {
                val placements = listOf(
                    Triple(Alignment.TopStart, -12f, 84.dp),
                    Triple(Alignment.TopEnd, 11f, 82.dp),
                    Triple(Alignment.BottomStart, 7f, 78.dp),
                    Triple(Alignment.BottomEnd, -8f, 86.dp),
                    Triple(Alignment.Center, 3f, 92.dp),
                )
                placements.forEachIndexed { idx, (align, rot, sz) ->
                    val imgUrl = covers.getOrNull(idx)
                    if (!imgUrl.isNullOrBlank()) {
                        Art(
                            url = imgUrl,
                            modifier = Modifier
                                .align(align)
                                .padding(
                                    start = if (align == Alignment.TopStart || align == Alignment.BottomStart) 10.dp else 0.dp,
                                    end = if (align == Alignment.TopEnd || align == Alignment.BottomEnd) 10.dp else 0.dp,
                                    top = if (align == Alignment.TopStart || align == Alignment.TopEnd) 8.dp else 0.dp,
                                    bottom = if (align == Alignment.BottomStart || align == Alignment.BottomEnd) 8.dp else 0.dp,
                                )
                                .size(sz)
                                .graphicsLayer { rotationZ = rot },
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = playlist.title,
                color = Color.White,
                fontFamily = MusicUiFont,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = playlist.subtitle?.takeIf { it.isNotBlank() } ?: subtitle(playlist),
                color = Color(0x88FFFFFF),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun moodEditorialDescription(title: String): String = when (title.lowercase()) {
    "chill" -> "Low-tempo, low-pressure listening - downtempo electronica, soft indie, quiet soul and lo-fi beats made for unhurried music."
    "commute" -> "Upbeat sing-alongs, smooth grooves and feel-good anthems to make every drive or train ride fly by."
    "energize" -> "High-voltage hooks, punchy basslines and driving rhythms built to lift your momentum instantly."
    "feel good" -> "Sunlit melodies, warm vocals and uplifting choruses curated to put you in a bright mood."
    "focus" -> "Minimal vocals, ambient textures and steady instrumental beats designed for deep concentration."
    "gaming" -> "Adrenaline-fueled synths, phonk, electronic drops and soundtrack energy for long sessions."
    "party" -> "Club-ready bangers, dancefloor remixes and nonstop crowd favorites."
    "romance" -> "Intimate acoustics, R&B slow jams and heartfelt ballads for late-night listening."
    "sad" -> "Stripped-back vocals, moody keys and cathartic tracks when you want music that understands."
    "sleep" -> "Weightless ambient soundscapes, soft piano and hushed acoustics to help you drift off."
    "workout" -> "Relentless tempo, heavy drops and high-BPM tracks to power through your hardest sets."
    else -> "Curated playlists, community blends, albums and top tracks in $title."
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

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF000000)),
    ) {
        val heroPulse = rememberInfiniteTransition(label = "genrePulse")
        val glowAlpha by heroPulse.animateFloat(
            initialValue = 0.22f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "genreGlow",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF5B3FD6).copy(alpha = glowAlpha), Color(0xFF0C0C10), Color(0xFF000000))
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                    }
                    Column(Modifier.padding(start = 4.dp)) {
                        Text(
                            text = "EXPLORE",
                            fontSize = 10.sp,
                            letterSpacing = 1.8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0x99FFFFFF),
                        )
                        Text(
                            text = link.title,
                            fontFamily = MusicUiFont,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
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
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black,
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    if (isShuffling) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                    else Icon(Icons.Rounded.Shuffle, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Random", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        androidx.compose.animation.AnimatedContent(
            targetState = isLoading,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(tween(260)) + androidx.compose.animation.slideInVertically(tween(260)) { it / 16 }) togetherWith
                    androidx.compose.animation.fadeOut(tween(180))
            },
            label = "genreBody",
        ) { loading ->
            if (loading) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Color.White) }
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
            modifier = Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(14.dp)),
            placeholder = { Text("Songs, anime OSTs, artists") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (text.isNotEmpty()) IconButton({ text = ""; query = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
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
                            Icon(Icons.Rounded.History, null, Modifier.size(19.dp), tint = Color(0x88FFFFFF))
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
                                Icon(Icons.Rounded.Close, "Remove", Modifier.size(16.dp), tint = Color(0x77FFFFFF))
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
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF0A0A0C))
                                            .clickable { submitQuery(trend) }
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.TrendingUp, null, Modifier.size(16.dp), tint = Color(0xAAFFFFFF))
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
                                Icon(Icons.Rounded.PlaylistAdd, "Add to playlist", tint = Color.White)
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
                                    Icon(Icons.Rounded.Shuffle, "Shuffle", tint = Color.White, modifier = Modifier.size(24.dp))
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
                                        Icons.Rounded.PlayArrow,
                                        "Play",
                                        tint = Color(0xFF0A0A0A),
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                                val followedArtists = playerValue { it.followedArtists }
                                val isFollowed = remember(followedArtists, resolvedArtist.id) {
                                    followedArtists.any { it.id == resolvedArtist.id }
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        MusicRepository.toggleFollowArtist(resolvedArtist)
                                    },
                                    shape = CircleShape,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isFollowed) Color.White else Color(0x55FFFFFF)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isFollowed) Color.White else Color.Transparent,
                                        contentColor = if (isFollowed) Color.Black else Color.White,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(if (isFollowed) "Following" else "Follow", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isFav = !isFav
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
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
                                        imageVector = Icons.Rounded.PlaylistAdd,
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
                            .mochyPress { open(alb, allSongs) }
                            .clip(RoundedCornerShape(14.dp))
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Art(alb.thumbnail, Modifier.size(64.dp), RoundedCornerShape(14.dp))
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
                                        if (secItem is ArtistItem) CircleShape else RoundedCornerShape(14.dp),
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
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(14.dp))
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
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.size(14.dp))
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
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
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
                                Art(item.thumbnail, Modifier.size(144.dp), if (item is ArtistItem) CircleShape else RoundedCornerShape(14.dp))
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
        items(links) { link ->
            androidx.compose.material3.FilledTonalButton({ open(link, emptyList()) }) { Text(link.title) }
        }
    }
}

@Composable
internal fun Art(url: Any?, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp)) {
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
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(22.dp)),
    ) {
        // Swipe background: Right = Play next, Left = Add to queue
        if (swipeX.value > 8f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF1A2A1E))
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play next", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        } else if (swipeX.value < -8f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF1F232B))
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add to queue", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeX.value.roundToInt(), 0) }
                .clip(RoundedCornerShape(22.dp))
                .background(if (current) Color(0xFF24232B) else Color(0xFF000000))
                .pointerInput(song.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val threshold = 180f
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
                            swipeX.snapTo((swipeX.value + dx).coerceIn(-340f, 340f))
                        }
                    }
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                Icon(Icons.Rounded.MoreVert, "Options", tint = Color(0xAAFFFFFF), modifier = Modifier.size(19.dp))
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
                    leadingContent = { Icon(Icons.Rounded.Sensors, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        MusicRepository.startRadio(song)
                        showMenu = false
                    },
                )
                ListItem(
                    headlineContent = { Text("Play next") },
                    leadingContent = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        MusicRepository.playNext(song)
                        showMenu = false
                    },
                )
                ListItem(
                    headlineContent = { Text("Add to queue") },
                    leadingContent = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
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
                    leadingContent = { Icon(Icons.Rounded.Download, null) },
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
                    leadingContent = { Icon(Icons.Rounded.PlaylistAdd, null) },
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


@Composable
private fun ImportPlaylistDialog(
    initialName: String = "",
    initialInput: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    var input by remember(initialInput) { mutableStateOf(initialInput) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            val rawName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment ?: "Imported Playlist"
            if (name.isBlank()) name = rawName.substringBeforeLast('.').ifBlank { "Imported Playlist" }
            if (text.isNotBlank()) {
                input = text
                status = "Loaded $rawName"
            } else {
                status = "Could not read file."
            }
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141417),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Import playlist", fontFamily = MusicUiFont, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Choose file (.m3u, .csv, .json)", fontSize = 13.sp)
                }
                androidx.compose.material3.OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                androidx.compose.material3.OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("YouTube / Spotify / Apple link, M3U, CSV or JSON") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (status.isNotBlank()) {
                    Text(status, fontSize = 12.sp, color = Color(0xAAFFFFFF))
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = !busy && input.isNotBlank(),
                onClick = {
                    busy = true
                    status = "Importing…"
                    scope.launch {
                        MusicRepository.importPlaylist(name, input) { status = it }
                            .onSuccess { onDismiss() }
                            .onFailure { status = it.message ?: "Import failed."; busy = false }
                    }
                },
            ) { Text("Import") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private object ImportPlatformSvg {
    val YouTubeMusic: ImageVector by lazy {
        buildImportSvg("yt_music") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
                reflectiveCurveToRelative(10f, -4.48f, 10f, -10f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f)
                close()
                moveTo(12f, 17.5f)
                curveToRelative(-3.03f, 0f, -5.5f, -2.47f, -5.5f, -5.5f)
                reflectiveCurveTo(8.97f, 6.5f, 12f, 6.5f)
                reflectiveCurveToRelative(5.5f, 2.47f, 5.5f, 5.5f)
                reflectiveCurveToRelative(-2.47f, 5.5f, -5.5f, 5.5f)
                close()
                moveTo(10f, 9f)
                lineTo(15.5f, 12f)
                lineTo(10f, 15f)
                close()
            }
        }
    }
    val Spotify: ImageVector by lazy {
        buildImportSvg("spotify") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
                reflectiveCurveToRelative(10f, -4.48f, 10f, -10f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f)
                close()
                moveTo(16.6f, 16.4f)
                curveToRelative(-0.2f, 0.3f, -0.6f, 0.4f, -0.9f, 0.2f)
                curveToRelative(-2.4f, -1.5f, -5.5f, -1.8f, -9.1f, -1f)
                curveToRelative(-0.4f, 0.1f, -0.7f, -0.1f, -0.8f, -0.5f)
                curveToRelative(-0.1f, -0.4f, 0.1f, -0.7f, 0.5f, -0.8f)
                curveToRelative(3.9f, -0.9f, 7.3f, -0.5f, 10.1f, 1.2f)
                curveToRelative(0.3f, 0.2f, 0.4f, 0.6f, 0.2f, 0.9f)
                close()
                moveTo(17.8f, 13.7f)
                curveToRelative(-0.2f, 0.4f, -0.7f, 0.5f, -1.1f, 0.3f)
                curveToRelative(-2.8f, -1.7f, -7f, -2.2f, -10.3f, -1.2f)
                curveToRelative(-0.4f, 0.1f, -0.9f, -0.1f, -1f, -0.5f)
                curveToRelative(-0.1f, -0.4f, 0.1f, -0.9f, 0.5f, -1f)
                curveToRelative(3.8f, -1.1f, 8.4f, -0.6f, 11.6f, 1.3f)
                curveToRelative(0.4f, 0.2f, 0.5f, 0.7f, 0.3f, 1.1f)
                close()
                moveTo(17.9f, 10.9f)
                curveToRelative(-3.3f, -2f, -8.8f, -2.2f, -12f, -1.2f)
                curveToRelative(-0.5f, 0.2f, -1f, -0.1f, -1.2f, -0.6f)
                curveToRelative(-0.2f, -0.5f, 0.1f, -1f, 0.6f, -1.2f)
                curveToRelative(3.7f, -1.1f, 9.7f, -0.9f, 13.5f, 1.4f)
                curveToRelative(0.5f, 0.3f, 0.6f, 0.9f, 0.3f, 1.3f)
                curveToRelative(-0.3f, 0.4f, -0.8f, 0.6f, -1.2f, 0.3f)
                close()
            }
        }
    }
    val AppleMusic: ImageVector by lazy {
        buildImportSvg("apple_music") {
            path(fill = SolidColor(Color.White)) {
                moveTo(17f, 3.5f)
                lineTo(9f, 5.2f)
                curveTo(8.4f, 5.3f, 8f, 5.8f, 8f, 6.4f)
                verticalLineTo(15.2f)
                curveTo(7.5f, 14.9f, 6.9f, 14.8f, 6.2f, 15f)
                curveTo(4.9f, 15.3f, 4f, 16.5f, 4.2f, 17.8f)
                curveTo(4.5f, 19.1f, 5.8f, 20f, 7.1f, 19.7f)
                curveTo(8.3f, 19.4f, 9.2f, 18.4f, 9.2f, 17.1f)
                verticalLineTo(9.4f)
                lineTo(16f, 8f)
                verticalLineTo(13.6f)
                curveTo(15.5f, 13.3f, 14.9f, 13.2f, 14.2f, 13.4f)
                curveTo(12.9f, 13.7f, 12f, 14.9f, 12.2f, 16.2f)
                curveTo(12.5f, 17.5f, 13.8f, 18.4f, 15.1f, 18.1f)
                curveTo(16.3f, 17.8f, 17.2f, 16.8f, 17.2f, 15.5f)
                verticalLineTo(4.7f)
                curveTo(17.2f, 4f, 17.6f, 3.4f, 17f, 3.5f)
                close()
            }
        }
    }
    val PlaylistFile: ImageVector by lazy {
        buildImportSvg("playlist_file") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 2f)
                curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
                verticalLineTo(20f)
                curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
                horizontalLineTo(18f)
                curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
                verticalLineTo(8f)
                lineTo(14f, 2f)
                close()
                moveTo(13f, 9f)
                verticalLineTo(3.5f)
                lineTo(18.5f, 9f)
                close()
                moveTo(13f, 12f)
                verticalLineTo(16.5f)
                curveTo(13f, 17.9f, 11.9f, 19f, 10.5f, 19f)
                reflectiveCurveTo(8f, 17.9f, 8f, 16.5f)
                reflectiveCurveTo(9.1f, 14f, 10.5f, 14f)
                curveTo(10.9f, 14f, 11.2f, 14.1f, 11.5f, 14.2f)
                verticalLineTo(11f)
                horizontalLineTo(16f)
                verticalLineTo(12.5f)
                close()
            }
        }
    }
}

private inline fun buildImportSvg(
    name: String,
    block: ImageVector.Builder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply(block).build()
