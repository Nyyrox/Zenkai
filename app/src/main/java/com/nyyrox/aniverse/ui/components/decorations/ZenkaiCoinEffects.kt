package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.*

/** Shop-only effects. `price` is for display; the server's effect_prices table is what gets charged. */
enum class CoinEffect(val price: Int, val title: String) {
    CANDY_JELLY(2000, "Candy Jelly"),
    DRAGON_HOARD(1500, "Dragon's Hoard"),
    FROST_THRONE(2500, "Frost Throne"),
    BLOOD_MOON(3500, "Blood Moon Ronin"),
    TIME_STOP(4500, "Time Stop"),
    COMIC_IMPACT(5000, "Manga Impact"),
    PHOENIX(6000, "Phoenix Rebirth"),
    UKIYO_WAVE(6500, "Ukiyo Great Wave"),
    BLACK_FLASH(7500, "Black Flash"),
    KINTSUGI(8000, "Obsidian Kintsugi"),
    GALAXY_CORE(9000, "Galaxy Core"),
    DIVINE_JUDGEMENT(12000, "Divine Judgement");

    val id get() = "te_coin_" + name.lowercase()

    companion object {
        fun find(id: String?) = values().find { it.id.equals(id, true) }
    }
}

@Composable
fun CoinText(
    fx: CoinEffect,
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val clock = rememberClock()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val glyphs = remember(layout) { layout?.let(::glyphsOf).orEmpty() }
    Text(
        text, style = style, maxLines = maxLines, overflow = overflow,
        onTextLayout = { layout = it },
        modifier = modifier.drawWithContent {
            layout?.let { coinFx(fx, it, glyphs, clock.longValue.takeIf { t -> t > 0 } ?: 1800L) }
        },
    )
}

private const val TAU = (2 * PI).toFloat()

/** Keyframes: (time 0..1 to value), eased between neighbours. */
private fun kf(p: Float, vararg k: Pair<Float, Float>): Float {
    val n = k.indexOfFirst { it.first >= p }
    if (n == 0) return k[0].second
    if (n < 0) return k.last().second
    val (t0, v0) = k[n - 1]
    val (t1, v1) = k[n]
    val x = (p - t0) / (t1 - t0)
    return v0 + (v1 - v0) * x * x * (3 - 2 * x)
}

private class Pose(val y: Float = 0f, val sx: Float = 1f, val sy: Float = 1f, val rot: Float = 0f)

private class Art(
    val fill: List<Long>,       // top to bottom inside each letter
    val depth: Long,            // 3D extrusion
    val rim: Long,              // letter outline
    val glow: Long,
)

private fun artOf(fx: CoinEffect) = when (fx) {
    CoinEffect.CANDY_JELLY -> Art(listOf(0xFFFFC1E3, 0xFFFF4FA7, 0xFFC2185B), 0xFF6A0F49, 0xFFFFE3F2, 0xFFFF4FA7)
    CoinEffect.DRAGON_HOARD -> Art(listOf(0xFFFFF8C4, 0xFFFFC83D, 0xFF9A5B00, 0xFFFFE082), 0xFF4E2A00, 0xFFFFF3C0, 0xFFFF9800)
    CoinEffect.FROST_THRONE -> Art(listOf(0xFFFFFFFF, 0xFF9BE7FF, 0xFF1976D2), 0xFF0A2A6B, 0xFFE1F8FF, 0xFF29B6F6)
    CoinEffect.BLOOD_MOON -> Art(listOf(0xFFB71C1C, 0xFF3A0008, 0xFF120003), 0xFF000000, 0xFFFF5252, 0xFFD50000)
    CoinEffect.TIME_STOP -> Art(listOf(0xFFF5F0E1, 0xFFC9A45C, 0xFF5D4723), 0xFF24190A, 0xFFFFE7B0, 0xFFB08D57)
    CoinEffect.COMIC_IMPACT -> Art(listOf(0xFFFFFF59, 0xFFFFD600, 0xFFFF6D00), 0xFF111111, 0xFFFFFFFF, 0xFFFF3D00)
    CoinEffect.PHOENIX -> Art(listOf(0xFFFFF59D, 0xFFFF8F00, 0xFFD50000), 0xFF4A0600, 0xFFFFE0B2, 0xFFFF3D00)
    CoinEffect.UKIYO_WAVE -> Art(listOf(0xFF64B5F6, 0xFF1565C0, 0xFF0D1B52), 0xFF050A24, 0xFFF5EBD3, 0xFF1E88E5)
    CoinEffect.BLACK_FLASH -> Art(listOf(0xFF2A0006, 0xFF000000), 0xFF7F0010, 0xFFFF1744, 0xFFFF1744)
    CoinEffect.KINTSUGI -> Art(listOf(0xFF4A4A55, 0xFF15151B, 0xFF050507), 0xFF000000, 0xFFD4AF37, 0xFFFFB300)
    CoinEffect.GALAXY_CORE -> Art(listOf(0xFF3D1A8F, 0xFF12063A, 0xFF2A0E5E), 0xFF08021C, 0xFFC7B8FF, 0xFF7C4DFF)
    CoinEffect.DIVINE_JUDGEMENT -> Art(listOf(0xFFFFFFFF, 0xFFFFF3C4, 0xFFFFC107), 0xFF8D6200, 0xFFFFFFFF, 0xFFFFD54F)
}

private fun DrawScope.coinFx(fx: CoinEffect, l: TextLayoutResult, glyphs: List<Rect>, t: Long) {
    val w = (0 until l.lineCount).maxOf { l.getLineRight(it) }
    val h = l.size.height.toFloat()
    val em = h / l.lineCount
    if (w <= 0f || em <= 0f) return
    val art = artOf(fx)
    fun p(ms: Int, lag: Float = 0f) = ((t % ms) / ms.toFloat() - lag + 10f) % 1f

    fun star(c: Offset, r: Float, color: Color) {
        if (r <= 0f) return
        val path = Path().apply {
            moveTo(c.x, c.y - r)
            quadraticBezierTo(c.x, c.y, c.x + r, c.y)
            quadraticBezierTo(c.x, c.y, c.x, c.y + r)
            quadraticBezierTo(c.x, c.y, c.x - r, c.y)
            quadraticBezierTo(c.x, c.y, c.x, c.y - r)
        }
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent), c, r), r, c)
        drawPath(path, color)
    }
    /** Tapered blade: thick in the middle, sharp ends. */
    fun blade(from: Offset, to: Offset, thick: Float, color: Color) {
        val m = (from + to) / 2f
        drawPath(Path().apply {
            moveTo(from.x, from.y); quadraticBezierTo(m.x, m.y - thick, to.x, to.y)
            quadraticBezierTo(m.x, m.y + thick, from.x, from.y)
        }, color)
    }

    // Painted with SrcAtop, so it only ever shows inside the letters.
    fun texture() {
        val atop = BlendMode.SrcAtop
        fun dot(c: Offset, r: Float, color: Color) = drawCircle(color, r, c, blendMode = atop)
        fun shine(ms: Int, color: Color = Color.White) {
            val x = -em * 2 + p(ms) * (w + em * 4)
            drawRect(Brush.linearGradient(listOf(Color.Transparent, color, Color.Transparent),
                Offset(x, 0f), Offset(x + em * 0.7f, em * 0.35f)),
                Offset(-em, -em), Size(w + em * 2, h + em * 2), blendMode = atop)
        }
        fun bands(color: Color, y0: Float, amp: Float, ms: Int) {
            val path = Path().apply {
                moveTo(-em, h + em)
                var x = -em
                while (x <= w + em) { lineTo(x, y0 + sin(x / em * 4f + p(ms) * TAU) * amp); x += em * 0.1f }
                lineTo(w + em, h + em); close()
            }
            drawPath(path, color, blendMode = atop)
        }
        fun cloud(x: Float, y: Float, r: Float, color: Color) =
            drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), Offset(x, y), r), r, Offset(x, y), blendMode = atop)
        when (fx) {
            CoinEffect.CANDY_JELLY -> {
                bands(Color(0x55FFFFFF), h * 0.68f, em * 0.05f, 1600)
                drawRect(Color(0x66FFFFFF), Offset(0f, h * 0.24f), Size(w, em * 0.12f), blendMode = atop)
                repeat(10) { dot(Offset(w * (it * 0.618f % 1f), h * (1 - p(2600, it * 0.1f))), em * 0.035f, Color(0xAAFFFFFF)) }
            }
            CoinEffect.DRAGON_HOARD -> {
                var row = 0
                var y = h * 0.2f
                while (y < h) {
                    var x = if (row % 2 == 0) 0f else em * 0.11f
                    while (x < w) {
                        drawArc(Color(0x887A4300), 0f, 180f, false, Offset(x, y), Size(em * 0.22f, em * 0.17f),
                            style = Stroke(em * 0.025f), blendMode = atop)
                        x += em * 0.22f
                    }
                    y += em * 0.13f; row++
                }
                shine(2400)
            }
            CoinEffect.FROST_THRONE -> {
                var x = 0f
                var i = 0
                while (x < w) {
                    drawPath(Path().apply {
                        moveTo(x, h * 0.2f); lineTo(x + em * 0.4f, h * 0.5f); lineTo(x + em * 0.05f, h * 0.85f); close()
                    }, Color.White.copy(alpha = 0.2f + 0.3f * sin(p(3000) * TAU + i).absoluteValue), blendMode = atop)
                    x += em * 0.33f; i++
                }
                shine(3200)
            }
            CoinEffect.BLOOD_MOON -> {
                val c = Offset(w * 0.5f, h * kf(p(6000), 0f to 1.3f, 0.4f to 0.45f, 0.8f to 0.45f, 1f to 1.3f))
                cloud(c.x, c.y, em * 1.3f, Color(0xFFFF6E40))
                dot(c, em * 0.38f, Color(0xFFFF8A65))
                bands(Color(0xCC120003), h * 0.66f, em * 0.07f, 2600)
            }
            CoinEffect.TIME_STOP -> {
                val turn = kf(p(4000), 0f to 0f, 0.55f to 1f, 1f to 1f)
                rotate(turn * 360f, Offset(w / 2, h / 2)) {
                    repeat(24) {
                        val d = Offset(cos(it * TAU / 24), sin(it * TAU / 24))
                        drawLine(Color(0x773E2C10), Offset(w / 2, h / 2), Offset(w / 2, h / 2) + d * w, em * 0.04f, blendMode = atop)
                    }
                }
                shine(4000)
            }
            CoinEffect.COMIC_IMPACT -> {
                var y = h * 0.35f
                var row = 0
                while (y < h) {
                    var x = if (row % 2 == 0) 0f else em * 0.06f
                    while (x < w) { dot(Offset(x, y), em * 0.045f * (y / h), Color(0x99D50000)); x += em * 0.12f }
                    y += em * 0.1f; row++
                }
                shine(1800)
            }
            CoinEffect.PHOENIX -> {
                repeat(2) { layer ->
                    var x = 0f
                    var i = 0
                    while (x < w + em) {
                        val top = h * (0.55f - 0.25f * sin(p(900 + layer * 400) * TAU + i * 1.7f) + layer * 0.15f)
                        drawPath(Path().apply {
                            moveTo(x - em * 0.25f, h); quadraticBezierTo(x - em * 0.2f, top + em * 0.2f, x + em * 0.08f, top)
                            quadraticBezierTo(x, top + em * 0.3f, x + em * 0.25f, h); close()
                        }, if (layer == 0) Color(0xCCFF6D00) else Color(0xDDFFEE58), blendMode = atop)
                        x += em * 0.3f; i++
                    }
                }
            }
            CoinEffect.UKIYO_WAVE -> repeat(3) { i ->
                val y = h * (0.45f + i * 0.14f)
                bands(Color(0xFFF5EBD3), y, em * 0.09f, 2400 - i * 400)
                bands(listOf(Color(0xFF1976D2), Color(0xFF0D47A1), Color(0xFF08134A))[i], y + em * 0.05f, em * 0.09f, 2400 - i * 400)
            }
            CoinEffect.BLACK_FLASH -> repeat(5) { i ->
                val x = w * p(700 + i * 130, i * 0.2f)
                blade(Offset(x - em * 0.4f, h), Offset(x + em * 0.4f, 0f), em * 0.12f, Color(0x99FF1744))
            }
            CoinEffect.KINTSUGI -> {
                var x = em * 0.2f
                var i = 0
                while (x < w) {
                    val crack = Path().apply {
                        moveTo(x, 0f); lineTo(x - em * 0.16f, h * 0.38f); lineTo(x + em * 0.1f, h * 0.55f); lineTo(x - em * 0.08f, h)
                        moveTo(x + em * 0.1f, h * 0.55f); lineTo(x + em * 0.36f, h * 0.68f)
                    }
                    drawPath(crack, Color(0xFFFFD54F), style = Stroke(em * (0.025f + 0.02f * sin(p(2400) * TAU - i).coerceAtLeast(0f))), blendMode = atop)
                    x += em * 0.62f; i++
                }
                shine(3000, Color(0xCCFFECB3))
            }
            CoinEffect.GALAXY_CORE -> {
                cloud(w * (0.3f + 0.2f * sin(p(7000) * TAU)), h * 0.5f, em, Color(0xDDFF4DA6))
                cloud(w * (0.7f + 0.2f * cos(p(9000) * TAU)), h * 0.4f, em, Color(0xDD18E0FF))
                repeat(40) {
                    val tw = sin(p(1800, it * 0.137f) * TAU).coerceAtLeast(0f)
                    dot(Offset((w * (it * 0.618f) + p(12000) * w) % w, h * (0.15f + 0.7f * (it * 0.381f % 1f))), em * (0.012f + 0.025f * tw), Color.White)
                }
            }
            CoinEffect.DIVINE_JUDGEMENT -> { shine(1600); shine(2700, Color(0xCCFFB300)) }
        }
    }

    fun pose(i: Int): Pose = when (fx) {
        CoinEffect.CANDY_JELLY -> p(2200, i * 0.07f).let {
            Pose(kf(it, 0f to 0f, 0.15f to -0.22f, 0.3f to 0f, 1f to 0f),
                kf(it, 0f to 1f, 0.15f to 0.9f, 0.32f to 1.18f, 0.44f to 0.95f, 0.55f to 1f),
                kf(it, 0f to 1f, 0.15f to 1.12f, 0.32f to 0.82f, 0.44f to 1.06f, 0.55f to 1f))
        }
        CoinEffect.COMIC_IMPACT -> p(3600, i * 0.045f).let {
            val s = kf(it, 0f to 1.7f, 0.08f to 0.85f, 0.14f to 1.1f, 0.2f to 1f, 1f to 1f)
            Pose(sx = s, sy = s, rot = kf(it, 0f to -18f, 0.1f to 5f, 0.2f to 0f))
        }
        CoinEffect.BLACK_FLASH -> p(2600).let {
            val s = kf(it, 0f to 1f, 0.06f to 1.22f, 0.12f to 0.94f, 0.2f to 1f)
            Pose(sx = s, sy = s, rot = kf(it, 0f to 0f, 0.06f to if (i % 2 == 0) -7f else 7f, 0.2f to 0f))
        }
        CoinEffect.TIME_STOP -> p(4000, i * 0.03f).let {
            Pose(rot = kf(it, 0f to 0f, 0.1f to -8f, 0.2f to 8f, 0.3f to -8f, 0.4f to 8f, 0.55f to 0f))
        }
        CoinEffect.BLOOD_MOON -> p(3000).let { Pose(kf(it, 0f to 0f, 0.1f to if (i % 2 == 0) -0.1f else 0.1f, 0.35f to 0f)) }
        CoinEffect.PHOENIX -> p(2800, i * 0.08f).let {
            val s = kf(it, 0f to 1f, 0.1f to 1.2f, 0.25f to 1f)
            Pose(kf(it, 0f to 0f, 0.1f to -0.14f, 0.25f to 0f), s, s)
        }
        CoinEffect.KINTSUGI -> Pose()
        else -> Pose(sin(p(2600, i * 0.08f) * TAU) * 0.06f)
    }

    // aura: drawn once on the whole text and never clipped, so there are no box edges
    val pulse = 0.55f + 0.25f * sin(p(2400) * TAU)
    drawText(l, color = Color(art.glow), shadow = Shadow(Color(art.glow).copy(alpha = pulse), Offset.Zero, em * 0.5f), drawStyle = Fill)

    fun letter(area: Rect) {
        for (d in 4 downTo 1) translate(d * em * 0.012f, d * em * 0.022f) {
            drawText(l, color = Color(art.depth), shadow = Shadow.None, drawStyle = Fill)
        }
        drawText(l, color = Color(art.rim), shadow = Shadow.None, drawStyle = Stroke(em * 0.085f, join = StrokeJoin.Round))
        drawIntoCanvas { it.saveLayer(area, Paint()) }
        drawText(l, brush = Brush.verticalGradient(art.fill.map { Color(it) }, em * 0.2f, h - em * 0.2f), shadow = Shadow.None, drawStyle = Fill)
        texture()
        drawIntoCanvas { it.restore() }
    }

    if (glyphs.isEmpty()) letter(Rect(-em, -em, w + em, h + em))
    else glyphs.forEachIndexed { i, g ->
        val m = pose(i)
        val area = Rect(g.left, -em, g.right, h + em)
        withTransform({
            translate(0f, m.y * em)
            rotate(m.rot, g.center)
            scale(m.sx, m.sy, Offset(g.center.x, l.firstBaseline))
            clipRect(area.left, area.top, area.right, area.bottom)
        }) { letter(area) }
    }

    // foreground accents, kept close to the name
    val base = l.firstBaseline
    fun twinkles(color: Long, count: Int = 6) = repeat(count) { i ->
        val k = p(1700, i / count.toFloat())
        star(Offset(w * ((i * 0.618f + 0.05f) % 1f), h * (0.12f + 0.75f * (i * 0.381f % 1f))),
            em * 0.24f * kf(k, 0f to 0f, 0.25f to 1f, 0.55f to 0f), Color(color))
    }
    when (fx) {
        CoinEffect.CANDY_JELLY -> twinkles(0xFFFFFFFF, 4)
        CoinEffect.DRAGON_HOARD -> twinkles(0xFFFFF59D, 8)
        CoinEffect.FROST_THRONE -> {
            glyphs.forEachIndexed { i, g ->
                val x = g.left + g.width * (if (i % 2 == 0) 0.35f else 0.65f)
                val len = em * (0.2f + (i % 3) * 0.09f)
                drawPath(Path().apply { moveTo(x - em * 0.06f, base); lineTo(x, base + len); lineTo(x + em * 0.06f, base); close() },
                    Brush.verticalGradient(listOf(Color(0xFFE1F8FF), Color(0x3329B6F6)), base, base + len))
            }
            twinkles(0xFFE1F5FE)
        }
        CoinEffect.BLOOD_MOON -> p(3000).let {
            if (it < 0.3f) blade(Offset(-em * 0.4f, h * 0.8f), Offset(-em * 0.4f + (w + em * 0.8f) * kf(it, 0f to 0f, 0.08f to 1f), h * 0.2f),
                em * 0.14f, Color.White.copy(alpha = kf(it, 0f to 1f, 0.1f to 1f, 0.3f to 0f)))
        }
        CoinEffect.TIME_STOP, CoinEffect.KINTSUGI -> twinkles(0xFFFFE7B0, 3)
        CoinEffect.COMIC_IMPACT, CoinEffect.BLACK_FLASH -> {
            val k = p(if (fx == CoinEffect.BLACK_FLASH) 2600 else 3600)
            val grow = kf(k, 0f to 0f, 0.1f to 1f, 0.3f to 0f)
            val color = if (fx == CoinEffect.BLACK_FLASH) Color(0xFFFF1744) else Color.White
            if (grow > 0f) repeat(10) { i ->
                val d = Offset(cos(i * TAU / 10), sin(i * TAU / 10))
                val from = Offset(w / 2 + d.x * w * 0.56f, h / 2 + d.y * h * 0.55f)
                blade(from, from + d * (em * (0.3f + (i % 3) * 0.15f) * grow), em * 0.08f * grow, color)
            }
        }
        CoinEffect.PHOENIX -> repeat(14) { i ->
            val k = p(1500, i / 14f)
            star(Offset(w * (i * 0.618f % 1f) + sin(k * TAU + i) * em * 0.15f, h * 0.7f - k * h),
                em * 0.11f * (1 - k), Color(0xFFFFAB40))
        }
        CoinEffect.UKIYO_WAVE -> twinkles(0xFFF5EBD3, 4)
        CoinEffect.GALAXY_CORE -> twinkles(0xFFD1C4FF, 7)
        CoinEffect.DIVINE_JUDGEMENT -> {
            val y = -em * 0.05f + sin(p(2400) * TAU) * em * 0.04f
            drawOval(Brush.horizontalGradient(listOf(Color(0xFFFFB300), Color.White, Color(0xFFFFB300)), w * 0.25f, w * 0.75f),
                Offset(w * 0.25f, y - em * 0.1f), Size(w * 0.5f, em * 0.22f), style = Stroke(em * 0.06f))
            twinkles(0xFFFFF8E1, 9)
        }
    }
}
