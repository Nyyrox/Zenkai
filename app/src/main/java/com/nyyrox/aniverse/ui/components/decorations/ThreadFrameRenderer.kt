package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class ThreadFrameStyle(
    val id: String,
    val label: String,
    val borderBrush: Brush,
    val borderWidth: Dp = 1.25.dp,
    val cornerAccentColor: Color? = null,
    val innerGlowTop: Color? = null
)

fun resolveThreadFrameStyle(decorationId: String?): ThreadFrameStyle? {
    val key = decorationId?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "none" && it != "null" }
        ?: return null
    return when (key) {
        "tf_obsidian_edge" -> ThreadFrameStyle(
            id = key,
            label = "Obsidian Edge",
            borderBrush = Brush.linearGradient(listOf(Color(0xFF52525B), Color(0xFFA1A1AA), Color(0xFF3F3F46))),
            borderWidth = 1.2.dp
        )
        "tf_crimson_sigil" -> ThreadFrameStyle(
            id = key,
            label = "Crimson Sigil",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFF43F5E), Color(0xFF881337), Color(0xFFF43F5E))),
            borderWidth = 1.4.dp,
            cornerAccentColor = Color(0xFFF43F5E)
        )
        "tf_shonen_ink" -> ThreadFrameStyle(
            id = key,
            label = "Manga Ink",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFE4E4E7), Color(0xFF71717A), Color(0xFFE4E4E7))),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFFFFFFFF)
        )
        "tf_ember_crest" -> ThreadFrameStyle(
            id = key,
            label = "Ember Crest",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFF43F5E), Color(0xFFF59E0B), Color(0xFF9F1239))),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFFF59E0B),
            innerGlowTop = Color(0x18F43F5E)
        )
        "tf_sovereign_gilt" -> ThreadFrameStyle(
            id = key,
            label = "Sovereign Gilt",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFFDE047), Color(0xFFB45309), Color(0xFFEAB308))),
            borderWidth = 1.7.dp,
            cornerAccentColor = Color(0xFFFDE047),
            innerGlowTop = Color(0x16EAB308)
        )
        "tf_trusted_seal" -> ThreadFrameStyle(
            id = key,
            label = "Verified Seal",
            borderBrush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF0284C7))),
            borderWidth = 1.5.dp,
            cornerAccentColor = Color(0xFF38BDF8),
            innerGlowTop = Color(0x1438BDF8)
        )
        "tf_architect_obsidian" -> ThreadFrameStyle(
            id = key,
            label = "Architect Frame",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFF43F5E), Color(0xFFFDE047), Color(0xFFE11D48))),
            borderWidth = 1.9.dp,
            cornerAccentColor = Color(0xFFF43F5E),
            innerGlowTop = Color(0x1DF43F5E)
        )
        "tf_silver_edge" -> ThreadFrameStyle(
            id = key,
            label = "Silver Edge",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFE4E4E7), Color(0xFF71717A), Color(0xFFD4D4D8))),
            borderWidth = 1.4.dp,
            cornerAccentColor = Color(0xFFE4E4E7)
        )
        "tf_sakura_petal" -> ThreadFrameStyle(
            id = key,
            label = "Sakura Frame",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFF472B6), Color(0xFFFBCFE8), Color(0xFFDB2777))),
            borderWidth = 1.5.dp,
            cornerAccentColor = Color(0xFFF472B6),
            innerGlowTop = Color(0x14F472B6)
        )
        "tf_void_monolith" -> ThreadFrameStyle(
            id = key,
            label = "Void Frame",
            borderBrush = Brush.linearGradient(listOf(Color(0xFF818CF8), Color(0xFF312E81), Color(0xFF6366F1))),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFF818CF8),
            innerGlowTop = Color(0x186366F1)
        )
        "tf_celestial_halo" -> ThreadFrameStyle(
            id = key,
            label = "Celestial Frame",
            borderBrush = Brush.linearGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFFDE047))),
            borderWidth = 1.8.dp,
            cornerAccentColor = Color(0xFFFEF08A),
            innerGlowTop = Color(0x1AEAB308)
        )
        else -> null // Graceful fallback for missing/deleted cosmetics
    }
}

/**
 * Lightweight, scroll-safe Thread Frame container for Hub posts and live previews.
 * Falls back cleanly to standard OledCard when decorationId is null/unavailable.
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
        modifier
            .clip(shape)
            .background(baseBackground)
            .border(style.borderWidth, style.borderBrush, shape)
            .drawWithCache {
                val accent = style.cornerAccentColor
                val topGlow = style.innerGlowTop
                val tick = 10.dp.toPx()
                val pad = 7.dp.toPx()
                val stroke = 1.6.dp.toPx()
                onDrawWithContent {
                    if (topGlow != null) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topGlow, Color.Transparent),
                                startY = 0f,
                                endY = size.height * 0.35f
                            )
                        )
                    }
                    drawContent()
                    if (accent != null) {
                        // Subtle corner ticks for premium collectible feel without heavy overdraw
                        drawLine(accent, Offset(pad, pad), Offset(pad + tick, pad), strokeWidth = stroke)
                        drawLine(accent, Offset(pad, pad), Offset(pad, pad + tick), strokeWidth = stroke)
                        drawLine(accent, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - tick, size.height - pad), strokeWidth = stroke)
                        drawLine(accent, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - tick), strokeWidth = stroke)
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
