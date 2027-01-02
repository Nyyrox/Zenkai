package com.zenkai.v2.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Thin rounded track with a small round thumb. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeekBar(value: Float, max: Float, onChange: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Slider(
        value = value.coerceIn(0f, max),
        onValueChange = onChange,
        onValueChangeFinished = onDone,
        valueRange = 0f..max,
        modifier = modifier,
        thumb = { Box(Modifier.size(16.dp).background(Color.White, CircleShape)) },
        track = {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(value.coerceIn(0f, max) / max).fillMaxHeight().background(Color.White))
            }
        }
    )
}

@Composable
fun BufferingRing() {
    val angle by rememberInfiniteTransition(label = "buffer").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle"
    )
    Canvas(Modifier.size(88.dp)) {
        val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.15f), style = stroke)
        drawArc(Color.White, angle, 90f, useCenter = false, style = stroke)
    }
}
