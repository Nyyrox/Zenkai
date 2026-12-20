package com.nyyrox.aniverse.ui2.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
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
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.search.HomeSearchPill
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
    modifier: Modifier = Modifier,
) {
    val activeSections = remember(homeConfig) { homeConfig.activeSections() }
    val sectionStates by feedViewModel.sections.collectAsState()
    val heroItems by feedViewModel.heroItems.collectAsState()
    val heroWash by feedViewModel.heroWash.collectAsState()

    LaunchedEffect(homeConfig.media, activeSections) {
        feedViewModel.ensureLoaded(homeConfig.media, activeSections)
    }

    HomeContent(
        followedMedia = homeConfig.media,
        heroItems = heroItems,
        heroWash = heroWash,
        activeSections = activeSections,
        sectionStates = sectionStates,
        hasMiniPlayer = hasMiniPlayer,
        hasUnreadHub = hasUnreadHub,
        hazeState = hazeState,
        onHeroSettled = feedViewModel::onHeroPageSettled,
        onSearchClick = onSearchClick,
        onOpenHub = onOpenHub,
        onOpenExtensions = onOpenExtensions,
        onOpenSection = onOpenSection,
        onRetrySection = { sec -> feedViewModel.retrySection(homeConfig.media, sec) },
        onOpenItem = onOpenItem,
        modifier = modifier,
    )
}

@Composable
fun HomeContent(
    followedMedia: List<Media>,
    heroItems: List<HomeHeroItem>,
    heroWash: HeroWashColors,
    activeSections: List<Section>,
    sectionStates: Map<String, HomeSectionState>,
    hasMiniPlayer: Boolean = false,
    hasUnreadHub: Boolean = false,
    hazeState: HazeState? = null,
    onHeroSettled: (HomeHeroItem?) -> Unit = {},
    onSearchClick: () -> Unit,
    onOpenHub: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenSection: (Section) -> Unit,
    onRetrySection: (Section) -> Unit,
    onOpenItem: (SearchItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val listState = rememberLazyListState()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrollProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 340f).coerceIn(0f, 1f)
        }
    }
    val washAlpha = 1f - scrollProgress

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        if (washAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to heroWash.dominant.copy(alpha = 0.30f * washAlpha),
                            0.55f to heroWash.gradientTop.copy(alpha = 0.14f * washAlpha),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }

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
                    onViewHero = { h ->
                        onOpenItem(
                            SearchItem(
                                id = h.id,
                                media = h.media,
                                title = h.title,
                                subtitle = h.subtitle,
                                imageUrl = h.imageUrl,
                                sourceKey = h.sourceKey,
                            ),
                        )
                    },
                )
            }

            item(key = "search_pill") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp),
                ) {
                    HomeSearchPill(onClick = onSearchClick)
                }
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
                activeSections.forEach { section ->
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
                    } else {
                        val state = sectionStates[section.id] ?: HomeSectionState.Loading
                        if (state is HomeSectionState.Data && state.items.isEmpty()) return@forEach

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
                                        onItemClick = { item ->
                                            haptics?.play(HapticCue.TAP)
                                            onOpenItem(item)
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

        // Progressive top Haze blur + scrim on scroll
        if (scrollProgress > 0.01f && hazeState != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBar + 68.dp)
                    .zIndex(1f)
                    .graphicsLayer { alpha = scrollProgress }
                    .hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = ZenkaiTokens.Background,
                            tint = HazeTint(ZenkaiTokens.Background.copy(alpha = 0.45f)),
                            blurRadius = CollapsingTopBarDefaults.HazeProgressiveBlurRadius,
                        ),
                    ) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 1f,
                            endIntensity = 0f,
                        )
                    }
                    .background(
                        Brush.verticalGradient(
                            0f to ZenkaiTokens.Background.copy(alpha = 0.85f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }

        // Top bar: transparent Z mark (no circular border) on left, clean Hub button on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(2f)
                .statusBarsPadding()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.zenkai_mark),
                contentDescription = "Extensions",
                modifier = Modifier
                    .size(28.dp)
                    .clickable {
                        haptics?.play(HapticCue.TAP)
                        onOpenExtensions()
                    },
            )

            Box(
                modifier = Modifier
                    .size(ZenkaiTokens.RoundIconButtonSize)
                    .clip(CircleShape)
                    .background(ZenkaiTokens.OverlayFillButton)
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

@Composable
private fun HomeHeroCarousel(
    items: List<HomeHeroItem>,
    onHeroSettled: (HomeHeroItem?) -> Unit,
    onViewHero: (HomeHeroItem) -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    if (items.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .background(ZenkaiTokens.SurfaceVariant),
        )
        return
    }

    val pagerState = rememberPagerState(pageCount = { items.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(pagerState, items) {
        snapshotFlow { pagerState.settledPage }.collectLatest { page ->
            onHeroSettled(items.getOrNull(page))
        }
    }

    LaunchedEffect(items.size, isDragged, reduceMotion) {
        if (items.size > 1 && !isDragged && !reduceMotion) {
            while (true) {
                delay(6_000L)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(380.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items[page]
            val pageOffset = (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val absOff = abs(pageOffset).coerceIn(0f, 1f)
                        alpha = 1f - absOff * 0.35f
                        val scale = 1f - absOff * 0.05f
                        scaleX = scale
                        scaleY = scale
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
                                translationX = -pageOffset * 60f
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
                                0f to ZenkaiTokens.Background.copy(alpha = 0.55f),
                                0.42f to Color.Transparent,
                                0.76f to ZenkaiTokens.Background.copy(alpha = 0.78f),
                                1f to ZenkaiTokens.Background,
                            ),
                        ),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp),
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
                    PillButton(
                        text = "View",
                        onClick = { onViewHero(item) },
                        trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    )
                }
            }
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = ZenkaiTokens.ScreenSidePadding, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(items.size) { idx ->
                    val selected = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(width = if (selected) 16.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (selected) 0.92f else 0.30f)),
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
    onItemClick: (SearchItem) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
        horizontalArrangement = Arrangement.spacedBy(ZenkaiTokens.HomeCardSpacing),
    ) {
        items(items, key = { "${it.media.name}_${it.id}" }) { item ->
            Column(
                modifier = Modifier
                    .width(124.dp)
                    .press3D(maxTilt = 5f, pressedScale = 0.97f)
                    .clickable { onItemClick(item) },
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
            Box(
                modifier = Modifier
                    .size(width = 124.dp, height = ZenkaiTokens.GridThumbnailHeight)
                    .clip(RoundedCornerShape(ZenkaiTokens.HomeCardCornerRadius))
                    .background(Color.White.copy(alpha = alpha)),
            )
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
            onSearchClick = {},
            onOpenHub = {},
            onOpenExtensions = {},
            onOpenSection = {},
            onRetrySection = {},
            onOpenItem = {},
        )
    }
}
