package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class LevelEffect(val a: Long, val b: Long) {
    KATANA(0xFFE2E8F0, 0xFFFF1744),
    SHOCKWAVE(0xFFFFE0B2, 0xFFFF6D00),
    CARD_FLIP(0xFF80DEEA, 0xFFFF80AB),
    SCANNER(0xFF64FFDA, 0xFF00B0FF),
    TIDE(0xFF40C4FF, 0xFF1A237E),
    METEOR_DROP(0xFFFFD180, 0xFFFF5252),
    SPIN_WAVE(0xFFCFD8DC, 0xFF69F0AE),
    DASH(0xFFFFFF8D, 0xFF00E5FF),
    REFLECTION(0xFFE8EAF6, 0xFF7986CB),
    CIRCUIT(0xFF18FFFF, 0xFF7C4DFF),
    REROLL(0xFFB9F6CA, 0xFFFFD740),
    SPOTLIGHT(0xFFFFFFFF, 0xFF9C27B0),
    SHARDS(0xFFF8BBD0, 0xFF536DFE),
    CONSTELLATION(0xFFFFFFFF, 0xFF82B1FF),
    SINGULARITY(0xFFFFCC80, 0xFF651FFF),
    SERAPH(0xFFFFFDE7, 0xFFFFD54F),
    DRAGON(0xFFE0F7FA, 0xFF00BFA5),
    RUNE_CIRCLE(0xFFEDE7F6, 0xFFE040FB),
    CROWN(0xFFFFF59D, 0xFFFFAB00),
    DOMAIN(0xFFFFFFFF, 0xFFD50000);

    val id: String get() = name.lowercase()

    companion object {
        fun find(id: String?): LevelEffect? {
            if (id.isNullOrBlank()) return null
            val clean = id.removePrefix("te_").lowercase()
            return values().firstOrNull { it.id == clean }
        }
    }
}

@Composable
fun LevelEffectText(
    fx: LevelEffect,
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
        text = text,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = { layout = it },
        modifier = modifier.drawWithContent {
            layout?.let { drawLevelEffect(fx, it, glyphs, clock.longValue.takeIf { t -> t > 0 } ?: 1800L) }
        }
    )
}

private const val TAU = (2 * PI).toFloat()
private fun fr(x: Float) = ((x % 1f) + 1f) % 1f
private fun p(t: Long, ms: Int, lag: Float = 0f) = fr((t % ms) / ms.toFloat() - lag)

private fun DrawScope.drawLevelEffect(fx: LevelEffect, l: TextLayoutResult, glyphs: List<Rect>, t: Long) {
    val w = (0 until l.lineCount).maxOf { l.getLineRight(it) }
    val h = l.size.height.toFloat()
    val em = h / l.lineCount
    if (w <= 0f || em <= 0f) return
    val mx = w / 2f
    val my = h / 2f
    val cA = Color(fx.a)
    val cB = Color(fx.b)
    val brush = Brush.horizontalGradient(listOf(cA, cB, cA), 0f, w)

    fun full() {
        drawText(l, brush = brush, shadow = Shadow(cB.copy(alpha = 0.55f), Offset.Zero, em * 0.35f))
    }

    fun drawLetters(pose: (Int, Float) -> Triple<Float, Float, Float>) {
        if (glyphs.isEmpty()) { full(); return }
        glyphs.forEachIndexed { i, g ->
            val cx = g.left + g.width / 2f
            val (yOff, sx, rot) = pose(i, cx)
            withTransform({
                translate(0f, yOff * em)
                rotate(rot, Offset(cx, my))
                scale(sx, 1f, Offset(cx, my))
                clipRect(g.left, -em, g.right, h + em)
            }) { full() }
        }
    }

    when (fx) {
        LevelEffect.KATANA -> {
            val q = p(t, 3000)
            val cut = if (q > 0.8f) sin((q - 0.8f) * 5f * PI.toFloat()) else 0f
            for (s in floatArrayOf(1f, -1f)) {
                val clip = Path().apply {
                    moveTo(-em, if (s > 0) -em else h + em)
                    lineTo(w + em, if (s > 0) -em else h + em)
                    lineTo(w + em, h * 0.3f)
                    lineTo(-em, h * 0.7f)
                    close()
                }
                withTransform({ translate(s * cut * em * 0.25f, -s * cut * em * 0.06f) }) {
                    clipPath(clip) { full() }
                }
            }
            if (q in 0.76f..0.86f) {
                drawLine(cB, Offset(-em, h * 0.72f), Offset(w + em, h * 0.28f), em * 0.07f, StrokeCap.Round)
            }
        }
        LevelEffect.SHOCKWAVE -> {
            repeat(3) { i ->
                val q = p(t, 1800, i / 3f)
                val rx = w * (0.2f + q * 0.6f)
                val ry = h * (0.2f + q)
                drawOval(cB.copy(alpha = 1f - q), Offset(mx - rx, my - ry), Size(rx * 2f, ry * 2f), style = Stroke(em * 0.06f * (1f - q)))
            }
            full()
        }
        LevelEffect.CARD_FLIP -> drawLetters { i, _ ->
            val q = p(t, 3200, i * 0.05f)
            Triple(0f, if (q < 0.3f) cos(q / 0.3f * TAU) else 1f, 0f)
        }
        LevelEffect.SCANNER -> {
            val x = w * min(1f, p(t, 3000) * 1.6f)
            drawText(l, brush = brush, alpha = 0.6f, drawStyle = Stroke(em * 0.025f))
            clipRect(-em, -em, x + em, h + em) { full() }
            if (x < w) drawLine(cA, Offset(x, -em * 0.15f), Offset(x, h + em * 0.15f), em * 0.08f, StrokeCap.Round)
        }
        LevelEffect.TIDE -> {
            drawText(l, brush = brush, drawStyle = Stroke(em * 0.03f))
            val lvl = h * (0.45f - 0.25f * sin(p(t, 4000) * TAU))
            val pts = Path().apply {
                moveTo(0f, h + em)
                for (i in 0..24) {
                    lineTo(w * i / 24f, lvl + sin(i * 0.7f + p(t, 1200) * TAU) * em * 0.1f)
                }
                lineTo(w, h + em)
                close()
            }
            clipPath(pts) { full() }
        }
        LevelEffect.METEOR_DROP -> drawLetters { i, _ ->
            val k = min(1f, p(t, 4000, i * 0.025f) / 0.18f)
            Triple(-(1f - k * k) * 1.5f, 1f, 0f)
        }
        LevelEffect.SPIN_WAVE -> drawLetters { i, _ ->
            val q = p(t, 2800, i * 0.06f)
            Triple(0f, 1f, if (q < 0.25f) q * 1440f else 0f)
        }
        LevelEffect.DASH -> {
            val q = p(t, 2200)
            val v = if (q < 0.3f) sin(q / 0.3f * TAU) else 0f
            for (i in 4 downTo 1) {
                translate(-v * i * em * 0.18f, 0f) {
                    drawText(l, brush = brush, alpha = (abs(v) * 0.35f) / i)
                }
            }
            translate(v * em * 0.15f, 0f) { full() }
        }
        LevelEffect.REFLECTION -> {
            full()
            for (i in 0 until 6) {
                clipRect(-em, h + i * h * 0.09f, w + em, h + (i + 1) * h * 0.09f) {
                    withTransform({
                        translate(sin(p(t, 1600) * TAU + i / TAU) * em * 0.06f, h * 2f)
                        scale(1f, -0.55f, Offset(mx, 0f))
                    }) { drawText(l, brush = brush, alpha = 0.4f - i * 0.06f) }
                }
            }
        }
        LevelEffect.CIRCUIT -> {
            drawText(l, color = cB.copy(alpha = 0.35f))
            drawText(
                l, brush = brush,
                drawStyle = Stroke(
                    width = em * 0.045f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(em * 0.5f, em * 0.3f), -p(t, 900) * em * 0.8f)
                )
            )
        }
        LevelEffect.REROLL -> {
            if (glyphs.isEmpty()) { full(); return }
            glyphs.forEachIndexed { i, g ->
                val q = p(t, 3600, i * 0.04f)
                val y = if (q < 0.2f) fr((q / 0.2f) * 3f) else 0f
                val off = (if (y > 0.5f) y - 1f else y) * h * 2f
                clipRect(g.left, 0f, g.right, h) {
                    translate(0f, off) { full() }
                }
            }
        }
        LevelEffect.SPOTLIGHT -> {
            drawText(l, color = cB.copy(alpha = 0.3f))
            val x = mx + sin(p(t, 3400) * TAU) * mx
            drawText(l, brush = Brush.radialGradient(listOf(cA, cA, cA.copy(alpha = 0f)), Offset(x, my), em * 2f))
        }
        LevelEffect.SHARDS -> {
            val q = p(t, 4000)
            val gap = when {
                q < 0.2f -> 1f - q / 0.2f
                q > 0.9f -> (q - 0.9f) * 10f
                else -> 0f
            }
            for (i in 0 until 4) {
                val dx = (if (i % 2 == 1) 1f else -1f) * gap * em * (1f + i * 0.3f)
                translate(dx, 0f) {
                    clipRect(-em, h * i / 4f, w + em, h * (i + 1) / 4f) {
                        drawText(l, brush = brush, alpha = (1f - gap).coerceIn(0f, 1f))
                    }
                }
            }
        }
        LevelEffect.CONSTELLATION -> {
            full()
            val pts = List(8) { i ->
                Offset(w * i / 7f, (if (i % 2 == 1) 0.25f else -0.05f) * em + sin(p(t, 3000) * TAU + i) * em * 0.1f)
            }
            val lit = (p(t, 2400) * 8).toInt()
            pts.forEachIndexed { i, pt ->
                if (i in 1..lit) drawLine(cB.copy(alpha = 0.7f), pts[i - 1], pt, em * 0.025f)
                drawCircle(cA, em * (if (i == lit) 0.11f else 0.05f), pt)
            }
        }
        LevelEffect.SINGULARITY -> {
            val rx = w * 0.58f
            val ry = h * 0.6f
            drawArc(cB, 180f, 180f, false, Offset(mx - rx, my - ry), Size(rx * 2f, ry * 2f), style = Stroke(em * 0.08f))
            val q = p(t, 3000)
            val pull = if (q > 0.75f) sin((q - 0.75f) * 4f * PI.toFloat()) else 0f
            if (glyphs.isEmpty()) full() else glyphs.forEach { g ->
                val cx = g.left + g.width / 2f
                val sc = 1f - pull * 0.3f
                withTransform({
                    translate((mx - cx) * pull * 0.3f, 0f)
                    scale(sc, sc, Offset(cx, my))
                    clipRect(g.left, -em, g.right, h + em)
                }) { full() }
            }
            drawArc(cA, 0f, 180f, false, Offset(mx - rx, my - ry), Size(rx * 2f, ry * 2f), style = Stroke(em * 0.05f))
            drawCircle(cA, em * 0.1f, Offset(mx + cos(p(t, 1400) * TAU) * rx, my + sin(p(t, 1400) * TAU) * ry))
        }
        LevelEffect.SERAPH -> {
            val flap = sin(p(t, 2200) * TAU)
            for (s in floatArrayOf(-1f, 1f)) {
                for (i in 0 until 5) {
                    val x = if (s < 0) -em * 0.15f else w + em * 0.15f
                    val y = h * 0.6f
                    drawLine(
                        if (i % 2 == 1) cB else cA,
                        Offset(x, y),
                        Offset(x + s * em * (1.3f - i * 0.15f), y + em * (-0.6f + i * 0.22f - flap * 0.25f)),
                        em * (0.09f - i * 0.01f),
                        StrokeCap.Round
                    )
                }
            }
            full()
        }
        LevelEffect.DRAGON -> {
            fun body(front: Boolean) {
                for (i in 0 until 28) {
                    val q = p(t, 4500, i * 0.009f)
                    if ((cos(q * 3f * TAU) > 0f) == front) {
                        val col = if (i > 0) cB.copy(alpha = 1f - i / 32f) else cA
                        drawCircle(col, em * (0.14f - i * 0.004f), Offset(mx + sin(q * TAU) * (mx + em * 0.5f), my + sin(q * 3f * TAU) * h * 0.55f))
                    }
                }
            }
            body(false); full(); body(true)
        }
        LevelEffect.RUNE_CIRCLE -> {
            val r = max(h * 1.1f, em * 1.4f)
            withTransform({
                translate(mx, my)
                scale(1f, 0.45f, Offset.Zero)
                rotate(p(t, 9000) * 360f, Offset.Zero)
            }) {
                drawCircle(cB, r * 2f, Offset.Zero, style = Stroke(em * 0.06f))
                drawCircle(cB, r * 1.6f, Offset.Zero, style = Stroke(em * 0.03f))
                for (i in 0 until 6) {
                    val a1 = i / 6f * TAU
                    val a2 = (i + 2) / 6f * TAU
                    drawLine(cB.copy(alpha = 0.7f), Offset(cos(a1) * r * 1.6f, sin(a1) * r * 1.6f), Offset(cos(a2) * r * 1.6f, sin(a2) * r * 1.6f), em * 0.03f)
                }
            }
            full()
        }
        LevelEffect.CROWN -> {
            drawText(l, brush = Brush.verticalGradient(listOf(cA, cB), 0f, h), shadow = Shadow(cB.copy(alpha = 0.55f), Offset.Zero, em * 0.35f))
            val y = sin(p(t, 2400) * TAU) * em * 0.08f
            val x = mx - em * 0.5f
            val pts = Path().apply {
                moveTo(x, y)
                lineTo(x, y - 0.45f * em)
                lineTo(x + 0.25f * em, y - 0.2f * em)
                lineTo(x + 0.5f * em, y - 0.55f * em)
                lineTo(x + 0.75f * em, y - 0.2f * em)
                lineTo(x + em, y - 0.45f * em)
                lineTo(x + em, y)
                close()
            }
            drawPath(pts, Brush.verticalGradient(listOf(cA, cB), y - em * 0.5f, y))
            for (i in -1..1) drawCircle(Color.Red, em * 0.05f, Offset(mx + i * em * 0.25f, y - em * 0.1f))
        }
        LevelEffect.DOMAIN -> {
            val q = p(t, 4200)
            val open = min(1f, q / 0.15f) * min(1f, (1f - q) / 0.08f)
            if (open > 0.01f) {
                val r = max(mx + em, h) * open
                drawCircle(
                    Brush.radialGradient(listOf(Color.Black, Color.Black, cB.copy(alpha = 0.5f), cB.copy(alpha = 0f)), Offset(mx, my), r),
                    r, Offset(mx, my)
                )
            }
            for (i in 0 until 10) {
                val dx = cos(i / 10f * TAU)
                val dy = sin(i / 10f * TAU)
                val x = mx + dx * w * 0.55f
                val y = my + dy * h * 0.8f
                val kx = x + dx * em * 0.35f * open
                val ky = y + dy * em * 0.35f * open + ((i % 3) - 1) * em * 0.2f * open
                drawLine(cB.copy(alpha = open), Offset(x, y), Offset(kx, ky), em * 0.05f, StrokeCap.Round)
                drawLine(cB.copy(alpha = open), Offset(kx, ky), Offset(kx + dx * em * 0.35f * open, ky + dy * em * 0.35f * open), em * 0.025f, StrokeCap.Round)
            }
            drawText(l, color = cA)
        }
    }
}
