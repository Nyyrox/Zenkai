package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.LayoutInflater
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.MainActivity
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory
import com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor
import com.nyyrox.aniverse.data.movie.CricketRepository
import com.nyyrox.aniverse.data.movie.CricketRepository.CricketMatchDetail
import com.nyyrox.aniverse.data.movie.CricketRepository.CricketMatchSummary
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxLiveMatch
import com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxLiveSource
import com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxLiveTeam
import com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxSportHighlight
import com.nyyrox.aniverse.data.movie.CricfyRepository
import com.nyyrox.aniverse.data.movie.CricfyRepository.CricfyChannel
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private object LiveTokens {
    val Bg = Color(0xFF070709)
    val Card = Color(0xFF111216)
    val Chip = Color(0xFF181A20)
    val Border = Color(0x1FFFFFFF)
    val LiveRed = Color(0xFFE50914)
    val Text = Color(0xFFF5F5F7)
    val Muted = Color(0xFF8E929B)
}

@Composable
fun LiveTvScreen(
    onBack: () -> Unit,
    initialMatch: MovieBoxLiveMatch? = null,
    initialHighlight: MovieBoxSportHighlight? = null
) {
    var catalog by remember { mutableStateOf<Map<String, List<CricfyChannel>>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var selectedMainTab by remember { mutableStateOf("events") }
    var selectedEventSport by remember { mutableStateOf("all") }
    var selectedCategory by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedStream by remember { mutableStateOf<CricfyChannel?>(null) }
    var selectedMatch by remember { mutableStateOf(initialMatch) }
    var selectedHighlight by remember { mutableStateOf(initialHighlight) }

    LaunchedEffect(reloadKey) {
        isLoading = true
        try {
            catalog = runCatching { CricfyRepository.fetchCatalog() }.getOrDefault(emptyMap())
        } finally {
            isLoading = false
        }
    }

    val hasSubPage = selectedStream != null || selectedMatch != null || selectedHighlight != null
    BackHandler(enabled = hasSubPage) {
        selectedStream = null
        selectedMatch = null
        selectedHighlight = null
    }

    selectedStream?.let { stream ->
        val categoryList = catalog[stream.category].orEmpty()
        StreamFreePlayerPage(
            match = stream,
            relatedMatches = categoryList.ifEmpty { catalog.values.flatten().take(20) },
            onBack = { selectedStream = null },
            onSelectMatch = { selectedStream = it }
        )
        return
    }

    selectedMatch?.let { m ->
        LiveMatchDetailPage(
            initialMatch = m,
            relatedHighlights = emptyList(),
            onBack = { selectedMatch = null },
            onSelectHighlight = { selectedHighlight = it }
        )
        return
    }

    selectedHighlight?.let { h ->
        LiveHighlightPlayerPage(
            highlight = h,
            allHighlights = emptyList(),
            onBack = { selectedHighlight = null },
            onSelectHighlight = { selectedHighlight = it }
        )
        return
    }

    val allStreams = remember(catalog) { catalog.values.flatten() }
    val eventStreams = remember(catalog) { catalog["live-events"].orEmpty() }
    val tvCatalog = remember(catalog) { catalog.filterKeys { it != "live-events" } }
    val tvStreams = remember(tvCatalog) { tvCatalog.values.flatten() }
    val liveStreams = remember(allStreams) {
        allStreams.filter { it.isLive }.sortedByDescending { it.viewers }
    }
    val featuredStream = remember(tvStreams, allStreams) {
        tvStreams.firstOrNull() ?: allStreams.firstOrNull()
    }
    val eventSportTabs = remember(eventStreams) {
        val grouped = eventStreams.groupBy {
            it.sportCategory.ifBlank { "Sports" }
        }
        buildList {
            add("all" to "All (${eventStreams.size})")
            grouped.entries
                .sortedByDescending { it.value.size }
                .forEach { (sport, list) ->
                    add(sport to "$sport (${list.size})")
                }
        }
    }
    val filteredEvents = remember(eventStreams, selectedEventSport) {
        if (selectedEventSport == "all") eventStreams
        else eventStreams.filter {
            it.sportCategory.ifBlank { "Sports" }.equals(selectedEventSport, ignoreCase = true)
        }
    }
    val cleanQuery = searchQuery.trim().lowercase()
    val searchResults = remember(allStreams, cleanQuery) {
        if (cleanQuery.isBlank()) emptyList()
        else allStreams.filter {
            it.name.lowercase().contains(cleanQuery) ||
                it.league.lowercase().contains(cleanQuery) ||
                it.category.lowercase().contains(cleanQuery) ||
                it.sportCategory.lowercase().contains(cleanQuery) ||
                it.team1Name.lowercase().contains(cleanQuery) ||
                it.team2Name.lowercase().contains(cleanQuery)
        }
    }

    val categoryTabs = remember(tvCatalog, tvStreams) {
        buildList {
            add("all" to "All (${tvStreams.size})")
            tvCatalog.forEach { (cat, list) ->
                add(cat to "${CricfyRepository.categoryLabel(cat)} (${list.size})")
            }
        }
    }

    val palette = rememberHomePalette()
    val deviceProfile = LocalZenkaiDeviceProfile.current
    val horizontalPad = deviceProfile.horizontalPadding
    val isTwoCol = deviceProfile.isTablet || deviceProfile.isExpanded || deviceProfile.isTv

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .statusBarsPadding()
    ) {
        // Material 3 Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = palette.skeleton,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Live Sports",
                        color = palette.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = if (allStreams.isNotEmpty()) "${eventStreams.size} events · ${tvStreams.size} channels" else "Live sports events & HD streams",
                        color = palette.textMuted,
                        fontSize = 12.sp
                    )
                }
            }

            Surface(
                onClick = { reloadKey++ },
                shape = CircleShape,
                color = palette.skeleton,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        tint = palette.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Material 3 Tonal Search Bar
        Surface(
            shape = CircleShape,
            color = palette.skeleton,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Search matches, leagues, channels...", color = palette.textMuted, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.text, fontSize = 13.sp),
                        cursorBrush = SolidColor(palette.accentA),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                    )
                }
            }
        }

        // Main Mode Switcher: Live Events vs Sports
        Surface(
            shape = CircleShape,
            color = palette.flatFill,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "events" to "Live Events (${eventStreams.size})",
                    "channels" to "Sports (${tvStreams.size})"
                ).forEach { (tabKey, tabLabel) ->
                    val active = selectedMainTab == tabKey
                    Surface(
                        onClick = { selectedMainTab = tabKey },
                        shape = CircleShape,
                        color = if (active) palette.text else Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabLabel,
                                color = if (active) palette.bg else palette.textMuted,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Sport SVG Icon Tabs (Icon on top of Sport Name)
        if (selectedMainTab == "events") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(eventSportTabs, key = { it.first }) { (key, label) ->
                    val sel = selectedEventSport == key
                    SportFilterIconTab(
                        sportKey = key,
                        label = label,
                        selected = sel,
                        palette = palette,
                        onClick = { selectedEventSport = key }
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categoryTabs, key = { it.first }) { (key, label) ->
                    val sel = selectedCategory == key
                    SportFilterIconTab(
                        sportKey = key,
                        label = label,
                        selected = sel,
                        palette = palette,
                        onClick = { selectedCategory = key }
                    )
                }
            }
        }

        if (isLoading && catalog.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.text, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
            }
            return
        }

        if (catalog.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Unable to load live catalog right now", color = palette.textMuted, fontSize = 13.sp)
                    Surface(
                        onClick = { reloadKey++ },
                        shape = CircleShape,
                        color = palette.text
                    ) {
                        Text(
                            "Retry",
                            color = palette.bg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = horizontalPad, end = horizontalPad, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cleanQuery.isNotBlank()) {
                item(key = "search_hdr") {
                    Text(
                        text = "Results (${searchResults.size})",
                        color = palette.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (searchResults.isEmpty()) {
                    item(key = "search_empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = palette.flatFill,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("No streams match \"$searchQuery\"", color = palette.textMuted, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    items(searchResults, key = { "sr_${it.category}_${it.id}" }) { item ->
                        if (item.isEvent) {
                            CricfyEventMatchCard(match = item, onClick = { selectedStream = item })
                        } else {
                            StreamFreeMatchRowCard(match = item, onClick = { selectedStream = item })
                        }
                    }
                }
            } else if (selectedMainTab == "events") {
                if (filteredEvents.isEmpty()) {
                    item(key = "events_empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = palette.flatFill,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("No live events in this sport right now.", color = palette.textMuted, fontSize = 13.sp)
                            }
                        }
                    }
                } else if (isTwoCol) {
                    val rows = filteredEvents.chunked(2)
                    items(rows.size, key = { "ev_row_$it" }) { rowIdx ->
                        val pair = rows[rowIdx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(Modifier.weight(1f)) {
                                CricfyEventMatchCard(match = pair[0], onClick = { selectedStream = pair[0] })
                            }
                            if (pair.size > 1) {
                                Box(Modifier.weight(1f)) {
                                    CricfyEventMatchCard(match = pair[1], onClick = { selectedStream = pair[1] })
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(filteredEvents, key = { "ev_${it.id}_${it.slug}" }) { item ->
                        CricfyEventMatchCard(match = item, onClick = { selectedStream = item })
                    }
                }
            } else if (selectedCategory == "all") {
                if (featuredStream != null) {
                    item(key = "sf_featured") {
                        StreamFreeFeaturedCard(
                            match = featuredStream,
                            onClick = { selectedStream = featuredStream }
                        )
                    }
                }
                tvCatalog.forEach { (cat, list) ->
                    item(key = "sf_shelf_$cat") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = CricfyRepository.categoryLabel(cat),
                                    color = palette.text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "See all (${list.size})",
                                    color = palette.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { selectedCategory = cat }
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(list, key = { "sf_card_${cat}_${it.id}" }) { item ->
                                    StreamFreeShelfCard(
                                        match = item,
                                        onClick = { selectedStream = item }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val list = tvCatalog[selectedCategory].orEmpty()
                if (list.isEmpty()) {
                    item(key = "cat_empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = palette.flatFill,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("No streams available in this category right now.", color = palette.textMuted, fontSize = 13.sp)
                            }
                        }
                    }
                } else if (isTwoCol) {
                    val rows = list.chunked(2)
                    items(rows.size, key = { "sf_grid_$it" }) { rowIdx ->
                        val pair = rows[rowIdx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(Modifier.weight(1f)) {
                                StreamFreeMatchRowCard(match = pair[0], onClick = { selectedStream = pair[0] })
                            }
                            if (pair.size > 1) {
                                Box(Modifier.weight(1f)) {
                                    StreamFreeMatchRowCard(match = pair[1], onClick = { selectedStream = pair[1] })
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(list, key = { "sf_row_${it.category}_${it.id}" }) { item ->
                        StreamFreeMatchRowCard(match = item, onClick = { selectedStream = item })
                    }
                }
            }
        }
    }
}

@Composable
private fun SportFilterIconTab(
    sportKey: String,
    label: String,
    selected: Boolean,
    palette: HomePalette,
    onClick: () -> Unit
) {
    val cleanLabel = label.replace(Regex("""\s*\(\d+\)\s*$"""), "").ifBlank { label }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) palette.text else palette.skeleton
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = sportSvgVector(sportKey),
                contentDescription = cleanLabel,
                tint = if (selected) palette.bg else palette.text,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = if (selected) palette.bg else palette.textMuted,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

private fun sportSvgVector(sportKey: String): ImageVector {
    val key = sportKey.trim().lowercase()
    return when {
        key == "all" || key.contains("live") -> buildSvgVector("svg_all") {
            // Broadcast / live waves SVG
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 10f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = false, 0f, 4f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = false, 0f, -4f)
                close()
                moveTo(7.76f, 16.24f)
                lineToRelative(1.41f, -1.41f)
                curveToRelative(-0.78f, -0.78f, -1.17f, -1.8f, -1.17f, -2.83f)
                reflectiveCurveToRelative(0.39f, -2.05f, 1.17f, -2.83f)
                lineTo(7.76f, 7.76f)
                curveTo(6.59f, 8.93f, 6f, 10.47f, 6f, 12f)
                reflectiveCurveToRelative(0.59f, 3.07f, 1.76f, 4.24f)
                close()
                moveTo(16.24f, 7.76f)
                lineToRelative(-1.41f, 1.41f)
                curveToRelative(0.78f, 0.78f, 1.17f, 1.8f, 1.17f, 2.83f)
                reflectiveCurveToRelative(-0.39f, 2.05f, -1.17f, 2.83f)
                lineToRelative(1.41f, 1.41f)
                curveTo(17.41f, 15.07f, 18f, 13.53f, 18f, 12f)
                reflectiveCurveToRelative(-0.59f, -3.07f, -1.76f, -4.24f)
                close()
                moveTo(4.93f, 19.07f)
                lineToRelative(1.41f, -1.41f)
                curveTo(4.78f, 16.1f, 4f, 14.05f, 4f, 12f)
                reflectiveCurveToRelative(0.78f, -4.1f, 2.34f, -5.66f)
                lineTo(4.93f, 4.93f)
                curveTo(2.98f, 6.88f, 2f, 9.44f, 2f, 12f)
                reflectiveCurveToRelative(0.98f, 5.12f, 2.93f, 7.07f)
                close()
                moveTo(19.07f, 4.93f)
                lineToRelative(-1.41f, 1.41f)
                curveTo(19.22f, 7.9f, 20f, 9.95f, 20f, 12f)
                reflectiveCurveToRelative(-0.78f, 4.1f, -2.34f, 5.66f)
                lineToRelative(1.41f, 1.41f)
                curveTo(21.02f, 17.12f, 22f, 14.56f, 22f, 12f)
                reflectiveCurveToRelative(-0.98f, -5.12f, -2.93f, -7.07f)
                close()
            }
        }
        key.contains("cricket") -> Icons.Default.SportsCricket
        key.contains("football") || key.contains("soccer") -> Icons.Default.SportsSoccer
        key.contains("box") || key.contains("ufc") || key.contains("mma") || key.contains("wwe") || key.contains("fight") -> buildSvgVector("svg_combat") {
            // Championship / Octagon combat SVG
            path(fill = SolidColor(Color.White)) {
                moveTo(7.5f, 3f)
                lineTo(16.5f, 3f)
                lineTo(21f, 7.5f)
                lineTo(21f, 16.5f)
                lineTo(16.5f, 21f)
                lineTo(7.5f, 21f)
                lineTo(3f, 16.5f)
                lineTo(3f, 7.5f)
                close()
                moveTo(8.5f, 5f)
                lineTo(5f, 8.5f)
                lineTo(5f, 15.5f)
                lineTo(8.5f, 19f)
                lineTo(15.5f, 19f)
                lineTo(19f, 15.5f)
                lineTo(19f, 8.5f)
                lineTo(15.5f, 5f)
                close()
                moveTo(13f, 7f)
                lineTo(9f, 13f)
                lineTo(12f, 13f)
                lineTo(11f, 17f)
                lineTo(15f, 11f)
                lineTo(12f, 11f)
                close()
            }
        }
        key.contains("basket") || key.contains("nba") -> buildSvgVector("svg_basketball") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
                reflectiveCurveToRelative(10f, -4.48f, 10f, -10f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f)
                close()
                moveTo(12f, 4f)
                curveToRelative(1.9f, 0f, 3.65f, 0.66f, 5.03f, 1.77f)
                curveToRelative(-1.42f, 1.25f, -2.38f, 3.01f, -2.63f, 5.0f)
                lineTo(13f, 10.77f)
                lineTo(13f, 4.07f)
                curveTo(12.67f, 4.02f, 12.34f, 4f, 12f, 4f)
                close()
                moveTo(11f, 4.07f)
                lineTo(11f, 10.77f)
                lineTo(9.6f, 10.77f)
                curveToRelative(-0.25f, -1.99f, -1.21f, -3.75f, -2.63f, -5f)
                curveTo(8.35f, 4.66f, 10.1f, 4f, 11f, 4.07f)
                close()
                moveTo(4.07f, 13f)
                lineTo(9.6f, 13f)
                curveToRelative(0.25f, 1.99f, 1.21f, 3.75f, 2.63f, 5f)
                curveTo(10.85f, 19.34f, 9.1f, 20f, 7.2f, 19.93f)
                curveTo(5.37f, 18.4f, 4.21f, 15.86f, 4.07f, 13f)
                close()
                moveTo(14.4f, 13f)
                lineTo(19.93f, 13f)
                curveToRelative(-0.14f, 2.86f, -1.3f, 5.4f, -3.13f, 6.93f)
                curveTo(14.9f, 20f, 13.15f, 19.34f, 11.77f, 18f)
                curveTo(13.19f, 16.75f, 14.15f, 14.99f, 14.4f, 13f)
                close()
            }
        }
        key.contains("motor") || key.contains("f1") || key.contains("racing") -> buildSvgVector("svg_motor") {
            // Checkered racing flag SVG
            path(fill = SolidColor(Color.White)) {
                moveTo(5f, 3f)
                lineTo(7f, 3f)
                lineTo(7f, 21f)
                lineTo(5f, 21f)
                close()
                moveTo(8f, 4f)
                lineTo(20f, 4f)
                lineTo(17.5f, 8.5f)
                lineTo(20f, 13f)
                lineTo(8f, 13f)
                close()
            }
        }
        key.contains("tennis") -> buildSvgVector("svg_tennis") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                arcToRelative(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = false, 0f, 20f)
                arcToRelative(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = false, 0f, -20f)
                close()
                moveTo(12f, 4f)
                curveToRelative(1.1f, 0f, 2.15f, 0.22f, 3.1f, 0.62f)
                curveToRelative(-0.9f, 1.9f, -1.35f, 4.3f, -1.35f, 7.38f)
                reflectiveCurveToRelative(0.45f, 5.48f, 1.35f, 7.38f)
                curveToRelative(-0.95f, 0.4f, -2f, 0.62f, -3.1f, 0.62f)
                reflectiveCurveToRelative(-2.15f, -0.22f, -3.1f, -0.62f)
                curveToRelative(0.9f, -1.9f, 1.35f, -4.3f, 1.35f, -7.38f)
                reflectiveCurveToRelative(-0.45f, -5.48f, -1.35f, -7.38f)
                curveTo(9.85f, 4.22f, 10.9f, 4f, 12f, 4f)
                close()
            }
        }
        else -> Icons.Default.LiveTv
    }
}

private inline fun buildSvgVector(
    name: String,
    block: ImageVector.Builder.() -> Unit
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply(block).build()

@Composable
private fun CricketMatchRowCard(
    match: CricketMatchSummary,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LiveTokens.Card)
            .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = listOf(match.seriesName, match.matchDesc, match.matchFormat).filter { it.isNotBlank() }.joinToString(" · "),
                color = LiveTokens.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (match.isLive) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LiveTokens.LiveRed)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                    Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = match.state.ifBlank { "MATCH" }.uppercase(),
                    color = LiveTokens.Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(match.team1Name, color = LiveTokens.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(match.team1Score.ifBlank { "-" }, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(match.team2Name, color = LiveTokens.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(match.team2Score.ifBlank { "-" }, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
        }

        if (match.status.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = match.status,
                    color = Color(0xFFD0D3DC),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (match.currentRunRate.isNotBlank()) {
                    Text("CRR ${match.currentRunRate}", color = LiveTokens.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CricketMatchDetailPage(
    initialSummary: CricketMatchSummary,
    onBack: () -> Unit
) {
    var detail by remember(initialSummary.matchId) { mutableStateOf<CricketMatchDetail?>(null) }
    var isRefreshing by remember(initialSummary.matchId) { mutableStateOf(true) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Scorecard, 1 = Commentary
    var selectedInningsIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(initialSummary.matchId) {
        while (true) {
            isRefreshing = true
            val res = CricketRepository.fetchMatchDetail(initialSummary.matchId)
            if (res != null) detail = res
            isRefreshing = false
            delay(15_000L)
        }
    }

    val summary = detail?.summary ?: initialSummary
    val inningsList = detail?.innings.orEmpty()
    val activeInnings = inningsList.getOrNull(selectedInningsIdx) ?: inningsList.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LiveTokens.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(LiveTokens.Chip)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = "${summary.team1Short} vs ${summary.team2Short} · ${summary.matchFormat}",
                color = LiveTokens.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isRefreshing) "Syncing" else if (summary.isLive) "LIVE" else summary.state,
                color = if (summary.isLive) LiveTokens.LiveRed else LiveTokens.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "cr_header_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LiveTokens.Card)
                        .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${summary.seriesName} · ${summary.matchDesc}",
                        color = LiveTokens.Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(summary.team1Name, color = LiveTokens.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(summary.team1Score.ifBlank { "-" }, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(summary.team2Name, color = LiveTokens.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(summary.team2Score.ifBlank { "-" }, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    }
                    if (summary.status.isNotBlank()) {
                        Text(summary.status, color = Color(0xFFD6D9E2), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    if (summary.recentOvers.isNotBlank()) {
                        Text("Recent: ${summary.recentOvers}", color = LiveTokens.Muted, fontSize = 11.sp)
                    }

                    // Live Batters & Bowler mini-card
                    val st = detail?.striker
                    val nst = detail?.nonStriker
                    val bw = detail?.bowler
                    if (st != null || bw != null) {
                        HorizontalDivider(color = LiveTokens.Border)
                        st?.let {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${it.name}*", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("${it.runs} (${it.balls}) · 4s:${it.fours} 6s:${it.sixes} SR:${it.strikeRate}", color = LiveTokens.Muted, fontSize = 12.sp)
                            }
                        }
                        nst?.let {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(it.name, color = LiveTokens.Text, fontSize = 12.sp)
                                Text("${it.runs} (${it.balls}) · 4s:${it.fours} 6s:${it.sixes} SR:${it.strikeRate}", color = LiveTokens.Muted, fontSize = 12.sp)
                            }
                        }
                        bw?.let {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Bowl: ${it.name}", color = LiveTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("${it.overs}-${it.maidens}-${it.runs}-${it.wickets} (ECO ${it.economy})", color = LiveTokens.Muted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Tab Switcher: Scorecard | Commentary
            item(key = "cr_tabs") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Scorecard", "Commentary").forEachIndexed { idx, label ->
                        val sel = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .mochyPress { selectedTab = idx }
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) Color.White else LiveTokens.Chip)
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Text(label, color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                if (inningsList.size > 1) {
                    item(key = "inn_tabs") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(inningsList.size) { idx ->
                                val inn = inningsList[idx]
                                val sel = idx == selectedInningsIdx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (sel) Color(0xFF2C2F3A) else LiveTokens.Chip)
                                        .border(1.dp, LiveTokens.Border, RoundedCornerShape(999.dp))
                                        .clickable { selectedInningsIdx = idx }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("${inn.shortName} ${inn.score}/${inn.wickets}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (activeInnings != null) {
                    item(key = "inn_bat_${activeInnings.inningsId}") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LiveTokens.Card)
                                .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "${activeInnings.teamName} Batting · ${activeInnings.score}/${activeInnings.wickets} (${activeInnings.overs} ov)",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(Modifier.fillMaxWidth()) {
                                Text("Batter", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(1.8f))
                                Text("R", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("B", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("4s", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("6s", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("SR", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                            }
                            activeInnings.batters.forEach { b ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(b.name, color = LiveTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${b.runs}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                        Text("${b.balls}", color = LiveTokens.Muted, fontSize = 12.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                        Text("${b.fours}", color = LiveTokens.Muted, fontSize = 12.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                        Text("${b.sixes}", color = LiveTokens.Muted, fontSize = 12.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                        Text(b.strikeRate, color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                                    }
                                    Text(b.outDesc, color = LiveTokens.Muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    item(key = "inn_bowl_${activeInnings.inningsId}") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LiveTokens.Card)
                                .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Bowling", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth()) {
                                Text("Bowler", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(1.8f))
                                Text("O", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("M", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.4f), textAlign = TextAlign.End)
                                Text("R", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("W", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("ECO", color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                            }
                            activeInnings.bowlers.forEach { bw ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(bw.name, color = LiveTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(bw.overs, color = LiveTokens.Muted, fontSize = 12.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                    Text("${bw.maidens}", color = LiveTokens.Muted, fontSize = 12.sp, modifier = Modifier.weight(0.4f), textAlign = TextAlign.End)
                                    Text("${bw.runs}", color = LiveTokens.Muted, fontSize = 12.sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                    Text("${bw.wickets}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                    Text(bw.economy, color = LiveTokens.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                }
            } else {
                val comms = detail?.commentary.orEmpty()
                if (comms.isEmpty()) {
                    item(key = "no_comm") {
                        Text("Commentary will appear once play starts.", color = LiveTokens.Muted, fontSize = 13.sp)
                    }
                } else {
                    items(comms.size, key = { "cm_$it" }) { idx ->
                        Text(
                            text = comms[idx],
                            color = LiveTokens.Text,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LiveTokens.Card)
                                .padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CricfyEventMatchCard(
    match: CricfyChannel,
    onClick: () -> Unit
) {
    val palette = rememberHomePalette()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = palette.flatFill,
        modifier = Modifier
            .fillMaxWidth()
            .mochyPress { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (match.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = match.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                        )
                    }
                    Text(
                        text = "${match.categoryDisplay.uppercase()} · ${match.league.uppercase()}",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (match.isLive) LiveTokens.LiveRed else palette.skeletonHi
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (match.isLive) Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                        Text(
                            text = match.statusLabel,
                            color = if (match.isLive) Color.White else palette.text,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (match.startTimeMs > 0L && !match.isLive) {
                Text(
                    text = match.formattedStartTime,
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

        if (match.team1Name.isNotBlank() && match.team2Name.isNotBlank() &&
            !match.team1Name.equals(match.team2Name, ignoreCase = true)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (match.team1Logo.isNotBlank()) {
                        AsyncImage(
                            model = match.team1Logo,
                            contentDescription = match.team1Name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                        )
                    }
                    Text(
                        text = match.team1Name,
                        color = LiveTokens.Text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "VS",
                    color = LiveTokens.Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = match.team2Name,
                        color = LiveTokens.Text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (match.team2Logo.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        AsyncImage(
                            model = match.team2Logo,
                            contentDescription = match.team2Name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val logo = match.team1Logo.ifBlank { match.thumbnailUrl }
                if (logo.isNotBlank()) {
                    AsyncImage(
                        model = logo,
                        contentDescription = match.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LiveTokens.Chip)
                    )
                }
                Text(
                    text = match.name,
                    color = LiveTokens.Text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (match.formatTitles.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(match.formatTitles) { title ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.skeleton
                    ) {
                        Text(
                            text = title,
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun StreamFreeFeaturedCard(
    match: CricfyChannel,
    onClick: () -> Unit
) {
    val palette = rememberHomePalette()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = palette.flatFill,
        modifier = Modifier
            .fillMaxWidth()
            .mochyPress { onClick() }
    ) {
        Box {
        if (match.thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = match.thumbnailUrl,
                contentDescription = match.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(listOf(Color(0x88070709), Color(0xEE070709)))
                )
            )
        }
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${match.categoryDisplay.uppercase()} · ${match.league.uppercase()}",
                    color = Color(0xFFD0D3DC),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (match.isLive) LiveTokens.LiveRed else LiveTokens.Chip)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (match.isLive) Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                    Text(match.statusLabel, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (match.team1Name.isNotBlank() && match.team2Name.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (match.team1Logo.isNotBlank()) {
                            AsyncImage(model = match.team1Logo, contentDescription = null, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            text = match.team1Name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (match.team2Logo.isNotBlank()) {
                            AsyncImage(model = match.team2Logo, contentDescription = null, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            text = match.team2Name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Text(match.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }

            Text(
                text = if (match.isLive) "Watch Live" else match.formattedStartTime,
                color = Color(0xFFD0D3DC),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        }
    }
}

@Composable
private fun StreamFreeShelfCard(
    match: CricfyChannel,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(205.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LiveTokens.Chip)
        ) {
            if (match.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = match.thumbnailUrl,
                    contentDescription = match.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (match.team1Logo.isNotBlank() || match.team2Logo.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (match.team1Logo.isNotBlank()) AsyncImage(model = match.team1Logo, contentDescription = null, modifier = Modifier.size(40.dp))
                    if (match.team2Logo.isNotBlank()) AsyncImage(model = match.team2Logo, contentDescription = null, modifier = Modifier.size(40.dp))
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x88000000)))))
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (match.isLive) LiveTokens.LiveRed else Color(0xCC181A20))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (match.isLive) Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                Text(match.statusLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(match.name, color = LiveTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${match.league} · ${match.formattedStartTime}", color = LiveTokens.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StreamFreeMatchRowCard(
    match: CricfyChannel,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mochyPress { onClick() }
            .clip(RoundedCornerShape(14.dp))
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(104.dp)
                .height(60.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LiveTokens.Chip),
            contentAlignment = Alignment.Center
        ) {
            if (match.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = match.thumbnailUrl,
                    contentDescription = match.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (match.team1Logo.isNotBlank() || match.team2Logo.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (match.team1Logo.isNotBlank()) AsyncImage(model = match.team1Logo, contentDescription = null, modifier = Modifier.size(26.dp))
                    if (match.team2Logo.isNotBlank()) AsyncImage(model = match.team2Logo, contentDescription = null, modifier = Modifier.size(26.dp))
                }
            }
            Text(
                text = match.statusLabel,
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (match.isLive) LiveTokens.LiveRed else Color(0xCC181A20))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(match.name, color = LiveTokens.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${match.categoryDisplay} · ${match.league}", color = LiveTokens.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StreamFreePlayerPage(
    match: CricfyChannel,
    relatedMatches: List<CricfyChannel>,
    onBack: () -> Unit,
    onSelectMatch: (CricfyChannel) -> Unit
) {
    val context = LocalContext.current
    var sources by remember(match.streamKey) { mutableStateOf<List<MovieBoxLiveSource>>(emptyList()) }
    var selectedIdx by remember(match.streamKey) { mutableIntStateOf(0) }
    var resolvedPlayUrl by remember(match.streamKey) { mutableStateOf<String?>(null) }
    var isResolving by remember(match.streamKey) { mutableStateOf(true) }
    var resolveGen by remember(match.streamKey) { mutableIntStateOf(0) }

    LaunchedEffect(match.streamKey, resolveGen) {
        isResolving = true
        resolvedPlayUrl = null
        try {
            val resolved = CricfyRepository.resolveSources(match).map { s ->
                MovieBoxLiveSource(
                    title = s.title,
                    url = s.url,
                    format = s.format,
                    headers = s.headers,
                    clearKey = s.clearKey
                )
            }
            sources = resolved
            selectedIdx = 0
        } finally {
            isResolving = false
        }
    }

    val activeSource = sources.getOrNull(selectedIdx)
    LaunchedEffect(activeSource?.url, activeSource?.format) {
        val src = activeSource ?: run {
            resolvedPlayUrl = null
            return@LaunchedEffect
        }
        resolvedPlayUrl = src.url
    }

    val palette = rememberHomePalette()
    val deviceProfile = LocalZenkaiDeviceProfile.current
    val horizontalPad = deviceProfile.horizontalPadding

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isResolving) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color(0x66000000),
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp).size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    Text("Connecting to live feed...", color = palette.textMuted, fontSize = 12.sp)
                }
            }
        } else if (resolvedPlayUrl != null && activeSource != null) {
            CineLivePlayerHost(
                url = resolvedPlayUrl!!,
                title = match.name,
                subtitle = "${match.league} · ${activeSource.title}",
                isLiveStream = true,
                sources = sources,
                selectedSourceIdx = selectedIdx,
                onSelectSource = { selectedIdx = it },
                onBack = onBack
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color(0x66000000),
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp).size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
                ) {
                    CircularProgressIndicator(
                        color = palette.textMuted,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = if (match.isLive) "Stream unavailable right now" else match.statusLabel,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (match.isLive) "Try switching server below." else "Broadcast starts ${match.formattedStartTime}",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "sf_clean_title") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    ) {
                        Text(match.name, color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${match.league} · ${match.formattedStartTime}", color = palette.textMuted, fontSize = 12.sp)
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (match.isLive) LiveTokens.LiveRed else palette.skeleton
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (match.isLive) Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                            Text(match.statusLabel, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (sources.isNotEmpty()) {
                item(key = "sf_sources_row") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Servers (${sources.size})", color = palette.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sources.size) { idx ->
                                val src = sources[idx]
                                val sel = idx == selectedIdx
                                Surface(
                                    onClick = { selectedIdx = idx },
                                    shape = CircleShape,
                                    color = if (sel) palette.text else palette.skeleton
                                ) {
                                    Text(
                                        text = src.title,
                                        color = if (sel) palette.bg else palette.text,
                                        fontSize = 12.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val upNext = relatedMatches.filter { it.id != match.id }
            if (upNext.isNotEmpty()) {
                item(key = "sf_more_hdr") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "More in ${match.categoryDisplay}",
                        color = LiveTokens.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(upNext, key = { "sf_next_${it.category}_${it.id}" }) { item ->
                    StreamFreeMatchRowCard(match = item, onClick = { onSelectMatch(item) })
                }
            }
        }
    }
}

@Composable
private fun FeaturedMatchCard(
    match: MovieBoxLiveMatch,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A1D24), LiveTokens.Card)
                )
            )
            .border(1.dp, LiveTokens.Border, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = LiveTokens.Muted, modifier = Modifier.size(14.dp))
                    Text(
                        text = match.league.uppercase(),
                        color = LiveTokens.Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
                MatchStatusBadge(match)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TeamColumn(match.team1, Modifier.weight(1f))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = "${match.team1.score}  :  ${match.team2.score}",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatKickoffTime(match.startTimeMs),
                        color = LiveTokens.Muted,
                        fontSize = 11.sp
                    )
                }
                TeamColumn(match.team2, Modifier.weight(1f))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.LiveTv, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (match.isLive) "Watch Live & Scorecard" else "Open Scorecard & Match Center",
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TeamColumn(team: MovieBoxLiveTeam, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AsyncImage(
            model = team.avatar,
            contentDescription = team.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(LiveTokens.Chip)
        )
        Text(
            text = team.name,
            color = LiveTokens.Text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (team.crtRunsScored.isNotBlank()) {
            Text(
                text = "${team.crtRunsScored}/${team.crtWicketsLost} (${team.crtOvers})",
                color = LiveTokens.Muted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun MatchScoreRowCard(
    match: MovieBoxLiveMatch,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LiveTokens.Card)
            .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildString {
                    append(match.league)
                    if (match.round.isNotBlank()) append(" · ${match.round}")
                },
                color = LiveTokens.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            MatchStatusBadge(match)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AsyncImage(
                    model = match.team1.avatar,
                    contentDescription = match.team1.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(LiveTokens.Chip)
                )
                Text(
                    text = match.team1.name,
                    color = LiveTokens.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Text(
                    text = "${match.team1.score} - ${match.team2.score}",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = formatKickoffTime(match.startTimeMs),
                    color = LiveTokens.Muted,
                    fontSize = 10.sp
                )
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = match.team2.name,
                    color = LiveTokens.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                AsyncImage(
                    model = match.team2.avatar,
                    contentDescription = match.team2.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(LiveTokens.Chip)
                )
            }
        }
    }
}

@Composable
private fun MatchStatusBadge(match: MovieBoxLiveMatch) {
    val label = when {
        match.isLive -> "LIVE"
        match.isEnded -> "FT"
        else -> "UPCOMING"
    }
    val bg = when {
        match.isLive -> LiveTokens.LiveRed
        match.isEnded -> Color(0xFF23252D)
        else -> Color(0xFF1D222B)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (match.isLive) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HighlightVideoCard(
    highlight: MovieBoxSportHighlight,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LiveTokens.Chip)
        ) {
            AsyncImage(
                model = highlight.imageUrl,
                contentDescription = highlight.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            if (highlight.durationSec > 0) {
                val mins = highlight.durationSec / 60
                val secs = highlight.durationSec % 60
                Text(
                    text = "%d:%02d".format(mins, secs),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xAA000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = highlight.title,
            color = LiveTokens.Text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LiveMatchDetailPage(
    initialMatch: MovieBoxLiveMatch,
    relatedHighlights: List<MovieBoxSportHighlight>,
    onBack: () -> Unit,
    onSelectHighlight: (MovieBoxSportHighlight) -> Unit
) {
    var match by remember(initialMatch.id) { mutableStateOf(initialMatch) }
    var isRefreshing by remember(initialMatch.id) { mutableStateOf(false) }
    var selectedSourceIdx by remember(initialMatch.id) { mutableIntStateOf(0) }

    LaunchedEffect(initialMatch.id) {
        while (true) {
            isRefreshing = true
            val updated = MovieBoxResolver.fetchLiveMatchDetail(initialMatch.id)
            if (updated != null) match = updated
            isRefreshing = false
            delay(15_000L)
        }
    }

    val activeSource = match.sources.getOrNull(selectedSourceIdx)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LiveTokens.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(LiveTokens.Chip)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = "${match.team1.abbreviation} vs ${match.team2.abbreviation}",
                color = LiveTokens.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MatchStatusBadge(match)
        }

        if (activeSource != null) {
            CineLivePlayerHost(
                url = activeSource.url,
                title = "${match.team1.name} vs ${match.team2.name}",
                subtitle = "${match.league} · ${match.team1.score} - ${match.team2.score}",
                isLiveStream = match.isLive,
                sources = match.sources,
                selectedSourceIdx = selectedSourceIdx,
                onSelectSource = { selectedSourceIdx = it },
                onBack = onBack
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF0E1015)),
                contentAlignment = Alignment.Center
            ) {
                if (match.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = match.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize().background(Color(0xAA070709)))
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = when {
                            match.isLive -> "Waiting for live stream..."
                            match.isEnded -> "Match Ended · Final Scorecard"
                            else -> "Starts ${formatKickoffTime(match.startTimeMs)}"
                        },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isRefreshing) "Syncing live feed..." else "Auto-refreshes every 15s",
                        color = LiveTokens.Muted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (match.sources.size > 1) {
                item(key = "sources_row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(match.sources.size) { idx ->
                            val s = match.sources[idx]
                            val sel = idx == selectedSourceIdx
                            Box(
                                modifier = Modifier
                                    .mochyPress { selectedSourceIdx = idx }
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) Color.White else LiveTokens.Chip)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = s.title.ifBlank { "Stream ${idx + 1}" },
                                    color = if (sel) Color.Black else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "scorecard") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LiveTokens.Card)
                        .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (match.leagueAvatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = match.leagueAvatarUrl,
                                    contentDescription = match.league,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(LiveTokens.Chip)
                                )
                            }
                            Column {
                                Text(
                                    text = match.league,
                                    color = LiveTokens.Text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = listOf(match.season, match.stageMode, match.round)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        color = LiveTokens.Muted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (match.ftStatus.isNotBlank()) {
                            Text(
                                text = match.ftStatus,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LiveTokens.Chip)
                                    .border(1.dp, LiveTokens.Border, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TeamColumn(match.team1, Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${match.team1.score}  -  ${match.team2.score}",
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = match.timeDesc.ifBlank {
                                    when {
                                        match.isLive -> "In Play"
                                        match.isEnded -> "Full Time"
                                        else -> formatKickoffTime(match.startTimeMs)
                                    }
                                },
                                color = if (match.isLive) LiveTokens.LiveRed else LiveTokens.Muted,
                                fontSize = 11.sp,
                                fontWeight = if (match.isLive) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        TeamColumn(match.team2, Modifier.weight(1f))
                    }

                    val oh = match.oddsHome
                    val od = match.oddsDraw
                    val oa = match.oddsAway
                    if (oh != null || od != null || oa != null) {
                        HorizontalDivider(color = LiveTokens.Border)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Match Odds", color = LiveTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "1 (${match.team1.abbreviation})" to oh,
                                    "X (Draw)" to od,
                                    "2 (${match.team2.abbreviation})" to oa
                                ).forEach { (label, value) ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(LiveTokens.Chip)
                                            .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(label, color = LiveTokens.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = value?.let { String.format(Locale.US, "%.2f", it) } ?: "-",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val v1 = match.team1.voteCount.coerceAtLeast(0)
                    val v2 = match.team2.voteCount.coerceAtLeast(0)
                    val totalVotes = (v1 + v2).coerceAtLeast(1)
                    if (v1 + v2 > 0) {
                        val f1 = v1.toFloat() / totalVotes.toFloat()
                        HorizontalDivider(color = LiveTokens.Border)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${match.team1.abbreviation} ${(f1 * 100).toInt()}% ($v1)", color = LiveTokens.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("Fan Poll", color = LiveTokens.Muted, fontSize = 11.sp)
                                Text("${100 - (f1 * 100).toInt()}% ($v2) ${match.team2.abbreviation}", color = LiveTokens.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2B2F3A))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(f1)
                                        .background(Color.White)
                                )
                            }
                        }
                    }

                    val s1 = match.team1.scores
                    val s2 = match.team2.scores
                    if (s1.isNotEmpty() && s2.isNotEmpty() && (s1.any { it > 0 } || s2.any { it > 0 })) {
                        val statLabels = listOf("Goals", "Half Time", "Corners", "Yellow Cards", "Shots", "On Target", "Fouls")
                        HorizontalDivider(color = LiveTokens.Border)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Match Stats", color = LiveTokens.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            val count = minOf(s1.size, s2.size, statLabels.size)
                            for (idx in 0 until count) {
                                val a = s1[idx].coerceAtLeast(0)
                                val b = s2[idx].coerceAtLeast(0)
                                if (a == 0 && b == 0 && idx > 0) continue
                                val total = (a + b).coerceAtLeast(1)
                                val fracA = a.toFloat() / total.toFloat()
                                val fracB = b.toFloat() / total.toFloat()
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("$a", color = if (a >= b) Color.White else LiveTokens.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(statLabels[idx], color = LiveTokens.Muted, fontSize = 11.sp)
                                        Text("$b", color = if (b >= a) Color.White else LiveTokens.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF232630)),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            Box(
                                                Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(fracA)
                                                    .background(if (a >= b) Color.White else Color(0xFF5D6270))
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF232630)),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Box(
                                                Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(fracB)
                                                    .background(if (b >= a) Color.White else Color(0xFF5D6270))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (relatedHighlights.isNotEmpty()) {
                item(key = "related_hl") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Sports Highlights", color = LiveTokens.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(relatedHighlights.take(12), key = { "rel_hl_${it.subjectId}" }) { hl ->
                                HighlightVideoCard(highlight = hl, onClick = { onSelectHighlight(hl) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveHighlightPlayerPage(
    highlight: MovieBoxSportHighlight,
    allHighlights: List<MovieBoxSportHighlight>,
    onBack: () -> Unit,
    onSelectHighlight: (MovieBoxSportHighlight) -> Unit
) {
    var sources by remember(highlight.subjectId) { mutableStateOf<List<MovieBoxLiveSource>>(emptyList()) }
    var selectedIdx by remember(highlight.subjectId) { mutableIntStateOf(0) }
    var isLoading by remember(highlight.subjectId) { mutableStateOf(true) }

    LaunchedEffect(highlight.subjectId) {
        isLoading = true
        try {
            val mbStreams = MovieBoxResolver.fetchSportVideoStreams(highlight.subjectId)
            sources = if (mbStreams.isNotEmpty()) {
                mbStreams
            } else {
                CricketRepository.fetchYouTubeHighlightSources(highlight.title)
            }
        } finally {
            isLoading = false
        }
    }

    val activeSource = sources.getOrNull(selectedIdx)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LiveTokens.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(LiveTokens.Chip)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = highlight.category.ifBlank { "Sports Highlight" },
                color = LiveTokens.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
        } else if (activeSource != null) {
            CineLivePlayerHost(
                url = activeSource.url,
                title = highlight.title,
                subtitle = highlight.category,
                isLiveStream = false,
                sources = sources,
                selectedSourceIdx = selectedIdx,
                onSelectSource = { selectedIdx = it },
                onBack = onBack
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Highlight unavailable on MovieBox right now",
                    color = LiveTokens.Muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hl_title") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = highlight.title,
                        color = LiveTokens.Text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (sources.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sources.size) { idx ->
                                val s = sources[idx]
                                val sel = idx == selectedIdx
                                Box(
                                    modifier = Modifier
                                        .mochyPress { selectedIdx = idx }
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (sel) Color.White else LiveTokens.Chip)
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = s.title,
                                        color = if (sel) Color.Black else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val upNext = allHighlights.filter { it.subjectId != highlight.subjectId }
            if (upNext.isNotEmpty()) {
                item(key = "hl_upnext") {
                    Text("More Highlights", color = LiveTokens.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                items(upNext, key = { "up_${it.subjectId}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mochyPress { onSelectHighlight(item) }
                            .clip(RoundedCornerShape(14.dp))
                            .background(LiveTokens.Card)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(120.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LiveTokens.Chip)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = item.title,
                                color = LiveTokens.Text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.category,
                                color = LiveTokens.Muted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CineLivePlayerHost(
    url: String,
    title: String,
    subtitle: String,
    isLiveStream: Boolean,
    sources: List<MovieBoxLiveSource>,
    selectedSourceIdx: Int,
    onSelectSource: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var isFullscreen by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var useZoom by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var streamError by remember(url) { mutableStateOf<String?>(null) }
    var durationMs by remember(url) { mutableLongStateOf(0L) }
    var positionMs by remember(url) { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFrac by remember { mutableFloatStateOf(0f) }

    val activeMeta = sources.getOrNull(selectedSourceIdx)
    var effectiveUrl by remember(url) { mutableStateOf(url) }
    var effectiveAudioUrl by remember(url, activeMeta?.audioUrl) { mutableStateOf(activeMeta?.audioUrl) }
    var effectiveUa by remember(url, activeMeta?.userAgent) { mutableStateOf(activeMeta?.userAgent.orEmpty()) }
    var effectiveAudioUa by remember(url, activeMeta?.audioUserAgent) { mutableStateOf(activeMeta?.audioUserAgent.orEmpty()) }
    var retryCount by remember(url) { mutableIntStateOf(0) }
    var autoTriedCount by remember(sources) { mutableIntStateOf(0) }
    var resumePositionMs by remember(url) { mutableLongStateOf(0L) }
    var isRecovering by remember(url) { mutableStateOf(false) }

    val player = remember(effectiveUrl, effectiveAudioUrl, activeMeta?.clearKey) {
        val isYtVideo = effectiveUrl.contains("googlevideo.com", ignoreCase = true)
        val isCricfy = activeMeta?.format == "DASH" || activeMeta?.format == "HLS" ||
            !activeMeta?.clearKey.isNullOrBlank() || activeMeta?.headers?.isNotEmpty() == true
        val okClient = if (isCricfy) CricfyRepository.okHttpClient else ZenkaiPlayerEngine.sharedOkHttpClient
        val headers = when {
            isYtVideo -> mapOf("User-Agent" to effectiveUa.ifBlank { "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip" })
            isCricfy -> buildMap {
                put("User-Agent", "Mozilla/5.0 CricfyTV/7.5")
                activeMeta?.headers?.let { putAll(it) }
            }
            else -> MovieBoxResolver.LIVE_STREAM_HEADERS
        }
        val baseVideoFactory = OkHttpDataSource.Factory(okClient)
            .setDefaultRequestProperties(headers)
        val videoDataFactory = if (isYtVideo && !effectiveUrl.contains(".m3u8")) {
            YouTubeChunkedDataSourceFactory(baseVideoFactory)
        } else {
            baseVideoFactory
        }
        val mediaSource = if (!effectiveAudioUrl.isNullOrBlank() && !effectiveUrl.contains(".m3u8")) {
            val aUrl = effectiveAudioUrl!!
            val isYtAudio = aUrl.contains("googlevideo.com", ignoreCase = true)
            val audioHeaders = if (isYtAudio) {
                mapOf("User-Agent" to effectiveAudioUa.ifBlank { headers.getValue("User-Agent") })
            } else {
                MovieBoxResolver.LIVE_STREAM_HEADERS
            }
            val baseAudioFactory = OkHttpDataSource.Factory(ZenkaiPlayerEngine.sharedOkHttpClient)
                .setDefaultRequestProperties(audioHeaders)
            val audioDataFactory = if (isYtAudio) {
                YouTubeChunkedDataSourceFactory(baseAudioFactory, YouTubeChunkedDataSourceFactory.AUDIO_CHUNK_SIZE_BYTES)
            } else {
                baseAudioFactory
            }
            val vSource = ProgressiveMediaSource.Factory(videoDataFactory).createMediaSource(MediaItem.fromUri(effectiveUrl))
            val aSource = ProgressiveMediaSource.Factory(audioDataFactory).createMediaSource(MediaItem.fromUri(aUrl))
            MergingMediaSource(false, false, vSource, aSource)
        } else {
            val factory = DefaultMediaSourceFactory(videoDataFactory)
            val ck = activeMeta?.clearKey?.trim().orEmpty()
            if (ck.contains(":")) {
                val (kidHex, keyHex) = ck.split(":", limit = 2)
                val kidB64 = hexToBase64Url(kidHex)
                val keyB64 = hexToBase64Url(keyHex)
                if (kidB64 != null && keyB64 != null) {
                    val jwk = """{"keys":[{"kty":"oct","k":"$keyB64","kid":"$kidB64"}],"type":"temporary"}"""
                        .toByteArray(Charsets.UTF_8)
                    val drmManager = DefaultDrmSessionManager.Builder()
                        .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                        .build(LocalMediaDrmCallback(jwk))
                    factory.setDrmSessionManagerProvider { drmManager }
                }
            }
            factory.createMediaSource(MediaItem.fromUri(effectiveUrl))
        }
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setMediaSource(mediaSource)
            if (resumePositionMs > 0L) seekTo(resumePositionMs)
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(isRecovering) {
        if (!isRecovering) return@LaunchedEffect
        val ytId = activeMeta?.youtubeVideoId
        if (!ytId.isNullOrBlank() && retryCount < 2) {
            val fresh = YouTubeTrailerExtractor.extract(ytId)
            val targetH = activeMeta.resolution.toIntOrNull()
            val pick = fresh?.variants?.firstOrNull { targetH != null && it.height == targetH }
                ?: fresh?.variants?.firstOrNull { it.isAdaptiveVideoOnly && !it.audioUrl.isNullOrBlank() }
                ?: fresh?.progressiveFallback
            if (pick != null) {
                retryCount++
                effectiveUrl = pick.streamUrl
                effectiveAudioUrl = pick.audioUrl?.takeIf { pick.isAdaptiveVideoOnly && !pick.isHls }
                effectiveUa = pick.userAgent
                effectiveAudioUa = pick.audioUserAgent.orEmpty()
                streamError = null
                isBuffering = true
                isRecovering = false
                return@LaunchedEffect
            }
        }
        isRecovering = false
        isBuffering = false
        streamError = "Stream unavailable — try another source"
    }

    LaunchedEffect(player, isPaused, isMuted) {
        player.playWhenReady = !isPaused
        player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(showControls, isPaused, isScrubbing) {
        if (showControls && !isPaused && !isScrubbing) {
            delay(3500L)
            showControls = false
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    streamError = null
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val ytId = activeMeta?.youtubeVideoId
                if (!ytId.isNullOrBlank() && retryCount < 2 && !isRecovering) {
                    resumePositionMs = player.currentPosition.coerceAtLeast(0L)
                    isBuffering = true
                    isRecovering = true
                } else if (sources.size > 1 && autoTriedCount < sources.size - 1) {
                    autoTriedCount++
                    isBuffering = true
                    streamError = null
                    onSelectSource((selectedSourceIdx + 1) % sources.size)
                } else {
                    isBuffering = false
                    streamError = "Stream unavailable — try refreshing or switching source"
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            val d = player.duration
            val p = player.currentPosition
            if (d != C.TIME_UNSET && d > 0L) {
                durationMs = d
                if (!isScrubbing) positionMs = p
            }
            delay(250)
        }
    }

    DisposableEffect(isFullscreen) {
        val act = context as? Activity
        if (isFullscreen) {
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onDispose {
            if (isFullscreen) {
                act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    DisposableEffect(Unit) {
        val act = context as? Activity
        onDispose {
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (!isFullscreen) {
        CineLivePlayerSurface(
            player = player,
            title = title,
            subtitle = subtitle,
            isLiveStream = isLiveStream,
            sources = sources,
            selectedSourceIdx = selectedSourceIdx,
            onSelectSource = onSelectSource,
            isFullscreen = false,
            isPaused = isPaused,
            isMuted = isMuted,
            useZoom = useZoom,
            showControls = showControls,
            isBuffering = isBuffering,
            streamError = streamError,
            durationMs = durationMs,
            positionMs = positionMs,
            isScrubbing = isScrubbing,
            scrubFrac = scrubFrac,
            onToggleControls = { showControls = !showControls },
            onTogglePause = { isPaused = !isPaused; showControls = true },
            onSeekBy = { delta ->
                val target = (player.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(0L))
                player.seekTo(target)
                showControls = true
            },
            onSeekToFrac = { f ->
                if (durationMs > 0L) player.seekTo((f * durationMs).toLong())
            },
            onScrubStart = { f -> isScrubbing = true; scrubFrac = f },
            onScrubMove = { f -> scrubFrac = f },
            onScrubEnd = {
                if (durationMs > 0L) player.seekTo((scrubFrac * durationMs).toLong())
                isScrubbing = false
            },
            onToggleMute = { isMuted = !isMuted; showControls = true },
            onToggleZoom = { useZoom = !useZoom; showControls = true },
            onToggleFullscreen = { isFullscreen = true; showControls = true },
            onBackClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        )
    } else {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler { isFullscreen = false }
            CineLivePlayerSurface(
                player = player,
                title = title,
                subtitle = subtitle,
                isLiveStream = isLiveStream,
                sources = sources,
                selectedSourceIdx = selectedSourceIdx,
                onSelectSource = onSelectSource,
                isFullscreen = true,
                isPaused = isPaused,
                isMuted = isMuted,
                useZoom = useZoom,
                showControls = showControls,
                isBuffering = isBuffering,
                streamError = streamError,
                durationMs = durationMs,
                positionMs = positionMs,
                isScrubbing = isScrubbing,
                scrubFrac = scrubFrac,
                onToggleControls = { showControls = !showControls },
                onTogglePause = { isPaused = !isPaused; showControls = true },
                onSeekBy = { delta ->
                    val target = (player.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(0L))
                    player.seekTo(target)
                    showControls = true
                },
                onSeekToFrac = { f ->
                    if (durationMs > 0L) player.seekTo((f * durationMs).toLong())
                },
                onScrubStart = { f -> isScrubbing = true; scrubFrac = f },
                onScrubMove = { f -> scrubFrac = f },
                onScrubEnd = {
                    if (durationMs > 0L) player.seekTo((scrubFrac * durationMs).toLong())
                    isScrubbing = false
                },
                onToggleMute = { isMuted = !isMuted; showControls = true },
                onToggleZoom = { useZoom = !useZoom; showControls = true },
                onToggleFullscreen = { isFullscreen = false },
                onBackClick = { isFullscreen = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CineLivePlayerSurface(
    player: ExoPlayer,
    title: String,
    subtitle: String,
    isLiveStream: Boolean,
    sources: List<MovieBoxLiveSource>,
    selectedSourceIdx: Int,
    onSelectSource: (Int) -> Unit,
    isFullscreen: Boolean,
    isPaused: Boolean,
    isMuted: Boolean,
    useZoom: Boolean,
    showControls: Boolean,
    isBuffering: Boolean,
    streamError: String? = null,
    durationMs: Long,
    positionMs: Long,
    isScrubbing: Boolean,
    scrubFrac: Float,
    onToggleControls: () -> Unit,
    onTogglePause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekToFrac: (Float) -> Unit,
    onScrubStart: (Float) -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleZoom: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val playerView = remember {
        (LayoutInflater.from(context).inflate(R.layout.cine_player_texture, null, false) as PlayerView).apply {
            useController = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
            findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
        }
    }

    DisposableEffect(playerView, player) {
        playerView.player = player
        onDispose {
            if (playerView.player === player) playerView.player = null
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onToggleControls() })
            }
            .pointerInput(isFullscreen) {
                var totalDragY = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDragY = 0f
                        triggered = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDragY += dragAmount
                        if (!triggered) {
                            if (totalDragY > 72f) {
                                triggered = true
                                if (isFullscreen) {
                                    onToggleFullscreen()
                                } else {
                                    (context as? ComponentActivity)?.let { MainActivity.enterPip(it) }
                                }
                            } else if (totalDragY < -72f && !isFullscreen) {
                                triggered = true
                                onToggleFullscreen()
                            }
                        }
                    }
                )
            }
    ) {
        AndroidView(
            factory = { playerView },
            update = {
                it.resizeMode = if (useZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize()
        )

        if (streamError != null) {
            Text(
                text = streamError,
                color = Color(0xFFD0D3DC),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
            )
        } else if (isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.align(Alignment.Center).size(32.dp)
            )
        }

        AnimatedVisibility(
            visible = showControls || isPaused,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0xAA000000),
                            0.35f to Color(0x22000000),
                            0.65f to Color(0x22000000),
                            1f to Color(0xCC000000)
                        )
                    )
                    .padding(horizontal = if (isFullscreen) 20.dp else 10.dp, vertical = if (isFullscreen) 14.dp else 8.dp)
            ) {
                // Top CinePlayer Info & Quality Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = { if (isFullscreen) onToggleFullscreen() else onBackClick() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isFullscreen) "Exit Fullscreen" else "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, color = Color.White, fontSize = if (isFullscreen) 14.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (subtitle.isNotBlank()) {
                                Text(subtitle, color = Color(0xFFB8BCC8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (sources.isNotEmpty()) {
                            val activeLabel = sources.getOrNull(selectedSourceIdx)?.title?.ifBlank { "Auto" } ?: "Auto"
                            var showQualityMenu by remember { mutableStateOf(false) }
                            Box {
                                Text(
                                    text = activeLabel,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .mochyPress { showQualityMenu = true }
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0x44FFFFFF))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                                androidx.compose.material3.DropdownMenu(
                                    expanded = showQualityMenu,
                                    onDismissRequest = { showQualityMenu = false },
                                    modifier = Modifier.background(Color(0xFF16181F))
                                ) {
                                    sources.forEachIndexed { idx, src ->
                                        val isSelected = idx == selectedSourceIdx
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = src.title.ifBlank { "Stream ${idx + 1}" },
                                                    color = if (isSelected) LiveTokens.LiveRed else Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                showQualityMenu = false
                                                onSelectSource(idx)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = onToggleZoom, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 32.dp else 20.dp)
                ) {
                    if (!isLiveStream) {
                        IconButton(onClick = { onSeekBy(-10_000L) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    IconButton(onClick = onTogglePause, modifier = Modifier.size(56.dp)) {
                        Icon(
                            if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isPaused) "Play" else "Pause",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    if (!isLiveStream) {
                        IconButton(onClick = { onSeekBy(10_000L) }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }

                // Bottom Seekbar & Fullscreen Controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLiveStream) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LiveTokens.LiveRed)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                                Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            val curS = (positionMs / 1000L).coerceAtLeast(0L)
                            val totS = (durationMs / 1000L).coerceAtLeast(0L)
                            Text(
                                text = "${"%02d:%02d".format(curS / 60, curS % 60)} / ${"%02d:%02d".format(totS / 60, totS % 60)}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = onToggleMute, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (!isLiveStream && durationMs > 0L) {
                        var barW by remember { mutableIntStateOf(1) }
                        val frac = if (isScrubbing) scrubFrac else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                                .onSizeChanged { barW = it.width.coerceAtLeast(1) }
                                .pointerInput(durationMs) {
                                    detectTapGestures { off ->
                                        onSeekToFrac((off.x / barW.toFloat()).coerceIn(0f, 1f))
                                    }
                                }
                                .pointerInput(durationMs) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { off -> onScrubStart((off.x / barW.toFloat()).coerceIn(0f, 1f)) },
                                        onHorizontalDrag = { ch, _ ->
                                            ch.consume()
                                            onScrubMove((ch.position.x / barW.toFloat()).coerceIn(0f, 1f))
                                        },
                                        onDragEnd = { onScrubEnd() },
                                        onDragCancel = { onScrubEnd() }
                                    )
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x44FFFFFF))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(frac)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun hexToBase64Url(hex: String): String? {
    val clean = hex.trim()
    if (clean.length % 2 != 0 || clean.isEmpty()) return null
    return runCatching {
        val bytes = ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        android.util.Base64.encodeToString(
            bytes,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
        )
    }.getOrNull()
}

private fun formatKickoffTime(ms: Long): String {
    if (ms <= 0L) return "TBD"
    return runCatching {
        SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("TBD")
}
