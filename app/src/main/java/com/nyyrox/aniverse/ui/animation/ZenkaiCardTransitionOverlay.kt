package com.nyyrox.aniverse.ui.animation

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ZenkaiTransitionKind {
    HERO,
    RECTANGLE,
    MEDIA_CARD,
}

data class ZenkaiTransitionRequest(
    val title: String,
    val subtitle: String = "",
    val imageUrl: String? = null,
    val kind: ZenkaiTransitionKind = ZenkaiTransitionKind.MEDIA_CARD,
    val sourceBounds: Rect? = null,
    val onOpenTarget: () -> Unit,
)

/**
 * Ported from Zenkai 2.0: monochrome Card-to-Detail morph overlay.
 * Glides the selected card/hero to the center over a blurred backdrop,
 * displays title + animated 3-dot loader, invokes onOpenTarget, and exits with a smooth scale-lift fade.
 */
@Composable
fun ZenkaiCardTransitionOverlay(
    request: ZenkaiTransitionRequest,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val morphProgress = remember(request) { Animatable(0f) }
    val exitProgress = remember(request) { Animatable(0f) }
    var triggered by remember(request) { mutableStateOf(false) }

    LaunchedEffect(request) {
        morphProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        )
        delay(220L)
        if (!triggered) {
            triggered = true
            request.onOpenTarget()
        }
        delay(90L)
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        )
        onFinished()
    }

    val p = morphProgress.value
    val e = exitProgress.value

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(50f)
            .graphicsLayer { alpha = (1f - e).coerceIn(0f, 1f) },
    ) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }

        val targetW = with(density) { 154.dp.toPx() }
        val targetH = with(density) { 222.dp.toPx() }
        val targetLeft = (screenW - targetW) / 2f
        val targetTop = (screenH - targetH) / 2f - with(density) { 32.dp.toPx() }
        val targetCorner = with(density) { 22.dp.toPx() }

        val fallbackStart = when (request.kind) {
            ZenkaiTransitionKind.HERO -> Rect(
                left = 0f,
                top = with(density) { 36.dp.toPx() },
                right = screenW,
                bottom = with(density) { 420.dp.toPx() },
            )
            ZenkaiTransitionKind.RECTANGLE -> Rect(
                left = (screenW - with(density) { 276.dp.toPx() }) / 2f,
                top = screenH * 0.48f,
                right = (screenW + with(density) { 276.dp.toPx() }) / 2f,
                bottom = screenH * 0.48f + with(density) { 180.dp.toPx() },
            )
            ZenkaiTransitionKind.MEDIA_CARD -> Rect(
                left = (screenW - with(density) { 124.dp.toPx() }) / 2f,
                top = screenH * 0.60f,
                right = (screenW + with(density) { 124.dp.toPx() }) / 2f,
                bottom = screenH * 0.60f + with(density) { 172.dp.toPx() },
            )
        }
        val start = request.sourceBounds?.takeIf { it.width > 10f && it.height > 10f } ?: fallbackStart
        val startCorner = with(density) {
            when (request.kind) {
                ZenkaiTransitionKind.HERO -> 0.dp.toPx()
                ZenkaiTransitionKind.RECTANGLE -> 20.dp.toPx()
                ZenkaiTransitionKind.MEDIA_CARD -> 14.dp.toPx()
            }
        }

        val curLeft = lerp(start.left, targetLeft, p)
        val curTop = lerp(start.top, targetTop, p)
        val curW = lerp(start.width, targetW, p)
        val curH = lerp(start.height, targetH, p)
        val curCornerDp = with(density) { lerp(startCorner, targetCorner, p).toDp() }

        // Blurred dark monochrome backdrop fading in
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = p.coerceIn(0f, 1f) }
                .background(Color.Black),
        ) {
            if (!request.imageUrl.isNullOrBlank()) {
                val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(40.dp) else Modifier
                AsyncImage(
                    model = request.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.32f)
                        .then(blurMod),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.50f),
                            0.55f to Color.Black.copy(alpha = 0.78f),
                            1f to Color.Black.copy(alpha = 0.96f),
                        ),
                    ),
            )
        }

        // Morphing poster card
        val exitCardScale = 1f + e * 0.08f
        val exitCardLiftPx = with(density) { (-24).dp.toPx() } * e
        Box(
            modifier = Modifier
                .offset { IntOffset(curLeft.roundToInt(), curTop.roundToInt()) }
                .size(
                    width = with(density) { curW.toDp() },
                    height = with(density) { curH.toDp() },
                )
                .graphicsLayer {
                    scaleX = exitCardScale
                    scaleY = exitCardScale
                    translationY = exitCardLiftPx
                    alpha = (1f - e * 1.1f).coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(curCornerDp))
                .background(Color(0xFF1A1A1C)),
        ) {
            if (!request.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = request.imageUrl,
                    contentDescription = request.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Title + animated 3-dot white-shifting loader below centered card
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 248.dp, start = 32.dp, end = 32.dp)
                .graphicsLayer {
                    alpha = (p * (1f - e * 1.25f)).coerceIn(0f, 1f)
                    translationY = with(density) { (1f - p) * 16.dp.toPx() }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = request.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (request.subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = request.subtitle,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(14.dp))
            ThreeDotShiftingLoader()
        }
    }
}

@Composable
private fun ThreeDotShiftingLoader() {
    val transition = rememberInfiniteTransition(label = "dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dotPhase",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0..2) {
            val dist = abs(phase - i).coerceAtMost(1f)
            val active = (1f - dist).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f + 0.75f * active)),
            )
        }
    }
}
