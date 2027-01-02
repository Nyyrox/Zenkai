package com.nyyrox.aniverse.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** App-wide haptics & motion. level: 0 off, 1 light, 2 medium, 3 strong. */
object ZenkaiHaptics {
    var level by mutableIntStateOf(2)
        private set
    var reduceMotion by mutableStateOf(false)
        private set
    private var app: Context? = null
    private fun prefs() = app?.getSharedPreferences("zenkai_haptics", Context.MODE_PRIVATE)

    fun create(context: Context): HapticFeedback {
        app = context.applicationContext
        val p = prefs()
        level = (p?.getInt("level", 2) ?: 2).coerceIn(0, 3)
        reduceMotion = p?.getBoolean("reduce_motion", false) ?: false
        return object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                // Ignore passive TextHandleMove ticks from Material Sliders updating during playback;
                // explicit user interactions call AppHaptics.tick / ZenkaiHaptics.play directly.
                if (hapticFeedbackType == HapticFeedbackType.LongPress) {
                    play()
                }
            }
        }
    }

    fun set(value: Int) {
        val safe = value.coerceIn(0, 3)
        level = safe
        prefs()?.edit()?.putInt("level", safe)?.apply()
        play()
    }

    fun updateReduceMotion(enabled: Boolean) {
        reduceMotion = enabled
        prefs()?.edit()?.putBoolean("reduce_motion", enabled)?.apply()
    }

    @Suppress("DEPRECATION")
    fun play() {
        val safeLvl = level.coerceIn(0, 3)
        if (safeLvl == 0) return
        val vibrator = app?.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val millis = longArrayOf(0, 10, 18, 28)[safeLvl]
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) {
                val strength = intArrayOf(0, 60, 140, 255)[safeLvl]
                vibrator.vibrate(VibrationEffect.createOneShot(millis, strength))
            } else vibrator.vibrate(millis)
        }
    }
}
