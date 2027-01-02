package com.nyyrox.aniverse.data.movie

import com.nyyrox.aniverse.data.config.ExtensionKind
import com.nyyrox.aniverse.data.config.InstalledExtensionPlugin
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Layer 3 Universal Stremio HTTP Addon Adapter (`/manifest.json` + `/stream/{type}/{id}.json`).
 *
 * Allows any Stremio HTTP addon (`WebStreamr`, `AIOStreams`, `stremio-consumet-addon`,
 * custom Cloudflare Worker scrapers, etc.) to act as a live server in Zenkai with:
 * - Zero additional dependencies
 * - Automatic extraction of `behaviorHints.proxyHeaders.request`, video size & quality/HDR/audio specs
 * - Delegation of raw file-host URLs (HubCloud, GDFlix, Dood, GoFile, Videostr, etc.) to
 *   [CloudStreamLinkExtractor.extractAny]
 * - Automatic addon `/subtitles/{type}/{id}.json` attachment.
 */
object StremioAddonAdapter {

    private val httpClient = ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(28, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    internal data class AnimeExternalIds(
        val malId: Int? = null,
        val kitsuId: Int? = null,
        val imdbId: String? = null
    )

    private val animeExternalIdsCache = java.util.concurrent.ConcurrentHashMap<Int, AnimeExternalIds>()

    internal fun encodeStremioPathId(mediaId: String): String =
        mediaId.split(":").joinToString(":") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }

    internal suspend fun lookupAnimeExternalIds(anilistId: Int, title: String? = null): AnimeExternalIds = withContext(Dispatchers.IO) {
        if (anilistId > 0) {
            animeExternalIdsCache[anilistId]?.let { return@withContext it }
        }
        var mal: Int? = null
        var kitsu: Int? = null
        var imdb: String? = null

        if (anilistId > 0) {
            val armRaw = withTimeoutOrNull(5_000L) {
                CloudStreamLinkExtractor.httpGet("https://arm.haglund.dev/api/v2/ids?source=anilist&id=$anilistId")
            }
            if (!armRaw.isNullOrBlank()) {
                runCatching {
                    val obj = JSONObject(armRaw)
                    mal = obj.optInt("myanimelist", 0).takeIf { it > 0 }
                    kitsu = obj.optInt("kitsu", 0).takeIf { it > 0 }
                    imdb = obj.optString("imdb").trim().takeIf { it.startsWith("tt") }
                }
            }
        }
        if (kitsu == null && !title.isNullOrBlank()) {
            val cleanT = title.replace(Regex("""\s*\(\d{4}\)\s*$"""), "").trim()
            if (cleanT.length >= 2) {
                val kitsuRaw = withTimeoutOrNull(5_000L) {
                    CloudStreamLinkExtractor.httpGet(
                        "https://kitsu.io/api/edge/anime?filter[text]=${URLEncoder.encode(cleanT, "UTF-8")}&page[limit]=1"
                    )
                }
                if (!kitsuRaw.isNullOrBlank()) {
                    runCatching {
                        kitsu = JSONObject(kitsuRaw).optJSONArray("data")?.optJSONObject(0)?.optString("id")?.toIntOrNull()
                    }
                }
            }
        }
        AnimeExternalIds(malId = mal, kitsuId = kitsu, imdbId = imdb).also { res ->
            if (anilistId > 0 && (mal != null || kitsu != null || imdb != null)) {
                animeExternalIdsCache[anilistId] = res
            }
        }
    }

    internal data class ParsedStremioStream(
        val url: String,
        val displayTitle: String,
        val resolutionNum: Int,
        val format: String,
        val headers: Map<String, String>,
        val sizeBytes: Long?,
        val sizeLabel: String?,
        val specTag: String,
        val isHostPage: Boolean
    )

    fun normalizeManifestUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        val withoutScheme = clean.replaceFirst(Regex("""^stremio://""", RegexOption.IGNORE_CASE), "https://")
        val noQuery = withoutScheme.substringBefore("?").trimEnd('/')
        return if (noQuery.endsWith("/manifest.json", ignoreCase = true)) {
            withoutScheme
        } else {
            "${withoutScheme.trimEnd('/')}/manifest.json"
        }
    }

    fun addonBaseOriginUrl(manifestUrl: String): String {
        val normalized = normalizeManifestUrl(manifestUrl)
        val noQuery = normalized.substringBefore("?")
        return noQuery.removeSuffix("/manifest.json").trimEnd('/')
    }

    fun parseManifest(rawJson: String, manifestUrl: String): InstalledExtensionPlugin? {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val idRaw = obj.optString("id").trim()
        val nameRaw = obj.optString("name").trim()
        val hasResources = obj.has("resources")
        val hasTypes = obj.has("types")
        if ((idRaw.isBlank() && nameRaw.isBlank()) || (!hasResources && !hasTypes)) return null

        val resources = mutableListOf<String>()
        val resIdPrefixes = mutableListOf<String>()
        val resArr = obj.optJSONArray("resources")
        if (resArr != null) {
            for (i in 0 until resArr.length()) {
                val el = resArr.opt(i)
                when (el) {
                    is String -> resources += el.lowercase()
                    is JSONObject -> {
                        val rName = el.optString("name").trim().lowercase()
                        if (rName.isNotBlank()) resources += rName
                        if (rName == "stream") {
                            el.optJSONArray("idPrefixes")?.let { pArr ->
                                for (j in 0 until pArr.length()) {
                                    pArr.optString(j).takeIf { it.isNotBlank() }?.let { resIdPrefixes += it.lowercase() }
                                }
                            }
                        }
                    }
                }
            }
        }
        val hasStreamResource = resources.isEmpty() || resources.any { it == "stream" }
        val types = mutableListOf<String>()
        val typesArr = obj.optJSONArray("types")
        if (typesArr != null) {
            for (i in 0 until typesArr.length()) {
                typesArr.optString(i).takeIf { it.isNotBlank() }?.let { types += it.lowercase() }
            }
        }
        val idPrefixes = mutableListOf<String>()
        val prefArr = obj.optJSONArray("idPrefixes")
        if (prefArr != null) {
            for (i in 0 until prefArr.length()) {
                prefArr.optString(i).takeIf { it.isNotBlank() }?.let { idPrefixes += it.lowercase() }
            }
        }
        resIdPrefixes.forEach { if (it !in idPrefixes) idPrefixes += it }

        val catalogMarkers = mutableListOf<String>()
        val catArr = obj.optJSONArray("catalogs")
        if (catArr != null) {
            for (i in 0 until catArr.length()) {
                val cObj = catArr.optJSONObject(i) ?: continue
                val cType = cObj.optString("type").trim().lowercase()
                val cId = cObj.optString("id").trim()
                if (cType.isBlank() || cId.isBlank()) continue
                var supportsSearch = false
                cObj.optJSONArray("extraSupported")?.let { ex ->
                    for (j in 0 until ex.length()) {
                        if (ex.optString(j).equals("search", ignoreCase = true)) supportsSearch = true
                    }
                }
                cObj.optJSONArray("extra")?.let { ex ->
                    for (j in 0 until ex.length()) {
                        val item = ex.opt(j)
                        val eName = when (item) {
                            is String -> item
                            is JSONObject -> item.optString("name")
                            else -> ""
                        }
                        if (eName.equals("search", ignoreCase = true)) supportsSearch = true
                    }
                }
                catalogMarkers += "stremio_cat:$cType:$cId:${if (supportsSearch) "1" else "0"}"
            }
        }

        // If the addon has resources listed but "stream" is not among them, it's metadata-only
        // (e.g., Cinemeta, TMDB catalogs). Still install it but mark types so user knows.
        val streamWarning = if (resources.isNotEmpty() && !hasStreamResource) {
            " [Metadata-only: no stream support — resources: ${resources.joinToString(", ")}]"
        } else ""

        val normId = (idRaw.ifBlank { nameRaw })
            .lowercase()
            .replace(Regex("""[^a-z0-9_]+"""), "_")
            .trim('_')
            .ifBlank { "addon_${manifestUrl.hashCode().toUInt()}" }
        val baseUrl = addonBaseOriginUrl(manifestUrl)
        val hasSubtitlesResource = resources.any { it == "subtitles" }
        val streamMarker = if (hasStreamResource) "stream_supported" else "no_stream"
        val prioritizedCatalogs = catalogMarkers
            .sortedByDescending { it.endsWith(":1") }
            .distinct()
            .take(6)
        val storedTypes = (types.ifEmpty { listOf("movie", "series") } +
            listOfNotNull(
                if (hasSubtitlesResource) "subtitles_supported" else null,
                streamMarker
            ) +
            prioritizedCatalogs).distinct()

        val descRaw = obj.optString("description").trim()
        val finalDesc = if (streamWarning.isNotBlank()) {
            descRaw + streamWarning
        } else descRaw

        return InstalledExtensionPlugin(
            id = normId,
            name = nameRaw.ifBlank { idRaw },
            kind = ExtensionKind.STREMIO_ADDON,
            version = obj.optString("version").ifBlank { "1.0.0" },
            manifestUrl = normalizeManifestUrl(manifestUrl),
            sourceUrl = baseUrl,
            iconUrl = obj.optString("logo").ifBlank { obj.optString("icon") }.trim(),
            author = obj.optString("contactEmail").ifBlank { obj.optString("author") }.trim(),
            description = finalDesc,
            types = storedTypes,
            idPrefixes = idPrefixes.ifEmpty { listOf("tt", "tmdb") },
            enabled = hasStreamResource  // Auto-disable metadata-only addons
        )
    }

    suspend fun fetchManifest(rawUrl: String): InstalledExtensionPlugin? = withContext(Dispatchers.IO) {
        val mUrl = normalizeManifestUrl(rawUrl)
        val body = runCatching {
            val req = Request.Builder()
                .url(mUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0 ZenkaiStremio/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            }
        }.getOrNull() ?: return@withContext null
        parseManifest(body, mUrl)
    }

    internal fun buildCandidateMediaIds(
        addon: InstalledExtensionPlugin,
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        imdbId: String?,
        anilistId: Int? = null,
        malId: Int? = null,
        kitsuId: Int? = null,
        animeEpisode: Int? = null
    ): List<String> {
        val isTv = type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)
        val isMovie = type.equals("movie", ignoreCase = true) || type.equals("anime_movie", ignoreCase = true)
        val isAnime = type.equals("anime", ignoreCase = true) || (anilistId ?: 0) > 0 || (kitsuId ?: 0) > 0 || (malId ?: 0) > 0
        val isEpisodicSeries = isTv || (isAnime && !isMovie)
        val animeEp = animeEpisode ?: episode
        val prefixes = addon.idPrefixes.map { it.lowercase().trimEnd(':') }
        val allowImdb = prefixes.isEmpty() || prefixes.any { it == "tt" || it == "imdb" }
        val allowTmdb = prefixes.isEmpty() || prefixes.any { it.startsWith("tmdb") }
        val allowKitsu = prefixes.isEmpty() || prefixes.any { it == "kitsu" }
        val allowMal = prefixes.any { it == "mal" }
        val allowAnilist = prefixes.any { it == "anilist" }

        val out = mutableListOf<String>()
        if (allowKitsu && kitsuId != null && kitsuId > 0) {
            out += if (isEpisodicSeries) "kitsu:$kitsuId:$animeEp" else "kitsu:$kitsuId"
        }
        if (allowMal && malId != null && malId > 0) {
            out += if (isEpisodicSeries) "mal:$malId:$animeEp" else "mal:$malId"
        }
        if (allowAnilist && anilistId != null && anilistId > 0) {
            out += if (isEpisodicSeries) "anilist:$anilistId:$animeEp" else "anilist:$anilistId"
        }
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt") }
        if (allowImdb && cleanImdb != null) {
            out += if (isEpisodicSeries) "$cleanImdb:$season:$episode" else cleanImdb
        }
        if ((allowTmdb || out.isEmpty()) && tmdbId > 0) {
            val tBase = "tmdb:$tmdbId"
            out += if (isEpisodicSeries) "$tBase:$season:$episode" else tBase
        }
        return out.distinct()
    }

    internal data class ParsedStreamsOutcome(
        val streams: List<ParsedStremioStream>,
        val torrentInfoHashCount: Int = 0,
        val youtubeIdCount: Int = 0,
        val torrentUris: List<String> = emptyList()
    )

    internal fun parseStreamsResponse(
        rawJson: String,
        addonName: String,
        titleHint: String = ""
    ): List<ParsedStremioStream> = parseStreamsResponseDetailed(rawJson, addonName, titleHint).streams

    internal fun parseStreamsResponseDetailed(
        rawJson: String,
        addonName: String,
        titleHint: String = ""
    ): ParsedStreamsOutcome {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return ParsedStreamsOutcome(emptyList())
        val arr = root.optJSONArray("streams") ?: return ParsedStreamsOutcome(emptyList())
        val out = mutableListOf<ParsedStremioStream>()
        val collectedTorrents = linkedSetOf<String>()
        var torrentCount = 0
        var ytCount = 0

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val directUrl = obj.optString("url").trim()
                .ifBlank { obj.optString("externalUrl").trim() }
            if (directUrl.startsWith("magnet:", ignoreCase = true) ||
                directUrl.substringBefore("?").endsWith(".torrent", ignoreCase = true)
            ) {
                torrentCount++
                collectedTorrents += directUrl
                continue
            }
            if (!directUrl.startsWith("http")) {
                val infoHash = obj.optString("infoHash").trim()
                if (infoHash.isNotBlank()) {
                    torrentCount++
                    val displayName = obj.optString("title").ifBlank { obj.optString("name") }.ifBlank { titleHint }
                    val dnParam = if (displayName.isNotBlank()) "&dn=${URLEncoder.encode(displayName, "UTF-8")}" else ""
                    val trackers = buildString {
                        val srcs = obj.optJSONArray("sources")
                        if (srcs != null) {
                            for (tIdx in 0 until srcs.length()) {
                                val tr = srcs.optString(tIdx).removePrefix("tracker:").trim()
                                if (tr.startsWith("udp://", true) || tr.startsWith("http", true) || tr.startsWith("ws", true)) {
                                    append("&tr=").append(URLEncoder.encode(tr, "UTF-8"))
                                }
                            }
                        }
                    }
                    collectedTorrents += "magnet:?xt=urn:btih:$infoHash$dnParam$trackers"
                }
                if (obj.optString("ytId").isNotBlank()) ytCount++
                continue
            }

            val nameStr = obj.optString("name").trim()
            val descStr = obj.optString("description").trim()
                .ifBlank { obj.optString("title").trim() }
            val hintsObj = obj.optJSONObject("behaviorHints")
            val filename = hintsObj?.optString("filename").orEmpty().trim()
            val hintSize = hintsObj?.optLong("videoSize", 0L)?.takeIf { it > 0L }

            val combined = listOf(nameStr, descStr, filename, titleHint, directUrl)
                .filter { it.isNotBlank() }
                .joinToString(" ")

            val res = CloudStreamLinkExtractor.parseResolutionOrNull(combined)
                ?: CloudStreamLinkExtractor.inferResolutionFromSize(hintSize)
                ?: 1080
            val parsedSize = hintSize?.let { it to (CloudStreamLinkExtractor.formatBytes(it) ?: "") }
                ?: CloudStreamLinkExtractor.parseSizeInfo(combined)
            val specTag = CloudStreamLinkExtractor.extractSpecTag(combined)

            val headers = linkedMapOf<String, String>()
            hintsObj?.optJSONObject("proxyHeaders")?.optJSONObject("request")?.let { hObj ->
                val keys = hObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = hObj.optString(k).trim()
                    if (v.isNotBlank()) headers[k] = v
                }
            }

            val low = directUrl.lowercase()
            val cleanNoQuery = low.substringBefore("?")
            val isDirectMedia = cleanNoQuery.endsWith(".m3u8") ||
                cleanNoQuery.endsWith(".mp4") ||
                cleanNoQuery.endsWith(".mkv") ||
                cleanNoQuery.endsWith(".webm")
            val isKnownHost = !isDirectMedia && CloudStreamMovieProviders.isSupportedHostUrl(directUrl)
            val format = when {
                low.contains(".m3u8") -> "hls"
                low.contains(".mkv") || filename.contains(".mkv", true) -> "mkv"
                else -> "mp4"
            }

            val labelPart = listOfNotNull(
                addonName.takeIf { it.isNotBlank() },
                nameStr.lines().firstOrNull()?.takeIf { it.isNotBlank() && !it.equals(addonName, true) },
                CloudStreamLinkExtractor.formatQualityLabel(res)
            ).distinct().joinToString(" · ")

            out += ParsedStremioStream(
                url = directUrl,
                displayTitle = labelPart.ifBlank { "$addonName · ${CloudStreamLinkExtractor.formatQualityLabel(res)}" },
                resolutionNum = res,
                format = format,
                headers = headers,
                sizeBytes = parsedSize?.first,
                sizeLabel = parsedSize?.second?.takeIf { it.isNotBlank() },
                specTag = specTag,
                isHostPage = isKnownHost
            )
        }
        return ParsedStreamsOutcome(
            streams = out.distinctBy { it.url },
            torrentInfoHashCount = torrentCount,
            youtubeIdCount = ytCount,
            torrentUris = collectedTorrents.toList()
        )
    }

    private fun normalizeCatalogTitle(raw: String): String =
        raw.lowercase()
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace("&", " and ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()

    private fun scoreTitleMatch(candidate: String, target: String): Int {
        val cNorm = normalizeCatalogTitle(candidate)
        val tNorm = normalizeCatalogTitle(target)
        if (cNorm.isBlank() || tNorm.isBlank()) return 0
        if (cNorm == tNorm) return 100
        if (cNorm.startsWith(tNorm) || tNorm.startsWith(cNorm)) return 85
        val tWords = tNorm.split(" ").filter { it.length >= 2 }.toSet()
        val cWords = cNorm.split(" ").filter { it.length >= 2 }.toSet()
        if (tWords.isEmpty() || cWords.isEmpty()) return 0
        val overlap = tWords.intersect(cWords).size
        return if (overlap == tWords.size) 80
        else ((overlap * 70) / maxOf(tWords.size, cWords.size))
    }

    private suspend fun searchCatalogForCandidateIds(
        baseUrl: String,
        queryTail: String,
        addon: InstalledExtensionPlugin,
        stremioType: String,
        title: String,
        season: Int,
        episode: Int
    ): List<String> = withContext(Dispatchers.IO) {
        val cleanTitle = title.replace(Regex("""\s*\(\d{4}\)\s*$"""), "").trim()
        if (cleanTitle.length < 2) return@withContext emptyList()

        // Recover catalog definitions from stored types OR lazily from manifestUrl for older installs
        val storedCats = addon.types.filter { it.startsWith("stremio_cat:") }
        val catalogMarkers = if (storedCats.isNotEmpty()) {
            storedCats
        } else {
            val refreshed = addon.manifestUrl.takeIf { it.startsWith("http") }?.let { fetchManifest(it) }
            refreshed?.types?.filter { it.startsWith("stremio_cat:") }.orEmpty()
        }

        val matchingCats = catalogMarkers.mapNotNull { marker ->
            val parts = marker.split(":")
            if (parts.size < 4) return@mapNotNull null
            val catType = parts[1]
            val catId = parts.subList(2, parts.size - 1).joinToString(":")
            val hasSearch = parts.last() == "1"
            if (catType.equals(stremioType, ignoreCase = true) || catType == "movie" && stremioType == "movie") {
                Triple(catType, catId, hasSearch)
            } else null
        }.sortedByDescending { it.third }

        val encodedQ = URLEncoder.encode(cleanTitle, "UTF-8").replace("+", "%20")
        val scoredCandidates = mutableListOf<Pair<Int, String>>()

        // First query searchable catalogs; then up to 2 curated list catalogs (like Public Domain Movies)
        var nonSearchTried = 0
        for ((catType, catId, hasSearch) in matchingCats.take(4)) {
            if (!hasSearch && nonSearchTried >= 2) continue
            if (!hasSearch) nonSearchTried++
            val encodedCatId = URLEncoder.encode(catId, "UTF-8").replace("+", "%20")
            val endpoint = if (hasSearch) {
                "$baseUrl/catalog/$catType/$encodedCatId/search=$encodedQ.json$queryTail"
            } else {
                "$baseUrl/catalog/$catType/$encodedCatId.json$queryTail"
            }
            val raw = withTimeoutOrNull(8_000L) {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("Accept", "application/json")
                    .header("User-Agent", "Mozilla/5.0 ZenkaiStremio/1.0")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body.string() else null
                }
            } ?: continue

            val metas = runCatching { JSONObject(raw).optJSONArray("metas") }.getOrNull() ?: continue
            for (i in 0 until metas.length()) {
                val m = metas.optJSONObject(i) ?: continue
                val mId = m.optString("id").trim()
                val mName = m.optString("name").trim()
                if (mId.isBlank() || mName.isBlank()) continue
                val score = scoreTitleMatch(mName, cleanTitle)
                if (score >= 70) {
                    scoredCandidates += score to mId
                }
            }
            if (scoredCandidates.any { it.first >= 95 }) break
        }

        val topIds = scoredCandidates.sortedByDescending { it.first }
            .map { it.second }
            .distinct()
            .take(3)

        if (stremioType != "series" || topIds.isEmpty()) return@withContext topIds

        // For series, check /meta/{type}/{id}.json for matching season+episode video id before fallback
        val seriesOut = mutableListOf<String>()
        for (metaId in topIds) {
            val encMetaId = encodeStremioPathId(metaId)
            val metaRaw = withTimeoutOrNull(6_000L) {
                val req = Request.Builder()
                    .url("$baseUrl/meta/$stremioType/$encMetaId.json$queryTail")
                    .header("Accept", "application/json")
                    .header("User-Agent", "Mozilla/5.0 ZenkaiStremio/1.0")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body.string() else null
                }
            }
            val matchedVideoId = runCatching {
                val videos = JSONObject(metaRaw ?: return@runCatching null)
                    .optJSONObject("meta")?.optJSONArray("videos") ?: return@runCatching null
                (0 until videos.length()).firstNotNullOfOrNull { idx ->
                    val v = videos.optJSONObject(idx) ?: return@firstNotNullOfOrNull null
                    val vS = v.optInt("season", -1)
                    val vE = v.optInt("episode", -1)
                    if (vS == season && vE == episode) v.optString("id").takeIf { it.isNotBlank() } else null
                }
            }.getOrNull()
            if (matchedVideoId != null) seriesOut += matchedVideoId
            seriesOut += "$metaId:$season:$episode"
        }
        seriesOut.distinct()
    }

    internal fun parseSubtitlesResponse(rawJson: String, addonName: String): List<MovieSubtitle> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("subtitles") ?: return emptyList()
        val subs = mutableListOf<MovieSubtitle>()
        for (i in 0 until arr.length()) {
            val sObj = arr.optJSONObject(i) ?: continue
            val u = sObj.optString("url").trim()
            if (!u.startsWith("http")) continue
            val langRaw = sObj.optString("lang").ifBlank { sObj.optString("label", "English") }
            val norm = SubtitleRepository.normalizeLanguage(langRaw)
            subs += MovieSubtitle(
                id = sObj.optString("id").ifBlank { "stremio_sub_$i" },
                label = norm.ifBlank { langRaw },
                language = norm.ifBlank { langRaw },
                url = u,
                source = addonName
            )
        }
        return subs
    }

    suspend fun resolveStreams(
        addon: InstalledExtensionPlugin,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null,
        anilistId: Int? = null,
        malId: Int? = null,
        kitsuId: Int? = null,
        animeEpisode: Int? = null,
        preferredVideoId: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        // Check if this addon actually supports streaming
        val hasStreamSupport = addon.types.contains("stream_supported") ||
            !addon.types.contains("no_stream")  // Legacy addons without marker are assumed to support streams
        if (!hasStreamSupport) {
            // Metadata-only addon (e.g., Cinemeta, TMDB catalog) — cannot provide streams
            return@withContext MovieStreamResult(
                success = false,
                server = addon.name,
                title = title ?: "",
                streamUrl = "",
                quality = "N/A",
                error = "${addon.name} is a metadata/catalog addon and does not provide streams. Only addons with 'stream' resource can play content. Try Torrentio, MediaFusion, or other streaming addons instead."
            )
        }

        val stremioType = when {
            type.equals("live", ignoreCase = true) || type.equals("channel", ignoreCase = true) -> "tv"
            type.equals("movie", ignoreCase = true) || type.equals("anime_movie", ignoreCase = true) || type.equals("torrent", ignoreCase = true) -> "movie"
            type.equals("anime", ignoreCase = true) && addon.types.any { it.equals("anime", ignoreCase = true) } -> "anime"
            type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true) || type.equals("anime", ignoreCase = true) -> "series"
            else -> "movie"
        }
        val baseUrl = addon.sourceUrl.ifBlank { addonBaseOriginUrl(addon.manifestUrl) }.trimEnd('/')
        if (!baseUrl.startsWith("http")) return@withContext null

        val animeIds = if ((anilistId ?: 0) > 0 && (malId == null || kitsuId == null)) {
            lookupAnimeExternalIds(anilistId ?: 0, title)
        } else null
        val effMalId = malId ?: animeIds?.malId
        val effKitsuId = kitsuId ?: animeIds?.kitsuId

        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: animeIds?.imdbId
            ?: if (tmdbId > 0) CloudStreamMovieProviders.lookupImdbId(tmdbId, if (stremioType == "movie") "movie" else "tv") else null
        val builtIds = buildCandidateMediaIds(
            addon = addon,
            tmdbId = tmdbId,
            type = type,
            season = season,
            episode = episode,
            imdbId = resolvedImdb,
            anilistId = anilistId,
            malId = effMalId,
            kitsuId = effKitsuId,
            animeEpisode = animeEpisode
        )
        val mediaIds = listOfNotNull(preferredVideoId?.takeIf { it.isNotBlank() }) +
            builtIds.filterNot { it == preferredVideoId }
        if (mediaIds.isEmpty() && title.isNullOrBlank()) return@withContext null

        val queryTail = addon.manifestUrl.substringAfter("?", "").takeIf { it.isNotBlank() }?.let { "?$it" }.orEmpty()
        var parsedStreams: List<ParsedStremioStream> = emptyList()
        val extraSubs = mutableListOf<MovieSubtitle>()
        var totalTorrentCount = 0
        var totalYtCount = 0
        val collectedTorrentUris = linkedSetOf<String>()
        val triedIds = mutableListOf<String>()

        suspend fun queryMediaIds(candidateIds: List<String>, targetType: String = stremioType) {
            for (mediaId in candidateIds) {
                val traceKey = "$targetType:$mediaId"
                if (traceKey in triedIds) continue
                triedIds += traceKey
                val encodedId = encodeStremioPathId(mediaId)
                val streamEndpoint = "$baseUrl/stream/$targetType/$encodedId.json$queryTail"
                val subEndpoint = if (addon.types.contains("subtitles_supported")) {
                    "$baseUrl/subtitles/$targetType/$encodedId.json$queryTail"
                } else null

                var outcome = ParsedStreamsOutcome(emptyList())
                coroutineScope {
                    val streamsJob = async {
                        withTimeoutOrNull(26_000L) {
                            val req = Request.Builder()
                                .url(streamEndpoint)
                                .header("Accept", "application/json")
                                .header("User-Agent", "Mozilla/5.0 ZenkaiStremio/1.0")
                                .build()
                            httpClient.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) parseStreamsResponseDetailed(resp.body.string(), addon.name, title.orEmpty())
                                else ParsedStreamsOutcome(emptyList())
                            }
                        } ?: ParsedStreamsOutcome(emptyList())
                    }
                    val subsJob = async {
                        if (subEndpoint == null) return@async emptyList()
                        withTimeoutOrNull(6_000L) {
                            val req = Request.Builder()
                                .url(subEndpoint)
                                .header("Accept", "application/json")
                                .header("User-Agent", "Mozilla/5.0 ZenkaiStremio/1.0")
                                .build()
                            httpClient.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) parseSubtitlesResponse(resp.body.string(), addon.name)
                                else emptyList()
                            }
                        }.orEmpty()
                    }
                    outcome = streamsJob.await()
                    extraSubs += subsJob.await()
                }
                totalTorrentCount += outcome.torrentInfoHashCount
                totalYtCount += outcome.youtubeIdCount
                collectedTorrentUris += outcome.torrentUris
                if (outcome.streams.isNotEmpty()) {
                    parsedStreams = outcome.streams
                    break
                }
            }
        }

        queryMediaIds(mediaIds, stremioType)
        if (parsedStreams.isEmpty() && stremioType == "anime" &&
            (addon.types.isEmpty() || addon.types.any { it.equals("series", ignoreCase = true) || it.equals("tv", ignoreCase = true) })
        ) {
            queryMediaIds(mediaIds, "series")
        } else if (parsedStreams.isEmpty() && stremioType != "anime" &&
            addon.types.any { it.equals("anime", ignoreCase = true) } && (anilistId ?: 0) > 0
        ) {
            queryMediaIds(mediaIds, "anime")
        }

        // Automatic Catalog Search Fallback (handles Public Domain Movies & custom-ID Stremio addons)
        if (parsedStreams.isEmpty() && !title.isNullOrBlank()) {
            val catalogTypes = if (stremioType == "anime") listOf("anime", "series") else listOf(stremioType)
            for (catType in catalogTypes) {
                val catalogCandidateIds = searchCatalogForCandidateIds(
                    baseUrl = baseUrl,
                    queryTail = queryTail,
                    addon = addon,
                    stremioType = catType,
                    title = title,
                    season = season,
                    episode = episode
                )
                if (catalogCandidateIds.isNotEmpty()) {
                    queryMediaIds(catalogCandidateIds, catType)
                    if (parsedStreams.isNotEmpty()) break
                }
            }
        }

        if (parsedStreams.isEmpty()) {
            val triedText = triedIds.joinToString(", ")
            val torrentUris = collectedTorrentUris.toList()
            val errMsg = when {
                totalTorrentCount > 0 ->
                    "${addon.name} returned $totalTorrentCount P2P torrent stream(s) without direct HTTP URLs. Configure Real-Debrid/TorBox in your addon URL or open the magnet link externally."
                totalYtCount > 0 ->
                    "${addon.name} only returned YouTube trailer IDs (ytId) for this title."
                else ->
                    "${addon.name} returned no streams for this title (tried: $triedText)."
            }
            return@withContext MovieStreamResult(
                success = false,
                server = addon.name,
                title = title ?: "",
                streamUrl = "",
                quality = if (torrentUris.isNotEmpty()) "Torrent" else "N/A",
                format = if (torrentUris.isNotEmpty()) "torrent" else "mp4",
                externalTorrentUris = torrentUris,
                error = errMsg
            )
        }

        val directLinks = parsedStreams.filterNot { it.isHostPage }.map { st ->
            ExtractedVideoLink(
                source = addon.name,
                label = st.displayTitle,
                url = st.url,
                qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(st.resolutionNum),
                resolutionNum = st.resolutionNum,
                format = st.format,
                headers = st.headers,
                isSeekable = true,
                sizeBytes = st.sizeBytes,
                sizeLabel = st.sizeLabel,
                specTag = st.specTag
            )
        }

        val hostItems = parsedStreams.filter { it.isHostPage }.take(8)
        val extractedHostLinks = if (hostItems.isNotEmpty()) {
            coroutineScope {
                hostItems.map { item ->
                    async {
                        withTimeoutOrNull(12_000L) {
                            CloudStreamLinkExtractor.extractAny(
                                sourceName = addon.name,
                                rawUrl = item.url,
                                resolutionHint = item.resolutionNum,
                                sizeHint = if (item.sizeBytes != null && item.sizeLabel != null) item.sizeBytes to item.sizeLabel else null,
                                specHint = item.specTag
                            )
                        }.orEmpty()
                    }
                }.awaitAll().flatten()
            }
        } else emptyList()

        val allLinks = (directLinks + extractedHostLinks).distinctBy { it.url }
        if (allLinks.isEmpty()) return@withContext null

        CloudStreamMovieProviders.buildResult(
            serverId = addon.serverId,
            tmdbId = tmdbId,
            targetType = if (stremioType == "series") "tv" else "movie",
            season = season,
            episode = episode,
            title = title ?: "Playing",
            imdbId = resolvedImdb.orEmpty(),
            links = allLinks,
            nativeSubtitles = extraSubs.distinctBy { it.url },
            onPartialResult = onPartialResult
        )
    }
}
