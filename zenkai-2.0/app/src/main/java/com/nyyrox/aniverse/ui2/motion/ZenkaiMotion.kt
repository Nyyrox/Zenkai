package com.nyyrox.aniverse.ui2.motion

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch

/**
 * Motion presets, press feedback, and haptics measured from Mochy Music (reference/).
 */
object ZenkaiMotion {
    // Durations (ms) — motion.md [freq]
    const val DurationMicroFast = 120
    const val DurationMicro = 160
    const val DurationStateFast = 180
    const val DurationState = 200   // AppNavigation.kt:305
    const val DurationStandard = 220
    const val DurationMedium = 260
    const val DurationPanel = 300
    const val DurationSheet = 320
    const val DurationSlow = 420

    // Easings — motion.md [freq]
    val FastOutSlowIn = FastOutSlowInEasing                  // cubic-bezier(0.4, 0, 0.2, 1)
    val EmphasizedDecelerate = CubicBezierEasing(0.2f, 0f, 0f, 1f) // TvMotion.kt:19
    val SoftEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val LinearOutSlowIn = LinearOutSlowInEasing

    // Springs — constants/Dimensions.kt:41-54 & NavPill.kt & Press3D.kt:27-30
    val NavBarSpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow,
    )
    val BottomSheetSpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
    val BottomSheetSoftSpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow,
    )
    val TiltSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 420f, // Press3D.kt:27-30
    )
    val NavPillLeadSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 700f)
    val NavPillTrailSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 320f)
    val NavPillRiseSpring = spring<Float>(dampingRatio = 0.55f, stiffness = 420f)
    val NavPillSettleSpring = spring<Float>(dampingRatio = 0.7f, stiffness = 300f)

    // MochyMotion.kt:10-57 — iOS-calibrated springs
    val NavSlide: SpringSpec<IntOffset> = spring(dampingRatio = 0.92f, stiffness = 420f)
    val NavFade: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 480f)
    val Sheet: SpringSpec<Float> = spring(dampingRatio = 0.92f, stiffness = 340f, visibilityThreshold = 0.0005f)
    val Header: SpringSpec<Float> = spring(dampingRatio = 0.90f, stiffness = 360f, visibilityThreshold = 0.001f)
    val Morph: SpringSpec<Float> = spring(dampingRatio = 0.88f, stiffness = 300f, visibilityThreshold = 0.0005f)
    val Snappy: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = 460f, visibilityThreshold = 0.001f)

    /** Reduced motion: replace springs with 120ms fades/tweens (motion.md rule 4). */
    fun <T> reducedFadeSpec(): TweenSpec<T> = tween(
        durationMillis = DurationMicroFast,
        easing = FastOutSlowIn,
    )

    fun floatSpec(normal: AnimationSpec<Float>, reduceMotion: Boolean): AnimationSpec<Float> =
        if (reduceMotion) reducedFadeSpec() else normal

    // AppMotion.kt:24 — exact stops for Animation speed
    val AnimationSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

    fun scaledDuration(ms: Int, speed: Float): Int =
        (ms / speed.coerceIn(0.5f, 2f)).toInt().coerceAtLeast(40)
}

val LocalReduceMotion = compositionLocalOf { false }
val LocalAnimSpeed = compositionLocalOf { 1f }

/**
 * 3D press tilt toward the touch point — reference/app/src/main/kotlin/com/mochyy/mochymusic/ui/component/Press3D.kt:23-88
 */
fun Modifier.press3D(
    maxTilt: Float = 7f,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
    origin: TransformOrigin = TransformOrigin.Center,
): Modifier = composed {
    if (!enabled || LocalReduceMotion.current) return@composed this

    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f) }
    var normalized by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val down = awaitPointerEvent(PointerEventPass.Initial)
                        .changes.firstOrNull { it.pressed } ?: continue
                    val bounds = this.size
                    if (bounds.width > 0 && bounds.height > 0) {
                        val p = down.position
                        normalized = Offset(
                            x = ((p.x / bounds.width) * 2f - 1f).coerceIn(-1f, 1f),
                            y = ((p.y / bounds.height) * 2f - 1f).coerceIn(-1f, 1f),
                        )
                        size = bounds
                    }
                    scope.launch { press.animateTo(1f, ZenkaiMotion.TiltSpring) }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.none { it.pressed }) break
                    }
                    scope.launch { press.animateTo(0f, ZenkaiMotion.TiltSpring) }
                }
            }
        }
        .graphicsLayer {
            val t = press.value
            if (t > 0f) {
                val s = 1f - (1f - pressedScale) * t
                scaleX = s
                scaleY = s
                rotationX = -normalized.y * maxTilt * t
                rotationY = normalized.x * maxTilt * t
                cameraDistance = (size.width.takeIf { it > 0 }?.toFloat() ?: 1000f) * 3f
                transformOrigin = origin
            }
        }
}

/**
 * Icon / button press scale bounce — AppNavigation.kt:318 (pressedScale = 0.85f).
 */
fun Modifier.pressBounce(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.85f,
): Modifier = composed {
    if (LocalReduceMotion.current) return@composed this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = ZenkaiMotion.DurationMicroFast, easing = ZenkaiMotion.FastOutSlowIn),
        label = "pressBounce",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

enum class HapticCue {
    TAP,
    TICK,
    PLAY,
    PAUSE,
    SKIP,
    TOGGLE_ON,
    TOGGLE_OFF,
    LIKE,
    UNLIKE,
    SHEET_OPEN,
    SHEET_CLOSE,
    LONG_PRESS,
    CONFIRM,
    REJECT,
    EDGE_BUMP,
}

enum class HapticStrength { OFF, GENTLE, MEDIUM }

@Immutable
class ZenkaiHaptics(
    private val view: View,
    private val strength: HapticStrength = HapticStrength.GENTLE,
) {
    fun play(cue: HapticCue) {
        if (strength == HapticStrength.OFF) return
        val flag = when (cue) {
            HapticCue.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            HapticCue.REJECT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            HapticCue.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            HapticCue.TICK, HapticCue.EDGE_BUMP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        if (!view.performHapticFeedback(flag)) {
            fallbackVibrate(view.context, cue)
        }
    }

    private fun fallbackVibrate(context: Context, cue: HapticCue) {
        val ms = when (cue) {
            HapticCue.CONFIRM, HapticCue.LONG_PRESS -> 24L
            HapticCue.TICK -> 8L
            else -> 14L
        }
        val amp = if (strength == HapticStrength.MEDIUM) 110 else 64
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, amp))
    }
}

val LocalZenkaiHaptics = staticCompositionLocalOf<ZenkaiHaptics?> { null }

@Composable
fun rememberZenkaiHaptics(strength: HapticStrength = HapticStrength.GENTLE): ZenkaiHaptics {
    val view = LocalView.current
    return remember(view, strength) { ZenkaiHaptics(view, strength) }
}
