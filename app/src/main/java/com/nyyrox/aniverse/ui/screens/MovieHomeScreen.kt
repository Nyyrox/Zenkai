package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.movie.MovieGenre
import com.nyyrox.aniverse.data.movie.MovieItem
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.movie.toAnime
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.components.ZenkaExpression
import com.nyyrox.aniverse.ui.components.ZenkaStateView
import com.nyyrox.aniverse.ui.components.rememberZenkaErrorExpression
import com.nyyrox.aniverse.ui.theme.GlassBackdropHost
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private data class MovieHomeSnapshot(
    val hero: List<MovieItem>,
    val popM: List<MovieItem>,
    val popT: List<MovieItem>,
    val nowP: List<MovieItem>,
    val topR: List<MovieItem>,
    val comingSoon: List<MovieItem>,
    val idTypes: Map<Int, String>,
    val ts: Long
)

private object MovieHomeCache {
    private const val TTL_MS = 6 * 60 * 60 * 1000L
    private val map = java.util.concurrent.ConcurrentHashMap<String, MovieHomeSnapshot>()
    fun get(mediaType: String): MovieHomeSnapshot? = map[mediaType]
    fun isFresh(snap: MovieHomeSnapshot?): Boolean = snap != null && (System.currentTimeMillis() - snap.ts) < TTL_MS
    fun put(mediaType: String, snap: MovieHomeSnapshot) { map[mediaType] = snap }
}

@Composable
fun MovieHomeScreen(
    vm: MainViewModel,
    onMovieClick: (id: Int, type: String, title: String?, poster: String?) -> Unit,
    onPlayMovie: (id: Int, type: String, season: Int, episode: Int) -> Unit,
    onSearchClick: () -> Unit,
    /** "all" = movies + series, "movie" = movies only, "tv" = series only. Driven by the home category pills. */
    mediaType: String = "all",
    /** Optional rows injected right after Continue Watching (used by the "All" tab for anime). */
    extraAfterContinue: (LazyListScope.() -> Unit)? = null,
    /** Optional rows injected after the Popular rows (used by the "All" tab for anime shelves). */
    extraAfterPopular: (LazyListScope.() -> Unit)? = null,
    onPlayAnime: ((animeId: Int, episode: Int) -> Unit)? = null
) {
    val p = rememberHomePalette()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedGenre by remember { mutableStateOf<MovieGenre?>(null) }
    var pendingRemoveMovie by remember { mutableStateOf<com.nyyrox.aniverse.data.movie.MovieHistoryItem?>(null) }
    var pendingRemoveAnime by remember { mutableStateOf<com.nyyrox.aniverse.data.WatchHistoryItem?>(null) }

    val initialSnap = remember(mediaType) { MovieHomeCache.get(mediaType) }

    // Shelves raw items & mapped to Anime
    var heroItems by remember(mediaType) { mutableStateOf(initialSnap?.hero.orEmpty()) }
    var popularMovies by remember(mediaType) { mutableStateOf(initialSnap?.popM.orEmpty()) }
    var popularTv by remember(mediaType) { mutableStateOf(initialSnap?.popT.orEmpty()) }
    var nowPlayingItems by remember(mediaType) { mutableStateOf(initialSnap?.nowP.orEmpty()) }
    var topRatedItems by remember(mediaType) { mutableStateOf(initialSnap?.topR.orEmpty()) }
    var comingSoonItems by remember(mediaType) { mutableStateOf(initialSnap?.comingSoon.orEmpty()) }
    var genreDiscoverItems by remember { mutableStateOf<List<MovieItem>>(emptyList()) }

    val idTypeMap = remember(mediaType) {
        mutableMapOf<Int, String>().apply { initialSnap?.idTypes?.let { putAll(it) } }
    }

    var isLoadingHome by remember(mediaType) { mutableStateOf(initialSnap == null) }
    var isLoadingGenre by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.loadMovieHistory()
    }

    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun loadData(force: Boolean = false) {
        val cached = MovieHomeCache.get(mediaType)
        if (!force && MovieHomeCache.isFresh(cached)) {
            if (cached != null) {
                heroItems = cached.hero
                popularMovies = cached.popM
                popularTv = cached.popT
                nowPlayingItems = cached.nowP
                topRatedItems = cached.topR
                comingSoonItems = cached.comingSoon
                idTypeMap.putAll(cached.idTypes)
                isLoadingHome = false
            }
            return
        }
        loadJob?.cancel()
        loadJob = scope.launch {
            if (heroItems.isEmpty() && popularMovies.isEmpty() && popularTv.isEmpty()) {
                isLoadingHome = true
            }
            hasError = false
            try {
                val tType = if (mediaType == "all") "all" else mediaType
                val currentType = if (mediaType == "tv") "tv" else "movie"

                coroutineScope {
                    val trendingDef = async { runCatching { MovieRepository.getTrending(tType, 1) }.getOrDefault(emptyList()) }
                    val popularMoviesDef = async { runCatching { MovieRepository.getPopular("movie", 1) }.getOrDefault(emptyList()) }
                    val popularTvDef = async { runCatching { MovieRepository.getPopular("tv", 1) }.getOrDefault(emptyList()) }
                    val nowPlayingDef = async { runCatching { MovieRepository.getNowPlaying(currentType, 1) }.getOrDefault(emptyList()) }
                    val topRatedDef = async { runCatching { MovieRepository.getTopRated(currentType, 1) }.getOrDefault(emptyList()) }
                    val upcomingDef = async { runCatching { MovieRepository.getUpcoming(tType, 1) }.getOrDefault(emptyList()) }

                    val rawTrending = trendingDef.await()
                    val rawPopM = popularMoviesDef.await()
                    val rawPopT = popularTvDef.await()
                    val rawNowP = nowPlayingDef.await()
                    val rawTopR = topRatedDef.await()
                    val rawUpcoming = upcomingDef.await()

                    val trending = rawTrending.filterNot { it.isUnreleased() }
                    val popM = rawPopM.filterNot { it.isUnreleased() }
                    val popT = rawPopT.filterNot { it.isUnreleased() }
                    val nowP = rawNowP.filterNot { it.isUnreleased() }
                    val topR = rawTopR.filterNot { it.isUnreleased() }
                    val comingSoon = (
                        rawTrending.filter { it.isUnreleased() } +
                            rawPopM.filter { it.isUnreleased() } +
                            rawPopT.filter { it.isUnreleased() } +
                            rawNowP.filter { it.isUnreleased() } +
                            rawUpcoming
                        ).filter { mediaType == "all" || it.type.equals(mediaType, ignoreCase = true) }
                        .distinctBy { "${it.type}:${it.id}" }

                    (trending + popM + popT + nowP + topR + comingSoon).forEach { idTypeMap[it.id] = it.type }

                    popularMovies = popM
                    popularTv = popT
                    nowPlayingItems = nowP
                    topRatedItems = topR
                    comingSoonItems = comingSoon

                    // Choose hero items from released titles only
                    val withBackdrops = (trending + popM + popT + nowP).filter { !it.backdrop.isNullOrBlank() }.distinctBy { it.id }
                    heroItems = if (withBackdrops.isNotEmpty()) {
                        withBackdrops.take(6)
                    } else {
                        (trending.ifEmpty { popM + popT + nowP }).take(6)
                    }

                    heroItems.forEach { item ->
                        vm.loadMovieArtwork(item.id, item.type)
                    }

                    if (heroItems.isNotEmpty() || popM.isNotEmpty() || popT.isNotEmpty() || nowP.isNotEmpty() || topR.isNotEmpty()) {
                        MovieHomeCache.put(
                            mediaType,
                            MovieHomeSnapshot(
                                hero = heroItems,
                                popM = popM,
                                popT = popT,
                                nowP = nowP,
                                topR = topR,
                                comingSoon = comingSoon,
                                idTypes = idTypeMap.toMap(),
                                ts = System.currentTimeMillis()
                            )
                        )
                    }

                    if (trending.isEmpty() && popM.isEmpty() && popT.isEmpty() && nowP.isEmpty() && topR.isEmpty() && comingSoon.isEmpty()) {
                        if (mediaType != "all" || vm.trending.isEmpty()) {
                            hasError = true
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (mediaType != "all" || vm.trending.isEmpty()) {
                    hasError = true
                }
            } finally {
                if (isActive) isLoadingHome = false
            }
        }
    }

    LaunchedEffect(mediaType) {
        hasError = false
        selectedGenre = null
        genreDiscoverItems = emptyList()
        val snap = MovieHomeCache.get(mediaType)
        if (snap != null) {
            heroItems = snap.hero
            popularMovies = snap.popM
            popularTv = snap.popT
            nowPlayingItems = snap.nowP
            topRatedItems = snap.topR
            comingSoonItems = snap.comingSoon
            idTypeMap.clear()
            idTypeMap.putAll(snap.idTypes)
            isLoadingHome = false
        } else {
            isLoadingHome = true
            heroItems = emptyList()
            popularMovies = emptyList()
            popularTv = emptyList()
            nowPlayingItems = emptyList()
            topRatedItems = emptyList()
            comingSoonItems = emptyList()
        }
        runCatching { listState.scrollToItem(0) }
        loadData(force = false)
    }

    fun selectGenre(genre: MovieGenre?) {
        selectedGenre = genre
        if (genre == null) {
            genreDiscoverItems = emptyList()
            return
        }
        scope.launch {
            isLoadingGenre = true
            try {
                val dType = if (mediaType == "tv") "tv" else "movie"
                val items = MovieRepository.discover(type = dType, genreId = genre.id, page = 1)
                items.forEach { idTypeMap[it.id] = it.type }
                genreDiscoverItems = items
            } catch (_: Exception) {}
            isLoadingGenre = false
        }
    }

    val genresList = remember(mediaType) {
        if (mediaType == "tv") MovieRepository.TV_GENRES else MovieRepository.MOVIE_GENRES
    }

    // Convert lists to Anime data models for complete parity with anime components
    val heroShows = remember(heroItems) { heroItems.map { it.toAnime() } }
    val top10Shows = remember(heroItems, popularMovies, popularTv, mediaType) {
        val pool = when (mediaType) {
            "movie" -> heroItems + popularMovies
            "tv" -> heroItems + popularTv
            else -> heroItems + popularMovies + popularTv
        }
        pool.distinctBy { it.id }.take(10).map { it.toAnime() }
    }
    val popularMoviesShows = remember(popularMovies) { popularMovies.map { it.toAnime() } }
    val popularTvShows = remember(popularTv) { popularTv.map { it.toAnime() } }
    val nowPlayingShows = remember(nowPlayingItems) { nowPlayingItems.map { it.toAnime() } }
    val topRatedShows = remember(topRatedItems) { topRatedItems.map { it.toAnime() } }
    val comingSoonShows = remember(comingSoonItems) { comingSoonItems.map { it.toAnime() } }
    val genreShows = remember(genreDiscoverItems) { genreDiscoverItems.map { it.toAnime() } }

    fun resolveType(animeId: Int): String {
        return idTypeMap[animeId] ?: if (mediaType == "tv") "tv" else "movie"
    }

    fun findItem(animeId: Int): MovieItem? {
        return heroItems.find { it.id == animeId }
            ?: popularMovies.find { it.id == animeId }
            ?: popularTv.find { it.id == animeId }
            ?: nowPlayingItems.find { it.id == animeId }
            ?: topRatedItems.find { it.id == animeId }
            ?: comingSoonItems.find { it.id == animeId }
            ?: genreDiscoverItems.find { it.id == animeId }
    }

    val hasContent = heroShows.isNotEmpty() || popularMovies.isNotEmpty() || popularTv.isNotEmpty() ||
        nowPlayingItems.isNotEmpty() || topRatedItems.isNotEmpty() || comingSoonItems.isNotEmpty() ||
        (mediaType == "all" && vm.trending.isNotEmpty())

    GlassBackdropHost(
        background = { HomeBackdrop(p) }
    ) {
        Box(modifier = Modifier.fillMaxSize().background(p.pageBrush)) {
            if (isLoadingHome && !hasContent) {
                HomeSkeleton(p, embedded = true)
                return@Box
            }

            if (hasError && !hasContent) {
                val errExpr = rememberZenkaErrorExpression(null)
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ZenkaStateView(
                        expression = errExpr,
                        badgeLabel = if (errExpr == ZenkaExpression.NO_INTERNET) "OFFLINE" else "404 • ERROR",
                        title = if (errExpr == ZenkaExpression.NO_INTERNET) "No Internet Connection" else "Could Not Load Catalog",
                        subtitle = if (errExpr == ZenkaExpression.NO_INTERNET) {
                            "Check your Wi-Fi or mobile data and try loading movies & series again."
                        } else {
                            "Zenka couldn't reach the movies and series catalog right now."
                        },
                        accentColor = p.accentA,
                        primaryActionLabel = "Try Again",
                        onPrimaryAction = { loadData() }
                    )
                }
                return@Box
            }

            val profile = LocalZenkaiDeviceProfile.current
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = if (profile.usesRail) 28.dp else 110.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // 1. EXACT ANIME HERO BANNER (3D coverflow, Ken Burns zoom, backdrop parallax, action pill buttons)
                if (heroShows.isNotEmpty()) {
                        item(key = "movie_hero") {
                            HomeHero(
                                shows = heroShows,
                                vm = vm,
                                p = p,
                                listScrolling = listState.isScrollInProgress,
                                onAnimeClick = { animeId ->
                                    val item = findItem(animeId)
                                    onMovieClick(animeId, resolveType(animeId), item?.title, item?.posterUrl ?: item?.backdropUrl)
                                },
                                onPlayClick = { animeId, _ ->
                                    val t = resolveType(animeId)
                                    onPlayMovie(animeId, t, 1, 1)
                                }
                            )
                        }
                    }

                    // 2. CONTINUE WATCHING (Unified ContinueTile design: movies + series + anime when "all")
                    val movieEntries = vm.movieHistory.filter { mediaType == "all" || it.type == mediaType }
                    val animeEntries = if (mediaType == "all" && onPlayAnime != null) vm.history else emptyList()
                    val mergedContinue = run {
                        val combined = mutableListOf<Pair<Long, ContinueEntry>>()
                        movieEntries.forEach { h ->
                            val pos = h.positionMs
                            val dur = h.durationMs
                            val left = if (dur > pos && dur > 0L) ((dur - pos) / 60000L).coerceAtLeast(1L) else 0L
                            val epLabel = if (h.type == "tv") "S${h.season} · EP ${h.episode}" else "Movie"
                            val sub = epLabel + if (dur > 0L) " · ${left}m left" else ""
                            combined += h.timestamp to ContinueEntry(
                                key = "movie_${h.type}_${h.id}_${h.season}_${h.episode}",
                                kind = ContinueKind.MOVIE,
                                title = h.title,
                                subtitle = sub,
                                progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f,
                                image = { h.backdropUrl ?: h.posterUrl },
                                onOpen = { onPlayMovie(h.id, h.type, h.season, h.episode) },
                                onRemove = { pendingRemoveMovie = h }
                            )
                        }
                        animeEntries.forEach { a ->
                            val ep = a.lastEpisode
                            val pos = a.positionMs
                            val dur = a.durationMs
                            val left = if (dur > pos && dur > 0L) ((dur - pos) / 60000L).coerceAtLeast(1L) else 0L
                            val sub = "EP $ep" + if (dur > 0L) " · ${left}m left" else ""
                            combined += a.timestamp to ContinueEntry(
                                key = "anime_${a.animeId}",
                                kind = ContinueKind.ANIME,
                                title = a.title,
                                subtitle = sub,
                                progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f,
                                image = { vm.tmdbEpisodeStills["${a.animeId}_$ep"]?.takeIf { it.isNotBlank() } ?: a.banner?.takeIf { it.isNotBlank() } ?: a.cover },
                                onOpen = { onPlayAnime?.invoke(a.animeId, ep) },
                                onRemove = { pendingRemoveAnime = a },
                                loadStill = { vm.loadHistoryEpisodeStill(a.animeId, ep) }
                            )
                        }
                        combined.sortedByDescending { it.first }.map { it.second }
                    }
                    if (mergedContinue.isNotEmpty()) {
                        item(key = "movie_continue_section") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                SectionTitle(
                                    title = "Continue Watching",
                                    p = p,
                                    subtitle = "Pick up where you left off",
                                    trailingContent = { ContinueWatchingSyncActions(vm, p) }
                                )
                                val continueRowState = rememberLazyListState()
                                LazyRow(
                                    state = continueRowState,
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(mergedContinue, key = { _, e -> e.key }) { i, entry ->
                                        ContinueTile(entry, p, Modifier.rowTilt(continueRowState, i))
                                    }
                                }
                            }
                        }
                    }

                    extraAfterContinue?.invoke(this)

                    // 3. TOP 10 TODAY (Numbered giant 1-10 anime card row with rowTilt)
                    if (top10Shows.isNotEmpty()) {
                        item(key = "movie_top10") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                SectionTitle(
                                    "Top 10 Today", p,
                                    when (mediaType) {
                                        "movie" -> "Most popular movies"
                                        "tv" -> "Most popular series"
                                        else -> "Most popular movies & shows"
                                    }
                                )
                                Top10Row(
                                    list = top10Shows,
                                    p = p,
                                    onAnimeClick = { animeId ->
                                        val item = findItem(animeId)
                                        onMovieClick(animeId, resolveType(animeId), item?.title, item?.posterUrl ?: item?.backdropUrl)
                                    }
                                )
                            }
                        }
                    }

                    // 4. POPULAR MOVIES (AnimeRow media cards with rowTilt & ratings)
                    if (mediaType != "tv" && popularMoviesShows.isNotEmpty()) {
                        item(key = "movie_popular_movies") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                SectionTitle("Popular Movies", p, "Blockbusters & trending films")
                                AnimeRow(
                                    list = popularMoviesShows,
                                    p = p,
                                    onAnimeClick = { animeId ->
                                        val item = popularMovies.find { it.id == animeId } ?: findItem(animeId)
                                        onMovieClick(animeId, "movie", item?.title, item?.posterUrl ?: item?.backdropUrl)
                                    }
                                )
                            }
                        }
                    }

                    // 5. POPULAR TV SERIES (AnimeRow media cards with rowTilt & ratings)
                    if (mediaType != "movie" && popularTvShows.isNotEmpty()) {
                        item(key = "movie_popular_tv") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                SectionTitle("Popular TV Series", p, "Binge-worthy shows & serials")
                                AnimeRow(
                                    list = popularTvShows,
                                    p = p,
                                    onAnimeClick = { animeId ->
                                        val item = popularTv.find { it.id == animeId } ?: findItem(animeId)
                                        onMovieClick(animeId, "tv", item?.title, item?.posterUrl ?: item?.backdropUrl)
                                    }
                                )
                            }
                        }
                    }

                    extraAfterPopular?.invoke(this)

                    // 6. NOW PLAYING & IN THEATERS
                    if (nowPlayingShows.isNotEmpty()) {
                        item(key = "movie_now_playing") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                SectionTitle(
                                    title = if (mediaType == "tv") "Airing Today" else "Now In Theaters",
                                    p = p,
                                    subtitle = "Latest releases on screens"
                                )
                                AnimeRow(
                                    list = nowPlayingShows,
                                    p = p,
                                    onAnimeClick = { animeId ->
                                        val item = findItem(animeId)
                                        onMovieClick(animeId, resolveType(animeId), item?.title, item?.posterUrl ?: item?.backdropUrl)
                                    }
                                )
                            }
                        }
                    }

                    // 6b. COMING SOON (Unreleased movies & upcoming series)
                    if (comingSoonShows.isNotEmpty()) {
                        item(key = "movie_coming_soon") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                SectionTitle(
                                    title = "Coming Soon",
                                    p = p,
                                    subtitle = "Upcoming releases & announcements"
                                )
                                AnimeRow(
                                    list = comingSoonShows,
                                    p = p,
                                    onAnimeClick = { animeId ->
                                        val item = comingSoonItems.find { it.id == animeId } ?: findItem(animeId)
                                        onMovieClick(animeId, resolveType(animeId), item?.title, item?.posterUrl ?: item?.backdropUrl)
                                    }
                                )
                            }
                        }
                    }

                    // 7. TOP RATED ALL TIME
                    if (topRatedShows.isNotEmpty()) {
                        item(key = "movie_top_rated") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                SectionTitle("Critically Acclaimed & Top Rated", p, "Highest rated of all time")
                                AnimeRow(
                                    list = topRatedShows,
                                    p = p,
                                    onAnimeClick = { animeId ->
                                        val item = findItem(animeId)
                                        onMovieClick(animeId, resolveType(animeId), item?.title, item?.posterUrl ?: item?.backdropUrl)
                                    }
                                )
                            }
                        }
                    }

                    // 8. GENRE DISCOVERY SHELF
                    item(key = "movie_genres_section") {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            SectionTitle("Explore by Genre", p, "Filter by mood & category")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                genresList.forEach { genre ->
                                    val isSel = selectedGenre?.id == genre.id
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .then(if (isSel) Modifier.background(p.accentBrush) else Modifier.background(p.chipBg))
                                            .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                                            .mochyPress {
                                                if (isSel) selectGenre(null) else selectGenre(genre)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = genre.name,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) p.onAccent else p.text
                                        )
                                    }
                                }
                            }

                            if (isLoadingGenre) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(160.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = p.accentA, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                                }
                            } else if (genreShows.isNotEmpty() && selectedGenre != null) {
                                AnimeRow(
                                    list = genreShows,
                                    p = p,
                                    onAnimeClick = { animeId ->
                                        val item = findItem(animeId)
                                        onMovieClick(animeId, resolveType(animeId), item?.title, item?.posterUrl ?: item?.backdropUrl)
                                    }
                                )
                            }
                        }
                    }
            }
        }

        pendingRemoveMovie?.let { h ->
            com.nyyrox.aniverse.ui.components.RemoveConfirmDialog(
                title = "Remove from History?",
                message = "Remove \"${h.title}\" from continue watching?",
                confirmText = "Remove",
                cancelText = "Cancel",
                onConfirm = { vm.removeMovieHistory(h.id, h.type) },
                onDismiss = { pendingRemoveMovie = null }
            )
        }
        pendingRemoveAnime?.let { a ->
            com.nyyrox.aniverse.ui.components.RemoveConfirmDialog(
                title = "Remove from History?",
                message = "Remove \"${a.title}\" from continue watching?",
                confirmText = "Remove",
                cancelText = "Cancel",
                onConfirm = { vm.removeHistory(a.animeId) },
                onDismiss = { pendingRemoveAnime = null }
            )
        }
    }
}
