package com.nyyrox.aniverse.data.download

import com.nyyrox.aniverse.data.movie.MovieRepository
import android.content.Context
import android.util.Log
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.Provider
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.data.extractor.ServerType
import com.nyyrox.aniverse.player.StreamSniffer
import com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver
import com.nyyrox.aniverse.data.mapping.AnimeMappingRepository
import com.nyyrox.aniverse.data.mapping.AniBridgeResolver
import com.nyyrox.aniverse.data.manga.MangaChapter
import com.nyyrox.aniverse.data.manga.MangaRepository
import com.nyyrox.aniverse.data.novel.INovelSourceRepository
import com.nyyrox.aniverse.data.novel.NovelChapter
import com.nyyrox.aniverse.data.novel.NovelChapterContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import android.net.Uri

class DownloadManager(private val context: Context) {
    companion object {
        @Volatile
        var instance: DownloadManager? = null

        fun getInstance(context: Context): DownloadManager {
            return instance ?: synchronized(this) {
                instance ?: DownloadManager(context.applicationContext).also { instance = it }
            }
        }

        fun normalizeTmdbImageUrl(raw: String?, isBackdrop: Boolean = false): String? {
            if (raw.isNullOrBlank()) return null
            if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
            val f = File(raw)
            if (f.exists() && f.length() > 0) return f.absolutePath
            if (raw.startsWith("/data/") || raw.startsWith("/storage/") || raw.contains("\\")) return null
            val clean = raw.trim().removePrefix("/")
            if (clean.isBlank()) return null
            val size = if (isBackdrop) "w780" else "w500"
            return "https://image.tmdb.org/t/p/$size/$clean"
        }

        internal fun matchBestStreamForQuality(
            streams: List<com.nyyrox.aniverse.data.movie.MovieStream>,
            requestedQuality: String,
            expectsMultiAudio: Boolean = false,
            preferredFormat: String? = null,
            preferredHostTag: String? = null
        ): com.nyyrox.aniverse.data.movie.MovieStream? {
            if (streams.isEmpty()) return null
            val qTrim = requestedQuality.trim()
            val prefFmt = preferredFormat?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            val prefTagTokens = preferredHostTag.orEmpty().lowercase()
                .split(Regex("""[^a-z0-9.+]+"""))
                .filter { it.length >= 2 && it !in setOf("mp4", "hls", "mkv", "webm", "auto", "hd", "2160p", "1440p", "1080p", "720p", "480p", "360p") }
                .toSet()

            fun multiAudioBonus(s: com.nyyrox.aniverse.data.movie.MovieStream): Int {
                val hay = "${s.quality} ${s.downloadFileName.orEmpty()} ${s.streamUrl}".lowercase()
                var b = 0
                if (hay.contains("multi")) b += 80
                if (hay.contains("dual")) b += 50
                if (hay.contains("hindi") && (hay.contains("eng") || hay.contains("english"))) b += 40
                if (hay.contains("eac3") || hay.contains("dd+") || hay.contains("ac3") || hay.contains("truehd") || hay.contains("atmos") || hay.contains("dts") || hay.contains("5.1")) b += 20
                if (s.format.equals("mkv", ignoreCase = true) || hay.contains(".mkv")) b += 20
                return b
            }

            fun formatAndTagBonus(s: com.nyyrox.aniverse.data.movie.MovieStream): Int {
                val hay = "${s.quality} ${s.downloadFileName.orEmpty()} ${s.streamUrl}".lowercase()
                var b = 0
                if (prefFmt != null && (s.format.equals(prefFmt, ignoreCase = true) || hay.contains(".$prefFmt"))) {
                    b += 45
                }
                prefTagTokens.forEach { tok ->
                    if (hay.contains(tok)) b += 15
                }
                return b
            }

            if (qTrim.isBlank() || qTrim.equals("Auto HD", ignoreCase = true) || qTrim.equals("Auto", ignoreCase = true)) {
                return streams.maxWithOrNull(
                    compareBy<com.nyyrox.aniverse.data.movie.MovieStream> { it.resolutionNum ?: 0 }
                        .thenBy { if (expectsMultiAudio) multiAudioBonus(it) else 0 }
                        .thenBy { formatAndTagBonus(it) }
                ) ?: streams.firstOrNull()
            }
            val exactMatches = streams.filter { it.quality.trim().equals(qTrim, ignoreCase = true) }
            if (exactMatches.isNotEmpty()) {
                return if (exactMatches.size > 1 && (expectsMultiAudio || prefFmt != null || prefTagTokens.isNotEmpty())) {
                    exactMatches.maxByOrNull { (if (expectsMultiAudio) multiAudioBonus(it) else 0) + formatAndTagBonus(it) }
                } else {
                    exactMatches.first()
                }
            }

            val nthMatch = Regex("""^(.*?)\s+#(\d+)$""").find(qTrim)
            val baseQuery = nthMatch?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { qTrim }
            val nthIndex = nthMatch?.groupValues?.getOrNull(2)?.toIntOrNull()?.minus(1)?.coerceAtLeast(0)
            if (nthIndex != null) {
                val exactDupes = streams.filter { it.quality.trim().equals(baseQuery, ignoreCase = true) }
                if (nthIndex in exactDupes.indices) return exactDupes[nthIndex]
            }

            val reqRes = when {
                baseQuery.contains("2160") || baseQuery.contains("4k", ignoreCase = true) -> 2160
                baseQuery.contains("1440") || baseQuery.contains("2k", ignoreCase = true) -> 1440
                baseQuery.contains("1080") -> 1080
                baseQuery.contains("720") -> 720
                baseQuery.contains("480") -> 480
                baseQuery.contains("360") -> 360
                else -> Regex("""(\d{3,4})p""").find(baseQuery)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            val reqTokens = baseQuery.lowercase()
                .split(Regex("""[^a-z0-9.+]+"""))
                .filter { it.length >= 2 && it !in setOf("mp4", "hls", "auto", "hd") }
                .toSet()

            val scored = streams.map { s ->
                var score = 0
                val sLow = (s.quality + " " + s.downloadFileName.orEmpty() + " " + s.sizeLabel.orEmpty() + " " + s.format).lowercase()
                val sRes = s.resolutionNum ?: when {
                    sLow.contains("2160") || sLow.contains("4k") -> 2160
                    sLow.contains("1440") || sLow.contains("2k") -> 1440
                    sLow.contains("1080") -> 1080
                    sLow.contains("720") -> 720
                    sLow.contains("480") -> 480
                    sLow.contains("360") -> 360
                    else -> 0
                }
                if (reqRes != null) {
                    if (sRes == reqRes) score += 200
                    else score -= kotlin.math.abs(sRes - reqRes) / 10
                }
                reqTokens.forEach { tok ->
                    if (sLow.contains(tok)) score += 30
                }
                if (expectsMultiAudio) {
                    score += multiAudioBonus(s)
                }
                score += formatAndTagBonus(s)
                s to score
            }.sortedByDescending { it.second }

            return if (nthIndex != null) {
                scored.getOrNull(nthIndex)?.first ?: scored.firstOrNull()?.first
            } else {
                scored.firstOrNull()?.first
            } ?: streams.firstOrNull()
        }

        internal fun candidateToJson(c: com.nyyrox.aniverse.data.movie.MovieManualCandidate?): JSONObject? {
            c ?: return null
            return JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("url", c.url)
                c.year?.let { put("year", it) }
                put("type", c.type)
                put("posterUrl", c.posterUrl)
                put("sourceServerId", c.sourceServerId)
                c.tmdbId?.let { put("tmdbId", it) }
                c.imdbId?.let { put("imdbId", it) }
            }
        }

        internal fun jsonToCandidate(o: JSONObject?): com.nyyrox.aniverse.data.movie.MovieManualCandidate? {
            o ?: return null
            val id = o.optString("id").ifBlank { return null }
            val title = o.optString("title").ifBlank { return null }
            return com.nyyrox.aniverse.data.movie.MovieManualCandidate(
                id = id,
                title = title,
                url = o.optString("url"),
                year = if (o.has("year") && !o.isNull("year")) o.optInt("year") else null,
                type = o.optString("type", "movie").ifBlank { "movie" },
                posterUrl = o.optString("posterUrl"),
                sourceServerId = o.optString("sourceServerId"),
                tmdbId = if (o.has("tmdbId") && !o.isNull("tmdbId")) o.optInt("tmdbId") else null,
                imdbId = o.optString("imdbId").takeIf { it.isNotBlank() }
            )
        }
    }

    // Safety net: no background download/IO error can ever crash the app
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO +
            CoroutineExceptionHandler { _, e -> Log.e("DownloadManager", "Uncaught: ${e.message}", e) }
    )
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val animeDownloader = AnimeStreamDownloader(client)

    suspend fun downloadImageToDisk(imageUrl: String?, destFile: File): String? = withContext(Dispatchers.IO) {
        if (imageUrl.isNullOrBlank()) return@withContext null
        if (destFile.exists() && destFile.length() > 500L) {
            return@withContext destFile.absolutePath
        }
        val existingFile = File(imageUrl)
        if (existingFile.exists() && existingFile.length() > 500L) {
            if (existingFile.absolutePath != destFile.absolutePath) {
                try {
                    existingFile.copyTo(destFile, overwrite = true)
                    return@withContext destFile.absolutePath
                } catch (_: Exception) {
                    return@withContext existingFile.absolutePath
                }
            }
            return@withContext destFile.absolutePath
        }
        val fullUrl = normalizeTmdbImageUrl(imageUrl, isBackdrop = destFile.name.contains("backdrop"))
            ?: return@withContext null
        if (!fullUrl.startsWith("http://") && !fullUrl.startsWith("https://")) {
            return@withContext null
        }
        try {
            val req = Request.Builder()
                .url(fullUrl)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body
                    if (body != null) {
                        destFile.parentFile?.mkdirs()
                        destFile.outputStream().use { out ->
                            body.byteStream().copyTo(out)
                        }
                        if (destFile.exists() && destFile.length() > 0) {
                            return@withContext destFile.absolutePath
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("DownloadManager", "Failed to cache image locally from $imageUrl: ${e.message}")
        }
        return@withContext null
    }
    private data class TaskControl(
        val stopToken: AtomicBoolean = AtomicBoolean(false),
        val isHardCancel: AtomicBoolean = AtomicBoolean(false),
        @Volatile var job: Job? = null
    )

    private fun controlKey(type: DownloadType, taskKey: String): String = "${type.name}:$taskKey"

    private val taskControls = ConcurrentHashMap<String, TaskControl>()
    // Folder the user picked for this exact download (kept across Retry, dropped on cancel/success)
    private val exportTargets = ConcurrentHashMap<String, Uri>()

    @Volatile
    private var currentMaxConcurrent = DownloadPreferences.getMaxConcurrentDownloads(context)
    @Volatile
    private var animeDownloadSemaphore = Semaphore(currentMaxConcurrent)

    private fun getDownloadSemaphore(): Semaphore {
        val max = DownloadPreferences.getMaxConcurrentDownloads(context)
        if (max != currentMaxConcurrent) {
            synchronized(this) {
                if (max != currentMaxConcurrent) {
                    currentMaxConcurrent = max
                    animeDownloadSemaphore = Semaphore(max)
                }
            }
        }
        return animeDownloadSemaphore
    }

    private val fallbackAnimeDir: File
        get() = File(context.filesDir, "downloads/anime").apply { if (!exists()) mkdirs() }

    // Real write probe: mkdirs()/canWrite() lie on Android 11+ scoped storage
    private fun isWritableDir(dir: File): Boolean = try {
        (dir.exists() || dir.mkdirs()) && File(dir, ".probe").run { writeText("ok"); delete() }
    } catch (_: Exception) { false }

    // Chosen folder if we can really write to it, otherwise app-private storage (never crashes)
    val primaryAnimeDir: File
        get() {
            val chosen = try { DownloadPreferences.getAnimeDownloadDir(context) } catch (_: Exception) { null }
            if (chosen != null && isWritableDir(chosen)) return chosen
            Log.w("DownloadManager", "Chosen download folder not writable (${chosen?.absolutePath}); using app storage")
            return fallbackAnimeDir
        }

    // Always includes the fallback dir so fallback downloads still list, play and delete
    val allAnimeDirs: List<File>
        get() {
            val dirs = try { DownloadPreferences.getAllAnimeDownloadDirs(context) } catch (_: Exception) { emptyList() }
            val fb = fallbackAnimeDir
            return if (dirs.any { it.absolutePath == fb.absolutePath }) dirs else dirs + fb
        }

    private val baseNovelDir: File
        get() = File(context.filesDir, "downloads/novels").apply { if (!exists()) mkdirs() }

    private val baseMangaDir: File
        get() = File(context.filesDir, "downloads/manga").apply { if (!exists()) mkdirs() }

    private val baseMovieDir: File
        get() = File(context.filesDir, "downloads/movies").apply { if (!exists()) mkdirs() }

    private val _movieTasks = MutableStateFlow<Map<String, MovieDownloadTask>>(emptyMap())
    val movieTasks: StateFlow<Map<String, MovieDownloadTask>> = _movieTasks.asStateFlow()

    private val _animeTasks = MutableStateFlow<Map<String, AnimeDownloadTask>>(emptyMap())
    val animeTasks: StateFlow<Map<String, AnimeDownloadTask>> = _animeTasks.asStateFlow()

    private val _novelTasks = MutableStateFlow<Map<String, NovelDownloadTask>>(emptyMap())
    val novelTasks: StateFlow<Map<String, NovelDownloadTask>> = _novelTasks.asStateFlow()

    private val _mangaTasks = MutableStateFlow<Map<String, MangaDownloadTask>>(emptyMap())
    val mangaTasks: StateFlow<Map<String, MangaDownloadTask>> = _mangaTasks.asStateFlow()

    val tasks: StateFlow<List<DownloadTaskInfo>> = combine(_animeTasks, _movieTasks, _novelTasks, _mangaTasks) { aMap, mvMap, nMap, mMap ->
        val list = mutableListOf<DownloadTaskInfo>()
        aMap.values.forEach {
            list.add(
                DownloadTaskInfo(
                    type = DownloadType.ANIME,
                    itemId = it.animeId.toString(),
                    chapterId = it.episode.toString(),
                    title = it.episodeTitle ?: "Episode ${it.episode}",
                    itemTitle = it.animeTitle,
                    cover = it.animeCover,
                    status = it.status,
                    progress = it.progress,
                    downloadedCount = it.downloadedSegments,
                    totalCount = it.totalSegments,
                    speed = it.speedFormatted,
                    error = it.error,
                    providerId = it.providerId,
                    providerName = it.providerName,
                    audio = it.audio,
                    quality = it.quality,
                    downloadedBytes = it.downloadedBytes,
                    totalBytes = it.totalBytes
                )
            )
        }
        nMap.values.forEach {
            list.add(
                DownloadTaskInfo(
                    type = DownloadType.NOVEL,
                    itemId = it.novelSlug,
                    chapterId = it.chapterSlug,
                    title = it.chapterTitle,
                    itemTitle = it.novelTitle,
                    cover = it.novelCover,
                    status = it.status,
                    progress = it.progress,
                    downloadedCount = if (it.status == DownloadStatus.COMPLETED) 1 else 0,
                    totalCount = 1,
                    error = it.error
                )
            )
        }
        mMap.values.forEach {
            list.add(
                DownloadTaskInfo(
                    type = DownloadType.MANGA,
                    itemId = it.mangaId,
                    chapterId = it.chapterId,
                    title = it.chapterTitle ?: "Chapter ${it.chapterNumber}",
                    itemTitle = it.mangaTitle,
                    cover = it.mangaPoster,
                    status = it.status,
                    progress = it.progress,
                    downloadedCount = it.downloadedPages,
                    totalCount = it.totalPages,
                    error = it.error
                )
            )
        }
        mvMap.values.forEach {
            list.add(
                DownloadTaskInfo(
                    type = DownloadType.MOVIE,
                    itemId = it.movieId.toString(),
                    chapterId = if (it.type == "tv") "s${it.season}_e${it.episode}" else "movie",
                    title = it.episodeTitle ?: if (it.type == "tv") "S${it.season} E${it.episode}" else it.title,
                    itemTitle = it.title,
                    cover = it.poster ?: it.backdrop,
                    status = it.status,
                    progress = it.progress,
                    downloadedCount = it.downloadedSegments,
                    totalCount = it.totalSegments,
                    speed = it.speedFormatted,
                    error = it.error,
                    providerId = it.serverId,
                    providerName = it.serverLabel,
                    audio = DownloadAudioInspector.formatDownloadAudioDisplay(it.dubId),
                    quality = it.quality,
                    downloadedBytes = it.downloadedBytes,
                    totalBytes = it.totalBytes
                )
            )
        }
        list
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private fun isAnimeEpisodeDirFinalized(epDir: File): Boolean {
        if (!epDir.exists() || !epDir.isDirectory) return false
        val hasMeta = File(epDir, "meta.json").let { it.exists() && it.length() > 0L }
        val hasVideo = File(epDir, "playlist.m3u8").let { it.exists() && it.length() > 0L } ||
            File(epDir, "video.mp4").let { it.exists() && it.length() > 1024L } ||
            File(epDir, "video.mkv").let { it.exists() && it.length() > 1024L } ||
            File(epDir, "video.webm").let { it.exists() && it.length() > 1024L } ||
            File(epDir, "video.ts").let { it.exists() && it.length() > 1024L }
        return hasMeta && hasVideo
    }

    private fun isMovieTargetDirFinalized(targetDir: File): Boolean {
        if (!targetDir.exists() || !targetDir.isDirectory) return false
        val hasMeta = File(targetDir, "meta.json").let { it.exists() && it.length() > 0L }
        return hasMeta && resolveOfflineMovieMedia(targetDir) != null
    }

    private fun cleanupIncompleteAnimeEpisode(animeId: Int, episode: Int) {
        runCatching {
            for (baseDir in allAnimeDirs) {
                val epDir = File(baseDir, "$animeId/$episode")
                if (epDir.exists() && !isAnimeEpisodeDirFinalized(epDir)) {
                    epDir.deleteRecursively()
                }
                val animeDir = File(baseDir, animeId.toString())
                if (animeDir.exists()) {
                    val hasAnyFinalizedEp = animeDir.listFiles { f ->
                        f.isDirectory && f.name.toIntOrNull() != null && isAnimeEpisodeDirFinalized(f)
                    }?.isNotEmpty() == true
                    if (!hasAnyFinalizedEp) {
                        animeDir.deleteRecursively()
                    }
                }
            }
        }
    }

    private fun cleanupIncompleteMovieTarget(movieId: Int, chapterId: String) {
        runCatching {
            val movieFolder = File(baseMovieDir, movieId.toString())
            if (!movieFolder.exists()) return
            val targetFolders = if (chapterId == "movie") {
                listOf(File(movieFolder, "item"))
            } else {
                listOf(File(movieFolder, chapterId))
            }
            targetFolders.forEach { dir ->
                if (dir.exists() && !isMovieTargetDirFinalized(dir)) {
                    dir.deleteRecursively()
                }
            }
            val hasRemainingMedia = movieFolder.listFiles { f ->
                f.isDirectory && isMovieTargetDirFinalized(f)
            }?.isNotEmpty() == true
            if (!hasRemainingMedia && resolveOfflineMovieMedia(movieFolder) == null) {
                movieFolder.deleteRecursively()
            }
        }
    }

    private fun cleanupIncompleteMangaChapter(mangaId: String, chapterId: String) {
        runCatching {
            val cleanManga = MangaRepository.cleanWeebId(mangaId)
            val cleanCh = MangaRepository.cleanChapterId(chapterId)
            listOf(
                File(baseMangaDir, "$cleanManga/$cleanCh"),
                File(baseMangaDir, "$mangaId/$chapterId")
            ).forEach { dir ->
                if (dir.exists() && !File(dir, "meta.json").exists()) {
                    dir.deleteRecursively()
                }
            }
        }
    }

    private fun cleanupAllIncompleteDownloads() {
        runCatching {
            for (baseDir in allAnimeDirs) {
                baseDir.listFiles { f -> f.isDirectory }?.forEach { animeDir ->
                    val epDirs = animeDir.listFiles { f -> f.isDirectory && f.name.toIntOrNull() != null }.orEmpty()
                    epDirs.forEach { epDir ->
                        if (!isAnimeEpisodeDirFinalized(epDir)) epDir.deleteRecursively()
                    }
                    val anyFinal = animeDir.listFiles { f -> f.isDirectory && isAnimeEpisodeDirFinalized(f) }?.isNotEmpty() == true
                    if (!anyFinal) animeDir.deleteRecursively()
                }
            }
            baseMovieDir.listFiles { f -> f.isDirectory }?.forEach { movieDir ->
                val subDirs = movieDir.listFiles { f -> f.isDirectory }.orEmpty()
                subDirs.forEach { dir ->
                    if (!isMovieTargetDirFinalized(dir)) dir.deleteRecursively()
                }
                val anyFinal = movieDir.listFiles { f -> f.isDirectory && isMovieTargetDirFinalized(f) }?.isNotEmpty() == true
                if (!anyFinal && resolveOfflineMovieMedia(movieDir) == null) movieDir.deleteRecursively()
            }
            baseMangaDir.listFiles { f -> f.isDirectory }?.forEach { mDir ->
                mDir.listFiles { f -> f.isDirectory }?.forEach { chDir ->
                    if (!File(chDir, "meta.json").exists()) chDir.deleteRecursively()
                }
            }
        }
    }

    private fun updateDownloadForegroundServiceState(force: Boolean = false) {
        val active = tasks.value.filter {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.PAUSED
        }
        if (active.isEmpty()) {
            ZenkaiDownloadService.stop(context)
        } else {
            DownloadNotificationHelper.updateUnifiedForegroundNotification(context, active, force = force)
        }
    }

    fun cancelTask(type: DownloadType, itemId: String, chapterId: String) {
        val taskKey = "$itemId:$chapterId"
        val ctrlKey = controlKey(type, taskKey)
        val prevCtrl = taskControls.remove(ctrlKey)
        prevCtrl?.isHardCancel?.set(true)
        prevCtrl?.stopToken?.set(true)
        val prevJob = prevCtrl?.job
        prevJob?.cancel(CancellationException("Cancelled by user"))

        when (type) {
            DownloadType.ANIME -> {
                exportTargets.remove(taskKey)
                _animeTasks.value = _animeTasks.value - taskKey
                persistQueueState()
                DownloadNotificationHelper.cancelNotification(context, taskKey)
                val animeIdInt = itemId.toIntOrNull()
                val epInt = chapterId.toIntOrNull()
                scope.launch(Dispatchers.IO) {
                    withTimeoutOrNull(2500L) { runCatching { prevJob?.cancelAndJoin() } }
                    if (animeIdInt != null && epInt != null) {
                        cleanupIncompleteAnimeEpisode(animeIdInt, epInt)
                    }
                }
            }
            DownloadType.NOVEL -> {
                _novelTasks.value = _novelTasks.value - taskKey
                DownloadNotificationHelper.cancelNotification(context, taskKey)
                scope.launch(Dispatchers.IO) {
                    withTimeoutOrNull(1500L) { runCatching { prevJob?.cancelAndJoin() } }
                }
            }
            DownloadType.MANGA -> {
                _mangaTasks.value = _mangaTasks.value - taskKey
                DownloadNotificationHelper.cancelNotification(context, taskKey)
                scope.launch(Dispatchers.IO) {
                    withTimeoutOrNull(2000L) { runCatching { prevJob?.cancelAndJoin() } }
                    cleanupIncompleteMangaChapter(itemId, chapterId)
                }
            }
            DownloadType.MOVIE -> {
                exportTargets.remove(taskKey)
                _movieTasks.value = _movieTasks.value - taskKey
                persistQueueState()
                DownloadNotificationHelper.cancelNotification(context, taskKey)
                val movieIdInt = itemId.toIntOrNull()
                scope.launch(Dispatchers.IO) {
                    withTimeoutOrNull(2500L) { runCatching { prevJob?.cancelAndJoin() } }
                    if (movieIdInt != null) {
                        cleanupIncompleteMovieTarget(movieIdInt, chapterId)
                    }
                }
            }
        }
        updateDownloadForegroundServiceState()
    }

    fun cancelAll() {
        val jobsToStop = mutableListOf<Job>()
        taskControls.entries.toList().forEach { (key, ctrl) ->
            ctrl.isHardCancel.set(true)
            ctrl.stopToken.set(true)
            ctrl.job?.let { jobsToStop.add(it) }
            taskControls.remove(key)
        }
        jobsToStop.forEach { it.cancel(CancellationException("All downloads cancelled")) }
        exportTargets.clear()
        _animeTasks.value = emptyMap()
        _novelTasks.value = emptyMap()
        _mangaTasks.value = emptyMap()
        _movieTasks.value = emptyMap()
        persistQueueState()
        ZenkaiDownloadService.stop(context)
        scope.launch(Dispatchers.IO) {
            withTimeoutOrNull(3000L) {
                jobsToStop.forEach { runCatching { it.cancelAndJoin() } }
            }
            cleanupAllIncompleteDownloads()
        }
    }

    fun pauseTask(type: DownloadType, itemId: String, chapterId: String) {
        val taskKey = "$itemId:$chapterId"
        val ctrlKey = controlKey(type, taskKey)
        taskControls[ctrlKey]?.let { ctrl ->
            ctrl.isHardCancel.set(false)
            ctrl.stopToken.set(true)
            ctrl.job?.cancel(CancellationException("Paused by user"))
        }
        when (type) {
            DownloadType.ANIME -> {
                val current = _animeTasks.value[taskKey] ?: return
                _animeTasks.value = _animeTasks.value + (taskKey to current.copy(
                    status = DownloadStatus.PAUSED,
                    speedFormatted = "Paused"
                ))
                persistQueueState()
            }
            DownloadType.NOVEL -> {
                val current = _novelTasks.value[taskKey] ?: return
                _novelTasks.value = _novelTasks.value + (taskKey to current.copy(
                    status = DownloadStatus.PAUSED
                ))
            }
            DownloadType.MANGA -> {
                val current = _mangaTasks.value[taskKey] ?: return
                _mangaTasks.value = _mangaTasks.value + (taskKey to current.copy(
                    status = DownloadStatus.PAUSED
                ))
            }
            DownloadType.MOVIE -> {
                val current = _movieTasks.value[taskKey] ?: return
                _movieTasks.value = _movieTasks.value + (taskKey to current.copy(
                    status = DownloadStatus.PAUSED,
                    speedFormatted = "Paused"
                ))
                persistQueueState()
            }
        }
        updateDownloadForegroundServiceState(force = true)
    }

    fun resumeTask(type: DownloadType, itemId: String, chapterId: String) {
        val taskKey = "$itemId:$chapterId"
        when (type) {
            DownloadType.ANIME -> {
                val current = _animeTasks.value[taskKey] ?: return
                val ep = current.episode
                val anime = getOfflineAnimeDetails(current.animeId) ?: Anime(
                    id = current.animeId,
                    title = current.animeTitle,
                    cover = current.animeCover,
                    banner = current.animeCover
                )
                val targetProvider = current.providerId.takeIf { it.isNotBlank() }?.let { pid ->
                    com.nyyrox.aniverse.data.ALL_PROVIDERS.find { it.id == pid }
                        ?: com.nyyrox.aniverse.data.extractor.DirectStreamResolver.createProviderForDirectKey(pid, current.audio)
                        ?: Provider(
                            id = pid,
                            name = current.providerName.ifBlank { "Direct HD" },
                            pattern = "",
                            serverBadge = "Direct HD",
                            isDirectStream = true
                        )
                }
                downloadAnimeEpisode(
                    anime = anime,
                    episode = ep,
                    provider = targetProvider,
                    episodeTitle = current.episodeTitle,
                    quality = current.quality,
                    audio = current.audio,
                    exportTo = current.exportTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() },
                    selectedSubtitleLanguages = current.subtitleLanguages,
                    selectionHint = DownloadStreamSelectionHint(
                        season = 1,
                        episode = ep,
                        streamUrl = current.preferredStreamUrl,
                        headers = current.preferredStreamHeaders,
                        format = current.preferredFormat,
                        expectsMultiAudio = current.expectsMultiAudio,
                        preferredHostTag = current.preferredHostTag,
                        pinnedCandidate = current.pinnedCandidate,
                        pinnedExtensionToken = current.pinnedExtensionToken,
                        pinnedEpisodeDataUrl = current.pinnedEpisodeDataUrl
                    )
                )
            }
            DownloadType.NOVEL -> {
                val current = _novelTasks.value[taskKey] ?: return
                val chapter = NovelChapter(
                    slug = current.chapterSlug,
                    title = current.chapterTitle,
                    number = current.chapterNumber
                )
                val repo = com.nyyrox.aniverse.data.novel.UnifiedNovelRepository().getRepoForSource(
                    com.nyyrox.aniverse.data.novel.NovelSource.fromId(current.source)
                )
                downloadNovelChapter(
                    novelSlug = current.novelSlug,
                    novelTitle = current.novelTitle,
                    novelCover = current.novelCover,
                    chapter = chapter,
                    repo = repo
                )
            }
            DownloadType.MANGA -> {
                val current = _mangaTasks.value[taskKey] ?: return
                val chapter = MangaChapter(
                    chapterId = current.chapterId,
                    number = current.chapterNumber,
                    title = current.chapterTitle
                )
                downloadMangaChapter(
                    mangaId = current.mangaId,
                    mangaTitle = current.mangaTitle,
                    mangaPoster = current.mangaPoster,
                    chapter = chapter
                )
            }
            DownloadType.MOVIE -> {
                val current = _movieTasks.value[taskKey] ?: return
                downloadMovie(
                    id = current.movieId,
                    title = current.title,
                    poster = current.poster,
                    backdrop = current.backdrop,
                    overview = current.overview,
                    year = current.year,
                    type = current.type,
                    season = current.season,
                    episode = current.episode,
                    episodeTitle = current.episodeTitle,
                    quality = current.quality,
                    dubId = current.dubId,
                    selectedSubtitleLanguages = current.subtitleLanguages,
                    serverId = current.serverId,
                    imdbId = current.imdbId,
                    exportTo = current.exportTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() },
                    selectionHint = DownloadStreamSelectionHint(
                        season = current.season,
                        episode = current.episode,
                        streamUrl = current.preferredStreamUrl,
                        headers = current.preferredStreamHeaders,
                        format = current.preferredFormat,
                        expectsMultiAudio = current.expectsMultiAudio,
                        preferredHostTag = current.preferredHostTag,
                        pinnedCandidate = current.pinnedCandidate,
                        pinnedExtensionToken = current.pinnedExtensionToken,
                        pinnedEpisodeDataUrl = current.pinnedEpisodeDataUrl
                    )
                )
            }
        }
    }

    fun pauseAll() {
        val active = tasks.value.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
        active.forEach { pauseTask(it.type, it.itemId, it.chapterId) }
        updateDownloadForegroundServiceState(force = true)
    }

    fun resumeAll() {
        val paused = tasks.value.filter { it.status == DownloadStatus.PAUSED }
        paused.forEach { resumeTask(it.type, it.itemId, it.chapterId) }
        updateDownloadForegroundServiceState(force = true)
    }

    fun retryTask(type: DownloadType, itemId: String, chapterId: String) {
        val taskKey = "$itemId:$chapterId"
        when (type) {
            DownloadType.ANIME -> {
                val existing = _animeTasks.value[taskKey] ?: return
                val ep = existing.episode
                val anime = Anime(
                    id = existing.animeId,
                    title = existing.animeTitle,
                    cover = existing.animeCover,
                    banner = existing.animeCover
                )
                val targetProvider = existing.providerId.takeIf { it.isNotBlank() }?.let { pid ->
                    com.nyyrox.aniverse.data.ALL_PROVIDERS.find { it.id == pid }
                        ?: com.nyyrox.aniverse.data.extractor.DirectStreamResolver.createProviderForDirectKey(pid, existing.audio)
                        ?: Provider(
                            id = pid,
                            name = existing.providerName.ifBlank { "Direct HD" },
                            pattern = "",
                            serverBadge = "Direct HD",
                            isDirectStream = true
                        )
                }
                retryAnimeDownload(
                    anime = anime,
                    episode = ep,
                    provider = targetProvider,
                    episodeTitle = existing.episodeTitle,
                    quality = existing.quality,
                    audio = existing.audio
                )
            }
            DownloadType.NOVEL -> {
                val existing = _novelTasks.value[taskKey] ?: return
                val chapter = NovelChapter(
                    slug = existing.chapterSlug,
                    title = existing.chapterTitle,
                    number = existing.chapterNumber
                )
                val repo = com.nyyrox.aniverse.data.novel.UnifiedNovelRepository().getRepoForSource(
                    com.nyyrox.aniverse.data.novel.NovelSource.fromId(existing.source)
                )
                downloadNovelChapter(
                    novelSlug = existing.novelSlug,
                    novelTitle = existing.novelTitle,
                    novelCover = existing.novelCover,
                    chapter = chapter,
                    repo = repo
                )
            }
            DownloadType.MANGA -> {
                val existing = _mangaTasks.value[taskKey] ?: return
                val chapter = MangaChapter(
                    chapterId = existing.chapterId,
                    number = existing.chapterNumber,
                    title = existing.chapterTitle
                )
                downloadMangaChapter(
                    mangaId = existing.mangaId,
                    mangaTitle = existing.mangaTitle,
                    mangaPoster = existing.mangaPoster,
                    chapter = chapter
                )
            }
            DownloadType.MOVIE -> {
                val existing = _movieTasks.value[taskKey] ?: return
                _movieTasks.value = _movieTasks.value - taskKey
                downloadMovie(
                    id = existing.movieId,
                    title = existing.title,
                    poster = existing.poster,
                    backdrop = existing.backdrop,
                    overview = existing.overview,
                    year = existing.year,
                    type = existing.type,
                    season = existing.season,
                    episode = existing.episode,
                    episodeTitle = existing.episodeTitle,
                    quality = existing.quality,
                    dubId = existing.dubId,
                    selectedSubtitleLanguages = existing.subtitleLanguages,
                    serverId = existing.serverId,
                    imdbId = existing.imdbId,
                    exportTo = existing.exportTreeUri?.let { Uri.parse(it) },
                    selectionHint = DownloadStreamSelectionHint(
                        season = existing.season,
                        episode = existing.episode,
                        streamUrl = existing.preferredStreamUrl,
                        headers = existing.preferredStreamHeaders,
                        format = existing.preferredFormat,
                        expectsMultiAudio = existing.expectsMultiAudio,
                        preferredHostTag = existing.preferredHostTag,
                        pinnedCandidate = existing.pinnedCandidate,
                        pinnedExtensionToken = existing.pinnedExtensionToken,
                        pinnedEpisodeDataUrl = existing.pinnedEpisodeDataUrl
                    )
                )
            }
        }
    }

    fun retryAllFailed() {
        val failed = tasks.value.filter { it.status == DownloadStatus.FAILED }
        failed.forEach { retryTask(it.type, it.itemId, it.chapterId) }
    }

    fun clearFailedTasks() {
        _animeTasks.value = _animeTasks.value.filterValues { it.status != DownloadStatus.FAILED }
        _novelTasks.value = _novelTasks.value.filterValues { it.status != DownloadStatus.FAILED }
        _mangaTasks.value = _mangaTasks.value.filterValues { it.status != DownloadStatus.FAILED }
        _movieTasks.value = _movieTasks.value.filterValues { it.status != DownloadStatus.FAILED }
        persistQueueState()
    }

    fun clearCompletedTasks() {
        _animeTasks.value = _animeTasks.value.filterValues { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.FAILED }
        _novelTasks.value = _novelTasks.value.filterValues { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.FAILED }
        _mangaTasks.value = _mangaTasks.value.filterValues { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.FAILED }
        _movieTasks.value = _movieTasks.value.filterValues { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.FAILED }
        persistQueueState()
    }

    private val _downloadedAnime = MutableStateFlow<List<DownloadedAnime>>(emptyList())
    val downloadedAnime: StateFlow<List<DownloadedAnime>> = _downloadedAnime.asStateFlow()

    private val _downloadedNovels = MutableStateFlow<List<DownloadedNovel>>(emptyList())
    val downloadedNovels: StateFlow<List<DownloadedNovel>> = _downloadedNovels.asStateFlow()

    private val _downloadedManga = MutableStateFlow<List<DownloadedManga>>(emptyList())
    val downloadedManga: StateFlow<List<DownloadedManga>> = _downloadedManga.asStateFlow()

    private val _downloadedMovies = MutableStateFlow<List<DownloadedMovie>>(emptyList())
    val downloadedMovies: StateFlow<List<DownloadedMovie>> = _downloadedMovies.asStateFlow()

    init {
        instance = this
        DownloadPreferences.init(context)
        restoreQueueState()
        refreshDownloadedLists()
    }

    private val queueStateFile: File
        get() = File(context.filesDir, "downloads/queue_state.json").apply { parentFile?.mkdirs() }

    private fun persistQueueState() {
        scope.launch {
            runCatching {
                val root = JSONObject()
                val mvArr = JSONArray()
                _movieTasks.value.values
                    .filter { it.status != DownloadStatus.COMPLETED }
                    .forEach { t ->
                        mvArr.put(JSONObject().apply {
                            put("movieId", t.movieId)
                            put("title", t.title)
                            put("poster", t.poster.orEmpty())
                            put("backdrop", t.backdrop.orEmpty())
                            put("type", t.type)
                            put("season", t.season)
                            put("episode", t.episode)
                            put("episodeTitle", t.episodeTitle.orEmpty())
                            put("quality", t.quality)
                            put("dubId", t.dubId.orEmpty())
                            put("serverId", t.serverId)
                            put("serverLabel", t.serverLabel)
                            put("overview", t.overview.orEmpty())
                            put("year", t.year.orEmpty())
                            put("imdbId", t.imdbId.orEmpty())
                            put("exportTreeUri", t.exportTreeUri.orEmpty())
                            put("subLangs", JSONArray(t.subtitleLanguages.orEmpty().toList()))
                            put("downloadedBytes", t.downloadedBytes)
                            put("totalBytes", t.totalBytes)
                            put("progress", t.progress.toDouble())
                            put("status", t.status.name)
                            put("error", t.error.orEmpty())
                            put("preferredStreamUrl", t.preferredStreamUrl.orEmpty())
                            put("preferredFormat", t.preferredFormat.orEmpty())
                            put("expectsMultiAudio", t.expectsMultiAudio)
                            put("preferredHostTag", t.preferredHostTag.orEmpty())
                            put("pinnedExtensionToken", t.pinnedExtensionToken.orEmpty())
                            put("pinnedEpisodeDataUrl", t.pinnedEpisodeDataUrl.orEmpty())
                            candidateToJson(t.pinnedCandidate)?.let { put("pinnedCandidate", it) }
                            put("preferredStreamHeaders", JSONObject(t.preferredStreamHeaders))
                        })
                    }
                root.put("movies", mvArr)
                val anArr = JSONArray()
                _animeTasks.value.values
                    .filter { it.status != DownloadStatus.COMPLETED }
                    .forEach { t ->
                        anArr.put(JSONObject().apply {
                            put("animeId", t.animeId)
                            put("animeTitle", t.animeTitle)
                            put("animeCover", t.animeCover)
                            put("episode", t.episode)
                            put("episodeTitle", t.episodeTitle.orEmpty())
                            put("providerId", t.providerId)
                            put("providerName", t.providerName)
                            put("quality", t.quality)
                            put("audio", t.audio)
                            put("exportTreeUri", t.exportTreeUri.orEmpty())
                            put("subLangs", JSONArray(t.subtitleLanguages.orEmpty().toList()))
                            put("downloadedBytes", t.downloadedBytes)
                            put("totalBytes", t.totalBytes)
                            put("progress", t.progress.toDouble())
                            put("status", t.status.name)
                            put("error", t.error.orEmpty())
                            put("preferredStreamUrl", t.preferredStreamUrl.orEmpty())
                            put("preferredFormat", t.preferredFormat.orEmpty())
                            put("expectsMultiAudio", t.expectsMultiAudio)
                            put("preferredHostTag", t.preferredHostTag.orEmpty())
                            put("pinnedExtensionToken", t.pinnedExtensionToken.orEmpty())
                            put("pinnedEpisodeDataUrl", t.pinnedEpisodeDataUrl.orEmpty())
                            candidateToJson(t.pinnedCandidate)?.let { put("pinnedCandidate", it) }
                            put("preferredStreamHeaders", JSONObject(t.preferredStreamHeaders))
                        })
                    }
                root.put("anime", anArr)
                queueStateFile.writeText(root.toString(), Charsets.UTF_8)
            }
        }
    }

    private fun restoreQueueState() {
        runCatching {
            if (!queueStateFile.exists()) return
            val root = JSONObject(queueStateFile.readText(Charsets.UTF_8))
            val mvMap = mutableMapOf<String, MovieDownloadTask>()
            root.optJSONArray("movies")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optInt("movieId", 0)
                    if (id == 0) continue
                    val tp = o.optString("type", "movie")
                    val s = o.optInt("season", 1)
                    val ep = o.optInt("episode", 1)
                    val key = if (tp == "tv") "$id:s${s}_e$ep" else "$id:movie"
                    val rawStatus = runCatching { DownloadStatus.valueOf(o.optString("status")) }.getOrDefault(DownloadStatus.PAUSED)
                    val restoredStatus = if (rawStatus == DownloadStatus.DOWNLOADING || rawStatus == DownloadStatus.QUEUED) DownloadStatus.PAUSED else rawStatus
                    val subs = o.optJSONArray("subLangs")?.let { sa ->
                        (0 until sa.length()).mapNotNull { sa.optString(it).takeIf { v -> v.isNotBlank() } }.toSet()
                    }
                    mvMap[key] = MovieDownloadTask(
                        movieId = id,
                        title = o.optString("title"),
                        poster = o.optString("poster").takeIf { it.isNotBlank() },
                        backdrop = o.optString("backdrop").takeIf { it.isNotBlank() },
                        type = tp,
                        season = s,
                        episode = ep,
                        episodeTitle = o.optString("episodeTitle").takeIf { it.isNotBlank() },
                        quality = o.optString("quality", "Auto HD"),
                        dubId = o.optString("dubId").takeIf { it.isNotBlank() },
                        serverId = o.optString("serverId", "moviebox").ifBlank { "moviebox" },
                        serverLabel = o.optString("serverLabel", "MovieBox").ifBlank { "MovieBox" },
                        subtitleLanguages = subs,
                        exportTreeUri = o.optString("exportTreeUri").takeIf { it.isNotBlank() },
                        overview = o.optString("overview").takeIf { it.isNotBlank() },
                        year = o.optString("year").takeIf { it.isNotBlank() },
                        imdbId = o.optString("imdbId").takeIf { it.isNotBlank() },
                        downloadedBytes = o.optLong("downloadedBytes", 0L),
                        totalBytes = o.optLong("totalBytes", 0L),
                        progress = o.optDouble("progress", 0.0).toFloat(),
                        speedFormatted = if (restoredStatus == DownloadStatus.PAUSED) "Paused" else "",
                        status = restoredStatus,
                        error = o.optString("error").takeIf { it.isNotBlank() },
                        preferredStreamUrl = o.optString("preferredStreamUrl").takeIf { it.isNotBlank() },
                        preferredFormat = o.optString("preferredFormat").takeIf { it.isNotBlank() },
                        expectsMultiAudio = o.optBoolean("expectsMultiAudio", false),
                        preferredHostTag = o.optString("preferredHostTag").takeIf { it.isNotBlank() },
                        pinnedCandidate = jsonToCandidate(o.optJSONObject("pinnedCandidate")),
                        pinnedExtensionToken = o.optString("pinnedExtensionToken").takeIf { it.isNotBlank() },
                        pinnedEpisodeDataUrl = o.optString("pinnedEpisodeDataUrl").takeIf { it.isNotBlank() },
                        preferredStreamHeaders = o.optJSONObject("preferredStreamHeaders")?.let { hj ->
                            hj.keys().asSequence().associateWith { k -> hj.optString(k) }
                        } ?: emptyMap()
                    )
                }
            }
            if (mvMap.isNotEmpty()) _movieTasks.value = mvMap

            val anMap = mutableMapOf<String, AnimeDownloadTask>()
            root.optJSONArray("anime")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optInt("animeId", 0)
                    if (id <= 0) continue
                    val ep = o.optInt("episode", 1)
                    val key = "$id:$ep"
                    val rawStatus = runCatching { DownloadStatus.valueOf(o.optString("status")) }.getOrDefault(DownloadStatus.PAUSED)
                    val restoredStatus = if (rawStatus == DownloadStatus.DOWNLOADING || rawStatus == DownloadStatus.QUEUED) DownloadStatus.PAUSED else rawStatus
                    val subs = o.optJSONArray("subLangs")?.let { sa ->
                        (0 until sa.length()).mapNotNull { sa.optString(it).takeIf { v -> v.isNotBlank() } }.toSet()
                    }
                    anMap[key] = AnimeDownloadTask(
                        animeId = id,
                        animeTitle = o.optString("animeTitle"),
                        animeCover = o.optString("animeCover"),
                        episode = ep,
                        episodeTitle = o.optString("episodeTitle").takeIf { it.isNotBlank() },
                        providerId = o.optString("providerId"),
                        providerName = o.optString("providerName"),
                        quality = o.optString("quality", "Auto HD"),
                        audio = o.optString("audio", "SUB"),
                        downloadedBytes = o.optLong("downloadedBytes", 0L),
                        totalBytes = o.optLong("totalBytes", 0L),
                        progress = o.optDouble("progress", 0.0).toFloat(),
                        speedFormatted = if (restoredStatus == DownloadStatus.PAUSED) "Paused" else "",
                        status = restoredStatus,
                        error = o.optString("error").takeIf { it.isNotBlank() },
                        subtitleLanguages = subs,
                        exportTreeUri = o.optString("exportTreeUri").takeIf { it.isNotBlank() },
                        preferredStreamUrl = o.optString("preferredStreamUrl").takeIf { it.isNotBlank() },
                        preferredFormat = o.optString("preferredFormat").takeIf { it.isNotBlank() },
                        expectsMultiAudio = o.optBoolean("expectsMultiAudio", false),
                        preferredHostTag = o.optString("preferredHostTag").takeIf { it.isNotBlank() },
                        pinnedCandidate = jsonToCandidate(o.optJSONObject("pinnedCandidate")),
                        pinnedExtensionToken = o.optString("pinnedExtensionToken").takeIf { it.isNotBlank() },
                        pinnedEpisodeDataUrl = o.optString("pinnedEpisodeDataUrl").takeIf { it.isNotBlank() },
                        preferredStreamHeaders = o.optJSONObject("preferredStreamHeaders")?.let { hj ->
                            hj.keys().asSequence().associateWith { k -> hj.optString(k) }
                        } ?: emptyMap()
                    )
                }
            }
            if (anMap.isNotEmpty()) _animeTasks.value = anMap
        }
    }

    fun refreshDownloadedLists() {
        scope.launch {
            _downloadedAnime.value = loadDownloadedAnimeFromDisk()
            _downloadedNovels.value = loadDownloadedNovelsFromDisk()
            _downloadedManga.value = loadDownloadedMangaFromDisk()
            _downloadedMovies.value = loadDownloadedMoviesFromDisk()
        }
    }

    // ========================================================================
    // 0. ANIME DOWNLOADS
    // ========================================================================

    fun isAnimeEpisodeDownloaded(animeId: Int, episode: Int): Boolean {
        for (baseDir in allAnimeDirs) {
            val epDir = File(baseDir, "$animeId/$episode")
            if (!epDir.exists() || !epDir.isDirectory) continue
            val videoFile = File(epDir, "playlist.m3u8").takeIf { it.exists() && it.length() > 0 }
                ?: File(epDir, "video.mp4").takeIf { it.exists() && it.length() > 1024 }
                ?: File(epDir, "video.mkv").takeIf { it.exists() && it.length() > 1024 }
                ?: File(epDir, "video.webm").takeIf { it.exists() && it.length() > 1024 }
                ?: File(epDir, "video.ts").takeIf { it.exists() && it.length() > 1024 }
            if (videoFile != null) return true
        }
        return false
    }

    private fun parseOfflineSubtitles(
        metaJson: JSONObject?,
        folder: File
    ): List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack> {
        val parsed = mutableListOf<com.nyyrox.aniverse.data.subtitles.SubtitleTrack>()
        val subArray = metaJson?.optJSONArray("subtitles")
        if (subArray != null) {
            for (i in 0 until subArray.length()) {
                val sObj = subArray.optJSONObject(i) ?: continue
                val sPath = sObj.optString("filePath", "")
                val sFile = File(sPath)
                if (sFile.exists() && sFile.length() > 0) {
                    val rawLang = sObj.optString("language", "English")
                    val normLang = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(rawLang)
                    parsed.add(
                        com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                            id = sObj.optString("id", sFile.nameWithoutExtension),
                            label = sObj.optString("label", normLang),
                            language = normLang,
                            url = sFile.absolutePath,
                            isDefault = sObj.optBoolean("isDefault", false),
                            source = "Downloaded"
                        )
                    )
                }
            }
        }
        if (parsed.isEmpty() && folder.exists()) {
            val subFiles = folder.listFiles { f ->
                f.isFile && (f.name.endsWith(".vtt", ignoreCase = true) ||
                    f.name.endsWith(".srt", ignoreCase = true) ||
                    f.name.endsWith(".ass", ignoreCase = true))
            } ?: emptyArray()
            subFiles.forEachIndexed { idx, f ->
                val rawName = f.nameWithoutExtension.removePrefix("sub_").replace(Regex("_\\d+$"), "").replace("_", " ").ifBlank { "English" }
                val normLang = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(rawName)
                parsed.add(
                    com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                        id = f.nameWithoutExtension,
                        label = if (idx > 0 && parsed.any { it.language.equals(normLang, ignoreCase = true) }) "$normLang #${idx + 1}" else normLang,
                        language = normLang,
                        url = f.absolutePath,
                        isDefault = normLang.equals("English", ignoreCase = true) && idx == 0,
                        source = "Downloaded"
                    )
                )
            }
        }
        return parsed
    }

    private suspend fun saveSelectedOfflineSubtitles(
        targetFolder: File,
        candidateSubs: List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack>,
        selectedLanguages: Set<String>?,
        defaultPreferredLang: String
    ): List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack> {
        if (selectedLanguages != null && selectedLanguages.isEmpty()) return emptyList()
        val uniqueCandidates = candidateSubs.distinctBy { it.url }
        if (uniqueCandidates.isEmpty()) return emptyList()

        val targetLangs = if (!selectedLanguages.isNullOrEmpty()) {
            selectedLanguages.map { com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(it).lowercase(java.util.Locale.US) }.toSet()
        } else {
            setOf(
                com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(defaultPreferredLang).lowercase(java.util.Locale.US),
                "english"
            )
        }

        val matchingTracks = uniqueCandidates.filter { track ->
            val tLang = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(track.language).lowercase(java.util.Locale.US)
            val lLang = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(track.label).lowercase(java.util.Locale.US)
            tLang in targetLangs || lLang in targetLangs
        }.ifEmpty {
            // If user accepted automatic default (selectedLanguages == null), still preserve English/first track if preferred didn't exist
            if (selectedLanguages == null) uniqueCandidates.take(4) else emptyList()
        }

        val downloaded = mutableListOf<com.nyyrox.aniverse.data.subtitles.SubtitleTrack>()
        val perLangIdx = mutableMapOf<String, Int>()
        for (subTrack in matchingTracks) {
            try {
                val normLang = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(
                    subTrack.language.ifBlank { subTrack.label }
                )
                val safeLang = normLang.replace(Regex("[^a-zA-Z0-9_]"), "_")
                val idx = (perLangIdx[safeLang] ?: 0) + 1
                perLangIdx[safeLang] = idx
                val isAss = subTrack.url.contains(".ass", ignoreCase = true) || subTrack.url.contains(".ssa", ignoreCase = true)
                val isSrt = subTrack.url.contains(".srt", ignoreCase = true)
                val ext = when {
                    isAss -> ".ass"
                    isSrt -> ".srt"
                    else -> ".vtt"
                }
                val suffix = if (idx == 1) "" else "_$idx"
                val subDestFile = File(targetFolder, "sub_${safeLang}$suffix$ext")
                val dlResult = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.downloadSubtitleFile(context, subTrack)
                dlResult.onSuccess { dlFile ->
                    if (dlFile.exists() && dlFile.length() > 0) {
                        dlFile.copyTo(subDestFile, overwrite = true)
                        downloaded.add(
                            subTrack.copy(
                                language = normLang,
                                url = subDestFile.absolutePath,
                                source = "Downloaded"
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w("DownloadManager", "Failed to download subtitle track ${subTrack.label}: ${e.message}")
            }
        }
        return downloaded
    }

    private fun writeSubtitlesToMeta(json: JSONObject, subtitles: List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack>) {
        val subJsonArray = JSONArray()
        subtitles.forEach { st ->
            subJsonArray.put(
                JSONObject().apply {
                    put("id", st.id)
                    put("label", st.label)
                    put("language", st.language)
                    put("filePath", st.url)
                    put("isDefault", st.isDefault)
                }
            )
        }
        json.put("subtitles", subJsonArray)
    }

    fun getDownloadedAnimeEpisode(animeId: Int, episode: Int): DownloadedAnimeEpisode? {
        for (baseDir in allAnimeDirs) {
            val epDir = File(baseDir, "$animeId/$episode")
            if (!epDir.exists() || !epDir.isDirectory) continue
            val videoFile = File(epDir, "playlist.m3u8").takeIf { it.exists() && it.length() > 0 }
                ?: File(epDir, "video.mp4").takeIf { it.exists() && it.length() > 1024 }
                ?: File(epDir, "video.mkv").takeIf { it.exists() && it.length() > 1024 }
                ?: File(epDir, "video.webm").takeIf { it.exists() && it.length() > 1024 }
                ?: File(epDir, "video.ts").takeIf { it.exists() && it.length() > 1024 }
                ?: continue

            val metaFile = File(epDir, "meta.json")
            var epTitle: String? = null
            var animeTitle = ""
            var animeCover = ""
            var provId = ""
            var provName = ""
            var downloadedAt = videoFile.lastModified()
            var metaFileSize = 0L
            var epStill: String? = File(epDir, "thumbnail.jpg").takeIf { it.exists() && it.length() > 0 }?.absolutePath
            var epOverview: String? = null
            var epAudio: String? = null
            var epIntroSkip: com.nyyrox.aniverse.data.SkipInterval? = null
            var epOutroSkip: com.nyyrox.aniverse.data.SkipInterval? = null
            var parsedMetaJson: JSONObject? = null

            if (metaFile.exists()) {
                try {
                    val json = JSONObject(metaFile.readText())
                    parsedMetaJson = json
                    epTitle = json.optString("episodeTitle").takeIf { it.isNotBlank() }
                    animeTitle = json.optString("animeTitle", "")
                    animeCover = json.optString("animeCover", "")
                    if (epStill == null) {
                        epStill = json.optString("episodeStill").takeIf { it.isNotBlank() }
                    }
                    epOverview = json.optString("episodeOverview").takeIf { it.isNotBlank() }
                    provId = json.optString("providerId", "")
                    provName = json.optString("providerName", "")
                    epAudio = json.optString("audio").takeIf { it.isNotBlank() }
                        ?: if (provId.contains("dub", ignoreCase = true) || provName.contains("dub", ignoreCase = true)) "DUB" else if (provId.contains("multi", ignoreCase = true)) "MULTI" else "SUB"
                    downloadedAt = json.optLong("downloadedAt", downloadedAt)
                    metaFileSize = json.optLong("fileSize", 0L)
                    if (json.has("introStartMs") && json.has("introEndMs")) {
                        val s = json.optLong("introStartMs", -1L)
                        val e = json.optLong("introEndMs", -1L)
                        if (s >= 0L && e > s) {
                            epIntroSkip = com.nyyrox.aniverse.data.SkipInterval(s, e, "Intro")
                        }
                    }
                    if (json.has("outroStartMs") && json.has("outroEndMs")) {
                        val s = json.optLong("outroStartMs", -1L)
                        val e = json.optLong("outroEndMs", -1L)
                        if (s >= 0L && e > s) {
                            epOutroSkip = com.nyyrox.aniverse.data.SkipInterval(s, e, "Outro")
                        }
                    }
                } catch (_: Exception) {}
            }

            val parsedSubtitles = parseOfflineSubtitles(parsedMetaJson, epDir)

            // Calculate actual total size on disk for this episode (manifest + all segments + video files + subtitles)
            val directorySize = try {
                epDir.walkTopDown()
                    .filter { it.isFile && it.name != "meta.json" && !it.name.endsWith(".tmp", ignoreCase = true) && !it.name.endsWith(".part", ignoreCase = true) }
                    .sumOf { it.length() }
            } catch (_: Exception) { 0L }

            val actualSize = when {
                directorySize > 0L -> directorySize
                metaFileSize > 0L -> metaFileSize
                else -> videoFile.length()
            }

            return DownloadedAnimeEpisode(
                animeId = animeId,
                episode = episode,
                episodeTitle = epTitle,
                animeTitle = animeTitle,
                animeCover = animeCover,
                episodeStill = epStill,
                episodeOverview = epOverview,
                providerId = provId,
                providerName = provName,
                filePath = videoFile.absolutePath,
                localUri = videoFile.absolutePath,
                sizeBytes = actualSize,
                downloadedAt = downloadedAt,
                subtitles = parsedSubtitles,
                audio = epAudio,
                introSkip = epIntroSkip,
                outroSkip = epOutroSkip
            )
        }
        return null
    }

    private fun getCandidateProviders(
        anime: Anime,
        episode: Int,
        audio: String,
        selectedProvider: Provider?
    ): List<Provider> {
        val targetAudio = audio.uppercase()
        val isDub = targetAudio == "DUB"
        val isMulti = targetAudio == "MULTI"

        // Direct HD servers only (pure iframe embed servers removed)
        val directServers = when {
            isDub -> com.nyyrox.aniverse.data.DUB_PROVIDERS.filter { it.isDirectStream }
            isMulti -> com.nyyrox.aniverse.data.MULTI_PROVIDERS.filter { it.isDirectStream }
            else -> com.nyyrox.aniverse.data.SUB_PROVIDERS.filter { it.isDirectStream }
        }

        val fullList = directServers

        if (selectedProvider != null && !selectedProvider.id.startsWith("auto-all")) {
            val prioritized = mutableListOf<Provider>()
            val matching = fullList.find { it.id == selectedProvider.id } ?: selectedProvider
            prioritized.add(matching)
            fullList.filter { it.id != matching.id }.forEach { prioritized.add(it) }
            return prioritized
        }

        return fullList
    }

    fun downloadAnimeEpisode(
        anime: Anime,
        episode: Int,
        provider: Provider? = null,
        episodeTitle: String? = null,
        episodeStill: String? = null,
        episodeOverview: String? = null,
        quality: String = "Auto HD",
        audio: String = "Default",
        exportTo: Uri? = null,
        selectedSubtitleLanguages: Set<String>? = null,
        selectionHint: DownloadStreamSelectionHint? = null
    ) {
        val taskKey = "${anime.id}:$episode"
        if (exportTo != null) exportTargets[taskKey] = exportTo
        if (isAnimeEpisodeDownloaded(anime.id, episode)) {
            // Already in the app: don't silently do nothing when the user asked to save it outside.
            val target = exportTargets.remove(taskKey) ?: exportTo
            val wantsOutside = target != null ||
                DownloadExporter.defaultTree(context) != null ||
                DownloadPreferences.getStorageLocation(context) == DownloadStorageLocation.EXTERNAL_PUBLIC
            if (wantsOutside) exportExistingEpisode(anime.id, episode, anime.title, target ?: DownloadExporter.defaultTree(context))
            return
        }

        val existingTask = _animeTasks.value[taskKey]
        if (existingTask != null && (existingTask.status == DownloadStatus.DOWNLOADING || existingTask.status == DownloadStatus.QUEUED || existingTask.status == DownloadStatus.COMPLETED)) {
            return
        }

        val ctrlKey = controlKey(DownloadType.ANIME, taskKey)
        val previousCtrl = taskControls[ctrlKey]
        previousCtrl?.stopToken?.set(true)
        val previousJob = previousCtrl?.job
        val ctrl = TaskControl()
        taskControls[ctrlKey] = ctrl
        val cancelToken = ctrl.stopToken

        val isDub = audio.startsWith("DUB", ignoreCase = true) || audio.equals("dub", ignoreCase = true)
        val audioMode = if (isDub) "dub" else "sub"
        val effectiveProvider = provider
            ?: DirectStreamResolver.getDefaultDirectProviders(audioMode).firstOrNull()
            ?: Provider("auto-direct", "Best Server", "", "HD", isDirectStream = true)

        val previousProgress = existingTask?.takeIf { it.status == DownloadStatus.PAUSED }
        val matchesHintEp = selectionHint != null && selectionHint.episode == episode
        val exactPreferredUrl = (if (matchesHintEp) selectionHint?.streamUrl else null)
            ?.takeIf { it.startsWith("http") }
            ?: previousProgress?.preferredStreamUrl?.takeIf { it.startsWith("http") }
        val exactPreferredHeaders = (if (matchesHintEp) selectionHint?.headers else null)
            ?.takeIf { it.isNotEmpty() }
            ?: previousProgress?.preferredStreamHeaders.orEmpty()
        val pinnedCandidate = selectionHint?.pinnedCandidate ?: previousProgress?.pinnedCandidate
        val pinnedExtensionToken = selectionHint?.pinnedExtensionToken ?: previousProgress?.pinnedExtensionToken
        val pinnedEpisodeDataUrl = (if (matchesHintEp) selectionHint?.pinnedEpisodeDataUrl else null)
            ?: previousProgress?.pinnedEpisodeDataUrl
        val expectsMultiAudio = audio.contains("MULTI", ignoreCase = true) ||
            audio.contains("ALL_AUDIO", ignoreCase = true) ||
            selectionHint?.expectsMultiAudio == true ||
            previousProgress?.expectsMultiAudio == true
        val preferredFormat = selectionHint?.format ?: previousProgress?.preferredFormat
        val preferredHostTag = selectionHint?.preferredHostTag ?: previousProgress?.preferredHostTag

        val initialTask = AnimeDownloadTask(
            animeId = anime.id,
            animeTitle = anime.title,
            animeCover = anime.banner ?: anime.cover,
            episode = episode,
            episodeTitle = episodeTitle ?: "Episode $episode",
            providerId = effectiveProvider.id,
            providerName = effectiveProvider.name,
            quality = quality,
            audio = audio,
            subtitleLanguages = selectedSubtitleLanguages,
            exportTreeUri = exportTo?.toString(),
            status = DownloadStatus.QUEUED,
            speedFormatted = if (previousProgress != null) "Resuming..." else "Queued...",
            progress = previousProgress?.progress ?: 0f,
            downloadedBytes = previousProgress?.downloadedBytes ?: 0L,
            totalBytes = previousProgress?.totalBytes ?: 0L,
            downloadedSegments = previousProgress?.downloadedSegments ?: 0,
            totalSegments = previousProgress?.totalSegments ?: 0,
            preferredStreamUrl = exactPreferredUrl,
            preferredStreamHeaders = exactPreferredHeaders,
            preferredFormat = preferredFormat,
            expectsMultiAudio = expectsMultiAudio,
            preferredHostTag = preferredHostTag,
            pinnedCandidate = pinnedCandidate,
            pinnedExtensionToken = pinnedExtensionToken,
            pinnedEpisodeDataUrl = pinnedEpisodeDataUrl
        )
        _animeTasks.value = _animeTasks.value + (taskKey to initialTask)
        persistQueueState()
        ZenkaiDownloadService.start(context)
        DownloadNotificationHelper.updateProgressNotification(context, initialTask)

        // Any error outside the retry loop (storage, resolver, etc.) marks the task FAILED instead of crashing
        val failHandler = CoroutineExceptionHandler { _, e ->
            if (e is CancellationException || ctrl.isHardCancel.get() || ctrl.stopToken.get()) {
                if (ctrl.isHardCancel.get()) {
                    taskControls.remove(ctrlKey, ctrl)
                    _animeTasks.value = _animeTasks.value - taskKey
                    cleanupIncompleteAnimeEpisode(anime.id, episode)
                }
                return@CoroutineExceptionHandler
            }
            Log.e("DownloadManager", "Anime download failed: ${e.message}", e)
            taskControls.remove(ctrlKey, ctrl)
            val failed = (_animeTasks.value[taskKey] ?: initialTask).copy(
                status = DownloadStatus.FAILED,
                error = "Download failed: ${e.message ?: "Storage error"}. Tap Retry."
            )
            _animeTasks.value = _animeTasks.value + (taskKey to failed)
            persistQueueState()
            try { DownloadNotificationHelper.showFailedNotification(context, failed, e.message ?: "Error") } catch (_: Exception) {}
        }

        ctrl.job = scope.launch(failHandler) {
            if (previousJob != null) {
                withTimeoutOrNull(3000L) { runCatching { previousJob.cancelAndJoin() } }
            }
            if (cancelToken.get() || !isActive) {
                if (ctrl.isHardCancel.get()) {
                    _animeTasks.value = _animeTasks.value - taskKey
                    cleanupIncompleteAnimeEpisode(anime.id, episode)
                }
                DownloadNotificationHelper.cancelNotification(context, taskKey)
                return@launch
            }
            getDownloadSemaphore().withPermit {
                if (cancelToken.get() || !isActive) {
                    if (ctrl.isHardCancel.get()) {
                        _animeTasks.value = _animeTasks.value - taskKey
                        cleanupIncompleteAnimeEpisode(anime.id, episode)
                    }
                    DownloadNotificationHelper.cancelNotification(context, taskKey)
                    return@withPermit
                }

                val isMulti = audio.contains("MULTI", ignoreCase = true) ||
                    audio.contains("ALL_AUDIO", ignoreCase = true)
                var activeProvider = effectiveProvider
                val maxAttempts = 5
                var attempt = 0
                var downloadSucceeded = false
                var lastFailureReason = "No playable stream found"

                val animeFolder = File(primaryAnimeDir, anime.id.toString())
                val epFolder = File(animeFolder, episode.toString())
                check(epFolder.exists() || epFolder.mkdirs()) { "Can't create download folder: ${epFolder.absolutePath}" }

                // Cache anime cover, banner, and episode still locally on disk for 100% offline parity
                val localCover = downloadImageToDisk(anime.cover, File(animeFolder, "cover.jpg")) ?: anime.cover
                val localBanner = downloadImageToDisk(anime.banner ?: anime.cover, File(animeFolder, "banner.jpg")) ?: (anime.banner ?: anime.cover)
                val localStill = downloadImageToDisk(episodeStill, File(epFolder, "thumbnail.jpg")) ?: episodeStill

                // Save anime-level meta.json and details.json with full metadata
                val animeMeta = File(animeFolder, "meta.json")
                val aJson = JSONObject().apply {
                    put("animeId", anime.id)
                    if (anime.idMal != null) put("idMal", anime.idMal)
                    put("title", anime.title)
                    put("romajiTitle", anime.romajiTitle.orEmpty())
                    put("cover", localCover)
                    put("banner", localBanner)
                    put("description", anime.description)
                    if (anime.score != null) put("score", anime.score)
                    put("format", anime.format.orEmpty())
                    put("status", anime.status)
                    val gArr = JSONArray()
                    anime.genres.forEach { gArr.put(it) }
                    put("genres", gArr)
                    put("season", anime.season.orEmpty())
                    if (anime.seasonYear != null) put("year", anime.seasonYear)
                    if (anime.episodes != null) put("episodes", anime.episodes)
                    put("lastDownloadedAt", System.currentTimeMillis())
                }
                animeMeta.writeText(aJson.toString())
                try { File(animeFolder, "details.json").writeText(aJson.toString()) } catch (_: Exception) {}

                while (attempt < maxAttempts && !downloadSucceeded) {
                    attempt++
                    if (cancelToken.get()) break

                    try {
                        val targetServerType = when {
                            activeProvider.name.contains("vidstream", ignoreCase = true) || activeProvider.id.contains("vidstream", ignoreCase = true) -> ServerType.VIDSTREAM
                            activeProvider.name.contains("megaplay", ignoreCase = true) || activeProvider.id.contains("megaplay", ignoreCase = true) -> ServerType.MEGAPLAY
                            activeProvider.name.contains("flixcloud 2", ignoreCase = true) || activeProvider.id.contains("flixcloud-2", ignoreCase = true) || activeProvider.id.contains("flixcloud2", ignoreCase = true) -> ServerType.FLIXCLOUD_2
                            activeProvider.name.contains("flix", ignoreCase = true) || activeProvider.id.contains("flix", ignoreCase = true) -> ServerType.FLIXCLOUD
                            activeProvider.name.contains("acdn", ignoreCase = true) || activeProvider.name.contains("animesalt", ignoreCase = true) || activeProvider.id.contains("acdn", ignoreCase = true) -> ServerType.ACDN
                            else -> null
                        }

                        // If a specific server was chosen (e.g. FlixCloud, Vidstream, ACDN, MegaPlay), stay strictly on it without auto-hopping!
                        val priorityServerTarget = targetServerType ?: when (attempt) {
                            1 -> null
                            2 -> if (isMulti) ServerType.ACDN else ServerType.FLIXCLOUD
                            3 -> ServerType.VIDSTREAM
                            4 -> ServerType.MEGAPLAY
                            else -> null
                        }

                        _animeTasks.value = _animeTasks.value + (taskKey to initialTask.copy(
                            providerId = activeProvider.id,
                            providerName = activeProvider.name,
                            speedFormatted = if (attempt > 1) "Retrying attempt $attempt/$maxAttempts..." else "Connecting to ${activeProvider.name}...",
                            status = DownloadStatus.DOWNLOADING
                        ))

                        // If retrying, clear stream cache so fresh manifest/tokens are obtained for this provider
                        if (attempt > 1) {
                            DirectStreamResolver.clearDirectStreamCache(activeProvider.id, anime.id, episode, audio)
                        }

                        // 1. Resolve raw playable stream URL & headers (trying pinned playing/selected stream first without re-lookup!)
                        var streamUrl: String? = null
                        var streamHeaders: Map<String, String> = emptyMap()
                        var streamFormatHint: String? = preferredFormat
                        var streamSubtitles: List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack> = emptyList()
                        var resolvedIntroSkip: com.nyyrox.aniverse.data.SkipInterval? = null
                        var resolvedOutroSkip: com.nyyrox.aniverse.data.SkipInterval? = null

                        val isTmdbDirect = com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(activeProvider.id)
                        if (attempt == 1 && !exactPreferredUrl.isNullOrBlank()) {
                            streamUrl = exactPreferredUrl
                            streamHeaders = exactPreferredHeaders
                            Log.d("DownloadManager", "Using pinned/playing stream directly for ep $episode on ${activeProvider.name}")
                        } else if (pinnedCandidate != null && activeProvider.id.equals(pinnedCandidate.sourceServerId, ignoreCase = true)) {
                            val target = if (isTmdbDirect) {
                                com.nyyrox.aniverse.data.movie.MovieRepository.resolveAnimeTmdbTarget(
                                    anilistId = anime.id,
                                    episode = episode,
                                    title = anime.title,
                                    year = anime.seasonYear,
                                    format = anime.format
                                )
                            } else null
                            val resolvedDubId = if (activeProvider.id.equals("moviebox", ignoreCase = true)) {
                                DownloadAudioInspector.stripHlsAudioTokenForMovieBox(audio)
                            } else null
                            val res = com.nyyrox.aniverse.data.movie.MovieRepository.resolveManualCandidate(
                                candidate = pinnedCandidate,
                                fallbackTmdbId = target?.tmdbId ?: 0,
                                fallbackType = target?.tmdbType ?: if (anime.format?.equals("MOVIE", true) == true) "movie" else "tv",
                                season = target?.season ?: 1,
                                episode = target?.episode ?: episode,
                                dubId = resolvedDubId,
                                fallbackImdbId = target?.imdbId,
                                serverId = activeProvider.id
                            )
                            if (res.success && res.streamUrl.isNotBlank()) {
                                val streams = res.streams
                                val picked = matchBestStreamForQuality(streams, quality, expectsMultiAudio, preferredFormat, preferredHostTag)
                                streamUrl = picked?.downloadUrl?.takeIf { it.startsWith("http") } ?: picked?.streamUrl?.ifBlank { res.streamUrl } ?: res.streamUrl
                                streamHeaders = picked?.headers?.takeIf { it.isNotEmpty() } ?: res.headers
                                streamFormatHint = picked?.format ?: res.format
                                streamSubtitles = res.subtitles.map { s ->
                                    com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                                        id = s.id,
                                        label = s.label,
                                        language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(s.language),
                                        url = s.url,
                                        isDefault = s.language.equals("English", ignoreCase = true),
                                        source = activeProvider.name
                                    )
                                }
                            }
                        } else if (isTmdbDirect) {
                            val target = com.nyyrox.aniverse.data.movie.MovieRepository.resolveAnimeTmdbTarget(
                                anilistId = anime.id,
                                episode = episode,
                                title = anime.title,
                                year = anime.seasonYear,
                                format = anime.format
                            )
                            if (target != null) {
                                val resolvedDubId = if (activeProvider.id.equals("moviebox", ignoreCase = true)) {
                                    DownloadAudioInspector.stripHlsAudioTokenForMovieBox(audio)
                                } else null
                                val res = com.nyyrox.aniverse.data.movie.MovieRepository.fetchMovieStream(
                                    id = target.tmdbId,
                                    type = target.tmdbType,
                                    season = target.season,
                                    episode = target.episode,
                                    title = anime.title,
                                    year = anime.seasonYear?.toString(),
                                    dubId = resolvedDubId,
                                    serverId = activeProvider.id,
                                    imdbId = target.imdbId,
                                    anilistId = anime.id,
                                    malId = anime.idMal,
                                    audio = audioMode,
                                    animeEpisode = episode
                                )
                                if (res.success && res.streamUrl.isNotBlank()) {
                                    val streams = res.streams
                                    val picked = matchBestStreamForQuality(streams, quality, expectsMultiAudio, preferredFormat, preferredHostTag)
                                    streamUrl = picked?.downloadUrl?.takeIf { it.startsWith("http") } ?: picked?.streamUrl?.ifBlank { res.streamUrl } ?: res.streamUrl
                                    streamHeaders = picked?.headers?.takeIf { it.isNotEmpty() } ?: res.headers
                                    streamFormatHint = picked?.format ?: res.format
                                    streamSubtitles = res.subtitles.map { s ->
                                        com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                                            id = s.id,
                                            label = s.label,
                                            language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(s.language),
                                            url = s.url,
                                            isDefault = s.language.equals("English", ignoreCase = true),
                                            source = activeProvider.name
                                        )
                                    }
                                }
                            }
                        } else {
                            // Try priority stream resolver first
                            val priorityResult = try {
                                DirectStreamResolver.resolvePriorityStream(
                                    anilistId = anime.id,
                                    episode = episode,
                                    isDub = isDub,
                                    animeTitle = anime.title,
                                    preferredServer = priorityServerTarget
                                )
                            } catch (e: Exception) {
                                Log.w("DownloadManager", "Priority resolver error on attempt $attempt: ${e.message}")
                                null
                            }

                            if (priorityResult != null && !priorityResult.result.streamUrl.isNullOrBlank()) {
                                activeProvider = priorityResult.provider
                                streamUrl = priorityResult.result.streamUrl
                                streamHeaders = priorityResult.result.headers
                                streamSubtitles = priorityResult.result.subtitles
                                resolvedIntroSkip = priorityResult.result.introSkip ?: resolvedIntroSkip
                                resolvedOutroSkip = priorityResult.result.outroSkip ?: resolvedOutroSkip
                            } else if (activeProvider.isDirectStream) {
                                val directResolved = DirectStreamResolver.resolveDirectStream(
                                    anilistId = anime.id,
                                    episode = episode,
                                    providerId = activeProvider.id,
                                    isDub = activeProvider.isDub || isDub,
                                    animeTitle = anime.title
                                )
                                if (directResolved != null) {
                                    streamUrl = directResolved.streamUrl
                                    streamHeaders = directResolved.headers
                                    streamSubtitles = directResolved.subtitles
                                    resolvedIntroSkip = directResolved.introSkip ?: resolvedIntroSkip
                                    resolvedOutroSkip = directResolved.outroSkip ?: resolvedOutroSkip
                                }
                            } else {
                                // Embed server downloads via headless StreamSniffer
                                val isMovie = anime.format?.equals("MOVIE", ignoreCase = true) == true
                                val malId = anime.idMal ?: try {
                                    AniBridgeResolver.resolve(anime.id)?.malId
                                } catch (_: Exception) { null }
                                val tmdbId = try {
                                    AniBridgeResolver.resolve(anime.id)?.tmdbId
                                } catch (_: Exception) { null }

                                val embedUrl = if (activeProvider.id.startsWith("animesalt")) {
                                    val candidate = AnimeMappingRepository.resolveCandidate(anime.id, episode, anime.title)
                                    val saltId = candidate.saltId.ifBlank {
                                        AnimeSaltResolver.normalizeAnimeSaltTitle(anime.title)
                                    }
                                    val season = candidate.season ?: 1
                                    val finalEp = candidate.finalEp
                                    val slug = if (isMovie) saltId else "$saltId-${season}x$finalEp"
                                    val extracted = AnimeSaltResolver.extractServers(slug, isMovie)
                                    extracted.myStreamUrl ?: extracted.abyssUrl ?: "https://animesalt.cx/episode/$slug/"
                                } else {
                                    activeProvider.url(
                                        anilistId = anime.id,
                                        episode = episode,
                                        slug = null,
                                        malId = malId,
                                        tmdbId = tmdbId,
                                        isMovie = isMovie
                                    )
                                }

                                if (embedUrl.isNotBlank()) {
                                    _animeTasks.value = _animeTasks.value + (taskKey to initialTask.copy(
                                        providerId = activeProvider.id,
                                        providerName = activeProvider.name,
                                        speedFormatted = "Sniffing stream from ${activeProvider.name}...",
                                        status = DownloadStatus.DOWNLOADING
                                    ))

                                    val sniffed = try {
                                        StreamSniffer.sniff(
                                            context = context,
                                            embedUrl = embedUrl,
                                            timeoutMs = 15000L
                                        )
                                    } catch (_: Exception) { null }

                                    if (sniffed != null && sniffed.streamUrl.isNotBlank()) {
                                        streamUrl = sniffed.streamUrl
                                        streamHeaders = sniffed.headers
                                        streamSubtitles = sniffed.subtitles
                                    } else {
                                        lastFailureReason = "Could not sniff stream from ${activeProvider.name}"
                                    }
                                } else {
                                    lastFailureReason = "Could not resolve embed URL for ${activeProvider.name}"
                                }
                            }
                        }

                        if (streamUrl.isNullOrBlank()) {
                            lastFailureReason = "${activeProvider.name} returned no stream URL"
                            if (attempt < maxAttempts) {
                                kotlinx.coroutines.delay(2000L * attempt)
                                continue
                            } else {
                                break
                            }
                        }

                        if (!cancelToken.get()) {
                            val base = _animeTasks.value[taskKey] ?: initialTask
                            _animeTasks.value = _animeTasks.value + (taskKey to base.copy(
                                providerId = activeProvider.id,
                                providerName = activeProvider.name,
                                speedFormatted = if (attempt > 1) "Resuming from ${activeProvider.name}..." else "Downloading from ${activeProvider.name}...",
                                status = DownloadStatus.DOWNLOADING,
                                preferredStreamUrl = streamUrl,
                                preferredStreamHeaders = streamHeaders,
                                preferredFormat = streamFormatHint ?: base.preferredFormat
                            ))
                            persistQueueState()
                        }

                        val finalFile = animeDownloader.downloadStream(
                            streamUrl = streamUrl,
                            outputDir = epFolder,
                            headers = streamHeaders,
                            preferredQuality = quality,
                            preferredAudio = audio,
                            directThreadCount = DownloadPreferences.getDirectThreadCount(context),
                            formatHint = streamFormatHint,
                            isCancelled = { cancelToken.get() || ctrl.isHardCancel.get() },
                            onProgress = { prog, dlBytes, totBytes, speedStr, compSegs, totSegs ->
                                if (cancelToken.get() || ctrl.isHardCancel.get()) return@downloadStream
                                val baseTask = _animeTasks.value[taskKey] ?: return@downloadStream
                                if (baseTask.status == DownloadStatus.PAUSED) return@downloadStream
                                val currentTask = baseTask.copy(
                                    providerId = activeProvider.id,
                                    providerName = activeProvider.name,
                                    progress = prog,
                                    downloadedBytes = dlBytes,
                                    totalBytes = totBytes,
                                    speedFormatted = speedStr,
                                    downloadedSegments = compSegs,
                                    totalSegments = totSegs,
                                    status = DownloadStatus.DOWNLOADING
                                )
                                _animeTasks.value = _animeTasks.value + (taskKey to currentTask)
                                DownloadNotificationHelper.updateProgressNotification(context, currentTask)
                            }
                        )

                    // Download ALL matching subtitles/captions for selected languages alongside the video
                    val downloadedSubtitles = try {
                        val preferredSubLang = com.nyyrox.aniverse.util.UserPreferences.getSubLanguageSync(context)
                        val isMovieAnime = anime.format?.equals("MOVIE", ignoreCase = true) == true
                        val resolvedSeason = com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.resolveSeason(anime.title, anime.romajiTitle)
                        val fetchedAll = try {
                            com.nyyrox.aniverse.data.subtitles.SubtitleRepository.fetchAllSubtitles(
                                anilistId = anime.id,
                                title = anime.title,
                                episode = episode,
                                season = resolvedSeason,
                                isMovie = isMovieAnime,
                                audio = if (isDub) "dub" else "sub",
                                activeServerName = activeProvider.name,
                                romajiTitle = anime.romajiTitle
                            )
                        } catch (_: Exception) {
                            emptyList()
                        }
                        val combinedCandidates = (streamSubtitles + fetchedAll).distinctBy { it.url }
                        saveSelectedOfflineSubtitles(
                            targetFolder = epFolder,
                            candidateSubs = combinedCandidates,
                            selectedLanguages = selectedSubtitleLanguages,
                            defaultPreferredLang = preferredSubLang
                        )
                    } catch (e: Exception) {
                        Log.w("DownloadManager", "Error resolving subtitles for download: ${e.message}")
                        emptyList()
                    }

                    // Persist skip intro/outro timings alongside the video (server timings first, then AniSkip fallback)
                    if (resolvedIntroSkip == null || resolvedOutroSkip == null) {
                        try {
                            val malIdForSkip = anime.idMal
                                ?: try { AniBridgeResolver.resolve(anime.id)?.malId } catch (_: Exception) { null }
                            if (malIdForSkip != null && malIdForSkip > 0) {
                                val aniSkipList = com.nyyrox.aniverse.data.aniskip.AniSkipRepository.getSkipTimes(
                                    malId = malIdForSkip,
                                    episode = episode,
                                    episodeLengthSec = 0
                                )
                                if (resolvedIntroSkip == null) {
                                    resolvedIntroSkip = aniSkipList.firstOrNull {
                                        it.skipType.equals("op", ignoreCase = true) ||
                                            it.skipType.equals("intro", ignoreCase = true) ||
                                            it.skipType.equals("mixed-op", ignoreCase = true)
                                    }
                                }
                                if (resolvedOutroSkip == null) {
                                    resolvedOutroSkip = aniSkipList.firstOrNull {
                                        it.skipType.equals("ed", ignoreCase = true) ||
                                            it.skipType.equals("outro", ignoreCase = true) ||
                                            it.skipType.equals("mixed-ed", ignoreCase = true)
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }

                    // Save episode-level meta.json
                    val actualEpSize = try {
                        epFolder.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    } catch (_: Exception) { 0L }

                    val epMeta = File(epFolder, "meta.json")
                    val epJson = JSONObject().apply {
                        put("animeId", anime.id)
                        put("episode", episode)
                        put("episodeTitle", episodeTitle.orEmpty())
                        put("episodeStill", localStill.orEmpty())
                        put("episodeOverview", episodeOverview.orEmpty())
                        put("animeTitle", anime.title)
                        put("animeCover", localCover)
                        put("providerId", activeProvider.id)
                        put("providerName", activeProvider.name)
                        put("quality", quality)
                        put("audio", audio)
                        put("filePath", finalFile.absolutePath)
                        put("fileSize", if (actualEpSize > 0L) actualEpSize else finalFile.length())
                        put("downloadedAt", System.currentTimeMillis())
                        resolvedIntroSkip?.let {
                            put("introStartMs", it.startTimeMs)
                            put("introEndMs", it.endTimeMs)
                        }
                        resolvedOutroSkip?.let {
                            put("outroStartMs", it.startTimeMs)
                            put("outroEndMs", it.endTimeMs)
                        }
                        writeSubtitlesToMeta(this, downloadedSubtitles)
                    }
                    epMeta.writeText(epJson.toString())

                    // Save a real, playable copy where other apps can see it (picked folder or Movies/Zenkai)
                    val exportTree = exportTargets[taskKey] ?: DownloadExporter.defaultTree(context)
                    val wantsOutside = exportTree != null ||
                        DownloadPreferences.getStorageLocation(context) == DownloadStorageLocation.EXTERNAL_PUBLIC
                    if (wantsOutside) {
                        _animeTasks.value = _animeTasks.value + (taskKey to initialTask.copy(
                            providerId = activeProvider.id,
                            providerName = activeProvider.name,
                            progress = 1f,
                            speedFormatted = "Saving to your device...",
                            status = DownloadStatus.DOWNLOADING
                        ))
                        try {
                            val subFiles = downloadedSubtitles.mapNotNull { st -> File(st.url).takeIf { it.exists() } }
                            val exported = DownloadExporter.export(
                                context = context,
                                originalFile = finalFile,
                                displayName = "${anime.title} - Episode $episode",
                                tree = exportTree,
                                subtitleFiles = subFiles,
                                onProgress = { copied, tot ->
                                    val pct = if (tot > 0L) ((copied * 100L) / tot).toInt().coerceIn(0, 100) else 0
                                    _animeTasks.value = _animeTasks.value + (taskKey to initialTask.copy(
                                        providerId = activeProvider.id,
                                        providerName = activeProvider.name,
                                        progress = 1f,
                                        speedFormatted = if (tot > 0L) "Saving ($pct%)..." else "Saving to your device...",
                                        status = DownloadStatus.DOWNLOADING
                                    ))
                                }
                            )
                            DownloadExporter.toast(context, "Saved to ${exported.displayPath}")
                        } catch (e: Exception) {
                            Log.e("DownloadManager", "Export failed: ${e.message}", e)
                            DownloadExporter.toast(context, "Downloaded, but saving outside the app failed: ${e.message}")
                        }
                    }
                    exportTargets.remove(taskKey)
                    taskControls.remove(ctrlKey, ctrl)
                    val completedTask = initialTask.copy(
                        providerId = activeProvider.id,
                        providerName = activeProvider.name,
                        status = DownloadStatus.COMPLETED,
                        progress = 1.0f,
                        localFilePath = finalFile.absolutePath
                    )
                    _animeTasks.value = _animeTasks.value + (taskKey to completedTask)
                    persistQueueState()
                    DownloadNotificationHelper.showCompleteNotification(context, completedTask)
                    refreshDownloadedLists()
                    downloadSucceeded = true
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    if (ctrl.isHardCancel.get()) {
                        taskControls.remove(ctrlKey, ctrl)
                        _animeTasks.value = _animeTasks.value - taskKey
                        cleanupIncompleteAnimeEpisode(anime.id, episode)
                    }
                    throw e
                } catch (e: Exception) {
                    if (cancelToken.get() || ctrl.isHardCancel.get() || !currentCoroutineContext().isActive) {
                        if (ctrl.isHardCancel.get()) {
                            taskControls.remove(ctrlKey, ctrl)
                            _animeTasks.value = _animeTasks.value - taskKey
                            cleanupIncompleteAnimeEpisode(anime.id, episode)
                        }
                        throw CancellationException("Download stopped")
                    }
                    Log.w("DownloadManager", "${activeProvider.name} download attempt $attempt failed: ${e.message}")
                    lastFailureReason = "${activeProvider.name}: ${e.message ?: "Failed"}"
                    if (attempt < maxAttempts) {
                        Log.i("DownloadManager", "Retrying ${activeProvider.name} (attempt ${attempt + 1}/$maxAttempts) after delay...")
                        kotlinx.coroutines.delay(2000L * attempt)
                    }
                }
            }

            if (ctrl.isHardCancel.get()) {
                taskControls.remove(ctrlKey, ctrl)
                _animeTasks.value = _animeTasks.value - taskKey
                cleanupIncompleteAnimeEpisode(anime.id, episode)
            } else if (!downloadSucceeded && !cancelToken.get()) {
                taskControls.remove(ctrlKey, ctrl)
                val userErrorMessage = "Download stopped on ${activeProvider.name} ($lastFailureReason). Tap Retry to resume."
                val failedTask = (_animeTasks.value[taskKey] ?: initialTask).copy(
                    providerId = activeProvider.id,
                    providerName = activeProvider.name,
                    status = DownloadStatus.FAILED,
                    error = userErrorMessage
                )
                _animeTasks.value = _animeTasks.value + (taskKey to failedTask)
                persistQueueState()
                DownloadNotificationHelper.showFailedNotification(context, failedTask, lastFailureReason)
            }
            }
        }
    }

    // Episode already downloaded in-app: just write the outside copy (no re-download).
    private fun exportExistingEpisode(animeId: Int, episode: Int, title: String, tree: Uri?) {
        scope.launch {
            try {
                val ep = getDownloadedAnimeEpisode(animeId, episode) ?: return@launch
                val subFiles = ep.subtitles.mapNotNull { st -> File(st.url).takeIf { it.exists() } }
                val exported = DownloadExporter.export(context, File(ep.filePath), "$title - Episode $episode", tree, subFiles)
                DownloadExporter.toast(context, "Saved to ${exported.displayPath}")
            } catch (e: Exception) {
                Log.e("DownloadManager", "Export failed: ${e.message}", e)
                DownloadExporter.toast(context, "Saving outside the app failed: ${e.message}")
            }
        }
    }

    fun downloadAnimeEpisodes(
        anime: Anime,
        episodes: List<Int>,
        provider: Provider? = null,
        quality: String = "Auto HD",
        audio: String = "Default",
        selectedSubtitleLanguages: Set<String>? = null,
        exportTo: Uri? = null,
        selectionHint: DownloadStreamSelectionHint? = null
    ) {
        episodes.forEach { ep ->
            downloadAnimeEpisode(
                anime = anime,
                episode = ep,
                provider = provider,
                episodeTitle = "Episode $ep",
                quality = quality,
                audio = audio,
                exportTo = exportTo,
                selectedSubtitleLanguages = selectedSubtitleLanguages,
                selectionHint = selectionHint
            )
        }
    }

    fun retryAnimeDownload(
        anime: Anime,
        episode: Int,
        provider: Provider? = null,
        episodeTitle: String? = null,
        quality: String = "Auto HD",
        audio: String = "Default"
    ) {
        val taskKey = "${anime.id}:$episode"
        val existingTask = _animeTasks.value[taskKey]

        val ctrlKey = controlKey(DownloadType.ANIME, taskKey)
        taskControls[ctrlKey]?.let { prev ->
            prev.isHardCancel.set(false)
            prev.stopToken.set(true)
            prev.job?.cancel(CancellationException("Retrying download"))
        }
        _animeTasks.value = _animeTasks.value - taskKey

        val targetProvider = provider ?: if (existingTask != null && !existingTask.providerId.isNullOrBlank()) {
            com.nyyrox.aniverse.data.ALL_PROVIDERS.find { it.id == existingTask.providerId }
                ?: com.nyyrox.aniverse.data.extractor.DirectStreamResolver.createProviderForDirectKey(existingTask.providerId, existingTask.audio)
                ?: Provider(
                    id = existingTask.providerId,
                    name = existingTask.providerName.ifBlank { "Direct HD" },
                    pattern = "",
                    serverBadge = "Direct HD",
                    isDirectStream = true
                )
        } else {
            com.nyyrox.aniverse.data.extractor.DirectStreamResolver.getDefaultDirectProviders(if (audio.contains("DUB", ignoreCase = true)) "dub" else "sub").first()
        }

        val retryHint = existingTask?.let { t ->
            DownloadStreamSelectionHint(
                season = 1,
                episode = episode,
                streamUrl = t.preferredStreamUrl,
                headers = t.preferredStreamHeaders,
                format = t.preferredFormat,
                expectsMultiAudio = t.expectsMultiAudio,
                preferredHostTag = t.preferredHostTag,
                pinnedCandidate = t.pinnedCandidate,
                pinnedExtensionToken = t.pinnedExtensionToken,
                pinnedEpisodeDataUrl = t.pinnedEpisodeDataUrl
            )
        }

        downloadAnimeEpisode(
            anime = anime,
            episode = episode,
            provider = targetProvider,
            episodeTitle = episodeTitle ?: existingTask?.episodeTitle,
            quality = if (quality != "Auto HD") quality else (existingTask?.quality ?: "Auto HD"),
            audio = if (audio != "Default") audio else (existingTask?.audio ?: "Default"),
            exportTo = existingTask?.exportTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() },
            selectedSubtitleLanguages = existingTask?.subtitleLanguages,
            selectionHint = retryHint
        )
    }

    fun deleteDownloadedAnimeEpisode(animeId: Int, episode: Int) {
        scope.launch {
            for (baseDir in allAnimeDirs) {
                val epDir = File(baseDir, "$animeId/$episode")
                if (epDir.exists()) epDir.deleteRecursively()
            }
            refreshDownloadedLists()
        }
    }

    fun getOfflineAnimeDetails(animeId: Int): Anime? {
        for (baseDir in allAnimeDirs) {
            val dir = File(baseDir, animeId.toString())
            if (!dir.exists() || !dir.isDirectory) continue
            val detailsFile = File(dir, "details.json").takeIf { it.exists() }
                ?: File(dir, "meta.json").takeIf { it.exists() } ?: continue
            try {
                val j = JSONObject(detailsFile.readText())
                val localCover = File(dir, "cover.jpg").takeIf { it.exists() && it.length() > 0 }?.absolutePath
                    ?: j.optString("cover", "")
                val localBanner = File(dir, "banner.jpg").takeIf { it.exists() && it.length() > 0 }?.absolutePath
                    ?: j.optString("banner").takeIf { it.isNotBlank() } ?: localCover
                val gArr = j.optJSONArray("genres")
                val genres = mutableListOf<String>()
                if (gArr != null) {
                    for (i in 0 until gArr.length()) {
                        genres.add(gArr.getString(i))
                    }
                }
                val eps = getDownloadedEpisodesForAnime(animeId)
                return Anime(
                    id = animeId,
                    idMal = if (j.has("idMal") && !j.isNull("idMal")) j.optInt("idMal") else null,
                    title = j.optString("title", "Anime #$animeId"),
                    romajiTitle = j.optString("romajiTitle").takeIf { it.isNotBlank() },
                    cover = localCover,
                    banner = localBanner,
                    description = j.optString("description", ""),
                    score = if (j.has("score") && !j.isNull("score")) j.optInt("score") else null,
                    format = j.optString("format").takeIf { it.isNotBlank() },
                    status = j.optString("status", "COMPLETED"),
                    genres = genres,
                    season = j.optString("season").takeIf { it.isNotBlank() },
                    seasonYear = if (j.has("year") && !j.isNull("year")) j.optInt("year") else null,
                    episodes = if (j.has("episodes") && !j.isNull("episodes")) j.optInt("episodes") else eps.size
                )
            } catch (_: Exception) {}
        }
        return null
    }

    fun deleteDownloadedAnimeWithProgress(animeId: Int, onProgress: ((deleted: Int, total: Int) -> Unit)? = null) {
        scope.launch {
            val episodes = getDownloadedEpisodesForAnime(animeId)
            val total = episodes.size
            var deleted = 0
            val animeTitle = episodes.firstOrNull()?.animeTitle?.takeIf { it.isNotBlank() }
                ?: _downloadedAnime.value.find { it.animeId == animeId }?.title
                ?: "Anime #$animeId"

            DownloadNotificationHelper.cancelAllNotificationsForAnime(context, animeId, episodes.map { it.episode })
            DownloadNotificationHelper.showDeletionNotification(context, animeTitle, 0, total, isFinished = false)

            for (ep in episodes) {
                cancelTask(DownloadType.ANIME, animeId.toString(), ep.episode.toString())
                for (baseDir in allAnimeDirs) {
                    val epDir = File(baseDir, "$animeId/${ep.episode}")
                    if (epDir.exists()) epDir.deleteRecursively()
                }
                deleted++
                onProgress?.invoke(deleted, total)
                DownloadNotificationHelper.showDeletionNotification(context, animeTitle, deleted, total, isFinished = false)
            }

            for (baseDir in allAnimeDirs) {
                val aDir = File(baseDir, animeId.toString())
                if (aDir.exists()) aDir.deleteRecursively()
            }

            DownloadNotificationHelper.showDeletionNotification(context, animeTitle, total, total, isFinished = true)
            refreshDownloadedLists()
        }
    }

    fun deleteDownloadedMangaWithProgress(mangaId: String, onProgress: ((deleted: Int, total: Int) -> Unit)? = null) {
        scope.launch {
            val chapters = getDownloadedChaptersForManga(mangaId)
            val total = chapters.size
            var deleted = 0
            val cleanManga = MangaRepository.cleanWeebId(mangaId)
            val mangaTitle = _downloadedManga.value.find { it.mangaId == mangaId || it.mangaId == cleanManga }?.title ?: mangaId

            DownloadNotificationHelper.cancelAllNotificationsForManga(context, mangaId, chapters.map { it.chapterId })
            DownloadNotificationHelper.showDeletionNotification(context, mangaTitle, 0, total, isFinished = false)

            for (ch in chapters) {
                cancelTask(DownloadType.MANGA, mangaId, ch.chapterId)
                val candidates = listOf(
                    File(baseMangaDir, "$cleanManga/${ch.chapterId}"),
                    File(baseMangaDir, "$mangaId/${ch.chapterId}"),
                    File(baseMangaDir, "wc_$cleanManga/${ch.chapterId}")
                )
                candidates.forEach { if (it.exists()) it.deleteRecursively() }
                deleted++
                onProgress?.invoke(deleted, total)
                DownloadNotificationHelper.showDeletionNotification(context, mangaTitle, deleted, total, isFinished = false)
            }

            listOf(
                File(baseMangaDir, mangaId),
                File(baseMangaDir, cleanManga),
                File(baseMangaDir, "wc_$cleanManga")
            ).forEach { if (it.exists()) it.deleteRecursively() }

            DownloadNotificationHelper.showDeletionNotification(context, mangaTitle, total, total, isFinished = true)
            refreshDownloadedLists()
        }
    }

    fun deleteDownloadedNovelWithProgress(novelSlug: String, onProgress: ((deleted: Int, total: Int) -> Unit)? = null) {
        scope.launch {
            val chapters = getDownloadedChaptersForNovel(novelSlug)
            val total = chapters.size
            var deleted = 0
            val novelTitle = _downloadedNovels.value.find { it.novelSlug == novelSlug }?.title ?: novelSlug

            DownloadNotificationHelper.cancelAllNotificationsForNovel(context, novelSlug, chapters.map { it.chapterSlug })
            DownloadNotificationHelper.showDeletionNotification(context, novelTitle, 0, total, isFinished = false)

            val novelFolder = File(baseNovelDir, novelSlug)
            for (ch in chapters) {
                cancelTask(DownloadType.NOVEL, novelSlug, ch.chapterSlug)
                val chFile = File(novelFolder, "${ch.chapterSlug}.json")
                if (chFile.exists()) chFile.delete()
                deleted++
                onProgress?.invoke(deleted, total)
                DownloadNotificationHelper.showDeletionNotification(context, novelTitle, deleted, total, isFinished = false)
            }

            if (novelFolder.exists()) novelFolder.deleteRecursively()

            DownloadNotificationHelper.showDeletionNotification(context, novelTitle, total, total, isFinished = true)
            refreshDownloadedLists()
        }
    }

    fun deleteDownloadedAnime(animeId: Int) {
        deleteDownloadedAnimeWithProgress(animeId)
    }

    fun getDownloadedEpisodesForAnime(animeId: Int): List<DownloadedAnimeEpisode> {
        val episodesMap = mutableMapOf<Int, DownloadedAnimeEpisode>()
        for (baseDir in allAnimeDirs) {
            val aDir = File(baseDir, animeId.toString())
            if (!aDir.exists() || !aDir.isDirectory) continue
            val epDirs = aDir.listFiles { f ->
                f.isDirectory && (
                    File(f, "playlist.m3u8").exists() ||
                        File(f, "video.mp4").exists() ||
                        File(f, "video.mkv").exists() ||
                        File(f, "video.webm").exists() ||
                        File(f, "video.ts").exists()
                    )
            } ?: continue
            for (epDir in epDirs) {
                val epNum = epDir.name.toIntOrNull() ?: continue
                if (!episodesMap.containsKey(epNum)) {
                    val ep = getDownloadedAnimeEpisode(animeId, epNum)
                    if (ep != null) {
                        episodesMap[epNum] = ep
                    }
                }
            }
        }
        return episodesMap.values.sortedBy { it.episode }
    }

    private fun loadDownloadedAnimeFromDisk(): List<DownloadedAnime> {
        val animeMap = mutableMapOf<Int, DownloadedAnime>()
        for (baseDir in allAnimeDirs) {
            val dirs = baseDir.listFiles() ?: continue
            for (dir in dirs) {
                if (dir.isDirectory) {
                    val animeId = dir.name.toIntOrNull() ?: continue
                    val metaFile = File(dir, "details.json").takeIf { it.exists() } ?: File(dir, "meta.json")
                    var title = "Anime #$animeId"
                    var cover = File(dir, "cover.jpg").takeIf { it.exists() && it.length() > 0 }?.absolutePath ?: ""
                    var banner: String? = File(dir, "banner.jpg").takeIf { it.exists() && it.length() > 0 }?.absolutePath
                    var description: String? = null
                    var score: Double? = null
                    var format: String? = null
                    var genres: List<String> = emptyList()
                    var status: String? = null
                    var season: String? = null
                    var year: Int? = null
                    var lastDownloaded = dir.lastModified()

                    if (metaFile.exists()) {
                        try {
                            val mJson = JSONObject(metaFile.readText())
                            title = mJson.optString("title", title)
                            if (cover.isBlank()) cover = mJson.optString("cover", cover)
                            if (banner == null) banner = mJson.optString("banner").takeIf { it.isNotBlank() }
                            description = mJson.optString("description").takeIf { it.isNotBlank() }
                            if (mJson.has("score") && !mJson.isNull("score")) score = mJson.optDouble("score")
                            format = mJson.optString("format").takeIf { it.isNotBlank() }
                            status = mJson.optString("status").takeIf { it.isNotBlank() }
                            season = mJson.optString("season").takeIf { it.isNotBlank() }
                            if (mJson.has("year") && !mJson.isNull("year")) year = mJson.optInt("year")
                            val gArr = mJson.optJSONArray("genres")
                            if (gArr != null) {
                                val gList = mutableListOf<String>()
                                for (i in 0 until gArr.length()) gList.add(gArr.getString(i))
                                genres = gList
                            }
                            lastDownloaded = mJson.optLong("lastDownloadedAt", lastDownloaded)
                        } catch (_: Exception) {}
                    }

                    val epDirs = dir.listFiles { f ->
                        f.isDirectory && (
                            File(f, "playlist.m3u8").exists() ||
                                File(f, "video.mp4").exists() ||
                                File(f, "video.mkv").exists() ||
                                File(f, "video.webm").exists() ||
                                File(f, "video.ts").exists()
                            )
                    } ?: emptyArray()
                    val totalSize = try {
                        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    } catch (_: Exception) { 0L }

                    if (epDirs.isNotEmpty()) {
                        val existing = animeMap[animeId]
                        if (existing != null) {
                            animeMap[animeId] = existing.copy(
                                episodesCount = existing.episodesCount + epDirs.size,
                                totalSizeBytes = existing.totalSizeBytes + totalSize,
                                lastDownloadedAt = maxOf(existing.lastDownloadedAt, lastDownloaded),
                                title = if (existing.title.startsWith("Anime #") && !title.startsWith("Anime #")) title else existing.title,
                                cover = existing.cover.ifBlank { cover },
                                banner = existing.banner ?: banner,
                                description = existing.description ?: description,
                                score = existing.score ?: score,
                                format = existing.format ?: format,
                                genres = if (existing.genres.isEmpty()) genres else existing.genres,
                                status = existing.status ?: status,
                                season = existing.season ?: season,
                                year = existing.year ?: year
                            )
                        } else {
                            animeMap[animeId] = DownloadedAnime(
                                animeId = animeId,
                                title = title,
                                cover = cover,
                                banner = banner,
                                description = description,
                                score = score,
                                format = format,
                                genres = genres,
                                status = status,
                                season = season,
                                year = year,
                                episodesCount = epDirs.size,
                                totalSizeBytes = totalSize,
                                lastDownloadedAt = lastDownloaded
                            )
                        }
                    }
                }
            }
        }
        return animeMap.values.sortedByDescending { it.lastDownloadedAt }
    }

    // ========================================================================
    // 1. NOVEL DOWNLOADS
    // ========================================================================

    fun isNovelChapterDownloaded(novelSlug: String, chapterSlug: String): Boolean {
        val f = File(baseNovelDir, "$novelSlug/$chapterSlug.json")
        return f.exists() && f.length() > 0
    }

    fun getDownloadedNovelChapter(novelSlug: String, chapterSlug: String): NovelChapterContent? {
        val f = File(baseNovelDir, "$novelSlug/$chapterSlug.json")
        if (!f.exists()) return null
        return try {
            val json = JSONObject(f.readText())
            val paras = mutableListOf<String>()
            val arr = json.optJSONArray("paragraphs")
            if (arr != null) {
                for (i in 0 until arr.length()) paras.add(arr.getString(i))
            }
            NovelChapterContent(
                novelSlug = json.getString("novelSlug"),
                chapterSlug = json.getString("chapterSlug"),
                title = json.getString("title"),
                paragraphs = paras,
                prevChapterSlug = json.optString("prevChapterSlug").takeIf { it.isNotBlank() },
                nextChapterSlug = json.optString("nextChapterSlug").takeIf { it.isNotBlank() }
            )
        } catch (e: Exception) {
            Log.e("DownloadManager", "Failed to read downloaded novel chapter: ${e.message}")
            null
        }
    }

    fun downloadNovelChapter(
        novelSlug: String,
        novelTitle: String,
        novelCover: String,
        chapter: NovelChapter,
        repo: INovelSourceRepository
    ) {
        val taskKey = "$novelSlug:${chapter.slug}"
        if (isNovelChapterDownloaded(novelSlug, chapter.slug)) return

        val ctrlKey = controlKey(DownloadType.NOVEL, taskKey)
        val prevCtrl = taskControls[ctrlKey]
        prevCtrl?.stopToken?.set(true)
        val prevJob = prevCtrl?.job
        val ctrl = TaskControl()
        taskControls[ctrlKey] = ctrl

        val initialTask = NovelDownloadTask(
            novelSlug = novelSlug,
            novelTitle = novelTitle,
            novelCover = novelCover,
            chapterSlug = chapter.slug,
            chapterTitle = chapter.title,
            chapterNumber = chapter.number,
            source = repo.source.id,
            status = DownloadStatus.DOWNLOADING,
            progress = 0.1f
        )
        _novelTasks.value = _novelTasks.value + (taskKey to initialTask)
        ZenkaiDownloadService.start(context)

        ctrl.job = scope.launch {
            if (prevJob != null) {
                withTimeoutOrNull(1500L) { runCatching { prevJob.cancelAndJoin() } }
            }
            try {
                if (ctrl.stopToken.get() || !isActive) return@launch
                val content = repo.getChapterContent(novelSlug, chapter.slug)
                if (ctrl.stopToken.get() || !isActive) return@launch
                if (content == null || content.paragraphs.isEmpty()) {
                    throw IllegalStateException("Empty chapter content")
                }

                val novelFolder = File(baseNovelDir, novelSlug).apply { if (!exists()) mkdirs() }
                
                // Cache cover locally for offline display
                val localCover = downloadImageToDisk(novelCover, File(novelFolder, "cover.jpg")) ?: novelCover

                // Save meta.json
                val metaFile = File(novelFolder, "meta.json")
                val metaObj = JSONObject().apply {
                    put("title", novelTitle)
                    put("cover", localCover)
                    put("source", repo.source.id)
                    put("lastDownloadedAt", System.currentTimeMillis())
                }
                metaFile.writeText(metaObj.toString())

                // Save chapter.json
                val chFile = File(novelFolder, "${chapter.slug}.json")
                val chObj = JSONObject().apply {
                    put("novelSlug", content.novelSlug)
                    put("chapterSlug", content.chapterSlug)
                    put("title", content.title)
                    put("prevChapterSlug", content.prevChapterSlug.orEmpty())
                    put("nextChapterSlug", content.nextChapterSlug.orEmpty())
                    val pArray = JSONArray()
                    content.paragraphs.forEach { pArray.put(it) }
                    put("paragraphs", pArray)
                }
                chFile.writeText(chObj.toString())

                taskControls.remove(ctrlKey, ctrl)
                _novelTasks.value = _novelTasks.value + (taskKey to initialTask.copy(status = DownloadStatus.COMPLETED, progress = 1.0f))
                refreshDownloadedLists()
            } catch (ce: CancellationException) {
                if (ctrl.isHardCancel.get()) {
                    taskControls.remove(ctrlKey, ctrl)
                    _novelTasks.value = _novelTasks.value - taskKey
                }
            } catch (e: Exception) {
                if (ctrl.stopToken.get() || ctrl.isHardCancel.get()) {
                    if (ctrl.isHardCancel.get()) _novelTasks.value = _novelTasks.value - taskKey
                    return@launch
                }
                taskControls.remove(ctrlKey, ctrl)
                Log.e("DownloadManager", "Error downloading novel chapter $taskKey: ${e.message}")
                _novelTasks.value = _novelTasks.value + (taskKey to initialTask.copy(status = DownloadStatus.FAILED, error = e.message))
            }
        }
    }

    @JvmName("downloadNovelChaptersModels")
    fun downloadNovelChapters(
        novelSlug: String,
        novelTitle: String,
        novelCover: String,
        chapters: List<NovelChapter>,
        repo: INovelSourceRepository
    ) {
        chapters.forEach { ch ->
            downloadNovelChapter(novelSlug, novelTitle, novelCover, ch, repo)
        }
    }

    fun downloadNovelChapter(
        novelSlug: String,
        novelTitle: String,
        novelCover: String,
        chapterSlug: String,
        chapterTitle: String,
        repo: INovelSourceRepository
    ) {
        downloadNovelChapter(
            novelSlug = novelSlug,
            novelTitle = novelTitle,
            novelCover = novelCover,
            chapter = NovelChapter(slug = chapterSlug, title = chapterTitle),
            repo = repo
        )
    }

    @JvmName("downloadNovelChaptersPairs")
    fun downloadNovelChapters(
        novelSlug: String,
        novelTitle: String,
        novelCover: String,
        chapters: List<Pair<String, String>>,
        repo: INovelSourceRepository
    ) {
        chapters.forEach { (slug, title) ->
            downloadNovelChapter(novelSlug, novelTitle, novelCover, slug, title, repo)
        }
    }

    fun deleteDownloadedNovelChapter(novelSlug: String, chapterSlug: String) {
        scope.launch {
            val f = File(baseNovelDir, "$novelSlug/$chapterSlug.json")
            if (f.exists()) f.delete()
            refreshDownloadedLists()
        }
    }

    fun deleteDownloadedNovel(novelSlug: String) {
        deleteDownloadedNovelWithProgress(novelSlug)
    }

    private fun loadDownloadedNovelsFromDisk(): List<DownloadedNovel> {
        val list = mutableListOf<DownloadedNovel>()
        val dirs = baseNovelDir.listFiles() ?: return emptyList()
        for (dir in dirs) {
            if (dir.isDirectory) {
                val slug = dir.name
                val metaFile = File(dir, "meta.json")
                var title = slug.replace("-", " ").capitalizeWords()
                var cover = ""
                var source = "novelfire"
                var lastDownloaded = dir.lastModified()

                val localCoverFile = File(dir, "cover.jpg")
                if (localCoverFile.exists() && localCoverFile.length() > 0) {
                    cover = localCoverFile.absolutePath
                }
                if (metaFile.exists()) {
                    try {
                        val mJson = JSONObject(metaFile.readText())
                        title = mJson.optString("title", title)
                        if (cover.isBlank()) cover = mJson.optString("cover", cover)
                        source = mJson.optString("source", source)
                        lastDownloaded = mJson.optLong("lastDownloadedAt", lastDownloaded)
                    } catch (_: Exception) {}
                }

                val chapters = dir.listFiles { _, name -> name.endsWith(".json") && name != "meta.json" } ?: emptyArray()
                val totalSize = dir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()

                if (chapters.isNotEmpty()) {
                    list.add(
                        DownloadedNovel(
                            novelSlug = slug,
                            title = title,
                            cover = cover,
                            source = source,
                            chaptersCount = chapters.size,
                            totalSizeBytes = totalSize,
                            lastDownloadedAt = lastDownloaded
                        )
                    )
                }
            }
        }
        return list.sortedByDescending { it.lastDownloadedAt }
    }

    fun getDownloadedChaptersForNovel(novelSlug: String): List<DownloadedNovelChapter> {
        val dir = File(baseNovelDir, novelSlug)
        if (!dir.exists()) return emptyList()
        val files = dir.listFiles { _, name -> name.endsWith(".json") && name != "meta.json" } ?: return emptyList()
        return files.mapNotNull { f ->
            try {
                val json = JSONObject(f.readText())
                val chSlug = json.getString("chapterSlug")
                val title = json.getString("title")
                DownloadedNovelChapter(
                    novelSlug = novelSlug,
                    chapterSlug = chSlug,
                    title = title,
                    number = chSlug.substringAfterLast("-", ""),
                    downloadedAt = f.lastModified(),
                    sizeBytes = f.length()
                )
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.chapterSlug }
    }

    // ========================================================================
    // 2. MANGA DOWNLOADS
    // ========================================================================

    fun isMangaChapterDownloaded(mangaId: String, chapterId: String): Boolean {
        val cleanManga = MangaRepository.cleanWeebId(mangaId)
        val cleanCh = MangaRepository.cleanChapterId(chapterId)
        val candidates = listOf(
            File(baseMangaDir, "$cleanManga/$cleanCh"),
            File(baseMangaDir, "$mangaId/$chapterId"),
            File(baseMangaDir, "wc_$cleanManga/wc_chapter_$cleanCh"),
            File(baseMangaDir, "wc_$cleanManga/$cleanCh"),
            File(baseMangaDir, "$cleanManga/wc_chapter_$cleanCh")
        )
        for (dir in candidates) {
            if (dir.exists() && dir.isDirectory) {
                val pages = dir.listFiles { _, name -> name.startsWith("page_") && (name.endsWith(".jpg") || name.endsWith(".png") || name.endsWith(".webp")) }
                if (pages != null && pages.isNotEmpty()) return true
            }
        }
        val matchingMangaDir = baseMangaDir.listFiles()?.firstOrNull {
            it.isDirectory && (it.name == mangaId || MangaRepository.cleanWeebId(it.name) == cleanManga)
        }
        val matchingChDir = matchingMangaDir?.listFiles()?.firstOrNull {
            it.isDirectory && (it.name == chapterId || MangaRepository.cleanChapterId(it.name) == cleanCh)
        }
        val pages = matchingChDir?.listFiles { _, name -> name.startsWith("page_") && (name.endsWith(".jpg") || name.endsWith(".png") || name.endsWith(".webp")) }
        return pages != null && pages.isNotEmpty()
    }

    fun getDownloadedMangaPages(mangaId: String, chapterId: String): List<String> {
        val cleanManga = MangaRepository.cleanWeebId(mangaId)
        val cleanCh = MangaRepository.cleanChapterId(chapterId)
        val candidates = listOf(
            File(baseMangaDir, "$cleanManga/$cleanCh"),
            File(baseMangaDir, "$mangaId/$chapterId"),
            File(baseMangaDir, "wc_$cleanManga/wc_chapter_$cleanCh"),
            File(baseMangaDir, "wc_$cleanManga/$cleanCh"),
            File(baseMangaDir, "$cleanManga/wc_chapter_$cleanCh")
        )
        val chDir = candidates.firstOrNull { it.exists() && it.isDirectory && (it.listFiles { _, name -> name.startsWith("page_") }?.isNotEmpty() == true) }
            ?: run {
                val matchingMangaDir = baseMangaDir.listFiles()?.firstOrNull {
                    it.isDirectory && (it.name == mangaId || MangaRepository.cleanWeebId(it.name) == cleanManga)
                }
                matchingMangaDir?.listFiles()?.firstOrNull {
                    it.isDirectory && (it.name == chapterId || MangaRepository.cleanChapterId(it.name) == cleanCh)
                }
            } ?: return emptyList()

        val pages = chDir.listFiles { _, name -> name.startsWith("page_") && !name.endsWith(".tmp") } ?: return emptyList()
        if (pages.isEmpty()) return emptyList()
        return pages.sortedBy { f ->
            f.nameWithoutExtension.removePrefix("page_").toIntOrNull() ?: 0
        }.map { it.absolutePath }
    }

    fun downloadMangaChapter(
        mangaId: String,
        mangaTitle: String,
        mangaPoster: String?,
        chapter: MangaChapter
    ) {
        val cleanManga = MangaRepository.cleanWeebId(mangaId)
        val cleanCh = MangaRepository.cleanChapterId(chapter.chapterId)
        val taskKey = "$cleanManga:$cleanCh"
        if (isMangaChapterDownloaded(cleanManga, cleanCh)) return

        val ctrlKey = controlKey(DownloadType.MANGA, taskKey)
        val prevCtrl = taskControls[ctrlKey]
        prevCtrl?.stopToken?.set(true)
        val prevJob = prevCtrl?.job
        val ctrl = TaskControl()
        taskControls[ctrlKey] = ctrl

        val initialTask = MangaDownloadTask(
            mangaId = cleanManga,
            mangaTitle = mangaTitle,
            mangaPoster = mangaPoster,
            chapterId = cleanCh,
            chapterNumber = chapter.number,
            chapterTitle = chapter.title,
            status = DownloadStatus.DOWNLOADING,
            progress = 0.05f
        )
        _mangaTasks.value = _mangaTasks.value + (taskKey to initialTask)
        ZenkaiDownloadService.start(context)

        ctrl.job = scope.launch {
            if (prevJob != null) {
                withTimeoutOrNull(2000L) { runCatching { prevJob.cancelAndJoin() } }
            }
            try {
                if (ctrl.stopToken.get() || !isActive) throw CancellationException("Cancelled")
                val pages = MangaRepository.getPages(cleanCh)
                if (ctrl.stopToken.get() || !isActive) throw CancellationException("Cancelled")
                if (pages.isEmpty()) {
                    throw IllegalStateException("No pages found for chapter")
                }

                val mangaFolder = File(baseMangaDir, cleanManga).apply { if (!exists()) mkdirs() }
                
                // Cache poster locally for offline display
                val localPoster = downloadImageToDisk(mangaPoster, File(mangaFolder, "poster.jpg")) ?: mangaPoster.orEmpty()

                // Save meta.json for manga
                val metaFile = File(mangaFolder, "meta.json")
                val metaObj = JSONObject().apply {
                    put("title", mangaTitle)
                    put("poster", localPoster)
                    put("lastDownloadedAt", System.currentTimeMillis())
                }
                metaFile.writeText(metaObj.toString())

                val chFolder = File(mangaFolder, cleanCh).apply { if (!exists()) mkdirs() }

                var downloadedCount = 0
                for ((index, pageUrl) in pages.withIndex()) {
                    if (ctrl.stopToken.get() || !isActive) throw CancellationException("Cancelled")
                    val pageFile = File(chFolder, "page_$index.jpg")
                    if (!pageFile.exists() || pageFile.length() == 0L) {
                        downloadFileWithRetry(pageUrl, pageFile)
                    }
                    downloadedCount++
                    if (!ctrl.stopToken.get()) {
                        val progress = downloadedCount.toFloat() / pages.size
                        _mangaTasks.value = _mangaTasks.value + (taskKey to initialTask.copy(
                            totalPages = pages.size,
                            downloadedPages = downloadedCount,
                            progress = progress
                        ))
                    }
                }

                // Save chapter meta.json
                val chMeta = File(chFolder, "meta.json")
                val chMetaObj = JSONObject().apply {
                    put("chapterNumber", chapter.number)
                    put("chapterTitle", chapter.title.orEmpty())
                    put("pageCount", pages.size)
                    put("downloadedAt", System.currentTimeMillis())
                }
                chMeta.writeText(chMetaObj.toString())

                taskControls.remove(ctrlKey, ctrl)
                _mangaTasks.value = _mangaTasks.value + (taskKey to initialTask.copy(
                    totalPages = pages.size,
                    downloadedPages = pages.size,
                    status = DownloadStatus.COMPLETED,
                    progress = 1.0f
                ))
                refreshDownloadedLists()
            } catch (ce: CancellationException) {
                if (ctrl.isHardCancel.get()) {
                    taskControls.remove(ctrlKey, ctrl)
                    _mangaTasks.value = _mangaTasks.value - taskKey
                    cleanupIncompleteMangaChapter(cleanManga, cleanCh)
                }
            } catch (e: Exception) {
                if (ctrl.stopToken.get() || ctrl.isHardCancel.get()) {
                    if (ctrl.isHardCancel.get()) {
                        taskControls.remove(ctrlKey, ctrl)
                        _mangaTasks.value = _mangaTasks.value - taskKey
                        cleanupIncompleteMangaChapter(cleanManga, cleanCh)
                    }
                    return@launch
                }
                taskControls.remove(ctrlKey, ctrl)
                Log.e("DownloadManager", "Error downloading manga chapter $taskKey: ${e.message}")
                _mangaTasks.value = _mangaTasks.value + (taskKey to initialTask.copy(
                    status = DownloadStatus.FAILED,
                    error = e.message
                ))
            }
        }
    }

    @JvmName("downloadMangaChaptersModels")
    fun downloadMangaChapters(
        mangaId: String,
        mangaTitle: String,
        mangaPoster: String?,
        chapters: List<MangaChapter>
    ) {
        chapters.forEach { ch ->
            downloadMangaChapter(mangaId, mangaTitle, mangaPoster, ch)
        }
    }

    fun downloadMangaChapter(
        mangaId: String,
        mangaTitle: String,
        mangaPoster: String?,
        chapterId: String,
        chapterTitle: String
    ) {
        val numMatch = Regex("\\b(?:Chapter|Ch\\.?|Episode|Ep\\.?)\\s*([\\d.]+)").find(chapterTitle)
            ?: Regex("\\b(\\d+(?:\\.\\d+)?)\\b").find(chapterTitle)
        val chNumber = numMatch?.groupValues?.get(1) ?: chapterTitle.removePrefix("Chapter ").trim().ifBlank { "1" }
        downloadMangaChapter(
            mangaId = mangaId,
            mangaTitle = mangaTitle,
            mangaPoster = mangaPoster,
            chapter = MangaChapter(chapterId = MangaRepository.cleanChapterId(chapterId), number = chNumber, title = chapterTitle)
        )
    }

    @JvmName("downloadMangaChaptersPairs")
    fun downloadMangaChapters(
        mangaId: String,
        mangaTitle: String,
        mangaPoster: String?,
        chapters: List<Pair<String, String>>
    ) {
        chapters.forEach { (chId, chTitle) ->
            downloadMangaChapter(mangaId, mangaTitle, mangaPoster, chId, chTitle)
        }
    }

    private suspend fun downloadFileWithRetry(url: String, dest: File) = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        val maxAttempts = 3
        
        for (attempt in 1..maxAttempts) {
            try {
                val low = url.lowercase()
                val referer = when {
                    low.contains("mfcdn") || low.contains("mangafire") -> "https://mangafire.to/"
                    low.contains("asura") -> "https://asuracomic.net/"
                    low.contains("comick") || low.contains("meo") -> "https://comick.art/"
                    low.contains("mangadex") -> "https://mangadex.org/"
                    low.contains("demonic") || low.contains("readermc") -> "https://demonicscans.org/"
                    else -> "https://weebcentral.com/"
                }
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                    .header("Referer", referer)
                    .build()

                client.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code} downloading image")
                    val body = response.body ?: throw IllegalStateException("Empty image body")
                    
                    val tmpDest = File(dest.absolutePath + ".tmp")
                    FileOutputStream(tmpDest).use { fos ->
                        body.byteStream().copyTo(fos)
                    }
                    if (tmpDest.length() > 0) {
                        tmpDest.renameTo(dest)
                        return@withContext
                    } else {
                        tmpDest.delete()
                        throw IllegalStateException("Downloaded file is empty")
                    }
                }
            } catch (e: Exception) {
                lastError = e
                if (attempt < maxAttempts) kotlinx.coroutines.delay(1000L * attempt)
            }
        }
        throw lastError ?: IllegalStateException("Failed to download image after retries")
    }

    fun deleteDownloadedMangaChapter(mangaId: String, chapterId: String) {
        scope.launch {
            val chDir = File(baseMangaDir, "$mangaId/$chapterId")
            if (chDir.exists()) chDir.deleteRecursively()
            refreshDownloadedLists()
        }
    }

    fun deleteDownloadedManga(mangaId: String) {
        deleteDownloadedMangaWithProgress(mangaId)
    }

    private fun loadDownloadedMangaFromDisk(): List<DownloadedManga> {
        val list = mutableListOf<DownloadedManga>()
        val dirs = baseMangaDir.listFiles() ?: return emptyList()
        for (dir in dirs) {
            if (dir.isDirectory) {
                val mangaId = dir.name
                val metaFile = File(dir, "meta.json")
                var title = mangaId.replace("-", " ").capitalizeWords()
                var poster: String? = null
                var lastDownloaded = dir.lastModified()

                val localPosterFile = File(dir, "poster.jpg")
                if (localPosterFile.exists() && localPosterFile.length() > 0) {
                    poster = localPosterFile.absolutePath
                }
                if (metaFile.exists()) {
                    try {
                        val mJson = JSONObject(metaFile.readText())
                        title = mJson.optString("title", title)
                        if (poster == null) poster = mJson.optString("poster").takeIf { it.isNotBlank() }
                        lastDownloaded = mJson.optLong("lastDownloadedAt", lastDownloaded)
                    } catch (_: Exception) {}
                }

                val chapters = dir.listFiles { f -> f.isDirectory && File(f, "meta.json").exists() } ?: emptyArray()
                val totalSize = dir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()

                if (chapters.isNotEmpty()) {
                    list.add(
                        DownloadedManga(
                            mangaId = mangaId,
                            title = title,
                            poster = poster,
                            chaptersCount = chapters.size,
                            totalSizeBytes = totalSize,
                            lastDownloadedAt = lastDownloaded
                        )
                    )
                }
            }
        }
        return list.sortedByDescending { it.lastDownloadedAt }
    }

    fun getDownloadedChaptersForManga(mangaId: String): List<DownloadedMangaChapter> {
        val cleanManga = MangaRepository.cleanWeebId(mangaId)
        val dir = listOf(
            File(baseMangaDir, mangaId),
            File(baseMangaDir, cleanManga),
            File(baseMangaDir, "wc_$cleanManga")
        ).firstOrNull { it.exists() && it.isDirectory } ?: baseMangaDir.listFiles()?.firstOrNull {
            it.isDirectory && (it.name == mangaId || MangaRepository.cleanWeebId(it.name) == cleanManga)
        } ?: return emptyList()

        val chDirs = dir.listFiles { f -> f.isDirectory && (File(f, "meta.json").exists() || f.listFiles { _, name -> name.startsWith("page_") }?.isNotEmpty() == true) } ?: return emptyList()
        return chDirs.mapNotNull { chDir ->
            try {
                val mFile = File(chDir, "meta.json")
                val json = if (mFile.exists()) JSONObject(mFile.readText()) else JSONObject()
                val chNum = json.optString("chapterNumber", chDir.name.removePrefix("wc_chapter_").removePrefix("wc_"))
                val chTitle = json.optString("chapterTitle").takeIf { it.isNotBlank() }
                val pageCount = json.optInt("pageCount", chDir.listFiles { _, n -> n.startsWith("page_") }?.size ?: 0)
                val size = chDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
                DownloadedMangaChapter(
                    mangaId = mangaId,
                    chapterId = chDir.name,
                    chapterNumber = chNum,
                    chapterTitle = chTitle,
                    pageCount = pageCount,
                    downloadedAt = chDir.lastModified(),
                    sizeBytes = size
                )
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.chapterNumber.toFloatOrNull() ?: 0f }
    }

    private fun String.capitalizeWords(): String {
        return split(" ").joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }

    // ========================================================================
    // 4. MOVIE & TV SERIES DOWNLOADS
    // ========================================================================

    private fun extractPlayableVideoFromZip(
        zipFile: File,
        targetFolder: File,
        isTvType: Boolean,
        season: Int,
        episode: Int
    ): File? {
        return runCatching {
            val videoExts = setOf("mp4", "mkv", "webm", "ts")
            val entries = mutableListOf<Pair<String, Long>>()
            java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (!e.isDirectory) {
                        val ext = e.name.substringAfterLast('.', "").lowercase()
                        if (ext in videoExts) entries += e.name to e.size
                    }
                    e = zis.nextEntry
                }
            }
            if (entries.isEmpty()) return null
            val epRegex = Regex("""(?i)(?:S0*${season}\s*E0*${episode}|(?:Episode|Ep|E)[-_\s.:]*0*${episode})\b""")
            val chosenName = if (isTvType) {
                entries.firstOrNull { epRegex.containsMatchIn(it.first) }?.first
                    ?: entries.maxByOrNull { it.second }?.first
            } else {
                entries.maxByOrNull { it.second }?.first
            } ?: return null
            val chosenExt = chosenName.substringAfterLast('.', "mp4").lowercase().let { if (it in videoExts) it else "mp4" }
            val outFile = File(targetFolder, "video.$chosenExt")
            java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (!e.isDirectory && e.name == chosenName) {
                        outFile.outputStream().buffered().use { out ->
                            zis.copyTo(out, 65536)
                        }
                        break
                    }
                    e = zis.nextEntry
                }
            }
            if (outFile.exists() && outFile.length() > 1024L) {
                runCatching { zipFile.delete() }
                outFile
            } else null
        }.getOrNull()
    }

    private fun findLocalMovieVideoFile(dir: File): File? =
        File(dir, "video.mp4").takeIf { it.exists() && it.length() > 1024 }
            ?: File(dir, "video.mkv").takeIf { it.exists() && it.length() > 1024 }
            ?: File(dir, "video.webm").takeIf { it.exists() && it.length() > 1024 }
            ?: File(dir, "playlist.m3u8").takeIf { it.exists() && it.length() > 0 }
            ?: File(dir, "video.ts").takeIf { it.exists() && it.length() > 1024 }

    private fun resolveOfflineMovieMedia(dir: File): Pair<File?, Pair<String, Long>>? {
        val local = findLocalMovieVideoFile(dir)
        if (local != null) {
            val totalSize = try {
                dir.walkTopDown()
                    .filter { it.isFile && it.name != "meta.json" && !it.name.endsWith(".tmp", ignoreCase = true) && !it.name.endsWith(".part", ignoreCase = true) }
                    .sumOf { it.length() }
            } catch (_: Exception) { local.length() }
            return local to (local.absolutePath to totalSize.coerceAtLeast(local.length()))
        }
        val metaFile = File(dir, "meta.json")
        if (metaFile.exists()) {
            try {
                val j = JSONObject(metaFile.readText())
                val extUri = j.optString("externalUri").ifBlank { j.optString("filePath") }
                if (extUri.startsWith("content://", ignoreCase = true) && DownloadExporter.isUriAccessible(context, extUri)) {
                    val sz = j.optLong("fileSize", 0L)
                    val resolvedSz = if (sz > 4096L) {
                        sz
                    } else {
                        val docLen = runCatching {
                            androidx.documentfile.provider.DocumentFile.fromSingleUri(context, Uri.parse(extUri))?.length() ?: 0L
                        }.getOrDefault(0L)
                        if (docLen > 0L) docLen else sz.coerceAtLeast(1025L)
                    }
                    return null to (extUri to resolvedSz)
                }
            } catch (_: Exception) {}
        }
        return null
    }

    private fun cleanupInternalMovieMedia(targetFolder: File) {
        runCatching {
            findLocalMovieVideoFile(targetFolder)?.delete()
            targetFolder.listFiles { f ->
                f.isFile && (f.name.endsWith(".m3u8", ignoreCase = true) ||
                    f.name.endsWith(".tmp", ignoreCase = true) ||
                    f.name.endsWith(".tmp.meta.json", ignoreCase = true) ||
                    f.name.endsWith(".tmp.chunks.json", ignoreCase = true) ||
                    f.name.endsWith(".part", ignoreCase = true))
            }?.forEach { it.delete() }
            val segs = File(targetFolder, "segments")
            if (segs.exists()) segs.deleteRecursively()
        }
    }

    private fun exportExistingMovieEpisode(
        movieId: Int,
        season: Int,
        episode: Int,
        title: String,
        year: String?,
        type: String,
        tree: Uri?
    ) {
        scope.launch {
            try {
                val movieFolder = File(baseMovieDir, movieId.toString())
                val targetFolder = listOf(
                    File(movieFolder, "s${season}_e$episode"),
                    File(movieFolder, "item"),
                    movieFolder
                ).firstOrNull { findLocalMovieVideoFile(it) != null } ?: return@launch
                val localFile = findLocalMovieVideoFile(targetFolder) ?: return@launch
                val ep = getDownloadedMovieEpisode(movieId, season, episode)
                val subFiles = ep?.subtitles.orEmpty().mapNotNull { st -> File(st.url).takeIf { it.exists() } }
                val baseName = if (type.equals("tv", ignoreCase = true)) {
                    "$title - S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
                } else {
                    val yr = year?.take(4)?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    "$title$yr"
                }
                val exported = DownloadExporter.export(context, localFile, baseName, tree, subFiles)
                if (!exported.contentUri.isNullOrBlank() && DownloadExporter.isUriAccessible(context, exported.contentUri)) {
                    val itemMeta = File(targetFolder, "meta.json")
                    val j = if (itemMeta.exists()) runCatching { JSONObject(itemMeta.readText()) }.getOrDefault(JSONObject()) else JSONObject()
                    j.put("externalUri", exported.contentUri)
                    j.put("exportPath", exported.displayPath)
                    j.put("filePath", exported.contentUri)
                    if (exported.sizeBytes > 0L) j.put("fileSize", exported.sizeBytes)
                    itemMeta.writeText(j.toString(2), Charsets.UTF_8)
                    cleanupInternalMovieMedia(targetFolder)
                    refreshDownloadedLists()
                }
                DownloadExporter.toast(context, "Saved to ${exported.displayPath}")
            } catch (e: Exception) {
                Log.e("DownloadManager", "Movie export failed: ${e.message}", e)
                DownloadExporter.toast(context, "Saving outside app failed: ${e.message}")
            }
        }
    }

    private fun isTvMovieType(type: String?): Boolean =
        type.equals("tv", ignoreCase = true) ||
            type.equals("series", ignoreCase = true) ||
            type.equals("anime", ignoreCase = true)

    fun isMovieEpisodeDownloaded(movieId: Int, season: Int = 1, episode: Int = 1): Boolean {
        val movieFolder = File(baseMovieDir, movieId.toString())
        if (!movieFolder.exists()) return false
        val candidateDirs = listOf(
            File(movieFolder, "s${season}_e$episode"),
            File(movieFolder, "item"),
            movieFolder
        )
        for (dir in candidateDirs) {
            if (!dir.exists()) continue
            if (resolveOfflineMovieMedia(dir) != null) return true
        }
        return false
    }

    fun getDownloadedMovieEpisode(movieId: Int, season: Int = 1, episode: Int = 1): DownloadedMovieEpisode? {
        val movieFolder = File(baseMovieDir, movieId.toString())
        if (!movieFolder.exists()) return null

        val candidateDirs = listOf(
            File(movieFolder, "s${season}_e$episode"),
            File(movieFolder, "item"),
            movieFolder
        )

        for (dir in candidateDirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            val resolved = resolveOfflineMovieMedia(dir) ?: continue
            val localFile = resolved.first
            val (mediaPath, mediaSize) = resolved.second

            val metaFile = File(dir, "meta.json").takeIf { it.exists() } ?: File(movieFolder, "meta.json")
            var title = "Movie #$movieId"
            var poster: String? = File(movieFolder, "poster.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var backdrop: String? = File(movieFolder, "backdrop.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var epStill: String? = File(dir, "thumbnail.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var epOverview: String? = null
            var epRuntime: Int? = null
            var overview: String? = null
            var epTitle: String? = null
            var quality = "Auto HD"
            var audioLabel: String? = null
            var metaJson: JSONObject? = null
            var downloadedAt = localFile?.lastModified() ?: metaFile.lastModified()

            if (metaFile.exists()) {
                try {
                    val j = JSONObject(metaFile.readText())
                    metaJson = j
                    title = j.optString("movieTitle", j.optString("title", title))
                    if (poster == null) {
                        poster = normalizeTmdbImageUrl(j.optString("poster"), isBackdrop = false)
                    }
                    if (backdrop == null) {
                        backdrop = normalizeTmdbImageUrl(j.optString("backdrop"), isBackdrop = true)
                    }
                    if (epStill == null) {
                        epStill = j.optString("episodeStill").takeIf { it.isNotBlank() }?.let { raw ->
                            normalizeTmdbImageUrl(raw, isBackdrop = false) ?: raw
                        }
                    }
                    epOverview = j.optString("episodeOverview").takeIf { it.isNotBlank() }
                    epRuntime = j.optInt("runtime", 0).takeIf { it > 0 }
                    overview = j.optString("overview").takeIf { it.isNotBlank() }
                    epTitle = j.optString("title").takeIf { it.isNotBlank() }
                    quality = j.optString("quality", quality)
                    audioLabel = j.optString("audio").takeIf { it.isNotBlank() }
                    downloadedAt = j.optLong("downloadedAt", downloadedAt)
                } catch (_: Exception) {}
            }

            val parsedSubtitles = parseOfflineSubtitles(metaJson, dir)

            return DownloadedMovieEpisode(
                movieId = movieId,
                season = season,
                episode = episode,
                episodeTitle = epTitle ?: "Episode $episode",
                movieTitle = title,
                poster = poster,
                backdrop = backdrop,
                episodeStill = epStill ?: backdrop ?: poster,
                episodeOverview = epOverview ?: overview,
                runtime = epRuntime,
                overview = overview,
                filePath = mediaPath,
                localUri = mediaPath,
                sizeBytes = mediaSize,
                downloadedAt = downloadedAt,
                quality = quality,
                subtitles = parsedSubtitles,
                audio = audioLabel
            )
        }
        return null
    }

    fun getDownloadedEpisodesForMovie(movieId: Int): List<DownloadedMovieEpisode> {
        val list = mutableListOf<DownloadedMovieEpisode>()
        val movieFolder = File(baseMovieDir, movieId.toString())
        if (!movieFolder.exists() || !movieFolder.isDirectory) return list

        val subDirs = movieFolder.listFiles { f -> f.isDirectory } ?: return list
        val epPattern = Regex("""^s(\d+)_e(\d+)$""")

        for (dir in subDirs) {
            if (dir.name == "item") continue
            val resolved = resolveOfflineMovieMedia(dir) ?: continue
            val localFile = resolved.first
            val (mediaPath, mediaSize) = resolved.second

            val match = epPattern.matchEntire(dir.name)
            val sNum = match?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val eNum = match?.groupValues?.get(2)?.toIntOrNull() ?: 1

            val metaFile = File(dir, "meta.json").takeIf { it.exists() } ?: File(movieFolder, "meta.json")
            var epTitle = "Season $sNum Episode $eNum"
            var movieTitle = "Title"
            var poster: String? = File(movieFolder, "poster.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var backdrop: String? = File(movieFolder, "backdrop.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var epStill: String? = File(dir, "thumbnail.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var epOverview: String? = null
            var epRuntime: Int? = null
            var overview: String? = null
            var quality = "Auto HD"
            var audioLabel: String? = null
            var metaJson: JSONObject? = null
            var downloadedAt = localFile?.lastModified() ?: metaFile.lastModified()

            if (metaFile.exists()) {
                try {
                    val j = JSONObject(metaFile.readText())
                    metaJson = j
                    epTitle = j.optString("title", epTitle)
                    movieTitle = j.optString("movieTitle", movieTitle)
                    if (poster == null) {
                        poster = normalizeTmdbImageUrl(j.optString("poster"), isBackdrop = false)
                    }
                    if (backdrop == null) {
                        backdrop = normalizeTmdbImageUrl(j.optString("backdrop"), isBackdrop = true)
                    }
                    if (epStill == null) {
                        epStill = j.optString("episodeStill").takeIf { it.isNotBlank() }?.let { raw ->
                            normalizeTmdbImageUrl(raw, isBackdrop = false) ?: raw
                        }
                    }
                    epOverview = j.optString("episodeOverview").takeIf { it.isNotBlank() }
                    epRuntime = j.optInt("runtime", 0).takeIf { it > 0 }
                    overview = j.optString("overview").takeIf { it.isNotBlank() }
                    quality = j.optString("quality", quality)
                    audioLabel = j.optString("audio").takeIf { it.isNotBlank() }
                    downloadedAt = j.optLong("downloadedAt", downloadedAt)
                } catch (_: Exception) {}
            }

            val parsedSubtitles = parseOfflineSubtitles(metaJson, dir)

            list.add(
                DownloadedMovieEpisode(
                    movieId = movieId,
                    season = sNum,
                    episode = eNum,
                    episodeTitle = epTitle,
                    movieTitle = movieTitle,
                    poster = poster,
                    backdrop = backdrop,
                    episodeStill = epStill ?: backdrop ?: poster,
                    episodeOverview = epOverview ?: overview,
                    runtime = epRuntime,
                    overview = overview,
                    filePath = mediaPath,
                    localUri = mediaPath,
                    sizeBytes = mediaSize,
                    downloadedAt = downloadedAt,
                    quality = quality,
                    subtitles = parsedSubtitles,
                    audio = audioLabel
                )
            )
        }

        // If single movie in "item" folder
        val itemDir = File(movieFolder, "item")
        if (itemDir.exists() && list.isEmpty() && resolveOfflineMovieMedia(itemDir) != null) {
            val ep = getDownloadedMovieEpisode(movieId, 1, 1)
            if (ep != null) list.add(ep)
        }

        return list.sortedWith(compareBy({ it.season }, { it.episode }))
    }

    fun getOfflineMovieDetails(movieId: Int): com.nyyrox.aniverse.data.movie.MovieDetails? {
        val movieFolder = File(baseMovieDir, movieId.toString())
        if (!movieFolder.exists() || !movieFolder.isDirectory) return null
        val downloadedEps = getDownloadedEpisodesForMovie(movieId)
        val metaFile = File(movieFolder, "meta.json")
        if (!metaFile.exists() && downloadedEps.isEmpty()) return null

        val mJson = runCatching {
            if (metaFile.exists()) JSONObject(metaFile.readText()) else null
        }.getOrNull()

        val firstEp = downloadedEps.firstOrNull()
        val title = mJson?.optString("title")?.takeIf { it.isNotBlank() }
            ?: firstEp?.movieTitle?.takeIf { it.isNotBlank() }
            ?: "Movie #$movieId"
        val rawType = mJson?.optString("type")?.takeIf { it.isNotBlank() }
            ?: if (downloadedEps.size > 1 || downloadedEps.any { it.season > 1 || it.episode > 1 }) "tv" else "movie"
        val resolvedType = if (isTvMovieType(rawType)) "tv" else rawType
        val localPoster = File(movieFolder, "poster.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            ?: mJson?.optString("poster")?.takeIf { it.isNotBlank() }
            ?: firstEp?.poster
        val localBackdrop = File(movieFolder, "backdrop.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            ?: mJson?.optString("backdrop")?.takeIf { it.isNotBlank() }
            ?: firstEp?.backdrop
        val overview = mJson?.optString("overview")?.takeIf { it.isNotBlank() }
            ?: firstEp?.overview
            ?: ""
        val year = mJson?.optString("year")?.takeIf { it.isNotBlank() }
        val rating = mJson?.optDouble("rating", Double.NaN)?.takeIf { !it.isNaN() && it > 0.0 }
        val runtime = mJson?.optInt("runtime", 0)?.takeIf { it > 0 } ?: firstEp?.runtime
        val status = mJson?.optString("status")?.takeIf { it.isNotBlank() } ?: "Offline"
        val genres = buildList {
            val gArr = mJson?.optJSONArray("genres")
            if (gArr != null) {
                for (i in 0 until gArr.length()) {
                    val gName = gArr.optString(i).trim()
                    if (gName.isNotBlank()) {
                        add(com.nyyrox.aniverse.data.movie.MovieGenre(id = i + 1, name = gName))
                    }
                }
            }
        }
        val savedSeasons = buildList {
            val sArr = mJson?.optJSONArray("seasons")
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val so = sArr.optJSONObject(i) ?: continue
                    val sn = so.optInt("seasonNumber", 0)
                    val epCnt = so.optInt("episodeCount", 0)
                    val sName = so.optString("name").ifBlank { "Season $sn" }
                    if (sn > 0 && epCnt > 0) {
                        add(com.nyyrox.aniverse.data.movie.MovieSeason(seasonNumber = sn, name = sName, episodeCount = epCnt))
                    }
                }
            }
        }
        val finalSeasons = if (savedSeasons.isNotEmpty()) {
            savedSeasons.sortedBy { it.seasonNumber }
        } else if (resolvedType == "tv" && downloadedEps.isNotEmpty()) {
            downloadedEps.groupBy { it.season }.toSortedMap().map { (sn, eps) ->
                com.nyyrox.aniverse.data.movie.MovieSeason(
                    seasonNumber = sn,
                    name = "Season $sn",
                    episodeCount = maxOf(eps.size, eps.maxOfOrNull { it.episode } ?: eps.size)
                )
            }
        } else emptyList()

        return com.nyyrox.aniverse.data.movie.MovieDetails(
            id = movieId,
            type = resolvedType,
            title = title,
            poster = localPoster,
            backdrop = localBackdrop,
            year = year,
            rating = rating,
            overview = overview,
            tagline = null,
            runtime = runtime,
            status = status,
            genres = genres,
            seasons = finalSeasons
        )
    }

    fun getOfflineSeasonEpisodes(movieId: Int, season: Int): List<com.nyyrox.aniverse.data.movie.MovieEpisode> {
        return getDownloadedEpisodesForMovie(movieId)
            .filter { it.season == season }
            .sortedBy { it.episode }
            .map { ep ->
                com.nyyrox.aniverse.data.movie.MovieEpisode(
                    episodeNumber = ep.episode,
                    name = ep.episodeTitle?.takeIf { it.isNotBlank() } ?: "Episode ${ep.episode}",
                    overview = ep.episodeOverview ?: ep.overview ?: "",
                    still = ep.episodeStill ?: ep.backdrop ?: ep.poster,
                    runtime = ep.runtime,
                    airDate = null
                )
            }
    }

    private fun deleteExternalUrisInDir(dir: File) {
        runCatching {
            val meta = File(dir, "meta.json")
            if (meta.exists()) {
                val ext = JSONObject(meta.readText()).optString("externalUri")
                if (ext.isNotBlank()) DownloadExporter.deleteUri(context, ext)
            }
        }
    }

    fun deleteDownloadedMovie(movieId: Int) {
        scope.launch {
            cancelTask(DownloadType.MOVIE, movieId.toString(), "movie")
            val movieFolder = File(baseMovieDir, movieId.toString())
            if (movieFolder.exists()) {
                deleteExternalUrisInDir(movieFolder)
                movieFolder.listFiles { f -> f.isDirectory }?.forEach { deleteExternalUrisInDir(it) }
                movieFolder.deleteRecursively()
            }
            refreshDownloadedLists()
        }
    }

    fun deleteDownloadedMovieEpisode(movieId: Int, season: Int, episode: Int) {
        scope.launch {
            val taskKey = "$movieId:s${season}_e$episode"
            cancelTask(DownloadType.MOVIE, movieId.toString(), "s${season}_e$episode")
            val epFolder = File(baseMovieDir, "$movieId/s${season}_e$episode")
            if (epFolder.exists()) {
                deleteExternalUrisInDir(epFolder)
                epFolder.deleteRecursively()
            }
            val movieFolder = File(baseMovieDir, movieId.toString())
            if (season == 1 && episode == 1) {
                val itemDir = File(movieFolder, "item")
                if (itemDir.exists()) {
                    deleteExternalUrisInDir(itemDir)
                    itemDir.deleteRecursively()
                }
            }

            // If movie folder is now empty or has no video subfolders, clean it up
            val remaining = getDownloadedEpisodesForMovie(movieId)
            if (remaining.isEmpty()) {
                movieFolder.deleteRecursively()
            }
            refreshDownloadedLists()
        }
    }

    private fun loadDownloadedMoviesFromDisk(): List<DownloadedMovie> {
        val list = mutableListOf<DownloadedMovie>()
        val dirs = baseMovieDir.listFiles { f -> f.isDirectory } ?: return list

        for (dir in dirs) {
            val mId = dir.name.toIntOrNull() ?: continue
            val metaFile = File(dir, "meta.json")
            var title = "Movie #$mId"
            var poster: String? = File(dir, "poster.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var backdrop: String? = File(dir, "backdrop.jpg").takeIf { it.exists() && it.length() > 500L }?.absolutePath
            var overview: String? = null
            var year: String? = null
            var type = "movie"
            var lastDownloaded = dir.lastModified()

            if (metaFile.exists()) {
                try {
                    val j = JSONObject(metaFile.readText())
                    title = j.optString("title", title)
                    if (poster == null) {
                        poster = normalizeTmdbImageUrl(j.optString("poster"), isBackdrop = false)
                    }
                    if (backdrop == null) {
                        backdrop = normalizeTmdbImageUrl(j.optString("backdrop"), isBackdrop = true)
                    }
                    overview = j.optString("overview").takeIf { it.isNotBlank() }
                    year = j.optString("year").takeIf { it.isNotBlank() }
                    type = j.optString("type", type)
                } catch (_: Exception) {}
            }

            // Calculate size and count
            var totalBytes = 0L
            var epCount = 0

            val subDirs = dir.listFiles { f -> f.isDirectory } ?: emptyArray()
            for (sub in subDirs) {
                val subMeta = File(sub, "meta.json")
                if (subMeta.exists()) {
                    try {
                        val sj = JSONObject(subMeta.readText())
                        if (poster == null) {
                            poster = normalizeTmdbImageUrl(sj.optString("poster"), isBackdrop = false)
                        }
                        if (backdrop == null) {
                            backdrop = normalizeTmdbImageUrl(sj.optString("backdrop"), isBackdrop = true)
                        }
                        if (title == "Movie #$mId") {
                            title = sj.optString("movieTitle", sj.optString("title", title))
                        }
                        if (type == "movie" && sj.has("type")) {
                            type = sj.optString("type", type)
                        }
                    } catch (_: Exception) {}
                }

                val resolved = resolveOfflineMovieMedia(sub)
                if (resolved != null) {
                    epCount++
                    totalBytes += resolved.second.second
                    val ts = resolved.first?.lastModified() ?: subMeta.lastModified().takeIf { it > 0L } ?: lastDownloaded
                    lastDownloaded = maxOf(lastDownloaded, ts)
                }
            }

            // Also check direct item in dir
            if (epCount == 0) {
                val directResolved = resolveOfflineMovieMedia(dir)
                if (directResolved != null) {
                    epCount = 1
                    totalBytes += directResolved.second.second
                    lastDownloaded = maxOf(lastDownloaded, directResolved.first?.lastModified() ?: lastDownloaded)
                }
            }

            // Self-healing: if poster.jpg is missing or small, but poster is a remote URL, download it asynchronously!
            val localPosterFile = File(dir, "poster.jpg")
            if ((!localPosterFile.exists() || localPosterFile.length() < 500L) && poster != null && poster.startsWith("http")) {
                val pUrl = poster
                scope.launch(Dispatchers.IO) {
                    val downloaded = downloadImageToDisk(pUrl, localPosterFile)
                    if (downloaded != null) {
                        try {
                            val currJson = if (metaFile.exists()) JSONObject(metaFile.readText()) else JSONObject()
                            currJson.put("poster", downloaded)
                            metaFile.writeText(currJson.toString(2), Charsets.UTF_8)
                        } catch (_: Exception) {}
                    }
                }
            }

            if (epCount > 0) {
                list.add(
                    DownloadedMovie(
                        movieId = mId,
                        title = title,
                        poster = poster,
                        backdrop = backdrop,
                        overview = overview,
                        year = year,
                        type = type,
                        episodesCount = epCount,
                        totalSizeBytes = totalBytes,
                        lastDownloadedAt = lastDownloaded
                    )
                )
            }
        }
        return list.sortedByDescending { it.lastDownloadedAt }
    }

    private fun isValidDownloadUrl(u: String?): Boolean {
        if (u.isNullOrBlank()) return false
        val low = u.lowercase()
        if (low.contains("fzmovies") || low.contains("ailok.pe") || low.contains(".cms") || low.contains("fake")) return false
        return low.startsWith("http://") || low.startsWith("https://")
    }

    private suspend fun resolvePinnedMovieStreams(
        id: Int,
        title: String,
        year: String?,
        type: String,
        season: Int,
        episode: Int,
        apiDubId: String?,
        imdbId: String?,
        serverId: String,
        pinnedCandidate: com.nyyrox.aniverse.data.movie.MovieManualCandidate?,
        pinnedExtensionToken: String?,
        pinnedEpisodeDataUrl: String?
    ): com.nyyrox.aniverse.data.movie.MovieStreamResult {
        if (pinnedCandidate != null && serverId.equals(pinnedCandidate.sourceServerId, ignoreCase = true)) {
            return com.nyyrox.aniverse.data.movie.MovieRepository.resolveManualCandidate(
                candidate = pinnedCandidate,
                fallbackTmdbId = id,
                fallbackType = type,
                season = season,
                episode = episode,
                dubId = apiDubId,
                fallbackImdbId = imdbId,
                serverId = serverId
            )
        }
        val extReq = pinnedExtensionToken?.let {
            com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(it)
        }?.takeIf { it.item.serverId.equals(serverId, ignoreCase = true) }
        if (extReq != null) {
            val effectiveReq = if (!pinnedEpisodeDataUrl.isNullOrBlank()) {
                extReq.copy(episodeDataUrl = pinnedEpisodeDataUrl)
            } else extReq
            return com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.resolveExtensionPlayback(
                req = effectiveReq,
                season = season,
                episode = episode,
                dubId = apiDubId,
                fallbackTmdbId = id,
                fallbackImdbId = imdbId
            )
        }
        return com.nyyrox.aniverse.data.movie.MovieRepository.fetchMovieStream(
            id = id,
            type = type,
            season = season,
            episode = episode,
            title = title,
            year = year,
            dubId = apiDubId,
            imdbId = imdbId,
            serverId = serverId
        )
    }

    fun downloadMovie(
        id: Int,
        title: String,
        poster: String? = null,
        backdrop: String? = null,
        overview: String? = null,
        year: String? = null,
        type: String = "movie",
        season: Int = 1,
        episode: Int = 1,
        episodeTitle: String? = null,
        quality: String = "Auto HD",
        dubId: String? = null,
        selectedSubtitleLanguages: Set<String>? = null,
        serverId: String = "moviebox",
        imdbId: String? = null,
        exportTo: Uri? = null,
        selectionHint: DownloadStreamSelectionHint? = null,
        episodeStill: String? = null,
        episodeOverview: String? = null,
        runtime: Int? = null,
        seasons: List<com.nyyrox.aniverse.data.movie.MovieSeason> = emptyList(),
        genres: List<String> = emptyList(),
        rating: Double? = null,
        status: String? = null
    ) {
        val isTvType = isTvMovieType(type)
        val normalizedType = if (isTvType) "tv" else type
        val taskKey = if (isTvType) "$id:s${season}_e$episode" else "$id:movie"
        if (exportTo != null) exportTargets[taskKey] = exportTo
        if (isMovieEpisodeDownloaded(id, season, episode)) {
            val targetTree = exportTargets.remove(taskKey) ?: exportTo ?: DownloadExporter.defaultTree(context)
            val wantsOutside = targetTree != null ||
                DownloadPreferences.getStorageLocation(context) == DownloadStorageLocation.EXTERNAL_PUBLIC
            if (wantsOutside) {
                exportExistingMovieEpisode(id, season, episode, title, year, normalizedType, targetTree)
            }
            return
        }

        val existing = _movieTasks.value[taskKey]
        if (existing != null && (existing.status == DownloadStatus.DOWNLOADING || existing.status == DownloadStatus.QUEUED || existing.status == DownloadStatus.COMPLETED)) {
            return
        }

        val previousPaused = existing?.takeIf { it.status == DownloadStatus.PAUSED }
        val matchesInspectedTarget = selectionHint != null &&
            (!isTvType || (selectionHint.season == season && selectionHint.episode == episode))
        val exactPreferredUrl = (if (matchesInspectedTarget) selectionHint?.streamUrl else null)
            ?.takeIf { it.startsWith("http") }
            ?: previousPaused?.preferredStreamUrl?.takeIf { it.startsWith("http") }
        val exactPreferredHeaders = (if (matchesInspectedTarget) selectionHint?.headers else null)
            ?.takeIf { it.isNotEmpty() }
            ?: previousPaused?.preferredStreamHeaders.orEmpty()
        val expectsMultiAudio = selectionHint?.expectsMultiAudio == true ||
            previousPaused?.expectsMultiAudio == true ||
            dubId?.contains("MULTI", ignoreCase = true) == true ||
            dubId.equals(DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN, ignoreCase = true)
        val preferredFormat = selectionHint?.format ?: previousPaused?.preferredFormat
        val preferredHostTag = selectionHint?.preferredHostTag ?: previousPaused?.preferredHostTag
        val pinnedCandidate = selectionHint?.pinnedCandidate ?: previousPaused?.pinnedCandidate
        val pinnedExtensionToken = selectionHint?.pinnedExtensionToken ?: previousPaused?.pinnedExtensionToken
        val pinnedEpisodeDataUrl = (if (matchesInspectedTarget) selectionHint?.pinnedEpisodeDataUrl else null)
            ?: previousPaused?.pinnedEpisodeDataUrl
        val resolvedServerLabel = com.nyyrox.aniverse.data.movie.MovieRepository.getDownloadDirectServers(id, type)
            .firstOrNull { it.first.equals(serverId, ignoreCase = true) }?.second
            ?: pinnedExtensionToken?.let { com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(it)?.item?.pluginName }
            ?: com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(serverId)?.name
            ?: serverId.replaceFirstChar { it.uppercase() }

        val ctrlKey = controlKey(DownloadType.MOVIE, taskKey)
        val previousCtrl = taskControls[ctrlKey]
        previousCtrl?.stopToken?.set(true)
        val previousJob = previousCtrl?.job
        val ctrl = TaskControl()
        taskControls[ctrlKey] = ctrl
        val cancelToken = ctrl.stopToken

        val initialTask = MovieDownloadTask(
            movieId = id,
            title = title,
            poster = poster,
            backdrop = backdrop,
            type = normalizedType,
            season = season,
            episode = episode,
            episodeTitle = episodeTitle ?: if (isTvType) "S$season E$episode" else title,
            quality = quality,
            dubId = dubId,
            serverId = serverId,
            serverLabel = resolvedServerLabel,
            subtitleLanguages = selectedSubtitleLanguages,
            exportTreeUri = exportTo?.toString(),
            overview = overview,
            year = year,
            imdbId = imdbId,
            status = DownloadStatus.QUEUED,
            speedFormatted = if (previousPaused != null) "Resuming..." else "Queued...",
            progress = previousPaused?.progress ?: 0f,
            downloadedBytes = previousPaused?.downloadedBytes ?: 0L,
            totalBytes = previousPaused?.totalBytes ?: 0L,
            downloadedSegments = previousPaused?.downloadedSegments ?: 0,
            totalSegments = previousPaused?.totalSegments ?: 0,
            preferredStreamUrl = exactPreferredUrl,
            preferredStreamHeaders = exactPreferredHeaders,
            preferredFormat = preferredFormat,
            expectsMultiAudio = expectsMultiAudio,
            preferredHostTag = preferredHostTag,
            pinnedCandidate = pinnedCandidate,
            pinnedExtensionToken = pinnedExtensionToken,
            pinnedEpisodeDataUrl = pinnedEpisodeDataUrl
        )
        _movieTasks.value = _movieTasks.value + (taskKey to initialTask)
        persistQueueState()
        ZenkaiDownloadService.start(context)

        val failHandler = CoroutineExceptionHandler { _, e ->
            if (e is CancellationException || ctrl.isHardCancel.get() || ctrl.stopToken.get()) {
                if (ctrl.isHardCancel.get()) {
                    taskControls.remove(ctrlKey, ctrl)
                    _movieTasks.value = _movieTasks.value - taskKey
                    cleanupIncompleteMovieTarget(id, if (isTvType) "s${season}_e$episode" else "movie")
                }
                return@CoroutineExceptionHandler
            }
            Log.e("DownloadManager", "Movie download failed: ${e.message}", e)
            taskControls.remove(ctrlKey, ctrl)
            val failed = (_movieTasks.value[taskKey] ?: initialTask).copy(
                status = DownloadStatus.FAILED,
                error = "Download failed: ${e.message ?: "Error"}. Tap Retry."
            )
            _movieTasks.value = _movieTasks.value + (taskKey to failed)
            persistQueueState()
        }

        ctrl.job = scope.launch(failHandler) {
            if (previousJob != null) {
                withTimeoutOrNull(3000L) { runCatching { previousJob.cancelAndJoin() } }
            }
            if (cancelToken.get() || !isActive) {
                if (ctrl.isHardCancel.get()) {
                    _movieTasks.value = _movieTasks.value - taskKey
                    cleanupIncompleteMovieTarget(id, if (isTvType) "s${season}_e$episode" else "movie")
                }
                return@launch
            }
            getDownloadSemaphore().withPermit {
                if (cancelToken.get() || !isActive) {
                    if (ctrl.isHardCancel.get()) {
                        _movieTasks.value = _movieTasks.value - taskKey
                        cleanupIncompleteMovieTarget(id, if (isTvType) "s${season}_e$episode" else "movie")
                    }
                    return@withPermit
                }

                val movieFolder = File(baseMovieDir, id.toString())
                val targetFolder = if (isTvType) File(movieFolder, "s${season}_e$episode") else File(movieFolder, "item")
                check(targetFolder.exists() || targetFolder.mkdirs()) { "Can't create download folder" }

                if (!cancelToken.get()) {
                    _movieTasks.value = _movieTasks.value + (taskKey to (_movieTasks.value[taskKey] ?: initialTask).copy(
                        speedFormatted = "Resolving stream from $serverId...",
                        status = DownloadStatus.DOWNLOADING
                    ))
                }

                // Auto-enrich title, seasons (episode counts), genres, rating, episode image, name, overview when missing
                val needDetailsMeta = id > 0 && ((isTvType && seasons.isEmpty()) || genres.isEmpty() || overview.isNullOrBlank() || rating == null || runtime == null)
                val fetchedDetails = if (needDetailsMeta) {
                    runCatching { MovieRepository.getDetails(id, normalizedType) }.getOrNull()
                } else null
                val resolvedTitle = title.takeIf { it.isNotBlank() && !it.startsWith("Movie #") } ?: fetchedDetails?.title ?: title
                val resolvedOverview = overview?.takeIf { it.isNotBlank() } ?: fetchedDetails?.overview.orEmpty()
                val resolvedYear = year?.takeIf { it.isNotBlank() } ?: fetchedDetails?.year.orEmpty()
                val resolvedRuntime = runtime ?: fetchedDetails?.runtime
                val resolvedRating = rating ?: fetchedDetails?.rating
                val resolvedStatus = status?.takeIf { it.isNotBlank() } ?: fetchedDetails?.status
                val resolvedGenres = genres.ifEmpty { fetchedDetails?.genres?.map { it.name }.orEmpty() }
                val resolvedSeasons = seasons.ifEmpty { fetchedDetails?.seasons.orEmpty() }.filter { it.seasonNumber > 0 && it.episodeCount > 0 }

                val rawEpTitleBlank = episodeTitle.isNullOrBlank() ||
                    episodeTitle.matches(Regex("""^S\d+\s*E\d+$""", RegexOption.IGNORE_CASE))
                val needEpisodeMeta = isTvType && id > 0 && (rawEpTitleBlank || episodeStill.isNullOrBlank() || episodeOverview.isNullOrBlank())
                val fetchedEpisodeMeta = if (needEpisodeMeta) {
                    runCatching { MovieRepository.getEpisodes(id, season).firstOrNull { it.episodeNumber == episode } }.getOrNull()
                } else null
                val resolvedEpisodeTitle = when {
                    !rawEpTitleBlank -> episodeTitle!!
                    fetchedEpisodeMeta != null && fetchedEpisodeMeta.name.isNotBlank() -> fetchedEpisodeMeta.name
                    isTvType -> episodeTitle ?: "Episode $episode"
                    else -> resolvedTitle
                }
                val resolvedEpisodeOverview = episodeOverview?.takeIf { it.isNotBlank() }
                    ?: fetchedEpisodeMeta?.overview?.takeIf { it.isNotBlank() }
                    ?: resolvedOverview
                val resolvedEpisodeRuntime = fetchedEpisodeMeta?.runtime ?: resolvedRuntime
                val rawEpisodeStill = episodeStill?.takeIf { it.isNotBlank() }
                    ?: fetchedEpisodeMeta?.stillUrl?.takeIf { it.isNotBlank() }

                // Cache poster/backdrop & episode thumbnail locally with URL normalization
                val normPoster = normalizeTmdbImageUrl(poster ?: fetchedDetails?.posterUrl, isBackdrop = false)
                val normBackdrop = normalizeTmdbImageUrl(backdrop ?: fetchedDetails?.backdropUrl ?: poster ?: fetchedDetails?.posterUrl, isBackdrop = true)
                val normEpisodeStill = normalizeTmdbImageUrl(rawEpisodeStill, isBackdrop = false) ?: normBackdrop ?: normPoster

                val localPoster = downloadImageToDisk(normPoster, File(movieFolder, "poster.jpg")) ?: normPoster
                val localBackdrop = downloadImageToDisk(normBackdrop, File(movieFolder, "backdrop.jpg")) ?: normBackdrop
                val localEpisodeStill = if (normEpisodeStill != null) {
                    downloadImageToDisk(normEpisodeStill, File(targetFolder, "thumbnail.jpg")) ?: localBackdrop ?: normEpisodeStill
                } else localBackdrop ?: localPoster

                val movieMeta = File(movieFolder, "meta.json")
                val mJson = if (movieMeta.exists()) {
                    try { JSONObject(movieMeta.readText()) } catch (_: Exception) { JSONObject() }
                } else JSONObject()
                mJson.put("movieId", id)
                mJson.put("title", resolvedTitle)
                if (localPoster != null) mJson.put("poster", localPoster)
                if (localBackdrop != null) mJson.put("backdrop", localBackdrop)
                mJson.put("overview", resolvedOverview)
                mJson.put("year", resolvedYear)
                mJson.put("type", normalizedType)
                if (resolvedRuntime != null && resolvedRuntime > 0) mJson.put("runtime", resolvedRuntime)
                if (resolvedRating != null && resolvedRating > 0.0) mJson.put("rating", resolvedRating)
                if (!resolvedStatus.isNullOrBlank()) mJson.put("status", resolvedStatus)
                if (resolvedGenres.isNotEmpty()) {
                    mJson.put("genres", org.json.JSONArray().apply { resolvedGenres.forEach { put(it) } })
                }
                if (resolvedSeasons.isNotEmpty()) {
                    mJson.put("seasons", org.json.JSONArray().apply {
                        resolvedSeasons.forEach { s ->
                            put(JSONObject().apply {
                                put("seasonNumber", s.seasonNumber)
                                put("name", s.name)
                                put("episodeCount", s.episodeCount)
                            })
                        }
                    })
                }
                movieMeta.writeText(mJson.toString(2), Charsets.UTF_8)

                if (cancelToken.get() || !isActive) throw CancellationException("Stopped")

                val apiDubId = if (serverId.equals("moviebox", ignoreCase = true)) {
                    DownloadAudioInspector.stripHlsAudioTokenForMovieBox(dubId)
                } else null

                val hasPartialTempOnDisk = targetFolder.listFiles { f ->
                    f.name.endsWith(".tmp") || f.name == "segments"
                }?.isNotEmpty() == true

                var resolvedStreamResult: com.nyyrox.aniverse.data.movie.MovieStreamResult? = null
                fun extractMirrors(res: com.nyyrox.aniverse.data.movie.MovieStreamResult): List<Pair<com.nyyrox.aniverse.data.movie.MovieStream?, String>> {
                    val pool = (res.streams + res.downloadableFiles)
                        .distinctBy { it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl }
                    val validStreams = pool.filter { isValidDownloadUrl(it.downloadUrl) || isValidDownloadUrl(it.streamUrl) }
                    val primaryMatch = matchBestStreamForQuality(
                        streams = validStreams,
                        requestedQuality = quality,
                        expectsMultiAudio = expectsMultiAudio,
                        preferredFormat = preferredFormat,
                        preferredHostTag = preferredHostTag
                    )
                    val reqResNum = primaryMatch?.resolutionNum
                    val candidateStreams = buildList {
                        if (primaryMatch != null) add(primaryMatch)
                        validStreams
                            .filter { it != primaryMatch && (reqResNum == null || it.resolutionNum == reqResNum) }
                            .forEach { if (size < 4) add(it) }
                        validStreams
                            .filter { it !in this }
                            .forEach { if (size < 4) add(it) }
                    }
                    val fallbackUrl = res.downloadUrl?.takeIf { isValidDownloadUrl(it) }
                        ?: res.streamUrl.takeIf { isValidDownloadUrl(it) && !it.startsWith("http://127.0.0.1") }
                    return if (candidateStreams.isNotEmpty()) {
                        candidateStreams.mapNotNull { ms ->
                            val u = ms.downloadUrl?.takeIf { isValidDownloadUrl(it) }
                                ?: ms.streamUrl.takeIf { isValidDownloadUrl(it) && !it.startsWith("http://127.0.0.1") }
                            if (u != null) ms to u else null
                        }
                    } else if (fallbackUrl != null) {
                        listOf(null to fallbackUrl)
                    } else {
                        emptyList()
                    }
                }

                val mirrorTargets = mutableListOf<Pair<com.nyyrox.aniverse.data.movie.MovieStream?, String>>()
                val hasDirectPreferred = exactPreferredUrl != null && isValidDownloadUrl(exactPreferredUrl)
                if (hasDirectPreferred) {
                    // Use the playing/selected stream URL directly without triggering a destructive re-lookup
                    mirrorTargets.add(null to exactPreferredUrl!!)
                } else {
                    val streamRes = resolvePinnedMovieStreams(
                        id = id,
                        title = title,
                        year = year,
                        type = type,
                        season = season,
                        episode = episode,
                        apiDubId = apiDubId,
                        imdbId = imdbId,
                        serverId = serverId,
                        pinnedCandidate = pinnedCandidate,
                        pinnedExtensionToken = pinnedExtensionToken,
                        pinnedEpisodeDataUrl = pinnedEpisodeDataUrl
                    )
                    resolvedStreamResult = streamRes
                    extractMirrors(streamRes).forEach { pair ->
                        if (mirrorTargets.none { it.second == pair.second }) mirrorTargets.add(pair)
                    }
                }
                if (mirrorTargets.isEmpty()) {
                    throw IllegalStateException(resolvedStreamResult?.error ?: "Stream not available for download")
                }

                val srvDisplay = resolvedStreamResult?.server?.takeIf { it.isNotBlank() } ?: initialTask.serverLabel
                val threadCount = DownloadPreferences.getDirectThreadCount(context)
                var downloadedFile: File? = null
                var lastMirrorErr: Exception? = null
                var populatedFallbackMirrors = !hasDirectPreferred

                var mirrorIdx = 0
                while (mirrorIdx < mirrorTargets.size) {
                    if (cancelToken.get() || !isActive) throw CancellationException("Cancelled")
                    val (matchedStream, targetUrl) = mirrorTargets[mirrorIdx]
                    val isWebCdn = targetUrl.contains("bcdnxw") || targetUrl.contains("hakunaymatata.com/bt/")
                    val isNativeMb = (targetUrl.contains("hakunaymatata") || targetUrl.contains("aoneroom") || targetUrl.contains("febbox")) && !isWebCdn
                    val resolvedStreamHeaders = matchedStream?.headers?.takeIf { it.isNotEmpty() }
                        ?: exactPreferredHeaders.takeIf { it.isNotEmpty() && targetUrl == exactPreferredUrl }
                        ?: resolvedStreamResult?.headers.orEmpty()
                    val headers = mutableMapOf<String, String>()
                    if (isNativeMb) {
                        headers["User-Agent"] = "ExoPlayerLib/2.19.1"
                        headers["Accept"] = "*/*"
                    } else if (isWebCdn) {
                        headers["User-Agent"] = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                        headers["Referer"] = "https://123moviesfree.club/"
                        headers["Accept"] = "*/*"
                    } else if (resolvedStreamHeaders.isNotEmpty()) {
                        headers.putAll(resolvedStreamHeaders)
                        headers.putIfAbsent("Accept", "*/*")
                    } else {
                        headers["User-Agent"] = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"
                        headers["Accept"] = "*/*"
                    }

                    if (!cancelToken.get()) {
                        val running = (_movieTasks.value[taskKey] ?: initialTask).copy(
                            serverLabel = srvDisplay,
                            speedFormatted = if (mirrorIdx == 0) "Downloading from $srvDisplay..." else "Mirror #${mirrorIdx + 1} ($srvDisplay)...",
                            status = DownloadStatus.DOWNLOADING,
                            preferredStreamUrl = targetUrl,
                            preferredStreamHeaders = headers,
                            preferredFormat = matchedStream?.format ?: initialTask.preferredFormat
                        )
                        _movieTasks.value = _movieTasks.value + (taskKey to running)
                        persistQueueState()
                    }

                    // Wipe partial files ONLY when actively switching mirrors during a fresh failover — NEVER wipe paused/resumed mirror #0!
                    if (mirrorIdx > 0 && !hasPartialTempOnDisk) {
                        targetFolder.listFiles { f ->
                            f.name.endsWith(".tmp") || f.name.endsWith(".tmp.meta.json") || f.name.endsWith(".tmp.chunks.json")
                        }?.forEach { it.delete() }
                    }

                    try {
                        downloadedFile = animeDownloader.downloadStream(
                            streamUrl = targetUrl,
                            outputDir = targetFolder,
                            headers = headers,
                            preferredQuality = quality,
                            preferredAudio = dubId,
                            directThreadCount = threadCount,
                            formatHint = matchedStream?.format ?: initialTask.preferredFormat,
                            isCancelled = { cancelToken.get() || ctrl.isHardCancel.get() },
                            onProgress = { prog, dlBytes, totBytes, speedStr, compSegs, totSegs ->
                                if (cancelToken.get() || ctrl.isHardCancel.get()) return@downloadStream
                                val baseTask = _movieTasks.value[taskKey] ?: return@downloadStream
                                if (baseTask.status == DownloadStatus.PAUSED) return@downloadStream
                                val safeProg = if (prog.isNaN() || !prog.isFinite()) 0f else prog.coerceIn(0f, 1f)
                                val currentTask = baseTask.copy(
                                    serverLabel = srvDisplay,
                                    progress = safeProg,
                                    downloadedBytes = dlBytes,
                                    totalBytes = totBytes,
                                    speedFormatted = speedStr,
                                    downloadedSegments = compSegs,
                                    totalSegments = totSegs,
                                    status = DownloadStatus.DOWNLOADING
                                )
                                _movieTasks.value = _movieTasks.value + (taskKey to currentTask)
                            }
                        )
                        break
                    } catch (ce: CancellationException) {
                        if (ctrl.isHardCancel.get()) {
                            taskControls.remove(ctrlKey, ctrl)
                            _movieTasks.value = _movieTasks.value - taskKey
                            cleanupIncompleteMovieTarget(id, if (isTvType) "s${season}_e$episode" else "movie")
                        }
                        throw ce
                    } catch (e: Exception) {
                        if (cancelToken.get() || ctrl.isHardCancel.get() || !currentCoroutineContext().isActive) {
                            if (ctrl.isHardCancel.get()) {
                                taskControls.remove(ctrlKey, ctrl)
                                _movieTasks.value = _movieTasks.value - taskKey
                                cleanupIncompleteMovieTarget(id, if (isTvType) "s${season}_e$episode" else "movie")
                            }
                            throw CancellationException("Stopped")
                        }
                        lastMirrorErr = e
                        Log.w("DownloadManager", "Mirror ${mirrorIdx + 1}/${mirrorTargets.size} failed ($targetUrl): ${e.message}")
                        if (!populatedFallbackMirrors) {
                            populatedFallbackMirrors = true
                            val fallbackRes = runCatching {
                                resolvePinnedMovieStreams(
                                    id = id,
                                    title = title,
                                    year = year,
                                    type = type,
                                    season = season,
                                    episode = episode,
                                    apiDubId = apiDubId,
                                    imdbId = imdbId,
                                    serverId = serverId,
                                    pinnedCandidate = pinnedCandidate,
                                    pinnedExtensionToken = pinnedExtensionToken,
                                    pinnedEpisodeDataUrl = pinnedEpisodeDataUrl
                                )
                            }.getOrNull()
                            if (fallbackRes != null) {
                                resolvedStreamResult = fallbackRes
                                extractMirrors(fallbackRes).forEach { pair ->
                                    if (mirrorTargets.none { it.second == pair.second }) mirrorTargets.add(pair)
                                }
                            }
                        }
                    }
                    mirrorIdx++
                }
                val rawDownloadedFile = downloadedFile ?: throw (lastMirrorErr ?: IllegalStateException("All mirrors failed"))
                val finalFile = if (rawDownloadedFile.extension.equals("zip", ignoreCase = true) && rawDownloadedFile.exists()) {
                    extractPlayableVideoFromZip(
                        zipFile = rawDownloadedFile,
                        targetFolder = targetFolder,
                        isTvType = isTvType,
                        season = season,
                        episode = episode
                    ) ?: rawDownloadedFile
                } else rawDownloadedFile

                // Download all captions matching the user's chosen language(s) alongside the movie/episode
                val downloadedSubtitles = try {
                    val preferredSubLang = com.nyyrox.aniverse.util.UserPreferences.getSubLanguageSync(context)
                    val streamSubs = resolvedStreamResult?.subtitles.orEmpty().mapIndexed { idx, s ->
                        com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                            id = s.id,
                            label = s.label,
                            language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(s.language),
                            url = s.url,
                            isDefault = s.language.equals("English", ignoreCase = true) && idx == 0,
                            source = resolvedStreamResult?.server?.ifBlank { srvDisplay } ?: srvDisplay
                        )
                    }
                    val mbSubs = if (streamSubs.isEmpty() && serverId.equals("moviebox", ignoreCase = true) && selectedSubtitleLanguages?.isNotEmpty() == true) {
                        runCatching {
                            com.nyyrox.aniverse.data.movie.MovieBoxResolver.fetchSubtitlesOnly(
                                tmdbId = id,
                                type = type,
                                season = season,
                                episode = episode,
                                title = title,
                                year = year,
                                dubId = apiDubId
                            )
                        }.getOrDefault(emptyList())
                    } else streamSubs
                    val osSubs = try {
                        if (id > 0 || !imdbId.isNullOrBlank()) {
                            com.nyyrox.aniverse.data.subtitles.SubtitleRepository.fetchOpenSubtitlesByTmdb(
                                tmdbId = id,
                                type = type,
                                title = title,
                                season = season,
                                episode = episode,
                                imdbId = imdbId
                            )
                        } else emptyList()
                    } catch (_: Exception) {
                        emptyList()
                    }
                    saveSelectedOfflineSubtitles(
                        targetFolder = targetFolder,
                        candidateSubs = (mbSubs + osSubs).distinctBy { it.url },
                        selectedLanguages = selectedSubtitleLanguages,
                        defaultPreferredLang = preferredSubLang
                    )
                } catch (e: Exception) {
                    Log.w("DownloadManager", "Movie subtitle download error: ${e.message}")
                    emptyList()
                }

                val itemMeta = File(targetFolder, "meta.json")
                val iJson = JSONObject().apply {
                    put("movieId", id)
                    put("type", normalizedType)
                    put("season", season)
                    put("episode", episode)
                    put("title", resolvedEpisodeTitle)
                    put("movieTitle", resolvedTitle)
                    put("poster", localPoster)
                    put("backdrop", localBackdrop)
                    if (!localEpisodeStill.isNullOrBlank()) put("episodeStill", localEpisodeStill)
                    put("episodeOverview", resolvedEpisodeOverview)
                    put("overview", resolvedOverview)
                    if (resolvedEpisodeRuntime != null && resolvedEpisodeRuntime > 0) put("runtime", resolvedEpisodeRuntime)
                    val actualMovieEpSize = try {
                        targetFolder.walkTopDown()
                            .filter { it.isFile && it.name != "meta.json" && !it.name.endsWith(".tmp", ignoreCase = true) && !it.name.endsWith(".part", ignoreCase = true) }
                            .sumOf { it.length() }
                    } catch (_: Exception) { 0L }
                    put("filePath", finalFile.absolutePath)
                    put("fileSize", if (actualMovieEpSize > 0L) actualMovieEpSize else finalFile.length())
                    put("downloadedAt", System.currentTimeMillis())
                    put("quality", quality)
                    put("audio", DownloadAudioInspector.formatDownloadAudioDisplay(dubId))
                    writeSubtitlesToMeta(this, downloadedSubtitles)
                }
                itemMeta.writeText(iJson.toString(2), Charsets.UTF_8)

                var finalPlayablePath = finalFile.absolutePath
                val exportTree = exportTargets[taskKey] ?: DownloadExporter.defaultTree(context)
                val wantsOutside = exportTree != null ||
                    DownloadPreferences.getStorageLocation(context) == DownloadStorageLocation.EXTERNAL_PUBLIC
                if (wantsOutside) {
                    _movieTasks.value = _movieTasks.value + (taskKey to initialTask.copy(
                        progress = 1f,
                        speedFormatted = "Saving to selected folder...",
                        status = DownloadStatus.DOWNLOADING
                    ))
                    try {
                        val subFiles = downloadedSubtitles.mapNotNull { st -> File(st.url).takeIf { it.exists() } }
                        val exportBaseName = if (isTvType) {
                            "$resolvedTitle - S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
                        } else {
                            val yr = resolvedYear.take(4).takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                            "$resolvedTitle$yr"
                        }
                        val exported = DownloadExporter.export(
                            context = context,
                            originalFile = finalFile,
                            displayName = exportBaseName,
                            tree = exportTree,
                            subtitleFiles = subFiles,
                            onProgress = { copied, tot ->
                                val pct = if (tot > 0L) ((copied * 100L) / tot).toInt().coerceIn(0, 100) else 0
                                _movieTasks.value = _movieTasks.value + (taskKey to initialTask.copy(
                                    progress = (copied.toFloat() / tot.coerceAtLeast(1L)).coerceIn(0f, 1f),
                                    speedFormatted = "Saving to folder ($pct%)...",
                                    status = DownloadStatus.DOWNLOADING
                                ))
                            }
                        )
                        if (!exported.contentUri.isNullOrBlank() && DownloadExporter.isUriAccessible(context, exported.contentUri)) {
                            iJson.put("externalUri", exported.contentUri)
                            iJson.put("exportPath", exported.displayPath)
                            iJson.put("filePath", exported.contentUri)
                            if (exported.sizeBytes > 0L) iJson.put("fileSize", exported.sizeBytes)
                            itemMeta.writeText(iJson.toString(2), Charsets.UTF_8)
                            cleanupInternalMovieMedia(targetFolder)
                            finalPlayablePath = exported.contentUri
                        }
                        DownloadExporter.toast(context, "Saved to ${exported.displayPath}")
                    } catch (e: Exception) {
                        Log.e("DownloadManager", "Movie export failed: ${e.message}", e)
                        DownloadExporter.toast(context, "Downloaded, but saving outside app failed: ${e.message}")
                    }
                }
                exportTargets.remove(taskKey)

                taskControls.remove(ctrlKey, ctrl)
                _movieTasks.value = _movieTasks.value + (taskKey to (_movieTasks.value[taskKey] ?: initialTask).copy(
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    speedFormatted = "Complete",
                    localFilePath = finalPlayablePath
                ))
                persistQueueState()

                refreshDownloadedLists()
            }
        }
    }

    fun downloadMovieEpisodes(
        id: Int,
        title: String,
        poster: String? = null,
        backdrop: String? = null,
        overview: String? = null,
        year: String? = null,
        season: Int,
        episodes: List<Int>,
        episodeTitles: Map<Int, String> = emptyMap(),
        quality: String = "Auto HD",
        dubId: String? = null,
        selectedSubtitleLanguages: Set<String>? = null,
        serverId: String = "moviebox",
        imdbId: String? = null,
        exportTo: Uri? = null,
        selectionHint: DownloadStreamSelectionHint? = null,
        episodeStills: Map<Int, String> = emptyMap(),
        episodeOverviews: Map<Int, String> = emptyMap(),
        episodeRuntimes: Map<Int, Int> = emptyMap(),
        seasons: List<com.nyyrox.aniverse.data.movie.MovieSeason> = emptyList(),
        genres: List<String> = emptyList(),
        rating: Double? = null,
        status: String? = null
    ) {
        episodes.forEach { ep ->
            val epName = episodeTitles[ep]?.takeIf { it.isNotBlank() }
            val formattedTitle = if (epName != null) "S$season E$ep · $epName" else "S$season E$ep"
            downloadMovie(
                id = id,
                title = title,
                poster = poster,
                backdrop = backdrop,
                overview = overview,
                year = year,
                type = "tv",
                season = season,
                episode = ep,
                episodeTitle = formattedTitle,
                quality = quality,
                dubId = dubId,
                selectedSubtitleLanguages = selectedSubtitleLanguages,
                serverId = serverId,
                imdbId = imdbId,
                exportTo = exportTo,
                selectionHint = selectionHint,
                episodeStill = episodeStills[ep],
                episodeOverview = episodeOverviews[ep],
                runtime = episodeRuntimes[ep],
                seasons = seasons,
                genres = genres,
                rating = rating,
                status = status
            )
        }
    }

    fun downloadMovieSeries(
        id: Int,
        title: String,
        poster: String? = null,
        backdrop: String? = null,
        overview: String? = null,
        year: String? = null,
        seasons: List<com.nyyrox.aniverse.data.movie.MovieSeason>,
        quality: String = "Auto HD",
        dubId: String? = null,
        selectedSubtitleLanguages: Set<String>? = null,
        serverId: String = "moviebox",
        imdbId: String? = null,
        exportTo: Uri? = null,
        selectionHint: DownloadStreamSelectionHint? = null,
        genres: List<String> = emptyList(),
        rating: Double? = null,
        status: String? = null
    ) {
        scope.launch {
            val extCached = selectionHint?.pinnedExtensionToken?.let {
                com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getCachedDetailState(it)
            }
            val cleanSeasons = seasons.filter { it.seasonNumber > 0 && it.episodeCount > 0 }
            cleanSeasons.forEach { s ->
                val extEpList = extCached?.episodesByDubAndSeason?.let { byDub ->
                    val cleanDub = dubId?.takeIf { it in byDub } ?: byDub.keys.firstOrNull()
                    cleanDub?.let { byDub[it]?.get(s.seasonNumber) }
                }.orEmpty()
                val epMetaList = extEpList.ifEmpty {
                    if (id > 0) {
                        try {
                            MovieRepository.getEpisodes(id, s.seasonNumber)
                        } catch (_: Exception) {
                            emptyList()
                        }
                    } else emptyList()
                }
                val titlesMap = epMetaList.associate { it.episodeNumber to it.name }
                val stillsMap = epMetaList.mapNotNull { ep ->
                    ep.stillUrl?.takeIf { it.isNotBlank() }?.let { ep.episodeNumber to it }
                }.toMap()
                val overviewsMap = epMetaList.mapNotNull { ep ->
                    ep.overview.takeIf { it.isNotBlank() }?.let { ep.episodeNumber to it }
                }.toMap()
                val runtimesMap = epMetaList.mapNotNull { ep ->
                    ep.runtime?.takeIf { it > 0 }?.let { ep.episodeNumber to it }
                }.toMap()
                val epNums = if (epMetaList.isNotEmpty()) {
                    epMetaList.map { it.episodeNumber }.distinct().sorted()
                } else {
                    (1..s.episodeCount).toList()
                }
                downloadMovieEpisodes(
                    id = id,
                    title = title,
                    poster = poster,
                    backdrop = backdrop,
                    overview = overview,
                    year = year,
                    season = s.seasonNumber,
                    episodes = epNums,
                    episodeTitles = titlesMap,
                    quality = quality,
                    dubId = dubId,
                    selectedSubtitleLanguages = selectedSubtitleLanguages,
                    serverId = serverId,
                    imdbId = imdbId,
                    exportTo = exportTo,
                    selectionHint = selectionHint,
                    episodeStills = stillsMap,
                    episodeOverviews = overviewsMap,
                    episodeRuntimes = runtimesMap,
                    seasons = cleanSeasons,
                    genres = genres,
                    rating = rating,
                    status = status
                )
            }
        }
    }

    suspend fun resolveMovieDirectUrlForExternal(
        movieId: Int,
        type: String,
        season: Int,
        episode: Int,
        title: String,
        year: String?,
        quality: String,
        dubId: String?,
        imdbId: String?,
        serverId: String
    ): Pair<String, Map<String, String>>? = withContext(Dispatchers.IO) {
        val cleanDubId = if (serverId.equals("moviebox", ignoreCase = true)) {
            DownloadAudioInspector.stripHlsAudioTokenForMovieBox(dubId)
        } else null
        val res = MovieRepository.fetchMovieStream(
            id = movieId,
            type = type,
            season = season,
            episode = episode,
            title = title,
            year = year,
            dubId = cleanDubId,
            serverId = serverId,
            imdbId = imdbId
        )
        if (!res.success || res.streams.isEmpty()) return@withContext null
        val picked = matchBestStreamForQuality(res.streams, quality) ?: res.streams.firstOrNull() ?: return@withContext null
        val url = picked.downloadUrl?.takeIf { it.startsWith("http") }
            ?: picked.streamUrl.takeIf { it.startsWith("http") }
            ?: return@withContext null
        val headers = picked.headers.takeIf { it.isNotEmpty() } ?: res.headers
        url to headers
    }

    suspend fun resolveAnimeDirectUrlForExternal(
        anime: Anime,
        episode: Int,
        provider: Provider,
        quality: String,
        audio: String
    ): Pair<String, Map<String, String>>? = withContext(Dispatchers.IO) {
        if (MovieRepository.isTmdbDirectServerId(provider.id)) {
            val target = MovieRepository.resolveAnimeTmdbTarget(
                anilistId = anime.id,
                episode = episode,
                title = anime.title,
                year = anime.seasonYear,
                format = anime.format
            ) ?: return@withContext null
            val resolvedDubId = if (provider.id.equals("moviebox", ignoreCase = true)) {
                DownloadAudioInspector.stripHlsAudioTokenForMovieBox(audio)
            } else null
            val res = MovieRepository.fetchMovieStream(
                id = target.tmdbId,
                type = target.tmdbType,
                season = target.season,
                episode = target.episode,
                title = anime.title,
                year = anime.seasonYear?.toString(),
                dubId = resolvedDubId,
                serverId = provider.id,
                imdbId = target.imdbId
            )
            if (!res.success || res.streams.isEmpty()) return@withContext null
            val picked = matchBestStreamForQuality(res.streams, quality) ?: res.streams.firstOrNull() ?: return@withContext null
            val url = picked.downloadUrl?.takeIf { it.startsWith("http") }
                ?: picked.streamUrl.takeIf { it.startsWith("http") }
                ?: return@withContext null
            val headers = picked.headers.takeIf { it.isNotEmpty() } ?: res.headers
            return@withContext url to headers
        }

        val isDub = audio.startsWith("DUB", ignoreCase = true) || audio.equals("dub", ignoreCase = true)
        val direct = if (provider.isDirectStream) {
            DirectStreamResolver.resolveDirectStream(
                anilistId = anime.id,
                episode = episode,
                providerId = provider.id,
                isDub = provider.isDub || isDub,
                animeTitle = anime.title
            )
        } else null
        val url = direct?.streamUrl?.takeIf { it.startsWith("http") } ?: return@withContext null
        url to (direct.headers)
    }
}
