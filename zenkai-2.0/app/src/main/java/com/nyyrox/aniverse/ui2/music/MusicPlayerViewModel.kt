package com.nyyrox.aniverse.ui2.music

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.data.music.AudioCandidate
import com.nyyrox.aniverse.data.music.AudioSource
import com.nyyrox.aniverse.data.music.AudioSourceResolver
import com.nyyrox.aniverse.data.music.LyricsRepository
import com.nyyrox.aniverse.data.music.LyricsResult
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.ui2.player.PlaybackNotificationHelper
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.settings.MusicQualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MusicRepeatMode { OFF, ALL, ONE }

fun upgradeMusicArtUrl(url: String?, targetSize: Int = 1080): String? {
    if (url.isNullOrBlank()) return url
    return when {
        url.contains("googleusercontent.com") -> url
            .replace(Regex("""=w\d+-h\d+[^&]*"""), "=w$targetSize-h$targetSize-l90-rj")
            .replace(Regex("""=s\d+[^&]*"""), "=s$targetSize")
        url.contains("ytimg.com") -> url
            .replace("/hqdefault.jpg", "/maxresdefault.jpg")
            .replace("/mqdefault.jpg", "/sddefault.jpg")
        else -> url
    }
}

@Immutable
data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val imageUrl: String?,
    val durationSeconds: Int? = null,
) {
    val highResImageUrl: String? get() = upgradeMusicArtUrl(imageUrl, 1080)

    fun toSongItem(): SongItem = SongItem(
        id = id,
        title = title,
        thumbnail = highResImageUrl.orEmpty(),
        artists = listOf(ArtistRef(name = artist, id = "")),
        album = null,
        durationSeconds = durationSeconds,
    )
}

@Immutable
data class MusicPlayerState(
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isResolving: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeCandidate: AudioCandidate? = null,
    val candidates: List<AudioCandidate> = emptyList(),
    val lyricsOptions: List<LyricsResult> = emptyList(),
    val selectedLyricsIndex: Int = 0,
    val lyricsLoading: Boolean = false,
    val showLyrics: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.OFF,
    val isExpanded: Boolean = false,
    val errorMessage: String? = null,
    val washTop: Color = Color(0xFF1F1F1F),
    val washDominant: Color = Color(0xFF101010),
    val sourcePriority: List<AudioSource> = AudioSource.defaultPriority,
    val qualityOption: MusicQualityOption = MusicQualityOption.AUTO,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerMinutes: Int? = null,
) {
    val activeLyrics: LyricsResult?
        get() = lyricsOptions.getOrNull(selectedLyricsIndex) ?: lyricsOptions.firstOrNull()

    val hasTrack: Boolean get() = currentTrack != null

    val qualityBadge: String?
        get() = activeCandidate?.let { c ->
            when (c.audioSource) {
                AudioSource.MONOCHROME -> "FLAC"
                AudioSource.JIOSAAVN -> "${c.bitrateKbps} kbps M4A"
                AudioSource.INNERTUBEX -> if (c.mimeType.contains("opus", true)) "${c.bitrateKbps} kbps Opus" else "${c.bitrateKbps} kbps M4A"
                AudioSource.YOUTUBE_IOS -> "${c.bitrateKbps} kbps"
                AudioSource.YOUTUBE_FALLBACK -> "HLS"
            }
        }
}

class MusicPlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext: Context = application.applicationContext
    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var resolveJob: Job? = null
    private var lyricsJob: Job? = null
    private var progressJob: Job? = null
    private var washJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var preloadJob: Job? = null
    private val preloadedCandidates = java.util.concurrent.ConcurrentHashMap<String, List<AudioCandidate>>()
    private var candidateIndex = 0

    init {
        MonochromeSessionManager.init(appContext)
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { exo ->
                exo.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                        val t = _state.value.currentTrack
                        if (t != null) {
                            PlaybackNotificationHelper.show(appContext, t.title, t.artist, isPlaying)
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val buffering = playbackState == Player.STATE_BUFFERING
                        val dur = exo.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                        _state.update {
                            it.copy(
                                isBuffering = buffering,
                                durationMs = if (dur > 0L) dur else it.durationMs,
                            )
                        }
                        if (playbackState == Player.STATE_ENDED) {
                            handleTrackEnded()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val nextIdx = candidateIndex + 1
                        val list = _state.value.candidates
                        if (nextIdx < list.size) {
                            candidateIndex = nextIdx
                            playCandidate(list[nextIdx])
                        } else {
                            _state.update {
                                it.copy(
                                    isBuffering = false,
                                    isResolving = false,
                                    isPlaying = false,
                                    errorMessage = "Couldn't play this track. Tap to retry.",
                                )
                            }
                        }
                    }
                })
                player = exo
                startProgressLoop()
            }
    }

    fun applySettings(quality: MusicQualityOption, priorityIds: List<String>) {
        _state.update {
            it.copy(
                qualityOption = quality,
                sourcePriority = AudioSource.fromIds(priorityIds),
            )
        }
    }

    fun playSearchItem(item: SearchItem, queue: List<SearchItem> = emptyList(), expand: Boolean = true) {
        val track = MusicTrack(
            id = item.id,
            title = item.title,
            artist = item.subtitle.ifBlank { "Music" },
            imageUrl = upgradeMusicArtUrl(item.imageUrl, 1080),
        )
        val mappedQueue = if (queue.isNotEmpty()) {
            queue.map {
                MusicTrack(
                    id = it.id,
                    title = it.title,
                    artist = it.subtitle.ifBlank { "Music" },
                    imageUrl = upgradeMusicArtUrl(it.imageUrl, 1080),
                )
            }
        } else {
            listOf(track)
        }
        val idx = mappedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playTrack(mappedQueue[idx], mappedQueue, idx, expand = expand)
    }

    fun playTrack(
        track: MusicTrack,
        queue: List<MusicTrack> = _state.value.queue.ifEmpty { listOf(track) },
        queueIndex: Int = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0),
        expand: Boolean = _state.value.isExpanded,
    ) {
        resolveJob?.cancel()
        lyricsJob?.cancel()
        washJob?.cancel()
        candidateIndex = 0

        _state.update {
            it.copy(
                currentTrack = track,
                queue = queue,
                queueIndex = queueIndex,
                isResolving = true,
                isBuffering = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = (track.durationSeconds ?: 0) * 1000L,
                activeCandidate = null,
                candidates = emptyList(),
                lyricsOptions = emptyList(),
                selectedLyricsIndex = 0,
                lyricsLoading = true,
                errorMessage = null,
                isExpanded = expand,
            )
        }

        PlaybackNotificationHelper.show(appContext, track.title, track.artist, true)
        extractWash(track.imageUrl)
        fetchLyrics(track)

        resolveJob = viewModelScope.launch {
            val quality = when (_state.value.qualityOption) {
                MusicQualityOption.AUTO -> AudioQuality.HIGH
                MusicQualityOption.HIGH -> AudioQuality.HIGH
                MusicQualityOption.LOSSLESS -> AudioQuality.HIGH
            }
            val cached = preloadedCandidates[track.id]
            val candidates = if (!cached.isNullOrEmpty()) {
                cached
            } else {
                runCatching {
                    AudioSourceResolver.resolveCandidates(
                        song = track.toSongItem(),
                        quality = quality,
                        innerTubeExtractor = MusicRepository.innerTubeExtractor,
                        client = MusicRepository.okHttpClient,
                        sourcePriority = _state.value.sourcePriority,
                        prewarmIfNeeded = true,
                    )
                }.getOrDefault(emptyList())
            }

            if (candidates.isEmpty()) {
                _state.update {
                    it.copy(
                        isResolving = false,
                        isBuffering = false,
                        errorMessage = "No playable audio source found.",
                    )
                }
                return@launch
            }
            preloadedCandidates[track.id] = candidates
            _state.update { it.copy(candidates = candidates, isResolving = false) }
            candidateIndex = 0
            playCandidate(candidates.first())

            // Preload next track + partially preload the 2nd upcoming track for instant skips
            preloadUpcoming(queue, queueIndex, quality)
        }
    }

    private fun preloadUpcoming(queue: List<MusicTrack>, currentIndex: Int, quality: AudioQuality) {
        preloadJob?.cancel()
        val next1 = queue.getOrNull(currentIndex + 1)
        val next2 = queue.getOrNull(currentIndex + 2)
        if (next1 == null && next2 == null) return
        preloadJob = viewModelScope.launch(Dispatchers.IO) {
            listOfNotNull(next1, next2).forEachIndexed { idx, upcoming ->
                if (preloadedCandidates.containsKey(upcoming.id)) return@forEachIndexed
                val resolved = runCatching {
                    AudioSourceResolver.resolveCandidates(
                        song = upcoming.toSongItem(),
                        quality = quality,
                        innerTubeExtractor = MusicRepository.innerTubeExtractor,
                        client = MusicRepository.okHttpClient,
                        sourcePriority = _state.value.sourcePriority,
                        prewarmIfNeeded = (idx == 0),
                    )
                }.getOrDefault(emptyList())
                if (resolved.isNotEmpty()) {
                    preloadedCandidates[upcoming.id] = resolved
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun playCandidate(candidate: AudioCandidate) {
        val exo = ensurePlayer()
        _state.update { it.copy(activeCandidate = candidate, errorMessage = null, isBuffering = true) }

        val okFactory = OkHttpDataSource.Factory(MusicRepository.okHttpClient).apply {
            if (candidate.headers.isNotEmpty()) {
                setDefaultRequestProperties(candidate.headers)
            }
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(appContext, okFactory))
        val mediaItem = MediaItem.Builder()
            .setUri(candidate.url)
            .apply {
                if (candidate.mimeType.isNotBlank()) setMimeType(candidate.mimeType)
            }
            .build()

        exo.setMediaSource(mediaSourceFactory.createMediaSource(mediaItem))
        exo.prepare()
        exo.playWhenReady = true
    }

    fun selectCandidate(candidate: AudioCandidate) {
        val idx = _state.value.candidates.indexOf(candidate)
        if (idx < 0) return
        val resumePos = player?.currentPosition ?: 0L
        candidateIndex = idx
        playCandidate(candidate)
        if (resumePos > 0L) player?.seekTo(resumePos)
    }

    fun retryCurrent() {
        val track = _state.value.currentTrack ?: return
        playTrack(track, _state.value.queue, _state.value.queueIndex, _state.value.isExpanded)
    }

    fun togglePlayPause() {
        val exo = player ?: run {
            retryCurrent()
            return
        }
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_IDLE) {
                retryCurrent()
            } else {
                exo.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        player?.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun next() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        val nextIdx = if (s.shuffle && s.queue.size > 1) {
            (s.queue.indices - s.queueIndex).random()
        } else {
            (s.queueIndex + 1) % s.queue.size
        }
        playTrack(s.queue[nextIdx], s.queue, nextIdx, s.isExpanded)
    }

    fun prev() {
        val s = _state.value
        if (s.positionMs > 4_000L) {
            seekTo(0L)
            return
        }
        if (s.queue.isEmpty()) return
        val prevIdx = if (s.queueIndex - 1 >= 0) s.queueIndex - 1 else s.queue.lastIndex
        playTrack(s.queue[prevIdx], s.queue, prevIdx, s.isExpanded)
    }

    private fun handleTrackEnded() {
        when (_state.value.repeatMode) {
            MusicRepeatMode.ONE -> {
                seekTo(0L)
                player?.play()
            }
            MusicRepeatMode.ALL -> next()
            MusicRepeatMode.OFF -> {
                val s = _state.value
                if (s.queueIndex + 1 < s.queue.size) next() else _state.update { it.copy(isPlaying = false) }
            }
        }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
    }

    fun cycleRepeat() {
        _state.update {
            val next = when (it.repeatMode) {
                MusicRepeatMode.OFF -> MusicRepeatMode.ALL
                MusicRepeatMode.ALL -> MusicRepeatMode.ONE
                MusicRepeatMode.ONE -> MusicRepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun toggleLyrics() {
        _state.update { it.copy(showLyrics = !it.showLyrics) }
    }

    fun selectLyricsOption(index: Int) {
        _state.update { it.copy(selectedLyricsIndex = index.coerceIn(0, (it.lyricsOptions.size - 1).coerceAtLeast(0))) }
    }

    fun playNext(track: MusicTrack) {
        _state.update { s ->
            if (!s.hasTrack) {
                return@update s
            }
            val mutable = s.queue.toMutableList()
            val insertAt = (s.queueIndex + 1).coerceIn(0, mutable.size)
            mutable.add(insertAt, track)
            s.copy(queue = mutable)
        }
        if (!_state.value.hasTrack) {
            playTrack(track, listOf(track), 0, expand = false)
        }
    }

    fun addToQueue(track: MusicTrack) {
        if (!_state.value.hasTrack) {
            playTrack(track, listOf(track), 0, expand = false)
            return
        }
        _state.update { s -> s.copy(queue = s.queue + track) }
    }

    fun removeFromQueue(index: Int) {
        _state.update { s ->
            if (index !in s.queue.indices || index == s.queueIndex) return@update s
            val mutable = s.queue.toMutableList().apply { removeAt(index) }
            val nextIdx = if (index < s.queueIndex) s.queueIndex - 1 else s.queueIndex
            s.copy(queue = mutable, queueIndex = nextIdx)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val s = _state.value
        val target = s.queue.getOrNull(index) ?: return
        playTrack(target, s.queue, index, s.isExpanded)
    }

    fun clearUpcomingQueue() {
        _state.update { s ->
            val current = s.currentTrack ?: return@update s
            s.copy(queue = listOf(current), queueIndex = 0)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        player?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        _state.update { it.copy(sleepTimerMinutes = minutes) }
        if (minutes != null && minutes > 0) {
            sleepTimerJob = viewModelScope.launch {
                delay(minutes * 60_000L)
                player?.pause()
                _state.update { it.copy(sleepTimerMinutes = null) }
            }
        }
    }

    fun expand() {
        if (_state.value.hasTrack) {
            _state.update { it.copy(isExpanded = true) }
        }
    }

    fun collapse() {
        _state.update { it.copy(isExpanded = false) }
    }

    fun dismiss() {
        resolveJob?.cancel()
        lyricsJob?.cancel()
        washJob?.cancel()
        player?.stop()
        player?.clearMediaItems()
        PlaybackNotificationHelper.dismiss(appContext)
        _state.update {
            MusicPlayerState(
                sourcePriority = it.sourcePriority,
                qualityOption = it.qualityOption,
            )
        }
    }

    private fun fetchLyrics(track: MusicTrack) {
        lyricsJob = viewModelScope.launch {
            runCatching {
                LyricsRepository.fetchAll(
                    innerTube = MusicRepository.innerTube,
                    httpClient = MusicRepository.okHttpClient,
                    videoId = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = null,
                    durationSeconds = track.durationSeconds,
                    onUpdate = { list ->
                        _state.update { it.copy(lyricsOptions = list, lyricsLoading = false) }
                    },
                )
            }
            _state.update { it.copy(lyricsLoading = false) }
        }
    }

    private fun extractWash(imageUrl: String?) {
        if (imageUrl.isNullOrBlank()) {
            _state.update { it.copy(washTop = Color(0xFF1F1F1F), washDominant = Color(0xFF101010)) }
            return
        }
        washJob = viewModelScope.launch(Dispatchers.IO) {
            val loader = ImageLoader(appContext)
            val request = ImageRequest.Builder(appContext)
                .data(imageUrl)
                .size(160)
                .build()
            val result = runCatching { loader.execute(request) }.getOrNull()
            val bmp = (result as? SuccessResult)?.image?.toBitmap()
                ?.copy(Bitmap.Config.ARGB_8888, false)
                ?: return@launch
            val palette = Palette.from(bmp).maximumColorCount(8).generate()
            val rawDominant = palette.getDarkMutedColor(palette.getDominantColor(0xFF1F1F1F.toInt()))
            val rawVibrant = palette.getMutedColor(rawDominant)
            val top = Color(ColorUtils.blendARGB(rawVibrant, 0xFF000000.toInt(), 0.45f))
            val dom = Color(ColorUtils.blendARGB(rawDominant, 0xFF000000.toInt(), 0.65f))
            withContext(Dispatchers.Main) {
                _state.update { it.copy(washTop = top, washDominant = dom) }
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val exo = player
                if (exo != null && _state.value.hasTrack) {
                    val pos = exo.currentPosition.coerceAtLeast(0L)
                    val dur = exo.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _state.value.durationMs
                    _state.update {
                        if (it.positionMs != pos || it.durationMs != dur) {
                            it.copy(positionMs = pos, durationMs = dur)
                        } else it
                    }
                }
                delay(250L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        progressJob?.cancel()
        resolveJob?.cancel()
        lyricsJob?.cancel()
        washJob?.cancel()
        player?.release()
        player = null
        PlaybackNotificationHelper.dismiss(appContext)
    }
}
