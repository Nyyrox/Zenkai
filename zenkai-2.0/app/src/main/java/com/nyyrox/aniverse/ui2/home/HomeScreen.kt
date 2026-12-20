package com.nyyrox.aniverse.ui2.home

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui2.components.CollapsingTopBarDefaults
import com.nyyrox.aniverse.ui2.components.PillButton
import com.nyyrox.aniverse.ui2.detail.CardTransitionKind
import com.nyyrox.aniverse.ui2.player.WatchHistoryItem
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.search.navigate
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

private object HeroBlurCache {
    private val cache = HashMap<Int, androidx.compose.ui.graphics.RenderEffect>()

    fun get(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radiusPx < 1f) return null
        val step = (radiusPx / 3f).toInt() * 3
        if (step <= 0) return null
        return cache.getOrPut(step) {
            RenderEffect.createBlurEffect(step.toFloat(), step.toFloat(), Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    }
}

@Composable
fun HomeRoute(
    homeConfig: HomeConfig,
    feedViewModel: HomeFeedViewModel,
    hasMiniPlayer: Boolean = false,
    hasUnreadHub: Boolean = true,
    hazeState: HazeState? = null,
    onSearchClick: () -> Unit,
    onOpenHub: () -> Unit = {},
    onOpenExtensions: () -> Unit = {},
    onOpenSection: (Section) -> Unit = {},
    onOpenItem: (SearchItem) -> Unit = ::navigate,
    onOpenItemWithOrigin: (SearchItem, CardTransitionKind, Rect?) -> Unit = { item, _, _ -> onOpenItem(item) },
    onPlayHeroDirect: (HomeHeroItem) -> Unit = {},
    continueItems: List<WatchHistoryItem> = emptyList(),
    onResumeHistory: (WatchHistoryItem) -> Unit = {},
    onRequestRemoveHistory: (WatchHistoryItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeSections = remember(homeConfig) { homeConfig.activeSections() }
    val sectionStates by feedViewModel.sections.collectAsState()
    val heroItems by feedViewModel.heroItems.collectAsState()
    val showcaseItems by feedViewModel.showcaseItems.collectAsState()
    val heroWash by feedViewModel.heroWash.collectAsState()

    LaunchedEffect(homeConfig.media, activeSections) {
        feedViewModel.ensureLoaded(homeConfig.media, activeSections)
    }

    HomeContent(
        followedMedia = homeConfig.media,
        heroItems = heroItems,
        showcaseItems = showcaseItems,
        heroWash = heroWash,
        activeSections = activeSections,
        sectionStates = sectionStates,
        hasMiniPlayer = hasMiniPlayer,
        hasUnreadHub = hasUnreadHub,
        hazeState = hazeState,
        onHeroSettled = feedViewModel::onHeroPageSettled,
        onOpenHub = onOpenHub,
        onOpenExtensions = onOpenExtensions,
        onOpenSection = onOpenSection,
        onRetrySection = { sec -> feedViewModel.retrySection(homeConfig.media, sec) },
        onOpenItem = onOpenItem,
        onOpenItemWithOrigin = onOpenItemWithOrigin,
        onPlayHeroDirect = onPlayHeroDirect,
        continueItems = continueItems,
        onResumeHistory = onResumeHistory,
        onRequestRemoveHistory = onRequestRemoveHistory,
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeContent(
    followedMedia: List<Media>,
    heroItems: List<HomeHeroItem>,
    showcaseItems: List<SearchItem> = emptyList(),
    heroWash: HeroWashColors,
    activeSections: List<Section>,
    sectionStates: Map<String, HomeSectionState>,
    hasMiniPlayer: Boolean = false,
    hasUnreadHub: Boolean = false,
    hazeState: HazeState? = null,
    onHeroSettled: (HomeHeroItem?) -> Unit = {},
    onOpenHub: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenSection: (Section) -> Unit,
    onRetrySection: (Section) -> Unit,
    onOpenItem: (SearchItem) -> Unit,
    onOpenItemWithOrigin: (SearchItem, CardTransitionKind, Rect?) -> Unit = { item, _, _ -> onOpenItem(item) },
    onPlayHeroDirect: (HomeHeroItem) -> Unit = {},
    continueItems: List<WatchHistoryItem> = emptyList(),
    onResumeHistory: (WatchHistoryItem) -> Unit = {},
    onRequestRemoveHistory: (WatchHistoryItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val listState = rememberLazyListState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val scrollProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 340f).coerceIn(0f, 1f)
        }
    }
    val washAlpha = 1f - scrollProgress

    val showcaseList = remember(showcaseItems, sectionStates) {
        showcaseItems.ifEmpty {
            sectionStates.values
                .filterIsInstance<HomeSectionState.Data>()
                .flatMap { it.items.take(2) }
                .filter { !it.imageUrl.isNullOrBlank() }
                .take(8)
        }
    }

    val mostTitle = remember(followedMedia) {
        val hasVideo = followedMedia.any { it == Media.ANIME || it == Media.MOVIES || it == Media.SERIES }
        val hasAudio = Media.MUSIC in followedMedia
        val hasRead = followedMedia.any { it == Media.MANGA || it == Media.NOVELS }
        when {
            hasVideo && hasAudio -> "Most Watched & Played"
            hasAudio && !hasVideo && !hasRead -> "Most Played"
            hasRead && !hasVideo && !hasAudio -> "Most Read"
            else -> "Most Watched"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        // Keep top status bar area consistently pure dark black (never shifts color per hero item)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 120.dp)
                .background(
                    Brush.verticalGradient(
                        0f to ZenkaiTokens.Background,
                        0.45f to ZenkaiTokens.Background.copy(alpha = 0.65f),
                        1f to Color.Transparent,
                    ),
                ),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .let { if (hazeState != null) it.hazeSource(hazeState) else it },
            contentPadding = PaddingValues(
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
            ),
        ) {
            item(key = "hero") {
                HomeHeroCarousel(
                    items = heroItems,
                    onHeroSettled = onHeroSettled,
                    onPlayHero = onPlayHeroDirect,
                    onViewHero = { h, bounds ->
                        onOpenItemWithOrigin(
                            SearchItem(
                                id = h.id,
                                media = h.media,
                                title = h.title,
                                subtitle = h.subtitle,
                                imageUrl = h.imageUrl,
                                sourceKey = h.sourceKey,
                            ),
                            CardTransitionKind.HERO,
                            bounds,
                        )
                    },
                )
            }

            if (activeSections.isEmpty()) {
                item(key = "empty_home") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No sections enabled. Open Settings > Home to customise.",
                            color = ZenkaiTokens.TextIconMuted,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                activeSections.forEachIndexed { idx, section ->
                    val title = section.displayTitle(followedMedia)
                    if (section.kind == SectionKind.CONTINUE || section.kind == SectionKind.HUB) {
                        item(key = "hdr_${section.id}") {
                            HomeSectionHeader(
                                title = title,
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    if (section.kind == SectionKind.HUB) onOpenHub() else onOpenSection(section)
                                },
                            )
                        }
                        if (section.kind == SectionKind.CONTINUE && continueItems.isNotEmpty()) {
                            val uniqueContinue = continueItems.distinctBy { "${it.mediaName}_${it.id}" }
                            item(key = "continue_row") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                                    horizontalArrangement = Arrangement.spacedBy(ZenkaiTokens.HomeCardSpacing),
                                ) {
                                    items(uniqueContinue, key = { "cw_${it.mediaName}_${it.id}" }) { cw ->
                                        Column(
                                            modifier = Modifier
                                                .width(168.dp)
                                                .press3D(maxTilt = 4f, pressedScale = 0.97f)
                                                .combinedClickable(
                                                    onClick = {
                                                        haptics?.play(HapticCue.TAP)
                                                        onResumeHistory(cw)
                                                    },
                                                    onLongClick = {
                                                        haptics?.play(HapticCue.TAP)
                                                        onRequestRemoveHistory(cw)
                                                    },
                                                ),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 168.dp, height = 98.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(ZenkaiTokens.SurfaceVariant),
                                            ) {
                                                if (!cw.imageUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = cw.imageUrl,
                                                        contentDescription = cw.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(6.dp)
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.62f))
                                                        .clickable {
                                                            haptics?.play(HapticCue.TAP)
                                                            onRequestRemoveHistory(cw)
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Rounded.Close, "Remove", tint = Color.White, modifier = Modifier.size(13.dp))
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .background(Color.White.copy(alpha = 0.25f)),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(cw.progressFraction.coerceAtLeast(0.05f))
                                                            .height(3.dp)
                                                            .background(Color.White),
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = cw.title,
                                                color = ZenkaiTokens.TextPrimaryCard,
                                                fontFamily = ZenkaiInterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = if (cw.media == Media.MOVIES) "Resume" else "S${cw.season} · E${cw.episode}",
                                                color = ZenkaiTokens.TextSubtitle,
                                                fontFamily = ZenkaiInterFontFamily,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                            }
                        } else {
                            item(key = "msg_${section.id}") {
                                Text(
                                    text = if (section.kind == SectionKind.HUB) {
                                        "Community drops & posts appear here"
                                    } else {
                                        "Watch, read, or play something to resume here"
                                    },
                                    color = ZenkaiTokens.TextSubtitle,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(
                                        start = ZenkaiTokens.ScreenSidePadding,
                                        end = ZenkaiTokens.ScreenSidePadding,
                                        bottom = ZenkaiTokens.SectionGap,
                                    ),
                                )
                            }
                        }
                        if (section.kind == SectionKind.CONTINUE) {
                            item(key = "most_hdr") {
                                HomeSectionHeader(
                                    title = mostTitle,
                                    onClick = { onOpenSection(section) },
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            if (showcaseList.isNotEmpty()) {
                                item(key = "most_showcase") {
                                    HomeBigShowcaseCarousel(
                                        items = showcaseList,
                                        onItemClick = { item, bounds ->
                                            haptics?.play(HapticCue.TAP)
                                            onOpenItemWithOrigin(item, CardTransitionKind.RECTANGLE, bounds)
                                        },
                                    )
                                    Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                                }
                            }
                        }
                    } else {
                        val state = sectionStates[section.id] ?: HomeSectionState.Loading
                        if (state is HomeSectionState.Data && state.items.isEmpty()) return@forEachIndexed

                        item(key = "hdr_${section.id}") {
                            HomeSectionHeader(
                                title = title,
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    onOpenSection(section)
                                },
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        when (state) {
                            HomeSectionState.Loading -> {
                                item(key = "load_${section.id}") {
                                    HomeShimmerRow()
                                    Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                                }
                            }
                            HomeSectionState.Error -> {
                                item(key = "err_${section.id}") {
                                    Text(
                                        text = "Couldn't load $title. Retry",
                                        color = ZenkaiTokens.TextIconMuted,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptics?.play(HapticCue.TAP)
                                                onRetrySection(section)
                                            }
                                            .padding(
                                                horizontal = ZenkaiTokens.ScreenSidePadding,
                                                vertical = 18.dp,
                                            ),
                                    )
                                    Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                                }
                            }
                            is HomeSectionState.Data -> {
                                item(key = "row_${section.id}") {
                                    HomeSectionCarousel(
                                        items = state.items,
                                        onItemClick = { item, bounds ->
                                            haptics?.play(HapticCue.TAP)
                                            onOpenItemWithOrigin(item, CardTransitionKind.MEDIA_CARD, bounds)
                                        },
                                    )
                                    Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Home-specific compact blur: DstIn alpha mask forces 0% before the bottom pixel (zero line)
        if (scrollProgress > 0.01f && hazeState != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarTop + 44.dp)
                    .zIndex(1f)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = scrollProgress
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                0.30f to Color.Black,
                                0.82f to Color.Transparent,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    .hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = Color.Transparent,
                            tint = HazeTint(Color.Black.copy(alpha = 0.05f)),
                            blurRadius = CollapsingTopBarDefaults.HazeProgressiveBlurRadius,
                        ),
                    ) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 0.68f,
                            endIntensity = 0f,
                        )
                    }
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.28f),
                            0.45f to Color.Black.copy(alpha = 0.10f),
                            0.85f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }

        // Top bar: crossfades borderless Z mark into "Home" when scrolled (Mochy Screenshot 3)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(2f)
                .statusBarsPadding()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.CenterStart) {
                Image(
                    painter = painterResource(R.drawable.zenkai_mark),
                    contentDescription = "Extensions",
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer { alpha = (1f - scrollProgress * 2f).coerceIn(0f, 1f) }
                        .clickable {
                            haptics?.play(HapticCue.TAP)
                            onOpenExtensions()
                        },
                )
                Text(
                    text = "Home",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    letterSpacing = (-0.05).em,
                    modifier = Modifier.graphicsLayer {
                        alpha = ((scrollProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    },
                )
            }

            Box(
                modifier = Modifier
                    .size(ZenkaiTokens.RoundIconButtonSize)
                    .clickable {
                        haptics?.play(HapticCue.TAP)
                        onOpenHub()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Forum,
                    contentDescription = "Hub",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                if (hasUnreadHub) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }
        }
    }
}

/**
 * Mochy-style optical blur-wipe HeroCarousel (PageWipe.kt:39-118):
 * pinned pages, 18dp max RenderEffect blur mid-swipe, subtle zoom, smooth crossfade, zero dots.
 */
@Composable
private fun HomeHeroCarousel(
    items: List<HomeHeroItem>,
    onHeroSettled: (HomeHeroItem?) -> Unit,
    onPlayHero: (HomeHeroItem) -> Unit,
    onViewHero: (HomeHeroItem, Rect?) -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (items.isEmpty()) {
        HomeHeroSkeleton(statusBarTop = statusBarTop)
        return
    }

    val startPage = remember(items.size) {
        if (items.size <= 1) 0 else (Int.MAX_VALUE / 2) - ((Int.MAX_VALUE / 2) % items.size)
    }
    val pagerState = rememberPagerState(
        initialPage = startPage,
        pageCount = { if (items.size <= 1) items.size else Int.MAX_VALUE },
    )
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val maxBlurPx = with(LocalDensity.current) { 18.dp.toPx() }

    LaunchedEffect(pagerState, items) {
        snapshotFlow { pagerState.settledPage }.collectLatest { page ->
            val realIdx = if (items.isEmpty()) 0 else page.mod(items.size)
            onHeroSettled(items.getOrNull(realIdx))
        }
    }

    LaunchedEffect(items.size, isDragged, reduceMotion) {
        if (items.size > 1 && !isDragged && !reduceMotion) {
            while (true) {
                delay(6_000L)
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }

    var heroBounds by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = statusBarTop)
            .height(380.dp)
            .onGloballyPositioned { heroBounds = it.boundsInRoot() },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items[page.mod(items.size)]
            val pageOffset = (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction
            val absOff = abs(pageOffset).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Pin pages in place while wiping/blurring like PageWipe.kt:98
                        translationX = -pageOffset * size.width
                        alpha = (1f - absOff).coerceIn(0f, 1f)
                    },
            ) {
                if (!item.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                val zoom = 1f + absOff * 0.07f
                                scaleX = zoom
                                scaleY = zoom
                                translationX = -pageOffset * 36f
                                renderEffect = if (!reduceMotion) HeroBlurCache.get(absOff * maxBlurPx) else null
                            }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.12f to Color.Black,
                                        0.62f to Color.Black,
                                        1f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ZenkaiTokens.SurfaceVariant),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to Color.Transparent,
                                0.85f to ZenkaiTokens.Background.copy(alpha = 0.72f),
                                1f to Color.Transparent,
                            ),
                        ),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp)
                        .graphicsLayer {
                            translationX = -pageOffset * 48f
                            alpha = (1f - absOff * 1.4f).coerceIn(0f, 1f)
                        },
                ) {
                    Text(
                        text = item.subtitle,
                        color = ZenkaiTokens.TextSubtitle,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    if (!item.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .widthIn(max = 220.dp)
                                .heightIn(max = 68.dp),
                        )
                    } else {
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            letterSpacing = (-0.05).em,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            text = "Play",
                            onClick = { onPlayHero(item) },
                            trailingIcon = Icons.Rounded.PlayArrow,
                        )
                        PillButton(
                            text = "View",
                            onClick = { onViewHero(item, heroBounds) },
                            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBigShowcaseCarousel(
    items: List<SearchItem>,
    onItemClick: (SearchItem, Rect?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(items, key = { "big_${it.media.name}_${it.id}" }) { item ->
            var cardBounds by remember { mutableStateOf<Rect?>(null) }
            Box(
                modifier = Modifier
                    .size(width = 276.dp, height = 186.dp)
                    .onGloballyPositioned { cardBounds = it.boundsInRoot() }
                    .press3D(maxTilt = 5f, pressedScale = 0.97f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(ZenkaiTokens.SurfaceVariant)
                    .clickable { onItemClick(item, cardBounds) },
            ) {
                AsyncImage(
                    model = item.imageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.72f),
                                0.55f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.20f),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp),
                ) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = (-0.03).em,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.subtitle,
                        color = ZenkaiTokens.TextPrimaryCard,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = ZenkaiTokens.TextSectionLabel,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            letterSpacing = (-0.04).em,
        )
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = title,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun HomeSectionCarousel(
    items: List<SearchItem>,
    onItemClick: (SearchItem, Rect?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
        horizontalArrangement = Arrangement.spacedBy(ZenkaiTokens.HomeCardSpacing),
    ) {
        items(items, key = { "${it.media.name}_${it.id}" }) { item ->
            var cardBounds by remember { mutableStateOf<Rect?>(null) }
            Column(
                modifier = Modifier
                    .width(124.dp)
                    .onGloballyPositioned { cardBounds = it.boundsInRoot() }
                    .press3D(maxTilt = 5f, pressedScale = 0.97f)
                    .clickable { onItemClick(item, cardBounds) },
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 124.dp, height = ZenkaiTokens.GridThumbnailHeight)
                        .clip(RoundedCornerShape(ZenkaiTokens.HomeCardCornerRadius))
                        .background(ZenkaiTokens.SurfaceVariant),
                ) {
                    if (!item.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.title,
                    color = ZenkaiTokens.TextPrimaryCard,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    letterSpacing = (-0.04).em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.subtitle,
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    letterSpacing = (-0.02).em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomeHeroSkeleton(statusBarTop: androidx.compose.ui.unit.Dp) {
    val reduceMotion = LocalReduceMotion.current
    val alpha = if (reduceMotion) {
        0.10f
    } else {
        val transition = rememberInfiniteTransition(label = "hero_shimmer")
        val a by transition.animateFloat(
            initialValue = 0.05f,
            targetValue = 0.13f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hero_shimmer_alpha",
        )
        a
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = statusBarTop)
            .height(380.dp)
            .background(Color.White.copy(alpha = alpha * 0.55f)),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 110.dp, height = 12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = alpha)),
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .size(width = 220.dp, height = 28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = alpha * 1.15f)),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = alpha)),
                )
                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = alpha)),
                )
            }
        }
    }
}

@Composable
private fun HomeShimmerRow() {
    val reduceMotion = LocalReduceMotion.current
    val alpha = if (reduceMotion) {
        0.10f
    } else {
        val transition = rememberInfiniteTransition(label = "home_shimmer")
        val a by transition.animateFloat(
            initialValue = 0.06f,
            targetValue = 0.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "shimmer_alpha",
        )
        a
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
        horizontalArrangement = Arrangement.spacedBy(ZenkaiTokens.HomeCardSpacing),
    ) {
        items(4) {
            Column(modifier = Modifier.width(124.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 124.dp, height = ZenkaiTokens.GridThumbnailHeight)
                        .clip(RoundedCornerShape(ZenkaiTokens.HomeCardCornerRadius))
                        .background(Color.White.copy(alpha = alpha)),
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .size(width = 92.dp, height = 12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = alpha * 0.9f)),
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White.copy(alpha = alpha * 0.65f)),
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HomeScreenPreview() {
    ZenkaiTheme {
        val cfg = HomeConfig.default()
        HomeContent(
            followedMedia = cfg.media,
            heroItems = listOf(
                HomeHeroItem(
                    id = "1",
                    media = Media.ANIME,
                    title = "Frieren: Beyond Journey's End",
                    subtitle = "Anime · 2023 · 28 ep",
                    imageUrl = null,
                    sourceKey = "anilist",
                ),
            ),
            heroWash = HeroWashColors(),
            activeSections = cfg.activeSections().take(4),
            sectionStates = mapOf(
                "trending_anime" to HomeSectionState.Data(
                    listOf(
                        SearchItem("1", Media.ANIME, "Frieren", "Series · 2023", null),
                        SearchItem("2", Media.ANIME, "Solo Leveling", "Series · 2024", null),
                    ),
                ),
                "trending_movies" to HomeSectionState.Loading,
            ),
            hasUnreadHub = true,
            onOpenHub = {},
            onOpenExtensions = {},
            onOpenSection = {},
            onRetrySection = {},
            onOpenItem = {},
        )
    }
}
