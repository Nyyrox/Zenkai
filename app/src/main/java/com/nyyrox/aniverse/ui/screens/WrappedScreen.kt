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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.ActivityTimeStats
import com.nyyrox.aniverse.data.wrapped.WrappedAggregator
import com.nyyrox.aniverse.data.wrapped.WrappedAudio
import com.nyyrox.aniverse.data.wrapped.WrappedSlideType
import com.nyyrox.aniverse.data.wrapped.WrappedSnapshot
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.absoluteValue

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
    val audio = remember(context) { WrappedAudio(context) }

    var snapshot by remember { mutableStateOf<WrappedSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var pulseKey by remember { mutableIntStateOf(0) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        audio.pause()
    }
    DisposableEffect(audio) {
        onDispose { audio.release() }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        snapshot = runCatching { WrappedAggregator.buildSnapshot(context, vm) }.getOrNull()
        isLoading = false
        if (snapshot != null && !isMuted) {
            audio.start()
        }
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
                        ) {
                            audio.pause()
                            onBack()
                        }
                        .padding(3.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    color = WrappedPalette.Red,
                    trackColor = WrappedPalette.Line,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp)
                )
                Text("Preparing your Wrapped...", color = WrappedPalette.Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(40.dp))
        }
        return
    }

    val slides = remember(snap) { WrappedAggregator.buildSlides(snap) }
    val pagerState = rememberPagerState(initialPage = 0) { slides.size }
    val settledPage = pagerState.settledPage
    val isLastSlide = settledPage == slides.lastIndex
    val prog = remember { Animatable(0f) }

    // Reliable story timer: keyed on settledPage only so it never stalls mid-swipe
    LaunchedEffect(settledPage, slides.size) {
        val slide = slides[settledPage]
        prog.snapTo(0f)
        audio.play(slide.sfx)
        if (slide.sfx == "hit") {
            pulseKey++
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        if (settledPage >= slides.lastIndex) {
            prog.snapTo(1f)
            return@LaunchedEffect
        }
        val stepMs = 16L
        while (prog.value < 1f) {
            delay(stepMs)
            if (!isPaused && !pagerState.isScrollInProgress) {
                val nextVal = (prog.value + stepMs.toFloat() / slide.durationMs.toFloat()).coerceAtMost(1f)
                prog.snapTo(nextVal)
            }
        }
        if (!isPaused && !pagerState.isScrollInProgress && pagerState.settledPage == settledPage && settledPage < slides.lastIndex) {
            pagerState.animateScrollToPage(
                page = settledPage + 1,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
    }

    fun jumpTo(target: Int) {
        val clamped = target.coerceIn(0, slides.lastIndex)
        if (clamped == pagerState.currentPage && clamped == pagerState.settledPage) return
        scope.launch {
            pagerState.animateScrollToPage(
                page = clamped,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
        }
    }

    fun shareSummary() {
        audio.pause()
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

    val activeSlide = slides[settledPage]
    val activeCover = remember(activeSlide, snap) {
        when (activeSlide) {
            WrappedSlideType.TOP_MEDIUM, WrappedSlideType.ANIME, WrappedSlideType.SUMMARY ->
                snap.topAnimeCover.takeIf { it.isNotBlank() }
            WrappedSlideType.MOVIES_SHORTS ->
                snap.topMoviePoster.ifBlank { snap.shortsTopPoster }.takeIf { it.isNotBlank() }
            WrappedSlideType.READING ->
                snap.topMangaCover.ifBlank { snap.topNovelCover }.takeIf { it.isNotBlank() }
            WrappedSlideType.MUSIC ->
                snap.music.topTrackArtUrls.firstOrNull()?.takeIf { it.isNotBlank() }
            else -> null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WrappedPalette.Bg)
    ) {
        // Subtle drifting crimson backdrop + ghost kanji + optional blurred monochrome cover
        WrappedStoryBackdrop(
            kanji = activeSlide.kanji,
            coverUrl = activeCover,
            pulseKey = pulseKey
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── TOP STORY PROGRESS + HEADER (dedicated space, never overlaps) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    slides.forEachIndexed { idx, _ ->
                        val frac = when {
                            idx < settledPage -> 1f
                            idx == settledPage -> prog.value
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
                                    .background(if (idx == settledPage) WrappedPalette.Red else WrappedPalette.Text)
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
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (audio.hasAnyAudio) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                tint = WrappedPalette.Muted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        isMuted = !isMuted
                                        audio.setMuted(isMuted)
                                    }
                            )
                        }
                        if (!isLastSlide) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isPaused) "Resume" else "Pause",
                                tint = WrappedPalette.Muted,
                                modifier = Modifier
                                    .size(21.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        isPaused = !isPaused
                                        if (isPaused) audio.pause() else audio.resume()
                                    }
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
                                ) {
                                    audio.pause()
                                    onBack()
                                }
                        )
                    }
                }
            }

            // ── INSTA-STORY 3D CUBE PAGER ──
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                val slideType = slides[page]
                val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val isLeaving = pageOffset > 0f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            transformOrigin = TransformOrigin(if (isLeaving) 1f else 0f, 0.5f)
                            rotationY = (-pageOffset * 58f).coerceIn(-90f, 90f)
                            alpha = (1f - pageOffset.absoluteValue * 0.35f).coerceIn(0.35f, 1f)
                        }
                        .pointerInput(isLastSlide, settledPage) {
                            detectTapGestures(
                                onTap = { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    when {
                                        offset.x < w * 0.30f -> jumpTo(settledPage - 1)
                                        offset.x > w * 0.70f -> jumpTo(settledPage + 1)
                                    }
                                },
                                onPress = {
                                    if (!isLastSlide) {
                                        isPaused = true
                                        audio.pause()
                                        tryAwaitRelease()
                                        isPaused = false
                                        audio.resume()
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        WrappedSlideBody(
                            slideType = slideType,
                            s = snap,
                            onReplay = { jumpTo(0) },
                            onShare = { shareSummary() },
                            onClose = {
                                audio.pause()
                                onBack()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedStoryBackdrop(
    kanji: String,
    coverUrl: String?,
    pulseKey: Int
) {
    val drift by rememberInfiniteTransition(label = "drift").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Reverse),
        label = "driftVal"
    )
    val flash = remember { Animatable(1f) }
    LaunchedEffect(pulseKey) {
        if (pulseKey > 0) {
            flash.animateTo(2.4f, tween(80))
            flash.animateTo(1f, tween(320))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WrappedPalette.Bg)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            WrappedPalette.Red.copy(alpha = (0.14f * flash.value).coerceAtMost(0.45f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * (0.82f - 0.12f * drift), size.height * (0.16f + 0.10f * drift)),
                        radius = size.width * 0.85f
                    )
                )
            }
    ) {
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.52f)
                    .alpha(0.18f)
                    .blur(22.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.54f)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, WrappedPalette.Bg)
                        )
                    )
            )
        }

        Text(
            text = kanji,
            fontSize = 230.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            style = TextStyle(
                color = WrappedPalette.Red.copy(alpha = 0.22f),
                drawStyle = Stroke(width = 2.5f)
            ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 28.dp, y = 70.dp)
        )
    }
}

@Composable
private fun WrappedSlideBody(
    slideType: WrappedSlideType,
    s: WrappedSnapshot,
    onReplay: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit
) {
    when (slideType) {
        WrappedSlideType.INTRO -> {
            Eyebrow("YOUR YEAR IN REVIEW")
            Spacer(Modifier.height(18.dp))
            if (s.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = s.avatarUrl,
                    contentDescription = s.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(WrappedPalette.Line)
                )
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text = s.displayName,
                color = WrappedPalette.Text,
                fontSize = 38.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 42.sp,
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
            Spacer(Modifier.height(26.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol(
                    if (s.isOgMember) "STATUS" else "ACCOUNT",
                    if (s.isOgMember) "Day-One OG" else s.memberSinceLabel,
                    accent = s.isOgMember
                )
                MetricCol("LEVEL", "${s.level}")
                MetricCol("STREAK", "${s.longestStreak}d")
            }
        }

        WrappedSlideType.TOTAL_TIME -> {
            Eyebrow("TIME IN ZENKAI")
            Spacer(Modifier.height(12.dp))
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
                Text("+ $mins minutes", color = WrappedPalette.Red, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(s.timeComparison, color = WrappedPalette.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(26.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
            Spacer(Modifier.height(14.dp))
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
            Spacer(Modifier.height(18.dp))
            if (s.mediaOnlyShares.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(WrappedPalette.Line)
                ) {
                    s.mediaOnlyShares.forEachIndexed { idx, ms ->
                        Box(
                            modifier = Modifier
                                .weight(ms.ratio.coerceAtLeast(0.05f))
                                .fillMaxHeight()
                                .background(if (idx == 0) WrappedPalette.Red else WrappedPalette.Text.copy(alpha = (0.75f - idx * 0.2f).coerceAtLeast(0.25f)))
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            Text(
                text = "Most of your watched & read hours lived in ${s.primaryMedium}.",
                color = WrappedPalette.Muted,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }

        WrappedSlideType.ANIME -> {
            Eyebrow("TOP ANIME")
            Spacer(Modifier.height(16.dp))
            if (s.topAnimeCover.isNotBlank()) {
                AsyncImage(
                    model = s.topAnimeCover,
                    contentDescription = s.topAnimeTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(156.dp)
                        .height(220.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(WrappedPalette.Line)
                )
                Spacer(Modifier.height(18.dp))
            }
            Text(
                text = s.topAnimeTitle.ifBlank { "Your Watchlist" },
                color = WrappedPalette.Text,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 34.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (s.topAnimeEpisodes > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Ep ${s.topAnimeEpisodes}",
                    color = WrappedPalette.Red,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("EPISODES TRACKED", "${s.animeEpisodesWatched}", accent = true)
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
            Text("Top genres across your library.", color = WrappedPalette.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(26.dp))
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                s.topGenres.take(3).forEachIndexed { i, g ->
                    StatBarRow(
                        label = "${i + 1}. ${g.name}",
                        value = "${g.percent}%",
                        fraction = (g.percent / 100f).coerceIn(0.06f, 1f),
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
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(16.dp))
                MediaMiniRow("LAST FEATURE", s.topMovieTitle, s.topMoviePoster)
            }
            if (s.shortsTopTitle.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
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
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("TITLES", "${s.mangaReadCount + s.novelReadCount}", accent = true)
                MetricCol("BOOKMARKS", "${s.mangaBookmarksCount}")
                MetricCol("NOVELS", "${s.novelReadCount}")
            }
            if (s.topMangaTitle.isNotBlank()) {
                Spacer(Modifier.height(22.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(16.dp))
                MediaMiniRow("TOP MANGA", s.topMangaTitle, s.topMangaCover)
            }
            if (s.topNovelTitle.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                MediaMiniRow("TOP NOVEL", s.topNovelTitle, s.topNovelCover)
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
                                .size(72.dp)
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
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (s.music.topArtistPlays > 0) {
                    Text("${s.music.topArtistPlays} plays", color = WrappedPalette.Muted, fontSize = 13.sp)
                }
                Spacer(Modifier.height(22.dp))
            }
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("SONGS PLAYED", "${s.music.totalPlaysLogged}", accent = true)
                MetricCol("LIKED", "${s.music.favoritesCount}")
                MetricCol("PLAYLISTS", "${s.music.playlistsCount}")
            }
        }

        WrappedSlideType.ASCENSION -> {
            Eyebrow("ASCENSION & STREAK")
            Spacer(Modifier.height(12.dp))
            Text(
                text = "LVL ${s.level}",
                color = WrappedPalette.Text,
                fontSize = 64.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp
            )
            Text(
                text = s.rankTitle.uppercase(),
                color = WrappedPalette.Red,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.height(26.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("TOTAL XP", "${s.totalXp}", accent = true)
                MetricCol("BEST STREAK", "${s.longestStreak}d")
                MetricCol("TAGS", "${s.unlockedTagCount}")
            }
        }

        WrappedSlideType.COMMUNITY -> {
            Eyebrow("STANDING")
            Spacer(Modifier.height(16.dp))
            if (s.leaderboardRank != null) {
                val rankAnim = remember(s.leaderboardRank) { Animatable(50f) }
                LaunchedEffect(s.leaderboardRank) {
                    rankAnim.animateTo(s.leaderboardRank.toFloat(), tween(900, easing = FastOutSlowInEasing))
                }
                Text(
                    text = "#${rankAnim.value.toInt()}",
                    color = WrappedPalette.Red,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Global rank among top ${s.leaderboardSize} members",
                    color = WrappedPalette.Muted,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(22.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(16.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("BADGES OWNED", "${s.ownedBadgesCount}", accent = true)
                MetricCol(
                    "ACHIEVEMENTS",
                    if (s.totalAchievementsCount > 0) "${s.claimedAchievementsCount}/${s.totalAchievementsCount}" else "${s.claimedAchievementsCount}"
                )
                MetricCol("COINS", "${s.coinBalance}")
            }
            if (s.rarestBadgeName.isNotBlank()) {
                Spacer(Modifier.height(18.dp))
                Text("RAREST BADGE", color = WrappedPalette.Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(4.dp))
                Text(s.rarestBadgeName, color = WrappedPalette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        WrappedSlideType.PERSONA -> {
            Eyebrow("YOUR ZENKAI PERSONA")
            Spacer(Modifier.height(18.dp))
            Text(
                text = s.personaTitle,
                color = WrappedPalette.Text,
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 50.sp
            )
            Spacer(Modifier.height(12.dp))
            Box(Modifier.width(44.dp).height(3.dp).background(WrappedPalette.Red))
            Spacer(Modifier.height(16.dp))
            Text(
                text = s.personaSubtitle,
                color = WrappedPalette.Muted,
                fontSize = 16.sp,
                lineHeight = 24.sp
            )
        }

        WrappedSlideType.SUMMARY -> {
            Eyebrow("ZENKAI ${s.year} WRAPPED")
            Spacer(Modifier.height(10.dp))
            Text(
                text = s.personaTitle,
                color = WrappedPalette.Text,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "@${s.username} · Level ${s.level} · ${s.rankTitle}",
                color = WrappedPalette.Red,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(12.dp))
            SummaryLine("TIME SPENT", ActivityTimeStats.formatDuration(s.totalSeconds))
            SummaryLine("PRIMARY WORLD", s.primaryMedium)
            if (s.topAnimeTitle.isNotBlank()) SummaryLine("TOP ANIME", s.topAnimeTitle)
            if (s.music.topArtist.isNotBlank()) SummaryLine("TOP ARTIST", s.music.topArtist)
            SummaryLine("BEST STREAK", "${s.longestStreak} days")
            if (s.leaderboardRank != null) SummaryLine("GLOBAL RANK", "#${s.leaderboardRank}")
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onReplay() }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Replay", tint = WrappedPalette.Muted, modifier = Modifier.size(16.dp))
                    Text("Replay", color = WrappedPalette.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onShare() }
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share", tint = WrappedPalette.Red, modifier = Modifier.size(16.dp))
                    Text("Share 9:16 Card", color = WrappedPalette.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Done",
                    color = WrappedPalette.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onClose() }
                )
            }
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
            letterSpacing = 1.sp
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
                    .width(46.dp)
                    .height(64.dp)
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
    val h = 1920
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
    val kanjiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#33E50914")
        style = Paint.Style.STROKE
        strokeWidth = 4f
        textSize = 460f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    c.drawText("運命", w - 580f, 520f, kanjiPaint)

    c.drawRect(RectF(88f, 160f, 180f, 168f), red)
    muted.textSize = 28f
    c.drawText("ZENKAI ${s.year} WRAPPED", 88f, 232f, muted)

    white.textSize = 96f
    c.drawText(s.personaTitle.take(20), 88f, 760f, white)

    val redText = Paint(muted).apply {
        color = AndroidColor.parseColor("#E50914")
        textSize = 32f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    c.drawText("@${s.username}  |  LVL ${s.level}  |  ${s.rankTitle.uppercase()}", 88f, 835f, redText)

    c.drawLine(88f, 910f, w - 88f, 910f, line)

    val rows = buildList {
        add("TIME SPENT" to ActivityTimeStats.formatDuration(s.totalSeconds))
        add("PRIMARY WORLD" to s.primaryMedium)
        if (s.topAnimeTitle.isNotBlank()) add("TOP ANIME" to s.topAnimeTitle.take(26))
        if (s.music.topArtist.isNotBlank()) add("TOP ARTIST" to s.music.topArtist.take(26))
        add("BEST STREAK" to "${s.longestStreak} days")
        if (s.leaderboardRank != null) add("GLOBAL RANK" to "#${s.leaderboardRank}")
    }

    var y = 1020f
    rows.forEach { (k, v) ->
        muted.textSize = 26f
        c.drawText(k, 88f, y, muted)
        white.textSize = 48f
        c.drawText(v, 88f, y + 60f, white)
        y += 132f
    }

    c.drawLine(88f, h - 180f, w - 88f, h - 180f, line)
    muted.textSize = 26f
    c.drawText("ZENKAI · @${s.username}", 88f, h - 110f, muted)

    val dir = File(context.cacheDir, "wrapped_share").apply { mkdirs() }
    val outFile = File(dir, "zenkai_wrapped_${s.year}.png")
    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
    bmp.recycle()
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
}.getOrNull()
