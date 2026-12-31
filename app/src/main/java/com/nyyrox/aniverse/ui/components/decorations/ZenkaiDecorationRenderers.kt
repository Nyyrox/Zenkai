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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.decorations.AvatarFrameTheme
import com.nyyrox.aniverse.data.decorations.DecorationItem
import com.nyyrox.aniverse.data.decorations.DecorationRarity
import com.nyyrox.aniverse.data.decorations.FrameItem
import com.nyyrox.aniverse.data.decorations.PRESET_FRAMES
import com.nyyrox.aniverse.data.decorations.TextEffectStyle
import com.nyyrox.aniverse.data.decorations.ZenkaiDecorationCatalog
import java.text.BreakIterator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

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

// ============================================================================
// 3. EFFECT ENGINE
// One Text is measured once; every effect is draw-only, so layout never moves.
// ============================================================================

private data class Look(
    val colors: List<Color>,
    val period: Int = 3600,               // ms per seamless sweep, 0 = static
    val glow: Color = Color.Transparent,
    val vertical: Boolean = false,
    val glint: Boolean = false,
)

private fun palette(vararg argb: Long) = argb.map { Color(it) }

private fun lookOf(style: TextEffectStyle): Look = when (style) {
    TextEffectStyle.RGB_GLITCH -> Look(palette(0xFFF4F6FF, 0xFFD5DBF0), 0)
    TextEffectStyle.SHIMMER -> Look(palette(0xFF94A3B8, 0xFFE2E8F0, 0xFF94A3B8), 4200, Color(0xFF38BDF8), glint = true)
    TextEffectStyle.BOUNCE -> Look(palette(0xFFFDA4AF, 0xFFF43F5E), 0, Color(0xFFF43F5E), vertical = true)
    TextEffectStyle.PULSE, TextEffectStyle.ASTRAL_MONARCH -> Look(palette(0xFFF5F3FF, 0xFFBAE6FD, 0xFFDDD6FE), 5000, Color(0xFF7C8CFF))
    TextEffectStyle.HEARTBEAT -> Look(palette(0xFFFF8097, 0xFFE11D48, 0xFF9F1239), 0, Color(0xFFE11D48), vertical = true)
    TextEffectStyle.FROSTBITE -> Look(palette(0xFF38BDF8, 0xFFE0F2FE, 0xFF7DD3FC, 0xFF0EA5E9), 4000, Color(0xFF0284C7), glint = true)
    TextEffectStyle.MOLTEN -> Look(palette(0xFFDC2626, 0xFFF97316, 0xFFFDE68A, 0xFFF97316), 2800, Color(0xFFEA580C))
    TextEffectStyle.NEON_PRISM -> Look(palette(0xFFFF4DA6, 0xFFA855F7, 0xFF3B82F6, 0xFF2DD4BF), 3000, Color(0xFFC026D3))
    TextEffectStyle.FLICKER -> Look(palette(0xFFFFF7ED, 0xFFFDBA74), 0, Color(0xFFF97316), vertical = true)
    TextEffectStyle.FLOW -> Look(palette(0xFF0D9488, 0xFF5EEAD4, 0xFF22D3EE), 4200, Color(0xFF14B8A6))
    TextEffectStyle.PHANTOM -> Look(palette(0xFFA78BFA, 0xFFEDE9FE, 0xFFC084FC), 5200, Color(0xFF8B5CF6))
    TextEffectStyle.ELECTRIC -> Look(palette(0xFF38BDF8, 0xFFCFFAFE, 0xFF0EA5E9), 2200, Color(0xFF0284C7))
    TextEffectStyle.ELECTRIC_SURGE -> Look(palette(0xFFFFFFFF, 0xFFCFFAFE), 0, Color(0xFF00D9FF), vertical = true)
    TextEffectStyle.THUNDERSTORM -> Look(palette(0xFF94A3B8, 0xFFE0E7FF, 0xFF818CF8), 4800, Color(0xFF6366F1))
    TextEffectStyle.STARFALL -> Look(palette(0xFF818CF8, 0xFFC7D2FE, 0xFF67E8F9, 0xFFC4B5FD), 7000, Color(0xFF6366F1))
    TextEffectStyle.AURORA -> Look(palette(0xFF34D399, 0xFF22D3EE, 0xFF818CF8, 0xFFC084FC), 6000)
    TextEffectStyle.SUPERNOVA -> Look(palette(0xFF22D3EE, 0xFFC084FC, 0xFFFBBF24, 0xFFFB7185), 4500)
    TextEffectStyle.ECLIPSE -> Look(palette(0xFFFDE68A, 0xFFF59E0B, 0xFFFFFBEB), 4000, Color(0xFFF59E0B))
    TextEffectStyle.SAKURA -> Look(palette(0xFFBE123C, 0xFFF43F5E, 0xFFFBCFE8, 0xFFE11D48), 3200, glint = true)
    TextEffectStyle.BLOSSOM_STORM -> Look(palette(0xFFFFE4EF, 0xFFFF9EC4, 0xFFFFD1E3), 6000, Color(0xFFF472B6))
    TextEffectStyle.FOG -> Look(palette(0xFFFFFFFF, 0xFFCBD5E1, 0xFF64748B), 0, Color(0xFF94A3B8), vertical = true)
    TextEffectStyle.MIST_VEIL -> Look(palette(0xFFF1F5F9, 0xFFCBD5E1), 0, Color(0xFF94A3B8), vertical = true)
    TextEffectStyle.CHROME -> Look(palette(0xFFFFFFFF, 0xFFCBD5E1, 0xFF475569, 0xFFF8FAFC, 0xFF94A3B8), 0, vertical = true, glint = true)
    TextEffectStyle.GOLD -> Look(palette(0xFFFEF3C7, 0xFFFBBF24, 0xFFB45309, 0xFFFDE68A, 0xFFD97706), 0, Color(0xFFD97706), vertical = true, glint = true)
    TextEffectStyle.HOLOGRAPHIC -> Look(palette(0xFFFCA5A5, 0xFFFDE68A, 0xFF6EE7B7, 0xFF93C5FD, 0xFFC4B5FD), 5000, Color(0xFFA78BFA), glint = true)
    TextEffectStyle.INFERNO -> Look(palette(0xFFFFFFFF, 0xFFFDE68A, 0xFFF97316, 0xFFDC2626), 0, Color(0xFFEA580C), vertical = true)
    TextEffectStyle.ACID -> Look(palette(0xFFF7FEE7, 0xFFA3E635, 0xFF4D7C0F), 0, Color(0xFF65A30D), vertical = true)
    TextEffectStyle.MELT -> Look(palette(0xFFFFE4E6, 0xFFF43F5E, 0xFF881337), 0, Color(0xFFBE123C), vertical = true)
    TextEffectStyle.SYNTHWAVE -> Look(palette(0xFFFFFFFF, 0xFFF9A8D4, 0xFFEC4899, 0xFF8B5CF6, 0xFF22D3EE), 0, Color(0xFFDB2777), vertical = true)
    TextEffectStyle.MATRIX -> Look(palette(0xFF15803D, 0xFF4ADE80, 0xFFDCFCE7, 0xFF22C55E), 2200, Color(0xFF16A34A), vertical = true)
    TextEffectStyle.CYBERWAVE -> Look(palette(0xFF22D3EE, 0xFF818CF8, 0xFFE879F9), 3200, Color(0xFF6366F1), glint = true)
    TextEffectStyle.PRISM -> Look(palette(0xFFFF6B7A, 0xFFFFC371, 0xFF47E891, 0xFF3AC7FF, 0xFFA77BFF), 4000)
    TextEffectStyle.FROST -> Look(palette(0xFFE0F2FE, 0xFF7DD3FC, 0xFFFFFFFF, 0xFF38BDF8), 5000)
    TextEffectStyle.HALO -> Look(palette(0xFFFFFFFF, 0xFFE0E7FF), 0, Color(0xFFA5B4FC), vertical = true)
    TextEffectStyle.SAKURA_FREE -> Look(palette(0xFFFBCFE8, 0xFFF9A8D4, 0xFFFFFFFF, 0xFFF472B6), 9000, Color(0xFFF472B6))
    TextEffectStyle.SUNSET -> Look(palette(0xFFFBBF24, 0xFFFB7185, 0xFFD946EF, 0xFF8B5CF6), 6500, Color(0xFFE11D75))
    TextEffectStyle.TOKYO -> Look(palette(0xFFFFFFFF, 0xFFFFE4F0), 0, Color(0xFFFF007F), vertical = true)
}

private val LOOKS = TextEffectStyle.values().associateWith(::lookOf)

/** Frame time, read only while drawing (no recomposition). Stays at 0 when system animations are off. */
@Composable
internal fun rememberClock(): LongState {
    val time = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        while (true) withFrameMillis { time.longValue = it }
    }
    return time
}

@Composable
private fun EffectText(
    style: TextEffectStyle,
    text: String,
    modifier: Modifier,
    textStyle: TextStyle,
    maxLines: Int,
    overflow: TextOverflow,
    tint: Color? = null,
) {
    val time = rememberClock()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val glyphs = remember(layout) { layout?.let(::glyphsOf).orEmpty() }
    // drawContent() is deliberately not called: the Text supplies layout and accessibility only.
    Text(
        text = text,
        style = textStyle,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = { layout = it },
        modifier = modifier.drawWithContent { layout?.let { drawEffect(style, it, glyphs, time.longValue, tint) } },
    )
}

private fun phase(t: Long, ms: Int) = (t % ms) / ms.toFloat()
private fun wave(t: Long, ms: Int) = 0.5f - 0.5f * cos(phase(t, ms) * 2f * PI.toFloat())
private fun thump(p: Float, from: Float, to: Float) =
    if (p in from..to) sin((p - from) / (to - from) * PI.toFloat()) else 0f

private fun DrawScope.drawEffect(style: TextEffectStyle, layout: TextLayoutResult, glyphs: List<Rect>, t: Long, tint: Color?) {
    val look = LOOKS.getValue(style)
    val w = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
    val h = layout.size.height.toFloat()
    val em = h / layout.lineCount
    if (w <= 0f || em <= 0f) return

    // Flashes for storm / electric styles (brief, under 3 per second)
    val flash = when (style) {
        TextEffectStyle.THUNDERSTORM -> phase(t, 4200).let { it in 0.12f..0.15f || it in 0.20f..0.22f }
        TextEffectStyle.ELECTRIC, TextEffectStyle.ELECTRIC_SURGE -> phase(t, 2600).let { it in 0.18f..0.21f || it in 0.55f..0.58f }
        else -> false
    }

    val brush: Brush = when {
        flash -> SolidColor(Color.White)
        tint != null -> SolidColor(tint)
        look.vertical && look.period == 0 -> Brush.verticalGradient(look.colors, 0f, h)
        look.period == 0 -> Brush.horizontalGradient(look.colors, 0f, w)
        look.vertical -> {
            val start = phase(t, look.period) * h * 2f
            Brush.verticalGradient(look.colors + look.colors.first(), start, start + h * 2f, TileMode.Repeated)
        }
        else -> {
            val span = maxOf(w, em * 6f)
            val start = phase(t, look.period) * (span + h * h / span) // exact period = no jump
            Brush.linearGradient(
                look.colors + look.colors.first(),
                Offset(start, 0f), Offset(start + span, h), TileMode.Repeated,
            )
        }
    }

    val alpha = when (style) {
        TextEffectStyle.FLICKER -> phase(t, 3200).let { if (it in 0.20f..0.23f || it in 0.72f..0.75f) 0.55f else 1f }
        TextEffectStyle.PHANTOM -> 0.72f + 0.28f * wave(t, 3600)
        TextEffectStyle.FOG -> 0.82f + 0.18f * wave(t, 4400)
        else -> 1f
    }

    var sx = 1f
    var sy = 1f
    val pivot = Offset(w / 2f, h / 2f)
    when (style) {
        TextEffectStyle.PULSE -> { sx = 1f + 0.025f * wave(t, 2400); sy = sx }
        TextEffectStyle.HEARTBEAT -> {
            val p = phase(t, 1500)
            sx = 1f + 0.06f * thump(p, 0f, 0.12f) + 0.09f * thump(p, 0.18f, 0.32f)
            sy = sx
        }
        else -> Unit
    }

    fun fill(b: Brush = brush, shadow: Shadow = Shadow.None, a: Float = alpha, mode: DrawStyle = Fill) =
        drawText(layout, brush = b, alpha = a, shadow = shadow, drawStyle = mode)

    fun face(a: Float = alpha, bloom: Boolean = true, body: Boolean = true) {
        // 1: breathing bloom, scaled to the font size
        if (bloom && look.glow != Color.Transparent) {
            val strength = if (flash) 0.9f else 0.4f + 0.3f * wave(t, 3000)
            fill(shadow = Shadow(look.glow.copy(alpha = strength * a), Offset.Zero, em * 0.42f), a = a)
        }
        if (!body) return
        // 2: crisp face with a soft drop shadow for contrast
        val drop = Shadow(Color.Black.copy(alpha = 0.45f * a), Offset(0f, em * 0.05f), em * 0.09f)
        if (style == TextEffectStyle.ECLIPSE) {
            fill(shadow = Shadow(look.glow, Offset.Zero, em * 0.35f), mode = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round))
            fill(SolidColor(Color(0xFF07070D)))
        } else {
            fill(shadow = drop, a = a)
        }
        // 3: narrow specular glint, then a rest
        if (look.glint) {
            val k = phase(t, 3400) / 0.4f
            if (k < 1f) {
                val band = em * 1.4f
                val x = -band + k * (w + band * 2f)
                fill(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent),
                        Offset(x, 0f), Offset(x + band, h * 0.5f),
                    ),
                )
            }
        }
    }

    fun letters() {
        if (glyphs.isEmpty() || motionOf(style, 0, t) == null) {
            face()
            return
        }
        face(body = false) // one continuous bloom behind the moving letters
        glyphs.forEachIndexed { i, g ->
            val m = motionOf(style, i, t) ?: return@forEachIndexed
            val top = if (g.top <= 0f) -em else g.top
            val bottom = if (g.bottom >= h) h + em else g.bottom
            clipRect(g.left, top, g.right, bottom) {
                withTransform({
                    translate(0f, m.dy * em)
                    scale(1f, m.sy, Offset(g.center.x, g.bottom))
                }) { face(a = alpha * m.alpha, bloom = false) }
            }
        }
    }

    drawBackdrop(style, layout, w, h, em, t)
    withTransform({ scale(sx, sy, pivot) }) {
        if (style == TextEffectStyle.RGB_GLITCH) drawGlitch(layout, w, h, t) { letters() } else letters()
    }
    drawForeground(style, w, h, em, t)
}

/** Per-letter boxes (grapheme clusters, so emoji stay whole). Empty = animate as one block. */
internal fun glyphsOf(layout: TextLayoutResult): List<Rect> {
    val text = layout.layoutInput.text.text
    // Joined scripts (Arabic, Devanagari, Thai...) and truncated text must not be sliced.
    if (layout.hasVisualOverflow || text.any { it.code in 0x0590..0x109F }) return emptyList()
    if ((0 until layout.lineCount).any { layout.isLineEllipsized(it) }) return emptyList()
    val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
    val out = mutableListOf<Rect>()
    var start = breaks.first()
    var end = breaks.next()
    while (end != BreakIterator.DONE) {
        if (text.substring(start, end).isNotBlank()) {
            val first = layout.getBoundingBox(start)
            val right = (start until end).maxOf { layout.getBoundingBox(it).right }
            val line = layout.getLineForOffset(start)
            out += Rect(first.left, layout.getLineTop(line), right, layout.getLineBottom(line))
        }
        start = end
        end = breaks.next()
    }
    return out
}

private class Motion(val dy: Float = 0f, val sy: Float = 1f, val alpha: Float = 1f)

/** Staggered choreography for letter i. dy is in ems. null = this style has no letter motion. */
private fun motionOf(style: TextEffectStyle, i: Int, t: Long): Motion? {
    fun swing(ms: Int, lag: Float) = sin((phase(t, ms) - i * lag) * 2f * PI.toFloat())
    return when (style) {
        TextEffectStyle.BOUNCE -> {
            val p = (phase(t, 1600) - i * 0.06f + 4f) % 1f
            val hop = if (p < 0.4f) sin(p / 0.4f * PI.toFloat()) else 0f
            val squash = if (p in 0.4f..0.55f) sin((p - 0.4f) / 0.15f * PI.toFloat()) else 0f
            Motion(-hop * 0.3f, 1f + hop * 0.1f - squash * 0.16f)
        }
        TextEffectStyle.FLOW, TextEffectStyle.AURORA, TextEffectStyle.PRISM, TextEffectStyle.HOLOGRAPHIC,
        TextEffectStyle.SUNSET, TextEffectStyle.SAKURA_FREE -> Motion(swing(2600, 0.08f) * 0.08f)
        TextEffectStyle.NEON_PRISM, TextEffectStyle.CYBERWAVE, TextEffectStyle.SYNTHWAVE -> {
            val kick = maxOf(0f, swing(1800, 0.07f)).let { it * it * it }
            Motion(-kick * 0.12f, 1f + kick * 0.12f)
        }
        TextEffectStyle.MELT, TextEffectStyle.ACID -> Motion(sy = 1f + 0.14f * maxOf(0f, swing(3200, 0.13f)), dy = 0.04f * maxOf(0f, swing(3200, 0.13f)))
        TextEffectStyle.PHANTOM, TextEffectStyle.FOG, TextEffectStyle.MIST_VEIL ->
            Motion(swing(3800, 0.11f) * 0.07f, alpha = 0.75f + 0.25f * swing(2900, 0.17f))
        TextEffectStyle.MOLTEN, TextEffectStyle.INFERNO -> Motion(swing(900, 0.19f) * 0.025f, 1f + 0.06f * maxOf(0f, swing(700, 0.31f)))
        TextEffectStyle.FLICKER, TextEffectStyle.TOKYO -> {
            val p = (phase(t, 4200) + i * 0.137f) % 1f // each tube stutters on its own
            Motion(alpha = if (p in 0.90f..0.92f || p in 0.95f..0.96f) 0.25f else 1f)
        }
        TextEffectStyle.MATRIX -> Motion(alpha = 0.65f + 0.35f * swing(1400, 0.23f))
        TextEffectStyle.ELECTRIC, TextEffectStyle.ELECTRIC_SURGE -> {
            val live = swing(1300, 0.09f) > 0.92f
            Motion(dy = if (live) -0.07f else 0f, sy = if (live) 1.08f else 1f)
        }
        else -> null
    }
}

/** Layers behind the text: echoes, rings, rain and mist. */
private fun DrawScope.drawBackdrop(style: TextEffectStyle, layout: TextLayoutResult, w: Float, h: Float, em: Float, t: Long) {
    val mid = Offset(w / 2f, h / 2f)
    fun echo(color: Color, ms: Int, grow: Float) {
        val p = phase(t, ms)
        scale(1f + p * grow, 1f + p * grow * 2f, mid) {
            drawText(layout, brush = SolidColor(color), alpha = (1f - p) * 0.35f, shadow = Shadow.None, drawStyle = Fill)
        }
    }
    when (style) {
        TextEffectStyle.HEARTBEAT -> echo(Color(0xFFFF2D55), 1500, 0.22f)
        TextEffectStyle.PULSE, TextEffectStyle.ASTRAL_MONARCH -> echo(Color(0xFF7C8CFF), 2400, 0.14f)
        TextEffectStyle.PHANTOM -> repeat(3) { i ->
            translate(sin((phase(t, 3000) + i / 3f) * 2f * PI.toFloat()) * em * 0.22f, -i * em * 0.04f) {
                drawText(layout, brush = SolidColor(Color(0xFFA78BFA)), alpha = 0.2f, shadow = Shadow.None, drawStyle = Fill)
            }
        }
        TextEffectStyle.MATRIX -> repeat(12) { i ->
            val x = w * (i + 0.5f) / 12f
            val y = -em + phase(t + i * 431L, 1100 + (i % 4) * 260) * (h + em * 2f)
            drawLine(
                Brush.verticalGradient(listOf(Color.Transparent, Color(0x9922C55E)), y - em, y),
                Offset(x, y - em), Offset(x, y), em * 0.05f,
            )
        }
        TextEffectStyle.MIST_VEIL, TextEffectStyle.FOG -> drawMist(t, w, h, 9000, 0.32f)
        else -> Unit
    }
}

/** Particles and light accents in front of the text. */
private fun DrawScope.drawForeground(style: TextEffectStyle, w: Float, h: Float, em: Float, t: Long) {
    val tau = 2f * PI.toFloat()

    fun sparkles(color: Color, count: Int = 5) = repeat(count) { i ->
        val clock = t + i * 1900L / count
        val p = phase(clock, 1900)
        val a = sin(p * PI.toFloat()).let { it * it * it }
        val seed = Random(clock / 1900 * 31 + i) // new spot each cycle
        val c = Offset(seed.nextFloat() * w, seed.nextFloat() * h)
        val r = em * 0.2f * a
        drawLine(color.copy(alpha = a), c - Offset(r, 0f), c + Offset(r, 0f), em * 0.035f, StrokeCap.Round)
        drawLine(color.copy(alpha = a), c - Offset(0f, r), c + Offset(0f, r), em * 0.035f, StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = a), r * 0.22f, c)
    }

    // rise = embers/bubbles, otherwise snow/petals/drips
    fun drift(color: Color, count: Int, ms: Int, rise: Boolean, sway: Float, size: Float, petal: Boolean = false) =
        repeat(count) { i ->
            val p = phase(t + i * ms.toLong() / count, ms)
            val y = if (rise) h * 0.9f - p * (h + em * 0.3f) else p * (h + em * 0.4f) - em * 0.1f
            val x = w * ((i * 0.618f + 0.07f) % 1f) + sin((p * 2f + i * 0.3f) * tau) * em * sway
            val a = sin(p * PI.toFloat()) * 0.9f
            val r = em * size * (0.6f + (i % 3) * 0.3f)
            if (petal) rotate(p * 360f + i * 50f, Offset(x, y)) {
                drawOval(color.copy(alpha = a), Offset(x - r, y - r * 0.55f), Size(r * 2f, r * 1.1f))
            } else {
                drawCircle(color.copy(alpha = a * 0.3f), r * 2.4f, Offset(x, y))
                drawCircle(color.copy(alpha = a), r, Offset(x, y))
            }
        }

    // jagged arc that crackles along the top or bottom edge for a few frames
    fun bolts(color: Color) {
        if (t % 1100 > 190) return
        val seed = Random(t / 60)
        val strike = Random(t / 1100)
        val base = if (strike.nextBoolean()) h * 0.08f else h * 0.92f
        val from = strike.nextFloat() * w * 0.55f
        var last = Offset(from, base)
        repeat(7) { i ->
            val next = Offset(from + w * 0.45f * (i + 1) / 7f, base + (seed.nextFloat() - 0.5f) * em * 0.45f)
            drawLine(color.copy(alpha = 0.35f), last, next, em * 0.14f, StrokeCap.Round)
            drawLine(Color.White, last, next, em * 0.035f, StrokeCap.Round)
            last = next
        }
    }

    // motes circling the name, dimmed on the far side, with a short tail
    fun orbit(color: Color, count: Int, ms: Int) = repeat(count) { i ->
        repeat(6) { tail ->
            val angle = (phase(t, ms) + i.toFloat() / count) * tau - tail * 0.09f
            val c = Offset(w / 2f + cos(angle) * (w / 2f + em * 0.3f), h / 2f + sin(angle) * h * 0.48f)
            val depth = if (sin(angle) > 0f) 1f else 0.35f
            drawCircle(color.copy(alpha = depth * (1f - tail / 6f)), em * 0.065f * (1f - tail / 8f), c)
        }
    }

    when (style) {
        TextEffectStyle.SHIMMER -> sparkles(Color(0xFFBAE6FD))
        TextEffectStyle.GOLD -> sparkles(Color(0xFFFDE68A))
        TextEffectStyle.CHROME -> sparkles(Color.White, 3)
        TextEffectStyle.HOLOGRAPHIC -> sparkles(Color(0xFFE9D5FF), 6)
        TextEffectStyle.FROST -> sparkles(Color(0xFFE0F2FE), 4)
        TextEffectStyle.FROSTBITE -> { sparkles(Color(0xFFBAE6FD), 3); drift(Color(0xFFE0F2FE), 9, 3600, false, 0.2f, 0.035f) }
        TextEffectStyle.MOLTEN -> drift(Color(0xFFFB923C), 10, 2200, true, 0.15f, 0.04f)
        TextEffectStyle.INFERNO -> { drift(Color(0xFFF97316), 14, 1500, true, 0.22f, 0.05f); drift(Color(0xFFFDE68A), 7, 1100, true, 0.1f, 0.025f) }
        TextEffectStyle.ACID -> drift(Color(0xFFA3E635), 8, 2400, true, 0.08f, 0.05f)
        TextEffectStyle.MELT -> drift(Color(0xFFE11D48), 6, 2600, false, 0f, 0.05f)
        TextEffectStyle.SAKURA -> drift(Color(0xFFFBCFE8), 4, 5200, false, 0.45f, 0.09f, petal = true)
        TextEffectStyle.SAKURA_FREE -> drift(Color(0xFFF9A8D4), 5, 7000, false, 0.5f, 0.09f, petal = true)
        TextEffectStyle.BLOSSOM_STORM -> drift(Color(0xFFFFB7D1), 12, 3200, false, 0.7f, 0.1f, petal = true)
        TextEffectStyle.ELECTRIC -> bolts(Color(0xFF38BDF8))
        TextEffectStyle.ELECTRIC_SURGE -> { bolts(Color(0xFF00F0FF)); sparkles(Color(0xFFCFFAFE), 3) }
        TextEffectStyle.THUNDERSTORM -> { bolts(Color(0xFF818CF8)); drift(Color(0xFF94A3B8), 8, 900, false, 0f, 0.02f) }
        TextEffectStyle.STARFALL -> {
            sparkles(Color(0xFFC7D2FE))
            repeat(3) { i ->
                val p = phase(t + i * 800L, 2400)
                val head = Offset(w * (i * 0.33f) + p * w * 0.5f, -em * 0.2f + p * (h + em * 0.4f))
                val from = head - Offset(em * 0.7f, em * 0.4f)
                drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White), from, head), from, head, em * 0.045f, StrokeCap.Round, alpha = sin(p * PI.toFloat()))
            }
        }
        TextEffectStyle.SUPERNOVA -> {
            val p = phase(t, 2600)
            repeat(14) { i ->
                val angle = i / 14f * tau
                val dir = Offset(cos(angle) * w * 0.6f, sin(angle) * h * 0.8f)
                val c = Offset(w / 2f, h / 2f) + dir * p
                drawLine(Color(0xFFFDE68A).copy(alpha = (1f - p) * 0.8f), c, c + dir * 0.08f, em * 0.04f, StrokeCap.Round)
            }
        }
        TextEffectStyle.ECLIPSE -> orbit(Color(0xFFFBBF24), 1, 3400)
        TextEffectStyle.HALO -> orbit(Color(0xFFE0E7FF), 2, 4200)
        TextEffectStyle.ASTRAL_MONARCH, TextEffectStyle.PULSE -> orbit(Color(0xFFA5B4FC), 3, 3800)
        TextEffectStyle.MIST_VEIL -> drawMist(t + 4000, w, h, 13000, 0.18f)
        TextEffectStyle.CYBERWAVE, TextEffectStyle.SYNTHWAVE -> {
            val y = h * 0.98f
            val x = phase(t, 1800) * w * 1.4f - w * 0.2f
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF22D3EE), Color(0xFFE879F9), Color.Transparent), x - w * 0.3f, x + w * 0.3f),
                Offset(0f, y), Offset(w, y), em * 0.06f,
            )
        }
        else -> Unit
    }
}

private fun DrawScope.drawMist(t: Long, w: Float, h: Float, ms: Int, strength: Float) {
    val radius = h * 1.3f
    val center = Offset(-radius + phase(t, ms) * (w + radius * 2f), h / 2f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFE2E8F0).copy(alpha = strength), Color.Transparent), center, radius),
        radius, center,
    )
}

/** Short burst every 3s: RGB fringes plus one sliced band. The string never changes, so emoji and width stay put. */
private inline fun DrawScope.drawGlitch(
    layout: TextLayoutResult,
    w: Float,
    h: Float,
    t: Long,
    face: DrawScope.() -> Unit,
) {
    if (t % 3000 < 2740) {
        face()
        return
    }
    val random = Random(t / 65)
    val shift = 1.4.dp.toPx()
    translate(left = -shift) { drawText(layout, brush = SolidColor(Color(0xFFFF2D6A)), alpha = 0.7f, shadow = Shadow.None, drawStyle = Fill) }
    translate(left = shift) { drawText(layout, brush = SolidColor(Color(0xFF00E5FF)), alpha = 0.7f, shadow = Shadow.None, drawStyle = Fill) }

    val pad = h
    val top = random.nextFloat() * h * 0.65f
    val bottom = top + h * (0.14f + random.nextFloat() * 0.16f)
    val dx = (random.nextFloat() - 0.5f) * shift * 4f
    clipRect(-pad, -pad, w + pad, top) { face() }
    clipRect(-pad, top, w + pad, bottom) { translate(left = dx) { face() } }
    clipRect(-pad, bottom, w + pad, h + pad) { face() }
}

@Composable
fun ZenkaiGlitchText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 11.sp,
    letterSpacing: TextUnit = 2.4.sp,
    fontFamily: FontFamily = FontFamily.Default,
    baseColor: Color = Color(0xFFCAD0E0),
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    EffectText(
        TextEffectStyle.RGB_GLITCH, text, modifier,
        TextStyle(fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing),
        maxLines, overflow, baseColor,
    )
}

// ============================================================================
// 4. MAIN TEXT EFFECT RENDERER
// ============================================================================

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
    val shown = remember(text, fontId) { if (com.nyyrox.aniverse.data.ascension.resolveFontUppercase(fontId)) text.uppercase() else text }
    val coinFx = remember(effectId) { CoinEffect.find(effectId) }
    val effect = remember(effectId) { effectId?.let { ZenkaiDecorationCatalog.findById(it) }?.textEffectTheme?.effectStyle }
    val base = TextStyle(
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = com.nyyrox.aniverse.data.ascension.resolveFontFamily(fontId),
        letterSpacing = com.nyyrox.aniverse.data.ascension.resolveFontLetterSpacing(fontId),
        fontStyle = if (effect == TextEffectStyle.SYNTHWAVE) FontStyle.Italic else FontStyle.Normal,
    )

    if (coinFx != null) {
        CoinText(
            fx = coinFx,
            text = shown,
            modifier = modifier,
            style = base,
            maxLines = maxLines,
            overflow = overflow
        )
        return
    }

    val lvlFx = LevelEffect.find(effectId)
    if (lvlFx != null) {
        LevelEffectText(
            fx = lvlFx,
            text = shown,
            modifier = modifier,
            style = base,
            maxLines = maxLines,
            overflow = overflow
        )
        return
    }

    if (effect != null) {
        val tint = if (effect != TextEffectStyle.RGB_GLITCH) null
        else if (com.nyyrox.aniverse.data.ascension.resolveNameColorBrush(colorId) != null) Color.White
        else com.nyyrox.aniverse.data.ascension.resolveNameColor(colorId)
        EffectText(effect, shown, modifier, base, maxLines, overflow, tint)
        return
    }

    val shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(1f, 2f), 4f)
    val brush = com.nyyrox.aniverse.data.ascension.resolveNameColorBrush(colorId)
    Text(
        text = shown,
        modifier = modifier,
        style = if (brush != null) base.copy(brush = brush, shadow = shadow)
        else base.copy(color = com.nyyrox.aniverse.data.ascension.resolveNameColor(colorId), shadow = shadow),
        maxLines = maxLines,
        overflow = overflow,
    )
}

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
