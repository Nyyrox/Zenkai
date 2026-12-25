package com.nyyrox.aniverse.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Global low-intensity tactile haptics for Zenkai.
 * Provides subtle, refined feedback (tick) for player controls, poster clicks,
 * mini-player handoff, volume limits, and setting changes.
 */
object AppHaptics {

    /**
     * Subtle, very low intensity tick vibration.
     */
    fun tick(context: Context?) {
        if (context == null) return
        val lvl = com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level
        if (lvl <= 0) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator ?: (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            val safeLvl = lvl.coerceIn(1, 3)
            val millis = longArrayOf(0L, 10L, 18L, 28L)[safeLvl]
            val strength = intArrayOf(0, 60, 140, 255)[safeLvl]

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(millis, strength))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(millis)
            }
        } catch (_: Throwable) {}
    }

    /**
     * View-based haptic tick fallback.
     */
    fun viewTick(view: View?) {
        if (view == null) return
        if (com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level <= 0) return
        tick(view.context)
    }
}
