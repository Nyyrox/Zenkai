package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.Intent
import com.nyyrox.aniverse.ui.components.ZenkaExpression
import com.nyyrox.aniverse.ui.components.ZenkaStateView
import com.nyyrox.aniverse.ui.components.rememberZenkaErrorExpression
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.AnimeRecommendation
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.download.DownloadManager
import com.nyyrox.aniverse.data.download.DownloadManager.Companion.normalizeTmdbImageUrl
import com.nyyrox.aniverse.data.download.DownloadStatus
import com.nyyrox.aniverse.data.movie.MovieDetails
import com.nyyrox.aniverse.data.movie.MovieEpisode
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.components.DownloadMovieOptionsSheet
import com.nyyrox.aniverse.ui.components.HeroTrailerBackground
import com.nyyrox.aniverse.ui.components.TrailerOverlayVideo
import com.nyyrox.aniverse.ui.components.TrailerPlayerOverlay
import com.nyyrox.aniverse.ui.theme.GlassBackdropHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

private const val MOVIE_TABS_INDEX = 2
private val MovieTabsHeight = 54.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailsScreen(
    id: Int,
    type: String, // "movie" or "tv"
    onBack: () -> Unit,
    onPlay: (id: Int, type: String, season: Int, episode: Int) -> Unit,
    onMovieClick: ((id: Int, type: String, title: String?, poster: String?) -> Unit)? = null,
    cachedTitle: String? = null,
    cachedPoster: String? = null,
    isCovered: Boolean = false,
    extensionRequestToken: String? = null,
    onPlayExtension: ((token: String, season: Int, episode: Int, audio: String?) -> Unit)? = null,
    onExtensionMovieClick: ((com.nyyrox.aniverse.data.movie.ExtensionCatalogItem) -> Unit)? = null,
    onBookmarksChanged: () -> Unit = {}
) {
    val p = rememberHomePalette()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val extLaunchReq = remember(extensionRequestToken) {
        com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(extensionRequestToken)
    }
    val isExtensionMode = extLaunchReq != null
    var extDetailState by remember(extensionRequestToken) {
        mutableStateOf(
            com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getCachedDetailState(extensionRequestToken)
        )
    }
    var selectedExtDub by remember(extensionRequestToken) { mutableStateOf(extLaunchReq?.audio) }
    val effectiveType = extDetailState?.details?.type ?: type
    val isTv = effectiveType.equals("tv", ignoreCase = true) ||
        effectiveType.equals("series", ignoreCase = true) ||
        effectiveType.equals("anime", ignoreCase = true)

    val storage = remember { StorageManager(context) }
    val downloadManager = remember { DownloadManager.getInstance(context) }
    val movieTasks by downloadManager.movieTasks.collectAsState()
    val downloadedMovies by downloadManager.downloadedMovies.collectAsState()
    val installedExtensions by ZenkaiPluginManager.installedExtensions.collectAsState()
    val pluginStates by ZenkaiPluginManager.plugins.collectAsState()
    var showSourcePickerSheet by remember { mutableStateOf(false) }

    var details by remember(id, type, extensionRequestToken) { mutableStateOf<MovieDetails?>(null) }
    var isLoading by remember(id, type, extensionRequestToken) { mutableStateOf(true) }
    var errorMessage by remember(id, type, extensionRequestToken) { mutableStateOf<String?>(null) }

    val effectiveId = remember(id, extDetailState, extLaunchReq) {
        extDetailState?.details?.id?.takeIf { it != 0 }
            ?: id.takeIf { it != 0 }
            ?: extLaunchReq?.let {
                com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.stableSyntheticMovieId(
                    it.item.serverId, it.item.url, it.item.title
                )
            }
            ?: 0
    }

    val triggerPlay: (Int, Int) -> Unit = { playSeason, playEpisode ->
        if (extensionRequestToken != null && onPlayExtension != null) {
            onPlayExtension(extensionRequestToken, playSeason, playEpisode, selectedExtDub)
        } else {
            onPlay(id, type, playSeason, playEpisode)
        }
    }

    val savedHistory = remember(effectiveId, effectiveType) {
        storage.getMovieHistory().firstOrNull { it.id == effectiveId && it.type.equals(effectiveType, ignoreCase = true) }
    }
    val resumeSeason = savedHistory?.season ?: (extLaunchReq?.season ?: 1)
    val resumeEpisode = savedHistory?.episode ?: (extLaunchReq?.episode ?: 1)
    val hasResume = savedHistory != null && savedHistory.positionMs > 2000L

    var selectedSeason by remember(effectiveId, effectiveType) { mutableIntStateOf(resumeSeason.coerceAtLeast(1)) }
    var seasonEpisodes by remember(effectiveId, effectiveType) { mutableStateOf<List<MovieEpisode>>(emptyList()) }
    var isLoadingEpisodes by remember { mutableStateOf(false) }

    var selectedTab by remember(id, type, extensionRequestToken) { mutableIntStateOf(0) }
    var isBookmarked by remember(id, type, extensionRequestToken) { mutableStateOf(storage.isMovieBookmarked(id, type)) }
    var isSynopsisExpanded by remember(id, type, extensionRequestToken) { mutableStateOf(false) }
    var episodeSearchQuery by remember(id, type, extensionRequestToken) { mutableStateOf("") }
    var isOldestFirst by remember(id, type, extensionRequestToken) { mutableStateOf(true) }
    var isEpisodeGridView by remember(id, type, extensionRequestToken) { mutableStateOf(false) }
    var selectedEpPage by remember(id, selectedSeason, extensionRequestToken) { mutableIntStateOf(0) }

    var activeTrailerVideo by remember(id, type, extensionRequestToken) { mutableStateOf<TrailerOverlayVideo?>(null) }
    var isHeroTrailerReady by remember(id, type, extensionRequestToken) { mutableStateOf(false) }
    var isHeroTrailerMuted by remember(id, type, extensionRequestToken) { mutableStateOf(true) }

    val lazyListState = rememberLazyListState()
    var showDownloadOptionsSheet by remember { mutableStateOf(false) }
    var downloadTargetSeason by remember { mutableIntStateOf(1) }
    var downloadTargetEpisode by remember { mutableIntStateOf(1) }
    var downloadTargetEpTitle by remember { mutableStateOf<String?>(null) }
    var downloadTargetRange by remember { mutableStateOf<IntRange?>(null) }
    var downloadTargetSeasons by remember { mutableStateOf<List<com.nyyrox.aniverse.data.movie.MovieSeason>>(emptyList()) }
    var selectedCastMember by remember { mutableStateOf<com.nyyrox.aniverse.data.movie.MovieCast?>(null) }
    var castCredits by remember { mutableStateOf<List<com.nyyrox.aniverse.data.movie.MovieItem>>(emptyList()) }
    var castCreditsLoading by remember { mutableStateOf(false) }

    val knownTitle = cachedTitle ?: savedHistory?.title
    val rawPoster = cachedPoster ?: savedHistory?.posterUrl ?: savedHistory?.poster
    val knownPoster = rawPoster?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it" }
    val knownMeta = remember(isTv) { listOf(if (isTv) "Series" else "Movie") }

    fun loadDetails() {
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                if (extensionRequestToken != null) {
                    val state = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.loadExtensionDetails(extensionRequestToken)
                    if (state != null) {
                        extDetailState = state
                        details = state.details
                        if (selectedExtDub == null && state.dubStatuses.isNotEmpty()) {
                            selectedExtDub = state.dubStatuses.first()
                        }
                    } else {
                        val offline = downloadManager.getOfflineMovieDetails(effectiveId)
                        if (offline != null) {
                            details = offline
                        } else {
                            errorMessage = "Could not load details from extension."
                        }
                    }
                } else {
                    val d = MovieRepository.getDetails(id, type) ?: downloadManager.getOfflineMovieDetails(id)
                    details = d
                    if (d == null) errorMessage = "Could not load title information."
                }
            } catch (e: Exception) {
                val offline = downloadManager.getOfflineMovieDetails(effectiveId)
                if (offline != null) {
                    details = offline
                } else {
                    errorMessage = e.message ?: "Failed to load details"
                }
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(id, type, extensionRequestToken) { loadDetails() }

    LaunchedEffect(id, isTv, selectedSeason, extDetailState, selectedExtDub) {
        if (isTv) {
            isLoadingEpisodes = true
            try {
                val extState = extDetailState
                val onlineEps = if (extState != null && extState.episodesByDubAndSeason.isNotEmpty()) {
                    val dubKey = selectedExtDub?.takeIf { it in extState.episodesByDubAndSeason }
                        ?: extState.episodesByDubAndSeason.keys.first()
                    extState.episodesByDubAndSeason[dubKey]?.get(selectedSeason).orEmpty()
                } else if (id > 0) {
                    MovieRepository.getEpisodes(id, selectedSeason)
                } else emptyList()
                seasonEpisodes = onlineEps.ifEmpty {
                    downloadManager.getOfflineSeasonEpisodes(effectiveId, selectedSeason)
                }
            } catch (_: Exception) {
                seasonEpisodes = downloadManager.getOfflineSeasonEpisodes(effectiveId, selectedSeason)
            }
            isLoadingEpisodes = false
        }
    }

    GlassBackdropHost(background = { HomeBackdrop(p) }) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.pageBrush)
        ) {
            DetailBackdrop(p, details?.backdropUrl ?: knownPoster)

            if (isLoading && details == null) {
                DetailLoadingCard(
                    cachedPoster = knownPoster,
                    title = knownTitle,
                    meta = knownMeta,
                    onBack = onBack,
                    coordinator = null
                )
            } else if (errorMessage != null && details == null) {
                val errExpr = rememberZenkaErrorExpression(errorMessage)
                Box(modifier = Modifier.fillMaxSize()) {
                    ZenkaStateView(
                        expression = errExpr,
                        badgeLabel = if (errExpr == ZenkaExpression.NO_INTERNET) "OFFLINE" else "404 • NOT FOUND",
                        title = if (errExpr == ZenkaExpression.NO_INTERNET) "No Internet Connection" else "Title Not Found",
                        subtitle = errorMessage ?: "Failed to load",
                        accentColor = p.accentA,
                        primaryActionLabel = "Retry",
                        onPrimaryAction = { loadDetails() },
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        GlassCircleButton(p, 40.dp, onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = p.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            } else if (details != null) {
                val d = details!!
                val validSeasons = remember(d.seasons) { d.seasons.filter { it.seasonNumber > 0 } }
                LaunchedEffect(validSeasons) {
                    if (isTv && validSeasons.isNotEmpty() && validSeasons.none { it.seasonNumber == selectedSeason }) {
                        selectedSeason = validSeasons.first().seasonNumber
                    }
                }

                val seen = remember(d.id, type) { mutableSetOf<String>() }
                val barHeightPx = with(density) { (WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 48.dp).toPx() }
                val barStartPx = with(density) { 220.dp.toPx() }
                val barRangePx = with(density) { 140.dp.toPx() }
                val episodeTopLimitPx = barHeightPx + with(density) { MovieTabsHeight.toPx() + 60.dp.toPx() }

                val scrollOffset by remember {
                    derivedStateOf {
                        val item0 = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
                        if (item0 != null) (-item0.offset).toFloat().coerceAtLeast(0f) else 100_000f
                    }
                }
                val tabsY by remember(barHeightPx) {
                    derivedStateOf {
                        val info = lazyListState.layoutInfo
                        val tabsItem = info.visibleItemsInfo.firstOrNull { it.key == "tabs" }
                        val raw = when {
                            tabsItem != null -> tabsItem.offset.toFloat()
                            lazyListState.firstVisibleItemIndex > MOVIE_TABS_INDEX -> 0f
                            else -> 10_000f
                        }
                        maxOf(raw, barHeightPx)
                    }
                }
                val tabsPin by remember(barHeightPx) {
                    derivedStateOf { ((barHeightPx + 36f - tabsY) / 36f).coerceIn(0f, 1f) }
                }
                val barAlpha by remember {
                    derivedStateOf { ((scrollOffset - barStartPx) / barRangePx).coerceIn(0f, 1f) }
                }

                val heroImages = remember(d.id, d.backdrops, d.backdropUrl, d.posterUrl) {
                    buildList {
                        d.backdropUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                        d.backdrops.filter { it.isNotBlank() && it !in this }.forEach { add(it) }
                        if (isEmpty()) d.posterUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                var currentHeroIndex by remember(d.id) { mutableIntStateOf(0) }
                LaunchedEffect(d.id, heroImages, isHeroTrailerReady) {
                    if (heroImages.size > 1 && !isHeroTrailerReady) {
                        while (isActive) {
                            delay(5000L)
                            currentHeroIndex = (currentHeroIndex + 1) % heroImages.size
                        }
                    }
                }
                val heroImageUrl = heroImages.getOrNull(currentHeroIndex % maxOf(1, heroImages.size))
                val isHeroVisible by remember { derivedStateOf { lazyListState.firstVisibleItemIndex == 0 } }
                val shouldPlayHeroTrailer = isHeroVisible && !isCovered && activeTrailerVideo == null &&
                    !com.nyyrox.aniverse.player.MiniPlayerManager.fullScreenOpen

                val totalEpCount = remember(validSeasons, seasonEpisodes) {
                    validSeasons.sumOf { it.episodeCount }.takeIf { it > 0 } ?: seasonEpisodes.size
                }

                val tabs = remember(isTv, d.collection.size) {
                    buildList {
                        add(if (isTv) "Episodes" else "Movie")
                        add("Cast")
                        add("Videos")
                        if (d.collection.isNotEmpty()) add("Franchise")
                        add("More Like This")
                    }
                }
                val activeTabIndex = selectedTab.coerceIn(0, tabs.lastIndex)
                val currentTabTitle = tabs[activeTabIndex]
                val tabLabels = remember(tabs, totalEpCount, seasonEpisodes.size, d.cast.size, d.videos.size, d.collection.size) {
                    tabs.map { t ->
                        when (t) {
                            "Episodes" -> if (seasonEpisodes.isNotEmpty()) "Episodes (${seasonEpisodes.size})" else "Episodes"
                            "Cast" -> if (d.cast.isNotEmpty()) "Cast (${d.cast.size})" else "Cast"
                            "Videos" -> if (d.videos.isNotEmpty()) "Videos (${d.videos.size})" else "Videos"
                            "Franchise" -> "Franchise (${d.collection.size})"
                            else -> t
                        }
                    }
                }

                LaunchedEffect(activeTabIndex) {
                    if (tabsY <= barHeightPx + 1f && lazyListState.firstVisibleItemIndex >= MOVIE_TABS_INDEX) {
                        lazyListState.scrollToItem(MOVIE_TABS_INDEX)
                        lazyListState.scrollBy(-barHeightPx)
                    }
                }

                val filteredEpisodes = remember(seasonEpisodes, episodeSearchQuery, isOldestFirst) {
                    val q = episodeSearchQuery.trim()
                    val base = if (q.isEmpty()) seasonEpisodes else seasonEpisodes.filter { ep ->
                        ep.name.contains(q, ignoreCase = true) ||
                            ep.episodeNumber.toString() == q ||
                            ep.overview.contains(q, ignoreCase = true)
                    }
                    if (isOldestFirst) base else base.reversed()
                }
                val epPageSize = 25
                val epPageCount = ((filteredEpisodes.size + epPageSize - 1) / epPageSize).coerceAtLeast(1)
                val safeEpPage = selectedEpPage.coerceIn(0, epPageCount - 1)
                val pageEpisodes = remember(filteredEpisodes, safeEpPage) {
                    if (filteredEpisodes.isEmpty()) emptyList()
                    else filteredEpisodes.drop(safeEpPage * epPageSize).take(epPageSize)
                }

                val shareTitle = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        this.type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Watch ${d.title} on ZENKAI!\nhttps://zenkai.cfd/movies/$type/$id")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share ${d.title}"))
                }

                val bookmarkAction = {
                    val fullPoster = normalizeTmdbImageUrl(d.poster, isBackdrop = false)
                    val fullBackdrop = normalizeTmdbImageUrl(d.backdrop ?: d.poster, isBackdrop = true)
                    isBookmarked = storage.toggleMovieBookmark(id, type, d.title, fullPoster, fullBackdrop)
                    onBookmarksChanged()
                    android.widget.Toast.makeText(
                        context,
                        if (isBookmarked) "Saved to Bookmarks" else "Removed from Bookmarks",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }

                val extRecommendations = remember(extDetailState) {
                    extDetailState?.recommendations.orEmpty()
                }
                val recPosterItems = remember(d.similar, extRecommendations) {
                    if (extRecommendations.isNotEmpty()) {
                        extRecommendations.mapIndexed { idx, rec ->
                            AnimeRecommendation(
                                id = idx + 1,
                                title = rec.title,
                                cover = rec.posterUrl,
                                banner = rec.posterUrl.takeIf { it.isNotBlank() },
                                score = rec.scoreText?.toDoubleOrNull()?.let { (it * 10).toInt() },
                                format = if (rec.type.equals("tv", true) || rec.type.equals("anime", true)) "TV" else "MOVIE"
                            )
                        }
                    } else {
                        d.similar.map { s ->
                            AnimeRecommendation(
                                id = s.id,
                                title = s.title,
                                cover = s.posterUrl ?: "",
                                banner = s.backdropUrl,
                                score = s.rating?.let { (it * 10).toInt() },
                                format = if (s.type.equals("tv", true)) "TV" else "MOVIE"
                            )
                        }
                    }
                }
                val franchiseItems = remember(d.collection) {
                    d.collection.map { c ->
                        AnimeRecommendation(
                            id = c.id,
                            title = c.title,
                            cover = c.posterUrl ?: "",
                            banner = c.backdropUrl,
                            score = c.rating?.let { (it * 10).toInt() },
                            format = if (c.type.equals("tv", true)) "TV" else "MOVIE"
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // 1. BORDERLESS PARALLAX HERO (matches DetailScreen exactly)
                        item(key = "hero") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(380.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationY = scrollOffset * 0.45f
                                            compositingStrategy = CompositingStrategy.Offscreen
                                        }
                                        .drawWithContent {
                                            drawContent()
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    0f to Color.Black,
                                                    0.48f to Color.Black,
                                                    0.74f to Color.Transparent
                                                ),
                                                blendMode = BlendMode.DstIn
                                            )
                                        }
                                ) {
                                    if (!heroImageUrl.isNullOrBlank()) {
                                        Crossfade(
                                            targetState = heroImageUrl,
                                            animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                                            label = "movieHeroSlideshow",
                                            modifier = Modifier.fillMaxSize()
                                        ) { art ->
                                            AsyncImage(
                                                model = art,
                                                contentDescription = d.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                    }
                                    HeroTrailerBackground(
                                        trailerKeys = d.trailerKeys,
                                        shouldPlay = shouldPlayHeroTrailer,
                                        isMuted = isHeroTrailerMuted,
                                        modifier = Modifier.fillMaxSize(),
                                        onReadyChange = { isHeroTrailerReady = it }
                                    )
                                }

                                // Logo or Title anchored at bottom-left + bare mute/unmute toggle on the right of the same line
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (!d.logoUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = d.logoUrl,
                                                    contentDescription = d.title,
                                                    modifier = Modifier
                                                        .heightIn(max = 84.dp)
                                                        .fillMaxWidth(0.86f),
                                                    contentScale = ContentScale.Fit,
                                                    alignment = Alignment.BottomStart
                                                )
                                            } else {
                                                Text(
                                                    text = d.title,
                                                    fontSize = 27.sp,
                                                    lineHeight = 32.sp,
                                                    fontWeight = FontWeight.Black,
                                                    letterSpacing = (-0.5).sp,
                                                    color = p.text,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        AnimatedVisibility(
                                            visible = isHeroTrailerReady,
                                            enter = fadeIn(tween(300)),
                                            exit = fadeOut(tween(180))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .pressable(0.85f) { isHeroTrailerMuted = !isHeroTrailerMuted },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isHeroTrailerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = if (isHeroTrailerMuted) "Unmute trailer" else "Mute trailer",
                                                    tint = p.text,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (!d.tagline.isNullOrBlank()) {
                                        Text(
                                            text = d.tagline,
                                            fontSize = 12.5.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = p.textSub,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // 2. META SECTION: Info line, Genres, Play/Bookmark/Download/Share, Synopsis, Facts Grid
                        item(key = "meta") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                val scorePercent = d.rating?.takeIf { it > 0 }?.let { (it * 10).toInt() }
                                val infoParts = buildList<Pair<String, Color>> {
                                    d.year?.takeIf { it.isNotBlank() }?.let { add(it.take(4) to p.textSub) }
                                    add(
                                        when {
                                            effectiveType.equals("live", true) -> "Live Stream"
                                            effectiveType.equals("torrent", true) -> "Torrent"
                                            isTv -> "TV Series"
                                            else -> "Movie"
                                        } to p.textSub
                                    )
                                    if (isTv && totalEpCount > 0) {
                                        add("$totalEpCount episodes" to p.textSub)
                                    } else if (!isTv && d.runtime != null && d.runtime > 0) {
                                        add("${d.runtime} min" to p.textSub)
                                    }
                                    if (scorePercent != null && scorePercent > 0) {
                                        add("★ $scorePercent%" to p.rating)
                                    }
                                }

                                Column(
                                    modifier = Modifier.staggerIn(0, seen, "m_meta_0"),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            infoParts.forEachIndexed { i, part ->
                                                if (i > 0) withStyle(SpanStyle(color = p.textMuted)) { append("   •   ") }
                                                withStyle(SpanStyle(color = part.second, fontWeight = FontWeight.SemiBold)) { append(part.first) }
                                            }
                                        },
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp
                                    )
                                    if (d.genres.isNotEmpty()) {
                                        Text(
                                            text = d.genres.take(6).joinToString("  ·  ") { it.name },
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp,
                                            color = p.textMuted
                                        )
                                    }
                                }

                                // Primary actions row: HeroPlayButton + Bookmark + Download + Share
                                val playLabel = when {
                                    effectiveType.equals("live", true) -> "Watch Live"
                                    !isTv && hasResume -> "Continue"
                                    !isTv -> "Play"
                                    hasResume -> "Continue S$resumeSeason E$resumeEpisode"
                                    else -> "Play S$resumeSeason E$resumeEpisode"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .staggerIn(1, seen, "m_meta_1"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HeroPlayButton(
                                        label = playLabel,
                                        p = p,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        triggerPlay(resumeSeason, resumeEpisode)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .pressable(0.86f, onClick = bookmarkAction),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PopOnChange(isBookmarked) {
                                            val bmTint by animateColorAsState(
                                                targetValue = if (isBookmarked) p.rating else p.text,
                                                animationSpec = tween(220),
                                                label = "movieBookmarkTint"
                                            )
                                            Icon(
                                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = "Bookmark",
                                                tint = bmTint,
                                                modifier = Modifier.size(23.dp)
                                            )
                                        }
                                    }

                                    val curTaskKey = if (isTv) "$id:s${resumeSeason}_e$resumeEpisode" else "$id:movie"
                                    val currentMovieTask = movieTasks[curTaskKey]
                                    val seriesTasks = remember(movieTasks, id) {
                                        movieTasks.entries.filter { it.key.startsWith("$id:") }.map { it.value }
                                    }
                                    val isCurDownloading = if (isTv) {
                                        seriesTasks.any { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                                    } else {
                                        currentMovieTask != null &&
                                            (currentMovieTask.status == DownloadStatus.DOWNLOADING || currentMovieTask.status == DownloadStatus.QUEUED)
                                    }
                                    val isCurDownloaded = remember(downloadedMovies, seasonEpisodes, id, isTv, resumeSeason, resumeEpisode) {
                                        if (isTv) {
                                            seasonEpisodes.isNotEmpty() && seasonEpisodes.all { ep ->
                                                downloadManager.isMovieEpisodeDownloaded(id, selectedSeason, ep.episodeNumber)
                                            }
                                        } else {
                                            downloadManager.isMovieEpisodeDownloaded(id, resumeSeason, resumeEpisode)
                                        }
                                    }
                                    if (!effectiveType.equals("live", true)) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .pressable(0.86f) {
                                                    when {
                                                        !isTv && isCurDownloaded -> android.widget.Toast.makeText(context, "Already downloaded", android.widget.Toast.LENGTH_SHORT).show()
                                                        isCurDownloading -> {
                                                            val activeTask = if (isTv) {
                                                                seriesTasks.firstOrNull { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                                                            } else currentMovieTask
                                                            val pct = ((activeTask?.progress ?: 0f) * 100f).toInt()
                                                            android.widget.Toast.makeText(context, "Downloading: $pct%", android.widget.Toast.LENGTH_SHORT).show()
                                                        }
                                                        isTv -> {
                                                            val activeSeasons = validSeasons.ifEmpty {
                                                                listOf(
                                                                    com.nyyrox.aniverse.data.movie.MovieSeason(
                                                                        seasonNumber = selectedSeason,
                                                                        name = "Season $selectedSeason",
                                                                        episodeCount = seasonEpisodes.size.coerceAtLeast(1)
                                                                    )
                                                                )
                                                            }
                                                            val targetSeasonObj = activeSeasons.find { it.seasonNumber == selectedSeason } ?: activeSeasons.first()
                                                            val maxEp = seasonEpisodes.size.coerceAtLeast(targetSeasonObj.episodeCount).coerceAtLeast(1)
                                                            downloadTargetSeason = targetSeasonObj.seasonNumber
                                                            downloadTargetEpisode = 1
                                                            downloadTargetEpTitle = d.title
                                                            downloadTargetRange = 1..maxEp
                                                            downloadTargetSeasons = activeSeasons
                                                            showDownloadOptionsSheet = true
                                                        }
                                                        else -> {
                                                            downloadTargetSeason = resumeSeason
                                                            downloadTargetEpisode = resumeEpisode
                                                            downloadTargetEpTitle = d.title
                                                            downloadTargetRange = null
                                                            downloadTargetSeasons = emptyList()
                                                            showDownloadOptionsSheet = true
                                                        }
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isCurDownloaded -> Icons.Default.DownloadDone
                                                    isCurDownloading -> Icons.Default.Downloading
                                                    else -> Icons.Default.Download
                                                },
                                                contentDescription = "Download",
                                                tint = if (isCurDownloaded) p.rating else p.text,
                                                modifier = Modifier.size(23.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .pressable(0.86f, onClick = shareTitle),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share", tint = p.text, modifier = Modifier.size(22.dp))
                                    }
                                }

                                // Source / Extension Picker Pill (applies to MoviePlayerScreen playback)
                                if (isExtensionMode) {
                                    val lockedExtName = extDetailState?.pluginName?.takeIf { it.isNotBlank() }
                                        ?: extLaunchReq?.item?.pluginName.orEmpty().ifBlank { "Extension" }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(p.flatFill)
                                            .border(0.75.dp, p.accentA.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Dns,
                                                contentDescription = "Extension Source",
                                                tint = p.accentA,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Source · $lockedExtName",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = p.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "EXTENSION",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = p.accentA,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(p.accentA.copy(alpha = 0.14f))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                } else {
                                    val aniBridgeVersion by com.nyyrox.aniverse.data.mapping.AniBridgeResolver.mappingVersion.collectAsState()
                                    val availableSources = remember(id, type, resumeSeason, resumeEpisode, installedExtensions, pluginStates, aniBridgeVersion) {
                                        MovieRepository.getMovieServers(id, type, resumeSeason, resumeEpisode)
                                    }
                                    var selectedSourceId by remember(id, type, availableSources) {
                                        val saved = storage.getPreferredMovieServerId(id, type)
                                        val resolved = saved?.takeIf { s -> s == "auto" || availableSources.any { it.id == s } }
                                            ?: "auto"
                                        mutableStateOf(resolved)
                                    }
                                    val selectedSourceLabel = remember(selectedSourceId, availableSources) {
                                        if (selectedSourceId == "auto") {
                                            "Auto (Cascade)"
                                        } else {
                                            availableSources.firstOrNull { it.id == selectedSourceId }?.label ?: "Auto (Cascade)"
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(p.flatFill)
                                            .border(0.75.dp, p.glassBorder, RoundedCornerShape(14.dp))
                                            .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                            .pressable(0.98f) { showSourcePickerSheet = true }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Dns,
                                                contentDescription = "Source",
                                                tint = p.textSub,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Source · $selectedSourceLabel",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = p.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Choose Source",
                                            tint = p.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Synopsis
                                val cleanOverview = d.overview.trim()
                                if (cleanOverview.isNotBlank()) {
                                    val isLong = cleanOverview.length > 170
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .staggerIn(2, seen, "m_meta_2")
                                            .animateContentSize()
                                            .then(
                                                if (isLong) Modifier.pressable(0.985f, haptic = false) { isSynopsisExpanded = !isSynopsisExpanded }
                                                else Modifier
                                            ),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SectionLabel("SYNOPSIS", p)
                                        Text(
                                            text = cleanOverview,
                                            fontSize = 13.5.sp,
                                            lineHeight = 21.sp,
                                            color = p.textSub,
                                            maxLines = if (isSynopsisExpanded || !isLong) Int.MAX_VALUE else 4,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isLong) {
                                            Text(
                                                text = if (isSynopsisExpanded) "Show less" else "Read more",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = p.text
                                            )
                                        }
                                    }
                                }

                                // Facts grid (hairline-separated, identical to DetailScreen)
                                val facts = buildList {
                                    d.status?.takeIf { it.isNotBlank() }?.let { add("Status" to it) }
                                    add("Format" to (if (isTv) "TV Series" else "Movie"))
                                    if (isTv) {
                                        if (validSeasons.isNotEmpty()) add("Seasons" to "${validSeasons.size}")
                                        if (totalEpCount > 0) add("Episodes" to "$totalEpCount")
                                        d.runtime?.takeIf { it > 0 }?.let { add("Per episode" to "$it min") }
                                    } else {
                                        d.runtime?.takeIf { it > 0 }?.let { add("Runtime" to "$it min") }
                                    }
                                    d.year?.takeIf { it.isNotBlank() }?.let { add("Released" to it) }
                                    if (scorePercent != null && scorePercent > 0) add("Score" to "$scorePercent%")
                                }
                                if (facts.isNotEmpty()) {
                                    Column(modifier = Modifier.fillMaxWidth().staggerIn(3, seen, "m_meta_3")) {
                                        SectionLabel("DETAILS", p)
                                        Spacer(Modifier.height(10.dp))
                                        facts.chunked(2).forEach { pair ->
                                            HairLine(p)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                pair.forEach { (label, value) ->
                                                    DetailFact(label, value, p, Modifier.weight(1f))
                                                }
                                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                                            }
                                        }
                                        HairLine(p)
                                    }
                                }
                            }
                        }

                        // 3. TABS SPACER (overlaid by floating/sticky SlidingPillTabs)
                        item(key = "tabs") { Spacer(Modifier.height(MovieTabsHeight)) }

                        // 4. TAB CONTENTS
                        when (currentTabTitle) {
                            "Movie" -> {
                                item(key = "movie_card") {
                                    val isDl = downloadManager.isMovieEpisodeDownloaded(id, 1, 1)
                                    val mTask = movieTasks["$id:movie"]
                                    val isDling = mTask != null && (mTask.status == DownloadStatus.DOWNLOADING || mTask.status == DownloadStatus.QUEUED)
                                    val savedPos = storage.getMoviePosition(id, 1, 1)
                                    val durMs = (d.runtime ?: 100) * 60_000L
                                    val progressRatio = if (durMs > 0L && savedPos > 0L) (savedPos.toFloat() / durMs).coerceIn(0f, 1f) else 0f
                                    val thumb = d.backdropUrl ?: d.posterUrl

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 6.dp)
                                    ) {
                                        RichEpisodeCard(
                                            index = 0,
                                            seen = seen,
                                            topLimitPx = episodeTopLimitPx,
                                            fallbackThumb = thumb,
                                            epNum = 1,
                                            isMovie = true,
                                            title = d.title,
                                            overview = d.overview.ifBlank { "Watch ${d.title}" },
                                            thumb = thumb,
                                            runMin = d.runtime ?: 100,
                                            progress = progressRatio,
                                            isSelected = true,
                                            isDownloaded = isDl,
                                            isDownloading = isDling,
                                            isFiller = false,
                                            isMixed = false,
                                            p = p,
                                            onClick = { triggerPlay(1, 1) },
                                            onShare = shareTitle,
                                            onDownload = {
                                                if (isDl) {
                                                    android.widget.Toast.makeText(context, "Already downloaded", android.widget.Toast.LENGTH_SHORT).show()
                                                } else if (!isDling) {
                                                    downloadTargetSeason = 1
                                                    downloadTargetEpisode = 1
                                                    downloadTargetEpTitle = d.title
                                                    downloadTargetRange = null
                                                    downloadTargetSeasons = emptyList()
                                                    showDownloadOptionsSheet = true
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            "Episodes" -> {
                                val extDubs = extDetailState?.dubStatuses.orEmpty()
                                if (extDubs.size > 1) {
                                    item(key = "ext_dub_pills") {
                                        val dIdx = extDubs.indexOfFirst { it == selectedExtDub }.coerceAtLeast(0)
                                        SlidingPillTabs(
                                            p = p,
                                            items = extDubs,
                                            selectedIndex = dIdx,
                                            onSelect = { idx ->
                                                extDubs.getOrNull(idx)?.let { selectedExtDub = it }
                                            },
                                            edge = 18.dp,
                                            vPad = 2.dp,
                                            tabHeight = 32.dp,
                                            tabHPad = 14.dp,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                // Season picker row using SlidingPillTabs
                                if (validSeasons.size > 1) {
                                    item(key = "season_pills") {
                                        val sIdx = validSeasons.indexOfFirst { it.seasonNumber == selectedSeason }.coerceAtLeast(0)
                                        SlidingPillTabs(
                                            p = p,
                                            items = validSeasons.map { "Season ${it.seasonNumber}" },
                                            selectedIndex = sIdx,
                                            onSelect = { idx ->
                                                validSeasons.getOrNull(idx)?.let { selectedSeason = it.seasonNumber }
                                            },
                                            edge = 18.dp,
                                            vPad = 2.dp,
                                            tabHeight = 34.dp,
                                            tabHPad = 14.dp,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                // Episode search + sort + list/grid toggle + page range pills (identical to DetailScreen)
                                item(key = "ep_toolbar") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            BasicTextField(
                                                value = episodeSearchQuery,
                                                onValueChange = { episodeSearchQuery = it },
                                                singleLine = true,
                                                textStyle = TextStyle(color = p.text, fontSize = 13.5.sp),
                                                cursorBrush = SolidColor(p.accentA),
                                                modifier = Modifier.weight(1f),
                                                decorationBox = { innerTextField ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(40.dp)
                                                            .clip(RoundedCornerShape(20.dp))
                                                            .background(if (p.dark) Color(0xCC161B26) else Color(0xEBFFFFFF))
                                                            .border(1.dp, if (p.dark) Color(0x22FFFFFF) else Color(0x14000000), RoundedCornerShape(20.dp))
                                                            .padding(horizontal = 12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Icon(Icons.Default.Search, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(16.dp))
                                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                                            if (episodeSearchQuery.isEmpty()) {
                                                                Text("Search episode...", fontSize = 13.sp, color = p.textMuted)
                                                            }
                                                            innerTextField()
                                                        }
                                                        if (episodeSearchQuery.isNotBlank()) {
                                                            Icon(
                                                                Icons.Default.Close,
                                                                contentDescription = "Clear",
                                                                tint = p.text,
                                                                modifier = Modifier
                                                                    .size(16.dp)
                                                                    .clickable { episodeSearchQuery = "" }
                                                            )
                                                        }
                                                    }
                                                }
                                            )

                                            GlassCircleButton(p, 40.dp, onClick = { isOldestFirst = !isOldestFirst }) {
                                                Icon(
                                                    imageVector = Icons.Default.SwapVert,
                                                    contentDescription = "Sort Order",
                                                    tint = if (!isOldestFirst) p.rating else p.text,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            GlassCircleButton(p, 40.dp, onClick = { isEpisodeGridView = !isEpisodeGridView }) {
                                                Icon(
                                                    imageVector = if (isEpisodeGridView) Icons.Default.ViewHeadline else Icons.Default.GridView,
                                                    contentDescription = "Toggle View",
                                                    tint = p.text,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        if (epPageCount > 1) {
                                            val labels = List(epPageCount) { page ->
                                                val start = page * epPageSize + 1
                                                val end = minOf(start + epPageSize - 1, filteredEpisodes.size)
                                                "$start–$end"
                                            }
                                            val curStart = safeEpPage * epPageSize + 1
                                            val curEnd = minOf(curStart + epPageSize - 1, filteredEpisodes.size)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                SlidingPillTabs(
                                                    p = p,
                                                    items = labels,
                                                    selectedIndex = safeEpPage,
                                                    onSelect = { selectedEpPage = it },
                                                    modifier = Modifier.weight(1f),
                                                    edge = 0.dp,
                                                    vPad = 2.dp,
                                                    tabHeight = 32.dp,
                                                    tabHPad = 12.dp,
                                                    fontSize = 12.sp
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Row(
                                                    modifier = Modifier
                                                        .height(34.dp)
                                                        .pressable(0.94f) {
                                                            downloadTargetSeason = selectedSeason
                                                            downloadTargetEpisode = curStart
                                                            downloadTargetEpTitle = d.title
                                                            downloadTargetRange = curStart..curEnd
                                                            downloadTargetSeasons = emptyList()
                                                            showDownloadOptionsSheet = true
                                                        }
                                                        .clip(CircleShape)
                                                        .background(if (p.dark) Color(0xCC161B26) else Color(0xEBFFFFFF))
                                                        .border(1.dp, if (p.dark) Color(0x22FFFFFF) else Color(0x14000000), CircleShape)
                                                        .padding(horizontal = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Download,
                                                        contentDescription = "Download All",
                                                        tint = p.text,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Download All",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = p.text,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        } else if (filteredEpisodes.size > 1) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .height(34.dp)
                                                        .pressable(0.94f) {
                                                            downloadTargetSeason = selectedSeason
                                                            downloadTargetEpisode = 1
                                                            downloadTargetEpTitle = d.title
                                                            downloadTargetRange = 1..filteredEpisodes.size
                                                            downloadTargetSeasons = emptyList()
                                                            showDownloadOptionsSheet = true
                                                        }
                                                        .clip(CircleShape)
                                                        .background(if (p.dark) Color(0xCC161B26) else Color(0xEBFFFFFF))
                                                        .border(1.dp, if (p.dark) Color(0x22FFFFFF) else Color(0x14000000), CircleShape)
                                                        .padding(horizontal = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Download,
                                                        contentDescription = "Download All",
                                                        tint = p.text,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Download All (${filteredEpisodes.size})",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = p.text,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isLoadingEpisodes) {
                                    item(key = "ep_loading") {
                                        EmptyNote("Loading Season $selectedSeason episodes...", p)
                                    }
                                } else if (pageEpisodes.isEmpty()) {
                                    item(key = "ep_empty") {
                                        EmptyNote(
                                            if (episodeSearchQuery.isNotBlank()) "No episodes match \"$episodeSearchQuery\""
                                            else "No episodes available for Season $selectedSeason",
                                            p
                                        )
                                    }
                                } else if (isEpisodeGridView) {
                                    itemsIndexed(pageEpisodes.chunked(5), key = { i, _ -> "mep_grid_${selectedSeason}_$i" }) { _, row ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 18.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            row.forEach { ep ->
                                                val isCur = selectedSeason == resumeSeason && ep.episodeNumber == resumeEpisode
                                                val cellShape = RoundedCornerShape(14.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(46.dp)
                                                        .pressable(0.88f) {
                                                            triggerPlay(selectedSeason, ep.episodeNumber)
                                                        }
                                                        .clip(cellShape)
                                                        .background(if (isCur) p.accentA else p.text.copy(alpha = 0.07f))
                                                        .border(0.8.dp, if (isCur) p.accentA else p.glassBorder, cellShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "${ep.episodeNumber}",
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isCur) p.onAccent else p.text
                                                    )
                                                }
                                            }
                                            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(pageEpisodes, key = { _, ep -> "mep_${selectedSeason}_${ep.episodeNumber}" }) { idx, ep ->
                                        val epNum = ep.episodeNumber
                                        val isCur = selectedSeason == resumeSeason && epNum == resumeEpisode
                                        val isEpDl = remember(downloadedMovies, id, selectedSeason, epNum) {
                                            downloadManager.isMovieEpisodeDownloaded(id, selectedSeason, epNum)
                                        }
                                        val epTask = movieTasks["$id:s${selectedSeason}_e$epNum"]
                                        val isEpDling = epTask != null && (epTask.status == DownloadStatus.DOWNLOADING || epTask.status == DownloadStatus.QUEUED)
                                        val savedEpPos = storage.getMoviePosition(id, selectedSeason, epNum)
                                        val epDurMs = (ep.runtime ?: d.runtime ?: 45) * 60_000L
                                        val epRatio = if (epDurMs > 0L && savedEpPos > 0L) (savedEpPos.toFloat() / epDurMs).coerceIn(0f, 1f) else 0f
                                        val thumb = ep.stillUrl?.takeIf { it.isNotBlank() } ?: d.backdropUrl ?: d.posterUrl

                                        Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                                            RichEpisodeCard(
                                                index = idx,
                                                seen = seen,
                                                topLimitPx = episodeTopLimitPx,
                                                fallbackThumb = d.backdropUrl ?: d.posterUrl,
                                                epNum = epNum,
                                                title = ep.name.ifBlank { "Episode $epNum" },
                                                overview = ep.overview.ifBlank { d.overview.ifBlank { "Episode $epNum of ${d.title}" } },
                                                thumb = thumb,
                                                runMin = ep.runtime ?: d.runtime ?: 45,
                                                progress = epRatio,
                                                isSelected = isCur,
                                                isDownloaded = isEpDl,
                                                isDownloading = isEpDling,
                                                isFiller = false,
                                                isMixed = false,
                                                p = p,
                                                onClick = { triggerPlay(selectedSeason, epNum) },
                                                onShare = shareTitle,
                                                onDownload = {
                                                    if (isEpDl) {
                                                        android.widget.Toast.makeText(context, "Already downloaded", android.widget.Toast.LENGTH_SHORT).show()
                                                    } else if (!isEpDling) {
                                                        downloadTargetSeason = selectedSeason
                                                        downloadTargetEpisode = epNum
                                                        downloadTargetEpTitle = "S${selectedSeason} E${epNum}${if (ep.name.isNotBlank()) " · ${ep.name}" else ""}"
                                                        downloadTargetRange = null
                                                        downloadTargetSeasons = emptyList()
                                                        showDownloadOptionsSheet = true
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            "Cast" -> {
                                if (d.cast.isEmpty()) {
                                    item(key = "cast_empty") { EmptyNote("No cast information available.", p) }
                                } else {
                                    item(key = "cast_header") { SectionHeader("CAST & CREW", d.cast.size, p) }
                                    val castChunks = d.cast.chunked(3)
                                    itemsIndexed(
                                        castChunks,
                                        key = { i, _ -> "mcast_$i" }
                                    ) { i, rowCast ->
                                        Box(Modifier.staggerIn(i, seen, "mcast_$i")) {
                                            PeopleRow(
                                                people = rowCast.map { Triple(it.name, it.photoUrl, it.character) },
                                                p = p,
                                                onItemClick = { idxInRow ->
                                                    val actor = rowCast.getOrNull(idxInRow) ?: return@PeopleRow
                                                    selectedCastMember = actor
                                                    castCredits = emptyList()
                                                    castCreditsLoading = true
                                                    scope.launch {
                                                        castCredits = MovieRepository.getPersonCredits(actor.id)
                                                        castCreditsLoading = false
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            "Videos" -> {
                                if (d.videos.isEmpty()) {
                                    item(key = "vid_empty") { EmptyNote("No videos or trailers available.", p) }
                                } else {
                                    itemsIndexed(d.videos, key = { i, v -> "mvid_${v.key}_$i" }) { i, vid ->
                                        Box(Modifier.staggerIn(i, seen, "mvid_$i")) {
                                            VideoItem(
                                                video = vid,
                                                featured = i == 0,
                                                p = p,
                                                onClick = {
                                                    activeTrailerVideo = TrailerOverlayVideo(
                                                        key = vid.key,
                                                        name = vid.name,
                                                        type = vid.type,
                                                        fallbackKeys = d.videos.map { it.key }.filter { it != vid.key }
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            "Franchise" -> {
                                if (franchiseItems.isEmpty()) {
                                    item(key = "fr_empty") { EmptyNote("No franchise items found.", p) }
                                } else {
                                    itemsIndexed(franchiseItems.chunked(3), key = { i, _ -> "fr_row_$i" }) { rowIdx, row ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 18.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            row.forEachIndexed { colIdx, rec ->
                                                val srcItem = d.collection.firstOrNull { it.id == rec.id }
                                                Box(
                                                    Modifier
                                                        .weight(1f)
                                                        .staggerIn(rowIdx * 3 + colIdx, seen, "fr_${rec.id}")
                                                ) {
                                                    RecommendationPosterItem(rec, p) {
                                                        val clickType = srcItem?.type ?: "movie"
                                                        val req = extLaunchReq
                                                        if (req != null && onExtensionMovieClick != null) {
                                                            onExtensionMovieClick(
                                                                com.nyyrox.aniverse.data.movie.ExtensionCatalogItem(
                                                                    serverId = req.item.serverId,
                                                                    pluginName = req.item.pluginName,
                                                                    title = rec.title,
                                                                    url = "tmdb:$clickType:${rec.id}",
                                                                    posterUrl = rec.cover,
                                                                    type = clickType,
                                                                    tmdbIdHint = rec.id
                                                                )
                                                            )
                                                        } else {
                                                            onMovieClick?.invoke(rec.id, clickType, rec.title, rec.cover)
                                                        }
                                                    }
                                                }
                                            }
                                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }

                            "More Like This" -> {
                                if (recPosterItems.isEmpty()) {
                                    item(key = "rec_empty") { EmptyNote("No recommendations found.", p) }
                                } else {
                                    itemsIndexed(recPosterItems.chunked(3), key = { i, _ -> "mrec_row_$i" }) { rowIdx, row ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 18.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            row.forEachIndexed { colIdx, rec ->
                                                val recPos = rowIdx * 3 + colIdx
                                                val extRec = extRecommendations.getOrNull(recPos)
                                                val srcItem = d.similar.firstOrNull { it.id == rec.id }
                                                Box(
                                                    Modifier
                                                        .weight(1f)
                                                        .staggerIn(recPos, seen, "mrec_${rec.id}_$recPos")
                                                ) {
                                                    RecommendationPosterItem(rec, p) {
                                                        val clickType = srcItem?.type ?: type
                                                        val req = extLaunchReq
                                                        if (extRec != null && onExtensionMovieClick != null) {
                                                            onExtensionMovieClick(extRec)
                                                        } else if (req != null && onExtensionMovieClick != null) {
                                                            onExtensionMovieClick(
                                                                com.nyyrox.aniverse.data.movie.ExtensionCatalogItem(
                                                                    serverId = req.item.serverId,
                                                                    pluginName = req.item.pluginName,
                                                                    title = rec.title,
                                                                    url = "tmdb:$clickType:${rec.id}",
                                                                    posterUrl = rec.cover,
                                                                    type = clickType,
                                                                    tmdbIdHint = rec.id
                                                                )
                                                            )
                                                        } else {
                                                            onMovieClick?.invoke(rec.id, clickType, rec.title, rec.cover)
                                                        }
                                                    }
                                                }
                                            }
                                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Pinned sliding pill tabs (clamped flush beneath top bar, identical to DetailScreen)
                    val barBg = p.bg
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MovieTabsHeight)
                            .graphicsLayer { translationY = tabsY }
                            .drawBehind {
                                if (tabsPin > 0.01f) {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to barBg.copy(alpha = tabsPin),
                                            0.78f to barBg.copy(alpha = tabsPin),
                                            1f to Color.Transparent
                                        )
                                    )
                                }
                            }
                    ) {
                        SlidingPillTabs(
                            p = p,
                            items = tabLabels,
                            selectedIndex = activeTabIndex,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Pinned Top Bar: Back, scrolled title crossfade, Mute toggle & scrolled Bookmark icon
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                if (barAlpha > 0.01f) {
                                    drawRect(color = p.bg.copy(alpha = (barAlpha * 0.96f)))
                                }
                            }
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassCircleButton(p, 40.dp, onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = p.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = d.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(barAlpha)
                        )

                        if (tabsPin > 0.35f) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .pressable(0.86f, onClick = bookmarkAction),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (isBookmarked) p.rating else p.text,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    if (showDownloadOptionsSheet) {
                        val fullPoster = normalizeTmdbImageUrl(d.poster ?: cachedPoster ?: savedHistory?.poster, isBackdrop = false)
                        val fullBackdrop = normalizeTmdbImageUrl(d.backdrop ?: savedHistory?.backdrop ?: d.poster, isBackdrop = true)
                        var downloadServerId by remember(extensionRequestToken) {
                            mutableStateOf(
                                extLaunchReq?.item?.serverId?.takeIf {
                                    com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(it)
                                } ?: com.nyyrox.aniverse.data.StorageManager(context)
                                    .getLastDownloadServerId()
                                    ?.takeIf { com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(it) }
                                    ?: "moviebox"
                            )
                        }
                        val hintHolder = remember {
                            object {
                                var value: com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint? = null
                            }
                        }
                        DownloadMovieOptionsSheet(
                            movieId = id,
                            title = d.title,
                            type = type,
                            season = downloadTargetSeason,
                            episode = downloadTargetEpisode,
                            episodeTitle = downloadTargetEpTitle ?: if (isTv) "S$downloadTargetSeason E$downloadTargetEpisode" else null,
                            episodesRange = downloadTargetRange,
                            availableSeasons = downloadTargetSeasons,
                            poster = fullPoster,
                            backdrop = fullBackdrop,
                            overview = d.overview,
                            year = d.year,
                            imdbId = d.imdbId,
                            initialDubId = selectedExtDub,
                            initialServerId = downloadServerId,
                            onServerChange = { downloadServerId = it },
                            initialExtensionToken = extensionRequestToken,
                            onDismiss = {
                                showDownloadOptionsSheet = false
                                downloadTargetRange = null
                                downloadTargetSeasons = emptyList()
                            },
                            onSelectionHint = { hintHolder.value = it },
                            onStartDownload = { quality, dubId, selectedSubLangs, exportTo ->
                                showDownloadOptionsSheet = false
                                downloadTargetRange = null
                                downloadTargetSeasons = emptyList()
                                val targetEpObj = if (isTv && downloadTargetSeason == selectedSeason) {
                                    seasonEpisodes.firstOrNull { it.episodeNumber == downloadTargetEpisode }
                                } else null
                                downloadManager.downloadMovie(
                                    id = id,
                                    title = d.title,
                                    poster = fullPoster,
                                    backdrop = fullBackdrop,
                                    overview = d.overview,
                                    year = d.year,
                                    type = type,
                                    season = downloadTargetSeason,
                                    episode = downloadTargetEpisode,
                                    episodeTitle = downloadTargetEpTitle ?: if (isTv) "S$downloadTargetSeason E$downloadTargetEpisode" else null,
                                    quality = quality,
                                    dubId = dubId,
                                    selectedSubtitleLanguages = selectedSubLangs,
                                    serverId = downloadServerId,
                                    imdbId = d.imdbId,
                                    exportTo = exportTo,
                                    selectionHint = hintHolder.value,
                                    episodeStill = targetEpObj?.stillUrl ?: fullBackdrop ?: fullPoster,
                                    episodeOverview = targetEpObj?.overview?.takeIf { it.isNotBlank() } ?: d.overview,
                                    runtime = targetEpObj?.runtime ?: d.runtime,
                                    seasons = d.seasons,
                                    genres = d.genres.map { it.name },
                                    rating = d.rating,
                                    status = d.status
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "Download queued: ${downloadTargetEpTitle ?: d.title} ($quality)",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            onStartBatchDownload = { batchSeason, eps, quality, dubId, selectedSubLangs, exportTo ->
                                showDownloadOptionsSheet = false
                                downloadTargetRange = null
                                downloadTargetSeasons = emptyList()
                                val batchEps = if (batchSeason == selectedSeason) seasonEpisodes else emptyList()
                                val titlesMap = batchEps.associate { it.episodeNumber to it.name }
                                val stillsMap = batchEps.mapNotNull { ep -> ep.stillUrl?.let { ep.episodeNumber to it } }.toMap()
                                val overviewsMap = batchEps.mapNotNull { ep -> ep.overview.takeIf { it.isNotBlank() }?.let { ep.episodeNumber to it } }.toMap()
                                val runtimesMap = batchEps.mapNotNull { ep -> ep.runtime?.let { ep.episodeNumber to it } }.toMap()
                                downloadManager.downloadMovieEpisodes(
                                    id = id,
                                    title = d.title,
                                    poster = fullPoster,
                                    backdrop = fullBackdrop,
                                    overview = d.overview,
                                    year = d.year,
                                    season = batchSeason,
                                    episodes = eps,
                                    episodeTitles = titlesMap,
                                    quality = quality,
                                    dubId = dubId,
                                    selectedSubtitleLanguages = selectedSubLangs,
                                    serverId = downloadServerId,
                                    imdbId = d.imdbId,
                                    exportTo = exportTo,
                                    selectionHint = hintHolder.value,
                                    episodeStills = stillsMap,
                                    episodeOverviews = overviewsMap,
                                    episodeRuntimes = runtimesMap,
                                    seasons = d.seasons,
                                    genres = d.genres.map { it.name },
                                    rating = d.rating,
                                    status = d.status
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "Queued ${eps.size} episodes (S$batchSeason) for download ($quality)",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            onStartAllSeasonsDownload = { seasonsList, quality, dubId, selectedSubLangs, exportTo ->
                                showDownloadOptionsSheet = false
                                downloadTargetRange = null
                                downloadTargetSeasons = emptyList()
                                val totalEps = seasonsList.sumOf { it.episodeCount }
                                downloadManager.downloadMovieSeries(
                                    id = id,
                                    title = d.title,
                                    poster = fullPoster,
                                    backdrop = fullBackdrop,
                                    overview = d.overview,
                                    year = d.year,
                                    seasons = seasonsList,
                                    quality = quality,
                                    dubId = dubId,
                                    selectedSubtitleLanguages = selectedSubLangs,
                                    serverId = downloadServerId,
                                    imdbId = d.imdbId,
                                    exportTo = exportTo,
                                    selectionHint = hintHolder.value,
                                    genres = d.genres.map { it.name },
                                    rating = d.rating,
                                    status = d.status
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "Queued entire series ($totalEps episodes) for download ($quality)",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    activeTrailerVideo?.let { trailerVideo ->
                        TrailerPlayerOverlay(
                            video = trailerVideo,
                            showTitle = d.title,
                            onDismiss = { activeTrailerVideo = null }
                        )
                    }

                    if (showSourcePickerSheet && !isExtensionMode) {
                        val sheetAniBridgeVersion by com.nyyrox.aniverse.data.mapping.AniBridgeResolver.mappingVersion.collectAsState()
                        val sheetSources = remember(id, type, resumeSeason, resumeEpisode, installedExtensions, pluginStates, sheetAniBridgeVersion) {
                            MovieRepository.getMovieServers(id, type, resumeSeason, resumeEpisode)
                        }
                        var pickerSelectedId by remember(id, type, sheetSources) {
                            val saved = storage.getPreferredMovieServerId(id, type)
                            mutableStateOf(saved?.takeIf { s -> s == "auto" || sheetSources.any { it.id == s } } ?: "auto")
                        }
                        ModalBottomSheet(
                            onDismissRequest = { showSourcePickerSheet = false },
                            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                            containerColor = if (p.dark) Color(0xFF141418) else Color(0xFFF7F7FA),
                            contentColor = p.text,
                            dragHandle = null
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Select Playback Source",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.text
                                )
                                Text(
                                    text = "Pick an installed extension (.cs3 / .js / Stremio) or built-in server before playing.",
                                    fontSize = 12.sp,
                                    color = p.textMuted
                                )
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 420.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "auto_source") {
                                        val active = pickerSelectedId == "auto"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (active) p.accentA.copy(alpha = 0.16f) else p.flatFill)
                                                .border(
                                                    1.dp,
                                                    if (active) p.accentA else p.glassBorder,
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                                .mochyPress {
                                                    pickerSelectedId = "auto"
                                                    storage.savePreferredMovieServerId(id, type, "auto")
                                                    showSourcePickerSheet = false
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Auto (Cascade)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.text)
                                                Text("Automatically resolves best fast mirror", fontSize = 11.5.sp, color = p.textMuted)
                                            }
                                            if (active) Icon(Icons.Default.Check, null, tint = p.accentA, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    itemsIndexed(sheetSources, key = { _, srv -> srv.id }) { _, srv ->
                                        val active = pickerSelectedId == srv.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (active) p.accentA.copy(alpha = 0.16f) else p.flatFill)
                                                .border(
                                                    1.dp,
                                                    if (active) p.accentA else p.glassBorder,
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                                .mochyPress {
                                                    pickerSelectedId = srv.id
                                                    storage.savePreferredMovieServerId(id, type, srv.id)
                                                    showSourcePickerSheet = false
                                                    android.widget.Toast.makeText(context, "Source set to ${srv.label}", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(srv.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.text)
                                                if (srv.tags.isNotEmpty()) {
                                                    Text(srv.tags.joinToString(" · "), fontSize = 11.sp, color = p.textMuted)
                                                }
                                            }
                                            if (active) Icon(Icons.Default.Check, null, tint = p.accentA, modifier = Modifier.size(18.dp))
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

    if (selectedCastMember != null) {
        val actor = selectedCastMember!!
        ModalBottomSheet(
            onDismissRequest = { selectedCastMember = null },
            containerColor = Color(0xFF141416),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(520.dp)
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AsyncImage(
                        model = actor.photoUrl,
                        contentDescription = actor.name,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(p.skeleton),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = actor.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (actor.character.isNotBlank()) {
                            Text(
                                text = "as ${actor.character}",
                                fontSize = 12.sp,
                                color = p.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Movies & Series (${castCredits.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textSub
                )
                Spacer(Modifier.height(10.dp))

                if (castCreditsLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                    }
                } else if (castCredits.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No credits found", color = p.textMuted, fontSize = 13.sp)
                    }
                } else {
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(castCredits.size, key = { "${castCredits[it].type}_${castCredits[it].id}_$it" }) { idx ->
                            val item = castCredits[idx]
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(25.dp))
                                    .clickable {
                                        selectedCastMember = null
                                        onMovieClick?.invoke(item.id, item.type, item.title, item.posterUrl)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.68f)
                                        .clip(RoundedCornerShape(25.dp))
                                        .background(Color(0xFF121214))
                                ) {
                                    AsyncImage(
                                        model = item.posterUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = if (item.type == "tv") "TV" else "MOVIE",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.title,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
