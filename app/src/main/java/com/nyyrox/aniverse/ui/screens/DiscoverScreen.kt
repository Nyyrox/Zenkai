package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.DiscoverRepository
import com.nyyrox.aniverse.data.manga.MangaRepository
import com.nyyrox.aniverse.data.movie.MovieItem
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.novel.NovelItem
import com.nyyrox.aniverse.data.novel.NovelSource
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

// ─────────────────────────────────────────────────────────────────────────────
//  Model
// ─────────────────────────────────────────────────────────────────────────────

enum class DiscoverTab(val label: String, val noun: String) {
    ANIME("Anime", "Anime"),
    MOVIES("Movies", "Movies"),
    SERIES("Series", "Series"),
    MANGA("Manga", "Manga"),
    NOVEL("Novel", "Novels")
}

private data class DiscoverFilters(
    val genre: String? = null,
    val format: String? = null,   // label, mapped per tab (anime format / manga type)
    val status: String? = null,   // label, mapped per tab
    val year: Int? = null,
    val sort: String = "Popularity"
) {
    val activeCount: Int
        get() = listOfNotNull(genre, format, status, year).size
}

private data class DiscoverManga(val id: String, val title: String, val poster: String?)

private data class DiscoverItem(
    val key: String,
    val title: String,
    val image: String?,
    val subtitle: String?,
    val score: String?,
    val payload: Any,
    val isNovel: Boolean = false
)

private data class DiscoverPage(val items: List<DiscoverItem>, val hasMore: Boolean)

private data class DiscoverState(
    val items: List<DiscoverItem> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 1
)

// ─────────────────────────────────────────────────────────────────────────────
//  Per-tab configuration
// ─────────────────────────────────────────────────────────────────────────────

private val DiscoverCrimson = Color(0xFFDC143C)

private val DISCOVER_NOVEL_SOURCES = listOf(
    NovelSource.LNORI,
    NovelSource.NOVEL_FULL,
    NovelSource.NOVEL_FIRE,
    NovelSource.FREE_WEB_NOVEL,
    NovelSource.ROYAL_ROAD,
    NovelSource.WUXIA_WORLD
)

private val ANIME_MANGA_GENRES = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Ecchi", "Fantasy", "Horror", "Isekai", "Magic", "Mecha",
    "Music", "Mystery", "Psychological", "Romance", "Sci-Fi", "Seinen", "Shoujo", "Shounen",
    "Slice of Life", "Sports", "Supernatural", "Thriller"
)

private fun genresFor(tab: DiscoverTab): List<String> = when (tab) {
    DiscoverTab.ANIME, DiscoverTab.MANGA -> ANIME_MANGA_GENRES
    DiscoverTab.MOVIES -> MovieRepository.MOVIE_GENRES.map { it.name }
    DiscoverTab.SERIES -> MovieRepository.TV_GENRES.map { it.name }
    DiscoverTab.NOVEL -> emptyList()
}

/** label -> API value */
private fun formatsFor(tab: DiscoverTab): Map<String, String> = when (tab) {
    DiscoverTab.ANIME -> linkedMapOf(
        "TV" to "TV", "Movie" to "MOVIE", "OVA" to "OVA", "ONA" to "ONA", "Special" to "SPECIAL"
    )
    DiscoverTab.MANGA -> linkedMapOf("Manga" to "JP", "Manhwa" to "KR", "Manhua" to "CN")
    else -> emptyMap()
}

private fun formatLabelFor(tab: DiscoverTab) = if (tab == DiscoverTab.MANGA) "Type" else "Format"

private fun statusesFor(tab: DiscoverTab): Map<String, String> = when (tab) {
    DiscoverTab.ANIME -> linkedMapOf(
        "Airing" to "RELEASING", "Finished" to "FINISHED",
        "Upcoming" to "NOT_YET_RELEASED", "Cancelled" to "CANCELLED"
    )
    DiscoverTab.MANGA -> linkedMapOf(
        "Publishing" to "RELEASING", "Finished" to "FINISHED", "Upcoming" to "NOT_YET_RELEASED",
        "Cancelled" to "CANCELLED", "Hiatus" to "HIATUS"
    )
    else -> emptyMap()
}

private fun sortsFor(tab: DiscoverTab): List<String> = when (tab) {
    DiscoverTab.ANIME -> listOf("Popularity", "Trending", "Rating", "Newest", "Updated")
    DiscoverTab.MOVIES, DiscoverTab.SERIES -> listOf("Popularity", "Rating", "Newest")
    DiscoverTab.MANGA -> listOf("Popularity", "Trending", "Rating", "Newest")
    DiscoverTab.NOVEL -> listOf("Popularity", "Latest")
}

private fun hasYearFilter(tab: DiscoverTab) = tab != DiscoverTab.NOVEL

private fun sectionTitle(sort: String, tab: DiscoverTab): String {
    val adj = when (sort) {
        "Popularity" -> "Popular"
        "Rating" -> "Top rated"
        "Newest" -> "New"
        "Updated" -> "Recently updated"
        else -> sort
    }
    return "$adj ${tab.noun}"
}

private fun searchHint(tab: DiscoverTab) = when (tab) {
    DiscoverTab.ANIME -> "Search titles, genres, studios…"
    DiscoverTab.MOVIES -> "Search movies…"
    DiscoverTab.SERIES -> "Search series…"
    DiscoverTab.MANGA -> "Search manga, manhwa, manhua…"
    DiscoverTab.NOVEL -> "Search novels…"
}

private fun tabFromArg(arg: String) = when (arg.lowercase()) {
    "movie", "movies" -> DiscoverTab.MOVIES
    "tv", "series" -> DiscoverTab.SERIES
    "manga" -> DiscoverTab.MANGA
    "novel", "novels" -> DiscoverTab.NOVEL
    else -> DiscoverTab.ANIME
}

// ─────────────────────────────────────────────────────────────────────────────
//  Data loading (one entry point for all tabs)
// ─────────────────────────────────────────────────────────────────────────────

private suspend fun discoverFetch(
    vm: MainViewModel,
    tab: DiscoverTab,
    q: String,
    f: DiscoverFilters,
    source: NovelSource,
    page: Int,
    existing: Int
): DiscoverPage = when (tab) {

    DiscoverTab.ANIME -> {
        val sortApi = when (f.sort) {
            "Trending" -> "Trending"
            "Rating" -> "Top Rated"
            "Newest" -> "Newest"
            "Updated" -> "Recently Updated"
            else -> "Popular"
        }
        val items = vm.fetchDiscoverAnimePage(
            page = page,
            search = q,
            genre = f.genre,
            status = f.status?.let { statusesFor(tab)[it] },
            sort = sortApi,
            year = f.year,
            format = f.format?.let { formatsFor(tab)[it] }
        )
        DiscoverPage(items.map { it.toDiscoverItem() }, items.isNotEmpty())
    }

    DiscoverTab.MOVIES, DiscoverTab.SERIES -> {
        val type = if (tab == DiscoverTab.MOVIES) "movie" else "tv"
        val genreList = if (tab == DiscoverTab.MOVIES) MovieRepository.MOVIE_GENRES else MovieRepository.TV_GENRES
        val genreId = f.genre?.let { name -> genreList.firstOrNull { it.name == name }?.id }
        val sortApi = when (f.sort) {
            "Rating" -> "vote_average.desc"
            "Newest" -> if (type == "movie") "primary_release_date.desc" else "first_air_date.desc"
            else -> "popularity.desc"
        }
        val raw = if (q.isNotEmpty()) {
            MovieRepository.search(q, type, page)
        } else {
            MovieRepository.discover(type, genreId, f.year?.toString(), sortApi, page)
        }
        // Search can't filter server-side, so apply genre/year here.
        val shown = if (q.isNotEmpty()) {
            raw.filter { m ->
                (genreId == null || genreId in m.genreIds) &&
                    (f.year == null || m.year == f.year.toString())
            }
        } else raw
        DiscoverPage(shown.map { it.toDiscoverItem() }, raw.isNotEmpty())
    }

    DiscoverTab.MANGA -> {
        val sortApi = when (f.sort) {
            "Trending" -> "TRENDING_DESC"
            "Rating" -> "SCORE_DESC"
            "Newest" -> "START_DATE_DESC"
            else -> "POPULARITY_DESC"
        }
        val res = DiscoverRepository.browseManga(
            query = q.ifBlank { null },
            genre = f.genre,
            sort = sortApi,
            country = f.format?.let { formatsFor(tab)[it] },
            status = f.status?.let { statusesFor(tab)[it] },
            year = f.year,
            page = page
        )
        var items = res.items.map { m ->
            DiscoverItem(
                key = "manga_${m.id}",
                title = m.title,
                image = m.poster,
                subtitle = m.format,
                score = m.score,
                payload = DiscoverManga(m.id, m.title, m.poster)
            )
        }
        // AniList found nothing for a plain search: fall back to the manga source search.
        if (items.isEmpty() && page == 1 && q.isNotEmpty() && f.activeCount == 0) {
            items = MangaRepository.search(q).map { c ->
                DiscoverItem(
                    key = "manga_${c.id}",
                    title = c.title,
                    image = c.poster,
                    subtitle = (c.format ?: c.type)?.uppercase(),
                    score = c.rating?.takeIf { it.isNotBlank() },
                    payload = DiscoverManga(c.id, c.title, c.poster)
                )
            }
            DiscoverPage(items, false)
        } else {
            DiscoverPage(items, res.hasMore)
        }
    }

    DiscoverTab.NOVEL -> withContext(Dispatchers.IO) {
        val latest = q.isEmpty() && f.sort == "Latest"
        val list = when {
            q.isNotEmpty() -> vm.novelRepo.search(q, page, source)
            latest -> if (page == 1) vm.novelRepo.getHome(1).latest else emptyList()
            else -> vm.novelRepo.getPopular(page)
        }
        DiscoverPage(
            items = list.map { it.toDiscoverItem() },
            hasMore = list.isNotEmpty() && !latest
        )
    }
}

private fun Anime.toDiscoverItem(): DiscoverItem {
    val s = score
    val scoreText = if (s != null && s > 0) String.format(Locale.US, "%.1f", s / 10f) else null
    val fmt = if (isMovie) "Movie" else displayFormat
    val yr = seasonYear
    val sub = listOfNotNull(
        fmt.takeIf { it.isNotBlank() },
        yr?.takeIf { it > 0 }?.toString()
    ).joinToString(" • ").ifBlank { null }
    return DiscoverItem("anime_$id", displayTitle, cover, sub, scoreText, this)
}

private fun MovieItem.toDiscoverItem(): DiscoverItem {
    val r = rating
    return DiscoverItem(
        key = "movie_${id}_$type",
        title = title,
        image = posterUrl ?: backdropUrl,
        subtitle = year?.takeIf { it.isNotBlank() },
        score = if (r != null && r > 0) String.format(Locale.US, "%.1f", r) else null,
        payload = this
    )
}

private fun NovelItem.toDiscoverItem(): DiscoverItem = DiscoverItem(
    key = "novel_${source}_$slug",
    title = title,
    image = cover,
    subtitle = stats?.takeIf { it.isNotBlank() } ?: source,
    score = rating?.takeIf { it.isNotBlank() },
    payload = this,
    isNovel = true
)

// ─────────────────────────────────────────────────────────────────────────────
//  Colours: monochrome derived from the theme text colour, crimson only as brand
// ─────────────────────────────────────────────────────────────────────────────

private class DiscoverColors(
    val dark: Boolean,
    val text: Color,
    val sub: Color,
    val muted: Color,
    val outline: Color,
    val fill: Color,
    val menuBg: Color,
    val inverse: Color
)

@Composable
private fun rememberDiscoverColors(p: HomePalette): DiscoverColors {
    val dark = p.text.luminance() > 0.5f
    return remember(p.text) {
        DiscoverColors(
            dark = dark,
            text = p.text,
            sub = p.text.copy(alpha = 0.70f),
            muted = p.text.copy(alpha = 0.48f),
            outline = p.text.copy(alpha = 0.16f),
            fill = p.text.copy(alpha = 0.06f),
            menuBg = if (dark) Color(0xFF161616) else Color.White,
            inverse = if (dark) Color.Black else Color.White
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Screen
// ─────────────────────────────────────────────────────────────────────────────

/**
 * @param topPadding    extra space to reserve for an in-app header that overlays this screen
 * @param bottomPadding space to reserve for the floating bottom nav pill (height + margin)
 * @param handleStatusBar set false if the host already pads for the status bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    vm: MainViewModel,
    initialTab: String = "anime",
    onBack: (() -> Unit)? = null,
    onAnimeClick: (Int) -> Unit,
    onMovieClick: ((Int, String, String?, String?) -> Unit)? = null,
    onMangaClick: ((String, String?, String?) -> Unit)? = null,
    onNovelClick: ((String, String?, String?) -> Unit)? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 100.dp,
    handleStatusBar: Boolean = true
) {
    val p = rememberHomePalette()
    val c = rememberDiscoverColors(p)
    val isAnimeOnly = com.nyyrox.aniverse.ui.theme.LocalAnimeOnlyMode.current || vm.isAnimeOnlyMode
    val visibleTabs = remember(isAnimeOnly) {
        if (isAnimeOnly) listOf(DiscoverTab.ANIME, DiscoverTab.MANGA, DiscoverTab.NOVEL)
        else DiscoverTab.entries
    }

    var tab by remember(initialTab, isAnimeOnly) {
        val resolved = tabFromArg(initialTab)
        mutableStateOf(if (isAnimeOnly && resolved !in visibleTabs) DiscoverTab.ANIME else resolved)
    }
    LaunchedEffect(isAnimeOnly) {
        if (isAnimeOnly && tab !in visibleTabs) {
            tab = DiscoverTab.ANIME
        }
    }
    var query by remember { mutableStateOf("") }
    val filterMap = remember { mutableStateMapOf<DiscoverTab, DiscoverFilters>() }
    val filters = filterMap[tab] ?: DiscoverFilters()
    var novelSource by remember { mutableStateOf(vm.activeNovelSource) }

    var state by remember { mutableStateOf(DiscoverState()) }
    var reloadNonce by remember { mutableStateOf(0) }
    var showSheet by remember { mutableStateOf(false) }
    var moreJob by remember { mutableStateOf<Job?>(null) }
    val lastStructure = remember { arrayOfNulls<Any>(1) }

    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Initial load / reload whenever tab, filters, source or query changes.
    LaunchedEffect(tab, filters, novelSource, query, reloadNonce) {
        moreJob?.cancel()
        val structure = listOf(tab, filters, novelSource, reloadNonce)
        if (lastStructure[0] != structure) {
            lastStructure[0] = structure
            state = DiscoverState(loading = true)
            runCatching { gridState.scrollToItem(0) }
        } else {
            // Only the query changed: keep the old results on screen until new ones arrive.
            state = state.copy(loading = true, loadingMore = false, error = null)
        }
        try {
            if (query.isNotBlank()) delay(380)
            val page = discoverFetch(vm, tab, query.trim(), filters, novelSource, 1, 0)
            state = DiscoverState(items = page.items, hasMore = page.hasMore && page.items.isNotEmpty(), page = 1)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            state = DiscoverState(error = "Couldn't load. Check your connection and try again.")
        }
    }

    fun loadMore() {
        if (state.loading || state.loadingMore || !state.hasMore || state.items.isEmpty()) return
        val snapshot = state
        state = snapshot.copy(loadingMore = true)
        moreJob = scope.launch {
            try {
                val next = snapshot.page + 1
                val res = discoverFetch(vm, tab, query.trim(), filters, novelSource, next, snapshot.items.size)
                val known = snapshot.items.map { it.key }.toHashSet()
                val fresh = res.items.filter { it.key !in known }
                state = state.copy(
                    items = snapshot.items + fresh,
                    page = next,
                    loadingMore = false,
                    hasMore = res.hasMore && fresh.isNotEmpty()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                state = state.copy(loadingMore = false, hasMore = false)
            }
        }
    }

    // Infinite scroll trigger. Re-evaluates after each page lands, so a short page can't stall it.
    val latestLoadMore by rememberUpdatedState { loadMore() }
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            Triple(last >= info.totalItemsCount - 7, state.items.size, state.loadingMore)
        }.collect { (nearEnd, _, _) -> if (nearEnd) latestLoadMore() }
    }

    fun setFilters(newFilters: DiscoverFilters) {
        filterMap[tab] = newFilters
    }

    val showFilterUi = tab != DiscoverTab.NOVEL
    val profile = LocalZenkaiDeviceProfile.current

    Box(modifier = Modifier.fillMaxSize().background(p.pageBrush)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (handleStatusBar) Modifier.statusBarsPadding() else Modifier)
                .padding(top = topPadding)
        ) {
            // ── Header ────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(start = if (onBack != null) 8.dp else profile.horizontalPadding, end = profile.horizontalPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(44.dp).zenkaiFocus(CircleShape)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = c.text, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = "Discover",
                    color = c.text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            runCatching { gridState.animateScrollToItem(0) }
                            delay(60)
                            runCatching { focusRequester.requestFocus() }
                        }
                    },
                    modifier = Modifier.size(44.dp).zenkaiFocus(CircleShape)
                ) {
                    Icon(Icons.Default.Search, "Search", tint = c.text, modifier = Modifier.size(22.dp))
                }
                if (showFilterUi) {
                    Box(modifier = Modifier.size(44.dp).clip(CircleShape).zenkaiFocus(CircleShape).clickable { showSheet = true }) {
                        Icon(
                            Icons.Default.Tune, "Filters", tint = c.text,
                            modifier = Modifier.align(Alignment.Center).size(22.dp)
                        )
                        if (filters.activeCount > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 10.dp, end = 10.dp)
                                    .size(8.dp)
                                    .background(DiscoverCrimson, CircleShape)
                            )
                        }
                    }
                }
            }

            // ── Tabs ──────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visibleTabs.forEach { t ->
                    DiscoverTabPill(
                        label = t.label,
                        selected = t == tab,
                        c = c,
                        onClick = {
                            if (t != tab) {
                                focusManager.clearFocus()
                                tab = t
                            }
                        }
                    )
                }
            }

            // ── Content ───────────────────────────────────────────────────
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(profile.adaptiveColumns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = profile.horizontalPadding,
                    end = profile.horizontalPadding,
                    top = 12.dp,
                    bottom = (if (profile.usesRail) 28.dp else bottomPadding) + navBarInset
                ),
                horizontalArrangement = Arrangement.spacedBy(if (profile.isCompactPhone) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (profile.isCompactPhone) 16.dp else 20.dp)
            ) {
                // Search field
                item(key = "hdr_search", span = { GridItemSpan(maxLineSpan) }) {
                    DiscoverSearchField(
                        query = query,
                        hint = searchHint(tab),
                        c = c,
                        focusRequester = focusRequester,
                        onChange = { query = it },
                        onSearch = { focusManager.clearFocus() }
                    )
                }

                // Explore: genre chips (or source chips for novels)
                item(key = "hdr_explore", span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (showFilterUi) "Explore" else "Sources",
                                color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (showFilterUi) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showSheet = true }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Tune, null, tint = c.sub, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Filters", color = c.sub, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    if (filters.activeCount > 0) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(Modifier.size(6.dp).background(DiscoverCrimson, CircleShape))
                                    }
                                }
                            }
                        }

                        if (showFilterUi) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(genresFor(tab), key = { it }) { g ->
                                    DiscoverChip(
                                        label = g,
                                        selected = filters.genre == g,
                                        c = c,
                                        onClick = {
                                            setFilters(filters.copy(genre = if (filters.genre == g) null else g))
                                        }
                                    )
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DISCOVER_NOVEL_SOURCES, key = { it.id }) { src ->
                                    DiscoverChip(
                                        label = src.displayName,
                                        selected = novelSource == src,
                                        c = c,
                                        onClick = {
                                            if (novelSource != src) {
                                                vm.setNovelSource(src)
                                                novelSource = src
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section title + sort
                item(key = "hdr_section", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (query.isNotBlank()) "Results" else sectionTitle(filters.sort, tab),
                            color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (query.isBlank()) {
                            DiscoverSortMenu(
                                current = filters.sort,
                                options = sortsFor(tab),
                                c = c,
                                onSelect = { setFilters(filters.copy(sort = it)) }
                            )
                        }
                    }
                }

                val showSkeleton = state.loading && state.items.isEmpty()
                when {
                    showSkeleton -> {
                        items(12, key = { "sk_$it" }) { DiscoverSkeleton(c) }
                    }

                    state.items.isNotEmpty() -> {
                        items(state.items, key = { it.key }) { item ->
                            DiscoverPoster(
                                item = item,
                                c = c,
                                onClick = {
                                    focusManager.clearFocus()
                                    when (val payload = item.payload) {
                                        is Anime -> onAnimeClick(payload.id)
                                        is MovieItem -> onMovieClick?.invoke(
                                            payload.id, payload.type, payload.title,
                                            payload.posterUrl ?: payload.backdropUrl
                                        )
                                        is DiscoverManga -> onMangaClick?.invoke(payload.id, payload.title, payload.poster)
                                        is NovelItem -> onNovelClick?.invoke(payload.slug, payload.title, payload.cover)
                                    }
                                }
                            )
                        }
                        if (state.loadingMore) {
                            items(3, key = { "more_sk_$it" }) {
                                DiscoverSkeleton(c)
                            }
                        }
                    }

                    else -> {
                        item(key = "state_msg", span = { GridItemSpan(maxLineSpan) }) {
                            val isError = state.error != null
                            DiscoverMessage(
                                title = if (isError) "Something went wrong" else "Nothing found",
                                body = state.error ?: "Try a different search or adjust your filters.",
                                actionLabel = when {
                                    isError -> "Try again"
                                    filters.activeCount > 0 -> "Clear filters"
                                    else -> null
                                },
                                c = c,
                                onAction = {
                                    if (isError) reloadNonce++ else setFilters(DiscoverFilters(sort = filters.sort))
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showSheet && showFilterUi) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSheet = false },
                sheetState = sheetState,
                containerColor = c.menuBg,
                contentColor = c.text,
                dragHandle = { BottomSheetDefaults.DragHandle(color = c.outline) }
            ) {
                DiscoverFilterSheet(
                    tab = tab,
                    current = filters,
                    c = c,
                    onApply = {
                        setFilters(it)
                        showSheet = false
                    },
                    onReset = {
                        setFilters(DiscoverFilters(sort = filters.sort))
                        showSheet = false
                    }
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Pieces
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DiscoverTabPill(label: String, selected: Boolean, c: DiscoverColors, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) DiscoverCrimson else Color.Transparent, label = "tabBg")
    val fg by animateColorAsState(if (selected) Color.White else c.sub, label = "tabFg")
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .zenkaiFocus(shape = RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun DiscoverSearchField(
    query: String,
    hint: String,
    c: DiscoverColors,
    focusRequester: FocusRequester,
    onChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .border(1.dp, c.outline, shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, null, tint = c.sub, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        BasicTextField(
            value = query,
            onValueChange = onChange,
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            singleLine = true,
            textStyle = TextStyle(color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Normal),
            cursorBrush = SolidColor(DiscoverCrimson),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(hint, color = c.muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            }
        )
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).zenkaiFocus(CircleShape).clickable { onChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Clear, "Clear", tint = c.sub, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DiscoverChip(label: String, selected: Boolean, c: DiscoverColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .then(
                if (selected) Modifier.background(c.text)
                else Modifier.border(1.dp, c.outline, shape)
            )
            .zenkaiFocus(shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) c.inverse else c.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun DiscoverSortMenu(current: String, options: List<String>, c: DiscoverColors, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                .clickable { open = true }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sort: $current", color = c.sub, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Icon(Icons.Default.KeyboardArrowDown, null, tint = c.sub, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.background(c.menuBg)
        ) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = {
                        Text(
                            opt, color = c.text, fontSize = 14.sp,
                            fontWeight = if (opt == current) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    trailingIcon = {
                        if (opt == current) Icon(Icons.Default.Check, null, tint = c.text, modifier = Modifier.size(18.dp))
                    },
                    onClick = {
                        open = false
                        onSelect(opt)
                    }
                )
            }
        }
    }
}

@Composable
private fun DiscoverPoster(item: DiscoverItem, c: DiscoverColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier = Modifier.fillMaxWidth().clip(shape).zenkaiFocus(shape = shape).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(c.fill)
                .border(1.dp, c.outline, shape)
        ) {
            val model: Any? = if (item.isNovel) rememberNovelImageRequest(item.image.orEmpty()) else item.image
            AsyncImage(
                model = model,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            if (item.score != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Star, null, tint = Color.White, modifier = Modifier.size(10.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(item.score, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = c.text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!item.subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                color = c.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Modifier.discoverShimmer(c: DiscoverColors): Modifier {
    val transition = rememberInfiniteTransition(label = "discover_shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
    val base = c.fill
    val highlight = if (c.dark) Color(0x33FFFFFF) else Color(0x24000000)
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translateAnim - 450f, translateAnim - 450f),
        end = Offset(translateAnim, translateAnim)
    )
    return this.background(brush)
}

@Composable
private fun DiscoverSkeleton(c: DiscoverColors) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .border(0.8.dp, c.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .discoverShimmer(c)
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(13.dp)
                .clip(RoundedCornerShape(4.dp))
                .discoverShimmer(c)
        )
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(10.dp)
                .clip(RoundedCornerShape(4.dp))
                .discoverShimmer(c)
        )
    }
}

@Composable
private fun DiscoverMessage(
    title: String,
    body: String,
    actionLabel: String?,
    c: DiscoverColors,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, color = c.sub, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = actionLabel,
                color = c.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Filter sheet
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DiscoverFilterSheet(
    tab: DiscoverTab,
    current: DiscoverFilters,
    c: DiscoverColors,
    onApply: (DiscoverFilters) -> Unit,
    onReset: () -> Unit
) {
    var draft by remember(current) { mutableStateOf(current) }
    val years = remember {
        val now = Calendar.getInstance().get(Calendar.YEAR)
        (now + 1 downTo 1980).map { it.toString() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Filters", color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))

        val genres = genresFor(tab)
        if (genres.isNotEmpty()) {
            DiscoverSelectField("Genre", draft.genre, genres, c, isSearchable = true) { draft = draft.copy(genre = it) }
        }
        val formats = formatsFor(tab)
        if (formats.isNotEmpty()) {
            DiscoverSelectField(formatLabelFor(tab), draft.format, formats.keys.toList(), c) {
                draft = draft.copy(format = it)
            }
        }
        val statuses = statusesFor(tab)
        if (statuses.isNotEmpty()) {
            DiscoverSelectField("Status", draft.status, statuses.keys.toList(), c) {
                draft = draft.copy(status = it)
            }
        }
        if (hasYearFilter(tab)) {
            DiscoverSelectField("Year", draft.year?.toString(), years, c) {
                draft = draft.copy(year = it?.toIntOrNull())
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val shape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(shape)
                    .border(1.dp, c.outline, shape)
                    .clickable(onClick = onReset),
                contentAlignment = Alignment.Center
            ) {
                Text("Reset", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(shape)
                    .background(DiscoverCrimson)
                    .clickable { onApply(draft) },
                contentAlignment = Alignment.Center
            ) {
                Text("Apply", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DiscoverSelectField(
    label: String,
    value: String?,
    options: List<String>,
    c: DiscoverColors,
    isSearchable: Boolean = false,
    onSelect: (String?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val shape = RoundedCornerShape(14.dp)

    val filteredOptions = remember(options, searchQuery) {
        if (searchQuery.isBlank()) options
        else options.filter { it.contains(searchQuery.trim(), ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(shape)
                .border(1.dp, c.outline, shape)
                .clickable { open = true }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = c.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(value ?: "Any", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Default.KeyboardArrowDown, null, tint = c.sub, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = {
                open = false
                searchQuery = ""
            },
            modifier = Modifier
                .widthIn(min = 220.dp, max = 320.dp)
                .heightIn(max = 380.dp)
                .background(c.menuBg)
        ) {
            if (isSearchable) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.fill)
                        .border(1.dp, c.outline, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null, tint = c.sub, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            textStyle = TextStyle(color = c.text, fontSize = 13.sp),
                            singleLine = true,
                            cursorBrush = SolidColor(c.text),
                            modifier = Modifier.weight(1f),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    Text("Search $label…", color = c.muted, fontSize = 13.sp)
                                }
                                innerTextField()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Default.Clear, "Clear", tint = c.sub,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    }
                }
            }

            if (searchQuery.isBlank()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            "Any", color = c.text, fontSize = 14.sp,
                            fontWeight = if (value == null) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    trailingIcon = {
                        if (value == null) Icon(Icons.Default.Check, null, tint = c.text, modifier = Modifier.size(18.dp))
                    },
                    onClick = {
                        open = false
                        searchQuery = ""
                        onSelect(null)
                    }
                )
            }

            if (filteredOptions.isEmpty() && searchQuery.isNotBlank()) {
                DropdownMenuItem(
                    text = {
                        Text("No matching genres", color = c.muted, fontSize = 13.sp)
                    },
                    onClick = {}
                )
            } else {
                filteredOptions.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                opt, color = c.text, fontSize = 14.sp,
                                fontWeight = if (opt == value) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        trailingIcon = {
                            if (opt == value) Icon(Icons.Default.Check, null, tint = c.text, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            open = false
                            searchQuery = ""
                            onSelect(opt)
                        }
                    )
                }
            }
        }
    }
}
