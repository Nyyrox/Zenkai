package com.nyyrox.aniverse.data.movie

import android.util.Log
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI
import java.net.URLEncoder

/**
 * Curated CloudStream-based direct IMDb & Regional Indian multi-audio providers:
 * - Top IMDb #1: HDHub4u (Dual Audio / 4K / Movies & Series via Pingora JSON)
 * - Top IMDb #2: MoviesDrive (Dual Audio / 4K / Movies & Series via Typesense JSON)
 * - Regional #1: Bollyflix (Hindi + Dual Audio / Series)
 * - Regional #2: RogMovies + VegaMovies fallback (Bollywood & Hindi Dubbed / Google CDN)
 * - Easy JSON Cascade Fallback: tries fast IMDb JSON endpoints automatically when primary fails.
 */
internal object CloudStreamMovieProviders {

    private const val TAG = "CSMovieProviders"

    private fun parseTargetYearInt(year: String?): Int? =
        year?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1901..2100 }

    suspend fun lookupImdbId(tmdbId: Int, type: String): String? = resolveImdbId(tmdbId, type)

    fun isSupportedHostUrl(url: String): Boolean = isSupportedHost(url)

    suspend fun resolveByServer(
        serverId: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        year: String? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null,
        overridePostUrl: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) "tv" else "movie"
        val targetYearNum = parseTargetYearInt(year)
        val normServer = serverId.lowercase().trim()
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: resolveImdbId(tmdbId, targetType)
            ?: if (normServer in setOf("vaplayer", "showbox") && overridePostUrl.isNullOrBlank()) return@withContext null else ""

        val links = kotlinx.coroutines.withTimeoutOrNull(45000L) {
            when (normServer) {
                "hdhub4u" -> resolveHdHub4u(resolvedImdb, targetType, season, episode, title, targetYearNum, overridePostUrl)
                "moviesdrive" -> resolveMoviesDrive(resolvedImdb, targetType, season, episode, title, targetYearNum, overridePostUrl)
                "moviesmod" -> resolveMoviesMod(resolvedImdb, targetType, season, episode, title, targetYearNum, overridePostUrl)
                "bollyflix" -> resolveBollyflix(resolvedImdb, targetType, season, episode, title, targetYearNum, overridePostUrl)
                "rogmovies", "vegamovies" -> resolveRogOrVega(resolvedImdb, targetType, season, episode, title, targetYearNum, overridePostUrl)
                "uhdmovies" -> resolveUhdMovies(resolvedImdb, targetType, season, episode, title, targetYearNum, overridePostUrl)
                "4khdhub" -> resolve4kHdHubLinks(overridePostUrl, cleanSearchTitle(title), targetType, season, episode, targetYearNum)
                "hdplay4u" -> resolveHdPlay4u(resolvedImdb, targetType, season, episode, title, overridePostUrl)
                "streamplay" -> resolveStreamPlay(tmdbId, targetType, season, episode, title, targetYearNum)
                "vidrock" -> fetchVidRockDirectStreams(tmdbId, targetType, season, episode)
                "fmftp" -> resolveFmFtp(tmdbId, resolvedImdb, targetType, season, episode, title, targetYearNum)
                "vaplayer" -> resolveVaPlayer(resolvedImdb, targetType, season, episode)
                "showbox" -> resolveShowbox(resolvedImdb, targetType, season, episode)
                "dudefilms" -> resolveDudeFilms(resolvedImdb, targetType, season, episode, title, targetYearNum, overridePostUrl)
                else -> emptyList()
            }
        }.orEmpty()

        buildResult(
            serverId = serverId,
            tmdbId = tmdbId,
            targetType = targetType,
            season = season,
            episode = episode,
            title = title ?: "Playing",
            imdbId = resolvedImdb,
            links = links,
            onPartialResult = onPartialResult
        )
    }

    /**
     * Direct HTTP + AES decryption resolver for hybrid embed servers (VidLink, VidFast, VidCore, VidZee).
     * Runs before slow WebView StreamSniffer; callers seamlessly fall back to StreamSniffer/IframePlayerView if null.
     */
    suspend fun resolveEmbedDirect(
        serverId: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        year: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val norm = serverId.lowercase().trim()
        val targetType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) "tv" else "movie"
        if (tmdbId <= 0) return@withContext null
        val multiDecBase = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getMultiDecryptApiBase()
        val outSubs = mutableListOf<MovieSubtitle>()
        val links = kotlinx.coroutines.withTimeoutOrNull(8500L) {
            when (norm) {
                "vidlink" -> resolveVidLinkDirect(tmdbId, targetType, season, episode, multiDecBase, outSubs)
                "vidzee" -> resolveVidZeeDirect(tmdbId, targetType, season, episode, outSubs)
                "vidfast" -> resolveVidFastDirect(tmdbId, targetType, season, episode, multiDecBase, outSubs)
                "vidcore" -> resolveVidCoreDirect(tmdbId, targetType, season, episode, multiDecBase, outSubs)
                else -> emptyList()
            }
        }.orEmpty()
        if (links.isEmpty()) return@withContext null
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }.orEmpty()
        buildResult(
            serverId = norm,
            tmdbId = tmdbId,
            targetType = targetType,
            season = season,
            episode = episode,
            title = title ?: "Playing",
            imdbId = resolvedImdb,
            links = links,
            nativeSubtitles = outSubs.distinctBy { it.url }
        )
    }

    internal suspend fun resolveVidLinkDirect(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        multiDecBase: String,
        subsOut: MutableList<MovieSubtitle>
    ): List<ExtractedVideoLink> {
        val encJson = CloudStreamLinkExtractor.httpGet("$multiDecBase/enc-vidlink?text=$tmdbId") ?: return emptyList()
        val encToken = runCatching { JSONObject(encJson).optString("result") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        val vidlinkBase = CloudStreamLinkExtractor.getDynamicBaseUrl("vidlink", "https://vidlink.pro")
        val epUrl = if (type == "movie") "$vidlinkBase/api/b/movie/$encToken" else "$vidlinkBase/api/b/tv/$encToken/$season/$episode"
        val rawEp = CloudStreamLinkExtractor.httpGet(
            url = epUrl,
            referer = "$vidlinkBase/",
            origin = vidlinkBase,
            extraHeaders = mapOf(
                "User-Agent" to "Mozilla/5.0 (Linux; Android 11; Mi 9T Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/95.0.4638.69 Mobile Safari/537.36 EdgA/95.0.1020.48"
            )
        ) ?: return emptyList()
        val (links, subs) = parseVidLinkResponseJson(rawEp, vidlinkBase)
        subsOut += subs
        return links
    }

    internal fun parseVidLinkResponseJson(
        rawJson: String,
        vidlinkBase: String = "https://vidlink.pro"
    ): Pair<List<ExtractedVideoLink>, List<MovieSubtitle>> {
        val root = runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(rawJson) as? kotlinx.serialization.json.JsonObject
        }.getOrNull() ?: return emptyList<ExtractedVideoLink>() to emptyList()
        val streamObj = root["stream"] as? kotlinx.serialization.json.JsonObject
            ?: return emptyList<ExtractedVideoLink>() to emptyList()

        fun prim(o: kotlinx.serialization.json.JsonObject, k: String): String =
            (o[k] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.content?.trim().orEmpty()

        val links = mutableListOf<ExtractedVideoLink>()
        val defaultHdrs = mapOf("Referer" to "https://filmboom.top/", "Origin" to "https://filmboom.top")
        val qualitiesObj = streamObj["qualities"] as? kotlinx.serialization.json.JsonObject
        if (qualitiesObj != null) {
            for ((qKey, qVal) in qualitiesObj) {
                val qObj = qVal as? kotlinx.serialization.json.JsonObject ?: continue
                val url = prim(qObj, "url")
                if (!url.startsWith("http")) continue
                val qType = prim(qObj, "type")
                val codec = prim(qObj, "codecName")
                val szBytes = prim(qObj, "size").toLongOrNull()?.takeIf { it > 0L }
                val resNum = qKey.filter { it.isDigit() }.toIntOrNull()
                    ?: CloudStreamLinkExtractor.parseResolutionOrNull(qKey)
                    ?: 1080
                val isHls = qType.contains("m3u8", true) || qType.contains("hls", true) || url.contains(".m3u8", true)
                val hdrsMap = linkedMapOf<String, String>()
                (qObj["headers"] as? kotlinx.serialization.json.JsonObject)?.forEach { (hk, hv) ->
                    val s = (hv as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.content
                    if (!s.isNullOrBlank()) hdrsMap[hk] = s
                }
                val finalHdrs = when {
                    hdrsMap.isNotEmpty() -> hdrsMap
                    url.contains("hakunaymatata", ignoreCase = true) -> {
                        if (url.contains("bcdnxw", ignoreCase = true) || url.contains("/bt/", ignoreCase = true)) {
                            mapOf(
                                "Referer" to "https://123moviesfree.club/",
                                "User-Agent" to com.nyyrox.aniverse.player.StreamSniffer.TARGET_UA
                            )
                        } else {
                            // Native bcdn.hakunaymatata.com rejects Referer (HTTP 429) and requires ExoPlayerLib UA
                            mapOf("User-Agent" to "ExoPlayerLib/2.19.1")
                        }
                    }
                    else -> defaultHdrs
                }
                val qLbl = CloudStreamLinkExtractor.formatQualityLabel(resNum)
                val spec = buildList {
                    if (codec.contains("h265", true) || codec.contains("hevc", true)) add("HEVC")
                    else if (codec.contains("av1", true)) add("AV1")
                    else if (codec.contains("h264", true) || codec.contains("avc", true)) add("x264")
                    if (url.contains("hakunaymatata", true)) add("CDN")
                }.joinToString(" ")
                links += ExtractedVideoLink(
                    source = "VidLink",
                    label = "VidLink · $qLbl",
                    url = url,
                    qualityLabel = qLbl,
                    resolutionNum = resNum,
                    format = if (isHls) "hls" else "mp4",
                    headers = finalHdrs,
                    isSeekable = true,
                    sizeBytes = szBytes,
                    sizeLabel = szBytes?.let { CloudStreamLinkExtractor.formatBytes(it) },
                    specTag = spec
                )
            }
        }
        val pl = prim(streamObj, "playlist")
        if (links.isEmpty() && pl.startsWith("http")) {
            links += ExtractedVideoLink(
                source = "VidLink",
                label = "VidLink · Auto HLS",
                url = pl,
                qualityLabel = "1080p",
                resolutionNum = 1080,
                format = "hls",
                headers = defaultHdrs,
                isSeekable = true,
                specTag = "HLS"
            )
        }

        val subs = mutableListOf<MovieSubtitle>()
        (streamObj["captions"] as? kotlinx.serialization.json.JsonArray)?.forEachIndexed { idx, el ->
            val cap = el as? kotlinx.serialization.json.JsonObject ?: return@forEachIndexed
            val sUrl = prim(cap, "url")
            val sLang = prim(cap, "language").ifBlank { "English" }
            if (sUrl.startsWith("http")) {
                val normLang = SubtitleRepository.normalizeLanguage(sLang)
                subs += MovieSubtitle(
                    id = "vl_${idx}_${sUrl.hashCode()}",
                    label = sLang,
                    language = normLang,
                    url = sUrl,
                    source = "VidLink"
                )
            }
        }
        return links to subs
    }

    private suspend fun resolveVidZeeDirect(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        subsOut: MutableList<MovieSubtitle>
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("vidzee", "https://player.vidzee.wtf")
        val secret = "7kP9xM2Qv8Lr4Nz1Ht6Yc3Bw5Jf0DsU"
        listOf(0, 1, 2, 4, 5).map { sr ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(4500L) {
                    val apiUrl = if (type == "movie") "$base/api/server?id=$tmdbId&sr=$sr" else "$base/api/server?id=$tmdbId&sr=$sr&ss=$season&ep=$episode"
                    val raw = CloudStreamLinkExtractor.httpGet(apiUrl, referer = "$base/", origin = base) ?: return@withTimeoutOrNull emptyList()
                    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@withTimeoutOrNull emptyList()
                    val hdrs = linkedMapOf("Referer" to "$base/", "Origin" to base)
                    obj.optJSONObject("headers")?.let { hObj ->
                        hObj.keys().forEach { k -> hdrs[k] = hObj.optString(k) }
                    }
                    obj.optJSONArray("tracks")?.let { tArr ->
                        for (i in 0 until tArr.length()) {
                            val sub = tArr.optJSONObject(i) ?: continue
                            val u = sub.optString("url")
                            val lang = sub.optString("lang", "English")
                            if (u.startsWith("http")) {
                                subsOut += MovieSubtitle("vz_${sr}_$i", lang, SubtitleRepository.normalizeLanguage(lang), u, source = "VidZee")
                            }
                        }
                    }
                    val out = mutableListOf<ExtractedVideoLink>()
                    val urls = obj.optJSONArray("url")
                    if (urls != null) {
                        for (i in 0 until urls.length()) {
                            val uObj = urls.optJSONObject(i) ?: continue
                            val enc = uObj.optString("link").trim()
                            val decrypted = CloudStreamLinkExtractor.decryptVidzeeUrl(enc, secret)?.takeIf { it.startsWith("http") } ?: continue
                            val name = uObj.optString("name", "Server $sr")
                            val lang = uObj.optString("lang", "").trim()
                            val res = CloudStreamLinkExtractor.parseResolutionOrNull("$name $decrypted") ?: 1080
                            out += ExtractedVideoLink(
                                source = "VidZee",
                                label = "VidZee · $name" + (lang.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""),
                                url = decrypted,
                                qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(res),
                                resolutionNum = res,
                                format = if (uObj.optString("type").contains("hls", true) || decrypted.contains(".m3u8", true)) "hls" else "mp4",
                                headers = hdrs,
                                isSeekable = true,
                                specTag = lang.ifBlank { "HLS" }
                            )
                        }
                    }
                    out
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    internal data class EncDecStageResult(
        val stage1Url: String = "",
        val serversUrl: String = "",
        val streamBaseUrl: String = "",
        val csrfToken: String = ""
    )

    internal fun parseEncDecStageJson(rawJson: String): EncDecStageResult? {
        val obj = runCatching { JSONObject(rawJson).optJSONObject("result") }.getOrNull() ?: return null
        val csrf = obj.optString("token").trim()
        val stage1 = obj.optString("stage1").trim()
        val servers = obj.optString("servers").trim()
        val stream = obj.optString("stream").trim()
        if (csrf.isBlank()) return null
        if (stage1.isBlank() && (servers.isBlank() || stream.isBlank())) return null
        return EncDecStageResult(
            stage1Url = stage1,
            serversUrl = servers,
            streamBaseUrl = stream,
            csrfToken = csrf
        )
    }

    private suspend fun resolveEncDecTwoStageEmbed(
        sourceName: String,
        base: String,
        encEndpoint: String,
        decEndpoint: String,
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        multiDecBase: String,
        defaultSpec: String,
        subPrefix: String,
        subsOut: MutableList<MovieSubtitle>
    ): List<ExtractedVideoLink> = coroutineScope {
        val pageUrl = if (type == "movie") "$base/movie/$tmdbId" else "$base/tv/$tmdbId/$season/$episode"
        val html = CloudStreamLinkExtractor.httpGet(pageUrl, referer = "$base/") ?: return@coroutineScope emptyList()
        val encTok = Regex("""\\"(?:en|token)\\":\\"(.*?)\\"""").find(html)?.groupValues?.get(1)
            ?: Regex(""""(?:en|token)":"(.*?)"""").find(html)?.groupValues?.get(1)
            ?: return@coroutineScope emptyList()

        val stage1Raw = CloudStreamLinkExtractor.httpGet(
            "$multiDecBase/$encEndpoint?text=${URLEncoder.encode(encTok, "UTF-8")}&stage=1"
        ) ?: CloudStreamLinkExtractor.httpGet(
            "$multiDecBase/$encEndpoint?text=${URLEncoder.encode(encTok, "UTF-8")}"
        ) ?: return@coroutineScope emptyList()

        val stage1Info = parseEncDecStageJson(stage1Raw) ?: return@coroutineScope emptyList()
        val stage2Info = if (stage1Info.serversUrl.startsWith("http") && stage1Info.streamBaseUrl.startsWith("http")) {
            stage1Info
        } else if (stage1Info.stage1Url.startsWith("http")) {
            val s1Hdrs = mapOf(
                "Referer" to "$base/",
                "Origin" to base,
                "X-Requested-With" to "XMLHttpRequest",
                "X-CSRF-Token" to stage1Info.csrfToken
            )
            val s1Text = CloudStreamLinkExtractor.httpPostJson(stage1Info.stage1Url, "", referer = "$base/", extraHeaders = s1Hdrs)
                ?: return@coroutineScope emptyList()
            val s2Raw = CloudStreamLinkExtractor.httpGet(
                "$multiDecBase/$encEndpoint?text=${URLEncoder.encode(s1Text, "UTF-8")}&stage=2"
            ) ?: return@coroutineScope emptyList()
            parseEncDecStageJson(s2Raw) ?: return@coroutineScope emptyList()
        } else {
            return@coroutineScope emptyList()
        }

        val serversUrl = stage2Info.serversUrl.takeIf { it.startsWith("http") } ?: return@coroutineScope emptyList()
        val streamBase = stage2Info.streamBaseUrl.takeIf { it.startsWith("http") }?.trimEnd('/') ?: return@coroutineScope emptyList()
        val hdrs = mapOf(
            "Referer" to "$base/",
            "Origin" to base,
            "X-Requested-With" to "XMLHttpRequest",
            "X-CSRF-Token" to stage2Info.csrfToken
        )
        val srvEnc = CloudStreamLinkExtractor.httpPostJson(serversUrl, "", referer = "$base/", extraHeaders = hdrs)
            ?: return@coroutineScope emptyList()
        val srvDecRaw = CloudStreamLinkExtractor.httpPostJson(
            "$multiDecBase/$decEndpoint",
            JSONObject().put("text", srvEnc).toString()
        ) ?: return@coroutineScope emptyList()
        val srvArr = runCatching { JSONObject(srvDecRaw).optJSONArray("result") }.getOrNull() ?: return@coroutineScope emptyList()
        (0 until minOf(srvArr.length(), 4)).map { i ->
            async {
                val sObj = srvArr.optJSONObject(i) ?: return@async emptyList()
                val hash = sObj.optString("data").takeIf { it.isNotBlank() } ?: return@async emptyList()
                val stEnc = CloudStreamLinkExtractor.httpPostJson("$streamBase/$hash", "", referer = "$base/", extraHeaders = hdrs)
                    ?: return@async emptyList()
                val stDecRaw = CloudStreamLinkExtractor.httpPostJson(
                    "$multiDecBase/$decEndpoint",
                    JSONObject().put("text", stEnc).toString()
                ) ?: return@async emptyList()
                val stObj = runCatching { JSONObject(stDecRaw).optJSONObject("result") }.getOrNull() ?: return@async emptyList()
                stObj.optJSONArray("tracks")?.let { tArr ->
                    for (t in 0 until tArr.length()) {
                        val tr = tArr.optJSONObject(t) ?: continue
                        val f = tr.optString("file")
                        val l = tr.optString("label", "English")
                        if (f.startsWith("http")) subsOut += MovieSubtitle("${subPrefix}_${i}_$t", l, SubtitleRepository.normalizeLanguage(l), f, source = sourceName)
                    }
                }
                val fileUrl = stObj.optString("url").takeIf { it.startsWith("http") } ?: return@async emptyList()
                val desc = sObj.optString("description")
                val res = if (stObj.optBoolean("is4kAvailable", false) || desc.contains("4k", true)) 2160 else 1080
                listOf(
                    ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName · ${sObj.optString("name", "Server")}",
                        url = fileUrl,
                        qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(res),
                        resolutionNum = res,
                        format = if (fileUrl.contains(".m3u8", true)) "hls" else "mp4",
                        headers = mapOf("Referer" to "$base/", "Origin" to base),
                        isSeekable = true,
                        specTag = desc.takeIf { it.isNotBlank() } ?: defaultSpec
                    )
                )
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    private suspend fun resolveVidFastDirect(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        multiDecBase: String,
        subsOut: MutableList<MovieSubtitle>
    ): List<ExtractedVideoLink> = resolveEncDecTwoStageEmbed(
        sourceName = "VidFast",
        base = CloudStreamLinkExtractor.getDynamicBaseUrl("vidfast", "https://vidfast.vc"),
        encEndpoint = "enc-vidfast",
        decEndpoint = "dec-vidfast",
        tmdbId = tmdbId,
        type = type,
        season = season,
        episode = episode,
        multiDecBase = multiDecBase,
        defaultSpec = "Fast",
        subPrefix = "vf",
        subsOut = subsOut
    )

    private suspend fun resolveVidCoreDirect(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        multiDecBase: String,
        subsOut: MutableList<MovieSubtitle>
    ): List<ExtractedVideoLink> = resolveEncDecTwoStageEmbed(
        sourceName = "VidCore",
        base = CloudStreamLinkExtractor.getDynamicBaseUrl("vidcore", "https://vidcore.io"),
        encEndpoint = "enc-vidcore",
        decEndpoint = "dec-vidcore",
        tmdbId = tmdbId,
        type = type,
        season = season,
        episode = episode,
        multiDecBase = multiDecBase,
        defaultSpec = "HLS",
        subPrefix = "vc",
        subsOut = subsOut
    )

    /**
     * Easiest pure-HTTP IMDb JSON cascade fallback (HDHub4u Pingora -> MoviesDrive Typesense ->
     * Bollyflix -> RogMovies). Used automatically when MovieBox misses or rejects a mismatch.
     */
    suspend fun resolveEasyFallback(
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        year: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) "tv" else "movie"
        val targetYearNum = parseTargetYearInt(year)
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: resolveImdbId(tmdbId, targetType)
            ?: if (!title.isNullOrBlank()) "" else return@withContext null

        val enableHdhub = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("hdhub4u")
        val enableMdrive = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("moviesdrive")
        val enableVidlink = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("vidlink")
        val enable4kHdHub = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("4khdhub")
        val enableBolly = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("bollyflix")
        val enableRog = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("rogmovies")
        val enableMods = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("moviesmod")
        val multiDecBase = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getMultiDecryptApiBase()

        val vidlinkSubs = mutableListOf<MovieSubtitle>()
        val tier1 = coroutineScope {
            listOf(
                async {
                    "vidlink" to if (enableVidlink && tmdbId > 0) runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(9000L) {
                            resolveVidLinkDirect(tmdbId, targetType, season, episode, multiDecBase, vidlinkSubs)
                        }.orEmpty()
                    }.getOrDefault(emptyList()) else emptyList()
                },
                async {
                    "hdhub4u" to if (enableHdhub) runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveHdHub4u(resolvedImdb, targetType, season, episode, title, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList()) else emptyList()
                },
                async {
                    "moviesdrive" to if (enableMdrive) runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveMoviesDrive(resolvedImdb, targetType, season, episode, title, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList()) else emptyList()
                }
            ).awaitAll()
        }
        for ((srvId, links) in tier1) {
            val res = buildResult(
                srvId, tmdbId, targetType, season, episode, title ?: "Playing", resolvedImdb, links,
                nativeSubtitles = if (srvId == "vidlink") vidlinkSubs.distinctBy { it.url } else emptyList()
            )
            if (res != null && res.success && res.streams.isNotEmpty()) return@withContext res
        }

        val tier2 = coroutineScope {
            listOf(
                async {
                    "4khdhub" to if (enable4kHdHub) runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolve4kHdHubLinks(null, cleanSearchTitle(title), targetType, season, episode, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList()) else emptyList()
                },
                async {
                    "bollyflix" to if (enableBolly) runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveBollyflix(resolvedImdb, targetType, season, episode, title, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList()) else emptyList()
                },
                async {
                    "rogmovies" to if (enableRog) runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveRogOrVega(resolvedImdb, targetType, season, episode, title, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList()) else emptyList()
                },
                async {
                    "moviesmod" to if (enableMods) runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveMoviesMod(resolvedImdb, targetType, season, episode, title, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList()) else emptyList()
                }
            ).awaitAll()
        }
        for ((srvId, links) in tier2) {
            val res = buildResult(srvId, tmdbId, targetType, season, episode, title ?: "Playing", resolvedImdb, links)
            if (res != null && res.success && res.streams.isNotEmpty()) return@withContext res
        }

        val enableVidfast = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("vidfast")
        val enableVidcore = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("vidcore")
        if (tmdbId > 0 && (enableVidfast || enableVidcore)) {
            val vfSubs = mutableListOf<MovieSubtitle>()
            val vcSubs = mutableListOf<MovieSubtitle>()
            val tier3 = coroutineScope {
                listOf(
                    async {
                        "vidfast" to if (enableVidfast) runCatching {
                            kotlinx.coroutines.withTimeoutOrNull(9000L) {
                                resolveVidFastDirect(tmdbId, targetType, season, episode, multiDecBase, vfSubs)
                            }.orEmpty()
                        }.getOrDefault(emptyList()) else emptyList()
                    },
                    async {
                        "vidcore" to if (enableVidcore) runCatching {
                            kotlinx.coroutines.withTimeoutOrNull(9000L) {
                                resolveVidCoreDirect(tmdbId, targetType, season, episode, multiDecBase, vcSubs)
                            }.orEmpty()
                        }.getOrDefault(emptyList()) else emptyList()
                    }
                ).awaitAll()
            }
            for ((srvId, links) in tier3) {
                val res = buildResult(
                    srvId, tmdbId, targetType, season, episode, title ?: "Playing", resolvedImdb, links,
                    nativeSubtitles = if (srvId == "vidfast") vfSubs.distinctBy { it.url } else vcSubs.distinctBy { it.url }
                )
                if (res != null && res.success && res.streams.isNotEmpty()) return@withContext res
            }
        }
        null
    }

    data class AnimeTmdbImdbTarget(
        val tmdbId: Int,
        val tmdbType: String,
        val season: Int,
        val episode: Int,
        val imdbId: String?
    )

    /**
     * Resolves an AniList anime episode to TMDB + exact IMDb ID using AniBridge first,
     * falling back to TmdbRepository search + external_ids.
     */
    suspend fun resolveAnimeTmdbImdb(
        anilistId: Int,
        episode: Int,
        title: String,
        year: Int? = null,
        format: String? = null
    ): AnimeTmdbImdbTarget? = withContext(Dispatchers.IO) {
        if (anilistId <= 0) return@withContext null
        val bridge = runCatching {
            com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolve(anilistId)
        }.getOrNull()
        val epMap = runCatching {
            com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolveAniListEpisode(anilistId, episode)
        }.getOrNull()

        var tmdbId = epMap?.tmdbId?.takeIf { it > 0 } ?: bridge?.tmdbId ?: 0
        var tmdbType = epMap?.tmdbType ?: bridge?.tmdbType
        var season = epMap?.tmdbSeason ?: bridge?.defaultSeason ?: 1
        var tmdbEpisode = epMap?.tmdbEpisode ?: episode

        if (tmdbId <= 0 || tmdbType.isNullOrBlank()) {
            val searched = runCatching {
                TmdbRepository.resolveTmdbId(anilistId, title, year, format)
            }.getOrNull()
            if (searched != null && searched.id > 0) {
                tmdbId = searched.id
                tmdbType = searched.type
                if (searched.type == "movie") {
                    season = 1
                    tmdbEpisode = 1
                }
            }
        }

        val resolvedType = if (tmdbType.equals("movie", ignoreCase = true) || format.equals("MOVIE", ignoreCase = true)) "movie" else "tv"
        val resolvedImdb = bridge?.imdbId?.takeIf { it.startsWith("tt") }
            ?: if (tmdbId > 0) resolveImdbId(tmdbId, resolvedType) else null
        if (tmdbId <= 0 && resolvedImdb == null) return@withContext null

        AnimeTmdbImdbTarget(
            tmdbId = tmdbId,
            tmdbType = resolvedType,
            season = season.coerceAtLeast(1),
            episode = tmdbEpisode.coerceAtLeast(1),
            imdbId = resolvedImdb
        )
    }

    private suspend fun resolveImdbId(tmdbId: Int, type: String): String? {
        if (tmdbId <= 0) return null
        return runCatching {
            val raw = TmdbRepository.executeTmdbGet("/$type/$tmdbId/external_ids")
                ?: return@runCatching null
            JSONObject(raw).optString("imdb_id").takeIf { it.startsWith("tt") }
        }.getOrNull()
    }

    private fun normalizeTitleForMatch(raw: String): String {
        return raw
            .replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ")
            .replace(Regex("""(?i)^\s*(?:watch\s*(?:&|and)?\s*)?(?:free\s+)?download\s*[:\-–]*\s*"""), "")
            .replace(Regex("""(?i)^\s*(?:watch\s+online\s*[:\-–]*\s*)"""), "")
            .lowercase()
            .replace("&", " and ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .replace(Regex("""^\s*download\s+"""), "")
            .trim()
    }

    private fun cleanSearchTitle(raw: String?): String {
        val t = raw?.trim().orEmpty()
        if (t.isBlank()) return ""
        return t
            .replace(Regex("""(?i)\s*\(\d{4}\)\s*$"""), "")
            .replace(Regex("""(?i)\s*(?:final\s+season|season\s+\d+|part\s+\d+|cour\s+\d+)\s*$"""), "")
            .replace(Regex("""\s*[-–:]\s*arise\s+from\s+the\s+shadow\s*-?$""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private val MATCH_STOP_WORDS = setOf(
        "the", "a", "an", "of", "and", "or", "in", "on", "at", "to", "for", "by", "with", "from"
    )

    private fun extractCandidateYearTokens(raw: String): Set<Int> {
        return Regex("""\b(19\d{2}|20\d{2})\b""")
            .findAll(raw)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it !in setOf(1080, 2160) }
            .toSet()
    }

    private fun extractCoreCandidateHeadline(candidateTitle: String): String =
        CloudStreamLinkExtractor.extractCoreTitleHeadline(candidateTitle)

    @JvmOverloads
    internal fun titlesLooselyMatch(
        candidateTitle: String,
        queryTitle: String?,
        targetYear: Int? = null,
        isTv: Boolean = false
    ): Boolean {
        val qNorm = normalizeTitleForMatch(queryTitle.orEmpty())
        if (qNorm.length < 2) return false
        if (targetYear != null && targetYear > 1900) {
            val candYears = extractCandidateYearTokens(candidateTitle)
            if (candYears.isNotEmpty()) {
                val valid = if (isTv) {
                    val maxAllowed = maxOf(
                        targetYear + 15,
                        java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + 1
                    )
                    // Multi-season series packs on streaming sites often show latest season year (e.g. 2016 show -> 2025 pack)
                    candYears.any { it in (targetYear - 2)..maxAllowed }
                } else {
                    candYears.any { kotlin.math.abs(it - targetYear) <= 2 }
                }
                if (!valid) return false
            }
        }
        val cNorm = normalizeTitleForMatch(candidateTitle)
        if (cNorm.isBlank()) return false
        val cHeadNorm = normalizeTitleForMatch(extractCoreCandidateHeadline(candidateTitle)).ifBlank { cNorm }

        val qAll = qNorm.split(" ").filter { it.length > 1 }
        val cHeadAll = cHeadNorm.split(" ").filter { it.length > 1 }
        val cCore = cHeadAll.filter { it !in MATCH_STOP_WORDS }.toSet().ifEmpty { cHeadAll.toSet() }

        // Prevent single-word queries (e.g. "Farzi") from falsely matching unrelated titles ("Ek Farzi Love Story")
        if (qAll.size == 1) {
            return cHeadNorm == qNorm ||
                (cCore.size == 1 && cCore.first() == qAll.first()) ||
                (cHeadAll.size <= 2 && cHeadAll.firstOrNull() == qAll.first())
        }

        if (cHeadNorm == qNorm ||
            (cHeadNorm.startsWith("$qNorm ") && cHeadAll.size <= qAll.size + 1) ||
            (qAll.size >= 3 && qNorm.startsWith("$cHeadNorm "))
        ) {
            return true
        }

        val qCore = qAll.filter { it !in MATCH_STOP_WORDS }.toSet().ifEmpty { qAll.toSet() }
        if (qCore.isEmpty() || cCore.isEmpty()) return cHeadNorm == qNorm

        val matchedCount = qCore.intersect(cCore).size
        val queryCoverage = matchedCount.toFloat() / qCore.size.toFloat()
        val candPurity = matchedCount.toFloat() / cCore.size.toFloat()

        return if (qCore.size <= 3) {
            // Every meaningful core word in the movie title (e.g. "heart" & "beast") MUST exist
            // and the candidate headline cannot be dominated by unrelated spinoff subtitles (e.g. "Tales From 85").
            val minPurity = if (qCore.size <= 2) 0.55f else 0.45f
            matchedCount == qCore.size && candPurity >= minPurity
        } else {
            queryCoverage >= 0.75f && candPurity >= 0.50f
        }
    }

    // ── 1. HDHub4u (Pingora Typesense JSON -> HubDrive / HubCloud / HDStream4u + 4KHDHub) ──

    private data class CandidateAnchorHint(
        val url: String,
        val resHint: Int? = null,
        val sizeHint: Pair<Long, String>? = null,
        val specHint: String = "",
        val isLowCam: Boolean = false
    )

    private fun buildAnchorHint(url: String, anchorText: String, contextText: String = ""): CandidateAnchorHint {
        val combined = "$anchorText $contextText".trim()
        val res = CloudStreamLinkExtractor.parseResolutionOrNull(combined)
        val sz = CloudStreamLinkExtractor.parseSizeInfo(combined)
        val spec = CloudStreamLinkExtractor.extractSpecTag(combined)
        val lowCam = Regex("""(?i)\b(?:hdts|hdcam|camrip|cam|telesync)\b""").containsMatchIn(combined)
        return CandidateAnchorHint(url, res, sz, spec, lowCam)
    }

    private fun selectBalancedCandidateHints(
        hints: List<CandidateAnchorHint>,
        maxTotal: Int = 16,
        perResCap: Int = 3
    ): List<CandidateAnchorHint> {
        if (hints.isEmpty()) return emptyList()
        val unique = hints.distinctBy { it.url }
        val nonCam = unique.filterNot { it.isLowCam }.ifEmpty { unique }
        val selected = mutableListOf<CandidateAnchorHint>()
        val byBucket = nonCam.groupBy { it.resHint ?: 1080 }
        val orderedBuckets = listOf(2160, 1440, 1080, 720, 480, 360) + byBucket.keys.filter { it !in setOf(2160, 1440, 1080, 720, 480, 360) }
        for (resKey in orderedBuckets) {
            byBucket[resKey]?.take(perResCap)?.forEach { h ->
                if (selected.size < maxTotal && h !in selected) selected += h
            }
        }
        nonCam.forEach { h ->
            if (selected.size < maxTotal && h !in selected) selected += h
        }
        return selected
    }

    private suspend fun resolve4kHdHubLinks(
        directUrl: String?,
        cleanTitle: String,
        type: String,
        season: Int,
        episode: Int,
        targetYear: Int?
    ): List<ExtractedVideoLink> = coroutineScope {
        val dynamicBase = CloudStreamLinkExtractor.getDynamicBaseUrl("4khdhub", "https://4khdhub.one")
        val mirrorBases = listOf(dynamicBase, "https://4khdhub.dad", "https://4khdhub.fans", "https://4khdhub.one").distinct()
        var activeBase = dynamicBase
        var postUrl = directUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
        if (postUrl.isNullOrBlank() && cleanTitle.length >= 2) {
            val enc = URLEncoder.encode(cleanTitle, "UTF-8")
            for (candidateBase in mirrorBases) {
                val searchHtml = kotlinx.coroutines.withTimeoutOrNull(10_500L) {
                    CloudStreamLinkExtractor.httpGet("$candidateBase/?s=$enc", referer = "$candidateBase/")
                } ?: continue
                val parsedDoc = Jsoup.parse(searchHtml, candidateBase)
                val cards = parsedDoc.select("div.card-grid > a[href], a.movie-card[href], article a[href]")
                val foundPost = cards.firstOrNull { el ->
                    val content = el.selectFirst("h3.movie-card-title, .movie-card-title, div.movie-card-content, .entry-title")
                        ?.text()
                        ?.ifBlank { el.attr("aria-label").removeSuffix(" details").trim() }
                        ?: el.attr("aria-label").removeSuffix(" details").ifBlank { el.text() }
                    titlesLooselyMatch(content, cleanTitle, targetYear, type == "tv")
                }?.attr("abs:href")
                if (!foundPost.isNullOrBlank()) {
                    activeBase = candidateBase
                    postUrl = foundPost
                    break
                }
            }
        }
        val targetPost = postUrl ?: return@coroutineScope emptyList()
        val html = kotlinx.coroutines.withTimeoutOrNull(10_500L) {
            CloudStreamLinkExtractor.httpGet(targetPost, referer = "$activeBase/")
        } ?: return@coroutineScope emptyList()
        val doc = Jsoup.parse(html, targetPost)
        val hints = mutableListOf<CandidateAnchorHint>()
        if (type == "movie") {
            doc.select("div.download-item").forEach { item ->
                val headerTxt = item.selectFirst(".download-header, .file-title")?.text().orEmpty()
                item.select("a[href]").forEach { a ->
                    val href = a.attr("abs:href")
                    if (isSupportedHost(href)) {
                        val h = buildAnchorHint(href, a.text(), headerTxt)
                        if (hints.none { it.url == h.url }) hints += h
                    }
                }
            }
            if (hints.isEmpty()) {
                doc.select("a[href]").forEach { a ->
                    val href = a.attr("abs:href")
                    if (isSupportedHost(href)) {
                        val h = buildAnchorHint(href, a.text(), a.parent()?.text().orEmpty())
                        if (hints.none { it.url == h.url }) hints += h
                    }
                }
            }
        } else {
            val sPad = season.toString().padStart(2, '0')
            val ePad = episode.toString().padStart(2, '0')
            val epItems = doc.select("div.episode-download-item")
                .filter { it.text().contains("S${sPad}E${ePad}", ignoreCase = true) ||
                    Regex("""(?i)S0*$season\s*E0*$episode\b""").containsMatchIn(it.text()) }
            epItems.forEach { item ->
                val headerTxt = item.selectFirst(".episode-file-title")?.text().orEmpty()
                item.select("div.episode-links > a[href], a[href]").forEach { a ->
                    val href = a.attr("abs:href")
                    if (isSupportedHost(href)) {
                        val h = buildAnchorHint(href, a.text(), headerTxt)
                        if (hints.none { it.url == h.url }) hints += h
                    }
                }
            }
        }
        val nonCam = selectBalancedCandidateHints(hints, maxTotal = 16, perResCap = 3)
        nonCam.map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(11000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "4KHDHub",
                        rawUrl = h.url,
                        referer = targetPost,
                        resolutionHint = h.resHint,
                        sizeHint = h.sizeHint,
                        specHint = h.specHint
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten()
    }

    // ── 1b. UHDMovies (4K/2K/1080p HDR10 DV + DD+ 5.1 / TrueHD Atmos -> thenaukriadda -> DriveSeed/DriveLeech) ──

    private suspend fun resolveUhdMovies(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val dynamicBase = CloudStreamLinkExtractor.getDynamicBaseUrl("uhdmovies", "https://uhdmovies.ceo")
        val mirrorBases = listOf(dynamicBase, "https://uhdmovies.ceo", "https://uhdmovies.fans", "https://uhdmovies.rip", "https://uhdmovies.wiki").distinct()
        var base = dynamicBase
        val cleanTitle = cleanSearchTitle(title)
        if (overridePostUrl.isNullOrBlank() && cleanTitle.length < 2) return@coroutineScope emptyList()

        val searchQueries = buildList {
            if (targetYear != null) add("$cleanTitle $targetYear")
            add(cleanTitle)
        }.distinct()

        val postUrls = linkedSetOf<String>()
        if (!overridePostUrl.isNullOrBlank()) {
            postUrls += overridePostUrl
        } else {
            for (candidateBase in mirrorBases) {
                for (q in searchQueries) {
                    val pathEnc = URLEncoder.encode(q, "UTF-8").replace("+", "%20")
                    val qEnc = URLEncoder.encode(q, "UTF-8")
                    val html = kotlinx.coroutines.withTimeoutOrNull(8500L) {
                        CloudStreamLinkExtractor.httpGet("$candidateBase/search/$pathEnc", referer = "$candidateBase/")
                            ?: CloudStreamLinkExtractor.httpGet("$candidateBase/?s=$qEnc", referer = "$candidateBase/")
                    } ?: continue
                    val normClean = normalizeTitleForMatch(cleanTitle)
                    Jsoup.parse(html, candidateBase)
                        .select("article")
                        .mapNotNull { art ->
                            val a = art.selectFirst("div.entry-image a[href], h2.entry-title a[href], h1.entry-title a[href], a[href]")
                                ?: return@mapNotNull null
                            val href = a.attr("abs:href").trim()
                            if (!href.startsWith("http") || href.contains("/category/")) return@mapNotNull null
                            val candText = listOf(
                                a.attr("title"),
                                art.selectFirst("h2, h1, .entry-title")?.text().orEmpty(),
                                a.text()
                            ).firstOrNull { it.isNotBlank() }.orEmpty()
                            if (!titlesLooselyMatch(candText, cleanTitle, targetYear, type == "tv")) return@mapNotNull null
                            val head = normalizeTitleForMatch(extractCoreCandidateHeadline(candText))
                            var score = 0
                            if (head == normClean) score += 40 else if (head.startsWith("$normClean ")) score += 12
                            if (candText.contains("2160p", true) || candText.contains("4k", true)) score += 4
                            if (candText.contains("1440p", true) || candText.contains("2k", true)) score += 3
                            href to score
                        }
                        .distinctBy { it.first }
                        .sortedByDescending { it.second }
                        .take(2)
                        .forEach { postUrls += it.first }
                    if (postUrls.isNotEmpty()) {
                        base = candidateBase
                        break
                    }
                }
                if (postUrls.isNotEmpty()) break
            }
        }
        if (postUrls.isEmpty()) return@coroutineScope emptyList()

        val hints = mutableListOf<CandidateAnchorHint>()
        val sRegex = Regex("""(?i)(?:S0?$season|Season\s*0?$season)\b""")
        val otherSeasonRegex = Regex("""(?i)\b(?:S|Season\s*)0*(\d+)\b""")
        val epRegex = Regex("""(?i)\b(?:Episode|Ep|E)\s*0*$episode\b""")

        for (postUrl in postUrls) {
            val html = kotlinx.coroutines.withTimeoutOrNull(9000L) {
                CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/")
            } ?: continue
            val doc = Jsoup.parse(html, postUrl)
            val entry = doc.selectFirst("div.entry-content") ?: doc.body()

            if (type == "movie") {
                val infoParas = entry.select("p, h3, h4, h5").filter { el ->
                    val t = el.text()
                    (targetYear != null && t.contains(targetYear.toString())) ||
                        Regex("""(?i)2160p|1440p|1080p|720p|480p|\b4k\b|\b2k\b""").containsMatchIn(t)
                }
                for (p in infoParas) {
                    val infoTxt = p.text()
                    val candidateAnchors = mutableListOf<Element>()
                    candidateAnchors += p.select("a[href]")
                    var sib = p.nextElementSibling()
                    var steps = 0
                    while (sib != null && steps < 2) {
                        val sibTxt = sib.text()
                        if (steps > 0 && Regex("""(?i)2160p|1440p|1080p|720p""").containsMatchIn(sibTxt) && sib.select("a[href]").isEmpty()) break
                        candidateAnchors += sib.select("a[href]")
                        if (sib.select("a[href]").isNotEmpty()) break
                        sib = sib.nextElementSibling()
                        steps++
                    }
                    candidateAnchors.forEach { a ->
                        val href = a.attr("abs:href")
                        val atxt = a.text()
                        if (href.startsWith("http") && !atxt.contains("Zip", true) &&
                            (atxt.contains("Download", true) || atxt.contains("Drive", true) || isSupportedHost(href))
                        ) {
                            val h = buildAnchorHint(href, atxt, infoTxt)
                            if (hints.none { it.url == h.url }) hints += h
                        }
                    }
                }
            } else {
                val seasonParas = entry.select("p, h2, h3, h4, h5").filter { el ->
                    val t = el.text()
                    val hasTargetSeason = sRegex.containsMatchIn(t)
                    val matchedSeasons = otherSeasonRegex.findAll(t).mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()
                    hasTargetSeason || (matchedSeasons.isEmpty() && Regex("""(?i)2160p|1440p|1080p|720p""").containsMatchIn(t))
                }
                for (p in seasonParas) {
                    val infoTxt = p.text()
                    var sib = p.nextElementSibling()
                    var steps = 0
                    while (sib != null && steps < 6) {
                        val epAnchors = sib.select("a[href]").filter { a ->
                            val aText = a.text()
                            val combined = "$aText ${a.attr("title")}"
                            !aText.contains("Zip", true) &&
                                !(a.attr("title").contains("Choose Episode", true) && !epRegex.containsMatchIn(aText)) &&
                                epRegex.containsMatchIn(combined)
                        }
                        if (epAnchors.isNotEmpty()) {
                            epAnchors.forEach { a ->
                                val href = a.attr("abs:href")
                                if (href.startsWith("http")) {
                                    val h = buildAnchorHint(href, a.text(), infoTxt)
                                    if (hints.none { it.url == h.url }) hints += h
                                }
                            }
                            break
                        }
                        if (steps > 0 && Regex("""(?i)\b(?:S0*\d+|Season\s*0*\d+)\b""").containsMatchIn(sib.text())) break
                        sib = sib.nextElementSibling()
                        steps++
                    }
                }
            }
            if (hints.isNotEmpty()) break
        }

        val curated = selectBalancedCandidateHints(hints, maxTotal = 15, perResCap = 3)
        curated.map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(18000L) {
                    val raw = h.url
                    val l = raw.lowercase()
                    val unmasked = when {
                        l.contains("driveseed.") || l.contains("driveleech.") || l.contains("hubcloud.") || l.contains("vcloud.") || l.contains("gdflix.") -> raw
                        else -> CloudStreamLinkExtractor.bypassUhdRedirect(raw, base)
                            ?: CloudStreamLinkExtractor.decodeRedirectLinks(raw).takeIf { it.startsWith("http") }
                    } ?: return@withTimeoutOrNull emptyList()
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "UHDMovies",
                        rawUrl = unmasked,
                        referer = raw,
                        resolutionHint = h.resHint,
                        sizeHint = h.sizeHint,
                        specHint = h.specHint
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    // ── 1c. StreamPlay Multi-API (MoveNerds HLS Multi-Audio + VadaPav 4K HDR/Remux MKV) ──

    private suspend fun resolveStreamPlay(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val cleanTitle = cleanSearchTitle(title)
        val moveNerdsJob = async {
            kotlinx.coroutines.withTimeoutOrNull(10000L) {
                fetchMoveNerdsStreams(tmdbId, type, season, episode, cleanTitle, targetYear)
            }.orEmpty()
        }
        val vidRockJob = async {
            kotlinx.coroutines.withTimeoutOrNull(3000L) {
                fetchVidRockDirectStreams(tmdbId, type, season, episode)
            }.orEmpty()
        }
        val vadapavJob = async {
            if (cleanTitle.length >= 2) {
                kotlinx.coroutines.withTimeoutOrNull(9500L) {
                    fetchVadaPavStreams(cleanTitle, type, season, episode, targetYear)
                }.orEmpty()
            } else {
                emptyList()
            }
        }
        (vadapavJob.await() + vidRockJob.await() + moveNerdsJob.await()).distinctBy { it.url }
    }

    private suspend fun resolveViaLovableEdge(
        serverId: String,
        displaySource: String,
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        imdbId: String = "",
        title: String? = null
    ): List<ExtractedVideoLink> {
        if (tmdbId <= 0) return emptyList()
        return runCatching {
            val qs = buildString {
                append("server=").append(URLEncoder.encode(serverId, "UTF-8"))
                append("&tmdbId=").append(tmdbId)
                append("&type=").append(URLEncoder.encode(if (type == "tv") "tv" else "movie", "UTF-8"))
                append("&s=").append(season.coerceAtLeast(1))
                append("&e=").append(episode.coerceAtLeast(1))
                if (imdbId.startsWith("tt", ignoreCase = true)) append("&imdbId=").append(URLEncoder.encode(imdbId, "UTF-8"))
                if (!title.isNullOrBlank()) append("&title=").append(URLEncoder.encode(title, "UTF-8"))
            }
            val body = CloudStreamLinkExtractor.httpGet(
                url = "https://webpage-launchpad.lovable.app/api/public/movie-resolve?$qs",
                referer = "https://zenkai.cfd/",
                origin = "https://zenkai.cfd",
                extraHeaders = mapOf("Accept" to "application/json")
            ).orEmpty()
            if (body.isBlank()) return@runCatching emptyList()
            val obj = JSONObject(body)
            if (!obj.optBoolean("ok", false)) return@runCatching emptyList()
            val arr = obj.optJSONArray("streams") ?: return@runCatching emptyList()
            val proxyHdrs = mapOf("Referer" to "https://zenkai.cfd/", "Origin" to "https://zenkai.cfd")
            buildList {
                for (i in 0 until arr.length()) {
                    val st = arr.optJSONObject(i) ?: continue
                    val proxyU = st.optString("proxyUrl").trim()
                    val rawU = st.optString("url").trim()
                    val chosen = if (proxyU.startsWith("http")) proxyU else rawU
                    if (!chosen.startsWith("http")) continue
                    val label = st.optString("label").ifBlank { "$displaySource · Edge ${i + 1}" }
                    val qual = st.optString("quality").ifBlank { "1080p" }
                    val fmt = st.optString("format").ifBlank { if (rawU.contains(".m3u8", true)) "hls" else "mp4" }
                    val resNum = CloudStreamLinkExtractor.parseResolutionOrNull("$qual $label") ?: 1080
                    add(
                        ExtractedVideoLink(
                            source = displaySource,
                            label = label,
                            url = chosen,
                            qualityLabel = "$qual · ${fmt.uppercase()}",
                            resolutionNum = resNum,
                            format = fmt,
                            headers = proxyHdrs,
                            isSeekable = true,
                            specTag = fmt.uppercase()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchVidRockDirectStreams(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int
    ): List<ExtractedVideoLink> {
        if (tmdbId <= 0) return emptyList()
        val edgeHits = resolveViaLovableEdge("vidrock", "VidRock", tmdbId, type, season, episode)
        if (edgeHits.isNotEmpty()) return edgeHits
        val bases = listOf("https://vidrock.net", CloudStreamLinkExtractor.getDynamicBaseUrl("vidrock", "https://vidrock.net")).distinct()
        val path = if (type == "movie") "movie/$tmdbId" else "tv/${tmdbId}_${season}_${episode}"
        val out = mutableListOf<ExtractedVideoLink>()
        for (base in bases) {
            val raw = CloudStreamLinkExtractor.httpGet(
                url = "$base/api/$path",
                referer = "$base/",
                origin = base,
                extraHeaders = mapOf("Accept" to "application/json")
            )?.takeIf { it.trimStart().startsWith("{") } ?: continue
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: continue
            obj.keys().forEach { srvKey ->
                val srvObj = obj.optJSONObject(srvKey) ?: return@forEach
                val encUrl = srvObj.optString("url").trim()
                if (encUrl.isBlank() || encUrl == "error" || encUrl == "null") return@forEach
                val dec = CloudStreamLinkExtractor.decryptVidrockUrl(encUrl)?.takeIf { it.startsWith("http") } ?: return@forEach
                val res = CloudStreamLinkExtractor.parseResolutionOrNull("$srvKey $dec") ?: 1080
                val resLabel = CloudStreamLinkExtractor.formatQualityLabel(res)
                out += ExtractedVideoLink(
                    source = "VidRock",
                    label = "VidRock · $srvKey",
                    url = dec,
                    qualityLabel = "$srvKey · $resLabel",
                    resolutionNum = res,
                    format = if (dec.contains(".m3u8", true)) "hls" else "mp4",
                    headers = mapOf("Origin" to base, "Referer" to "$base/"),
                    isSeekable = true,
                    specTag = "HLS"
                )
            }
            if (out.isNotEmpty()) break
        }
        return out
    }

    private suspend fun resolveFmFtp(
        tmdbId: Int,
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String?,
        targetYear: Int?
    ): List<ExtractedVideoLink> {
        val clean = cleanSearchTitle(title)
        if (clean.isBlank() && tmdbId <= 0) return emptyList()
        val edgeHits = resolveViaLovableEdge("fmftp", "FM FTP", tmdbId, type, season, episode, imdbId, title)
        if (edgeHits.isNotEmpty()) return edgeHits
        val base = "https://fmftp.net"
        val hdrs = mapOf("Accept" to "application/json")
        if (type == "movie") {
            val q = java.net.URLEncoder.encode(clean.ifBlank { imdbId }, "UTF-8")
            val raw = (if (tmdbId > 0) {
                CloudStreamLinkExtractor.httpGet("$base/api/movies?tmdb_id=$tmdbId", referer = "$base/", extraHeaders = hdrs)
                    ?.takeIf { runCatching { JSONObject(it).optJSONArray("data")?.length() ?: 0 }.getOrDefault(0) > 0 }
            } else null)
                ?: CloudStreamLinkExtractor.httpGet("$base/api/movies?q=$q", referer = "$base/", extraHeaders = hdrs)
                ?: return emptyList()
            val arr = runCatching { JSONObject(raw).optJSONArray("data") }.getOrNull() ?: return emptyList()
            val out = mutableListOf<ExtractedVideoLink>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val itemTmdb = item.optString("tmdb_id").toIntOrNull()
                val itemImdb = item.optString("imdb_id")
                val itemTitle = item.optString("title")
                val itemYear = item.optInt("year", 0)
                val matches = (tmdbId > 0 && itemTmdb == tmdbId) ||
                    (imdbId.startsWith("tt") && itemImdb.equals(imdbId, true)) ||
                    (itemTitle.equals(clean, true) && (targetYear == null || itemYear == 0 || kotlin.math.abs(itemYear - targetYear) <= 1))
                if (!matches) continue
                val fmId = item.optInt("id", 0)
                if (fmId <= 0) continue
                val fp = item.optString("file_path")
                val fmt = if (fp.endsWith(".mkv", true)) "mkv" else "mp4"
                val res = CloudStreamLinkExtractor.parseResolutionOrNull(fp) ?: 1080
                out += ExtractedVideoLink(
                    source = "FM FTP",
                    label = "FM FTP · ${fmt.uppercase()}",
                    url = "$base/api/download/movie/$fmId",
                    qualityLabel = "${CloudStreamLinkExtractor.formatQualityLabel(res)} · ${fmt.uppercase()}",
                    resolutionNum = res,
                    format = fmt,
                    headers = mapOf("Referer" to "$base/"),
                    isSeekable = true,
                    specTag = "DIRECT"
                )
            }
            return out
        } else {
            val q = java.net.URLEncoder.encode(clean.ifBlank { imdbId }, "UTF-8")
            val raw = (if (tmdbId > 0) {
                CloudStreamLinkExtractor.httpGet("$base/api/tv-shows?tmdb_id=$tmdbId", referer = "$base/", extraHeaders = hdrs)
                    ?.takeIf { runCatching { JSONObject(it).optJSONArray("data")?.length() ?: 0 }.getOrDefault(0) > 0 }
            } else null)
                ?: CloudStreamLinkExtractor.httpGet("$base/api/tv-shows?q=$q", referer = "$base/", extraHeaders = hdrs)
                ?: return emptyList()
            val arr = runCatching { JSONObject(raw).optJSONArray("data") }.getOrNull() ?: return emptyList()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val itemTmdb = item.optString("tmdb_id").toIntOrNull()
                if (tmdbId > 0 && itemTmdb != tmdbId) continue
                val showId = item.optInt("id", 0)
                if (showId <= 0) continue
                val seasonsRaw = CloudStreamLinkExtractor.httpGet("$base/api/tv-shows/$showId/seasons", referer = "$base/", extraHeaders = hdrs)
                    ?: continue
                val sArr = runCatching { org.json.JSONArray(seasonsRaw) }.getOrNull() ?: continue
                for (j in 0 until sArr.length()) {
                    val sObj = sArr.optJSONObject(j) ?: continue
                    if (sObj.optInt("season_number") == season && sObj.optInt("episode_count") == 1 && episode == 1) {
                        val epId = sObj.optInt("latest_episode", 0)
                        if (epId > 0) {
                            return listOf(
                                ExtractedVideoLink(
                                    source = "FM FTP",
                                    label = "FM FTP · Direct",
                                    url = "$base/api/download/episode/$epId",
                                    qualityLabel = "1080p · Direct",
                                    resolutionNum = 1080,
                                    format = "mkv",
                                    headers = mapOf("Referer" to "$base/"),
                                    isSeekable = true,
                                    specTag = "DIRECT"
                                )
                            )
                        }
                    }
                }
            }
            return emptyList()
        }
    }

    private suspend fun resolveVaPlayer(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int
    ): List<ExtractedVideoLink> {
        if (imdbId.isBlank()) return emptyList()
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("vaplayer", "https://streamdata.vaplayer.ru")
        val ref = "https://nextgencloudfabric.com/"
        val url = if (type == "movie") {
            "$base/api.php?imdb=$imdbId&type=movie"
        } else {
            "$base/api.php?imdb=$imdbId&type=tv&season=$season&episode=$episode"
        }
        val raw = CloudStreamLinkExtractor.httpGet(url, referer = ref) ?: return emptyList()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        val out = mutableListOf<ExtractedVideoLink>()
        val castUrls = data.optJSONArray("cast_urls")
        val legacyUrls = data.optJSONArray("stream_urls")
        val candidateArrays = listOfNotNull(castUrls, legacyUrls)
        for (urls in candidateArrays) {
            for (i in 0 until urls.length()) {
                val item = urls.opt(i)
                val (rawUrl, rawQuality, itemRef) = when (item) {
                    is JSONObject -> Triple(
                        item.optString("url").ifBlank { item.optString("file") }.ifBlank { item.optString("src") }.trim(),
                        item.optString("quality").ifBlank { item.optString("label") }.ifBlank { item.optString("name") },
                        item.optString("referer").takeIf { it.isNotBlank() } ?: ref
                    )
                    else -> Triple(urls.optString(i).trim(), "", ref)
                }
                if (!rawUrl.startsWith("http")) continue
                val res = CloudStreamLinkExtractor.parseResolutionOrNull("$rawQuality $rawUrl") ?: 1080
                out += ExtractedVideoLink(
                    source = "VaPlayer",
                    label = if (rawQuality.isNotBlank()) "VaPlayer · $rawQuality" else "VaPlayer · ${CloudStreamLinkExtractor.formatQualityLabel(res)}",
                    url = rawUrl,
                    qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(res),
                    resolutionNum = res,
                    format = if (rawUrl.contains(".m3u8", true)) "hls" else "mp4",
                    headers = mapOf("Referer" to itemRef),
                    isSeekable = true,
                    specTag = if (rawUrl.contains(".m3u8", true)) "HLS" else "MP4"
                )
            }
        }
        return out.distinctBy { it.url }
    }

    private suspend fun resolveShowbox(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int
    ): List<ExtractedVideoLink> {
        val token = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getShowboxToken()
        if (token.isBlank() || !imdbId.startsWith("tt")) return emptyList()
        // Uses user-supplied FebBox ui cookie token when configured in Profile -> Plugins
        val showboxBase = CloudStreamLinkExtractor.getDynamicBaseUrl("showbox", "https://showbox.media")
        val html = CloudStreamLinkExtractor.httpGet(
            url = "$showboxBase/search?keyword=${URLEncoder.encode(imdbId, "UTF-8")}",
            referer = "$showboxBase/",
            extraHeaders = mapOf("Cookie" to "ui=$token")
        ) ?: return emptyList()
        val mediaLink = Jsoup.parse(html, showboxBase).selectFirst("h2.film-name a[href]")?.attr("abs:href")
            ?: return emptyList()
        val mediaId = mediaLink.substringAfterLast("/").substringAfterLast("-").takeIf { it.all(Char::isDigit) }
            ?: return emptyList()
        val sbType = if (type == "movie") 1 else 2
        val shareRaw = CloudStreamLinkExtractor.httpGet(
            url = "$showboxBase/index/share_link?id=$mediaId&type=$sbType",
            referer = "$showboxBase/",
            extraHeaders = mapOf("Cookie" to "ui=$token")
        ) ?: return emptyList()
        val shareUrl = runCatching { JSONObject(shareRaw).optJSONObject("data")?.optString("link") }.getOrNull().orEmpty()
        val shareKey = shareUrl.substringAfterLast("/").trim().takeIf { it.isNotBlank() } ?: return emptyList()
        val febboxBase = "https://www.febbox.com"
        val hdrs = mapOf("Cookie" to "ui=$token", "Referer" to "$febboxBase/")
        val rootRaw = CloudStreamLinkExtractor.httpGet("$febboxBase/file/file_share_list?share_key=$shareKey&pwd=", extraHeaders = hdrs) ?: return emptyList()
        val rootList = runCatching { JSONObject(rootRaw).optJSONObject("data")?.optJSONArray("file_list") }.getOrNull() ?: return emptyList()
        var targetFid: Long? = null
        if (type == "movie") {
            for (i in 0 until rootList.length()) {
                val f = rootList.optJSONObject(i) ?: continue
                if (!f.optBoolean("is_dir", false)) { targetFid = f.optLong("fid"); break }
            }
        } else {
            val sPad = season.toString().padStart(2, '0')
            val ePad = episode.toString().padStart(2, '0')
            var seasonFid: Long? = null
            for (i in 0 until rootList.length()) {
                val f = rootList.optJSONObject(i) ?: continue
                if (!f.optBoolean("is_dir", false)) continue
                val fn = f.optString("file_name").lowercase()
                if (fn.contains("season $season") || fn.contains("s$sPad") || seasonFid == null) {
                    seasonFid = f.optLong("fid")
                    if (fn.contains("season $season") || fn.contains("s$sPad")) break
                }
            }
            if (seasonFid != null) {
                val epRaw = CloudStreamLinkExtractor.httpGet("$febboxBase/file/file_share_list?share_key=$shareKey&pwd=&parent_id=$seasonFid", extraHeaders = hdrs)
                val epArr = epRaw?.let { runCatching { JSONObject(it).optJSONObject("data")?.optJSONArray("file_list") }.getOrNull() }
                if (epArr != null) {
                    for (i in 0 until epArr.length()) {
                        val f = epArr.optJSONObject(i) ?: continue
                        if (f.optBoolean("is_dir", false)) continue
                        val fn = f.optString("file_name").lowercase()
                        if (fn.contains("e$ePad") || fn.contains("ep$ePad") || fn.contains("episode $episode") || targetFid == null) {
                            targetFid = f.optLong("fid")
                            if (fn.contains("e$ePad") || fn.contains("ep$ePad") || fn.contains("episode $episode")) break
                        }
                    }
                }
            }
        }
        val fid = targetFid ?: return emptyList()
        val qualRaw = CloudStreamLinkExtractor.httpGet(
            url = "$febboxBase/console/video_quality_list?fid=$fid",
            extraHeaders = hdrs
        ) ?: return emptyList()
        val qualHtml = runCatching { JSONObject(qualRaw).optString("html") }.getOrNull()?.takeIf { it.isNotBlank() } ?: qualRaw
        val out = mutableListOf<ExtractedVideoLink>()
        val videoHdrs = mapOf("Referer" to febboxBase, "Cookie" to "ui=$token")
        Jsoup.parse(qualHtml).select("div.file_quality[data-url]").forEach { el ->
            val u = el.attr("data-url").trim()
            val qStr = el.attr("data-quality").trim()
            if (u.startsWith("http")) {
                val res = if (qStr.equals("ORG", true)) 2160 else CloudStreamLinkExtractor.parseResolutionOrNull(qStr) ?: 1080
                out += ExtractedVideoLink(
                    source = "ShowBox",
                    label = "ShowBox · ${if (qStr.equals("ORG", true)) "ORG 4K" else qStr}",
                    url = u,
                    qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(res),
                    resolutionNum = res,
                    format = if (u.contains(".m3u8", true)) "hls" else "mp4",
                    headers = videoHdrs,
                    isSeekable = true,
                    specTag = if (qStr.equals("ORG", true)) "ORG HDR" else qStr
                )
            }
        }
        return out
    }

    private suspend fun resolveMoviesMod(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("moviesmod", "https://moviesmod.free")
        val cleanTitle = cleanSearchTitle(title)
        val ruleOv = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getPluginRule("moviesmod")
        val searchQueries = buildList {
            if (imdbId.startsWith("tt")) add(if (type == "tv") "$imdbId $season" else imdbId)
            if (cleanTitle.length >= 2) add(cleanTitle)
        }.distinct()
        val artSelector = ruleOv?.articleSelector?.takeIf { it.isNotBlank() }
            ?: "#content_box article > a[href], article h2 a[href], article a[href]"

        var matchedPostUrl: String? = overridePostUrl?.takeIf { it.startsWith("http") }
        if (matchedPostUrl == null) {
            for (q in searchQueries) {
                val enc = URLEncoder.encode(q, "UTF-8").replace("+", "%20")
                val html = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                    CloudStreamLinkExtractor.httpGet("$base/search/$enc", referer = "$base/")
                        ?: CloudStreamLinkExtractor.httpGet("$base/?s=${URLEncoder.encode(q, "UTF-8")}", referer = "$base/")
                } ?: continue
                val candidates = Jsoup.parse(html, base).select(artSelector)
                    .mapNotNull { el ->
                        val href = el.attr("abs:href").trim()
                        val t = (el.attr("title") + " " + el.text() + " " + el.closest("article")?.text().orEmpty()).trim()
                        if (!href.startsWith("http") || href.contains("/category/")) return@mapNotNull null
                        if (q == cleanTitle && !titlesLooselyMatch(t, cleanTitle, targetYear, type == "tv")) return@mapNotNull null
                        href to t
                    }
                val titlePreferred = candidates.firstOrNull { cleanTitle.length < 2 || titlesLooselyMatch(it.second, cleanTitle, targetYear, type == "tv") }
                matchedPostUrl = titlePreferred?.first ?: candidates.firstOrNull()?.first
                if (!matchedPostUrl.isNullOrBlank()) break
            }
        }
        val postUrl = matchedPostUrl ?: return@coroutineScope emptyList()
        val postHtml = kotlinx.coroutines.withTimeoutOrNull(8500L) {
            CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/")
        } ?: return@coroutineScope emptyList()
        val doc = Jsoup.parse(postHtml, postUrl)
        val pageTitle = doc.selectFirst("h1")?.text().orEmpty() + " " + doc.title()
        if (overridePostUrl.isNullOrBlank() && cleanTitle.length >= 2 && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) {
            return@coroutineScope emptyList()
        }
        val hTag = if (type == "movie") "h4, h5" else "h3, h4, h5"
        val entries = doc.select("div.thecontent")
            .ifEmpty { doc.select("article") }
            .select(hTag)
            .filter { el ->
                val t = el.text()
                val matchesRes = Regex("""(?i)(480p|720p|1080p|2160p|4k)""").containsMatchIn(t)
                val matchesSeason = type == "movie" || Regex("""(?i)(?:S0*$season|Season\s*0*$season)\b""").containsMatchIn(t)
                matchesRes && matchesSeason && !t.contains("MoviesMod", true)
            }
            .take(6)

        val hosts = mutableListOf<CandidateAnchorHint>()
        val skippedZipHints = mutableListOf<CandidateAnchorHint>()
        for (el in entries) {
            val allAnchors = el.nextElementSibling()?.select("a[href]").orEmpty()
            val streamAnchor = allAnchors.firstOrNull { a ->
                val txt = a.text()
                !txt.contains("Batch", true) && !txt.contains("Zip", true) &&
                    (type == "movie" || txt.contains("Episode", true) || txt.contains("Ep", true) || a.attr("href").contains("modpro", true))
            }
            val zipAnchor = if (streamAnchor == null && type == "tv") {
                allAnchors.firstOrNull { a ->
                    val txt = a.text()
                    txt.contains("Batch", true) || txt.contains("Zip", true)
                }
            } else null
            val rawAnchor = streamAnchor ?: zipAnchor ?: continue
            val isZipAnchor = streamAnchor == null
            val rawHref = rawAnchor.attr("abs:href").orEmpty()
            val link = if (rawHref.contains("=")) {
                rawHref.substringAfter("=").let { v -> if (v.startsWith("http")) v else rawHref }
            } else rawHref
            if (!link.startsWith("http")) continue
            if (isZipAnchor) {
                skippedZipHints += buildAnchorHint(link, rawAnchor.text(), el.text())
                continue
            }
            val subHtml = kotlinx.coroutines.withTimeoutOrNull(7000L) { CloudStreamLinkExtractor.httpGet(link, referer = postUrl) } ?: continue
            val subDoc = Jsoup.parse(subHtml, link)
            val targetSel = if (type == "movie") "p a.maxbutton[href], a.maxbutton[href]" else "h3 a[href], h4 a[href], a.maxbutton[href]"
            val epPat = Regex("""(?i)\b(?:Episode|Ep)\s*0*$episode\b""")
            subDoc.select(targetSel)
                .filter { anchor ->
                    type == "movie" || epPat.containsMatchIn(anchor.text() + " " + anchor.parent()?.text().orEmpty())
                }
                .take(4)
                .forEach { anchor ->
                    val hUrl = anchor.attr("abs:href")
                    if (hUrl.startsWith("http")) hosts += buildAnchorHint(hUrl, anchor.text(), el.text())
                }
        }
        val primary = hosts.distinctBy { it.url }.take(10).map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    val unmasked = CloudStreamLinkExtractor.bypassUhdRedirect(h.url, postUrl) ?: h.url
                    CloudStreamLinkExtractor.extractAny("MoviesMod", unmasked, h.url, resolutionHint = h.resHint, sizeHint = h.sizeHint, specHint = h.specHint)
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
        if (primary.isNotEmpty() || skippedZipHints.isEmpty()) return@coroutineScope primary
        skippedZipHints.distinctBy { it.url }.take(3).map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    val unmasked = CloudStreamLinkExtractor.bypassUhdRedirect(h.url, postUrl) ?: h.url
                    CloudStreamLinkExtractor.extractAny("MoviesMod", unmasked, h.url, resolutionHint = h.resHint, sizeHint = h.sizeHint, specHint = h.specHint, includeDownloadOnlyArchives = true)
                        .map { it.copy(isDownloadOnly = true) }
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    internal suspend fun fetchMoveNerdsStreams(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        expectedTitle: String? = null,
        expectedYear: Int? = null
    ): List<ExtractedVideoLink> {
        if (tmdbId <= 0) return emptyList()
        val apiUrl = if (type == "movie") {
            "https://api.movenerds.space/api/stream?tmdbId=$tmdbId&type=movie"
        } else {
            "https://api.movenerds.space/api/stream?tmdbId=$tmdbId&type=tv&season=$season&episode=$episode"
        }
        val raw = CloudStreamLinkExtractor.httpGet(
            url = apiUrl,
            referer = "https://movenerds.space/",
            origin = "https://movenerds.space",
            extraHeaders = mapOf("Accept" to "application/json")
        ) ?: return emptyList()
        return parseMoveNerdsResponseJson(
            rawJson = raw,
            expectedTitle = expectedTitle,
            expectedYear = expectedYear,
            isTv = type == "tv"
        )
    }

    internal fun parseMoveNerdsResponseJson(
        rawJson: String,
        expectedTitle: String? = null,
        expectedYear: Int? = null,
        isTv: Boolean = false
    ): List<ExtractedVideoLink> {
        val root = runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(rawJson) as? kotlinx.serialization.json.JsonObject
        }.getOrNull() ?: return emptyList()
        val respTitle = (root["title"] as? kotlinx.serialization.json.JsonPrimitive)
            ?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.content?.trim().orEmpty()
        val respYear = (root["year"] as? kotlinx.serialization.json.JsonPrimitive)
            ?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.content?.trim()?.toIntOrNull()
        if (!expectedTitle.isNullOrBlank() && expectedTitle.length >= 2 && respTitle.isNotBlank()) {
            val combined = if (respYear != null) "$respTitle ($respYear)" else respTitle
            if (!titlesLooselyMatch(combined, expectedTitle, expectedYear, isTv)) {
                return emptyList()
            }
        }
        val out = mutableListOf<ExtractedVideoLink>()
        for (arrayKey in listOf("primarySources", "sources", "streams", "fallbackSources")) {
            val arr = (root[arrayKey] as? kotlinx.serialization.json.JsonArray) ?: continue
            for (el in arr) {
                val obj = (el as? kotlinx.serialization.json.JsonObject) ?: continue
                fun str(k: String): String =
                    (obj[k] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.content.orEmpty().trim()
                val streamUrl = str("url").ifBlank { str("file") }.ifBlank { str("src") }
                if (!streamUrl.startsWith("http")) continue
                val name = str("name")
                val qualityText = str("quality").ifBlank { name }
                val lang = str("language")
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                val is4k = str("is4K").equals("true", ignoreCase = true)
                val res = when {
                    is4k -> 2160
                    else -> CloudStreamLinkExtractor.parseResolutionOrNull("$qualityText $name") ?: 1080
                }
                val qLabel = CloudStreamLinkExtractor.formatQualityLabel(res)
                val langBadge = lang.takeIf { it.isNotBlank() }
                val serverShort = name.substringBefore("•").trim().ifBlank { "MoveNerds" }
                val spec = listOfNotNull(
                    CloudStreamLinkExtractor.extractSpecTag("$name $qualityText").takeIf { it.isNotBlank() },
                    langBadge
                ).joinToString(" · ")
                out += ExtractedVideoLink(
                    source = "StreamPlay",
                    label = "StreamPlay · $serverShort ($qLabel${langBadge?.let { " $it" } ?: ""})",
                    url = streamUrl,
                    qualityLabel = qLabel,
                    resolutionNum = res,
                    format = if (streamUrl.contains(".m3u8", true) || str("type").contains("hls", true)) "hls" else "mp4",
                    headers = mapOf(
                        "Referer" to "https://api.movenerds.space/",
                        "Origin" to "https://api.movenerds.space"
                    ),
                    isSeekable = true,
                    specTag = spec
                )
            }
        }
        // Keep a diverse prioritized subset (up to 10) so probing finishes quickly
        return out
            .distinctBy { it.url }
            .sortedBy { link ->
                val sp = link.specTag.lowercase()
                when {
                    sp.contains("english") -> 0
                    sp.contains("hindi") -> 1
                    else -> 2
                }
            }
            .take(10)
    }

    private suspend fun fetchVadaPavStreams(
        cleanTitle: String,
        type: String,
        season: Int,
        episode: Int,
        targetYear: Int?
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = "https://a.111477.xyz"
        fun encSegment(seg: String): String =
            URLEncoder.encode(seg, "UTF-8").replace("+", "%20").replace("%2F", "/")

        val safeTitle = cleanTitle.replace(":", "").replace(Regex("\\s+"), " ").trim()
        val folderNames = linkedSetOf<String>().apply {
            if (targetYear != null) {
                add("$cleanTitle ($targetYear)")
                add("$safeTitle ($targetYear)")
            }
            add(cleanTitle)
            add(safeTitle)
        }

        val dirPrefix = if (type == "movie") "/movies/" else "/tvs/"
        val links = mutableListOf<ExtractedVideoLink>()
        for (folder in folderNames) {
            val dirUrl = "$base$dirPrefix${encSegment(folder)}/"
            val html = CloudStreamLinkExtractor.httpGet(dirUrl, referer = "$base$dirPrefix") ?: continue
            val doc = Jsoup.parse(html, dirUrl)
            if (type == "movie") {
                doc.select("a[href]").forEach { a ->
                    val abs = a.attr("abs:href")
                    val l = abs.lowercase()
                    if ((l.endsWith(".mkv") || l.endsWith(".mp4")) && !l.contains("sample") && !l.contains("trailer")) {
                        val decodedName = runCatching { java.net.URLDecoder.decode(abs.substringAfterLast("/"), "UTF-8") }
                            .getOrDefault(a.text())
                        val res = CloudStreamLinkExtractor.parseResolutionOrNull(decodedName) ?: 1080
                        val spec = CloudStreamLinkExtractor.extractSpecTag(decodedName)
                        links += ExtractedVideoLink(
                            source = "VadaPav",
                            label = "VadaPav · ${CloudStreamLinkExtractor.formatQualityLabel(res)} Direct",
                            url = abs,
                            qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(res),
                            resolutionNum = res,
                            format = if (l.endsWith(".mkv")) "mkv" else "mp4",
                            isSeekable = true,
                            specTag = spec.ifBlank { "Direct" }
                        )
                    }
                }
            } else {
                val sPad = season.toString().padStart(2, '0')
                val ePad = episode.toString().padStart(2, '0')
                val epPattern = Regex("""(?i)(?:S0*$season[\s._-]*E0*$episode\b|\b0*${season}x0*$episode\b)""")
                val seasonFolders = doc.select("a[href]")
                    .mapNotNull { a ->
                        val abs = a.attr("abs:href")
                        val dec = runCatching { java.net.URLDecoder.decode(a.text().ifBlank { abs }, "UTF-8") }.getOrDefault("")
                        if (abs.endsWith("/") && abs != dirUrl && !abs.endsWith("../") &&
                            Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""").containsMatchIn(dec)
                        ) abs else null
                    }
                    .distinct()
                    .take(2)
                for (sUrl in seasonFolders.ifEmpty { listOf(dirUrl) }) {
                    val sHtml = if (sUrl == dirUrl) html else CloudStreamLinkExtractor.httpGet(sUrl, referer = dirUrl) ?: continue
                    Jsoup.parse(sHtml, sUrl).select("a[href]").forEach { a ->
                        val abs = a.attr("abs:href")
                        val l = abs.lowercase()
                        val decodedName = runCatching { java.net.URLDecoder.decode(abs.substringAfterLast("/"), "UTF-8") }
                            .getOrDefault(a.text())
                        if ((l.endsWith(".mkv") || l.endsWith(".mp4")) && !l.contains("sample") &&
                            (epPattern.containsMatchIn(decodedName) || decodedName.contains("S${sPad}E${ePad}", true))
                        ) {
                            val res = CloudStreamLinkExtractor.parseResolutionOrNull(decodedName) ?: 1080
                            val spec = CloudStreamLinkExtractor.extractSpecTag(decodedName)
                            links += ExtractedVideoLink(
                                source = "VadaPav",
                                label = "VadaPav · ${CloudStreamLinkExtractor.formatQualityLabel(res)} Direct",
                                url = abs,
                                qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(res),
                                resolutionNum = res,
                                format = if (l.endsWith(".mkv")) "mkv" else "mp4",
                                isSeekable = true,
                                specTag = spec.ifBlank { "Direct" }
                            )
                        }
                    }
                }
            }
            if (links.isNotEmpty()) break
        }
        val balanced = mutableListOf<ExtractedVideoLink>()
        val byRes = links.groupBy { it.resolutionNum }
        for (resKey in listOf(2160, 1440, 1080, 720, 480, 360)) {
            byRes[resKey]?.take(3)?.forEach { item ->
                if (balanced.size < 14 && item !in balanced) balanced += item
            }
        }
        links.sortedByDescending { it.resolutionNum }.forEach { item ->
            if (balanced.size < 14 && item !in balanced) balanced += item
        }
        balanced
    }

    internal fun selectBestPingoraPermalinks(
        jsonStr: String,
        imdbId: String,
        cleanTitle: String,
        targetYear: Int?,
        isTv: Boolean,
        season: Int,
        baseUrl: String,
        requireTitleMatch: Boolean
    ): List<String> {
        val root = runCatching { Json.parseToJsonElement(jsonStr) as? JsonObject }.getOrNull() ?: return emptyList()
        val hits = root["hits"] as? JsonArray ?: return emptyList()
        val targetSeasonRegex = Regex("""(?i)(?:Season\s*0*|S0*|-season-0*)$season\b""")
        val cleanTitleToken = cleanTitle.takeIf { it.length >= 3 }
        val base = baseUrl.trimEnd('/')

        val titleMatchedSeason = mutableListOf<Pair<Int, String>>()
        val titleMatchedOther = mutableListOf<Pair<Int, String>>()
        val imdbOnlySeason = mutableListOf<Pair<Int, String>>()
        val imdbOnlyOther = mutableListOf<Pair<Int, String>>()

        for (item in hits) {
            val docObj = (item as? JsonObject)?.get("document") as? JsonObject ?: continue
            val postTitle = (docObj["post_title"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content.orEmpty()
            val hitImdb = (docObj["imdb_id"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim().orEmpty()
            val matchesTitle = cleanTitle.length < 2 || titlesLooselyMatch(postTitle, cleanTitle, targetYear, isTv)

            val matchesImdb = imdbId.isNotBlank() && hitImdb.equals(imdbId, ignoreCase = true)
            if (imdbId.isNotBlank() && hitImdb.isNotBlank() && !matchesImdb) continue
            if (requireTitleMatch && !matchesTitle) continue
            if (!requireTitleMatch && cleanTitle.length >= 2 && !matchesTitle) continue

            val looksLikeSeriesPack = Regex("""(?i)\b(?:Season\s*\d+|ALL\s*Episodes|Complete\s*Series)\b""").containsMatchIn(postTitle)
            if (!isTv && looksLikeSeriesPack && !cleanTitle.contains("season", true)) continue
            val rawPerm = (docObj["permalink"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content.orEmpty()
            if (rawPerm.isBlank()) continue
            val path = runCatching { URI(rawPerm).rawPath.trimStart('/') }.getOrDefault(rawPerm.trimStart('/'))
            val rewritten = "$base/$path"
            val titleScore = (if (matchesTitle) 40 else 0) +
                if (cleanTitleToken != null && postTitle.contains(cleanTitleToken, ignoreCase = true)) 10 else 0
            val isTargetSeason = isTv && (targetSeasonRegex.containsMatchIn(postTitle) || targetSeasonRegex.containsMatchIn(rawPerm))
            when {
                matchesTitle && isTargetSeason -> if (titleMatchedSeason.none { it.second == rewritten }) titleMatchedSeason += titleScore to rewritten
                matchesTitle -> if (titleMatchedOther.none { it.second == rewritten }) titleMatchedOther += titleScore to rewritten
                isTargetSeason -> if (imdbOnlySeason.none { it.second == rewritten }) imdbOnlySeason += titleScore to rewritten
                else -> if (imdbOnlyOther.none { it.second == rewritten }) imdbOnlyOther += titleScore to rewritten
            }
        }
        val preferred = when {
            isTv && titleMatchedSeason.isNotEmpty() -> titleMatchedSeason
            titleMatchedSeason.isNotEmpty() || titleMatchedOther.isNotEmpty() -> titleMatchedSeason + titleMatchedOther
            isTv && imdbOnlySeason.isNotEmpty() -> imdbOnlySeason
            else -> imdbOnlySeason + imdbOnlyOther
        }
        return preferred.sortedByDescending { it.first }.map { it.second }
    }

    private suspend fun resolveHdHub4u(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("hdhub4u", "https://new17.hdhub4u.cl")
        val targetSeasonRegex = Regex("""(?i)(?:Season\s*0*|S0*|-season-0*)$season\b""")
        val cleanTitle = cleanSearchTitle(title)

        suspend fun searchPingora(query: String, requireTitleMatch: Boolean): List<String> {
            val queryBy = if (requireTitleMatch) "post_title" else "post_title%2Ccategory%2Cstars%2Cdirector%2Cimdb_id"
            val searchUrl =
                "https://search.pingora.fyi/collections/post/documents/search?q=${
                    URLEncoder.encode(query, "UTF-8")
                }&query_by=$queryBy&query_by_weights=4%2C2%2C2%2C2%2C4&sort_by=sort_by_date%3Adesc&limit=30&highlight_fields=none&use_cache=true&page=1"
            val jsonStr = CloudStreamLinkExtractor.httpGet(
                url = searchUrl,
                referer = "$base/",
                origin = base,
                extraHeaders = mapOf("Accept" to "application/json")
            ) ?: return emptyList()
            return selectBestPingoraPermalinks(
                jsonStr = jsonStr,
                imdbId = imdbId,
                cleanTitle = cleanTitle,
                targetYear = targetYear,
                isTv = type == "tv",
                season = season,
                baseUrl = base,
                requireTitleMatch = requireTitleMatch
            )
        }

        val epRegex = Regex("""(?i)\b(?:EPiSODE|EP|E)[-_\s.:]*0*$episode\b""")
        val anyEpRegex = Regex("""(?i)\b(?:EPiSODE|EP|E)[-_\s.:]*\d+\b""")
        var linked4kUrl: String? = null
        val customArticleSel = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getPluginRule("hdhub4u")?.articleSelector
            ?.takeIf { it.isNotBlank() } ?: "h1.page-title, h2.kno-ecr-pt"

        suspend fun collectCandidateLinks(permalinks: List<String>, requireTitleCheck: Boolean): List<CandidateAnchorHint> {
            val candidates = mutableListOf<CandidateAnchorHint>()
            for (postUrl in permalinks.take(4)) {
                val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst(customArticleSel)?.text().orEmpty() + " " + doc.title()
                if (overridePostUrl.isNullOrBlank() && requireTitleCheck && cleanTitle.length >= 2 && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) continue

                if (linked4kUrl == null) {
                    linked4kUrl = doc.selectFirst("a[href*='4khdhub.one/'], a[href*='4khdhub.']")
                        ?.attr("abs:href")
                        ?.takeIf { !it.trimEnd('/').equals("https://4khdhub.one", true) && !it.endsWith(".one/") }
                }

                if (type == "movie") {
                    doc.select(
                        "main.page-body a[href], .kp-header a[href], .kp-hc a[href], " +
                            "section.left-wrapper a[href], div.mod a[data-wpel-link=external][href], " +
                            ".entry-content a[href]"
                    ).forEach { a ->
                        val href = a.attr("abs:href")
                        if (isSupportedHost(href) && candidates.none { it.url == href }) {
                            val ctx = listOfNotNull(
                                a.parent()?.text(),
                                a.parent()?.previousElementSibling()?.text()
                            ).joinToString(" ")
                            candidates += buildAnchorHint(href, a.text(), ctx)
                        }
                    }
                } else {
                    val otherSeasonRegex = Regex("""(?i)(?:Season\s*0*|S0*)(?!$season\b)\d+\b""")
                    if (overridePostUrl.isNullOrBlank() && !targetSeasonRegex.containsMatchIn(pageTitle)) {
                        if (season > 1 || otherSeasonRegex.containsMatchIn(pageTitle)) continue
                    }

                    val nodes = doc.select("h2, h3, h4, h5, p, li").filter { epRegex.containsMatchIn(it.text()) }
                    for (node in nodes.take(8)) {
                        val baseCtx = node.text()
                        node.select("a[href]").forEach { a ->
                            val href = a.attr("abs:href")
                            if (isSupportedHost(href) && candidates.none { it.url == href }) {
                                candidates += buildAnchorHint(href, a.text(), baseCtx)
                            }
                        }
                        var sib = node.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 8) {
                            val txt = sib.text()
                            if (sib.tagName() == "hr" || (anyEpRegex.containsMatchIn(txt) && !epRegex.containsMatchIn(txt))) break
                            sib.select("a[href]").forEach { a ->
                                val href = a.attr("abs:href")
                                if (isSupportedHost(href) && candidates.none { it.url == href }) {
                                    candidates += buildAnchorHint(href, a.text(), "$baseCtx $txt")
                                }
                            }
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                    if (candidates.isEmpty()) {
                        doc.select("a[href]").forEach { a ->
                            val href = a.attr("abs:href")
                            val linkCtx = (a.text() + " " + a.parent()?.text().orEmpty()).trim()
                            if (isSupportedHost(href) && (epRegex.containsMatchIn(linkCtx) || !anyEpRegex.containsMatchIn(linkCtx)) && candidates.none { it.url == href }) {
                                candidates += buildAnchorHint(href, a.text(), linkCtx)
                            }
                        }
                    }
                }
                if (candidates.size >= 16) break
            }
            return candidates
        }

        val manualOverride = overridePostUrl?.takeIf { it.startsWith("http") }
        var candidateHints = if (manualOverride != null) {
            collectCandidateLinks(listOf(manualOverride), requireTitleCheck = false)
        } else {
            val imdbPermalinks = searchPingora(imdbId, requireTitleMatch = false)
            if (imdbPermalinks.isNotEmpty()) {
                collectCandidateLinks(imdbPermalinks, requireTitleCheck = false)
            } else {
                emptyList()
            }
        }

        if (manualOverride == null && candidateHints.isEmpty() && cleanTitle.length >= 2) {
            val titlePermalinks = searchPingora(cleanTitle, requireTitleMatch = true)
            if (titlePermalinks.isNotEmpty()) {
                candidateHints = collectCandidateLinks(titlePermalinks, requireTitleCheck = true)
            }
            if (candidateHints.isEmpty() && type == "tv") {
                val seasonPermalinks = searchPingora("$cleanTitle Season $season", requireTitleMatch = true)
                if (seasonPermalinks.isNotEmpty()) {
                    candidateHints = collectCandidateLinks(seasonPermalinks, requireTitleCheck = true)
                }
            }
        }

        // Balance resolution buckets (4K, 1080p, 720p, 480p, HLS) so lower qualities are NEVER crowded out
        val cleanPool = candidateHints.distinctBy { it.url }.let { all ->
            val nonCam = all.filterNot { it.isLowCam }
            if (nonCam.isNotEmpty()) nonCam else all
        }
        val selected = mutableListOf<CandidateAnchorHint>()
        val byBucket = cleanPool.groupBy { it.resHint ?: 1080 }
        // First take up to 2 links per distinct resolution bucket
        for (resKey in listOf(480, 720, 1080, 2160, 1440, 360)) {
            byBucket[resKey]?.take(2)?.forEach { h -> if (h !in selected) selected += h }
        }
        // Fill remaining slots up to 10 prioritized by fast host order
        cleanPool.sortedBy { h ->
            val l = h.url.lowercase()
            when {
                l.contains("hubcdn.") -> 0
                l.contains("hubdrive.") || l.contains("hubcloud.") -> 1
                l.contains("greenmotors") || l.contains("hblinks.") || l.contains("gadgetweb") -> 2
                l.contains("hdstream4u.") || l.contains("vidhide") || l.contains("hubstream.") -> 3
                else -> 4
            }
        }.forEach { h ->
            if (selected.size < 10 && h !in selected) selected += h
        }

        val hdhubDeferred = selected.map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(10000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "HDHub4u",
                        rawUrl = h.url,
                        referer = base,
                        resolutionHint = h.resHint,
                        sizeHint = h.sizeHint,
                        specHint = h.specHint
                    )
                }.orEmpty()
            }
        }

        val fourKDeferred = async {
            if (linked4kUrl != null || selected.size < 2) {
                runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(11500L) {
                        resolve4kHdHubLinks(linked4kUrl, cleanTitle, type, season, episode, targetYear)
                    }.orEmpty()
                }.getOrDefault(emptyList())
            } else emptyList()
        }

        (hdhubDeferred.awaitAll().flatten() + fourKDeferred.await()).distinctBy { it.url }
    }

    // ── 2. MoviesDrive (Typesense JSON -> mdrive -> HubCloud / GDFlix) ─────────

    private suspend fun resolveMoviesDrive(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("moviesdrive", "https://new5.moviesdrive.cyou")
        val cleanTitle = cleanSearchTitle(title)
        val titleClean = title?.trim().orEmpty()

        suspend fun searchMoviesDrive(query: String, requireTitleMatch: Boolean): List<String> {
            val searchRaw = CloudStreamLinkExtractor.httpGet(
                "$base/search.php?q=${URLEncoder.encode(query, "UTF-8")}&per_page=20",
                referer = "$base/"
            ) ?: return emptyList()
            val hits = runCatching { JSONObject(searchRaw).optJSONArray("hits") }.getOrNull()
                ?: return emptyList()
            val normClean = normalizeTitleForMatch(cleanTitle)
            val scoredPosts = mutableListOf<Pair<Int, String>>()
            for (i in 0 until hits.length()) {
                val docObj = hits.optJSONObject(i)?.optJSONObject("document") ?: continue
                val docImdb = docObj.optString("imdb_id").trim()
                val postTitle = docObj.optString("post_title")
                val imdbMatched = imdbId.isNotBlank() && docImdb.equals(imdbId, ignoreCase = true)
                if (!requireTitleMatch) {
                    if (imdbId.isNotBlank() && docImdb.isNotBlank() && !imdbMatched) continue
                    if (!imdbMatched && cleanTitle.isNotBlank() && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
                } else {
                    if (imdbId.isNotBlank() && docImdb.isNotBlank() && !imdbMatched) continue
                    if (!imdbMatched && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
                }
                val perm = docObj.optString("permalink")
                if (perm.isBlank()) continue
                val full = if (perm.startsWith("http")) perm else "$base/${perm.trimStart('/')}"
                var score = 0
                val matchesTitle = cleanTitle.length < 2 || titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")
                val pNorm = normalizeTitleForMatch(postTitle)
                if (matchesTitle) score += 40
                if (normClean.isNotBlank() && (pNorm == normClean || pNorm.startsWith("$normClean "))) score += 25
                if (titleClean.isNotBlank() && postTitle.contains(titleClean, ignoreCase = true)) score += 10
                if (cleanTitle.isNotBlank() && postTitle.contains(cleanTitle, ignoreCase = true)) score += 8
                if (type == "tv" && Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""").containsMatchIn(postTitle)) score += 6
                if (scoredPosts.none { it.second == full }) scoredPosts += score to full
            }
            return scoredPosts.sortedByDescending { it.first }.map { it.second }
        }

        val anchorHints = mutableMapOf<String, CandidateAnchorHint>()
        val skippedZipUrls = mutableListOf<String>()

        suspend fun collectMdriveHosts(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val mdriveHostLinks = mutableListOf<String>()
            for (postUrl in posts.take(3)) {
                val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst("h1, h2")?.text().orEmpty() + " " + doc.title()
                if (overridePostUrl.isNullOrBlank() && requireTitleCheck && cleanTitle.length >= 2 && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) continue

                if (type == "movie") {
                    val pageHints = doc.select("h5 > a[href]").mapNotNull { a ->
                        val href = a.attr("abs:href").takeIf { it.startsWith("http") } ?: return@mapNotNull null
                        val heading = a.parent()?.previousElementSibling()?.text().orEmpty()
                        buildAnchorHint(href, a.text(), heading)
                    }.distinctBy { it.url }
                    val filteredPages = selectBalancedCandidateHints(pageHints, maxTotal = 14, perResCap = 3)
                    val latestHc = CloudStreamLinkExtractor.getDynamicBaseUrl("hubcloud", "https://hubcloud.mov")
                    val resolvedPages = filteredPages.map { ph ->
                        async {
                            val normUrl = if (ph.url.contains("hubcloud.ist", ignoreCase = true)) {
                                ph.url.replaceFirst(Regex("""(?i)https?://[^/]+"""), latestHc)
                            } else ph.url
                            if (isSupportedHost(normUrl) && !normUrl.contains("mdrive.", true) && !normUrl.contains("moviesdrive", true) && !normUrl.contains("graph.", true)) {
                                anchorHints[normUrl] = ph.copy(url = normUrl)
                                listOf(normUrl)
                            } else {
                                extractMdriveHostLinks(normUrl, postUrl).onEach { hLink ->
                                    anchorHints[hLink] = ph.copy(url = hLink)
                                }
                            }
                        }
                    }.awaitAll().flatten()
                    resolvedPages.forEach { if (it !in mdriveHostLinks) mdriveHostLinks += it }
                } else {
                    val sPad = season.toString().padStart(2, '0')
                    val ePad = episode.toString().padStart(2, '0')
                    val sRegex = Regex("""(?i)(?:Season\s*0*$season|S$sPad)\b""")
                    val otherSeasonRegex = Regex("""(?i)\b(?:Season\s*0*(\d+)|S0*(\d+))\b""")
                    val eRegex = Regex("""(?i)\b(?:Ep|Episode)?\s*(?:0*$episode|$ePad)\b|\bEP?0*$episode\b""")
                    val directEpRegex = Regex("""(?i)\b(?:Ep|Episode)\s*[-–:.]*\s*(?:0*$episode|$ePad)\b""")
                    val anyEpRegex = Regex("""(?i)\bEp(?:isode)?\s*[-–:.]*\s*(\d+)\b""")

                    // 1) Direct per-episode rows right inside the main MoviesDrive post (e.g. "Ep1– 720p -> graph.moviesdrives-com.workers.dev/...")
                    val directEpAnchors = mutableListOf<Pair<String, CandidateAnchorHint>>()
                    var activeSectionText = pageTitle
                    var inWrongSeason = false
                    for (el in doc.select("h2, h3, h4, h5, p")) {
                        val t = el.text().trim()
                        if (t.isBlank()) continue
                        val seasonsInHeading = otherSeasonRegex.findAll(t).mapNotNull { mr ->
                            (mr.groupValues[1].ifBlank { mr.groupValues[2] }).toIntOrNull()
                        }.toSet()
                        if (seasonsInHeading.isNotEmpty()) {
                            if (season in seasonsInHeading || sRegex.containsMatchIn(t)) {
                                inWrongSeason = false
                                activeSectionText = t
                            } else if (el.tagName().matches(Regex("h[2-5]"))) {
                                inWrongSeason = true
                            }
                        } else if (el.tagName().matches(Regex("h[2-4]")) && Regex("""(?i)480p|720p|1080p|2160p|4k""").containsMatchIn(t)) {
                            activeSectionText = t
                        }
                        if (!inWrongSeason && directEpRegex.containsMatchIn(t)) {
                            val epNums = anyEpRegex.findAll(t).mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()
                            if (epNums.isEmpty() || episode in epNums) {
                                el.select("a[href]").forEach { a ->
                                    val href = a.attr("abs:href").trim()
                                    val aTxt = a.text()
                                    val combined = "$t $aTxt"
                                    val isZip = isMoviesDriveZipOnlyLabel(aTxt, combined, href)
                                    if (href.startsWith("http")) {
                                        if (isZip) {
                                            anchorHints[href] = buildAnchorHint(href, aTxt, activeSectionText)
                                            if (href !in skippedZipUrls) skippedZipUrls += href
                                        } else if (directEpAnchors.none { it.first == href }) {
                                            directEpAnchors += href to buildAnchorHint(href, aTxt, activeSectionText)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (directEpAnchors.isNotEmpty()) {
                        val latestHc = CloudStreamLinkExtractor.getDynamicBaseUrl("hubcloud", "https://hubcloud.mov")
                        val directResolved = directEpAnchors.take(6).map { (rawEpUrl, hint) ->
                            async {
                                val normUrl = if (rawEpUrl.contains("hubcloud.ist", ignoreCase = true)) {
                                    rawEpUrl.replaceFirst(Regex("""(?i)https?://[^/]+"""), latestHc)
                                } else rawEpUrl
                                if (isSupportedHost(normUrl) && !normUrl.contains("mdrive.", true) && !normUrl.contains("moviesdrive", true) && !normUrl.contains("graph.", true)) {
                                    anchorHints[normUrl] = hint.copy(url = normUrl)
                                    listOf(normUrl)
                                } else {
                                    extractMdriveHostLinks(normUrl, postUrl).onEach { hLink ->
                                        anchorHints[hLink] = hint.copy(url = hLink)
                                    }
                                }
                            }
                        }.awaitAll().flatten()
                        directResolved.forEach { if (it !in mdriveHostLinks) mdriveHostLinks += it }
                    }

                    // 2) Season-page links -> Episode breakdown page (collect full-season Zip packs as download-only fallback)
                    val allSeasonAnchors = doc.select("h5").filter { sRegex.containsMatchIn(it.text()) }
                        .mapNotNull { entry ->
                            var anchor = entry.nextElementSibling()?.selectFirst("a[href]")
                            if (anchor == null) anchor = entry.selectFirst("a[href]")
                            val href = anchor?.attr("abs:href")?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                            val aText = anchor?.text().orEmpty()
                            val isZipOnly = isMoviesDriveZipOnlyLabel(aText, "$aText ${entry.text()}", href)
                            val entryHint = buildAnchorHint(href, aText, entry.text())
                            Triple(isZipOnly, href, entryHint)
                        }
                    allSeasonAnchors.filter { it.first }.take(4).forEach { (_, zipHref, entryHint) ->
                        anchorHints[zipHref] = entryHint
                        if (zipHref !in skippedZipUrls) skippedZipUrls += zipHref
                    }
                    val candidates = allSeasonAnchors
                        .filterNot { it.first }
                        .take(5)

                    val resolved = candidates.map { (_, rawSeasonUrl, entryHint) ->
                        async {
                            var seasonPageUrl = rawSeasonUrl
                            if (seasonPageUrl.contains("hubcloud.ist", ignoreCase = true)) {
                                val latestHc = CloudStreamLinkExtractor.getDynamicBaseUrl("hubcloud", "https://hubcloud.mov")
                                seasonPageUrl = seasonPageUrl.replaceFirst(Regex("""(?i)https?://[^/]+"""), latestHc)
                            }
                            if (isSupportedHost(seasonPageUrl) && !seasonPageUrl.contains("mdrive.", true) && !seasonPageUrl.contains("moviesdrive", true) && !seasonPageUrl.contains("graph.", true)) {
                                return@async emptyList<String>()
                            }
                            val sHtml = CloudStreamLinkExtractor.httpGet(seasonPageUrl, referer = postUrl) ?: return@async emptyList()
                            val sDoc = Jsoup.parse(sHtml, seasonPageUrl)
                            val epHeaders = sDoc.select("h5, h4, span").filter { eRegex.containsMatchIn(it.text()) }
                            val found = mutableListOf<String>()
                            for (epHeader in epHeaders) {
                                val epSz = CloudStreamLinkExtractor.parseSizeInfo(epHeader.text()) ?: entryHint.sizeHint
                                val epRes = CloudStreamLinkExtractor.parseResolutionOrNull(epHeader.text()) ?: entryHint.resHint
                                val epSpec = CloudStreamLinkExtractor.extractSpecTag(epHeader.text()).ifBlank { entryHint.specHint }
                                var sib = epHeader.nextElementSibling()
                                var count = 0
                                while (sib != null && count < 6) {
                                    val sibText = sib.text()
                                    if (anyEpRegex.containsMatchIn(sibText) || Regex("""(?i)\bSeason\s*\d+\b""").containsMatchIn(sibText)) {
                                        break
                                    }
                                    sib.select("a[href]")
                                        .map { it.attr("abs:href") }
                                        .filter { isSupportedHost(it) }
                                        .forEach { linkUrl ->
                                            anchorHints[linkUrl] = CandidateAnchorHint(linkUrl, epRes, epSz, epSpec)
                                            if (linkUrl !in found) found += linkUrl
                                        }
                                    sib = sib.nextElementSibling()
                                    count++
                                }
                            }
                            found
                        }
                    }.awaitAll().flatten()
                    resolved.forEach { if (it !in mdriveHostLinks) mdriveHostLinks += it }
                }
                if (mdriveHostLinks.size >= 12) break
            }
            return mdriveHostLinks
        }

        val manualOverride = overridePostUrl?.takeIf { it.startsWith("http") }
        var mdriveHostLinks = if (manualOverride != null) {
            collectMdriveHosts(listOf(manualOverride), requireTitleCheck = false)
        } else {
            val matchedPosts = searchMoviesDrive(imdbId, requireTitleMatch = false)
            if (matchedPosts.isNotEmpty()) {
                collectMdriveHosts(matchedPosts, requireTitleCheck = false)
            } else {
                emptyList()
            }
        }
        if (manualOverride == null && mdriveHostLinks.isEmpty() && cleanTitle.length >= 2) {
            val titlePosts = searchMoviesDrive(cleanTitle, requireTitleMatch = true)
            if (titlePosts.isNotEmpty()) {
                mdriveHostLinks = collectMdriveHosts(titlePosts, requireTitleCheck = true)
            }
        }

        val primaryExtracted = mdriveHostLinks.distinct().take(16).map { link ->
            async {
                val hint = anchorHints[link]
                kotlinx.coroutines.withTimeoutOrNull(12000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "MoviesDrive",
                        rawUrl = link,
                        referer = base,
                        resolutionHint = hint?.resHint,
                        sizeHint = hint?.sizeHint,
                        specHint = hint?.specHint.orEmpty()
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten()
        if (primaryExtracted.isNotEmpty() || skippedZipUrls.isEmpty()) return@coroutineScope primaryExtracted

        // Fallback when only full-season ZIP packs exist: resolve & mark as download-only archives
        skippedZipUrls.distinct().take(4).map { rawZipPage ->
            async {
                val hint = anchorHints[rawZipPage]
                kotlinx.coroutines.withTimeoutOrNull(12000L) {
                    val hostTargets = if (isSupportedHost(rawZipPage) && !rawZipPage.contains("mdrive.", true) && !rawZipPage.contains("moviesdrive", true)) {
                        listOf(rawZipPage)
                    } else {
                        extractMdriveHostLinks(rawZipPage, base)
                    }
                    hostTargets.take(3).flatMap { target ->
                        CloudStreamLinkExtractor.extractAny(
                            sourceName = "MoviesDrive",
                            rawUrl = target,
                            referer = rawZipPage,
                            resolutionHint = hint?.resHint,
                            sizeHint = hint?.sizeHint,
                            specHint = hint?.specHint.orEmpty(),
                            includeDownloadOnlyArchives = true
                        ).map { it.copy(isDownloadOnly = true) }
                    }
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    internal fun isMoviesDriveZipOnlyLabel(anchorText: String, fullEntryText: String, href: String): Boolean {
        val rawAnchor = anchorText.lowercase()
        val combined = fullEntryText.lowercase()
        val lowerHref = href.lowercase()
        return rawAnchor.contains("zip") ||
            rawAnchor.contains(".zip") ||
            lowerHref.substringBefore("?").endsWith(".zip") ||
            lowerHref.contains("all-episode-add-in-single-zip") ||
            (combined.contains("zip") && !combined.contains("episode"))
    }

    private suspend fun extractMdriveHostLinks(pageUrl: String, referer: String): List<String> {
        val html = kotlinx.coroutines.withTimeoutOrNull(6000L) {
            CloudStreamLinkExtractor.httpGet(pageUrl, referer = referer)
        } ?: return emptyList()
        val latestHc = CloudStreamLinkExtractor.getDynamicBaseUrl("hubcloud", "https://hubcloud.mov")
        return Jsoup.parse(html, pageUrl).select("a[href]")
            .map { it.attr("abs:href") }
            .filter { href ->
                val l = href.lowercase()
                l.contains("hubcloud.") || l.contains("gdflix.") || l.contains("gdlink.") ||
                    l.contains("hubcdn.") || l.contains("hubdrive.")
            }
            .map { href ->
                if (href.contains("hubcloud.ist", ignoreCase = true)) {
                    href.replaceFirst(Regex("""(?i)https?://[^/]+"""), latestHc)
                } else href
            }
            .distinct()
    }

    // ── 3. Bollyflix (Hindi + Dual Audio / Series) ────────────────────────────

    private suspend fun resolveBollyflix(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("bollyflix", "https://new1.bollyflix.tours")
        val cleanTitle = cleanSearchTitle(title)
        val resRegex = if (type == "movie") {
            Regex("""(?i).*(480p|720p|1080p|2160p|4k).*""")
        } else {
            Regex("""(?i).*(?:Season\s*0*$season|S0*$season)\b.*(480p|720p|1080p|2160p|4k).*""")
        }
        val epRegex = Regex("""(?i)\b(?:Episode|Ep|E)\s*:?-?\s*0*$episode\b""")

        suspend fun searchBollyflixPosts(query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            val normClean = normalizeTitleForMatch(cleanTitle)
            val scored = linkedMapOf<String, Int>()

            fun scoreCandidate(combinedTitle: String, url: String): Int {
                val head = normalizeTitleForMatch(extractCoreCandidateHeadline(combinedTitle))
                var s = 0
                if (normClean.isNotBlank()) {
                    when {
                        head == normClean -> s += 40
                        head.startsWith("$normClean ") -> s += 12
                        normalizeTitleForMatch(combinedTitle).startsWith(normClean) -> s += 6
                    }
                    // Penalize spinoffs/side-series (e.g. "Stranger Things: Tales From '85") when main title matches
                    val extraWords = (head.split(" ").filter { it.length > 1 } - normClean.split(" ").filter { it.length > 1 }.toSet()).size
                    if (extraWords >= 2) s -= 15
                }
                if (url.contains("dual", true) || url.contains("hindi", true)) s += 2
                if (type == "tv" && Regex("""(?i)(?:season[-_\s]*0*$season|s0*$season)""").containsMatchIn(url)) s += 3
                return s
            }

            suspend fun parseSearchHtml(url: String): List<Pair<String, Int>> {
                val searchHtml = kotlinx.coroutines.withTimeoutOrNull(10000L) {
                    CloudStreamLinkExtractor.httpGet(url, referer = "$base/")
                } ?: return emptyList()
                val searchDoc = Jsoup.parse(searchHtml, base)
                return searchDoc.select("div > article > a[href], article h2 a[href], article h3 a[href], article a.post-image[href]")
                    .mapNotNull { el ->
                        val href = el.attr("abs:href").trim()
                        if (!href.startsWith("http") || href.contains("/page/") || href.contains("/category/")) return@mapNotNull null
                        val combinedTitle = listOf(el.text(), el.attr("title"), el.closest("article")?.text().orEmpty())
                            .firstOrNull { it.isNotBlank() }.orEmpty()
                        if ((requireTitleMatch || cleanTitle.length >= 2) && !titlesLooselyMatch(combinedTitle, cleanTitle, targetYear, type == "tv")) {
                            return@mapNotNull null
                        }
                        href to scoreCandidate(combinedTitle, href)
                    }
            }

            parseSearchHtml("$base/?s=$enc").forEach { (u, s) -> scored[u] = maxOf(scored[u] ?: Int.MIN_VALUE, s) }
            if (scored.isEmpty()) {
                parseSearchHtml("$base/search/$enc/").forEach { (u, s) -> scored[u] = maxOf(scored[u] ?: Int.MIN_VALUE, s) }
            }
            if (scored.isEmpty()) {
                val wpRaw = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                    CloudStreamLinkExtractor.httpGet("$base/wp-json/wp/v2/posts?search=$enc&per_page=8&_fields=link,title", referer = "$base/")
                }
                if (!wpRaw.isNullOrBlank() && wpRaw.trimStart().startsWith("[")) {
                    val arr = runCatching { org.json.JSONArray(wpRaw) }.getOrNull()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val link = obj.optString("link")
                            val renderedTitle = obj.optJSONObject("title")?.optString("rendered").orEmpty()
                            if (link.startsWith("http") && (!requireTitleMatch || titlesLooselyMatch(renderedTitle, cleanTitle, targetYear, type == "tv"))) {
                                val sc = scoreCandidate(renderedTitle, link)
                                scored[link] = maxOf(scored[link] ?: Int.MIN_VALUE, sc)
                            }
                        }
                    }
                }
            }
            return scored.entries
                .sortedByDescending { it.value }
                .map { it.key }
                .take(4)
        }

        suspend fun decodeSidexfee(href: String): String {
            if (!href.contains("fastdlserver", true) && href.contains("?id=")) {
                val token = href.substringAfter("id=")
                val sidex = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                    CloudStreamLinkExtractor.httpGet("https://web.sidexfee.com/?id=$token")
                }
                val encoded = sidex?.substringAfter("\"link\":\"", "")?.substringBefore("\"", "")
                if (!encoded.isNullOrBlank()) {
                    val decoded = CloudStreamLinkExtractor.b64Decode(encoded)
                    if (decoded.startsWith("http")) return decoded
                }
            }
            return href
        }

        val anchorHints = mutableMapOf<String, CandidateAnchorHint>()
        val skippedZipLinks = mutableListOf<String>()

        suspend fun collectBollyflixLinks(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val streamLinks = mutableListOf<String>()
            for (postUrl in posts) {
                val postHtml = kotlinx.coroutines.withTimeoutOrNull(12000L) {
                    CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/")
                } ?: continue
                val postDoc = Jsoup.parse(postHtml, postUrl)
                val pageTitle = postDoc.selectFirst("h1")?.text().orEmpty() + " " + postDoc.title()
                val postImdb = postDoc.selectFirst("a[href*=\"imdb\"]")?.attr("href")
                    ?.substringAfter("title/", "")?.substringBefore("/", "").orEmpty()
                val imdbMatched = imdbId.isNotBlank() && postImdb.equals(imdbId, ignoreCase = true)
                if (imdbId.isNotBlank() && postImdb.isNotBlank() && !imdbMatched) continue
                val needMatch = !imdbMatched && (requireTitleCheck || cleanTitle.length >= 2)
                if (overridePostUrl.isNullOrBlank() && needMatch && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) continue

                val tags = "div.thecontent h5, div.thecontent h4, div.thecontent h3, div.post-single-content h5, div.post-single-content h4, div.post-single-content h3, div.entry-content h5, div.entry-content h4, div.entry-content h3, article h5, article h4"
                val entries = postDoc.select(tags).filter { el ->
                    val t = el.text()
                    val isIntroDump = t.length > 150 ||
                        t.contains("Storyline", ignoreCase = true) ||
                        t.contains("Movie Details", ignoreCase = true) ||
                        Regex("""(?i)480p.*720p.*1080p""").containsMatchIn(t)
                    val isPlainMovieCta = type == "movie" &&
                        t.trim().startsWith("Download", ignoreCase = true) &&
                        !t.contains("[") &&
                        !Regex("""\b(?:MB|GB)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)
                    resRegex.containsMatchIn(t) && !isIntroDump && !isPlainMovieCta && !t.contains("Trailer", ignoreCase = true)
                }.take(10)

                val candidatePairs: List<CandidateAnchorHint> = if (entries.isNotEmpty()) {
                    entries.map { entry ->
                        async {
                            val collectedHrefs = linkedSetOf<String>()
                            entry.select("a[href]").map { it.attr("abs:href").trim() }
                                .filter { it.startsWith("http") }
                                .forEach { collectedHrefs += it }
                            var sib = entry.nextElementSibling()
                            var steps = 0
                            while (sib != null && steps < 3) {
                                if (sib.tagName().matches(Regex("h[2-5]"))) break
                                sib.select("a[href]").map { it.attr("abs:href").trim() }
                                    .filter { it.startsWith("http") }
                                    .forEach { collectedHrefs += it }
                                sib = sib.nextElementSibling()
                                steps++
                            }
                            kotlinx.coroutines.withTimeoutOrNull(10000L) {
                                collectedHrefs.take(3).map { targetHref ->
                                    val decodedHref = decodeSidexfee(targetHref)
                                    buildAnchorHint(decodedHref, entry.text())
                                }
                            }.orEmpty()
                        }
                    }.awaitAll().flatten().distinctBy { it.url }
                } else {
                    val allButtons = postDoc.select("a.maxbutton-download-links, a.dl, a.btnn")
                    allButtons.filter { el -> el.text().contains("Zip", ignoreCase = true) }
                        .take(4)
                        .forEach { el ->
                            val raw = el.attr("abs:href")
                            if (raw.startsWith("http")) {
                                val dec = decodeSidexfee(raw)
                                anchorHints[dec] = buildAnchorHint(dec, el.text())
                                if (dec !in skippedZipLinks) skippedZipLinks += dec
                            }
                        }
                    allButtons
                        .filter { el -> !el.text().contains("Zip", ignoreCase = true) }
                        .take(12)
                        .map { el ->
                            async {
                                kotlinx.coroutines.withTimeoutOrNull(10000L) {
                                    val raw = el.attr("abs:href")
                                    if (raw.startsWith("http")) buildAnchorHint(decodeSidexfee(raw), el.text()) else null
                                }
                            }
                        }.awaitAll().filterNotNull()
                }

                val filteredHints = candidatePairs.filterNot { it.isLowCam }.ifEmpty { candidatePairs }
                if (type == "movie") {
                    filteredHints.forEach { ch ->
                        anchorHints[ch.url] = ch
                        if (ch.url !in streamLinks) streamLinks += ch.url
                    }
                } else {
                    val resolvedEps = filteredHints.map { ch ->
                        async {
                            kotlinx.coroutines.withTimeoutOrNull(12000L) {
                                val epHtml = CloudStreamLinkExtractor.httpGet(ch.url, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                                val epDoc = Jsoup.parse(epHtml, ch.url)
                                val allEpAnchors = epDoc.select("article h3 a[href], div.entry-content a[href], h3 a[href], h4 a[href], p a[href], a[href]")
                                allEpAnchors.filter { it.text().contains("Zip", ignoreCase = true) }
                                    .map { it.attr("abs:href") }
                                    .filter { it.startsWith("http") }
                                    .forEach { zipU ->
                                        anchorHints[zipU] = ch.copy(url = zipU)
                                        if (zipU !in skippedZipLinks) skippedZipLinks += zipU
                                    }
                                val epByText = allEpAnchors
                                    .filter { !it.text().contains("Zip", ignoreCase = true) && epRegex.containsMatchIn(it.text()) }
                                    .map { it.attr("abs:href") }
                                val epList = if (epByText.isEmpty() && episode >= 1) {
                                    listOfNotNull(
                                        epDoc.select("h3 > a[href], article h3 a[href]")
                                            .filter { !it.text().contains("Zip", ignoreCase = true) }
                                            .getOrNull(episode - 1)
                                            ?.attr("abs:href")
                                    )
                                } else epByText
                                epList.filter { it.startsWith("http") }.map { u -> ch.copy(url = u) }
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                    resolvedEps.forEach { ch ->
                        anchorHints[ch.url] = ch
                        if (ch.url !in streamLinks) streamLinks += ch.url
                    }
                }
                if (streamLinks.isNotEmpty()) break
            }
            return streamLinks
        }

        val manualOverride = overridePostUrl?.takeIf { it.startsWith("http") }
        var streamLinks = if (manualOverride != null) {
            collectBollyflixLinks(listOf(manualOverride), requireTitleCheck = false)
        } else if (imdbId.startsWith("tt", ignoreCase = true)) {
            collectBollyflixLinks(searchBollyflixPosts(imdbId, requireTitleMatch = false), requireTitleCheck = false)
        } else {
            emptyList()
        }
        if (manualOverride == null && streamLinks.isEmpty() && cleanTitle.length >= 2) {
            streamLinks = collectBollyflixLinks(searchBollyflixPosts(cleanTitle, requireTitleMatch = true), requireTitleCheck = true)
            if (streamLinks.isEmpty()) {
                val plainTitle = cleanTitle.replace(Regex("""[:'\-–]+"""), " ").replace(Regex("""\s+"""), " ").trim()
                if (plainTitle.isNotBlank() && plainTitle != cleanTitle) {
                    streamLinks = collectBollyflixLinks(searchBollyflixPosts(plainTitle, requireTitleMatch = true), requireTitleCheck = true)
                }
            }
        }

        val primaryExtracted = streamLinks.distinct().take(14).map { link ->
            async {
                val hint = anchorHints[link]
                kotlinx.coroutines.withTimeoutOrNull(22000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "Bollyflix",
                        rawUrl = link,
                        referer = base,
                        resolutionHint = hint?.resHint,
                        sizeHint = hint?.sizeHint,
                        specHint = hint?.specHint.orEmpty()
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten()
        if (primaryExtracted.isNotEmpty() || skippedZipLinks.isEmpty()) return@coroutineScope primaryExtracted

        skippedZipLinks.distinct().take(4).map { zipLink ->
            async {
                val hint = anchorHints[zipLink]
                kotlinx.coroutines.withTimeoutOrNull(22000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "Bollyflix",
                        rawUrl = zipLink,
                        referer = base,
                        resolutionHint = hint?.resHint,
                        sizeHint = hint?.sizeHint,
                        specHint = hint?.specHint.orEmpty(),
                        includeDownloadOnlyArchives = true
                    ).map { it.copy(isDownloadOnly = true) }
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    // ── 4. RogMovies + VegaMovies (Bollywood / Regional Hindi / Google CDN) ──

    private suspend fun resolveRogOrVega(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val rogBase = CloudStreamLinkExtractor.getDynamicBaseUrl("rogmovies", "https://rogmovies.beauty")
        val vegaFallback = "https://vegamovies.latino"
        val vegaBase = CloudStreamLinkExtractor.getDynamicBaseUrl("vegamovies", vegaFallback)
        val titleClean = title?.trim().orEmpty()
        val cleanTitle = cleanSearchTitle(title)

        suspend fun searchDomain(api: String, query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            val normClean = normalizeTitleForMatch(cleanTitle)
            for (endpoint in listOf("$api/ts-search.php?q=$enc&per_page=20&page=1", "$api/search.php?q=$enc&per_page=20&page=1")) {
                val raw = kotlinx.coroutines.withTimeoutOrNull(7000L) {
                    CloudStreamLinkExtractor.httpGet(endpoint, referer = "$api/")
                } ?: continue
                val hits = runCatching { JSONObject(raw).optJSONArray("hits") }.getOrNull() ?: continue
                if (hits.length() == 0) continue
                val scored = mutableListOf<Pair<Int, String>>()
                for (i in 0 until hits.length()) {
                    val item = hits.optJSONObject(i) ?: continue
                    val docObj = item.optJSONObject("document") ?: item
                    val docImdb = docObj.optString("imdb_id").trim()
                    val postTitle = docObj.optString("post_title").ifBlank { docObj.optString("title") }
                    val matchesTitle = cleanTitle.length < 2 || titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")
                    if (imdbId.isNotBlank() && docImdb.isNotBlank() && !docImdb.equals(imdbId, ignoreCase = true)) continue
                    if ((requireTitleMatch || cleanTitle.length >= 2) && !matchesTitle) continue
                    val perm = docObj.optString("permalink").ifBlank { docObj.optString("url") }.orEmpty()
                    if (perm.isBlank()) continue
                    val full = if (perm.startsWith("http")) perm else "$api/${perm.trimStart('/')}"
                    var score = 0
                    val pNorm = normalizeTitleForMatch(postTitle)
                    if (normClean.isNotBlank() && (pNorm == normClean || pNorm.startsWith("$normClean "))) score += 25
                    if (titleClean.isNotBlank() && postTitle.contains(titleClean, ignoreCase = true)) score += 10
                    if (cleanTitle.isNotBlank() && postTitle.contains(cleanTitle, ignoreCase = true)) score += 8
                    if (type == "tv" && Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""").containsMatchIn(postTitle)) score += 6
                    if (scored.none { it.second == full }) scored += score to full
                }
                if (scored.isNotEmpty()) return scored.sortedByDescending { it.first }.map { it.second }.take(3)
            }
            // Fallback to WordPress ?s= HTML search when Typesense returns empty
            val html = kotlinx.coroutines.withTimeoutOrNull(7000L) {
                CloudStreamLinkExtractor.httpGet("$api/?s=$enc", referer = "$api/")
            } ?: return emptyList()
            return Jsoup.parse(html, api).select("article h2 a[href], article h3 a[href], article > a[href]")
                .filter { el ->
                    val t = (el.text() + " " + el.attr("title")).trim()
                    !requireTitleMatch || titlesLooselyMatch(t, cleanTitle, targetYear, type == "tv")
                }
                .map { it.attr("abs:href") }
                .filter { it.startsWith("http") }
                .distinct()
                .take(3)
        }

        val domains = listOf(rogBase, vegaBase, "https://rogmovies.beauty", "https://1vegamovies.shop", vegaFallback).distinct()
        val rogHints = mutableMapOf<String, CandidateAnchorHint>()

        val manualOverride = overridePostUrl?.takeIf { it.startsWith("http") }
        suspend fun resolveAcrossDomains(query: String, requireTitleMatch: Boolean): Pair<String, List<String>> {
            val domainResults = if (manualOverride != null) {
                val baseHost = CloudStreamLinkExtractor.baseOrigin(manualOverride).ifBlank { rogBase }
                listOf(baseHost to listOf(manualOverride))
            } else {
                domains.map { d -> async { d to searchDomain(d, query, requireTitleMatch) } }.awaitAll()
                    .filter { it.second.isNotEmpty() }
            }
            if (domainResults.isEmpty()) return rogBase to emptyList()

            var activeBase = rogBase
            val resolvedTargets = mutableListOf<String>()
            for ((domainBase, postUrls) in domainResults) {
                for (postUrl in postUrls) {
                    val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$domainBase/") ?: continue
                    val doc = Jsoup.parse(html, postUrl)
                    val postImdb = doc.selectFirst("a[href*=\"imdb\"]")?.attr("href")
                        ?.substringAfter("title/", "")?.substringBefore("/", "").orEmpty()
                    val pageTitle = doc.selectFirst("h1, h3")?.text().orEmpty() + " " + doc.title()
                    val imdbMatches = imdbId.isNotBlank() && postImdb.equals(imdbId, ignoreCase = true)
                    if (overridePostUrl.isNullOrBlank() && imdbId.isNotBlank() && postImdb.isNotBlank() && !imdbMatches) continue
                    if (overridePostUrl.isNullOrBlank() && !imdbMatches && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) {
                        continue
                    }

                    activeBase = domainBase
                    if (type == "movie") {
                        val movieCandidates = mutableListOf<CandidateAnchorHint>()
                        doc.select("button.dwd-button").forEach { btn ->
                            val link = btn.parent()?.attr("abs:href").orEmpty()
                            if (link.startsWith("http")) {
                                val ctx = btn.parent()?.previousElementSibling()?.text().orEmpty() + " " + btn.parent()?.parent()?.previousElementSibling()?.text().orEmpty()
                                movieCandidates += buildAnchorHint(link, btn.text(), ctx)
                            }
                        }
                        if (movieCandidates.isEmpty()) {
                            doc.select("a[href*='nexdrive.'], a[href*='vcloud.'], a[href*='hubcloud.'], a[href*='gdflix.']").forEach { a ->
                                val link = a.attr("abs:href")
                                if (link.startsWith("http")) {
                                    movieCandidates += buildAnchorHint(link, a.text(), a.parent()?.text().orEmpty())
                                }
                            }
                        }
                        movieCandidates.filterNot { it.isLowCam }.ifEmpty { movieCandidates }.distinctBy { it.url }.take(8).forEach { ch ->
                            rogHints[ch.url] = ch
                            if (ch.url !in resolvedTargets) resolvedTargets += ch.url
                        }
                    } else {
                        val sRegex = Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""")
                        val epRegex = Regex("""(?i)(?:\bEpisodes?|\bEp|\bE)\s*:?\s*-?\s*0*$episode\b""")
                        val headers = doc.select("h5, h4, h3").filter { sRegex.containsMatchIn(it.text()) }
                        val epPageTasks = headers.take(6).flatMap { h ->
                            val headerTxt = h.text()
                            val headerSizeHint = CloudStreamLinkExtractor.parseSizeInfo(headerTxt)
                            val headerResHint = CloudStreamLinkExtractor.parseResolutionOrNull(headerTxt)
                            val headerSpecHint = CloudStreamLinkExtractor.extractSpecTag(headerTxt)
                            val btnAnchors = mutableListOf<Element>()
                            btnAnchors += h.select("a[href]")
                            var sib = h.nextElementSibling()
                            var steps = 0
                            while (sib != null && steps < 2) {
                                if (sib.tagName().matches(Regex("h[2-5]"))) break
                                btnAnchors += sib.select("a[href]")
                                sib = sib.nextElementSibling()
                                steps++
                            }
                            btnAnchors
                                .filter { el ->
                                    val txt = el.text().lowercase()
                                    val href = el.attr("abs:href").lowercase()
                                    href.startsWith("http") &&
                                        !txt.contains("zip") &&
                                        !txt.contains("batch") &&
                                        !href.contains("gdtot")
                                }
                                .sortedBy { el ->
                                    val txt = el.text().lowercase()
                                    when {
                                        txt.contains("v-cloud") || txt.contains("vcloud") || txt.contains("hubcloud") -> 0
                                        txt.contains("no login") || txt.contains("single") || txt.contains("episode") -> 1
                                        txt.contains("g-direct") || txt.contains("direct") -> 2
                                        else -> 3
                                    }
                                }
                                .distinctBy { it.attr("abs:href") }
                                .take(2)
                                .map { el -> CandidateAnchorHint(el.attr("abs:href"), headerResHint, headerSizeHint, headerSpecHint) }
                        }

                        val fetched = epPageTasks.map { hItem ->
                            async {
                                kotlinx.coroutines.withTimeoutOrNull(11000L) {
                                    val epPageUrl = hItem.url
                                    if (isSupportedHost(epPageUrl) && !epPageUrl.contains("nexdrive.", true)) {
                                        return@withTimeoutOrNull listOf(hItem)
                                    }
                                    val epHtml = CloudStreamLinkExtractor.httpGet(epPageUrl, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                                    val epDoc = Jsoup.parse(epHtml, epPageUrl)
                                    val epHeaders = epDoc.select("h5, h4, h3, h2, p").filter { epRegex.containsMatchIn(it.text()) }
                                    val pageFound = mutableListOf<CandidateAnchorHint>()
                                    for (epHeader in epHeaders) {
                                        val sz = CloudStreamLinkExtractor.parseSizeInfo(epHeader.text()) ?: hItem.sizeHint
                                        val res = CloudStreamLinkExtractor.parseResolutionOrNull(epHeader.text()) ?: hItem.resHint
                                        val sp = CloudStreamLinkExtractor.extractSpecTag(epHeader.text()).ifBlank { hItem.specHint }
                                        epHeader.select("a[href]").map { it.attr("abs:href") }
                                            .filter { it.startsWith("http") && !it.contains("gdtot", true) && !it.contains("filebee", true) }
                                            .forEach { link -> pageFound += CandidateAnchorHint(link, res, sz, sp) }
                                        var sib = epHeader.nextElementSibling()
                                        var steps = 0
                                        while (sib != null && steps < 3) {
                                            if (sib.tagName().matches(Regex("h[2-5]"))) break
                                            sib.select("a[href]").map { it.attr("abs:href") }
                                                .filter { it.startsWith("http") && !it.contains("gdtot", true) && !it.contains("filebee", true) }
                                                .forEach { link -> pageFound += CandidateAnchorHint(link, res, sz, sp) }
                                            sib = sib.nextElementSibling()
                                            steps++
                                        }
                                    }
                                    val pageHasLabeledEpisodes = Regex("""(?i)\b(?:Episode|Ep)\s*\d+\b""").containsMatchIn(epDoc.text())
                                    if (pageFound.isEmpty() && episode >= 1 && !pageHasLabeledEpisodes) {
                                        val idxLink = epDoc.select("p > a[href*='vcloud'], p > a[href*='hubcloud'], p > a[href*='fastdl'], h3 > a[href], h4 > a[href]")
                                            .filter { !it.text().contains("Zip", ignoreCase = true) && !it.attr("abs:href").contains("gdtot", true) }
                                            .getOrNull(episode - 1)
                                            ?.attr("abs:href")
                                        if (!idxLink.isNullOrBlank() && idxLink.startsWith("http")) {
                                            pageFound += hItem.copy(url = idxLink)
                                        }
                                    }
                                    pageFound
                                }.orEmpty()
                            }
                        }.awaitAll().flatten()

                        fetched.forEach { ch ->
                            if (!rogHints.containsKey(ch.url)) rogHints[ch.url] = ch
                            if (ch.url !in resolvedTargets) resolvedTargets += ch.url
                        }
                    }
                    if (resolvedTargets.isNotEmpty()) break
                }
                if (resolvedTargets.isNotEmpty()) break
            }
            return activeBase to resolvedTargets
        }

        var (activeBase, resolvedTargets) = resolveAcrossDomains(imdbId, requireTitleMatch = false)
        if (manualOverride == null && resolvedTargets.isEmpty() && cleanTitle.length >= 2) {
            val fallbackRes = resolveAcrossDomains(cleanTitle, requireTitleMatch = true)
            activeBase = fallbackRes.first
            resolvedTargets = fallbackRes.second
        }

        val primaryLinks = resolvedTargets.distinct().take(8).map { link ->
            async {
                val hint = rogHints[link]
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "RogMovies",
                        rawUrl = link,
                        referer = activeBase,
                        resolutionHint = hint?.resHint,
                        sizeHint = hint?.sizeHint,
                        specHint = hint?.specHint.orEmpty()
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten()

        if (primaryLinks.isNotEmpty()) return@coroutineScope primaryLinks

        // RogMovies only indexes Indian/Hindi titles and official VegaMovies domains frequently get blocked.
        // Fall back seamlessly to live sister Dual-Audio Hollywood/Series indexes (DudeFilms -> 4KHDHub).
        val dudeLinks = runCatching {
            kotlinx.coroutines.withTimeoutOrNull(16000L) {
                resolveDudeFilms(imdbId, type, season, episode, title, targetYear)
            }.orEmpty()
        }.getOrDefault(emptyList())
        if (dudeLinks.isNotEmpty()) return@coroutineScope dudeLinks

        if (cleanTitle.length >= 2) {
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    resolve4kHdHubLinks(null, cleanTitle, type, season, episode, targetYear)
                }.orEmpty()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    // ── 4b. DudeFilms (Hollywood & Hindi Dual-Audio -> dflinks.cc / workers.dev / HubCloud / GDLink) ──

    private suspend fun resolveDudeFilms(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("dudefilms", "https://dudefilms.tours")
        val cleanTitle = cleanSearchTitle(title)
        if (overridePostUrl.isNullOrBlank() && cleanTitle.length < 2 && imdbId.isBlank()) return@coroutineScope emptyList()

        suspend fun searchPosts(query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                CloudStreamLinkExtractor.httpGet("$base/?s=$enc", referer = "$base/")
            } ?: return emptyList()
            val normClean = normalizeTitleForMatch(cleanTitle)
            return Jsoup.parse(html, base)
                .select("article h2 a[href], article h3 a[href], article a[href]")
                .mapNotNull { el ->
                    val href = el.attr("abs:href").trim()
                    if (!href.startsWith("http") || href.contains("/page/") || href.contains("/category/")) return@mapNotNull null
                    val candTitle = (el.text() + " " + el.attr("title")).trim()
                    if (requireTitleMatch && cleanTitle.isNotBlank() && !titlesLooselyMatch(candTitle, cleanTitle, targetYear, type == "tv")) {
                        return@mapNotNull null
                    }
                    val head = normalizeTitleForMatch(extractCoreCandidateHeadline(candTitle))
                    var score = 0
                    if (head == normClean && normClean.isNotBlank()) score += 40 else if (normClean.isNotBlank() && head.startsWith("$normClean ")) score += 12
                    if (href.contains("dual", true) || candTitle.contains("dual", true) || candTitle.contains("hindi", true)) score += 3
                    if (type == "tv" && Regex("""(?i)(?:season[-_\s]*0*$season|s0*$season)""").containsMatchIn(candTitle + " " + href)) score += 4
                    href to score
                }
                .distinctBy { it.first }
                .sortedByDescending { it.second }
                .map { it.first }
                .take(3)
        }

        val manualOverride = overridePostUrl?.takeIf { it.startsWith("http") }
        val posts = if (manualOverride != null) {
            listOf(manualOverride)
        } else {
            searchPosts(imdbId, requireTitleMatch = false).ifEmpty {
                searchPosts(cleanTitle.replace(":", " ").replace(Regex("\\s+"), " ").trim(), requireTitleMatch = true)
            }
        }
        val hints = mutableListOf<CandidateAnchorHint>()
        val sRegex = Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""")
        val epRegex = Regex("""(?i)\b(?:Episode|Ep|E)\s*:?-?\s*0*$episode\b""")

        for (postUrl in posts) {
            val html = kotlinx.coroutines.withTimeoutOrNull(8500L) {
                CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/")
            } ?: continue
            val doc = Jsoup.parse(html, postUrl)
            val postImdb = doc.selectFirst("a[href*=\"imdb\"]")?.attr("href")
                ?.substringAfter("title/", "")?.substringBefore("/", "").orEmpty()
            val imdbMatches = imdbId.isNotBlank() && postImdb.equals(imdbId, ignoreCase = true)
            if (manualOverride == null && imdbId.isNotBlank() && postImdb.isNotBlank() && !imdbMatches) continue
            val pageTitle = doc.selectFirst("h1, h2")?.text().orEmpty() + " " + doc.title()
            if (manualOverride == null && !imdbMatches && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) {
                continue
            }

            if (type == "movie") {
                doc.select("div.entry-content h3, div.entry-content h4, div.entry-content h5, div.entry-content p").forEach { el ->
                    val txt = el.text()
                    if (Regex("""(?i)480p|720p|1080p|2160p|4k""").containsMatchIn(txt)) {
                        var sib = el.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 3) {
                            sib.select("a[href]").forEach { a ->
                                val href = a.attr("abs:href")
                                if (isSupportedHost(href)) {
                                    val h = buildAnchorHint(href, a.text(), txt)
                                    if (hints.none { it.url == h.url }) hints += h
                                }
                            }
                            if (hints.any { isSupportedHost(it.url) }) break
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                }
                if (hints.isEmpty()) {
                    doc.select("div.entry-content a[href]").forEach { a ->
                        val href = a.attr("abs:href")
                        if (isSupportedHost(href)) {
                            val h = buildAnchorHint(href, a.text(), a.parent()?.previousElementSibling()?.text().orEmpty())
                            if (hints.none { it.url == h.url }) hints += h
                        }
                    }
                }
            } else {
                val epPages = mutableListOf<CandidateAnchorHint>()
                doc.select("div.entry-content h3, div.entry-content h4, div.entry-content h5").forEach { el ->
                    val txt = el.text()
                    if (sRegex.containsMatchIn(txt)) {
                        var sib = el.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 3) {
                            sib.select("a[href]").forEach { a ->
                                val href = a.attr("abs:href")
                                val atxt = a.text()
                                if (href.startsWith("http") && !atxt.contains("Zip", ignoreCase = true) && isSupportedHost(href)) {
                                    epPages += buildAnchorHint(href, atxt, txt)
                                }
                            }
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                }
                epPages.take(4).map { ch ->
                    async {
                        kotlinx.coroutines.withTimeoutOrNull(8500L) {
                            if (!ch.url.contains("dflinks.", true)) return@withTimeoutOrNull listOf(ch)
                            val epHtml = CloudStreamLinkExtractor.httpGet(ch.url, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                            val epDoc = Jsoup.parse(epHtml, ch.url)
                            val directEpAnchors = epDoc.select("a[href]")
                                .filter { !it.text().contains("Zip", ignoreCase = true) && epRegex.containsMatchIn(it.text() + " " + it.parent()?.text().orEmpty()) }
                                .mapNotNull { a -> a.attr("abs:href").takeIf { isSupportedHost(it) } }
                            val siblingEpAnchors = if (directEpAnchors.isEmpty()) {
                                val anyOtherEpRegex = Regex("""(?i)\b(?:Episode|Ep|E)\s*:?-?\s*\d+\b""")
                                buildList {
                                    for (blk in epDoc.select("h2, h3, h4, h5, p").filter { epRegex.containsMatchIn(it.text()) }) {
                                        var sib = blk.nextElementSibling()
                                        var steps = 0
                                        while (sib != null && steps < 2) {
                                            if (anyOtherEpRegex.containsMatchIn(sib.text()) && !epRegex.containsMatchIn(sib.text())) break
                                            sib.select("a[href]")
                                                .filter { !it.text().contains("Zip", ignoreCase = true) }
                                                .mapNotNullTo(this) { it.attr("abs:href").takeIf { u -> isSupportedHost(u) } }
                                            sib = sib.nextElementSibling()
                                            steps++
                                        }
                                    }
                                }.distinct()
                            } else emptyList()
                            val matchedAnchors = (directEpAnchors + siblingEpAnchors).distinct()
                            val pageHasOtherEpisodes = Regex("""(?i)\bEpisode\s*\d+\b""").containsMatchIn(epDoc.text())
                            when {
                                matchedAnchors.isNotEmpty() -> matchedAnchors.map { ch.copy(url = it) }
                                !pageHasOtherEpisodes -> listOf(ch)
                                else -> emptyList()
                            }
                        }.orEmpty()
                    }
                }.awaitAll().flatten().forEach { h ->
                    if (hints.none { it.url == h.url }) hints += h
                }
            }
            if (hints.isNotEmpty()) break
        }

        hints.let { selectBalancedCandidateHints(it, maxTotal = 14, perResCap = 3) }.map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "DudeFilms",
                        rawUrl = h.url,
                        referer = base,
                        resolutionHint = h.resHint,
                        sizeHint = h.sizeHint,
                        specHint = h.specHint
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    // ── Helper: build MovieStreamResult + attach OpenSubtitles ────────────────

    internal suspend fun buildResult(
        serverId: String,
        tmdbId: Int,
        targetType: String,
        season: Int,
        episode: Int,
        title: String,
        imdbId: String,
        links: List<ExtractedVideoLink>,
        nativeSubtitles: List<MovieSubtitle> = emptyList(),
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult? = coroutineScope {
        val valid = links.filter { it.url.startsWith("http") }.distinctBy { it.url }
        if (valid.isEmpty()) return@coroutineScope null

        val preSorted = valid.sortedWith(
            compareBy<ExtractedVideoLink> { hostPriority(it) }
                .thenByDescending { it.resolutionNum }
        )

        val subsDeferred = async {
            runCatching {
                SubtitleRepository.fetchOpenSubtitlesByTmdb(
                    tmdbId = tmdbId,
                    type = targetType,
                    title = title,
                    season = season,
                    episode = episode,
                    imdbId = imdbId
                ).mapIndexed { idx, tr ->
                    MovieSubtitle(
                        id = tr.id.ifBlank { "os_$idx" },
                        label = tr.label,
                        language = tr.language,
                        url = tr.url,
                        source = "OpenSubtitles"
                    )
                }
            }.getOrDefault(emptyList())
        }

        fun mapLinksToMovieStreams(list: List<ExtractedVideoLink>): List<MovieStream> {
            val usedLabels = mutableMapOf<String, Int>()
            return list.map { link ->
                val mirrorTag = mirrorShortTag(link)
                val arcTag = if (link.isDownloadOnly) link.format.uppercase() else ""
                val detailParts = listOfNotNull(
                    link.qualityLabel,
                    link.specTag.takeIf { it.isNotBlank() },
                    arcTag.takeIf { it.isNotBlank() },
                    mirrorTag.takeIf { it.isNotBlank() && (list.size > 1 || link.specTag.isNotBlank()) }
                )
                val baseQual = detailParts.joinToString(" · ")
                val seenCount = (usedLabels[baseQual] ?: 0) + 1
                usedLabels[baseQual] = seenCount
                val qualTag = if (seenCount > 1) "$baseQual #$seenCount" else baseQual

                MovieStream(
                    quality = qualTag,
                    resolutionNum = link.resolutionNum,
                    format = link.format,
                    size = link.sizeBytes,
                    sizeLabel = link.sizeLabel,
                    streamUrl = link.url,
                    downloadUrl = link.url,
                    downloadFileName = "${title.replace(Regex("[^a-zA-Z0-9._-]"), "_")}_${link.resolutionNum}p.${if (link.format == "hls") "mp4" else link.format}",
                    headers = link.headers,
                    isSeekable = link.isSeekable,
                    isDownloadOnly = link.isDownloadOnly
                )
            }
        }

        fun sortResolvedLinks(list: List<ExtractedVideoLink>): List<ExtractedVideoLink> = list.sortedWith(
            compareByDescending<ExtractedVideoLink> { it.resolutionNum }
                .thenBy { hostPriority(it) }
                .thenBy { if (it.isSeekable) 0 else 1 }
                .thenBy { it.responseMs }
        )

        // Progressive Two-Stage probing: pick diverse hosts/qualities in Stage 1 so 1 broken mirror doesn't stall playback
        val probeResult = if (onPartialResult != null && preSorted.size > 4) {
            val diverseStage1 = mutableListOf<ExtractedVideoLink>()
            val seenMirrors = mutableSetOf<String>()
            for (cand in preSorted) {
                val mTag = mirrorShortTag(cand).ifBlank { cand.label }
                if (mTag !in seenMirrors) {
                    diverseStage1 += cand
                    seenMirrors += mTag
                }
                if (diverseStage1.size >= 5) break
            }
            for (cand in preSorted) {
                if (diverseStage1.size >= 5) break
                if (cand !in diverseStage1) diverseStage1 += cand
            }
            val stage1Urls = diverseStage1.map { it.url }.toSet()
            val stage2Batch = preSorted.filterNot { it.url in stage1Urls }
            val stage1Probe = CloudStreamLinkExtractor.probePlayableAndDownloadable(diverseStage1)
            val stage1HasVerified = stage1Probe.playable.any { it.responseMs < Long.MAX_VALUE }
            if (stage1HasVerified) {
                val fastSorted = sortResolvedLinks(stage1Probe.playable)
                val fastStreams = mapLinksToMovieStreams(fastSorted)
                val fastDl = mapLinksToMovieStreams(sortResolvedLinks(stage1Probe.downloadableOnly))
                val fastPrimary = pickOptimalAutoStream(fastStreams) ?: fastStreams.first()
                onPartialResult(
                    MovieStreamResult(
                        success = true,
                        server = serverId,
                        title = title,
                        streamUrl = fastPrimary.streamUrl,
                        downloadUrl = fastPrimary.downloadUrl,
                        quality = fastPrimary.quality,
                        format = fastPrimary.format,
                        streams = fastStreams,
                        downloadableFiles = fastDl,
                        subtitles = nativeSubtitles.distinctBy { it.url },
                        headers = fastPrimary.headers
                    )
                )
            }
            val stage2Probe = CloudStreamLinkExtractor.probePlayableAndDownloadable(stage2Batch)
            PlayableProbeResult(
                playable = (stage1Probe.playable + stage2Probe.playable).distinctBy { it.url },
                downloadableOnly = (stage1Probe.downloadableOnly + stage2Probe.downloadableOnly).distinctBy { it.url }
            )
        } else {
            CloudStreamLinkExtractor.probePlayableAndDownloadable(preSorted)
        }

        val fetchedSubs = kotlinx.coroutines.withTimeoutOrNull(2500L) { subsDeferred.await() }.orEmpty()
        val subs = (nativeSubtitles + fetchedSubs).distinctBy { it.url }
        val dlStreams = mapLinksToMovieStreams(sortResolvedLinks(probeResult.downloadableOnly))

        if (probeResult.playable.isEmpty()) {
            if (dlStreams.isNotEmpty()) {
                val dlPrimary = dlStreams.first()
                Log.d(TAG, "Resolved ${dlStreams.size} download-only file(s) via $serverId for $imdbId")
                return@coroutineScope MovieStreamResult(
                    success = false,
                    server = serverId,
                    title = title,
                    streamUrl = "",
                    downloadUrl = dlPrimary.downloadUrl,
                    quality = dlPrimary.quality,
                    format = dlPrimary.format,
                    streams = emptyList(),
                    downloadableFiles = dlStreams,
                    subtitles = subs,
                    headers = dlPrimary.headers,
                    error = "Not streamable directly (archive/pack), but ${dlStreams.size} file(s) can be downloaded."
                )
            }
            return@coroutineScope null
        }

        val sorted = sortResolvedLinks(probeResult.playable)
        val streams = mapLinksToMovieStreams(sorted)
        val primary = pickOptimalAutoStream(streams) ?: streams.first()
        Log.d(TAG, "Resolved ${streams.size} stream(s), ${dlStreams.size} download-only, ${subs.size} sub(s) via $serverId for $imdbId")

        MovieStreamResult(
            success = true,
            server = serverId,
            title = title,
            streamUrl = primary.streamUrl,
            downloadUrl = primary.downloadUrl,
            quality = primary.quality,
            format = primary.format,
            streams = streams,
            downloadableFiles = dlStreams,
            subtitles = subs,
            headers = primary.headers
        )
    }

    private fun mirrorShortTag(link: ExtractedVideoLink): String {
        val u = link.url.lowercase()
        val l = link.label.lowercase()
        return when {
            link.format == "hls" -> "HLS"
            u.contains("r2.dev") || u.contains("r2.cloudflarestorage.com") || l.contains("r2 cloud") -> "R2"
            l.contains("buzzserver") || u.contains("fuckingfast") -> "Buzz"
            u.contains("gofile") || l.contains("gofile") -> "GoFile"
            l.contains("fastcloud") -> "FastCloud"
            u.contains("streamtape") || l.contains("streamtape") -> "StreamTape"
            u.contains("pixeldrain") || l.contains("pixeldrain") -> "Pixeldrain"
            l.contains("fsl") -> "FSL"
            l.contains("10gbps") -> "10Gbps"
            l.contains("instant") -> "Instant"
            u.contains("googleusercontent") || l.contains("google cdn") -> "Google"
            u.contains("workers.dev") -> "CF"
            else -> "Direct"
        }
    }

    private fun hostPriority(link: ExtractedVideoLink): Int {
        val u = link.url.lowercase()
        val l = link.label.lowercase()
        if (!link.isSeekable || u.contains("googleusercontent") || l.contains("google cdn")) return 4
        return when {
            u.contains("r2.dev") || u.contains("r2.cloudflarestorage.com") || l.contains("r2 cloud") -> 0
            l.contains("fsl") || l.contains("fastcloud") -> 0
            link.format == "hls" -> 1
            l.contains("10gbps") || u.contains("workers.dev") -> 2
            u.contains("pixeldrain") || l.contains("pixeldrain") || l.contains("buzzserver") || u.contains("gofile") || l.contains("instant") -> 3
            else -> 5
        }
    }

    suspend fun searchManualCandidates(
        serverId: String,
        query: String,
        type: String
    ): List<MovieManualCandidate> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val targetType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) "tv" else "movie"
        val normServer = serverId.lowercase().trim()
        val altClean = cleanSearchTitle(clean).takeIf { it.length >= 2 && !it.equals(clean, ignoreCase = true) }
        val searchQueries = listOfNotNull(clean, altClean).distinct()

        suspend fun searchWp(
            base: String,
            urls: List<String>,
            selector: String
        ): List<MovieManualCandidate> {
            for (u in urls) {
                val html = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                    CloudStreamLinkExtractor.httpGet(u, referer = "$base/")
                } ?: continue
                val parsed = Jsoup.parse(html, base).select(selector)
                    .mapNotNull { el ->
                        val href = el.attr("abs:href").trim()
                        if (!href.startsWith("http") || href.contains("/page/") || href.contains("/category/")) return@mapNotNull null
                        val cardTitle = el.selectFirst("h3.movie-card-title, .movie-card-title, .entry-title")?.text().orEmpty().trim()
                        val ariaLabelTitle = el.attr("aria-label").removeSuffix(" details").trim()
                        val title = cardTitle
                            .ifBlank { el.attr("title").trim() }
                            .ifBlank { ariaLabelTitle }
                            .ifBlank { el.text().trim() }
                            .ifBlank { el.closest("article")?.selectFirst("h2, h3, .entry-title")?.text().orEmpty().trim() }
                        if (title.isBlank()) return@mapNotNull null
                        val yr = Regex("""\b(19\d{2}|20\d{2})\b""").find(title)?.groupValues?.get(1)?.toIntOrNull()
                        val itemType = if (Regex("""(?i)\b(?:season|s0*\d+|episodes?)\b""").containsMatchIn(title)) "tv" else targetType
                        val imgEl = el.selectFirst("img")
                            ?: el.closest("article, .movie-card, .thumb, .item, li")?.selectFirst("img")
                        val rawPoster = imgEl?.let { img ->
                            img.attr("abs:data-src").ifBlank { img.attr("abs:data-lazy-src") }.ifBlank { img.attr("abs:src") }
                                .ifBlank { img.attr("data-src") }.ifBlank { img.attr("src") }
                        }.orEmpty().trim()
                        val poster = when {
                            rawPoster.startsWith("//") -> "https:$rawPoster"
                            rawPoster.startsWith("/") -> "$base$rawPoster"
                            else -> rawPoster
                        }
                        MovieManualCandidate(
                            id = href,
                            title = title.take(120),
                            url = href,
                            year = yr,
                            type = itemType,
                            posterUrl = poster,
                            sourceServerId = normServer
                        )
                    }
                    .distinctBy { it.url }
                    .take(15)
                if (parsed.isNotEmpty()) return parsed
            }
            return emptyList()
        }

        suspend fun searchTypesenseJson(base: String, url: String): List<MovieManualCandidate> {
            val raw = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                CloudStreamLinkExtractor.httpGet(url, referer = "$base/")
            } ?: return emptyList()
            val hits = runCatching { JSONObject(raw).optJSONArray("hits") }.getOrNull() ?: return emptyList()
            val out = mutableListOf<MovieManualCandidate>()
            for (i in 0 until hits.length()) {
                val hitObj = hits.optJSONObject(i) ?: continue
                val doc = hitObj.optJSONObject("document") ?: hitObj
                val perm = doc.optString("permalink").ifBlank { doc.optString("url") }.trim()
                val title = doc.optString("post_title").ifBlank { doc.optString("title") }.trim()
                if (perm.isBlank() || title.isBlank()) continue
                val fullUrl = if (perm.startsWith("http")) perm else "$base/${perm.trimStart('/')}"
                val yr = Regex("""\b(19\d{2}|20\d{2})\b""").find(title)?.groupValues?.get(1)?.toIntOrNull()
                val itemType = if (Regex("""(?i)\b(?:season|s0*\d+|episodes?)\b""").containsMatchIn(title)) "tv" else targetType
                val rawPoster = doc.optString("post_thumbnail")
                    .ifBlank { doc.optString("thumbnail") }
                    .ifBlank { doc.optString("poster") }
                    .ifBlank { doc.optString("image") }
                    .trim()
                val poster = when {
                    rawPoster.startsWith("//") -> "https:$rawPoster"
                    rawPoster.startsWith("/") -> "$base$rawPoster"
                    else -> rawPoster
                }
                out += MovieManualCandidate(
                    id = fullUrl,
                    title = title.take(120),
                    url = fullUrl,
                    year = yr,
                    type = itemType,
                    posterUrl = poster,
                    sourceServerId = normServer,
                    imdbId = doc.optString("imdb_id").takeIf { it.startsWith("tt", true) }
                )
            }
            return out.distinctBy { it.url }.take(15)
        }

        for (qVariant in searchQueries) {
            val enc = URLEncoder.encode(qVariant, "UTF-8")
            val pathEnc = enc.replace("+", "%20")
            val hits = when (normServer) {
                "bollyflix" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("bollyflix", "https://new1.bollyflix.tours")
                    searchWp(base, listOf("$base/?s=$enc", "$base/search/$pathEnc/"), "div > article > a[href], article h2 a[href], article h3 a[href], article a.post-image[href]")
                }
                "uhdmovies" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("uhdmovies", "https://uhdmovies.ceo")
                    searchWp(base, listOf("$base/search/$pathEnc", "$base/?s=$enc"), "article h2 a[href], article h1 a[href], article div.entry-image a[href]")
                }
                "4khdhub" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("4khdhub", "https://4khdhub.one")
                    searchWp(base, listOf("$base/?s=$enc", "https://4khdhub.dad/?s=$enc"), "div.card-grid > a[href], a.movie-card[href], article a[href]")
                }
                "moviesmod" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("moviesmod", "https://moviesmod.free")
                    searchWp(base, listOf("$base/search/$pathEnc", "$base/?s=$enc"), "#content_box article > a[href], article h2 a[href], article a[href]")
                }
                "dudefilms" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("dudefilms", "https://dudefilms.tours")
                    searchWp(base, listOf("$base/?s=$enc"), "article h2 a[href], article h3 a[href], article a[href]")
                }
                "moviesdrive" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("moviesdrive", "https://new5.moviesdrive.cyou")
                    searchTypesenseJson(base, "$base/search.php?q=$enc&per_page=15")
                }
                "hdhub4u" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("hdhub4u", "https://new17.hdhub4u.cl")
                    searchTypesenseJson(base, "https://search.pingora.fyi/collections/post/documents/search?q=$enc&query_by=post_title&sort_by=sort_by_date%3Adesc&limit=15&highlight_fields=none&use_cache=true&page=1")
                }
                "rogmovies" -> {
                    val rogBase = CloudStreamLinkExtractor.getDynamicBaseUrl("rogmovies", "https://rogmovies.beauty")
                    val vegaBase = CloudStreamLinkExtractor.getDynamicBaseUrl("vegamovies", "https://vegamovies.latino")
                    listOf(
                        rogBase to "$rogBase/ts-search.php?q=$enc&per_page=15&page=1",
                        vegaBase to "$vegaBase/ts-search.php?q=$enc&per_page=15&page=1",
                        "https://vegamovies.latino" to "https://vegamovies.latino/ts-search.php?q=$enc&per_page=15&page=1",
                        rogBase to "$rogBase/search.php?q=$enc&per_page=15&page=1"
                    ).distinctBy { it.second }.firstNotNullOfOrNull { (b, u) ->
                        searchTypesenseJson(b, u).takeIf { it.isNotEmpty() }
                    }.orEmpty().ifEmpty {
                        searchWp(rogBase, listOf("$rogBase/?s=$enc", "$vegaBase/?s=$enc"), "article h2 a[href], article h3 a[href], article > a[href]")
                    }
                }
                "hdplay4u" -> {
                    val base = CloudStreamLinkExtractor.getDynamicBaseUrl("hdplay4u", "https://hdplay4u.net").trimEnd('/')
                    searchHdPlay4uCandidates(base, qVariant)
                }
                else -> emptyList()
            }
            if (hits.isNotEmpty()) return@withContext hits
        }
        emptyList()
    }

    private suspend fun searchHdPlay4uCandidates(base: String, query: String): List<MovieManualCandidate> {
        val cleanQ = cleanSearchTitle(query).lowercase()
        val tokens = cleanQ.split(Regex("\\s+")).filter { it.length >= 2 }
        if (tokens.isEmpty()) return emptyList()
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        val pages = listOf("$base/?s=$enc", "$base/")
        val out = mutableListOf<MovieManualCandidate>()
        val seen = HashSet<String>()
        for (url in pages) {
            val html = CloudStreamLinkExtractor.httpGet(url, referer = "$base/").orEmpty()
            if (html.isBlank()) continue
            val doc = runCatching { Jsoup.parse(html, base) }.getOrNull() ?: continue
            for (card in doc.select("article.poster-card, a.poster-link")) {
                val link = if (card.tagName() == "a") card else card.selectFirst("a.poster-link[href], a[href]")
                val href = link?.attr("abs:href").orEmpty().trim()
                if (href.isBlank() || !seen.add(href)) continue
                val titleAttr = card.attr("data-title").ifBlank {
                    link?.attr("aria-label").orEmpty()
                }.ifBlank {
                    card.selectFirst(".poster-name")?.text().orEmpty()
                }.trim()
                if (titleAttr.isBlank()) continue
                val lower = titleAttr.lowercase()
                if (tokens.all { lower.contains(it) } || lower.contains(cleanQ)) {
                    val poster = card.selectFirst("img")?.attr("abs:src")?.takeIf { it.startsWith("http") }.orEmpty()
                    val yearNum = card.attr("data-year").toIntOrNull()
                    val itemType = if (href.contains("/series/")) "tv" else "movie"
                    val imdb = Regex("""(tt\d{5,})""").find(href)?.groupValues?.getOrNull(1)
                    out += MovieManualCandidate(
                        id = href,
                        title = titleAttr,
                        url = href,
                        year = yearNum,
                        type = itemType,
                        posterUrl = poster,
                        sourceServerId = "hdplay4u",
                        imdbId = imdb
                    )
                }
            }
            if (out.isNotEmpty()) break
        }
        return out.take(15)
    }

    private suspend fun resolveHdPlay4u(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        overridePostUrl: String? = null
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("hdplay4u", "https://hdplay4u.net").trimEnd('/')
        val sStr = season.coerceAtLeast(1).toString().padStart(2, '0')
        val eStr = episode.coerceAtLeast(1).toString().padStart(2, '0')

        // Fast-path: try the AWS Lambda HDPlay4u resolver first (avoids slow on-device PoW + HTML scraping)
        if (overridePostUrl.isNullOrBlank() && (!title.isNullOrBlank() || imdbId.startsWith("tt", ignoreCase = true))) {
            val fastUrls = runCatching {
                val qs = buildString {
                    append("server=hdplay4u&type=").append(URLEncoder.encode(if (type == "tv") "tv" else "movie", "UTF-8"))
                    append("&s=").append(season.coerceAtLeast(1))
                    append("&e=").append(episode.coerceAtLeast(1))
                    if (!title.isNullOrBlank()) append("&title=").append(URLEncoder.encode(title, "UTF-8"))
                    if (imdbId.startsWith("tt", ignoreCase = true)) append("&imdbId=").append(URLEncoder.encode(imdbId, "UTF-8"))
                }
                val body = CloudStreamLinkExtractor.httpGet(
                    url = "https://gh7n4xohf6qaj4awhe62dzuge40blner.lambda-url.ap-south-1.on.aws/?$qs",
                    referer = "https://zenkai.cfd/",
                    extraHeaders = mapOf(
                        "Origin" to "https://zenkai.cfd",
                        "Accept" to "application/json"
                    )
                ).orEmpty()
                if (body.isNotBlank()) {
                    val obj = JSONObject(body)
                    if (obj.optBoolean("ok", false)) {
                        val arr = obj.optJSONArray("streams")
                        buildList {
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val st = arr.optJSONObject(i) ?: continue
                                    val proxyU = st.optString("proxyUrl").trim()
                                    val rawU = st.optString("url").trim()
                                    if (proxyU.startsWith("http")) {
                                        add(proxyU to true)
                                    } else if (rawU.startsWith("http")) {
                                        add(rawU to false)
                                    }
                                }
                            }
                        }
                    } else emptyList()
                } else emptyList()
            }.getOrDefault(emptyList())
            if (fastUrls.isNotEmpty()) {
                val directHeaders = mapOf(
                    "Referer" to "$base/",
                    "Origin" to base,
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                )
                val proxyHeaders = mapOf(
                    "Referer" to "https://zenkai.cfd/",
                    "Origin" to "https://zenkai.cfd",
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                )
                return@withContext fastUrls.mapIndexed { idx, (streamUrl, isEdgeProxy) ->
                    ExtractedVideoLink(
                        source = "HDPlay4u",
                        label = when {
                            idx == 0 && isEdgeProxy -> "HDPlay4u · Multi-Audio HLS"
                            isEdgeProxy -> "HDPlay4u · Edge HLS ${idx + 1}"
                            idx == 0 -> "HDPlay4u · Multi-Audio HLS"
                            else -> "HDPlay4u · Direct HLS"
                        },
                        url = streamUrl,
                        qualityLabel = "1080p · HLS",
                        resolutionNum = 1080,
                        format = "hls",
                        headers = if (isEdgeProxy) proxyHeaders else directHeaders,
                        isSeekable = true,
                        specTag = "HLS"
                    )
                }
            }
        }
        val normalizedOverride = overridePostUrl?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
            val abs = if (raw.startsWith("/")) "$base$raw" else raw
            if (type == "tv" && abs.contains("/series/") && !abs.contains("/s-")) {
                "${abs.trimEnd('/')}/s-$sStr/ep-$eStr"
            } else abs
        }
        val candidateUrls = linkedSetOf<String>()
        if (normalizedOverride != null && normalizedOverride.startsWith("http", ignoreCase = true)) {
            candidateUrls += normalizedOverride
        } else {
            if (imdbId.startsWith("tt", ignoreCase = true)) {
                candidateUrls += if (type == "tv") "$base/series/$imdbId/s-$sStr/ep-$eStr" else "$base/watch/$imdbId"
            }
            if (!title.isNullOrBlank()) {
                val hits = searchHdPlay4uCandidates(base, title)
                val preferredHit = hits.firstOrNull { cand ->
                    if (type == "tv") cand.url.contains("/series/") else !cand.url.contains("/series/")
                } ?: hits.firstOrNull()
                val hit = preferredHit?.url
                if (!hit.isNullOrBlank()) {
                    candidateUrls += if (type == "tv" && hit.contains("/series/") && !hit.contains("/s-")) {
                        "${hit.trimEnd('/')}/s-$sStr/ep-$eStr"
                    } else hit
                }
            }
        }
        if (candidateUrls.isEmpty()) return@withContext emptyList()

        fun extractBalancedJsonObject(src: String, marker: String): String? {
            val idx = src.indexOf(marker)
            if (idx < 0) return null
            val start = src.indexOf('{', idx + marker.length)
            if (start < 0) return null
            var depth = 0
            var inStr = false
            var esc = false
            for (i in start until src.length) {
                val ch = src[i]
                if (esc) { esc = false; continue }
                if (ch == '\\' && inStr) { esc = true; continue }
                if (ch == '"') { inStr = !inStr; continue }
                if (!inStr) {
                    if (ch == '{') depth++
                    else if (ch == '}') {
                        depth--
                        if (depth == 0) return src.substring(start, i + 1)
                    }
                }
            }
            return null
        }

        val m3u8Urls = linkedSetOf<String>()
        for (pageUrl in candidateUrls) {
            val html = CloudStreamLinkExtractor.httpGet(
                url = pageUrl,
                referer = "$base/",
                extraHeaders = mapOf(
                    "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                    "Accept-Language" to "en-US,en;q=0.9",
                )
            ).orEmpty()
            if (html.isBlank()) continue

            val sealKey = Regex("""window\.__PA_SEAL_KEY__\s*=\s*"([^"]+)"""")
                .find(html)?.groupValues?.getOrNull(1) ?: "pa4u-stream-seal-v1"
            val playRaw = extractBalancedJsonObject(html, "window.__PA_PLAY__")
                ?: Regex("""window\.__PA_PLAY__\s*=\s*(\{.*?\});""", RegexOption.DOT_MATCHES_ALL)
                    .find(html)?.groupValues?.getOrNull(1)
                ?: continue
            val playJson = runCatching { JSONObject(playRaw) }.getOrNull() ?: continue

            fun unsealStr(raw: String): String {
                if (!raw.startsWith("pa!~")) return raw
                return runCatching {
                    val b64 = raw.substring(4).replace('-', '+').replace('_', '/')
                    val padded = b64 + "====".substring(0, (4 - b64.length % 4) % 4)
                    val bytes = android.util.Base64.decode(padded, android.util.Base64.DEFAULT)
                    val keyBytes = sealKey.toByteArray(Charsets.UTF_8)
                    val out = ByteArray(bytes.size)
                    for (i in bytes.indices) {
                        out[i] = (bytes[i].toInt() xor keyBytes[i % keyBytes.size].toInt()).toByte()
                    }
                    String(out, Charsets.UTF_8)
                }.getOrDefault(raw)
            }

            val streamsArr = playJson.optJSONArray("streams")
            if (streamsArr != null) {
                for (i in 0 until streamsArr.length()) {
                    val u = streamsArr.optJSONObject(i)?.optString("m3u8_url").orEmpty().trim()
                    if (u.isNotBlank()) {
                        val dec = unsealStr(u)
                        if (dec.startsWith("http")) m3u8Urls.add(dec)
                    }
                }
            }

            val itemVideo = playJson.optJSONObject("item")?.optString("video_url").orEmpty().trim()
            if (itemVideo.isNotBlank()) {
                val dec = unsealStr(itemVideo)
                if (dec.startsWith("http")) m3u8Urls.add(dec)
            }

            val kObj = playJson.optJSONObject("k")
            if (kObj != null) {
                val s = kObj.optString("s")
                val cHex = kObj.optString("c")
                val maxIter = kObj.optInt("m", 150000).coerceIn(1, 500000)
                val b64 = kObj.optString("b")
                if (s.isNotBlank() && cHex.length == 64 && b64.isNotBlank()) {
                    val target = ByteArray(32) { idx ->
                        cHex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
                    }
                    val md = java.security.MessageDigest.getInstance("SHA-256")
                    var foundNonce = -1
                    for (n in 0..maxIter) {
                        val digest = md.digest("$s$n".toByteArray(Charsets.UTF_8))
                        if (digest.contentEquals(target)) {
                            foundNonce = n
                            break
                        }
                    }
                    if (foundNonce >= 0) {
                        val secret = "f7329be5140bfa12d1865b74cb5b39a310bf83344e86a977dce89065d549f926"
                        val key = md.digest("$s:$foundNonce:$secret".toByteArray(Charsets.UTF_8))
                        val cipher = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                        val plain = ByteArray(cipher.size)
                        val counterBuf = ByteArray(key.size + 4)
                        System.arraycopy(key, 0, counterBuf, 0, key.size)
                        var counter = 0
                        var pos = 0
                        while (pos < cipher.size) {
                            counterBuf[key.size] = (counter ushr 24).toByte()
                            counterBuf[key.size + 1] = (counter ushr 16).toByte()
                            counterBuf[key.size + 2] = (counter ushr 8).toByte()
                            counterBuf[key.size + 3] = counter.toByte()
                            val block = md.digest(counterBuf)
                            val take = minOf(32, cipher.size - pos)
                            for (j in 0 until take) {
                                plain[pos + j] = (cipher[pos + j].toInt() xor block[j].toInt()).toByte()
                            }
                            pos += 32
                            counter++
                        }
                        runCatching {
                            val patches = org.json.JSONArray(String(plain, Charsets.UTF_8))
                            for (i in 0 until patches.length()) {
                                val pair = patches.optJSONArray(i) ?: continue
                                val path = pair.optJSONArray(0) ?: continue
                                val lastKey = path.optString(path.length() - 1)
                                if (lastKey == "m3u8_url" || lastKey == "video_url") {
                                    val rawVal = pair.optString(1).trim()
                                    val dec = unsealStr(rawVal)
                                    if (dec.startsWith("http")) m3u8Urls.add(dec)
                                }
                            }
                        }
                    }
                }
            }
            if (m3u8Urls.isNotEmpty()) break
        }

        val headers = mapOf(
            "Referer" to "$base/",
            "Origin" to base,
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        )
        m3u8Urls.mapIndexed { idx, streamUrl ->
            ExtractedVideoLink(
                source = "HDPlay4u",
                label = if (idx == 0) "HDPlay4u · Multi-Audio HLS" else "HDPlay4u · Server ${idx + 1}",
                url = streamUrl,
                qualityLabel = "1080p · HLS",
                resolutionNum = 1080,
                format = "hls",
                headers = headers,
                isSeekable = true,
                specTag = "HLS"
            )
        }
    }

    private fun isSupportedHost(url: String): Boolean {
        val l = url.lowercase()
        return l.contains("hubcloud.") || l.contains("vcloud.") ||
            l.contains("hubdrive.") || l.contains("hblinks.") ||
            l.contains("gdflix.") || l.contains("gdlink.") ||
            l.contains("dflinks.") || l.contains("workers.dev") ||
            l.contains("fastdlserver.") || l.contains("linksmod.") ||
            l.contains("nexdrive.") ||
            l.contains("fastdl.") || l.contains("hdstream4u.") ||
            l.contains("hubstream.") || l.contains("vidhide") ||
            l.contains("dood.") || l.contains("d000d.") || l.contains("d0o0d.") ||
            l.contains("ds2play.") || l.contains("doood.") || l.contains("dooood.") ||
            l.contains("doodstream.") || l.contains("gdmirrorbot.") || l.contains("techinmind.") ||
            l.contains("wootly.") || l.contains("videostr.") || l.contains("streameeeeee.") ||
            l.contains("streamtape.") || l.contains("gofile.") ||
            l.contains("greenmount") || l.contains("greenmotors") ||
            l.contains("gadgetsweb") || l.contains("gadgetweb") || l.contains("hubcdn.") ||
            l.contains("techyboy") || l.contains("cryptoinsights") ||
            l.contains("thenaukriadda.") || l.contains("driveseed.") ||
            l.contains("driveleech.") || l.contains("video-seed.")
    }
}
