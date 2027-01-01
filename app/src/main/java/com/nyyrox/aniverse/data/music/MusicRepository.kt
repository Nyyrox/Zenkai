package com.nyyrox.aniverse.data.music

import android.content.Context
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import com.metrolist.innertubex.InnerTube
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.pages.AlbumPage
import com.metrolist.innertubex.pages.AlbumRef
import com.metrolist.innertubex.pages.ArtistItem
import com.metrolist.innertubex.pages.ArtistPage
import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.ItemsPage
import com.metrolist.innertubex.pages.PageContinuation
import com.metrolist.innertubex.pages.PlaylistPage
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SearchPage
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.albumPage
import com.metrolist.innertubex.pages.artistPage
import com.metrolist.innertubex.pages.browsePage
import com.metrolist.innertubex.pages.charts
import com.metrolist.innertubex.pages.home
import com.metrolist.innertubex.pages.lyricsForVideo
import com.metrolist.innertubex.pages.moodsAndGenres
import com.metrolist.innertubex.pages.moreSearchResults
import com.metrolist.innertubex.pages.moreSections
import com.metrolist.innertubex.pages.playlistPage
import com.metrolist.innertubex.pages.searchPage
import com.metrolist.innertubex.pages.watchQueue
import com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor
import com.nyyrox.aniverse.service.ActivePlayerHolder
import com.nyyrox.aniverse.service.PlayerNotificationService
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MusicPlaylist(
    val id: String,
    val name: String,
    val songs: List<SongItem> = emptyList(),
)

data class MusicPlayerState(
    val currentSong: SongItem? = null,
    val queue: List<SongItem> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null,
    val audioQuality: AudioQuality = AudioQuality.AUTO,
    val extraMotionEffects: Boolean = true,
    val autoPlayRelated: Boolean = true,
    val recentSongs: List<SongItem> = emptyList(),
    val favoriteSongs: List<SongItem> = emptyList(),
    val playlists: List<MusicPlaylist> = emptyList(),
    val followedArtists: List<ArtistItem> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val topArtist: String? = null,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val sleepTimerRemainingSec: Int? = null,
    val playbackSpeed: Float = 1.0f,
    val videoAvailable: Boolean = false,
    val isVideoMode: Boolean = false,
    val isCanvasMode: Boolean = false,
    val canvasUrl: String? = null,
    val videoAspect: Float = 16f / 9f,
    val lastSlideDirection: Int = 1,
    val lyrics: String? = null,
    val syncedLyrics: List<SyncedLyricLine> = emptyList(),
    val lyricsSource: String? = null,
    val lyricsOptions: List<LyricsResult> = emptyList(),
    val isLyricsLoading: Boolean = false,
    val mobileQuality: AudioQuality = AudioQuality.AUTO,
    val flags: Map<MusicFlag, Boolean> = emptyMap(),
    val sourcePriority: List<AudioSource> = AudioSource.defaultPriority,
    val activeSources: List<AudioCandidate> = emptyList(),
    val currentAudioSource: AudioCandidate? = null,
    val videoVariants: List<com.nyyrox.aniverse.data.extractor.TrailerQualityVariant> = emptyList(),
    val selectedVideoQualityLabel: String = "Auto",
    val playerDesign: MusicPlayerDesign = MusicPlayerDesign.CANVAS,
    val audioEffectMode: AudioEffectMode = AudioEffectMode.NORMAL,
    val eqEnabled: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val audioDetails: MusicAudioDetails = MusicAudioDetails(),
)

object MusicRepository {
    private const val PREFS_NAME = "zenkai_music_prefs"
    private const val KEY_QUALITY = "audio_quality"
    private const val KEY_MOTION_EFFECTS = "extra_motion_effects"
    private const val KEY_AUTO_QUEUE = "auto_play_related"
    private const val KEY_RECENT_SONGS = "recent_songs_json"
    private const val KEY_ARTIST_COUNTS = "artist_counts_json"
    private const val KEY_MOBILE_QUALITY = "audio_quality_mobile"
    private const val KEY_FAVORITES = "favorite_songs_json"
    private const val KEY_PLAYLISTS = "playlists_json"
    private const val KEY_FOLLOWED_ARTISTS = "followed_artists_json"
    private const val KEY_SEARCH_HISTORY = "search_history_json"
    private const val KEY_SOURCE_PRIORITY = "audio_source_priority"
    private const val KEY_PLAYER_DESIGN = "player_design"
    private const val KEY_AUDIO_EFFECT = "audio_effect_mode"
    private const val KEY_EQ_ENABLED = "eq_enabled"
    private const val KEY_EQ_PRESET = "eq_preset"
    private const val KEY_EQ_BANDS = "eq_bands_mb"
    private const val FLAG_PREFIX = "flag_"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val ktorClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 20_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    private val innerTube: InnerTube by lazy {
        InnerTube(httpClient = ktorClient)
    }

    private val cipherService: YouTubeCipherService by lazy {
        YouTubeCipherService(httpClient = ktorClient)
    }

    private val configParser: YtConfigParserImpl by lazy {
        YtConfigParserImpl(
            httpClient = ktorClient,
            innerTube = innerTube,
            cipherService = cipherService,
        )
    }

    private val extractor: InnerTubeExtractor by lazy {
        InnerTubeExtractor(
            configParser = configParser,
            cipherService = cipherService,
            innerTube = innerTube,
        )
    }

    private val okHttpBase: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /** Shared OkHttp client (used by the downloader). */
    val httpClient: OkHttpClient get() = okHttpBase

    private var appContext: Context? = null
    private var exoPlayer: ExoPlayer? = null
    private var canvasLoopPlayer: ExoPlayer? = null
    val canvasPlayer: ExoPlayer? get() = canvasLoopPlayer
    private val canvasUrlCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Map<String, String>>>()
    private val canvasUrlMisses = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private var canvasJob: Job? = null
    private var audioEqualizer: Equalizer? = null
    private var audioReverb: PresetReverb? = null
    private var audioBassBoost: BassBoost? = null
    private var audioVirtualizer: Virtualizer? = null
    private val spatial8dProcessor = Spatial8DAudioProcessor()
    private var attachedAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var playJob: Job? = null
    private var progressJob: Job? = null
    private var sleepTimerEndEpochMs: Long? = null
    private var lastAudioUrl: String? = null
    private var lastVideoUrl: String? = null
    private var lastHeaders: Map<String, String> = emptyMap()
    private var activeAudioCandidates: List<AudioCandidate> = emptyList()
    private var activeCandidateIndex: Int = 0
    private var activeSongId: String? = null
    private var didFreshRetryForSongId: String? = null
    private val playSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val resolvedStreamCache = android.util.LruCache<String, Pair<Long, List<AudioCandidate>>>(48)
    private const val STREAM_CACHE_TTL_MS = 25 * 60 * 1000L

    fun getExoPlayer(): ExoPlayer? = exoPlayer

    private val _playerState = MutableStateFlow(MusicPlayerState())
    val playerState: StateFlow<MusicPlayerState> = _playerState.asStateFlow()

    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedQuality = prefs.getString(KEY_QUALITY, AudioQuality.AUTO.name)
            ?.let { name -> runCatching { AudioQuality.valueOf(name) }.getOrNull() }
            ?: AudioQuality.AUTO
        val motion = prefs.getBoolean(KEY_MOTION_EFFECTS, true)
        val autoQ = prefs.getBoolean(KEY_AUTO_QUEUE, true)
        var savedDesign = prefs.getString(KEY_PLAYER_DESIGN, MusicPlayerDesign.CANVAS.name)
            ?.let { n -> runCatching { MusicPlayerDesign.valueOf(n) }.getOrNull() }
            ?: MusicPlayerDesign.CANVAS
        if (!prefs.getBoolean("canvas_default_migrated", false)) {
            savedDesign = MusicPlayerDesign.CANVAS
            prefs.edit()
                .putString(KEY_PLAYER_DESIGN, MusicPlayerDesign.CANVAS.name)
                .putBoolean("canvas_default_migrated", true)
                .apply()
        }
        val savedFx = prefs.getString(KEY_AUDIO_EFFECT, AudioEffectMode.NORMAL.name)
            ?.let { n -> runCatching { AudioEffectMode.valueOf(n) }.getOrNull() }
            ?: AudioEffectMode.NORMAL
        val savedEqOn = prefs.getBoolean(KEY_EQ_ENABLED, false)
        val savedEqPreset = prefs.getString(KEY_EQ_PRESET, EqPreset.FLAT.name)
            ?.let { n -> runCatching { EqPreset.valueOf(n) }.getOrNull() }
            ?: EqPreset.FLAT
        val savedBands = prefs.getString(KEY_EQ_BANDS, null)
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: savedEqPreset.bandsMb

        val recents = loadRecentSongs(prefs.getString(KEY_RECENT_SONGS, null))
        val favorites = loadRecentSongs(prefs.getString(KEY_FAVORITES, null))
        val playlists = loadPlaylists(prefs.getString(KEY_PLAYLISTS, null))
        val followedArtists = loadFollowedArtists(prefs.getString(KEY_FOLLOWED_ARTISTS, null))
        val searches = loadSearchHistory(prefs.getString(KEY_SEARCH_HISTORY, null))
        val topArt = computeTopArtist(prefs.getString(KEY_ARTIST_COUNTS, null))
        val mobileQ = prefs.getString(KEY_MOBILE_QUALITY, savedQuality.name)
            ?.let { name -> runCatching { AudioQuality.valueOf(name) }.getOrNull() }
            ?: savedQuality
        val flags = MusicFlag.values().associateWith { f -> prefs.getBoolean(FLAG_PREFIX + f.key, f.default) }
        val priorityIds = prefs.getString(KEY_SOURCE_PRIORITY, null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        var savedPriority = AudioSource.fromIds(priorityIds)
        if (!prefs.getBoolean("monochrome_priority_migrated", false)) {
            savedPriority = listOf(AudioSource.MONOCHROME) + savedPriority.filter { it != AudioSource.MONOCHROME }
            prefs.edit()
                .putString(KEY_SOURCE_PRIORITY, savedPriority.joinToString(",") { it.id })
                .putBoolean("monochrome_priority_migrated", true)
                .apply()
        }
        MonochromeSessionManager.init(app)
        persistQueue(app)
        DownloadRepository.init(app)
        YouTubeTrailerExtractor.innerTubeVideoResolver = { videoId ->
            extractTrailerStreamViaInnerTubeX(videoId)
        }
        _playerState.update {
            it.copy(
                mobileQuality = mobileQ,
                flags = flags,
                sourcePriority = savedPriority,
                playerDesign = savedDesign,
                isCanvasMode = savedDesign == MusicPlayerDesign.CANVAS,
                audioEffectMode = savedFx,
                eqEnabled = savedEqOn,
                eqPreset = savedEqPreset,
                eqBandsMb = savedBands,
                audioQuality = savedQuality,
                extraMotionEffects = motion,
                autoPlayRelated = autoQ,
                recentSongs = recents,
                favoriteSongs = favorites,
                playlists = playlists,
                followedArtists = followedArtists,
                recentSearches = searches,
                topArtist = topArt,
            )
        }
        scope.launch(Dispatchers.IO) {
            runCatching { extractor.prewarm() }
        }
    }

    fun setAudioQuality(quality: AudioQuality) {
        _playerState.update { it.copy(audioQuality = quality) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_QUALITY, quality.name)
            ?.apply()
    }

    fun setMobileQuality(quality: AudioQuality) {
        _playerState.update { it.copy(mobileQuality = quality) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY_MOBILE_QUALITY, quality.name)?.apply()
    }

    fun moveAudioSourcePriority(fromIndex: Int, toIndex: Int) {
        val list = _playerState.value.sourcePriority.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        _playerState.update { it.copy(sourcePriority = list) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_SOURCE_PRIORITY, list.joinToString(",") { it.id })
            ?.apply()
    }

    fun resetAudioSourcePriority() {
        val def = AudioSource.defaultPriority
        _playerState.update { it.copy(sourcePriority = def) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_SOURCE_PRIORITY)
            ?.apply()
    }

    /** Re-resolves sources (e.g. FLAC just unlocked) without restarting the song. */
    fun refreshCurrentTrackSource() {
        val song = _playerState.value.currentSong ?: return
        scope.launch {
            val found = resolveCandidatesCached(song, effectiveQuality(), forceRefresh = true)
            val now = _playerState.value
            val best = found.firstOrNull() ?: return@launch
            if (now.currentSong?.id != song.id || now.isVideoMode) return@launch
            activeAudioCandidates = found
            _playerState.update { it.copy(activeSources = found) }
            if (best.url != lastAudioUrl) {
                val wasPlaying = exoPlayer?.playWhenReady ?: true
                switchAudioSource(best)
                exoPlayer?.playWhenReady = wasPlaying
            }
        }
    }

    fun switchAudioSource(candidate: AudioCandidate) {
        val ctx = appContext ?: return
        val song = _playerState.value.currentSong ?: return
        val idx = activeAudioCandidates.indexOfFirst { it.url == candidate.url }
        if (idx >= 0) activeCandidateIndex = idx
        val pos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
        lastAudioUrl = candidate.url
        lastHeaders = candidate.headers
        _playerState.update { it.copy(isLoading = true, error = null, currentAudioSource = candidate) }
        startExoPlayback(ctx, song, candidate.url, null, candidate.headers, useVideo = false, seekMs = pos)
    }

    fun setFlag(flag: MusicFlag, enabled: Boolean) {
        _playerState.update { it.copy(flags = it.flags + (flag to enabled)) }
        if (flag == MusicFlag.SkipSilence) exoPlayer?.skipSilenceEnabled = enabled
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putBoolean(FLAG_PREFIX + flag.key, enabled)?.apply()
    }

    /** Wi-Fi / unmetered -> audioQuality, mobile data -> mobileQuality. */
    private fun effectiveQuality(): AudioQuality {
        val st = _playerState.value
        val ctx = appContext ?: return st.audioQuality
        return if (isUnmeteredWifi(ctx)) st.audioQuality else st.mobileQuality
    }

    private fun isUnmeteredWifi(ctx: Context): Boolean = runCatching {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    }.getOrDefault(true)

    /** Direct (non-HLS) audio URL + headers for downloading. Null if extraction fails. */
    suspend fun resolveAudio(song: SongItem): Pair<String, Map<String, String>>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val candidates = AudioSourceResolver.resolveCandidates(
                    song = song,
                    quality = effectiveQuality(),
                    innerTubeExtractor = extractor,
                    client = okHttpBase,
                    sourcePriority = _playerState.value.sourcePriority,
                )
                candidates.firstOrNull { !it.mimeType.contains("mpegURL", ignoreCase = true) }
                    ?.let { it.url to it.headers }
            }.getOrNull()
        }

    fun setExtraMotionEffects(enabled: Boolean) {
        _playerState.update { it.copy(extraMotionEffects = enabled) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean(KEY_MOTION_EFFECTS, enabled)
            ?.apply()
    }

    fun setAutoPlayRelated(enabled: Boolean) {
        _playerState.update { it.copy(autoPlayRelated = enabled) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean(KEY_AUTO_QUEUE, enabled)
            ?.apply()
    }

    fun clearHistory() {
        _playerState.update { it.copy(recentSongs = emptyList(), topArtist = null) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_RECENT_SONGS)
            ?.remove(KEY_ARTIST_COUNTS)
            ?.apply()
    }

    internal suspend fun extractAudioForDownload(song: SongItem): com.metrolist.innertubex.extraction.ExtractedStream? =
        withContext(Dispatchers.IO) {
            runCatching {
                val hints = ContentHints(
                    isExplicit = song.explicit,
                    wantVideo = false,
                ).withStreamCapabilities(
                    allowHls = false,
                    allowSabr = false,
                    allowBoundedRange = true,
                    allowProgressive = true,
                )
                extractor.extract(
                    videoId = song.id,
                    hints = hints,
                    audioQuality = effectiveQuality(),
                )
            }.getOrNull()
        }

    suspend fun getHome(params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.home(params) } }

    suspend fun getCharts(params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.charts(params) } }

    suspend fun getMoodsAndGenres(): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.moodsAndGenres() } }

    suspend fun browse(browseId: String, params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.browsePage(browseId, params) } }

    suspend fun getAlbum(browseId: String): Result<AlbumPage?> =
        withContext(Dispatchers.IO) { runCatching { innerTube.albumPage(browseId) } }

    suspend fun getPlaylist(playlistId: String): Result<PlaylistPage?> =
        withContext(Dispatchers.IO) { runCatching { innerTube.playlistPage(playlistId) } }

    suspend fun getArtist(browseId: String): Result<ArtistPage?> =
        withContext(Dispatchers.IO) { runCatching { innerTube.artistPage(browseId) } }

    suspend fun search(query: String, filter: SearchFilter? = null): Result<SearchPage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.searchPage(query, filter) } }

    suspend fun moreSections(continuation: PageContinuation): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.moreSections(continuation) } }

    suspend fun moreSearchResults(continuation: PageContinuation): Result<ItemsPage<com.metrolist.innertubex.pages.YTItem>> =
        withContext(Dispatchers.IO) { runCatching { innerTube.moreSearchResults(continuation) } }

    private suspend fun resolveCandidatesCached(
        song: SongItem,
        quality: AudioQuality,
        forceRefresh: Boolean = false,
        includeMonochrome: Boolean = true,
    ): List<AudioCandidate> {
        val cacheKey = "${song.id}:${quality.name}:${if (includeMonochrome) "mono" else "fast"}"
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            resolvedStreamCache.get(cacheKey)?.let { (exp, list) ->
                if (exp > now && list.isNotEmpty()) return list
            }
        }
        val fresh = AudioSourceResolver.resolveCandidates(
            song = song,
            quality = quality,
            innerTubeExtractor = extractor,
            client = okHttpBase,
            sourcePriority = _playerState.value.sourcePriority,
            prewarmIfNeeded = forceRefresh,
            includeMonochrome = includeMonochrome,
        )
        if (fresh.isNotEmpty()) {
            resolvedStreamCache.put(cacheKey, (now + STREAM_CACHE_TTL_MS) to fresh)
        }
        return fresh
    }

    /** Preload stream URLs in background: fast non-lossless first, then lossless (Monochrome) upgrade. */
    fun preloadSongs(songs: List<SongItem>) {
        if (songs.isEmpty()) return
        val quality = effectiveQuality()
        val now = System.currentTimeMillis()
        val shouldTryMonochrome = quality != AudioQuality.LOW &&
            AudioSource.MONOCHROME in _playerState.value.sourcePriority &&
            MonochromeSessionManager.hasActiveSession()
        scope.launch(Dispatchers.IO) {
            val targets = songs.distinctBy { it.id }.take(4)
            // 1. Resolve fast non-lossless sources first so skipping to next track is instant
            val fastBySong = mutableMapOf<String, List<AudioCandidate>>()
            targets.forEach { s ->
                val fastKey = "${s.id}:${quality.name}:fast"
                val hit = resolvedStreamCache.get(fastKey)
                val fast = if (hit != null && hit.first > now && hit.second.isNotEmpty()) {
                    hit.second
                } else {
                    runCatching { resolveCandidatesCached(s, quality, includeMonochrome = false) }
                        .getOrDefault(emptyList())
                }
                if (fast.isNotEmpty()) fastBySong[s.id] = fast
            }
            // 2. Once fast sources are cached, pre-resolve lossless (Monochrome) in background
            if (shouldTryMonochrome) {
                targets.forEach { s ->
                    val monoKey = "${s.id}:${quality.name}:mono"
                    val hit = resolvedStreamCache.get(monoKey)
                    if (hit == null || hit.first <= now || hit.second.isEmpty()) {
                        val flac = runCatching {
                            MonochromeSessionManager.searchAndOpenFlac(s, okHttpBase)
                        }.getOrNull()
                        if (flac != null) {
                            val fast = fastBySong[s.id].orEmpty()
                            val merged = (listOf(flac) + fast).distinctBy { it.url }
                            resolvedStreamCache.put(
                                monoKey,
                                (System.currentTimeMillis() + STREAM_CACHE_TTL_MS) to merged
                            )
                        }
                    }
                }
            }
        }
    }

    fun playNext(song: SongItem) {
        val st = _playerState.value
        if (st.currentSong == null) {
            playSong(song, listOf(song))
            return
        }
        val mutable = st.queue.toMutableList()
        val existingIdx = mutable.indexOfFirst { it.id == song.id }
        var curIdx = st.queueIndex
        if (existingIdx >= 0) {
            if (existingIdx == curIdx) return
            mutable.removeAt(existingIdx)
            if (existingIdx < curIdx) curIdx--
        }
        val insertAt = (curIdx + 1).coerceIn(0, mutable.size)
        mutable.add(insertAt, song)
        _playerState.update { it.copy(queue = mutable, queueIndex = curIdx) }
        updateNotificationNav()
        preloadSongs(listOf(song))
    }

    fun addToQueue(song: SongItem) {
        val st = _playerState.value
        if (st.currentSong == null) {
            playSong(song, listOf(song))
            return
        }
        if (st.queue.any { it.id == song.id }) return
        _playerState.update { it.copy(queue = it.queue + song) }
        updateNotificationNav()
        preloadSongs(listOf(song))
    }

    fun startRadio(song: SongItem) {
        playSong(song, listOf(song))
    }

    @Volatile
    private var isSilentUpgrade: Boolean = false

    fun playSong(song: SongItem, queue: List<SongItem> = listOf(song), slideDirection: Int = 1) {
        val ctx = appContext ?: return
        val mySeq = playSeq.incrementAndGet()
        playJob?.cancel()
        monochromeUpgradeJob?.cancel()
        isSilentUpgrade = false
        exoPlayer?.let { p ->
            p.stop()
            p.clearMediaItems()
        }
        activeSongId = song.id
        didFreshRetryForSongId = null
        activeAudioCandidates = emptyList()
        activeCandidateIndex = 0
        val normalizedQueue = if (queue.any { it.id == song.id }) queue else listOf(song) + queue
        val idx = normalizedQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        recordSongPlay(song)

        val wantCanvas = _playerState.value.isCanvasMode || _playerState.value.playerDesign == MusicPlayerDesign.CANVAS
        _playerState.update {
            it.copy(
                currentSong = song,
                queue = normalizedQueue,
                queueIndex = idx,
                isLoading = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = (song.durationSeconds ?: 0) * 1000L,
                error = null,
                videoAvailable = false,
                isVideoMode = false,
                canvasUrl = null,
                lastSlideDirection = slideDirection,
                lyrics = null,
                syncedLyrics = emptyList(),
                lyricsSource = null,
                lyricsOptions = emptyList(),
                activeSources = emptyList(),
                currentAudioSource = null,
                videoVariants = emptyList(),
                selectedVideoQualityLabel = "Auto",
            )
        }
        if (wantCanvas) {
            loadCanvasLoop(ctx, song)
        } else {
            releaseCanvasPlayer()
        }

        // Keep media notification visible & show "Loading…" immediately instead of hiding between tracks
        showLoadingNotification(ctx, song)

        extendQueue(song)

        playJob = scope.launch {
            // Downloaded? Play the local file: instant start, no network.
            if (_playerState.value.on(MusicFlag.SmartOfflinePlayback)) {
                DownloadRepository.localUri(song.id)?.let { local ->
                    if (mySeq != playSeq.get() || _playerState.value.currentSong?.id != song.id) return@launch
                    lastAudioUrl = local
                    lastVideoUrl = null
                    lastHeaders = emptyMap()
                    startExoPlayback(ctx, song, local, null, emptyMap(), useVideo = false, seekMs = 0L)
                    loadLyricsAsync(song)
                    preloadSongs(normalizedQueue.drop(idx + 1).take(2))
                    return@launch
                }
            }
            if (_playerState.value.on(MusicFlag.AutoDownloadWifi) && isUnmeteredWifi(ctx)) {
                DownloadRepository.download(song)
            }
            val quality = effectiveQuality()
            val shouldTryMonochrome = quality != AudioQuality.LOW &&
                AudioSource.MONOCHROME in _playerState.value.sourcePriority &&
                MonochromeSessionManager.hasActiveSession()

            // If lossless + fast candidates were already preloaded in cache, start lossless immediately
            val preloadedMono = if (shouldTryMonochrome) {
                resolvedStreamCache.get("${song.id}:${quality.name}:mono")
                    ?.takeIf { it.first > System.currentTimeMillis() && it.second.isNotEmpty() }
                    ?.second
            } else null

            if (preloadedMono != null && _playerState.value.sourcePriority.indexOf(AudioSource.MONOCHROME) == 0) {
                val first = preloadedMono.first()
                activeAudioCandidates = preloadedMono
                activeCandidateIndex = 0
                activeSongId = song.id
                lastAudioUrl = first.url
                lastVideoUrl = null
                lastHeaders = first.headers
                _playerState.update { it.copy(activeSources = preloadedMono, currentAudioSource = first) }
                startExoPlayback(ctx, song, first.url, null, first.headers, useVideo = false, seekMs = 0L)
                loadLyricsAsync(song)
                preloadSongs(normalizedQueue.drop(idx + 1).take(3))
                return@launch
            }

            // Start playback immediately with fast sources; upgrade to Monochrome FLAC in background.
            val fastCandidates = resolveCandidatesCached(song, quality, includeMonochrome = false)
            if (mySeq != playSeq.get() || _playerState.value.currentSong?.id != song.id) return@launch

            if (fastCandidates.isNotEmpty()) {
                val first = fastCandidates.first()
                activeAudioCandidates = fastCandidates
                activeCandidateIndex = 0
                activeSongId = song.id
                lastAudioUrl = first.url
                lastVideoUrl = null
                lastHeaders = first.headers
                _playerState.update { it.copy(activeSources = fastCandidates, currentAudioSource = first) }
                startExoPlayback(ctx, song, first.url, null, first.headers, useVideo = false, seekMs = 0L)
                loadLyricsAsync(song)
                preloadSongs(normalizedQueue.drop(idx + 1).take(2))
            }

            if (shouldTryMonochrome) {
                monochromeUpgradeJob = scope.launch {
                    val flac = withContext(Dispatchers.IO) {
                        MonochromeSessionManager.searchAndOpenFlac(song, okHttpBase)
                    }
                    if (mySeq != playSeq.get() || _playerState.value.currentSong?.id != song.id) return@launch
                    if (flac != null) {
                        val merged = (listOf(flac) + fastCandidates).distinctBy { it.url }
                        resolvedStreamCache.put(
                            "${song.id}:${quality.name}:mono",
                            (System.currentTimeMillis() + STREAM_CACHE_TTL_MS) to merged
                        )
                        activeAudioCandidates = merged
                        val now = _playerState.value
                        if (!now.isVideoMode && now.currentAudioSource?.audioSource != AudioSource.MONOCHROME) {
                            val wantsMonoFirst = now.sourcePriority.indexOf(AudioSource.MONOCHROME) == 0
                            if (fastCandidates.isEmpty() || wantsMonoFirst) {
                                _playerState.update { it.copy(activeSources = merged) }
                                if (fastCandidates.isNotEmpty()) {
                                    // Pre-buffer FLAC on a standby ExoPlayer at the current position and hot-swap seamlessly
                                    val swapped = prebufferAndSwapAudioCandidate(ctx, song, flac, mySeq)
                                    if (swapped) return@launch
                                    if (mySeq != playSeq.get() || _playerState.value.currentSong?.id != song.id || _playerState.value.isVideoMode) {
                                        return@launch
                                    }
                                }
                                val wasPlaying = exoPlayer?.playWhenReady ?: true
                                if (fastCandidates.isNotEmpty()) isSilentUpgrade = true
                                switchAudioSource(flac)
                                exoPlayer?.playWhenReady = wasPlaying
                                if (fastCandidates.isEmpty()) {
                                    loadLyricsAsync(song)
                                    preloadSongs(normalizedQueue.drop(idx + 1).take(2))
                                }
                                return@launch
                            }
                        }
                        _playerState.update { it.copy(activeSources = merged) }
                        return@launch
                    }
                    if (fastCandidates.isEmpty()) {
                        _playerState.update {
                            if (it.currentSong?.id == song.id) {
                                it.copy(
                                    isLoading = false,
                                    isPlaying = false,
                                    activeSources = emptyList(),
                                    currentAudioSource = null,
                                    error = "This track is unavailable.",
                                )
                            } else it
                        }
                        if (_playerState.value.on(MusicFlag.SkipOnError)) nextTrack()
                    }
                }
            } else if (fastCandidates.isEmpty()) {
                _playerState.update {
                    if (it.currentSong?.id == song.id) {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            activeSources = emptyList(),
                            currentAudioSource = null,
                            error = "This track is unavailable.",
                        )
                    } else it
                }
                if (_playerState.value.on(MusicFlag.SkipOnError)) nextTrack()
            }
        }
    }

    private var pickedLyrics: Pair<String, String?>? = null

    fun selectLyrics(option: LyricsResult) {
        pickedLyrics = _playerState.value.currentSong?.id.orEmpty() to option.source
        _playerState.update { it.withLyrics(option) }
    }

    private fun MusicPlayerState.withLyrics(r: LyricsResult) =
        copy(lyrics = r.plain, syncedLyrics = r.synced, lyricsSource = r.source)

    private fun loadLyricsAsync(song: SongItem) {
        scope.launch {
            _playerState.update { it.copy(isLyricsLoading = true) }
            LyricsRepository.fetchAll(
                innerTube, okHttpBase, song.id, song.title,
                song.artists.joinToString { it.name }, song.album?.name, song.durationSeconds,
            ) { options ->
                _playerState.update { st ->
                    if (st.currentSong?.id != song.id) return@update st
                    val picked = options.firstOrNull { pickedLyrics == song.id to it.source }
                    st.withLyrics(picked ?: options.first()).copy(lyricsOptions = options, isLyricsLoading = false)
                }
            }
            _playerState.update { if (it.currentSong?.id == song.id) it.copy(isLyricsLoading = false) else it }
        }
    }

    @OptIn(UnstableApi::class)
    private fun startExoPlayback(
        context: Context,
        song: SongItem,
        audioUrl: String,
        videoUrl: String?,
        headers: Map<String, String>,
        useVideo: Boolean,
        seekMs: Long,
    ) {
        val player = ensurePlayer(context)
        val client = if (headers.isEmpty()) {
            okHttpBase
        } else {
            okHttpBase.newBuilder()
                .addInterceptor { chain ->
                    val b = chain.request().newBuilder()
                    headers.forEach { (k, v) -> b.header(k, v) }
                    chain.proceed(b.build())
                }
                .build()
        }
        val httpFactory = OkHttpDataSource.Factory(client)
        val upstreamFactory: androidx.media3.datasource.DataSource.Factory =
            if (audioUrl.contains("googlevideo.com", ignoreCase = true) && !audioUrl.contains(".m3u8", ignoreCase = true)) {
                com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(
                    upstreamFactory = httpFactory,
                    chunkSizeBytes = com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory.AUDIO_CHUNK_SIZE_BYTES,
                )
            } else {
                httpFactory
            }
        val factory = DefaultDataSource.Factory(context, upstreamFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(factory)
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artists.joinToString { it.name }.ifBlank { "Music" })
            .apply {
                song.album?.name?.let { setAlbumTitle(it) }
                highResArtworkUrl(song.thumbnail)?.let { runCatching { Uri.parse(it) }.getOrNull()?.let { uri -> setArtworkUri(uri) } }
            }
            .build()
        val audioItem = MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(audioUrl)
            .setMediaMetadata(metadata)
            .build()
        val audioSource = mediaSourceFactory.createMediaSource(audioItem)

        val videoSource = if (useVideo && !videoUrl.isNullOrBlank()) {
            val vUpstream: androidx.media3.datasource.DataSource.Factory =
                if (videoUrl.contains("googlevideo.com", ignoreCase = true) && !videoUrl.contains(".m3u8", ignoreCase = true)) {
                    com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(
                        upstreamFactory = httpFactory,
                        chunkSizeBytes = com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory.DEFAULT_CHUNK_SIZE_BYTES,
                    )
                } else {
                    httpFactory
                }
            DefaultMediaSourceFactory(DefaultDataSource.Factory(context, vUpstream))
                .createMediaSource(MediaItem.fromUri(videoUrl))
        } else null

        val finalSource = when {
            videoSource != null && videoUrl != audioUrl -> MergingMediaSource(videoSource, audioSource)
            videoSource != null -> {
                val vUpstream: androidx.media3.datasource.DataSource.Factory =
                    if (videoUrl!!.contains("googlevideo.com", ignoreCase = true) && !videoUrl.contains(".m3u8", ignoreCase = true)) {
                        com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(
                            upstreamFactory = httpFactory,
                            chunkSizeBytes = com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory.DEFAULT_CHUNK_SIZE_BYTES,
                        )
                    } else {
                        httpFactory
                    }
                DefaultMediaSourceFactory(DefaultDataSource.Factory(context, vUpstream))
                    .createMediaSource(
                        MediaItem.Builder()
                            .setMediaId(song.id)
                            .setUri(videoUrl)
                            .setMediaMetadata(metadata)
                            .build()
                    )
            }
            else -> audioSource
        }

        com.nyyrox.aniverse.service.ActivePlayerHolder.loadingMetadata = metadata
        player.setMediaSource(finalSource)
        if (seekMs > 0L) player.seekTo(seekMs)
        player.repeatMode = if (_playerState.value.repeatMode == Player.REPEAT_MODE_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        player.setPlaybackSpeed(_playerState.value.playbackSpeed)
        player.prepare()
        player.playWhenReady = true
        attachPlaybackNotification(context, player)
        startProgressTicker()
    }

    private fun showLoadingNotification(context: Context, song: SongItem) {
        val player = ensurePlayer(context)
        val artistLine = song.artists.joinToString { it.name }.ifBlank { "Zenkai Music" }
        val loadingMeta = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist("Loading… • $artistLine")
            .apply {
                song.album?.name?.let { setAlbumTitle(it) }
                highResArtworkUrl(song.thumbnail)?.let {
                    runCatching { Uri.parse(it) }.getOrNull()?.let { uri -> setArtworkUri(uri) }
                }
            }
            .build()
        com.nyyrox.aniverse.service.ActivePlayerHolder.loadingMetadata = loadingMeta
        player.pause()
        attachPlaybackNotification(context, player)
        updateNotificationNav()
    }

    private var radioJob: Job? = null
    private var videoJob: Job? = null
    private var monochromeUpgradeJob: Job? = null
    private var volumeFadeJob: Job? = null

    @OptIn(UnstableApi::class)
    private suspend fun prebufferAndSwapAudioCandidate(
        context: Context,
        song: SongItem,
        candidate: AudioCandidate,
        expectedSeq: Long
    ): Boolean {
        return withTimeoutOrNull(12_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    val standby = createConfiguredPlayer(context)
                    val httpFactory = OkHttpDataSource.Factory(
                        if (candidate.headers.isEmpty()) okHttpBase
                        else okHttpBase.newBuilder()
                            .addInterceptor { chain ->
                                val b = chain.request().newBuilder()
                                candidate.headers.forEach { (k, v) -> b.header(k, v) }
                                chain.proceed(b.build())
                            }
                            .build()
                    )
                    val ds = DefaultDataSource.Factory(context, httpFactory)
                    val metadata = MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artists.joinToString { it.name }.ifBlank { "Music" })
                        .apply {
                            song.album?.name?.let { setAlbumTitle(it) }
                            highResArtworkUrl(song.thumbnail)?.let { runCatching { Uri.parse(it) }.getOrNull()?.let { uri -> setArtworkUri(uri) } }
                        }
                        .build()
                    val item = MediaItem.Builder()
                        .setMediaId(song.id)
                        .setUri(candidate.url)
                        .setMediaMetadata(metadata)
                        .build()
                    val targetPos = (exoPlayer?.currentPosition ?: _playerState.value.positionMs).coerceAtLeast(0L)
                    var swapped = false
                    standby.volume = 0f
                    standby.playWhenReady = false
                    standby.repeatMode = if (_playerState.value.repeatMode == Player.REPEAT_MODE_ONE) {
                        Player.REPEAT_MODE_ONE
                    } else {
                        Player.REPEAT_MODE_OFF
                    }
                    standby.setPlaybackSpeed(_playerState.value.playbackSpeed)
                    standby.addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(state: Int) {
                            if (state == Player.STATE_READY && !swapped) {
                                if (expectedSeq != playSeq.get() ||
                                    _playerState.value.currentSong?.id != song.id ||
                                    _playerState.value.isVideoMode
                                ) {
                                    standby.release()
                                    if (cont.isActive) cont.resume(false) {}
                                    return
                                }
                                swapped = true
                                val old = exoPlayer
                                val livePos = (old?.currentPosition ?: targetPos).coerceAtLeast(0L)
                                if (kotlin.math.abs(livePos - standby.currentPosition) > 350L) {
                                    standby.seekTo(livePos)
                                }
                                val wasPlaying = old?.playWhenReady ?: true
                                val oldVol = old?.volume ?: 1f
                                standby.removeListener(this)
                                attachMainPlayerListener(context, standby)
                                standby.volume = oldVol
                                standby.playWhenReady = wasPlaying
                                exoPlayer = standby
                                activeCandidateIndex = activeAudioCandidates.indexOfFirst { it.url == candidate.url }.coerceAtLeast(0)
                                lastAudioUrl = candidate.url
                                lastHeaders = candidate.headers
                                com.nyyrox.aniverse.service.ActivePlayerHolder.loadingMetadata = null
                                isSilentUpgrade = false
                                val dur = standby.duration.takeIf { it > 0L } ?: _playerState.value.durationMs
                                _playerState.update {
                                    it.copy(
                                        currentAudioSource = candidate,
                                        isLoading = false,
                                        durationMs = dur
                                    )
                                }
                                updateAudioDetails(standby)
                                applyAudioEffects(standby)
                                attachPlaybackNotification(context, standby)
                                old?.release()
                                if (cont.isActive) cont.resume(true) {}
                            }
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            if (!swapped) {
                                standby.release()
                                if (cont.isActive) cont.resume(false) {}
                            }
                        }
                    })
                    cont.invokeOnCancellation {
                        if (!swapped) standby.release()
                    }
                    standby.setMediaSource(DefaultMediaSourceFactory(ds).createMediaSource(item))
                    if (targetPos > 0L) standby.seekTo(targetPos)
                    standby.prepare()
                }
            }
        } ?: false
    }

    private fun fadeVolume(player: ExoPlayer, from: Float, to: Float, durationMs: Long, onDone: (() -> Unit)? = null) {
        volumeFadeJob?.cancel()
        volumeFadeJob = scope.launch(Dispatchers.Main) {
            val steps = 10
            val stepMs = (durationMs / steps).coerceAtLeast(15L)
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                player.volume = (from + (to - from) * frac).coerceIn(0f, 1f)
                if (i < steps) delay(stepMs)
            }
            onDone?.invoke()
        }
    }

    /**
     * Builds a list of diverse, genuinely related/similar songs for [song] using YouTube Music
     * watchQueue, Song Radio (RDAMVM), and artist top songs — never searching the seed song title
     * and filtering out same-title duplicates/remixes/covers.
     */
    suspend fun getSuggestedSongs(song: SongItem, limit: Int = 35): List<SongItem> = withContext(Dispatchers.IO) {
        // Song radio is the closest "same genre / vibe" signal YouTube gives us.
        var radio = runCatching { innerTube.watchQueue(playlistId = "RDAMVM${song.id}").items.items }
            .getOrNull().orEmpty()
        if (radio.size < 12) {
            radio = radio + runCatching { innerTube.watchQueue(videoId = song.id).items.items }.getOrNull().orEmpty()
        }
        val seedTitle = pureTitleKey(song)
        val artist = song.artists.firstOrNull()?.name.orEmpty()
        val sameArtist = if (artist.isBlank()) emptyList() else
            search(artist, SearchFilter.SONGS).getOrNull()?.items?.filterIsInstance<SongItem>().orEmpty()
                .filter { s -> s.artists.any { it.name.equals(artist, ignoreCase = true) } }

        val hideExplicit = _playerState.value.on(MusicFlag.HideExplicit)
        val seenIds = HashSet<String>().apply { add(song.id) }
        val seenTitles = HashSet<String>().apply { add(seedTitle) }

        (sameArtist.take(5) + radio + sameArtist.drop(5))
            .filter { item ->
                !(hideExplicit && item.explicit) &&
                    seenIds.add(item.id) &&
                    seenTitles.add(pureTitleKey(item))
            }
            .take(limit)
    }

    /** Endless radio: seed early (<= 8 tracks left) and pull up to 35 YouTube Music recommendations. */
    private fun extendQueue(song: SongItem) {
        val st = _playerState.value
        if (!st.autoPlayRelated || st.repeatMode == Player.REPEAT_MODE_ALL) return
        if (st.queue.lastIndex - st.queueIndex > 8) return
        radioJob?.cancel()
        radioJob = scope.launch(Dispatchers.IO) {
            val suggested = getSuggestedSongs(song, limit = 35)
            if (suggested.isEmpty()) return@launch
            _playerState.update { now ->
                if (now.queue.none { it.id == song.id }) return@update now
                val have = now.queue.mapTo(HashSet()) { it.id }
                val titles = now.queue.mapTo(HashSet()) { pureTitleKey(it) }
                val fresh = suggested.filter {
                    !(now.on(MusicFlag.HideExplicit) && it.explicit) &&
                        have.add(it.id) &&
                        titles.add(pureTitleKey(it))
                }.take(35)
                now.copy(queue = now.queue + fresh)
            }
            updateNotificationNav()
        }
    }

    fun clearUpcoming() {
        radioJob?.cancel()
        _playerState.update { it.copy(queue = it.queue.take(it.queueIndex + 1)) }
        updateNotificationNav()
    }

    val videoPlayer: ExoPlayer? get() = exoPlayer

    private var lastVideoAudioUrl: String? = null
    private var lastVideoHeaders: Map<String, String> = emptyMap()
    private var didVideoFallbackForSongId: String? = null

    fun toggleCanvasMode() {
        val ctx = appContext ?: return
        val st = _playerState.value
        val song = st.currentSong ?: return
        if (st.isVideoMode) {
            restartAudio(ctx, song)
        }
        val next = !st.isCanvasMode
        _playerState.update { it.copy(isCanvasMode = next, isVideoMode = false) }
        if (next) {
            loadCanvasLoop(ctx, song)
        } else {
            releaseCanvasPlayer()
        }
    }

    private fun releaseCanvasPlayer() {
        canvasJob?.cancel()
        scope.launch(Dispatchers.Main) {
            canvasLoopPlayer?.release()
            canvasLoopPlayer = null
        }
    }

    private suspend fun resolveYoutubeVideoId(song: SongItem, preferVideo: Boolean = false): String? {
        if (!preferVideo && Regex("^[A-Za-z0-9_-]{11}$").matches(song.id)) return song.id
        val artist = song.artists.firstOrNull()?.name.orEmpty()
        val query = if (preferVideo) "${song.title} $artist official video".trim() else "${song.title} $artist".trim()
        if (query.isBlank()) return null
        val filter = if (preferVideo) SearchFilter.VIDEOS else SearchFilter.SONGS
        val hits = search(query, filter).getOrNull()?.items.orEmpty()
            .filterIsInstance<SongItem>()
        return hits.firstOrNull { Regex("^[A-Za-z0-9_-]{11}$").matches(it.id) }?.id
            ?: if (Regex("^[A-Za-z0-9_-]{11}$").matches(song.id)) song.id else null
    }

    fun loadCanvasLoop(context: Context, song: SongItem) {
        canvasJob?.cancel()
        val mySeq = playSeq.get()
        canvasJob = scope.launch {
            val cached = canvasUrlCache[song.id]
            val resolved = when {
                cached != null -> cached
                canvasUrlMisses.contains(song.id) -> null
                else -> {
                    val ytId = resolveYoutubeVideoId(song)
                    val pair = if (ytId != null) {
                        withContext(Dispatchers.IO) {
                            val v = runCatching {
                                val hints = ContentHints(wantVideo = true, maxVideoHeight = 480)
                                    .withStreamCapabilities(
                                        allowHls = false,
                                        allowSabr = false,
                                        allowBoundedRange = true,
                                        allowProgressive = true,
                                    )
                                extractor.extract(videoId = ytId, hints = hints, audioQuality = AudioQuality.LOW)
                            }.getOrNull()
                            val url = v?.videoUrl?.takeIf { it.isNotBlank() }
                            val ua = v?.headers?.get("User-Agent") ?: "Mozilla/5.0"
                            if (url != null) url to mapOf("User-Agent" to ua) else null
                        }
                    } else null
                    if (pair != null) {
                        canvasUrlCache[song.id] = pair
                    } else {
                        canvasUrlMisses.add(song.id)
                    }
                    pair
                }
            }
            if (mySeq != playSeq.get() || _playerState.value.currentSong?.id != song.id) return@launch
            if (resolved == null) {
                _playerState.update { it.copy(canvasUrl = null) }
                releaseCanvasPlayer()
                return@launch
            }
            _playerState.update { it.copy(canvasUrl = resolved.first) }
            withContext(Dispatchers.Main) {
                if (mySeq != playSeq.get() || _playerState.value.currentSong?.id != song.id) return@withContext
                val player = canvasLoopPlayer ?: ExoPlayer.Builder(context).build().also { canvasLoopPlayer = it }
                val client = okHttpBase.newBuilder()
                    .addInterceptor { chain ->
                        val b = chain.request().newBuilder()
                        resolved.second.forEach { (k, v) -> b.header(k, v) }
                        chain.proceed(b.build())
                    }
                    .build()
                val ds = DefaultDataSource.Factory(context, OkHttpDataSource.Factory(client))
                player.volume = 0f
                player.repeatMode = Player.REPEAT_MODE_ONE
                player.setMediaSource(DefaultMediaSourceFactory(ds).createMediaSource(MediaItem.fromUri(resolved.first)))
                player.prepare()
                player.playWhenReady = true
            }
        }
    }

    fun toggleVideoMode() {
        val ctx = appContext ?: return
        val st = _playerState.value
        val song = st.currentSong ?: return
        if (st.isVideoMode) {
            restartAudio(ctx, song)
            return
        }
        if (videoJob?.isActive == true) return
        val mySeq = playSeq.get()
        didVideoFallbackForSongId = null
        releaseCanvasPlayer()
        _playerState.update { it.copy(isLoading = true, isCanvasMode = false, error = null) }
        videoJob = scope.launch {
            val ytId = resolveYoutubeVideoId(song, preferVideo = false) ?: song.id
            // Prefer InnerTubeX first (returns matched video+audio+UA), fallback to YouTubeTrailerExtractor
            var v = extractTrailerStreamViaInnerTubeX(ytId)
                ?: withContext(Dispatchers.IO) {
                    runCatching { com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.extract(ytId) }.getOrNull()
                }
            if (v == null) {
                val mvId = resolveYoutubeVideoId(song, preferVideo = true)
                if (mvId != null && mvId != ytId) {
                    v = extractTrailerStreamViaInnerTubeX(mvId)
                        ?: withContext(Dispatchers.IO) {
                            runCatching { com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.extract(mvId) }.getOrNull()
                        }
                }
            }
            if (mySeq != playSeq.get()) return@launch
            val player = exoPlayer
            if (v == null || player == null) {
                _playerState.update { it.copy(isLoading = false, error = "Video is not available for this track.") }
                return@launch
            }
            var resolvedAudioUrl = v.audioUrl?.takeIf { it.isNotBlank() }
            var videoHeaders = mapOf("User-Agent" to v.userAgent)
            if (resolvedAudioUrl == null && v.isAdaptiveVideoOnly) {
                val itCandidate = resolveCandidatesCached(
                    song = song,
                    quality = AudioQuality.HIGH,
                    includeMonochrome = false,
                ).firstOrNull()
                if (itCandidate != null) {
                    resolvedAudioUrl = itCandidate.url
                    if (itCandidate.headers.isNotEmpty()) {
                        videoHeaders = videoHeaders + itCandidate.headers
                    }
                }
            }
            val finalAudioUrl = resolvedAudioUrl ?: v.streamUrl
            lastVideoAudioUrl = finalAudioUrl
            lastVideoHeaders = videoHeaders
            val wasPlaying = player.playWhenReady
            val position = player.currentPosition.coerceAtLeast(0L)
            _playerState.update { it.copy(isVideoMode = true, isCanvasMode = false, videoVariants = v.variants) }
            startExoPlayback(
                ctx, song,
                audioUrl = finalAudioUrl,
                videoUrl = v.streamUrl,
                headers = videoHeaders,
                useVideo = true,
                seekMs = position,
            )
            exoPlayer?.playWhenReady = wasPlaying
        }
    }

    private fun restartAudio(ctx: Context, song: SongItem) {
        val audioUrl = lastAudioUrl
        if (audioUrl.isNullOrBlank()) {
            _playerState.update { it.copy(isVideoMode = false, isLoading = false, error = "Video is not available for this track.") }
            return
        }
        val wasPlaying = exoPlayer?.playWhenReady ?: true
        val position = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
        _playerState.update { it.copy(isVideoMode = false, isLoading = true, error = null) }
        startExoPlayback(ctx, song, audioUrl, null, lastHeaders, useVideo = false, seekMs = position)
        exoPlayer?.playWhenReady = wasPlaying
    }

    fun selectVideoQuality(variant: com.nyyrox.aniverse.data.extractor.TrailerQualityVariant) {
        val ctx = appContext ?: return
        val st = _playerState.value
        val song = st.currentSong ?: return
        val audioUrl = variant.audioUrl?.takeIf { it.isNotBlank() }
            ?: lastVideoAudioUrl
            ?: variant.streamUrl
        val headers = if (variant.userAgent.isNotBlank()) {
            lastVideoHeaders + ("User-Agent" to variant.userAgent)
        } else {
            lastVideoHeaders
        }
        lastVideoUrl = variant.streamUrl
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: st.positionMs
        _playerState.update {
            it.copy(
                selectedVideoQualityLabel = variant.label,
                isVideoMode = true,
                isLoading = true,
            )
        }
        startExoPlayback(ctx, song, audioUrl, variant.streamUrl, headers, useVideo = true, seekMs = currentPos)
    }

    private suspend fun extractTrailerStreamViaInnerTubeX(videoId: String): com.nyyrox.aniverse.data.extractor.ExtractedTrailerStream? {
        return withContext(Dispatchers.IO) {
            val v720 = runCatching {
                val hints = ContentHints(wantVideo = true, maxVideoHeight = 1080)
                    .withStreamCapabilities(
                        allowHls = true,
                        allowSabr = false,
                        allowBoundedRange = true,
                        allowProgressive = true,
                    )
                extractor.extract(videoId = videoId, hints = hints, audioQuality = AudioQuality.HIGH)
            }.getOrNull() ?: return@withContext null

            val vUrl = v720.videoUrl?.takeIf { it.isNotBlank() } ?: return@withContext null
            val aUrl = v720.audioUrl.takeIf { it.isNotBlank() }
            val ua = v720.headers["User-Agent"] ?: "Mozilla/5.0"
            val isHls = vUrl.contains(".m3u8", ignoreCase = true)
            val variant = com.nyyrox.aniverse.data.extractor.TrailerQualityVariant(
                label = if (isHls) "Auto (HLS)" else "1080p HD",
                height = 1080,
                streamUrl = vUrl,
                userAgent = ua,
                isHls = isHls,
                isAdaptiveVideoOnly = !isHls && aUrl != null,
                audioUrl = aUrl,
                audioUserAgent = ua,
            )
            com.nyyrox.aniverse.data.extractor.ExtractedTrailerStream(
                videoId = videoId,
                streamUrl = vUrl,
                userAgent = ua,
                isHls = isHls,
                isAdaptiveVideoOnly = !isHls && aUrl != null,
                qualityLabel = variant.label,
                hlsUrl = if (isHls) vUrl else null,
                audioUrl = aUrl,
                audioUserAgent = ua,
                variants = listOf(variant),
            )
        }
    }

    fun toggleShuffle() {
        // ponytail: turning shuffle off keeps the shuffled order
        _playerState.update {
            val on = !it.shuffleEnabled
            val cut = (it.queueIndex + 1).coerceIn(0, it.queue.size)
            it.copy(shuffleEnabled = on, queue = if (on) it.queue.take(cut) + it.queue.drop(cut).shuffled() else it.queue)
        }
        updateNotificationNav()
    }

    fun cycleRepeatMode() {
        val next = when (_playerState.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _playerState.update { it.copy(repeatMode = next) }
        exoPlayer?.repeatMode = if (next == Player.REPEAT_MODE_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        updateNotificationNav()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _playerState.update { it.copy(playbackSpeed = clamped) }
        exoPlayer?.let { applyAudioEffects(it) }
    }

    fun setPlayerDesign(design: MusicPlayerDesign) {
        val isCanvas = design == MusicPlayerDesign.CANVAS
        _playerState.update { it.copy(playerDesign = design, isCanvasMode = isCanvas) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY_PLAYER_DESIGN, design.name)?.apply()
        val ctx = appContext
        val song = _playerState.value.currentSong
        if (isCanvas && ctx != null && song != null) {
            loadCanvasLoop(ctx, song)
        } else if (!isCanvas) {
            releaseCanvasPlayer()
        }
    }

    fun setAudioEffectMode(mode: AudioEffectMode) {
        _playerState.update { it.copy(audioEffectMode = mode) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY_AUDIO_EFFECT, mode.name)?.apply()
        exoPlayer?.let { applyAudioEffects(it) }
    }

    fun setEqEnabled(enabled: Boolean) {
        _playerState.update { it.copy(eqEnabled = enabled) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putBoolean(KEY_EQ_ENABLED, enabled)?.apply()
        exoPlayer?.let { applyAudioEffects(it) }
    }

    fun selectEqPreset(preset: EqPreset) {
        val bands = if (preset == EqPreset.CUSTOM) _playerState.value.eqBandsMb else preset.bandsMb
        _playerState.update { it.copy(eqPreset = preset, eqBandsMb = bands, eqEnabled = if (preset != EqPreset.FLAT) true else it.eqEnabled) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY_EQ_PRESET, preset.name)
            ?.putString(KEY_EQ_BANDS, bands.joinToString(","))
            ?.putBoolean(KEY_EQ_ENABLED, _playerState.value.eqEnabled)
            ?.apply()
        exoPlayer?.let { applyAudioEffects(it) }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _playerState.value.eqBandsMb.toMutableList()
        if (bandIndex !in current.indices) return
        current[bandIndex] = levelMb.coerceIn(-1200, 1200)
        _playerState.update { it.copy(eqPreset = EqPreset.CUSTOM, eqBandsMb = current, eqEnabled = true) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY_EQ_PRESET, EqPreset.CUSTOM.name)
            ?.putString(KEY_EQ_BANDS, current.joinToString(","))
            ?.putBoolean(KEY_EQ_ENABLED, true)
            ?.apply()
        exoPlayer?.let { applyAudioEffects(it) }
    }

    private fun applyAudioEffects(player: ExoPlayer) {
        val st = _playerState.value
        val fx = st.audioEffectMode
        spatial8dProcessor.enabled = fx.is8d

        val params = if (fx != AudioEffectMode.NORMAL) {
            PlaybackParameters(fx.speed, fx.pitch)
        } else {
            PlaybackParameters(st.playbackSpeed.coerceIn(0.5f, 2.0f), 1.0f)
        }
        runCatching { player.playbackParameters = params }

        val sessionId = player.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return

        if (attachedAudioSessionId != sessionId) {
            runCatching { audioEqualizer?.release() }
            runCatching { audioReverb?.release() }
            runCatching { audioBassBoost?.release() }
            runCatching { audioVirtualizer?.release() }
            audioEqualizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
            audioReverb = runCatching { PresetReverb(0, sessionId) }.getOrNull()
            audioBassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
            audioVirtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
            attachedAudioSessionId = sessionId
        }

        // Lo-Fi Room applies a warm low-pass EQ curve automatically if custom EQ isn't enabled
        val lofiAutoCurve = fx == AudioEffectMode.LOFI && !st.eqEnabled
        val activeBands = if (lofiAutoCurve) EqPreset.LOFI_EQ.bandsMb else st.eqBandsMb
        val wantEq = st.eqEnabled || lofiAutoCurve

        audioEqualizer?.let { eq ->
            runCatching {
                eq.enabled = wantEq
                if (wantEq) {
                    val bands = eq.numberOfBands.toInt().coerceAtLeast(1)
                    val range = eq.bandLevelRange
                    val minMb = range.getOrNull(0)?.toInt() ?: -1200
                    val maxMb = range.getOrNull(1)?.toInt() ?: 1200
                    for (i in 0 until bands) {
                        val uiIdx = ((i.toFloat() / bands) * activeBands.size).toInt().coerceIn(0, activeBands.lastIndex)
                        val targetMb = activeBands[uiIdx].coerceIn(minMb, maxMb).toShort()
                        eq.setBandLevel(i.toShort(), targetMb)
                    }
                }
            }
        }

        audioReverb?.let { rev ->
            runCatching {
                val wantReverb = fx.reverbPreset != 0.toShort()
                if (wantReverb) {
                    rev.preset = fx.reverbPreset
                }
                rev.enabled = wantReverb
            }
        }

        audioBassBoost?.let { bb ->
            runCatching {
                val strength = if (st.eqEnabled) st.eqPreset.bassBoostStrength else 0.toShort()
                bb.enabled = strength > 0
                if (strength > 0 && bb.strengthSupported) {
                    bb.setStrength(strength.coerceIn(0, 1000))
                }
            }
        }

        audioVirtualizer?.let { virt ->
            runCatching {
                val strength = when {
                    fx.is8d -> 850.toShort()
                    st.eqEnabled -> st.eqPreset.virtualizerStrength
                    else -> 0.toShort()
                }
                virt.enabled = strength > 0
                if (strength > 0 && virt.strengthSupported) {
                    virt.setStrength(strength.coerceIn(0, 1000))
                }
            }
        }
    }

    private fun updateAudioDetails(player: ExoPlayer) {
        val fmt = player.audioFormat
        val mime = fmt?.sampleMimeType.orEmpty()
        val codecName = when {
            mime.contains("flac", true) -> "FLAC"
            mime.contains("opus", true) -> "Opus"
            mime.contains("mp4a", true) || mime.contains("aac", true) -> "AAC"
            mime.contains("vorbis", true) -> "Vorbis"
            mime.contains("mpeg", true) -> "MP3"
            mime.isNotBlank() -> mime.substringAfter('/').uppercase()
            else -> _playerState.value.currentAudioSource?.audioSource?.qualityTag.orEmpty()
        }
        _playerState.update {
            it.copy(
                audioDetails = MusicAudioDetails(
                    codec = codecName,
                    sampleRateHz = fmt?.sampleRate?.takeIf { sr -> sr > 0 } ?: 0,
                    channelCount = fmt?.channelCount?.takeIf { ch -> ch > 0 } ?: 0,
                    bitrateBps = fmt?.bitrate?.takeIf { br -> br > 0 } ?: 0,
                ),
            )
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        if (minutes == null || minutes <= 0) {
            sleepTimerEndEpochMs = null
            _playerState.update { it.copy(sleepTimerRemainingSec = null) }
        } else {
            sleepTimerEndEpochMs = System.currentTimeMillis() + minutes * 60_000L
            _playerState.update { it.copy(sleepTimerRemainingSec = minutes * 60) }
        }
    }

    private fun attachPlaybackNotification(context: Context, player: ExoPlayer) {
        val st = _playerState.value
        val hasNext = st.queueIndex + 1 in st.queue.indices ||
            (st.repeatMode == Player.REPEAT_MODE_ALL && st.queue.isNotEmpty())
        val hasPrev = st.queueIndex > 0 || st.queue.size > 1
        val isFav = st.currentSong?.let { cur -> st.favoriteSongs.any { it.id == cur.id } } ?: false
        ActivePlayerHolder.attach(
            exoPlayer = player,
            skipNext = { nextTrack() },
            skipPrev = { previousTrack() },
            hasNextEp = hasNext,
            hasPrevEp = hasPrev,
            isMusic = true,
            toggleFavorite = { _playerState.value.currentSong?.let { toggleFavorite(it) } },
            cycleRepeat = { cycleRepeatMode() },
            favorite = isFav,
            repeat = st.repeatMode,
        )
        val intent = Intent(context, PlayerNotificationService::class.java).apply {
            action = PlayerNotificationService.ACTION_ATTACH
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun updateNotificationNav() {
        val ctx = appContext ?: return
        val st = _playerState.value
        val hasNext = st.queueIndex + 1 in st.queue.indices ||
            (st.repeatMode == Player.REPEAT_MODE_ALL && st.queue.isNotEmpty())
        val hasPrev = st.queueIndex > 0 || st.queue.size > 1
        val isFav = st.currentSong?.let { cur -> st.favoriteSongs.any { it.id == cur.id } } ?: false
        ActivePlayerHolder.updateNavigation(
            hasNextEp = hasNext,
            hasPrevEp = hasPrev,
            skipNext = { nextTrack() },
            skipPrev = { previousTrack() },
            favorite = isFav,
            repeat = st.repeatMode,
        )
        runCatching {
            val intent = Intent(ctx, PlayerNotificationService::class.java).apply {
                action = PlayerNotificationService.ACTION_UPDATE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun createConfiguredPlayer(context: Context): ExoPlayer {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(spatial8dProcessor))
                .build()
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                180_000, // minBufferMs: keep 3 minutes buffered ahead
                300_000, // maxBufferMs: load up to 5 minutes ahead (buffer-free full-track playback)
                800,     // bufferForPlaybackMs: start fast (<1s)
                1_500,   // bufferForPlaybackAfterRebufferMs: recover fast
            )
            .setTargetBufferBytes(64 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(30_000, true)
            .build()
        return ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build().also { player ->
                player.skipSilenceEnabled = _playerState.value.on(MusicFlag.SkipSilence)
            }
    }

    @OptIn(UnstableApi::class)
    private fun ensurePlayer(context: Context): ExoPlayer {
        exoPlayer?.let { return it }
        return createConfiguredPlayer(context).also { player ->
            attachMainPlayerListener(context, player)
            exoPlayer = player
        }
    }

    @OptIn(UnstableApi::class)
    private fun attachMainPlayerListener(context: Context, player: ExoPlayer) {
        player.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (player !== exoPlayer) return
                        _playerState.update { it.copy(isPlaying = isPlaying) }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (player !== exoPlayer) return
                        when (playbackState) {
                            Player.STATE_BUFFERING -> {
                                if (!isSilentUpgrade) {
                                    _playerState.update { it.copy(isLoading = true) }
                                }
                            }
                            Player.STATE_READY -> {
                                val currentId = _playerState.value.currentSong?.id
                                val mediaId = player.currentMediaItem?.mediaId
                                if (currentId != null && mediaId != null && mediaId != currentId) return
                                com.nyyrox.aniverse.service.ActivePlayerHolder.loadingMetadata = null
                                isSilentUpgrade = false
                                val dur = player.duration.takeIf { it > 0L } ?: _playerState.value.durationMs
                                _playerState.update { it.copy(isLoading = false, durationMs = dur) }
                                updateAudioDetails(player)
                                applyAudioEffects(player)
                                attachPlaybackNotification(context, player)
                            }
                            Player.STATE_ENDED -> {
                                when (_playerState.value.repeatMode) {
                                    Player.REPEAT_MODE_ONE -> {
                                        player.seekTo(0L)
                                        player.play()
                                    }
                                    else -> nextTrack(fromCompletion = true)
                                }
                            }
                            Player.STATE_IDLE -> Unit
                        }
                    }

                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        if (player !== exoPlayer) return
                        applyAudioEffects(player)
                    }

                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                        if (player !== exoPlayer) return
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            _playerState.update { it.copy(videoAspect = videoSize.width.toFloat() / videoSize.height) }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (player !== exoPlayer) return
                        val currentSong = _playerState.value.currentSong
                        // If video stream fails, try InnerTubeX video fallback once before falling back to audio.
                        if (currentSong != null && _playerState.value.isVideoMode) {
                            if (didVideoFallbackForSongId != currentSong.id) {
                                didVideoFallbackForSongId = currentSong.id
                                val mySeq = playSeq.get()
                                val pos = (player.currentPosition.takeIf { it > 0L } ?: _playerState.value.positionMs).coerceAtLeast(0L)
                                scope.launch {
                                    val fallback = extractTrailerStreamViaInnerTubeX(currentSong.id)
                                    if (fallback != null && mySeq == playSeq.get() && _playerState.value.isVideoMode && _playerState.value.currentSong?.id == currentSong.id) {
                                        val fbAudio = fallback.audioUrl?.takeIf { it.isNotBlank() } ?: fallback.streamUrl
                                        val fbHeaders = mapOf("User-Agent" to fallback.userAgent)
                                        lastVideoAudioUrl = fbAudio
                                        lastVideoHeaders = fbHeaders
                                        _playerState.update { it.copy(isLoading = true, error = null, videoVariants = fallback.variants) }
                                        startExoPlayback(context, currentSong, fbAudio, fallback.streamUrl, fbHeaders, useVideo = true, seekMs = pos)
                                        exoPlayer?.playWhenReady = true
                                    } else if (_playerState.value.currentSong?.id == currentSong.id) {
                                        restartAudio(context, currentSong)
                                    }
                                }
                                return
                            }
                            restartAudio(context, currentSong)
                            return
                        }
                        val nextIdx = activeCandidateIndex + 1
                        val resumePosMs = (player.currentPosition.takeIf { it > 0L } ?: _playerState.value.positionMs).coerceAtLeast(0L)
                        if (currentSong != null &&
                            activeSongId == currentSong.id &&
                            nextIdx in activeAudioCandidates.indices
                        ) {
                            activeCandidateIndex = nextIdx
                            val next = activeAudioCandidates[nextIdx]
                            lastAudioUrl = next.url
                            lastHeaders = next.headers
                            _playerState.update { it.copy(isLoading = true, error = null, currentAudioSource = next) }
                            startExoPlayback(context, currentSong, next.url, null, next.headers, useVideo = false, seekMs = resumePosMs)
                            return
                        }
                        if (currentSong != null && activeSongId == currentSong.id && didFreshRetryForSongId != currentSong.id) {
                            didFreshRetryForSongId = currentSong.id
                            val mySeq = playSeq.get()
                            scope.launch {
                                val refreshed = resolveCandidatesCached(currentSong, effectiveQuality(), forceRefresh = true)
                                val freshFirst = refreshed.firstOrNull()
                                if (freshFirst != null && mySeq == playSeq.get() && _playerState.value.currentSong?.id == currentSong.id) {
                                    activeAudioCandidates = refreshed
                                    activeCandidateIndex = 0
                                    lastAudioUrl = freshFirst.url
                                    lastHeaders = freshFirst.headers
                                    _playerState.update { it.copy(isLoading = true, error = null, activeSources = refreshed, currentAudioSource = freshFirst) }
                                    startExoPlayback(context, currentSong, freshFirst.url, null, freshFirst.headers, useVideo = false, seekMs = resumePosMs)
                                } else if (_playerState.value.currentSong?.id == currentSong.id) {
                                    _playerState.update {
                                        it.copy(
                                            isLoading = false,
                                            isPlaying = false,
                                            error = error.localizedMessage ?: "Playback failed",
                                        )
                                    }
                                }
                            }
                            return
                        }
                        _playerState.update {
                            it.copy(
                                isLoading = false,
                                isPlaying = false,
                                error = error.localizedMessage ?: "Playback failed",
                            )
                        }
                    }
                })
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                exoPlayer?.let { p ->
                    val dur = p.duration.takeIf { it > 0L } ?: _playerState.value.durationMs
                    val remainingSec = sleepTimerEndEpochMs?.let { endMs ->
                        val rem = ((endMs - System.currentTimeMillis()) / 1000L).toInt()
                        if (rem <= 0) {
                            sleepTimerEndEpochMs = null
                            p.pause()
                            null
                        } else rem
                    }
                    _playerState.update {
                        it.copy(
                            positionMs = p.currentPosition.coerceAtLeast(0L),
                            durationMs = dur,
                            sleepTimerRemainingSec = remainingSec,
                        )
                    }
                    delay(if (p.isPlaying) 80L else 350L)
                } ?: delay(350L)
            }
        }
    }

    fun togglePlayPause() {
        val p = exoPlayer
        if (p == null || p.mediaItemCount == 0) {
            // restored queue: nothing loaded yet
            val st = _playerState.value
            st.currentSong?.let { playSong(it, st.queue) }
            return
        }
        if (p.isPlaying) {
            fadeVolume(p, p.volume, 0f, 220L) {
                p.pause()
                p.volume = 1f
            }
        } else {
            p.volume = 0f
            p.play()
            appContext?.let { attachPlaybackNotification(it, p) }
            fadeVolume(p, 0f, 1f, 340L)
        }
    }

    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
        _playerState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun nextTrack(fromCompletion: Boolean = false) {
        val st = _playerState.value
        if (st.queue.isEmpty()) return
        if (fromCompletion && st.repeatMode == Player.REPEAT_MODE_ONE) {
            exoPlayer?.let { p ->
                p.seekTo(0L)
                p.play()
                return
            }
        }
        val nextIdx = st.queueIndex + 1
        if (nextIdx in st.queue.indices) {
            playSong(st.queue[nextIdx], st.queue, slideDirection = 1)
        } else if (st.repeatMode == Player.REPEAT_MODE_ALL) {
            playSong(st.queue.first(), st.queue, slideDirection = 1)
        }
    }

    fun previousTrack() {
        val st = _playerState.value
        val p = exoPlayer
        if (p != null && p.currentPosition > 3500L) {
            seekTo(0L)
            return
        }
        val prevIdx = st.queueIndex - 1
        if (prevIdx in st.queue.indices) {
            playSong(st.queue[prevIdx], st.queue, slideDirection = -1)
        }
    }

    fun pausePlayback() {
        exoPlayer?.let { p ->
            if (p.isPlaying) {
                fadeVolume(p, p.volume, 0f, 220L) {
                    p.pause()
                    p.volume = 1f
                }
            }
        }
    }

    fun stopPlayback() {
        playJob?.cancel()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.remove("saved_queue")?.apply()
        _playerState.update {
            it.copy(
                currentSong = null,
                queue = emptyList(),
                queueIndex = 0,
                isPlaying = false,
                isLoading = false,
                positionMs = 0L,
                error = null,
            )
        }
    }

    fun playQueueIndex(index: Int) {
        val st = _playerState.value
        if (index in st.queue.indices) {
            playSong(st.queue[index], st.queue)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _playerState.update { st ->
            if (fromIndex !in st.queue.indices || toIndex !in st.queue.indices || fromIndex == toIndex) return@update st
            val mutable = st.queue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            val newIdx = when (st.queueIndex) {
                fromIndex -> toIndex
                in (toIndex until fromIndex) -> st.queueIndex + 1
                in ((fromIndex + 1)..toIndex) -> st.queueIndex - 1
                else -> st.queueIndex
            }
            st.copy(queue = mutable, queueIndex = newIdx)
        }
        updateNotificationNav()
    }

    fun removeQueueItem(index: Int) {
        _playerState.update { st ->
            if (index !in st.queue.indices || index == st.queueIndex) return@update st
            val mutable = st.queue.toMutableList()
            mutable.removeAt(index)
            val newIdx = if (index < st.queueIndex) st.queueIndex - 1 else st.queueIndex
            st.copy(queue = mutable, queueIndex = newIdx)
        }
        updateNotificationNav()
    }

    fun toggleFavorite(song: SongItem) {
        val ctx = appContext ?: return
        val current = _playerState.value.favoriteSongs
        val updated = if (current.any { it.id == song.id }) {
            current.filterNot { it.id == song.id }
        } else {
            listOf(song) + current
        }
        _playerState.update { it.copy(favoriteSongs = updated) }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES, serializeRecentSongs(updated))
            .apply()
        updateNotificationNav()
    }

    fun createPlaylist(name: String, initialSong: SongItem? = null): MusicPlaylist? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        val ctx = appContext ?: return null
        val pl = MusicPlaylist(
            id = "pl_${System.currentTimeMillis()}",
            name = trimmed,
            songs = listOfNotNull(initialSong),
        )
        val updated = listOf(pl) + _playerState.value.playlists
        _playerState.update { it.copy(playlists = updated) }
        savePlaylists(ctx, updated)
        return pl
    }

    fun addSongToPlaylist(playlistId: String, song: SongItem) {
        val ctx = appContext ?: return
        val updated = _playerState.value.playlists.map { pl ->
            if (pl.id == playlistId && pl.songs.none { it.id == song.id }) {
                pl.copy(songs = pl.songs + song)
            } else pl
        }
        _playerState.update { it.copy(playlists = updated) }
        savePlaylists(ctx, updated)
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        val ctx = appContext ?: return
        val updated = _playerState.value.playlists.map { pl ->
            if (pl.id == playlistId) pl.copy(songs = pl.songs.filterNot { it.id == songId }) else pl
        }
        _playerState.update { it.copy(playlists = updated) }
        savePlaylists(ctx, updated)
    }

    fun deletePlaylist(playlistId: String) {
        val ctx = appContext ?: return
        val updated = _playerState.value.playlists.filterNot { it.id == playlistId }
        _playerState.update { it.copy(playlists = updated) }
        savePlaylists(ctx, updated)
    }

    fun recordSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val ctx = appContext ?: return
        val updated = (listOf(trimmed) + _playerState.value.recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(15)
        _playerState.update { it.copy(recentSearches = updated) }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEARCH_HISTORY, JSONArray(updated).toString())
            .apply()
    }

    fun removeSearchHistory(query: String) {
        val ctx = appContext ?: return
        val updated = _playerState.value.recentSearches.filterNot { it == query }
        _playerState.update { it.copy(recentSearches = updated) }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEARCH_HISTORY, JSONArray(updated).toString())
            .apply()
    }

    fun clearSearchHistory() {
        val ctx = appContext ?: return
        _playerState.update { it.copy(recentSearches = emptyList()) }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SEARCH_HISTORY)
            .apply()
    }

    private fun pureTitleKey(song: SongItem): String =
        song.title.lowercase()
            .substringBefore('(')
            .substringBefore('[')
            .substringBefore(" - ")
            .substringBefore(" feat")
            .substringBefore(" ft.")
            .filter { it.isLetterOrDigit() }
            .ifEmpty { song.id }

    private fun titleKey(song: SongItem) =
        pureTitleKey(song) + "|" + song.artists.firstOrNull()?.name.orEmpty().lowercase()

    private fun persistQueue(ctx: Context) {
        scope.launch {
            kotlinx.coroutines.yield() // let init load settings first
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = loadPlaylists(prefs.getString("saved_queue", null)).firstOrNull()
            val st = _playerState.value
            if (st.on(MusicFlag.PersistentQueue) && st.currentSong == null && saved != null && saved.songs.isNotEmpty()) {
                val index = (saved.name.toIntOrNull() ?: 0).coerceIn(0, saved.songs.lastIndex)
                _playerState.update { it.copy(queue = saved.songs, queueIndex = index) }
            }
            var last: Pair<List<SongItem>, Int>? = null
            _playerState.collect {
                val now = it.queue to it.queueIndex
                if (now == last || it.queue.isEmpty() || !it.on(MusicFlag.PersistentQueue)) return@collect
                last = now
                val json = JSONObject().put("id", "q").put("name", it.queueIndex.toString())
                    .put("songs", JSONArray(serializeRecentSongs(it.queue)))
                prefs.edit().putString("saved_queue", JSONArray().put(json).toString()).apply()
            }
        }
    }

    private suspend fun matchQueriesInParallel(
        queries: List<String>,
        onProgress: (String) -> Unit,
    ): List<SongItem> {
        if (queries.isEmpty()) return emptyList()
        val limited = queries.distinct().take(150)
        val matched = mutableListOf<SongItem>()
        limited.chunked(6).forEachIndexed { batchIdx, batch ->
            onProgress("Matching ${minOf((batchIdx + 1) * 6, limited.size)} of ${limited.size}…")
            val batchRes = kotlinx.coroutines.coroutineScope {
                batch.map { q ->
                    async(Dispatchers.IO) {
                        search(q, SearchFilter.SONGS).getOrNull()?.items?.filterIsInstance<SongItem>()?.firstOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
            matched.addAll(batchRes)
        }
        return matched
    }

    /** Imports a YouTube / YouTube Music / Spotify / Apple playlist link, "Artist - Title" lines, M3U, CSV, or JSON. */
    suspend fun importPlaylist(name: String, input: String, onProgress: (String) -> Unit): Result<Int> = runCatching {
        val trimmed = input.trim()
        require(trimmed.isNotBlank()) { "Paste a playlist link or track list." }
        var resolvedName = name.trim()
        val listId = Regex("[?&]list=([A-Za-z0-9_-]+)").find(trimmed)?.groupValues?.get(1)
            ?: Regex("""youtube\.com/browse/(VL[A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE).find(trimmed)?.groupValues?.get(1)
        val spotifyMatch = Regex("""open\.spotify\.com/(?:intl-[a-z-]+/)?(playlist|album|track)/([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE).find(trimmed)

        val songs: List<SongItem> = if (listId != null) {
            onProgress("Fetching YouTube playlist…")
            val cleanId = listId.removePrefix("VL")
            val page = getPlaylist(cleanId).getOrNull()?.takeIf { it.items.items.isNotEmpty() }
                ?: getPlaylist("VL$cleanId").getOrNull()?.takeIf { it.items.items.isNotEmpty() }
                ?: getPlaylist(listId).getOrNull()
            if (resolvedName.isBlank()) {
                resolvedName = page?.playlist?.title?.takeIf { it.isNotBlank() } ?: "YouTube Playlist"
            }
            val direct = page?.items?.items?.filterIsInstance<SongItem>().orEmpty()
            if (direct.isNotEmpty()) {
                direct
            } else {
                val watchItems = withContext(Dispatchers.IO) {
                    runCatching { innerTube.watchQueue(playlistId = cleanId).items.items }.getOrDefault(emptyList())
                }.filterIsInstance<SongItem>()
                if (watchItems.isNotEmpty()) {
                    watchItems
                } else {
                    // Fallback: scrape YouTube playlist HTML ytInitialData titles
                    val html = withContext(Dispatchers.IO) {
                        runCatching {
                            val req = okhttp3.Request.Builder()
                                .url("https://www.youtube.com/playlist?list=$cleanId")
                                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
                                .build()
                            okHttpBase.newCall(req).execute().use { resp -> if (resp.isSuccessful) resp.body.string() else "" }
                        }.getOrDefault("")
                    }
                    if (resolvedName == "YouTube Playlist" || resolvedName.isBlank()) {
                        val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                            .find(html)?.groupValues?.get(1)?.trim()
                        if (!ogTitle.isNullOrBlank()) resolvedName = ogTitle
                    }
                    val ytQueries = Regex(""""playlistVideoRenderer":\{.*?"title":\{"runs":\[\{"text":"([^"]+)"""")
                        .findAll(html)
                        .map { it.groupValues[1].trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .toList()
                    matchQueriesInParallel(ytQueries, onProgress)
                }
            }
        } else if (spotifyMatch != null) {
            val kind = spotifyMatch.groupValues[1].lowercase()
            val sid = spotifyMatch.groupValues[2]
            onProgress("Fetching Spotify $kind…")
            val embedUrl = "https://open.spotify.com/embed/$kind/$sid"
            val html = withContext(Dispatchers.IO) {
                runCatching {
                    val req = okhttp3.Request.Builder()
                        .url(embedUrl)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
                        .build()
                    okHttpBase.newCall(req).execute().use { resp -> if (resp.isSuccessful) resp.body.string() else "" }
                }.getOrDefault("")
            }
            val nextJson = Regex("""<script\s+id=["']__NEXT_DATA__["'][^>]*>(.*?)</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1)
            val queries = mutableListOf<String>()
            if (!nextJson.isNullOrBlank()) {
                runCatching {
                    val entity = JSONObject(nextJson)
                        .optJSONObject("props")
                        ?.optJSONObject("pageProps")
                        ?.optJSONObject("state")
                        ?.optJSONObject("data")
                        ?.optJSONObject("entity")
                    val entityName = entity?.optString("name")?.trim().orEmpty()
                    if (resolvedName.isBlank() && entityName.isNotBlank()) {
                        resolvedName = entityName
                    }
                    val trackList = entity?.optJSONArray("trackList")
                    if (trackList != null && trackList.length() > 0) {
                        for (i in 0 until minOf(trackList.length(), 150)) {
                            val t = trackList.optJSONObject(i) ?: continue
                            val tTitle = t.optString("title").trim()
                            val tArtist = t.optString("subtitle").replace('\u00A0', ' ').trim()
                            val q = "$tTitle $tArtist".trim()
                            if (q.isNotBlank()) queries.add(q)
                        }
                    } else if (kind == "track" && entityName.isNotBlank()) {
                        val sub = entity?.optString("subtitle").orEmpty().replace('\u00A0', ' ').trim()
                        queries.add("$entityName $sub".trim())
                    }
                }
            }
            if (resolvedName.isBlank()) resolvedName = "Spotify Playlist"
            matchQueriesInParallel(queries, onProgress)
        } else if (trimmed.startsWith("http", ignoreCase = true) && trimmed.contains("music.apple.com/", ignoreCase = true)) {
            onProgress("Fetching Apple Music playlist…")
            val html = withContext(Dispatchers.IO) {
                runCatching {
                    val req = okhttp3.Request.Builder()
                        .url(trimmed)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
                        .build()
                    okHttpBase.newCall(req).execute().use { resp -> if (resp.isSuccessful) resp.body.string() else "" }
                }.getOrDefault("")
            }
            if (resolvedName.isBlank()) {
                val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1)
                    ?.replace(Regex("""\s+on\s+Apple\s+Music$""", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                if (!ogTitle.isNullOrBlank()) resolvedName = ogTitle
            }
            val serverData = Regex("""<script[^>]+id=["']serialized-server-data["'][^>]*>(.*?)</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1).orEmpty()
            val appleQueries = Regex(""""title":"([^"]+)".*?"artistName":"([^"]+)"""")
                .findAll(serverData)
                .map { "${it.groupValues[1]} ${it.groupValues[2]}".trim() }
                .filter { it.isNotBlank() && !it.equals(resolvedName, true) }
                .distinct()
                .toList()
            val fallbackQueries = if (appleQueries.isNotEmpty()) appleQueries else {
                Regex("""<meta[^>]+(?:name|property)=["']music:song["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .findAll(html)
                    .mapNotNull { m ->
                        val slug = m.groupValues[1].substringAfter("/song/", "").substringBefore("/")
                        slug.replace('-', ' ').trim().takeIf { it.isNotBlank() }
                    }
                    .distinct()
                    .toList()
            }
            if (resolvedName.isBlank()) resolvedName = "Apple Music Playlist"
            matchQueriesInParallel(fallbackQueries, onProgress)
        } else if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            if (resolvedName.isBlank()) resolvedName = "Imported Playlist"
            val arr = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                val root = JSONObject(trimmed)
                if (resolvedName == "Imported Playlist") {
                    root.optString("name").ifBlank { root.optString("title") }.takeIf { it.isNotBlank() }?.let { resolvedName = it }
                }
                root.optJSONArray("tracks") ?: root.optJSONArray("items") ?: root.optJSONArray("songs") ?: JSONArray()
            }
            val queries = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val t = obj.optString("title").ifBlank { obj.optString("name") }.trim()
                val a = obj.optString("artist").ifBlank { obj.optString("artists") }.trim()
                "$a $t".trim().takeIf { it.isNotBlank() }
            }
            matchQueriesInParallel(queries, onProgress)
        } else {
            if (resolvedName.isBlank()) resolvedName = "Imported Playlist"
            var lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.any { it.startsWith("#EXTINF", ignoreCase = true) }) {
                lines = lines.filter { it.startsWith("#EXTINF", ignoreCase = true) }
                    .map { it.substringAfter(',').trim() }
                    .filter { it.isNotBlank() }
            } else if (lines.size > 1 && lines.first().contains(",")) {
                val comma = Regex(""",(?=(?:[^"]*"[^"]*")*[^"]*$)""")
                val head = lines.first().split(comma).map { it.trim('"').trim().lowercase() }
                val t = head.indexOfFirst { it in listOf("track name", "title", "track", "song", "name") }
                val a = head.indexOfFirst { it.startsWith("artist") }
                if (t >= 0) {
                    lines = lines.drop(1).map { line ->
                        val cells = line.split(comma).map { it.trim('"') }
                        "${if (a >= 0) cells.getOrElse(a) { "" } else ""} ${cells.getOrElse(t) { "" }}".trim()
                    }.filter { it.isNotEmpty() }
                }
            }
            require(lines.size <= 300) { "Import up to 300 songs at a time." }
            matchQueriesInParallel(lines, onProgress)
        }.distinctBy { it.id }
        require(songs.isNotEmpty()) { "No songs found." }
        val finalName = resolvedName.ifBlank { "Imported Playlist" }
        val created = requireNotNull(createPlaylist(finalName)) { "Could not create the playlist." }
        songs.forEach { addSongToPlaylist(created.id, it) }
        songs.size
    }

    private fun savePlaylists(ctx: Context, list: List<MusicPlaylist>) {
        val arr = JSONArray()
        list.forEach { pl ->
            arr.put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("songs", JSONArray(serializeRecentSongs(pl.songs)))
                }
            )
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAYLISTS, arr.toString())
            .apply()
    }

    private fun loadPlaylists(raw: String?): List<MusicPlaylist> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = o.optString("name", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val songs = loadRecentSongs(o.optJSONArray("songs")?.toString())
                MusicPlaylist(id = id, name = name, songs = songs)
            }
        }.getOrElse { emptyList() }
    }

    private fun loadSearchHistory(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
        }.getOrElse { emptyList() }
    }

    private fun recordSongPlay(song: SongItem) {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updatedRecents = (listOf(song) + _playerState.value.recentSongs.filterNot { it.id == song.id }).take(20)

        val countsJson = runCatching {
            JSONObject(prefs.getString(KEY_ARTIST_COUNTS, "{}") ?: "{}")
        }.getOrElse { JSONObject() }

        song.artists.firstOrNull()?.name?.trim()?.takeIf { it.isNotBlank() }?.let { primaryArtist ->
            countsJson.put(primaryArtist, countsJson.optInt(primaryArtist, 0) + 1)
        }

        val topArtist = computeTopArtist(countsJson.toString())
        _playerState.update { it.copy(recentSongs = updatedRecents, topArtist = topArtist) }

        prefs.edit()
            .putString(KEY_RECENT_SONGS, serializeRecentSongs(updatedRecents))
            .putString(KEY_ARTIST_COUNTS, countsJson.toString())
            .apply()
    }

    fun toggleFollowArtist(artist: ArtistItem) {
        val current = _playerState.value.followedArtists
        val exists = current.any { it.id == artist.id }
        val updated = if (exists) current.filterNot { it.id == artist.id } else listOf(artist) + current
        _playerState.update { it.copy(followedArtists = updated) }
        val arr = JSONArray()
        updated.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("title", a.title)
                put("thumbnail", a.thumbnail.orEmpty())
                put("subtitle", a.subtitle.orEmpty())
            })
        }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY_FOLLOWED_ARTISTS, arr.toString())?.apply()
    }

    private fun loadFollowedArtists(raw: String?): List<ArtistItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").trim()
                val title = o.optString("title").trim()
                if (id.isBlank() || title.isBlank()) return@mapNotNull null
                ArtistItem(
                    id = id,
                    title = title,
                    thumbnail = o.optString("thumbnail").takeIf { it.isNotBlank() },
                    subtitle = o.optString("subtitle").takeIf { it.isNotBlank() },
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun computeTopArtist(rawJson: String?): String? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(rawJson)
            var bestName: String? = null
            var bestCount = 0
            val keys = obj.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val c = obj.optInt(name, 0)
                if (c > bestCount) {
                    bestCount = c
                    bestName = name
                }
            }
            bestName
        }.getOrNull()
    }

    internal fun serializeRecentSongs(songs: List<SongItem>): String {
        val arr = JSONArray()
        songs.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("thumbnail", s.thumbnail ?: "")
                    put("durationSeconds", s.durationSeconds ?: -1)
                    put("albumName", s.album?.name ?: "")
                    put("albumId", s.album?.id ?: "")
                    val artistsArr = JSONArray()
                    s.artists.forEach { a ->
                        artistsArr.put(JSONObject().apply {
                            put("name", a.name)
                            put("id", a.id ?: "")
                        })
                    }
                    put("artists", artistsArr)
                }
            )
        }
        return arr.toString()
    }

    internal fun loadRecentSongs(raw: String?): List<SongItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<SongItem>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val title = o.optString("title", "").takeIf { it.isNotBlank() } ?: continue
                val thumb = o.optString("thumbnail", "").takeIf { it.isNotBlank() }
                val dur = o.optInt("durationSeconds", -1).takeIf { it > 0 }
                val albName = o.optString("albumName", "").takeIf { it.isNotBlank() }
                val albId = o.optString("albumId", "").takeIf { it.isNotBlank() }
                val artistsArr = o.optJSONArray("artists")
                val artists = mutableListOf<ArtistRef>()
                if (artistsArr != null) {
                    for (j in 0 until artistsArr.length()) {
                        val ao = artistsArr.optJSONObject(j) ?: continue
                        val an = ao.optString("name", "").takeIf { it.isNotBlank() } ?: continue
                        val aid = ao.optString("id", "").takeIf { it.isNotBlank() }
                        artists.add(ArtistRef(an, aid))
                    }
                }
                list.add(
                    SongItem(
                        id = id,
                        title = title,
                        thumbnail = thumb,
                        artists = artists,
                        album = if (albName != null && albId != null) AlbumRef(albName, albId) else null,
                        durationSeconds = dur,
                    )
                )
            }
            list
        }.getOrElse { emptyList() }
    }

    fun stop() {
        playJob?.cancel()
        progressJob?.cancel()
        exoPlayer?.stop()
        ActivePlayerHolder.detach()
        appContext?.let { ctx ->
            runCatching {
                ctx.startService(
                    Intent(ctx, PlayerNotificationService::class.java).apply {
                        action = PlayerNotificationService.ACTION_DETACH
                    }
                )
            }
        }
        _playerState.update {
            it.copy(
                currentSong = null,
                isPlaying = false,
                isLoading = false,
                positionMs = 0L,
                error = null,
                lyrics = null,
                syncedLyrics = emptyList(),
                lyricsSource = null,
                lyricsOptions = emptyList(),
            )
        }
    }

    fun highResArtworkUrl(url: String?): String? {
        if (url.isNullOrBlank()) return url
        return when {
            url.contains("googleusercontent.com") -> {
                url.replace(Regex("""=w\d+-h\d+[^&\s]*"""), "=w1080-h1080-l90-rj")
                    .replace(Regex("""=s\d+[^&\s]*"""), "=s1080")
            }
            url.contains("i.ytimg.com") -> {
                url.replace("/hqdefault.jpg", "/maxresdefault.jpg")
                    .replace("/mqdefault.jpg", "/maxresdefault.jpg")
                    .replace("/default.jpg", "/hqdefault.jpg")
            }
            else -> url
        }
    }
}

/**
 * Lightweight 360-degree binaural panning processor for 8D Audio mode.
 * Only activates on 16-bit stereo PCM streams when [enabled] is true.
 */
@OptIn(UnstableApi::class)
private class Spatial8DAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var enabled: Boolean = false
    private var phaseRad: Double = 0.0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        if (!enabled) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(1)
        // ~10 seconds per full 360° circle
        val stepRad = (2.0 * PI) / (sr * 10.0)
        while (inputBuffer.remaining() >= 4) {
            val left = inputBuffer.short.toInt()
            val right = inputBuffer.short.toInt()
            // Blend pan gain with 0.34 center floor so neither ear drops completely silent
            val pan = (sin(phaseRad) * 0.5 + 0.5) // 0..1
            val leftGain = 0.34 + 0.66 * cos(pan * (PI / 2.0))
            val rightGain = 0.34 + 0.66 * sin(pan * (PI / 2.0))
            val outL = (left * leftGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            val outR = (right * rightGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out.putShort(outL)
            out.putShort(outR)
            phaseRad += stepRad
            if (phaseRad >= 2.0 * PI) phaseRad -= 2.0 * PI
        }
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }
}
