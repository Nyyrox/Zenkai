package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ThreadCornerMotif {
    MINIMAL_TICKS,
    KATANA_SLASH,
    MANGA_SPEED_LINES,
    SAKURA_PETALS,
    MONOLITH_CHEVRONS,
    STARLIGHT_CREST
}

data class ThreadFrameStyle(
    val id: String,
    val label: String,
    val borderColors: List<Color>,
    val borderWidth: Dp = 1.25.dp,
    val cornerAccentColor: Color? = null,
    val innerGlowTop: Color? = null,
    val motif: ThreadCornerMotif = ThreadCornerMotif.MINIMAL_TICKS,
    val animatedShimmer: Boolean = false
) {
    val borderBrush: Brush get() = Brush.linearGradient(borderColors)
}

fun resolveThreadFrameStyle(decorationId: String?): ThreadFrameStyle? {
    val key = decorationId?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "none" && it != "null" }
        ?: return null
    return when (key) {
        // Free / Starter
        "tf_obsidian_edge" -> ThreadFrameStyle(
            id = key,
            label = "Obsidian Edge",
            borderColors = listOf(Color(0xFF3F3F46), Color(0xFF71717A), Color(0xFF27272A)),
            borderWidth = 1.15.dp,
            cornerAccentColor = Color(0xFFA1A1AA),
            motif = ThreadCornerMotif.MINIMAL_TICKS
        )
        // Paid 100 ZC
        "tf_silver_edge" -> ThreadFrameStyle(
            id = key,
            label = "Silver Edge",
            borderColors = listOf(Color(0xFFE4E4E7), Color(0xFF71717A), Color(0xFFD4D4D8)),
            borderWidth = 1.4.dp,
            cornerAccentColor = Color(0xFFE4E4E7),
            innerGlowTop = Color(0x10FFFFFF),
            motif = ThreadCornerMotif.KATANA_SLASH
        )
        // Paid 250 ZC
        "tf_sakura_petal" -> ThreadFrameStyle(
            id = key,
            label = "Sakura Frame",
            borderColors = listOf(Color(0xFFF472B6), Color(0xFFFBCFE8), Color(0xFFDB2777)),
            borderWidth = 1.5.dp,
            cornerAccentColor = Color(0xFFF472B6),
            innerGlowTop = Color(0x14F472B6),
            motif = ThreadCornerMotif.SAKURA_PETALS
        )
        // Paid 500 ZC (Animated)
        "tf_void_monolith" -> ThreadFrameStyle(
            id = key,
            label = "Void Frame",
            borderColors = listOf(Color(0xFF818CF8), Color(0xFF312E81), Color(0xFF6366F1)),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFF818CF8),
            innerGlowTop = Color(0x186366F1),
            motif = ThreadCornerMotif.MONOLITH_CHEVRONS,
            animatedShimmer = true
        )
        // Paid 1,000 ZC (Animated)
        "tf_celestial_halo" -> ThreadFrameStyle(
            id = key,
            label = "Celestial Frame",
            borderColors = listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFFDE047)),
            borderWidth = 1.8.dp,
            cornerAccentColor = Color(0xFFFEF08A),
            innerGlowTop = Color(0x1AEAB308),
            motif = ThreadCornerMotif.STARLIGHT_CREST,
            animatedShimmer = true
        )
        // Progression & Official Frames
        "tf_crimson_sigil" -> ThreadFrameStyle(
            id = key,
            label = "Crimson Sigil",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFF881337), Color(0xFFF43F5E)),
            borderWidth = 1.4.dp,
            cornerAccentColor = Color(0xFFF43F5E),
            innerGlowTop = Color(0x14F43F5E),
            motif = ThreadCornerMotif.KATANA_SLASH
        )
        "tf_shonen_ink" -> ThreadFrameStyle(
            id = key,
            label = "Manga Ink",
            borderColors = listOf(Color(0xFFE4E4E7), Color(0xFF52525B), Color(0xFFE4E4E7)),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color.White,
            motif = ThreadCornerMotif.MANGA_SPEED_LINES
        )
        "tf_ember_crest" -> ThreadFrameStyle(
            id = key,
            label = "Ember Crest",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFFF59E0B), Color(0xFF9F1239)),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFFF59E0B),
            innerGlowTop = Color(0x18F43F5E),
            motif = ThreadCornerMotif.KATANA_SLASH,
            animatedShimmer = true
        )
        "tf_sovereign_gilt" -> ThreadFrameStyle(
            id = key,
            label = "Sovereign Gilt",
            borderColors = listOf(Color(0xFFFDE047), Color(0xFFB45309), Color(0xFFEAB308)),
            borderWidth = 1.7.dp,
            cornerAccentColor = Color(0xFFFDE047),
            innerGlowTop = Color(0x16EAB308),
            motif = ThreadCornerMotif.STARLIGHT_CREST,
            animatedShimmer = true
        )
        "tf_trusted_seal" -> ThreadFrameStyle(
            id = key,
            label = "Verified Seal",
            borderColors = listOf(Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF0284C7)),
            borderWidth = 1.5.dp,
            cornerAccentColor = Color(0xFF38BDF8),
            innerGlowTop = Color(0x1438BDF8),
            motif = ThreadCornerMotif.MONOLITH_CHEVRONS
        )
        "tf_architect_obsidian" -> ThreadFrameStyle(
            id = key,
            label = "Architect Frame",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFFFDE047), Color(0xFFE11D48)),
            borderWidth = 1.9.dp,
            cornerAccentColor = Color(0xFFF43F5E),
            innerGlowTop = Color(0x1DF43F5E),
            motif = ThreadCornerMotif.STARLIGHT_CREST,
            animatedShimmer = true
        )
        else -> null
    }
}

private fun DrawScope.drawCornerMotif(motif: ThreadCornerMotif, accent: Color, alphaScale: Float = 1f) {
    val pad = 8.dp.toPx()
    val stroke = 1.4.dp.toPx()
    val col = accent.copy(alpha = (0.85f * alphaScale).coerceIn(0f, 1f))
    val softCol = accent.copy(alpha = (0.38f * alphaScale).coerceIn(0f, 1f))

    when (motif) {
        ThreadCornerMotif.MINIMAL_TICKS -> {
            val tick = 9.dp.toPx()
            drawLine(col, Offset(pad, pad), Offset(pad + tick, pad), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(pad, pad), Offset(pad, pad + tick), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - tick, size.height - pad), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - tick), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        ThreadCornerMotif.KATANA_SLASH -> {
            val s = 14.dp.toPx()
            drawLine(col, Offset(size.width - pad - s, pad), Offset(size.width - pad, pad + s * 0.45f), strokeWidth = stroke * 1.15f, cap = StrokeCap.Round)
            drawLine(softCol, Offset(size.width - pad - s * 0.7f, pad + s * 0.35f), Offset(size.width - pad, pad + s * 0.75f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(pad, size.height - pad - s * 0.45f), Offset(pad + s, size.height - pad), strokeWidth = stroke * 1.15f, cap = StrokeCap.Round)
        }
        ThreadCornerMotif.MANGA_SPEED_LINES -> {
            val len = 18.dp.toPx()
            for (i in 0..2) {
                val off = i * 5.dp.toPx()
                drawLine(
                    if (i == 0) col else softCol,
                    Offset(size.width - pad - len + off * 0.5f, pad + off),
                    Offset(size.width - pad, pad + off * 0.5f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
            val tick = 10.dp.toPx()
            drawLine(col, Offset(pad, size.height - pad), Offset(pad + tick, size.height - pad), strokeWidth = stroke)
            drawLine(col, Offset(pad, size.height - pad), Offset(pad, size.height - pad - tick), strokeWidth = stroke)
        }
        ThreadCornerMotif.SAKURA_PETALS -> {
            fun drawPetal(cx: Float, cy: Float, r: Float, color: Color) {
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    quadraticTo(cx + r * 0.9f, cy - r * 0.2f, cx, cy + r)
                    quadraticTo(cx - r * 0.9f, cy - r * 0.2f, cx, cy - r)
                    close()
                }
                drawPath(p, color = color)
            }
            drawPetal(size.width - 18.dp.toPx(), 14.dp.toPx(), 4.2.dp.toPx(), col)
            drawPetal(size.width - 28.dp.toPx(), 21.dp.toPx(), 3.2.dp.toPx(), softCol)
            drawPetal(16.dp.toPx(), size.height - 14.dp.toPx(), 3.6.dp.toPx(), softCol)
        }
        ThreadCornerMotif.MONOLITH_CHEVRONS -> {
            val len = 11.dp.toPx()
            val inset = 4.dp.toPx()
            drawLine(col, Offset(pad, pad), Offset(pad + len, pad), strokeWidth = stroke)
            drawLine(col, Offset(pad, pad), Offset(pad, pad + len), strokeWidth = stroke)
            drawLine(softCol, Offset(pad + inset, pad + inset), Offset(pad + len, pad + inset), strokeWidth = stroke * 0.85f)
            drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), strokeWidth = stroke)
            drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), strokeWidth = stroke)
        }
        ThreadCornerMotif.STARLIGHT_CREST -> {
            fun drawStar(cx: Float, cy: Float, r: Float, color: Color) {
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.28f, cy - r * 0.28f)
                    lineTo(cx + r, cy)
                    lineTo(cx + r * 0.28f, cy + r * 0.28f)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.28f, cy + r * 0.28f)
                    lineTo(cx - r, cy)
                    lineTo(cx - r * 0.28f, cy - r * 0.28f)
                    close()
                }
                drawPath(p, color = color)
            }
            drawStar(size.width - 16.dp.toPx(), 15.dp.toPx(), 5.5.dp.toPx(), col)
            drawStar(size.width - 27.dp.toPx(), 21.dp.toPx(), 3.dp.toPx(), softCol)
            drawStar(16.dp.toPx(), size.height - 15.dp.toPx(), 4.5.dp.toPx(), softCol)
        }
    }
}

/**
 * Lightweight, scroll-safe Thread Frame container for Hub posts and live previews.
 * Epic/Legendary/Transcendent frames get a subtle border glint & corner shimmer;
 * Common/Rare frames stay static for 120fps feed scrolling.
 */
@Composable
fun ThreadFrameContainer(
    decorationId: String?,
    baseBackground: Color = Color(0xFF0D0D11),
    shape: Shape = RoundedCornerShape(20.dp),
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val style = resolveThreadFrameStyle(decorationId)
    val frameMod = if (style != null) {
        val shimmerProgress = if (style.animatedShimmer) {
            val inf = rememberInfiniteTransition(label = "thread_glint_${style.id}")
            val p by inf.animateFloat(
                initialValue = -0.3f,
                targetValue = 1.3f,
                animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
                label = "glint"
            )
            p
        } else null

        val cornerAlpha = if (style.animatedShimmer) {
            0.72f + 0.28f * kotlin.math.sin((shimmerProgress ?: 0f) * Math.PI).toFloat().coerceIn(0f, 1f)
        } else 1f

        val activeBorderBrush = if (shimmerProgress != null) {
            val c0 = style.borderColors.first()
            val c1 = style.borderColors.last()
            Brush.linearGradient(
                colors = listOf(c0, Color.White.copy(alpha = 0.85f), c1),
                start = Offset(shimmerProgress * 600f - 180f, 0f),
                end = Offset(shimmerProgress * 600f + 180f, 320f)
            )
        } else {
            style.borderBrush
        }

        modifier
            .clip(shape)
            .background(baseBackground)
            .border(style.borderWidth, activeBorderBrush, shape)
            .drawWithCache {
                val accent = style.cornerAccentColor
                val topGlow = style.innerGlowTop
                val motif = style.motif
                onDrawWithContent {
                    if (topGlow != null) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topGlow, Color.Transparent),
                                startY = 0f,
                                endY = size.height * 0.34f
                            )
                        )
                    }
                    drawContent()
                    if (accent != null) {
                        drawCornerMotif(motif, accent, cornerAlpha)
                    }
                }
            }
    } else {
        modifier
            .clip(shape)
            .background(baseBackground)
    }

    Box(modifier = frameMod, content = content)
}

fun resolveProfileFrameBorder(profileFrameId: String?): Brush? = when (profileFrameId?.lowercase()) {
    "pf_stealth_slate" -> Brush.linearGradient(listOf(Color(0xFF52525B), Color(0xFF27272A)))
    "pf_crimson_line" -> Brush.linearGradient(listOf(Color(0xFFF43F5E), Color(0xFF9F1239)))
    "pf_imperial_gold", "pf_royal_crest" -> Brush.linearGradient(listOf(Color(0xFFFDE047), Color(0xFFB45309)))
    else -> null
}

fun resolveAvatarRingColor(avatarFrameId: String?): Color? = when (avatarFrameId?.lowercase()) {
    "af_silver_ring" -> Color(0xFFCBD5E1)
    "af_crimson_halo", "af_obsidian_ring" -> Color(0xFFF43F5E)
    else -> null
}

fun resolveProfileBgTint(profileBgId: String?): Color? = when (profileBgId?.lowercase()) {
    "pb_oled_carbon" -> Color(0xFF0A0A0D)
    "pb_crimson_mist", "pb_midnight_ink" -> Color(0xFF14090D)
    else -> null
}
