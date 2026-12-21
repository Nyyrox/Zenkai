package com.nyyrox.aniverse.ui2.search

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.components.CollapsingSearchTopBar
import com.nyyrox.aniverse.ui2.components.CollapsingTopBarDefaults
import com.nyyrox.aniverse.ui2.components.SearchAvatar
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.components.rememberCollapseProgress
import com.nyyrox.aniverse.ui2.components.searchTopBarHeight
import com.nyyrox.aniverse.ui2.home.HomeConfig
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private const val PAGE_SIZE = 20
private const val ALL_CAROUSEL_LIMIT = 10

@Composable
fun UnifiedSearchRoute(
    viewModel: UnifiedSearchViewModel,
    homeConfig: HomeConfig,
    trendingItems: List<SearchItem> = emptyList(),
    focusRequestToken: Int = 0,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    scopedMedia: Media? = null,
    onOpenResult: (SearchItem) -> Unit = ::navigate,
    onAvatarClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val query by viewModel.query.collectAsState()
    val selectedChip by viewModel.selectedChip.collectAsState()
    val recentQueries by viewModel.recentQueries.collectAsState()
    val sourceStates by viewModel.sourceStates.collectAsState()

    LaunchedEffect(scopedMedia) {
        if (scopedMedia != null && selectedChip != scopedMedia) {
            viewModel.selectChip(scopedMedia)
        }
    }

    val effectiveChip = scopedMedia ?: selectedChip
    val scopedTrending = remember(trendingItems, scopedMedia) {
        if (scopedMedia != null) trendingItems.filter { it.media == scopedMedia } else trendingItems
    }

    val orderedMedia = remember(homeConfig.media, scopedMedia) {
        if (scopedMedia != null) listOf(scopedMedia)
        else {
            val allowed = listOf(Media.ANIME, Media.MOVIES, Media.SERIES)
            homeConfig.media.filter { it in allowed } + allowed.filter { it !in homeConfig.media }
        }
    }

    UnifiedSearchContent(
        query = query,
        selectedChip = effectiveChip,
        orderedMedia = orderedMedia,
        recentQueries = recentQueries,
        trendingItems = scopedTrending,
        sourceStates = sourceStates,
        focusRequestToken = focusRequestToken,
        hasMiniPlayer = hasMiniPlayer,
        hazeState = hazeState,
        scopedMedia = scopedMedia,
        onQueryChange = viewModel::onQueryChange,
        onClearQuery = viewModel::clearQuery,
        onSelectChip = { if (scopedMedia == null) viewModel.selectChip(it) },
        onRecentClick = viewModel::onRecentClicked,
        onClearRecent = viewModel::clearRecent,
        onRetrySource = viewModel::retrySource,
        onResultClick = { item ->
            viewModel.onResultOpened(item)
            onOpenResult(item)
        },
        onAvatarClick = onAvatarClick,
        modifier = modifier,
    )
}

@Composable
fun UnifiedSearchContent(
    query: String,
    selectedChip: Media?,
    orderedMedia: List<Media>,
    recentQueries: List<String>,
    trendingItems: List<SearchItem>,
    sourceStates: Map<Media, SourceState>,
    focusRequestToken: Int = 0,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    scopedMedia: Media? = null,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSelectChip: (Media?) -> Unit,
    onRecentClick: (String) -> Unit,
    onClearRecent: () -> Unit,
    onRetrySource: (Media) -> Unit,
    onResultClick: (SearchItem) -> Unit,
    onAvatarClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var visiblePageCount by remember(query, selectedChip) { mutableIntStateOf(PAGE_SIZE) }

    LaunchedEffect(focusRequestToken) {
        if (focusRequestToken > 0) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            keyboard?.hide()
        }
    }

    val trimmed = query.trim()
    val hasActiveQuery = trimmed.length >= UnifiedSearchRepository.MIN_QUERY_LENGTH
    val collapseProgress = rememberCollapseProgress(listState)
    val topSpacerHeight = searchTopBarHeight(extra = 62.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .let { if (hazeState != null) it.hazeSource(hazeState) else it },
            contentPadding = PaddingValues(
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
            ),
        ) {
            item(key = "top_spacer") {
                Spacer(Modifier.height(topSpacerHeight))
            }

        if (!hasActiveQuery) {
            if (recentQueries.isEmpty() && trendingItems.isEmpty()) {
                item(key = "empty_initial") {
                    MutedCenteredMessage(
                        text = "Search anime, manga, movies, series, novels, and music",
                    )
                }
            } else {
                if (recentQueries.isNotEmpty()) {
                    item(key = "recent_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recent",
                                color = ZenkaiTokens.TextSectionLabel,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = (-0.03).em,
                            )
                            Text(
                                text = "Clear",
                                color = ZenkaiTokens.TextIconMuted,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        onClearRecent()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    items(recentQueries.take(SearchPrefsStore.MAX_RECENT), key = { "recent_$it" }) { q ->
                        RecentQueryRow(
                            query = q,
                            onClick = {
                                haptics?.play(HapticCue.TAP)
                                onRecentClick(q)
                            },
                        )
                    }
                    item(key = "recent_spacer") {
                        Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                    }
                }

                if (trendingItems.isNotEmpty()) {
                    item(key = "trending_header") {
                        SectionHeaderRow(
                            title = "Trending",
                            onClick = null,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    item(key = "trending_carousel") {
                        SearchCoverCarousel(
                            items = trendingItems.take(ALL_CAROUSEL_LIMIT),
                            onItemClick = { item ->
                                haptics?.play(HapticCue.TAP)
                                onResultClick(item)
                            },
                        )
                    }
                }
            }
        } else if (selectedChip == null) {
            // Chip = All: parallel per-source sections, HomeConfig.media first
            val allResolvedEmpty = orderedMedia.all { media ->
                val state = sourceStates[media]
                state is SourceState.Data && state.items.isEmpty()
            }
            if (allResolvedEmpty && sourceStates.isNotEmpty()) {
                item(key = "all_no_results") {
                    MutedCenteredMessage(text = "No results for \"$trimmed\"")
                }
            } else {
                orderedMedia.forEach { media ->
                    val state = sourceStates[media] ?: SourceState.Loading
                    if (state is SourceState.Data && state.items.isEmpty()) return@forEach

                    item(key = "sec_hdr_${media.name}") {
                        SectionHeaderRow(
                            title = media.label,
                            onClick = {
                                haptics?.play(HapticCue.TAP)
                                onSelectChip(media)
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    when (state) {
                        SourceState.Loading -> {
                            item(key = "sec_load_${media.name}") {
                                ShimmerCarouselRow()
                                Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                            }
                        }
                        SourceState.Error -> {
                            item(key = "sec_err_${media.name}") {
                                MutedCenteredMessage(
                                    text = "Couldn't load ${media.label}. Retry",
                                    onClick = {
                                        haptics?.play(HapticCue.TAP)
                                        onRetrySource(media)
                                    },
                                )
                                Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                            }
                        }
                        is SourceState.Data -> {
                            item(key = "sec_data_${media.name}") {
                                SearchCoverCarousel(
                                    items = state.items.take(ALL_CAROUSEL_LIMIT),
                                    onItemClick = { item ->
                                        haptics?.play(HapticCue.TAP)
                                        onResultClick(item)
                                    },
                                )
                                Spacer(Modifier.height(ZenkaiTokens.SectionGap))
                            }
                        }
                    }
                }
            }
        } else {
            // Chip = single Media: vertical 64dp rows, paged 20 per page
            val state = sourceStates[selectedChip] ?: SourceState.Loading
            when (state) {
                SourceState.Loading -> {
                    items(6, key = { "shimmer_row_$it" }) {
                        ShimmerListRow()
                    }
                }
                SourceState.Error -> {
                    item(key = "single_error") {
                        MutedCenteredMessage(
                            text = "Couldn't load ${selectedChip.label}. Retry",
                            onClick = {
                                haptics?.play(HapticCue.TAP)
                                onRetrySource(selectedChip)
                            },
                        )
                    }
                }
                is SourceState.Data -> {
                    if (state.items.isEmpty()) {
                        item(key = "single_empty") {
                            MutedCenteredMessage(text = "No results for \"$trimmed\"")
                        }
                    } else {
                        val paged = state.items.take(visiblePageCount)
                        items(paged, key = { "${it.media.name}_${it.id}" }) { item ->
                            SearchResultRow(
                                item = item,
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    onResultClick(item)
                                },
                            )
                        }
                        if (paged.size < state.items.size) {
                            item(key = "load_more") {
                                LaunchedEffect(paged.size) {
                                    visiblePageCount += PAGE_SIZE
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        CollapsingSearchTopBar(
            hazeState = hazeState,
            progressProvider = { collapseProgress.value },
            title = if (scopedMedia != null) "Search ${scopedMedia.label}" else "Search",
            titleBlockHeight = CollapsingTopBarDefaults.TitleBlockHeight,
            trailing = {
                SearchAvatar(
                    imageUrl = null,
                    onClick = onAvatarClick,
                )
            },
            below = {
                Box(modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding)) {
                    SearchChipsContainer(
                        orderedMedia = orderedMedia,
                        selectedChip = selectedChip,
                        showAllChip = scopedMedia == null,
                        onSelect = onSelectChip,
                    )
                }
            },
        ) {
            SearchInputField(
                query = query,
                focusRequester = focusRequester,
                onQueryChange = onQueryChange,
                onClear = onClearQuery,
                onSearchAction = { keyboard?.hide() },
            )
        }
    }
}

@Composable
private fun SearchInputField(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearchAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ZenkaiTokens.SearchBarHeight)
            .clip(RoundedCornerShape(50))
            .background(ZenkaiTokens.SurfaceVariant)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = ZenkaiTokens.TextTertiary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Search anime, manga, movies, music...",
                    color = ZenkaiTokens.TextTertiary,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    letterSpacing = (-0.03).em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(Color.White),
                textStyle = TextStyle(
                    color = ZenkaiTokens.TextPrimaryCard,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    letterSpacing = (-0.03).em,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchChipsContainer(
    orderedMedia: List<Media>,
    selectedChip: Media?,
    showAllChip: Boolean = true,
    onSelect: (Media?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ZenkaiTokens.OverlayFillSubtle)
            .horizontalScroll(rememberScrollState())
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showAllChip) {
            ZenkaiChip(
                label = "All",
                selected = selectedChip == null,
                onClick = { onSelect(null) },
            )
        }
        orderedMedia.forEach { media ->
            ZenkaiChip(
                label = media.label,
                selected = selectedChip == media,
                onClick = { onSelect(media) },
            )
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
            .let { base ->
                if (onClick != null) {
                    base
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick)
                        .padding(vertical = 4.dp)
                } else {
                    base.padding(vertical = 4.dp)
                }
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = ZenkaiTokens.TextSectionLabel,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            letterSpacing = (-0.04).em,
        )
        if (onClick != null) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "See all $title",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SearchCoverCarousel(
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
                    .width(120.dp)
                    .clickable { onItemClick(item) },
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 120.dp, height = ZenkaiTokens.GridThumbnailHeight)
                        .clip(RoundedCornerShape(ZenkaiTokens.GridThumbnailCornerRadius))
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
private fun SearchResultRow(
    item: SearchItem,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
            .height(ZenkaiTokens.ListItemHeight)
            .clip(RoundedCornerShape(ZenkaiTokens.HomeRowCornerRadius))
            .background(if (pressed) ZenkaiTokens.PressHighlight else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ZenkaiTokens.ListThumbnailSize)
                .clip(RoundedCornerShape(ZenkaiTokens.ThumbnailCornerRadius))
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
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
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

@Composable
private fun RecentQueryRow(
    query: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
            .height(48.dp)
            .clip(RoundedCornerShape(ZenkaiTokens.HomeRowCornerRadius))
            .background(if (pressed) ZenkaiTokens.PressHighlight else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = query,
            color = ZenkaiTokens.TextPrimaryCard,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            letterSpacing = (-0.03).em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MutedCenteredMessage(
    text: String,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 28.dp)
            .let { base ->
                if (onClick != null) base.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick) else base
            }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = ZenkaiTokens.TextIconMuted,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            letterSpacing = (-0.02).em,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun rememberShimmerAlpha(): Float {
    if (LocalReduceMotion.current) return 0.10f
    val transition = rememberInfiniteTransition(label = "search_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer_alpha",
    )
    return alpha
}

@Composable
private fun ShimmerCarouselRow() {
    val alpha = rememberShimmerAlpha()
    LazyRow(
        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
        horizontalArrangement = Arrangement.spacedBy(ZenkaiTokens.HomeCardSpacing),
    ) {
        items(4) {
            Box(
                modifier = Modifier
                    .size(width = 120.dp, height = ZenkaiTokens.GridThumbnailHeight)
                    .clip(RoundedCornerShape(ZenkaiTokens.GridThumbnailCornerRadius))
                    .background(Color.White.copy(alpha = alpha)),
            )
        }
    }
}

@Composable
private fun ShimmerListRow() {
    val alpha = rememberShimmerAlpha()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
            .height(ZenkaiTokens.ListItemHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ZenkaiTokens.ListThumbnailSize)
                .clip(RoundedCornerShape(ZenkaiTokens.ThumbnailCornerRadius))
                .background(Color.White.copy(alpha = alpha)),
        )
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(width = 160.dp, height = 14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = alpha)),
            )
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = alpha * 0.8f)),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SearchScreenEmptyPreview() {
    ZenkaiTheme {
        UnifiedSearchContent(
            query = "",
            selectedChip = null,
            orderedMedia = Media.entries,
            recentQueries = listOf("Solo Leveling", "Frieren", "Interstellar"),
            trendingItems = listOf(
                SearchItem("1", Media.ANIME, "Frieren", "TV · 2023 · 28 ep", null),
                SearchItem("2", Media.MOVIES, "Interstellar", "Movie · 2014 · 8.4", null),
            ),
            sourceStates = emptyMap(),
            onQueryChange = {},
            onClearQuery = {},
            onSelectChip = {},
            onRecentClick = {},
            onClearRecent = {},
            onRetrySource = {},
            onResultClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SearchScreenResultsPreview() {
    ZenkaiTheme {
        UnifiedSearchContent(
            query = "solo",
            selectedChip = null,
            orderedMedia = Media.entries,
            recentQueries = emptyList(),
            trendingItems = emptyList(),
            sourceStates = mapOf(
                Media.ANIME to SourceState.Data(
                    listOf(
                        SearchItem("1", Media.ANIME, "Solo Leveling", "TV · 2024 · 12 ep", null),
                        SearchItem("2", Media.ANIME, "Solo Leveling S2", "TV · 2025 · 13 ep", null),
                    ),
                ),
                Media.MANGA to SourceState.Loading,
                Media.MOVIES to SourceState.Error,
                Media.SERIES to SourceState.Data(emptyList()),
                Media.NOVELS to SourceState.Data(emptyList()),
                Media.MUSIC to SourceState.Data(emptyList()),
            ),
            onQueryChange = {},
            onClearQuery = {},
            onSelectChip = {},
            onRecentClick = {},
            onClearRecent = {},
            onRetrySource = {},
            onResultClick = {},
        )
    }
}
