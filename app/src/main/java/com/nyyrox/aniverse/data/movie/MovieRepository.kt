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
    private const val LIST_DISK_TTL_MS = 60 * 60 * 1000L // 1 hour persistent disk cache
    private const val DETAILS_DISK_TTL_MS = 2 * 60 * 60 * 1000L // 2 hours persistent disk cache

    private fun readDiskList(cacheKey: String, fallbackType: String): List<MovieItem>? {
        val raw = com.nyyrox.aniverse.data.supabase.SupabaseLocalCache.getRawJson("mv_$cacheKey", LIST_DISK_TTL_MS)
            ?: return null
        val parsed = parseList(raw, fallbackType)
        return parsed.takeIf { it.isNotEmpty() }
    }

    private fun writeDiskRaw(cacheKey: String, raw: String?) {
        if (!raw.isNullOrBlank()) {
            com.nyyrox.aniverse.data.supabase.SupabaseLocalCache.putRawJson("mv_$cacheKey", raw)
        }
    }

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
            genreIds = genreIds,
            releaseDate = date.takeIf { it.isNotBlank() }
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
        val fbType = if (type == "tv") "tv" else "movie"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }
        readDiskList(cacheKey, fbType)?.let { disk ->
            cache[cacheKey] = disk
            return@withContext disk
        }

        val res = TmdbRepository.executeTmdbGet("/trending/$type/week", "page=$page")
        val items = parseList(res, fbType)
        if (items.isNotEmpty()) {
            cache[cacheKey] = items
            writeDiskRaw(cacheKey, res)
        }
        items
    }

    suspend fun getPopular(type: String = "movie", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "popular:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }
        readDiskList(cacheKey, type)?.let { disk ->
            cache[cacheKey] = disk
            return@withContext disk
        }

        val res = TmdbRepository.executeTmdbGet("/$type/popular", "page=$page")
        val items = parseList(res, type)
        if (items.isNotEmpty()) {
            cache[cacheKey] = items
            writeDiskRaw(cacheKey, res)
        }
        items
    }

    suspend fun getTopRated(type: String = "movie", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "top_rated:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }
        readDiskList(cacheKey, type)?.let { disk ->
            cache[cacheKey] = disk
            return@withContext disk
        }

        val res = TmdbRepository.executeTmdbGet("/$type/top_rated", "page=$page")
        val items = parseList(res, type)
        if (items.isNotEmpty()) {
            cache[cacheKey] = items
            writeDiskRaw(cacheKey, res)
        }
        items
    }

    suspend fun getNowPlaying(type: String = "movie", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "now_playing:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }
        readDiskList(cacheKey, type)?.let { disk ->
            cache[cacheKey] = disk
            return@withContext disk
        }

        val endpoint = if (type == "tv") "/tv/on_the_air" else "/movie/now_playing"
        val res = TmdbRepository.executeTmdbGet(endpoint, "page=$page")
        val items = parseList(res, type)
        if (items.isNotEmpty()) {
            cache[cacheKey] = items
            writeDiskRaw(cacheKey, res)
        }
        items
    }

    suspend fun getUpcoming(type: String = "movie", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "upcoming:$type:$page"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }
        if (type == "tv" || type == "movie") {
            readDiskList(cacheKey, type)?.filter { it.isUnreleased() }?.takeIf { it.isNotEmpty() }?.let { disk ->
                cache[cacheKey] = disk
                return@withContext disk
            }
        }

        val today = runCatching { java.time.LocalDate.now().toString() }.getOrDefault("2026-01-01")
        val items = when (type) {
            "tv" -> {
                val res = TmdbRepository.executeTmdbGet(
                    "/discover/tv",
                    "first_air_date.gte=$today&sort_by=popularity.desc&page=$page&include_adult=false"
                )
                parseList(res, "tv").also { if (it.isNotEmpty()) writeDiskRaw(cacheKey, res) }
            }
            "all" -> {
                val movRes = TmdbRepository.executeTmdbGet("/movie/upcoming", "page=$page")
                val tvRes = TmdbRepository.executeTmdbGet(
                    "/discover/tv",
                    "first_air_date.gte=$today&sort_by=popularity.desc&page=$page&include_adult=false"
                )
                val mov = parseList(movRes, "movie").filter { it.isUnreleased() }
                val tv = parseList(tvRes, "tv").filter { it.isUnreleased() }
                (mov + tv).distinctBy { "${it.type}:${it.id}" }
            }
            else -> {
                val res = TmdbRepository.executeTmdbGet("/movie/upcoming", "page=$page")
                parseList(res, "movie").filter { it.isUnreleased() }.also {
                    if (it.isNotEmpty()) writeDiskRaw(cacheKey, res)
                }
            }
        }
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

    suspend fun getPersonCredits(personId: Int): List<MovieItem> = withContext(Dispatchers.IO) {
        val cacheKey = "person_credits:$personId"
        @Suppress("UNCHECKED_CAST")
        (cache[cacheKey] as? List<MovieItem>)?.let { return@withContext it }

        val res = TmdbRepository.executeTmdbGet("/person/$personId/combined_credits", "")
            ?: return@withContext emptyList()
        try {
            val root = JSONObject(res)
            val combined = mutableListOf<Pair<Double, MovieItem>>()
            val seen = HashSet<String>()
            listOf("cast", "crew").forEach { key ->
                val arr = root.optJSONArray(key) ?: return@forEach
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val item = parseMovieItem(obj, obj.optString("media_type", "movie")) ?: continue
                    if (item.poster.isNullOrBlank()) continue
                    val dedupKey = "${item.type}:${item.id}"
                    if (seen.add(dedupKey)) {
                        val pop = obj.optDouble("popularity", 0.0)
                        combined.add(pop to item)
                    }
                }
            }
            val sorted = combined.sortedByDescending { it.first }.map { it.second }
            if (sorted.isNotEmpty()) cache[cacheKey] = sorted
            sorted
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getDetails(id: Int, type: String): MovieDetails? = withContext(Dispatchers.IO) {
        val cacheKey = "details:$type:$id"
        (cache[cacheKey] as? MovieDetails)?.let { return@withContext it }

        val query = "append_to_response=credits,videos,similar,external_ids,images&include_image_language=en,null&include_video_language=en,ja,null"
        val diskRaw = com.nyyrox.aniverse.data.supabase.SupabaseLocalCache.getRawJson("mv_$cacheKey", DETAILS_DISK_TTL_MS)
        val fromDisk = diskRaw != null
        val res = diskRaw ?: TmdbRepository.executeTmdbGet("/$type/$id", query) ?: return@withContext null
        if (!fromDisk) {
            writeDiskRaw(cacheKey, res)
        }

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
                        val sAirDate = sObj.optString("air_date", "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                        seasons.add(MovieSeason(sNum, sObj.optString("name", "Season $sNum"), epCount, sAirDate))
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
        "hdplay4u" to "HDPlay4u",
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
            onPartialResult: ((MovieStreamResult) -> Unit)? = null,
            anilistId: Int? = null,
            malId: Int? = null,
            kitsuId: Int? = null,
            audio: String? = null,
            animeEpisode: Int? = null
        ): MovieStreamResult?
    }

    private fun registeredDynamicProviders(mediaType: String? = null): List<MovieStreamProvider> {
        val excludedRegex = Regex("""(?i)\b(adult|nsfw|18\+|hentai|porn|xxx|erotic|jav|novel|manga|manhwa|manhua|comic|lightnovel|novelfull|mangadex|mangafire|asura|webtoon)\b""")
        val installed = com.nyyrox.aniverse.data.config.ZenkaiPluginManager
            .getInstalledMovieProviders(mediaType)
            .filter { ext ->
                ext.kind != com.nyyrox.aniverse.data.config.ExtensionKind.JS_NOVEL_PLUGIN &&
                    ext.kind != com.nyyrox.aniverse.data.config.ExtensionKind.JS_MANGA_PLUGIN &&
                    !excludedRegex.containsMatchIn("${ext.serverId} ${ext.name} ${ext.description}")
            }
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
                    onPartialResult: ((MovieStreamResult) -> Unit)?,
                    anilistId: Int?,
                    malId: Int?,
                    kitsuId: Int?,
                    audio: String?,
                    animeEpisode: Int?
                ): MovieStreamResult? {
                    return when (ext.kind) {
                        com.nyyrox.aniverse.data.config.ExtensionKind.STREMIO_ADDON ->
                            StremioAddonAdapter.resolveStreams(
                                addon = ext,
                                tmdbId = id,
                                type = type,
                                season = season,
                                episode = episode,
                                title = title,
                                imdbId = imdbId,
                                onPartialResult = onPartialResult,
                                anilistId = anilistId,
                                malId = malId,
                                kitsuId = kitsuId,
                                animeEpisode = animeEpisode
                            )
                        com.nyyrox.aniverse.data.config.ExtensionKind.JS_MOVIE_PROVIDER ->
                            com.nyyrox.aniverse.data.config.ZenkaiJsEngine.resolveMovieStreams(
                                plugin = ext,
                                tmdbId = id,
                                type = type,
                                season = season,
                                episode = episode,
                                title = title,
                                imdbId = imdbId,
                                onPartialResult = onPartialResult,
                                anilistId = anilistId,
                                malId = malId,
                                kitsuId = kitsuId,
                                audio = audio
                            )
                        com.nyyrox.aniverse.data.config.ExtensionKind.CS3_PLUGIN ->
                            com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.resolveStreams(
                                plugin = ext,
                                tmdbId = id,
                                type = type,
                                season = season,
                                episode = episode,
                                title = title,
                                year = year,
                                imdbId = imdbId,
                                onPartialResult = onPartialResult,
                                anilistId = anilistId,
                                malId = malId,
                                kitsuId = kitsuId,
                                audio = audio,
                                animeEpisode = animeEpisode
                            )
                        com.nyyrox.aniverse.data.config.ExtensionKind.ANIYOMI_EXT ->
                            com.nyyrox.aniverse.data.config.AniyomiRuntime.resolveStreams(
                                serverId = ext.serverId,
                                title = title,
                                episode = animeEpisode ?: episode,
                                season = season,
                                type = type
                            )
                        com.nyyrox.aniverse.data.config.ExtensionKind.JS_NOVEL_PLUGIN,
                        com.nyyrox.aniverse.data.config.ExtensionKind.JS_MANGA_PLUGIN -> null
                    }
                }
            }
        }
    }

    fun isTmdbDirectServerId(serverId: String?): Boolean {
        val norm = serverId?.lowercase()?.trim().orEmpty()
        if (norm in setOf(
                "moviebox", "hdplay4u", "vidrock", "fmftp", "fmftp_hi", "streamplay", "vaplayer",
                "hdhub4u", "moviesdrive", "bollyflix", "rogmovies", "vegamovies", "showbox",
                "cinejoy_light", "cinejoy_nebula", "cinejoy_solara", "cinejoy_polaris", "cno",
                "111477", "yastream", "vidzee", "movenerds", "cinevu"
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

    fun getMovieServers(
        id: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        includeExtensions: Boolean = true,
    ): List<MovieServerOption> {
        val isTv = type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)
        val isAnimeExplicit = type.equals("anime", ignoreCase = true)
        val pluginMgr = com.nyyrox.aniverse.data.config.ZenkaiPluginManager
        val directDecryptOn = pluginMgr.isDirectDecryptFirstEnabled()
        val hasShowboxToken = includeExtensions && pluginMgr.getShowboxToken().isNotBlank()
        val mappedAnilistId = com.nyyrox.aniverse.data.mapping.AniBridgeResolver.findAnilistIdForTmdb(id, season, type)
        val isAnimeMapped = mappedAnilistId != null && mappedAnilistId > 0
        val effectiveType = if (isAnimeMapped || isAnimeExplicit) "anime" else if (isTv) "series" else "movie"

        val vidzeeBase = pluginMgr.getEffectiveBaseUrl("vidzee") ?: "https://player.vidzee.wtf"
        val vidlinkBase = pluginMgr.getEffectiveBaseUrl("vidlink") ?: "https://vidlink.pro"
        val vidcoreBase = pluginMgr.getEffectiveBaseUrl("vidcore") ?: "https://vidcore.io"
        val vidfastBase = pluginMgr.getEffectiveBaseUrl("vidfast") ?: "https://vidfast.vc"

        val dynamicServers = if (includeExtensions) {
            registeredDynamicProviders(effectiveType).map { prov ->
                MovieServerOption(
                    id = prov.id,
                    label = prov.label,
                    tags = prov.tags,
                    isDirect = prov.isDirect,
                    embedUrl = prov.buildEmbedUrl(id, type, season, episode)
                )
            }
        } else {
            emptyList()
        }

        if (isAnimeMapped) {
            val animeBuiltins = buildList {
                if (com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.isMapped(mappedAnilistId!!)) {
                    add(
                        MovieServerOption(
                            id = "acdn",
                            label = "ACDN",
                            tags = listOf("Anime", "Multi-Audio", "Direct"),
                            isDirect = true
                        )
                    )
                }
                add(
                    MovieServerOption(
                        id = "flixcloud",
                        label = "FlixCloud",
                        tags = listOf("Anime", "HLS", "Fast"),
                        isDirect = true
                    )
                )
                add(
                    MovieServerOption(
                        id = "vidstream",
                        label = "Vidstream",
                        tags = listOf("Anime", "Sub / Dub"),
                        isDirect = true
                    )
                )
                add(
                    MovieServerOption(
                        id = "megaplay",
                        label = "MegaPlay",
                        tags = listOf("Anime", "Sub / Dub"),
                        isDirect = true
                    )
                )
            }
            val combinedAnime = dynamicServers + animeBuiltins
            val filteredAnime = combinedAnime.filter { opt ->
                pluginMgr.isPluginEnabledForType(opt.id, "anime")
            }
            return filteredAnime.ifEmpty { combinedAnime.take(1) }
        }

        val all = buildList {
            if (com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.isTmdbMapped(id, type)) {
                add(
                    MovieServerOption(
                        id = "acdn",
                        label = "ACDN",
                        tags = listOf("AnimeSalt", "Multi-Audio", "Direct"),
                        isDirect = true
                    )
                )
            }
            // Dynamic Layer 2 (QuickJS) & Layer 3 (Stremio HTTP) providers
            addAll(dynamicServers)
            val prefLang = com.nyyrox.aniverse.util.ZenkaiLocaleManager.currentLanguageCode.lowercase()
            val preferRegional = prefLang in setOf("hi", "ta", "te", "ml", "kn", "bn", "mr", "pa", "gu", "ur") ||
                java.util.Locale.getDefault().country.equals("IN", ignoreCase = true)

            val srvHdPlay4u = MovieServerOption("hdplay4u", "HDPlay4u", listOf("Multi-Audio", "1080p", "HLS"), isDirect = true)
            val srvHdHub4u = MovieServerOption("hdhub4u", "HDHub4u", listOf("IMDb", "Dual Audio", "4K"), isDirect = true)
            val srvVegaMovies = MovieServerOption("vegamovies", "VegaMovies", listOf("Hindi", "Dual Audio", "Fast"), isDirect = true)
            val srvBollyflix = MovieServerOption("bollyflix", "Bollyflix", listOf("Hindi", "Dual Audio"), isDirect = true)
            val srvMoviesDrive = MovieServerOption("moviesdrive", "MoviesDrive", listOf("IMDb", "4K", "Series"), isDirect = true)
            val srvStreamPlay = MovieServerOption("streamplay", "StreamPlay", listOf("MoveNerds", "VidRock", "VadaPav"), isDirect = true)
            val srvVaPlayer = MovieServerOption("vaplayer", "VaPlayer", listOf("Direct API", "MultiSub", "Fast"), isDirect = true)
            val srvFmFtp = MovieServerOption("fmftp", "FM FTP (English)", listOf("English", "Direct MKV", "1080p"), isDirect = true)
            val srvFmFtpHi = MovieServerOption("fmftp_hi", "FM FTP (Hindi)", listOf("Hindi", "Direct MP4", "1080p"), isDirect = true)
            val srvVidRock = MovieServerOption("vidrock", "VidRock", listOf("Multi Server", "HLS", "Fast"), isDirect = true)
            val srvRogMovies = MovieServerOption("rogmovies", "RogMovies", listOf("Multi-Audio", "Hindi", "CDN"), isDirect = true)
            val srvCinejoyLight = MovieServerOption("cinejoy_light", "Cinejoy Light", listOf("HLS", "Cinejoy"), isDirect = true)
            val srvCinejoyNebula = MovieServerOption("cinejoy_nebula", "Cinejoy Nebula", listOf("HLS", "Cinejoy"), isDirect = true)
            val srvCinejoySolara = MovieServerOption("cinejoy_solara", "Cinejoy Solara", listOf("HLS", "Cinejoy"), isDirect = true)
            val srvCinejoyPolaris = MovieServerOption("cinejoy_polaris", "Cinejoy Polaris", listOf("HLS", "Cinejoy"), isDirect = true)
            val srvCno = MovieServerOption("cno", "CNO", listOf("4K", "1080p", "HLS"), isDirect = true)
            val srv111477 = MovieServerOption("111477", "111477 (Remux)", listOf("4K", "1080p", "Direct"), isDirect = true)
            val srvYaStream = MovieServerOption("yastream", "YaStream", listOf("HLS", "Fast"), isDirect = true)
            val srvVidZee = MovieServerOption("vidzee", "VidZee", listOf("Multi-Audio", "Hindi", "Direct"), isDirect = true)
            val srvMoveNerds = MovieServerOption("movenerds", "MoveNerds", listOf("1080p", "HLS"), isDirect = true)
            val srvCinevu = MovieServerOption("cinevu", "Cinevu", listOf("4K", "Multi Server"), isDirect = true)

            if (preferRegional) {
                addAll(
                    listOf(
                        srvHdPlay4u, srvHdHub4u, srvVegaMovies, srvBollyflix,
                        srvMoviesDrive, srvFmFtp, srvFmFtpHi, srvVidRock, srvVidZee,
                        srvStreamPlay, srvVaPlayer, srvRogMovies, srvCno, srv111477,
                        srvYaStream, srvMoveNerds, srvCinevu,
                        srvCinejoyLight, srvCinejoyNebula, srvCinejoySolara, srvCinejoyPolaris
                    )
                )
            } else {
                addAll(
                    listOf(
                        srvMoviesDrive, srvHdHub4u, srvHdPlay4u, srvStreamPlay,
                        srvVaPlayer, srvFmFtp, srvFmFtpHi, srvVidRock, srvVidZee,
                        srv111477, srvYaStream, srvMoveNerds, srvCinevu,
                        srvVegaMovies, srvBollyflix, srvRogMovies, srvCno,
                        srvCinejoyLight, srvCinejoyNebula, srvCinejoySolara, srvCinejoyPolaris
                    )
                )
            }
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
        }
        val filtered = all.filter { opt ->
            pluginMgr.isPluginEnabledForType(opt.id, if (isTv) "series" else "movie")
        }
        return filtered.ifEmpty { all.take(1) }
    }

    /**
     * Resolves direct movie/series streams across native providers, Layer 2 QuickJS plugins,
     * Layer 3 Stremio HTTP addons, and hybrid AES/HTTP embed decryptors with progressive Stage 1 -> Stage 2 emission.
     */
    suspend fun fetchMovieStream(
        id: Int,
        type: String, // "movie", "tv", or "anime"
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        year: String? = null,
        dubId: String? = null,
        imdbId: String? = null,
        serverId: String = "moviebox",
        onPartialResult: ((MovieStreamResult) -> Unit)? = null,
        anilistId: Int? = null,
        malId: Int? = null,
        kitsuId: Int? = null,
        audio: String? = null,
        animeEpisode: Int? = null
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        val targetServer = serverId.lowercase()
        val aniBridgePair = if (anilistId == null || anilistId <= 0) {
            com.nyyrox.aniverse.data.mapping.AniBridgeResolver.findAnilistEpisodeForTmdb(id, season, episode, type)
        } else null
        val effAnilistId = anilistId?.takeIf { it > 0 } ?: aniBridgePair?.first
        val effAnimeEpisode = animeEpisode ?: aniBridgePair?.second

        // Dedicated Anime Servers via AniBridge mapping (ACDN, FlixCloud, Vidstream, MegaPlay)
        val animeServerType = when (targetServer) {
            "acdn", "animesalt-direct-dub" -> com.nyyrox.aniverse.data.extractor.ServerType.ACDN
            "flixcloud-2", "flixcloud-2-sub", "flixcloud-2-dub", "flixcloud2" -> com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD_2
            "flixcloud", "flixcloud-sub", "flixcloud-dub" -> com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD
            "vidstream", "vidstream-sub", "vidstream-dub" -> com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM
            "megaplay", "megaplay-sub", "megaplay-dub" -> com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY
            else -> null
        }
        if (animeServerType != null) {
            val aniId = effAnilistId ?: 0
            val aniEp = effAnimeEpisode ?: episode
            if (aniId > 0) {
                val wantDub = dubId.equals("dub", ignoreCase = true) || audio.equals("dub", ignoreCase = true)
                val res = runCatching {
                    com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolvePriorityStream(
                        anilistId = aniId,
                        episode = aniEp,
                        isDub = wantDub,
                        animeTitle = title ?: "",
                        preferredServer = animeServerType
                    )
                }.getOrNull()
                if (res != null && res.result.streamUrl.isNotBlank()) {
                    val dr = res.result
                    val fmt = if (dr.isHls) "hls" else "mp4"
                    val dubList = if (animeServerType == com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM ||
                        animeServerType == com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY
                    ) {
                        listOf(
                            MovieDub("sub", "Japanese (Sub)", !wantDub),
                            MovieDub("dub", "English (Dub)", wantDub)
                        )
                    } else emptyList()
                    return@withContext MovieStreamResult(
                        success = true,
                        server = dr.serverName.ifBlank { res.provider.name },
                        title = title ?: "",
                        streamUrl = dr.streamUrl,
                        quality = "Auto",
                        format = fmt,
                        headers = dr.headers,
                        dubs = dubList,
                        streams = listOf(
                            MovieStream(
                                quality = "Auto",
                                format = fmt,
                                streamUrl = dr.streamUrl,
                                downloadUrl = dr.streamUrl,
                                headers = dr.headers
                            )
                        ),
                        subtitles = dr.subtitles.map { st ->
                            MovieSubtitle(
                                id = st.id,
                                label = st.label,
                                language = st.language,
                                url = st.url,
                                source = st.source
                            )
                        }
                    )
                }
            } else if (animeServerType == com.nyyrox.aniverse.data.extractor.ServerType.ACDN) {
                val tmdbCand = com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.resolveTmdbCandidate(
                    tmdbId = id,
                    type = type,
                    season = season,
                    episode = episode,
                    fallbackTitle = title
                )
                if (tmdbCand != null) {
                    val dr = runCatching {
                        com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolveAnimeSaltCandidate(
                            candidate = tmdbCand,
                            animeTitle = title ?: ""
                        )
                    }.getOrNull()
                    if (dr != null && dr.streamUrl.isNotBlank()) {
                        val fmt = if (dr.isHls) "hls" else "mp4"
                        return@withContext MovieStreamResult(
                            success = true,
                            server = dr.serverName.ifBlank { "ACDN" },
                            title = title ?: "",
                            streamUrl = dr.streamUrl,
                            quality = "Auto",
                            format = fmt,
                            headers = dr.headers,
                            streams = listOf(
                                MovieStream(
                                    quality = "Auto",
                                    format = fmt,
                                    streamUrl = dr.streamUrl,
                                    downloadUrl = dr.streamUrl,
                                    headers = dr.headers
                                )
                            ),
                            subtitles = dr.subtitles.map { st ->
                                MovieSubtitle(
                                    id = st.id,
                                    label = st.label,
                                    language = st.language,
                                    url = st.url,
                                    source = st.source
                                )
                            }
                        )
                    }
                }
            }
            return@withContext MovieStreamResult(
                success = false,
                server = targetServer,
                title = title ?: "",
                streamUrl = "",
                quality = "Auto",
                error = "$targetServer anime stream unavailable for this episode. Try another anime server."
            )
        }

        // 0. Dynamic Layer 2 (QuickJS), Layer 3 (Stremio HTTP) & CloudStream .cs3 DEX providers
        registeredDynamicProviders().firstOrNull { it.id.equals(targetServer, ignoreCase = true) }?.let { dyn ->
            val dynRes = runCatching {
                dyn.resolve(id, type, season, episode, title, year, dubId, imdbId, onPartialResult, effAnilistId, malId, kitsuId, audio, effAnimeEpisode)
            }.getOrNull()
            if (dynRes != null) return@withContext dynRes
            return@withContext MovieStreamResult(
                success = false,
                server = dyn.label,
                title = title ?: "",
                streamUrl = "",
                quality = "Auto",
                error = "${dyn.label} returned no playable streams for this title. Check extension types/configuration or try another source."
            )
        }

        val directProviders = setOf(
            "hdplay4u", "vidrock", "fmftp", "fmftp_hi", "streamplay", "vaplayer",
            "hdhub4u", "moviesdrive", "bollyflix", "rogmovies", "vegamovies", "showbox",
            "cinejoy_light", "cinejoy_nebula", "cinejoy_solara", "cinejoy_polaris", "cno",
            "111477", "yastream", "vidzee", "movenerds", "cinevu"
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
                val nativeRes = kotlinx.coroutines.withTimeoutOrNull(22_000L) {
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

    suspend fun searchManualCandidates(
        serverId: String,
        query: String,
        type: String
    ): List<MovieManualCandidate> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val norm = serverId.trim().lowercase()
        val extMatch = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(norm)
        if (extMatch?.kind == com.nyyrox.aniverse.data.config.ExtensionKind.CS3_PLUGIN) {
            val cs3Hits = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.searchMatches(extMatch, clean, type)
            if (cs3Hits.isNotEmpty()) {
                return@withContext cs3Hits.map { m ->
                    MovieManualCandidate(
                        id = m.url,
                        title = m.title,
                        url = m.url,
                        year = m.year,
                        type = m.type,
                        posterUrl = m.posterUrl,
                        sourceServerId = norm
                    )
                }
            }
            return@withContext emptyList()
        }
        if (extMatch?.kind == com.nyyrox.aniverse.data.config.ExtensionKind.STREMIO_ADDON) {
            return@withContext ExtensionBrowseRepository.searchStrictExtensionMatches(norm, clean, type)
        }
        if (norm == "moviebox") {
            return@withContext MovieBoxResolver.searchManualCandidates(clean, type)
        }
        if (norm in setOf("bollyflix", "uhdmovies", "4khdhub", "hdhub4u", "moviesdrive", "moviesmod", "dudefilms", "rogmovies")) {
            return@withContext CloudStreamMovieProviders.searchManualCandidates(norm, clean, type)
        }

        // Universal TMDB multi-search fallback for ID-driven extensions (Stremio / Nuvio JS / StreamPlay / VaPlayer / Hybrid)
        val raw = TmdbRepository.executeTmdbGet("/search/multi", "query=${URLEncoder.encode(clean, "UTF-8")}&include_adult=false")
            ?: return@withContext emptyList()
        val results = runCatching { JSONObject(raw).optJSONArray("results") }.getOrNull() ?: return@withContext emptyList()
        val out = mutableListOf<MovieManualCandidate>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val mediaType = obj.optString("media_type").lowercase()
            if (mediaType !in listOf("movie", "tv")) continue
            val tId = obj.optInt("id", 0)
            if (tId <= 0) continue
            val tName = obj.optString("title").ifBlank { obj.optString("name") }.trim()
            if (tName.isBlank()) continue
            val yr = obj.optString("release_date").ifBlank { obj.optString("first_air_date") }.take(4).toIntOrNull()
            val poster = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }?.let { "https://image.tmdb.org/t/p/w342$it" }.orEmpty()
            out += MovieManualCandidate(
                id = "tmdb:$mediaType:$tId",
                title = tName,
                url = "",
                year = yr,
                type = mediaType,
                posterUrl = poster,
                sourceServerId = norm,
                tmdbId = tId
            )
            if (out.size >= 15) break
        }
        out
    }

    suspend fun resolveManualCandidate(
        candidate: MovieManualCandidate,
        fallbackTmdbId: Int,
        fallbackType: String,
        season: Int = 1,
        episode: Int = 1,
        dubId: String? = null,
        fallbackImdbId: String? = null,
        serverId: String,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        val norm = serverId.trim().lowercase()
        val ext = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(norm)
        if (ext != null && ext.kind == com.nyyrox.aniverse.data.config.ExtensionKind.CS3_PLUGIN && candidate.url.startsWith("http", ignoreCase = true)) {
            return@withContext com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.resolveFromCandidateUrl(
                plugin = ext,
                candidateUrl = candidate.url,
                candidateTitle = candidate.title,
                type = candidate.type.ifBlank { fallbackType },
                season = season,
                episode = episode,
                onPartialResult = onPartialResult
            )
        }
        if (ext != null && ext.kind == com.nyyrox.aniverse.data.config.ExtensionKind.STREMIO_ADDON && candidate.url.isNotBlank()) {
            return@withContext StremioAddonAdapter.resolveStreams(
                addon = ext,
                tmdbId = candidate.tmdbId ?: fallbackTmdbId,
                type = when (val rt = candidate.type.ifBlank { fallbackType }.lowercase()) {
                    "series", "anime" -> "tv"
                    else -> rt
                },
                season = season,
                episode = episode,
                title = candidate.title,
                imdbId = candidate.imdbId ?: fallbackImdbId,
                onPartialResult = onPartialResult,
                preferredVideoId = candidate.url
            ) ?: MovieStreamResult(
                success = false,
                server = ext.name,
                title = candidate.title,
                streamUrl = "",
                quality = "Auto",
                error = "${ext.name} found no playable links for \"${candidate.title}\"."
            )
        }
        if (norm == "moviebox" && candidate.id.isNotBlank() && candidate.tmdbId == null) {
            return@withContext MovieBoxResolver.resolveStream(
                tmdbId = fallbackTmdbId,
                type = candidate.type.ifBlank { fallbackType },
                season = season,
                episode = episode,
                title = candidate.title,
                year = candidate.year?.toString(),
                dubId = dubId,
                overrideSubjectId = candidate.id,
                overrideDetailPath = candidate.url.takeIf { it.isNotBlank() }
            )
        }
        if (norm in setOf("bollyflix", "uhdmovies", "4khdhub", "hdhub4u", "hdplay4u", "moviesdrive", "moviesmod", "dudefilms", "rogmovies") &&
            candidate.url.startsWith("http", ignoreCase = true)
        ) {
            val resolved = CloudStreamMovieProviders.resolveByServer(
                serverId = norm,
                tmdbId = candidate.tmdbId ?: fallbackTmdbId,
                type = candidate.type.ifBlank { fallbackType },
                season = season,
                episode = episode,
                title = candidate.title,
                imdbId = candidate.imdbId ?: fallbackImdbId,
                year = candidate.year?.toString(),
                onPartialResult = onPartialResult,
                overridePostUrl = candidate.url
            )
            return@withContext resolved ?: MovieStreamResult(
                success = false,
                server = serverId,
                title = candidate.title,
                streamUrl = "",
                quality = "Auto",
                error = "$serverId found no playable links for \"${candidate.title}\"."
            )
        }

        // Re-target ID-driven providers (TMDB/IMDb/Stremio/JS) with chosen TMDB candidate
        val targetTmdbId = candidate.tmdbId ?: fallbackTmdbId
        val targetType = candidate.type.ifBlank { fallbackType }
        var resolvedImdb = candidate.imdbId
        if (resolvedImdb.isNullOrBlank() && targetTmdbId > 0) {
            val extIds = TmdbRepository.executeTmdbGet("/$targetType/$targetTmdbId/external_ids")
            resolvedImdb = extIds?.let { runCatching { JSONObject(it).optString("imdb_id").takeIf { idStr -> idStr.startsWith("tt") } }.getOrNull() }
        }
        fetchMovieStream(
            id = targetTmdbId,
            type = targetType,
            season = season,
            episode = episode,
            title = candidate.title,
            year = candidate.year?.toString(),
            dubId = dubId,
            imdbId = resolvedImdb ?: fallbackImdbId,
            serverId = serverId,
            onPartialResult = onPartialResult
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
