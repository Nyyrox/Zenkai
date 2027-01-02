package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import kotlinx.coroutines.launch

enum class ZenkaExpression(@DrawableRes val drawableRes: Int) {
    WELCOME(R.drawable.zenka_expr_welcome),
    CURIOUS(R.drawable.zenka_expr_curious),
    EXCITED(R.drawable.zenka_expr_excited),
    GUIDE(R.drawable.zenka_expr_guide),
    THINKING(R.drawable.zenka_expr_thinking),
    WINK(R.drawable.zenka_expr_wink),
    EMPTY_NOT_FOUND(R.drawable.zenka_state_empty),
    ERROR_404(R.drawable.zenka_state_error_404),
    NO_INTERNET(R.drawable.zenka_state_no_internet),
    LOADING(R.drawable.zenka_state_loading)
}

/** Returns crisp high-contrast ink (`#0A0C12` on light/silver/yellow accents, white on deep accents). */
fun contrastOnAccent(accent: Color): Color =
    if (accent.luminance() > 0.50f) Color(0xFF0A0C12) else Color.White

/** Classifies a raw error string (and optionally device connectivity) into the fitting Zenka expression. */
fun classifyZenkaErrorExpression(errorText: String?, context: Context? = null): ZenkaExpression {
    val msg = errorText?.lowercase().orEmpty()
    val looksOffline = msg.contains("internet") ||
        msg.contains("offline") ||
        msg.contains("network") ||
        msg.contains("unknownhost") ||
        msg.contains("unable to resolve") ||
        msg.contains("failed to connect") ||
        msg.contains("connection refused") ||
        msg.contains("timeout") ||
        msg.contains("timed out") ||
        msg.contains("no address associated") ||
        msg.contains("socket")
    if (looksOffline) return ZenkaExpression.NO_INTERNET
    if (context != null) {
        val online = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(true)
        if (!online) return ZenkaExpression.NO_INTERNET
    }
    return ZenkaExpression.ERROR_404
}

@Composable
fun rememberZenkaErrorExpression(errorText: String?): ZenkaExpression {
    val context = LocalContext.current
    return remember(errorText) { classifyZenkaErrorExpression(errorText, context) }
}

/**
 * Animated Zenka showcase portrait with soft radial alpha edge blending (dark mode),
 * animated theme aura ring, keyframe tilt/pop expression choreography, and breathing motion.
 */
@Composable
fun ZenkaCharacterPortrait(
    expression: ZenkaExpression,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalAppColors.current.brand,
    size: Dp = 128.dp,
    showGlow: Boolean = true,
    seamlessEdge: Boolean = true,
    showcaseRing: Boolean = false
) {
    val isDark = LocalIsDark.current
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "zenka_accent_color"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "zenka_idle")

    val floatY by infiniteTransition.animateFloat(
        initialValue = -3.8f,
        targetValue = 3.8f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3400
                -3.8f at 0 using FastOutSlowInEasing
                3.8f at 1700 using FastOutSlowInEasing
                -3.8f at 3400 using FastOutSlowInEasing
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "zenka_float_y"
    )

    val breathScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.028f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zenka_breath"
    )

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "zenka_orbit"
    )

    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zenka_glow"
    )

    // Choreographed bounce + gentle head-tilt whenever expression switches
    val swapPop = remember { Animatable(1f) }
    val swapTilt = remember { Animatable(0f) }
    val pulseRing = remember { Animatable(0f) }
    LaunchedEffect(expression) {
        launch {
            swapPop.snapTo(0.86f)
            swapPop.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 460
                    0.86f at 0
                    1.07f at 220 using FastOutSlowInEasing
                    0.985f at 340
                    1f at 460
                }
            )
        }
        launch {
            swapTilt.snapTo(-4.5f)
            swapTilt.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        if (showcaseRing) {
            launch {
                pulseRing.snapTo(0f)
                pulseRing.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
            }
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (showGlow) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.24f
                        scaleY = 1.24f
                    }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                animatedAccent.copy(alpha = glowAlpha),
                                animatedAccent.copy(alpha = glowAlpha * 0.38f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        if (showcaseRing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val ringRadius = (this.size.minDimension / 2f) * 0.96f
                drawCircle(
                    color = animatedAccent.copy(alpha = 0.22f),
                    radius = ringRadius,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawArc(
                    color = animatedAccent.copy(alpha = 0.85f),
                    startAngle = orbitAngle,
                    sweepAngle = 78f,
                    useCenter = false,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = animatedAccent.copy(alpha = 0.45f),
                    startAngle = orbitAngle + 180f,
                    sweepAngle = 46f,
                    useCenter = false,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
                val p = pulseRing.value
                if (p in 0.01f..0.98f) {
                    drawCircle(
                        color = animatedAccent.copy(alpha = (1f - p) * 0.55f),
                        radius = ringRadius * (0.94f + p * 0.24f),
                        style = Stroke(width = (2.5f * (1f - p)).dp.toPx())
                    )
                }
            }
        }

        AnimatedContent(
            targetState = expression,
            transitionSpec = {
                (fadeIn(tween(240)) +
                    scaleIn(
                        initialScale = 0.84f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) +
                    slideInVertically(tween(260)) { it / 8 })
                    .togetherWith(
                        fadeOut(tween(170)) + scaleOut(targetScale = 0.92f, animationSpec = tween(170))
                    )
            },
            label = "zenka_expression_swap"
        ) { target ->
            val portraitModifier = Modifier
                .size(if (showcaseRing) size * 0.88f else size)
                .graphicsLayer {
                    translationY = floatY
                    scaleX = breathScale * swapPop.value
                    scaleY = breathScale * swapPop.value
                    rotationZ = swapTilt.value
                    if (isDark && seamlessEdge) {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                }
                .then(
                    if (isDark && seamlessEdge) {
                        Modifier
                            .clip(CircleShape)
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.radialGradient(
                                        0.0f to Color.Black,
                                        0.72f to Color.Black,
                                        0.94f to Color.Black.copy(alpha = 0.35f),
                                        1.0f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    } else {
                        val shape = if (showcaseRing) CircleShape else RoundedCornerShape((size.value * 0.24f).dp)
                        Modifier
                            .clip(shape)
                            .background(Color(0xFF0A0C14))
                            .border(1.5.dp, animatedAccent.copy(alpha = 0.42f), shape)
                    }
                )

            Image(
                painter = painterResource(id = target.drawableRes),
                contentDescription = "Zenka ${target.name.lowercase()}",
                contentScale = ContentScale.Crop,
                modifier = portraitModifier
            )
        }
    }
}

/**
 * Unified illustrated state screen/card for 404/Errors, Not Found/Empty states, and No Internet.
 * Keeps icons bare without enclosing boxes and automatically ensures high-contrast button text.
 */
@Composable
fun ZenkaStateView(
    expression: ZenkaExpression,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalAppColors.current.brand,
    badgeLabel: String? = null,
    primaryActionLabel: String? = null,
    primaryActionIcon: ImageVector? = Icons.Default.Refresh,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    secondaryActionIcon: ImageVector? = null,
    onSecondaryAction: (() -> Unit)? = null,
    compact: Boolean = false
) {
    val c = LocalAppColors.current
    val isDark = LocalIsDark.current
    val animatedAccent by animateColorAsState(accentColor, tween(340), label = "state_accent")
    val onAccent = contrastOnAccent(animatedAccent)

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(expression, title) { visible = true }
    val enterAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "zenka_state_alpha"
    )
    val enterOffset by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "zenka_state_offset"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enterAlpha
                translationY = enterOffset
            }
            .padding(horizontal = if (compact) 16.dp else 28.dp, vertical = if (compact) 18.dp else 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ZenkaCharacterPortrait(
            expression = expression,
            accentColor = animatedAccent,
            size = if (compact) 118.dp else 156.dp,
            showcaseRing = !compact
        )

        if (!badgeLabel.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = badgeLabel.uppercase(),
                color = animatedAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp
            )
        }

        Spacer(Modifier.height(if (compact) 10.dp else 14.dp))

        Text(
            text = title,
            color = c.textPrimary,
            fontSize = if (compact) 17.sp else 21.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = subtitle,
            color = c.textSecondary,
            fontSize = if (compact) 13.sp else 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.alpha(0.92f)
        )

        if (primaryActionLabel != null && onPrimaryAction != null) {
            Spacer(Modifier.height(if (compact) 16.dp else 20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(animatedAccent)
                        .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                        .mochyPress(onClick = onPrimaryAction)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (primaryActionIcon != null) {
                        Icon(
                            imageVector = primaryActionIcon,
                            contentDescription = null,
                            tint = onAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = primaryActionLabel,
                        color = onAccent,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isDark) Color(0x18FFFFFF) else Color(0x12000000))
                            .border(
                                1.dp,
                                if (isDark) Color(0x28FFFFFF) else Color(0x1E000000),
                                RoundedCornerShape(999.dp)
                            )
                            .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                            .mochyPress(onClick = onSecondaryAction)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (secondaryActionIcon != null) {
                            Icon(
                                imageVector = secondaryActionIcon,
                                contentDescription = null,
                                tint = c.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = secondaryActionLabel,
                            color = c.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
