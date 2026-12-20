package com.nyyrox.aniverse.ui2.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.components.CollapsingTopBarDefaults
import com.nyyrox.aniverse.ui2.components.PillButton
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.library.WatchStatus
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

@Composable
fun MediaDetailScreen(
    state: MediaDetailUiState,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    onBack: () -> Unit,
    onSelectSeason: (Int) -> Unit = {},
    onPrimaryAction: (MediaDetailUiState) -> Unit = {},
    onSelectUnit: (MediaDetailUiState, DetailUnit) -> Unit = { st, _ -> onPrimaryAction(st) },
    onSelectRelated: (SearchItem) -> Unit = {},
    onSelectCast: (SearchItem) -> Unit = {},
    currentWatchStatus: WatchStatus? = null,
    onSetWatchStatus: (WatchStatus?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val listState = rememberLazyListState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var activeVideo by remember { mutableStateOf<DetailVideo?>(null) }
    var showWatchlistSheet by remember { mutableStateOf(false) }
    var selectedChunk by remember(state.item.id, state.selectedSeason, state.units.size) { mutableIntStateOf(0) }
    var isGridView by remember { mutableStateOf(false) }

    val scrollProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 280f).coerceIn(0f, 1f)
        }
    }
    val washAlpha = 1f - scrollProgress

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        val ambientImg = state.posterUrl ?: state.backdropUrl
        if (!ambientImg.isNullOrBlank()) {
            AsyncImage(
                model = ambientImg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.18f)
                    .blur(40.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to state.washDominant.copy(alpha = 0.36f * washAlpha.coerceAtLeast(0.45f)),
                        0.45f to state.washTop.copy(alpha = 0.28f),
                        0.85f to ZenkaiTokens.Background.copy(alpha = 0.92f),
                        1f to ZenkaiTokens.Background,
                    ),
                ),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .let { if (hazeState != null) it.hazeSource(hazeState) else it },
            contentPadding = PaddingValues(
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 24.dp,
            ),
        ) {
            item(key = "detail_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp + statusBarTop),
                ) {
                    val heroImg = state.backdropUrl ?: state.posterUrl
                    if (!heroImg.isNullOrBlank()) {
                        AsyncImage(
                            model = heroImg,
                            contentDescription = state.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            0.20f to Color.Black,
                                            0.62f to Color.Black,
                                            1f to Color.Transparent,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                },
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(ZenkaiTokens.SurfaceVariant))
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp),
                    ) {
                        if (!state.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = state.logoUrl,
                                contentDescription = state.title,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .heightIn(max = 72.dp),
                            )
                        } else {
                            Text(
                                text = state.title,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp,
                                letterSpacing = (-0.05).em,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.metaLine,
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        if (!state.tagline.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = state.tagline,
                                color = ZenkaiTokens.TextPrimaryCard,
                                fontFamily = ZenkaiInterFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            PillButton(
                                text = when (state.item.media) {
                                    Media.MANGA, Media.NOVELS -> "Read"
                                    Media.MUSIC -> "Play"
                                    else -> "Watch"
                                },
                                onClick = { onPrimaryAction(state) },
                                trailingIcon = Icons.Rounded.PlayArrow,
                            )
                            PillButton(
                                text = currentWatchStatus?.label ?: "Add to List",
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    showWatchlistSheet = true
                                },
                                trailingIcon = if (currentWatchStatus != null) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            )
                        }
                    }
                }
            }

            if (state.isLoading) {
                item(key = "detail_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            if (state.genres.isNotEmpty()) {
                item(key = "detail_genres") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.genres.forEach { g ->
                            ZenkaiChip(label = g, selected = false, onClick = {})
                        }
                    }
                }
            }

            if (state.synopsis.isNotBlank()) {
                item(key = "detail_synopsis") {
                    var expanded by remember(state.item.id) { mutableStateOf(false) }
                    var canExpand by remember(state.item.id) { mutableStateOf(false) }
                    SettingsGroupLabel("Overview")
                    Text(
                        text = state.synopsis,
                        color = ZenkaiTokens.TextPrimaryCard,
                        fontFamily = ZenkaiInterFontFamily,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { res ->
                            if (!expanded && res.hasVisualOverflow) {
                                canExpand = true
                            }
                        },
                        modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                    )
                    if (canExpand || expanded) {
                        Text(
                            text = if (expanded) "Show less" else "Show more",
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    expanded = !expanded
                                }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (state.videos.isNotEmpty()) {
                item(key = "detail_videos_hdr") {
                    SettingsGroupLabel("Trailers & Videos")
                }
                item(key = "detail_videos_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.videos, key = { it.key }) { video ->
                            Column(
                                modifier = Modifier
                                    .width(196.dp)
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        activeVideo = video
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 196.dp, height = 110.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ZenkaiTokens.SurfaceVariant),
                                ) {
                                    AsyncImage(
                                        model = "https://img.youtube.com/vi/${video.key}/hqdefault.jpg",
                                        contentDescription = video.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = video.name,
                                    color = ZenkaiTokens.TextPrimaryCard,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = video.type,
                                    color = ZenkaiTokens.TextSubtitle,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }

            if (state.seasons.size > 1) {
                item(key = "detail_seasons") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.seasons.forEach { season ->
                            ZenkaiChip(
                                label = season.name,
                                selected = season.seasonNumber == state.selectedSeason,
                                onClick = { onSelectSeason(season.seasonNumber) },
                            )
                        }
                    }
                }
            }

            if (state.units.isNotEmpty()) {
                val chunkSize = 25
                val totalChunks = ((state.units.size - 1) / chunkSize) + 1
                val safeChunk = selectedChunk.coerceIn(0, (totalChunks - 1).coerceAtLeast(0))
                val visibleUnits = if (state.units.size > chunkSize) {
                    val start = safeChunk * chunkSize
                    val end = minOf(start + chunkSize, state.units.size)
                    state.units.subList(start, end)
                } else {
                    state.units
                }

                item(key = "detail_units_hdr") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SettingsGroupLabel("${state.unitsLabel} (${state.units.size})")
                        }
                        if (state.units.size > 12) {
                            ZenkaiChip(
                                label = if (isGridView) "List" else "Grid",
                                selected = isGridView,
                                onClick = { isGridView = !isGridView },
                            )
                        }
                    }
                }

                if (state.units.size > chunkSize) {
                    item(key = "detail_units_chunks") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            repeat(totalChunks) { idx ->
                                val startNum = idx * chunkSize + 1
                                val endNum = minOf((idx + 1) * chunkSize, state.units.size)
                                ZenkaiChip(
                                    label = "$startNum–$endNum",
                                    selected = idx == safeChunk,
                                    onClick = { selectedChunk = idx },
                                )
                            }
                        }
                    }
                }

                if (isGridView) {
                    val gridRows = visibleUnits.chunked(3)
                    items(gridRows.size, key = { "grid_${safeChunk}_$it" }) { rowIdx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            gridRows[rowIdx].forEach { u ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ZenkaiTokens.SettingsBubbleColor)
                                        .clickable {
                                            haptics?.play(HapticCue.TAP)
                                            onSelectUnit(state, u)
                                        }
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = u.title,
                                        color = Color.White,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            repeat(3 - gridRows[rowIdx].size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(visibleUnits, key = { it.id }) { u ->
                        if (!u.thumbnailUrl.isNullOrBlank()) {
                            EpisodeThumbnailRow(
                                unit = u,
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    onSelectUnit(state, u)
                                },
                            )
                        } else {
                            SettingsRow(
                                title = u.title,
                                subtitle = u.subtitle,
                                showChevron = true,
                                onClick = { onSelectUnit(state, u) },
                            )
                        }
                    }
                }
            }

            if (state.cast.isNotEmpty()) {
                item(key = "detail_cast_hdr") {
                    Spacer(Modifier.height(10.dp))
                    SettingsGroupLabel(state.castLabel)
                }
                item(key = "detail_cast_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.cast, key = { "${it.id}_${it.title}" }) { c ->
                            Column(
                                modifier = Modifier
                                    .width(88.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        onSelectCast(c)
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(ZenkaiTokens.SurfaceVariant),
                                ) {
                                    if (!c.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = c.imageUrl,
                                            contentDescription = c.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = c.title,
                                    color = ZenkaiTokens.TextPrimaryCard,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (state.related.isNotEmpty()) {
                item(key = "detail_rel_hdr") {
                    Spacer(Modifier.height(12.dp))
                    SettingsGroupLabel("More like this")
                }
                item(key = "detail_rel_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.spacedBy(ZenkaiTokens.HomeCardSpacing),
                    ) {
                        items(state.related, key = { "${it.media.name}_${it.id}" }) { rel ->
                            Column(
                                modifier = Modifier
                                    .width(120.dp)
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        onSelectRelated(rel)
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 120.dp, height = ZenkaiTokens.GridThumbnailHeight)
                                        .clip(RoundedCornerShape(ZenkaiTokens.HomeCardCornerRadius))
                                        .background(ZenkaiTokens.SurfaceVariant),
                                ) {
                                    if (!rel.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = rel.imageUrl,
                                            contentDescription = rel.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = rel.title,
                                    color = ZenkaiTokens.TextPrimaryCard,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Details-specific compact blur: DstIn alpha mask forces 0% before the bottom pixel (zero line)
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

        // Top-left frosted back button
        Box(
            modifier = Modifier
                .zIndex(2f)
                .statusBarsPadding()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp)
                .size(ZenkaiTokens.RoundIconButtonSize)
                .clip(CircleShape)
                .background(ZenkaiTokens.OverlayFillButton)
                .clickable {
                    haptics?.play(HapticCue.TAP)
                    onBack()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    if (showWatchlistSheet) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable { showWatchlistSheet = false },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF141414))
                    .clickable(enabled = false) {}
                    .padding(18.dp),
            ) {
                Text("Add to Library", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(12.dp))
                WatchStatus.entries.forEach { st ->
                    val selected = currentWatchStatus == st
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                onSetWatchStatus(st)
                                showWatchlistSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(st.label, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        if (selected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                if (currentWatchStatus != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                onSetWatchStatus(null)
                                showWatchlistSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text("Remove from Library", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    activeVideo?.let { video ->
        YouTubePlayerDialog(
            video = video,
            onDismiss = { activeVideo = null },
        )
    }
}

@Composable
private fun EpisodeThumbnailRow(
    unit: DetailUnit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 128.dp, height = 72.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ZenkaiTokens.SurfaceVariant),
        ) {
            AsyncImage(
                model = unit.thumbnailUrl,
                contentDescription = unit.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = unit.title,
                color = ZenkaiTokens.TextPrimaryCard,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                letterSpacing = (-0.03).em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!unit.subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = unit.subtitle,
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MediaDetailScreenPreview() {
    ZenkaiTheme {
        MediaDetailScreen(
            state = MediaDetailUiState(
                item = SearchItem("1", Media.ANIME, "Frieren", "Series · 2023 · 28 ep", null),
                isLoading = false,
                title = "Frieren: Beyond Journey's End",
                metaLine = "Series · 2023 · Finished · ★ 9.1",
                synopsis = "After a ten-year quest to defeat the Demon King, Frieren embarks on a quiet journey to understand humanity.",
                genres = listOf("Adventure", "Drama", "Fantasy"),
                videos = listOf(DetailVideo("abc", "Official Trailer", "Trailer")),
                units = listOf(
                    DetailUnit("1", "1. The Journey's End", "The party returns after ten years."),
                    DetailUnit("2", "2. It Didn't Have to Be Magic", "Frieren visits Heiter."),
                ),
            ),
            onBack = {},
        )
    }
}
