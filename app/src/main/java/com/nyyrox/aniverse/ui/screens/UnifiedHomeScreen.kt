package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.animation.core.spring
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntOffset
import com.nyyrox.aniverse.ui.components.rememberLightweightBlurSupported
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import com.nyyrox.aniverse.ui.theme.MochyHomeSkeleton
import com.nyyrox.aniverse.ui.theme.MochyTokens
import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.nyyrox.aniverse.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.animation.ZenkaiCardTransitionOverlay
import com.nyyrox.aniverse.ui.animation.ZenkaiTransitionKind
import com.nyyrox.aniverse.ui.animation.ZenkaiTransitionRequest
import com.nyyrox.aniverse.ui.components.LocalChromeScrollState
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
//  Unified Home: one screen, category pills on top.
//
//    All     movies + series (TMDB) with anime shelves mixed in   (no manga / novel)
//    Anime   the anime feed (HomeScreen.kt  -> AnimeHomeContent)
//    Movies  movies only                    (MovieHomeScreen, mediaType = "movie")
//    Series  TV series only                 (MovieHomeScreen, mediaType = "tv")
//    Manga   MangaHomeScreen
//    Novel   NovelHomeScreen
//
//  Layout: [status bar] [app top bar clearance] [pills] [selected feed, fills the rest].
//  The pills are pinned above the feed (never drawn over it), so nothing can overlap the hero.
// ═════════════════════════════════════════════════════════════════════════════

internal enum class HomeCategory(val label: String) {
    ALL("All"),
    ANIME("Anime"),
    MOVIES("Movies"),
    SERIES("Series"),
    SHORTS("Shorts"),
    LIVE_TV("Live Sports"),
    MANGA("Manga"),
    NOVEL("Novel")
}

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onAnimeClick: (Int) -> Unit,
    onPlayClick: (animeId: Int, episode: Int) -> Unit,
    onMovieClick: (id: Int, type: String, title: String?, poster: String?) -> Unit,
    onPlayMovie: (id: Int, type: String, season: Int, episode: Int) -> Unit,
    onSearchClick: () -> Unit = {},
    onMangaClick: (String, String?, String?) -> Unit = { id, title, poster -> vm.openMangaDetail(id, title, poster) },
    onMangaReadClick: (mangaId: String, chapterId: String) -> Unit = { _, _ -> },
    onNovelClick: (String, String?, String?) -> Unit = { slug, title, poster -> vm.openNovelDetail(slug, title, poster) },
    onNovelReadClick: (novelSlug: String, chapterSlug: String) -> Unit = { _, _ -> },
    onDownloadsClick: () -> Unit = {},
    onOpenHub: () -> Unit = {},
    onOpenMoments: () -> Unit = {},
    onOpenHubPost: (Long) -> Unit = {}
) {
    val p = rememberHomePalette()
    val isOnline = com.nyyrox.aniverse.util.rememberIsNetworkConnected()
    val isAnimeOnly = com.nyyrox.aniverse.ui.theme.LocalAnimeOnlyMode.current || vm.isAnimeOnlyMode
    val visibleCategories = androidx.compose.runtime.remember(isAnimeOnly) {
        if (isAnimeOnly) listOf(HomeCategory.ANIME, HomeCategory.MANGA, HomeCategory.NOVEL)
        else HomeCategory.entries
    }
    var category by rememberSaveable {
        mutableStateOf(if (isAnimeOnly) HomeCategory.ANIME else HomeCategory.ALL)
    }
    val effectiveCategory = if (isAnimeOnly && category !in visibleCategories) HomeCategory.ANIME else category

    LaunchedEffect(isAnimeOnly) {
        if (isAnimeOnly && category !in visibleCategories) {
            category = HomeCategory.ANIME
        }
    }

    // Cloud sync used to live in the anime home; it must run whichever category is open.
    LaunchedEffect(vm.authState) {
        if (vm.authState is AuthState.LoggedIn) {
            vm.pullFromCloud()
            vm.loadNotifications(isSilent = true)
        }
    }

    // "All" borrows anime shelves, so make sure the anime data is loaded. The Anime tab loads its own.
    LaunchedEffect(effectiveCategory, isOnline) {
        if ((effectiveCategory == HomeCategory.ALL || effectiveCategory == HomeCategory.ANIME) && isOnline && (vm.trending.isEmpty() || vm.homeError != null)) {
            vm.loadHome()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        var cardTransition by remember { mutableStateOf<ZenkaiTransitionRequest?>(null) }

        val animatedAnimeClick: (Int) -> Unit = { id ->
            onAnimeClick(id)
        }
        val animatedMovieClick: (Int, String, String?, String?) -> Unit = { id, type, title, poster ->
            onMovieClick(id, type, title, poster)
        }
        val animatedMangaClick: (String, String?, String?) -> Unit = { id, title, poster ->
            onMangaClick(id, title, poster)
        }
        val animatedNovelClick: (String, String?, String?) -> Unit = { slug, title, poster ->
            onNovelClick(slug, title, poster)
        }
        if (!isOnline) {
            // Nothing to filter while offline: show the downloads view full-screen, no pills.
            OfflineHomeScreenContent(
                vm = vm,
                onAnimeClick = onAnimeClick,
                onPlayClick = onPlayClick,
                onMangaClick = onMangaClick,
                onMangaReadClick = onMangaReadClick,
                onNovelClick = onNovelClick,
                onNovelReadClick = onNovelReadClick,
                onDownloadsClick = onDownloadsClick
            )
            return@Box
        }

        // Anime rows that get mixed into the "All" feed (placed by MovieHomeScreen's two hooks).
        val allAnimeContinue: LazyListScope.() -> Unit = {
            if (vm.history.isNotEmpty()) {
                item(key = "all_continue_anime") {
                    ContinueRow(
                        animeHistory = vm.history, mangaHistory = emptyList(), novelHistory = emptyList(),
                        p = p,
                        stillFor = { id, ep -> vm.tmdbEpisodeStills["${id}_$ep"] },
                        onLoadEpisodeStill = { id, ep -> vm.loadHistoryEpisodeStill(id, ep) },
                        onPlayAnime = onPlayClick, onReadManga = { _, _ -> }, onReadNovel = { _, _ -> },
                        onRemoveAnime = { vm.removeHistory(it) },
                        onRemoveManga = { }, onRemoveNovel = { },
                        title = "Continue Anime",
                        trailingContent = { ContinueWatchingSyncActions(vm, p) }
                    )
                }
            }
        }
        val allAnimeShelves: LazyListScope.() -> Unit = {
            animeShelf("all_anime_trending", "Trending Anime", "What everyone is watching", vm.trending, p, animatedAnimeClick)
            animeShelf("all_anime_popular", "Popular Anime", "All-time fan favorites", vm.popular, p, animatedAnimeClick)
            animeShelf("all_anime_top_rated", "Top Rated Anime", "Critically acclaimed", vm.topRated, p, animatedAnimeClick)
            animeShelf("all_anime_new", "New Anime Releases", "Fresh off the broadcast", vm.newReleases, p, animatedAnimeClick)
        }
        var openedHubPost by remember { mutableStateOf<com.nyyrox.aniverse.data.community.HubPost?>(null) }
        var activeShortShow by remember { mutableStateOf<MovieBoxResolver.MovieBoxCatalogItem?>(null) }
        var activeShortEpIndex by remember { mutableStateOf(0) }
        var activeShortPosMs by remember { mutableStateOf(0L) }
        var openShortsBrowse by remember { mutableStateOf(false) }
        var activeLiveMatch by remember { mutableStateOf<MovieBoxResolver.MovieBoxLiveMatch?>(null) }
        val homeContext = LocalContext.current
        LaunchedEffect(Unit) {
            MovieBoxResolver.loadShortsHistory(homeContext)
        }
        val shortsHistory = MovieBoxResolver.shortsHistory
        val allCommunityAndHub: LazyListScope.() -> Unit = {
            item(key = "all_community_buzz") {
                com.nyyrox.aniverse.ui.components.TopCommentsHomeRow(
                    onOpenAnime = onAnimeClick,
                    onOpenMovie = { id, type -> vm.openMovieDetail(id, type) },
                    onOpenUserProfile = { uidOrHandle -> vm.openPublicProfile(uidOrHandle) },
                    onOpenHubPost = onOpenHubPost
                )
            }
            item(key = "all_top_hub_posts") {
                TopHubPostsHomeRow(
                    vm = vm,
                    onOpenPost = { post -> openedHubPost = post },
                    onOpenUserProfile = { uidOrHandle -> vm.openPublicProfile(uidOrHandle) },
                    onSeeAll = onOpenHub
                )
            }
            if (shortsHistory.isNotEmpty()) {
                item(key = "all_shorts_continue_row") {
                    ShortsContinueHomeRow(
                        p = p,
                        history = shortsHistory,
                        onResume = { h ->
                            activeShortEpIndex = h.episodeIndex
                            activeShortPosMs = h.positionMs
                            activeShortShow = h.toCatalogItem()
                        },
                        onRemove = { id -> MovieBoxResolver.removeShortsHistory(homeContext, id) }
                    )
                }
            }
            item(key = "all_shorts_tv_row") {
                ShortsTvHomeRow(
                    p = p,
                    onOpenAll = { category = HomeCategory.SHORTS },
                    onOpenShow = { show ->
                        activeShortEpIndex = 0
                        activeShortPosMs = 0L
                        activeShortShow = show
                    }
                )
            }
            item(key = "all_live_sports_row") {
                LiveSportsHomeRow(
                    p = p,
                    onOpenAll = { category = HomeCategory.LIVE_TV },
                    onOpenMatch = { match -> activeLiveMatch = match }
                )
            }
            item(key = "all_moments_promo") {
                ZenkaiMomentsHomeCard(p = p, onExploreMoments = onOpenMoments)
            }
        }

        val chrome = LocalChromeScrollState.current
        LaunchedEffect(effectiveCategory) { chrome?.reset() }
        val headerExpand by animateFloatAsState(
            targetValue = if (chrome?.topExpanded != false) 1f else 0f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            label = "homeHeaderExpand"
        )

        val immersive = effectiveCategory == HomeCategory.ALL || effectiveCategory == HomeCategory.ANIME ||
            effectiveCategory == HomeCategory.MOVIES || effectiveCategory == HomeCategory.SERIES
        val blurOk = rememberLightweightBlurSupported()
        val feedHaze = remember(blurOk) { if (blurOk) HazeState() else null }
        val density = LocalDensity.current
        var headerHeight by remember { mutableStateOf(0.dp) }
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (feedHaze != null) Modifier.hazeSource(feedHaze) else Modifier)
                    .background(p.bg)
                    // Hero tabs run under the header; the others start below it.
                    .padding(top = if (immersive) 0.dp else headerHeight)
            ) {
                when (effectiveCategory) {
                    // One call site for all three, so switching between them reuses the screen and just reloads.
                    HomeCategory.ALL, HomeCategory.MOVIES, HomeCategory.SERIES -> MovieHomeScreen(
                        vm = vm,
                        onMovieClick = animatedMovieClick,
                        onPlayMovie = onPlayMovie,
                        onSearchClick = onSearchClick,
                        mediaType = when (effectiveCategory) {
                            HomeCategory.MOVIES -> "movie"
                            HomeCategory.SERIES -> "tv"
                            else -> "all"
                        },
                        extraAfterContinue = if (effectiveCategory == HomeCategory.ALL) allCommunityAndHub else null,
                        extraAfterPopular = if (effectiveCategory == HomeCategory.ALL) allAnimeShelves else null,
                        onPlayAnime = if (effectiveCategory == HomeCategory.ALL) onPlayClick else null
                    )

                    HomeCategory.ANIME -> AnimeHomeContent(
                        vm = vm,
                        onAnimeClick = animatedAnimeClick,
                        onPlayClick = onPlayClick,
                        onMangaClick = animatedMangaClick,
                        onMangaReadClick = onMangaReadClick,
                        onNovelClick = animatedNovelClick,
                        onNovelReadClick = onNovelReadClick,
                        onDownloadsClick = onDownloadsClick,
                        onOpenHub = onOpenHub,
                        onOpenMoments = onOpenMoments,
                        onOpenHubPost = onOpenHubPost
                    )

                    HomeCategory.SHORTS -> ShortsHomeContent(
                        p = p,
                        onOpenShow = { show ->
                            activeShortEpIndex = 0
                            activeShortPosMs = 0L
                            activeShortShow = show
                        },
                        onResumeHistory = { h ->
                            activeShortEpIndex = h.episodeIndex
                            activeShortPosMs = h.positionMs
                            activeShortShow = h.toCatalogItem()
                        },
                        onBrowseAll = { openShortsBrowse = true }
                    )

                    HomeCategory.LIVE_TV -> LiveTvScreen(
                        onBack = { category = HomeCategory.ALL }
                    )

                    HomeCategory.MANGA -> MangaHomeScreen(
                        vm = vm,
                        onMangaClick = animatedMangaClick,
                        onReadClick = onMangaReadClick,
                        onDownloadsClick = onDownloadsClick
                    )

                    HomeCategory.NOVEL -> NovelHomeScreen(
                        vm = vm,
                        onNovelClick = animatedNovelClick,
                        onReadClick = onNovelReadClick,
                        onDownloadsClick = onDownloadsClick
                    )
                }
            }

            HomeEdgeBlur(
                feedHaze, atTop = true, tint = p.bg,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .height(maxOf(headerHeight, statusTop) + 28.dp)
            )
            HomeEdgeBlur(
                feedHaze, atTop = false, tint = p.bg,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(120.dp)
            )
            Box(Modifier.onSizeChanged { headerHeight = with(density) { it.height.toDp() } }) {
                HomeCategoryBar(
                    selected = effectiveCategory,
                    categories = visibleCategories,
                    p = p,
                    expandFraction = headerExpand,
                    onSelect = { category = it },
                    onSearchClick = onSearchClick
                )
            }
        }
        openedHubPost?.let { post ->
            HubPostFullscreenDialog(
                initialPost = post,
                vm = vm,
                onDismiss = { openedHubPost = null },
                onOpenUserProfile = { uid ->
                    openedHubPost = null
                    vm.openPublicProfile(uid)
                }
            )
        }
        activeShortShow?.let { show ->
            ShortsTvScreen(
                onBack = { activeShortShow = null },
                initialShow = show,
                initialEpisodeIndex = activeShortEpIndex,
                initialPositionMs = activeShortPosMs
            )
        }
        if (openShortsBrowse) {
            ShortsTvScreen(
                onBack = { openShortsBrowse = false },
                initialBrowseMode = true
            )
        }
        activeLiveMatch?.let { m ->
            LiveTvScreen(
                onBack = { activeLiveMatch = null },
                initialMatch = m
            )
        }
        cardTransition?.let { req ->
            ZenkaiCardTransitionOverlay(
                request = req,
                onFinished = { cardTransition = null },
            )
        }
    }
}

private fun LazyListScope.animeShelf(
    key: String,
    title: String,
    subtitle: String,
    list: List<Anime>,
    p: HomePalette,
    onAnimeClick: (Int) -> Unit
) {
    if (list.isEmpty()) return
    item(key = key) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            SectionTitle(title, p, subtitle)
            AnimeRow(list, p, onAnimeClick)
        }
    }
}

// ── Category pills ───────────────────────────────────────────────────────────

/** Clears the status bar + the app's floating top bar, then one slim row of pills. */
@kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun HomeCategoryBar(
    selected: HomeCategory,
    categories: List<HomeCategory> = HomeCategory.entries,
    p: HomePalette,
    expandFraction: Float = 1f,
    onSelect: (HomeCategory) -> Unit,
    onSearchClick: () -> Unit = {}
) {
    val profile = LocalZenkaiDeviceProfile.current

    val clamped = expandFraction.coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val visibleHeight = (placeable.height * clamped).roundToInt()
                    val slideY = -(placeable.height - visibleHeight)
                    layout(placeable.width, visibleHeight) {
                        placeable.placeRelative(0, slideY)
                    }
                }
                .graphicsLayer { alpha = clamped }
        ) {
            Column(Modifier.fillMaxWidth()) {
                // ── Brand Row: ZENKAI wordmark (left) + Search trigger (clears top-right bubbles on phone only) ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = profile.horizontalPadding,
                            end = if (profile.usesRail) profile.horizontalPadding else 166.dp,
                            top = 10.dp,
                            bottom = 2.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Brand wordmark
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_zenkai_notification),
                            contentDescription = "Zenkai",
                            tint = p.text,
                            modifier = Modifier.size(if (profile.usesRail) 30.dp else 28.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "ZENKAI",
                            color = p.text,
                            fontFamily = FontFamily(Font(R.font.chakra_petch, FontWeight.Bold)),
                            fontSize = if (profile.usesRail) 21.sp else 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            maxLines = 1
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    // Search pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(p.chipBg)
                            .zenkaiFocus(shape = RoundedCornerShape(20.dp))
                            .mochyPress { onSearchClick() }
                            .padding(horizontal = if (profile.isTv) 16.dp else 11.dp, vertical = if (profile.isTv) 9.dp else 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search",
                            tint = p.text.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Search",
                            color = p.text.copy(alpha = 0.55f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }

                // ── Compact Mochy dropdown switcher (replaces Watch | Read | Listen bar) ──
                var categoryMenuOpen by remember { mutableStateOf(false) }
                Box(modifier = Modifier.padding(horizontal = MochyTokens.Gutter, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .height(MochyTokens.ChipHeight)
                            .clip(MochyTokens.PillShape)
                            .background(MochyTokens.GroupCard)
                            .mochyPress(0.96f) { categoryMenuOpen = true }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = selected.label,
                            color = MochyTokens.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.42).sp,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Switch section",
                            tint = MochyTokens.Text69,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false },
                        modifier = Modifier
                            .background(MochyTokens.GroupCard, MochyTokens.SettingsCardShape)
                            .width(200.dp)
                    ) {
                        categories.forEach { cat ->
                            val isSelected = cat == selected
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = cat.label,
                                        color = if (isSelected) MochyTokens.Text else MochyTokens.Text69,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        letterSpacing = (-0.3).sp
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, null, tint = MochyTokens.Text, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    categoryMenuOpen = false
                                    if (cat != selected) onSelect(cat)
                                },
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MochyTokens.RowShape)
                                    .background(if (isSelected) MochyTokens.RaisedTile else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Material 3 filter chips for the categories in the active mode. */
@Composable
private fun CategorySwitcher(
    selected: HomeCategory,
    categories: List<HomeCategory>,
    p: HomePalette,
    onSelect: (HomeCategory) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { cat ->
            androidx.compose.material3.FilterChip(
                selected = cat == selected,
                onClick = { onSelect(cat) },
                label = { Text(cat.label, fontSize = 14.sp, maxLines = 1) },
                modifier = Modifier.height(40.dp).zenkaiFocus(shape = RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                    containerColor = p.chipBg, labelColor = p.text,
                    selectedContainerColor = p.accentA, selectedLabelColor = p.onAccent
                )
            )
        }
    }
}

@Composable
private fun ShortsTvHomeRow(
    p: HomePalette,
    onOpenAll: () -> Unit,
    onOpenShow: (com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxCatalogItem) -> Unit
) {
    var shorts by remember { mutableStateOf<List<com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxCatalogItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        shorts = com.nyyrox.aniverse.data.movie.MovieBoxResolver.fetchShortsReel(page = 1, perPage = 10)
    }
    if (shorts.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Shorts TV", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Vertical mini-dramas & reels", color = p.textMuted, fontSize = 12.sp)
            }
            Text(
                "Watch All",
                color = p.rating,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .mochyPress { onOpenAll() }
                    .clip(RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(shorts, key = { it.subjectId }) { item ->
                Column(
                    modifier = Modifier
                        .width(114.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenShow(item) }
                ) {
                    coil3.compose.AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.title,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(162.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(p.chipBg)
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        item.title,
                        color = p.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortsHomeContent(
    p: HomePalette,
    onOpenShow: (MovieBoxResolver.MovieBoxCatalogItem) -> Unit,
    onResumeHistory: (MovieBoxResolver.ShortWatchHistoryItem) -> Unit,
    onBrowseAll: () -> Unit
) {
    val context = LocalContext.current
    val shortsHistory = MovieBoxResolver.shortsHistory
    var trending by remember { mutableStateOf<List<MovieBoxResolver.MovieBoxCatalogItem>>(emptyList()) }
    var romance by remember { mutableStateOf<List<MovieBoxResolver.MovieBoxCatalogItem>>(emptyList()) }
    var ceo by remember { mutableStateOf<List<MovieBoxResolver.MovieBoxCatalogItem>>(emptyList()) }
    var revenge by remember { mutableStateOf<List<MovieBoxResolver.MovieBoxCatalogItem>>(emptyList()) }
    var fantasy by remember { mutableStateOf<List<MovieBoxResolver.MovieBoxCatalogItem>>(emptyList()) }
    var latest by remember { mutableStateOf<List<MovieBoxResolver.MovieBoxCatalogItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        isLoading = true
        try {
            coroutineScope {
                val tDef = async { MovieBoxResolver.fetchShortsReel(page = 1, perPage = 10) }
                val rDef = async { MovieBoxResolver.searchShorts("romance", page = 1, perPage = 14) }
                val cDef = async { MovieBoxResolver.searchShorts("ceo", page = 1, perPage = 14) }
                val rvDef = async { MovieBoxResolver.searchShorts("revenge", page = 1, perPage = 14) }
                val fDef = async { MovieBoxResolver.searchShorts("werewolf", page = 1, perPage = 14) }
                val lDef = async { MovieBoxResolver.fetchCatalogList(subjectType = 7, page = 1, perPage = 16, sort = "Latest") }
                trending = tDef.await()
                romance = rDef.await()
                ceo = cDef.await()
                revenge = rvDef.await()
                fantasy = fDef.await()
                latest = lDef.await()
            }
        } finally {
            isLoading = false
        }
    }

    val listState = rememberLazyListState()
    val profile = LocalZenkaiDeviceProfile.current
    val heroShows = remember(trending, latest) {
        (trending + latest).distinctBy { it.subjectId }.take(6)
    }

    if (isLoading && heroShows.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = p.rating, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = if (profile.usesRail) 28.dp else 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (heroShows.isNotEmpty()) {
            item(key = "shorts_hero") {
                ShortsHeroBanner(
                    shows = heroShows,
                    listScrolling = listState.isScrollInProgress,
                    onOpenShow = onOpenShow,
                    onBrowseAll = onBrowseAll
                )
            }
        }

        if (shortsHistory.isNotEmpty()) {
            item(key = "shorts_continue") {
                ShortsContinueHomeRow(
                    p = p,
                    history = shortsHistory,
                    onResume = onResumeHistory,
                    onRemove = { id -> MovieBoxResolver.removeShortsHistory(context, id) }
                )
            }
        }

        if (trending.isNotEmpty()) {
            item(key = "shorts_trending") {
                ShortsGenreRow(
                    title = "Trending Shorts",
                    subtitle = "Most watched mini-dramas right now",
                    items = trending,
                    p = p,
                    onOpenShow = onOpenShow,
                    actionLabel = "Browse All",
                    onActionClick = onBrowseAll
                )
            }
        }

        if (romance.isNotEmpty()) {
            item(key = "shorts_romance") {
                ShortsGenreRow(
                    title = "Romance & Drama",
                    subtitle = "Love stories, secrets & second chances",
                    items = romance,
                    p = p,
                    onOpenShow = onOpenShow
                )
            }
        }

        if (ceo.isNotEmpty()) {
            item(key = "shorts_ceo") {
                ShortsGenreRow(
                    title = "Billionaire & CEO",
                    subtitle = "Hidden identities & contract marriages",
                    items = ceo,
                    p = p,
                    onOpenShow = onOpenShow
                )
            }
        }

        if (revenge.isNotEmpty()) {
            item(key = "shorts_revenge") {
                ShortsGenreRow(
                    title = "Revenge & Betrayal",
                    subtitle = "Plot twists & satisfying comebacks",
                    items = revenge,
                    p = p,
                    onOpenShow = onOpenShow
                )
            }
        }

        if (fantasy.isNotEmpty()) {
            item(key = "shorts_fantasy") {
                ShortsGenreRow(
                    title = "Fantasy & Werewolf",
                    subtitle = "Supernatural alphas & fated mates",
                    items = fantasy,
                    p = p,
                    onOpenShow = onOpenShow
                )
            }
        }

        if (latest.isNotEmpty()) {
            item(key = "shorts_latest") {
                ShortsGenreRow(
                    title = "New Releases",
                    subtitle = "Freshly added vertical series",
                    items = latest,
                    p = p,
                    onOpenShow = onOpenShow
                )
            }
        }
    }
}

@Composable
private fun ShortsHeroBanner(
    shows: List<MovieBoxResolver.MovieBoxCatalogItem>,
    listScrolling: Boolean,
    onOpenShow: (MovieBoxResolver.MovieBoxCatalogItem) -> Unit,
    onBrowseAll: () -> Unit
) {
    val count = shows.size
    val virtualCount = if (count > 1) count * 500 else count
    val initialPage = if (count > 1) (virtualCount / 2) - ((virtualCount / 2) % count) else 0
    val pagerState = rememberPagerState(initialPage = initialPage) { virtualCount }

    LaunchedEffect(pagerState, listScrolling) {
        while (true) {
            delay(6500)
            if (!listScrolling && !pagerState.isScrollInProgress && count > 1) {
                pagerState.animateScrollToPage(
                    pagerState.currentPage + 1,
                    animationSpec = tween(700, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(480.dp)
            .background(Color.Black)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val show = shows[page % count]
            val isCurrent = pagerState.currentPage == page
            val zoom = remember { Animatable(1.0f) }

            LaunchedEffect(isCurrent) {
                if (isCurrent) {
                    zoom.snapTo(1.0f)
                    zoom.animateTo(1.09f, tween(6500, easing = LinearEasing))
                } else {
                    zoom.snapTo(1.0f)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenShow(show) }
            ) {
                coil3.compose.AsyncImage(
                    model = show.posterUrl,
                    contentDescription = show.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom.value
                            scaleY = zoom.value
                        }
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x66000000),
                                0.35f to Color.Transparent,
                                0.68f to Color(0xAA000000),
                                1f to Color.Black
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val meta = listOfNotNull(
                        "SHORTS TV",
                        show.totalEpisode.takeIf { it > 0 }?.let { "$it EPS" },
                        show.genre.takeIf { it.isNotBlank() }?.substringBefore(",")?.uppercase()
                    ).joinToString(" · ")
                    Text(
                        text = meta,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = show.title,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (show.description.isNotBlank()) {
                        Text(
                            text = show.description,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .mochyPress { onOpenShow(show) }
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White)
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Text("Watch Now", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x55000000))
                                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(999.dp))
                                .clickable { onBrowseAll() }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Explore All", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (count > 1) {
            val activeDot = pagerState.currentPage % count
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(count) { i ->
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (i == activeDot) 18.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (i == activeDot) Color.White else Color.White.copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortsGenreRow(
    title: String,
    subtitle: String,
    items: List<MovieBoxResolver.MovieBoxCatalogItem>,
    p: HomePalette,
    onOpenShow: (MovieBoxResolver.MovieBoxCatalogItem) -> Unit,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = p.textMuted, fontSize = 12.sp)
            }
            if (actionLabel != null && onActionClick != null) {
                Text(
                    actionLabel,
                    color = p.rating,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .mochyPress { onActionClick() }
                        .clip(RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { "${title}_${it.subjectId}" }) { item ->
                Column(
                    modifier = Modifier
                        .width(116.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenShow(item) }
                ) {
                    Box {
                        coil3.compose.AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(166.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.chipBg)
                        )
                        if (item.totalEpisode > 0) {
                            Text(
                                text = "${item.totalEpisode} Ep",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xAA000000))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        item.title,
                        color = p.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortsContinueHomeRow(
    p: HomePalette,
    history: List<MovieBoxResolver.ShortWatchHistoryItem>,
    onResume: (MovieBoxResolver.ShortWatchHistoryItem) -> Unit,
    onRemove: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text("Continue Watching Shorts", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("Pick up your mini-dramas where you left off", color = p.textMuted, fontSize = 12.sp)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(history, key = { "cont_short_${it.subjectId}" }) { h ->
                val frac = if (h.durationMs > 0L) (h.positionMs.toFloat() / h.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                Column(
                    modifier = Modifier
                        .width(116.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onResume(h) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(166.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(p.chipBg)
                    ) {
                        coil3.compose.AsyncImage(
                            model = h.posterUrl,
                            contentDescription = h.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Text(
                            text = "EP ${h.episodeNumber}",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xAA000000))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Remove",
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(18.dp)
                                .mochyPress { onRemove(h.subjectId) }
                                .clip(CircleShape)
                                .background(Color(0xAA000000))
                                .padding(2.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(Color(0x55FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac)
                                    .background(Color.White)
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        h.title,
                        color = p.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveSportsHomeRow(
    p: HomePalette,
    onOpenAll: () -> Unit,
    onOpenMatch: (MovieBoxResolver.MovieBoxLiveMatch) -> Unit
) {
    var matches by remember { mutableStateOf<List<MovieBoxResolver.MovieBoxLiveMatch>>(emptyList()) }
    LaunchedEffect(Unit) {
        matches = MovieBoxResolver.fetchLiveSportsHome().matches.take(10)
    }
    if (matches.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Live TV & Sports", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Live matches, scorecards & highlights", color = p.textMuted, fontSize = 12.sp)
            }
            Text(
                "View All",
                color = p.rating,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .mochyPress { onOpenAll() }
                    .clip(RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(matches, key = { "home_live_${it.id}" }) { m ->
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.chipBg)
                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                        .clickable { onOpenMatch(m) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = m.league,
                            color = p.textMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val badge = when {
                            m.isLive -> "LIVE"
                            m.isEnded -> "FT"
                            else -> "UPCOMING"
                        }
                        Text(
                            text = badge,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (m.isLive) Color(0xFFE50914) else Color(0x33FFFFFF))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            coil3.compose.AsyncImage(
                                model = m.team1.avatar,
                                contentDescription = m.team1.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(22.dp).clip(CircleShape)
                            )
                            Text(
                                text = m.team1.abbreviation,
                                color = p.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "${m.team1.score} : ${m.team2.score}",
                            color = p.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = m.team2.abbreviation,
                                color = p.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Spacer(Modifier.width(6.dp))
                            coil3.compose.AsyncImage(
                                model = m.team2.avatar,
                                contentDescription = m.team2.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(22.dp).clip(CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}
