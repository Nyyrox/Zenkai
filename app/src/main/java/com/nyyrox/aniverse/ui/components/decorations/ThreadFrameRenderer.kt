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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nyyrox.aniverse.data.repository.ThreadThemeManifestRepository
import kotlin.math.cos
import kotlin.math.sin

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
    val key = decorationId?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "none" && it != "null" }
        ?: return null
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
        // R2-Backed Scenic Thread Themes
        "blood-moon" -> ThreadFrameStyle(
            id = key,
            label = "Blood Moon",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFF7F1D1D), Color(0xFFFB7185)),
            borderWidth = 1.8.dp,
            cornerAccentColor = Color(0xFFFB7185),
            secondaryAccentColor = Color(0xFF9F1239),
            innerGlowTop = Color(0x1EF43F5E),
            motif = ThreadCornerMotif.SAKURA_BRANCH,
            animatedShimmer = true
        )
        "winter-frost" -> ThreadFrameStyle(
            id = key,
            label = "Winter Frost",
            borderColors = listOf(Color(0xFFBAE6FD), Color(0xFF1E3A8A), Color(0xFF7DD3FC)),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFFBAE6FD),
            secondaryAccentColor = Color(0xFF38BDF8),
            innerGlowTop = Color(0x1638BDF8),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT
        )
        "crimson-christmas" -> ThreadFrameStyle(
            id = key,
            label = "Crimson Christmas",
            borderColors = listOf(Color(0xFFEF4444), Color(0xFF991B1B), Color(0xFFFCA5A5)),
            borderWidth = 1.6.dp,
            cornerAccentColor = Color(0xFFFCA5A5),
            secondaryAccentColor = Color(0xFFDC2626),
            innerGlowTop = Color(0x18EF4444),
            motif = ThreadCornerMotif.OBSIDIAN_BRACKETS
        )
        "sakura-moon" -> ThreadFrameStyle(
            id = key,
            label = "Sakura Moon",
            borderColors = listOf(Color(0xFFF9A8D4), Color(0xFF831843), Color(0xFFF472B6)),
            borderWidth = 1.7.dp,
            cornerAccentColor = Color(0xFFFBCFE8),
            secondaryAccentColor = Color(0xFFEC4899),
            innerGlowTop = Color(0x1AF472B6),
            motif = ThreadCornerMotif.SAKURA_BRANCH,
            animatedShimmer = true
        )
        "celestial-astra" -> ThreadFrameStyle(
            id = key,
            label = "Celestial Astra",
            borderColors = listOf(Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFFCBD5E1)),
            borderWidth = 1.8.dp,
            cornerAccentColor = Color(0xFFF8FAFC),
            secondaryAccentColor = Color(0xFF94A3B8),
            innerGlowTop = Color(0x18E2E8F0),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT,
            animatedShimmer = true
        )
        "golden-dragon" -> ThreadFrameStyle(
            id = key,
            label = "Golden Dragon",
            borderColors = listOf(Color(0xFFFDE047), Color(0xFF92400E), Color(0xFFFBBF24)),
            borderWidth = 1.9.dp,
            cornerAccentColor = Color(0xFFFEF08A),
            secondaryAccentColor = Color(0xFFD97706),
            innerGlowTop = Color(0x1EEAB308),
            motif = ThreadCornerMotif.VOID_MONOLITH_RUNES,
            doubleFrame = true,
            animatedShimmer = true
        )
        "zenkai-cyber" -> ThreadFrameStyle(
            id = key,
            label = "Zenkai Cyber",
            borderColors = listOf(Color(0xFFF43F5E), Color(0xFF27272A), Color(0xFFFB7185)),
            borderWidth = 1.7.dp,
            cornerAccentColor = Color(0xFFF43F5E),
            secondaryAccentColor = Color(0xFFE4E4E7),
            innerGlowTop = Color(0x18F43F5E),
            motif = ThreadCornerMotif.KATANA_SLASHES,
            animatedShimmer = true
        )
        "royal-sovereign" -> ThreadFrameStyle(
            id = key,
            label = "Royal Sovereign",
            borderColors = listOf(Color(0xFFFDE047), Color(0xFF9F1239), Color(0xFFFBBF24)),
            borderWidth = 2.0.dp,
            cornerAccentColor = Color(0xFFFEF08A),
            secondaryAccentColor = Color(0xFFE11D48),
            innerGlowTop = Color(0x22E11D48),
            motif = ThreadCornerMotif.CELESTIAL_ORBIT,
            doubleFrame = true,
            animatedShimmer = true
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

private fun DrawScope.drawCornerMotif(
    motif: ThreadCornerMotif,
    accent: Color,
    secondary: Color,
    alphaScale: Float = 1f
) {
    val col = accent.copy(alpha = (0.90f * alphaScale).coerceIn(0f, 1f))
    val softCol = secondary.copy(alpha = (0.50f * alphaScale).coerceIn(0f, 1f))
    val stroke = 1.4.dp.toPx()

    when (motif) {
        ThreadCornerMotif.OBSIDIAN_BRACKETS -> {
            val pad = 7.dp.toPx()
            val len = 12.dp.toPx()
            // Top-left & bottom-right machined brackets
            drawLine(col, Offset(pad, pad), Offset(pad + len, pad), strokeWidth = stroke, cap = StrokeCap.Square)
            drawLine(col, Offset(pad, pad), Offset(pad, pad + len), strokeWidth = stroke, cap = StrokeCap.Square)
            drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), strokeWidth = stroke, cap = StrokeCap.Square)
            drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), strokeWidth = stroke, cap = StrokeCap.Square)
        }

        ThreadCornerMotif.KATANA_SLASHES -> {
            val w = size.width
            val h = size.height
            // Triple tapered katana slashes in top-right corner
            for (i in 0..2) {
                val offset = i * 6.dp.toPx()
                val slashLen = (24 - i * 5).dp.toPx()
                drawLine(
                    color = if (i == 0) col else softCol,
                    start = Offset(w - 10.dp.toPx() - slashLen, 8.dp.toPx() + offset * 0.4f),
                    end = Offset(w - 8.dp.toPx(), 16.dp.toPx() + offset),
                    strokeWidth = (2.0f - i * 0.4f).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // Counter slash bottom-left
            drawLine(
                color = col,
                start = Offset(8.dp.toPx(), h - 16.dp.toPx()),
                end = Offset(28.dp.toPx(), h - 8.dp.toPx()),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        ThreadCornerMotif.MANGA_PANELS -> {
            val w = size.width
            val h = size.height
            // Manga speed-lines in top-right
            for (i in 0..4) {
                val dy = i * 4.5.dp.toPx()
                val dx = (28 - i * 4).dp.toPx()
                drawLine(
                    color = if (i % 2 == 0) col else softCol,
                    start = Offset(w - 8.dp.toPx() - dx, 7.dp.toPx() + dy),
                    end = Offset(w - 6.dp.toPx(), 7.dp.toPx() + dy * 0.6f),
                    strokeWidth = 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // Panel notch bottom-left
            val pad = 7.dp.toPx()
            drawLine(col, Offset(pad, h - pad), Offset(pad + 18.dp.toPx(), h - pad), strokeWidth = 1.6.dp.toPx())
            drawLine(col, Offset(pad, h - pad), Offset(pad, h - pad - 12.dp.toPx()), strokeWidth = 1.6.dp.toPx())
        }

        ThreadCornerMotif.SAKURA_BRANCH -> {
            val w = size.width
            val h = size.height
            // Curved dark-rose branch in top-right
            val branch = Path().apply {
                moveTo(w - 64.dp.toPx(), 6.dp.toPx())
                quadraticTo(w - 34.dp.toPx(), 16.dp.toPx(), w - 10.dp.toPx(), 26.dp.toPx())
            }
            drawPath(branch, color = softCol, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))

            fun drawBlossom(cx: Float, cy: Float, petalR: Float, c: Color) {
                for (i in 0 until 5) {
                    val angle = (i * 72.0 - 90.0) * Math.PI / 180.0
                    val px = cx + (cos(angle) * petalR).toFloat()
                    val py = cy + (sin(angle) * petalR).toFloat()
                    drawCircle(color = c, radius = petalR * 0.58f, center = Offset(px, py))
                }
                drawCircle(color = Color.White.copy(alpha = 0.85f * alphaScale), radius = petalR * 0.28f, center = Offset(cx, cy))
            }

            drawBlossom(w - 22.dp.toPx(), 18.dp.toPx(), 4.2.dp.toPx(), col)
            drawBlossom(w - 44.dp.toPx(), 12.dp.toPx(), 3.2.dp.toPx(), softCol)
            drawBlossom(18.dp.toPx(), h - 14.dp.toPx(), 3.5.dp.toPx(), softCol)
        }

        ThreadCornerMotif.VOID_MONOLITH_RUNES -> {
            val w = size.width
            val h = size.height
            val pad = 9.dp.toPx()
            // Arcane monolith corner diamonds + geometric circuit lines in top-right & bottom-left
            val s = 6.dp.toPx()
            fun drawDiamond(cx: Float, cy: Float, r: Float, fill: Color) {
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r, cy)
                    close()
                }
                drawPath(p, color = fill, style = Stroke(width = 1.2.dp.toPx()))
            }
            drawDiamond(w - 18.dp.toPx(), 16.dp.toPx(), s, col)
            drawDiamond(w - 18.dp.toPx(), 16.dp.toPx(), s * 0.45f, softCol)
            drawLine(softCol, Offset(w - 46.dp.toPx(), 16.dp.toPx()), Offset(w - 25.dp.toPx(), 16.dp.toPx()), strokeWidth = 1.1.dp.toPx())
            drawDiamond(18.dp.toPx(), h - 16.dp.toPx(), s * 0.85f, softCol)
            drawLine(col, Offset(pad, h - pad), Offset(pad + 14.dp.toPx(), h - pad), strokeWidth = 1.4.dp.toPx())
        }

        ThreadCornerMotif.CELESTIAL_ORBIT -> {
            val w = size.width
            val h = size.height
            // Celestial orbital arc + crescent & starlight in top-right
            drawArc(
                color = softCol,
                startAngle = 150f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(w - 58.dp.toPx(), -14.dp.toPx()),
                size = Size(72.dp.toPx(), 52.dp.toPx()),
                style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
            )
            // Crescent moon
            val mx = w - 20.dp.toPx()
            val my = 16.dp.toPx()
            drawCircle(color = col, radius = 5.5.dp.toPx(), center = Offset(mx, my))
            drawCircle(color = Color(0xFF0D0D11), radius = 4.4.dp.toPx(), center = Offset(mx + 2.2.dp.toPx(), my - 1.4.dp.toPx()))
            // Companion glint dot
            drawCircle(color = col, radius = 1.8.dp.toPx(), center = Offset(w - 36.dp.toPx(), 14.dp.toPx()))
            drawCircle(color = softCol, radius = 2.dp.toPx(), center = Offset(18.dp.toPx(), h - 14.dp.toPx()))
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
    showImageLayers: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        ThreadThemeManifestRepository.ensureLoaded(context)
    }
    val themeEntry = if (showImageLayers) ThreadThemeManifestRepository.get(decorationId) else null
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
            0.72f + 0.28f * sin((shimmerProgress ?: 0f) * Math.PI).toFloat().coerceIn(0f, 1f)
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
                val secondary = style.secondaryAccentColor ?: accent ?: Color.White
                val topGlow = style.innerGlowTop
                val motif = style.motif
                val isDouble = style.doubleFrame
                val inset = 4.5.dp.toPx()
                val innerRadius = 15.5.dp.toPx()
                onDrawWithContent {
                    if (topGlow != null) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topGlow, Color.Transparent),
                                startY = 0f,
                                endY = size.height * 0.36f
                            )
                        )
                    }
                    drawContent()
                    if (isDouble && size.width > inset * 4 && size.height > inset * 4) {
                        drawRoundRect(
                            color = secondary.copy(alpha = 0.32f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2f, size.height - inset * 2f),
                            cornerRadius = CornerRadius(innerRadius, innerRadius),
                            style = Stroke(width = 0.75.dp.toPx())
                        )
                    }
                    if (accent != null) {
                        drawCornerMotif(motif, accent, secondary, cornerAlpha)
                    }
                }
            }
    } else {
        modifier
            .clip(shape)
            .background(baseBackground)
    }

    Box(modifier = frameMod) {
        if (themeEntry != null) {
            StretchableThemeLayer(
                remoteUrl = themeEntry.resolveUrl(themeEntry.background),
                fallbackAssetUrl = themeEntry.resolveLocalFallbackAsset(themeEntry.background),
                alpha = 0.72f,
                modifier = Modifier.matchParentSize()
            )
            // Readability scrim over scenic artwork so white/gray text stays crisp
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x8A08080D),
                                Color(0x9E08080D),
                                Color(0xAD08080D)
                            )
                        )
                    )
            )
            StretchableThemeLayer(
                remoteUrl = themeEntry.resolveUrl(themeEntry.overlay),
                fallbackAssetUrl = themeEntry.resolveLocalFallbackAsset(themeEntry.overlay),
                alpha = 0.92f,
                modifier = Modifier.matchParentSize()
            )
            StretchableThemeLayer(
                remoteUrl = themeEntry.resolveUrl(themeEntry.animation),
                fallbackAssetUrl = themeEntry.resolveLocalFallbackAsset(themeEntry.animation),
                alpha = 0.85f,
                modifier = Modifier.matchParentSize()
            )
        }
        content()
    }
}

@Composable
private fun StretchableThemeLayer(
    remoteUrl: String?,
    fallbackAssetUrl: String?,
    alpha: Float,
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
            contentScale = ContentScale.FillBounds,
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
