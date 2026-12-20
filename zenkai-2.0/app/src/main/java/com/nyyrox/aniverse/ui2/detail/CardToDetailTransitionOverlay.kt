package com.nyyrox.aniverse.ui2.detail

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
 * Shared overlay that plays the 3-type Card-to-Details transition animation:
 * 1) HERO / RECTANGLE shrink & morph into a centered vertical MediaCard.
 * 2) MEDIA_CARD glides from its position to center while scaling slightly larger.
 * Background fades to a blurred poster-tinted gradient, displays the title & subtle loader,
 * then crossfades cleanly into MediaDetailScreen once detail data is ready.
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
    val contentAlpha = remember(request) { Animatable(0f) }

    val isDetailLoaded = detailState != null &&
        detailState.item.id == request.item.id &&
        detailState.item.media == request.item.media &&
        !detailState.isLoading

    // Phase 1: Morph card to center and fade in title/backdrop.
    LaunchedEffect(request) {
        if (reduceMotion) {
            morphProgress.snapTo(1f)
            contentAlpha.snapTo(1f)
        } else {
            val morphMs = ZenkaiMotion.scaledDuration(680, animSpeed)
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = morphMs, easing = ZenkaiMotion.FastOutSlowIn),
            )
            contentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = ZenkaiMotion.FastOutSlowIn),
            )
        }
    }

    // Phase 2: Once morph completed AND detail loaded (or after safety timeout), hold briefly then smoothly dissolve out.
    LaunchedEffect(request, isDetailLoaded) {
        val minWait = if (reduceMotion) 140L else ZenkaiMotion.scaledDuration(900, animSpeed).toLong()
        val startMs = System.currentTimeMillis()
        if (!isDetailLoaded) {
            // Wait up to 2.2s for network details so slow networks never trap the user.
            delay(2200L)
        } else {
            val elapsed = System.currentTimeMillis() - startMs
            if (elapsed < minWait) delay(minWait - elapsed)
        }
        if (morphProgress.value < 0.99f && !reduceMotion) {
            delay(320L)
        }
        // Reveal MediaDetailScreen underneath first so the overlay dissolves smoothly onto it.
        onDetailReadyToReveal()
        if (!reduceMotion) {
            delay(90L)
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

        // Target centered vertical MediaCard dimensions (slightly larger than standard 124x164 card).
        val targetW = with(density) { 154.dp.toPx() }
        val targetH = with(density) { 222.dp.toPx() }
        val targetLeft = (screenW - targetW) / 2f
        val targetTop = (screenH - targetH) / 2f - with(density) { 28.dp.toPx() }
        val targetCorner = with(density) { 24.dp.toPx() }

        // Starting rect based on transition kind + captured bounds (with safe centered fallbacks).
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

        // Title and subtle loading indicator centered below the morphed card.
        val textTop = targetTop + targetH + with(density) { 20.dp.toPx() }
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
            Spacer(Modifier.height(14.dp))
            if (!isDetailLoaded) {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.85f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
