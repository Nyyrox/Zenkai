package com.nyyrox.aniverse.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.ActivityTimeStats
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.data.supabase.SupabaseRepository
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
    var loadPercent by remember { mutableIntStateOf(0) }
    var hasStarted by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(audio.isMuted) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        audio.pause()
    }
    DisposableEffect(audio) {
        onDispose { audio.release() }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        loadPercent = 4
        val ticker = launch {
            while (loadPercent < 92) {
                delay(45L)
                loadPercent = (loadPercent + (1..4).random()).coerceAtMost(92)
            }
        }
        val built = runCatching { WrappedAggregator.buildSnapshot(context, vm) }.getOrNull()
        ticker.cancel()
        while (loadPercent < 100) {
            loadPercent = (loadPercent + 4).coerceAtMost(100)
            delay(18L)
        }
        snapshot = built
        delay(120L)
        isLoading = false
    }

    fun exitWrapped() {
        audio.fadeOutOnExit { onBack() }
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
                        .size(26.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { exitWrapped() }
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "$loadPercent%",
                    color = WrappedPalette.Text,
                    fontSize = 54.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.5).sp
                )
                Box(
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(WrappedPalette.Line)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((loadPercent / 100f).coerceIn(0.02f, 1f))
                            .background(WrappedPalette.Red)
                    )
                }
                Text(
                    text = when {
                        loadPercent < 30 -> "Reading local history..."
                        loadPercent < 65 -> "Syncing server stats..."
                        loadPercent < 95 -> "Building your story..."
                        else -> "Ready"
                    },
                    color = WrappedPalette.Muted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(Modifier.height(40.dp))
        }
        return
    }

    // ── TAP TO BEGIN GATE (starts audio + audio focus cleanly) ──
    if (!hasStarted) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WrappedPalette.Bg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    hasStarted = true
                    audio.start()
                }
        ) {
            DuotoneCoverTop(
                coverUrl = snap.topAnimeCover.ifBlank { snap.avatarUrl },
                heightFraction = 0.62f
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ZENKAI ${snap.year}",
                        color = WrappedPalette.Red,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close",
                        tint = WrappedPalette.Text,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { exitWrapped() }
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Your ${snap.year}\nWrapped",
                        color = WrappedPalette.Text,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 50.sp
                    )
                    Text(
                        text = "@${snap.username}",
                        color = WrappedPalette.Muted,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(WrappedPalette.Red)
                        )
                        Text(
                            text = "Tap to begin",
                            color = WrappedPalette.Text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        return
    }

    val slides = remember(snap) { WrappedAggregator.buildSlides(snap) }
    val pagerState = rememberPagerState(initialPage = 0) { slides.size }
    val settledPage = pagerState.settledPage
    val isLastSlide = settledPage == slides.lastIndex
    val prog = remember { Animatable(0f) }
    val shareCardLayer = rememberGraphicsLayer()
    var showShareMenu by remember { mutableStateOf(false) }
    var shareStatusMsg by remember { mutableStateOf<String?>(null) }
    var isSharingBusy by remember { mutableStateOf(false) }

    LaunchedEffect(settledPage, slides.size) {
        val slide = slides[settledPage]
        prog.snapTo(0f)
        audio.onSlideChanged(slide, settledPage)
        if (slide.sfx == "hit") {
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
                prog.snapTo((prog.value + stepMs.toFloat() / slide.durationMs.toFloat()).coerceAtMost(1f))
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

    suspend fun renderShareUri(): android.net.Uri? {
        return runCatching {
            val bmp = shareCardLayer.toImageBitmap().asAndroidBitmap()
            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "wrapped_share").apply { mkdirs() }
                val out = File(dir, "zenkai_wrapped_${snap.year}.png")
                FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
            }
        }.getOrNull()
    }

    fun shareCard() {
        audio.play("shutter")
        audio.fadeOutOnExit()
        showShareMenu = false
        scope.launch {
            val uri = renderShareUri()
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

    fun postWrappedToHub() {
        if (isSharingBusy) return
        val userId = vm.userProfile.id?.takeIf { it.isNotBlank() }
        if (userId == null) {
            shareStatusMsg = "Sign in to post to Community"
            showShareMenu = false
            return
        }
        isSharingBusy = true
        shareStatusMsg = "Posting to Community..."
        showShareMenu = false
        scope.launch {
            val uri = renderShareUri()
            val token = SupabaseRepository().getValidAuthToken(false).orEmpty()
            if (uri == null || token.isBlank()) {
                shareStatusMsg = "Could not post right now"
                isSharingBusy = false
                return@launch
            }
            val uploaded = HubRepository.uploadMedia(context, uri, token).getOrNull()
            val bodyText = buildString {
                append("Check your Wrapped! My Zenkai ${snap.year} Wrapped:\n")
                append("Persona: ${snap.personaTitle}\n")
                append("Time Spent: ${ActivityTimeStats.formatDuration(snap.totalSeconds)}\n")
                if (snap.topAnimeTitle.isNotBlank()) append("Top Anime: ${snap.topAnimeTitle}\n")
                if (snap.music.topArtist.isNotBlank()) append("Top Artist: ${snap.music.topArtist}\n")
                append("Level ${snap.level} · ${snap.rankTitle} · ${snap.longestStreak}d streak")
            }
            val created = HubRepository.createPostWithResult(
                token = token,
                tag = "Wrapped",
                title = "My Zenkai ${snap.year} Wrapped — ${snap.personaTitle}",
                body = bodyText,
                mediaUrls = listOfNotNull(uploaded)
            )
            shareStatusMsg = if (created.isSuccess) "Posted to Community Hub" else "Post failed — try again"
            isSharingBusy = false
        }
    }

    fun shareWrappedToChat() {
        if (isSharingBusy) return
        val userId = vm.userProfile.id?.takeIf { it.isNotBlank() }
        if (userId == null) {
            shareStatusMsg = "Sign in to share in Chat"
            showShareMenu = false
            return
        }
        isSharingBusy = true
        shareStatusMsg = "Sharing to Chat..."
        showShareMenu = false
        scope.launch {
            val msg = buildString {
                append("Check your Wrapped! Zenkai ${snap.year}: ")
                append("${snap.personaTitle} | ${ActivityTimeStats.formatDuration(snap.totalSeconds)}")
                if (snap.topAnimeTitle.isNotBlank()) append(" | Top: ${snap.topAnimeTitle}")
                append(" | Lvl ${snap.level}")
            }
            val res = SupabaseRepository().sendCommunityMessage(
                channel = "general",
                messageText = msg,
                profile = vm.userProfile
            )
            shareStatusMsg = if (res.isSuccess) "Shared in Community Chat" else "Could not send message"
            isSharingBusy = false
        }
    }

    val activeSlide = slides[settledPage]
    val activeCover = remember(activeSlide, snap) {
        when (activeSlide) {
            WrappedSlideType.INTRO -> snap.avatarUrl.ifBlank { snap.topAnimeCover }
            WrappedSlideType.TOTAL_TIME,
            WrappedSlideType.TOP_MEDIUM,
            WrappedSlideType.ANIME,
            WrappedSlideType.GENRES,
            WrappedSlideType.ASCENSION,
            WrappedSlideType.COMMUNITY,
            WrappedSlideType.PERSONA,
            WrappedSlideType.SUMMARY -> snap.topAnimeCover
            WrappedSlideType.MOVIES_SHORTS -> snap.topMoviePoster.ifBlank { snap.shortsTopPoster }
            WrappedSlideType.READING -> snap.topMangaCover.ifBlank { snap.topNovelCover }
            WrappedSlideType.MUSIC -> snap.music.topTrackArtUrls.firstOrNull().orEmpty()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WrappedPalette.Bg)
    ) {
        // Clean duotone crimson top visual (no empty top half, no kanji outlines, no grey smoke)
        DuotoneCoverTop(
            coverUrl = activeCover,
            heightFraction = 0.50f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── TOP STORY PROGRESS + HEADER ──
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
                                .background(Color(0x33FFFFFF))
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
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = WrappedPalette.Text.copy(alpha = 0.85f),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { isMuted = audio.toggleMute() }
                        )
                        if (!isLastSlide) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isPaused) "Resume" else "Pause",
                                tint = WrappedPalette.Text.copy(alpha = 0.85f),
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
                                ) { exitWrapped() }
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
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (slideType == WrappedSlideType.SUMMARY) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(9f / 16f)
                                    .drawWithContent {
                                        shareCardLayer.record {
                                            this@drawWithContent.drawContent()
                                        }
                                        drawLayer(shareCardLayer)
                                    }
                            ) {
                                SharePosterCard9x16(s = snap)
                            }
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
                                    ) { jumpTo(0) }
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
                                    ) { showShareMenu = !showShareMenu }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share", tint = WrappedPalette.Red, modifier = Modifier.size(16.dp))
                                    Text("Share", color = WrappedPalette.Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "Done",
                                    color = WrappedPalette.Text,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { exitWrapped() }
                                )
                            }
                            if (showShareMenu) {
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(color = WrappedPalette.Line)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Post to Hub",
                                        color = WrappedPalette.Text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { postWrappedToHub() }
                                    )
                                    Text(
                                        text = "Send to Chat",
                                        color = WrappedPalette.Text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { shareWrappedToChat() }
                                    )
                                    Text(
                                        text = "Export PNG",
                                        color = WrappedPalette.Red,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { shareCard() }
                                    )
                                }
                            }
                            shareStatusMsg?.let { msg ->
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = msg,
                                    color = WrappedPalette.Muted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        val isBeatSection = settledPage >= 3 || slideType == WrappedSlideType.ANIME ||
                            slideType == WrappedSlideType.PERSONA || slideType == WrappedSlideType.MUSIC
                        val beatTransition = rememberInfiniteTransition(label = "beat120")
                        val beatPhase by beatTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = if (isBeatSection) 500 else 1600, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "beatPhase"
                        )
                        val pulseScale = if (!isPaused && !isMuted && isBeatSection) {
                            1f + 0.032f * kotlin.math.exp(-beatPhase * 5.2f)
                        } else 1f

                        Column(
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            // Upper visual hero zone (no empty top half + 120 BPM beat equalizer)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${(page + 1).toString().padStart(2, '0')} / ${slides.size.toString().padStart(2, '0')}",
                                        color = WrappedPalette.Muted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.5.sp
                                    )
                                    BeatBarsVisualizer(
                                        phase = beatPhase,
                                        active = !isPaused && !isMuted,
                                        highEnergy = isBeatSection
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = pulseScale
                                            scaleY = pulseScale
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    WrappedUpperHeroVisual(slideType = slideType, s = snap)
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start
                            ) {
                                WrappedSlideBody(slideType = slideType, s = snap)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BeatBarsVisualizer(
    phase: Float,
    active: Boolean,
    highEnergy: Boolean
) {
    val barCount = 16
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(22.dp)
    ) {
        for (i in 0 until barCount) {
            val h = if (!active) {
                0.18f
            } else {
                val wave = kotlin.math.abs(kotlin.math.sin((phase * 2f * Math.PI + i * 0.55f).toDouble())).toFloat()
                val kick = if (highEnergy) kotlin.math.exp(-phase * 4.5f) * 0.55f else 0.1f
                (0.18f + wave * (if (highEnergy) 0.55f else 0.28f) + kick * (1f - i.toFloat() / barCount)).coerceIn(0.16f, 1f)
            }
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i % 4 == 0 && highEnergy && active) WrappedPalette.Red else WrappedPalette.Text.copy(alpha = 0.72f))
            )
        }
    }
}

@Composable
private fun WrappedUpperHeroVisual(
    slideType: WrappedSlideType,
    s: WrappedSnapshot
) {
    when (slideType) {
        WrappedSlideType.INTRO -> {
            if (s.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = s.avatarUrl,
                    contentDescription = s.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                        .background(WrappedPalette.Line)
                )
            } else {
                Text(
                    text = s.year.toString(),
                    color = WrappedPalette.Text.copy(alpha = 0.9f),
                    fontSize = 86.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-3).sp
                )
            }
        }
        WrappedSlideType.TOTAL_TIME -> {
            Text(
                text = ActivityTimeStats.formatDuration(s.totalSeconds),
                color = WrappedPalette.Text,
                fontSize = 62.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp,
                textAlign = TextAlign.Center
            )
        }
        WrappedSlideType.TOP_MEDIUM -> {
            Text(
                text = s.primaryMedium.uppercase(),
                color = WrappedPalette.Red,
                fontSize = 42.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )
        }
        WrappedSlideType.ANIME -> {
            if (s.topAnimeCover.isNotBlank()) {
                AsyncImage(
                    model = s.topAnimeCover,
                    contentDescription = s.topAnimeTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(176.dp)
                        .height(250.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(WrappedPalette.Line)
                )
            }
        }
        WrappedSlideType.MOVIES_SHORTS -> {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s.topMoviePoster.isNotBlank()) {
                    AsyncImage(
                        model = s.topMoviePoster,
                        contentDescription = s.topMovieTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(120.dp).height(172.dp).clip(RoundedCornerShape(8.dp)).background(WrappedPalette.Line)
                    )
                }
                if (s.shortsTopPoster.isNotBlank()) {
                    AsyncImage(
                        model = s.shortsTopPoster,
                        contentDescription = s.shortsTopTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(120.dp).height(172.dp).clip(RoundedCornerShape(8.dp)).background(WrappedPalette.Line)
                    )
                }
            }
        }
        WrappedSlideType.READING -> {
            if (s.topMangaCover.isNotBlank() || s.topNovelCover.isNotBlank()) {
                AsyncImage(
                    model = s.topMangaCover.ifBlank { s.topNovelCover },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(164.dp).height(232.dp).clip(RoundedCornerShape(8.dp)).background(WrappedPalette.Line)
                )
            }
        }
        WrappedSlideType.MUSIC -> {
            if (s.music.topTrackArtUrls.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    s.music.topTrackArtUrls.take(3).forEachIndexed { idx, url ->
                        val sz = if (idx == 0) 132.dp else 96.dp
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(sz).clip(RoundedCornerShape(8.dp)).background(WrappedPalette.Line)
                        )
                    }
                }
            }
        }
        WrappedSlideType.ASCENSION -> {
            Text(
                text = "LVL ${s.level}",
                color = WrappedPalette.Text,
                fontSize = 78.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp
            )
        }
        WrappedSlideType.COMMUNITY -> {
            val hero = if (s.leaderboardRank != null) "#${s.leaderboardRank}" else "${s.ownedBadgesCount}"
            Text(
                text = hero,
                color = WrappedPalette.Red,
                fontSize = 86.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp
            )
        }
        WrappedSlideType.GENRES -> {
            Text(
                text = s.topGenres.firstOrNull()?.name?.uppercase().orEmpty(),
                color = WrappedPalette.Text,
                fontSize = 44.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
        }
        WrappedSlideType.PERSONA -> {
            if (s.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = s.avatarUrl,
                    contentDescription = s.displayName,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                    modifier = Modifier.size(148.dp).clip(CircleShape).background(WrappedPalette.Line)
                )
            }
        }
        WrappedSlideType.SUMMARY -> Unit
    }
}

@Composable
private fun DuotoneCoverTop(
    coverUrl: String,
    heightFraction: Float
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(heightFraction)
    ) {
        if (coverUrl.isNotBlank()) {
            val imgMod = Modifier
                .fillMaxSize()
                .alpha(0.32f)
                .let { base ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) base.blur(18.dp) else base
                }
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                modifier = imgMod
            )
        }
        // Clean duotone crimson wash blending seamlessly into OLED black
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to WrappedPalette.Red.copy(alpha = 0.28f),
                        0.55f to WrappedPalette.Red.copy(alpha = 0.12f),
                        1f to WrappedPalette.Bg
                    )
                )
        )
    }
}

@Composable
private fun SharePosterCard9x16(s: WrappedSnapshot) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(WrappedPalette.Bg)
    ) {
        if (s.topAnimeCover.isNotBlank()) {
            AsyncImage(
                model = s.topAnimeCover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.30f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to WrappedPalette.Red.copy(alpha = 0.36f),
                        0.45f to Color(0xCC050506),
                        1f to WrappedPalette.Bg
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ZENKAI ${s.year}",
                color = WrappedPalette.Red,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (s.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = s.avatarUrl,
                        contentDescription = s.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(WrappedPalette.Line)
                    )
                }
                Text(
                    text = s.personaTitle,
                    color = WrappedPalette.Text,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 36.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Box(Modifier.width(36.dp).height(3.dp).background(WrappedPalette.Red))
                HorizontalDivider(color = WrappedPalette.Line)
                val stat3Label = if (s.topAnimeTitle.isNotBlank()) "TOP ANIME" else "STREAK"
                val stat3Value = if (s.topAnimeTitle.isNotBlank()) s.topAnimeTitle else "${s.longestStreak}d"
                val stat2Label = if (s.leaderboardRank != null) "GLOBAL RANK" else "LEVEL"
                val stat2Value = if (s.leaderboardRank != null) "#${s.leaderboardRank}" else "${s.level}"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricCol("TIME", ActivityTimeStats.formatDuration(s.totalSeconds), accent = true)
                    MetricCol(stat2Label, stat2Value)
                }
                MetricCol(stat3Label, stat3Value)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "@${s.username}",
                    color = WrappedPalette.Text,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ZENKAI ${s.year}",
                    color = WrappedPalette.Muted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}

@Composable
private fun WrappedSlideBody(slideType: WrappedSlideType, s: WrappedSnapshot) {
    when (slideType) {
        WrappedSlideType.INTRO -> {
            Eyebrow("YOUR YEAR IN REVIEW")
            Spacer(Modifier.height(16.dp))
            if (s.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = s.avatarUrl,
                    contentDescription = s.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(WrappedPalette.Line)
                )
                Spacer(Modifier.height(14.dp))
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
            Text("@${s.username}", color = WrappedPalette.Muted, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(14.dp))
            StatRow(
                buildList {
                    if (s.isOgMember) add(Triple("STATUS", "Day-One OG", true))
                    if (s.level > 0) add(Triple("LEVEL", "${s.level}", !s.isOgMember))
                    if (s.longestStreak > 0) add(Triple("STREAK", "${s.longestStreak}d", false))
                }
            )
        }

        WrappedSlideType.TOTAL_TIME -> {
            Eyebrow("TIME IN ZENKAI")
            Spacer(Modifier.height(10.dp))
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
            Spacer(Modifier.height(24.dp))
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
                                .background(
                                    if (idx == 0) WrappedPalette.Red
                                    else WrappedPalette.Text.copy(alpha = (0.75f - idx * 0.2f).coerceAtLeast(0.25f))
                                )
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            Text(
                text = "Most of your watched and read hours lived in ${s.primaryMedium}.",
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
                Text("Ep ${s.topAnimeEpisodes}", color = WrappedPalette.Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = WrappedPalette.Line)
            Spacer(Modifier.height(16.dp))
            StatRow(
                buildList {
                    if (s.animeEpisodesWatched > 0) add(Triple("EPISODES TRACKED", "${s.animeEpisodesWatched}", true))
                    if (s.watchlistCompleted > 0) add(Triple("COMPLETED", "${s.watchlistCompleted}", false))
                    if (s.watchlistTotal > 0) add(Triple("WATCHLIST", "${s.watchlistTotal}", false))
                }
            )
        }

        WrappedSlideType.GENRES -> {
            Eyebrow("GENRE DNA")
            Spacer(Modifier.height(12.dp))
            Text(s.topGenres.firstOrNull()?.name.orEmpty(), color = WrappedPalette.Text, fontSize = 42.sp, fontWeight = FontWeight.Black)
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
            StatRow(
                buildList {
                    if (s.moviesWatchedCount > 0) add(Triple("MOVIES", "${s.moviesWatchedCount}", true))
                    if (s.seriesWatchedCount > 0) add(Triple("SERIES", "${s.seriesWatchedCount}", s.moviesWatchedCount == 0))
                    if (s.shortsStartedCount > 0) add(Triple("SHORTS", "${s.shortsStartedCount}", false))
                }
            )
            if (s.topMovieTitle.isNotBlank()) {
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(16.dp))
                MediaMiniRow("LAST FEATURE", s.topMovieTitle, s.topMoviePoster)
            }
            if (s.shortsTopTitle.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                val label = if (s.shortsEpisodesSum > 0) "${s.shortsTopTitle} (${s.shortsEpisodesSum} eps)" else s.shortsTopTitle
                MediaMiniRow("TOP SHORT DRAMA", label, s.shortsTopPoster)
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
            StatRow(
                buildList {
                    val titles = s.mangaReadCount + s.novelReadCount
                    if (titles > 0) add(Triple("TITLES", "$titles", true))
                    if (s.mangaBookmarksCount > 0) add(Triple("BOOKMARKS", "${s.mangaBookmarksCount}", false))
                    if (s.novelReadCount > 0) add(Triple("NOVELS", "${s.novelReadCount}", false))
                }
            )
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
            StatRow(
                buildList {
                    if (s.music.totalPlaysLogged > 0) add(Triple("SONGS PLAYED", "${s.music.totalPlaysLogged}", true))
                    if (s.music.favoritesCount > 0) add(Triple("LIKED", "${s.music.favoritesCount}", false))
                    if (s.music.playlistsCount > 0) add(Triple("PLAYLISTS", "${s.music.playlistsCount}", false))
                }
            )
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
            StatRow(
                buildList {
                    if (s.totalXp > 0L) add(Triple("TOTAL XP", "${s.totalXp}", true))
                    if (s.longestStreak > 0) add(Triple("BEST STREAK", "${s.longestStreak}d", false))
                    if (s.unlockedTagCount > 0) add(Triple("TAGS", "${s.unlockedTagCount}", false))
                }
            )
        }

        WrappedSlideType.COMMUNITY -> {
            Eyebrow("STANDING")
            Spacer(Modifier.height(16.dp))
            if (s.leaderboardRank != null) {
                val rankAnim = remember(s.leaderboardRank) { Animatable(50f) }
                LaunchedEffect(s.leaderboardRank) {
                    rankAnim.animateTo(s.leaderboardRank.toFloat(), tween(900, easing = FastOutSlowInEasing))
                }
                Text("#${rankAnim.value.toInt()}", color = WrappedPalette.Red, fontSize = 64.sp, fontWeight = FontWeight.Black)
                Text("Global rank among top ${s.leaderboardSize} members", color = WrappedPalette.Muted, fontSize = 14.sp)
                Spacer(Modifier.height(22.dp))
                HorizontalDivider(color = WrappedPalette.Line)
                Spacer(Modifier.height(16.dp))
            }
            StatRow(
                buildList {
                    if (s.ownedBadgesCount > 0) add(Triple("BADGES OWNED", "${s.ownedBadgesCount}", true))
                    if (s.claimedAchievementsCount > 0) {
                        val valTxt = if (s.totalAchievementsCount > 0) "${s.claimedAchievementsCount}/${s.totalAchievementsCount}" else "${s.claimedAchievementsCount}"
                        add(Triple("ACHIEVEMENTS", valTxt, false))
                    }
                    if (s.coinBalance > 0) add(Triple("COINS", "${s.coinBalance}", false))
                }
            )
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
            Text(s.personaSubtitle, color = WrappedPalette.Muted, fontSize = 16.sp, lineHeight = 24.sp)
        }

        WrappedSlideType.SUMMARY -> Unit
    }
}

@Composable
private fun StatRow(items: List<Triple<String, String, Boolean>>) {
    if (items.isEmpty()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        items.forEach { (label, value, accent) ->
            MetricCol(label, value, accent)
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
