package com.nyyrox.aniverse.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.*
import kotlinx.coroutines.delay

private val MIDNIGHT = Calendar.getInstance().apply { clear(); set(2027, 0, 1) }.timeInMillis
private val Hues = listOf(Color(0xFFFF2E4D), Color(0xFFFFD27A), Color.White, Color(0xFFFF7A90))
private val Night = Brush.verticalGradient(listOf(Color(0xFF05030A), Color(0xFF1B0614), Color(0xFF9C0F2E)))

@Composable
private fun frameSeconds(): State<Float> = produceState(0f) {
    val start = withFrameNanos { it }
    while (true) withFrameNanos { value = (it - start) / 1e9f }
}

/** One firework: p runs 0..1 from ignition to fade. */
private fun DrawScope.burst(at: Offset, p: Float, color: Color, reach: Float) {
    if (p !in 0f..1f) return
    val r = reach * (1 - (1 - p).pow(3))
    repeat(48) { i ->
        val a = i * (2 * PI / 48).toFloat()
        val k = if (i % 2 == 0) 1f else .65f
        val pos = at + Offset(cos(a) * r * k, sin(a) * r * k + p * p * reach * .35f)
        drawCircle(color.copy(alpha = 1 - p), 2.dp.toPx() * (1 - p / 2), pos)
    }
}

private fun DrawScope.show(t: Float) = repeat(3) { i ->
    val clock = t / 1.8f + i / 3f
    val n = clock.toInt() * 3 + i
    burst(
        Offset(size.width * (.15f + (n * 37 % 70) / 100f), size.height * (.15f + (n * 53 % 45) / 100f)),
        clock % 1f, Hues[n % Hues.size], min(size.width, size.height) * .38f,
    )
}

/** Banner with a live countdown. Tap to launch a firework. */
@Composable
fun NewYearSky(modifier: Modifier = Modifier) {
    val t by frameSeconds()
    var left by remember { mutableLongStateOf(MIDNIGHT - System.currentTimeMillis()) }
    var tap by remember { mutableStateOf<Pair<Offset, Float>?>(null) }
    LaunchedEffect(Unit) { while (true) { left = MIDNIGHT - System.currentTimeMillis(); delay(1000) } }
    Box(
        modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(20.dp)).background(Night)
            .pointerInput(Unit) { detectTapGestures { tap = it to t } }
    ) {
        Canvas(Modifier.matchParentSize()) {
            show(t)
            tap?.let { (at, since) -> burst(at, t - since, Hues[1], size.height * .6f) }
        }
        val s = (left / 1000).coerceAtLeast(0)
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(
                if (left > 0) "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "Happy 2027",
                color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black,
            )
            Text(if (left > 0) "until 2027 · tap the sky" else "New year, new arc", color = Color.White.copy(.75f), fontSize = 12.sp)
        }
    }
}

/** Lightweight drifting sparks, safe behind a chat list. */
@Composable
fun Modifier.newYearBackdrop(): Modifier {
    val t by frameSeconds()
    return drawBehind {
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x339C0F2E))))
        repeat(28) { i ->
            val y = size.height - (t * (12 + i % 5 * 6) + i * 131f) % size.height
            drawCircle(Hues[i % 2].copy(.35f), 1.5.dp.toPx(), Offset((i * 197f) % size.width, y))
        }
    }
}

private val digitPoints: List<Offset> by lazy {
    val bmp = Bitmap.createBitmap(300, 120, Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(bmp).drawText("2027", 150f, 100f, Paint().apply {
        textSize = 110f; textAlign = Paint.Align.CENTER; isFakeBoldText = true; color = android.graphics.Color.WHITE
    })
    buildList {
        for (y in 0 until 120 step 4) for (x in 0 until 300 step 4)
            if (bmp.getPixel(x, y) ushr 24 > 128) add(Offset(x / 300f - .5f, (y - 60) / 300f))
    }
}

/** Build-up: sunrise, three rockets getting faster, then sparks gather into 2027. Tap to skip. */
@Composable
fun NewYearSplash(onDone: () -> Unit) {
    val t by frameSeconds()
    val done by rememberUpdatedState(onDone)
    var skipped by remember { mutableStateOf(false) }
    LaunchedEffect(skipped) { if (!skipped) delay(4600); done() }
    Box(Modifier.fillMaxSize().background(Color(0xFF05030A)).pointerInput(Unit) { detectTapGestures { skipped = true } }) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rise = (t / 2.6f).coerceAtMost(1f)
            val sun = Offset(w / 2, h * (1.18f - .2f * rise))
            drawCircle(Brush.radialGradient(listOf(Color(0xCCFF5A36), Color(0x669C0F2E), Color.Transparent), sun, w), w, sun)
            listOf(.2f, 1f, 1.6f).forEachIndexed { i, start ->
                val x = w * listOf(.25f, .75f, .5f)[i]
                val top = h * listOf(.34f, .26f, .4f)[i]
                val up = (t - start) / .6f
                if (up in 0f..1f) {
                    val y = h - (h - top) * up
                    drawLine(Brush.verticalGradient(listOf(Hues[1], Color.Transparent), y, y + h * .08f), Offset(x, y), Offset(x, y + h * .08f), 3.dp.toPx())
                }
                burst(Offset(x, top), (t - start - .6f) / 1.1f, Hues[i], w * .4f)
            }
            val g = ((t - 2.4f) / 1.1f).coerceIn(0f, 1f)
            if (g > 0f) {
                val e = 1 - (1 - g).pow(3)
                val c = Offset(w / 2, h * .4f)
                digitPoints.forEachIndexed { i, p ->
                    val from = c + Offset(cos(i * 2.4f), sin(i * 2.4f)) * w
                    val to = c + p * (w * .9f)
                    drawCircle(Hues[if (i % 7 == 0) 0 else 1], 2.2.dp.toPx(), from + (to - from) * e)
                }
            }
        }
        if (t > 3.3f) Column(Modifier.align(Alignment.Center).padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ZENKAI", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 10.sp)
            Text("謹賀新年", color = Color.White.copy(.7f), fontSize = 16.sp, letterSpacing = 6.sp)
        }
    }
}

/**
 * Fullscreen non-blocking firework burst overlay + sound effect (`R.raw.firework_sfx`).
 * Triggers whenever [triggerCount] increments above 0.
 */
@Composable
fun NewYearFireworkOverlay(
    triggerCount: Int,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var active by remember { mutableStateOf(false) }
    var elapsed by remember { mutableFloatStateOf(0f) }

    DisposableEffect(triggerCount) {
        if (triggerCount <= 0) return@DisposableEffect onDispose {}
        val mp = runCatching {
            android.media.MediaPlayer.create(context, com.nyyrox.aniverse.R.raw.firework_sfx)?.apply {
                setOnCompletionListener { runCatching { it.release() } }
                start()
            }
        }.getOrNull()
        onDispose {
            runCatching {
                if (mp?.isPlaying == true) mp.stop()
                mp?.release()
            }
        }
    }

    LaunchedEffect(triggerCount) {
        if (triggerCount <= 0) return@LaunchedEffect
        active = true
        elapsed = 0f
        val startNanos = withFrameNanos { it }
        while (elapsed < 4.5f) {
            withFrameNanos { now ->
                elapsed = (now - startNanos) / 1e9f
            }
        }
        active = false
    }

    if (active) {
        Canvas(modifier = modifier.fillMaxSize()) {
            show(elapsed)
            if (elapsed > 0.35f) {
                burst(Offset(size.width * 0.25f, size.height * 0.32f), ((elapsed - 0.35f) / 1.4f), Hues[0], size.width * 0.42f)
            }
            if (elapsed > 0.9f) {
                burst(Offset(size.width * 0.72f, size.height * 0.28f), ((elapsed - 0.9f) / 1.4f), Hues[1], size.width * 0.45f)
            }
            if (elapsed > 1.5f) {
                burst(Offset(size.width * 0.50f, size.height * 0.22f), ((elapsed - 1.5f) / 1.5f), Hues[3], size.width * 0.48f)
            }
        }
    }
}
