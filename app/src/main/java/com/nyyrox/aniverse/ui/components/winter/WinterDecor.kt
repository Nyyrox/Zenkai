package com.nyyrox.aniverse.ui.components.winter

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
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
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1_000_000_000f }
    }

    Canvas(modifier) {
        val t = seconds.floatValue
        for (i in 0 until flakes) {
            val sx = frac(i * 0.618034f + 0.13f)
            val sy = frac(i * 0.754877f + 0.29f)
            val near = i % 4 == 0
            val speed = (if (near) 24f else 11f) + 6f * frac(i * 0.37f)
            val travel = frac(sy + t * speed.dp.toPx() / size.height.coerceAtLeast(1f))
            val sway = sin(t * (0.5f + 0.5f * sx) + i) * (if (near) 10f else 5f).dp.toPx()
            val edge = (travel * 8f).coerceAtMost(1f) * ((1f - travel) * 4f).coerceAtMost(1f)
            drawCircle(
                color = Color(0xFFEAF4FF),
                radius = (if (near) 2.4f else 1.3f).dp.toPx(),
                center = Offset(sx * size.width + sway, travel * size.height),
                alpha = strength * edge * (if (near) 1f else 0.7f)
            )
        }
    }
}

/**
 * Snow settled on a card's top edge: deeper in the corners, thin in the middle
 * so it never covers the header. Static, so it costs nothing while scrolling.
 */
fun Modifier.winterSnowCap(corner: Dp): Modifier =
    if (!WinterSeason.isActive) this else drawWithCache {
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
        }
    }
