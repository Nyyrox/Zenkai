package com.zenkai.v2.ui.screens

import com.zenkai.v2.ui.theme.focusRing
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.zenkai.v2.R
import com.zenkai.v2.data.ContinueWatchingItem
import com.zenkai.v2.data.HomeUiState
import com.zenkai.v2.data.MediaCardItem
import com.zenkai.v2.data.MediaKind
import com.zenkai.v2.ui.theme.ZenkaiIcons
import kotlinx.coroutines.delay

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    filterKind: MediaKind?,
    continueWatching: List<ContinueWatchingItem> = emptyList(),
    onContinueClick: (ContinueWatchingItem) -> Unit = {},
    onItemClick: (MediaCardItem) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    sharedScope: SharedTransitionScope? = null,
    animatedScope: AnimatedVisibilityScope? = null
) {
    when {
        state.isLoading -> LoadingState(modifier)
        state.error -> ErrorRetryState(stringResource(R.string.error_network), onRetry, modifier)
        filterKind != null -> {
            val gridItems = when (filterKind) {
                MediaKind.ANIME -> (state.trendingAnime + state.popularAnime).distinctBy { it.id }
                MediaKind.MOVIE -> (state.trendingMovies + state.topMovies).distinctBy { it.id }
                MediaKind.SERIES -> (state.trendingSeries + state.topSeries).distinctBy { it.id }
            }
            val heroPool = state.heroItems.filter { it.kind == filterKind }.ifEmpty { gridItems.take(4) }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 132.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = modifier.fillMaxSize()
            ) {
                if (heroPool.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "cat_hero") {
                        HeroBannerCarousel(
                            items = heroPool,
                            onItemClick = onItemClick
                        )
                    }
                }
                items(gridItems, key = { "${it.kind}_${it.id}" }) { item ->
                    Box(Modifier.padding(horizontal = 6.dp)) {
                        PosterCard(
                            item = item,
                            onClick = { onItemClick(item) },
                            sharedScope = sharedScope,
                            animatedScope = animatedScope
                        )
                    }
                }
            }
        }
        else -> {
            val heroes = state.heroItems.ifEmpty {
                listOfNotNull(
                    state.trendingMovies.firstOrNull(),
                    state.trendingSeries.firstOrNull(),
                    state.trendingAnime.firstOrNull()
                )
            }
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                if (heroes.isNotEmpty()) {
                    item(key = "hero") {
                        HeroBannerCarousel(items = heroes, onItemClick = onItemClick)
                    }
                }
                if (continueWatching.isNotEmpty()) {
                    item(key = "continue_watching") {
                        ContinueWatchingRail(items = continueWatching, onClick = onContinueClick)
                    }
                }
                item(key = "trending_anime") {
                    MediaRail(stringResource(R.string.section_trending_anime), state.trendingAnime, onItemClick, sharedScope, animatedScope)
                }
                item(key = "trending_movies") {
                    MediaRail(stringResource(R.string.section_trending_movies), state.trendingMovies, onItemClick, sharedScope, animatedScope)
                }
                item(key = "trending_series") {
                    MediaRail(stringResource(R.string.section_trending_series), state.trendingSeries, onItemClick, sharedScope, animatedScope)
                }
                item(key = "popular_anime") {
                    MediaRail(stringResource(R.string.section_popular_anime), state.popularAnime, onItemClick, sharedScope, animatedScope)
                }
                item(key = "top_movies") {
                    MediaRail(stringResource(R.string.section_top_movies), state.topMovies, onItemClick, sharedScope, animatedScope)
                }
                item(key = "top_series") {
                    MediaRail(stringResource(R.string.section_top_series), state.topSeries, onItemClick, sharedScope, animatedScope)
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingRail(
    items: List<ContinueWatchingItem>,
    onClick: (ContinueWatchingItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.section_continue_watching),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { "${it.card.kind}_${it.card.id}" }) { cw ->
                val progress = if (cw.durationMs > 0L) {
                    (cw.positionMs.toFloat() / cw.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .clickable { onClick(cw) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        AsyncImage(
                            model = cw.card.backdropUrl.ifBlank { cw.card.posterUrl },
                            contentDescription = cw.card.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(ZenkaiIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        if (progress > 0f) {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(3.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = cw.card.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = when (cw.card.kind) {
                            MediaKind.SERIES -> "S${cw.season} · Ep ${cw.episode}"
                            MediaKind.ANIME -> "Ep ${cw.episode}"
                            MediaKind.MOVIE -> "Resume"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeroBannerCarousel(
    items: List<MediaCardItem>,
    onItemClick: (MediaCardItem) -> Unit
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { items.size })

    // Restarts after every swipe, and waits while a finger is on the pager
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(items.size, dragged, pagerState.settledPage) {
        if (items.size <= 1 || dragged) return@LaunchedEffect
        delay(6000)
        pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
    }
    val heroHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).dp.coerceIn(260.dp, 500.dp)

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
        ) { page ->
            val item = items[page]
            HeroSpotlightSlide(item = item, onClick = { onItemClick(item) })
        }

        if (items.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { idx ->
                    val selected = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(5.dp)
                            .width(if (selected) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.onBackground
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSpotlightSlide(
    item: MediaCardItem,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = item.backdropUrl.ifBlank { item.posterUrl },
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Dark cinematic scrim so white logo/text are always legible in Light and Dark modes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.5f to Color.Black.copy(alpha = 0.3f),
                        1.0f to Color.Black.copy(alpha = 0.92f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // TMDB Logo PNG when available, otherwise clean display title
            if (item.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = item.logoUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(64.dp)
                )
            } else {
                Text(
                    text = item.title,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Metadata row
            val meta = listOfNotNull(
                when (item.kind) {
                    MediaKind.ANIME -> "ANIME"
                    MediaKind.MOVIE -> "MOVIE"
                    MediaKind.SERIES -> "SERIES"
                },
                item.year.takeIf { it.isNotBlank() },
                item.rating?.let { String.format("%.1f ★", it) },
                item.episodeCount?.let { "${it} ep" }
            ).joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (item.overview.isNotBlank()) {
                Text(
                    text = item.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground).height(44.dp)
                ) {
                    Icon(ZenkaiIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_watch_now),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onClick,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground).height(44.dp)
                ) {
                    Icon(ZenkaiIcons.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_details),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
