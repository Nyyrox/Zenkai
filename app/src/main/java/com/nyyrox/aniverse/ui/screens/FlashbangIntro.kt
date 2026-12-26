package com.nyyrox.aniverse.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R

private fun logoPath(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
    close()
}

@Composable
fun FlashbangIntro(onFinished: () -> Unit) {
    val context = LocalContext.current
    val cat = ImageBitmap.imageResource(R.drawable.cat_flash)
    val word = ImageBitmap.imageResource(R.drawable.zenkai_wordmark)
    val measurer = rememberTextMeasurer()
    val t = remember { Animatable(0f) }
    val z = remember { logoPath(411f, 340f, 716f, 340f, 336f, 637f, 638f, 637f, 747f, 565f, 636f, 684f, 205f, 684f, 590f, 387f, 410f, 387f, 315f, 450f) }
    val stripe = remember { logoPath(753f, 340f, 820f, 340f, 450f, 620f, 387f, 620f) }
    val measure = remember { PathMeasure() }

    DisposableEffect(Unit) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val player = if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            MediaPlayer.create(context, R.raw.flashbang)
        } else null
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val start = Runnable { player?.start() }
        handler.postDelayed(start, 2200)
        onDispose {
            handler.removeCallbacks(start)
            player?.release()
        }
    }
    val michroma = remember { FontFamily(Font(R.font.michroma)) }
    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        t.animateTo(9000f, tween(9000, easing = LinearEasing))
        onFinished()
    }

    Canvas(Modifier.fillMaxSize().background(Color.Black).clickable { onFinished() }) {
        val ms = t.value - 2200f
        fun p(a: Float, b: Float) = FastOutSlowInEasing.transform(((ms - a) / (b - a)).coerceIn(0f, 1f))
        val exit = 1f - p(6300f, 6800f)

        if (ms < 250f) {
            val lt = t.value
            fun c(a: Float, b: Float) = FastOutSlowInEasing.transform(((lt - a) / (b - a)).coerceIn(0f, 1f))
            val k = size.width / 1024f * (1.05f - .05f * c(100f, 1900f))
            withTransform({
                translate(center.x, center.y)
                scale(k, k, Offset.Zero)
                translate(-512f, -480f)
            }) {
                val q = c(100f, 1300f) / 2
                if (lt > 100) for (shape in listOf(z, stripe)) {
                    measure.setPath(shape, false)
                    val len = measure.length
                    for (from in listOf(0f, .5f)) {
                        val part = Path()
                        measure.getSegment(from * len, (from + q) * len, part, true)
                        drawPath(part, Color.White, alpha = 1 - c(1600f, 1900f), style = Stroke(4f))
                    }
                }
                val o = Offset(568f, 480f)
                val u = Offset(.794f, -.608f)
                val n = Offset(.608f, .794f) * 2000f
                val a = o - u * 2000f
                val b = o + u * (-450f + 900f * c(1150f, 1750f))
                clipPath(logoPath(a.x - n.x, a.y - n.y, b.x - n.x, b.y - n.y, b.x + n.x, b.y + n.y, a.x + n.x, a.y + n.y)) {
                    drawPath(z, Color(0xFFF0F0F0))
                    drawPath(stripe, Color(0xFFA3A3A3))
                }
            }
        }

        drawRect(Color.White, alpha = p(0f, 250f) * exit)

        if (ms > 1000f) {
            val w = size.width * 1.45f
            val h = w * cat.height / cat.width
            drawImage(
                cat,
                dstOffset = IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
                dstSize = IntSize(w.toInt(), h.toInt()),
                alpha = p(1000f, 2000f) * (1f - p(3000f, 4000f))
            )
        }

        val ink = Color(0xFF0A0A0A)
        val grey = Color(0xFF919191)

        val m = p(4100f, 4700f)
        if (m > 0f) {
            val k = size.width / 1024f * .42f * (1.3f - .3f * m)
            withTransform({
                translate(center.x, center.y - size.width * .28f)
                scale(k, k, Offset.Zero)
                translate(-512f, -512f)
            }) {
                drawPath(z, ink, alpha = m * exit)
                drawPath(stripe, grey, alpha = m * exit)
            }
        }

        val a = p(4400f, 5000f)
        if (a > 0f) {
            val text = measurer.measure(
                "WELCOME TO",
                TextStyle(fontFamily = michroma, fontSize = 13.sp, letterSpacing = (10f - 5f * a).sp, color = ink)
            )
            val y = center.y - size.width * .11f
            drawText(text, topLeft = Offset((size.width - text.size.width) / 2, y), alpha = a * exit)
            for (side in listOf(-1f, 1f)) {
                val from = center.x + side * (text.size.width / 2 + 12.dp.toPx())
                val mid = y + text.size.height / 2
                drawLine(grey, Offset(from, mid), Offset(from + side * 32.dp.toPx() * a, mid), 1.dp.toPx(), alpha = exit)
            }
        }

        val q = p(4700f, 5500f)
        val w = size.width * .82f
        val h = w * word.height / word.width
        val left = (size.width - w) / 2
        val top = center.y - size.width * .015f
        if (q > 0f) {
            val edge = left - h + (w + 2 * h) * q
            val wipe = logoPath(left - 2 * h, top - h, edge + h, top - h, edge - h, top + 2 * h, left - 2 * h, top + 2 * h)
            clipPath(wipe) {
                drawImage(
                    word,
                    dstOffset = IntOffset((left + 40f * (1 - q)).toInt(), top.toInt()),
                    dstSize = IntSize(w.toInt(), h.toInt()),
                    alpha = exit,
                    colorFilter = ColorFilter.tint(ink),
                    filterQuality = FilterQuality.High
                )
            }
        }

        val bw = w * p(5200f, 5800f)
        if (bw > 0f) {
            val x = center.x - bw / 2
            val y = top + h + 14.dp.toPx()
            val t2 = 4.dp.toPx()
            drawPath(logoPath(x + t2, y, x + bw + t2, y, x + bw, y + t2, x, y + t2), grey, alpha = exit)
        }
    }
}
