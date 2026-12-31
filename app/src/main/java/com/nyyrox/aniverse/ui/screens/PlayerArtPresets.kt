@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.nyyrox.aniverse.ui.screens

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.basicMarquee
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.music.MusicRepository
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Degrees that advance only while [playing], so pausing freezes in place instead of snapping back. */
@Composable
private fun rememberSpin(playing: Boolean, degPerSec: Float): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        var last = withFrameNanos { it }
        while (playing) withFrameNanos {
            angle.floatValue = (angle.floatValue + (it - last) / 1e9f * degPerSec) % 360f
            last = it
        }
    }
    return angle
}

private val Scallop = GenericShape { s, _ ->
    for (i in 0..360 step 3) {
        val a = i * PI.toFloat() / 180f
        val r = s.minDimension / 2 * (0.94f + 0.06f * cos(a * 10))
        val x = s.width / 2 + r * cos(a)
        val y = s.height / 2 + r * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Record slides out of its sleeve and spins while playing. */
@Composable
internal fun SleeveArt(thumb: String?, playing: Boolean, modifier: Modifier = Modifier) {
    val spin by rememberSpin(playing, 60f)
    val out by animateFloatAsState(if (playing) 1f else 0f, tween(650), label = "sleeve")
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val side = maxWidth * 0.72f
        Box(
            Modifier.offset(x = (maxWidth - side) * out).size(side)
                .graphicsLayer { rotationZ = spin }.clip(CircleShape).background(Color(0xFF111114)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                for (i in 4..9) drawCircle(Color(0x18FFFFFF), size.minDimension / 2 * i / 10f, style = Stroke(1.dp.toPx()))
            }
            Art(thumb, Modifier.fillMaxSize(0.38f), CircleShape)
        }
        Art(thumb, Modifier.size(side), RoundedCornerShape(12.dp))
    }
}

/** Tape whose label is the cover art; both reels turn with playback. */
@Composable
internal fun CassetteArt(thumb: String?, playing: Boolean, modifier: Modifier = Modifier) {
    val spin by rememberSpin(playing, 140f)
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1.55f).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1C1B20))) {
            Art(thumb, Modifier.padding(12.dp).fillMaxWidth().fillMaxHeight(0.74f), RoundedCornerShape(10.dp))
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height * 0.46f
                drawRoundRect(
                    Color(0xE6101014), Offset(size.width * 0.17f, y - size.height * 0.17f),
                    Size(size.width * 0.66f, size.height * 0.34f),
                    androidx.compose.ui.geometry.CornerRadius(size.height * 0.17f),
                )
                for (cx in listOf(0.3f, 0.7f)) {
                    val c = Offset(size.width * cx, y)
                    val r = size.height * 0.12f
                    drawCircle(Color(0xFFE8E6EF), r, c)
                    drawCircle(Color(0xFF101014), r * 0.55f, c)
                    for (k in 0..5) {
                        val a = (spin + k * 60f) * PI.toFloat() / 180f
                        drawLine(Color(0xFFE8E6EF), c + Offset(cos(a), sin(a)) * (r * 0.25f), c + Offset(cos(a), sin(a)) * (r * 0.6f), 3.dp.toPx())
                    }
                }
                drawRect(accent, Offset(0f, size.height * 0.86f), Size(size.width, size.height * 0.05f))
            }
        }
    }
}

/** M3 Expressive scalloped cover that turns slowly, with a breathing halo. */
@Composable
internal fun BloomArt(thumb: String?, playing: Boolean, modifier: Modifier = Modifier) {
    val spin by rememberSpin(playing, 14f)
    val grow by animateFloatAsState(if (playing) 1f else 0.9f, tween(600), label = "bloom")
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier.graphicsLayer { scaleX = grow; scaleY = grow }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = -spin }.clip(Scallop).background(accent.copy(alpha = 0.35f)))
        // Shape turns, picture stays upright.
        Box(Modifier.fillMaxSize(0.9f).graphicsLayer { rotationZ = spin; clip = true; shape = Scallop }) {
            Art(thumb, Modifier.fillMaxSize().graphicsLayer { rotationZ = -spin; scaleX = 1.1f; scaleY = 1.1f }, RoundedCornerShape(0.dp))
        }
    }
}

/** Full-screen turntable: record bleeding off the left, tonearm, side controls, lyric card. */
@Composable
internal fun TurntablePlayer(
    state: com.nyyrox.aniverse.data.music.MusicPlayerState,
    liked: Boolean,
    onLike: () -> Unit,
    onQueue: () -> Unit,
    onLyrics: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    morph: () -> Float,
    miniArt: androidx.compose.ui.geometry.Rect,
    hideArt: Boolean,
    onArtPositioned: (androidx.compose.ui.geometry.Rect) -> Unit,
    seekBar: @Composable () -> Unit,
) {
    val song = state.currentSong ?: return
    val spin by rememberSpin(state.isPlaying, 40f)
    val progress = (state.positionMs.toFloat() / state.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    // Off the record when paused; creeps inward as the song plays.
    val arm by animateFloatAsState(if (state.isPlaying) 2f + progress * 12f else -18f, tween(700), label = "arm")
    val line = state.syncedLyrics.lastOrNull { it.startMillis <= state.positionMs }

    var origin by remember { mutableStateOf(Offset.Zero) }
    var slot by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val fade: () -> Float = { 1f - (morph() * 1.8f).coerceAtMost(1f) }

    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.boundsInRoot().topLeft }.pointerInput(Unit) {
            detectVerticalDragGestures(onDragEnd = onDragEnd, onDragCancel = onDragEnd) { _, dy -> onDrag(dy) }
        },
    ) {
        val disc = minOf(maxWidth * 1.02f, maxHeight * 0.58f)
        Box(
            Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset(x = -disc * 0.17f, y = 4.dp).size(disc)
                // measured before graphicsLayer: the resting slot
                .onGloballyPositioned { slot = it.boundsInRoot() }
                .graphicsLayer {
                    val t = morph()
                    if (t <= 0f || miniArt.isEmpty || slot.isEmpty) return@graphicsLayer
                    val c = slot.center - origin
                    val sc = 1f + (miniArt.width / (size.width * 0.64f) - 1f) * t
                    scaleX = sc
                    scaleY = sc
                    translationX = (miniArt.center.x - c.x) * t
                    translationY = (miniArt.center.y - c.y) * t
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - squareness(morph()) }) {
                drawCircle(Color(0xFF0B0B0D))
                for (i in 0..11) drawCircle(Color(0x14FFFFFF), size.minDimension / 2 * (0.68f + i * 0.027f), style = Stroke(1.dp.toPx()))
            }
            Art(
                song.thumbnail,
                Modifier.fillMaxSize(0.64f)
                    .onGloballyPositioned { onArtPositioned(it.boundsInRoot()) }
                    .graphicsLayer {
                        val c = squareness(morph())
                        // unwind the shortest way so the square lands upright
                        rotationZ = (if (spin > 180f) spin - 360f else spin) * (1f - c)
                        clip = true
                        shape = RoundedCornerShape(percent = (50 - 20 * c).toInt())
                    },
                androidx.compose.ui.graphics.RectangleShape,
            )
        }
        val armH = disc * 1.2f
        Canvas(Modifier.align(Alignment.TopEnd).size(disc * 0.62f, armH).graphicsLayer { alpha = fade() }) {
            val pivot = Offset(size.width * 0.78f, size.height * 0.08f)
            drawCircle(Color(0xFF141416), 36.dp.toPx(), pivot)
            rotate(arm, pivot) {
                val tip = Offset(size.width * 0.2f, size.height * 0.82f)
                drawLine(Color(0xFFB9BCC4), pivot, tip, 9.dp.toPx(), StrokeCap.Round)
                val d = (tip - pivot) / (tip - pivot).getDistance()
                drawLine(Color(0xFF222226), tip - d * 10.dp.toPx(), tip + d * 36.dp.toPx(), 26.dp.toPx())
                drawLine(Color(0xFF2C2C31), pivot - d * 24.dp.toPx(), pivot + d * 20.dp.toPx(), 34.dp.toPx())
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = fade() }.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
            Column(Modifier.align(Alignment.End), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SidePill(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like", onLike)
                SidePill(Icons.Rounded.FastRewind, "Previous") { MusicRepository.previousTrack() }
                SidePill(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause") { MusicRepository.togglePlayPause() }
                SidePill(Icons.Rounded.FastForward, "Next") { MusicRepository.nextTrack() }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onQueue, Modifier.size(48.dp)) { Icon(Icons.Rounded.KeyboardArrowUp, "Queue") }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.basicMarquee())
                    Text(song.artists.joinToString { it.name }, color = Color(0x99FFFFFF), fontSize = 16.sp, maxLines = 1)
                    state.currentAudioSource?.let { Text(it.audioSource.label, color = Color(0x77FFFFFF), fontSize = 11.sp) }
                }
            }
            seekBar()
            Surface(onClick = onLyrics, shape = RoundedCornerShape(28.dp), color = Color(0x14FFFFFF), modifier = Modifier.fillMaxWidth()) {
                Text(
                    line?.let { buildSequentialWordAnnotated(it, state.positionMs, Color.White, Color(0x66FFFFFF)) }
                        ?: androidx.compose.ui.text.AnnotatedString("Lyrics"),
                    Modifier.padding(20.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun SidePill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Color(0x1AFFFFFF), modifier = Modifier.size(64.dp, 46.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label, tint = Color.White) }
    }
}

/** 0 until 35% of the drag, then eases to 1: how far the shape has turned into the mini square. */
internal fun squareness(t: Float): Float {
    val k = ((t - 0.35f) / 0.65f).coerceIn(0f, 1f)
    return k * k * (3f - 2f * k)
}
