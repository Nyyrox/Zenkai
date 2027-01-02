package com.nyyrox.aniverse.data.wrapped

import android.animation.ValueAnimator
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.animation.doOnEnd
import com.nyyrox.aniverse.data.music.MusicRepository

/**
 * Wrapped audio engine using built-in MediaPlayer + SoundPool + ValueAnimator.
 * Looks up lowercase raw assets dynamically so builds succeed even before files
 * are dropped into app/src/main/res/raw/:
 *   bed.mp3, beat.mp3, whoosh.ogg, hit.ogg, tick.ogg, riser.ogg, chime.ogg, shutter.ogg
 */
class WrappedAudio(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val main = Handler(Looper.getMainLooper())

    private var bed: MediaPlayer? = null
    private var beat: MediaPlayer? = null
    private var pool: SoundPool? = null
    private val sfxMap = mutableMapOf<String, Int>()

    private var bedVol = 0f
    private var beatVol = 0f
    private var bedAnim: ValueAnimator? = null
    private var beatAnim: ValueAnimator? = null

    private var activeTrack: String = "none" // "none" | "bed" | "beat"
    private var started = false
    private var released = false
    private var focusRequest: AudioFocusRequest? = null

    var isMuted: Boolean = prefs.getBoolean(KEY_MUTED, false)
        private set

    val hasAnyAudio: Boolean
        get() = bed != null || beat != null || sfxMap.isNotEmpty()

    init {
        val bedId = rawId("bed")
        if (bedId != 0) {
            runCatching {
                bed = MediaPlayer.create(appContext, bedId)?.apply {
                    isLooping = true
                    setVolume(0f, 0f)
                }
            }
        }
        val beatId = rawId("beat")
        if (beatId != 0) {
            runCatching {
                beat = MediaPlayer.create(appContext, beatId)?.apply {
                    isLooping = true
                    setVolume(0f, 0f)
                }
            }
        }
        val names = listOf("whoosh", "hit", "tick", "riser", "chime", "shutter")
        val found = names.mapNotNull { n ->
            val id = rawId(n)
            if (id != 0) n to id else null
        }
        if (found.isNotEmpty()) {
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val p = SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(attrs)
                    .build()
                found.forEach { (k, resId) -> sfxMap[k] = p.load(appContext, resId, 1) }
                pool = p
            }
        }
    }

    private fun rawId(name: String): Int =
        appContext.resources.getIdentifier(name, "raw", appContext.packageName)

    private fun requestFocusAndPauseAppMusic() {
        runCatching { MusicRepository.pausePlayback() }
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .build()
            focusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(null) }
        }
    }

    private fun fadeBed(to: Float, ms: Long, end: () -> Unit = {}) {
        val player = bed ?: return
        if (released) return
        bedAnim?.cancel()
        val target = if (isMuted) 0f else to
        bedAnim = ValueAnimator.ofFloat(bedVol, target).apply {
            duration = ms
            addUpdateListener {
                if (released) return@addUpdateListener
                bedVol = it.animatedValue as Float
                runCatching { player.setVolume(bedVol, bedVol) }
            }
            doOnEnd { if (!released && bedVol == target) end() }
            start()
        }
    }

    private fun fadeBeat(to: Float, ms: Long, end: () -> Unit = {}) {
        val player = beat ?: return
        if (released) return
        beatAnim?.cancel()
        val target = if (isMuted) 0f else to
        beatAnim = ValueAnimator.ofFloat(beatVol, target).apply {
            duration = ms
            addUpdateListener {
                if (released) return@addUpdateListener
                beatVol = it.animatedValue as Float
                runCatching { player.setVolume(beatVol, beatVol) }
            }
            doOnEnd { if (!released && beatVol == target) end() }
            start()
        }
    }

    fun start() {
        if (released) return
        requestFocusAndPauseAppMusic()
        if (started) {
            resume()
            return
        }
        started = true
        activeTrack = "bed"
        bed?.let { p ->
            runCatching {
                if (!p.isPlaying) p.start()
                fadeBed(0.5f, 700L)
            }
        }
    }

    /**
     * Adjusts music bed/beat cleanly for the active slide.
     * - Slides 1-3: bed at 0.5
     * - Slide 4+: crossfade bed -> beat over 1.5s (not layered)
     * - PERSONA: beat to 0 for 500ms, hit, beat back to 0.5
     * - SUMMARY: beat to 0.3
     */
    fun onSlideChanged(slide: WrappedSlideType, slideIndex: Int) {
        if (released || !started) return
        when (slide) {
            WrappedSlideType.INTRO,
            WrappedSlideType.TOTAL_TIME,
            WrappedSlideType.TOP_MEDIUM -> {
                if (activeTrack != "bed") {
                    activeTrack = "bed"
                    fadeBeat(0f, 600L) { runCatching { beat?.pause() } }
                    bed?.let { p ->
                        runCatching { if (!p.isPlaying) p.start() }
                        fadeBed(0.5f, 600L)
                    }
                } else {
                    fadeBed(0.5f, 350L)
                }
            }

            WrappedSlideType.PERSONA -> {
                ensureBeatPlaying(crossfadeFromBed = activeTrack == "bed")
                // Silence drop 500ms -> hit -> back to 0.5
                fadeBeat(0f, 120L) {
                    main.postDelayed({
                        if (released) return@postDelayed
                        playSfxOnly("hit")
                        main.postDelayed({
                            if (!released) fadeBeat(0.5f, 550L)
                        }, 180L)
                    }, 500L)
                }
                return
            }

            WrappedSlideType.SUMMARY -> {
                ensureBeatPlaying(crossfadeFromBed = activeTrack == "bed")
                fadeBeat(0.3f, 700L)
            }

            else -> {
                if (slideIndex >= 3 || slide == WrappedSlideType.ANIME) {
                    ensureBeatPlaying(crossfadeFromBed = activeTrack == "bed")
                    fadeBeat(0.5f, 600L)
                }
            }
        }
        play(slide.sfx)
    }

    private fun ensureBeatPlaying(crossfadeFromBed: Boolean) {
        activeTrack = "beat"
        val beatPlayer = beat ?: return
        runCatching { if (!beatPlayer.isPlaying) beatPlayer.start() }
        if (crossfadeFromBed && bed != null) {
            fadeBed(0f, 1500L) { runCatching { bed?.pause() } }
            fadeBeat(0.5f, 1500L)
        }
    }

    private fun playSfxOnly(name: String) {
        if (released || isMuted) return
        val sid = sfxMap[name] ?: return
        runCatching { pool?.play(sid, 0.95f, 0.95f, 1, 0, 1f) }
    }

    fun play(name: String) {
        if (released || isMuted) return
        playSfxOnly(name)
        if (name == "hit" && activeTrack == "beat" && started) {
            fadeBeat(0.2f, 90L) {
                main.postDelayed({
                    if (!released && activeTrack == "beat" && !isMuted) {
                        fadeBeat(0.5f, 500L)
                    }
                }, 500L)
            }
        }
    }

    fun pause() {
        if (released) return
        fadeBed(0f, 250L) { runCatching { if (bed?.isPlaying == true) bed?.pause() } }
        fadeBeat(0f, 250L) { runCatching { if (beat?.isPlaying == true) beat?.pause() } }
    }

    fun resume() {
        if (released || !started || isMuted) return
        if (activeTrack == "beat") {
            beat?.let { p ->
                runCatching { if (!p.isPlaying) p.start() }
                fadeBeat(0.5f, 280L)
            }
        } else {
            bed?.let { p ->
                runCatching { if (!p.isPlaying) p.start() }
                fadeBed(0.5f, 280L)
            }
        }
    }

    fun fadeOutOnExit(onDone: () -> Unit = {}) {
        if (released) {
            onDone()
            return
        }
        main.removeCallbacksAndMessages(null)
        fadeBed(0f, 600L) { runCatching { bed?.pause() } }
        fadeBeat(0f, 600L) { runCatching { beat?.pause() } }
        main.postDelayed({ onDone() }, 600L)
    }

    fun toggleMute(): Boolean {
        isMuted = !isMuted
        prefs.edit().putBoolean(KEY_MUTED, isMuted).apply()
        if (isMuted) {
            fadeBed(0f, 180L)
            fadeBeat(0f, 180L)
        } else if (started) {
            resume()
        }
        return isMuted
    }

    fun release() {
        if (released) return
        released = true
        main.removeCallbacksAndMessages(null)
        bedAnim?.cancel()
        beatAnim?.cancel()
        runCatching { bed?.release() }
        runCatching { beat?.release() }
        runCatching { pool?.release() }
        bed = null
        beat = null
        pool = null
        sfxMap.clear()
        abandonFocus()
    }

    companion object {
        private const val PREFS_NAME = "zenkai_wrapped_prefs"
        private const val KEY_MUTED = "wrapped_muted"
    }
}
