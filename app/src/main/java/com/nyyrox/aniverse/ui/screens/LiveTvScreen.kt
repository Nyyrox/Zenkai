package com.nyyrox.aniverse.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.LayoutInflater
import android.view.View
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
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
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
import com.nyyrox.aniverse.data.movie.StreamFreeRepository
import com.nyyrox.aniverse.data.movie.StreamFreeRepository.StreamFreeMatch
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
    var catalog by remember { mutableStateOf<Map<String, List<StreamFreeMatch>>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedStream by remember { mutableStateOf<StreamFreeMatch?>(null) }
    var selectedMatch by remember { mutableStateOf(initialMatch) }
    var selectedHighlight by remember { mutableStateOf(initialHighlight) }

    LaunchedEffect(reloadKey) {
        isLoading = true
        try {
            catalog = runCatching { StreamFreeRepository.fetchCatalog() }.getOrDefault(emptyMap())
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
    val liveStreams = remember(allStreams) {
        allStreams.filter { it.isLive }.sortedByDescending { it.viewers }
    }
    val featuredStream = remember(liveStreams, allStreams) {
        liveStreams.firstOrNull() ?: allStreams.firstOrNull()
    }
    val cleanQuery = searchQuery.trim().lowercase()
    val searchResults = remember(allStreams, cleanQuery) {
        if (cleanQuery.isBlank()) emptyList()
        else allStreams.filter {
            it.name.lowercase().contains(cleanQuery) ||
                it.league.lowercase().contains(cleanQuery) ||
                it.category.lowercase().contains(cleanQuery) ||
                it.team1Name.lowercase().contains(cleanQuery) ||
                it.team2Name.lowercase().contains(cleanQuery)
        }
    }

    val categoryTabs = remember(catalog, liveStreams) {
        buildList {
            add("all" to "All (${allStreams.size})")
            add("live" to "Live (${liveStreams.size})")
            catalog.forEach { (cat, list) ->
                add(cat to "${StreamFreeRepository.categoryLabel(cat)} (${list.size})")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LiveTokens.Bg)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LiveTokens.Chip)
                        .border(1.dp, LiveTokens.Border, CircleShape)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = LiveTokens.Text,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "LIVE TV & SPORTS",
                        color = LiveTokens.Text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = if (liveStreams.isNotEmpty()) "${liveStreams.size} live · ${allStreams.size} streams" else "Categorized live sports & HD channels",
                        color = LiveTokens.Muted,
                        fontSize = 11.sp
                    )
                }
            }

            IconButton(
                onClick = { reloadKey++ },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LiveTokens.Chip)
                    .border(1.dp, LiveTokens.Border, CircleShape)
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Refresh",
                    tint = LiveTokens.Text,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LiveTokens.Chip)
                .border(1.dp, LiveTokens.Border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = LiveTokens.Muted, modifier = Modifier.size(17.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search matches, leagues, channels...", color = LiveTokens.Muted, fontSize = 13.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(LiveTokens.LiveRed),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = LiveTokens.Muted,
                    modifier = Modifier.size(17.dp).clickable { searchQuery = "" }
                )
            }
        }

        // Categorized Filter Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categoryTabs, key = { it.first }) { (key, label) ->
                val sel = selectedCategory == key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) Color.White else LiveTokens.Chip)
                        .border(1.dp, if (sel) Color.Transparent else LiveTokens.Border, RoundedCornerShape(999.dp))
                        .clickable { selectedCategory = key }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (sel) Color.Black else LiveTokens.Text,
                        fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        if (isLoading && catalog.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
            }
            return
        }

        if (catalog.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Unable to load live catalog right now", color = LiveTokens.Muted, fontSize = 13.sp)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .clickable { reloadKey++ }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text("Retry", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (cleanQuery.isNotBlank()) {
                item(key = "search_hdr") {
                    Text(
                        text = "Results (${searchResults.size})",
                        color = LiveTokens.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (searchResults.isEmpty()) {
                    item(key = "search_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LiveTokens.Card)
                                .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No streams match \"$searchQuery\"", color = LiveTokens.Muted, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(searchResults, key = { "sr_${it.category}_${it.id}" }) { item ->
                        StreamFreeMatchRowCard(match = item, onClick = { selectedStream = item })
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
                catalog.forEach { (cat, list) ->
                    item(key = "sf_shelf_$cat") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = StreamFreeRepository.categoryLabel(cat),
                                    color = LiveTokens.Text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "See all (${list.size})",
                                    color = LiveTokens.Muted,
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
                val list = if (selectedCategory == "live") liveStreams else catalog[selectedCategory].orEmpty()
                if (list.isEmpty()) {
                    item(key = "cat_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LiveTokens.Card)
                                .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No streams available in this category right now.", color = LiveTokens.Muted, fontSize = 13.sp)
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
                        .clip(RoundedCornerShape(16.dp))
                        .background(LiveTokens.Card)
                        .border(1.dp, LiveTokens.Border, RoundedCornerShape(16.dp))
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
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) Color.White else LiveTokens.Chip)
                                .clickable { selectedTab = idx }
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
                                .clip(RoundedCornerShape(10.dp))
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
private fun StreamFreeFeaturedCard(
    match: StreamFreeMatch,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1A1D24), LiveTokens.Card)))
            .border(1.dp, LiveTokens.Border, RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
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
                    modifier = Modifier.weight(1f)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (match.team1Logo.isNotBlank()) {
                            AsyncImage(model = match.team1Logo, contentDescription = null, modifier = Modifier.size(34.dp))
                        }
                        Text(match.team1Name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text("VS", color = LiveTokens.Muted, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp))
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                        Text(match.team2Name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
                        if (match.team2Logo.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            AsyncImage(model = match.team2Logo, contentDescription = null, modifier = Modifier.size(34.dp))
                        }
                    }
                }
            } else {
                Text(match.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text("Watch in ExoPlayer HD", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (match.viewers > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = LiveTokens.Muted, modifier = Modifier.size(13.dp))
                        Text("${match.viewers}", color = LiveTokens.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamFreeShelfCard(
    match: StreamFreeMatch,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(LiveTokens.Card)
            .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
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
                    if (match.team1Logo.isNotBlank()) AsyncImage(model = match.team1Logo, contentDescription = null, modifier = Modifier.size(44.dp))
                    if (match.team2Logo.isNotBlank()) AsyncImage(model = match.team2Logo, contentDescription = null, modifier = Modifier.size(44.dp))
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
            if (match.viewers > 0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xAA000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                    Text("${match.viewers}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(match.name, color = LiveTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${match.league} · ${match.formattedStartTime}", color = LiveTokens.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StreamFreeMatchRowCard(
    match: StreamFreeMatch,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LiveTokens.Card)
            .border(1.dp, LiveTokens.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(104.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp))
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
                    if (match.team1Logo.isNotBlank()) AsyncImage(model = match.team1Logo, contentDescription = null, modifier = Modifier.size(28.dp))
                    if (match.team2Logo.isNotBlank()) AsyncImage(model = match.team2Logo, contentDescription = null, modifier = Modifier.size(28.dp))
                }
            } else {
                Icon(Icons.Default.LiveTv, contentDescription = null, tint = LiveTokens.Muted, modifier = Modifier.size(22.dp))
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
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(match.name, color = LiveTokens.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${match.categoryDisplay} · ${match.league}", color = LiveTokens.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (match.viewers > 0) {
            Column(horizontalAlignment = Alignment.End) {
                Text("${match.viewers}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("watching", color = LiveTokens.Muted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun StreamFreePlayerPage(
    match: StreamFreeMatch,
    relatedMatches: List<StreamFreeMatch>,
    onBack: () -> Unit,
    onSelectMatch: (StreamFreeMatch) -> Unit
) {
    var sources by remember(match.streamKey) { mutableStateOf<List<MovieBoxLiveSource>>(emptyList()) }
    var selectedIdx by remember(match.streamKey) { mutableIntStateOf(0) }
    var isResolving by remember(match.streamKey) { mutableStateOf(true) }
    var resolveGen by remember(match.streamKey) { mutableIntStateOf(0) }

    LaunchedEffect(match.streamKey, resolveGen) {
        isResolving = true
        try {
            sources = StreamFreeRepository.resolveSources(match)
            selectedIdx = 0
        } finally {
            isResolving = false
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(LiveTokens.Chip)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(match.name, color = LiveTokens.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${match.categoryDisplay} · ${match.league}", color = LiveTokens.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (match.isLive) LiveTokens.LiveRed else LiveTokens.Chip)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (match.isLive) Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                Text(match.statusLabel, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (isResolving) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    Text("Connecting to live feed...", color = LiveTokens.Muted, fontSize = 12.sp)
                }
            }
        } else if (activeSource != null) {
            CineLivePlayerHost(
                url = activeSource.url,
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
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (match.isLive) "Live stream unavailable right now" else "Starts ${match.formattedStartTime}",
                        color = LiveTokens.Muted,
                        fontSize = 13.sp
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .clickable { resolveGen++ }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text("Reload Stream", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "sf_info_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(LiveTokens.Card)
                        .border(1.dp, LiveTokens.Border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (match.team1Name.isNotBlank() && match.team2Name.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (match.team1Logo.isNotBlank()) AsyncImage(model = match.team1Logo, contentDescription = null, modifier = Modifier.size(30.dp))
                                Text(match.team1Name, color = LiveTokens.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("VS", color = LiveTokens.Muted, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp))
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                                Text(match.team2Name, color = LiveTokens.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
                                if (match.team2Logo.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    AsyncImage(model = match.team2Logo, contentDescription = null, modifier = Modifier.size(30.dp))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${match.league} · ${match.formattedStartTime}",
                            color = LiveTokens.Muted,
                            fontSize = 11.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (match.viewers > 0) {
                                Text("${match.viewers} watching", color = LiveTokens.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                text = "Refresh Feed",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LiveTokens.Chip)
                                    .border(1.dp, LiveTokens.Border, RoundedCornerShape(999.dp))
                                    .clickable { resolveGen++ }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (sources.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Quality & Servers", color = LiveTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(sources.size) { idx ->
                                    val s = sources[idx]
                                    val sel = idx == selectedIdx
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (sel) Color.White else LiveTokens.Chip)
                                            .border(1.dp, if (sel) Color.Transparent else LiveTokens.Border, RoundedCornerShape(999.dp))
                                            .clickable { selectedIdx = idx }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = s.title,
                                            color = if (sel) Color.Black else Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val upNext = relatedMatches.filter { it.id != match.id }
            if (upNext.isNotEmpty()) {
                item(key = "sf_more_hdr") {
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
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A1D24), LiveTokens.Card)
                )
            )
            .border(1.dp, LiveTokens.Border, RoundedCornerShape(18.dp))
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
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(12.dp))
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
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) Color.White else LiveTokens.Chip)
                                    .clickable { selectedSourceIdx = idx }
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
                        .clip(RoundedCornerShape(16.dp))
                        .background(LiveTokens.Card)
                        .border(1.dp, LiveTokens.Border, RoundedCornerShape(16.dp))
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
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LiveTokens.Chip)
                                            .border(1.dp, LiveTokens.Border, RoundedCornerShape(10.dp))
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
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (sel) Color.White else LiveTokens.Chip)
                                        .clickable { selectedIdx = idx }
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiveTokens.Card)
                            .clickable { onSelectHighlight(item) }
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
    var resumePositionMs by remember(url) { mutableLongStateOf(0L) }
    var isRecovering by remember(url) { mutableStateOf(false) }

    val player = remember(effectiveUrl, effectiveAudioUrl) {
        val isYtVideo = effectiveUrl.contains("googlevideo.com", ignoreCase = true)
        val isStreamFree = effectiveUrl.contains("strmfree.", ignoreCase = true) ||
            effectiveUrl.contains("streamfree.", ignoreCase = true)
        val okClient = if (isStreamFree) StreamFreeRepository.playerOkHttpClient else ZenkaiPlayerEngine.sharedOkHttpClient
        val headers = when {
            isYtVideo -> mapOf("User-Agent" to effectiveUa.ifBlank { "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip" })
            isStreamFree -> StreamFreeRepository.STREAM_HEADERS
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
            DefaultMediaSourceFactory(videoDataFactory).createMediaSource(MediaItem.fromUri(effectiveUrl))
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
                } else if (sources.size > 1 && selectedSourceIdx + 1 < sources.size) {
                    onSelectSource(selectedSourceIdx + 1)
                } else {
                    isBuffering = false
                    streamError = "Stream unavailable — try another source"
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
                        if (isFullscreen) {
                            IconButton(onClick = onBackClick, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Fullscreen", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, color = Color.White, fontSize = if (isFullscreen) 14.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (subtitle.isNotBlank()) {
                                Text(subtitle, color = Color(0xFFB8BCC8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (sources.size > 1) {
                            val activeLabel = sources.getOrNull(selectedSourceIdx)?.title?.ifBlank { "Stream" } ?: "Auto"
                            var showQualityMenu by remember { mutableStateOf(false) }
                            Box {
                                Text(
                                    text = activeLabel,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0x44FFFFFF))
                                        .clickable { showQualityMenu = true }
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

private fun formatKickoffTime(ms: Long): String {
    if (ms <= 0L) return "TBD"
    return runCatching {
        SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("TBD")
}
