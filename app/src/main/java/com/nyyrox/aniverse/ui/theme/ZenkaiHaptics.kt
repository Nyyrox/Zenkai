package com.nyyrox.aniverse.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** App-wide haptics. level: 0 off, 1 light, 2 medium, 3 strong. */
object ZenkaiHaptics {
    var level by mutableIntStateOf(2)
        private set
    private var app: Context? = null
    private fun prefs() = app?.getSharedPreferences("zenkai_haptics", Context.MODE_PRIVATE)

    fun create(context: Context): HapticFeedback {
        app = context.applicationContext
        level = prefs()?.getInt("level", 2) ?: 2
        return object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = play()
        }
    }

    fun set(value: Int) {
        level = value
        prefs()?.edit()?.putInt("level", value)?.apply()
        play()
    }

    @Suppress("DEPRECATION")
    fun play() {
        if (level == 0) return
        val vibrator = app?.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val millis = longArrayOf(0, 10, 18, 28)[level]
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) {
                val strength = intArrayOf(0, 60, 140, 255)[level]
                vibrator.vibrate(VibrationEffect.createOneShot(millis, strength))
            } else vibrator.vibrate(millis)
        }
    }
}
