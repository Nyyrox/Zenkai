package com.nyyrox.aniverse.data.config

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.nyyrox.aniverse.data.movie.ExtensionBrowseSection
import com.nyyrox.aniverse.data.movie.ExtensionCatalogItem
import com.nyyrox.aniverse.data.movie.ExtensionDetailState
import com.nyyrox.aniverse.data.movie.MovieDetails
import com.nyyrox.aniverse.data.movie.MovieEpisode
import com.nyyrox.aniverse.data.movie.MovieGenre
import com.nyyrox.aniverse.data.movie.MovieSeason
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.movie.MovieStreamResult
import com.nyyrox.aniverse.data.movie.MovieSubtitle
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import dalvik.system.DexClassLoader
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.AnimeSourceFactory
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Request
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.register
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.absoluteValue

/**
 * Runtime host for Aniyomi `.apk` anime extensions (`eu.kanade.tachiyomi.animesource.*`).
 * APKs are stored in app-private `filesDir/zenkai_aniyomi` and marked read-only
 * prior to instantiating `DexClassLoader` (Android 14+ targetSdk 36 compliance).
 */
object AniyomiRuntime {
    private const val TAG = "AniyomiRuntime"
    private const val ANIYOMI_DIR = "zenkai_aniyomi"
    private const val DEX_OUT_DIR = "zenkai_aniyomi_dex"

    private val loadedSources = ConcurrentHashMap<String, List<AnimeSource>>()
    @Volatile
    private var injektInitialized = false

    fun init(context: Context) {
        val appCtx = context.applicationContext
        if (!injektInitialized) {
            synchronized(this) {
                if (!injektInitialized) {
                    if (appCtx is Application) {
                        Injekt.register<Application> { appCtx }
                    }
                    Injekt.register<Context> { appCtx }
                    val cfClient = ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
                        .addInterceptor(com.lagradost.cloudstream3.network.CloudflareKiller())
                        .build()
                    val networkHelper = NetworkHelper(
                        context = appCtx,
                        client = cfClient,
                        cloudflareClient = cfClient
                    )
                    Injekt.register<NetworkHelper> { networkHelper }
                    val compatJson = Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        explicitNulls = false
                    }
                    Injekt.register<Json> { compatJson }
                    Injekt.register<kotlinx.serialization.protobuf.ProtoBuf> {
                        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
                        kotlinx.serialization.protobuf.ProtoBuf { }
                    }
                    injektInitialized = true
                }
            }
        }
    }

    fun getApkDir(context: Context): File =
        File(context.applicationContext.filesDir, ANIYOMI_DIR).apply { if (!exists()) mkdirs() }

    private fun getDexDir(context: Context): File =
        File(context.applicationContext.codeCacheDir, DEX_OUT_DIR).apply { if (!exists()) mkdirs() }

    fun downloadAndPrepareApk(context: Context, apkUrl: String, idHint: String): Result<File> = runCatching {
        init(context)
        val req = Request.Builder()
            .url(apkUrl)
            .header("User-Agent", NetworkHelper.DEFAULT_USER_AGENT)
            .build()
        val bytes = ZenkaiPlayerEngine.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} downloading Aniyomi APK")
            resp.body.bytes()
        }
        require(bytes.size > 1024) { "Downloaded APK is empty or invalid" }
        val safeName = idHint.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").take(80)
        val target = File(getApkDir(context), "$safeName.apk")
        if (target.exists()) target.setWritable(true)
        target.writeBytes(bytes)
        target.setReadOnly()
        target
    }

    fun loadPlugin(context: Context, ext: InstalledExtensionPlugin): Result<List<AnimeSource>> = runCatching {
        init(context)
        val existing = loadedSources[ext.serverId]
        if (!existing.isNullOrEmpty()) return@runCatching existing

        val apkFile = File(ext.pluginFilePath)
        require(apkFile.exists() && apkFile.length() > 1024L) { "Aniyomi APK missing: ${ext.pluginFilePath}" }
        runCatching { apkFile.setReadOnly() }

        val pm = context.applicationContext.packageManager
        @Suppress("DEPRECATION")
        val pkgInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_META_DATA)
        val pkgName = pkgInfo?.packageName.orEmpty()
        val metaData = pkgInfo?.applicationInfo?.metaData
        val rawClassSpec = ext.entryClassName.ifBlank {
            metaData?.getString("tachiyomi.animeextension.class")
                ?: metaData?.getString("tachiyomi.animeextension.factory")
                ?: ""
        }

        val optDir = File(getDexDir(context), ext.id.replace(Regex("""[^a-zA-Z0-9._-]"""), "_"))
            .apply { if (!exists()) mkdirs() }
        val classLoader = DexClassLoader(
            apkFile.absolutePath,
            optDir.absolutePath,
            null,
            context.applicationContext.classLoader
        )

        val classNames = rawClassSpec
            .split(";")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { cls ->
                if (cls.startsWith(".") && pkgName.isNotBlank()) "$pkgName$cls" else cls
            }

        require(classNames.isNotEmpty()) {
            "No tachiyomi.animeextension.class found in ${apkFile.name}"
        }

        val sources = mutableListOf<AnimeSource>()
        for (clsName in classNames) {
            val clazz = classLoader.loadClass(clsName)
            val instance = runCatching { clazz.getDeclaredConstructor().newInstance() }
                .getOrElse { clazz.getField("INSTANCE").get(null) }
            when (instance) {
                is AnimeSourceFactory -> sources.addAll(instance.createSources())
                is AnimeSource -> sources.add(instance)
                else -> Log.w(TAG, "Unexpected extension class $clsName")
            }
        }
        require(sources.isNotEmpty()) { "No AnimeSource instances created from ${apkFile.name}" }
        loadedSources[ext.serverId] = sources
        sources
    }

    fun unloadPlugin(serverId: String) {
        loadedSources.remove(serverId)
    }

    fun getAllSources(serverId: String): List<AnimeSource> {
        val list = loadedSources[serverId]
        if (!list.isNullOrEmpty()) return list
        val ctx = com.lagradost.cloudstream3.CloudStreamApp.appContext ?: return emptyList()
        val ext = ZenkaiPluginManager.findInstalledByServerId(serverId) ?: return emptyList()
        if (ext.kind != ExtensionKind.ANIYOMI_EXT || !ext.enabled) return emptyList()
        return loadPlugin(ctx, ext)
            .onFailure {
                Log.w(TAG, "loadPlugin failed for $serverId: ${it.message}", it)
                com.nyyrox.aniverse.data.CommunityErrorReporter.logError(TAG, "loadPlugin($serverId)", it)
            }
            .getOrDefault(emptyList())
    }

    fun getPrimarySource(serverId: String): AnimeSource? {
        val all = getAllSources(serverId)
        return all.firstOrNull { it.lang.equals("en", ignoreCase = true) } ?: all.firstOrNull()
    }

    private fun SAnime.toCatalogItem(serverId: String, pluginName: String): ExtensionCatalogItem {
        return ExtensionCatalogItem(
            serverId = serverId,
            pluginName = pluginName,
            title = title.ifBlank { "Untitled" },
            url = url,
            posterUrl = thumbnail_url.orEmpty(),
            type = "tv",
            subtitleTag = "Aniyomi"
        )
    }

    suspend fun getMainPage(
        serverId: String,
        pluginName: String,
        page: Int = 1
    ): List<ExtensionBrowseSection> = withContext(Dispatchers.IO) {
        val source = getPrimarySource(serverId) as? AnimeCatalogueSource ?: return@withContext emptyList()
        val sections = mutableListOf<ExtensionBrowseSection>()
        runCatching {
            val popular = source.getPopularAnime(page)
            if (popular.animes.isNotEmpty()) {
                sections.add(
                    ExtensionBrowseSection(
                        name = "Popular",
                        items = popular.animes.map { it.toCatalogItem(serverId, pluginName) }
                    )
                )
            }
        }
        if (source.supportsLatest) {
            runCatching {
                val latest = source.getLatestUpdates(page)
                if (latest.animes.isNotEmpty()) {
                    sections.add(
                        ExtensionBrowseSection(
                            name = "Latest Updates",
                            items = latest.animes.map { it.toCatalogItem(serverId, pluginName) }
                        )
                    )
                }
            }
        }
        sections
    }

    suspend fun search(
        serverId: String,
        pluginName: String,
        query: String,
        page: Int = 1
    ): List<ExtensionCatalogItem> = withContext(Dispatchers.IO) {
        val source = getPrimarySource(serverId) as? AnimeCatalogueSource ?: return@withContext emptyList()
        runCatching {
            source.getSearchAnime(page, query, AnimeFilterList()).animes.map {
                it.toCatalogItem(serverId, pluginName)
            }
        }.onFailure {
            Log.w(TAG, "search failed for $serverId query='$query': ${it.message}", it)
            com.nyyrox.aniverse.data.CommunityErrorReporter.logError(TAG, "search($serverId, $query)", it)
        }.getOrDefault(emptyList())
    }

    suspend fun loadDetails(
        requestToken: String,
        serverId: String,
        pluginName: String,
        item: ExtensionCatalogItem
    ): ExtensionDetailState? = withContext(Dispatchers.IO) {
        val source = getPrimarySource(serverId) ?: return@withContext null
        val seed = SAnime.create().apply {
            url = item.url
            title = item.title
            thumbnail_url = item.posterUrl
        }
        val details = runCatching { source.getAnimeDetails(seed) }.getOrDefault(seed)
        val directEps = if (details.fetch_type == eu.kanade.tachiyomi.animesource.model.FetchType.Seasons) {
            emptyList()
        } else {
            runCatching { source.getEpisodeList(details) }.getOrDefault(emptyList())
        }
        val seasonsList = if (directEps.isEmpty()) {
            runCatching { source.getSeasonList(details) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val episodesBySeason = linkedMapOf<Int, List<MovieEpisode>>()
        val movieSeasons = mutableListOf<MovieSeason>()
        val epUrls = linkedMapOf<String, String>()

        if (directEps.isNotEmpty()) {
            val sorted = directEps.sortedBy { if (it.episode_number >= 0f) it.episode_number else Float.MAX_VALUE }
            val mapped = sorted.mapIndexed { idx, ep ->
                val epNum = if (ep.episode_number > 0f) ep.episode_number.toInt() else (idx + 1)
                epUrls["DEFAULT_1_$epNum"] = ep.url
                MovieEpisode(
                    episodeNumber = epNum,
                    name = ep.name.ifBlank { "Episode $epNum" },
                    overview = "",
                    still = details.thumbnail_url ?: item.posterUrl,
                    runtime = null,
                    airDate = null
                )
            }
            episodesBySeason[1] = mapped
            movieSeasons.add(MovieSeason(1, "Episodes", mapped.size))
        } else if (seasonsList.isNotEmpty()) {
            val usedSeasonNums = hashSetOf<Int>()
            seasonsList.forEachIndexed { sIdx, s ->
                val rawNum = s.season_number.takeIf { it > 0 }?.toInt()
                    ?: Regex("""\b(\d+)\b""").find(s.title)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: (sIdx + 1)
                var seasonNum = rawNum.coerceAtLeast(1)
                while (!usedSeasonNums.add(seasonNum)) seasonNum++
                val sEps = runCatching { source.getEpisodeList(s) }.getOrDefault(emptyList())
                    .sortedBy { if (it.episode_number >= 0f) it.episode_number else Float.MAX_VALUE }
                val mapped = sEps.mapIndexed { idx, ep ->
                    val epNum = if (ep.episode_number > 0f) ep.episode_number.toInt() else (idx + 1)
                    epUrls["DEFAULT_${seasonNum}_$epNum"] = ep.url
                    MovieEpisode(
                        episodeNumber = epNum,
                        name = ep.name.ifBlank { "Episode $epNum" },
                        overview = "",
                        still = s.thumbnail_url ?: details.thumbnail_url ?: item.posterUrl,
                        runtime = null,
                        airDate = null
                    )
                }
                if (mapped.isNotEmpty()) {
                    episodesBySeason[seasonNum] = mapped
                    movieSeasons.add(MovieSeason(seasonNum, s.title.ifBlank { "Season $seasonNum" }, mapped.size))
                }
            }
        } else {
            val fallbackEps = runCatching { source.getEpisodeList(seed) }.getOrDefault(emptyList())
                .sortedBy { if (it.episode_number >= 0f) it.episode_number else Float.MAX_VALUE }
            val mapped = fallbackEps.mapIndexed { idx, ep ->
                val epNum = if (ep.episode_number > 0f) ep.episode_number.toInt() else (idx + 1)
                epUrls["DEFAULT_1_$epNum"] = ep.url
                MovieEpisode(
                    episodeNumber = epNum,
                    name = ep.name.ifBlank { "Episode $epNum" },
                    overview = "",
                    still = details.thumbnail_url ?: item.posterUrl,
                    runtime = null,
                    airDate = null
                )
            }
            if (mapped.isNotEmpty()) {
                episodesBySeason[1] = mapped
                movieSeasons.add(MovieSeason(1, "Episodes", mapped.size))
            }
        }

        val firstSeasonEps = episodesBySeason.values.firstOrNull().orEmpty()
        val isSingleMovie = seasonsList.isEmpty() && firstSeasonEps.size == 1 && (
            item.type.equals("movie", ignoreCase = true) ||
                firstSeasonEps.first().name.contains("movie", ignoreCase = true) ||
                firstSeasonEps.first().name.contains("full", ignoreCase = true) ||
                directEps.firstOrNull()?.episode_number == 0f
            )
        val resolvedMediaType = if (isSingleMovie) "movie" else "tv"

        val statusLabel = when (details.status) {
            SAnime.ONGOING -> "Ongoing"
            SAnime.COMPLETED -> "Completed"
            SAnime.CANCELLED -> "Cancelled"
            SAnime.ON_HIATUS -> "On Hiatus"
            else -> null
        }
        val genres = details.genre.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, g -> MovieGenre(idx + 1, g) }

        val synthId = (serverId + ":" + item.url).hashCode().absoluteValue.coerceAtLeast(100_000)
        val movieDetails = MovieDetails(
            id = synthId,
            type = resolvedMediaType,
            title = details.title.ifBlank { item.title },
            overview = details.description.orEmpty(),
            poster = details.thumbnail_url ?: item.posterUrl,
            backdrop = details.thumbnail_url ?: item.posterUrl,
            rating = null,
            year = item.year?.toString(),
            runtime = null,
            status = statusLabel,
            tagline = pluginName,
            genres = genres,
            seasons = movieSeasons,
            cast = emptyList(),
            similar = emptyList(),
            trailerKey = null
        )

        ExtensionDetailState(
            requestToken = requestToken,
            serverId = serverId,
            pluginName = pluginName,
            details = movieDetails,
            episodesByDubAndSeason = mapOf("DEFAULT" to episodesBySeason),
            episodeDataUrlByKey = epUrls,
            dubStatuses = listOf("DEFAULT"),
            recommendations = emptyList(),
            itemUrl = item.url,
            directMovieDataUrl = if (isSingleMovie) epUrls.values.firstOrNull() else null,
            tmdbIdHint = item.tmdbIdHint,
            imdbIdHint = item.imdbIdHint,
            resolvedType = resolvedMediaType
        )
    }

    suspend fun getVideoLinks(
        serverId: String,
        episodeUrl: String
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        val source = getPrimarySource(serverId)
            ?: return@withContext MovieStreamResult(
                success = false,
                server = serverId,
                title = "Episode",
                streamUrl = "",
                quality = "Auto",
                error = "Aniyomi source not loaded"
            )
        getVideoLinksForSource(source, episodeUrl)
    }

    private suspend fun getVideoLinksForSource(
        source: AnimeSource,
        episodeUrl: String
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        val ep = SEpisode.create().apply {
            url = episodeUrl
            name = "Episode"
        }
        var lastErr: Throwable? = null
        val hosters = runCatching { source.getHosterList(ep) }
            .onFailure {
                lastErr = it
                Log.w(TAG, "getHosterList failed for ${source.name}: ${it.message}", it)
                com.nyyrox.aniverse.data.CommunityErrorReporter.logError(TAG, "getHosterList(${source.name})", it)
            }
            .getOrDefault(emptyList())
        val videos = if (hosters.isNotEmpty()) {
            hosters.flatMap { h ->
                h.videoList?.takeIf { it.isNotEmpty() }
                    ?: runCatching { source.getVideoList(h) }
                        .onFailure {
                            lastErr = it
                            Log.w(TAG, "getVideoList(hoster) failed for ${source.name}/${h.hosterName}: ${it.message}", it)
                            com.nyyrox.aniverse.data.CommunityErrorReporter.logError(TAG, "getVideoList(${source.name}/${h.hosterName})", it)
                        }
                        .getOrDefault(emptyList())
            }
        } else {
            runCatching { source.getVideoList(ep) }
                .onFailure {
                    lastErr = it
                    Log.w(TAG, "getVideoList(ep) failed for ${source.name}: ${it.message}", it)
                    com.nyyrox.aniverse.data.CommunityErrorReporter.logError(TAG, "getVideoList(${source.name})", it)
                }
                .getOrDefault(emptyList())
        }
        if (videos.isEmpty()) {
            val errMsg = lastErr?.let { "${source.name}: ${it.javaClass.simpleName}: ${it.message}" }
                ?: "No video links returned"
            return@withContext MovieStreamResult(
                success = false,
                server = source.name,
                title = "Episode",
                streamUrl = "",
                quality = "Auto",
                error = errMsg
            )
        }
        val streams = mutableListOf<MovieStream>()
        val subs = mutableListOf<MovieSubtitle>()
        for (v in videos) {
            val playUrl = v.videoUrl.takeIf { it.isNotBlank() }
                ?: v.url.takeIf { it.isNotBlank() }
                ?: if (source is eu.kanade.tachiyomi.animesource.online.AnimeHttpSource) {
                    runCatching { source.resolveLazyVideoUrl(v) }.getOrNull()?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                ?: continue
            val hdrs = buildMap<String, String> {
                v.headers?.toMultimap()?.forEach { (k, vals) ->
                    vals.firstOrNull()?.let { put(k, it) }
                }
            }
            val fmt = if (playUrl.contains(".m3u8", ignoreCase = true)) "hls" else "mp4"
            streams.add(
                MovieStream(
                    quality = v.quality.ifBlank { "Auto" },
                    streamUrl = playUrl,
                    downloadUrl = playUrl,
                    format = fmt,
                    headers = hdrs
                )
            )
            v.subtitleTracks.forEachIndexed { idx, t ->
                if (t.url.isNotBlank()) {
                    val lang = t.lang.ifBlank { "Sub" }
                    subs.add(
                        MovieSubtitle(
                            id = "${t.url.hashCode()}_$idx",
                            label = lang,
                            language = lang,
                            url = t.url,
                            source = source.name
                        )
                    )
                }
            }
        }
        val firstStream = streams.firstOrNull()
        MovieStreamResult(
            success = firstStream != null,
            server = source.name,
            title = "Episode",
            streamUrl = firstStream?.streamUrl.orEmpty(),
            downloadUrl = firstStream?.downloadUrl,
            quality = firstStream?.quality ?: "Auto",
            format = firstStream?.format ?: "mp4",
            streams = streams,
            subtitles = subs.distinctBy { it.url },
            headers = firstStream?.headers.orEmpty(),
            error = if (firstStream == null) "No playable stream URLs" else null
        )
    }

    suspend fun resolveStreams(
        serverId: String,
        title: String?,
        episode: Int,
        season: Int = 1,
        type: String = "tv"
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isBlank()) return@withContext null
        val allSources = getAllSources(serverId).filterIsInstance<AnimeCatalogueSource>()
        if (allSources.isEmpty()) return@withContext null
        val prioritizedSources = (allSources.filter { it.lang.equals("en", ignoreCase = true) } +
            allSources.filterNot { it.lang.equals("en", ignoreCase = true) }).distinct()

        val queries = listOfNotNull(
            cleanTitle,
            cleanTitle.split(Regex("[:\\-–]")).firstOrNull()?.trim()?.takeIf { it.length >= 2 && it != cleanTitle }
        ).distinct()

        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")
        val targetNorm = norm(cleanTitle)
        val isMovie = type.equals("movie", ignoreCase = true)

        for (source in prioritizedSources) {
            var hits: List<SAnime> = emptyList()
            for (q in queries) {
                hits = runCatching { source.getSearchAnime(1, q, AnimeFilterList()).animes }.getOrDefault(emptyList())
                if (hits.isNotEmpty()) break
            }
            if (hits.isEmpty()) continue

            val bestAnime = hits.maxByOrNull { cand ->
                val cn = norm(cand.title)
                when {
                    cn == targetNorm -> 100
                    cn.startsWith(targetNorm) || targetNorm.startsWith(cn) -> 75
                    cn.contains(targetNorm) || targetNorm.contains(cn) -> 50
                    else -> 10
                }
            } ?: continue

            val details = runCatching { source.getAnimeDetails(bestAnime) }.getOrDefault(bestAnime)
            val directEps = if (details.fetch_type == eu.kanade.tachiyomi.animesource.model.FetchType.Seasons) {
                emptyList()
            } else {
                runCatching { source.getEpisodeList(details) }.getOrDefault(emptyList())
            }
            val eps = if (directEps.isNotEmpty()) {
                directEps
            } else {
                val seasons = runCatching { source.getSeasonList(details) }.getOrDefault(emptyList())
                if (seasons.isNotEmpty()) {
                    val matchedSeason = seasons.firstOrNull { it.season_number.toInt() == season }
                        ?: seasons.firstOrNull { Regex("""\b0*$season\b""").containsMatchIn(it.title) }
                        ?: seasons.sortedBy { if (it.season_number > 0.0) it.season_number else Double.MAX_VALUE }
                            .getOrNull((season - 1).coerceAtLeast(0))
                        ?: seasons.first()
                    runCatching { source.getEpisodeList(matchedSeason) }.getOrDefault(emptyList())
                } else {
                    runCatching { source.getEpisodeList(bestAnime) }.getOrDefault(emptyList())
                }
            }
            if (eps.isEmpty()) continue

            val matchedEp = if (isMovie) {
                eps.firstOrNull { it.name.contains("movie", ignoreCase = true) || it.name.contains("full", ignoreCase = true) }
                    ?: eps.firstOrNull { it.episode_number == 1f || it.episode_number == 0f }
                    ?: eps.firstOrNull()
            } else {
                eps.firstOrNull { it.episode_number.toInt() == episode }
                    ?: eps.firstOrNull { Regex("""\b0*$episode\b""").containsMatchIn(it.name) }
                    ?: eps.sortedBy { if (it.episode_number > 0f) it.episode_number else Float.MAX_VALUE }
                        .getOrNull(episode - 1)
            } ?: continue

            val res = getVideoLinksForSource(source, matchedEp.url)
            if (res.success && res.streams.isNotEmpty()) return@withContext res
        }
        null
    }
}
