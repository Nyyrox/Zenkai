package com.nyyrox.aniverse.ui2.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import android.os.Build
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.download.ZenkaiDownloadManager
import com.nyyrox.aniverse.data.music.AudioCandidate
import com.nyyrox.aniverse.data.music.LyricsResult
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.data.music.SyncedLyricLine
import androidx.compose.runtime.collectAsState
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

/**
 * Mochy-inspired pure monochrome full Music Player.
 * Borderless chrome, cover-derived Palette wash, connected spring artwork scale,
 * and synced / plain lyrics panel.
 */
@Composable
fun FullMusicPlayerScreen(
    state: MusicPlayerState,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSelectCandidate: (AudioCandidate) -> Unit,
    onRetry: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit = {},
    onRemoveFromQueue: (Int) -> Unit = {},
    onClearUpcoming: () -> Unit = {},
    onSetSpeed: (Float) -> Unit = {},
    onSetSleepTimer: (Int?) -> Unit = {},
    onSelectLyricsIndex: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val haptics = LocalZenkaiHaptics.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 80.dp.toPx() }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragThresholdCrossed by remember { mutableStateOf(false) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = ZenkaiMotion.Sheet,
        label = "musicDragY",
    )
    val dragProgress = (animatedDragY / 700f).coerceIn(0f, 1f)
    val dragScale = 1f - (dragProgress * 0.06f)
    val dragAlpha = 1f - (dragProgress * 0.35f)

    val washTop by animateColorAsState(state.washTop, tween(450), label = "musicWashTop")
    val washDom by animateColorAsState(state.washDominant, tween(450), label = "musicWashDom")

    var showSourcesSheet by remember { mutableStateOf(false) }
    var showQueueInline by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showVerifyDialog by remember { mutableStateOf(false) }
    val monochromeVerified by MonochromeSessionManager.hasValidSession.collectAsState()

    if (showVerifyDialog) {
        MonochromeVerifyDialog(
            onDismiss = { showVerifyDialog = false },
            onVerified = {
                showVerifyDialog = false
                onRetry()
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = animatedDragY.coerceAtLeast(0f)
                scaleX = dragScale
                scaleY = dragScale
                alpha = dragAlpha
            }
            .background(
                Brush.verticalGradient(
                    0.0f to washTop,
                    0.48f to washDom,
                    0.92f to ZenkaiTokens.Background,
                    1.0f to ZenkaiTokens.Background,
                ),
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragOffsetY = 0f
                        dragThresholdCrossed = false
                    },
                    onDragEnd = {
                        if (dragOffsetY > dismissThresholdPx) {
                            haptics?.play(HapticCue.SHEET_CLOSE)
                            onCollapse()
                        }
                        dragOffsetY = 0f
                        dragThresholdCrossed = false
                    },
                    onDragCancel = {
                        dragOffsetY = 0f
                        dragThresholdCrossed = false
                    },
                ) { _, dy ->
                    if (!state.showLyrics && (dragOffsetY > 0f || dy > 0f)) {
                        val next = (dragOffsetY + dy).coerceAtLeast(0f)
                        dragOffsetY = next
                        val crossed = next > dismissThresholdPx
                        if (crossed != dragThresholdCrossed) {
                            dragThresholdCrossed = crossed
                            haptics?.play(HapticCue.TICK)
                        }
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Grab handle + top bar
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        haptics?.play(HapticCue.SHEET_CLOSE)
                        onCollapse()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }

                IconButton(
                    onClick = {
                        haptics?.play(HapticCue.TAP)
                        showMoreSheet = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main center area: Artwork | Lyrics | Inline Queue
            val centerMode = when {
                showQueueInline -> 2
                state.showLyrics -> 1
                else -> 0
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = centerMode,
                    transitionSpec = {
                        fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                    },
                    label = "artworkLyricsQueue",
                ) { mode ->
                    when (mode) {
                        2 -> InlineQueuePanel(
                            state = state,
                            onJumpToQueueIndex = { idx ->
                                haptics?.play(HapticCue.PLAY)
                                onJumpToQueueIndex(idx)
                            },
                            onRemoveFromQueue = { idx ->
                                haptics?.play(HapticCue.TICK)
                                onRemoveFromQueue(idx)
                            },
                            onClearUpcoming = {
                                haptics?.play(HapticCue.CONFIRM)
                                onClearUpcoming()
                            },
                        )
                        1 -> LyricsPanel(
                            lyrics = state.activeLyrics,
                            isLoading = state.lyricsLoading,
                            positionMs = state.positionMs,
                            onSeek = onSeek,
                        )
                        else -> {
                            val artScale by animateFloatAsState(
                                targetValue = if (state.isPlaying) 1.0f else 0.90f,
                                animationSpec = ZenkaiMotion.Morph,
                                label = "artScale",
                            )
                            val artRadius by animateDpAsState(
                                targetValue = if (state.isPlaying) 22.dp else 18.dp,
                                animationSpec = ZenkaiMotion.BottomSheetSpec,
                                label = "artRadius",
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.92f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        scaleX = artScale
                                        scaleY = artScale
                                    }
                                    .clip(RoundedCornerShape(artRadius))
                                    .background(Color(0xFF141414))
                                    .pointerInput(Unit) {
                                        var dyTotal = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { dyTotal = 0f },
                                            onDragEnd = {
                                                if (dyTotal < -70f) {
                                                    haptics?.play(HapticCue.SHEET_OPEN)
                                                    onToggleLyrics()
                                                } else if (dyTotal > 90f) {
                                                    haptics?.play(HapticCue.SHEET_CLOSE)
                                                    onCollapse()
                                                }
                                                dyTotal = 0f
                                            },
                                            onDragCancel = { dyTotal = 0f },
                                        ) { _, dy -> dyTotal += dy }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = track.highResImageUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Track info with inline audio quality badge (FLAC / OPUS / 320k)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = track.title,
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    state.qualityBadge?.let { badge ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    showSourcesSheet = true
                                }
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = badge.uppercase(),
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.errorMessage ?: track.artist,
                    color = if (state.errorMessage != null) Color.White.copy(alpha = 0.85f) else ZenkaiTokens.TextSubtitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (state.errorMessage != null) Modifier.clickable { onRetry() } else Modifier,
                )
            }

            Spacer(Modifier.height(14.dp))

            // Sleek thin capsule seek bar (no bulky vertical thumb)
            val durationSafe = state.durationMs.coerceAtLeast(1L)
            var isScrubbing by remember { mutableStateOf(false) }
            var scrubFraction by remember { mutableFloatStateOf(0f) }
            val currentFraction = if (isScrubbing) scrubFraction else (state.positionMs.toFloat() / durationSafe).coerceIn(0f, 1f)
            val barHeight by animateDpAsState(if (isScrubbing) 8.dp else 4.dp, ZenkaiMotion.BottomSheetSpec, label = "barH")

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .pointerInput(durationSafe) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            haptics?.play(HapticCue.TICK)
                            onSeek((frac * durationSafe).toLong())
                        }
                    }
                    .pointerInput(durationSafe) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isScrubbing = true
                                scrubFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                onSeek((scrubFraction * durationSafe).toLong())
                                isScrubbing = false
                            },
                            onDragCancel = { isScrubbing = false },
                            onHorizontalDrag = { change, _ ->
                                scrubFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                        )
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(currentFraction)
                            .height(barHeight)
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDurationMs(if (isScrubbing) (scrubFraction * durationSafe).toLong() else state.positionMs),
                    color = ZenkaiTokens.TextSubtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = formatDurationMs(state.durationMs),
                    color = ZenkaiTokens.TextSubtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(Modifier.height(12.dp))

            // Transport controls (borderless pure monochrome)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        haptics?.play(HapticCue.TAP)
                        onToggleShuffle()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffle) Color.White else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(
                    onClick = {
                        haptics?.play(HapticCue.SKIP)
                        onPrev()
                    },
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptics?.play(if (state.isPlaying) HapticCue.PAUSE else HapticCue.PLAY)
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isBuffering || state.isResolving) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptics?.play(HapticCue.SKIP)
                        onNext()
                    },
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }

                IconButton(
                    onClick = {
                        haptics?.play(HapticCue.TAP)
                        onCycleRepeat()
                    },
                ) {
                    Icon(
                        imageVector = if (state.repeatMode == MusicRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (state.repeatMode == MusicRepeatMode.OFF) Color.White.copy(alpha = 0.45f) else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Clean bottom bar: Queue (inline) | Lyrics | Options (duplicate source button removed!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { haptics?.play(HapticCue.TAP); showQueueInline = !showQueueInline }) {
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        tint = if (showQueueInline) Color.White else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(onClick = {
                    haptics?.play(HapticCue.TAP)
                    showQueueInline = false
                    onToggleLyrics()
                }) {
                    Icon(
                        imageVector = Icons.Outlined.Lyrics,
                        contentDescription = "Lyrics",
                        tint = if (state.showLyrics && !showQueueInline) Color.White else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(21.dp),
                    )
                }
                IconButton(onClick = { haptics?.play(HapticCue.TAP); showMoreSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "More options",
                        tint = if (showMoreSheet) Color.White else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            // Always-visible sleek bottom Lyrics / Up Next preview strip
            val activeLyricLine = state.activeLyrics?.synced?.lastOrNull { state.positionMs >= it.startMillis }?.text
            val nextSongTitle = state.queue.getOrNull(state.queueIndex + 1)?.title
            val previewText = activeLyricLine ?: nextSongTitle?.let { "Up next · $it" } ?: "Tap for lyrics"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable {
                        haptics?.play(HapticCue.TAP)
                        if (activeLyricLine != null) {
                            showQueueInline = false
                            onToggleLyrics()
                        } else {
                            showQueueInline = !showQueueInline
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = previewText,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(10.dp))
        }

        // Sources & Monochrome Lossless sheet
        if (showSourcesSheet) {
            PlayerOverlaySheet(title = "Audio Source & Lossless", onDismiss = { showSourcesSheet = false }) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                showSourcesSheet = false
                                showVerifyDialog = true
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Lossless", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (monochromeVerified) "Verified · Active (tap to re-verify)" else "Tap to verify Turnstile session",
                                color = ZenkaiTokens.TextSubtitle,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                itemsIndexed(state.candidates.distinctBy { it.audioSource }) { _, cand ->
                    val active = cand.audioSource == state.activeCandidate?.audioSource
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                onSelectCandidate(cand)
                                showSourcesSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cand.audioSource.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(cand.audioSource.qualityTag, color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp)
                        }
                        if (active) {
                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // More options sheet (Speed, Sleep Timer, Lyrics source)
        if (showMoreSheet) {
            PlayerOverlaySheet(title = "Player Options", onDismiss = { showMoreSheet = false }) {
                item {
                    Text("Playback Speed", color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.85f, 1.0f, 1.15f, 1.25f, 1.5f).forEach { sp ->
                            val selected = kotlin.math.abs(state.playbackSpeed - sp) < 0.01f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = if (selected) 0.24f else 0.08f))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        onSetSpeed(sp)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text("${sp}x", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Sleep Timer", color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(null, 15, 30, 45, 60).forEach { mins ->
                            val selected = state.sleepTimerMinutes == mins
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = if (selected) 0.24f else 0.08f))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        onSetSleepTimer(mins)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(if (mins == null) "Off" else "${mins}m", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (state.activeCandidate != null && state.currentTrack != null) {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    val cand = state.activeCandidate
                                    val track = state.currentTrack
                                    ZenkaiDownloadManager.enqueue(
                                        context = ctx,
                                        title = track.title,
                                        subtitle = track.artist,
                                        url = cand.url,
                                        headers = cand.headers,
                                        isAudioOnly = true,
                                    )
                                    android.widget.Toast.makeText(ctx, "Audio download started", android.widget.Toast.LENGTH_SHORT).show()
                                    showMoreSheet = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Download", tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Download Audio",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (state.lyricsOptions.size > 1) {
                        Spacer(Modifier.height(16.dp))
                        Text("Lyrics Source", color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        state.lyricsOptions.forEachIndexed { idx, opt ->
                            val active = idx == state.selectedLyricsIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        onSelectLyricsIndex(idx)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(opt.source ?: "Lyrics ${idx + 1}", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                if (active) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerOverlaySheet(
    title: String,
    trailingLabel: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Color(0xFF0E0E10))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (trailingLabel != null && onTrailingClick != null) {
                        Text(
                            trailingLabel,
                            color = ZenkaiTokens.TextSubtitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { onTrailingClick() }.padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(300.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun InlineQueuePanel(
    state: MusicPlayerState,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearUpcoming: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Up Next (${state.queue.size})",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            if (state.queue.size > 1) {
                Text(
                    text = "Clear",
                    color = ZenkaiTokens.TextSubtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onClearUpcoming).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(state.queue, key = { i, t -> "${t.id}_$i" }) { idx, qTrack ->
                val isCurrent = idx == state.queueIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onJumpToQueueIndex(idx) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = qTrack.highResImageUrl,
                        contentDescription = qTrack.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1A1A1A)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = qTrack.title,
                            color = if (isCurrent) Color.White else ZenkaiTokens.TextPrimaryCard,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = qTrack.artist,
                            color = ZenkaiTokens.TextSubtitle,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!isCurrent) {
                        IconButton(onClick = { onRemoveFromQueue(idx) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Reorder or remove",
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsPanel(
    lyrics: LyricsResult?,
    isLoading: Boolean,
    positionMs: Long,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    when {
        isLoading && lyrics == null -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        }
        lyrics == null || !lyrics.hasAny -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No lyrics available",
                    color = ZenkaiTokens.TextIconMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        lyrics.hasSynced -> {
            val activeIndex = lyrics.synced.indexOfLast { positionMs >= it.startMillis }.coerceAtLeast(0)
            LaunchedEffect(activeIndex) {
                listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(lyrics.synced) { index, line: SyncedLyricLine ->
                    val isActive = index == activeIndex
                    val distance = kotlin.math.abs(index - activeIndex)
                    val targetAlpha = when {
                        isActive -> 1.0f
                        distance == 1 -> 0.46f
                        distance == 2 -> 0.28f
                        else -> 0.16f
                    }
                    val alpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = tween(220),
                        label = "lyricAlpha",
                    )
                    val blurDp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isActive) {
                        (distance * 1.6f).coerceAtMost(5.5f).dp
                    } else 0.dp
                    val lineScale by animateFloatAsState(
                        targetValue = if (isActive) 1.03f else 0.96f,
                        animationSpec = ZenkaiMotion.Morph,
                        label = "lyricScale",
                    )

                    val annotated = if (isActive && line.words.isNotEmpty()) {
                        buildAnnotatedString {
                            line.words.forEachIndexed { wIdx, word ->
                                val wordAlpha = when {
                                    positionMs >= word.endMillis -> 1.0f
                                    positionMs <= word.startMillis -> 0.36f
                                    else -> {
                                        val span = (word.endMillis - word.startMillis).coerceAtLeast(1L)
                                        val frac = ((positionMs - word.startMillis).toFloat() / span).coerceIn(0f, 1f)
                                        0.36f + (0.64f * frac)
                                    }
                                }
                                withStyle(SpanStyle(color = Color.White.copy(alpha = wordAlpha))) {
                                    append(word.text)
                                }
                                if (wIdx < line.words.lastIndex) append(" ")
                            }
                        }
                    } else null

                    val textModifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = lineScale
                            scaleY = lineScale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        }
                        .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSeek(line.startMillis) }

                    if (annotated != null) {
                        Text(
                            text = annotated,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 30.sp,
                            modifier = textModifier,
                        )
                    } else {
                        Text(
                            text = line.text,
                            color = Color.White.copy(alpha = alpha),
                            fontSize = if (isActive) 23.sp else 19.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            lineHeight = if (isActive) 30.sp else 26.sp,
                            modifier = textModifier,
                        )
                    }
                }
                lyrics.source?.let { src ->
                    item {
                        Text(
                            text = "Lyrics · $src",
                            color = ZenkaiTokens.TextTertiary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 24.dp),
            ) {
                item {
                    Text(
                        text = lyrics.plain.orEmpty(),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 17.sp,
                        lineHeight = 27.sp,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun FullMusicPlayerPreview() {
    ZenkaiTheme {
        FullMusicPlayerScreen(
            state = MusicPlayerState(
                currentTrack = MusicTrack("1", "Blinding Lights", "The Weeknd", null, 200),
                isPlaying = true,
                positionMs = 64_000L,
                durationMs = 200_000L,
            ),
            onCollapse = {},
            onTogglePlayPause = {},
            onNext = {},
            onPrev = {},
            onSeek = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onToggleLyrics = {},
            onSelectCandidate = {},
            onRetry = {},
        )
    }
}
