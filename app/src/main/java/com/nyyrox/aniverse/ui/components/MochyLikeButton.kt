package com.nyyrox.aniverse.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val LikeRed = Color(0xFFE5484D)

/** Springy heart + ring burst + rolling count. All drawing scales with [size]. */
@Composable
fun MochyLikeButton(
    liked: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    onCountClick: (() -> Unit)? = null,
) {
    val scale = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) } // 1f = idle
    var previous by remember { mutableStateOf(liked) }

    LaunchedEffect(liked) {
        if (liked == previous) return@LaunchedEffect // no replay on scroll-back
        previous = liked
        if (liked) {
            launch {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            }
            scale.snapTo(0.6f)
        } else {
            burst.snapTo(1f)
            scale.snapTo(0.85f)
        }
        scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
    }

    Row(
        modifier = modifier
            .toggleable(
                value = liked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = { onClick() }, // caller does haptics
            )
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = "Like",
            tint = if (liked) LikeRed else Color(0x99FFFFFF),
            modifier = Modifier
                .size(size)
                .drawBehind {
                    val p = burst.value
                    if (p >= 1f) return@drawBehind
                    val w = this.size.width
                    val color = LikeRed.copy(alpha = 1f - p)
                    drawCircle(color, radius = w * (0.4f + 0.55f * p), style = Stroke(w * 0.12f * (1f - p)))
                    repeat(8) { i ->
                        val a = i * PI / 4
                        val d = w * (0.5f + 0.7f * p)
                        drawCircle(
                            color,
                            radius = w * 0.09f * (1f - p),
                            center = center + Offset((cos(a) * d).toFloat(), (sin(a) * d).toFloat()),
                        )
                    }
                }
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                slideInVertically { it * dir } togetherWith slideOutVertically { -it * dir }
            },
            label = "likeCount",
        ) {
            Text(
                "$it",
                color = if (liked) LikeRed else Color(0xB0FFFFFF),
                fontSize = 13.sp,
                modifier = if (onCountClick != null) Modifier.clickable(onClick = onCountClick) else Modifier,
            )
        }
    }
}
