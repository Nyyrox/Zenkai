package com.nyyrox.aniverse.ui.screens

import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.zIndex
import com.nyyrox.aniverse.ui.theme.mochyPress
import com.metrolist.innertubex.extraction.AudioQuality
import android.content.Context
import android.view.ViewGroup
import androidx.compose.foundation.basicMarquee
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistItem
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.data.music.MusicPlayerState
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.data.music.SyncedLyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import com.nyyrox.aniverse.data.music.on
import androidx.compose.ui.draw.drawBehind
import coil3.request.allowHardware
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

private val LyricsFontFamily = FontFamily.SansSerif
private const val MORPH_DRAG_PX = 200f

// ─────────────────────────────────────────────────────────────────────────────
//  Shared bits for the mini players
// ─────────────────────────────────────────────────────────────────────────────

/** One bar. Height is changed in the graphics layer, so animating it never recomposes. */
@Composable
private fun EqBar(color: Color, scale: () -> Float) {
    Box(
        Modifier
            .width(2.5.dp)
            .fillMaxHeight()
            .graphicsLayer {
                scaleY = scale().coerceIn(0.15f, 1f)
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .clip(RoundedCornerShape(50))
            .background(color),
    )
}

/**
 * Tiny equalizer. The animation clock only exists while [playing]: when paused the bars are
 * static and nothing ticks, so an idle player costs zero frames.
 */
@Composable
internal fun MiniEqualizer(
    playing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val rest = floatArrayOf(0.30f, 0.50f, 0.36f, 0.26f)
    Row(
        modifier = modifier.size(width = 16.dp, height = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (playing) {
            val t = rememberInfiniteTransition(label = "miniEq")
            val periods = intArrayOf(420, 340, 510, 380)
            val from = floatArrayOf(0.25f, 0.9f, 0.35f, 0.75f)
            val to = floatArrayOf(0.95f, 0.3f, 1f, 0.22f)
            for (i in 0 until 4) {
                val live by t.animateFloat(
                    initialValue = from[i],
                    targetValue = to[i],
                    animationSpec = infiniteRepeatable(tween(periods[i], easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "eq$i",
                )
                EqBar(color) { live }
            }
        } else {
            for (i in 0 until 4) EqBar(color) { rest[i] }
        }
    }
}

/** Soft pulsing halo behind the mini-player art. Only composed (and animating) while playing. */
@Composable
private fun PlayingHalo(tint: Color) {
    val t = rememberInfiniteTransition(label = "halo")
    val glow by t.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow",
    )
    Box(
        Modifier
            .size(48.dp)
            .graphicsLayer { alpha = glow * 0.55f; scaleX = 1.12f; scaleY = 1.12f }
            .clip(RoundedCornerShape(14.dp))
            .background(tint)
    )
}

/** Own composable so only this little bar recomposes on every position tick. */
@Composable
private fun MiniProgressLine(accent: Color, modifier: Modifier = Modifier) {
    val progress = playerValue {
        if (it.durationMs > 0) (it.positionMs.toFloat() / it.durationMs).coerceIn(0f, 1f) else 0f
    }
    val animated by animateFloatAsState(progress, tween(450, easing = LinearEasing), label = "miniProgress")
    Box(
        modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(Color(0x1FFFFFFF)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .background(Color.White),
        )
    }
}

/** Press-to-squish circular button used by both mini players. */
@Composable
private fun MiniRoundButton(
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp,
    filled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "miniBtnScale",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun MiniPlayPauseIcon(isPlaying: Boolean, isLoading: Boolean, tint: Color, iconSize: androidx.compose.ui.unit.Dp) {
    AnimatedContent(
        targetState = if (isLoading) 2 else if (isPlaying) 1 else 0,
        transitionSpec = {
            (scaleIn(tween(180), 0.5f) + fadeIn(tween(140))) togetherWith (scaleOut(tween(120), 0.5f) + fadeOut(tween(90)))
        },
        label = "miniPlayIcon",
    ) { k ->
        when (k) {
            2 -> CircularProgressIndicator(Modifier.size(iconSize - 4.dp), color = tint, strokeWidth = 2.dp)
            1 -> Icon(Icons.Rounded.Pause, "Pause", tint = tint, modifier = Modifier.size(iconSize))
            else -> Icon(Icons.Rounded.PlayArrow, "Play", tint = tint, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
private fun rememberArtTint(thumbnail: String?): State<Color> {
    val context = LocalContext.current
    var tint by remember(thumbnail) { mutableStateOf(Color(0xFF3A3A44)) }
    LaunchedEffect(thumbnail) {
        if (!thumbnail.isNullOrBlank()) {
            tint = extractPosterColors(context, MusicRepository.highResArtworkUrl(thumbnail) ?: thumbnail).first
        }
    }
    return animateColorAsState(tint, tween(600), label = "artTint")
}

// ─────────────────────────────────────────────────────────────────────────────
//  Edge mini player (floats over the whole app, docked on the right edge)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MusicEdgeMiniOverlay(
    onOpenMusic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playerValue { it.currentSong } ?: return
    val isPlaying = playerValue { it.isPlaying }
    val isLoading = playerValue { it.isLoading }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tint by rememberArtTint(song.thumbnail)

    var expanded by remember { mutableStateOf(false) }
    val dragX = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        if (expanded) dragX.snapTo(0f)
    }

    // One-shot nudge when the song changes. No endless animation = no idle frame wake-ups app-wide.
    val nudge = remember { Animatable(0f) }
    LaunchedEffect(song.id) {
        nudge.snapTo(0f)
        nudge.animateTo(-1f, tween(180))
        nudge.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
    }

    Box(modifier = modifier, contentAlignment = Alignment.CenterEnd) {

        // ── Collapsed: a glass "tab" with the artwork peeking out of the right edge ──
        AnimatedVisibility(
            visible = !expanded,
            enter = slideInHorizontally(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(150)),
            exit = slideOutHorizontally(tween(180)) { it } + fadeOut(tween(120)),
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(96.dp)
                    // FIX: the right screen edge belongs to the system back-gesture.
                    // Excluding this strip lets our drag win instead of "swiping back".
                    .systemGestureExclusion()
                    .pointerInput(Unit) {
                        var acc = 0f
                        var fired = false
                        detectHorizontalDragGestures(
                            onDragStart = { acc = 0f; fired = false },
                            onDragEnd = { acc = 0f },
                            onDragCancel = { acc = 0f },
                        ) { change, dx ->
                            change.consume()
                            acc += dx
                            // FIX: threshold is on the accumulated drag, not on one tiny event
                            if (!fired && acc < -28f) {
                                fired = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                expanded = true
                            }
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        expanded = true
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationX = nudge.value * 8.dp.toPx() }
                        .width(34.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp))
                        .background(Color(0xF50E0E12))
                        .background(
                            Brush.horizontalGradient(listOf(tint.copy(alpha = 0.20f), Color.Transparent))
                        )
                        .border(
                            1.dp,
                            Color(0x30FFFFFF),
                            RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Art(song.thumbnail, Modifier.size(24.dp), CircleShape)
                        MiniEqualizer(playing = isPlaying, color = Color.White)
                    }
                }
            }
        }

        // ── Expanded: floating glass card, follows the finger, flings away on swipe right ──
        AnimatedVisibility(
            visible = expanded,
            enter = slideInHorizontally(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { it } +
                scaleIn(
                    spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
                    initialScale = 0.82f,
                    transformOrigin = TransformOrigin(1f, 0.5f),
                ) + fadeIn(tween(160)),
            exit = slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it } +
                scaleOut(tween(200), targetScale = 0.9f, transformOrigin = TransformOrigin(1f, 0.5f)) +
                fadeOut(tween(150)),
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .width(268.dp)
                    .graphicsLayer {
                        translationX = dragX.value
                        alpha = 1f - (dragX.value / 700f).coerceIn(0f, 0.5f)
                    }
                    .shadow(16.dp, RoundedCornerShape(25.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(RoundedCornerShape(25.dp))
                    .background(Color(0xF50D0D11))
                    .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.14f), Color.Transparent)))
                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(25.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (dragX.value > 90f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        dragX.animateTo(size.width.toFloat() + 48f, tween(130))
                                        expanded = false
                                    } else {
                                        dragX.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium))
                                    }
                                }
                            },
                            onDragCancel = { scope.launch { dragX.animateTo(0f, spring()) } },
                        ) { change, dx ->
                            change.consume()
                            // follow finger to the right, tiny rubber-band to the left
                            val next = dragX.value + if (dx < 0 && dragX.value <= 0f) dx * 0.25f else dx
                            scope.launch { dragX.snapTo(next.coerceIn(-24f, size.width.toFloat())) }
                        }
                    },
            ) {
                Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mochyPress { expanded = false; onOpenMusic() }
                            .clip(RoundedCornerShape(14.dp))
                            ,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val artPulse by animateFloatAsState(
                            if (isPlaying) 1f else 0.9f,
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                            label = "edgeArt",
                        )
                        Art(
                            song.thumbnail,
                            Modifier
                                .size(52.dp)
                                .graphicsLayer { scaleX = artPulse; scaleY = artPulse },
                            RoundedCornerShape(14.dp),
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            AnimatedContent(
                                targetState = song.title to song.artists.joinToString { it.name }.ifBlank { "Music" },
                                transitionSpec = {
                                    (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith
                                        (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(120)))
                                },
                                label = "edgeTitle",
                            ) { (title, artist) ->
                                Column {
                                    Text(
                                        title,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.1).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        artist,
                                        color = Color(0xA6FFFFFF),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        MiniRoundButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                expanded = false
                                MusicRepository.stopPlayback()
                            },
                            size = 28.dp,
                            filled = false,
                        ) {
                            Icon(Icons.Rounded.Close, "Close", tint = Color(0x99FFFFFF), modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    MiniProgressLine(accent = tint, modifier = Modifier.clip(RoundedCornerShape(50)))
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniRoundButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                MusicRepository.previousTrack()
                            },
                            size = 40.dp,
                            filled = false,
                        ) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(26.dp)) }

                        MiniRoundButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                MusicRepository.togglePlayPause()
                            },
                            size = 46.dp,
                            filled = true,
                        ) { MiniPlayPauseIcon(isPlaying, isLoading, Color.Black, 26.dp) }

                        MiniRoundButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                MusicRepository.nextTrack()
                            },
                            size = 40.dp,
                            filled = false,
                        ) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(26.dp)) }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Bottom mini player (inside the Music screen)
//    • tap / swipe up      → open full player (card follows your finger, springs back)
//    • swipe left / right  → next / previous track (card slides out, new one springs in)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun MiniPlayer(
    onExpand: () -> Unit,
    onArtBoundsPositioned: (Rect) -> Unit = {},
    hideArt: Boolean = false,
    onExpandDrag: (Float) -> Unit = {},
    onExpandEnd: (Boolean) -> Unit = {},
) {
    val song = playerValue { it.currentSong } ?: return
    val isPlaying = playerValue { it.isPlaying }
    val isLoading = playerValue { it.isLoading }
    val error = playerValue { it.error }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tint by rememberArtTint(song.thumbnail)

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var miniSpinDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = (ns - lastNs) / 1_000_000_000f
                    miniSpinDeg = (miniSpinDeg + dt * 24f) % 360f
                }
                lastNs = ns
            }
        }
    }
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .padding(horizontal = 18.dp)
            .graphicsLayer {
                translationX = offsetX.value
                translationY = offsetY.value
                val awayX = (kotlin.math.abs(offsetX.value) / (size.width.coerceAtLeast(1f))).coerceIn(0f, 1f)
                val awayY = (offsetY.value.coerceAtLeast(0f) / 140f).coerceIn(0f, 1f)
                alpha = 1f - maxOf(awayX * 0.6f, awayY * 0.65f)
                rotationZ = offsetX.value / size.width.coerceAtLeast(1f) * 6f
            }
            .clip(shape)
            .background(Color(0xFF131313))
            .border(1.dp, Color(0x0DFFFFFF), shape)
            .pointerInput(Unit) {
                var axis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                var accX = 0f
                var accY = 0f
                var up = 0f
                detectDragGestures(
                    onDragStart = { axis = 0; accX = 0f; accY = 0f; up = 0f },
                    onDragEnd = {
                        val w = size.width.toFloat()
                        scope.launch {
                            when {
                                axis == 1 && offsetX.value < -w * 0.28f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    offsetX.animateTo(-w, tween(160))
                                    MusicRepository.nextTrack()
                                    offsetX.snapTo(w * 0.35f)
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
                                }
                                axis == 1 && offsetX.value > w * 0.28f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    offsetX.animateTo(w, tween(160))
                                    MusicRepository.previousTrack()
                                    offsetX.snapTo(-w * 0.35f)
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
                                }
                                axis == 2 && up > 0f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onExpandEnd(up > 96.dp.toPx())
                                    offsetY.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium))
                                }
                                axis == 2 && offsetY.value > 48.dp.toPx() -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    offsetY.animateTo(180f, tween(150))
                                    MusicRepository.stopPlayback()
                                    offsetY.snapTo(0f)
                                }
                                else -> {
                                    launch { offsetX.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)) }
                                    offsetY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium))
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (up > 0f) onExpandEnd(false)
                        scope.launch {
                            launch { offsetX.animateTo(0f, spring()) }
                            offsetY.animateTo(0f, spring())
                        }
                    },
                ) { change, drag ->
                    change.consume()
                    accX += drag.x
                    accY += drag.y
                    if (axis == 0 && (kotlin.math.abs(accX) > 10f || kotlin.math.abs(accY) > 10f)) {
                        axis = if (kotlin.math.abs(accX) > kotlin.math.abs(accY)) 1 else 2
                    }
                    scope.launch {
                        when (axis) {
                            1 -> offsetX.snapTo(offsetX.value + drag.x)
                            2 -> {
                                up = if (up > 0f || offsetY.value <= 0f) (up - drag.y).coerceAtLeast(0f) else 0f
                                if (up > 0f) onExpandDrag(up) else offsetY.snapTo((offsetY.value + drag.y).coerceIn(0f, 140f))
                            }
                        }
                    }
                }
            }
            .clickable(onClick = onExpand),
    ) {
        Column {
            Row(
                Modifier.padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val artScale by animateFloatAsState(
                        if (isPlaying) 1f else 0.92f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                        label = "miniArtScale",
                    )
                    Art(
                        song.thumbnail,
                        Modifier
                            .size(44.dp)
                            .onGloballyPositioned { coords ->
                                onArtBoundsPositioned(coords.boundsInRoot())
                            }
                            .graphicsLayer {
                                scaleX = artScale
                                scaleY = artScale
                                
                                alpha = if (hideArt) 0f else 1f
                            },
                        RoundedCornerShape(13.dp),
                    )
                }

                AnimatedContent(
                    targetState = song.title to (error ?: song.artists.joinToString { it.name }.ifBlank { "Music" }),
                    transitionSpec = {
                        (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(120)))
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    label = "miniTitle",
                ) { (title, sub) ->
                    Column {
                        Text(
                            title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.1).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (error == null) {
                                MiniEqualizer(playing = isPlaying, color = tint.copy(alpha = 1f).let { lerp(it, Color.White, 0.35f) })
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                sub,
                                color = if (error != null) MaterialTheme.colorScheme.error else Color(0xA6FFFFFF),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                MiniRoundButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.togglePlayPause()
                    },
                    size = 42.dp,
                    filled = true,
                ) { MiniPlayPauseIcon(isPlaying, isLoading, Color.Black, 24.dp) }

                MiniRoundButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.nextTrack()
                    },
                    size = 40.dp,
                    filled = false,
                ) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(24.dp)) }
            }
            MiniProgressLine(
                accent = Color.White,
                modifier = Modifier.padding(start = 28.dp, end = 28.dp, bottom = 4.dp).clip(CircleShape),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingScreen(
    miniArt: Rect = Rect.Zero,
    onMinimize: () -> Unit,
    onOpenArtist: (ArtistItem) -> Unit = {},
    onOpenAlbum: (AlbumItem) -> Unit = {},
    morph: Float = 0f,
    hideArt: Boolean = false,
    onFullArtPositioned: (Rect) -> Unit = {},
    onDragMorph: (Float) -> Unit = {},
    onDragSettle: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val state = playerValue { it }
    val song = state.currentSong ?: return
    val isFavorite = remember(state.favoriteSongs, song.id) {
        state.favoriteSongs.any { it.id == song.id }
    }

    var showLyrics by remember(song.id) { mutableStateOf(false) }
    var lyricsFocusBlur by remember { mutableStateOf(true) }
    var showLyricsOptionsSheet by remember { mutableStateOf(false) }
    var showAudioSourcesSheet by remember { mutableStateOf(false) }
    var showMonochromeVerifySheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var isVideoFullscreen by remember(song.id) { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = showLyrics) {
        showLyrics = false
    }
    androidx.activity.compose.BackHandler(enabled = isVideoFullscreen) {
        isVideoFullscreen = false
    }
    var showVideoQualityMenu by remember { mutableStateOf(false) }
    var showAudioFxSheet by remember { mutableStateOf(false) }
    var likeBannerText by remember { mutableStateOf<String?>(null) }
    var likeBannerSeq by remember { mutableIntStateOf(0) }
    var doubleTapHeartSeq by remember { mutableIntStateOf(0) }
    val doubleTapHeartScale = remember { Animatable(0f) }
    val doubleTapHeartAlpha = remember { Animatable(0f) }

    LaunchedEffect(doubleTapHeartSeq) {
        if (doubleTapHeartSeq > 0) {
            doubleTapHeartScale.snapTo(0.4f)
            doubleTapHeartAlpha.snapTo(1f)
            doubleTapHeartScale.animateTo(
                1.18f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            )
            delay(180L)
            doubleTapHeartAlpha.animateTo(0f, tween(260))
        }
    }
    var dragY by remember { mutableFloatStateOf(0f) }
    val morphDragPx = with(LocalDensity.current) { (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.75f).dp.toPx() }
    var seek by remember(song.id) { mutableStateOf<Float?>(null) }

    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Shared-element morph is owned by MusicScreen (0 = full player, 1 = mini player).
    val effectiveMorph: () -> Float = { if (showLyrics) 0f else morph.coerceIn(0f, 1f) }
    val latestHideArt by rememberUpdatedState(hideArt)
    val chromeAlpha: () -> Float = { 1f - (effectiveMorph() * 1.8f).coerceAtMost(1f) }
    fun settleDrag(commit: Boolean) {
        if (showLyrics) {
            scope.launch {
                animate(dragY, 0f, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) { v, _ -> dragY = v }
            }
        } else {
            dragY = 0f
            onDragSettle(commit)
        }
    }
    var similarSongs by remember(song.id) { mutableStateOf<List<SongItem>>(emptyList()) }
    LaunchedEffect(song.id, state.queue) {
        val fromQueue = state.queue.filter { it.id != song.id }.take(8)
        if (fromQueue.size >= 3) {
            similarSongs = fromQueue
        } else {
            val fetched = MusicRepository.getSuggestedSongs(song, limit = 8)
            similarSongs = if (fetched.isNotEmpty()) fetched else fromQueue
        }
    }

    LaunchedEffect(likeBannerSeq) {
        if (likeBannerSeq > 0) {
            kotlinx.coroutines.delay(1800L)
            likeBannerText = null
        }
    }

    fun triggerLikeToggle() {
        val nextLiked = !isFavorite
        haptic.performHapticFeedback(if (nextLiked) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        likeBannerText = if (nextLiked) "Added to Liked Songs" else "Removed from Liked Songs"
        likeBannerSeq++
        MusicRepository.toggleFavorite(song)
    }

    val hdThumb = remember(song.thumbnail) { MusicRepository.highResArtworkUrl(song.thumbnail) }

    // Poster color extraction for mood/beat-reactive background
    var posterColors by remember(hdThumb) {
        mutableStateOf(Color(0xFFDC2626) to Color(0xFF1F1F24))
    }
    LaunchedEffect(hdThumb) {
        if (!hdThumb.isNullOrBlank()) {
            posterColors = extractPosterColors(context, hdThumb)
        }
    }

    // Static elevation: an animated shadow re-rasterises every frame, which is slow on weak GPUs.
    val glowElevation = 16.dp

    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "artScale",
    )
    val backdropBlur by animateDpAsState(
        targetValue = if (showLyrics) 72.dp else 44.dp,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "backdropBlur",
    )
    val backdropAlpha by animateFloatAsState(
        targetValue = if (showLyrics) 0.48f else 0.38f,
        animationSpec = tween(420),
        label = "backdropAlpha",
    )

    val menuBgBlur by animateDpAsState(
        targetValue = if (showOptionsSheet) 22.dp else 0.dp,
        animationSpec = tween(220),
        label = "menuBgBlur",
    )
    // Gesture detector sits on the non-translating outer Box so translationY never shifts pointer coordinates
    Box(
        modifier = Modifier
            .fillMaxSize()
            .blur(menuBgBlur)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val t = effectiveMorph()
                if (t <= 0f || miniArt.isEmpty) return@graphicsLayer
                clip = true
                shape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
                    val side = 12.dp.toPx()
                    val pad = 8.dp.toPx()
                    val r = 20.dp.toPx() * t
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(
                        side * t, (miniArt.top - pad) * t,
                        sz.width - side * t, sz.height + (miniArt.bottom + pad - sz.height) * t,
                        androidx.compose.ui.geometry.CornerRadius(r, r),
                    ))
                }
            },
        ) {
        // Solid backdrop fades out while the shared poster morphs into the mini player.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - ((effectiveMorph() - 0.8f) * 5f).coerceIn(0f, 1f) }
                .background(Color(0xFF000000)),
        )
        // Motion-blurred HD album artwork backdrop with smooth crossfade on song change
        val isCanvasMode = (state.isCanvasMode || state.playerDesign == com.nyyrox.aniverse.data.music.MusicPlayerDesign.CANVAS) && !state.isVideoMode && !showLyrics
        var canvasDragX by remember(song.id) { mutableFloatStateOf(0f) }
        val animCanvasX by animateFloatAsState(
            targetValue = canvasDragX,
            animationSpec = tween(160, easing = FastOutSlowInEasing),
            label = "canvasDragX",
        )
        if (isCanvasMode) {
            AnimatedContent(
                targetState = song,
                contentKey = { it.id },
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f)
                    .align(Alignment.TopCenter),
                transitionSpec = {
                    val dir = state.lastSlideDirection
                    (slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { dir * it } +
                        fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { -dir * it } +
                            fadeOut(tween(220)))
                },
                label = "canvasSlide",
            ) { canvasSong ->
                val canvasThumb = remember(canvasSong.thumbnail) {
                    MusicRepository.highResArtworkUrl(canvasSong.thumbnail)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(canvasSong.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    when {
                                        canvasDragX < -105f -> MusicRepository.nextTrack()
                                        canvasDragX > 105f -> MusicRepository.previousTrack()
                                    }
                                    canvasDragX = 0f
                                },
                                onDragCancel = { canvasDragX = 0f },
                            ) { _, dx ->
                                canvasDragX = (canvasDragX + dx).coerceIn(-220f, 220f)
                            }
                        }
                        .graphicsLayer {
                            if (canvasSong.id == song.id) {
                                translationX = animCanvasX
                            }
                            val t = effectiveMorph()
                            if (t <= 0f || miniArt.isEmpty) return@graphicsLayer
                            val side = size.minDimension
                            val sc = 1f + (miniArt.width / side - 1f) * t
                            scaleX = sc
                            scaleY = sc
                            translationX += (miniArt.center.x - size.width / 2) * t
                            translationY = (miniArt.center.y - size.height / 2) * t
                            clip = true
                            shape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
                                val crop = squareness(t)
                                val w = sz.width + (side - sz.width) * crop
                                val h = sz.height + (side - sz.height) * crop
                                val r = 13.dp.toPx() / sc * t
                                addRoundRect(androidx.compose.ui.geometry.RoundRect(
                                    (sz.width - w) / 2, (sz.height - h) / 2, (sz.width + w) / 2, (sz.height + h) / 2,
                                    androidx.compose.ui.geometry.CornerRadius(r, r),
                                ))
                            }
                        },
                ) {
                    if (!canvasThumb.isNullOrBlank()) {
                        AsyncImage(
                            model = canvasThumb,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (canvasSong.id == song.id && !state.canvasUrl.isNullOrBlank()) {
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { ctx ->
                                android.view.TextureView(ctx).also { tv ->
                                    MusicRepository.canvasPlayer?.setVideoTextureView(tv)
                                }
                            },
                            update = { MusicRepository.canvasPlayer?.setVideoTextureView(it) },
                            onRelease = { MusicRepository.canvasPlayer?.clearVideoTextureView(it) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawRect(
                                    Brush.verticalGradient(
                                        0.0f to Color(0x33000000),
                                        0.55f to Color(0x00000000),
                                        0.85f to Color(0xCC0A0A0A),
                                        1.0f to Color(0xFF0A0A0A),
                                    )
                                )
                            }
                    )
                }
            }
        } else {
            Crossfade(
                targetState = hdThumb,
                animationSpec = tween(520, easing = FastOutSlowInEasing),
                label = "bgPoster",
            ) { bgUrl ->
                if (!bgUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = bgUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 1f - effectiveMorph() }
                            .blur(backdropBlur)
                            .alpha(backdropAlpha),
                    )
                }
            }
        }

        // Dynamic poster/beat-reactive gradient overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - effectiveMorph() }
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(
                                posterColors.first.copy(alpha = 0.14f),
                                posterColors.second.copy(alpha = 0.45f),
                                Color(0xCC0A0A0A),
                                Color(0xF70A0A0A),
                            )
                        )
                    )
                }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) {
        val viewportHeight = maxHeight
        val scrollPx = scrollState.value.toFloat()
        val density = LocalDensity.current
        val viewportPx = with(density) { viewportHeight.toPx() }.coerceAtLeast(1f)
        val stickyAlpha = ((scrollPx - viewportPx * 0.45f) / (viewportPx * 0.22f)).coerceIn(0f, 1f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState, enabled = !showLyrics)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(viewportHeight)
                .graphicsLayer {
                    val fadeP = (scrollPx / (viewportPx * 0.7f)).coerceIn(0f, 1f)
                    alpha = 1f - fadeP * 0.35f
                    scaleX = 1f - fadeP * 0.03f
                    scaleY = 1f - fadeP * 0.03f
                    if (showLyrics) translationY = dragY
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: swipe down here minimizes Full Lyrics -> Artwork, or Artwork -> MiniPlayer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = chromeAlpha() }
                    .pointerInput(showLyrics) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragY > morphDragPx * 0.2f) {
                                    if (showLyrics) {
                                        showLyrics = false
                                        settleDrag(false)
                                    } else {
                                        settleDrag(true)
                                    }
                                } else {
                                    settleDrag(false)
                                }
                            },
                            onDragCancel = { settleDrag(false) },
                        ) { _, dy ->
                            dragY = (dragY + dy).coerceAtLeast(0f)
                            if (!showLyrics) {
                                onDragMorph((dragY / morphDragPx).coerceIn(0f, 1f))
                            }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.78f))
                        .clickable {
                            if (showLyrics) showLyrics = false else onMinimize()
                        },
                )
            }

            // Smooth transition between Artwork + Live Playing Line AND Full Synced Lyrics
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    val e = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)
                    val dir = if (targetState) 1 else -1
                    (slideInVertically(tween(650, easing = e)) { dir * it / 4 } +
                        scaleIn(androidx.compose.animation.core.keyframes { durationMillis = 650; 0.9f at 0; 1.015f at 450 }, 0.9f) +
                        fadeIn(androidx.compose.animation.core.keyframes { durationMillis = 500; 0f at 120; 0.8f at 320 })) togetherWith
                        (slideOutVertically(tween(500, easing = e)) { -dir * it / 6 } +
                            scaleOut(androidx.compose.animation.core.keyframes { durationMillis = 500; 0.98f at 150 }, targetScale = 0.9f) +
                            fadeOut(tween(300)))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "lyricsTransition",
            ) { fullLyrics ->
                if (fullLyrics) {
                    SyncedLyricsBody(state = state, focusBlur = lyricsFocusBlur)
                } else {
                    // Artwork Mode: swipe UP opens full lyrics; swipe DOWN minimizes cleanly
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                var totalDrag = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onDragEnd = {
                                        when {
                                            totalDrag < -75f -> {
                                                showLyrics = true
                                                settleDrag(false)
                                            }
                                            dragY > morphDragPx * 0.2f -> settleDrag(true)
                                            else -> settleDrag(false)
                                        }
                                    },
                                    onDragCancel = { settleDrag(false) },
                                ) { _, dy ->
                                    totalDrag += dy
                                    if (dy > 0 || dragY > 0f) {
                                        dragY = (dragY + dy).coerceAtLeast(0f)
                                        onDragMorph((dragY / morphDragPx).coerceIn(0f, 1f))
                                    }
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        var cardDragX by remember(song.id) { mutableFloatStateOf(0f) }
                        var isCardPressed by remember { mutableStateOf(false) }
                        val animatedCardX by animateFloatAsState(
                            targetValue = cardDragX,
                            animationSpec = tween(160, easing = FastOutSlowInEasing),
                            label = "cardX",
                        )
                        val pressScale by animateFloatAsState(
                            targetValue = if (isCardPressed) 0.95f else 1f,
                            animationSpec = tween(140),
                            label = "pressScale",
                        )

                        val isCanvasDesign = (state.isCanvasMode || state.playerDesign == com.nyyrox.aniverse.data.music.MusicPlayerDesign.CANVAS) && !state.isVideoMode
                        val cardAspect by animateFloatAsState(
                            targetValue = if (state.isVideoMode) state.videoAspect.coerceAtLeast(1f) else 1f,
                            animationSpec = tween(320, easing = FastOutSlowInEasing),
                            label = "cardAspect",
                        )

                        val design = state.playerDesign.let {
                            if (it == com.nyyrox.aniverse.data.music.MusicPlayerDesign.STUDIO || it == com.nyyrox.aniverse.data.music.MusicPlayerDesign.IMMERSIVE) com.nyyrox.aniverse.data.music.MusicPlayerDesign.OBSIDIAN else it
                        }
                        val cardCorner = when (design) {
                            com.nyyrox.aniverse.data.music.MusicPlayerDesign.IMMERSIVE -> 0.dp
                            com.nyyrox.aniverse.data.music.MusicPlayerDesign.STUDIO -> 18.dp
                            else -> 25.dp
                        }
                        val isStudio = design == com.nyyrox.aniverse.data.music.MusicPlayerDesign.STUDIO && !state.isVideoMode
                        val isImmersive = design == com.nyyrox.aniverse.data.music.MusicPlayerDesign.IMMERSIVE && !state.isVideoMode

                        if (isCanvasDesign) {
                            Spacer(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .pointerInput(song.id) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                when {
                                                    canvasDragX < -105f -> MusicRepository.nextTrack()
                                                    canvasDragX > 105f -> MusicRepository.previousTrack()
                                                }
                                                canvasDragX = 0f
                                            },
                                            onDragCancel = { canvasDragX = 0f },
                                        ) { _, dx ->
                                            canvasDragX = (canvasDragX + dx).coerceIn(-220f, 220f)
                                        }
                                    },
                            )
                        } else AnimatedContent(
                            targetState = song,
                            contentKey = { it.id },
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(if (isStudio) 0.72f else 1f),
                            transitionSpec = {
                                val dir = state.lastSlideDirection
                                (slideInHorizontally(tween(480, easing = FastOutSlowInEasing)) { dir * it / 2 } +
                                    scaleIn(tween(280), initialScale = 0.94f) +
                                    fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally(tween(380)) { -dir * it / 2 } +
                                        scaleOut(tween(200), targetScale = 0.92f) +
                                        fadeOut(tween(180)))
                            },
                            label = "songCard",
                        ) { cardSong ->
                            val cardThumb = remember(cardSong.thumbnail) {
                                MusicRepository.highResArtworkUrl(cardSong.thumbnail)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (cardSong.id == song.id) cardAspect else 1f)
                                    // measured BEFORE graphicsLayer so the bounds are the untransformed slot
                                    .onGloballyPositioned {
                                        if (cardSong.id == song.id) {
                                            onFullArtPositioned(it.boundsInRoot())
                                        }
                                    }
                                    .graphicsLayer {
                                        val isCur = cardSong.id == song.id
                                        val m = effectiveMorph()
                                        translationX = if (isCur) animatedCardX else 0f
                                        translationY = 0f
                                        val base = artScale * pressScale * (1f - m * 0.25f)
                                        scaleX = base
                                        scaleY = base
                                        alpha = if (isCur && latestHideArt) 0f else (1f - m).coerceIn(0f, 1f)
                                    }
                                    .clip(RoundedCornerShape(cardCorner))
                                    .pointerInput(cardSong.id, isFavorite) {
                                        detectTapGestures(
                                            onPress = {
                                                isCardPressed = true
                                                tryAwaitRelease()
                                                isCardPressed = false
                                            },
                                            onDoubleTap = {
                                                doubleTapHeartSeq++
                                                if (!isFavorite) {
                                                    triggerLikeToggle()
                                                } else {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    likeBannerText = "Added to Liked Songs"
                                                    likeBannerSeq++
                                                }
                                            },
                                        )
                                    }
                                    .pointerInput(cardSong.id) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                when {
                                                    cardDragX < -105f -> MusicRepository.nextTrack()
                                                    cardDragX > 105f -> MusicRepository.previousTrack()
                                                }
                                                cardDragX = 0f
                                            },
                                            onDragCancel = { cardDragX = 0f },
                                        ) { _, dx ->
                                            cardDragX = (cardDragX + dx).coerceIn(-220f, 220f)
                                        }
                                    },
                            ) {
                                if (design == com.nyyrox.aniverse.data.music.MusicPlayerDesign.SLEEVE && !state.isVideoMode) {
                                    SleeveArt(cardThumb, state.isPlaying, Modifier.fillMaxSize())
                                } else if (design == com.nyyrox.aniverse.data.music.MusicPlayerDesign.CASSETTE && !state.isVideoMode) {
                                    CassetteArt(cardThumb, state.isPlaying, Modifier.fillMaxSize())
                                } else if (design == com.nyyrox.aniverse.data.music.MusicPlayerDesign.BLOOM && !state.isVideoMode) {
                                    BloomArt(cardThumb, state.isPlaying, Modifier.fillMaxSize())
                                } else {
                                    Art(cardThumb, Modifier.fillMaxSize(), RoundedCornerShape(cardCorner))
                                    if (isImmersive) {
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        0.45f to Color.Transparent,
                                                        1.0f to Color(0xD8000000),
                                                    ),
                                                ),
                                        )
                                    }
                                }
                                if (cardSong.id == song.id && state.isVideoMode) {
                                    // TextureView, unlike SurfaceView, follows the card's clip, scale and fade.
                                    androidx.compose.ui.viewinterop.AndroidView(
                                        factory = { ctx ->
                                            android.view.TextureView(ctx).also { tv ->
                                                if (!isVideoFullscreen) {
                                                    MusicRepository.videoPlayer?.setVideoTextureView(tv)
                                                }
                                            }
                                        },
                                        update = { tv ->
                                            if (!isVideoFullscreen) {
                                                MusicRepository.videoPlayer?.setVideoTextureView(tv)
                                            }
                                        },
                                        onRelease = { MusicRepository.videoPlayer?.clearVideoTextureView(it) },
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .fillMaxWidth()
                                            .aspectRatio(state.videoAspect.coerceAtLeast(0.5f)),
                                    )
                                    Surface(
                                        onClick = { isVideoFullscreen = true },
                                        shape = CircleShape,
                                        color = Color(0x99000000),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Fullscreen,
                                            contentDescription = "Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.padding(7.dp).size(18.dp),
                                        )
                                    }
                                }
                                if (cardSong.id == song.id && doubleTapHeartAlpha.value > 0.01f) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFE5484D),
                                        modifier = Modifier
                                            .size(84.dp)
                                            .align(Alignment.Center)
                                            .graphicsLayer {
                                                alpha = doubleTapHeartAlpha.value
                                                scaleX = doubleTapHeartScale.value
                                                scaleY = doubleTapHeartScale.value
                                            },
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Box(Modifier.graphicsLayer { alpha = chromeAlpha() }) {
                            LivePlayingLyricPreview(
                                state = state,
                                onOpenFullLyrics = { showLyrics = true },
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.graphicsLayer { alpha = chromeAlpha() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            if (showLyrics) {
                Row(
                    modifier = Modifier
                        .padding(top = 4.dp, bottom = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showLyricsOptionsSheet = true
                        }
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Lyrics >",
                        color = Color(0xCCFFFFFF),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        song.title,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        song.artists.joinToString { it.name }.ifBlank { "Music" },
                        color = Color(0xC0FFFFFF),
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .heightIn(min = 26.dp)
                            .padding(top = 6.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        state.currentAudioSource?.let { src ->
                            Surface(
                                shape = CircleShape,
                                color = Color(0x1FFFFFFF),
                            ) {
                                Text(
                                    text = if (state.isVideoMode) "VIDEO · INNERTUBE" else src.audioSource.label.uppercase(),
                                    color = Color(0xDDFFFFFF),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    state.error?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AnimatedLikeButton(
                        liked = isFavorite,
                        onClick = { triggerLikeToggle() },
                    )
                    IconButton(
                        onClick = { showOptionsSheet = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Rounded.MoreVert, "Track options", tint = Color(0xCCFFFFFF))
                    }
                }
            }

            val duration = state.durationMs.coerceAtLeast(1L).toFloat()
            val position = seek ?: state.positionMs.toFloat().coerceIn(0f, duration)
            CapsuleSeekBar(
                playing = state.isPlaying && !state.on(com.nyyrox.aniverse.data.music.MusicFlag.ReduceMotion),
                progress = (position / duration).coerceIn(0f, 1f),
                isLoading = state.isLoading,
                onScrubStart = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                onScrub = { frac -> seek = frac * duration },
                onScrubEnd = {
                    seek?.let { MusicRepository.seekTo(it.toLong()) }
                    seek = null
                },
            )
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(
                    formatDuration(position.toLong()),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    color = Color(0x88FFFFFF),
                )
                Text(
                    formatDuration(state.durationMs),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    color = Color(0x88FFFFFF),
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                TransportButton(
                    icon = Icons.Rounded.Shuffle,
                    description = "Shuffle",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.toggleShuffle()
                    },
                    iconSize = 22.dp,
                    tint = if (state.shuffleEnabled) Color.White else Color(0x77FFFFFF),
                    showActiveDot = state.shuffleEnabled,
                )
                TransportButton(
                    icon = Icons.Rounded.SkipPrevious,
                    description = "Previous",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.previousTrack()
                    },
                    iconSize = 38.dp,
                )
                PlayPauseHero(
                    isPlaying = state.isPlaying,
                    isLoading = state.isLoading,
                    glow = posterColors.first,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.togglePlayPause()
                    },
                )
                TransportButton(
                    icon = Icons.Rounded.SkipNext,
                    description = "Next",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.nextTrack()
                    },
                    iconSize = 38.dp,
                )
                TransportButton(
                    icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    description = "Repeat",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.cycleRepeatMode()
                    },
                    iconSize = 22.dp,
                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) Color.White else Color(0x77FFFFFF),
                    showActiveDot = state.repeatMode != Player.REPEAT_MODE_OFF,
                )
            }

            // Bottom utility pills: Queue & Sleep Timer (Download lives inside the 3-dot menu)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UtilityPill(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue · ${state.queue.size}",
                    active = false,
                    onClick = { showQueueSheet = true },
                )
                UtilityPill(
                    icon = Icons.Rounded.Bedtime,
                    label = state.sleepTimerRemainingSec?.let { rem ->
                        "%d:%02d".format(rem / 60, rem % 60)
                    } ?: "Sleep timer",
                    active = state.sleepTimerRemainingSec != null,
                    onClick = { showSettingsSheet = true },
                )
            }
            if (!showLyrics) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .graphicsLayer { alpha = (1f - scrollPx / 80f).coerceIn(0f, 0.55f) }
                        .clickable {
                            scope.launch { scrollState.animateScrollTo((viewportPx * 0.88f).toInt()) }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(14.dp), tint = Color.White)
                    Text("Song info & similar", fontSize = 11.sp, color = Color.White)
                }
            }
            }
        }

        if (!showLyrics) {
            Spacer(Modifier.height(12.dp))

            // 1. Up Next Card (Scroll Keyframe)
            val upNext = state.queue.getOrNull(state.queueIndex + 1)
            if (upNext != null) {
                ScrollKeyframeCard(scrollPx = scrollPx, startPx = viewportPx * 0.12f, spanPx = viewportPx * 0.35f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A0A0C))
                            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                            .clickable { MusicRepository.playSong(upNext, state.queue) }
                            .padding(14.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Up Next", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                "Open Queue",
                                color = Color(0xAAFFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { showQueueSheet = true },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Art(upNext.thumbnail, Modifier.size(46.dp), RoundedCornerShape(8.dp))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(upNext.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(upNext.artists.joinToString { it.name }.ifBlank { "Music" }, color = Color(0x88FFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.PlayArrow, "Play next", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            // 2. Song Info & Credits Card (Material 3 Surface)
            ScrollKeyframeCard(scrollPx = scrollPx, startPx = viewportPx * 0.25f, spanPx = viewportPx * 0.38f) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF131317),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Song Info", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        InfoMetaRow("Title", song.title)
                        song.album?.let { alb ->
                            InfoMetaRow(
                                label = "Album",
                                value = alb.name,
                                clickable = true,
                                onClick = { onOpenAlbum(AlbumItem(id = alb.id, title = alb.name, thumbnail = song.thumbnail, artists = song.artists)) },
                            )
                        }
                        InfoMetaRow("Duration", formatDuration(state.durationMs.coerceAtLeast(0L)))
                        InfoMetaRow("Source", state.currentAudioSource?.audioSource?.label ?: state.audioQuality.name)
                        if (state.audioDetails.codec.isNotBlank()) {
                            InfoMetaRow("Codec", state.audioDetails.codec)
                        }
                        if (state.audioDetails.sampleRateHz > 0) {
                            InfoMetaRow("Sample Rate", "${state.audioDetails.sampleRateHz / 1000.0} kHz")
                        }
                        if (state.audioDetails.bitrateBps > 0) {
                            InfoMetaRow("Bitrate", "${state.audioDetails.bitrateBps / 1000} kbps")
                        }
                        InfoMetaRow("Audio FX", state.audioEffectMode.label)

                        if (song.artists.isNotEmpty()) {
                            HorizontalDivider(color = Color(0x14FFFFFF))
                            Text("Artists", color = Color(0x99FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            song.artists.forEach { artRef ->
                                val aId = artRef.id
                                Surface(
                                    onClick = {
                                        if (!aId.isNullOrBlank()) {
                                            onOpenArtist(ArtistItem(id = aId, title = artRef.name, thumbnail = song.thumbnail))
                                        }
                                    },
                                    enabled = !aId.isNullOrBlank(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF1A1A20),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(artRef.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        if (!aId.isNullOrBlank()) {
                                            Icon(Icons.Rounded.ChevronRight, null, tint = Color(0x77FFFFFF), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3. More Songs Like This (Material 3 Surface)
            if (similarSongs.isNotEmpty()) {
                ScrollKeyframeCard(scrollPx = scrollPx, startPx = viewportPx * 0.40f, spanPx = viewportPx * 0.40f) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF131317),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("More Songs Like This", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(10.dp))
                            similarSongs.forEach { sim ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .mochyPress { MusicRepository.playSong(sim, similarSongs) }
                                        .clip(RoundedCornerShape(14.dp))
                                        .padding(vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Art(sim.thumbnail, Modifier.size(46.dp), RoundedCornerShape(12.dp))
                                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                        Text(sim.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(sim.artists.joinToString { it.name }.ifBlank { "Music" }, color = Color(0x88FFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Rounded.PlayArrow, "Play", tint = Color(0xAAFFFFFF), modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(36.dp))
        }
        }

        // Sticky Mini Bar when scrolled down past hero
        if (stickyAlpha > 0.04f && !showLyrics) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        alpha = stickyAlpha
                        translationY = (1f - stickyAlpha) * -18f
                    }
                    .background(Color(0xF2000000))
                    .clickable { scope.launch { scrollState.animateScrollTo(0) } }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Art(hdThumb ?: song.thumbnail, Modifier.size(38.dp), RoundedCornerShape(6.dp))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(song.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artists.joinToString { it.name }.ifBlank { "Music" }, color = Color(0x99FFFFFF), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { MusicRepository.togglePlayPause() }) {
                    Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White)
                }
                AnimatedLikeButton(liked = isFavorite, onClick = { triggerLikeToggle() })
            }
        }
        }
        }

        // Bottom floating "Added to Liked Songs" pill notification
        androidx.compose.animation.AnimatedVisibility(
            visible = likeBannerText != null,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(25.dp))
                    .background(Color(0xFF0E0E11))
                    .border(1.dp, Color(0x2AFFFFFF), RoundedCornerShape(25.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavorite) Color(0xFFE5484D) else Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = likeBannerText.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            state = state,
            onDismiss = { showQueueSheet = false },
            onOpenTimer = {
                showQueueSheet = false
                showSettingsSheet = true
            },
        )
    }
    if (showSettingsSheet) {
        SleepTimerSheet(state = state, onDismiss = { showSettingsSheet = false })
    }
    if (showAudioFxSheet) {
        var fxTab by remember { mutableIntStateOf(0) }
        val fxBreathe = rememberInfiniteTransition(label = "fxBreathe")
        val fxBorderAlpha by fxBreathe.animateFloat(
            initialValue = 0.10f,
            targetValue = 0.24f,
            animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "fxBorder",
        )
        ModalBottomSheet(
            onDismissRequest = { showAudioFxSheet = false },
            containerColor = Color(0xD9101014),
            scrimColor = Color.Black.copy(alpha = 0.45f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0x55FFFFFF)) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = fxBorderAlpha),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    )
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x1EFFFFFF)),
                            contentAlignment = Alignment.Center,
                        ) {
                            MiniEqualizer(playing = state.isPlaying || state.eqEnabled, color = Color.White)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Equaliser & Audio FX",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Text(
                                "${state.audioEffectMode.label} · ${if (state.eqEnabled) state.eqPreset.label else "EQ Off"}",
                                color = Color(0x99FFFFFF),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = { showAudioFxSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xCCFFFFFF))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(CircleShape)
                        .background(Color(0x18FFFFFF))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("Audio FX", "Equaliser", "Output").forEachIndexed { tabIdx, label ->
                        val active = fxTab == tabIdx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.Transparent)
                                .clickable { fxTab = tabIdx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.Black else Color(0xCCFFFFFF),
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (fxTab) {
                        0 -> AudioFxCard()
                        1 -> EqualiserCard()
                        else -> AudioDetailsCard()
                    }
                }
            }
        }
    }
    if (showOptionsSheet) {
        TrackOptionsSheet(
            song = song,
            isFavorite = isFavorite,
            showLyrics = showLyrics,
            isVideoMode = state.isVideoMode,
            currentSourceLabel = state.currentAudioSource?.let { "${it.source} · ${it.bitrateKbps} kbps" },
            onDismiss = { showOptionsSheet = false },
            onToggleVideoMode = {
                showOptionsSheet = false
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                MusicRepository.toggleVideoMode()
            },
            onOpenAudioSources = {
                showOptionsSheet = false
                showAudioSourcesSheet = true
            },
            onOpenAudioFx = {
                showOptionsSheet = false
                showAudioFxSheet = true
            },
            onToggleFavorite = { triggerLikeToggle() },
            onOpenPlaylistPicker = {
                showOptionsSheet = false
                showPlaylistSheet = true
            },
            onToggleLyrics = {
                showLyrics = !showLyrics
                showOptionsSheet = false
            },
            onOpenQueue = {
                showOptionsSheet = false
                showQueueSheet = true
            },
            onOpenTimer = {
                showOptionsSheet = false
                showSettingsSheet = true
            },
            onGoToArtist = { artist ->
                showOptionsSheet = false
                onOpenArtist(artist)
            },
            onGoToAlbum = { album ->
                showOptionsSheet = false
                onOpenAlbum(album)
            },
        )
    }
    if (showPlaylistSheet) {
        AddToPlaylistSheet(
            song = song,
            playlists = state.playlists,
            onDismiss = { showPlaylistSheet = false },
        )
    }
    if (isVideoFullscreen && state.isVideoMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    android.view.TextureView(ctx).also { tv ->
                        MusicRepository.videoPlayer?.setVideoTextureView(tv)
                    }
                },
                update = { MusicRepository.videoPlayer?.setVideoTextureView(it) },
                onRelease = { MusicRepository.videoPlayer?.clearVideoTextureView(it) },
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .aspectRatio(state.videoAspect.coerceAtLeast(0.5f)),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .systemBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = { isVideoFullscreen = false },
                    shape = CircleShape,
                    color = Color(0x88000000),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = "Exit fullscreen",
                        tint = Color.White,
                        modifier = Modifier.padding(8.dp).size(20.dp),
                    )
                }
                Surface(
                    onClick = {
                        isVideoFullscreen = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.toggleVideoMode()
                    },
                    shape = CircleShape,
                    color = Color(0x88000000),
                ) {
                    Text(
                        text = "Switch to Audio",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = song.title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { MusicRepository.previousTrack() }) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    IconButton(onClick = { MusicRepository.togglePlayPause() }, modifier = Modifier.size(56.dp)) {
                        MiniPlayPauseIcon(state.isPlaying, state.isLoading, Color.White, 40.dp)
                    }
                    IconButton(onClick = { MusicRepository.nextTrack() }) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }
            }
        }
    }
    MonochromeAutoVerify(enabled = state.audioQuality != AudioQuality.LOW && !showMonochromeVerifySheet)

    if (showMonochromeVerifySheet) {
        MonochromeVerifySheet(
            onDismiss = { showMonochromeVerifySheet = false },
            onVerified = { showAudioSourcesSheet = false },
        )
    }
    if (showAudioSourcesSheet) {
        val monoActive by MonochromeSessionManager.hasValidSession.collectAsState()
        val srcBreathe = rememberInfiniteTransition(label = "srcBreathe")
        val srcBorderAlpha by srcBreathe.animateFloat(
            initialValue = 0.10f,
            targetValue = 0.24f,
            animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "srcBorder",
        )
        ModalBottomSheet(
            onDismissRequest = { showAudioSourcesSheet = false },
            containerColor = Color(0xD9101014),
            scrimColor = Color.Black.copy(alpha = 0.45f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = null,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = srcBorderAlpha),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .padding(bottom = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x1EFFFFFF)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Audio Sources", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Switch stream server or quality for this track", fontSize = 12.sp, color = Color(0x88FFFFFF))
                    }
                    IconButton(onClick = { showAudioSourcesSheet = false }) {
                        Icon(Icons.Rounded.Close, "Close", tint = Color(0xCCFFFFFF))
                    }
                }
                ListItem(
                    headlineContent = {
                        Text(
                            text = if (monoActive) "Monochrome Lossless (FLAC) Active" else "Unlock Monochrome Lossless (FLAC)",
                            color = if (monoActive) Color(0xFF4ADE80) else Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = if (monoActive) "Tap to refresh verification" else "Verify once (~40 min) to stream lossless FLAC first",
                            color = Color(0x88FFFFFF),
                            fontSize = 12.sp,
                        )
                    },
                    trailingContent = {
                        if (!monoActive) {
                            Text("Verify", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color(0x14FFFFFF)),
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showAudioSourcesSheet = false
                            showMonochromeVerifySheet = true
                        },
                )
                if (state.activeSources.isEmpty()) {
                    Text("No alternate sources available.", color = Color(0x77FFFFFF), fontSize = 13.sp)
                } else {
                    state.activeSources.forEach { src ->
                        val selected = src.url == state.currentAudioSource?.url
                        ListItem(
                            headlineContent = {
                                Text(
                                    src.source,
                                    color = if (selected) Color.White else Color(0xCCFFFFFF),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            supportingContent = {
                                Text(
                                    "${src.bitrateKbps} kbps · ${src.mimeType}",
                                    color = Color(0x88FFFFFF),
                                    fontSize = 12.sp,
                                )
                            },
                            trailingContent = {
                                if (selected) Icon(Icons.Rounded.Check, "Active", tint = Color.White)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    MusicRepository.switchAudioSource(src)
                                    showAudioSourcesSheet = false
                                },
                        )
                    }
                }
            }
        }
    }
    if (showLyricsOptionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLyricsOptionsSheet = false },
            containerColor = Color(0xFF060608),
            dragHandle = null,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(
                    "Lyrics Options",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mochyPress { lyricsFocusBlur = !lyricsFocusBlur }
                        .clip(RoundedCornerShape(14.dp))
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Focus blur", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text("Blur inactive lyrics lines", color = Color(0x88FFFFFF), fontSize = 12.sp)
                    }
                    Switch(
                        checked = lyricsFocusBlur,
                        onCheckedChange = { lyricsFocusBlur = it },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Lyrics Servers",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0x99FFFFFF),
                )
                Spacer(Modifier.height(8.dp))
                if (state.lyricsOptions.isEmpty()) {
                    Text(
                        if (state.isLyricsLoading) "Searching lyrics servers..." else "No alternate lyrics servers found.",
                        color = Color(0x77FFFFFF),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    state.lyricsOptions.forEach { option ->
                        val selected = option.source == state.lyricsSource
                        ListItem(
                            headlineContent = {
                                Text(
                                    option.source ?: "Lyrics",
                                    color = if (selected) Color.White else Color(0xCCFFFFFF),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            trailingContent = {
                                if (selected) Icon(Icons.Rounded.Check, "Selected", tint = Color.White)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    MusicRepository.selectLyrics(option)
                                    showLyricsOptionsSheet = false
                                },
                        )
                    }
                }
            }
        }


    }
}

@Composable
private fun ScrollKeyframeCard(
    scrollPx: Float,
    startPx: Float,
    spanPx: Float,
    content: @Composable () -> Unit,
) {
    val progress = ((scrollPx - startPx) / spanPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val eased = FastOutSlowInEasing.transform(progress)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = 0.22f + 0.78f * eased
                translationY = (1f - eased) * 44f
                val s = 0.95f + 0.05f * eased
                scaleX = s
                scaleY = s
            },
    ) {
        content()
    }
}

@Composable
private fun InfoMetaRow(
    label: String,
    value: String,
    clickable: Boolean = false,
    onClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color(0x88FFFFFF), fontSize = 13.sp, maxLines = 1)
        Text(
            value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 16.dp),
        )
    }
}

@Composable
private fun AnimatedLikeButton(
    liked: Boolean,
    onClick: () -> Unit,
) {
    val scale = remember { Animatable(1f) }
    val burst = remember { Animatable(0f) }
    var prevLiked by remember { mutableStateOf(liked) }

    LaunchedEffect(liked) {
        if (liked && !prevLiked) {
            launch {
                scale.snapTo(0.70f)
                scale.animateTo(
                    targetValue = 1.32f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
                scale.animateTo(1f, tween(140, easing = FastOutSlowInEasing))
            }
            launch {
                burst.snapTo(0.01f)
                burst.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                burst.snapTo(0f)
            }
        } else if (!liked && prevLiked) {
            scale.snapTo(0.85f)
            scale.animateTo(1f, tween(160))
        }
        prevLiked = liked
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (burst.value > 0f) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val p = burst.value
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringR = size.minDimension * (0.22f + 0.28f * p)
                val alpha = (1f - p).coerceIn(0f, 1f)
                drawCircle(
                    color = Color(0xFFE5484D).copy(alpha = alpha * 0.55f),
                    radius = ringR,
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()),
                )
                val sparkCount = 8
                for (i in 0 until sparkCount) {
                    val angle = (i * (360.0 / sparkCount)) * kotlin.math.PI / 180.0
                    val dist = size.minDimension * (0.20f + 0.27f * p)
                    val sx = cx + (kotlin.math.cos(angle) * dist).toFloat()
                    val sy = cy + (kotlin.math.sin(angle) * dist).toFloat()
                    drawCircle(
                        color = Color(0xFFE5484D).copy(alpha = alpha * 0.9f),
                        radius = (2.4f * (1f - p * 0.5f)).dp.toPx(),
                        center = Offset(sx, sy),
                    )
                }
            }
        }
        Icon(
            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (liked) Color(0xFFE5484D) else Color(0x99FFFFFF),
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

@Composable
internal fun CapsuleSeekBar(
    playing: Boolean,
    progress: Float,
    isLoading: Boolean,
    onScrubStart: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var barWidthPx by remember { mutableIntStateOf(1) }
    val clamped = progress.coerceIn(0f, 1f)
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 7.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "slimSeekHeight",
    )
    val thumbSize by animateDpAsState(
        targetValue = if (dragging) 12.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "slimSeekThumb",
    )
    // M3 Expressive wave: flows while playing, flattens on pause or scrub.
    val amplitude by animateDpAsState(if (playing && !dragging) 3.dp else 0.dp, tween(400), label = "waveAmp")
    val phase = if (playing) {
        val p by rememberInfiniteTransition(label = "wave").animateFloat(
            0f, (2 * Math.PI).toFloat(),
            infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "wavePhase",
        )
        p
    } else 0f
    val waveColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(isLoading) {
                if (isLoading) return@pointerInput
                detectTapGestures { offset ->
                    onScrubStart()
                    onScrub((offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f))
                    onScrubEnd()
                }
            }
            .pointerInput(isLoading) {
                if (isLoading) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        onScrubStart()
                        onScrub((offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onScrub((change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f))
                    },
                    onDragEnd = {
                        dragging = false
                        onScrubEnd()
                    },
                    onDragCancel = {
                        dragging = false
                        onScrubEnd()
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                color = Color.White,
                trackColor = Color(0x28FFFFFF),
            )
        } else {
            Canvas(Modifier.fillMaxWidth().height(24.dp)) {
                val mid = size.height / 2
                val end = size.width * clamped
                val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                    trackHeight.toPx() + 1.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                val wave = androidx.compose.ui.graphics.Path()
                val length = 32.dp.toPx()
                var x = 0f
                while (true) {
                    val y = mid + amplitude.toPx() * kotlin.math.sin(x / length * 2 * Math.PI.toFloat() - phase)
                    if (x == 0f) wave.moveTo(x, y) else wave.lineTo(x, y)
                    if (x >= end) break
                    x = (x + 2.dp.toPx()).coerceAtMost(end)
                }
                drawLine(
                    Color(0x33FFFFFF), androidx.compose.ui.geometry.Offset(end, mid),
                    androidx.compose.ui.geometry.Offset(size.width, mid), stroke.width, stroke.cap,
                )
                drawPath(wave, waveColor, style = stroke)
                val h = 16.dp.toPx() + thumbSize.toPx()
                drawLine(
                    waveColor, androidx.compose.ui.geometry.Offset(end, mid - h / 2),
                    androidx.compose.ui.geometry.Offset(end, mid + h / 2), 4.dp.toPx(), stroke.cap,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToPlaylistSheet(
    song: com.metrolist.innertubex.pages.SongItem,
    playlists: List<com.nyyrox.aniverse.data.music.MusicPlaylist>,
    onDismiss: () -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF060608),
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp).padding(bottom = 20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Add to playlist", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showCreate = true }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New playlist")
                }
            }
            Spacer(Modifier.height(8.dp))
            if (playlists.isEmpty()) {
                Text(
                    "No playlists yet. Tap \"New playlist\" to create one.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            } else {
                playlists.forEach { pl ->
                    val alreadyIn = pl.songs.any { it.id == song.id }
                    ListItem(
                        headlineContent = { Text(pl.name) },
                        supportingContent = { Text("${pl.songs.size} songs") },
                        leadingContent = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                        trailingContent = {
                            if (alreadyIn) Icon(Icons.Rounded.Check, null, tint = Color.White)
                        },
                        modifier = Modifier.clickable {
                            if (alreadyIn) MusicRepository.removeSongFromPlaylist(pl.id, song.id)
                            else MusicRepository.addSongToPlaylist(pl.id, song)
                            onDismiss()
                        },
                    )
                }
            }
        }


    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        MusicRepository.createPlaylist(newName, song)
                        showCreate = false
                        onDismiss()
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackOptionsSheet(
    song: com.metrolist.innertubex.pages.SongItem,
    isFavorite: Boolean,
    showLyrics: Boolean,
    isVideoMode: Boolean = false,
    currentSourceLabel: String? = null,
    onDismiss: () -> Unit,
    onToggleVideoMode: () -> Unit = {},
    onOpenAudioSources: () -> Unit = {},
    onOpenAudioFx: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onOpenPlaylistPicker: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenTimer: () -> Unit,
    onGoToArtist: (ArtistItem) -> Unit,
    onGoToAlbum: (AlbumItem) -> Unit,
) {
    val dlState = downloadStateOf(song.id)
    val itemColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = Color.White,
        supportingColor = Color(0x88FFFFFF),
        leadingIconColor = Color(0xCCFFFFFF),
    )
    val breatheTransition = rememberInfiniteTransition(label = "optionsBreathe")
    val breatheScale by breatheTransition.animateFloat(
        initialValue = 0.994f,
        targetValue = 1.004f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "optionsScale",
    )
    val breatheBorderAlpha by breatheTransition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "optionsBorder",
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xD9121216),
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = breatheScale
                    scaleY = breatheScale
                }
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = breatheBorderAlpha),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                )
                .padding(top = 12.dp, bottom = 24.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Art(song.thumbnail, Modifier.size(48.dp), RoundedCornerShape(8.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(song.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        song.artists.joinToString { it.name }.ifBlank { "Music" },
                        fontSize = 12.sp,
                        color = Color(0x88FFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ListItem(
                headlineContent = {
                    Text(
                        when (dlState?.status) {
                            com.nyyrox.aniverse.data.music.DlStatus.DONE -> "Downloaded (tap to remove)"
                            com.nyyrox.aniverse.data.music.DlStatus.RUNNING -> "Downloading ${(dlState.progress * 100).toInt()}% (tap to cancel)"
                            com.nyyrox.aniverse.data.music.DlStatus.QUEUED -> "Queued for download (tap to cancel)"
                            else -> "Download for offline playback"
                        }
                    )
                },
                leadingContent = { DownloadButton(song = song, size = 28.dp) },
                colors = itemColors,
                modifier = Modifier.clickable {
                    when (dlState?.status) {
                        null, com.nyyrox.aniverse.data.music.DlStatus.FAILED -> com.nyyrox.aniverse.data.music.DownloadRepository.download(song)
                        com.nyyrox.aniverse.data.music.DlStatus.QUEUED, com.nyyrox.aniverse.data.music.DlStatus.RUNNING -> com.nyyrox.aniverse.data.music.DownloadRepository.cancel(song.id)
                        com.nyyrox.aniverse.data.music.DlStatus.DONE -> com.nyyrox.aniverse.data.music.DownloadRepository.remove(song.id)
                    }
                },
            )
            ListItem(
                headlineContent = { Text(if (isVideoMode) "Switch to Audio" else "Switch to Video") },
                supportingContent = { Text(if (isVideoMode) "Return to audio playback" else "Play music video for this track") },
                leadingContent = { Icon(if (isVideoMode) Icons.Rounded.MusicNote else Icons.Rounded.PlayCircleOutline, null) },
                colors = itemColors,
                modifier = Modifier.clickable(onClick = onToggleVideoMode),
            )
            ListItem(
                headlineContent = { Text(if (isFavorite) "Remove from Favorites" else "Add to Favorites") },
                leadingContent = { Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null) },
                colors = itemColors,
                modifier = Modifier.clickable { onToggleFavorite(); onDismiss() },
            )
            ListItem(
                headlineContent = { Text("Add to playlist") },
                leadingContent = { Icon(Icons.Rounded.PlaylistAdd, null) },
                colors = itemColors,
                modifier = Modifier.clickable(onClick = onOpenPlaylistPicker),
            )
            ListItem(
                headlineContent = { Text(if (showLyrics) "Lyrics · On" else "Lyrics · Off") },
                leadingContent = { Icon(Icons.Rounded.Lyrics, null) },
                colors = itemColors,
                modifier = Modifier.clickable(onClick = onToggleLyrics),
            )
            ListItem(
                headlineContent = { Text("Switch Audio Source") },
                supportingContent = currentSourceLabel?.let { lbl -> { Text(lbl, fontSize = 12.sp) } },
                leadingContent = { Icon(Icons.Rounded.GraphicEq, null) },
                colors = itemColors,
                modifier = Modifier.clickable(onClick = onOpenAudioSources),
            )
            ListItem(
                headlineContent = { Text("Equaliser & Audio FX") },
                supportingContent = { Text("5-band EQ, Slowed + Reverb, Speed Up", fontSize = 12.sp) },
                leadingContent = { Icon(Icons.Rounded.Tune, null) },
                colors = itemColors,
                modifier = Modifier.clickable(onClick = onOpenAudioFx),
            )
            ListItem(
                headlineContent = { Text("Go to Queue") },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                colors = itemColors,
                modifier = Modifier.clickable(onClick = onOpenQueue),
            )
            ListItem(
                headlineContent = { Text("Sleep Timer") },
                leadingContent = { Icon(Icons.Rounded.Bedtime, null) },
                colors = itemColors,
                modifier = Modifier.clickable(onClick = onOpenTimer),
            )
            song.artists.firstOrNull { !it.id.isNullOrBlank() }?.let { art ->
                ListItem(
                    headlineContent = { Text("Go to artist · ${art.name}") },
                    leadingContent = { Icon(Icons.Rounded.Person, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        onGoToArtist(ArtistItem(id = art.id!!, title = art.name, thumbnail = song.thumbnail))
                    },
                )
            }
            song.album?.let { alb ->
                ListItem(
                    headlineContent = { Text("Go to album · ${alb.name}") },
                    leadingContent = { Icon(Icons.Rounded.Album, null) },
                    colors = itemColors,
                    modifier = Modifier.clickable {
                        onGoToAlbum(AlbumItem(id = alb.id, title = alb.name, thumbnail = song.thumbnail, artists = song.artists))
                    },
                )
            }
        }


    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnimatedQueueBeatBars(
    isPlaying: Boolean,
    barColor: Color = Color.White,
) {
    val transition = rememberInfiniteTransition(label = "queueBeat")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.00f,
        animationSpec = infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3",
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4",
    )

    val heights = if (isPlaying) listOf(bar1, bar2, bar3, bar4) else listOf(0.28f, 0.45f, 0.32f, 0.24f)
    Row(
        modifier = Modifier.size(22.dp, 18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEach { frac ->
            val animFrac by animateFloatAsState(
                targetValue = frac,
                animationSpec = tween(120),
                label = "barH",
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(animFrac.coerceIn(0.18f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(barColor),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(
    state: MusicPlayerState,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var showCustomDialog by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("") }
    val remSec = state.sleepTimerRemainingSec

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF060608),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .padding(bottom = 16.dp),
        ) {
            // Header
            val moonInf = rememberInfiniteTransition(label = "sleepMoon")
            val moonTilt by moonInf.animateFloat(
                initialValue = -8f,
                targetValue = 8f,
                animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "moonTilt",
            )
            val moonPulse by moonInf.animateFloat(
                initialValue = 0.94f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "moonPulse",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (remSec != null && remSec > 0) Color(0x284ADE80) else Color(0xFF17171A))
                        .border(1.dp, if (remSec != null && remSec > 0) Color(0x554ADE80) else Color(0x1EFFFFFF), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Bedtime,
                        null,
                        tint = if (remSec != null && remSec > 0) Color(0xFF4ADE80) else Color.White,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                rotationZ = moonTilt
                                if (remSec != null && remSec > 0) {
                                    scaleX = moonPulse
                                    scaleY = moonPulse
                                }
                            },
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Sleep timer", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        text = if (remSec != null && remSec > 0) {
                            "%d:%02d remaining".format(remSec / 60, remSec % 60)
                        } else "Fall asleep to your music",
                        fontSize = 12.5.sp,
                        color = if (remSec != null && remSec > 0) Color(0xFF4ADE80) else Color(0x88FFFFFF),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF17171A)),
                ) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color(0xCCFFFFFF), modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            // Active Timer Card with live circular countdown
            if (remSec != null && remSec > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF121215))
                        .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Sleep timer active", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0x2422C55E))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text("ACTIVE", color = Color(0xFF4ADE80), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    StopwatchDial(remSec)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1A1A1E))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(20.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                MusicRepository.setSleepTimerMinutes(null)
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Cancel timer", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            Text("Stop playback in", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(12.dp))

            // 3-Column Preset Grid
            val presets = listOf(
                5 to "5 min",
                10 to "10 min",
                15 to "15 min",
                30 to "30 min",
                45 to "45 min",
                60 to "1 hour",
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                presets.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { (mins, label) ->
                            val selected = remSec != null && abs((remSec / 60) - mins) <= 1
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Color.White else Color(0xFF141417))
                                    .border(
                                        1.dp,
                                        if (selected) Color.White else Color(0x16FFFFFF),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        MusicRepository.setSleepTimerMinutes(mins)
                                        onDismiss()
                                    }
                                    .padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.Black else Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Custom duration row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF121215))
                    .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                    .clickable { showCustomDialog = true }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Schedule, null, tint = Color(0xAAFFFFFF), modifier = Modifier.size(18.dp))
                Text("Custom duration", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 10.dp))
                Icon(Icons.Rounded.ChevronRight, null, tint = Color(0x88FFFFFF), modifier = Modifier.size(18.dp))
            }

            Spacer(Modifier.height(16.dp))

            // Turn off timer footer row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MusicRepository.setSleepTimerMinutes(null)
                        onDismiss()
                    }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Turn off timer", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (remSec == null) "Currently no timer running" else "Tap to stop sleep timer",
                        color = Color(0x77FFFFFF),
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF17171A))
                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(if (remSec == null) "Off" else "Active", color = Color(0xCCFFFFFF), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            containerColor = Color(0xFF121215),
            title = { Text("Custom Sleep Timer", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { v -> customMinutesText = v.filter { it.isDigit() }.take(3) },
                    placeholder = { Text("Minutes (e.g. 20)") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val mins = customMinutesText.toIntOrNull()
                        if (mins != null && mins > 0) {
                            MusicRepository.setSleepTimerMinutes(mins)
                            showCustomDialog = false
                            onDismiss()
                        }
                    },
                ) { Text("Set", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel", color = Color(0xAAFFFFFF)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueBottomSheet(
    state: MusicPlayerState,
    onDismiss: () -> Unit,
    onOpenTimer: () -> Unit,
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val closeScope = rememberCoroutineScope()
    val openTimer: () -> Unit = { closeScope.launch { sheetState.hide(); onOpenTimer() } }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 58.dp.toPx() }
    val queueListState = rememberLazyListState(state.queueIndex.coerceAtLeast(0))
    val haptic = LocalHapticFeedback.current

    val blockSheetDragConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: NestedScrollSource): androidx.compose.ui.geometry.Offset {
                return if (draggingKey != null) available else androidx.compose.ui.geometry.Offset.Zero
            }
        }


    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = draggingKey == null,
        containerColor = Color(0xFF060608),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockSheetDragConnection)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Playing Queue (${state.queue.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                androidx.compose.material3.TextButton(
                    onClick = { MusicRepository.clearUpcoming() },
                    enabled = state.queueIndex < state.queue.lastIndex,
                ) { Text("Clear upcoming") }
            }
            if (state.queue.isEmpty()) {
                Text(
                    "Queue is empty.",
                    Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val keyedQueue = remember(state.queue) {
                    val seen = HashMap<String, Int>()
                    state.queue.map { s ->
                        val occ = seen.getOrDefault(s.id, 0)
                        seen[s.id] = occ + 1
                        "${s.id}#$occ" to s
                    }
                }
                LazyColumn(
                    state = queueListState,
                    modifier = Modifier.heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.55f).dp),
                    userScrollEnabled = draggingKey == null,
                ) {
                    itemsIndexed(keyedQueue, key = { _, pair -> pair.first }) { idx, (itemKey, item) ->
                        val isCurrent = idx == state.queueIndex
                        val isDragging = draggingKey == itemKey
                        val liveIdx by rememberUpdatedState(idx)
                        val liveLastIdx by rememberUpdatedState(keyedQueue.lastIndex)
                        Row(
                            modifier = (if (isDragging) Modifier.zIndex(1f) else Modifier.animateItem())
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                    alpha = if (isDragging) 0.92f else 1f
                                }
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    if (isDragging) Color(0x22FFFFFF)
                                    else if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else Color.Transparent
                                )
                                .pointerInput(itemKey) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingKey = itemKey
                                            dragOffsetY = 0f
                                        },
                                        onDragEnd = {
                                            draggingKey = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingKey = null
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            while (dragOffsetY > rowHeightPx * 0.65f && liveIdx < liveLastIdx) {
                                                val from = liveIdx
                                                MusicRepository.moveQueueItem(from, from + 1)
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                dragOffsetY -= rowHeightPx
                                            }
                                            while (dragOffsetY < -rowHeightPx * 0.65f && liveIdx > 0) {
                                                val from = liveIdx
                                                MusicRepository.moveQueueItem(from, from - 1)
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                dragOffsetY += rowHeightPx
                                            }
                                        },
                                    )
                                }
                                .clickable { MusicRepository.playQueueIndex(idx) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.DragHandle,
                                contentDescription = "Hold to reorder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Art(item.thumbnail, Modifier.size(42.dp), RoundedCornerShape(8.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(
                                    item.title,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    item.artists.joinToString { it.name }.ifBlank { "Music" },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!isCurrent) {
                                IconButton(
                                    onClick = { MusicRepository.removeQueueItem(idx) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, "Remove", Modifier.size(16.dp))
                                }
                            } else {
                                AnimatedQueueBeatBars(isPlaying = state.isPlaying)
                            }
                        }
                    }
                }
            }

            // Bottom 3-tile controls bar inside Queue (Shuffle / Repeat / Timer)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QueueControlTile(
                    icon = Icons.Rounded.Shuffle,
                    label = "Shuffle",
                    active = state.shuffleEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = { MusicRepository.toggleShuffle() },
                )
                QueueControlTile(
                    icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    label = "Repeat",
                    active = state.repeatMode != Player.REPEAT_MODE_OFF,
                    modifier = Modifier.weight(1f),
                    onClick = { MusicRepository.cycleRepeatMode() },
                )
                QueueControlTile(
                    icon = Icons.Rounded.AllInclusive,
                    label = "Autoplay",
                    active = state.autoPlayRelated,
                    modifier = Modifier.weight(1f),
                    onClick = { MusicRepository.setAutoPlayRelated(!state.autoPlayRelated) },
                )
                QueueControlTile(
                    icon = Icons.Rounded.Bedtime,
                    label = state.sleepTimerRemainingSec?.let { "${(it + 59) / 60}m" } ?: "Timer",
                    active = state.sleepTimerRemainingSec != null,
                    modifier = Modifier.weight(1f),
                    onClick = openTimer,
                )
            }
        }


    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun QueueControlTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color(0x28FFFFFF) else Color(0x12FFFFFF))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = if (active) Color.White else Color(0xAAFFFFFF), modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.5.sp, color = if (active) Color.White else Color(0xAAFFFFFF), fontWeight = FontWeight.Medium)
    }
}

// "[Hook]", "(Chorus)", "[Verse 2]" style marker lines some lyric sources embed.
private val SectionMarker = Regex("^\\s*[\\[(]\\s*([A-Za-z][A-Za-z0-9 \\-]{1,24}?)\\s*[\\])]\\s*$")

/** Section chip (Hook / Verse / Chorus…) + current line + a dim peek at the next line. */
@Composable
private fun LivePlayingLyricPreview(
    state: MusicPlayerState,
    onOpenFullLyrics: () -> Unit,
) {
    val lines = state.syncedLyrics
    val activeIdx = remember(lines, state.positionMs) {
        if (lines.isEmpty()) -1 else lines.indexOfLast { state.positionMs >= it.startMillis }.coerceAtLeast(0)
    }
    val section = remember(lines, activeIdx) {
        (activeIdx downTo 0).firstNotNullOfOrNull { SectionMarker.find(lines[it].text)?.groupValues?.get(1) }
    }
    // marker lines are labels, never sung: skip to the real line
    val sungIdx = remember(lines, activeIdx) {
        if (activeIdx < 0) -1 else (activeIdx until lines.size).firstOrNull { !SectionMarker.matches(lines[it].text) } ?: -1
    }
    val activeLine = lines.getOrNull(sungIdx)
    val nextLine = remember(lines, sungIdx) {
        if (sungIdx < 0) null else (sungIdx + 1 until lines.size).map { lines[it] }.firstOrNull { !SectionMarker.matches(it.text) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth(0.90f)
            .clickable(onClick = onOpenFullLyrics)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            activeLine != null -> {
                AnimatedContent(
                    targetState = section,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    label = "lyricSection",
                ) { tag ->
                    if (tag != null) {
                        Text(
                            text = tag.uppercase(),
                            color = Color(0xCCFFFFFF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            modifier = Modifier
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x26FFFFFF))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
                AnimatedContent(
                    targetState = activeLine,
                    contentKey = { it.startMillis },
                    transitionSpec = {
                        val ease = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                        (slideInVertically(tween(520, easing = ease)) { it / 2 } +
                            scaleIn(androidx.compose.animation.core.keyframes { durationMillis = 520; 1.04f at 340 }, initialScale = 0.9f) +
                            fadeIn(tween(400))) togetherWith
                            (slideOutVertically(tween(380, easing = ease)) { -it / 2 } +
                                scaleOut(tween(240), targetScale = 0.95f) +
                                fadeOut(tween(180)))
                    },
                    label = "liveLine",
                ) { line ->
                    Text(
                        text = buildSequentialWordAnnotated(
                            line = line,
                            positionMs = state.positionMs,
                            activeColor = Color.White,
                            inactiveColor = Color(0x66FFFFFF),
                        ),
                        fontFamily = LyricsFontFamily,
                        fontSize = 16.5.sp,
                        lineHeight = 23.sp,
                        letterSpacing = (-0.2).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            !state.lyrics.isNullOrBlank() -> {
                Text("Tap or swipe up for lyrics", color = Color(0x88FFFFFF), fontSize = 13.sp)
            }
            state.isLyricsLoading -> {
                Text("Loading lyrics...", color = Color(0x66FFFFFF), fontSize = 12.5.sp)
            }
        }
    }
}

/**
 * Per-word / per-character sequential wipe using AnnotatedString so multi-line wrapped lyrics
 * fill line 1 word-by-word before line 2 begins filling (never both lines at once).
 */
internal fun buildSequentialWordAnnotated(
    line: SyncedLyricLine,
    positionMs: Long,
    activeColor: Color,
    inactiveColor: Color,
): AnnotatedString {
    if (line.words.isNotEmpty()) {
        return buildAnnotatedString {
            line.words.forEach { w ->
                val span = (w.endMillis - w.startMillis).coerceAtLeast(80L).toFloat()
                val p = ((positionMs - w.startMillis).toFloat() / span).coerceIn(0f, 1f)
                pushStyle(SpanStyle(color = lerp(inactiveColor, activeColor, p)))
                append(w.text)
                pop()
            }
        }


    }

    val hasSpaces = line.text.contains(' ')
    val rawParts = if (hasSpaces) line.text.split(" ") else line.text.map { it.toString() }
    val tokens = if (hasSpaces) {
        rawParts.mapIndexed { idx, w -> if (idx == rawParts.lastIndex) w else "$w " }
    } else rawParts

    if (tokens.size <= 1) {
        return buildAnnotatedString {
            pushStyle(SpanStyle(color = activeColor))
            append(line.text)
            pop()
        }
    }

    val totalChars = tokens.sumOf { it.trim().length.coerceAtLeast(1) }.coerceAtLeast(1)
    val lineSpan = (line.endMillis - line.startMillis).coerceAtLeast(600L).toFloat()
    var cursorMs = line.startMillis.toFloat()

    return buildAnnotatedString {
        tokens.forEach { token ->
            val weight = token.trim().length.coerceAtLeast(1).toFloat() / totalChars.toFloat()
            val tokenDur = (lineSpan * weight).coerceAtLeast(80f)
            val start = cursorMs
            cursorMs += tokenDur
            val p = ((positionMs.toFloat() - start) / tokenDur).coerceIn(0f, 1f)
            pushStyle(SpanStyle(color = lerp(inactiveColor, activeColor, p)))
            append(token)
            pop()
        }
    }
}

internal suspend fun extractPosterColors(context: Context, imageUrl: String): Pair<Color, Color> =
    withContext(Dispatchers.IO) {
        runCatching {
            val loader = SingletonImageLoader.get(context)
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .size(48, 48)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            val bmp = (result as? SuccessResult)?.image?.toBitmap() ?: return@runCatching Color(0xFFDC2626) to Color(0xFF1F1F24)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            var accentColor = Color(0xFFDC2626)
            var maxSat = -1f
            val hsv = FloatArray(3)
            for (y in 0 until bmp.height step 2) {
                for (x in 0 until bmp.width step 2) {
                    val px = bmp.getPixel(x, y)
                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = px and 0xFF
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                    android.graphics.Color.RGBToHSV(r, g, b, hsv)
                    if (hsv[1] > maxSat && hsv[2] > 0.25f) {
                        maxSat = hsv[1]
                        accentColor = Color(px)
                    }
                }
            }
            val avgColor = if (count > 0) {
                Color((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
            } else Color(0xFF1F1F24)
            accentColor to avgColor
        }.getOrElse { Color(0xFFDC2626) to Color(0xFF1F1F24) }
    }

internal fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

// ─────────────────────────────────────────────────────────────────────────────
//  Now Playing helpers
// ─────────────────────────────────────────────────────────────────────────────

/** Big play/pause: squircle when paused, circle when playing, squishes on press and glows in the art colour. */
@Composable
private fun PlayPauseHero(
    isPlaying: Boolean,
    isLoading: Boolean,
    glow: Color,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(80.dp)) {
        MiniPlayPauseIcon(isPlaying, isLoading, Color.White, 56.dp)
    }
}

/** Prev / next / shuffle / repeat: bouncy press, optional "active" dot under the icon. */
@Composable
private fun TransportButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 30.dp,
    tint: Color = Color.White,
    showActiveDot: Boolean? = null, // null = prev/next, true/false = toggle state
) {
    val container = when (showActiveDot) {
        null -> Color.Transparent
        true -> Color(0x3DFFFFFF)
        false -> Color.Transparent
    }
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(if (showActiveDot == null) 56.dp else 48.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = container, contentColor = tint),
    ) {
        Icon(icon, description, Modifier.size(if (showActiveDot == null) 32.dp else iconSize))
    }
}

/** Rounded glass chip for Queue / Sleep timer. */
@Composable
private fun UtilityPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pillScale",
    )
    val bg by animateColorAsState(if (active) Color(0x33FFFFFF) else Color.Transparent, tween(220), label = "pillBg")
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(17.dp), tint = if (active) Color.White else Color(0xCCFFFFFF))
        Text(
            label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            color = if (active) Color.White else Color(0xCCFFFFFF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LoadingShimmer(barWidthPx: Float) {
    val infinite = rememberInfiniteTransition(label = "loadingShimmer")
    val shimmerX by infinite.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "shimmerX",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0x99FFFFFF), Color.Transparent),
                        startX = (shimmerX - 0.25f) * barWidthPx,
                        endX = (shimmerX + 0.25f) * barWidthPx,
                    )
                )
            },
    )
}

@Composable
private fun StopwatchDial(remSec: Int) {
    val hand by animateFloatAsState((60 - remSec % 60) * 6f, tween(1000, easing = LinearEasing), label = "hand")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(200.dp)) {
            fun tick(deg: Float, len: Float, color: Color, width: Float) = rotate(deg) {
                drawLine(color, Offset(center.x, 0f), Offset(center.x, len), width, androidx.compose.ui.graphics.StrokeCap.Round)
            }
            repeat(60) { i ->
                val major = i % 5 == 0
                tick(i * 6f, if (major) 14.dp.toPx() else 7.dp.toPx(), Color.White.copy(if (major) 0.7f else 0.25f), 2.dp.toPx())
            }
            // ponytail: at the minute wrap the hand sweeps back once; use an Animatable if that bothers you
            tick(hand, 24.dp.toPx(), Color(0xFF4ADE80), 4.dp.toPx())
        }
        Text(
            "%02d:%02d".format(remSec / 60, remSec % 60),
            color = Color.White,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontSize = 36.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum",
            ),
        )
    }
}
