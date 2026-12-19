package com.nyyrox.aniverse.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.ActivityTimeStats
import com.nyyrox.aniverse.data.wrapped.WrappedAggregator
import com.nyyrox.aniverse.data.wrapped.WrappedSlideType
import com.nyyrox.aniverse.data.wrapped.WrappedSnapshot
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private object WrappedPalette {
    val Bg = Color(0xFF050506)
    val Text = Color(0xFFF5F5F7)
    val Muted = Color(0xFF8C8C93)
    val Line = Color(0xFF232327)
    val Red = Color(0xFFE50914)
}

@Composable
fun WrappedScreen(
    vm: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var snapshot by remember { mutableStateOf<WrappedSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isPaused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isLoading = true
        snapshot = runCatching { WrappedAggregator.buildSnapshot(context, vm) }.getOrNull()
        isLoading = false
    }

    val snap = snapshot
    if (isLoading || snap == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(WrappedPalette.Bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WRAPPED",
                    color = WrappedPalette.Muted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close",
                    tint = WrappedPalette.Text,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onBack() }
                        .padding(3.dp)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CircularProgressIndicator(
                    color = WrappedPalette.Red,
                    trackColor = WrappedPalette.Line,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "Preparing your Wrapped...",
                    color = WrappedPalette.Muted,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(40.dp))
        }
        return
    }

    val slides = remember(snap) { WrappedAggregator.buildSlides(snap) }
    val pagerState = rememberPagerState(initialPage = 0) { slides.size }
    val currentPage = pagerState.currentPage
    val isLastSlide = currentPage == slides.lastIndex

    val progressAnim = remember { Animatable(0f) }
    LaunchedEffect(currentPage, isPaused, slides.size) {
        if (isLastSlide) {
            progressAnim.snapTo(1f)
            return@LaunchedEffect
        }
        if (isPaused) return@LaunchedEffect
        if (progressAnim.value >= 0.99f) progressAnim.snapTo(0f)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = ((1f - progressAnim.value) * 6000f).toInt().coerceAtLeast(300))
        )
        if (!isPaused && pagerState.currentPage < slides.lastIndex) {
            progressAnim.snapTo(0f)
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        }
    }

    LaunchedEffect(currentPage) {
        progressAnim.snapTo(0f)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun shareSummary() {
        scope.launch {
            val uri = withContext(Dispatchers.IO) { createShareCardUri(context, snap) }
            if (uri != null) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "My Zenkai ${snap.year} Wrapped — ${snap.personaTitle} (${ActivityTimeStats.formatDuration(snap.totalSeconds)})"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share Zenkai Wrapped"))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WrappedPalette.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ── TOP CHROME: Segmented progress + header (dedicated space, never overlaps) ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                slides.forEachIndexed { idx, _ ->
                    val frac = when {
                        idx < currentPage -> 1f
                        idx == currentPage -> progressAnim.value
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(WrappedPalette.Line)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(frac.coerceIn(0f, 1f))
                                .background(if (idx == currentPage) WrappedPalette.Red else WrappedPalette.Text)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ZENKAI",
                        color = WrappedPalette.Text,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "${snap.year}",
                        color = WrappedPalette.Red,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (!isLastSlide) {
                        Icon(
                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isPaused) "Resume" else "Pause",
                            tint = WrappedPalette.Muted,
                            modifier = Modifier
                                .size(22.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { isPaused = !isPaused }
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = WrappedPalette.Text,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onBack() }
                    )
                }
            }
        }

        // ── MIDDLE CONTENT: Responsive story pager ──
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            val slideType = slides[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLastSlide) {
                        detectTapGestures(
                            onPress = {
                                if (!isLastSlide) {
                                    isPaused = true
                                    tryAwaitRelease()
                                    isPaused = false
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    WrappedSlideBody(slideType = slideType, s = snap)
                }
            }
        }

        // ── BOTTOM NAVIGATION BAR: Borderless monochrome actions (never overlaps) ──
        HorizontalDivider(color = WrappedPalette.Line, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left slot
            if (currentPage > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        scope.launch {
                            pagerState.animateScrollToPage(currentPage - 1)
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous", tint = WrappedPalette.Muted, modifier = Modifier.size(16.dp))
                    Text("Prev", color = WrappedPalette.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                Text(
                    text = "${currentPage + 1}/${slides.size}",
                    color = WrappedPalette.Muted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Center counter
            if (currentPage > 0 && !isLastSlide) {
                Text(
                    text = "${currentPage + 1}/${slides.size}",
                    color = WrappedPalette.Muted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            } else if (isLastSlide) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        scope.launch {
                            pagerState.animateScrollToPage(0)
                        }
                    }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Replay", tint = WrappedPalette.Muted, modifier = Modifier.size(16.dp))
                    Text("Replay", color = WrappedPalette.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Right slot
            if (isLastSlide) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { shareSummary() }
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share", tint = WrappedPalette.Red, modifier = Modifier.size(16.dp))
                    Text("Share", color = WrappedPalette.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        scope.launch {
                            pagerState.animateScrollToPage(currentPage + 1)
                        }
                    }
                ) {
                    Text("Next", color = WrappedPalette.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next", tint = WrappedPalette.Red, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun WrappedSlideBody(slideType: WrappedSlideType, s: WrappedSnapshot) {
    when (slideType) {
        WrappedSlideType.INTRO -> {
            Eyebrow("YOUR YEAR IN REVIEW")
            Spacer(Modifier.height(20.dp))
            if (s.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = s.avatarUrl,
                    contentDescription = s.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(WrappedPalette.Line)
                )
                Spacer(Modifier.height(18.dp))
            }
            Text(
                text = s.displayName,
                color = WrappedPalette.Text,
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 40.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "@${s.username}",
                color = WrappedPalette.Muted,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.height(28.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCol(if (s.isOgMember) "STATUS" else "ACCOUNT", if (s.isOgMember) "Day-One OG" else s.memberSinceLabel, accent = s.isOgMember)
                MetricCol("LEVEL", "${s.level}")
                MetricCol("STREAK", "${s.longestStreak}d")
            }
        }

        WrappedSlideType.TOTAL_TIME -> {
            Eyebrow("TIME IN ZENKAI")
            Spacer(Modifier.height(14.dp))
            val hours = (s.totalSeconds / 3600L).toInt()
            val mins = ((s.totalSeconds % 3600L) / 60L).toInt()
            val anim = remember(s.totalSeconds) { Animatable(0f) }
            LaunchedEffect(s.totalSeconds) {
                anim.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
            }
            Text(
                text = if (hours > 0) "${(hours * anim.value).toInt()}h" else "${(mins * anim.value).toInt()}m",
                color = WrappedPalette.Text,
                fontSize = 68.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp
            )
            if (hours > 0 && mins > 0) {
                Text(
                    text = "+ $mins minutes",
                    color = WrappedPalette.Red,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(s.timeComparison, color = WrappedPalette.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(30.dp))
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                s.mediumShares.forEach { share ->
                    StatBarRow(
                        label = share.label,
                        value = ActivityTimeStats.formatDuration(share.seconds),
                        fraction = share.ratio,
                        highlight = share.label == s.primaryMedium
                    )
                }
            }
        }

        WrappedSlideType.TOP_MEDIUM -> {
            Eyebrow("PRIMARY WORLD")
            Spacer(Modifier.height(16.dp))
            Text(
                text = s.primaryMedium.uppercase(),
                color = WrappedPalette.Red,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = s.primaryMediumTitle,
                color = WrappedPalette.Text,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 46.sp
            )
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Most of your hours lived in ${s.primaryMedium}. Everything else was just the side quest.",
                color = WrappedPalette.Muted,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }

        WrappedSlideType.ANIME -> {
            Eyebrow("ANIME")
            Spacer(Modifier.height(16.dp))
            if (s.topAnimeCover.isNotBlank()) {
                AsyncImage(
                    model = s.topAnimeCover,
                    contentDescription = s.topAnimeTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(128.dp)
                        .height(182.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(WrappedPalette.Line)
                )
                Spacer(Modifier.height(18.dp))
            }
            Text(
                text = s.topAnimeTitle.ifBlank { "Your Watchlist" },
                color = WrappedPalette.Text,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 32.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (s.topAnimeEpisodes > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Reached episode ${s.topAnimeEpisodes}",
                    color = WrappedPalette.Red,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(24.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("EPISODES", "${s.animeEpisodesWatched}", accent = true)
                MetricCol("COMPLETED", "${s.watchlistCompleted}")
                MetricCol("WATCHLIST", "${s.watchlistTotal}")
            }
        }

        WrappedSlideType.GENRES -> {
            Eyebrow("GENRE DNA")
            Spacer(Modifier.height(12.dp))
            Text(
                text = s.topGenres.firstOrNull()?.name ?: "Action",
                color = WrappedPalette.Text,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(4.dp))
            Text("Led your taste across Zenkai.", color = WrappedPalette.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(28.dp))
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                s.topGenres.forEachIndexed { i, g ->
                    StatBarRow(
                        label = "${i + 1}. ${g.name}",
                        value = "${g.percent}%",
                        fraction = (g.percent / 100f).coerceIn(0.05f, 1f),
                        highlight = i == 0
                    )
                }
            }
        }

        WrappedSlideType.MOVIES_SHORTS -> {
            Eyebrow("MOVIES, SERIES & SHORTS")
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("MOVIES", "${s.moviesWatchedCount}", accent = s.moviesWatchedCount > 0)
                MetricCol("SERIES", "${s.seriesWatchedCount}")
                MetricCol("SHORTS", "${s.shortsStartedCount}")
            }
            if (s.topMovieTitle.isNotBlank()) {
                Spacer(Modifier.height(26.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(18.dp))
                MediaMiniRow("LAST FEATURE", s.topMovieTitle, s.topMoviePoster)
            }
            if (s.shortsTopTitle.isNotBlank()) {
                Spacer(Modifier.height(18.dp))
                MediaMiniRow("TOP SHORT DRAMA", "${s.shortsTopTitle} (${s.shortsEpisodesSum} eps)", s.shortsTopPoster)
            }
        }

        WrappedSlideType.READING -> {
            Eyebrow("READING ROOM")
            Spacer(Modifier.height(14.dp))
            Text(
                text = ActivityTimeStats.formatDuration(s.mangaSeconds + s.novelSeconds),
                color = WrappedPalette.Text,
                fontSize = 52.sp,
                fontWeight = FontWeight.Black
            )
            Text("spent across manga & novels", color = WrappedPalette.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("MANGA", "${s.mangaReadCount}", accent = s.mangaReadCount >= s.novelReadCount)
                MetricCol("BOOKMARKS", "${s.mangaBookmarksCount}")
                MetricCol("NOVELS", "${s.novelReadCount}")
            }
            if (s.topMangaTitle.isNotBlank()) {
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(16.dp))
                MediaMiniRow("RECENT MANGA", s.topMangaTitle, s.topMangaCover)
            }
            if (s.topNovelTitle.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                MediaMiniRow("RECENT NOVEL", s.topNovelTitle, s.topNovelCover)
            }
        }

        WrappedSlideType.MUSIC -> {
            Eyebrow("SOUNDTRACK")
            Spacer(Modifier.height(16.dp))
            if (s.music.topTrackArtUrls.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    s.music.topTrackArtUrls.take(3).forEach { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(WrappedPalette.Line)
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
            if (s.music.topArtist.isNotBlank()) {
                Text("TOP ARTIST", color = WrappedPalette.Red, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.music.topArtist,
                    color = WrappedPalette.Text,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (s.music.topArtistPlays > 0) {
                    Text("${s.music.topArtistPlays} plays logged", color = WrappedPalette.Muted, fontSize = 13.sp)
                }
                Spacer(Modifier.height(24.dp))
            }
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("LIKED", "${s.music.favoritesCount}", accent = true)
                MetricCol("PLAYLISTS", "${s.music.playlistsCount}")
                MetricCol("QUALITY", s.music.preferredQuality)
            }
        }

        WrappedSlideType.ASCENSION -> {
            Eyebrow("ASCENSION & STREAK")
            Spacer(Modifier.height(14.dp))
            Text(
                text = "LVL ${s.level}",
                color = WrappedPalette.Text,
                fontSize = 62.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp
            )
            Text(
                text = "${s.rankTitle.uppercase()} · ${s.highestTagTitle}",
                color = WrappedPalette.Red,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(28.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("TOTAL XP", "${s.totalXp}", accent = true)
                MetricCol("BEST STREAK", "${s.longestStreak}d")
                MetricCol("TAGS", "${s.unlockedTagCount}")
            }
        }

        WrappedSlideType.COMMUNITY -> {
            Eyebrow("STANDING & COLLECTION")
            Spacer(Modifier.height(18.dp))
            if (s.leaderboardRank != null) {
                Text(
                    text = "#${s.leaderboardRank}",
                    color = WrappedPalette.Red,
                    fontSize = 60.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Global rank among top ${s.leaderboardSize} members",
                    color = WrappedPalette.Muted,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(18.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("BADGES", "${s.ownedBadgesCount}", accent = true)
                MetricCol("CLAIMED", if (s.totalAchievementsCount > 0) "${s.claimedAchievementsCount}/${s.totalAchievementsCount}" else "${s.claimedAchievementsCount}")
                MetricCol("COINS", "${s.coinBalance}")
            }
            if (s.rarestBadgeName.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                Text("RAREST BADGE", color = WrappedPalette.Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(4.dp))
                Text(s.rarestBadgeName, color = WrappedPalette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        WrappedSlideType.PERSONA -> {
            Eyebrow("YOUR ZENKAI PERSONA")
            Spacer(Modifier.height(20.dp))
            Text(
                text = s.personaTitle,
                color = WrappedPalette.Text,
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 48.sp
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(3.dp)
                    .background(WrappedPalette.Red)
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = s.personaSubtitle,
                color = WrappedPalette.Muted,
                fontSize = 16.sp,
                lineHeight = 24.sp
            )
        }

        WrappedSlideType.SUMMARY -> {
            Eyebrow("ZENKAI ${s.year} WRAPPED")
            Spacer(Modifier.height(12.dp))
            Text(
                text = s.personaTitle,
                color = WrappedPalette.Text,
                fontSize = 32.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "@${s.username} · Level ${s.level} · ${s.rankTitle}",
                color = WrappedPalette.Red,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(16.dp))
            SummaryLine("TIME SPENT", ActivityTimeStats.formatDuration(s.totalSeconds))
            SummaryLine("PRIMARY WORLD", s.primaryMedium)
            SummaryLine("TOP ANIME", s.topAnimeTitle.ifBlank { "-" })
            SummaryLine("TOP GENRE", s.topGenres.firstOrNull()?.name ?: "-")
            if (s.music.topArtist.isNotBlank()) SummaryLine("TOP ARTIST", s.music.topArtist)
            SummaryLine("LONGEST STREAK", "${s.longestStreak} days")
            if (s.leaderboardRank != null) SummaryLine("GLOBAL RANK", "#${s.leaderboardRank}")
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Tap Share below to export your summary card.",
                color = WrappedPalette.Muted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun Eyebrow(text: String) {
    Text(
        text = text,
        color = WrappedPalette.Red,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp
    )
}

@Composable
private fun MetricCol(label: String, value: String, accent: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = WrappedPalette.Muted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.2.sp
        )
        Text(
            text = value,
            color = if (accent) WrappedPalette.Red else WrappedPalette.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatBarRow(label: String, value: String, fraction: Float, highlight: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (highlight) WrappedPalette.Text else WrappedPalette.Muted,
                fontSize = 13.sp,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = if (highlight) WrappedPalette.Red else WrappedPalette.Text,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(WrappedPalette.Line)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .background(if (highlight) WrappedPalette.Red else WrappedPalette.Text)
            )
        }
    }
}

@Composable
private fun MediaMiniRow(kicker: String, title: String, imageUrl: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(44.dp)
                    .height(62.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(WrappedPalette.Line)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(kicker, color = WrappedPalette.Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.2.sp)
            Text(title, color = WrappedPalette.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = WrappedPalette.Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            color = WrappedPalette.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

private fun createShareCardUri(context: android.content.Context, s: WrappedSnapshot) = runCatching {
    val w = 1080
    val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(AndroidColor.parseColor("#050506"))

    val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#E50914") }
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#F5F5F7")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#8C8C93")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#232327")
        strokeWidth = 2f
    }

    c.drawRect(RectF(80f, 80f, 160f, 86f), red)
    muted.textSize = 26f
    c.drawText("ZENKAI ${s.year} WRAPPED", 80f, 145f, muted)

    white.textSize = 84f
    c.drawText(s.personaTitle.take(22), 80f, 260f, white)

    val redText = Paint(muted).apply {
        color = AndroidColor.parseColor("#E50914")
        textSize = 30f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    c.drawText("@${s.username}  |  LVL ${s.level}  |  ${s.rankTitle.uppercase()}", 80f, 325f, redText)

    c.drawLine(80f, 385f, w - 80f, 385f, line)

    val rows = buildList {
        add("TIME SPENT" to ActivityTimeStats.formatDuration(s.totalSeconds))
        add("PRIMARY WORLD" to s.primaryMedium)
        add("TOP ANIME" to s.topAnimeTitle.ifBlank { "-" }.take(28))
        add("TOP GENRE" to (s.topGenres.firstOrNull()?.name ?: "-"))
        if (s.music.topArtist.isNotBlank()) add("TOP ARTIST" to s.music.topArtist.take(28))
        add("LONGEST STREAK" to "${s.longestStreak} days")
        if (s.leaderboardRank != null) add("GLOBAL RANK" to "#${s.leaderboardRank}")
    }

    var y = 485f
    rows.forEach { (k, v) ->
        muted.textSize = 26f
        c.drawText(k, 80f, y, muted)
        white.textSize = 44f
        c.drawText(v, 80f, y + 54f, white)
        y += 118f
    }

    c.drawLine(80f, h - 140f, w - 80f, h - 140f, line)
    muted.textSize = 24f
    c.drawText("Zenkai · Personalized Summary", 80f, h - 85f, muted)

    val dir = File(context.cacheDir, "wrapped_share").apply { mkdirs() }
    val outFile = File(dir, "zenkai_wrapped_${s.year}.png")
    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
    bmp.recycle()
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
}.getOrNull()
