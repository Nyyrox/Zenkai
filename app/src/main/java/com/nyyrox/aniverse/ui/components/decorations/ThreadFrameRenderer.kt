package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nyyrox.aniverse.data.repository.ThreadThemeManifestRepository

enum class ThreadCornerMotif {
    OBSIDIAN_BRACKETS,
    KATANA_SLASHES,
    SAKURA_BRANCH,
    VOID_MONOLITH_RUNES,
    CELESTIAL_ORBIT,
    MANGA_PANELS
}

data class ThreadFrameStyle(
    val id: String,
    val label: String,
    val borderColors: List<Color>,
    val borderWidth: Dp = 1.4.dp,
    val cornerAccentColor: Color? = null,
    val secondaryAccentColor: Color? = null,
    val innerGlowTop: Color? = null,
    val motif: ThreadCornerMotif = ThreadCornerMotif.OBSIDIAN_BRACKETS,
    val doubleFrame: Boolean = false,
    val animatedShimmer: Boolean = false
) {
    val borderBrush: Brush get() = Brush.linearGradient(borderColors)
}

fun resolveThreadFrameStyle(decorationId: String?): ThreadFrameStyle? {
    val rawKey = decorationId?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "none" && it != "null" }
        ?: return null
    val key = when (rawKey) {
        "obsidian_edge", "obsidian-edge" -> "tf_obsidian_edge"
        "blood_moon", "blood-moon" -> "tf_blood_moon"
        "winter_frost", "winter-frost" -> "tf_winter_frost"
        "crimson_christmas", "crimson-christmas" -> "tf_crimson_christmas"
        "sakura_moon", "sakura-moon" -> "tf_sakura_moon"
        "royal_sovereign", "royal-sovereign" -> "tf_royal_sovereign"
        "zenkai_cyber", "zenkai-cyber" -> "tf_zenkai_cyber"
        "golden_dragon", "golden-dragon" -> "tf_golden_dragon"
        "celestial_astra", "celestial-astra" -> "tf_celestial_astra"
        else -> rawKey
    }
    return when (key) {
        // 1. Free / Starter: Machined steel double hairline + corner brackets
        "tf_obsidian_edge" -> ThreadFrameStyle(
            id = key,
            label = "Obsidian Edge",
            borderColors = listOf(Color(0xFF52525B), Color(0xFF27272A), Color(0xFF71717A)),
            borderWidth = 1.3.dp,
            cornerAccentColor = Color(0xFFA1A1AA),
            secondaryAccentColor = Color(0xFF3F3F46),
            motif = ThreadCornerMotif.OBSIDIAN_BRACKETS,
            doubleFrame = true
        )
        // 2. Paid 100 ZC: Brushed chrome + katana triple slash + metallic top sheen
        "tf_silver_edge" -> ThreadFrameStyle(
            id = key,
            label = "Silver Edge",
            borderColors = listOf(Color(0xFFF4F4F5), Color(0xFF71717A), Color(0xFFE4E4E7)),
            borderWidth = 1.5.dp,
            cornerAccentColor = Color(0xFFF4F4F5),
            secondaryAccentColor = Color(0xFF94A3B8),
            innerGlowTop = Color(0x16FFFFFF),
            motif = ThreadCornerMotif.KATANA_SLASHES
        )
        // 3. Paid 250 ZC: Sakura branch & 5-petal cherry blossoms + rose-noir top wash
        "tf_sakura_petal" -> ThreadFrameStyle(
            id = key,
            label = "Sakura Frame",
            borderColors = listOf(Color(0xFFF472B6), Color(0xFFFBCFE8), Color(0xFFDB2777)),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFFF9A8D4),
            secondaryAccentColor = Color(0xFFEC4899),
            innerGlowTop = Color(0x1DF472B6),
            motif = ThreadCornerMotif.SAKURA_BRANCH
        )
        // 4. Paid 500 ZC (Animated): Void Monolith geometric arcane corners + border glint
        "tf_void_monolith" -> ThreadFrameStyle(
            id = key,
            label = "Void Frame",
            borderColors = listOf(Color(0xFF818CF8), Color(0xFF312E81), Color(0xFF6366F1)),
            borderWidth = 1.7.dp,
            cornerAccentColor = Color(0xFFA5B4FC),
            secondaryAccentColor = Color(0xFF4F46E5),
            innerGlowTop = Color(0x226366F1),
            motif = ThreadCornerMotif.VOID_MONOLITH_RUNES,
            doubleFrame = true,
            animatedShimmer = true
        )
        // 5. Paid 1,000 ZC (Animated): Celestial 24K gold double border + crescent & orbit + shimmer
        "tf_celestial_halo" -> ThreadFrameStyle(
            id = key,
            label = "Celestial Frame",
            borderColors = listOf(Color(0xFFFEF08A), Color(0xFFB45309), Color(0xFFFDE047)),
            borderWidth = 1.9.dp,
            cornerAccentColor = Color(0xFFFEF08A),
            secondaryAccentColor = Color(0xFFF59E0B),
            innerGlowTop = Color(0x22EAB308),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT,
            doubleFrame = true,
            animatedShimmer = true
        )
        // R2-Backed Scenic Thread Themes (restrained muted borders + crisp vector Canvas overlay)
        "blood-moon" -> ThreadFrameStyle(
            id = key,
            label = "Blood Moon",
            borderColors = listOf(Color(0x669F1239), Color(0x44450A0A), Color(0x66BE123C)),
            borderWidth = 1.1.dp,
            cornerAccentColor = Color(0x66FB7185),
            secondaryAccentColor = Color(0x449F1239),
            innerGlowTop = Color(0x10F43F5E),
            motif = ThreadCornerMotif.KATANA_SLASHES
        )
        "winter-frost" -> ThreadFrameStyle(
            id = key,
            label = "Winter Frost",
            borderColors = listOf(Color(0x557DD3FC), Color(0x441E3A8A), Color(0x55BAE6FD)),
            borderWidth = 1.05.dp,
            cornerAccentColor = Color(0x55BAE6FD),
            secondaryAccentColor = Color(0x3D38BDF8),
            innerGlowTop = Color(0x0E38BDF8),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT
        )
        "crimson-christmas" -> ThreadFrameStyle(
            id = key,
            label = "Crimson Christmas",
            borderColors = listOf(Color(0x59DC2626), Color(0x447F1D1D), Color(0x55D97706)),
            borderWidth = 1.05.dp,
            cornerAccentColor = Color(0x55FCA5A5),
            secondaryAccentColor = Color(0x44B91C1C),
            innerGlowTop = Color(0x10EF4444),
            motif = ThreadCornerMotif.OBSIDIAN_BRACKETS
        )
        "sakura-moon" -> ThreadFrameStyle(
            id = key,
            label = "Sakura Moon",
            borderColors = listOf(Color(0x55F472B6), Color(0x44831843), Color(0x55F9A8D4)),
            borderWidth = 1.05.dp,
            cornerAccentColor = Color(0x59FBCFE8),
            secondaryAccentColor = Color(0x44EC4899),
            innerGlowTop = Color(0x10F472B6),
            motif = ThreadCornerMotif.SAKURA_BRANCH
        )
        "celestial-astra" -> ThreadFrameStyle(
            id = key,
            label = "Celestial Astra",
            borderColors = listOf(Color(0x55CBD5E1), Color(0x441E293B), Color(0x5594A3B8)),
            borderWidth = 1.05.dp,
            cornerAccentColor = Color(0x55E2E8F0),
            secondaryAccentColor = Color(0x3D64748B),
            innerGlowTop = Color(0x0EE2E8F0),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT
        )
        "golden-dragon" -> ThreadFrameStyle(
            id = key,
            label = "Golden Dragon",
            borderColors = listOf(Color(0x59D97706), Color(0x44451A03), Color(0x55F59E0B)),
            borderWidth = 1.1.dp,
            cornerAccentColor = Color(0x59FDE047),
            secondaryAccentColor = Color(0x44B45309),
            innerGlowTop = Color(0x10EAB308),
            motif = ThreadCornerMotif.VOID_MONOLITH_RUNES
        )
        "zenkai-cyber" -> ThreadFrameStyle(
            id = key,
            label = "Zenkai Cyber",
            borderColors = listOf(Color(0x59E11D48), Color(0x4427272A), Color(0x559F1239)),
            borderWidth = 1.05.dp,
            cornerAccentColor = Color(0x59F43F5E),
            secondaryAccentColor = Color(0x44A1A1AA),
            innerGlowTop = Color(0x0EF43F5E),
            motif = ThreadCornerMotif.KATANA_SLASHES
        )
        "royal-sovereign" -> ThreadFrameStyle(
            id = key,
            label = "Royal Sovereign",
            borderColors = listOf(Color(0x59D97706), Color(0x44881337), Color(0x55B45309)),
            borderWidth = 1.15.dp,
            cornerAccentColor = Color(0x59FDE047),
            secondaryAccentColor = Color(0x44BE123C),
            innerGlowTop = Color(0x12E11D48),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT
        )
        "aurora-peaks" -> ThreadFrameStyle(
            id = key,
            label = "Aurora Peaks",
            borderColors = listOf(Color(0x553CF2B0), Color(0x44123A2C))
        )
        "lantern-night" -> ThreadFrameStyle(
            id = key,
            label = "Lantern Night",
            borderColors = listOf(Color(0x55FF8A3D), Color(0x44451A0A))
        )
        "firefly-grove" -> ThreadFrameStyle(
            id = key,
            label = "Firefly Grove",
            borderColors = listOf(Color(0x559BE070), Color(0x44143A22))
        )
        "deep-tide" -> ThreadFrameStyle(
            id = key,
            label = "Deep Tide",
            borderColors = listOf(Color(0x5538BDF8), Color(0x44083A52))
        )
        "storm-ridge" -> ThreadFrameStyle(
            id = key,
            label = "Storm Ridge",
            borderColors = listOf(Color(0x558FA2FF), Color(0x441E2440))
        )
        "violet-nebula" -> ThreadFrameStyle(
            id = key,
            label = "Violet Nebula",
            borderColors = listOf(Color(0x55A678FF), Color(0x44291250))
        )
        "sunset-torii" -> ThreadFrameStyle(
            id = key,
            label = "Sunset Torii",
            borderColors = listOf(Color(0x55FF9E7A), Color(0x445A2C5C))
        )
        "cloud-sea" -> ThreadFrameStyle(
            id = key,
            label = "Cloud Sea",
            borderColors = listOf(Color(0x558DB4D8), Color(0x4414305C))
        )
        "moon-meadow" -> ThreadFrameStyle(
            id = key,
            label = "Moon Meadow",
            borderColors = listOf(Color(0x55BFD4FF), Color(0x4410263A))
        )
        "first-light" -> ThreadFrameStyle(
            id = key,
            label = "First Light",
            borderColors = listOf(Color(0x55FFC9A0), Color(0x44403A5C))
        )
        "ember-camp" -> ThreadFrameStyle(
            id = key,
            label = "Ember Camp",
            borderColors = listOf(Color(0x55FF8A3D), Color(0x44451A0A))
        )
        "starfall-summit" -> ThreadFrameStyle(
            id = key,
            label = "Starfall Summit",
            borderColors = listOf(Color(0x558E7BE8), Color(0x441B1A3A))
        )
        // Progression / Official Frames
        "tf_crimson_sigil" -> ThreadFrameStyle(
            id = key,
            label = "Crimson Sigil",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFF881337), Color(0xFFF43F5E)),
            borderWidth = 1.5.dp,
            cornerAccentColor = Color(0xFFF43F5E),
            secondaryAccentColor = Color(0xFF9F1239),
            innerGlowTop = Color(0x1AF43F5E),
            motif = ThreadCornerMotif.KATANA_SLASHES
        )
        "tf_shonen_ink" -> ThreadFrameStyle(
            id = key,
            label = "Manga Ink",
            borderColors = listOf(Color(0xFFE4E4E7), Color(0xFF52525B), Color(0xFFE4E4E7)),
            borderWidth = 1.7.dp,
            cornerAccentColor = Color.White,
            secondaryAccentColor = Color(0xFF71717A),
            motif = ThreadCornerMotif.MANGA_PANELS,
            doubleFrame = true
        )
        "tf_ember_crest" -> ThreadFrameStyle(
            id = key,
            label = "Ember Crest",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFFF59E0B), Color(0xFF9F1239)),
            borderWidth = 1.7.dp,
            cornerAccentColor = Color(0xFFFBBF24),
            secondaryAccentColor = Color(0xFFF43F5E),
            innerGlowTop = Color(0x1EF43F5E),
            motif = ThreadCornerMotif.KATANA_SLASHES,
            animatedShimmer = true
        )
        "tf_sovereign_gilt" -> ThreadFrameStyle(
            id = key,
            label = "Sovereign Gilt",
            borderColors = listOf(Color(0xFFFDE047), Color(0xFFB45309), Color(0xFFEAB308)),
            borderWidth = 1.8.dp,
            cornerAccentColor = Color(0xFFFDE047),
            secondaryAccentColor = Color(0xFFD97706),
            innerGlowTop = Color(0x1AEAB308),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT,
            doubleFrame = true,
            animatedShimmer = true
        )
        "tf_trusted_seal" -> ThreadFrameStyle(
            id = key,
            label = "Verified Seal",
            borderColors = listOf(Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF0284C7)),
            borderWidth = 1.5.dp,
            cornerAccentColor = Color(0xFF7DD3FC),
            secondaryAccentColor = Color(0xFF0284C7),
            innerGlowTop = Color(0x1838BDF8),
            motif = ThreadCornerMotif.VOID_MONOLITH_RUNES
        )
        "tf_architect_obsidian" -> ThreadFrameStyle(
            id = key,
            label = "Architect Frame",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFFFDE047), Color(0xFFE11D48)),
            borderWidth = 2.0.dp,
            cornerAccentColor = Color(0xFFF43F5E),
            secondaryAccentColor = Color(0xFFFDE047),
            innerGlowTop = Color(0x22F43F5E),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT,
            doubleFrame = true,
            animatedShimmer = true
        )
        else -> null
    }
}

/** How each scenic theme fills the card. Art with a painted border stretches; scenery crops. */
private data class ThemeArt(
    val particles: ParticleKind,
    val scale: ContentScale = ContentScale.Crop,
    val alignment: Alignment = Alignment.CenterEnd
)

private fun themeArt(id: String): ThemeArt = when (id) {
    "blood-moon" -> ThemeArt(ParticleKind.EMBER, alignment = Alignment.TopEnd)
    "sakura-moon" -> ThemeArt(ParticleKind.PETAL, alignment = Alignment.TopEnd)
    "celestial-astra" -> ThemeArt(ParticleKind.STAR)
    "golden-dragon" -> ThemeArt(ParticleKind.GOLD)
    "winter-frost" -> ThemeArt(ParticleKind.SNOW, ContentScale.FillBounds)
    "crimson-christmas" -> ThemeArt(ParticleKind.LIGHTS, ContentScale.FillBounds)
    "zenkai-cyber" -> ThemeArt(ParticleKind.RAIN, ContentScale.FillBounds)
    "royal-sovereign" -> ThemeArt(ParticleKind.GOLD, ContentScale.FillBounds)
    "aurora-peaks" -> ThemeArt(ParticleKind.AURORA, alignment = Alignment.TopEnd)
    "lantern-night" -> ThemeArt(ParticleKind.LANTERN, alignment = Alignment.TopEnd)
    "firefly-grove" -> ThemeArt(ParticleKind.FIREFLY, alignment = Alignment.TopEnd)
    "deep-tide" -> ThemeArt(ParticleKind.BUBBLE, alignment = Alignment.TopEnd)
    "storm-ridge" -> ThemeArt(ParticleKind.STORM, alignment = Alignment.TopEnd)
    "violet-nebula" -> ThemeArt(ParticleKind.METEOR, alignment = Alignment.TopEnd)
    "sunset-torii" -> ThemeArt(ParticleKind.PETAL, alignment = Alignment.TopEnd)
    "cloud-sea" -> ThemeArt(ParticleKind.GOLD, alignment = Alignment.TopEnd)
    "moon-meadow" -> ThemeArt(ParticleKind.FIREFLY, alignment = Alignment.TopEnd)
    "first-light" -> ThemeArt(ParticleKind.GOLD, alignment = Alignment.TopEnd)
    "ember-camp" -> ThemeArt(ParticleKind.EMBER, alignment = Alignment.TopEnd)
    "starfall-summit" -> ThemeArt(ParticleKind.METEOR, alignment = Alignment.TopEnd)
    else -> ThemeArt(ParticleKind.STAR)
}

/**
 * Thread Frame container for Hub posts and live previews.
 * The frame is a single top-lit metal edge: no corner stickers. Animated tiers add
 * one slow glint that crosses the edge and then rests.
 */
@Composable
fun ThreadFrameContainer(
    decorationId: String?,
    baseBackground: Color = Color(0xFF0D0D11),
    shape: Shape = RoundedCornerShape(20.dp),
    showImageLayers: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        ThreadThemeManifestRepository.ensureLoaded(context)
    }
    val entry = ThreadThemeManifestRepository.get(decorationId)
    val themeEntry = if (showImageLayers) entry else null
    val style = resolveThreadFrameStyle(decorationId)

    val glint: State<Float>? = if (style?.animatedShimmer == true) {
        rememberInfiniteTransition(label = "frameGlint").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
            label = "glint"
        )
    } else null

    val base = modifier.clip(shape).background(baseBackground)
    val frameMod = if (style == null) base else base.drawWithCache {
        // Theme colors carry low alpha, so take the hue and set strength here.
        val metal = style.borderColors.first().copy(alpha = 1f)
        val highlight = lerp(metal, Color.White, 0.55f)
        val outline = shape.createOutline(size, layoutDirection, this)
        val edge = Brush.verticalGradient(
            0f to highlight.copy(alpha = 0.9f),
            0.3f to metal.copy(alpha = 0.55f),
            0.75f to metal.copy(alpha = 0.18f),
            1f to metal.copy(alpha = 0.45f)
        )
        // Half of a centred stroke is clipped away, so draw at twice the width.
        val stroke = Stroke(width = style.borderWidth.toPx().coerceAtMost(1.5.dp.toPx()) * 2f)
        val wash = Brush.radialGradient(
            listOf(metal.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(size.width, 0f),
            radius = size.width * 0.7f
        )

        onDrawWithContent {
            if (themeEntry == null) drawRect(wash)
            drawContent()
            drawOutline(outline, edge, style = stroke)
            glint?.let { state ->
                val t = state.value / 0.35f // sweep for 35% of the cycle, then rest
                if (t < 1f) {
                    val cx = size.width * (t * 1.6f - 0.3f)
                    val band = size.width * 0.18f
                    drawOutline(
                        outline,
                        Brush.linearGradient(
                            listOf(Color.Transparent, highlight, Color.Transparent),
                            start = Offset(cx - band, 0f),
                            end = Offset(cx + band, band * 0.6f)
                        ),
                        style = stroke
                    )
                }
            }
        }
    }

    Box(modifier = frameMod) {
        if (themeEntry != null) {
            val art = themeArt(themeEntry.id)
            listOf(themeEntry.background to 1f, themeEntry.overlay to 0.92f, themeEntry.animation to 0.85f)
                .forEachIndexed { index, (file, alpha) ->
                    StretchableThemeLayer(
                        remoteUrl = themeEntry.resolveUrl(file),
                        fallbackAssetUrl = themeEntry.resolveLocalFallbackAsset(file),
                        alpha = alpha,
                        contentScale = art.scale,
                        alignment = art.alignment,
                        modifier = Modifier.matchParentSize()
                    )
                    // Side scrim: dark behind the copy, clear where the artwork lives.
                    if (index == 0) Box(
                        Modifier.matchParentSize().background(
                            Brush.horizontalGradient(
                                0f to Color(0xE608080D),
                                0.5f to Color(0xB808080D),
                                1f to Color(0x2608080D)
                            )
                        )
                    )
                }
        }
        // Particles stay on for posts with media too; only the art layers are skipped there.
        if (entry != null) ThemeParticleField(themeArt(entry.id).particles, Modifier.matchParentSize())
        content()
    }
}

@Composable
private fun StretchableThemeLayer(
    remoteUrl: String?,
    fallbackAssetUrl: String?,
    alpha: Float,
    contentScale: ContentScale,
    alignment: Alignment,
    modifier: Modifier = Modifier
) {
    if (remoteUrl == null && fallbackAssetUrl == null) return
    val context = LocalContext.current
    var useFallback by remember(remoteUrl, fallbackAssetUrl) { mutableStateOf(remoteUrl == null) }
    val activeModel = if (useFallback) fallbackAssetUrl else remoteUrl
    if (activeModel != null) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(activeModel)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = contentScale,
            alignment = alignment,
            alpha = alpha,
            onError = {
                if (!useFallback && fallbackAssetUrl != null) {
                    useFallback = true
                }
            },
            modifier = modifier
        )
    }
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
