package com.nyyrox.aniverse.ui.components.decorations

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

internal enum class ParticleKind { PETAL, EMBER, SNOW, GOLD, STAR, LIGHTS, RAIN, AURORA, LANTERN, FIREFLY, BUBBLE, STORM, METEOR }

private const val TAU = (2.0 * PI).toFloat()

private fun frac(v: Float) = v - floor(v)
private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun hash(n: Float) = frac(sin(n * 12.9898f) * 43758.547f)

private fun smooth(from: Float, to: Float, v: Float): Float {
    val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Soft halo with a fast falloff, built once and scaled per particle. */
private fun halo(color: Color) = Brush.radialGradient(
    0f to color,
    0.25f to color.copy(alpha = 0.45f),
    0.55f to color.copy(alpha = 0.12f),
    1f to Color.Transparent,
    center = Offset.Zero,
    radius = 1f
)

private fun petalFill(tip: Color, root: Color) = Brush.linearGradient(
    listOf(tip, root),
    start = Offset(0f, -1f),
    end = Offset(0f, 1f)
)

/** Unit-sized petal (-1..1), slightly lopsided with a notched tip. */
private fun petalPath() = Path().apply {
    moveTo(0f, -0.7f)
    cubicTo(0.08f, -0.85f, 0.18f, -1f, 0.28f, -0.98f)
    cubicTo(0.9f, -0.62f, 0.72f, 0.4f, 0f, 1f)
    cubicTo(-0.66f, 0.42f, -0.82f, -0.56f, -0.24f, -0.97f)
    cubicTo(-0.14f, -0.96f, -0.06f, -0.84f, 0f, -0.7f)
    close()
}

/** Unit-sized four-point glint with deeply concave sides. */
private fun glintPath() = Path().apply {
    moveTo(0f, -1f)
    quadraticTo(0.05f, -0.05f, 0.7f, 0f)
    quadraticTo(0.05f, 0.05f, 0f, 1f)
    quadraticTo(-0.05f, 0.05f, -0.7f, 0f)
    quadraticTo(-0.05f, -0.05f, 0f, -1f)
    close()
}

private fun DrawScope.glow(brush: Brush, x: Float, y: Float, r: Float, alpha: Float) {
    withTransform({
        translate(x, y)
        scale(r, r, Offset.Zero)
    }) {
        drawCircle(brush, 1f, Offset.Zero, alpha.coerceIn(0f, 1f), blendMode = BlendMode.Plus)
    }
}

/**
 * Layered particle field driven by real elapsed seconds, so speeds are in dp per second
 * (the same on every card height) and nothing snaps back at the end of a loop.
 * With [protectText], particles fade out over the left side where copy sits.
 */
@Composable
internal fun ThemeParticleField(
    kind: ParticleKind,
    modifier: Modifier = Modifier,
    protectText: Boolean = true
) {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        // Leave a still frame when the system has animations turned off.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1_000_000_000f }
    }

    val petal = remember { petalPath() }
    val glint = remember { glintPath() }
    val petalFront = remember { petalFill(Color(0xFFFFF0F6), Color(0xFFF08CB4)) }
    val petalBack = remember { petalFill(Color(0xFFF2B5CD), Color(0xFFB8507E)) }
    val emberHalo = remember { halo(Color(0xFFFF5A2C)) }
    val goldHalo = remember { halo(Color(0xFFFFC65C)) }
    val starHalo = remember { halo(Color(0xFFAFC4FF)) }
    val snowSoft = remember { halo(Color(0xFFF4F9FF)) }

    val flyHalo = remember { halo(Color(0xFFD6F56A)) }
    val lanternHalo = remember { halo(Color(0xFFFF8A3D)) }
    val flashSky = remember { halo(Color(0xFFC9D4FF)) }
    val lanternBody = remember { petalFill(Color(0xFFD9481F), Color(0xFFFFD98A)) }
    val lanternShape = remember {
        Path().apply {
            moveTo(-0.6f, -1f); lineTo(0.6f, -1f); lineTo(0.8f, -0.4f)
            lineTo(0.5f, 1f); lineTo(-0.5f, 1f); lineTo(-0.8f, -0.4f); close()
        }
    }
    val auroraColumns = remember {
        listOf(Color(0xFF3CF2B0), Color(0xFF6E8BFF)).map { color ->
            Brush.verticalGradient(
                0f to Color.Transparent, 0.85f to color, 1f to Color.Transparent,
                startY = 0f, endY = 1f
            )
        }
    }

    Canvas(modifier) {
        val t = seconds.floatValue
        val count = when (kind) {
            ParticleKind.RAIN -> 24
            ParticleKind.SNOW -> 28
            ParticleKind.PETAL -> 11
            ParticleKind.LIGHTS -> 12
            ParticleKind.AURORA -> 0
            ParticleKind.LANTERN -> 8
            ParticleKind.FIREFLY -> 12
            ParticleKind.BUBBLE -> 14
            ParticleKind.STORM -> 30
            ParticleKind.METEOR -> 18
            else -> 16
        }
        val margin = 16.dp.toPx()
        val spanW = size.width + margin * 2
        val spanH = size.height + margin * 2
        // One slow breeze shared by everything, so the field moves like one scene.
        val breeze = (sin(t * 0.45f) + 0.5f * sin(t * 1.1f)) * 7.dp.toPx()

        fun side(x: Float) =
            if (protectText) 0.1f + 0.9f * smooth(0.4f, 0.85f, x / size.width) else 1f

        if (kind == ParticleKind.AURORA) {
            val columns = 48
            val step = size.width / columns
            auroraColumns.forEachIndexed { band, brush ->
                for (c in 0 until columns) {
                    val u = (c + 0.5f) / columns
                    val bottom = size.height * (0.42f - band * 0.14f +
                        0.09f * sin(u * 6f + t * 0.22f + band * 2f))
                    val ray = 0.6f + 0.4f * sin(u * 23f - t * 0.6f + band) * sin(u * 9f + t * 0.35f)
                    withTransform({
                        translate(c * step, 0f)
                        scale(1f, bottom.coerceAtLeast(1f), Offset.Zero)
                    }) {
                        drawRect(
                            brush,
                            size = androidx.compose.ui.geometry.Size(step, 1f),
                            alpha = (side(u * size.width) * ray * 0.22f).coerceIn(0f, 1f),
                            blendMode = BlendMode.Plus
                        )
                    }
                }
            }
        }

        if (kind == ParticleKind.STORM) {
            // A double strike every 7 seconds, kept dim so it never strobes.
            val since = (t + 4f) % 7f
            val flash = kotlin.math.exp(-since * 12f) +
                if (since > 0.18f) 0.7f * kotlin.math.exp(-(since - 0.18f) * 7f) else 0f
            if (flash > 0.02f) {
                glow(flashSky, size.width * 0.8f, size.height * 0.15f, size.width * 0.55f, flash * 0.28f)
            }
        }

        if (kind == ParticleKind.METEOR) {
            listOf(7f to 0.2f, 11f to 0.55f).forEachIndexed { n, (period, offset) ->
                val clock = t / period + offset
                val life = frac(clock) * period / 0.9f // visible for 0.9 seconds
                if (life < 1f) {
                    val startX = size.width * mix(0.7f, 1.05f, hash(floor(clock) + n * 17f))
                    val startY = size.height * mix(0f, 0.35f, hash(floor(clock) + n * 31f))
                    val run = size.width * 0.38f * (1f - (1f - life) * (1f - life))
                    val head = Offset(startX - run, startY + run * 0.42f)
                    val tail = Offset(head.x + 42.dp.toPx(), head.y - 17.6f.dp.toPx())
                    drawLine(
                        brush = Brush.linearGradient(listOf(Color.White, Color.Transparent), head, tail),
                        start = head,
                        end = tail,
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        alpha = side(head.x) * sin(life * PI.toFloat()).coerceIn(0f, 1f),
                        blendMode = BlendMode.Plus
                    )
                }
            }
        }

        for (i in 0 until count) {
            val sx = frac(i * 0.618034f + 0.13f)
            val sy = frac(i * 0.754877f + 0.29f)
            // Squared, so most particles are far and only a few are close.
            val depth = frac(i * 0.569840f + 0.41f).pow(2)
            val seed = hash(i + 1f)

            fun quiet(x: Float) = side(x)

            /** Position after travelling [dist] px. Each pass gets a new column. */
            fun fall(dist: Float, rise: Boolean, drift: Float): Offset {
                val raw = sy * spanH + dist
                val pass = floor(raw / spanH)
                val along = raw - pass * spanH
                val column = hash(i * 7.31f + pass) * 0.3f + sx * 0.7f
                val x = frac((column * spanW + drift) / spanW) * spanW - margin
                return Offset(x, if (rise) size.height + margin - along else along - margin)
            }

            when (kind) {
                ParticleKind.PETAL -> {
                    val speed = mix(14f, 32f, depth).dp.toPx()
                    val omega = mix(1.4f, 2.6f, seed) // tumble, radians per second
                    val tumble = t * omega + seed * TAU
                    // Falls fast edge-on and hangs when flat.
                    val dist = speed * (t - 0.4f * sin(2f * tumble) / (2f * omega))
                    // Sideways slip comes from the same tumble, so the two never disagree.
                    val slip = -cos(tumble) * mix(7f, 18f, depth).dp.toPx()
                    val pos = fall(dist, false, -speed * 0.45f * t + slip + breeze)
                    val face = cos(tumble)
                    val r = mix(3f, 7.5f, depth).dp.toPx()
                    val roll = seed * 360f + t * mix(-28f, 28f, hash(i + 9f)) + sin(tumble) * 25f
                    withTransform({
                        translate(pos.x, pos.y)
                        rotate(roll, Offset.Zero)
                        scale(r * 0.8f * max(abs(face), 0.12f), r, Offset.Zero)
                    }) {
                        drawPath(
                            petal,
                            if (face >= 0f) petalFront else petalBack,
                            alpha = quiet(pos.x) * mix(0.35f, 0.9f, depth)
                        )
                    }
                }

                ParticleKind.EMBER -> {
                    val speed = mix(9f, 24f, depth).dp.toPx()
                    val curl = sin(t * mix(0.8f, 1.6f, seed) + seed * TAU) * 9.dp.toPx() +
                        sin(t * 2.7f + i) * 2.5.dp.toPx()
                    val pos = fall(speed * t, true, curl + breeze)
                    // Height doubles as age: embers cool and die on the way up.
                    val heat = (pos.y / size.height).coerceIn(0f, 1f)
                    val flicker = 0.75f + 0.25f * sin(t * 9f + i * 2.3f) * sin(t * 5.3f + i)
                    val a = quiet(pos.x) * smooth(0f, 0.45f, heat) * flicker
                    val r = mix(0.6f, 1.9f, depth).dp.toPx()
                    glow(emberHalo, pos.x, pos.y, r * 6f, a * 0.7f)
                    drawCircle(
                        lerp(Color(0xFFE8361F), Color(0xFFFFE0B0), heat),
                        r * mix(0.5f, 1f, heat),
                        pos,
                        alpha = a.coerceIn(0f, 1f)
                    )
                }

                ParticleKind.SNOW -> {
                    val speed = mix(8f, 26f, depth).dp.toPx()
                    val sway = sin(t * mix(0.6f, 1.3f, seed) + seed * TAU) * mix(3f, 11f, depth).dp.toPx()
                    val pos = fall(speed * t, false, sway + breeze * (0.4f + depth))
                    val r = mix(0.8f, 3f, depth).dp.toPx()
                    val a = quiet(pos.x) * mix(0.45f, 0.85f, depth)
                    // Near flakes are out of focus, far ones are small crisp dots.
                    if (depth > 0.55f) glow(snowSoft, pos.x, pos.y, r * 2.2f, a)
                    else drawCircle(Color.White, r, pos, alpha = a)
                }

                ParticleKind.GOLD, ParticleKind.STAR, ParticleKind.METEOR -> {
                    val gold = kind == ParticleKind.GOLD
                    val pos = if (gold) {
                        val sway = sin(t * 0.7f + seed * TAU) * 6.dp.toPx()
                        fall(mix(3f, 9f, depth).dp.toPx() * t, true, sway)
                    } else {
                        Offset(sx * size.width, sy * size.height)
                    }
                    // Mostly dim with a short bright flare, each on its own clock.
                    val period = mix(3f, 7f, seed)
                    val flare = max(0f, sin(TAU * (t / period + hash(i + 3f)))).pow(8)
                    val a = quiet(pos.x)
                    val tint = if (gold) Color(0xFFFFE9B8) else Color(0xFFF0F4FF)
                    val brush = if (gold) goldHalo else starHalo
                    val r = mix(0.6f, 1.4f, depth).dp.toPx()
                    glow(brush, pos.x, pos.y, r * 4f + flare * 10.dp.toPx(), a * (0.2f + 0.6f * flare))
                    drawCircle(tint, r, pos, alpha = a * (0.35f + 0.5f * flare))
                    if (i % 3 == 0 && flare > 0.02f) {
                        val len = mix(5f, 10f, depth).dp.toPx() * flare
                        withTransform({
                            translate(pos.x, pos.y)
                            rotate((1f - flare) * 30f, Offset.Zero)
                            scale(len, len, Offset.Zero)
                        }) {
                            drawPath(glint, tint, alpha = a * flare, blendMode = BlendMode.Plus)
                        }
                    }
                }

                ParticleKind.AURORA -> Unit

                ParticleKind.LANTERN -> {
                    val sway = sin(t * mix(0.4f, 0.8f, seed) + seed * TAU)
                    val pos = fall(mix(6f, 15f, depth).dp.toPx() * t, true, sway * 6.dp.toPx() + breeze)
                    val r = mix(3f, 8f, depth).dp.toPx()
                    val candle = 0.85f + 0.15f * sin(t * 7f + i * 3f) * sin(t * 4.1f + i)
                    val a = quiet(pos.x) * candle
                    glow(lanternHalo, pos.x, pos.y, r * 3.5f, a * 0.55f)
                    withTransform({
                        translate(pos.x, pos.y)
                        rotate(sway * 7f, Offset.Zero)
                        scale(r * 0.75f, r, Offset.Zero)
                    }) { drawPath(lanternShape, lanternBody, alpha = a * mix(0.6f, 0.95f, depth)) }
                }

                ParticleKind.FIREFLY -> {
                    // Flash on a J-shaped swoop (dip, then climb), then drift back in the dark.
                    val f = frac(t / mix(3.5f, 6f, seed) + hash(i + 5f))
                    val s = (f / 0.25f).coerceAtMost(1f)
                    val climb = 14.dp.toPx()
                    val swoop = if (f < 0.25f) 8.dp.toPx() * sin(PI.toFloat() * s) - climb * s * s
                    else -climb * (1f - smooth(0.25f, 1f, f))
                    val x = sx * size.width + sin(t * 0.37f + seed * TAU) * 18.dp.toPx()
                    val y = (0.2f + 0.7f * sy) * size.height +
                        sin(t * 0.53f + i) * 9.dp.toPx() + swoop
                    val lit = if (f < 0.25f) sin(PI.toFloat() * s) else 0f
                    val a = quiet(x)
                    val r = mix(0.8f, 1.7f, depth).dp.toPx()
                    glow(flyHalo, x, y, r * 7f, a * lit * 0.85f)
                    drawCircle(Color(0xFFEFFF9E), r, Offset(x, y), alpha = a * (0.18f + 0.8f * lit))
                }

                ParticleKind.BUBBLE -> {
                    val wobble = sin(t * mix(1.2f, 2.2f, seed) + seed * TAU) * 4.dp.toPx()
                    val pos = fall(mix(9f, 24f, depth).dp.toPx() * t, true, wobble)
                    val r = mix(1.2f, 4.5f, depth).dp.toPx()
                    val a = quiet(pos.x) * mix(0.3f, 0.7f, depth)
                    drawCircle(
                        Color(0xFFBDF3FF), r, pos, alpha = a,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(0.8.dp.toPx())
                    )
                    drawCircle(Color.White, r * 0.24f, Offset(pos.x - r * 0.38f, pos.y - r * 0.38f), alpha = a)
                }

                ParticleKind.LIGHTS -> {
                    // Garland bokeh: spread along the top, breathing slowly.
                    val x = (i + 0.5f) / count * size.width
                    val y = (6f + 14f * seed).dp.toPx()
                    val breathe = (sin(TAU * (t / mix(4f, 7f, seed) + sy)) + 1f) / 2f
                    glow(
                        goldHalo, x, y,
                        mix(7f, 14f, depth).dp.toPx(),
                        quiet(x) * (0.2f + 0.5f * breathe)
                    )
                }

                ParticleKind.RAIN, ParticleKind.STORM -> {
                    val speed = mix(200f, 360f, depth).dp.toPx()
                    val pos = fall(speed * t, false, -speed * 0.18f * t)
                    val len = mix(8f, 18f, depth).dp.toPx()
                    val end = Offset(pos.x - len * 0.18f, pos.y + len)
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(Color.Transparent, Color(0xFFC3CEE0)),
                            start = pos,
                            end = end
                        ),
                        start = pos,
                        end = end,
                        strokeWidth = mix(0.5f, 1.1f, depth).dp.toPx(),
                        cap = StrokeCap.Round,
                        alpha = quiet(pos.x) * mix(0.15f, 0.4f, depth)
                    )
                }
            }
        }
    }
}
