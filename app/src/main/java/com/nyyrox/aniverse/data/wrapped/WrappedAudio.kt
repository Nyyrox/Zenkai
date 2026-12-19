package com.nyyrox.aniverse.data.wrapped

import android.animation.ValueAnimator
import android.content.Context
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import androidx.core.animation.doOnEnd

/**
 * Optional Wrapped audio engine using only built-in MediaPlayer + SoundPool.
 * Looks up lowercase raw assets dynamically so the app compiles and runs cleanly
 * even before audio files are placed in app/src/main/res/raw/:
 *   wrapped.mp3, whoosh.ogg, hit.ogg, tick.ogg, riser.ogg, chime.ogg
 */
class WrappedAudio(context: Context) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var bg: MediaPlayer? = null
    private var pool: SoundPool? = null
    private val sfxMap = mutableMapOf<String, Int>()
    private var vol = 0f
    private var anim: ValueAnimator? = null
    private var muted = false
    private var started = false

    val hasAnyAudio: Boolean
        get() = bg != null || sfxMap.isNotEmpty()

    init {
        val bgRes = rawId("wrapped")
        if (bgRes != 0) {
            runCatching {
                bg = MediaPlayer.create(appContext, bgRes)?.apply {
                    isLooping = true
                    setVolume(0f, 0f)
                }
            }
        }
        val names = listOf("whoosh", "hit", "tick", "riser", "chime")
        val found = names.mapNotNull { name ->
            val id = rawId(name)
            if (id != 0) name to id else null
        }
        if (found.isNotEmpty()) {
            runCatching {
                val p = SoundPool.Builder().setMaxStreams(4).build()
                found.forEach { (k, resId) ->
                    sfxMap[k] = p.load(appContext, resId, 1)
                }
                pool = p
            }
        }
    }

    private fun rawId(name: String): Int =
        appContext.resources.getIdentifier(name, "raw", appContext.packageName)

    private fun fade(to: Float, ms: Long, end: () -> Unit = {}) {
        val player = bg ?: return
        anim?.cancel()
        val target = if (muted) 0f else to
        anim = ValueAnimator.ofFloat(vol, target).apply {
            duration = ms
            addUpdateListener {
                vol = it.animatedValue as Float
                runCatching { player.setVolume(vol, vol) }
            }
            doOnEnd { if (vol == target) end() }
            start()
        }
    }

    fun start() {
        val player = bg ?: return
        if (started) {
            resume()
            return
        }
        started = true
        runCatching {
            player.start()
            fade(0.45f, 700L)
        }
    }

    fun pause() {
        val player = bg ?: return
        fade(0f, 250L) {
            runCatching { if (player.isPlaying) player.pause() }
        }
    }

    fun resume() {
        val player = bg ?: return
        if (!started || muted) return
        runCatching {
            if (!player.isPlaying) player.start()
            fade(0.45f, 280L)
        }
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        val player = bg ?: return
        if (isMuted) {
            fade(0f, 180L)
        } else if (started) {
            runCatching { if (!player.isPlaying) player.start() }
            fade(0.45f, 250L)
        }
    }

    fun play(name: String) {
        if (muted) return
        val sid = sfxMap[name] ?: return
        runCatching { pool?.play(sid, 0.9f, 0.9f, 1, 0, 1f) }
        if (name == "hit" && bg != null && started) {
            // Brief duck under impact for punchy reveal
            fade(0.15f, 90L) {
                main.postDelayed({ if (!muted) fade(0.45f, 550L) }, 450L)
            }
        }
    }

    fun release() {
        main.removeCallbacksAndMessages(null)
        anim?.cancel()
        runCatching { bg?.release() }
        bg = null
        runCatching { pool?.release() }
        pool = null
        sfxMap.clear()
    }
}
