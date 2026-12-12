package com.nyyrox.aniverse.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val scope = rememberCoroutineScope()
    val transition = rememberInfiniteTransition(label = "verified_badge")
    var showBubble by remember { mutableStateOf(false) }

    val clickRotation = remember { Animatable(0f) }
    val clickShimmer = remember { Animatable(-0.6f) }
    var isBursting by remember { mutableStateOf(false) }

    LaunchedEffect(showBubble) {
        if (showBubble) {
            delay(2600L)
            showBubble = false
        }
    }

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

    Box(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            showBubble = !showBubble
            scope.launch {
                clickRotation.snapTo(0f)
                clickRotation.animateTo(
                    targetValue = 360f,
                    animationSpec = keyframes {
                        durationMillis = 1050
                        // Slow wind-up -> fast spin -> smooth decelerate
                        0f at 0 using CubicBezierEasing(0.32f, 0f, 0.85f, 0.15f)
                        65f at 260 using CubicBezierEasing(0.35f, 0f, 0.25f, 1f)
                        305f at 680 using CubicBezierEasing(0.18f, 0.7f, 0.2f, 1f)
                        360f at 1050
                    }
                )
            }
            scope.launch {
                isBursting = true
                clickShimmer.snapTo(-0.6f)
                clickShimmer.animateTo(1.8f, tween(820, easing = EaseInOutSine))
                isBursting = false
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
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
        }

        // Rotating scalloped seal + shimmer sweep
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer { rotationZ = clickRotation.value }
        ) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val maxR = minOf(w, h) / 2f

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

            // 4. Slow diagonal shining shimmer (or bright click burst shimmer) clipped to the seal
            clipPath(sealPath) {
                val activeShimmer = if (isBursting) clickShimmer.value else shimmerProgress
                val shimmerAlpha = if (isBursting) 0.78f else 0.42f
                val sx = activeShimmer * w
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = shimmerAlpha),
                            Color.Transparent
                        ),
                        start = Offset(sx - w * 0.45f, 0f),
                        end = Offset(sx + w * 0.25f, h)
                    )
                )
            }
        }

        // 5. Crisp white checkmark stays upright & centered
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val maxR = minOf(w, h) / 2f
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

        if (showBubble) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -90),
                onDismissRequest = { showBubble = false }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xF0121218))
                        .border(0.75.dp, Color(0x5538BDF8), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Verified by Developer",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Clickable Verified tick that pops up a compact "Verified by Developer" bubble when tapped.
 */
@Composable
fun VerifiedTickWithBubble(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = Color(0xFF38BDF8)
) {
    var showBubble by remember { mutableStateOf(false) }

    LaunchedEffect(showBubble) {
        if (showBubble) {
            delay(2400L)
            showBubble = false
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Default.Verified,
            contentDescription = "Verified by Developer",
            tint = tint,
            modifier = Modifier
                .size(size)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showBubble = !showBubble }
        )

        if (showBubble) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -86),
                onDismissRequest = { showBubble = false }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xF0121218))
                        .border(0.75.dp, Color(0x5538BDF8), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Verified by Developer",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
