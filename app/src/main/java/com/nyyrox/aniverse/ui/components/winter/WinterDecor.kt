package com.nyyrox.aniverse.ui.components.winter

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** One switch for every winter decoration. Runs December to February. */
object WinterSeason {
    var forceOff = false

    val isActive: Boolean
        get() {
            val month = Calendar.getInstance().get(Calendar.MONTH)
            return !forceOff && (month == Calendar.DECEMBER || month == Calendar.JANUARY || month == Calendar.FEBRUARY)
        }
}

private fun frac(v: Float) = v - floor(v)

/** Seconds since first composition. Ignores the system animation scale on purpose: this is the season's look. */
@Composable
private fun rememberWinterSeconds(): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1_000_000_000f }
    }
    return seconds
}

/**
 * Sparse two-depth snowfall. It takes no touches. Use at most one per screen.
 * Speeds are in dp per second.
 */
@Composable
fun WinterSnowfall(
    modifier: Modifier = Modifier,
    flakes: Int = 18,
    strength: Float = 0.5f
) {
    if (!WinterSeason.isActive) return
    val seconds = rememberWinterSeconds()

    Canvas(modifier) {
        val t = seconds.value
        val oneDp = 1.dp.toPx()
        for (i in 0 until flakes) {
            val sx = frac(i * 0.618034f + 0.13f)
            val sy = frac(i * 0.754877f + 0.29f)
            val near = i % 4 == 0
            val speed = (if (near) 24f else 11f) + 6f * frac(i * 0.37f)
            val travel = frac(sy + t * speed.dp.toPx() / size.height.coerceAtLeast(1f))
            val sway = sin(t * (0.5f + 0.5f * sx) + i) * (if (near) 10f else 5f).dp.toPx()
            val edge = (travel * 8f).coerceAtMost(1f) * ((1f - travel) * 4f).coerceAtMost(1f)
            val a = strength * edge * (if (near) 1f else 0.7f)
            val cx = sx * size.width + sway
            val cy = travel * size.height
            val center = Offset(cx, cy)
            val r = (if (near) 2.6f else 1.4f) * oneDp

            // Soft outer halo + mid frost glow for textured depth instead of flat dots.
            drawCircle(color = Color(0xFFBFE0FF), radius = r * 2.1f, center = center, alpha = a * 0.18f)
            drawCircle(color = Color(0xFFEAF4FF), radius = r * 1.15f, center = center, alpha = a * 0.48f)

            if (near) {
                // 6-point crystalline snowflake arms rotating gently.
                val armLen = r * 1.75f
                val spin = t * (0.45f + 0.25f * frac(i * 0.23f)) + i
                val stroke = (0.85f * oneDp).coerceAtLeast(1f)
                for (k in 0 until 3) {
                    val ang = spin + k * (PI.toFloat() / 3f)
                    val dx = cos(ang) * armLen
                    val dy = sin(ang) * armLen
                    drawLine(
                        color = Color.White,
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy),
                        strokeWidth = stroke,
                        alpha = a * 0.85f
                    )
                }
                drawCircle(color = Color.White, radius = r * 0.52f, center = center, alpha = a)
            } else {
                drawCircle(color = Color.White, radius = r * 0.65f, center = center, alpha = a * 0.9f)
            }
        }
    }
}

/**
 * Snow settled on a card's top edge: deeper in the corners, thin in the middle
 * so it never covers the header. The drift twinkles and a few flakes slip off it.
 * All motion is read in the draw phase, so the card never recomposes for it.
 */
fun Modifier.winterSnowCap(corner: Dp): Modifier =
    if (!WinterSeason.isActive) this else composed {
    val seconds = rememberWinterSeconds()
    drawWithCache {
        val w = size.width
        val r = corner.toPx()
        val u = 1.dp.toPx()
        val cap = Path().apply {
            moveTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            // Lower edge of the drift, right to left.
            cubicTo(w - 2 * u, 8 * u, w - 14 * u, 11 * u, w - 30 * u, 7 * u)
            cubicTo(w * 0.82f, 3 * u, w * 0.76f, 6 * u, w * 0.68f, 3 * u)
            cubicTo(w * 0.55f, 1 * u, w * 0.45f, 3 * u, w * 0.36f, 2 * u)
            cubicTo(w * 0.28f, 6 * u, w * 0.22f, 2 * u, 46 * u, 5 * u)
            cubicTo(32 * u, 12 * u, 24 * u, 6 * u, 16 * u, 9 * u)
            cubicTo(8 * u, 13 * u, 1 * u, 9 * u, 0f, r)
            close()
        }
        val fill = Brush.verticalGradient(
            listOf(Color(0xF2FFFFFF), Color(0xCCBFD9F2)),
            startY = 0f,
            endY = 12 * u
        )
        onDrawWithContent {
            drawContent()
            drawPath(cap, fill)
            val t = seconds.value
            // Flakes leave the drift and fall a short way down the card.
            for (i in 0 until 5) {
                val p = frac(t / (5f + i) + i * 0.37f)
                val x = frac(i * 0.618034f + 0.21f) * w + sin(t * 0.8f + i * 1.7f) * 4 * u
                val fade = (p * 6f).coerceAtMost(1f) * ((1f - p) * 3f).coerceAtMost(1f)
                drawCircle(Color(0xFFEAF4FF), (1.1f + 0.3f * (i % 3)) * u, Offset(x, (6f + p * 58f) * u), alpha = 0.75f * fade)
            }
            // Slow twinkles on the drift.
            for (i in 0 until 3) {
                val tw = sin(t * 1.4f + i * 2.1f).coerceAtLeast(0f).let { it * it * it }
                if (tw > 0.02f) {
                    val cx = frac(i * 0.754877f + 0.11f) * w
                    val cy = (3f + 2f * i) * u
                    val arm = (1f + 3f * tw) * u
                    drawLine(Color.White, Offset(cx - arm, cy), Offset(cx + arm, cy), u, alpha = tw)
                    drawLine(Color.White, Offset(cx, cy - arm), Offset(cx, cy + arm), u, alpha = tw)
                }
            }
        }
    }
    }
