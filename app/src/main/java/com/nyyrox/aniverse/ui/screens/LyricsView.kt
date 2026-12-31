package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.music.MusicPlayerState
import com.nyyrox.aniverse.data.music.MusicRepository
import kotlinx.coroutines.delay

/** Advances every frame between the 80ms player ticks, so the word fill doesn't step. */
@Composable
private fun smoothPosition(state: MusicPlayerState): Long {
    var now by remember { mutableLongStateOf(state.positionMs) }
    LaunchedEffect(state.positionMs, state.isPlaying, state.playbackSpeed) {
        now = state.positionMs
        if (state.isPlaying) {
            val start = withFrameMillis { it }
            while (true) withFrameMillis { now = state.positionMs + ((it - start) * state.playbackSpeed).toLong() }
        }
    }
    return now
}

@Composable
internal fun SyncedLyricsBody(state: MusicPlayerState, focusBlur: Boolean = true) {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        when {
            state.syncedLyrics.isNotEmpty() -> key(state.syncedLyrics) { Lines(state, focusBlur) }
            !state.lyrics.isNullOrBlank() -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(
                                0.00f to Color.Transparent,
                                0.08f to Color.Black.copy(alpha = 0.55f),
                                0.16f to Color.Black,
                                0.82f to Color.Black,
                                0.92f to Color.Black.copy(alpha = 0.45f),
                                1.00f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                contentPadding = PaddingValues(vertical = 24.dp, horizontal = 6.dp),
            ) {
                item { Text(state.lyrics, color = Color.White, fontSize = 21.sp, lineHeight = 33.sp) }
            }
            state.isLyricsLoading -> CircularProgressIndicator()
            else -> Text("Lyrics aren't available for this track.", color = Color.Gray)
        }
    }
}

@Composable
private fun Lines(state: MusicPlayerState, focus: Boolean) {
    val lines = state.syncedLyrics
    val position = smoothPosition(state)
    val active by rememberUpdatedState(lines.indexOfLast { position >= it.startMillis }.coerceAtLeast(0))
    val list = rememberLazyListState()
    val arrive = remember(lines) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(lines) { arrive.animateTo(1f, tween(1000, easing = androidx.compose.animation.core.LinearEasing)) }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var browsing by remember { mutableStateOf(false) }
    // Only a finger drag counts as browsing; auto-scroll must not switch the blur off.
    LaunchedEffect(dragged) {
        if (dragged) browsing = true else { delay(2500); browsing = false }
    }
    LaunchedEffect(active, browsing) {
        if (browsing) return@LaunchedEffect
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == active }
        if (item == null) list.animateScrollToItem(active)
        else list.animateScrollBy(item.offset.toFloat(), spring(0.9f, Spring.StiffnessLow))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(
                top = maxHeight * 0.28f,
                bottom = maxHeight * 0.65f,
                start = 8.dp,
                end = 8.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.07f to Color.Black.copy(alpha = 0.35f),
                            0.15f to Color.Black.copy(alpha = 0.82f),
                            0.24f to Color.Black,
                            0.68f to Color.Black,
                            0.80f to Color.Black.copy(alpha = 0.72f),
                            0.91f to Color.Black.copy(alpha = 0.28f),
                            1.00f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            itemsIndexed(lines) { i, line ->
                val on = i == active
                val distance = kotlin.math.abs(i - active)
                val ease = tween<Float>(520, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))
                val scale by animateFloatAsState(if (on) 1f else 0.91f, ease, label = "scale")
                val targetAlpha = when {
                    on -> 1f
                    browsing -> 0.78f
                    else -> (0.50f - (distance - 1) * 0.08f).coerceAtLeast(0.18f)
                }
                val alpha by animateFloatAsState(targetAlpha, ease, label = "alpha")
                val blur by animateDpAsState(
                    if (on || browsing || !focus) 0.dp else (distance * 1.6f).coerceAtMost(6.5f).dp,
                    tween(520, easing = FastOutSlowInEasing),
                    label = "blur",
                )
                // Same font size for every line: only scale changes, so nothing reflows mid-animation.
                Text(
                    text = buildSequentialWordAnnotated(line, if (on) position else -1L, Color.White, if (on) Color(0x66FFFFFF) else Color.White),
                    fontSize = 26.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            // stagger outward from the active line
                            val k = FastOutSlowInEasing.transform(((arrive.value - distance.coerceAtMost(6) * 0.08f) / 0.5f).coerceIn(0f, 1f))
                            this.alpha = alpha * k
                            translationY = (1f - k) * 56.dp.toPx()
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .blur(blur, BlurredEdgeTreatment.Unbounded)
                        .clickable { MusicRepository.seekTo(line.startMillis) },
                )
            }
        }
    }
}
