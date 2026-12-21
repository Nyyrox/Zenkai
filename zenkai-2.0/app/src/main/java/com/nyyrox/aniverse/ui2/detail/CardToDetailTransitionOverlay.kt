package com.nyyrox.aniverse.ui2.detail

import android.os.Build
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.motion.LocalAnimSpeed
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CardTransitionKind {
    /** Hero banner or Play/View button clicked: shrinks from hero to vertical MediaCard at center. */
    HERO,
    /** Wide rectangular showcase card clicked: morphs to vertical MediaCard at center. */
    RECTANGLE,
    /** Standard vertical MediaCard clicked: glides to center while zooming slightly larger. */
    MEDIA_CARD,
}

data class CardTransitionRequest(
    val item: SearchItem,
    val kind: CardTransitionKind,
    val sourceBounds: Rect?,
)

/**
 * Shared overlay that plays the 3-type Card-to-Details transition animation AND actually
 * holds until real detail data finishes loading before smoothly dissolving into MediaDetailScreen.
 */
@Composable
fun CardToDetailTransitionOverlay(
    request: CardTransitionRequest,
    detailState: MediaDetailUiState?,
    onDetailReadyToReveal: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val animSpeed = LocalAnimSpeed.current
    val density = LocalDensity.current

    val morphProgress = remember(request) { Animatable(0f) }
    val exitProgress = remember(request) { Animatable(0f) }
    var morphDone by remember(request) { mutableStateOf(false) }
    var timedOut by remember(request) { mutableStateOf(false) }
    var exiting by remember(request) { mutableStateOf(false) }

    val isDetailReady = detailState != null &&
        detailState.item.id == request.item.id &&
        detailState.item.media == request.item.media &&
        (!detailState.isLoading || detailState.error != null)

    // Phase 1: Morph card smoothly to center.
    LaunchedEffect(request) {
        if (reduceMotion) {
            morphProgress.snapTo(1f)
        } else {
            val morphMs = ZenkaiMotion.scaledDuration(680, animSpeed)
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = morphMs, easing = ZenkaiMotion.FastOutSlowIn),
            )
        }
        morphDone = true
    }

    // Safety timeout so clicking a card from Search never stalls waiting on slow network calls.
    LaunchedEffect(request) {
        delay(4_500L)
        timedOut = true
    }

    // Phase 2: Exit ONLY after BOTH the morph animation finishes AND details are really loaded (or safety timeout).
    LaunchedEffect(request, morphDone, isDetailReady, timedOut) {
        if (exiting) return@LaunchedEffect
        if (morphDone && (isDetailReady || timedOut)) {
            exiting = true
            // Brief settle beat so the transition feels intentional once loading completes.
            if (!reduceMotion) {
                delay(180L)
            }
            onDetailReadyToReveal()
            if (!reduceMotion) {
                delay(80L)
            }
            exitProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 140 else ZenkaiMotion.scaledDuration(520, animSpeed),
                    easing = ZenkaiMotion.FastOutSlowIn,
                ),
            )
            onFinished()
        }
    }

    val p = morphProgress.value
    val e = exitProgress.value
    val tintDominant = if (detailState != null && detailState.item.id == request.item.id) {
        detailState.washDominant
    } else {
        Color(0xFF2A2A2A)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(10f)
            .graphicsLayer { alpha = (1f - e).coerceIn(0f, 1f) },
    ) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }

        val targetW = with(density) { 154.dp.toPx() }
        val targetH = with(density) { 222.dp.toPx() }
        val targetLeft = (screenW - targetW) / 2f
        val targetTop = (screenH - targetH) / 2f - with(density) { 32.dp.toPx() }
        val targetCorner = with(density) { 24.dp.toPx() }

        val fallbackStart = when (request.kind) {
            CardTransitionKind.HERO -> Rect(
                left = 0f,
                top = with(density) { 36.dp.toPx() },
                right = screenW,
                bottom = with(density) { 416.dp.toPx() },
            )
            CardTransitionKind.RECTANGLE -> Rect(
                left = (screenW - with(density) { 276.dp.toPx() }) / 2f,
                top = screenH * 0.48f,
                right = (screenW + with(density) { 276.dp.toPx() }) / 2f,
                bottom = screenH * 0.48f + with(density) { 186.dp.toPx() },
            )
            CardTransitionKind.MEDIA_CARD -> Rect(
                left = (screenW - with(density) { 124.dp.toPx() }) / 2f,
                top = screenH * 0.62f,
                right = (screenW + with(density) { 124.dp.toPx() }) / 2f,
                bottom = screenH * 0.62f + with(density) { 164.dp.toPx() },
            )
        }
        val start = request.sourceBounds?.takeIf { it.width > 10f && it.height > 10f } ?: fallbackStart
        val startCorner = with(density) {
            when (request.kind) {
                CardTransitionKind.HERO -> 0.dp.toPx()
                CardTransitionKind.RECTANGLE -> 24.dp.toPx()
                CardTransitionKind.MEDIA_CARD -> ZenkaiTokens.HomeCardCornerRadius.toPx()
            }
        }

        val curLeft = lerp(start.left, targetLeft, p)
        val curTop = lerp(start.top, targetTop, p)
        val curW = lerp(start.width, targetW, p)
        val curH = lerp(start.height, targetH, p)
        val curCornerDp = with(density) { lerp(startCorner, targetCorner, p).toDp() }

        // Full-screen blurred poster-tinted backdrop fading in smoothly.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = p.coerceIn(0f, 1f) }
                .background(ZenkaiTokens.Background),
        ) {
            val bgImg = request.item.imageUrl
            if (!bgImg.isNullOrBlank()) {
                val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(40.dp)
                } else {
                    Modifier
                }
                AsyncImage(
                    model = bgImg,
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
                            0f to tintDominant.copy(alpha = 0.48f),
                            0.55f to ZenkaiTokens.Background.copy(alpha = 0.72f),
                            1f to ZenkaiTokens.Background.copy(alpha = 0.96f),
                        ),
                    ),
            )
        }

        // Morphing poster card: scales slightly larger & lifts smoothly on exit fade.
        val exitCardScale = 1f + e * 0.08f
        val exitCardLiftPx = with(density) { (-26).dp.toPx() } * e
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
                .background(ZenkaiTokens.SurfaceVariant),
        ) {
            if (!request.item.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = request.item.imageUrl,
                    contentDescription = request.item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Title + real loading indicator (three grey dots with white shifting highlight).
        val textTop = targetTop + targetH + with(density) { 22.dp.toPx() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset { IntOffset(0, textTop.roundToInt()) }
                .width(maxWidth)
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    val enterAlpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    val exitTextFade = (1f - e * 1.6f).coerceIn(0f, 1f)
                    alpha = enterAlpha * exitTextFade
                    translationY = (1f - enterAlpha) * 18f - e * 12f
                },
        ) {
            Text(
                text = request.item.title,
                color = Color.White,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = (-0.04).em,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (!isDetailReady && !timedOut) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Loading details",
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                ShiftingDotsLoader(reduceMotion = reduceMotion)
            }
        }
    }
}

/**
 * Three monochrome grey dots with a smooth white highlight shifting across left-to-right.
 */
@Composable
private fun ShiftingDotsLoader(reduceMotion: Boolean) {
    val phase = if (reduceMotion) {
        1f
    } else {
        val infinite = rememberInfiniteTransition(label = "shifting_dots")
        val value by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dot_phase",
        )
        value
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val rawDist = abs(phase - index.toFloat())
            val wrappedDist = minOf(rawDist, 3f - rawDist)
            val focus = (1f - wrappedDist).coerceIn(0f, 1f)
            val dotAlpha = 0.24f + focus * 0.76f
            val dotScale = 1f + focus * 0.22f

            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = dotAlpha)),
            )
        }
    }
}
