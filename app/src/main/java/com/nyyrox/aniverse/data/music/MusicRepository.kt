package com.nyyrox.aniverse.data.music

import android.content.Context
import android.content.Intent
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
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.pages.AlbumPage
import com.metrolist.innertubex.pages.AlbumRef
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
import kotlinx.coroutines.withContext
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
    val recentSearches: List<String> = emptyList(),
    val topArtist: String? = null,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val sleepTimerRemainingSec: Int? = null,
    val playbackSpeed: Float = 1.0f,
    val videoAvailable: Boolean = false,
    val isVideoMode: Boolean = false,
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
    private const val KEY_SEARCH_HISTORY = "search_history_json"
    private const val KEY_SOURCE_PRIORITY = "audio_source_priority"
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
        val recents = loadRecentSongs(prefs.getString(KEY_RECENT_SONGS, null))
        val favorites = loadRecentSongs(prefs.getString(KEY_FAVORITES, null))
        val playlists = loadPlaylists(prefs.getString(KEY_PLAYLISTS, null))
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
        DownloadRepository.init(app)
        YouTubeTrailerExtractor.innerTubeVideoResolver = { videoId ->
            extractTrailerStreamViaInnerTubeX(videoId)
        }
        _playerState.update {
            it.copy(
                mobileQuality = mobileQ,
                flags = flags,
                sourcePriority = savedPriority,
                audioQuality = savedQuality,
                extraMotionEffects = motion,
                autoPlayRelated = autoQ,
                recentSongs = recents,
                favoriteSongs = favorites,
                playlists = playlists,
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

    fun refreshCurrentTrackSource() {
        val song = _playerState.value.currentSong ?: return
        playSong(song, _playerState.value.queue.ifEmpty { listOf(song) })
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
    ): List<AudioCandidate> {
        val cacheKey = "${song.id}:${quality.name}"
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
        )
        if (fresh.isNotEmpty()) {
            resolvedStreamCache.put(cacheKey, (now + STREAM_CACHE_TTL_MS) to fresh)
        }
        return fresh
    }

    /** Preload stream URLs in background for upcoming queue / explore / search tracks. */
    fun preloadSongs(songs: List<SongItem>) {
        if (songs.isEmpty()) return
        val quality = effectiveQuality()
        val now = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            songs.distinctBy { it.id }.take(4).forEach { s ->
                val cacheKey = "${s.id}:${quality.name}"
                val hit = resolvedStreamCache.get(cacheKey)
                if (hit == null || hit.first <= now) {
                    runCatching { resolveCandidatesCached(s, quality) }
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

    fun playSong(song: SongItem, queue: List<SongItem> = listOf(song), slideDirection: Int = 1) {
        val ctx = appContext ?: return
        val mySeq = playSeq.incrementAndGet()
        playJob?.cancel()
        activeSongId = song.id
        didFreshRetryForSongId = null
        activeAudioCandidates = emptyList()
        activeCandidateIndex = 0
        exoPlayer?.let { p ->
            p.stop()
            p.clearMediaItems()
        }
        val normalizedQueue = if (queue.any { it.id == song.id }) queue else listOf(song) + queue
        val idx = normalizedQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        recordSongPlay(song)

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
                    if (normalizedQueue.size <= 1 && _playerState.value.autoPlayRelated) {
                        launch(Dispatchers.IO) {
                            runCatching { innerTube.watchQueue(videoId = song.id) }.onSuccess { wq ->
                                val related = wq.items.items.filter { it.id != song.id }
                                if (related.isNotEmpty()) {
                                    _playerState.update { st ->
                                        if (st.currentSong?.id == song.id && st.queue.size <= 1) st.copy(queue = listOf(song) + related, queueIndex = 0) else st
                                    }
                                    updateNotificationNav()
                                    preloadSongs(related.take(2))
                                }
                            }
                        }
                    }
                    return@launch
                }
            }
            if (_playerState.value.on(MusicFlag.AutoDownloadWifi) && isUnmeteredWifi(ctx)) {
                DownloadRepository.download(song)
            }
            val quality = effectiveQuality()
            val candidates = resolveCandidatesCached(song, quality)
            if (mySeq != playSeq.get() || _playerState.value.currentSong?.id != song.id) return@launch

            val first = candidates.firstOrNull()
            if (first == null) {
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
                return@launch
            }

            activeAudioCandidates = candidates
            activeCandidateIndex = 0
            activeSongId = song.id
            lastAudioUrl = first.url
            lastVideoUrl = null
            lastHeaders = first.headers
            _playerState.update { it.copy(activeSources = candidates, currentAudioSource = first) }

            startExoPlayback(ctx, song, first.url, null, first.headers, useVideo = false, seekMs = 0L)
            loadLyricsAsync(song)
            preloadSongs(normalizedQueue.drop(idx + 1).take(2))

            // If queue only had this single song, populate related up-next tracks in background
            if (normalizedQueue.size <= 1 && _playerState.value.autoPlayRelated) {
                launch(Dispatchers.IO) {
                    runCatching { innerTube.watchQueue(videoId = song.id) }.onSuccess { wq ->
                        val related = wq.items.items.filter { it.id != song.id }
                        if (related.isNotEmpty()) {
                            _playerState.update { st ->
                                if (st.currentSong?.id == song.id && st.queue.size <= 1) {
                                    st.copy(queue = listOf(song) + related, queueIndex = 0)
                                } else st
                            }
                            updateNotificationNav()
                            preloadSongs(related.take(2))
                        }
                    }
                }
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

        val finalSource = if (videoSource != null) {
            MergingMediaSource(videoSource, audioSource)
        } else {
            audioSource
        }

        player.setMediaSource(finalSource)
        if (seekMs > 0L) player.seekTo(seekMs)
        player.setPlaybackSpeed(_playerState.value.playbackSpeed)
        player.prepare()
        player.playWhenReady = true
        attachPlaybackNotification(context, player)
        startProgressTicker()
    }

    fun toggleVideoMode() {
        val ctx = appContext ?: return
        val st = _playerState.value
        val song = st.currentSong ?: return
        val audioUrl = lastAudioUrl ?: return
        val videoUrl = lastVideoUrl
        if (videoUrl.isNullOrBlank()) return
        val nextMode = !st.isVideoMode
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: st.positionMs
        _playerState.update { it.copy(isVideoMode = nextMode, isLoading = true) }
        startExoPlayback(ctx, song, audioUrl, videoUrl, lastHeaders, useVideo = nextMode, seekMs = currentPos)
    }

    fun selectVideoQuality(variant: com.nyyrox.aniverse.data.extractor.TrailerQualityVariant) {
        val ctx = appContext ?: return
        val st = _playerState.value
        val song = st.currentSong ?: return
        val audioUrl = lastAudioUrl ?: return
        lastVideoUrl = variant.streamUrl
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: st.positionMs
        _playerState.update {
            it.copy(
                selectedVideoQualityLabel = variant.label,
                isVideoMode = true,
                isLoading = true,
            )
        }
        startExoPlayback(ctx, song, audioUrl, variant.streamUrl, lastHeaders, useVideo = true, seekMs = currentPos)
    }

    private suspend fun extractTrailerStreamViaInnerTubeX(videoId: String): com.nyyrox.aniverse.data.extractor.ExtractedTrailerStream? {
        return withContext(Dispatchers.IO) {
            val v720 = runCatching {
                val hints = ContentHints(wantVideo = true, maxVideoHeight = 1080)
                    .withStreamCapabilities(
                        allowHls = true,
                        allowSabr = true,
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
        _playerState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        val next = when (_playerState.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _playerState.update { it.copy(repeatMode = next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        exoPlayer?.setPlaybackSpeed(clamped)
        _playerState.update { it.copy(playbackSpeed = clamped) }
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
        val hasNext = st.queueIndex + 1 in st.queue.indices
        val hasPrev = st.queueIndex > 0 || st.queue.size > 1
        ActivePlayerHolder.attach(
            exoPlayer = player,
            skipNext = { nextTrack() },
            skipPrev = { previousTrack() },
            hasNextEp = hasNext,
            hasPrevEp = hasPrev,
            isMusic = true,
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
        val hasNext = st.queueIndex + 1 in st.queue.indices
        val hasPrev = st.queueIndex > 0 || st.queue.size > 1
        ActivePlayerHolder.updateNavigation(
            hasNextEp = hasNext,
            hasPrevEp = hasPrev,
            skipNext = { nextTrack() },
            skipPrev = { previousTrack() },
        )
        runCatching {
            ctx.startService(
                Intent(ctx, PlayerNotificationService::class.java).apply {
                    action = PlayerNotificationService.ACTION_UPDATE
                }
            )
        }
    }

    private fun ensurePlayer(context: Context): ExoPlayer {
        exoPlayer?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build().also { player ->
                player.skipSilenceEnabled = _playerState.value.on(MusicFlag.SkipSilence)
                player.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _playerState.update { it.copy(isPlaying = isPlaying) }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> _playerState.update { it.copy(isLoading = true) }
                            Player.STATE_READY -> {
                                val dur = player.duration.takeIf { it > 0L } ?: _playerState.value.durationMs
                                _playerState.update { it.copy(isLoading = false, durationMs = dur) }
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

                    override fun onPlayerError(error: PlaybackException) {
                        val currentSong = _playerState.value.currentSong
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
                            val keepVideo = _playerState.value.isVideoMode
                            startExoPlayback(
                                context = context,
                                song = currentSong,
                                audioUrl = next.url,
                                videoUrl = if (keepVideo) lastVideoUrl else null,
                                headers = next.headers,
                                useVideo = keepVideo,
                                seekMs = resumePosMs,
                            )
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
                exoPlayer = player
            }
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
        val p = exoPlayer ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
        _playerState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun nextTrack(fromCompletion: Boolean = false) {
        val st = _playerState.value
        if (st.queue.isEmpty()) return
        if (st.shuffleEnabled && st.queue.size > 1) {
            val candidates = st.queue.indices.filter { it != st.queueIndex }
            val pick = candidates.randomOrNull() ?: return
            playSong(st.queue[pick], st.queue, slideDirection = 1)
            return
        }
        val nextIdx = st.queueIndex + 1
        if (nextIdx in st.queue.indices) {
            playSong(st.queue[nextIdx], st.queue, slideDirection = 1)
        } else if (fromCompletion && st.repeatMode == Player.REPEAT_MODE_ALL) {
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
        exoPlayer?.let { if (it.isPlaying) it.pause() }
    }

    fun stopPlayback() {
        playJob?.cancel()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _playerState.update {
            it.copy(
                currentSong = null,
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
