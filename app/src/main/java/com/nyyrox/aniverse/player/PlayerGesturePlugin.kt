package com.nyyrox.aniverse.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PlayerDragMode {
    NONE,
    HORIZONTAL_SEEK,
    VOLUME,
    BRIGHTNESS,
    COLLAPSE_TO_MINI,
    EXPAND_TO_FULLSCREEN,
    PINCH_OR_MULTI
}

data class PlayerDragDecision(
    val locked: Boolean,
    val mode: PlayerDragMode
)

enum class PlayerDoubleTapZone {
    LEFT,
    CENTER,
    RIGHT
}

/**
 * Controller plugin for player Volume and Brightness gestures,
 * hardware volume key notifications, system window brightness adjustment,
 * and unified gesture zone classification across phone and tablet layouts.
 */
object PlayerGesturePlugin {

    fun decideDragGesture(
        startX: Float,
        deltaX: Float,
        deltaYUp: Float,
        containerWidthPx: Float,
        touchSlopPx: Float,
        isFullscreen: Boolean,
        canCollapseToMiniPlayer: Boolean,
        masterEnabled: Boolean,
        volumeEnabled: Boolean,
        brightnessEnabled: Boolean,
        swipeSeekEnabled: Boolean
    ): PlayerDragDecision {
        val absX = abs(deltaX)
        val absY = abs(deltaYUp)
        val deltaYDown = -deltaYUp
        if (absX <= touchSlopPx && absY <= touchSlopPx) {
            return PlayerDragDecision(locked = false, mode = PlayerDragMode.NONE)
        }

        if (!isFullscreen) {
            // Portrait / inline mode: disable horizontal seek, volume, and brightness gestures.
            // Only vertical swipe down (collapse to mini-player) and swipe up (enter fullscreen) are active.
            val isVerticalDominant = absY > touchSlopPx && absY >= absX * 1.1f
            if (!isVerticalDominant) {
                if (absX > touchSlopPx * 1.4f) {
                    return PlayerDragDecision(locked = true, mode = PlayerDragMode.NONE)
                }
                return PlayerDragDecision(locked = false, mode = PlayerDragMode.NONE)
            }
            val mode = when {
                deltaYDown > touchSlopPx && canCollapseToMiniPlayer -> PlayerDragMode.COLLAPSE_TO_MINI
                deltaYUp > touchSlopPx -> PlayerDragMode.EXPAND_TO_FULLSCREEN
                else -> PlayerDragMode.NONE
            }
            return PlayerDragDecision(locked = true, mode = mode)
        }

        // Prioritize horizontal swipe-to-seek across the entire player width when horizontal movement dominates.
        val isHorizontalDominant = absX > touchSlopPx && absX > absY * 1.2f
        if (isHorizontalDominant) {
            val mode = if (masterEnabled && swipeSeekEnabled) {
                PlayerDragMode.HORIZONTAL_SEEK
            } else {
                PlayerDragMode.NONE
            }
            return PlayerDragDecision(locked = true, mode = mode)
        }

        val isVerticalDominant = absY > touchSlopPx && absY >= absX * 1.1f
        val forceDiagonalTieBreak = maxOf(absX, absY) > touchSlopPx * 1.6f
        if (!isVerticalDominant && !forceDiagonalTieBreak) {
            return PlayerDragDecision(locked = false, mode = PlayerDragMode.NONE)
        }
        if (forceDiagonalTieBreak && absX > absY) {
            val mode = if (masterEnabled && swipeSeekEnabled) {
                PlayerDragMode.HORIZONTAL_SEEK
            } else {
                PlayerDragMode.NONE
            }
            return PlayerDragDecision(locked = true, mode = mode)
        }

        val xFrac = if (containerWidthPx > 0f) (startX / containerWidthPx).coerceIn(0f, 1f) else 0.5f
        val collapseActive = !isFullscreen && canCollapseToMiniPlayer
        val mode = if (!collapseActive) {
            // In fullscreen (or when mini-player collapse is unavailable), use clean 50/50 side zones.
            if (xFrac < 0.5f) {
                if (masterEnabled && brightnessEnabled) PlayerDragMode.BRIGHTNESS else PlayerDragMode.NONE
            } else {
                if (masterEnabled && volumeEnabled) PlayerDragMode.VOLUME else PlayerDragMode.NONE
            }
        } else {
            // In non-fullscreen / split mode, left & right handle brightness/volume (both up & down);
            // center downward swipe collapses to the mini-player without hijacking side gestures.
            when {
                xFrac < 0.36f -> when {
                    masterEnabled && brightnessEnabled -> PlayerDragMode.BRIGHTNESS
                    deltaYDown > touchSlopPx -> PlayerDragMode.COLLAPSE_TO_MINI
                    else -> PlayerDragMode.NONE
                }
                xFrac > 0.64f -> when {
                    masterEnabled && volumeEnabled -> PlayerDragMode.VOLUME
                    deltaYDown > touchSlopPx -> PlayerDragMode.COLLAPSE_TO_MINI
                    else -> PlayerDragMode.NONE
                }
                else -> if (deltaYDown > touchSlopPx) {
                    PlayerDragMode.COLLAPSE_TO_MINI
                } else {
                    PlayerDragMode.NONE
                }
            }
        }
        return PlayerDragDecision(locked = true, mode = mode)
    }

    fun classifyDoubleTapZone(startX: Float, containerWidthPx: Float): PlayerDoubleTapZone {
        val xFrac = if (containerWidthPx > 0f) (startX / containerWidthPx).coerceIn(0f, 1f) else 0.5f
        return when {
            xFrac < 0.42f -> PlayerDoubleTapZone.LEFT
            xFrac > 0.58f -> PlayerDoubleTapZone.RIGHT
            else -> PlayerDoubleTapZone.CENTER
        }
    }

    object VolumeNotifier {
        var isPlayerActive: Boolean = false
        var onVolumeChanged: ((Float) -> Unit)? = null
    }

    fun findActivity(context: Context): Activity? {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    fun getVolumeFraction(context: Context): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return if (max > 0) cur.toFloat() / max.toFloat() else 0f
    }

    fun setVolumeFraction(context: Context, fraction: Float) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    fun adjustVolumeByStep(context: Context, stepDelta: Int): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val target = (cur + stepDelta).coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return if (max > 0) target.toFloat() / max.toFloat() else 0f
    }

    fun getBrightnessFraction(activity: Activity?): Float {
        val lp = activity?.window?.attributes ?: return 0.5f
        return if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness.coerceIn(0.01f, 1.0f)
    }

    fun setBrightnessFraction(activity: Activity?, fraction: Float) {
        val act = activity ?: return
        val safeFrac = fraction.coerceIn(0.01f, 1.0f)
        val lp = act.window.attributes
        lp.screenBrightness = safeFrac
        act.window.attributes = lp
    }
}
