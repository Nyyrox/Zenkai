package com.nyyrox.aniverse.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class MoodArtType {
    FEELING_BLUE,
    ENERGY,
    RELAX,
    FEEL_GOOD,
    FOCUS,
    HEARTBREAK,
    CHILL,
    FITNESS,
    MORNING,
    PARTY,
    GAMING,
    WEEKEND,
    COMMUTING,
    ANIME_OST,
}

internal data class MoodSpec(
    val title: String,
    val subtitle: String,
    val query: String,
    val bgColor: Color,
    val lineColor: Color,
    val artType: MoodArtType,
    val icon: ImageVector,
)

internal val CuratedMoodSpecs = listOf(
    MoodSpec("Feeling Blue", "Sad songs for when you need them.", "sad anime ost emotional ballads", Color(0xFF1F33C7), Color(0xFF70B2FF), MoodArtType.FEELING_BLUE, Icons.Default.WaterDrop),
    MoodSpec("Energy", "High-voltage tracks to power up.", "hype anime opening rock", Color(0xFF14A839), Color(0xFFA7F76D), MoodArtType.ENERGY, Icons.Default.Bolt),
    MoodSpec("Relax", "Unwind with calm, soft melodies.", "chill lo-fi acoustic relax", Color(0xFF14A0E8), Color(0xFF9BE2FF), MoodArtType.RELAX, Icons.Default.SelfImprovement),
    MoodSpec("Feel Good", "Upbeat favorites to lift your mood.", "feel good pop upbeat hits", Color(0xFFF0A200), Color(0xFFFFE57F), MoodArtType.FEEL_GOOD, Icons.Default.WbSunny),
    MoodSpec("Focus", "Instrumental & lo-fi for deep work.", "instrumental focus anime ost", Color(0xFFE97B00), Color(0xFFFFD394), MoodArtType.FOCUS, Icons.Default.CenterFocusStrong),
    MoodSpec("Heartbreak", "Emotional ballads & late-night feels.", "heartbreak sad songs slow", Color(0xFFDE3118), Color(0xFFFF9C8E), MoodArtType.HEARTBREAK, Icons.Default.HeartBroken),
    MoodSpec("Chill", "Laid-back beats & smooth vibes.", "chill vibes rnb lofi", Color(0xFF0A8A88), Color(0xFF7CE7E4), MoodArtType.CHILL, Icons.Default.Headphones),
    MoodSpec("Fitness", "High-BPM anthems for your workout.", "workout phonk gym motivation", Color(0xFF84B30E), Color(0xFFD9FB7A), MoodArtType.FITNESS, Icons.Default.FitnessCenter),
    MoodSpec("Morning", "Fresh acoustic & warm sunrise tracks.", "morning acoustic coffee vibes", Color(0xFFEC8A14), Color(0xFFFFDF9E), MoodArtType.MORNING, Icons.Default.WbTwilight),
    MoodSpec("Party", "Dance, hip-hop & club bangers.", "party dance club hits", Color(0xFFC11873), Color(0xFFFF9ED1), MoodArtType.PARTY, Icons.Default.Celebration),
    MoodSpec("Gaming", "Phonk, electronic & anime boss themes.", "gaming phonk electronic ost", Color(0xFF158A24), Color(0xFF8AF096), MoodArtType.GAMING, Icons.Default.SportsEsports),
    MoodSpec("Weekend", "Feel-good mixes for days off.", "weekend chill indie pop", Color(0xFF7A31C8), Color(0xFFD3ABFF), MoodArtType.WEEKEND, Icons.Default.Album),
    MoodSpec("Commuting", "Cruising tracks for the road.", "late night drive synthwave", Color(0xFF128456), Color(0xFF87EBBE), MoodArtType.COMMUTING, Icons.Default.DirectionsCar),
    MoodSpec("Anime OST", "Iconic openings, endings & scores.", "best anime openings soundtracks", Color(0xFF2848D6), Color(0xFF9AC0FF), MoodArtType.ANIME_OST, Icons.Default.AutoAwesome),
)

@Composable
internal fun MoodArtwork(
    artType: MoodArtType,
    lineColor: Color,
    modifier: Modifier = Modifier,
    showCornerWave: Boolean = true,
) {
    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val u = minOf(w, h) * 0.34f
            val stroke = Stroke(
                width = (minOf(w, h) * 0.018f).coerceIn(2.dp.toPx(), 3.2.dp.toPx()),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

            // Top-right 3-arc wave mark (Apple Music mood badge)
            if (showCornerWave) {
                val badgeStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                val bx = w - 18.dp.toPx()
                val by = 14.dp.toPx()
                for (i in 0..2) {
                    val yOff = i * 3.5.dp.toPx()
                    val halfW = (7.5f - i * 1.1f).dp.toPx()
                    val p = Path().apply {
                        moveTo(bx - halfW, by + yOff)
                        quadraticTo(bx, by + yOff + 2.5.dp.toPx(), bx + halfW, by + yOff)
                    }
                    drawPath(p, Color.White.copy(alpha = 0.85f), style = badgeStroke)
                }
            }

            when (artType) {
                MoodArtType.FEELING_BLUE -> {
                    val rings = listOf(0.95f, 0.72f, 0.50f, 0.28f)
                    rings.forEachIndexed { idx, scale ->
                        val rx = u * scale * 1.15f
                        val ry = u * scale * 0.26f
                        val y = cy - u * 0.52f + idx * (u * 0.36f)
                        drawOval(
                            color = lineColor,
                            topLeft = Offset(cx - rx + (idx % 2) * 3.dp.toPx(), y - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = stroke,
                        )
                    }
                }

                MoodArtType.ENERGY -> {
                    val p = Path().apply {
                        moveTo(cx + u * 0.42f, cy - u * 0.95f)
                        lineTo(cx - u * 0.62f, cy + u * 0.08f)
                        lineTo(cx - u * 0.04f, cy + u * 0.08f)
                        lineTo(cx - u * 0.42f, cy + u * 0.95f)
                        lineTo(cx + u * 0.65f, cy - u * 0.12f)
                        lineTo(cx + u * 0.04f, cy - u * 0.12f)
                        close()
                    }
                    drawPath(p, lineColor, style = stroke)
                }

                MoodArtType.RELAX -> {
                    val stones = listOf(
                        Triple(0f, -u * 0.52f, Pair(u * 0.46f, u * 0.19f)),
                        Triple(u * 0.06f, -u * 0.08f, Pair(u * 0.68f, u * 0.24f)),
                        Triple(-u * 0.04f, u * 0.44f, Pair(u * 0.92f, u * 0.30f)),
                    )
                    stones.forEach { (dx, dy, radii) ->
                        drawOval(
                            color = lineColor,
                            topLeft = Offset(cx + dx - radii.first, cy + dy - radii.second),
                            size = Size(radii.first * 2f, radii.second * 2f),
                            style = stroke,
                        )
                    }
                }

                MoodArtType.FEEL_GOOD -> {
                    val r = u * 0.95f
                    val p = Path().apply {
                        moveTo(cx, cy - r)
                        quadraticTo(cx, cy, cx + r, cy)
                        quadraticTo(cx, cy, cx, cy + r)
                        quadraticTo(cx, cy, cx - r, cy)
                        quadraticTo(cx, cy, cx, cy - r)
                        close()
                    }
                    drawPath(p, lineColor, style = stroke)
                }

                MoodArtType.FOCUS -> {
                    listOf(0.95f, 0.62f, 0.30f).forEach { s ->
                        drawCircle(lineColor, radius = u * s, center = Offset(cx, cy), style = stroke)
                    }
                }

                MoodArtType.HEARTBREAK -> {
                    val dashed = Stroke(
                        width = stroke.width,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 7.dp.toPx()), 0f),
                    )
                    val p = Path().apply {
                        moveTo(cx, cy + u * 0.85f)
                        cubicTo(cx - u * 1.15f, cy + u * 0.2f, cx - u * 1.05f, cy - u * 0.78f, cx, cy - u * 0.32f)
                        cubicTo(cx + u * 1.05f, cy - u * 0.78f, cx + u * 1.15f, cy + u * 0.2f, cx, cy + u * 0.85f)
                    }
                    drawPath(p, lineColor, style = dashed)
                }

                MoodArtType.CHILL -> {
                    listOf(-u * 0.42f, 0f, u * 0.42f).forEach { yOff ->
                        val p = Path().apply {
                            val startX = cx - u * 0.95f
                            val step = (u * 1.9f) / 3f
                            moveTo(startX, cy + yOff)
                            for (k in 0..2) {
                                val x0 = startX + k * step
                                val dir = if (k % 2 == 0) -1f else 1f
                                quadraticTo(x0 + step * 0.5f, cy + yOff + dir * u * 0.22f, x0 + step, cy + yOff)
                            }
                        }
                        drawPath(p, lineColor, style = stroke)
                    }
                }

                MoodArtType.FITNESS -> {
                    val p = Path().apply {
                        moveTo(cx - u * 1.05f, cy)
                        lineTo(cx - u * 0.38f, cy)
                        lineTo(cx - u * 0.18f, cy - u * 0.32f)
                        lineTo(cx, cy + u * 0.78f)
                        lineTo(cx + u * 0.18f, cy - u * 0.85f)
                        lineTo(cx + u * 0.36f, cy + u * 0.25f)
                        lineTo(cx + u * 0.48f, cy)
                        lineTo(cx + u * 1.05f, cy)
                    }
                    drawPath(p, lineColor, style = stroke)
                }

                MoodArtType.MORNING -> {
                    val baseY = cy + u * 0.36f
                    drawLine(lineColor, Offset(cx - u * 1.0f, baseY), Offset(cx + u * 1.0f, baseY), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    drawArc(
                        color = lineColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - u * 0.45f, baseY - u * 0.45f),
                        size = Size(u * 0.9f, u * 0.9f),
                        style = stroke,
                    )
                    for (deg in listOf(-155, -130, -105, -75, -50, -25)) {
                        val rad = deg * PI / 180.0
                        val r1 = u * 0.62f
                        val r2 = u * 0.88f
                        drawLine(
                            lineColor,
                            Offset(cx + (cos(rad) * r1).toFloat(), baseY + (sin(rad) * r1).toFloat()),
                            Offset(cx + (cos(rad) * r2).toFloat(), baseY + (sin(rad) * r2).toFloat()),
                            strokeWidth = stroke.width,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                MoodArtType.PARTY -> {
                    val stars = listOf(
                        Triple(0f, 0f, u * 0.38f),
                        Triple(-u * 0.56f, -u * 0.54f, u * 0.22f),
                        Triple(u * 0.56f, -u * 0.48f, u * 0.20f),
                        Triple(-u * 0.60f, u * 0.50f, u * 0.18f),
                        Triple(u * 0.54f, u * 0.46f, u * 0.24f),
                    )
                    stars.forEach { (dx, dy, r) ->
                        val p = Path()
                        for (k in 0 until 10) {
                            val angle = (-90.0 + k * 36.0) * PI / 180.0
                            val rad = if (k % 2 == 0) r else r * 0.42f
                            val px = cx + dx + (cos(angle) * rad).toFloat()
                            val py = cy + dy + (sin(angle) * rad).toFloat()
                            if (k == 0) p.moveTo(px, py) else p.lineTo(px, py)
                        }
                        p.close()
                        drawPath(p, lineColor, style = stroke)
                    }
                }

                MoodArtType.GAMING -> {
                    listOf(0.90f, 0.58f, 0.28f).forEach { s ->
                        val half = u * s
                        drawRoundRect(
                            color = lineColor,
                            topLeft = Offset(cx - half, cy - half),
                            size = Size(half * 2f, half * 2f),
                            cornerRadius = CornerRadius(4.dp.toPx()),
                            style = stroke,
                        )
                    }
                }

                MoodArtType.WEEKEND -> {
                    drawCircle(lineColor, radius = u * 0.90f, center = Offset(cx, cy), style = stroke)
                    drawCircle(lineColor, radius = u * 0.22f, center = Offset(cx, cy), style = stroke)
                    drawCircle(lineColor, radius = 3.dp.toPx(), center = Offset(cx, cy))
                    drawArc(
                        color = lineColor,
                        startAngle = 195f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(cx - u * 0.58f, cy - u * 0.58f),
                        size = Size(u * 1.16f, u * 1.16f),
                        style = stroke,
                    )
                    drawArc(
                        color = lineColor,
                        startAngle = 15f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(cx - u * 0.58f, cy - u * 0.58f),
                        size = Size(u * 1.16f, u * 1.16f),
                        style = stroke,
                    )
                }

                MoodArtType.COMMUTING -> {
                    val topY = cy - u * 0.72f
                    val botY = cy + u * 0.78f
                    drawLine(lineColor, Offset(cx - u * 0.75f, topY), Offset(cx + u * 0.75f, topY), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(cx - u * 0.22f, topY), Offset(cx - u * 0.88f, botY), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(cx + u * 0.22f, topY), Offset(cx + u * 0.88f, botY), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    for (k in 0..3) {
                        val y1 = topY + (botY - topY) * (k * 0.25f + 0.06f)
                        val y2 = topY + (botY - topY) * (k * 0.25f + 0.16f)
                        drawLine(lineColor, Offset(cx, y1), Offset(cx, y2), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    }
                }

                MoodArtType.ANIME_OST -> {
                    listOf(0.88f, 0.58f, 0.30f).forEach { s ->
                        drawOval(
                            color = lineColor,
                            topLeft = Offset(cx - u * s * 1.05f, cy - u * s * 0.52f),
                            size = Size(u * s * 2.10f, u * s * 1.04f),
                            style = stroke,
                        )
                    }
                }
            }
        }
    }
}
