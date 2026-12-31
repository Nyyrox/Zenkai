package com.nyyrox.aniverse.data

import com.nyyrox.aniverse.data.manga.MangaCard
import com.nyyrox.aniverse.data.manga.MangaHome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class AniListRepository {
    private val client: OkHttpClient
        get() = sharedClient

    private val anibridgeCache = ConcurrentHashMap<Int, Int>() // tmdbId → anilistId (-1 = none)

    private data class CachedEntry<T>(val value: T, val storedAtMs: Long)

    companion object {
        private const val API_URL = "https://graphql.anilist.co"
        private const val ANILIST_VERCEL_PROXY = "https://aniversee.vercel.app/api/anilist"
        private const val ANILIST_ZENKAI_PROXY = "https://zenkai.cfd/api/anilist"
        private const val TMDB_VERCEL = "https://aniversee.vercel.app/api/tmdb"
        private const val ANIMAP_BASE = "https://animap.id/api/map/tmdb"
        private const val TMDB_IMG = "https://image.tmdb.org/t/p"
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private const val MIN_REQUEST_SPACING_MS = 110L
        private val vercelAniSkipUntilMs = AtomicLong(0L)
        private val zenkaiAniSkipUntilMs = AtomicLong(0L)

        private val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }

        private val requestGate = Semaphore(2)
        private val lastRequestAtMs = AtomicLong(0L)
        private val rateLimitedUntilMs = AtomicLong(0L)
        private val detailCache = ConcurrentHashMap<Int, CachedEntry<Anime>>()
        private val searchCache = ConcurrentHashMap<String, CachedEntry<List<Anime>>>()
        private val listCache = ConcurrentHashMap<String, CachedEntry<List<Anime>>>()

        private val defaultInstance by lazy { AniListRepository() }

        suspend fun fetchMangaDetails(title: String? = null, anilistId: Int? = null): JSONObject? =
            defaultInstance.fetchMangaDetails(title, anilistId)

        suspend fun fetchMangaHome(): MangaHome =
            defaultInstance.fetchMangaHome()

        suspend fun searchManga(query: String, page: Int = 1): List<MangaCard> =
            defaultInstance.searchManga(query, page)
    }

    private suspend fun post(query: String, variables: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.IO) {
            val payloadStr = JSONObject()
                .put("query", query)
                .put("variables", variables)
                .toString()

            val nowProxy = System.currentTimeMillis()
            val proxyCandidates = listOf(
                Triple(ANILIST_VERCEL_PROXY, vercelAniSkipUntilMs, false),
                Triple(ANILIST_ZENKAI_PROXY, zenkaiAniSkipUntilMs, true)
            )
            for ((proxyUrl, skipAt, useBarrier) in proxyCandidates) {
                if (nowProxy < skipAt.get()) continue
                val hit = runCatching {
                    val req = Request.Builder()
                        .url(proxyUrl)
                        .post(payloadStr.toRequestBody("application/json".toMediaType()))
                        .addHeader("Accept", "application/json")
                        .addHeader("Content-Type", "application/json")
                        .addHeader("User-Agent", "Zenkai/1.6.5 (Android; Mobile)")
                        .apply {
                            if (useBarrier) {
                                addHeader("X-Zenkai-Barrier", "zenkai-barrier-apk-2026-v1")
                                addHeader("X-Zenkai-Client", "Zenkai-Android-v1.6.5")
                            }
                        }
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val raw = resp.body.string()
                            if (raw.trimStart().startsWith("{")) {
                                val json = JSONObject(raw)
                                if (json.has("data") && !json.isNull("data")) return@use json
                            }
                        } else if (resp.code == 403 || resp.code == 404 || resp.code == 405) {
                            skipAt.set(System.currentTimeMillis() + 10 * 60_000L)
                        }
                        null
                    }
                }.getOrNull()
                if (hit != null) return@withContext hit
            }

            var lastError: Throwable? = null
            val backoffMs = longArrayOf(650L, 1500L, 2800L)

            for (attempt in 0..backoffMs.size) {
                val now = System.currentTimeMillis()
                val cooldownWait = (rateLimitedUntilMs.get() - now).coerceIn(0L, 4_000L)
                if (cooldownWait > 0L) {
                    delay(cooldownWait)
                }

                val result = requestGate.withPermit {
                    val prev = lastRequestAtMs.get()
                    val elapsed = System.currentTimeMillis() - prev
                    if (elapsed in 0 until MIN_REQUEST_SPACING_MS) {
                        delay(MIN_REQUEST_SPACING_MS - elapsed)
                    }
                    lastRequestAtMs.set(System.currentTimeMillis())

                    val body = payloadStr.toRequestBody("application/json".toMediaType())
                    val request = Request.Builder()
                        .url(API_URL)
                        .post(body)
                        .addHeader("Accept", "application/json")
                        .addHeader("Content-Type", "application/json")
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                        .addHeader("Origin", "https://anilist.co")
                        .addHeader("Referer", "https://anilist.co/")
                        .build()

                    try {
                        client.newCall(request).execute().use { response ->
                            val raw = response.body.string()
                            if (response.code == 429 || response.code in 500..599) {
                                val retryAfterSec = response.header("Retry-After")?.trim()?.toLongOrNull()
                                val waitMs = if (retryAfterSec != null && retryAfterSec in 1..6) {
                                    retryAfterSec * 1000L
                                } else {
                                    backoffMs.getOrElse(attempt) { 2800L }
                                }
                                if (response.code == 429) {
                                    rateLimitedUntilMs.set(System.currentTimeMillis() + minOf(waitMs, 4_000L))
                                }
                                Result.failure<JSONObject>(
                                    AniListHttpRetryableException(response.code, waitMs, "AniList request failed (${response.code}).")
                                )
                            } else if (!response.isSuccessful) {
                                Result.failure(IllegalStateException("AniList request failed (${response.code})."))
                            } else {
                                val json = JSONObject(raw)
                                val errors = json.optJSONArray("errors")
                                if (errors != null && errors.length() > 0) {
                                    val firstErr = errors.optJSONObject(0)
                                    val msg = firstErr?.optString("message").orEmpty()
                                    val status = firstErr?.optInt("status", 0) ?: 0
                                    if (status == 429 || msg.contains("Too Many Requests", ignoreCase = true)) {
                                        Result.failure(
                                            AniListHttpRetryableException(429, backoffMs.getOrElse(attempt) { 1500L }, msg.ifBlank { "AniList rate limited." })
                                        )
                                    } else {
                                        Result.failure(IllegalStateException(msg.ifBlank { "AniList returned an error." }))
                                    }
                                } else {
                                    Result.success(json)
                                }
                            }
                        }
                    } catch (e: IOException) {
                        Result.failure(AniListHttpRetryableException(0, backoffMs.getOrElse(attempt) { 1200L }, e.message ?: "Network error", e))
                    }
                }

                if (result.isSuccess) {
                    return@withContext result.getOrThrow()
                }
                val err = result.exceptionOrNull()!!
                lastError = err
                if (err is AniListHttpRetryableException && attempt < backoffMs.size) {
                    delay(err.suggestedDelayMs)
                    continue
                }
                throw err
            }
            throw (lastError ?: IllegalStateException("AniList request failed."))
        }

    private class AniListHttpRetryableException(
        val code: Int,
        val suggestedDelayMs: Long,
        message: String,
        cause: Throwable? = null
    ) : IllegalStateException(message, cause)

    private fun optCleanString(obj: JSONObject?, key: String): String? {
        if (obj == null || obj.isNull(key)) return null
        val str = obj.optString(key).trim()
        return if (str.isBlank() || str.equals("null", ignoreCase = true)) null else str
    }

    private fun parseMedia(o: JSONObject): Anime {
        val titleObj = o.optJSONObject("title")
        val englishTitle = optCleanString(titleObj, "english")
        val romajiTitle = optCleanString(titleObj, "romaji")
        val userPreferred = optCleanString(titleObj, "userPreferred")
        val nativeTitle = optCleanString(titleObj, "native")
        val title = englishTitle ?: romajiTitle ?: userPreferred ?: nativeTitle ?: "Unknown Anime"

        val coverObj = o.optJSONObject("coverImage")
        val cover = optCleanString(coverObj, "extraLarge")
            ?: optCleanString(coverObj, "large")
            ?: ""

        val banner = optCleanString(o, "bannerImage")
        val next = o.optJSONObject("nextAiringEpisode")

        val genres = buildList {
            o.optJSONArray("genres")?.let { a ->
                for (i in 0 until a.length()) {
                    val g = a.optString(i).trim()
                    if (g.isNotBlank() && !g.equals("null", ignoreCase = true)) add(g)
                }
            }
        }

        val studios = buildList {
            o.optJSONObject("studios")?.optJSONArray("nodes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val name = optCleanString(arr.optJSONObject(i), "name")
                    if (name != null) add(name)
                }
            }
        }

        val relations = buildList {
            val relObj = o.optJSONObject("relations")
            val edges = relObj?.optJSONArray("edges")
            if (edges != null) {
                for (i in 0 until edges.length()) {
                    val edge = edges.optJSONObject(i) ?: continue
                    val relType = optCleanString(edge, "relationType") ?: "SIDE_STORY"
                    val node = edge.optJSONObject("node") ?: continue
                    val relId = node.optInt("id")
                    val nodeType = optCleanString(node, "type") ?: "ANIME"
                    val edgeTitleObj = node.optJSONObject("title")
                    val english = optCleanString(edgeTitleObj, "english")
                    val romaji = optCleanString(edgeTitleObj, "romaji")
                    val edgeUserPreferred = optCleanString(edgeTitleObj, "userPreferred")
                    val edgeNative = optCleanString(edgeTitleObj, "native")
                    val relTitle = english ?: romaji ?: edgeUserPreferred ?: edgeNative ?: "Unknown Anime"
                    val edgeCoverObj = node.optJSONObject("coverImage")
                    val relCover = optCleanString(edgeCoverObj, "extraLarge")
                        ?: optCleanString(edgeCoverObj, "large")
                        ?: ""
                    val relFormat = optCleanString(node, "format")
                    val relEpisodes = if (node.isNull("episodes")) null else node.optInt("episodes")
                    val relStatus = optCleanString(node, "status")
                    val relScore = if (node.isNull("averageScore")) null else node.optInt("averageScore")
                    if (relId > 0 && relTitle.isNotBlank()) {
                        add(
                            MediaRelation(
                                id = relId,
                                type = nodeType,
                                relationType = relType,
                                title = relTitle,
                                romajiTitle = romaji ?: edgeUserPreferred,
                                cover = relCover,
                                format = relFormat,
                                episodes = relEpisodes,
                                status = relStatus,
                                score = relScore
                            )
                        )
                    }
                }
            }
        }

        val characters = buildList {
            val charObj = o.optJSONObject("characters")
            val edges = charObj?.optJSONArray("edges")
            if (edges != null) {
                for (i in 0 until edges.length()) {
                    val edge = edges.optJSONObject(i) ?: continue
                    val role = optCleanString(edge, "role") ?: "SUPPORTING"
                    val node = edge.optJSONObject("node") ?: continue
                    val charId = node.optInt("id")
                    val nameObj = node.optJSONObject("name")
                    val full = optCleanString(nameObj, "full") ?: optCleanString(nameObj, "userPreferred") ?: "Unknown"
                    val nativeName = optCleanString(nameObj, "native")
                    val imageObj = node.optJSONObject("image")
                    val image = optCleanString(imageObj, "large") ?: optCleanString(imageObj, "medium")

                    var vaName: String? = null
                    var vaNative: String? = null
                    var vaImage: String? = null
                    var vaLang: String? = null
                    val vaArr = edge.optJSONArray("voiceActors")
                    if (vaArr != null && vaArr.length() > 0) {
                        var selectedVa: JSONObject? = null
                        for (v in 0 until vaArr.length()) {
                            val va = vaArr.optJSONObject(v) ?: continue
                            val lang = optCleanString(va, "languageV2")
                            if (lang.equals("Japanese", ignoreCase = true)) {
                                selectedVa = va
                                break
                            }
                        }
                        if (selectedVa == null) selectedVa = vaArr.optJSONObject(0)
                        if (selectedVa != null) {
                            val vaNameObj = selectedVa.optJSONObject("name")
                            vaName = optCleanString(vaNameObj, "full") ?: optCleanString(vaNameObj, "userPreferred")
                            vaNative = optCleanString(vaNameObj, "native")
                            val vaImgObj = selectedVa.optJSONObject("image")
                            vaImage = optCleanString(vaImgObj, "large") ?: optCleanString(vaImgObj, "medium")
                            vaLang = optCleanString(selectedVa, "languageV2")
                        }
                    }

                    if (charId > 0) {
                        add(
                            AnimeCharacter(
                                id = charId,
                                name = full,
                                nativeName = nativeName,
                                image = image,
                                role = role,
                                voiceActorName = vaName,
                                voiceActorNative = vaNative,
                                voiceActorImage = vaImage,
                                voiceActorLanguage = vaLang
                            )
                        )
                    }
                }
            }
        }

        val staff = buildList {
            val staffObj = o.optJSONObject("staff")
            val edges = staffObj?.optJSONArray("edges")
            if (edges != null) {
                for (i in 0 until edges.length()) {
                    val edge = edges.optJSONObject(i) ?: continue
                    val role = optCleanString(edge, "role") ?: "Staff"
                    val node = edge.optJSONObject("node") ?: continue
                    val staffId = node.optInt("id")
                    val nameObj = node.optJSONObject("name")
                    val full = optCleanString(nameObj, "full") ?: optCleanString(nameObj, "userPreferred") ?: "Unknown"
                    val imgObj = node.optJSONObject("image")
                    val image = optCleanString(imgObj, "large") ?: optCleanString(imgObj, "medium")
                    if (staffId > 0) {
                        add(AnimeStaff(id = staffId, name = full, role = role, image = image))
                    }
                }
            }
        }

        val recommendations = buildList {
            val recObj = o.optJSONObject("recommendations")
            val nodes = recObj?.optJSONArray("nodes")
            if (nodes != null) {
                for (i in 0 until nodes.length()) {
                    val item = nodes.optJSONObject(i) ?: continue
                    val mediaRec = item.optJSONObject("mediaRecommendation") ?: continue
                    val recId = mediaRec.optInt("id")
                    val recTitleObj = mediaRec.optJSONObject("title")
                    val recTitle = optCleanString(recTitleObj, "english")
                        ?: optCleanString(recTitleObj, "romaji")
                        ?: optCleanString(recTitleObj, "userPreferred") ?: "Anime"
                    val recRomaji = optCleanString(recTitleObj, "romaji")
                    val recCoverObj = mediaRec.optJSONObject("coverImage")
                    val recCover = optCleanString(recCoverObj, "extraLarge")
                        ?: optCleanString(recCoverObj, "large") ?: ""
                    val recBanner = optCleanString(mediaRec, "bannerImage")
                    val recScore = if (mediaRec.isNull("averageScore")) null else mediaRec.optInt("averageScore")
                    val recFormat = optCleanString(mediaRec, "format")
                    val recEpisodes = if (mediaRec.isNull("episodes")) null else mediaRec.optInt("episodes")
                    if (recId > 0 && recCover.isNotBlank()) {
                        add(
                            AnimeRecommendation(
                                id = recId,
                                title = recTitle,
                                romajiTitle = recRomaji,
                                cover = recCover,
                                banner = recBanner,
                                score = recScore,
                                format = recFormat,
                                episodes = recEpisodes
                            )
                        )
                    }
                }
            }
        }

        return Anime(
            id = o.optInt("id"),
            idMal = if (o.isNull("idMal")) null else o.optInt("idMal"),
            title = title,
            romajiTitle = romajiTitle ?: userPreferred,
            cover = cover,
            banner = banner,
            episodes = if (o.isNull("episodes")) null else o.optInt("episodes"),
            status = optCleanString(o, "status") ?: "UNKNOWN",
            score = if (o.isNull("averageScore")) null else o.optInt("averageScore"),
            description = optCleanString(o, "description") ?: "",
            nextEpisode = next?.optInt("episode"),
            nextAt = next?.optLong("airingAt"),
            genres = genres,
            seasonYear = if (o.isNull("seasonYear")) null else o.optInt("seasonYear"),
            season = optCleanString(o, "season"),
            format = optCleanString(o, "format"),
            duration = if (o.isNull("duration")) null else o.optInt("duration"),
            studios = studios,
            source = optCleanString(o, "source"),
            trailerId = o.optJSONObject("trailer")?.takeIf { it.optString("site") == "youtube" }?.let { optCleanString(it, "id") },
            relations = relations,
            characters = characters,
            staff = staff,
            recommendations = recommendations
        )
    }

    suspend fun list(
        sort: String = "TRENDING_DESC",
        page: Int = 1,
        perPage: Int = 24,
        search: String = "",
        genre: String? = null,
        status: String? = null,
        seasonYear: Int? = null,
        format: String? = null
    ): List<Anime> {
        val cacheKey = "${sort}_${page}_${perPage}_${search.trim().lowercase(Locale.US)}_${genre.orEmpty()}_${status.orEmpty()}_${seasonYear ?: 0}_${format.orEmpty()}"
        val now = System.currentTimeMillis()
        val cached = listCache[cacheKey]
        if (cached != null && (now - cached.storedAtMs) < CACHE_TTL_MS && cached.value.isNotEmpty()) {
            return cached.value
        }

        val sortParam = if (search.isNotBlank() && sort == "TRENDING_DESC") {
            "[SEARCH_MATCH, POPULARITY_DESC]"
        } else {
            sort
        }
        val query = """
            query(${'$'}page:Int!, ${'$'}perPage:Int!, ${'$'}search:String, ${'$'}genre:String, ${'$'}status:MediaStatus, ${'$'}seasonYear:Int, ${'$'}format:MediaFormat) {
              Page(page:${'$'}page, perPage:${'$'}perPage) {
                media(type:ANIME, sort:$sortParam, search:${'$'}search, genre:${'$'}genre, status:${'$'}status, seasonYear:${'$'}seasonYear, format:${'$'}format, isAdult:false) {
                  id
                  idMal
                  title { romaji english userPreferred native }
                  coverImage { extraLarge large }
                  bannerImage
                  episodes
                  status
                  averageScore
                  description
                  genres
                  seasonYear
                  season
                  format
                  duration
                  source
                  trailer { id site }
                  studios(isMain:true) { nodes { name } }
                  nextAiringEpisode { episode airingAt }
                }
              }
            }
        """.trimIndent()

        val vars = JSONObject().apply {
            put("page", page)
            put("perPage", perPage)
            if (search.isNotBlank()) {
                put("search", search.trim())
            }
            if (!genre.isNullOrBlank() && genre != "All") {
                put("genre", genre)
            }
            if (!status.isNullOrBlank() && status != "All") {
                put("status", status.uppercase(Locale.US).replace(" ", "_"))
            }
            if (seasonYear != null && seasonYear > 0) {
                put("seasonYear", seasonYear)
            }
            if (!format.isNullOrBlank() && format != "ALL") {
                put("format", format.uppercase(Locale.US))
            }
        }

        return try {
            val data = post(query, vars).optJSONObject("data")
            val pageObj = data?.optJSONObject("Page")
            val array = pageObj?.optJSONArray("media") ?: return cached?.value.orEmpty()

            val items = buildList {
                for (i in 0 until array.length()) {
                    val mediaObj = array.optJSONObject(i) ?: continue
                    try {
                        add(parseMedia(mediaObj))
                    } catch (_: Throwable) {}
                }
            }
            if (items.isNotEmpty()) {
                listCache[cacheKey] = CachedEntry(items, System.currentTimeMillis())
            }
            items
        } catch (e: Exception) {
            android.util.Log.w("AniListRepository", "AniList list failed ($cacheKey): ${e.message}")
            if (cached != null && cached.value.isNotEmpty()) return cached.value
            val kitsu = listFromKitsu(search = search, sort = sort, page = page, perPage = perPage)
            if (kitsu.isNotEmpty()) {
                listCache[cacheKey] = CachedEntry(kitsu, System.currentTimeMillis())
                return kitsu
            }
            if (search.isNotBlank()) {
                return try {
                    listFromTmdb(search = search.trim(), page = page, perPage = perPage)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            throw e
        }
    }

    /**
     * Fetches multiple AniList anime genres in compact batched GraphQL requests
     * to avoid AniList burst rate limits while populating home genre shelves.
     */
    suspend fun listGenresBatch(
        genres: List<String>,
        perPage: Int = 15
    ): Map<String, List<Anime>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val result = LinkedHashMap<String, List<Anime>>()
        val missing = mutableListOf<String>()

        for (genre in genres) {
            val cacheKey = "POPULARITY_DESC_1_${perPage}__${genre}__0_"
            val cached = listCache[cacheKey]
            if (cached != null && (now - cached.storedAtMs) < CACHE_TTL_MS && cached.value.isNotEmpty()) {
                result[genre] = cached.value
            } else {
                missing.add(genre)
            }
        }

        if (missing.isEmpty()) return@withContext result

        val mediaFields = """
            id
            idMal
            title { romaji english userPreferred native }
            coverImage { extraLarge large }
            bannerImage
            episodes
            status
            averageScore
            description
            genres
            seasonYear
            season
            format
            duration
            source
            trailer { id site }
            studios(isMain:true) { nodes { name } }
            nextAiringEpisode { episode airingAt }
        """.trimIndent()

        for (chunk in missing.chunked(6)) {
            try {
                val aliases = chunk.mapIndexed { idx, genre ->
                    val safeGenre = genre.replace("\"", "\\\"")
                    """
                    g$idx: Page(page:1, perPage:$perPage) {
                      media(type:ANIME, sort:POPULARITY_DESC, genre:"$safeGenre", isAdult:false) {
                        $mediaFields
                      }
                    }
                    """.trimIndent()
                }.joinToString("\n")
                val batchQuery = "query {\n$aliases\n}"
                val data = post(batchQuery, JSONObject()).optJSONObject("data")
                chunk.forEachIndexed { idx, genre ->
                    val array = data?.optJSONObject("g$idx")?.optJSONArray("media")
                    if (array != null) {
                        val items = buildList {
                            for (i in 0 until array.length()) {
                                val mediaObj = array.optJSONObject(i) ?: continue
                                try {
                                    add(parseMedia(mediaObj))
                                } catch (_: Throwable) {}
                            }
                        }
                        if (items.isNotEmpty()) {
                            result[genre] = items
                            val cacheKey = "POPULARITY_DESC_1_${perPage}__${genre}__0_"
                            listCache[cacheKey] = CachedEntry(items, System.currentTimeMillis())
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("AniListRepository", "Batch genre fetch failed for $chunk: ${e.message}")
            }
        }
        result
    }

    suspend fun searchAnime(
        query: String,
        page: Int = 1,
        perPage: Int = 20
    ): List<Anime> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        val cacheKey = "${q.lowercase(Locale.US)}_${page}_$perPage"
        val now = System.currentTimeMillis()
        val cached = searchCache[cacheKey]
        if (cached != null && (now - cached.storedAtMs) < CACHE_TTL_MS && cached.value.isNotEmpty()) {
            return@withContext cached.value
        }

        try {
            val gqlQuery = """
                query(${'$'}page:Int!, ${'$'}perPage:Int!, ${'$'}search:String) {
                  Page(page:${'$'}page, perPage:${'$'}perPage) {
                    media(type:ANIME, search:${'$'}search, sort:[SEARCH_MATCH, POPULARITY_DESC], isAdult:false) {
                      id
                      idMal
                      title { romaji english userPreferred native }
                      coverImage { extraLarge large }
                      bannerImage
                      episodes
                      status
                      averageScore
                      description
                      genres
                      seasonYear
                      season
                      format
                      duration
                      source
                      trailer { id site }
                      studios(isMain:true) { nodes { name } }
                      nextAiringEpisode { episode airingAt }
                    }
                  }
                }
            """.trimIndent()

            val vars = JSONObject().apply {
                put("page", page)
                put("perPage", perPage)
                put("search", q)
            }

            val data = post(gqlQuery, vars).optJSONObject("data")
            val pageObj = data?.optJSONObject("Page")
            val array = pageObj?.optJSONArray("media")
            if (array != null) {
                val list = buildList {
                    for (i in 0 until array.length()) {
                        val mediaObj = array.optJSONObject(i) ?: continue
                        try {
                            add(parseMedia(mediaObj))
                        } catch (_: Throwable) {}
                    }
                }
                if (list.isNotEmpty()) {
                    searchCache[cacheKey] = CachedEntry(list, System.currentTimeMillis())
                    return@withContext list
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AniListRepository", "AniList search failed: ${e.message}")
        }

        if (cached != null && cached.value.isNotEmpty()) return@withContext cached.value

        // Fallback 1: Kitsu (carries AniList mapping IDs for Anibridge/player resolution)
        val kitsuList = listFromKitsu(search = q, sort = "POPULARITY_DESC", page = page, perPage = perPage)
        if (kitsuList.isNotEmpty()) {
            searchCache[cacheKey] = CachedEntry(kitsuList, System.currentTimeMillis())
            return@withContext kitsuList
        }

        // Fallback 2: TMDB if both AniList and Kitsu fail
        try {
            listFromTmdb(search = q, page = page, perPage = perPage)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun detail(id: Int): Anime {
        val now = System.currentTimeMillis()
        val cached = detailCache[id]
        if (cached != null && (now - cached.storedAtMs) < CACHE_TTL_MS) {
            return cached.value
        }

        return try {
            val query = """
                query(${'$'}id:Int!) {
                  Media(id:${'$'}id, type:ANIME) {
                    id
                    idMal
                    title { romaji english userPreferred native }
                    coverImage { extraLarge large }
                    bannerImage
                    episodes
                    status
                    averageScore
                    description
                    genres
                    seasonYear
                    season
                    format
                    duration
                    source
                    trailer { id site }
                    studios(isMain:true) { nodes { name } }
                    nextAiringEpisode { episode airingAt timeUntilAiring }
                    relations {
                      edges {
                        relationType
                        node {
                          id
                          type
                          title { romaji english userPreferred native }
                          coverImage { extraLarge large }
                          format
                          episodes
                          status
                          averageScore
                        }
                      }
                    }
                    characters(sort: [ROLE, RELEVANCE], perPage: 25) {
                      edges {
                        role
                        node {
                          id
                          name { full native userPreferred }
                          image { large medium }
                        }
                        voiceActors(language: JAPANESE, sort: [RELEVANCE]) {
                          id
                          name { full native userPreferred }
                          languageV2
                          image { large medium }
                        }
                      }
                    }
                    staff(perPage: 15, sort: [RELEVANCE]) {
                      edges {
                        role
                        node {
                          id
                          name { full native userPreferred }
                          image { large medium }
                        }
                      }
                    }
                    recommendations(sort: [RATING_DESC], perPage: 14) {
                      nodes {
                        mediaRecommendation {
                          id
                          title { romaji english userPreferred }
                          coverImage { extraLarge large }
                          bannerImage
                          averageScore
                          format
                          episodes
                          status
                        }
                      }
                    }
                  }
                }
            """.trimIndent()

            val json = post(query, JSONObject().put("id", id))
            val mediaObj = json.optJSONObject("data")?.optJSONObject("Media")
                ?: throw IllegalStateException("Anime with ID $id not found on AniList.")
            val anime = parseMedia(mediaObj)
            detailCache[id] = CachedEntry(anime, System.currentTimeMillis())
            anime
        } catch (e: Exception) {
            if (cached != null) return cached.value
            detailFromKitsu(id)?.also { detailCache[id] = CachedEntry(it, System.currentTimeMillis()) }
                ?: detailFromTmdb(id)
                ?: throw e
        }
    }

    suspend fun fetchMalId(anilistId: Int): Int? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (anilistId <= 0) return@withContext null
        val knownMap = mapOf(
            918 to 918,
            9969 to 9969,
            15417 to 15417,
            20996 to 28977,
            97889 to 34096,
            99712 to 35843,
            100784 to 36838,
            101925 to 37491
        )
        knownMap[anilistId]?.let { return@withContext it }
        try {
            val query = """
                query(${'$'}id:Int!) {
                  Media(id:${'$'}id, type:ANIME) {
                    idMal
                  }
                }
            """.trimIndent()
            val json = post(query, JSONObject().put("id", anilistId))
            val mediaObj = json.optJSONObject("data")?.optJSONObject("Media")
            if (mediaObj != null && !mediaObj.isNull("idMal")) {
                val malId = mediaObj.optInt("idMal")
                if (malId > 0) malId else null
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun airing(
        startSec: Long? = null,
        endSec: Long? = null,
        maxPages: Int = 5
    ): List<Airing> {
        val now = System.currentTimeMillis() / 1000
        val start = startSec ?: (now - (5 * 86400))
        val end = endSec ?: (now + (8 * 86400))

        val query = """
            query (${'$'}start: Int, ${'$'}end: Int, ${'$'}page: Int) {
              Page(page: ${'$'}page, perPage: 50) {
                pageInfo {
                  hasNextPage
                  currentPage
                }
                airingSchedules(airingAt_greater: ${'$'}start, airingAt_lesser: ${'$'}end, sort: TIME) {
                  episode
                  airingAt
                  media {
                    id
                    idMal
                    title { romaji english userPreferred native }
                    coverImage { extraLarge large }
                    bannerImage
                    episodes
                    status
                    averageScore
                    description
                    genres
                    seasonYear
                    format
                    duration
                    studios(isMain: true) { nodes { name } }
                    nextAiringEpisode { episode airingAt }
                  }
                }
              }
            }
        """.trimIndent()

        val allAiring = mutableListOf<Airing>()
        for (page in 1..maxPages) {
            try {
                val vars = JSONObject().apply {
                    put("start", start)
                    put("end", end)
                    put("page", page)
                }
                val data = post(query, vars).optJSONObject("data")
                val pageObj = data?.optJSONObject("Page") ?: break
                val array = pageObj.optJSONArray("airingSchedules") ?: break

                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val mediaObj = item.optJSONObject("media") ?: continue
                    try {
                        allAiring.add(
                            Airing(
                                anime = parseMedia(mediaObj),
                                episode = item.optInt("episode"),
                                at = item.optLong("airingAt")
                            )
                        )
                    } catch (_: Throwable) {}
                }

                val hasNext = pageObj.optJSONObject("pageInfo")?.optBoolean("hasNextPage", false) ?: false
                if (!hasNext) break
            } catch (e: Exception) {
                if (allAiring.isNotEmpty()) break else throw e
            }
        }

        return allAiring.distinctBy { "${it.anime.id}_${it.episode}_${it.at}" }.sortedBy { it.at }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  KITSU FALLBACK — used when AniList GraphQL is down or rate-limited
    //  Extracts AniList & MAL IDs from Kitsu mappings so Anibridge & players work.
    // ─────────────────────────────────────────────────────────────────────────

    private fun kitsuGetJson(url: String): JSONObject? {
        val req = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/vnd.api+json")
            .addHeader("User-Agent", "Zenkai/1.7 (Android)")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body.string()
            if (body.isBlank()) null else JSONObject(body)
        }
    }

    private fun parseKitsuAnime(
        item: JSONObject,
        includedMap: Map<String, JSONObject>,
        forcedAnilistId: Int? = null
    ): Anime? {
        val kitsuId = item.optString("id").trim().toIntOrNull() ?: return null
        val attrs = item.optJSONObject("attributes") ?: return null
        val rels = item.optJSONObject("relationships")

        var mappedAnilistId: Int? = forcedAnilistId?.takeIf { it > 0 }
        var mappedMalId: Int? = null
        val mappingRefs = rels?.optJSONObject("mappings")?.optJSONArray("data")
        if (mappingRefs != null) {
            for (i in 0 until mappingRefs.length()) {
                val mRef = mappingRefs.optJSONObject(i) ?: continue
                val mKey = "mappings:${mRef.optString("id")}"
                val mObj = includedMap[mKey]?.optJSONObject("attributes") ?: continue
                val site = mObj.optString("externalSite")
                val extId = mObj.optString("externalId").trim().toIntOrNull() ?: continue
                if (site.equals("anilist/anime", ignoreCase = true) && mappedAnilistId == null) {
                    mappedAnilistId = extId
                } else if (site.equals("myanimelist/anime", ignoreCase = true) && mappedMalId == null) {
                    mappedMalId = extId
                }
            }
        }

        val genres = buildList {
            val genreRefs = rels?.optJSONObject("genres")?.optJSONArray("data")
            if (genreRefs != null) {
                for (i in 0 until genreRefs.length()) {
                    val gRef = genreRefs.optJSONObject(i) ?: continue
                    val gName = includedMap["genres:${gRef.optString("id")}"]
                        ?.optJSONObject("attributes")
                        ?.let { optCleanString(it, "name") }
                    if (gName != null) add(gName)
                }
            }
        }

        val titlesObj = attrs.optJSONObject("titles")
        val enTitle = optCleanString(titlesObj, "en") ?: optCleanString(titlesObj, "en_us")
        val romajiTitle = optCleanString(titlesObj, "en_jp") ?: optCleanString(attrs, "canonicalTitle")
        val title = enTitle ?: romajiTitle ?: "Unknown Anime"

        val posterObj = attrs.optJSONObject("posterImage")
        val cover = optCleanString(posterObj, "large")
            ?: optCleanString(posterObj, "original")
            ?: optCleanString(posterObj, "medium")
            ?: ""
        val coverObj = attrs.optJSONObject("coverImage")
        val banner = optCleanString(coverObj, "large") ?: optCleanString(coverObj, "original")

        val status = when (attrs.optString("status").lowercase(Locale.US)) {
            "finished" -> "FINISHED"
            "current" -> "RELEASING"
            "upcoming", "tba", "unreleased" -> "NOT_YET_RELEASED"
            else -> null
        }
        val subtype = attrs.optString("subtype").uppercase(Locale.US).takeIf { it.isNotBlank() }
        val rating = attrs.optString("averageRating").trim().toDoubleOrNull()?.toInt()
        val epCount = if (attrs.isNull("episodeCount")) null else attrs.optInt("episodeCount").takeIf { it > 0 }
        val epLen = if (attrs.isNull("episodeLength")) null else attrs.optInt("episodeLength").takeIf { it > 0 }
        val startYear = optCleanString(attrs, "startDate")?.take(4)?.toIntOrNull()
        val synopsis = optCleanString(attrs, "synopsis") ?: optCleanString(attrs, "description")
        val ytTrailerId = optCleanString(attrs, "youtubeVideoId")

        return Anime(
            id = mappedAnilistId ?: -kitsuId,
            idMal = mappedMalId,
            title = title,
            romajiTitle = romajiTitle,
            cover = cover,
            banner = banner,
            episodes = epCount,
            status = status ?: "FINISHED",
            score = rating,
            description = synopsis ?: "",
            genres = genres,
            seasonYear = startYear,
            format = subtype ?: "TV",
            duration = epLen,
            trailerId = ytTrailerId
        )
    }

    suspend fun listFromKitsu(
        search: String = "",
        sort: String = "POPULARITY_DESC",
        page: Int = 1,
        perPage: Int = 20
    ): List<Anime> = withContext(Dispatchers.IO) {
        try {
            val limit = perPage.coerceIn(1, 20)
            val offset = ((page - 1).coerceAtLeast(0)) * limit
            val url = if (search.isNotBlank()) {
                val enc = URLEncoder.encode(search.trim(), "UTF-8")
                "https://kitsu.io/api/edge/anime?filter[text]=$enc&include=mappings,genres&page[limit]=$limit&page[offset]=$offset"
            } else {
                val kitsuSort = when (sort) {
                    "SCORE_DESC" -> "-averageRating"
                    "START_DATE_DESC" -> "-startDate"
                    else -> "-userCount"
                }
                "https://kitsu.io/api/edge/anime?sort=$kitsuSort&include=mappings,genres&page[limit]=$limit&page[offset]=$offset"
            }
            val root = kitsuGetJson(url) ?: return@withContext emptyList()
            val dataArr = root.optJSONArray("data") ?: return@withContext emptyList()
            val includedMap = HashMap<String, JSONObject>()
            val incArr = root.optJSONArray("included")
            if (incArr != null) {
                for (i in 0 until incArr.length()) {
                    val inc = incArr.optJSONObject(i) ?: continue
                    val key = "${inc.optString("type")}:${inc.optString("id")}"
                    includedMap[key] = inc
                }
            }
            buildList {
                for (i in 0 until dataArr.length()) {
                    val node = dataArr.optJSONObject(i) ?: continue
                    parseKitsuAnime(node, includedMap)?.let { add(it) }
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AniListRepository", "Kitsu list fallback failed: ${e.message}")
            emptyList()
        }
    }

    suspend fun detailFromKitsu(anilistId: Int): Anime? = withContext(Dispatchers.IO) {
        if (anilistId == 0) return@withContext null
        try {
            val url = if (anilistId > 0) {
                "https://kitsu.io/api/edge/mappings?filter[externalSite]=anilist/anime&filter[externalId]=$anilistId&include=item,item.genres,item.mappings"
            } else {
                "https://kitsu.io/api/edge/anime/${-anilistId}?include=mappings,genres"
            }
            val root = kitsuGetJson(url) ?: return@withContext null
            val includedMap = HashMap<String, JSONObject>()
            val incArr = root.optJSONArray("included")
            if (incArr != null) {
                for (i in 0 until incArr.length()) {
                    val inc = incArr.optJSONObject(i) ?: continue
                    val key = "${inc.optString("type")}:${inc.optString("id")}"
                    includedMap[key] = inc
                }
            }
            if (anilistId > 0) {
                val mappingNode = root.optJSONArray("data")?.optJSONObject(0) ?: return@withContext null
                val itemRef = mappingNode.optJSONObject("relationships")?.optJSONObject("item")?.optJSONObject("data")
                    ?: return@withContext null
                val animeNode = includedMap["${itemRef.optString("type")}:${itemRef.optString("id")}"]
                    ?: return@withContext null
                parseKitsuAnime(animeNode, includedMap, forcedAnilistId = anilistId)
            } else {
                val animeNode = root.optJSONObject("data") ?: return@withContext null
                parseKitsuAnime(animeNode, includedMap)
            }
        } catch (e: Exception) {
            android.util.Log.w("AniListRepository", "Kitsu detail fallback failed: ${e.message}")
            null
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  TMDB FALLBACK — used when AniList GraphQL is unavailable
    //  Fetches Japanese animation from TMDB Discover, then reverse-maps
    //  each TMDB ID to a real AniList ID via AniBridge (animap.id).
    // ─────────────────────────────────────────────────────────────────────────

    suspend fun listFromTmdb(
        sort: String = "TRENDING_DESC",
        page: Int = 1,
        perPage: Int = 15,
        search: String = "",
        genre: String? = null,
        year: Int? = null,
        format: String? = null
    ): List<Anime> = withContext(Dispatchers.IO) {
        val isMovie = format?.equals("MOVIE", ignoreCase = true) == true
        val mediaType = if (isMovie) "movie" else "tv"
        val tmdbSort = when (sort) {
            "SCORE_DESC"       -> "vote_average.desc&vote_count.gte=300"
            "POPULARITY_DESC"  -> "popularity.desc"
            else               -> "popularity.desc"
        }

        val yearParam = if (year != null && year > 0) {
            if (isMovie) "&primary_release_year=$year" else "&first_air_date_year=$year"
        } else ""

        val discoverUrl = if (search.isNotBlank()) {
            val encodedQuery = URLEncoder.encode(search.trim(), "UTF-8")
            "$TMDB_VERCEL/search/$mediaType?query=$encodedQuery&include_adult=false&page=$page$yearParam"
        } else {
            val genreParam = when (genre?.lowercase(Locale.US)) {
                "action" -> "&with_genres=16,10759"
                "comedy" -> "&with_genres=16,35"
                "drama" -> "&with_genres=16,18"
                "fantasy" -> "&with_genres=16,10765"
                "romance" -> "&with_genres=16,10749"
                "mystery" -> "&with_genres=16,9648"
                "sci-fi" -> "&with_genres=16,878"
                "horror" -> "&with_genres=16,27"
                else -> "&with_genres=16"
            }
            "$TMDB_VERCEL/discover/$mediaType?with_original_language=ja$genreParam$yearParam&sort_by=$tmdbSort&page=$page&include_adult=false"
        }

        val rawItems: List<JSONObject> = try {
            val req = Request.Builder()
                .url(discoverUrl)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) Aniverse/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val json = JSONObject(resp.body.string())
                val results = json.optJSONArray("results") ?: return@withContext emptyList()
                val list = mutableListOf<JSONObject>()
                for (i in 0 until minOf(results.length(), perPage)) {
                    val obj: JSONObject? = results.optJSONObject(i)
                    if (obj != null) list.add(obj)
                }
                list
            }
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        if (rawItems.isEmpty()) return@withContext emptyList<Anime>()

        // Parallel AniBridge reverse lookups – each in its own async inside coroutineScope
        val deferreds: List<kotlinx.coroutines.Deferred<Anime?>> = coroutineScope {
            rawItems.map { item: JSONObject ->
                async(Dispatchers.IO) {
                    val tmdbId: Int = item.optInt("id")
                    if (tmdbId <= 0) return@async null
                    val anilistId: Int = resolveAnilistIdFromTmdb(tmdbId) ?: tmdbId
                    buildAnimeFromTmdb(item, anilistId)
                }
            }
        }
        deferreds.mapNotNull { deferred: kotlinx.coroutines.Deferred<Anime?> -> deferred.await() }
    }

    suspend fun detailFromTmdb(anilistId: Int): Anime? = withContext(Dispatchers.IO) {
        try {
            val aniBridge = com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolve(anilistId)
            val tmdbId = aniBridge?.tmdbId ?: anilistId
            val isMovie = aniBridge?.tmdbType?.equals("movie", ignoreCase = true) == true
            var endpoint = if (isMovie) "movie" else "tv"
            var req = Request.Builder()
                .url("$TMDB_VERCEL/$endpoint/$tmdbId")
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) Aniverse/3.0")
                .build()

            var resp = client.newCall(req).execute()
            if (!resp.isSuccessful && !isMovie) {
                resp.close()
                endpoint = "movie"
                req = Request.Builder()
                    .url("$TMDB_VERCEL/$endpoint/$tmdbId")
                    .addHeader("Accept", "application/json")
                    .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) Aniverse/3.0")
                    .build()
                resp = client.newCall(req).execute()
            }

            resp.use { response ->
                if (!response.isSuccessful) return@withContext null
                val json = JSONObject(response.body.string())
                val title = json.optString("name").ifBlank {
                    json.optString("title").ifBlank {
                        json.optString("original_name").ifBlank { json.optString("original_title") }
                    }
                }
                val posterPath = json.optString("poster_path").takeIf { it.isNotBlank() }
                val backdropPath = json.optString("backdrop_path").takeIf { it.isNotBlank() }
                val cover = posterPath?.let { "$TMDB_IMG/w500$it" } ?: ""
                val banner = backdropPath?.let { "$TMDB_IMG/w1280$it" }
                val epCount = json.optInt("number_of_episodes").takeIf { it > 0 } ?: 12
                val voteAvg = json.optDouble("vote_average", 0.0)
                val score = if (voteAvg > 0.0) (voteAvg * 10.0).toInt().coerceIn(1, 100) else null
                val dateStr = json.optString("first_air_date").ifBlank { json.optString("release_date") }
                val year = dateStr.take(4).toIntOrNull()
                val overview = json.optString("overview").ifBlank { "No description available." }
                val genresArr = json.optJSONArray("genres")
                val genres = buildList {
                    if (genresArr != null) {
                        for (i in 0 until genresArr.length()) {
                            genresArr.optJSONObject(i)?.optString("name")?.let { add(it) }
                        }
                    }
                }

                Anime(
                    id = anilistId,
                    title = title,
                    romajiTitle = json.optString("original_name").takeIf { it.isNotBlank() && it != title },
                    cover = cover,
                    banner = banner,
                    episodes = epCount,
                    status = json.optString("status", "RELEASING").uppercase(),
                    score = score,
                    description = overview,
                    genres = genres,
                    seasonYear = year,
                    format = if (isMovie) "MOVIE" else "TV"
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun resolveAnilistIdFromTmdb(tmdbId: Int): Int? {
        val cached = anibridgeCache[tmdbId]
        if (cached != null) return if (cached == -1) null else cached
        return try {
            val req = Request.Builder()
                .url("$ANIMAP_BASE/$tmdbId")
                .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) Aniverse/3.0")
                .addHeader("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    anibridgeCache[tmdbId] = -1
                    return null
                }
                val json = JSONObject(resp.body.string())
                val arr = json.optJSONArray("anilist_id")
                val id = if (arr != null && arr.length() > 0) arr.optInt(0).takeIf { it > 0 } else null
                anibridgeCache[tmdbId] = id ?: -1
                id
            }
        } catch (_: Exception) {
            anibridgeCache[tmdbId] = -1
            null
        }
    }

    private fun buildAnimeFromTmdb(item: JSONObject, anilistId: Int): Anime? {
        val title = item.optString("name").ifBlank {
            item.optString("original_name").ifBlank { return null }
        }
        val posterPath  = item.optString("poster_path").takeIf { it.isNotBlank() } ?: return null
        val backdropPath = item.optString("backdrop_path").takeIf { it.isNotBlank() }
        val cover  = "$TMDB_IMG/w500$posterPath"
        val banner = backdropPath?.let { "$TMDB_IMG/w1280$it" }
        val year   = item.optString("first_air_date").take(4).toIntOrNull()
        val voteAvg = item.optDouble("vote_average", 0.0)
        val score  = if (voteAvg > 0.0) (voteAvg * 10.0).toInt().coerceIn(1, 100) else null
        val overview = item.optString("overview").takeIf { it.isNotBlank() } ?: ""

        val tmdbGenreMap = mapOf(
            10759 to "Action", 35 to "Comedy", 18 to "Drama",
            10749 to "Romance", 9648 to "Mystery", 10765 to "Fantasy",
            27 to "Horror", 878 to "Sci-Fi", 10762 to "Kids",
            10751 to "Family", 10764 to "Reality", 10768 to "War"
        )
        val genreIds = item.optJSONArray("genre_ids")
        val genres = buildList {
            if (genreIds != null) {
                for (i in 0 until genreIds.length()) {
                    tmdbGenreMap[genreIds.optInt(i)]?.let { add(it) }
                }
            }
        }

        return Anime(
            id           = anilistId,
            title        = title,
            romajiTitle  = item.optString("original_name").takeIf { it.isNotBlank() && it != title },
            cover        = cover,
            banner       = banner,
            description  = overview,
            score        = score,
            seasonYear   = year,
            genres       = genres,
            format       = "TV",
            status       = "RELEASING"
        )
    }

    private fun parseMangaCard(o: JSONObject): MangaCard {
        val titleObj = o.optJSONObject("title")
        val english = optCleanString(titleObj, "english")
        val romaji = optCleanString(titleObj, "romaji")
        val userPreferred = optCleanString(titleObj, "userPreferred")
        val native = optCleanString(titleObj, "native")
        val title = english ?: romaji ?: userPreferred ?: native ?: "Unknown Manga"

        val coverObj = o.optJSONObject("coverImage")
        val poster = optCleanString(coverObj, "extraLarge")
            ?: optCleanString(coverObj, "large")
            ?: optCleanString(coverObj, "medium")

        val banner = optCleanString(o, "bannerImage")
        val desc = optCleanString(o, "description")?.replace(Regex("<[^>]*>"), "")?.trim()
        val format = optCleanString(o, "format")
        val score = o.optInt("averageScore").takeIf { it > 0 }
        val rating = score?.let { String.format(Locale.US, "%.1f", it / 10.0) }
        val genres = buildList {
            val a = o.optJSONArray("genres")
            if (a != null) {
                for (i in 0 until a.length()) {
                    val g = a.optString(i).trim()
                    if (g.isNotBlank() && !g.equals("null", ignoreCase = true)) add(g)
                }
            }
        }
        val idInt = o.optInt("id")
        val chs = o.optInt("chapters").takeIf { it > 0 }

        return MangaCard(
            id = idInt.toString(),
            title = title,
            poster = poster,
            type = format ?: "Manga",
            chapter = chs?.let { "$it Chs" },
            updated = null,
            source = "anilist",
            banner = banner,
            rating = rating,
            score = score?.toDouble()?.let { it / 10.0 },
            genres = genres,
            description = desc,
            anilistId = idInt,
            format = format
        )
    }

    suspend fun fetchMangaHome(): MangaHome = withContext(Dispatchers.IO) {
        try {
            val query = """
                query {
                  trending: Page(page: 1, perPage: 15) {
                    media(type: MANGA, sort: [TRENDING_DESC]) {
                      id title { english romaji userPreferred native }
                      coverImage { extraLarge large medium }
                      bannerImage description format status averageScore genres chapters
                    }
                  }
                  popular: Page(page: 1, perPage: 20) {
                    media(type: MANGA, sort: [POPULARITY_DESC]) {
                      id title { english romaji userPreferred native }
                      coverImage { extraLarge large medium }
                      bannerImage description format status averageScore genres chapters
                    }
                  }
                  topRated: Page(page: 1, perPage: 20) {
                    media(type: MANGA, sort: [SCORE_DESC]) {
                      id title { english romaji userPreferred native }
                      coverImage { extraLarge large medium }
                      bannerImage description format status averageScore genres chapters
                    }
                  }
                  manhwa: Page(page: 1, perPage: 20) {
                    media(type: MANGA, countryOfOrigin: "KR", sort: [TRENDING_DESC]) {
                      id title { english romaji userPreferred native }
                      coverImage { extraLarge large medium }
                      bannerImage description format status averageScore genres chapters
                    }
                  }
                }
            """.trimIndent()
            val response = post(query)
            val data = response.optJSONObject("data")

            fun parseMediaList(pageKey: String): List<MangaCard> {
                val mediaArr = data?.optJSONObject(pageKey)?.optJSONArray("media") ?: return emptyList()
                return buildList {
                    for (i in 0 until mediaArr.length()) {
                        val m = mediaArr.optJSONObject(i) ?: continue
                        add(parseMangaCard(m))
                    }
                }
            }

            val trending = parseMediaList("trending")
            val popular = parseMediaList("popular")
            val topRated = parseMediaList("topRated")
            val manhwa = parseMediaList("manhwa")

            val mangaGenreMap = LinkedHashMap<String, List<MangaCard>>()
            val mangaGenreNames = listOf(
                "Action", "Fantasy", "Romance", "Adventure",
                "Comedy", "Drama", "Mystery", "Psychological",
                "Supernatural", "Sci-Fi", "Horror", "Sports",
                "Slice of Life"
            )
            val mangaCardFields = """
                id title { english romaji userPreferred native }
                coverImage { extraLarge large medium }
                bannerImage description format status averageScore genres chapters
            """.trimIndent()
            for (chunk in mangaGenreNames.chunked(7)) {
                try {
                    val aliases = chunk.mapIndexed { idx, genre ->
                        val safe = genre.replace("\"", "\\\"")
                        """
                        g$idx: Page(page: 1, perPage: 16) {
                          media(type: MANGA, sort: [POPULARITY_DESC], genre: "$safe", isAdult: false) {
                            $mangaCardFields
                          }
                        }
                        """.trimIndent()
                    }.joinToString("\n")
                    val manhuaPart = if (chunk == mangaGenreNames.chunked(7).last()) {
                        """
                        manhua: Page(page: 1, perPage: 16) {
                          media(type: MANGA, countryOfOrigin: "CN", sort: [TRENDING_DESC], isAdult: false) {
                            $mangaCardFields
                          }
                        }
                        """.trimIndent()
                    } else ""
                    val gData = post("query {\n$aliases\n$manhuaPart\n}").optJSONObject("data")
                    chunk.forEachIndexed { idx, genre ->
                        val arr = gData?.optJSONObject("g$idx")?.optJSONArray("media")
                        if (arr != null) {
                            val list = buildList {
                                for (i in 0 until arr.length()) {
                                    val m = arr.optJSONObject(i) ?: continue
                                    add(parseMangaCard(m))
                                }
                            }
                            if (list.isNotEmpty()) mangaGenreMap[genre] = list
                        }
                    }
                    if (manhuaPart.isNotEmpty()) {
                        val arr = gData?.optJSONObject("manhua")?.optJSONArray("media")
                        if (arr != null) {
                            val list = buildList {
                                for (i in 0 until arr.length()) {
                                    val m = arr.optJSONObject(i) ?: continue
                                    add(parseMangaCard(m))
                                }
                            }
                            if (list.isNotEmpty()) mangaGenreMap["Manhua"] = list
                        }
                    }
                } catch (_: Exception) {}
            }

            MangaHome(
                trending = trending,
                popular = popular,
                topRated = topRated,
                manhwa = manhwa,
                latest = manhwa,
                genres = mangaGenreMap
            )
        } catch (_: Exception) {
            MangaHome()
        }
    }

    suspend fun searchManga(queryText: String, page: Int = 1, perPage: Int = 24): List<MangaCard> = withContext(Dispatchers.IO) {
        if (queryText.isBlank()) return@withContext emptyList()
        try {
            val query = """
                query(${'$'}search: String, ${'$'}page: Int, ${'$'}perPage: Int) {
                  Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                    media(type: MANGA, search: ${'$'}search, sort: [SEARCH_MATCH, POPULARITY_DESC]) {
                      id title { english romaji userPreferred native }
                      coverImage { extraLarge large medium }
                      bannerImage description format status averageScore genres chapters
                    }
                  }
                }
            """.trimIndent()
            val vars = JSONObject().apply {
                put("search", queryText.trim())
                put("page", page)
                put("perPage", perPage)
            }
            val response = post(query, vars)
            val mediaArr = response.optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until mediaArr.length()) {
                    val m = mediaArr.optJSONObject(i) ?: continue
                    add(parseMangaCard(m))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseNovelItem(m: JSONObject): com.nyyrox.aniverse.data.novel.NovelItem {
        val id = m.optInt("id", 0)
        val tObj = m.optJSONObject("title")
        val title = tObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
            ?: tObj?.optString("userPreferred")?.takeIf { it.isNotBlank() && it != "null" }
            ?: tObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
            ?: "Unknown Novel"
        val cover = m.optJSONObject("coverImage")?.let { c ->
            c.optString("extraLarge").takeIf { it.isNotBlank() && it != "null" }
                ?: c.optString("large").takeIf { it.isNotBlank() && it != "null" }
                ?: c.optString("medium")
        } ?: ""
        val score = m.optInt("averageScore", 0)
        val rating = if (score > 0) String.format(java.util.Locale.US, "%.1f", score / 10.0) else null
        val chapters = m.optInt("chapters", 0)
        val stats = buildList {
            if (score > 0) add("${score}%")
            if (chapters > 0) add("$chapters Ch")
            m.optString("status").takeIf { it.isNotBlank() && it != "null" }?.let {
                add(it.lowercase().replaceFirstChar { ch -> ch.uppercase() })
            }
        }.joinToString(" · ").ifBlank { "Light Novel" }
        return com.nyyrox.aniverse.data.novel.NovelItem(
            slug = "al_novel_$id",
            title = title,
            cover = cover,
            stats = stats,
            rating = rating,
            source = "AniList"
        )
    }

    suspend fun fetchNovelHome(): com.nyyrox.aniverse.data.novel.NovelHomeData = withContext(Dispatchers.IO) {
        try {
            val fields = """
                id title { english romaji userPreferred native }
                coverImage { extraLarge large medium }
                bannerImage description format status averageScore genres chapters
            """.trimIndent()
            val query = """
                query {
                  trending: Page(page: 1, perPage: 15) {
                    media(type: MANGA, format: NOVEL, sort: [TRENDING_DESC], isAdult: false) { $fields }
                  }
                  popular: Page(page: 1, perPage: 20) {
                    media(type: MANGA, format: NOVEL, sort: [POPULARITY_DESC], isAdult: false) { $fields }
                  }
                  topRated: Page(page: 1, perPage: 20) {
                    media(type: MANGA, format: NOVEL, sort: [SCORE_DESC], isAdult: false) { $fields }
                  }
                  latest: Page(page: 1, perPage: 20) {
                    media(type: MANGA, format: NOVEL, sort: [UPDATED_AT_DESC], isAdult: false) { $fields }
                  }
                }
            """.trimIndent()
            val data = post(query).optJSONObject("data")
            fun parseList(key: String): List<com.nyyrox.aniverse.data.novel.NovelItem> {
                val arr = data?.optJSONObject(key)?.optJSONArray("media") ?: return emptyList()
                return buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parseNovelItem(it)) }
                    }
                }
            }
            com.nyyrox.aniverse.data.novel.NovelHomeData(
                rankings = parseList("topRated"),
                popular = parseList("popular"),
                lightNovels = parseList("trending"),
                latest = parseList("latest")
            )
        } catch (_: Exception) {
            com.nyyrox.aniverse.data.novel.NovelHomeData()
        }
    }

    suspend fun searchNovels(queryText: String, page: Int = 1, perPage: Int = 24): List<com.nyyrox.aniverse.data.novel.NovelItem> = withContext(Dispatchers.IO) {
        if (queryText.isBlank()) return@withContext emptyList()
        try {
            val query = """
                query(${'$'}search: String, ${'$'}page: Int, ${'$'}perPage: Int) {
                  Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                    media(type: MANGA, format: NOVEL, search: ${'$'}search, sort: [SEARCH_MATCH, POPULARITY_DESC], isAdult: false) {
                      id title { english romaji userPreferred native }
                      coverImage { extraLarge large medium }
                      bannerImage description format status averageScore genres chapters
                    }
                  }
                }
            """.trimIndent()
            val vars = JSONObject().apply {
                put("search", queryText.trim())
                put("page", page)
                put("perPage", perPage)
            }
            val arr = post(query, vars).optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(parseNovelItem(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchMangaDetails(title: String? = null, anilistId: Int? = null): JSONObject? = withContext(Dispatchers.IO) {
        if (title.isNullOrBlank() && (anilistId == null || anilistId <= 0)) return@withContext null
        try {
            val query = """
                query(${'$'}id: Int, ${'$'}search: String) {
                  Media(id: ${'$'}id, search: ${'$'}search, type: MANGA) {
                    id
                    idMal
                    title { romaji english userPreferred native }
                    coverImage { extraLarge large medium }
                    bannerImage
                    description
                    genres
                    status
                    averageScore
                    chapters
                    volumes
                    format
                    countryOfOrigin
                    startDate { year month day }
                    characters(perPage: 12, sort: [ROLE, RELEVANCE]) {
                      nodes {
                        name { full userPreferred }
                        image { large medium }
                      }
                    }
                    relations {
                      edges {
                        relationType
                        node {
                          id
                          type
                          title { userPreferred english romaji }
                          coverImage { large }
                          format
                          status
                          episodes
                          nextAiringEpisode { episode airingAt timeUntilAiring }
                        }
                      }
                    }
                    staff(perPage: 6, sort: [RELEVANCE]) {
                      edges {
                        role
                        node { name { full } }
                      }
                    }
                  }
                }
            """.trimIndent()
            val variables = JSONObject().apply {
                if (anilistId != null && anilistId > 0) put("id", anilistId)
                else if (!title.isNullOrBlank()) put("search", title.trim())
            }
            val response = post(query, variables)
            response.optJSONObject("data")?.optJSONObject("Media")
        } catch (_: Exception) {
            null
        }
    }
}
