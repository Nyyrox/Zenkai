package com.nyyrox.aniverse.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated scalloped cyan-to-violet Verified Badge with a gentle breathing
 * glow and a slow, smooth diagonal shining shimmer sweep.
 */
@Composable
fun AnimatedVerifiedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp
) {
    val transition = rememberInfiniteTransition(label = "verified_badge")

    val glowAlpha by transition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.36f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "verified_glow"
    )

    val shimmerProgress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, delayMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "verified_shimmer"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val maxR = minOf(w, h) / 2f

        // 1. Soft breathing outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF38BDF8).copy(alpha = glowAlpha),
                    Color(0xFF8B5CF6).copy(alpha = glowAlpha * 0.55f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = maxR * 1.45f
            ),
            radius = maxR * 1.45f,
            center = Offset(cx, cy)
        )

        // 2. Smooth 10-lobed scalloped seal path
        val lobes = 10
        val outerR = maxR * 0.94f
        val innerR = maxR * 0.77f
        val steps = lobes * 8
        val sealPath = Path().apply {
            for (i in 0..steps) {
                val angle = (2.0 * PI * i) / steps - PI / 2.0
                val wave = 0.5 + 0.5 * cos(lobes * angle)
                val r = innerR + (outerR - innerR) * wave.toFloat()
                val px = cx + (r * cos(angle)).toFloat()
                val py = cy + (r * sin(angle)).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }

        // 3. Cyan-to-violet seal gradient fill
        drawPath(
            path = sealPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF38BDF8),
                    Color(0xFF6366F1),
                    Color(0xFF8B5CF6)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // 4. Slow diagonal shining shimmer clipped to the seal
        clipPath(sealPath) {
            val sx = shimmerProgress * w
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.42f),
                        Color.Transparent
                    ),
                    start = Offset(sx - w * 0.45f, 0f),
                    end = Offset(sx + w * 0.25f, h)
                )
            )
        }

        // 5. Crisp white checkmark centered in seal
        val checkPath = Path().apply {
            moveTo(cx - maxR * 0.34f, cy + maxR * 0.02f)
            lineTo(cx - maxR * 0.08f, cy + maxR * 0.27f)
            lineTo(cx + maxR * 0.36f, cy - maxR * 0.24f)
        }
        drawPath(
            path = checkPath,
            color = Color.White,
            style = Stroke(
                width = (maxR * 0.22f).coerceAtLeast(1.6f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
