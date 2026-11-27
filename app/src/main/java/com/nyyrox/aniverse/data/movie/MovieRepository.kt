package com.nyyrox.aniverse.data.movie

import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object MovieRepository {

    private const val STREAM_WORKER_BASE = "https://zenkaii.pages.dev"
    private const val BARRIER_TOKEN = "zenkai-barrier-apk-2026-v1"

    val MOVIE_GENRES = listOf(
        MovieGenre(28, "Action"),
        MovieGenre(12, "Adventure"),
        MovieGenre(16, "Animation"),
        MovieGenre(35, "Comedy"),
        MovieGenre(80, "Crime"),
        MovieGenre(99, "Documentary"),
        MovieGenre(18, "Drama"),
        MovieGenre(10751, "Family"),
        MovieGenre(14, "Fantasy"),
        MovieGenre(36, "History"),
        MovieGenre(27, "Horror"),
        MovieGenre(10402, "Music"),
        MovieGenre(9648, "Mystery"),
        MovieGenre(10749, "Romance"),
        MovieGenre(878, "Sci-Fi"),
        MovieGenre(53, "Thriller"),
        MovieGenre(10752, "War"),
        MovieGenre(37, "Western")
    )

    val allGenresMap: Map<Int, String> by lazy { (MOVIE_GENRES + TV_GENRES).associate { it.id to it.name } }

    val TV_GENRES = listOf(
        MovieGenre(10759, "Action & Adventure"),
        MovieGenre(16, "Animation"),
        MovieGenre(35, "Comedy"),
        MovieGenre(80, "Crime"),
        MovieGenre(99, "Documentary"),
        MovieGenre(18, "Drama"),
        MovieGenre(10751, "Family"),
        MovieGenre(10762, "Kids"),
        MovieGenre(9648, "Mystery"),
        MovieGenre(10764, "Reality"),
        MovieGenre(10765, "Sci-Fi & Fantasy"),
        MovieGenre(10768, "War & Politics"),
        MovieGenre(37, "Western")
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    private val cache = ConcurrentHashMap<String, Any>()

    private fun parseMovieItem(json: JSONObject, fallbackType: String = "movie"): MovieItem? {
        val id = json.optInt("id", 0)
        if (id <= 0) return null

        val mediaType = json.optString("media_type").ifBlank { fallbackType }
        if (mediaType != "movie" && mediaType != "tv") return null

        val title = json.optString("title").ifBlank { json.optString("name") }
        if (title.isBlank()) return null

        val poster = json.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
        val backdrop = json.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
        val date = json.optString("release_date").ifBlank { json.optString("first_air_date") }
        val year = if (date.length >= 4) date.substring(0, 4) else null
        val vote = json.optDouble("vote_average", 0.0).takeIf { it > 0.0 }
        val rating = vote?.let { Math.round(it * 10.0) / 10.0 }
        val overview = json.optString("overview")

        val genreIds = mutableListOf<Int>()
        val arr = json.optJSONArray("genre_ids")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                genreIds.add(arr.getInt(i))
            }
        }

        return MovieItem(
            id = id,
            type = mediaType,
            title = title,
            poster = poster,
            backdrop = backdrop,
            year = year,
            rating = rating,
            overview = overview,
            genreIds = genreIds
        )
    }

    private fun parseList(jsonStr: String?, fallbackType: String = "movie"): List<MovieItem> {
        if (jsonStr.isNullOrBlank()) return emptyList()
        val list = mutableListOf<MovieItem>()
        try {
            val root = JSONObject(jsonStr)
            val results = root.optJSONArray("results") ?: return emptyList()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val item = parseMovieItem(obj, fallbackType)
                if (item != null && item.poster != null) {
                    list.add(item)
                }
            }
        } catch (_: Exception) {}
        return list
    }

    suspend fun getTrending(type: String = "all", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "trending:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }

        val res = TmdbRepository.executeTmdbGet("/trending/$type/week", "page=$page")
        val items = parseList(res, if (type == "tv") "tv" else "movie")
        if (items.isNotEmpty()) cache[cacheKey] = items
        items
    }

    suspend fun getPopular(type: String = "movie", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "popular:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }

        val res = TmdbRepository.executeTmdbGet("/$type/popular", "page=$page")
        val items = parseList(res, type)
        if (items.isNotEmpty()) cache[cacheKey] = items
        items
    }

    suspend fun getTopRated(type: String = "movie", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "top_rated:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }

        val res = TmdbRepository.executeTmdbGet("/$type/top_rated", "page=$page")
        val items = parseList(res, type)
        if (items.isNotEmpty()) cache[cacheKey] = items
        items
    }

    suspend fun getNowPlaying(type: String = "movie", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "now_playing:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }

        val endpoint = if (type == "tv") "/tv/on_the_air" else "/movie/now_playing"
        val res = TmdbRepository.executeTmdbGet(endpoint, "page=$page")
        val items = parseList(res, type)
        if (items.isNotEmpty()) cache[cacheKey] = items
        items
    }

    suspend fun search(query: String, type: String = "multi", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val res = TmdbRepository.executeTmdbGet("/search/$type", "query=$encoded&page=$page&include_adult=false")
        parseList(res, if (type == "tv") "tv" else "movie")
    }

    suspend fun discover(
        type: String = "movie",
        genreId: Int? = null,
        year: String? = null,
        sortBy: String = "popularity.desc",
        page: Int = 1
    ): List<MovieItem> = withContext(Dispatchers.IO) {
        val qb = StringBuilder("sort_by=$sortBy&page=$page&include_adult=false")
        if (genreId != null) qb.append("&with_genres=$genreId")
        if (!year.isNullOrBlank()) {
            val yrParam = if (type == "tv") "first_air_date_year" else "primary_release_year"
            qb.append("&$yrParam=$year")
        }
        if (sortBy.startsWith("vote_average")) {
            qb.append("&vote_count.gte=300")
        }
        val res = TmdbRepository.executeTmdbGet("/discover/$type", qb.toString())
        parseList(res, type)
    }

    suspend fun getDetails(id: Int, type: String): MovieDetails? = withContext(Dispatchers.IO) {
        val cacheKey = "details:$type:$id"
        (cache[cacheKey] as? MovieDetails)?.let { return@withContext it }

        val query = "append_to_response=credits,videos,similar,external_ids,images&include_image_language=en,null&include_video_language=en,ja,null"
        val res = TmdbRepository.executeTmdbGet("/$type/$id", query) ?: return@withContext null

        try {
            val root = JSONObject(res)
            val title = root.optString("title").ifBlank { root.optString("name") }
            val poster = root.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
            val backdrop = root.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
            val date = root.optString("release_date").ifBlank { root.optString("first_air_date") }
            val year = if (date.length >= 4) date.substring(0, 4) else null
            val vote = root.optDouble("vote_average", 0.0).takeIf { it > 0.0 }
            val rating = vote?.let { Math.round(it * 10.0) / 10.0 }
            val overview = root.optString("overview")
            val tagline = root.optString("tagline").takeIf { it.isNotBlank() }
            val status = root.optString("status").takeIf { it.isNotBlank() }

            val runtime = root.optInt("runtime", 0).takeIf { it > 0 }
                ?: root.optJSONArray("episode_run_time")?.let { if (it.length() > 0) it.getInt(0) else null }

            // Genres
            val genres = mutableListOf<MovieGenre>()
            val gArr = root.optJSONArray("genres")
            if (gArr != null) {
                for (i in 0 until gArr.length()) {
                    val gObj = gArr.optJSONObject(i) ?: continue
                    genres.add(MovieGenre(gObj.getInt("id"), gObj.getString("name")))
                }
            }

            // Backdrops & Logo
            val backdrops = mutableListOf<String>()
            backdrop?.let { backdrops.add("https://image.tmdb.org/t/p/w1280$it") }
            val imagesObj = root.optJSONObject("images")
            val backdropsArr = imagesObj?.optJSONArray("backdrops")
            if (backdropsArr != null && backdropsArr.length() > 0) {
                for (i in 0 until backdropsArr.length()) {
                    val bObj = backdropsArr.optJSONObject(i) ?: continue
                    val fp = bObj.optString("file_path")
                    if (fp.isNotBlank()) {
                        val url = "https://image.tmdb.org/t/p/w1280$fp"
                        if (!backdrops.contains(url)) backdrops.add(url)
                    }
                }
            }

            var logoPath: String? = null
            val logosArr = imagesObj?.optJSONArray("logos")
            if (logosArr != null && logosArr.length() > 0) {
                for (i in 0 until logosArr.length()) {
                    val lObj = logosArr.optJSONObject(i) ?: continue
                    val fp = lObj.optString("file_path")
                    if (fp.isNotBlank() && !fp.endsWith(".svg", ignoreCase = true)) {
                        logoPath = fp
                        break
                    }
                }
            }

            // Videos & Trailers (Trailers -> Teasers -> Clips, official/English first)
            val sortedVideos = TmdbRepository.parseSortedYouTubeVideos(root.optJSONObject("videos"))
            val trailerKeys = sortedVideos.map { it.key }
            val trailerKey = trailerKeys.firstOrNull()

            // Seasons (for TV)
            val seasons = mutableListOf<MovieSeason>()
            val sArr = root.optJSONArray("seasons")
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val sObj = sArr.optJSONObject(i) ?: continue
                    val sNum = sObj.optInt("season_number", 0)
                    val epCount = sObj.optInt("episode_count", 0)
                    if (sNum > 0 && epCount > 0) {
                        seasons.add(MovieSeason(sNum, sObj.optString("name", "Season $sNum"), epCount))
                    }
                }
            }

            // Cast
            val cast = mutableListOf<MovieCast>()
            val creditsObj = root.optJSONObject("credits")
            val castArr = creditsObj?.optJSONArray("cast")
            if (castArr != null) {
                for (i in 0 until minOf(castArr.length(), 18)) {
                    val cObj = castArr.optJSONObject(i) ?: continue
                    val cId = cObj.optInt("id", 0)
                    val cName = cObj.optString("name")
                    val cChar = cObj.optString("character")
                    val cPhoto = cObj.optString("profile_path").takeIf { it.isNotBlank() && it != "null" }
                    if (cId > 0 && cName.isNotBlank()) {
                        cast.add(MovieCast(cId, cName, cChar, cPhoto))
                    }
                }
            }

            // Similar
            val similar = mutableListOf<MovieItem>()
            val simObj = root.optJSONObject("similar")
            val simArr = simObj?.optJSONArray("results")
            if (simArr != null) {
                for (i in 0 until minOf(simArr.length(), 15)) {
                    val sm = simArr.optJSONObject(i) ?: continue
                    val item = parseMovieItem(sm, type)
                    if (item != null && item.poster != null) similar.add(item)
                }
            }

            // External IDs (IMDb)
            val extObj = root.optJSONObject("external_ids")
            val imdbId = extObj?.optString("imdb_id")?.takeIf { it.isNotBlank() && it != "null" }
                ?: root.optString("imdb_id").takeIf { it.isNotBlank() && it != "null" }

            // Collection / Franchise (for movies)
            val collectionParts = mutableListOf<MovieItem>()
            val collObj = root.optJSONObject("belongs_to_collection")
            val collId = collObj?.optInt("id", 0) ?: 0
            if (collId > 0) {
                try {
                    val collRes = TmdbRepository.executeTmdbGet("/collection/$collId", "language=en-US")
                    if (!collRes.isNullOrBlank()) {
                        val cJson = JSONObject(collRes)
                        val pArr = cJson.optJSONArray("parts")
                        if (pArr != null) {
                            for (pIdx in 0 until pArr.length()) {
                                val pObj = pArr.optJSONObject(pIdx) ?: continue
                                val pItem = parseMovieItem(pObj, "movie")
                                if (pItem != null && pItem.poster != null) collectionParts.add(pItem)
                            }
                        }
                    }
                } catch (_: Exception) {}
            }

            val details = MovieDetails(
                id = id,
                type = type,
                title = title,
                poster = poster,
                backdrop = backdrop,
                year = year,
                rating = rating,
                overview = overview,
                tagline = tagline,
                runtime = runtime,
                status = status,
                genres = genres,
                logo = logoPath,
                trailerKey = trailerKey,
                trailerKeys = trailerKeys,
                videos = sortedVideos,
                backdrops = backdrops,
                seasons = seasons,
                cast = cast,
                similar = similar,
                collection = collectionParts,
                imdbId = imdbId
            )
            cache[cacheKey] = details
            details
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getEpisodes(id: Int, season: Int): List<MovieEpisode> = withContext(Dispatchers.IO) {
        val cacheKey = "episodes:$id:$season"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieEpisode>)?.let { return@withContext it }

        val res = TmdbRepository.executeTmdbGet("/tv/$id/season/$season") ?: return@withContext emptyList()
        val eps = mutableListOf<MovieEpisode>()
        try {
            val root = JSONObject(res)
            val arr = root.optJSONArray("episodes") ?: return@withContext emptyList()
            for (i in 0 until arr.length()) {
                val eObj = arr.optJSONObject(i) ?: continue
                val epNum = eObj.optInt("episode_number", i + 1)
                val epName = eObj.optString("name", "Episode $epNum")
                val epOverview = eObj.optString("overview")
                val still = eObj.optString("still_path").takeIf { it.isNotBlank() && it != "null" }
                val runtime = eObj.optInt("runtime", 0).takeIf { it > 0 }
                val airDate = eObj.optString("air_date").takeIf { it.isNotBlank() }
                eps.add(MovieEpisode(epNum, epName, epOverview, still, runtime, airDate))
            }
            if (eps.isNotEmpty()) cache[cacheKey] = eps
        } catch (_: Exception) {}
        eps
    }

    data class AnimeTmdbTarget(
        val tmdbId: Int,
        val tmdbType: String,
        val season: Int,
        val episode: Int,
        val imdbId: String?
    )

    val ANIME_TMDB_DIRECT_SERVERS: List<Pair<String, String>> = listOf(
        "moviebox" to "MovieBox",
        "uhdmovies" to "UHDMovies",
        "4khdhub" to "4KHDHub",
        "streamplay" to "StreamPlay",
        "vaplayer" to "VaPlayer",
        "hdhub4u" to "HDHub4u",
        "moviesdrive" to "MoviesDrive",
        "moviesmod" to "MoviesMod",
        "dudefilms" to "DudeFilms",
        "bollyflix" to "Bollyflix",
        "rogmovies" to "RogMovies"
    )

    fun getDownloadDirectServers(id: Int = 0, type: String = "movie"): List<Pair<String, String>> {
        val out = LinkedHashMap<String, Pair<String, String>>()
        ANIME_TMDB_DIRECT_SERVERS.forEach { (k, label) ->
            out[k.lowercase()] = k to label
        }
        if (com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getShowboxToken().isNotBlank()) {
            out["showbox"] = "showbox" to "ShowBox (4K)"
        }
        registeredDynamicProviders()
            .filter { it.isDirect }
            .forEach { prov ->
                val norm = prov.id.lowercase()
                if (!out.containsKey(norm)) {
                    out[norm] = prov.id to prov.label
                }
            }
        return out.values.toList()
    }

    interface MovieStreamProvider {
        val id: String
        val label: String
        val tags: List<String>
        val isDirect: Boolean
        fun buildEmbedUrl(id: Int, type: String, season: Int, episode: Int): String = ""
        suspend fun resolve(
            id: Int,
            type: String,
            season: Int,
            episode: Int,
            title: String?,
            year: String?,
            dubId: String?,
            imdbId: String?,
            onPartialResult: ((MovieStreamResult) -> Unit)? = null
        ): MovieStreamResult?
    }

    private fun registeredDynamicProviders(): List<MovieStreamProvider> {
        val installed = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getInstalledMovieProviders()
        return installed.map { ext ->
            object : MovieStreamProvider {
                override val id: String = ext.serverId
                override val label: String = ext.name
                override val tags: List<String> = listOfNotNull(
                    ext.kind.badge,
                    ext.version.takeIf { it.isNotBlank() }?.let { "v$it" }
                )
                override val isDirect: Boolean = true
                override suspend fun resolve(
                    id: Int,
                    type: String,
                    season: Int,
                    episode: Int,
                    title: String?,
                    year: String?,
                    dubId: String?,
                    imdbId: String?,
                    onPartialResult: ((MovieStreamResult) -> Unit)?
                ): MovieStreamResult? {
                    return when (ext.kind) {
                        com.nyyrox.aniverse.data.config.ExtensionKind.STREMIO_ADDON ->
                            StremioAddonAdapter.resolveStreams(ext, id, type, season, episode, title, imdbId, onPartialResult)
                        com.nyyrox.aniverse.data.config.ExtensionKind.JS_MOVIE_PROVIDER ->
                            com.nyyrox.aniverse.data.config.ZenkaiJsEngine.resolveMovieStreams(ext, id, type, season, episode, title, imdbId, onPartialResult)
                        com.nyyrox.aniverse.data.config.ExtensionKind.JS_NOVEL_PLUGIN -> null
                    }
                }
            }
        }
    }

    fun isTmdbDirectServerId(serverId: String?): Boolean {
        val norm = serverId?.lowercase()?.trim().orEmpty()
        if (norm in setOf(
                "moviebox", "uhdmovies", "4khdhub", "streamplay", "vaplayer",
                "hdhub4u", "moviesdrive", "moviesmod", "dudefilms", "bollyflix", "rogmovies", "showbox"
            )
        ) return true
        return com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(norm) != null
    }

    suspend fun resolveAnimeTmdbTarget(
        anilistId: Int,
        episode: Int,
        title: String,
        year: Int? = null,
        format: String? = null
    ): AnimeTmdbTarget? {
        val res = CloudStreamMovieProviders.resolveAnimeTmdbImdb(anilistId, episode, title, year, format) ?: return null
        return AnimeTmdbTarget(res.tmdbId, res.tmdbType, res.season, res.episode, res.imdbId)
    }

    fun getMovieServers(id: Int, type: String, season: Int = 1, episode: Int = 1): List<MovieServerOption> {
        val isTv = type.equals("tv", ignoreCase = true)
        val pluginMgr = com.nyyrox.aniverse.data.config.ZenkaiPluginManager
        val directDecryptOn = pluginMgr.isDirectDecryptFirstEnabled()
        val hasShowboxToken = pluginMgr.getShowboxToken().isNotBlank()

        val vidzeeBase = pluginMgr.getEffectiveBaseUrl("vidzee") ?: "https://player.vidzee.wtf"
        val vidlinkBase = pluginMgr.getEffectiveBaseUrl("vidlink") ?: "https://vidlink.pro"
        val vidcoreBase = pluginMgr.getEffectiveBaseUrl("vidcore") ?: "https://vidcore.io"
        val vidfastBase = pluginMgr.getEffectiveBaseUrl("vidfast") ?: "https://vidfast.vc"

        val dynamicServers = registeredDynamicProviders().map { prov ->
            MovieServerOption(
                id = prov.id,
                label = prov.label,
                tags = prov.tags,
                isDirect = prov.isDirect,
                embedUrl = prov.buildEmbedUrl(id, type, season, episode)
            )
        }

        val all = buildList {
            // Dynamic Layer 2 (QuickJS) & Layer 3 (Stremio HTTP) providers
            addAll(dynamicServers)
            add(
                MovieServerOption(
                    id = "moviebox",
                    label = "MovieBox",
                    tags = listOf("Direct", "Multi audio"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "uhdmovies",
                    label = "UHDMovies",
                    tags = listOf("4K/2K", "HDR", "5.1 Audio"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "4khdhub",
                    label = "4KHDHub",
                    tags = listOf("4K HDR", "Atmos/5.1", "Dual Audio"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "streamplay",
                    label = "StreamPlay",
                    tags = listOf("MoveNerds", "VidRock", "VadaPav"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "vaplayer",
                    label = "VaPlayer",
                    tags = listOf("Direct API", "MultiSub", "Fast"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "hdhub4u",
                    label = "HDHub4u",
                    tags = listOf("IMDb", "Dual Audio", "4K"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "moviesdrive",
                    label = "MoviesDrive",
                    tags = listOf("IMDb", "4K", "Series"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "moviesmod",
                    label = "MoviesMod",
                    tags = listOf("4K", "1080p", "Direct"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "dudefilms",
                    label = "DudeFilms",
                    tags = listOf("Dual Audio", "Multi Audio"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "bollyflix",
                    label = "Bollyflix",
                    tags = listOf("Hindi", "Dual Audio"),
                    isDirect = true
                )
            )
            add(
                MovieServerOption(
                    id = "rogmovies",
                    label = "RogMovies",
                    tags = listOf("Dual Audio", "Hindi", "CDN"),
                    isDirect = true
                )
            )
            if (hasShowboxToken) {
                add(
                    MovieServerOption(
                        id = "showbox",
                        label = "ShowBox (FebBox)",
                        tags = listOf("4K HDR", "Token Active"),
                        isDirect = true
                    )
                )
            }
            add(
                MovieServerOption(
                    id = "vidlink",
                    label = "Iron Man (4K)",
                    tags = if (directDecryptOn) listOf("Direct Decrypt", "4K", "Subtitles") else listOf("Multi audio", "4K"),
                    isDirect = false,
                    embedUrl = if (isTv) "$vidlinkBase/tv/$id/$season/$episode" else "$vidlinkBase/movie/$id"
                )
            )
            add(
                MovieServerOption(
                    id = "vidzee",
                    label = "Captain America",
                    tags = if (directDecryptOn) listOf("Direct Decrypt", "Multi audio") else listOf("Multi audio"),
                    isDirect = false,
                    embedUrl = if (isTv) "$vidzeeBase/embed/tv/$id/$season/$episode?lang=en" else "$vidzeeBase/embed/movie/$id?lang=en"
                )
            )
            add(
                MovieServerOption(
                    id = "vidup",
                    label = "Thor",
                    tags = listOf("1080p"),
                    isDirect = false,
                    embedUrl = if (isTv) "https://vidup.to/tv/$id/$season/$episode?server=zenith" else "https://vidup.to/movie/$id?server=zenith"
                )
            )
            add(
                MovieServerOption(
                    id = "vidcore",
                    label = "Hulk",
                    tags = if (directDecryptOn) listOf("Direct Decrypt", "HD") else listOf("HD"),
                    isDirect = false,
                    embedUrl = if (isTv) "$vidcoreBase/tv/$id/$season/$episode?server=Crystal&autoPlay=true" else "$vidcoreBase/movie/$id?server=Crystal&autoPlay=true"
                )
            )
            add(
                MovieServerOption(
                    id = "vidsrc-ru",
                    label = "Black Widow",
                    tags = listOf("Multi"),
                    isDirect = false,
                    embedUrl = if (isTv) "https://vidsrcme.ru/embed/tv/$id/$season/$episode" else "https://vidsrcme.ru/embed/movie/$id"
                )
            )
            add(
                MovieServerOption(
                    id = "vidfast",
                    label = "Hawkeye",
                    tags = if (directDecryptOn) listOf("Direct Decrypt", "4K") else listOf("4K", "Fast"),
                    isDirect = false,
                    embedUrl = if (isTv) "$vidfastBase/tv/$id/$season/$episode" else "$vidfastBase/movie/$id"
                )
            )
            add(
                MovieServerOption(
                    id = "vidsrc-su",
                    label = "Spider-Man",
                    tags = listOf("HD"),
                    isDirect = false,
                    embedUrl = if (isTv) "https://vidsrc.su/embed/tv/$id/$season/$episode" else "https://vidsrc.su/embed/movie/$id"
                )
            )
            add(
                MovieServerOption(
                    id = "cinesrc",
                    label = "Doctor Strange",
                    tags = listOf("HD"),
                    isDirect = false,
                    embedUrl = if (isTv) "https://cinesrc.st/embed/tv/$id/$season/$episode" else "https://cinesrc.st/embed/movie/$id"
                )
            )
            add(
                MovieServerOption(
                    id = "primesrc",
                    label = "Black Panther",
                    tags = listOf("HD"),
                    isDirect = false,
                    embedUrl = if (isTv) "https://primesrc.me/embed/tv?tmdb=$id&season=$season&episode=$episode&fallback=false&serverOrder=PrimeVid,Voe,Dood" else "https://primesrc.me/embed/movie?tmdb=$id"
                )
            )
        }
        val filtered = all.filter { opt ->
            pluginMgr.isPluginEnabled(opt.id)
        }
        return filtered.ifEmpty { all.take(1) }
    }

    /**
     * Resolves direct movie/series streams across native providers, Layer 2 QuickJS plugins,
     * Layer 3 Stremio HTTP addons, and hybrid AES/HTTP embed decryptors with progressive Stage 1 -> Stage 2 emission.
     */
    suspend fun fetchMovieStream(
        id: Int,
        type: String, // "movie" or "tv"
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        year: String? = null,
        dubId: String? = null,
        imdbId: String? = null,
        serverId: String = "moviebox",
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        val targetServer = serverId.lowercase()

        // 0. Dynamic Layer 2 (QuickJS) & Layer 3 (Stremio HTTP) providers
        registeredDynamicProviders().firstOrNull { it.id.equals(targetServer, ignoreCase = true) }?.let { dyn ->
            val dynRes = runCatching {
                dyn.resolve(id, type, season, episode, title, year, dubId, imdbId, onPartialResult)
            }.getOrNull()
            if (dynRes != null) return@withContext dynRes
            return@withContext MovieStreamResult(
                success = false,
                server = dyn.label,
                title = title ?: "",
                streamUrl = "",
                quality = "Auto",
                error = "${dyn.label} returned no playable streams for this title. If this is a Stremio addon, make sure it supports streaming (not just catalogs/metadata)."
            )
        }

        val directProviders = setOf(
            "uhdmovies", "4khdhub", "streamplay", "vaplayer",
            "hdhub4u", "moviesdrive", "moviesmod", "dudefilms",
            "bollyflix", "rogmovies", "showbox"
        )
        if (targetServer in directProviders) {
            val direct = runCatching {
                CloudStreamMovieProviders.resolveByServer(
                    serverId = targetServer,
                    tmdbId = id,
                    type = type,
                    season = season,
                    episode = episode,
                    title = title,
                    imdbId = imdbId,
                    year = year,
                    onPartialResult = onPartialResult
                )
            }.getOrNull()
            return@withContext direct ?: MovieStreamResult(
                success = false,
                server = targetServer,
                title = title ?: "",
                streamUrl = "",
                quality = "Auto",
                error = "$targetServer stream unavailable for this title. Try another server."
            )
        }

        if (targetServer in setOf("vidlink", "vidfast", "vidcore", "vidzee") &&
            com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isDirectDecryptFirstEnabled()
        ) {
            val directEmbed = runCatching {
                CloudStreamMovieProviders.resolveEmbedDirect(
                    serverId = targetServer,
                    tmdbId = id,
                    type = type,
                    season = season,
                    episode = episode,
                    title = title,
                    imdbId = imdbId,
                    year = year
                )
            }.getOrNull()
            if (directEmbed != null && directEmbed.success && directEmbed.streamUrl.isNotBlank()) {
                return@withContext directEmbed
            }
            return@withContext MovieStreamResult(
                success = false,
                server = targetServer,
                title = title ?: "",
                streamUrl = "",
                quality = "Auto",
                error = "Direct decrypt unavailable for $targetServer — switching to sniffer"
            )
        }

        // 1. Native on-device MovieBox resolver (capped at 12s so fallback triggers promptly)
        if (com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("moviebox")) {
            try {
                val nativeRes = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    MovieBoxResolver.resolveStream(
                        tmdbId = id,
                        type = type,
                        season = season,
                        episode = episode,
                        title = title,
                        year = year,
                        dubId = dubId
                    )
                }
                if (nativeRes != null && nativeRes.success && nativeRes.streamUrl.isNotBlank()) {
                    android.util.Log.d("MovieRepository", "Native MovieBox stream resolved successfully: ${nativeRes.quality}")
                    return@withContext nativeRes
                }
            } catch (e: Exception) {
                android.util.Log.w("MovieRepository", "Native MovieBox resolve exception: ${e.message}")
            }
        }

        // 2. Fallback to stream proxy worker if needed
        val qb = StringBuilder("id=$id&type=$type&s=$season&e=$episode")
        if (!title.isNullOrBlank()) qb.append("&title=").append(URLEncoder.encode(title, "UTF-8"))
        if (!year.isNullOrBlank()) qb.append("&year=").append(URLEncoder.encode(year, "UTF-8"))
        if (!dubId.isNullOrBlank()) qb.append("&dub=").append(URLEncoder.encode(dubId, "UTF-8"))
        if (!imdbId.isNullOrBlank()) qb.append("&imdb=").append(URLEncoder.encode(imdbId, "UTF-8"))

        val url = "$STREAM_WORKER_BASE/api/movies/stream?$qb"

        try {
            val req = Request.Builder()
                .url(url)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Zenkai/1.0.5")
                .addHeader("X-Zenkai-Barrier", BARRIER_TOKEN)
                .build()

            val quickClient = httpClient.newBuilder()
                .connectTimeout(2500, TimeUnit.MILLISECONDS)
                .readTimeout(2500, TimeUnit.MILLISECONDS)
                .build()

            quickClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body.string()
                if (resp.isSuccessful) {
                    val json = JSONObject(bodyStr)
                    if (json.optBoolean("success", false)) {
                        return@withContext parseWorkerStreamJson(json, title)
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 3. Easiest IMDb JSON cascade fallback (HDHub4u -> MoviesDrive -> Bollyflix -> RogMovies)
        val easyFallback = runCatching {
            CloudStreamMovieProviders.resolveEasyFallback(
                tmdbId = id,
                type = type,
                season = season,
                episode = episode,
                title = title,
                imdbId = imdbId,
                year = year
            )
        }.getOrNull()
        if (easyFallback != null && easyFallback.success && easyFallback.streamUrl.isNotBlank()) {
            return@withContext easyFallback
        }

        MovieStreamResult(
            success = false,
            server = "moviebox",
            title = title ?: "",
            streamUrl = "",
            quality = "Auto",
            error = "Direct streams unavailable for this title. Switching server..."
        )
    }

    private fun parseWorkerStreamJson(json: JSONObject, title: String?): MovieStreamResult {

                fun fixUrl(u: String?): String {
                    if (u.isNullOrBlank()) return ""
                    var clean = if (u.startsWith("http://") || u.startsWith("https://")) u else "$STREAM_WORKER_BASE$u"
                    if (clean.contains("/proxy?url=")) {
                        try {
                            val encodedParam = clean.substringAfter("/proxy?url=").substringBefore("&")
                            val decoded = java.net.URLDecoder.decode(encodedParam, "UTF-8")
                            if (decoded.startsWith("http")) clean = decoded
                        } catch (_: Exception) {}
                    }
                    return clean
                }

                val server = json.optString("server", "moviebox")
                val streamTitle = json.optString("title", title ?: "")
                val rawBestUrl = json.optString("rawStreamUrl")
                val streamUrl = if (rawBestUrl.startsWith("http")) rawBestUrl else fixUrl(json.optString("streamUrl"))
                val downloadUrl = if (rawBestUrl.startsWith("http")) rawBestUrl else fixUrl(json.optString("downloadUrl")).takeIf { it.isNotBlank() }
                val quality = json.optString("quality", "1080p")
                val format = json.optString("format", "mp4")
                val duration = json.optDouble("duration", 0.0).takeIf { it > 0.0 }

                // Dubs
                val dubs = mutableListOf<MovieDub>()
                val dubsArr = json.optJSONArray("dubs")
                if (dubsArr != null) {
                    for (i in 0 until dubsArr.length()) {
                        val dObj = dubsArr.optJSONObject(i) ?: continue
                        val dId = dObj.optString("id")
                        val dLabel = dObj.optString("label")
                        val dSel = dObj.optBoolean("selected", false)
                        if (dId.isNotBlank() && dLabel.isNotBlank()) {
                            dubs.add(MovieDub(dId, dLabel, dSel))
                        }
                    }
                }

                // Streams
                val streams = mutableListOf<MovieStream>()
                val streamsArr = json.optJSONArray("streams")
                if (streamsArr != null) {
                    for (i in 0 until streamsArr.length()) {
                        val sObj = streamsArr.optJSONObject(i) ?: continue
                        val sQual = sObj.optString("quality", "1080p")
                        val sRes = sObj.optInt("resolutionNum", 0).takeIf { it > 0 }
                        val sFmt = sObj.optString("format", "mp4")
                        val sSize = sObj.optLong("size", 0L).takeIf { it > 0L }
                        val sSizeLabel = sObj.optString("sizeLabel").takeIf { it.isNotBlank() }
                        val sDur = sObj.optDouble("duration", 0.0).takeIf { it > 0.0 }
                        val rawUrl = sObj.optString("url")
                        val sUrl = if (rawUrl.startsWith("http")) rawUrl else fixUrl(sObj.optString("streamUrl"))
                        val sDlUrl = if (rawUrl.startsWith("http")) rawUrl else fixUrl(sObj.optString("downloadUrl"))
                        val sDlName = sObj.optString("downloadFileName").takeIf { it.isNotBlank() }

                        if (sUrl.isNotBlank()) {
                            streams.add(
                                MovieStream(
                                    quality = sQual,
                                    resolutionNum = sRes,
                                    format = sFmt,
                                    size = sSize,
                                    sizeLabel = sSizeLabel,
                                    duration = sDur,
                                    streamUrl = sUrl,
                                    downloadUrl = sDlUrl,
                                    downloadFileName = sDlName
                                )
                            )
                        }
                    }
                }

                // Subtitles
                val subtitles = mutableListOf<MovieSubtitle>()
                val subsArr = json.optJSONArray("subtitles")
                if (subsArr != null) {
                    for (i in 0 until subsArr.length()) {
                        val subObj = subsArr.optJSONObject(i) ?: continue
                        val subId = subObj.optString("id", "sub-$i")
                        val subLabel = subObj.optString("label", "English")
                        val subLang = subObj.optString("language").ifBlank { subObj.optString("lang", "en") }
                        val subUrl = fixUrl(subObj.optString("url"))
                        if (subUrl.isNotBlank()) {
                            val normLang = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(subLang.ifBlank { subLabel })
                            subtitles.add(MovieSubtitle(subId, subLabel, normLang, subUrl, source = server))
                        }
                    }
                }

                return parseWorkerStreamJsonOutcome(
                    server = server,
                    streamTitle = streamTitle,
                    streamUrl = streamUrl,
                    downloadUrl = downloadUrl,
                    quality = quality,
                    format = format,
                    duration = duration,
                    dubs = dubs,
                    streams = streams,
                    subtitles = subtitles
                )
    }

    private fun parseWorkerStreamJsonOutcome(
        server: String,
        streamTitle: String,
        streamUrl: String,
        downloadUrl: String?,
        quality: String,
        format: String,
        duration: Double?,
        dubs: List<MovieDub>,
        streams: List<MovieStream>,
        subtitles: List<MovieSubtitle>
    ): MovieStreamResult = MovieStreamResult(
        success = true,
        server = server,
        title = streamTitle,
        streamUrl = streamUrl,
        downloadUrl = downloadUrl,
        quality = quality,
        format = format,
        duration = duration,
        dubs = dubs,
        streams = streams,
        subtitles = subtitles
    )
}
