package com.nyyrox.aniverse.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Clean black & white Zenkai logo splash matching the web Intro splash.
 */
@Composable
fun ZenkaiLogoSplash(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.92f) }

    LaunchedEffect(Unit) {
        alphaAnim.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        scaleAnim.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
        delay(950L)
        visible = false
        delay(300L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(280))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(width = 210.dp, height = 124.dp)
                    .graphicsLayer {
                        alpha = alphaAnim.value
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                    }
            ) {
                val minX = 180f
                val minY = 320f
                val vbW = 660f
                val vbH = 390f
                val sx = size.width / vbW
                val sy = size.height / vbH
                fun px(x: Float) = (x - minX) * sx
                fun py(y: Float) = (y - minY) * sy

                val mainPath = Path().apply {
                    moveTo(px(411f), py(340f))
                    lineTo(px(716f), py(340f))
                    lineTo(px(336f), py(637f))
                    lineTo(px(638f), py(637f))
                    lineTo(px(747f), py(565f))
                    lineTo(px(636f), py(684f))
                    lineTo(px(205f), py(684f))
                    lineTo(px(590f), py(387f))
                    lineTo(px(410f), py(387f))
                    lineTo(px(315f), py(450f))
                    close()
                }
                drawPath(mainPath, color = Color(0xFFF0F0F0))

                val accentPath = Path().apply {
                    moveTo(px(753f), py(340f))
                    lineTo(px(820f), py(340f))
                    lineTo(px(450f), py(620f))
                    lineTo(px(387f), py(620f))
                    close()
                }
                drawPath(accentPath, color = Color(0xFFA3A3A3))
            }
        }
    }
}
