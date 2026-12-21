package com.nyyrox.aniverse.ui2.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.library.WatchStatus
import com.nyyrox.aniverse.ui2.library.WatchlistStore
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.player.WatchHistoryItem
import com.nyyrox.aniverse.ui2.player.WatchHistoryStore
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalStatsBottomSheet(
    recentSearchCount: Int,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptics = LocalZenkaiHaptics.current
    val history by remember(ctx) { WatchHistoryStore.observe(ctx) }.collectAsState(initial = emptyList())
    val watchlist by remember(ctx) { WatchlistStore.observe(ctx) }.collectAsState(initial = emptyList())

    var selectedFilter by remember { mutableStateOf<Media?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val filteredHistory = remember(history, selectedFilter) {
        if (selectedFilter == null) history else history.filter { it.media == selectedFilter }
    }
    val filteredDistinct = remember(filteredHistory) {
        filteredHistory.distinctBy { "${it.mediaName}_${it.id}" }
    }

    val totalMs = remember(filteredHistory) { filteredHistory.sumOf { it.positionMs.coerceAtLeast(0L) } }
    val allTotalMs = remember(history) { history.sumOf { it.positionMs.coerceAtLeast(0L) }.coerceAtLeast(1L) }

    val animeMs = remember(history) { history.filter { it.media == Media.ANIME }.sumOf { it.positionMs.coerceAtLeast(0L) } }
    val movieMs = remember(history) { history.filter { it.media == Media.MOVIES }.sumOf { it.positionMs.coerceAtLeast(0L) } }
    val seriesMs = remember(history) { history.filter { it.media == Media.SERIES }.sumOf { it.positionMs.coerceAtLeast(0L) } }

    val animProgress = remember { Animatable(0f) }
    LaunchedEffect(selectedFilter, totalMs) {
        animProgress.snapTo(0f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        )
    }

    val p = animProgress.value
    val displayMs = (totalMs * p).toLong()
    val displayHours = displayMs / 3_600_000L
    val displayMins = (displayMs % 3_600_000L) / 60_000L

    val completedCount = remember(watchlist) { watchlist.count { it.status == WatchStatus.COMPLETED } }
    val watchingCount = remember(watchlist) { watchlist.count { it.status == WatchStatus.WATCHING } }

    val avgCompletion = remember(filteredDistinct) {
        if (filteredDistinct.isEmpty()) 0f
        else filteredDistinct.map { it.progressFraction.coerceIn(0f, 1f) }.average().toFloat()
    }
    val animatedRing by animateFloatAsState(
        targetValue = avgCompletion * p,
        animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
        label = "stats_ring",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF0A0A0C),
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
            )
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = ZenkaiTokens.ScreenSidePadding,
                end = ZenkaiTokens.ScreenSidePadding,
                top = 8.dp,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            item(key = "hdr") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Local stats",
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 24.sp,
                            letterSpacing = (-0.04).em,
                        )
                        Text(
                            text = "On-device watch time & activity",
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Segmented Filter Chips
            item(key = "filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ZenkaiChip("All", selected = selectedFilter == null, onClick = {
                        haptics?.play(HapticCue.TAP)
                        selectedFilter = null
                    })
                    listOf(Media.ANIME, Media.MOVIES, Media.SERIES).forEach { m ->
                        ZenkaiChip(m.label, selected = selectedFilter == m, onClick = {
                            haptics?.play(HapticCue.TAP)
                            selectedFilter = m
                        })
                    }
                }
            }

            // Hero Watch Time Card with animated monochrome arc
            item(key = "hero_card") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF141416))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedFilter?.let { "${it.label.uppercase()} WATCH TIME" } ?: "TOTAL WATCH TIME",
                            color = Color.White.copy(alpha = 0.56f),
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.08.em,
                        )
                        Spacer(Modifier.height(6.dp))
                        AnimatedContent(
                            targetState = if (displayHours > 0) "${displayHours}h ${displayMins}m" else "${displayMins}m",
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                            label = "hero_time",
                        ) { timeText ->
                            Text(
                                text = timeText,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 34.sp,
                                letterSpacing = (-0.04).em,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${filteredDistinct.size} titles · ${filteredHistory.size} sessions",
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        modifier = Modifier.size(74.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.size(74.dp)) {
                            val stroke = 6.dp.toPx()
                            drawArc(
                                color = Color.White.copy(alpha = 0.12f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = Color.White,
                                startAngle = -90f,
                                sweepAngle = (animatedRing * 360f).coerceIn(0f, 360f),
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(animatedRing * 100).toInt()}%",
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = "avg",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }

            // 3-Up KPI Grid
            item(key = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatKpiCard(
                        icon = Icons.Outlined.PlayCircleOutline,
                        value = "${filteredDistinct.size}",
                        label = "Titles",
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        icon = Icons.Outlined.BookmarkBorder,
                        value = "${watchlist.size}",
                        label = "Saved",
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        icon = Icons.Outlined.Search,
                        value = "$recentSearchCount",
                        label = "Searches",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Media Distribution Bar (visible in All mode when there is watch time)
            if (selectedFilter == null && history.isNotEmpty()) {
                val animeFrac = (animeMs.toFloat() / allTotalMs.toFloat()).coerceIn(0f, 1f)
                val movieFrac = (movieMs.toFloat() / allTotalMs.toFloat()).coerceIn(0f, 1f)
                val seriesFrac = (seriesMs.toFloat() / allTotalMs.toFloat()).coerceIn(0f, 1f)
                item(key = "dist_bar") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF141416))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Breakdown",
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                            Text(
                                text = "$watchingCount watching · $completedCount done",
                                color = ZenkaiTokens.TextSubtitle,
                                fontSize = 11.sp,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f)),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (animeFrac > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .weight((animeFrac * p).coerceAtLeast(0.001f))
                                        .height(8.dp)
                                        .background(Color.White),
                                )
                            }
                            if (movieFrac > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .weight((movieFrac * p).coerceAtLeast(0.001f))
                                        .height(8.dp)
                                        .background(Color.White.copy(alpha = 0.55f)),
                                )
                            }
                            if (seriesFrac > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .weight((seriesFrac * p).coerceAtLeast(0.001f))
                                        .height(8.dp)
                                        .background(Color.White.copy(alpha = 0.28f)),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DistLegend("Anime", "${(animeFrac * 100).toInt()}%", Color.White)
                            DistLegend("Movies", "${(movieFrac * 100).toInt()}%", Color.White.copy(alpha = 0.55f))
                            DistLegend("Series", "${(seriesFrac * 100).toInt()}%", Color.White.copy(alpha = 0.28f))
                        }
                    }
                }
            }

            // Activity Breakdown Header
            item(key = "activity_hdr") {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (filteredDistinct.isEmpty()) "Activity" else "Recent Activity (${filteredDistinct.size})",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }

            if (filteredDistinct.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF141416))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No watch activity yet",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Start watching anime, movies, or series to see stats here.",
                            color = ZenkaiTokens.TextSubtitle,
                            fontSize = 12.sp,
                        )
                    }
                }
            } else {
                items(filteredDistinct.take(25), key = { "${it.mediaName}_${it.id}" }) { entry ->
                    val itemKey = "${entry.mediaName}_${entry.id}"
                    StatHistoryRow(
                        item = entry,
                        expanded = expandedId == itemKey,
                        progressScale = p,
                        onClick = {
                            haptics?.play(HapticCue.TAP)
                            expandedId = if (expandedId == itemKey) null else itemKey
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF141416))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            color = Color.White,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 22.sp,
            letterSpacing = (-0.03).em,
        )
        Text(
            text = label,
            color = ZenkaiTokens.TextSubtitle,
            fontFamily = ZenkaiInterFontFamily,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun DistLegend(label: String, percent: String, swatch: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(swatch),
        )
        Text(
            text = "$label $percent",
            color = Color.White.copy(alpha = 0.78f),
            fontFamily = ZenkaiInterFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun StatHistoryRow(
    item: WatchHistoryItem,
    expanded: Boolean,
    progressScale: Float,
    onClick: () -> Unit,
) {
    val posMins = (item.positionMs / 60_000L).coerceAtLeast(0L)
    val durMins = (item.durationMs / 60_000L).coerceAtLeast(0L)
    val frac = item.progressFraction.coerceIn(0f, 1f)
    val epLabel = if (item.media == Media.MOVIES) "Movie" else "S${item.season} · E${item.episode}"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (expanded) Color(0xFF1C1C1F) else Color(0xFF141416))
            .border(
                width = 1.dp,
                color = if (expanded) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center,
            ) {
                if (!item.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(width = 44.dp, height = 58.dp),
                    )
                } else {
                    Icon(Icons.Outlined.Movie, contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (durMins > 0) "$epLabel · ${posMins}m / ${durMins}m" else "$epLabel · ${posMins}m watched",
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((frac * progressScale).coerceIn(0f, 1f))
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }
            Text(
                text = "${(frac * 100).toInt()}%",
                color = Color.White.copy(alpha = 0.8f),
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Type: ${item.media.label}",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                )
                Text(
                    text = if (durMins > posMins) "${durMins - posMins}m remaining" else "Finished",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                )
            }
        }
    }
}
