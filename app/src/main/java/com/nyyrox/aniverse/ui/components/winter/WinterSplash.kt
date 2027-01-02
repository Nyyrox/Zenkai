package com.nyyrox.aniverse.ui.components.winter

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui.theme.ZenkaiFontFamily
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.cos
import kotlinx.coroutines.delay

private const val END_MS = 2600f
/** Playback speed of the timeline below. Lower is slower. */
private const val SPEED = 0.6f
private const val EXIT_MS = 2250f
private val Ink = Color(0xFF09090C)
private val Red = Color(0xFFFF1F3D)

// The Zenkai Z in artwork units. Two halves lock together.
private val TOP = listOf(338f to 555f, 478f to 420f, 848f to 420f, 848f to 448f, 820f to 468f, 478f to 468f)
private val LOW = listOf(720f to 468f, 820f to 468f, 398f to 792f, 850f to 792f, 958f to 690f, 790f to 856f, 220f to 856f)

private class Ledge(val ax: Float, val ay: Float, val bx: Float, val by: Float, val r: Float)

private val LEDGES = listOf(
    Ledge(478f, 421f, 640f, 421f, 15f),
    Ledge(345f, 549f, 474f, 426f, 11f),
    Ledge(250f, 832f, 697f, 480f, 17f),
    Ledge(482f, 790f, 850f, 792f, 15f),
    Ledge(858f, 783f, 945f, 697f, 10f)
)

private fun clamp(v: Float) = v.coerceIn(0f, 1f)
private fun seg(t: Float, from: Float, to: Float) = clamp((t - from) / (to - from))
private fun out(p: Float) = 1f - (1f - p) * (1f - p) * (1f - p)
private fun back(p: Float): Float {
    val c = 1.35f
    val q = p - 1f
    return 1f + (c + 1f) * q * q * q + c * q * q
}
private fun frac(v: Float) = v - floor(v)
private fun hash(n: Int) = frac(sin(n * 12.9898f) * 43758.547f)

/** Maps artwork units to screen pixels. */
private class Stage(width: Float, height: Float, zoom: Float) {
    val k = min(width * 0.84f, height * 0.55f) / 1000f * zoom
    val cx = width / 2f
    val cy = height * 0.42f
    fun at(x: Float, y: Float, dx: Float = 0f, dy: Float = 0f) =
        Offset(cx + (x - 715f + dx) * k, cy + (y - 480f + dy) * k)

    fun shape(points: List<Pair<Float, Float>>, dx: Float = 0f, dy: Float = 0f) = Path().apply {
        points.forEachIndexed { i, (x, y) ->
            val p = at(x, y, dx, dy)
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
}

/**
 * Full-screen winter launch: the Z locks together, a blade strikes through it,
 * the hat drops on and snow settles. About 4.3 seconds; tap to skip.
 */
@Composable
fun WinterSplash(onFinished: () -> Unit) {
    val clock = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }
    val hat = ImageBitmap.imageResource(R.drawable.splash_winter_hat)
    val snow = ImageBitmap.imageResource(R.drawable.splash_winter_snow)

    LaunchedEffect(skipped) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            clock.snapTo(EXIT_MS - 1f)
            delay(800L)
        } else {
            if (skipped && clock.value < EXIT_MS) clock.snapTo(EXIT_MS)
            val left = (END_MS - clock.value).toInt()
            // A tap should still leave quickly, so only the normal run is slowed.
            val duration = if (skipped) left else (left / SPEED).toInt()
            clock.animateTo(END_MS, tween(duration, easing = LinearEasing))
        }
        onFinished()
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - out(seg(clock.value, EXIT_MS, END_MS)) }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                skipped = true
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.value
            val stage = Stage(size.width, size.height, 1f + 0.08f * out(seg(t, EXIT_MS, END_MS)))
            drawRect(Ink)
            val glowCenter = Offset(stage.cx, stage.cy)
            drawCircle(
                Brush.radialGradient(
                    listOf(Red.copy(alpha = 0.24f * out(seg(t, 200f, 900f))), Color.Transparent),
                    center = glowCenter,
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = glowCenter
            )
            drawFlakes(t)
            drawStreak(stage, t)
            drawMark(stage, t)
            drawLedgeSnow(stage, t)
            drawHat(stage, t, hat)
            drawPuff(stage, t)
            drawSnowbank(t, snow)
        }

        val density = LocalDensity.current
        val wordTop = with(density) {
            val stage = Stage(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), 1f)
            (stage.cy + 376f * stage.k).toDp() + 40.dp
        }
        Column(
            Modifier.fillMaxWidth().offset(y = wordTop),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                "ZENKAI".forEachIndexed { i, letter ->
                    Text(
                        letter.toString(),
                        color = Color.White,
                        fontFamily = ZenkaiFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 38.sp,
                        modifier = Modifier.graphicsLayer {
                            val q = out(seg(clock.value, 1150f + i * 55f, 1470f + i * 55f))
                            alpha = q
                            translationY = (1f - q) * 22.dp.toPx()
                        }
                    )
                }
            }
            Text(
                "WINTER UPDATE",
                color = Color(0xFFA0A2B0),
                fontSize = 11.sp,
                letterSpacing = 6.sp,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .graphicsLayer {
                        val q = out(seg(clock.value, 1550f, 2000f))
                        alpha = q
                        translationY = (1f - q) * 8.dp.toPx()
                    }
            )
        }
    }
}

private fun DrawScope.drawFlakes(t: Float) {
    for (i in 0 until 70) {
        val near = i % 5 == 0
        val y = frac(hash(i + 100) + t / 1000f * (if (near) 0.11f else 0.05f)) * size.height
        val x = hash(i + 1) * size.width + sin(t / 700f + i) * (if (near) 7f else 3.5f).dp.toPx()
        drawCircle(
            Color(0xFFEBF2FF),
            radius = (if (near) 1.6f else 0.8f).dp.toPx(),
            center = Offset(x, y),
            alpha = if (near) 0.65f else 0.4f
        )
    }
}

private fun DrawScope.drawStreak(stage: Stage, t: Float) {
    val s = seg(t, 330f, 640f)
    if (s <= 0f || s >= 1f) return
    val length = size.width * 1.5f
    val head = -length + out(s) * length * 2f
    val tail = head - size.width * 0.9f
    val origin = stage.at(694f, 612f)
    fun along(d: Float) = Offset(origin.x + 0.797f * d, origin.y - 0.604f * d)
    drawLine(Red, along(tail), along(head), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round, alpha = 0.9f * (1f - s))
}

private fun DrawScope.drawMark(stage: Stage, t: Float) {
    val join = out(seg(t, 80f, 430f))
    val squash = sin(seg(t, 950f, 1150f) * PI.toFloat()) * 9f
    val fade = seg(t, 80f, 220f)
    drawPath(stage.shape(TOP, -(1f - join) * 700f, squash), Red, alpha = fade)
    drawPath(stage.shape(LOW, (1f - join) * 700f, squash * 0.3f), Red, alpha = fade)

    // The white blade shoots from lower left to upper right.
    val b = out(seg(t, 400f, 620f))
    if (b > 0f) {
        drawPath(
            stage.shape(
                listOf(
                    463f to 765f,
                    463f + (868f - 463f) * b to 765f + (458f - 765f) * b,
                    545f + (925f - 545f) * b to 765f + (478f - 765f) * b,
                    545f to 765f
                )
            ),
            Color(0xFFF8F8FA)
        )
    }
}

private fun DrawScope.drawLedgeSnow(stage: Stage, t: Float) {
    val progress = seg(t, 1000f, 1700f)
    if (progress <= 0f) return
    // Blue-grey underside first, then the white top.
    listOf(5f to Color(0xFFAABEDC), 0f to Color(0xFFF8FBFF)).forEach { (drop, color) ->
        LEDGES.forEachIndexed { l, ledge ->
            val count = (hypot(ledge.bx - ledge.ax, ledge.by - ledge.ay) / 9f).toInt() + 1
            for (i in 0..count) {
                val f = i / count.toFloat()
                val seed = l * 101 + i
                val taper = 0.35f + 0.65f * sin(f * PI.toFloat())
                val r = ledge.r * taper * (0.6f + 0.5f * hash(seed)) * out(clamp(progress * 1.6f - f * 0.6f))
                val q = r * stage.k
                if (q < 0.5f) continue
                val c = stage.at(
                    ledge.ax + (ledge.bx - ledge.ax) * f + (hash(seed + 7) - 0.5f) * 6f,
                    ledge.ay + (ledge.by - ledge.ay) * f + (hash(seed + 13) - 0.6f) * 7f + drop
                )
                drawOval(color, topLeft = Offset(c.x - q, c.y - q * 0.72f), size = Size(q * 2f, q * 1.44f))
            }
        }
    }
}

private fun DrawScope.drawHat(stage: Stage, t: Float, hat: ImageBitmap) {
    if (seg(t, 650f, 1100f) <= 0f) return
    val e = back(seg(t, 650f, 1100f))
    val center = stage.at(855f, 375f, dy = -(1f - e) * 520f)
    val w = 750f * stage.k
    val h = 560f * stage.k
    rotate(-16f * (1f - e), pivot = center) {
        drawImage(
            hat,
            dstOffset = IntOffset((center.x - w / 2f).toInt(), (center.y - h / 2f).toInt()),
            dstSize = IntSize(w.toInt(), h.toInt()),
            alpha = seg(t, 650f, 760f)
        )
    }
}

private fun DrawScope.drawPuff(stage: Stage, t: Float) {
    val p = seg(t, 960f, 1450f)
    if (p <= 0f || p >= 1f) return
    for (i in 0 until 18) {
        val angle = PI.toFloat() * (0.75f + 1.3f * hash(i + 300))
        val dist = (60f + 170f * hash(i + 330)) * out(p)
        val at = stage.at(700f + i * 16f + cos(angle) * dist, 400f + sin(angle) * dist * 0.6f + 120f * p * p)
        drawCircle(Color.White, (4f + 6f * hash(i + 360)) * stage.k * (1f - p * 0.6f), at, alpha = 0.86f * (1f - p))
    }
}

/** Photographed snow from the winter artwork, with a shaded copy behind for depth. */
private fun DrawScope.drawSnowbank(t: Float, snow: ImageBitmap) {
    val rise = (1f - out(seg(t, 0f, 900f))) * 60.dp.toPx()
    val w = size.width.toInt()
    // Capped so it stays a bank, not a wall, on wide screens.
    val h = min(size.width * snow.height / snow.width, size.height * 0.22f).toInt()
    val top = size.height - h + rise

    scale(scaleX = -1f, scaleY = 1f) {
        drawImage(
            snow,
            dstOffset = IntOffset(0, (top - h * 0.28f).toInt()),
            dstSize = IntSize(w, h),
            colorFilter = ColorFilter.tint(Color(0xFF576385), BlendMode.Modulate)
        )
    }
    drawImage(snow, dstOffset = IntOffset(0, top.toInt()), dstSize = IntSize(w, h))
}
