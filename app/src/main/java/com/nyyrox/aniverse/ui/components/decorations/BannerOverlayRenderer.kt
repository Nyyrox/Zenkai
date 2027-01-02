package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

data class BannerEffectPreset(
    val id: String,
    val name: String,
    val description: String
)

val BANNER_EFFECT_PRESETS = listOf(
    BannerEffectPreset("none", "None", "Clean banner with no overlays"),
    BannerEffectPreset("sakura", "Sakura Petals", "Soft cherry blossom petals gracefully drifting"),
    BannerEffectPreset("butterflies", "Butterflies", "Luminous fairy butterflies fluttering around"),
    BannerEffectPreset("starlight", "Starlight Fireflies", "Pulsing golden embers and starlight orbs"),
    BannerEffectPreset("embers", "Fiery Sparks", "Rising volcanic flame sparks and embers"),
    BannerEffectPreset("snow", "Celestial Snow", "Gentle crystalline winter snowfall"),
    BannerEffectPreset("fireflies", "Fireflies", "Fireflies flashing as they swoop"),
    BannerEffectPreset("lanterns", "Sky Lanterns", "Paper lanterns rising slowly"),
    BannerEffectPreset("bubbles", "Deep Bubbles", "Bubbles wobbling upward"),
    BannerEffectPreset("meteors", "Meteor Night", "Twinkling stars with shooting stars"),
    BannerEffectPreset("aurora", "Aurora", "Slow northern lights"),
    BannerEffectPreset("storm", "Night Storm", "Rain with soft distant lightning")
)

@Composable
fun BannerOverlayRenderer(
    effectId: String?,
    modifier: Modifier = Modifier
) {
    if (effectId.isNullOrBlank() || effectId == "none") return

    Box(modifier = modifier) {
        val kind = when (effectId.lowercase()) {
            "sakura", "sakura_petals" -> ParticleKind.PETAL
            "starlight" -> ParticleKind.GOLD
            "fireflies" -> ParticleKind.FIREFLY
            "lanterns" -> ParticleKind.LANTERN
            "bubbles" -> ParticleKind.BUBBLE
            "meteors" -> ParticleKind.METEOR
            "aurora" -> ParticleKind.AURORA
            "storm" -> ParticleKind.STORM
            "embers", "fire" -> ParticleKind.EMBER
            "snow", "snowfall" -> ParticleKind.SNOW
            else -> null
        }
        if (kind != null) {
            ThemeParticleField(kind, Modifier.fillMaxSize(), protectText = false)
        } else if (effectId.lowercase() in setOf("butterflies", "butterfly")) {
            ButterfliesLayer()
        }
    }
}

@Composable
private fun ButterfliesLayer() {
    val progress by rememberInfiniteTransition(label = "butterflies").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(10_000, easing = LinearEasing), RepeatMode.Restart),
        label = "butterflyProgress"
    )
    ButterfliesCanvas(progress)
}

private class Butterfly(
    val initialX: Float,
    val initialY: Float,
    val scale: Float,
    val flapSpeed: Float,
    val pathRadiusX: Float,
    val pathRadiusY: Float,
    val speedAngle: Float,
    val color: Color
)

@Composable
private fun ButterfliesCanvas(progress: Float) {
    val butterflies = remember {
        val colors = listOf(
            Color(0xFF38BDF8), // Cyan
            Color(0xFFA855F7), // Lavender
            Color(0xFFFBBF24), // Gold
            Color(0xFF34D399), // Emerald
            Color(0xFFFB7185)  // Rose
        )
        listOf(
            Butterfly(0.20f, 0.35f, 1.1f, 18f, 70f, 25f, 1f, colors[0]),
            Butterfly(0.75f, 0.40f, 1.0f, 22f, 85f, 30f, 1f, colors[1]),
            Butterfly(0.48f, 0.65f, 0.9f, 20f, 60f, 20f, 2f, colors[2]),
            Butterfly(0.85f, 0.70f, 0.85f, 24f, 50f, 18f, 1f, colors[3]),
            Butterfly(0.12f, 0.75f, 0.95f, 19f, 65f, 22f, 2f, colors[4])
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        butterflies.forEachIndexed { idx, b ->
            val angle = (progress * b.speedAngle * 2f * Math.PI.toFloat()) + idx
            val posX = (b.initialX * w) + cos(angle) * b.pathRadiusX
            val posY = (b.initialY * h) + sin(angle * 2f) * b.pathRadiusY

            // Flap cycle (-1 to 1)
            val flap = cos(progress * b.flapSpeed * 2f * Math.PI.toFloat() + idx)
            val wingWidthScale = 0.25f + 0.75f * kotlin.math.abs(flap)

            // Subtle glow circle
            drawCircle(
                color = b.color.copy(alpha = 0.10f),
                radius = 9.dp.toPx() * b.scale,
                center = Offset(posX, posY)
            )

            // Draw Butterfly Wings
            drawButterflyWings(
                x = posX,
                y = posY,
                scale = b.scale * density / 2.75f,
                wingWidthScale = wingWidthScale,
                color = b.color
            )
        }
    }
}

private fun DrawScope.drawButterflyWings(
    x: Float,
    y: Float,
    scale: Float,
    wingWidthScale: Float,
    color: Color
) {
    val wingW = 12f * scale * wingWidthScale
    val wingH = 10f * scale

    // Left Wing
    val leftPath = Path().apply {
        moveTo(x, y)
        cubicTo(x - wingW * 1.2f, y - wingH * 1.2f, x - wingW * 1.4f, y - wingH * 0.3f, x, y)
        cubicTo(x - wingW * 0.9f, y + wingH * 0.3f, x - wingW * 0.8f, y + wingH * 0.8f, x, y)
        close()
    }
    drawPath(path = leftPath, color = color.copy(alpha = 0.78f))

    // Right Wing
    val rightPath = Path().apply {
        moveTo(x, y)
        cubicTo(x + wingW * 1.2f, y - wingH * 1.2f, x + wingW * 1.4f, y - wingH * 0.3f, x, y)
        cubicTo(x + wingW * 0.9f, y + wingH * 0.3f, x + wingW * 0.8f, y + wingH * 0.8f, x, y)
        close()
    }
    drawPath(path = rightPath, color = color.copy(alpha = 0.78f))

    // Body
    drawCircle(
        color = Color.White.copy(alpha = 0.9f),
        radius = 2f * scale,
        center = Offset(x, y)
    )
}
