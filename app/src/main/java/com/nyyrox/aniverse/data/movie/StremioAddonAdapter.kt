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
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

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
        val resArr = obj.optJSONArray("resources")
        if (resArr != null) {
            for (i in 0 until resArr.length()) {
                val el = resArr.opt(i)
                when (el) {
                    is String -> resources += el.lowercase()
                    is JSONObject -> el.optString("name").takeIf { it.isNotBlank() }?.let { resources += it.lowercase() }
                }
            }
        }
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

        val normId = (idRaw.ifBlank { nameRaw })
            .lowercase()
            .replace(Regex("""[^a-z0-9_]+"""), "_")
            .trim('_')
            .ifBlank { "addon_${manifestUrl.hashCode().toUInt()}" }
        val baseUrl = addonBaseOriginUrl(manifestUrl)
        val hasSubtitlesResource = resources.any { it == "subtitles" }
        val storedTypes = (types.ifEmpty { listOf("movie", "series") } + if (hasSubtitlesResource) listOf("subtitles_supported") else emptyList()).distinct()

        return InstalledExtensionPlugin(
            id = normId,
            name = nameRaw.ifBlank { idRaw },
            kind = ExtensionKind.STREMIO_ADDON,
            version = obj.optString("version").ifBlank { "1.0.0" },
            manifestUrl = normalizeManifestUrl(manifestUrl),
            sourceUrl = baseUrl,
            iconUrl = obj.optString("logo").ifBlank { obj.optString("icon") }.trim(),
            author = obj.optString("contactEmail").ifBlank { obj.optString("author") }.trim(),
            description = obj.optString("description").trim(),
            types = storedTypes,
            idPrefixes = idPrefixes.ifEmpty { listOf("tt", "tmdb") },
            enabled = true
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
        imdbId: String?
    ): List<String> {
        val isTv = type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)
        val prefixes = addon.idPrefixes.map { it.lowercase() }
        val allowImdb = prefixes.isEmpty() || prefixes.any { it == "tt" || it == "imdb" || it == "tt:" }
        val allowTmdb = prefixes.isEmpty() || prefixes.any { it.startsWith("tmdb") }

        val out = mutableListOf<String>()
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt") }
        if (allowImdb && cleanImdb != null) {
            out += if (isTv) "$cleanImdb:$season:$episode" else cleanImdb
        }
        if ((allowTmdb || out.isEmpty()) && tmdbId > 0) {
            val tBase = "tmdb:$tmdbId"
            out += if (isTv) "$tBase:$season:$episode" else tBase
        }
        return out.distinct()
    }

    internal fun parseStreamsResponse(
        rawJson: String,
        addonName: String,
        titleHint: String = ""
    ): List<ParsedStremioStream> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("streams") ?: return emptyList()
        val out = mutableListOf<ParsedStremioStream>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val directUrl = obj.optString("url").trim()
                .ifBlank { obj.optString("externalUrl").trim() }
            if (!directUrl.startsWith("http")) continue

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
        return out.distinctBy { it.url }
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
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val stremioType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) {
            "series"
        } else {
            "movie"
        }
        val baseUrl = addon.sourceUrl.ifBlank { addonBaseOriginUrl(addon.manifestUrl) }.trimEnd('/')
        if (!baseUrl.startsWith("http")) return@withContext null

        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: CloudStreamMovieProviders.lookupImdbId(tmdbId, if (stremioType == "series") "tv" else "movie")
        val mediaIds = buildCandidateMediaIds(addon, tmdbId, type, season, episode, resolvedImdb)
        if (mediaIds.isEmpty()) return@withContext null

        val queryTail = addon.manifestUrl.substringAfter("?", "").takeIf { it.isNotBlank() }?.let { "?$it" }.orEmpty()
        var parsedStreams: List<ParsedStremioStream> = emptyList()
        val extraSubs = mutableListOf<MovieSubtitle>()

        for (mediaId in mediaIds) {
            val encodedId = URLEncoder.encode(mediaId, "UTF-8").replace("+", "%20")
            val streamEndpoint = "$baseUrl/stream/$stremioType/$encodedId.json$queryTail"
            val subEndpoint = if (addon.types.contains("subtitles_supported")) {
                "$baseUrl/subtitles/$stremioType/$encodedId.json$queryTail"
            } else null

            coroutineScope {
                val streamsJob = async {
                    withTimeoutOrNull(14_000L) {
                        val req = Request.Builder()
                            .url(streamEndpoint)
                            .header("Accept", "application/json")
                            .header("User-Agent", "Mozilla/5.0 ZenkaiStremio/1.0")
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) parseStreamsResponse(resp.body.string(), addon.name, title.orEmpty())
                            else emptyList()
                        }
                    }.orEmpty()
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
                parsedStreams = streamsJob.await()
                extraSubs += subsJob.await()
            }
            if (parsedStreams.isNotEmpty()) break
        }

        if (parsedStreams.isEmpty()) return@withContext null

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
