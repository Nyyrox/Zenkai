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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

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
    val hero by feedViewModel.hero.collectAsState()
    val heroWash by feedViewModel.heroWash.collectAsState()

    LaunchedEffect(activeSections) {
        feedViewModel.ensureLoaded(activeSections)
    }

    HomeContent(
        hero = hero,
        heroWash = heroWash,
        activeSections = activeSections,
        sectionStates = sectionStates,
        hasMiniPlayer = hasMiniPlayer,
        hasUnreadHub = hasUnreadHub,
        hazeState = hazeState,
        onSearchClick = onSearchClick,
        onOpenHub = onOpenHub,
        onOpenExtensions = onOpenExtensions,
        onOpenSection = onOpenSection,
        onRetrySection = feedViewModel::retrySection,
        onOpenItem = onOpenItem,
        modifier = modifier,
    )
}

@Composable
fun HomeContent(
    hero: HomeHeroItem?,
    heroWash: HeroWashColors,
    activeSections: List<Section>,
    sectionStates: Map<String, HomeSectionState>,
    hasMiniPlayer: Boolean = false,
    hasUnreadHub: Boolean = false,
    hazeState: HazeState? = null,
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
    val washAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 0f
            else (1f - listState.firstVisibleItemScrollOffset / 500f).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        // Cover-derived top color wash fading on scroll
        if (washAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to heroWash.dominant.copy(alpha = 0.28f * washAlpha),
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
                HomeHeroHeader(
                    hero = hero,
                    hasUnreadHub = hasUnreadHub,
                    onOpenHub = onOpenHub,
                    onOpenExtensions = onOpenExtensions,
                    onViewHero = {
                        hero?.let { h ->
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
                        }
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
                    if (section.kind == SectionKind.CONTINUE || section.kind == SectionKind.HUB) {
                        item(key = "hdr_${section.id}") {
                            HomeSectionHeader(
                                title = section.displayTitle(),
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
                                    "Watch or read something to resume here"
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
                                title = section.displayTitle(),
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
                                        text = "Couldn't load ${section.displayTitle()}. Retry",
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
    }
}

@Composable
private fun HomeHeroHeader(
    hero: HomeHeroItem?,
    hasUnreadHub: Boolean,
    onOpenHub: () -> Unit,
    onOpenExtensions: () -> Unit,
    onViewHero: () -> Unit,
) {
    val haptics = LocalZenkaiHaptics.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp),
    ) {
        if (!hero?.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = hero?.imageUrl,
                contentDescription = hero?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ZenkaiTokens.SurfaceVariant),
            )
        }

        // Fade to pure black at bottom and soften top behind status bar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ZenkaiTokens.Background.copy(alpha = 0.55f),
                        0.45f to Color.Transparent,
                        0.75f to ZenkaiTokens.Background.copy(alpha = 0.72f),
                        1f to ZenkaiTokens.Background,
                    ),
                ),
        )

        // Top bar: left Logo (opens Extensions quick-panel), right Hub button (white dot)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(ZenkaiTokens.RoundIconButtonSize)
                    .clip(CircleShape)
                    .background(ZenkaiTokens.OverlayFillButton)
                    .clickable {
                        haptics?.play(HapticCue.TAP)
                        onOpenExtensions()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.zenkai_logo),
                    contentDescription = "Zenkai",
                    modifier = Modifier.size(22.dp),
                )
            }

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

        // Bottom-left hero metadata + View pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
        ) {
            Text(
                text = hero?.subtitle ?: "Trending across Zenkai",
                color = ZenkaiTokens.TextSubtitle,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = hero?.title ?: "Zenkai 2.0",
                color = Color.White,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = (-0.05).em,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hero != null) {
                Spacer(Modifier.height(12.dp))
                PillButton(
                    text = "View",
                    onClick = onViewHero,
                    trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                )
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
                    .clip(RoundedCornerShape(ZenkaiTokens.HomeCardCornerRadius))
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
            hero = HomeHeroItem(
                id = "1",
                media = Media.ANIME,
                title = "Frieren: Beyond Journey's End",
                subtitle = "Anime · 2023 · 28 ep",
                imageUrl = null,
                sourceKey = "anilist",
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
