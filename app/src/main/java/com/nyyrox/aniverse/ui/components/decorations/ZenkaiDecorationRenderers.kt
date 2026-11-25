package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.decorations.AvatarFrameTheme
import com.nyyrox.aniverse.data.decorations.DecorationRarity
import com.nyyrox.aniverse.data.decorations.TextEffectStyle
import com.nyyrox.aniverse.data.decorations.ZenkaiDecorationCatalog
import com.nyyrox.aniverse.data.decorations.DecorationItem
import com.nyyrox.aniverse.data.decorations.FrameItem
import com.nyyrox.aniverse.data.decorations.PRESET_FRAMES
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * ══════════════════════════════════════════════════════════════════════════════
 * 1. CIRCULAR 3D AVATAR FRAME RENDERER
 * ══════════════════════════════════════════════════════════════════════════════
 * Renders an intricate 3D metallic/crystalline bezel with specular highlights,
 * ambient aura glow, and crown crest around the circular avatar.
 */
@Composable
fun CircularAvatarFrameRenderer(
    theme: AvatarFrameTheme,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { theme.borderThicknessDp.dp.toPx() }

    // Subtle breathing pulse for the ambient aura
    val infiniteTransition = rememberInfiniteTransition(label = "FramePulse")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "GlowAlpha"
    )

    // Subtle 3D specular highlight rotation
    val angleOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpecularAngle"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // 1. Ambient Outer Aura Glow Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (this.size.minDimension / 2f) - (strokeWidthPx / 2f)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Outer soft aura
            drawCircle(
                color = theme.outerGlowColor.copy(alpha = glowAlpha * 0.45f),
                radius = radius + strokeWidthPx * 1.5f,
                center = center
            )
        }

        // 2. Avatar Content (inset by stroke width to fit snugly inside the frame)
        val insetPadding = (theme.borderThicknessDp + 2f).dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(insetPadding)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            content()
        }

        // 3. 3D Metallic Ring Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (this.size.minDimension / 2f) - (strokeWidthPx / 2f)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val arcSize = Size(radius * 2f, radius * 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)

            // 3A. Dark inner bevel shadow for physical depth
            drawCircle(
                color = theme.innerBevelColor.copy(alpha = 0.85f),
                radius = radius - (strokeWidthPx * 0.4f),
                center = center,
                style = Stroke(width = strokeWidthPx * 0.5f)
            )

            // 3B. 3D Metallic Multi-Tone Rim (Sweep Gradient)
            val sweepBrush = Brush.sweepGradient(
                colors = theme.rimColors,
                center = center
            )
            drawCircle(
                brush = sweepBrush,
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidthPx)
            )

            // 3C. Specular Reflection Arc (gleam of light across top quadrant)
            drawArc(
                color = theme.specularHighlight.copy(alpha = 0.7f),
                startAngle = -120f + (angleOffset * 0.15f),
                sweepAngle = 70f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidthPx * 0.65f, cap = StrokeCap.Round)
            )

            // 3D. Secondary subtle reflection arc opposite
            drawArc(
                color = theme.specularHighlight.copy(alpha = 0.35f),
                startAngle = 45f + (angleOffset * 0.15f),
                sweepAngle = 40f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidthPx * 0.45f, cap = StrokeCap.Round)
            )
        }

        // 4. Crown/Crest Accent at top edge of ring
        if (theme.crestEmoji.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-6).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0F1118))
                    .border(1.dp, theme.accentColor.copy(alpha = 0.7f), CircleShape)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = theme.crestEmoji,
                    fontSize = (size.value * 0.16f).coerceIn(10f, 18f).sp
                )
            }
        }
    }
}

const val AVATAR_DECORATIONS_BASE_URL =
    "https://cdn.jsdelivr.net/gh/Nyyrox/SillyTavern-AvatarDecorations-CSS@c63faa39f5c863da5bfaa9a642720b50283de090/dc-decorations/"

fun getAvatarDecorationUrl(fileName: String): String {
    val cleanName = if (fileName.endsWith(".png", ignoreCase = true)) fileName else "$fileName.png"
    val encoded = cleanName.replace(" ", "%20")
    return "$AVATAR_DECORATIONS_BASE_URL$encoded"
}

fun resolveAvatarOverlayUrl(idOrUrl: String?): String? {
    if (idOrUrl.isNullOrBlank() || idOrUrl == "none" || idOrUrl == "null") return null

    val trimmed = idOrUrl.trim()
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        return sanitizeDecorationUrl(trimmed)
    }

    // 1. Try finding in ZenkaiDecorationCatalog directly
    val catalogItem = ZenkaiDecorationCatalog.findById(trimmed)
    if (catalogItem != null && !catalogItem.assetFileName.isNullOrBlank()) {
        return getAvatarDecorationUrl(catalogItem.assetFileName)
    }

    // 2. Try matching by catalog item assetFileName
    val matchByAsset = ZenkaiDecorationCatalog.AVATAR_OVERLAYS.firstOrNull {
        it.assetFileName?.equals(trimmed, ignoreCase = true) == true ||
        it.assetFileName?.equals("$trimmed.png", ignoreCase = true) == true ||
        it.assetFileName?.removeSuffix(".png")?.equals(trimmed, ignoreCase = true) == true
    }
    if (matchByAsset != null && !matchByAsset.assetFileName.isNullOrBlank()) {
        return getAvatarDecorationUrl(matchByAsset.assetFileName)
    }

    // 3. Try matching in PRESET_FRAMES
    val preset = PRESET_FRAMES.firstOrNull {
        it.id.equals(trimmed, ignoreCase = true) ||
        it.file.equals(trimmed, ignoreCase = true) ||
        it.name.equals(trimmed, ignoreCase = true)
    }
    if (preset != null) {
        return sanitizeDecorationUrl(preset.url)
    }

    // 4. Try normalized fuzzy match between 'ao_xxx' and '1-xxx' or '1_xxx'
    val norm = trimmed.replace("ao_", "").replace("-", "_").lowercase()
    val matchPreset = PRESET_FRAMES.firstOrNull {
        it.id.replace("-", "_").lowercase().contains(norm) ||
        it.file.replace("-", "_").lowercase().contains(norm)
    }
    if (matchPreset != null) {
        return sanitizeDecorationUrl(matchPreset.url)
    }

    val matchCatalog = ZenkaiDecorationCatalog.AVATAR_OVERLAYS.firstOrNull {
        it.id.replace("ao_", "").replace("-", "_").lowercase().contains(norm) ||
        it.assetFileName?.replace("-", "_")?.lowercase()?.contains(norm) == true
    }
    if (matchCatalog != null && !matchCatalog.assetFileName.isNullOrBlank()) {
        return getAvatarDecorationUrl(matchCatalog.assetFileName)
    }

    // 5. Fallback: treat as direct file name on CDN
    val fileTarget = if (trimmed.endsWith(".png", ignoreCase = true)) trimmed else "$trimmed.png"
    return getAvatarDecorationUrl(fileTarget)
}

/**
 * ══════════════════════════════════════════════════════════════════════════════
 * 2. MASTER AVATAR DECORATION RENDERER
 * ══════════════════════════════════════════════════════════════════════════════
 * Renders the circular avatar with an animated Discord overlay loaded directly
 * from CDN (https://github.com/Nyyrox/SillyTavern-AvatarDecorations-CSS).
 * Overlays are zoomed (1.34x) so they comfortably frame and fill the avatar.
 */
@Composable
fun AvatarDecorationRenderer(
    decorationId: String? = null,
    frameId: String? = null, // Deprecated parameter kept for compatibility
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val activeId = remember(decorationId, frameId) {
        val did = decorationId?.takeIf { it.isNotBlank() && it != "none" && !it.startsWith("cf_") }
        val fid = frameId?.takeIf { it.isNotBlank() && it != "none" && !it.startsWith("cf_") }
        did ?: fid
    }

    val resolvedOverlayUrl = remember(activeId) {
        resolveAvatarOverlayUrl(activeId)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Base Avatar (Strictly circular)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            content()
        }

        // Overlay Animated APNG (1.34x scale, unconstrained so ears/horns/masks fit comfortably OUTSIDE the avatar circle)
        if (resolvedOverlayUrl != null) {
            ApngDecorationImage(
                url = resolvedOverlayUrl,
                contentDescription = "Avatar Decoration",
                modifier = Modifier
                    .wrapContentSize(align = Alignment.Center, unbounded = true)
                    .requiredSize(size * 1.34f)
            )
        }
    }
}

/**
 * ══════════════════════════════════════════════════════════════════════════════
 * 3. USERNAME TEXT EFFECT RENDERER (16 Masterpiece 60fps Kinetic & Shader Effects)
 * ══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun TextEffectRenderer(
    effectId: String?,
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 18.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    fontId: String? = null,
    colorId: String? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis
) {
    val resolvedFont = remember(fontId) { com.nyyrox.aniverse.data.ascension.resolveFontFamily(fontId) }
    val resolvedLetterSpacing = remember(fontId) { com.nyyrox.aniverse.data.ascension.resolveFontLetterSpacing(fontId) }
    val isUppercase = remember(fontId) { com.nyyrox.aniverse.data.ascension.resolveFontUppercase(fontId) }
    val renderedText = remember(text, isUppercase) { if (isUppercase) text.uppercase() else text }
    val text = renderedText
    val nameColor = remember(colorId) { com.nyyrox.aniverse.data.ascension.resolveNameColor(colorId) }
    val nameBrush = remember(colorId) { com.nyyrox.aniverse.data.ascension.resolveNameColorBrush(colorId) }

    val item = remember(effectId) {
        effectId?.let { ZenkaiDecorationCatalog.findById(it) }
    }
    val theme = item?.textEffectTheme

    if (theme == null) {
        if (nameBrush != null) {
            Text(
                text = text,
                modifier = modifier,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                style = TextStyle(
                    brush = nameBrush,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.5f),
                        offset = Offset(1f, 2f),
                        blurRadius = 4f
                    )
                )
            )
        } else {
            Text(
                text = text,
                modifier = modifier,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                color = nameColor,
                maxLines = maxLines,
                overflow = overflow,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.5f),
                        offset = Offset(1f, 2f),
                        blurRadius = 4f
                    )
                )
            )
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "TextEffect_${theme.effectStyle}")

    when (theme.effectStyle) {
        TextEffectStyle.RGB_GLITCH -> {
            com.nyyrox.aniverse.ui.components.ZenkaiGlitchText(
                text = text,
                modifier = modifier,
                fontSize = fontSize,
                letterSpacing = resolvedLetterSpacing,
                fontFamily = resolvedFont,
                baseColor = if (nameBrush == null) nameColor else Color.White
            )
        }

        TextEffectStyle.SHIMMER -> {
            // Web: 110° specular sweep back-and-forth (200% background-size, animating position -200%→200%)
            val progress by infiniteTransition.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ShimmerProgress"
            )
            val totalWidth = 800f
            val startX = progress * totalWidth
            val endX = startX + 300f
            val brush = Brush.linearGradient(
                colors = theme.primaryColors,
                start = Offset(startX, 0f),
                end = Offset(endX, 60f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = theme.glowColor.copy(alpha = 0.6f),
                        blurRadius = theme.glowRadius
                    )
                )
            )
        }

        TextEffectStyle.BOUNCE -> {
            val bouncePhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 6.28318f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "BouncePhase"
            )
            val rawSin = sin(bouncePhase.toDouble()).toFloat()
            val bounceY = -abs(rawSin) * 8.0f
            val squashX = 1f + (abs(bounceY) * 0.035f)
            val stretchY = 1f - (abs(bounceY) * 0.04f)
            val brush = Brush.linearGradient(theme.primaryColors)
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer {
                    translationY = bounceY * density
                    scaleX = squashX
                    scaleY = stretchY
                },
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = theme.glowColor.copy(alpha = 0.85f),
                        offset = Offset(0f, 4f + abs(bounceY)),
                        blurRadius = theme.glowRadius
                    )
                )
            )
        }

        TextEffectStyle.PULSE -> {
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 0.97f,
                targetValue = 1.05f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs / 2, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "PulseScale"
            )
            val brush = Brush.linearGradient(theme.primaryColors)
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                },
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = theme.glowColor.copy(alpha = (pulseScale - 0.95f) * 7f),
                        blurRadius = theme.glowRadius * pulseScale
                    )
                )
            )
        }

        TextEffectStyle.HEARTBEAT -> {
            val beatProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "HeartbeatProgress"
            )
            val scale = when {
                beatProgress in 0.0f..0.12f -> 1.0f + (sin(beatProgress / 0.12f * Math.PI) * 0.14f).toFloat()
                beatProgress in 0.18f..0.32f -> 1.0f + (sin((beatProgress - 0.18f) / 0.14f * Math.PI) * 0.18f).toFloat()
                else -> 1.0f
            }
            val glowIntensity = if (scale > 1.02f) 0.95f else 0.45f
            val brush = Brush.linearGradient(theme.primaryColors)
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = theme.glowColor.copy(alpha = glowIntensity),
                        blurRadius = theme.glowRadius * scale
                    )
                )
            )
        }

        TextEffectStyle.FLICKER -> {
            val flickerPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "FlickerPhase"
            )
            val alpha = when {
                flickerPhase in 0.20f..0.24f -> 0.45f
                flickerPhase in 0.28f..0.30f -> 0.70f
                flickerPhase in 0.72f..0.76f -> 0.50f
                flickerPhase in 0.82f..0.85f -> 0.65f
                else -> 0.98f
            }
            val brush = Brush.linearGradient(theme.primaryColors)
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer { this.alpha = alpha },
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = theme.glowColor.copy(alpha = alpha * 0.8f),
                        blurRadius = theme.glowRadius
                    )
                )
            )
        }

        TextEffectStyle.THUNDERSTORM -> {
            val thunderPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ThunderPhase"
            )
            val isFlash = (thunderPhase in 0.12f..0.16f) || (thunderPhase in 0.19f..0.22f) || (thunderPhase in 0.85f..0.88f)
            val brushColors = if (isFlash) listOf(Color.White, Color(0xFFFDE047), Color.White) else theme.primaryColors
            val brush = Brush.linearGradient(brushColors)
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = if (isFlash) Color.White else theme.glowColor,
                        blurRadius = if (isFlash) theme.glowRadius * 2.0f else theme.glowRadius
                    )
                )
            )
        }

        TextEffectStyle.MOLTEN -> {
            // Volcanic magma heat distortion with bubbling ember pulse and fiery shifting core
            val magmaProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "MoltenProgress"
            )
            val heatDistort = (sin(magmaProgress * 6.28318f * 3f) * 1.5f).toFloat()
            val glowPulse = 14f + (sin(magmaProgress * 6.28318f * 2f) * 8f).toFloat()
            val shift = magmaProgress * 300f
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFDC2626), // Deep Crimson
                    Color(0xFFEA580C), // Molten Orange
                    Color(0xFFF59E0B), // Lava Gold
                    Color(0xFFFEF08A), // White-Hot Core
                    Color(0xFFEA580C),
                    Color(0xFFDC2626)
                ),
                start = Offset(shift, 0f),
                end = Offset(shift + 180f, 60f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer {
                    translationY = heatDistort * 0.5f
                },
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = Color(0xFFFF4500).copy(alpha = 0.9f),
                        blurRadius = glowPulse
                    )
                )
            )
        }

        TextEffectStyle.FROSTBITE -> {
            // Glacial crystalline shimmer with sub-zero cyan sparkles and breathing freeze mist
            val frostProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "FrostProgress"
            )
            val sparkleX = frostProgress * 400f - 100f
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0284C7), // Glacier Blue
                    Color(0xFF38BDF8), // Ice Cyan
                    Color.White,       // Pure Frost Diamond
                    Color(0xFF06B6D4), // Teal Crystal
                    Color(0xFF0284C7)
                ),
                start = Offset(sparkleX, 0f),
                end = Offset(sparkleX + 160f, 40f)
            )
            val auraPulse = 12f + (sin(frostProgress * 6.28318f) * 6f).toFloat()
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = Color(0xFF38BDF8).copy(alpha = 0.85f),
                        blurRadius = auraPulse
                    )
                )
            )
        }

        TextEffectStyle.NEON_PRISM -> {
            // High-speed chromatic rainbow spectrum with rotating radiant edge glow
            val prismProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "PrismProgress"
            )
            val prismOffset = prismProgress * 500f
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFF007F), // Neon Magenta
                    Color(0xFF7928CA), // Electric Purple
                    Color(0xFF0070F3), // Cyan Blue
                    Color(0xFF00DFD8), // Aquamarine
                    Color(0xFFFF007F)  // Neon Magenta
                ),
                start = Offset(prismOffset, 0f),
                end = Offset(prismOffset + 220f, 50f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = Color(0xFFFF007F).copy(alpha = 0.85f),
                        blurRadius = 18f
                    )
                )
            )
        }

        TextEffectStyle.FLOW -> {
            // Liquid mercury & deep oceanic laminar wave rolling across letters
            val flowProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 6.28318f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "FlowProgress"
            )
            val xShift = (sin(flowProgress.toDouble()) * 180f).toFloat()
            val yShift = (cos(flowProgress.toDouble()) * 30f).toFloat()
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0D9488), Color(0xFF14B8A6), Color(0xFF5EEAD4),
                    Color(0xFF06B6D4), Color(0xFF0D9488)
                ),
                start = Offset(xShift, yShift),
                end = Offset(xShift + 250f, yShift + 60f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = Color(0xFF14B8A6).copy(alpha = 0.8f),
                        blurRadius = 14f
                    )
                )
            )
        }

        TextEffectStyle.PHANTOM -> {
            // Ghostly eerie ethereal spirit drift: floating translation and misty alpha wave
            val phantomProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 6.28318f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "PhantomProgress"
            )
            val driftY = (sin(phantomProgress.toDouble()) * 3.0).toFloat()
            val driftX = (cos(phantomProgress.toDouble() * 0.5) * 2.0).toFloat()
            val ghostAlpha = 0.70f + (sin(phantomProgress.toDouble() * 2.0) * 0.25f).toFloat()
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF8B5CF6).copy(alpha = ghostAlpha),
                    Color(0xFFC084FC).copy(alpha = ghostAlpha),
                    Color(0xFFDDD6FE).copy(alpha = ghostAlpha)
                )
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer {
                    translationY = driftY * density
                    translationX = driftX * density
                },
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(
                        color = Color(0xFFA855F7).copy(alpha = ghostAlpha * 0.9f),
                        blurRadius = 16f
                    )
                )
            )
        }

        TextEffectStyle.ELECTRIC -> {
            // High-voltage erratic micro-jitter with plasma electric blue and lightning arc flashes
            val electricPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ElectricPhase"
            )
            val isDischarge = (electricPhase in 0.15f..0.22f) || (electricPhase in 0.58f..0.65f) || (electricPhase in 0.88f..0.94f)
            val jitterX = if (isDischarge) ((electricPhase * 100f) % 4f - 2f) else 0f
            val brushColors = if (isDischarge) {
                listOf(Color.White, Color(0xFF38BDF8), Color.White)
            } else {
                listOf(Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFF67E8F9))
            }
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer { translationX = jitterX * density },
                style = TextStyle(
                    brush = Brush.linearGradient(brushColors),
                    shadow = Shadow(
                        color = if (isDischarge) Color(0xFF38BDF8) else Color(0xFF0284C7),
                        blurRadius = if (isDischarge) 22f else 12f
                    )
                )
            )
        }

        TextEffectStyle.STARFALL -> {
            // Web: cosmic starfall — celestial indigo, periwinkle & cyan drift with twinkling star particles
            val starProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(9000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "StarfallProgress"
            )
            val twinkle by infiniteTransition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "StarfallTwinkle"
            )
            val loopWidth = 400f
            val startX = starProgress * loopWidth
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF6366F1),
                    Color(0xFFA5B4FC),
                    Color(0xFF67E8F9),
                    Color(0xFFC4B5FD),
                    Color(0xFF6366F1)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + loopWidth, 35f)
            )

            Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    fontFamily = resolvedFont,
                    letterSpacing = resolvedLetterSpacing,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = TextStyle(
                        brush = brush,
                        shadow = Shadow(
                            color = Color(0xFF818CF8).copy(alpha = 0.55f),
                            blurRadius = 8f
                        )
                    )
                )

                // Twinkling celestial star particles drifting across text
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas

                    // Fixed positions scaled across canvas
                    val starOffsets = listOf(
                        Offset(w * 0.12f, h * 0.25f),
                        Offset(w * 0.38f, h * 0.70f),
                        Offset(w * 0.65f, h * 0.30f),
                        Offset(w * 0.88f, h * 0.65f),
                        Offset(w * 0.52f, h * 0.15f)
                    )

                    for ((idx, pos) in starOffsets.withIndex()) {
                        val phaseOffset = (idx * 0.35f)
                        val pAlpha = (twinkle + phaseOffset) % 1f
                        val radius = if (idx % 2 == 0) 1.8f else 1.2f
                        drawCircle(
                            color = if (idx % 2 == 0) Color.White.copy(alpha = pAlpha.coerceIn(0.2f, 1f)) else Color(0xFFE0E7FF).copy(alpha = pAlpha.coerceIn(0.2f, 0.9f)),
                            radius = radius,
                            center = pos
                        )
                    }
                }
            }
        }

        TextEffectStyle.AURORA -> {
            // Web: northern lights undulating gradient with NO glow
            val auroraProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "AuroraProgress"
            )
            val span = 600f
            val startX = auroraProgress * span
            val brush = Brush.linearGradient(
                colors = theme.primaryColors,
                start = Offset(startX, 0f),
                end = Offset(startX + span, 60f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(brush = brush) // Pure gradient, NO glow as in web
            )
        }

        TextEffectStyle.SUPERNOVA -> {
            // Web: 3-4 color hue-shifting plasma (#00f0ff, #c084fc, #ffd700, #f43f5e) with NO glow effect
            val novaProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "SupernovaProgress"
            )
            val span = 600f
            val startX = novaProgress * span
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF00F0FF), Color(0xFFC084FC), Color(0xFFFFD700), Color(0xFFF43F5E), Color(0xFF00F0FF)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + span, 60f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(brush = brush) // NO glow effect as requested
            )
        }

        TextEffectStyle.ECLIPSE -> {
            // Web: void black solar core (#07070D) with delicate golden rim light and subtle edge flare, no heavy outer glow
            val eclipseProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(3400, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "EclipseProgress"
            )
            // Subtle side rim flare (offset x shifts slightly, low blur radius 4-6f)
            val rimGlowAlpha = 0.70f + 0.25f * eclipseProgress
            val sideOffset = (sin(eclipseProgress * 6.28318f) * 1.5f).toFloat()

            Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
                // Background golden stroke rim & corona glow matching web -webkit-text-stroke + zk-corona
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    fontFamily = resolvedFont,
                    letterSpacing = resolvedLetterSpacing,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = TextStyle(
                        color = Color(0xFFFDE047),
                        drawStyle = Stroke(
                            width = with(LocalDensity.current) { 2.2.dp.toPx() },
                            join = StrokeJoin.Round
                        ),
                        shadow = Shadow(
                            color = Color(0xFFF59E0B).copy(alpha = rimGlowAlpha),
                            offset = Offset(sideOffset, 0f),
                            blurRadius = 6f
                        )
                    )
                )
                // Dark lunar core disk on top
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    fontFamily = resolvedFont,
                    letterSpacing = resolvedLetterSpacing,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = TextStyle(
                        color = Color(0xFF07070D),
                        drawStyle = Fill
                    )
                )
            }
        }

        TextEffectStyle.PRISM -> {
            // Web: smooth one-side loop rainbow spectrum (#ff5f6d, #ffc371, #47e891, #3ac7ff, #a77bff), not too wide, no glow
            val prismProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "PrismProgress"
            )
            val loopWidth = 320f
            val startX = prismProgress * loopWidth
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFF5F6D), Color(0xFFFFC371), Color(0xFF47E891),
                    Color(0xFF3AC7FF), Color(0xFFA77BFF), Color(0xFFFF5F6D)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + loopWidth, 35f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(brush = brush) // Clean smooth one-side loop, not too wide, no glow
            )
        }

        TextEffectStyle.CYBERWAVE -> {
            // Web: proper two-colour shift (cyan #22D3EE to magenta #E879F9) with dynamic dual glow and glint stripe
            val cyberProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(theme.animationDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "CyberwaveProgress"
            )
            val glintX = cyberProgress * 500f - 100f
            val glintWidth = 90f
            // Dynamic two-colour glow shifting between cyan and magenta
            val glowPhase = (sin(cyberProgress * 6.28318f) * 0.5f + 0.5f).toFloat()
            val dualGlowColor = Color(
                red = 0.13f + (0.91f - 0.13f) * glowPhase,
                green = 0.83f + (0.47f - 0.83f) * glowPhase,
                blue = 0.93f + (0.98f - 0.93f) * glowPhase,
                alpha = 0.75f
            )
            val brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF22D3EE),
                    0.45f to Color(0xFF6366F1),
                    0.50f to Color.White.copy(alpha = 0.95f), // glint center
                    0.55f to Color(0xFFE879F9),
                    1.0f to Color(0xFF22D3EE)
                ),
                start = Offset(glintX, 0f),
                end = Offset(glintX + glintWidth * 3f, 40f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(color = dualGlowColor, blurRadius = 14f)
                )
            )
        }

        TextEffectStyle.BLOSSOM_STORM -> {
            // Web: pink silk lettering + small cherry blossom petals falling in a smooth loop
            val petalPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(5500, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "BlossomStormPetals"
            )
            val driftPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(7000, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "BlossomDrift"
            )
            val pinkBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFE4EF), Color(0xFFFFB7D1), Color(0xFFFF8FB8),
                    Color(0xFFFFD1E3), Color(0xFFFFE4EF)
                ),
                start = Offset(driftPhase * 300f, 0f),
                end = Offset(driftPhase * 300f + 300f, 50f)
            )
            Box(modifier = modifier) {
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    fontFamily = resolvedFont,
                    letterSpacing = resolvedLetterSpacing,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = TextStyle(
                        brush = pinkBrush,
                        shadow = Shadow(color = Color(0xFFFF8FB8).copy(alpha = 0.4f), blurRadius = 8f)
                    )
                )
                // Small falling petals canvas overlay
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val petalOffsets = listOf(
                        0.15f to 0.0f,
                        0.35f to 0.4f,
                        0.58f to 0.15f,
                        0.75f to 0.7f,
                        0.90f to 0.35f
                    )
                    petalOffsets.forEach { (xRel, yPhaseOffset) ->
                        val yProg = (petalPhase + yPhaseOffset) % 1.0f
                        val y = yProg * (h + 20f) - 10f
                        val sway = sin((yProg * 4.0 * Math.PI).toDouble()).toFloat() * 6f
                        val x = xRel * w + sway
                        drawOval(
                            color = Color(0xFFFFB7D1).copy(alpha = (1.0f - abs(yProg - 0.5f) * 1.5f).coerceIn(0.2f, 0.85f)),
                            topLeft = Offset(x, y),
                            size = Size(7f, 4f)
                        )
                    }
                }
            }
        }

        TextEffectStyle.MIST_VEIL -> {
            // Web parity: Two visible mist streams (one behind, one drifting over text) moving in opposite directions
            val fogDrift1 by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(11000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "MistVeilDrift1"
            )
            val fogDrift2 by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(15000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "MistVeilDrift2"
            )
            val fogAlpha by infiniteTransition.animateFloat(
                initialValue = 0.60f,
                targetValue = 0.95f,
                animationSpec = infiniteRepeatable(
                    animation = tween(3200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "MistVeilAlpha"
            )

            Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
                // Mist Stream 1: Multiple rolling fog puffs behind text, drifting left to right
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { clip = false }
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas

                    val cycle1 = fogDrift1
                    val baseX = -w * 0.4f + cycle1 * (w * 1.8f)

                    // 3 overlapping misty clouds in stream 1
                    val puffs1 = listOf(
                        Triple(0f, 0f, 0.9f),
                        Triple(-w * 0.25f, -h * 0.2f, 0.75f),
                        Triple(w * 0.25f, h * 0.15f, 0.8f)
                    )

                    for ((dx, dy, scale) in puffs1) {
                        val cx = baseX + dx
                        val cy = h * 0.5f + dy + (sin((cycle1 + dx / 100f) * 6.28318f) * h * 0.2f).toFloat()
                        val cw = maxOf(w * 0.7f, 95f) * scale
                        val ch = maxOf(h * 2.2f, 52f) * scale

                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xA6CBD5E1).copy(alpha = fogAlpha * 0.70f),
                                    Color(0x5594A3B8).copy(alpha = fogAlpha * 0.35f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = maxOf(cw * 0.5f, ch * 0.5f)
                            ),
                            topLeft = Offset(cx - cw * 0.5f, cy - ch * 0.5f),
                            size = androidx.compose.ui.geometry.Size(cw, ch)
                        )
                    }
                }

                // Moonlit text with soft misty breathing shadow
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    fontFamily = resolvedFont,
                    letterSpacing = resolvedLetterSpacing,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = TextStyle(
                        color = Color(0xFFE8EDF5),
                        shadow = Shadow(
                            color = Color(0xFFCBD5E1).copy(alpha = fogAlpha * 0.75f),
                            blurRadius = 12f
                        )
                    )
                )

                // Mist Stream 2: Multiple counter-drifting vapor clouds passing in FRONT of text, moving right to left
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { clip = false }
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas

                    val cycle2 = fogDrift2
                    val baseX = w * 1.4f - cycle2 * (w * 1.8f)

                    val puffs2 = listOf(
                        Triple(0f, 0f, 0.95f),
                        Triple(w * 0.3f, h * 0.15f, 0.7f),
                        Triple(-w * 0.2f, -h * 0.25f, 0.8f)
                    )

                    for ((dx, dy, scale) in puffs2) {
                        val cx = baseX + dx
                        val cy = h * 0.5f + dy + (cos((cycle2 + dx / 100f) * 6.28318f) * h * 0.18f).toFloat()
                        val cw = maxOf(w * 0.8f, 105f) * scale
                        val ch = maxOf(h * 2.0f, 48f) * scale

                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x88F1F5F9).copy(alpha = fogAlpha * 0.60f),
                                    Color(0x44CBD5E1).copy(alpha = fogAlpha * 0.28f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = maxOf(cw * 0.5f, ch * 0.5f)
                            ),
                            topLeft = Offset(cx - cw * 0.5f, cy - ch * 0.5f),
                            size = androidx.compose.ui.geometry.Size(cw, ch)
                        )
                    }
                }
            }
        }

        TextEffectStyle.FROST -> {
            // Web: proper light blue with white shimmer (no heavy glow)
            val frostPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(5000, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "FrostPhase"
            )
            val span = 400f
            val startX = frostPhase * span
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE0F2FE), Color(0xFF7DD3FC), Color(0xFFFFFFFF),
                    Color(0xFF38BDF8), Color(0xFFE0F2FE)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + span, 40f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(brush = brush) // Proper light blue with white shimmer, no glow
            )
        }

        TextEffectStyle.HALO -> {
            // Web: pure white text wrapped in soft breathing moonlight glow
            val haloPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(3200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "HaloBreath"
            )
            val glowAlpha = 0.45f + 0.4f * haloPhase
            val glowBlur = 8f + 10f * haloPhase
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    color = Color(0xFFF5F7FF), // Pure white
                    shadow = Shadow(
                        color = Color(0xFFC7D2FE).copy(alpha = glowAlpha),
                        blurRadius = glowBlur
                    )
                )
            )
        }

        TextEffectStyle.SAKURA_FREE -> {
            // Web: cherry blossom fade — delicate soft pink petal gradient with slow 9s shimmer
            val blossomPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(9000, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "BlossomFade"
            )
            val span = 400f
            val startX = blossomPhase * span
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFBCFE8), Color(0xFFF9A8D4), Color(0xFFFFFFFF),
                    Color(0xFFF472B6), Color(0xFFFBCFE8)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + span, 40f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(color = Color(0xFFF9A8D4).copy(alpha = 0.5f), blurRadius = 8f)
                )
            )
        }

        TextEffectStyle.SUNSET -> {
            // Web: Neo-Tokyo sunset warm dusk gradient (amber -> rose -> magenta -> deep violet)
            val sunsetPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(6500, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "SunsetDrift"
            )
            val span = 500f
            val startX = sunsetPhase * span
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFBBF24), Color(0xFFFB7185), Color(0xFFC026D3),
                    Color(0xFF6D28D9), Color(0xFFFB7185)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + span, 50f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(color = Color(0xFFFB7185).copy(alpha = 0.6f), blurRadius = 12f)
                )
            )
        }

        TextEffectStyle.ASTRAL_MONARCH -> {
            // Web: sky-blue / white text with white core & cyan-violet coronal glow flares
            val astralPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2400, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "AstralSurge"
            )
            val glowColor = Color(
                red = 0.0f + (0.66f - 0.0f) * astralPhase,
                green = 0.94f + (0.53f - 0.94f) * astralPhase,
                blue = 1.0f,
                alpha = 0.85f
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    color = Color(0xFFF5F3FF), // Skyblue-white text
                    shadow = Shadow(color = glowColor, blurRadius = 12f + 4f * astralPhase)
                )
            )
        }

        TextEffectStyle.CHROME -> {
            // Web: liquid mercury chrome with moving specular stripes
            val chromePhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(3600, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "ChromeGlide"
            )
            val span = 500f
            val startX = chromePhase * span
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0F172A), Color(0xFF94A3B8), Color(0xFFFFFFFF),
                    Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF64748B), Color(0xFFFFFFFF)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + span, 70f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(color = Color(0xFFE2E8F0).copy(alpha = 0.6f), blurRadius = 10f)
                )
            )
        }

        TextEffectStyle.GOLD -> {
            // Web: 24K sovereign gold with dark brown gradient and fast white specular stripes moving
            val goldPhase by infiniteTransition.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "GoldSpecularGlide"
            )
            val startX = goldPhase * 600f
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF451A03), Color(0xFFB45309), Color(0xFFFEF08A),
                    Color(0xFFFFFFFF), Color(0xFFFDE047), Color(0xFFD97706), Color(0xFF78350F)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + 300f, 60f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(color = Color(0xFFF59E0B).copy(alpha = 0.7f), blurRadius = 12f)
                )
            )
        }

        TextEffectStyle.MELT, TextEffectStyle.ACID -> {
            // Web: viscous blood meltdown / toxic slime fluid sag with ripple displacement
            val meltProgress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(3500, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "MeltSag"
            )
            val sagY = (sin(meltProgress * 6.28318f) * 2.0f).toFloat()
            val scaleY = 1.0f + (sin(meltProgress * 6.28318f) * 0.04f).toFloat()
            val colors = if (theme.effectStyle == TextEffectStyle.ACID) {
                listOf(Color.White, Color(0xFFD9F99D), Color(0xFF84CC16), Color(0xFF4D7C0F), Color(0xFF1A2E05))
            } else {
                listOf(Color.White, Color(0xFFFF4D6D), Color(0xFFE11D48), Color(0xFF9F1239), Color(0xFF4C0519))
            }
            val glowCol = if (theme.effectStyle == TextEffectStyle.ACID) Color(0xFF84CC16) else Color(0xFFE11D48)
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer {
                    translationY = sagY * density
                    this.scaleY = scaleY
                },
                style = TextStyle(
                    brush = Brush.verticalGradient(colors = colors),
                    shadow = Shadow(color = glowCol.copy(alpha = 0.75f), blurRadius = 14f)
                )
            )
        }

        TextEffectStyle.HOLOGRAPHIC -> {
            // Web: prismatic secret rare foil with rainbow pastel hue-shift and specular stripes
            val holoPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(4500, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "HoloDiffraction"
            )
            val span = 600f
            val startX = holoPhase * span
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFF7675), Color(0xFFFFEAA7), Color(0xFF55EFC4),
                    Color(0xFF74B9FF), Color(0xFFA29BFE), Color(0xFFFF7675)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + span, 70f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = brush,
                    shadow = Shadow(color = Color(0xFFC084FC).copy(alpha = 0.65f), blurRadius = 14f)
                )
            )
        }

        TextEffectStyle.TOKYO -> {
            // Web: Tokyo cyberpunk neon — white-pink core with intense magenta neon tube discharge glow
            val neonDischarge by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "TokyoNeonDischarge"
            )
            val glowBlur = 10f + 6f * neonDischarge
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    color = Color(0xFFFFF1F2), // White-pink core
                    shadow = Shadow(color = Color(0xFFFF007F).copy(alpha = 0.85f), blurRadius = glowBlur)
                )
            )
        }

        TextEffectStyle.INFERNO -> {
            // Web: combustion flame inferno — white hot core with upward licking flames and heat glow
            val infernoFlicker by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1500, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "InfernoFlicker"
            )
            val upwardOffset = -4f - (sin(infernoFlicker * 6.28318f) * 3f).toFloat()
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    color = Color(0xFFFFFFFF),
                    shadow = Shadow(
                        color = Color(0xFFF59E0B).copy(alpha = 0.9f),
                        offset = Offset(0f, upwardOffset),
                        blurRadius = 14f + 4f * infernoFlicker
                    )
                )
            )
        }

        TextEffectStyle.ELECTRIC, TextEffectStyle.ELECTRIC_SURGE -> {
            // Web: 100,000V high-voltage surge — white text + electric blue plasma flicker and lightning arcs
            val surgePhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2400, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "VoltageSurge"
            )
            val isFlicker = (surgePhase in 0.18f..0.22f) || (surgePhase in 0.53f..0.57f)
            val textColor = if (isFlicker) Color(0xFFE0E7FF) else Color.White
            val glowColor = if (isFlicker) Color(0xFF818CF8) else Color(0xFF00F0FF)
            val glowBlur = if (isFlicker) 8f else 14f
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    color = textColor,
                    shadow = Shadow(color = glowColor.copy(alpha = 0.9f), blurRadius = glowBlur)
                )
            )
        }

        TextEffectStyle.MATRIX -> {
            // Web: green phosphor cathode-ray tube with vertical raster scroll
            val matrixPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "MatrixRaster"
            )
            val scrollY = matrixPhase * 200f
            val matrixBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF15803D), Color(0xFF22C55E), Color(0xFFBBF7D0),
                    Color(0xFFFFFFFF), Color(0xFF4ADE80), Color(0xFF16A34A), Color(0xFF14532D)
                ),
                startY = -200f + scrollY,
                endY = scrollY
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(
                    brush = matrixBrush,
                    shadow = Shadow(color = Color(0xFF22C55E).copy(alpha = 0.85f), blurRadius = 14f)
                )
            )
        }

        TextEffectStyle.SYNTHWAVE -> {
            // Web: 80s Miami Outrun synthwave — vertical metallic horizon reflection with italic styling
            val synthPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2000, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "SynthwaveSunset"
            )
            val synthBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFFFFF), Color(0xFFFBCFE8), Color(0xFFFF1177),
                    Color(0xFF1E1B4B), Color(0xFF8B5CF6), Color(0xFF00F0FF)
                )
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer {
                    translationY = (sin(synthPhase * 6.28318f) * 0.6f) * density
                },
                style = TextStyle(
                    brush = synthBrush,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    shadow = Shadow(color = Color(0xFFFF1177).copy(alpha = 0.7f), blurRadius = 12f)
                )
            )
        }

        TextEffectStyle.SAKURA -> {
            // Web: Imperial Kyoto Sakura Sheen — crimson red text (#9f1239, #881337) with pink/white light specular sheen
            val sakuraGlide by infiniteTransition.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2400, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "SakuraSilkGlide"
            )
            val startX = sakuraGlide * 600f
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF9F1239), Color(0xFFF43F5E), Color(0xFFFBCFE8),
                    Color(0xFFFFFFFF), Color(0xFFF472B6), Color(0xFFFB7185), Color(0xFF881337)
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + 300f, 50f)
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier,
                style = TextStyle(brush = brush) // Text itself doesn't have heavy glowing background
            )
        }

        TextEffectStyle.FOG -> {
            // Web: spectral phantom mist — white on top fading to ghost grey-slate with slow opacity oscillation
            val mistPhase by infiniteTransition.animateFloat(
                initialValue = 0.8f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "PhantomMistDrift"
            )
            val mistBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFFFFF), Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF334155)
                )
            )
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = resolvedFont,
                letterSpacing = resolvedLetterSpacing,
                maxLines = maxLines,
                overflow = overflow,
                modifier = modifier.graphicsLayer { alpha = mistPhase },
                style = TextStyle(
                    brush = mistBrush,
                    shadow = Shadow(color = Color(0xFF94A3B8).copy(alpha = 0.5f), blurRadius = 10f)
                )
            )
        }
    }
}

/**
 * ══════════════════════════════════════════════════════════════════════════════
 * 4. NAMEPLATE RENDERER (Backward-Compatible Wrapper)
 * ══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun NameplateRenderer(
    nameplateId: String?,
    customEmoji: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        content()
    }
}

/**
 * ══════════════════════════════════════════════════════════════════════════════
 * 4. RARITY BADGE CHIP
 * ══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun RarityBadge(rarity: DecorationRarity, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(rarity.color.copy(alpha = 0.16f))
            .border(0.5.dp, rarity.color.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(rarity.color)
        )
        Text(
            text = rarity.label.uppercase(),
            color = rarity.color,
            fontSize = 9.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

/**
 * ══════════════════════════════════════════════════════════════════════════════
 * 5. PROFILE BANNER RENDERER (Clean Base Banner)
 * ══════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun ProfileBannerRenderer(
    customBannerUrl: String? = null,
    modifier: Modifier = Modifier,
    bannerThemeId: String? = null
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1E2330), Color(0xFF10131B))
                )
            )
    ) {
        if (!customBannerUrl.isNullOrBlank()) {
            AsyncImage(
                model = customBannerUrl,
                contentDescription = "Profile Banner",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}
