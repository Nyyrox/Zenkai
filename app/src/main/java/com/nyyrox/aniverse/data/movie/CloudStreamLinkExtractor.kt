package com.nyyrox.aniverse.data.movie

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

internal data class ExtractedVideoLink(
    val source: String,
    val label: String,
    val url: String,
    val qualityLabel: String,
    val resolutionNum: Int,
    val format: String = "mp4",
    val headers: Map<String, String> = emptyMap(),
    val isSeekable: Boolean = true,
    val responseMs: Long = Long.MAX_VALUE,
    val sizeBytes: Long? = null,
    val sizeLabel: String? = null,
    val specTag: String = "",
    val isDownloadOnly: Boolean = false
)

internal data class PlayableProbeResult(
    val playable: List<ExtractedVideoLink>,
    val downloadableOnly: List<ExtractedVideoLink> = emptyList()
)

/**
 * Shared HTTP / Jsoup / Extractor hub adapted from CloudStream CSX extractors.
 * Resolves HubCloud, VCloud, GDFlix, HubDrive, HBLinks, FastDL, NexDrive, Pixeldrain,
 * BuzzServer, and VidHidePro/HDStream4u links into direct ExoPlayer-ready MP4/MKV/M3U8 streams.
 */
internal object CloudStreamLinkExtractor {

    private const val TAG = "CSLinkExtractor"
    private const val JSDELIVR_URLS_CONFIG_ENDPOINT =
        "https://cdn.jsdelivr.net/gh/SaurabhKaperwan/Utils@main/urls.json"
    private const val URLS_CONFIG_ENDPOINT =
        "https://raw.githubusercontent.com/SaurabhKaperwan/Utils/refs/heads/main/urls.json"
    private const val PHISHER_JSDELIVR_URLS_ENDPOINT =
        "https://cdn.jsdelivr.net/gh/phisher98/TVVVV@main/domains.json"
    private const val PHISHER_URLS_CONFIG_ENDPOINT =
        "https://raw.githubusercontent.com/phisher98/TVVVV/refs/heads/main/domains.json"

    private val KNOWN_DOMAIN_KEYS = setOf(
        "uhdmovies", "moviesdrive", "hdhub4u", "bollyflix", "vegamovies",
        "rogmovies", "hubcloud", "gdflix", "4khdhub", "moviesmod", "dudefilms"
    )

    internal fun urlsConfigEndpoints(): List<String> {
        val workerBase = com.nyyrox.aniverse.data.config.DynamicConfigManager
            .getWorkerUrl("zenkai_stream_proxy", "https://zenkai-stream-proxy.ammhfoo.workers.dev")
            .trim()
            .trimEnd('/')
        return listOfNotNull(
            workerBase.takeIf { it.startsWith("http") }?.let { "$it/api/config/urls.json" },
            JSDELIVR_URLS_CONFIG_ENDPOINT,
            URLS_CONFIG_ENDPOINT,
            PHISHER_JSDELIVR_URLS_ENDPOINT,
            PHISHER_URLS_CONFIG_ENDPOINT
        ).distinct()
    }
    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"

    private const val URL_CACHE_TTL_MS = 60 * 60 * 1000L // 1 hour

    @Volatile
    private var cachedDynamicUrls: JSONObject? = null

    @Volatile
    private var dynamicUrlsExpiresAtMs: Long = 0L

    @Volatile
    internal var workerProxyFallbackEnabled: Boolean = true

    private val client: OkHttpClient = run {
        val builder = OkHttpClient.Builder()
            .dispatcher(okhttp3.Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            })
            .dns(com.nyyrox.aniverse.player.ZenkaiPlayerEngine.dohDns)
            .cookieJar(com.lagradost.nicehttp.SharedPluginCookieJar)
            .connectTimeout(9, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
        runCatching {
            val trustAll = arrayOf<javax.net.ssl.TrustManager>(
                object : javax.net.ssl.X509TrustManager {
                    override fun checkClientTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                    override fun checkServerTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                    override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
                }
            )
            val ssl = javax.net.ssl.SSLContext.getInstance("TLS").apply {
                init(null, trustAll, java.security.SecureRandom())
            }
            builder.sslSocketFactory(ssl.socketFactory, trustAll[0] as javax.net.ssl.X509TrustManager)
            builder.hostnameVerifier { _, _ -> true }
        }
        builder.build()
    }

    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    @Volatile
    internal var sessionCookieFetcher: (suspend (String) -> Map<String, String>)? = { targetUrl ->
        val solved = com.lagradost.cloudstream3.network.CloudflareKiller.solveClearanceCookies(targetUrl)
        if (solved.isNotEmpty()) {
            mapOf(
                "Cookie" to solved.entries.joinToString("; ") { "${it.key}=${it.value}" },
                "User-Agent" to com.nyyrox.aniverse.player.StreamSniffer.TARGET_UA
            )
        } else {
            emptyMap()
        }
    }

    fun invalidateDynamicUrlCache() {
        cachedDynamicUrls = null
        dynamicUrlsExpiresAtMs = 0L
    }

    suspend fun getDynamicBaseUrl(key: String, fallback: String): String = withContext(Dispatchers.IO) {
        com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getEffectiveBaseUrl(key)?.let {
            return@withContext it
        }
        com.nyyrox.aniverse.data.config.ServerExtensionManager.getUrlOverride(key)?.let {
            return@withContext it
        }
        val now = System.currentTimeMillis()
        var cfg = cachedDynamicUrls
        if (cfg == null || now > dynamicUrlsExpiresAtMs) {
            cfg = fetchUrlsConfigJson()
            if (cfg != null) {
                cachedDynamicUrls = cfg
                dynamicUrlsExpiresAtMs = now + URL_CACHE_TTL_MS
            }
        }
        val resolved = cfg?.optString(key).orEmpty().trim().trimEnd('/')
        if (resolved.startsWith("http")) resolved else fallback.trimEnd('/')
    }

    internal fun parseNormalizedDomainMap(rawJson: String): JSONObject? {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val normalized = JSONObject()
        fun ingestObject(node: JSONObject?) {
            if (node == null) return
            val keys = node.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val rawVal = node.opt(rawKey) as? String ?: continue
                val cleanUrl = rawVal.trim().trimEnd('/')
                val lowerKey = rawKey.lowercase().trim()
                if (cleanUrl.startsWith("http", ignoreCase = true) && !cleanUrl.contains("google.com")) {
                    if (!normalized.has(lowerKey)) {
                        normalized.put(lowerKey, cleanUrl)
                    }
                }
            }
        }
        ingestObject(obj.optJSONObject("urls"))
        ingestObject(obj.optJSONObject("domains"))
        ingestObject(obj)
        val hasKnownKey = KNOWN_DOMAIN_KEYS.any { normalized.has(it) }
        return if (normalized.length() >= 3 || hasKnownKey) normalized else null
    }

    internal suspend fun fetchUrlsConfigJson(): JSONObject? = withContext(Dispatchers.IO) {
        val merged = JSONObject()
        fun mergeIntoMerged(src: JSONObject?) {
            if (src == null) return
            val keys = src.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = src.optString(k).trim().trimEnd('/')
                if (v.startsWith("http", ignoreCase = true) && !merged.has(k)) {
                    merged.put(k, v)
                }
            }
        }
        val workerEndpoint = urlsConfigEndpoints().firstOrNull { !it.contains("jsdelivr") && !it.contains("githubusercontent") }
        if (!workerEndpoint.isNullOrBlank()) {
            val workerParsed = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(3000L) {
                    httpGet(workerEndpoint)?.let { parseNormalizedDomainMap(it) }
                }
            }.getOrNull()
            mergeIntoMerged(workerParsed)
        }
        val csxParsed = listOf(JSDELIVR_URLS_CONFIG_ENDPOINT, URLS_CONFIG_ENDPOINT).firstNotNullOfOrNull { ep ->
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(4500L) {
                    httpGet(ep)?.let { parseNormalizedDomainMap(it) }
                }
            }.getOrNull()
        }
        mergeIntoMerged(csxParsed)
        val phisherParsed = listOf(PHISHER_JSDELIVR_URLS_ENDPOINT, PHISHER_URLS_CONFIG_ENDPOINT).firstNotNullOfOrNull { ep ->
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(4500L) {
                    httpGet(ep)?.let { parseNormalizedDomainMap(it) }
                }
            }.getOrNull()
        }
        mergeIntoMerged(phisherParsed)
        if (merged.length() > 0) merged else null
    }

    private suspend fun Call.awaitResponse(): Response? = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { runCatching { cancel() } }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resume(null)
            }
            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) {
                    cont.resume(response)
                } else {
                    runCatching { response.close() }
                }
            }
        })
    }

    private fun isTokenLockedHost(url: String): Boolean {
        val l = url.lowercase()
        return l.contains("hubcloud.") || l.contains("vcloud.") ||
            l.contains("gdflix.") || l.contains("gdlink.") ||
            l.contains("driveseed.") || l.contains("driveleech.") ||
            l.contains("drivebot.") || l.contains("instadl.") ||
            l.contains("busycdn.") || l.contains("fastdl.") ||
            l.contains("fastdlserver.") || l.contains("pixeldra") ||
            l.contains("gofile.") || l.contains("googleusercontent.") ||
            l.contains("workers.dev") || l.contains("video-seed.") ||
            l.contains("pages.dev") || l.contains("r2.dev") ||
            l.contains("r2.cloudflarestorage.com")
    }

    suspend fun httpGet(
        url: String,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        origin: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val cleanUrl = encodeSpaces(url)
        var cfOrForbidden = false
        val directResult = runCatching {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", CHROME_UA)
                .apply {
                    if (!referer.isNullOrBlank()) header("Referer", referer)
                    if (!origin.isNullOrBlank()) header("Origin", origin)
                    extraHeaders.forEach { (k, v) -> header(k, v) }
                }
                .build()
            client.newCall(req).awaitResponse()?.use { resp ->
                if (resp.isSuccessful) {
                    resp.body.string()
                } else {
                    if (resp.code in listOf(403, 429, 503)) cfOrForbidden = true
                    null
                }
            }
        }.getOrNull()
        if (!directResult.isNullOrBlank()) return@withContext directResult

        // Retry with Cloudflare clearance cookies from WebView before any proxy fallback
        if (cfOrForbidden) {
            val cfHeaders = runCatching { sessionCookieFetcher?.invoke(cleanUrl) }.getOrNull().orEmpty()
            if (cfHeaders.isNotEmpty()) {
                val retried = runCatching {
                    val req = Request.Builder()
                        .url(cleanUrl)
                        .header("User-Agent", cfHeaders["User-Agent"] ?: com.nyyrox.aniverse.player.StreamSniffer.TARGET_UA)
                        .apply {
                            if (!referer.isNullOrBlank()) header("Referer", referer)
                            if (!origin.isNullOrBlank()) header("Origin", origin)
                            extraHeaders.forEach { (k, v) -> header(k, v) }
                            cfHeaders["Cookie"]?.takeIf { it.isNotBlank() }?.let { header("Cookie", it) }
                        }
                        .build()
                    client.newCall(req).awaitResponse()?.use { resp ->
                        if (resp.isSuccessful) resp.body.string() else null
                    }
                }.getOrNull()
                if (!retried.isNullOrBlank()) return@withContext retried
            }
        }

        if (workerProxyFallbackEnabled &&
            extraHeaders.isEmpty() &&
            cleanUrl.startsWith("http") &&
            !isTokenLockedHost(cleanUrl) &&
            !cleanUrl.contains("/api/config/urls.json", ignoreCase = true)
        ) {
            val workerBase = com.nyyrox.aniverse.data.config.DynamicConfigManager
                .getWorkerUrl("zenkai_stream_proxy", "https://zenkai-stream-proxy.ammhfoo.workers.dev")
                .trim()
                .trimEnd('/')
            if (workerBase.startsWith("http")) {
                return@withContext runCatching {
                    val proxied = "$workerBase/proxy?url=${java.net.URLEncoder.encode(cleanUrl, "UTF-8")}" +
                        if (!referer.isNullOrBlank()) "&referer=${java.net.URLEncoder.encode(referer, "UTF-8")}" else ""
                    val req = Request.Builder()
                        .url(proxied)
                        .header("User-Agent", CHROME_UA)
                        .build()
                    client.newCall(req).awaitResponse()?.use { resp ->
                        if (resp.isSuccessful) resp.body.string() else null
                    }
                }.getOrNull()
            }
        }
        null
    }

    suspend fun httpPostJson(
        url: String,
        jsonBody: String,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        origin: String? = null
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(encodeSpaces(url))
                .post(body)
                .header("User-Agent", CHROME_UA)
                .header("Content-Type", "application/json")
                .apply {
                    if (!referer.isNullOrBlank()) header("Referer", referer)
                    if (!origin.isNullOrBlank()) header("Origin", origin)
                    extraHeaders.forEach { (k, v) -> header(k, v) }
                }
                .build()
            client.newCall(req).awaitResponse()?.use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            }
        }.getOrNull()
    }

    suspend fun resolveRedirectLocation(url: String, referer: String? = null): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(encodeSpaces(url))
                .header("User-Agent", CHROME_UA)
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .build()
            noRedirectClient.newCall(req).awaitResponse()?.use { resp ->
                resp.header("Location")?.trim()?.takeIf { it.startsWith("http") }
            }
        }.getOrNull()
    }

    suspend fun resolveFinalUrl(url: String, referer: String? = null): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(encodeSpaces(url))
                .header("User-Agent", CHROME_UA)
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .build()
            client.newCall(req).awaitResponse()?.use { resp ->
                resp.request.url.toString().takeIf { it.startsWith("http") }
            }
        }.getOrNull()
    }

    internal fun unwrapRedirectWrapperUrl(rawUrl: String): String {
        var current = rawUrl.trim()
        repeat(3) {
            val lower = current.lowercase()
            val pathOnly = lower.substringBefore("?")
            // Never unwrap HLS/stream proxy URLs (e.g. api.movenerds.space/api/proxy/master.m3u8?url=...&headers=...&sig=...)
            if (lower.contains("/api/proxy/") ||
                lower.contains("/proxy/") ||
                pathOnly.endsWith(".m3u8") ||
                (lower.contains("headers=") && lower.contains("sig="))
            ) {
                return current
            }
            val isKnownWrapper = lower.contains("video-seed.") ||
                lower.contains("fastdl-one.") ||
                lower.contains("pages.dev/") ||
                lower.contains("instadl.") ||
                lower.contains("pixel.") ||
                Regex("""[?&](?:url|link)=https?%3a|[?&](?:url|link)=https?://""", RegexOption.IGNORE_CASE).containsMatchIn(lower)
            if (!isKnownWrapper) return current
            val query = runCatching { URI(current).rawQuery.orEmpty() }.getOrDefault("")
            val paramVal = query.split("&")
                .firstOrNull { it.startsWith("url=", true) || it.startsWith("link=", true) }
                ?.substringAfter("=")
                ?.let { rawVal ->
                    runCatching { java.net.URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
                }
                ?.trim()
                ?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: return current
            if (paramVal == current) return current
            current = paramVal
        }
        return current
    }

    internal fun extractCoreTitleHeadline(candidateTitle: String): String {
        val cleaned = candidateTitle.trim().replace(Regex("""\[[^\]]*]"""), " ")
        var stripped = cleaned
        repeat(3) {
            val next = stripped.replace(
                Regex(
                    """^\s*(?:download|netflix|amazon\s+prime(?:\s+video)?|prime\s+video|disney\s*\+?|hotstar|jio\s*cinema|k-?drama|korean|hindi\s+dubbed|dual\s+audio|multi\s+audio|sonyliv|zee5|viki|apple\s+tv\+?)\b[\s:|\-–—]*""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            ).trim()
            if (next.isBlank() || next == stripped) return@repeat
            stripped = next
        }
        val effective = stripped.ifBlank { cleaned }
        val head = effective.split(
            Regex(
                """\s*(?:\((?:19\d{2}|20\d{2}|s\d+|season\b|tv\s*series|web\s*series|hindi|english|dual|multi|org)|\b(?:19\d{2}|20\d{2})\b|\b(?:s\d+\s*[-–]?\s*s?\d*|season\s*\d+)\b|\b(?:480p|720p|1080p|1440p|2160p|4k|8k|uhd|fhd|hd)\b|\b(?:hindi|english|tamil|telugu|malayalam|kannada|punjabi|bengali|marathi|korean|japanese|chinese|spanish|dual\s*audio|multi\s*audio|audio|dubbed|subbed|esub|esubs|msub|msubs)\b|\b(?:web-?dl|webrip|bluray|bdrip|brrip|hdrip|dvdrip|hdcam|hdts|camrip|predvd|telesync|nf|amzn|dsnp|hotstar|jio|zee5|sonyliv|mxplayer|complete|uncut|unrated|extended|directors?\s*cut|hevc|x264|x265|10bit|aac|ddp?5\.?1|atmos)\b|\[)""",
                RegexOption.IGNORE_CASE
            ),
            limit = 2
        ).firstOrNull()?.trim().orEmpty()
        return head.ifBlank { effective }.ifBlank { candidateTitle }
    }

    fun canHandleUrl(lower: String): Boolean {
        return lower.contains("driveseed.") || lower.contains("driveleech.") ||
            lower.contains("thenaukriadda.") || lower.contains("video-seed.") ||
            lower.contains("fastdl-one.") || lower.contains("hubcloud.") || lower.contains("vcloud.") ||
            lower.contains("gdflix.") || lower.contains("gdlink.") ||
            lower.contains("fastdlserver.") || lower.contains("linksmod.") ||
            lower.contains("hubdrive.") || lower.contains("hblinks.") ||
            lower.contains("nexdrive.") || lower.contains("fastdl.") ||
            lower.contains("hdstream4u.") || lower.contains("hubstream.") ||
            lower.contains("vidhide") || lower.contains("dhtpre.") ||
            lower.contains("peytonepre.") || lower.contains("ryderjet.") ||
            lower.contains("callistanise.") || lower.contains("earnvids.") ||
            lower.contains("minochinos.") || lower.contains("filemoon.") ||
            lower.contains("moonmov.") || lower.contains("streamwish.") ||
            lower.contains("wishfast.") || lower.contains("awish.") ||
            lower.contains("sfastwish.") || lower.contains("flaswish.") ||
            lower.contains("strwish.") || lower.contains("obeywish.") ||
            lower.contains("cdnwish.") || lower.contains("playerwish.") ||
            lower.contains("emturbovid.") || lower.contains("lulustream.") ||
            lower.contains("luluvdo.") || lower.contains("luluvid.") ||
            lower.contains("filesim.") || lower.contains("files.im") ||
            lower.contains("vidmoly.") || lower.contains("mixdrop.") ||
            lower.contains("mxdrop.") || lower.contains("mdy48tn97.") ||
            lower.contains("voe.") || lower.contains("dood.") ||
            lower.contains("d000d.") || lower.contains("d0o0d.") ||
            lower.contains("ds2play.") || lower.contains("doood.") ||
            lower.contains("dooood.") || lower.contains("doodstream.") ||
            lower.contains("doodapi.") || lower.contains("doodcdn.") ||
            lower.contains("myvidplay.") || lower.contains("gdmirrorbot.") ||
            lower.contains("techinmind.") || lower.contains("wootly.") ||
            lower.contains("videostr.") || lower.contains("streameeeeee.") ||
            lower.contains("streamtape.") || (lower.contains("gofile.") && !lower.contains("/download/")) ||
            lower.contains("hubcdn.") || lower.contains("instadl.") ||
            lower.contains("fuckingfast.") || lower.contains("dflinks.") ||
            (lower.contains("pixeldra") && !lower.contains("/api/file/")) ||
            lower.contains("mp4upload.") || lower.contains("streamsb.") ||
            lower.contains("sbembed.") || lower.contains("lvturbo.") ||
            lower.contains("sbspeed.") || lower.contains("sbfast.") ||
            lower.contains("krakenfiles.") || lower.contains("dailymotion.") ||
            lower.contains("dai.ly") || lower.contains("megaup.") ||
            lower.contains("hydrax.") || lower.contains("abyss.") ||
            lower.contains("abysscdn.") || lower.contains("iamcdn.") ||
            lower.contains("playhydrax.") || lower.contains("neocdn.") ||
            lower.contains("neocloud.") || lower.contains("vidsrc.") ||
            lower.contains("cloudnestra.") || lower.contains("filelions.") ||
            lower.contains("swhoi.") || lower.contains("embedwish.") ||
            lower.contains("vidstack.") || lower.contains("p2pstream.") ||
            lower.contains("donghuaplanet.") || lower.contains("donghuaword.") ||
            lower.contains("donghuaworld.") || lower.contains("rumble.") ||
            lower.contains("bysedikamoum.") || lower.contains("f75s.") ||
            lower.contains("byse.") || lower.contains("vidara.") ||
            lower.contains("goodstream.") || lower.contains("uqload.") ||
            lower.contains("upstream.") || lower.contains("sendvid.") ||
            lower.contains("ok.ru") || lower.contains("odnoklassniki.") ||
            lower.contains("sibnet.") || lower.contains("rpmshare.") ||
            lower.contains("streamp2p.") || lower.contains("upns.") ||
            lower.contains("vidguard.") || lower.contains("listeamed.") ||
            lower.contains("vembed.") || lower.contains("megacloud.") ||
            lower.contains("rabbitstream.") || lower.contains("dokicloud.") ||
            lower.contains("greenmount") || lower.contains("greenmotors") ||
            lower.contains("techyboy") || lower.contains("cryptoinsights") ||
            lower.contains("gadgetsweb") || lower.contains("gadgetweb")
    }

    suspend fun extractAny(
        sourceName: String,
        rawUrl: String,
        referer: String = "",
        depth: Int = 0,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = "",
        extractorHint: String? = null,
        includeDownloadOnlyArchives: Boolean = false
    ): List<ExtractedVideoLink> {
        val url = unwrapRedirectWrapperUrl(rawUrl)
        if (!url.startsWith("http") || depth > 4) return emptyList()
        if (isNonDownloadableJunk(url)) return emptyList()
        val urlIsArchive = isArchiveFileUrl(url)
        if (urlIsArchive && !includeDownloadOnlyArchives) return emptyList()

        val lower = url.lowercase()
        return when {
            urlIsArchive && includeDownloadOnlyArchives -> {
                val q = parseResolutionOrNull(url)
                    ?: resolutionHint
                    ?: inferResolutionFromSize(sizeHint?.first)
                    ?: 1080
                val bytesFromUrl = extractBytesParam(url)
                val effBytes = sizeHint?.first ?: bytesFromUrl
                val effLabel = sizeHint?.second ?: effBytes?.let { formatBytes(it) }
                val arcFmt = inferArchiveFormat(url)
                listOf(
                    ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName (${formatQualityLabel(q)} ${arcFmt.uppercase()})",
                        url = encodeSpaces(url),
                        qualityLabel = formatQualityLabel(q),
                        resolutionNum = q,
                        format = arcFmt,
                        headers = if (referer.isNotBlank()) mapOf("Referer" to referer, "User-Agent" to CHROME_UA) else mapOf("User-Agent" to CHROME_UA),
                        sizeBytes = effBytes,
                        sizeLabel = effLabel,
                        specTag = specHint,
                        isDownloadOnly = true
                    )
                )
            }
            isDirectVideoUrl(lower) -> {
                val q = parseResolutionOrNull(url)
                    ?: resolutionHint
                    ?: inferResolutionFromSize(sizeHint?.first)
                    ?: 1080
                val bytesFromUrl = extractBytesParam(url)
                val effBytes = sizeHint?.first ?: bytesFromUrl
                val effLabel = sizeHint?.second ?: effBytes?.let { formatBytes(it) }
                listOf(
                    ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName (${formatQualityLabel(q)})",
                        url = encodeSpaces(url),
                        qualityLabel = formatQualityLabel(q),
                        resolutionNum = q,
                        format = inferFormat(url),
                        headers = if (referer.isNotBlank()) mapOf("Referer" to referer, "User-Agent" to CHROME_UA) else mapOf("User-Agent" to CHROME_UA),
                        sizeBytes = effBytes,
                        sizeLabel = effLabel,
                        specTag = specHint
                    )
                )
            }
            lower.contains("driveseed.") || lower.contains("driveleech.") ->
                extractDriveSeedOrLeech(sourceName, url, referer, resolutionHint, sizeHint, specHint, includeDownloadOnlyArchives)
            lower.contains("thenaukriadda.") -> {
                val unmasked = bypassUhdRedirect(url, referer)
                if (!unmasked.isNullOrBlank() && unmasked != url) {
                    extractAny(sourceName, unmasked, url, depth + 1, resolutionHint, sizeHint, specHint, extractorHint, includeDownloadOnlyArchives)
                } else {
                    emptyList()
                }
            }
            lower.contains("video-seed.") ->
                extractInstantDlRedirect(sourceName, url, referer, "", resolutionHint, sizeHint, specHint)
            lower.contains("hubcloud.") || lower.contains("vcloud.") ->
                extractHubCloud(sourceName, url, resolutionHint, sizeHint, specHint, includeDownloadOnlyArchives = includeDownloadOnlyArchives)
            lower.contains("gdflix.") || lower.contains("gdlink.") ->
                extractGdFlix(sourceName, url, resolutionHint, sizeHint, specHint, includeDownloadOnlyArchives)
            lower.contains("fastdlserver.") -> {
                val loc = resolveRedirectLocation(url, referer) ?: resolveFinalUrl(url, referer)
                if (!loc.isNullOrBlank() && loc != url) {
                    extractAny(sourceName, loc, url, depth + 1, resolutionHint, sizeHint, specHint, extractorHint, includeDownloadOnlyArchives)
                } else emptyList()
            }
            lower.contains("linksmod.") -> {
                val html = kotlinx.coroutines.withTimeoutOrNull(7000L) { httpGet(url, referer) } ?: return emptyList()
                val doc = Jsoup.parse(html, url)
                val anchors = doc.select("a[href]")
                    .map { it.attr("abs:href") }
                    .filter { href ->
                        href.startsWith("http") &&
                            !href.contains("linksmod.", true) &&
                            !isArchiveOrJunk(href) &&
                            (href.contains("gofile.", true) || href.contains("pixeldra", true) ||
                                href.contains("gdflix.", true) || href.contains("hubcloud.", true) ||
                                href.contains("streamtape.", true) || href.contains("workers.dev", true) ||
                                isDirectVideoUrl(href.lowercase()))
                    }
                    .distinct()
                    .take(5)
                coroutineScope {
                    anchors.map { aUrl ->
                        async {
                            kotlinx.coroutines.withTimeoutOrNull(11000L) {
                                extractAny(sourceName, aUrl, url, depth + 1, resolutionHint, sizeHint, specHint)
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                }
            }
            lower.contains("hubdrive.") -> {
                val html = kotlinx.coroutines.withTimeoutOrNull(6500L) { httpGet(url, referer) } ?: return emptyList()
                val doc = Jsoup.parse(html, url)
                val titleText = doc.select("div.card-header, h4, h5, title").text()
                val res = parseResolutionOrNull(titleText) ?: resolutionHint
                val sz = parseSizeInfo(titleText) ?: sizeHint
                val sp = extractSpecTag(titleText).ifBlank { specHint }
                val next = doc.selectFirst("a[href*='hubcloud.'], a[href*='gdflix.'], a.btn-success1[href], a:contains(HubCloud)[href], a:contains(Direct)[href]")
                    ?.attr("abs:href")
                if (!next.isNullOrBlank()) extractAny(sourceName, next, url, depth + 1, res, sz, sp) else emptyList()
            }
            lower.contains("hblinks.") -> {
                val html = kotlinx.coroutines.withTimeoutOrNull(8500L) { httpGet(url, referer) } ?: return emptyList()
                val doc = Jsoup.parse(html, url)
                val anchors = doc.select("div#primary a[href], div.entry-content a[href], a[href*='hubcloud.'], a[href*='vcloud.'], a[href*='hubdrive.'], a[href*='gdflix.'], a.btn[href]")
                    .map { it.attr("abs:href") }
                    .filter { it.startsWith("http") && !it.contains("hblinks.", true) && !isArchiveOrJunk(it) }
                    .distinct()
                    .take(8)
                coroutineScope {
                    anchors.map { aUrl ->
                        async {
                            kotlinx.coroutines.withTimeoutOrNull(15000L) {
                                extractAny(sourceName, aUrl, url, depth + 1, resolutionHint, sizeHint, specHint)
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                }
            }
            lower.contains("nexdrive.") || lower.contains("fastdl.") ->
                extractFastDlOrNexDrive(sourceName, url, depth, resolutionHint, sizeHint, specHint)
            lower.contains("hdstream4u.") || lower.contains("hubstream.") || lower.contains("vidhide") ||
                lower.contains("dhtpre.") || lower.contains("peytonepre.") || lower.contains("ryderjet.") ||
                lower.contains("callistanise.") || lower.contains("earnvids.") || lower.contains("minochinos.") ||
                lower.contains("filemoon.") || lower.contains("moonmov.") ||
                lower.contains("streamwish.") || lower.contains("wishfast.") || lower.contains("awish.") ||
                lower.contains("sfastwish.") || lower.contains("flaswish.") || lower.contains("strwish.") ||
                lower.contains("obeywish.") || lower.contains("cdnwish.") || lower.contains("playerwish.") ||
                lower.contains("swhoi.") || lower.contains("embedwish.") ||
                lower.contains("emturbovid.") || lower.contains("lulustream.") || lower.contains("luluvdo.") ||
                lower.contains("luluvid.") || lower.contains("filesim.") || lower.contains("files.im") ||
                lower.contains("vidmoly.") || lower.contains("filelions.") ||
                lower.contains("upstream.") || lower.contains("vtbe.") ||
                lower.contains("goodstream.") || lower.contains("bysedikamoum.") || lower.contains("f75s.") ||
                lower.contains("sendvid.") || lower.contains("uqload.") ||
                lower.contains("byse.") || lower.contains("vidara.") ||
                lower.contains("vidguard.") || lower.contains("listeamed.") ||
                lower.contains("vembed.") ->
                extractVidHidePacked(sourceName, url, resolutionHint, specHint, referer)
            lower.contains("vidstack.") || lower.contains("p2pstream.") ||
                lower.contains("rpmshare.") || lower.contains("streamp2p.") || lower.contains("upns.") ->
                extractVidStack(sourceName, url, referer, resolutionHint, specHint)
            lower.contains("rumble.") || lower.contains("donghuaplanet.") || lower.contains("donghuaworld.") ->
                extractRumbleLike(sourceName, url, referer, resolutionHint, specHint)
            lower.contains("hydrax.") || lower.contains("abyss.") ||
                lower.contains("abysscdn.") || lower.contains("iamcdn.") ||
                lower.contains("playhydrax.") ->
                extractHydraXOrAbyss(sourceName, url, referer, resolutionHint, specHint)
            lower.contains("neocdn.") || lower.contains("neocloud.") ->
                extractNeoCdn(sourceName, url, referer, resolutionHint, specHint)
            lower.contains("vidsrc.") || lower.contains("cloudnestra.") ->
                extractVidSrc(sourceName, url, referer, resolutionHint, specHint)
            lower.contains("ok.ru") || lower.contains("odnoklassniki.") ->
                extractOkRu(sourceName, url, referer, resolutionHint, specHint)
            lower.contains("sibnet.") ->
                extractSibNet(sourceName, url, referer, resolutionHint, specHint)
            lower.contains("megacloud.") || lower.contains("rabbitstream.") || lower.contains("dokicloud.") ->
                extractVidHidePacked(sourceName, url, resolutionHint, specHint, referer)
            lower.contains("mixdrop.") || lower.contains("mxdrop.") || lower.contains("mdy48tn97.") ->
                extractMixDrop(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("voe.") ->
                extractVoe(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("mp4upload.") ->
                extractMp4Upload(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("streamsb.") || lower.contains("sbembed.") || lower.contains("lvturbo.") ||
                lower.contains("sbspeed.") || lower.contains("sbfast.") ->
                extractStreamSB(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("krakenfiles.") ->
                extractKrakenFiles(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("dailymotion.") || lower.contains("dai.ly") ->
                extractDailymotion(sourceName, url, resolutionHint, specHint)
            lower.contains("megaup.") ->
                extractMegaUp(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("pixeldra") ->
                extractPixelDrainDirect(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("dood.") || lower.contains("d000d.") || lower.contains("d0o0d.") ||
                lower.contains("ds2play.") || lower.contains("doood.") || lower.contains("dooood.") ||
                lower.contains("doodstream.") || lower.contains("doodapi.") || lower.contains("doodcdn.") ||
                lower.contains("myvidplay.") ->
                extractDoodStream(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("gdmirrorbot.") || lower.contains("techinmind.") ->
                extractGdMirrorBot(sourceName, url, referer, depth, resolutionHint, sizeHint, specHint)
            lower.contains("wootly.") ->
                extractWootly(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("videostr.") || lower.contains("streameeeeee.") ->
                extractVideostr(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("streamtape.") -> extractStreamTape(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("gofile.") && !lower.contains("/download/") -> extractGoFile(sourceName, url, resolutionHint ?: 1080, specHint = specHint)
            lower.contains("hubcdn.") -> extractHubCdn(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("instadl.") -> extractInstantDlRedirect(sourceName, url, referer, "", resolutionHint, sizeHint, specHint)
            lower.contains("drivebot.") -> {
                val direct = extractWorkerBotDirectUrl(url, referer)
                if (!direct.isNullOrBlank() && !isArchiveOrJunk(direct)) {
                    val q = parseResolutionOrNull(direct)
                        ?: resolutionHint
                        ?: inferResolutionFromSize(sizeHint?.first)
                        ?: 1080
                    listOf(
                        ExtractedVideoLink(
                            source = sourceName,
                            label = "$sourceName · ${formatQualityLabel(q)} (WorkerBot)",
                            url = encodeSpaces(direct),
                            qualityLabel = formatQualityLabel(q),
                            resolutionNum = q,
                            format = inferFormat(direct),
                            headers = mapOf("User-Agent" to CHROME_UA),
                            isSeekable = true,
                            sizeBytes = sizeHint?.first,
                            sizeLabel = sizeHint?.second,
                            specTag = specHint
                        )
                    )
                } else emptyList()
            }
            lower.contains("fuckingfast.") -> extractBuzzServer(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("dflinks.") -> extractDudeFilmsLinks(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("workers.dev") && !lower.contains("?id=") -> {
                if (lower.contains("moviesdrive") || lower.contains("graph.")) {
                    extractDudeFilmsLinks(sourceName, url, referer, resolutionHint, sizeHint, specHint)
                } else {
                    val q = parseResolutionOrNull(url)
                        ?: resolutionHint
                        ?: inferResolutionFromSize(sizeHint?.first)
                        ?: 1080
                    val bytesFromUrl = extractBytesParam(url)
                    val effBytes = sizeHint?.first ?: bytesFromUrl
                    val effLabel = sizeHint?.second ?: effBytes?.let { formatBytes(it) }
                    listOf(
                        ExtractedVideoLink(
                            source = sourceName,
                            label = "$sourceName (${formatQualityLabel(q)})",
                            url = encodeSpaces(url),
                            qualityLabel = formatQualityLabel(q),
                            resolutionNum = q,
                            format = inferFormat(url),
                            headers = mapOf("User-Agent" to CHROME_UA),
                            isSeekable = true,
                            sizeBytes = effBytes,
                            sizeLabel = effLabel,
                            specTag = specHint
                        )
                    )
                }
            }
            lower.contains("greenmount") || lower.contains("greenmotors") || lower.contains("techyboy") || lower.contains("cryptoinsights") || lower.contains("gadgetsweb") || lower.contains("gadgetweb") -> {
                val unmasked = decodeRedirectLinks(url)
                if (unmasked.startsWith("http") && unmasked != url) {
                    extractAny(sourceName, unmasked, url, depth + 1, resolutionHint, sizeHint, specHint)
                } else emptyList()
            }
            else -> dispatchByExtractorHint(extractorHint, sourceName, url, referer, resolutionHint, sizeHint, specHint)
        }
    }

    private suspend fun dispatchByExtractorHint(
        extractorHint: String?,
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        sizeHint: Pair<Long, String>?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val h = extractorHint?.trim()?.lowercase().orEmpty()
        if (h.isBlank()) return emptyList()
        return when {
            h.contains("vidstack") || h.contains("p2pstream") ->
                extractVidStack(sourceName, url, referer, resolutionHint, specHint)
            h.contains("streamwish") || h.contains("vidhide") || h.contains("filemoon") ||
                h.contains("emturbovid") || h.contains("lulu") || h.contains("streamhub") ->
                extractVidHidePacked(sourceName, url, resolutionHint, specHint, referer)
            h.contains("okru") -> extractOkRu(sourceName, url, referer, resolutionHint, specHint)
            h.contains("rumble") -> extractRumbleLike(sourceName, url, referer, resolutionHint, specHint)
            h.contains("hydrax") || h.contains("abyss") -> extractHydraXOrAbyss(sourceName, url, referer, resolutionHint, specHint)
            h.contains("neocdn") -> extractNeoCdn(sourceName, url, referer, resolutionHint, specHint)
            h.contains("vidsrc") -> extractVidSrc(sourceName, url, referer, resolutionHint, specHint)
            h.contains("dailymotion") -> extractDailymotion(sourceName, url, resolutionHint, specHint)
            h.contains("mp4upload") -> extractMp4Upload(sourceName, url, resolutionHint, sizeHint, specHint)
            h.contains("mixdrop") -> extractMixDrop(sourceName, url, resolutionHint, sizeHint, specHint)
            h.contains("streamtape") -> extractStreamTape(sourceName, url, resolutionHint, sizeHint, specHint)
            h.contains("streamsb") -> extractStreamSB(sourceName, url, resolutionHint, sizeHint, specHint)
            h.contains("voe") -> extractVoe(sourceName, url, resolutionHint, sizeHint, specHint)
            else -> emptyList()
        }
    }

    private suspend fun validatePixeldrainFile(pBase: String, fileId: String): Pair<Long?, String?>? {
        if (fileId.isBlank()) return null
        val infoRaw = kotlinx.coroutines.withTimeoutOrNull(2500L) {
            httpGet("$pBase/api/file/$fileId/info")
        } ?: return null
        return runCatching {
            val obj = JSONObject(infoRaw)
            if (obj.has("success") && !obj.optBoolean("success", true)) return null
            val name = obj.optString("name").takeIf { it.isNotBlank() }
            val sz = obj.optLong("size", 0L).takeIf { it > 0L }
            sz to name
        }.getOrNull()
    }

    private suspend fun extractBuzzServer(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(3500L) { httpGet(url) } ?: return emptyList()
        val relOrAbs = Regex("""window\.open\(\s*['"]([^'"]+/dl/[^'"]*)['"]|location\.href\s*=\s*['"]([^'"]+/dl/[^'"]*)['"]""")
            .find(html)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } } ?: return emptyList()
        val origin = baseOrigin(url)
        val dlUrl = if (relOrAbs.startsWith("http")) relOrAbs else origin.trimEnd('/') + "/" + relOrAbs.trimStart('/')
        val res = resolutionHint ?: inferResolutionFromSize(sizeHint?.first) ?: 720
        val qLabel = formatQualityLabel(res)
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · $qLabel (BuzzServer)",
                url = encodeSpaces(dlUrl),
                qualityLabel = qLabel,
                resolutionNum = res,
                format = "mkv",
                headers = mapOf("Referer" to url, "User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = sizeHint?.first,
                sizeLabel = sizeHint?.second,
                specTag = specHint
            )
        )
    }

    private suspend fun extractHubCdn(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(5500L) { httpGet(url) } ?: return emptyList()
        val reurl = Regex("""var\s+reurl\s*=\s*["']([^"']+)["']""").find(html)?.groupValues?.get(1)
        if (!reurl.isNullOrBlank() && reurl.contains("?r=")) {
            val decoded = b64Decode(reurl.substringAfter("?r=").substringBefore("&")).trim()
            val direct = if (decoded.contains("link=")) {
                runCatching {
                    java.net.URLDecoder.decode(decoded.substringAfter("link=").substringBefore("&"), "UTF-8")
                }.getOrElse { decoded.substringAfter("link=") }
            } else {
                decoded
            }
            if (direct.startsWith("http") && !isArchiveOrJunk(direct)) {
                val q = parseResolutionOrNull(direct)
                    ?: parseResolutionOrNull(url)
                    ?: resolutionHint
                    ?: inferResolutionFromSize(sizeHint?.first)
                    ?: 480
                return listOf(
                    ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName · ${formatQualityLabel(q)} (R2 Direct)",
                        url = encodeSpaces(direct),
                        qualityLabel = formatQualityLabel(q),
                        resolutionNum = q,
                        format = inferFormat(direct),
                        headers = mapOf("User-Agent" to CHROME_UA),
                        isSeekable = true,
                        sizeBytes = sizeHint?.first,
                        sizeLabel = sizeHint?.second,
                        specTag = specHint
                    )
                )
            }
        }
        val unmasked = decodeRedirectLinks(url)
        return if (unmasked.startsWith("http") && unmasked != url) {
            extractAny(sourceName, unmasked, url, 1, resolutionHint, sizeHint, specHint)
        } else {
            emptyList()
        }
    }

    private suspend fun extractDudeFilmsLinks(
        sourceName: String,
        url: String,
        referer: String = "",
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> = coroutineScope {
        val decodedIdUrl = Regex("""[?&]id=([^&]+)""").find(url)?.groupValues?.get(1)?.let { enc ->
            val rawDec = b64Decode(runCatching { java.net.URLDecoder.decode(enc, "UTF-8") }.getOrDefault(enc))
            rawDec.takeIf { it.startsWith("http", ignoreCase = true) }
        }
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
            httpGet(url, referer.ifBlank { null })
        }
        val doc = html?.let { Jsoup.parse(it, url) }
        val targets = doc?.select("a[href]")
            ?.map { it.attr("abs:href").trim() to it.text().trim() }
            ?.filter { (href, txt) ->
                val l = href.lowercase()
                href.startsWith("http") &&
                    !l.contains("filebee") &&
                    !l.contains("t.me/") &&
                    !isArchiveOrJunk(href) &&
                    (l.contains("workers.dev") ||
                        l.contains("gdlink.") ||
                        l.contains("gdflix.") ||
                        l.contains("hubcloud.") ||
                        l.contains("vcloud.") ||
                        l.contains("hubdrive.") ||
                        l.contains("hubcdn.") ||
                        l.contains("fastdl.") ||
                        l.contains("driveseed.") ||
                        l.contains("pixeldra") ||
                        l.contains("gofile.") ||
                        txt.contains("Worker", ignoreCase = true) ||
                        txt.contains("HubCloud", ignoreCase = true) ||
                        txt.contains("Google Drive", ignoreCase = true))
            }
            ?.distinctBy { it.first }
            ?.take(6)
            .orEmpty()

        val extractedFromAnchors = targets.map { (targetUrl, _) ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    extractAny(
                        sourceName = sourceName,
                        rawUrl = targetUrl,
                        referer = url,
                        depth = 1,
                        resolutionHint = resolutionHint,
                        sizeHint = sizeHint,
                        specHint = specHint
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
        if (extractedFromAnchors.isNotEmpty()) return@coroutineScope extractedFromAnchors

        val fallbackUrls = buildList {
            if (!html.isNullOrBlank()) {
                doc?.select("video source[src], video[src], iframe[src]")?.forEach { el ->
                    val src = el.attr("abs:src").trim()
                    if (src.startsWith("http") && !src.contains("dflinks.", true)) add(src)
                }
                Regex("""https?://[^"'\s<>\\]*(?:video-downloads\.googleusercontent\.com|workers\.dev|\.m3u8|\.mp4|\.mkv)[^"'\s<>\\]*""")
                    .findAll(html)
                    .map { it.value.replace("\\/", "/") }
                    .forEach { add(it) }
            }
            if (!decodedIdUrl.isNullOrBlank()) {
                if (decodedIdUrl.contains("photos.app.goo.gl", true) || decodedIdUrl.contains("photos.google.com", true)) {
                    val gpHtml = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(decodedIdUrl) }
                    if (!gpHtml.isNullOrBlank()) {
                        Regex("""https://[^"'\s<>\\]*(?:video-downloads\.googleusercontent\.com|lh3\.googleusercontent\.com/[^"'\s<>\\]+=m(?:37|22|18|dv))[^"'\s<>\\]*""")
                            .findAll(gpHtml)
                            .map { it.value.replace("\\u003d", "=").replace("\\/", "/") }
                            .forEach { add(it) }
                    }
                } else {
                    add(decodedIdUrl)
                }
            }
        }.distinct().take(4)

        fallbackUrls.map { u ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(10000L) {
                    extractAny(
                        sourceName = sourceName,
                        rawUrl = u,
                        referer = url,
                        depth = 1,
                        resolutionHint = resolutionHint,
                        sizeHint = sizeHint,
                        specHint = specHint
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    private suspend fun extractInstantDlRedirect(
        sourceName: String,
        url: String,
        referer: String = "",
        fileNameHint: String = "",
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val urlBytes = extractBytesParam(url)
        val effSizeBytes = sizeHint?.first ?: urlBytes
        val effSizeLabel = sizeHint?.second ?: urlBytes?.let { formatBytes(it) }
        val rawUrlParam = unwrapRedirectWrapperUrl(url).takeIf { it != url }
        val finalUrl = if (!rawUrlParam.isNullOrBlank()) {
            rawUrlParam
        } else {
            val directLoc = resolveRedirectLocation(url, referer.ifBlank { null })
            when {
                !directLoc.isNullOrBlank() && (directLoc.contains("url=") || directLoc.contains("link=") || isDirectVideoUrl(directLoc.lowercase()) || directLoc.contains("googleusercontent.com") || directLoc.contains("r2.")) -> directLoc
                else -> resolveFinalUrl(url, referer.ifBlank { null }) ?: directLoc ?: url
            }
        }
        val unwrappedFinal = unwrapRedirectWrapperUrl(finalUrl)
        var direct = when {
            unwrappedFinal != finalUrl && unwrappedFinal.startsWith("http") -> unwrappedFinal
            finalUrl != url && (isDirectVideoUrl(finalUrl.lowercase()) || finalUrl.contains("googleusercontent.com") || finalUrl.contains("r2.") || finalUrl.contains("instadl.")) -> finalUrl
            else -> ""
        }
        if (direct.isBlank() && (url.contains("busycdn.", true) || url.contains("instadl.", true))) {
            val probed = runCatching {
                val req = Request.Builder()
                    .url(encodeSpaces(unwrappedFinal))
                    .header("User-Agent", CHROME_UA)
                    .header("Range", "bytes=0-63")
                    .header("Accept-Encoding", "identity")
                    .apply { if (referer.isNotBlank()) header("Referer", referer) }
                    .build()
                client.newCall(req).awaitResponse()?.use { resp ->
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    if (resp.isSuccessful && !ct.contains("text/html") && !ct.contains("application/xhtml")) {
                        unwrapRedirectWrapperUrl(resp.request.url.toString()).takeIf { it.startsWith("http") }
                    } else null
                }
            }.getOrNull()
            if (!probed.isNullOrBlank()) direct = probed
        }
        if (direct.isBlank()) return emptyList()
        if (isArchiveOrJunk(direct)) return emptyList()
        val q = parseResolutionOrNull(fileNameHint)
            ?: resolutionHint
            ?: parseResolutionOrNull(direct)
            ?: inferResolutionFromSize(effSizeBytes)
            ?: 720
        val effSpec = extractSpecTag(fileNameHint).ifBlank { specHint }
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (Instant)",
                url = encodeSpaces(direct),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = if (fileNameHint.contains(".mkv", true)) "mkv" else inferFormat(fileNameHint.ifBlank { direct }),
                headers = mapOf("User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = effSizeBytes,
                sizeLabel = effSizeLabel,
                specTag = effSpec
            )
        )
    }

    internal fun parseThenaukriaddaGoCookieUrl(html: String): Pair<String, Pair<String, String>>? {
        val unescaped = html.replace("\\/", "/")
        val goUrl = Regex("""["']([^"']*[?&](?:lp_go|go)=[^"']+)["']""")
            .find(unescaped)?.groupValues?.get(1)?.trim() ?: return null
        val scMatch = Regex("""sc\(\s*["']([^"']+)["']\s*,\s*["']([^"']+)["']""")
            .find(unescaped) ?: return null
        return goUrl to (scMatch.groupValues[1] to scMatch.groupValues[2])
    }

    internal fun parseDriveSeedRedirectPath(html: String): String? {
        val unescaped = html.replace("\\/", "/")
        return Regex("""window\.location\.replace\(\s*["']([^"']+)["']\s*\)""")
            .find(unescaped)?.groupValues?.get(1)?.trim()
            ?: Regex("""location\.replace\(\s*["']([^"']+)["']\s*\)""")
                .find(unescaped)?.groupValues?.get(1)?.trim()
    }

    suspend fun bypassUhdRedirect(url: String, referer: String? = null): String? = withContext(Dispatchers.IO) {
        val lUrl = url.lowercase()
        if (lUrl.contains("driveseed.") || lUrl.contains("driveleech.") || lUrl.contains("hubcloud.") || lUrl.contains("vcloud.") || lUrl.contains("gdflix.")) {
            return@withContext url
        }
        val cookieMap = linkedMapOf<String, String>()
        fun absorbCookies(resp: Response) {
            resp.headers("Set-Cookie").forEach { raw ->
                val nv = raw.substringBefore(";").trim()
                val eq = nv.indexOf('=')
                if (eq > 0) cookieMap[nv.substring(0, eq).trim()] = nv.substring(eq + 1).trim()
            }
        }
        fun cookieHeader(): String? = if (cookieMap.isEmpty()) null else cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }

        suspend fun requestPage(
            targetUrl: String,
            ref: String?,
            postForm: Map<String, String>? = null
        ): Pair<String, String>? {
            val req = Request.Builder()
                .url(encodeSpaces(targetUrl))
                .header("User-Agent", CHROME_UA)
                .apply {
                    if (!ref.isNullOrBlank()) header("Referer", ref)
                    cookieHeader()?.let { header("Cookie", it) }
                    if (postForm != null) {
                        val fb = okhttp3.FormBody.Builder()
                        postForm.forEach { (k, v) -> fb.add(k, v) }
                        post(fb.build())
                        baseOrigin(targetUrl).takeIf { it.isNotBlank() }?.let { header("Origin", it) }
                    }
                }
                .build()
            return client.newCall(req).awaitResponse()?.use { resp ->
                absorbCookies(resp)
                if (!resp.isSuccessful) return@use null
                resp.request.url.toString() to resp.body.string()
            }
        }

        // First try fast direct cookie-chain (thenaukriadda _lp_http/_lp_http2 -> lp_go -> driveseed, and generic hrefli form#landing)
        var current = requestPage(url, referer) ?: return@withContext null
        repeat(5) {
            val (curUrl, html) = current
            // Check direct JS redirect (e.g. window.location.replace("https://driveseed.org/r?key=..."))
            val directReplace = parseDriveSeedRedirectPath(html)
            if (!directReplace.isNullOrBlank() && directReplace != "/404") {
                val resolved = if (directReplace.startsWith("http")) directReplace else baseOrigin(curUrl).trimEnd('/') + "/" + directReplace.trimStart('/')
                if (resolved.contains("driveseed.") || resolved.contains("driveleech.") || resolved.contains("hubcloud.") || resolved.contains("gdflix.")) {
                    return@withContext resolved
                }
                if (resolved != curUrl && !resolved.endsWith("/1080p-uhd/", true)) {
                    current = requestPage(resolved, curUrl) ?: return@withContext null
                    return@repeat
                }
            }
            // Check meta refresh
            val metaRefresh = Jsoup.parse(html, curUrl).selectFirst("meta[http-equiv=refresh]")
                ?.attr("content")?.substringAfter("url=", "")?.trim()
            if (!metaRefresh.isNullOrBlank() && metaRefresh.startsWith("http")) {
                val nextPage = requestPage(metaRefresh, curUrl) ?: return@withContext null
                val nextReplace = parseDriveSeedRedirectPath(nextPage.second)
                if (!nextReplace.isNullOrBlank() && nextReplace != "/404") {
                    return@withContext if (nextReplace.startsWith("http")) nextReplace else baseOrigin(nextPage.first).trimEnd('/') + "/" + nextReplace.trimStart('/')
                }
                return@withContext metaRefresh
            }
            // Check thenaukriadda lp_go + sc(cookie, value)
            val goPair = parseThenaukriaddaGoCookieUrl(html)
            if (goPair != null) {
                val (goRawUrl, ck) = goPair
                cookieMap[ck.first] = ck.second
                val absGoUrl = if (goRawUrl.startsWith("http")) goRawUrl else baseOrigin(curUrl).trimEnd('/') + "/" + goRawUrl.trimStart('/')
                current = requestPage(absGoUrl, curUrl) ?: return@withContext null
                return@repeat
            }
            val doc = Jsoup.parse(html, curUrl)
            // Check generic CSX hrefli ?go=skToken pattern
            val skToken = doc.selectFirst("script:containsData(?go=)")?.data()
                ?.substringAfter("?go=", "")?.substringBefore("\"", "")?.substringBefore("'", "")?.trim()
            val wp2 = doc.select("form#landing input[name=_wp_http2], form input[name=_wp_http2]").attr("value")
            if (!skToken.isNullOrBlank() && wp2.isNotBlank()) {
                cookieMap[skToken] = wp2
                current = requestPage("${baseOrigin(curUrl)}?go=$skToken", curUrl) ?: return@withContext null
                return@repeat
            }
            // Check auto-submit landing form (_lp_http, _lp_http2, _wp_http, form#landing)
            val form = doc.selectFirst("form#landing") ?: doc.selectFirst("form:has(input[name~=_lp_|_wp_])") ?: doc.selectFirst("form")
            if (form != null) {
                val formAction = form.attr("abs:action").ifBlank { form.attr("action") }.let { act ->
                    when {
                        act.startsWith("http") -> act
                        act.isNotBlank() -> baseOrigin(curUrl).trimEnd('/') + "/" + act.trimStart('/')
                        else -> curUrl
                    }
                }
                val formData = linkedMapOf<String, String>()
                form.select("input[name]").forEach { inp ->
                    val k = inp.attr("name").trim()
                    if (k.isNotBlank()) formData[k] = inp.attr("value")
                }
                if (formData.isNotEmpty()) {
                    current = requestPage(formAction, curUrl, formData) ?: return@withContext null
                    return@repeat
                }
            }
            return@withContext null
        }
        null
    }

    suspend fun extractDriveSeedOrLeech(
        sourceName: String,
        url: String,
        referer: String = "",
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = "",
        includeDownloadOnlyArchives: Boolean = false
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        runCatching {
            val base = baseOrigin(url).ifBlank { "https://driveseed.org" }
            var pageUrl = url
            var html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                httpGet(pageUrl, referer = referer.ifBlank { "$base/" })
                    ?: httpGet(pageUrl, referer = "$base/")
            } ?: return@withContext emptyList()

            repeat(2) {
                if (!pageUrl.contains("r?key=", ignoreCase = true) && html.contains("list-group-item")) return@repeat
                val metaPath = Jsoup.parse(html, pageUrl).selectFirst("meta[http-equiv=refresh]")
                    ?.attr("content")?.substringAfter("url=", "")?.trim()?.takeIf { it.isNotBlank() }
                val redirPath = parseDriveSeedRedirectPath(html) ?: metaPath
                if (!redirPath.isNullOrBlank() && redirPath != "/404") {
                    val curBase = baseOrigin(pageUrl).ifBlank { base }
                    pageUrl = if (redirPath.startsWith("http")) redirPath else "$curBase/${redirPath.trimStart('/')}"
                    html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                        httpGet(pageUrl, referer = url)
                    } ?: return@withContext emptyList()
                }
            }

            val doc = Jsoup.parse(html, pageUrl)
            val fileName = doc.select("ul > li.list-group-item:contains(Name)")
                .text().substringAfter("Name :", "").ifBlank { doc.title() }.trim()
            val fileSizeText = doc.select("ul > li.list-group-item:contains(Size)")
                .text().substringAfter("Size :", "").trim()
            val parsedSize = parseSizeInfo(fileSizeText.ifBlank { fileName }) ?: sizeHint
            val q = parseResolutionOrNull(fileName)
                ?: resolutionHint
                ?: inferResolutionFromSize(parsedSize?.first)
                ?: 1080
            val qLabel = formatQualityLabel(q)
            val effSpec = extractSpecTag(fileName).ifBlank { specHint }
            val extFmt = if (fileName.contains(".mkv", true)) "mkv" else inferFormat(fileName.ifBlank { pageUrl })

            fun allowExtractedUrl(candidate: String): Boolean =
                candidate.startsWith("http") &&
                    !isNonDownloadableJunk(candidate) &&
                    (includeDownloadOnlyArchives || !isArchiveFileUrl(candidate))

            fun makeLink(directUrl: String, mirrorTag: String, seekable: Boolean = true, hdrs: Map<String, String> = mapOf("User-Agent" to CHROME_UA)): ExtractedVideoLink {
                val isArc = isArchiveFileUrl(directUrl) || isArchiveFileUrl(fileName)
                val finalFmt = when {
                    isArc -> inferArchiveFormat("$fileName $directUrl")
                    directUrl.contains(".mkv", true) || fileName.contains(".mkv", true) -> "mkv"
                    else -> extFmt
                }
                return ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · $qLabel ($mirrorTag)",
                    url = encodeSpaces(directUrl),
                    qualityLabel = qLabel,
                    resolutionNum = q,
                    format = finalFmt,
                    headers = hdrs,
                    isSeekable = seekable,
                    sizeBytes = parsedSize?.first,
                    sizeLabel = parsedSize?.second,
                    specTag = effSpec,
                    isDownloadOnly = isArc
                )
            }

            val anchors = doc.select("div.text-center > a[href], a.btn[href]")
            coroutineScope {
                anchors.map { a ->
                    async {
                        val txt = a.text().trim()
                        val href = a.attr("abs:href").ifBlank {
                            val raw = a.attr("href").trim()
                            if (raw.startsWith("http")) raw else "$base/${raw.trimStart('/')}"
                        }
                        if (!href.startsWith("http")) return@async emptyList<ExtractedVideoLink>()
                        when {
                            txt.contains("Cloud Download", ignoreCase = true) -> {
                                if (!allowExtractedUrl(href)) emptyList() else listOf(makeLink(href, "Cloud", seekable = true))
                            }
                            txt.contains("Instant Download", ignoreCase = true) -> {
                                kotlinx.coroutines.withTimeoutOrNull(7500L) {
                                    extractInstantDlRedirect(sourceName, href, pageUrl, fileName, q, parsedSize, effSpec)
                                }.orEmpty()
                            }
                            txt.contains("Direct Links", ignoreCase = true) -> {
                                listOf("1", "2").map { t ->
                                    async {
                                        kotlinx.coroutines.withTimeoutOrNull(6500L) {
                                            val cfHtml = httpGet("$href?type=$t", referer = pageUrl) ?: return@withTimeoutOrNull emptyList()
                                            Jsoup.parse(cfHtml, href).select("a.btn-success[href]")
                                                .map { it.attr("abs:href") }
                                                .filter { allowExtractedUrl(it) }
                                                .map { makeLink(it, "CF Direct", seekable = true) }
                                        }.orEmpty()
                                    }
                                }.awaitAll().flatten()
                            }
                            txt.contains("Resume Cloud", ignoreCase = true) -> {
                                kotlinx.coroutines.withTimeoutOrNull(6500L) {
                                    val rcHtml = httpGet(href, referer = pageUrl) ?: return@withTimeoutOrNull emptyList()
                                    val rcUrl = Jsoup.parse(rcHtml, href).selectFirst("a.btn-success[href]")?.attr("abs:href").orEmpty()
                                    if (allowExtractedUrl(rcUrl)) listOf(makeLink(rcUrl, "ResumeCloud", seekable = true)) else emptyList()
                                }.orEmpty()
                            }
                            txt.contains("Resume Worker Bot", ignoreCase = true) -> {
                                val directBot = extractWorkerBotDirectUrl(href, pageUrl)
                                if (!directBot.isNullOrBlank() && allowExtractedUrl(directBot)) {
                                    listOf(makeLink(directBot, "WorkerBot", seekable = true))
                                } else emptyList()
                            }
                            txt.contains("gofile", ignoreCase = true) || href.contains("gofile.", ignoreCase = true) -> {
                                extractGoFile(sourceName, href, q, fileName, effSpec)
                            }
                            else -> emptyList()
                        }
                    }
                }.awaitAll().flatten().distinctBy { it.url }
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun fastRaceHtml(primaryUrl: String, fallbackUrl: String?, referer: String? = null): Pair<String, String>? {
        val alt = fallbackUrl?.takeIf { it.isNotBlank() && !it.equals(primaryUrl, ignoreCase = true) }
            ?: return httpGet(primaryUrl, referer)?.let { primaryUrl to it }
        // Try dynamic urls.json mirror FIRST since provider short-links often point to deprecated domains that time out
        val altHtml = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(alt, referer) }
        if (!altHtml.isNullOrBlank()) return alt to altHtml
        val primHtml = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(primaryUrl, referer) }
        return if (!primHtml.isNullOrBlank()) primaryUrl to primHtml else null
    }

    private suspend fun extractWorkerBotDirectUrl(url: String, referer: String? = null): String? {
        return kotlinx.coroutines.withTimeoutOrNull(8500L) {
            var phpsessid = ""
            val botGetReq = Request.Builder()
                .url(encodeSpaces(url))
                .header("User-Agent", CHROME_UA)
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .build()
            val botHtml = client.newCall(botGetReq).awaitResponse()?.use { resp ->
                resp.headers("Set-Cookie").firstOrNull { it.contains("PHPSESSID=", true) }
                    ?.substringAfter("PHPSESSID=", "")?.substringBefore(";")
                    ?.let { phpsessid = it.trim() }
                if (resp.isSuccessful) resp.body.string() else null
            } ?: return@withTimeoutOrNull null
            val token = Regex("""formData\.append\(\s*['"]token['"]\s*,\s*['"]([a-f0-9]+)['"]\s*\)""")
                .find(botHtml)?.groupValues?.get(1) ?: return@withTimeoutOrNull null
            val pathId = Regex("""fetch\(\s*['"]/download\?id=([^'"]+)['"]""")
                .find(botHtml)?.groupValues?.get(1)
                ?: Regex("""[?&]id=([^&]+)""").find(url)?.groupValues?.get(1)
                ?: return@withTimeoutOrNull null
            val botBase = url.substringBefore("/download").ifBlank { baseOrigin(url) }
            val postBody = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart("token", token).build()
            val postReq = Request.Builder()
                .url("$botBase/download?id=$pathId")
                .post(postBody)
                .header("User-Agent", CHROME_UA)
                .header("Accept", "*/*")
                .header("Origin", botBase)
                .header("Referer", url)
                .apply { if (phpsessid.isNotBlank()) header("Cookie", "PHPSESSID=$phpsessid") }
                .build()
            val jsonRaw = client.newCall(postReq).awaitResponse()?.use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            } ?: return@withTimeoutOrNull null
            JSONObject(jsonRaw).optString("url").trim().takeIf { it.startsWith("http") }
        }
    }

    internal fun parseHubCloudSearchRecoverParams(html: String, targetUrl: String): Pair<String, String>? {
        val qJs = Regex("""(?:const|let|var)\s+Q_INITIAL\s*=\s*['"]([^'"]+)['"]""").find(html)?.groupValues?.get(1)?.trim().orEmpty()
        val acJs = Regex("""(?:const|let|var)\s+FROM_AC_TOKEN\s*=\s*['"]([^'"]+)['"]""").find(html)?.groupValues?.get(1)?.trim().orEmpty()
        val acParam = Regex("""[?&]from_ac=([^&]+)""").find(targetUrl)?.groupValues?.get(1)?.let {
            runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
        }.orEmpty()
        val qParam = Regex("""[?&]q=([^&]+)""").find(targetUrl)?.groupValues?.get(1)?.let { raw ->
            val urlDec = runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            b64Decode(urlDec).takeIf { decoded ->
                decoded.isNotBlank() && decoded.count { it.isLetterOrDigit() || it.isWhitespace() || it in ".-_" } >= (decoded.length * 0.7)
            } ?: urlDec
        }.orEmpty()
        val q = qJs.ifBlank { qParam }.trim()
        val ac = acJs.ifBlank { acParam }.trim()
        return if (q.isNotBlank() && ac.isNotBlank()) q to ac else null
    }

    internal data class HubCloudRecoverHit(val url: String, val fileName: String)

    internal fun parseHubCloudSearchRecoverHits(rawJson: String, resolutionHint: Int?): List<HubCloudRecoverHit> {
        val hitsArr = runCatching { JSONObject(rawJson).optJSONArray("hits") }.getOrNull() ?: return emptyList()
        val all = buildList {
            for (i in 0 until hitsArr.length()) {
                val obj = hitsArr.optJSONObject(i) ?: continue
                val hitUrl = obj.optString("url").trim()
                if (!hitUrl.startsWith("http") || hitUrl.contains("search-recover.php", ignoreCase = true)) continue
                val name = obj.optString("file_name").trim()
                add(HubCloudRecoverHit(url = hitUrl, fileName = name))
            }
        }.distinctBy { it.url }
        if (all.isEmpty()) return emptyList()
        if (resolutionHint != null) {
            val matching = all.filter { hit ->
                val res = parseResolutionOrNull(hit.fileName)
                res == resolutionHint
            }
            if (matching.isNotEmpty()) return matching.take(2)
        }
        return all.sortedByDescending { parseResolutionOrNull(it.fileName) ?: 0 }.take(2)
    }

    suspend fun extractHubCloud(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = "",
        depth: Int = 0,
        includeDownloadOnlyArchives: Boolean = false
    ): List<ExtractedVideoLink> {
        return try {
            val origBase = baseOrigin(url)
            val key = if (url.contains("vcloud", ignoreCase = true)) "vcloud" else "hubcloud"
            val latestBase = getDynamicBaseUrl(key, origBase)
            val altUrl = if (origBase.isNotBlank() && !origBase.equals(latestBase, ignoreCase = true)) {
                url.replaceFirst(origBase, latestBase)
            } else {
                url
            }

            val raced = fastRaceHtml(url, altUrl) ?: return emptyList()
            val effectiveTarget = raced.first
            val step1Html = raced.second
            val effectiveBase = baseOrigin(effectiveTarget).ifBlank { latestBase }

            if (effectiveTarget.contains("search-recover.php", ignoreCase = true) && depth < 2) {
                val params = parseHubCloudSearchRecoverParams(step1Html, effectiveTarget) ?: return emptyList()
                val searchEndpoint = effectiveTarget.substringBefore("?") +
                    "?api=search&q=${java.net.URLEncoder.encode(params.first, "UTF-8")}" +
                    "&page=1&from_ac=${java.net.URLEncoder.encode(params.second, "UTF-8")}"
                val searchJson = kotlinx.coroutines.withTimeoutOrNull(6500L) {
                    httpGet(searchEndpoint, referer = effectiveTarget, extraHeaders = mapOf("Accept" to "application/json"))
                } ?: return emptyList()
                val hits = parseHubCloudSearchRecoverHits(searchJson, resolutionHint)
                if (hits.isEmpty()) return emptyList()
                return coroutineScope {
                    hits.map { hit ->
                        async {
                            val hitRes = parseResolutionOrNull(hit.fileName) ?: resolutionHint
                            val hitSpec = extractSpecTag(hit.fileName).ifBlank { specHint }
                            extractHubCloud(
                                sourceName = sourceName,
                                url = hit.url,
                                resolutionHint = hitRes,
                                sizeHint = sizeHint,
                                specHint = hitSpec,
                                depth = depth + 1
                            )
                        }
                    }.awaitAll().flatten().distinctBy { it.url }
                }
            }

            val step1Doc = Jsoup.parse(step1Html, effectiveTarget)

            var step2Url = if (effectiveTarget.contains("/video/", ignoreCase = true)) {
                step1Doc.selectFirst("div.vd > center > a, div.vd a[href]")?.attr("href").orEmpty()
            } else {
                val scripts = step1Doc.select("script").joinToString("\n") { it.data() + it.html() }
                if (effectiveTarget.contains("vcloud", ignoreCase = true)) {
                    val m2 = Regex("""var\s+url\s*=\s*atob\s*\(\s*atob\s*\(\s*['"]([^'"]+)['"]\s*\)\s*\)""").find(scripts)
                    val m1 = Regex("""var\s+url\s*=\s*atob\s*\(\s*['"]([^'"]+)['"]\s*\)""").find(scripts)
                    m2?.groupValues?.get(1)?.let { b64Decode(b64Decode(it)) }
                        ?: m1?.groupValues?.get(1)?.let { b64Decode(it) }
                        ?: Regex("""var\s+url\s*=\s*['"]([^'"]+)['"]""").find(scripts)?.groupValues?.get(1).orEmpty()
                } else {
                    Regex("""var\s+url\s*=\s*['"]([^'"]+)['"]""").find(scripts)?.groupValues?.get(1).orEmpty()
                }
            }
            if (step2Url.isBlank()) {
                step2Url = step1Doc.selectFirst("a#download[href], a.btn-primary[href], a[href*='?token=']")?.attr("abs:href").orEmpty()
            }

            if (step2Url.isBlank()) return emptyList()
            if (!step2Url.startsWith("http")) {
                step2Url = effectiveBase.trimEnd('/') + "/" + step2Url.trimStart('/')
            }

            val step2Html = kotlinx.coroutines.withTimeoutOrNull(5500L) { httpGet(step2Url, referer = effectiveTarget) } ?: return emptyList()
            val step2Doc = Jsoup.parse(step2Html, step2Url)
            val headerTitle = step2Doc.select("div.card-header").text().trim()
            val sizeNodeText = step2Doc.select("i#size, span#size").text().trim()
            val parsedSize = parseSizeInfo(sizeNodeText.ifBlank { headerTitle }) ?: sizeHint
            val qualityNum = parseResolutionOrNull(headerTitle)
                ?: resolutionHint
                ?: parseResolutionOrNull(step2Url)
                ?: inferResolutionFromSize(parsedSize?.first)
                ?: 1080
            val qualityLabel = formatQualityLabel(qualityNum)
            val fileSpecTag = extractSpecTag(headerTitle).ifBlank { specHint }

            val anchors = step2Doc.select("h2 a.btn[href], a.btn[href], a#download[href]")
            val headerIsArchive = isArchiveFileUrl(headerTitle)
            val resolvedLists = coroutineScope {
                anchors.map { a ->
                    async {
                        val text = a.text().trim()
                        val href = a.attr("abs:href").ifBlank { a.attr("href") }.trim()
                        if (href.isBlank() || !href.startsWith("http") || isNonDownloadableJunk(href)) return@async emptyList<ExtractedVideoLink>()
                        val btnSize = parseSizeInfo(text) ?: parsedSize
                        val mirrorLinks = mutableListOf<ExtractedVideoLink>()
                        val isZipBtn = text.contains("ZipDisk", ignoreCase = true) || isArchiveFileUrl(href) || isArchiveFileUrl(text)

                        when {
                            isZipBtn -> {
                                val arcFmt = inferArchiveFormat("$headerTitle $href $text")
                                mirrorLinks += ExtractedVideoLink(
                                    source = sourceName,
                                    label = "$sourceName · $qualityLabel (${text.ifBlank { arcFmt.uppercase() }})",
                                    url = encodeSpaces(href),
                                    qualityLabel = qualityLabel,
                                    resolutionNum = qualityNum,
                                    format = arcFmt,
                                    headers = mapOf("Referer" to step2Url, "User-Agent" to CHROME_UA),
                                    isSeekable = true,
                                    sizeBytes = btnSize?.first,
                                    sizeLabel = btnSize?.second,
                                    specTag = fileSpecTag,
                                    isDownloadOnly = true
                                )
                            }
                            text.contains("FSL", ignoreCase = true) ||
                                text.contains("Mega Server", ignoreCase = true) ||
                                text.contains("Download File", ignoreCase = true) ||
                                text.contains("Direct", ignoreCase = true) -> {
                                val isArc = isArchiveFileUrl(href) || headerIsArchive
                                if (includeDownloadOnlyArchives || !isArc) {
                                    val isDirectCloud = href.contains("r2.cloudflarestorage.com", true) ||
                                        href.contains("r2.dev", true) ||
                                        href.contains("workers.dev", true)
                                    val hdrs = if (isDirectCloud) {
                                        mapOf("User-Agent" to CHROME_UA)
                                    } else {
                                        mapOf("Referer" to step2Url, "User-Agent" to CHROME_UA)
                                    }
                                    mirrorLinks += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel ($text)",
                                        url = encodeSpaces(href),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = if (isArc) inferArchiveFormat("$headerTitle $href") else inferFormat(href.ifBlank { headerTitle }),
                                        headers = hdrs,
                                        isSeekable = true,
                                        sizeBytes = btnSize?.first,
                                        sizeLabel = btnSize?.second,
                                        specTag = fileSpecTag,
                                        isDownloadOnly = isArc
                                    )
                                }
                            }
                            href.contains("pixeldra", ignoreCase = true) ||
                                text.contains("Pixeldrain", ignoreCase = true) ||
                                text.contains("PixelServer", ignoreCase = true) -> {
                                val pxl = Regex("""var\s+pxl\s*=\s*["']([^"']+)["']""").find(step2Html)?.groupValues?.get(1) ?: href
                                val pBase = baseOrigin(pxl).ifBlank { "https://pixeldrain.dev" }
                                val fileId = pxl.substringAfterLast("/").substringBefore("?").trim()
                                val verified = validatePixeldrainFile(pBase, fileId)
                                if (verified != null) {
                                    val pSizeBytes = verified.first ?: btnSize?.first
                                    val pSizeLabel = pSizeBytes?.let { formatBytes(it) } ?: btnSize?.second
                                    val pName = verified.second.orEmpty()
                                    val effQ = parseResolutionOrNull(pName) ?: qualityNum
                                    val effQLabel = formatQualityLabel(effQ)
                                    val effSpec = extractSpecTag(pName).ifBlank { fileSpecTag }
                                    val finalPxl = if (pxl.contains("/api/file/", true)) pxl else "$pBase/api/file/$fileId"
                                    mirrorLinks += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $effQLabel (Pixeldrain)",
                                        url = encodeSpaces(finalPxl),
                                        qualityLabel = effQLabel,
                                        resolutionNum = effQ,
                                        format = inferFormat(pName.ifBlank { headerTitle }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = pSizeBytes,
                                        sizeLabel = pSizeLabel,
                                        specTag = effSpec
                                    )
                                }
                            }
                            text.contains("Buzz", ignoreCase = true) || href.contains("fuckingfast.", ignoreCase = true) -> {
                                mirrorLinks += extractBuzzServer(sourceName, href, qualityNum, btnSize, fileSpecTag)
                            }
                            text.contains("10Gbps", ignoreCase = true) ||
                                href.contains("pixel.hubcloud", ignoreCase = true) ||
                                href.contains("gpdl", ignoreCase = true) -> {
                                var current = href
                                var ref = step2Url
                                var resolvedNonHtml = current.contains("r2.", true) || current.contains("googleusercontent", true)
                                for (hop in 0 until 4) {
                                    val nextLoc = resolveRedirectLocation(current, ref) ?: run {
                                        val hopHtml = kotlinx.coroutines.withTimeoutOrNull(3000L) { httpGet(current, ref) }
                                        if (!hopHtml.isNullOrBlank()) {
                                            Regex("""window\.location(?:\.href)?\s*=\s*['"]([^'"]+)['"]|location\.replace\(['"]([^'"]+)['"]\)|var\s+(?:url|link)\s*=\s*['"]([^'"]+)['"]|<a[^>]+href=['"](https?://[^'"]+(?:r2\.|googleusercontent\.com|\.mkv|\.mp4)[^'"]*)['"]""")
                                                .find(hopHtml)?.let { mr ->
                                                    mr.groupValues[1].ifBlank { mr.groupValues[2] }.ifBlank { mr.groupValues[3] }.ifBlank { mr.groupValues[4] }
                                                }?.takeIf { it.startsWith("http") }
                                        } else null
                                    } ?: break
                                    ref = current
                                    current = nextLoc
                                    if (current.contains("link=") || current.contains("googleusercontent") || current.contains("r2.", true) ||
                                        isDirectVideoUrl(current.lowercase())
                                    ) {
                                        resolvedNonHtml = true
                                        break
                                    }
                                }
                                val rawClean = unwrapRedirectWrapperUrl(current)
                                val cleanLink = rawClean.trim()
                                val stillHtmlWorker = cleanLink.contains("pixel.hubcloud", true) ||
                                    (cleanLink.contains("workers.dev", true) && cleanLink.contains("?id="))
                                val isArcClean = isArchiveFileUrl(cleanLink) || headerIsArchive
                                if (cleanLink.startsWith("http") && cleanLink != href && !stillHtmlWorker && resolvedNonHtml &&
                                    !isNonDownloadableJunk(cleanLink) && (includeDownloadOnlyArchives || !isArcClean)
                                ) {
                                    mirrorLinks += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel (10Gbps Direct)",
                                        url = encodeSpaces(cleanLink),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = if (isArcClean) inferArchiveFormat("$headerTitle $cleanLink") else inferFormat(headerTitle.ifBlank { cleanLink }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = btnSize?.first,
                                        sizeLabel = btnSize?.second,
                                        specTag = fileSpecTag,
                                        isDownloadOnly = isArcClean
                                    )
                                }
                            }
                        }
                        mirrorLinks
                    }
                }.awaitAll().flatten()
            }
            resolvedLists.distinctBy { it.url }
        } catch (e: Exception) {
            Log.w(TAG, "HubCloud extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    suspend fun extractGdFlix(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = "",
        includeDownloadOnlyArchives: Boolean = false
    ): List<ExtractedVideoLink> = coroutineScope {
        try {
            val origBase = baseOrigin(url)
            val latestBase = getDynamicBaseUrl("gdflix", origBase)
            val altUrl = if (origBase.isNotBlank() && !origBase.equals(latestBase, ignoreCase = true)) {
                url.replaceFirst(origBase, latestBase)
            } else {
                null
            }

            // Try dynamic latestBase FIRST (e.g. new10.gdflix.io instead of timing out 12s on gdflix.dev)
            val pair = fastRaceHtml(url, altUrl) ?: return@coroutineScope emptyList()
            val targetUrl = pair.first
            val html = pair.second

            val effectiveBase = baseOrigin(targetUrl).ifBlank { latestBase }
            val doc = Jsoup.parse(html, targetUrl)
            val rawNameLi = doc.select("ul > li.list-group-item:contains(Name)").text()
                .replace(Regex("""(?i)^.*?\bName\s*:\s*"""), "").trim()
            val metaDesc = doc.selectFirst("meta[property=og:description], meta[property=og:title]")
                ?.attr("content").orEmpty().trim()
            val fileName = rawNameLi.ifBlank { metaDesc }.ifBlank { doc.title() }
            val sizeText = doc.select("ul > li.list-group-item:contains(Size)").text()
                .replace(Regex("""(?i)^.*?\bSize\s*:\s*"""), "").trim()
            val parsedFileSize = parseSizeInfo(sizeText.ifBlank { fileName }) ?: sizeHint
            val qualityNum = parseResolutionOrNull(fileName)
                ?: resolutionHint
                ?: parseResolutionOrNull(targetUrl)
                ?: inferResolutionFromSize(parsedFileSize?.first)
                ?: 720
            val qualityLabel = formatQualityLabel(qualityNum)
            val fileSpecTag = extractSpecTag(fileName).ifBlank { specHint }

            val anchors = doc.select("div.text-center a[href], a.btn[href]")
            val linkLists = anchors.map { a ->
                async {
                    kotlinx.coroutines.withTimeoutOrNull(15000L) {
                        val text = a.text().trim()
                        val href = a.attr("href").trim()
                        if (href.isBlank()) return@withTimeoutOrNull emptyList()
                        val absHref = if (href.startsWith("http")) href else effectiveBase.trimEnd('/') + "/" + href.trimStart('/')
                        val bytesFromLink = extractBytesParam(absHref)
                        val effBytes = parsedFileSize?.first ?: bytesFromLink
                        val effSizeLabel = parsedFileSize?.second ?: bytesFromLink?.let { formatBytes(it) }
                        val localResults = mutableListOf<ExtractedVideoLink>()

                        when {
                            text.contains("CLOUD DOWNLOAD", ignoreCase = true) ||
                                text.contains("[R2]", ignoreCase = true) -> {
                                val resolvedUrl = verifyGdFlixDirectUrl(absHref, targetUrl)
                                if (!resolvedUrl.isNullOrBlank()) {
                                    val isArc = isArchiveFileUrl(resolvedUrl) || isArchiveFileUrl(fileName)
                                    localResults += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel (R2 Cloud)",
                                        url = encodeSpaces(resolvedUrl),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = if (isArc) inferArchiveFormat("$fileName $resolvedUrl") else inferFormat(fileName.ifBlank { resolvedUrl }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = effBytes,
                                        sizeLabel = effSizeLabel,
                                        specTag = fileSpecTag,
                                        isDownloadOnly = isArc
                                    )
                                }
                            }
                            text.contains("FSL", ignoreCase = true) ||
                                text.contains("DIRECT DL", ignoreCase = true) ||
                                text.contains("DIRECT SERVER", ignoreCase = true) -> {
                                val resolvedUrl = verifyGdFlixDirectUrl(absHref, targetUrl)
                                if (!resolvedUrl.isNullOrBlank()) {
                                    val isArc = isArchiveFileUrl(resolvedUrl) || isArchiveFileUrl(fileName)
                                    localResults += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel ($text)",
                                        url = encodeSpaces(resolvedUrl),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = if (isArc) inferArchiveFormat("$fileName $resolvedUrl") else inferFormat(fileName.ifBlank { resolvedUrl }),
                                        headers = mapOf("Referer" to targetUrl, "User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = effBytes,
                                        sizeLabel = effSizeLabel,
                                        specTag = fileSpecTag,
                                        isDownloadOnly = isArc
                                    )
                                }
                            }
                            text.contains("Instant DL", ignoreCase = true) || absHref.contains("instadl.", ignoreCase = true) -> {
                                val unwrappedDirect = unwrapRedirectWrapperUrl(absHref)
                                val isArc = isArchiveFileUrl(unwrappedDirect) || isArchiveFileUrl(fileName)
                                if (unwrappedDirect != absHref && unwrappedDirect.startsWith("http") &&
                                    !isNonDownloadableJunk(unwrappedDirect) && (includeDownloadOnlyArchives || !isArc)
                                ) {
                                    localResults += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel (Instant)",
                                        url = encodeSpaces(unwrappedDirect),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = if (isArc) inferArchiveFormat("$fileName $unwrappedDirect") else inferFormat(fileName.ifBlank { unwrappedDirect }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = effBytes,
                                        sizeLabel = effSizeLabel,
                                        specTag = fileSpecTag,
                                        isDownloadOnly = isArc
                                    )
                                } else {
                                    localResults += extractInstantDlRedirect(
                                        sourceName = sourceName,
                                        url = absHref,
                                        referer = targetUrl,
                                        fileNameHint = fileName,
                                        resolutionHint = qualityNum,
                                        sizeHint = if (effBytes != null && effSizeLabel != null) effBytes to effSizeLabel else parsedFileSize,
                                        specHint = fileSpecTag
                                    )
                                }
                            }
                            absHref.contains("pixeldra", ignoreCase = true) || text.contains("PixelDrain", ignoreCase = true) -> {
                                val pBase = baseOrigin(absHref).ifBlank { "https://pixeldrain.dev" }
                                val fileId = absHref.substringAfterLast("/").substringBefore("?").trim()
                                val verified = validatePixeldrainFile(pBase, fileId)
                                if (verified != null) {
                                    val pSize = verified.first ?: effBytes
                                    val pLabel = pSize?.let { formatBytes(it) } ?: effSizeLabel
                                    val pName = verified.second.orEmpty()
                                    val effQ = parseResolutionOrNull(pName) ?: qualityNum
                                    val effQLabel = formatQualityLabel(effQ)
                                    val effSpec = extractSpecTag(pName).ifBlank { fileSpecTag }
                                    val finalPxl = if (absHref.contains("/api/file/")) absHref else "$pBase/api/file/$fileId"
                                    localResults += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $effQLabel (Pixeldrain)",
                                        url = encodeSpaces(finalPxl),
                                        qualityLabel = effQLabel,
                                        resolutionNum = effQ,
                                        format = inferFormat(pName.ifBlank { fileName }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = pSize,
                                        sizeLabel = pLabel,
                                        specTag = effSpec
                                    )
                                }
                            }
                            text.contains("GoFile", ignoreCase = true) || absHref.contains("gofile.", ignoreCase = true) || absHref.contains("goflix.", ignoreCase = true) -> {
                                if (absHref.contains("gofile.", ignoreCase = true) && !absHref.contains("/download/", ignoreCase = true)) {
                                    localResults += extractGoFile(sourceName, absHref, qualityNum, fileName, fileSpecTag)
                                } else {
                                    val directRedirect = kotlinx.coroutines.withTimeoutOrNull(4500L) {
                                        resolveRedirectLocation(absHref, referer = targetUrl)
                                    }?.takeIf { it.contains("gofile.", ignoreCase = true) && !it.contains("/download/", ignoreCase = true) }
                                    val goLink = directRedirect ?: kotlinx.coroutines.withTimeoutOrNull(8000L) {
                                        httpGet(absHref, referer = targetUrl)
                                    }?.let { goHtml ->
                                        extractGoFileUrlFromMirrorHtml(goHtml, absHref)
                                    }
                                    if (!goLink.isNullOrBlank()) {
                                        localResults += extractGoFile(sourceName, goLink, qualityNum, fileName, fileSpecTag)
                                    }
                                }
                            }
                            text.contains("DRIVEBOT", ignoreCase = true) ||
                                absHref.contains("drivebot.", ignoreCase = true) -> {
                                val directBot = extractWorkerBotDirectUrl(absHref, targetUrl)
                                if (!directBot.isNullOrBlank() && !isArchiveOrJunk(directBot)) {
                                    localResults += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel (DriveBot)",
                                        url = encodeSpaces(directBot),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = if (directBot.contains(".mkv", true)) "mkv" else inferFormat(fileName.ifBlank { directBot }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = effBytes,
                                        sizeLabel = effSizeLabel,
                                        specTag = fileSpecTag
                                    )
                                }
                            }
                            text.contains("GD Index", ignoreCase = true) ||
                                text.contains("FAST CLOUD", ignoreCase = true) ||
                                absHref.contains("/cloud/", ignoreCase = true) -> {
                                val candidatePages = listOf(
                                    absHref,
                                    absHref.replace("/cflare/", "/cloud/", ignoreCase = true)
                                ).distinct()
                                for (cloudPageUrl in candidatePages) {
                                    val fcHtml = kotlinx.coroutines.withTimeoutOrNull(5000L) { httpGet(cloudPageUrl, referer = targetUrl) } ?: continue
                                    val fcDoc = Jsoup.parse(fcHtml, cloudPageUrl)
                                    val fcCardSize = parseSizeInfo(fcDoc.select("div.card-header").text()) ?: parsedFileSize
                                    val foundBefore = localResults.size
                                    fcDoc.select("div.card-body a[href], a.btn[href], a[href*='workers.dev'], a[href*='cloudpaglu']").forEach { btn ->
                                        val link = unwrapRedirectWrapperUrl(btn.attr("abs:href").ifBlank { btn.attr("href") })
                                        val isArc = isArchiveFileUrl(link) || isArchiveFileUrl(fileName)
                                        if (link.startsWith("http") && !isNonDownloadableJunk(link) &&
                                            (includeDownloadOnlyArchives || !isArc) &&
                                            !link.contains("about-us", true) && !link.contains("/login", true)
                                        ) {
                                            val bytesQ = extractBytesParam(link)
                                            val effFCBytes = bytesQ ?: fcCardSize?.first
                                            val effFCLabel = effFCBytes?.let { formatBytes(it) } ?: fcCardSize?.second
                                            localResults += ExtractedVideoLink(
                                                source = sourceName,
                                                label = "$sourceName · $qualityLabel (FastCloud)",
                                                url = encodeSpaces(link),
                                                qualityLabel = qualityLabel,
                                                resolutionNum = qualityNum,
                                                format = if (isArc) inferArchiveFormat("$fileName $link") else if (link.contains(".mkv", true)) "mkv" else inferFormat(fileName.ifBlank { link }),
                                                headers = mapOf("User-Agent" to CHROME_UA),
                                                isSeekable = true,
                                                sizeBytes = effFCBytes,
                                                sizeLabel = effFCLabel,
                                                specTag = fileSpecTag,
                                                isDownloadOnly = isArc
                                            )
                                        }
                                    }
                                    if (localResults.size > foundBefore) break
                                }
                            }
                        }
                        localResults
                    }.orEmpty()
                }
            }.awaitAll().flatten()

            linkLists.distinctBy { it.url }
        } catch (e: Exception) {
            Log.w(TAG, "GDFlix extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    internal fun generateGofileWebsiteToken(
        userAgent: String,
        accountToken: String,
        browserLanguage: String = "en-GB",
        timeSlot: Long = System.currentTimeMillis() / 1000L / 14400L
    ): String {
        val raw = "$userAgent::$browserLanguage::$accountToken::$timeSlot::12af056dacea0b"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    internal fun decryptVidzeeUrl(encryptedUrl: String, secret: String): String? {
        return runCatching {
            val dec = java.util.Base64.getDecoder()
            val decodedString = String(dec.decode(encryptedUrl.trim()), Charsets.UTF_8)
            val parts = decodedString.split(":", limit = 2)
            if (parts.size < 2) return null
            val iv = dec.decode(parts[0].trim())
            val ciphertext = dec.decode(parts[1].trim())
            val key = secret.padEnd(32, '\u0000').toByteArray(Charsets.UTF_8)
            val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                javax.crypto.spec.SecretKeySpec(key, "AES"),
                javax.crypto.spec.IvParameterSpec(iv)
            )
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    internal fun decryptVidrockUrl(encryptedPayload: String): String? {
        return runCatching {
            val aesKeyHex = "7f3e9c2a8b5d1f4e6a9c3b7d2e5f8a1c4b6d9e2f5a8c1b4d7e9f2a5c8b1d4e7f"
            val keyBytes = aesKeyHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            var standardBase64 = encryptedPayload.trim().replace("-", "+").replace("_", "/")
            while (standardBase64.length % 4 != 0) standardBase64 += "="
            val encryptedData = java.util.Base64.getDecoder().decode(standardBase64)
            if (encryptedData.size <= 12) return null
            val nonce = encryptedData.copyOfRange(0, 12)
            val cipherTextWithTag = encryptedData.copyOfRange(12, encryptedData.size)
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                javax.crypto.spec.SecretKeySpec(keyBytes, "AES"),
                javax.crypto.spec.GCMParameterSpec(128, nonce)
            )
            String(cipher.doFinal(cipherTextWithTag), Charsets.UTF_8)
        }.getOrNull()
    }

    internal fun peachifyDecrypt(encrypt: String): String? {
        return runCatching {
            val parts = encrypt.split(".")
            if (parts.size < 3) return null
            fun b64Url(s: String): ByteArray {
                val pad = s.replace('-', '+').replace('_', '/').let { it + "=".repeat((4 - it.length % 4) % 4) }
                return java.util.Base64.getDecoder().decode(pad)
            }
            val iv = b64Url(parts[0])
            val cipherData = b64Url(parts[1]) + b64Url(parts[2])
            val keyBytes = "a8f2a1b5e9c470814f6b2c3a5d8e7f9c1a2b3c4d5e3f7a8b8cad1e2d0a4d5c5d"
                .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                javax.crypto.spec.SecretKeySpec(keyBytes, "AES"),
                javax.crypto.spec.GCMParameterSpec(128, iv)
            )
            String(cipher.doFinal(cipherData), Charsets.UTF_8)
        }.getOrNull()
    }

    internal fun isNonVideoLockerUrl(url: String): Boolean {
        val lower = url.substringBefore("?").lowercase()
        val host = url.toHttpUrlOrNull()?.host?.lowercase().orEmpty()
        return host.endsWith("transfer.it") || host == "mega.nz" || host.endsWith(".mega.nz") ||
            host.contains("mega.co.") || host.contains("1fichier.") || host.contains("rapidgator.") ||
            host.contains("turbobit.") || host.contains("nitroflare.") || host.contains("katfile.") ||
            host.contains("uploadrar.") || lower.contains("transfer.it/") || lower.endsWith("/login")
    }

    internal fun extractGoFileUrlFromMirrorHtml(html: String, baseUrl: String): String? {
        val doc = Jsoup.parse(html, baseUrl)
        val candidates = doc.select(
            "div.row div.row a, a[href*='gofile.'], [link*='gofile.'], [data-link*='gofile.'], [data-href*='gofile.']"
        )
        for (el in candidates) {
            val attrs = listOf(
                el.attr("abs:href"),
                el.attr("href"),
                el.attr("link"),
                el.attr("data-link"),
                el.attr("data-href")
            )
            val hit = attrs.firstOrNull { raw ->
                val t = raw.trim()
                t.startsWith("http") && t.contains("gofile.", ignoreCase = true) && !t.contains("/download/", ignoreCase = true)
            }
            if (!hit.isNullOrBlank()) return hit.trim()
        }
        return Regex("""https?://(?:www\.)?gofile\.io/(?:d/|\?c=)[A-Za-z0-9_-]+""")
            .find(html)?.value
    }

    internal suspend fun verifyGdFlixDirectUrl(absHref: String, referer: String): String? = withContext(Dispatchers.IO) {
        val initial = unwrapRedirectWrapperUrl(absHref.trim())
        if (!initial.startsWith("http") || isArchiveOrJunk(initial) || isNonVideoLockerUrl(initial)) {
            return@withContext null
        }
        val probed = runCatching {
            val req = Request.Builder()
                .url(encodeSpaces(initial))
                .header("User-Agent", CHROME_UA)
                .header("Referer", referer)
                .header("Range", "bytes=0-63")
                .build()
            client.newCall(req).awaitResponse()?.use { resp ->
                val resolved = unwrapRedirectWrapperUrl(resp.request.url.toString())
                if (isArchiveOrJunk(resolved) || isNonVideoLockerUrl(resolved)) return@use null to true
                if (resp.code in listOf(404, 410, 451, 500, 502, 503, 504)) return@use null to true
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                if (ct.contains("text/html") || ct.contains("xhtml") || ct.contains("application/json")) {
                    return@use null to true
                }
                resolved to false
            }
        }.getOrNull()
        if (probed != null) {
            val (resolved, confirmedDead) = probed
            if (confirmedDead) return@withContext null
            if (!resolved.isNullOrBlank()) return@withContext resolved
        }
        initial
    }

    suspend fun extractGoFile(
        sourceName: String,
        url: String,
        fallbackQuality: Int = 1080,
        fileNameHint: String = "",
        specHint: String = ""
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        try {
            val contentId = Regex("""/(?:\?c=|d/)([a-zA-Z0-9_-]+)""").find(url)?.groupValues?.get(1) ?: return@withContext emptyList()
            val acctReq = Request.Builder()
                .url("https://api.gofile.io/accounts")
                .post(okhttp3.RequestBody.create(null, ByteArray(0)))
                .header("User-Agent", CHROME_UA)
                .header("Referer", "https://gofile.io/")
                .header("Origin", "https://gofile.io")
                .build()
            var serverTimeMs = System.currentTimeMillis()
            val token = client.newCall(acctReq).awaitResponse()?.use { resp ->
                serverTimeMs = resp.headers.getDate("Date")?.time ?: serverTimeMs
                if (!resp.isSuccessful) null else JSONObject(resp.body.string()).optJSONObject("data")?.optString("token")
            } ?: return@withContext emptyList()
            if (token.isBlank()) return@withContext emptyList()

            val baseTimeSlot = serverTimeMs / 1000L / 14400L

            suspend fun fetchChildrenJson(folderId: String): JSONObject? {
                val timeSlots = listOf(baseTimeSlot, baseTimeSlot - 1L, baseTimeSlot + 1L)
                for (slot in timeSlots) {
                    val websiteToken = generateGofileWebsiteToken(CHROME_UA, token, "en-GB", slot)
                    val signedReq = Request.Builder()
                        .url("https://api.gofile.io/contents/$folderId?page=1&pageSize=1000&sortField=name&sortDirection=1&contentFilter=")
                        .header("Referer", "https://gofile.io/")
                        .header("Origin", "https://gofile.io")
                        .header("User-Agent", CHROME_UA)
                        .header("Authorization", "Bearer $token")
                        .header("X-BL", "en-GB")
                        .header("X-Website-Token", websiteToken)
                        .build()
                    val json = client.newCall(signedReq).awaitResponse()?.use { resp ->
                        if (!resp.isSuccessful) null else JSONObject(resp.body.string())
                    }
                    if (json?.optJSONObject("data")?.optJSONObject("children") != null) {
                        return json
                    }
                }
                val legacyReq = Request.Builder()
                    .url("https://api.gofile.io/contents/$folderId?contentFilter=&pageSize=1000")
                    .header("Referer", "https://gofile.io/")
                    .header("Origin", "https://gofile.io")
                    .header("Authorization", "Bearer $token")
                    .header("X-BL", "en-GB")
                    .header("X-Website-Token", "4fd6sg89d7s6")
                    .header("User-Agent", CHROME_UA)
                    .build()
                return client.newCall(legacyReq).awaitResponse()?.use { resp ->
                    if (!resp.isSuccessful) null else JSONObject(resp.body.string())
                }
            }

            val out = mutableListOf<ExtractedVideoLink>()
            val visitedFolders = mutableSetOf<String>()
            suspend fun collectFolder(folderId: String, depth: Int) {
                if (depth > 2 || !visitedFolders.add(folderId)) return
                val children = fetchChildrenJson(folderId)?.optJSONObject("data")?.optJSONObject("children") ?: return
                val keys = children.keys()
                while (keys.hasNext()) {
                    val obj = children.optJSONObject(keys.next()) ?: continue
                    val type = obj.optString("type").trim()
                    if (type.equals("folder", ignoreCase = true)) {
                        val subId = obj.optString("id").trim()
                        if (subId.isNotBlank()) collectFolder(subId, depth + 1)
                        continue
                    }
                    val directLink = obj.optString("link").trim()
                    val name = obj.optString("name", fileNameHint)
                    val sizeB = obj.optLong("size", 0L).takeIf { it > 0L }
                    if (directLink.startsWith("http") && !isArchiveOrJunk(directLink) && !isNonVideoLockerUrl(directLink)) {
                        val q = parseResolutionOrNull(name) ?: parseResolutionOrNull(fileNameHint) ?: fallbackQuality
                        val qLabel = formatQualityLabel(q)
                        val effSpec = extractSpecTag(name.ifBlank { fileNameHint }).ifBlank { specHint }
                        out += ExtractedVideoLink(
                            source = sourceName,
                            label = "$sourceName · $qLabel (GoFile)",
                            url = encodeSpaces(directLink),
                            qualityLabel = qLabel,
                            resolutionNum = q,
                            format = inferFormat(name.ifBlank { directLink }),
                            headers = mapOf(
                                "User-Agent" to CHROME_UA,
                                "Cookie" to "accountToken=$token",
                                "Referer" to "https://gofile.io/"
                            ),
                            isSeekable = true,
                            sizeBytes = sizeB,
                            sizeLabel = sizeB?.let { formatBytes(it) },
                            specTag = effSpec
                        )
                    }
                }
            }

            collectFolder(contentId, 0)
            out
        } catch (e: Exception) {
            Log.w(TAG, "GoFile extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    internal fun buildDoodPlayableUrl(
        passMd5Prefix: String,
        token: String,
        randomSuffix: String = "abcdefghij",
        expiryMs: Long = System.currentTimeMillis()
    ): String {
        val cleanPrefix = passMd5Prefix.trim()
        val sep = if (cleanPrefix.contains("?")) "&" else "?"
        return "$cleanPrefix$randomSuffix${sep}token=$token&expiry=$expiryMs"
    }

    suspend fun extractDoodStream(
        sourceName: String,
        url: String,
        referer: String = "",
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        try {
            val origin = baseOrigin(url).ifBlank { "https://dood.re" }
            var activeHeaders: Map<String, String> = mapOf("User-Agent" to CHROME_UA)
            var html = kotlinx.coroutines.withTimeoutOrNull(6500L) {
                httpGet(url, referer = referer.ifBlank { "$origin/" }, origin = origin)
            }
            if (html.isNullOrBlank() || html.contains("Just a moment", ignoreCase = true) || html.contains("cf-browser-verification", ignoreCase = true)) {
                val cookieHdrs = kotlinx.coroutines.withTimeoutOrNull(8500L) {
                    sessionCookieFetcher?.invoke(url)
                }.orEmpty()
                if (cookieHdrs.isNotEmpty()) {
                    activeHeaders = cookieHdrs
                    html = kotlinx.coroutines.withTimeoutOrNull(6500L) {
                        httpGet(url, referer = referer.ifBlank { "$origin/" }, origin = origin, extraHeaders = cookieHdrs)
                    }
                }
            }
            if (html.isNullOrBlank()) return@withContext emptyList()

            val passPath = Regex("""(\/pass_md5\/[^'"\s)]+)""").find(html)?.groupValues?.get(1)
                ?: return@withContext emptyList()
            val token = Regex("""\?token=([a-zA-Z0-9_-]+)""").find(html)?.groupValues?.get(1)
                ?: passPath.trimEnd('/').substringAfterLast("/")

            val passUrl = if (passPath.startsWith("http")) passPath else "$origin$passPath"
            val prefix = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                httpGet(passUrl, referer = url, origin = origin, extraHeaders = activeHeaders)
            }?.trim()?.takeIf { it.startsWith("http") } ?: return@withContext emptyList()

            val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
            val suffix = (1..10).map { chars.random() }.joinToString("")
            val finalUrl = buildDoodPlayableUrl(prefix, token, suffix, System.currentTimeMillis())

            val title = Jsoup.parse(html).select("title, h4, .title").text()
            val q = parseResolutionOrNull(title) ?: resolutionHint ?: inferResolutionFromSize(sizeHint?.first) ?: 720
            val qLabel = formatQualityLabel(q)
            val streamHeaders = buildMap {
                put("Referer", "$origin/")
                put("User-Agent", activeHeaders["User-Agent"] ?: CHROME_UA)
                activeHeaders["Cookie"]?.takeIf { it.isNotBlank() }?.let { put("Cookie", it) }
            }
            listOf(
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · $qLabel (Dood)",
                    url = encodeSpaces(finalUrl),
                    qualityLabel = qLabel,
                    resolutionNum = q,
                    format = "mp4",
                    headers = streamHeaders,
                    isSeekable = true,
                    sizeBytes = sizeHint?.first,
                    sizeLabel = sizeHint?.second,
                    specTag = extractSpecTag(title).ifBlank { specHint }
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Dood extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    suspend fun extractGdMirrorBot(
        sourceName: String,
        url: String,
        referer: String = "",
        depth: Int = 0,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> = coroutineScope {
        if (depth > 3) return@coroutineScope emptyList()
        val html = kotlinx.coroutines.withTimeoutOrNull(7000L) { httpGet(url, referer = referer) }
            ?: return@coroutineScope emptyList()
        val origin = baseOrigin(url)
        val doc = Jsoup.parse(html, url)
        val candidates = linkedSetOf<String>()

        doc.select("a[href], iframe[src], [data-link], [data-url], [data-src]").forEach { el ->
            val u = (el.attr("abs:href").ifBlank { el.attr("abs:src") }
                .ifBlank { el.attr("data-link") }
                .ifBlank { el.attr("data-url") }
                .ifBlank { el.attr("data-src") }).trim()
            if (u.startsWith("http") && !u.contains("gdmirrorbot.", true) && !isArchiveOrJunk(u)) {
                candidates += u
            }
        }
        Regex("""["'](https?://[^"'\s<>]+)["']""").findAll(html).forEach { mr ->
            val u = mr.groupValues[1].trim()
            val l = u.lowercase()
            if (!l.contains("gdmirrorbot.") && (l.contains(".m3u8") || l.contains(".mp4") || l.contains(".mkv") ||
                    l.contains("hubcloud.") || l.contains("gdflix.") || l.contains("gofile.") ||
                    l.contains("dood") || l.contains("streamtape.") || l.contains("vidhide") ||
                    l.contains("pixeldra"))
            ) {
                candidates += u
            }
        }

        // Handle data-sid embed AJAX lookup when mirror buttons require /embedhelper
        val sid = doc.selectFirst("[data-sid]")?.attr("data-sid")?.trim()
            ?: Regex("""data-sid=["']([^"']+)["']|sid\s*[:=]\s*["']([^"']+)["']""").find(html)?.let {
                it.groupValues[1].ifBlank { it.groupValues[2] }
            }
        if (!sid.isNullOrBlank() && origin.isNotBlank()) {
            val helperResp = kotlinx.coroutines.withTimeoutOrNull(4500L) {
                httpPostJson("$origin/embedhelper", JSONObject().put("sid", sid).toString(), referer = url, origin = origin)
            }
            if (!helperResp.isNullOrBlank()) {
                Regex("""https?:\\/\\/[^"'\s<>]+|https?://[^"'\s<>]+""").findAll(helperResp).forEach { mr ->
                    val cleaned = mr.value.replace("\\/", "/").trim()
                    if (cleaned.startsWith("http") && !cleaned.contains("gdmirrorbot.", true) && !isArchiveOrJunk(cleaned)) {
                        candidates += cleaned
                    }
                }
            }
        }

        candidates.take(6).map { target ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    extractAny(sourceName, target, url, depth + 1, resolutionHint, sizeHint, specHint)
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
    }

    internal fun extractWootlyParams(iframeHtml: String): Pair<String, String>? {
        val vd = Regex("""var\s+vd\s*=\s*["']([^"']+)["']""").find(iframeHtml)?.groupValues?.get(1)?.trim()
        val tk = Regex("""tk\s*=\s*["']([^"']+)["']""").find(iframeHtml)?.groupValues?.get(1)?.trim()
        return if (!vd.isNullOrBlank() && !tk.isNullOrBlank()) vd to tk else null
    }

    suspend fun extractWootly(
        sourceName: String,
        url: String,
        referer: String = "",
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        try {
            val pageHtml = kotlinx.coroutines.withTimeoutOrNull(6000L) { httpGet(url, referer) }
                ?: return@withContext emptyList()
            val iframeUrl = Jsoup.parse(pageHtml, url).selectFirst("iframe")?.attr("abs:src")?.takeIf { it.startsWith("http") }
                ?: return@withContext emptyList()

            val formBody = okhttp3.FormBody.Builder().add("qdfx", "1").build()
            val postReq = Request.Builder()
                .url(iframeUrl)
                .post(formBody)
                .header("User-Agent", CHROME_UA)
                .header("Referer", url)
                .build()
            val iframeHtml = client.newCall(postReq).awaitResponse()?.use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            } ?: return@withContext emptyList()

            val (vd, tk) = extractWootlyParams(iframeHtml) ?: return@withContext emptyList()
            val wOrigin = baseOrigin(iframeUrl).ifBlank { "https://web.wootly.ch" }
            val streamUrl = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                httpGet("$wOrigin/grabm?t=$tk&id=$vd", referer = iframeUrl)
            }?.trim()?.takeIf { it.startsWith("http") } ?: return@withContext emptyList()

            val q = parseResolutionOrNull(streamUrl) ?: resolutionHint ?: inferResolutionFromSize(sizeHint?.first) ?: 1080
            val qLabel = formatQualityLabel(q)
            listOf(
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · $qLabel (Wootly)",
                    url = encodeSpaces(streamUrl),
                    qualityLabel = qLabel,
                    resolutionNum = q,
                    format = inferFormat(streamUrl),
                    headers = mapOf("Referer" to (referer.ifBlank { url }), "User-Agent" to CHROME_UA),
                    isSeekable = true,
                    sizeBytes = sizeHint?.first,
                    sizeLabel = sizeHint?.second,
                    specTag = specHint
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Wootly extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    internal fun extractVideostrNonce(htmlResponse: String): String? {
        val tripleRegex = Regex("""\b([a-zA-Z0-9]{16})\b.*?\b([a-zA-Z0-9]{16})\b.*?\b([a-zA-Z0-9]{16})\b""", RegexOption.DOT_MATCHES_ALL)
        val singleRegex = Regex("""\b[a-zA-Z0-9]{48}\b""")
        val tripleMatch = tripleRegex.find(htmlResponse)
        return if (tripleMatch != null) {
            tripleMatch.groupValues[1] + tripleMatch.groupValues[2] + tripleMatch.groupValues[3]
        } else {
            singleRegex.find(htmlResponse)?.value
        }
    }

    suspend fun extractVideostr(
        sourceName: String,
        url: String,
        referer: String = "",
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        try {
            val origin = baseOrigin(url).ifBlank { "https://videostr.net" }
            val html = kotlinx.coroutines.withTimeoutOrNull(6500L) {
                httpGet(
                    url = url,
                    referer = "$origin/",
                    extraHeaders = mapOf("Accept" to "*/*", "X-Requested-With" to "XMLHttpRequest")
                )
            } ?: return@withContext emptyList()

            val fileId = Jsoup.parse(html, url).selectFirst("[id$='-player']")?.attr("data-id")?.trim()
                ?.takeIf { it.isNotBlank() } ?: return@withContext emptyList()
            val nonce = extractVideostrNonce(html) ?: return@withContext emptyList()

            val apiJson = kotlinx.coroutines.withTimeoutOrNull(5500L) {
                httpGet(
                    url = "$origin/embed-1/v3/e-1/getSources?id=$fileId&_k=$nonce",
                    referer = "$origin/",
                    extraHeaders = mapOf("Accept" to "*/*", "X-Requested-With" to "XMLHttpRequest")
                )
            } ?: return@withContext emptyList()

            val rootObj = JSONObject(apiJson)
            val sourcesArr = rootObj.optJSONArray("sources") ?: run {
                val enc = rootObj.optString("sources").trim()
                if (enc.isBlank()) null else {
                    val apiBase = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getMultiDecryptApiBase().trimEnd('/')
                    val payload = JSONObject().put("text", enc).put("agent", CHROME_UA).toString()
                    val decRaw = kotlinx.coroutines.withTimeoutOrNull(6000L) {
                        runCatching {
                            val req = Request.Builder()
                                .url("$apiBase/dec-mega")
                                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                                .header("User-Agent", CHROME_UA)
                                .build()
                            client.newCall(req).execute().use { r -> if (r.isSuccessful) r.body.string() else null }
                        }.getOrNull()
                    }
                    decRaw?.let { d ->
                        runCatching { JSONObject(d).optJSONArray("result") }.getOrNull()
                            ?: runCatching { org.json.JSONArray(d) }.getOrNull()
                    }
                }
            } ?: return@withContext emptyList()
            val m3u8 = sourcesArr.optJSONObject(0)?.optString("file")?.trim()?.takeIf { it.startsWith("http") }
                ?: return@withContext emptyList()

            val q = parseResolutionOrNull(m3u8) ?: resolutionHint ?: 1080
            val qLabel = formatQualityLabel(q)
            listOf(
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · $qLabel (HLS)",
                    url = encodeSpaces(m3u8),
                    qualityLabel = qLabel,
                    resolutionNum = q,
                    format = "hls",
                    headers = mapOf(
                        "Origin" to origin,
                        "Referer" to "$origin/",
                        "User-Agent" to CHROME_UA
                    ),
                    isSeekable = true,
                    sizeBytes = sizeHint?.first,
                    sizeLabel = sizeHint?.second,
                    specTag = specHint.ifBlank { "HLS" }
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Videostr extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    suspend fun extractStreamTape(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        return try {
            val html = httpGet(url) ?: return emptyList()
            val m = Regex("""getElementById\(['"](?:robotlink|norobotlink)['"]\)\.innerHTML\s*=\s*['"]([^'"]+)['"]\s*\+\s*\(['"]([^'"]+)['"]\)(?:\.substring\((\d+)\))?""")
                .find(html)
            val rawLink = if (m != null) {
                val p1 = m.groupValues[1]
                val p2 = m.groupValues[2]
                val sub = m.groupValues[3].toIntOrNull() ?: 0
                val tail = if (sub in 0 until p2.length) p2.substring(sub) else p2
                val combined = "$p1$tail"
                if (combined.startsWith("//")) "https:$combined" else if (combined.startsWith("http")) combined else "https://$combined"
            } else {
                Regex("""['"](//streamtape\.[^'"]+/get_video\?[^'"]+)['"]""").find(html)?.groupValues?.get(1)?.let { "https:$it" }
            } ?: return emptyList()
            val finalDirect = resolveRedirectLocation(rawLink, url) ?: rawLink
            if (isArchiveOrJunk(finalDirect)) return emptyList()
            val titleHint = Jsoup.parse(html).select("meta[name=og:title], meta[property=og:title], title").text()
            val q = parseResolutionOrNull(titleHint) ?: parseResolutionOrNull(url) ?: resolutionHint ?: inferResolutionFromSize(sizeHint?.first) ?: 720
            val qLabel = formatQualityLabel(q)
            listOf(
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · $qLabel (StreamTape)",
                    url = encodeSpaces(finalDirect),
                    qualityLabel = qLabel,
                    resolutionNum = q,
                    format = "mp4",
                    headers = mapOf("Referer" to url, "User-Agent" to CHROME_UA),
                    isSeekable = true,
                    sizeBytes = sizeHint?.first,
                    sizeLabel = sizeHint?.second,
                    specTag = extractSpecTag(titleHint).ifBlank { specHint }
                )
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun extractFastDlOrNexDrive(
        sourceName: String,
        url: String,
        depth: Int = 0,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        if (depth < 4 && url.contains("fastdlserver.", ignoreCase = true)) {
            val loc = resolveRedirectLocation(url)
            if (!loc.isNullOrBlank() && loc != url) {
                return extractAny(sourceName, loc, url, depth + 1, resolutionHint, sizeHint, specHint)
            }
        }
        val html = kotlinx.coroutines.withTimeoutOrNull(6500L) { httpGet(url) } ?: return emptyList()
        val doc = Jsoup.parse(html, url)
        val pageTitle = doc.select("h1, h2, h3, title").text()
        val pageRes = parseResolutionOrNull(pageTitle) ?: resolutionHint
        val pageSz = parseSizeInfo(pageTitle) ?: sizeHint
        val pageSpec = extractSpecTag(pageTitle).ifBlank { specHint }

        // Check direct Google CDN link embedded in fastdl pages
        val googleDirect = Regex("""(https://video-downloads\.googleusercontent\.com/[^\s"'<>]+)""")
            .find(html)?.groupValues?.get(1)
            ?.replace("&amp;", "&")
            ?.trimEnd('\'', '"', '\\', '&')
        val out = mutableListOf<ExtractedVideoLink>()
        if (!googleDirect.isNullOrBlank()) {
            val q = parseResolutionOrNull(googleDirect)
                ?: pageRes
                ?: inferResolutionFromSize(pageSz?.first)
                ?: 720
            out += ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (Google CDN)",
                url = encodeSpaces(googleDirect),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = "mkv",
                headers = mapOf("User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = pageSz?.first,
                sizeLabel = pageSz?.second,
                specTag = pageSpec
            )
        }
        val subAnchors = doc.select("a[href]")
            .mapNotNull { a ->
                val href = a.attr("abs:href")
                val l = href.lowercase()
                if (href == url || !(l.contains("fastdl.") || l.contains("fastdlserver.") || l.contains("vcloud.") ||
                        l.contains("hubcloud.") || l.contains("gdflix.") || l.contains("gdlink.") || l.contains("hubcdn.") || l.contains("hubdrive."))) {
                    null
                } else {
                    val hintTxt = a.text() + " " + a.parent()?.text().orEmpty()
                    val aRes = parseResolutionOrNull(hintTxt) ?: pageRes
                    val aSz = parseSizeInfo(hintTxt) ?: pageSz
                    val aSpec = extractSpecTag(hintTxt).ifBlank { pageSpec }
                    Triple(href, aRes to aSz, aSpec)
                }
            }
            .distinctBy { it.first }
            .take(8)
        if (subAnchors.isNotEmpty() && depth < 4) {
            coroutineScope {
                out += subAnchors.map { (subUrl, hints, sp) ->
                    async {
                        kotlinx.coroutines.withTimeoutOrNull(12000L) {
                            extractAny(sourceName, subUrl, url, depth + 1, hints.first, hints.second, sp)
                        }.orEmpty()
                    }
                }.awaitAll().flatten()
            }
        }
        return out.distinctBy { it.url }
    }

    suspend fun extractVidHidePacked(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        specHint: String = "",
        referer: String = ""
    ): List<ExtractedVideoLink> {
        return try {
            var html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                httpGet(url, referer = referer.ifBlank { null })
            }
            if (html.isNullOrBlank() || html.contains("Just a moment", true) || html.contains("cf_chl_", true)) {
                val ck = kotlinx.coroutines.withTimeoutOrNull(9500L) { sessionCookieFetcher?.invoke(url) }.orEmpty()
                if (ck.isNotEmpty()) {
                    html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                        httpGet(url, referer = referer.ifBlank { null }, extraHeaders = ck)
                    }
                }
            }
            if (html.isNullOrBlank()) return emptyList()
            var effUrl = url
            var effHtml = html
            var effOrigin = baseOrigin(url).ifBlank { url }

            var unpacked = (unpackDeanEdwards(effHtml) ?: effHtml).replace("\\/", "/")
            if (!unpacked.contains(".m3u8", true) && !unpacked.contains(".mp4", true) && !unpacked.contains("atob(", true)) {
                val iframeSrc = Jsoup.parse(effHtml, effUrl).selectFirst("iframe[src]")?.attr("abs:src")
                    ?.trim()?.takeIf { it.startsWith("http") && !it.equals(effUrl, true) }
                if (iframeSrc != null) {
                    val innerHtml = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                        httpGet(iframeSrc, referer = effUrl)
                    }
                    if (!innerHtml.isNullOrBlank()) {
                        effUrl = iframeSrc
                        effHtml = innerHtml
                        effOrigin = baseOrigin(iframeSrc).ifBlank { effOrigin }
                        unpacked = (unpackDeanEdwards(innerHtml) ?: innerHtml).replace("\\/", "/")
                    }
                }
            }
            val combinedText = buildString {
                append(unpacked)
                // Decode any inline atob('...') payloads often used by FileMoon/VidHide/Byse/Goodstream
                Regex("""atob\(["']([A-Za-z0-9+/=]{16,})["']\)""").findAll(unpacked).take(4).forEach { m ->
                    runCatching {
                        val decoded = String(Base64.decode(m.groupValues[1], Base64.DEFAULT), Charsets.UTF_8)
                        append('\n').append(decoded.replace("\\/", "/"))
                    }
                }
            }
            val origin = effOrigin
            val pageTitle = Jsoup.parse(effHtml).select("title").text()
            val titleRes = parseResolutionOrNull(pageTitle) ?: resolutionHint
            val titleSpec = extractSpecTag(pageTitle).ifBlank { specHint }

            val hlsCandidates = linkedSetOf<String>()
            val directVideoCandidates = linkedSetOf<String>()
            fun collectUrl(raw: String, targetSet: MutableSet<String>) {
                val cleanRaw = raw.trim().replace("\\u0026", "&").replace("\\/", "/")
                val abs = when {
                    cleanRaw.startsWith("http://") || cleanRaw.startsWith("https://") -> cleanRaw
                    cleanRaw.startsWith("//") -> "https:$cleanRaw"
                    cleanRaw.startsWith("/") -> "$origin$cleanRaw"
                    else -> ""
                }
                if (abs.startsWith("http") && !isArchiveOrJunk(abs)) targetSet += abs
            }
            Regex("""["']((?:https?://|//|/)[^"'\s]+\.m3u8[^"'\s]*)["']""").findAll(combinedText).forEach { mr ->
                collectUrl(mr.groupValues[1], hlsCandidates)
            }
            Regex("""(?:file|src|hls|url)\s*[:=]\s*["']((?:https?://|//|/)[^"'\s]+?(?:\.m3u8|/master|/playlist)[^"'\s]*)["']""", RegexOption.IGNORE_CASE)
                .findAll(combinedText).forEach { mr -> collectUrl(mr.groupValues[1], hlsCandidates) }
            Regex("""["']((?:https?://|//|/)[^"'\s]+\.(?:mp4|mkv|webm)(?:\?[^"'\s]*)?)["']""").findAll(combinedText).forEach { mr ->
                collectUrl(mr.groupValues[1], directVideoCandidates)
            }
            if (hlsCandidates.isEmpty() && directVideoCandidates.isEmpty()) {
                Regex("""source\s+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE).findAll(combinedText).forEach { mr ->
                    val s = mr.groupValues[1]
                    if (s.contains(".m3u8", true)) collectUrl(s, hlsCandidates)
                    else if (s.contains(".mp4", true) || s.contains(".webm", true)) collectUrl(s, directVideoCandidates)
                }
            }

            if (hlsCandidates.isEmpty() && directVideoCandidates.isEmpty()) return emptyList()
            val reqHdrs = mapOf("Referer" to "$origin/", "Origin" to origin, "User-Agent" to CHROME_UA)

            if (hlsCandidates.isEmpty()) {
                return directVideoCandidates.take(3).map { vUrl ->
                    val q = parseResolutionOrNull(vUrl) ?: titleRes ?: 720
                    ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName · ${formatQualityLabel(q)}",
                        url = encodeSpaces(vUrl),
                        qualityLabel = formatQualityLabel(q),
                        resolutionNum = q,
                        format = inferFormat(vUrl),
                        headers = reqHdrs,
                        isSeekable = true,
                        specTag = titleSpec
                    )
                }
            }

            // Prefer direct external CDN (hls2/hls3) over origin proxy (hls4) when available
            val ordered = hlsCandidates.sortedBy { if (baseOrigin(it).equals(origin, true)) 1 else 0 }.take(2)
            val masterUrl = ordered.first()
            var detectedMaxRes: Int? = null
            var hasMultiAudio = false
            val m3uBody = kotlinx.coroutines.withTimeoutOrNull(3000L) {
                httpGet(masterUrl, referer = "$origin/", origin = origin)
            }
            if (!m3uBody.isNullOrBlank() && m3uBody.contains("#EXTM3U")) {
                hasMultiAudio = Regex("""#EXT-X-MEDIA:[^\n]*TYPE=AUDIO""").findAll(m3uBody).count() > 1
                val streamRes = Regex("""RESOLUTION=(\d+)x(\d+)""").findAll(m3uBody).mapNotNull { rm ->
                    val w = rm.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                    val h = rm.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                    normalizeDimensionsToHeight(w, h)
                }.maxOrNull()
                if (streamRes != null && streamRes > 0) detectedMaxRes = streamRes
            }

            val finalQNum = detectedMaxRes ?: titleRes ?: parseResolutionOrNull(masterUrl) ?: 1080
            val finalQLabel = formatQualityLabel(finalQNum)
            val effSpec = listOfNotNull(
                titleSpec.takeIf { it.isNotBlank() },
                if (hasMultiAudio && !titleSpec.contains("Multi", true)) "Multi Audio" else null
            ).joinToString(" · ")

            ordered.map { m3u8Url ->
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · HLS ($finalQLabel)",
                    url = encodeSpaces(m3u8Url),
                    qualityLabel = finalQLabel,
                    resolutionNum = finalQNum,
                    format = "hls",
                    headers = reqHdrs,
                    isSeekable = true,
                    specTag = effSpec
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private suspend fun extractPixelDrainDirect(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val pBase = baseOrigin(url).ifBlank { "https://pixeldrain.com" }
        val fileId = Regex("""/(?:u|api/file)/([a-zA-Z0-9_-]+)""").find(url)?.groupValues?.get(1)
            ?: url.substringAfterLast("/").substringBefore("?").trim()
        if (fileId.isBlank()) return emptyList()
        val verified = validatePixeldrainFile(pBase, fileId) ?: (sizeHint?.first to null)
        val pSize = verified.first ?: sizeHint?.first
        val pName = verified.second.orEmpty()
        val effQ = parseResolutionOrNull(pName) ?: resolutionHint ?: inferResolutionFromSize(pSize) ?: 1080
        val effSpec = extractSpecTag(pName).ifBlank { specHint }
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(effQ)} (Pixeldrain)",
                url = "$pBase/api/file/$fileId",
                qualityLabel = formatQualityLabel(effQ),
                resolutionNum = effQ,
                format = inferFormat(pName.ifBlank { url }),
                headers = mapOf("User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = pSize,
                sizeLabel = pSize?.let { formatBytes(it) } ?: sizeHint?.second,
                specTag = effSpec
            )
        )
    }

    private suspend fun extractMixDrop(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val embedUrl = url.replace("/f/", "/e/", ignoreCase = true)
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(embedUrl) } ?: return emptyList()
        val unpacked = unpackDeanEdwards(html) ?: html
        val wurl = Regex("""MDCore\.wurl\s*=\s*["']([^"']+)["']""").find(unpacked)?.groupValues?.get(1)?.trim()
            ?: Regex("""["']((?:https?:)?//[^"']+\.(?:mp4|m3u8)[^"']*)["']""").find(unpacked)?.groupValues?.get(1)?.trim()
            ?: return emptyList()
        val finalUrl = if (wurl.startsWith("//")) "https:$wurl" else wurl
        if (!finalUrl.startsWith("http")) return emptyList()
        val origin = baseOrigin(embedUrl).ifBlank { "https://mixdrop.ag" }
        val q = resolutionHint ?: parseResolutionOrNull(finalUrl) ?: 720
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (MixDrop)",
                url = encodeSpaces(finalUrl),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = inferFormat(finalUrl),
                headers = mapOf("Referer" to "$origin/", "User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = sizeHint?.first,
                sizeLabel = sizeHint?.second,
                specTag = specHint
            )
        )
    }

    private suspend fun extractVoe(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        var pageUrl = url
        var html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(pageUrl) } ?: return emptyList()
        val redirectUrl = Regex("""window\.location\.href\s*=\s*['"](https?://[^'"]+)['"]""").find(html)?.groupValues?.get(1)
        if (!redirectUrl.isNullOrBlank()) {
            pageUrl = redirectUrl
            html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(pageUrl) } ?: return emptyList()
        }
        val origin = baseOrigin(pageUrl).ifBlank { pageUrl }
        val streamCandidates = linkedSetOf<String>()
        Regex("""['"]hls['"]\s*:\s*['"]([^'"]+)['"]|['"]mp4['"]\s*:\s*['"]([^'"]+)['"]""").findAll(html).forEach { m ->
            val raw = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
            val candidate = if (raw.startsWith("http")) raw else b64Decode(raw).trim()
            if (candidate.startsWith("http")) streamCandidates += candidate
        }
        if (streamCandidates.isEmpty()) {
            Regex("""["'](https?://[^"']+\.(?:m3u8|mp4)[^"']*)["']""").findAll(html).forEach { m ->
                streamCandidates += m.groupValues[1]
            }
        }
        val best = streamCandidates.firstOrNull() ?: return emptyList()
        val q = resolutionHint ?: parseResolutionOrNull(best) ?: 1080
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (VOE)",
                url = encodeSpaces(best),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = if (best.contains(".m3u8", true)) "hls" else inferFormat(best),
                headers = mapOf("Referer" to "$origin/", "User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = sizeHint?.first,
                sizeLabel = sizeHint?.second,
                specTag = specHint
            )
        )
    }

    private suspend fun extractMp4Upload(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(url) } ?: return emptyList()
        val unpacked = unpackDeanEdwards(html) ?: html
        val src = Regex("""player\.src\(["']([^"']+\.mp4[^"']*)["']|src:\s*["'](https?://[^"']+\.mp4[^"']*)["']""")
            .find(unpacked)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } } ?: return emptyList()
        val origin = baseOrigin(url).ifBlank { "https://www.mp4upload.com" }
        val q = resolutionHint ?: parseResolutionOrNull(src) ?: 720
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (Mp4Upload)",
                url = encodeSpaces(src),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = "mp4",
                headers = mapOf("Referer" to "$origin/", "User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = sizeHint?.first,
                sizeLabel = sizeHint?.second,
                specTag = specHint
            )
        )
    }

    private suspend fun extractStreamSB(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        return extractVidHidePacked(sourceName, url, resolutionHint, specHint).ifEmpty {
            val html = kotlinx.coroutines.withTimeoutOrNull(6500L) { httpGet(url) } ?: return emptyList()
            val unpacked = unpackDeanEdwards(html) ?: html
            val link = Regex("""["'](https?://[^"']+(?:\.m3u8|\.mp4)[^"']*)["']""").find(unpacked)?.groupValues?.get(1)
                ?: return emptyList()
            val origin = baseOrigin(url).ifBlank { url }
            val q = resolutionHint ?: parseResolutionOrNull(link) ?: 720
            listOf(
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · ${formatQualityLabel(q)} (StreamSB)",
                    url = encodeSpaces(link),
                    qualityLabel = formatQualityLabel(q),
                    resolutionNum = q,
                    format = if (link.contains(".m3u8", true)) "hls" else inferFormat(link),
                    headers = mapOf("Referer" to "$origin/", "User-Agent" to CHROME_UA),
                    isSeekable = true,
                    sizeBytes = sizeHint?.first,
                    sizeLabel = sizeHint?.second,
                    specTag = specHint
                )
            )
        }
    }

    private suspend fun extractKrakenFiles(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(url) } ?: return emptyList()
        val doc = Jsoup.parse(html, url)
        val sourceUrl = doc.selectFirst("video source[src], source[type*=video][src]")?.attr("abs:src")
            ?: Regex("""<source[^>]+src=["'](//[^"']+|https?://[^"']+)["']""").find(html)?.groupValues?.get(1)
                ?.let { if (it.startsWith("//")) "https:$it" else it }
            ?: return emptyList()
        val q = resolutionHint ?: parseResolutionOrNull(doc.title()) ?: 720
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (Kraken)",
                url = encodeSpaces(sourceUrl),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = inferFormat(sourceUrl),
                headers = mapOf("Referer" to url, "User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = sizeHint?.first,
                sizeLabel = sizeHint?.second,
                specTag = specHint
            )
        )
    }

    private suspend fun extractDailymotion(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val vidId = Regex("""/(?:video|embed/video)/([a-zA-Z0-9]+)|dai\.ly/([a-zA-Z0-9]+)""")
            .find(url)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } } ?: return emptyList()
        val raw = kotlinx.coroutines.withTimeoutOrNull(7500L) {
            httpGet("https://www.dailymotion.com/player/metadata/video/$vidId", referer = "https://www.dailymotion.com/")
        } ?: return emptyList()
        val meta = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val autoArr = meta.optJSONObject("qualities")?.optJSONArray("auto") ?: return emptyList()
        val m3u = (0 until autoArr.length()).firstNotNullOfOrNull { idx ->
            autoArr.optJSONObject(idx)?.optString("url")?.takeIf { it.startsWith("http") }
        } ?: return emptyList()
        val q = resolutionHint ?: 1080
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · HLS (Dailymotion)",
                url = m3u,
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = "hls",
                headers = mapOf("Referer" to "https://www.dailymotion.com/", "User-Agent" to CHROME_UA),
                isSeekable = true,
                specTag = specHint
            )
        )
    }

    private suspend fun extractMegaUp(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(url) } ?: return emptyList()
        val doc = Jsoup.parse(html, url)
        val link = doc.select("a[href]")
            .map { it.attr("abs:href") }
            .firstOrNull { isDirectVideoUrl(it.lowercase()) || it.contains("download", true) && !it.contains("megaup.net/", true) }
            ?: Regex("""["'](https?://[^"']+\.(?:mp4|mkv|m3u8)[^"']*)["']""").find(html)?.groupValues?.get(1)
            ?: return emptyList()
        val q = resolutionHint ?: parseResolutionOrNull(link) ?: 720
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (MegaUp)",
                url = encodeSpaces(link),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = inferFormat(link),
                headers = mapOf("Referer" to url, "User-Agent" to CHROME_UA),
                isSeekable = true,
                sizeBytes = sizeHint?.first,
                sizeLabel = sizeHint?.second,
                specTag = specHint
            )
        )
    }

    private fun extractStreamsFromHtmlText(
        sourceName: String,
        pageUrl: String,
        referer: String,
        rawText: String,
        hostLabel: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val origin = baseOrigin(pageUrl).ifBlank { baseOrigin(referer) }
        val reqHdrs = buildMap {
            val effRef = referer.ifBlank { if (origin.isNotBlank()) "$origin/" else pageUrl }
            put("Referer", effRef)
            if (origin.isNotBlank()) put("Origin", origin)
            put("User-Agent", CHROME_UA)
        }
        val expanded = buildString {
            val unescaped = (unpackDeanEdwards(rawText) ?: rawText)
                .replace("\\/", "/")
                .replace("\\u0026", "&")
            append(unescaped)
            Regex("""atob\(["']([A-Za-z0-9+/=]{16,})["']\)""").findAll(unescaped).take(5).forEach { mr ->
                val dec = b64Decode(mr.groupValues[1])
                if (dec.isNotBlank()) append('\n').append(dec.replace("\\/", "/"))
            }
        }
        val out = mutableListOf<ExtractedVideoLink>()
        val seen = hashSetOf<String>()
        fun addCandidate(rawCandidate: String, forcedFmt: String? = null) {
            val trimmed = rawCandidate.trim().replace("\\/", "/").replace("\\u0026", "&")
            val abs = when {
                trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
                trimmed.startsWith("//") -> "https:$trimmed"
                trimmed.startsWith("/") && origin.isNotBlank() -> "$origin$trimmed"
                else -> return
            }
            if (isArchiveOrJunk(abs) || !seen.add(abs)) return
            val fmt = forcedFmt ?: inferFormat(abs)
            val q = parseResolutionOrNull(abs) ?: resolutionHint ?: if (fmt == "hls") 1080 else 720
            out += ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} ($hostLabel)",
                url = encodeSpaces(abs),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = fmt,
                headers = reqHdrs,
                isSeekable = true,
                specTag = specHint
            )
        }
        Regex("""["']((?:https?://|//|/)[^"'\s]+\.m3u8[^"'\s]*)["']""", RegexOption.IGNORE_CASE)
            .findAll(expanded).forEach { addCandidate(it.groupValues[1], "hls") }
        Regex("""(?:file|src|hls|url)\s*[:=]\s*["']((?:https?://|//|/)[^"'\s]+?(?:\.m3u8|/master|/playlist)[^"'\s]*)["']""", RegexOption.IGNORE_CASE)
            .findAll(expanded).forEach { addCandidate(it.groupValues[1], "hls") }
        Regex("""["']((?:https?://|//|/)[^"'\s]+\.(?:mp4|mkv|webm)(?:\?[^"'\s]*)?)["']""", RegexOption.IGNORE_CASE)
            .findAll(expanded).forEach { addCandidate(it.groupValues[1]) }
        return out.distinctBy { it.url }
    }

    private suspend fun postEncDecDecrypt(endpointSuffix: String, encryptedText: String): String? {
        if (encryptedText.isBlank()) return null
        val apiBase = runCatching {
            com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getMultiDecryptApiBase().trimEnd('/')
        }.getOrDefault("https://enc-dec.app/api").ifBlank { "https://enc-dec.app/api" }
        val payload = JSONObject().put("text", encryptedText).put("agent", CHROME_UA).toString()
        val body = kotlinx.coroutines.withTimeoutOrNull(6000L) {
            runCatching {
                val req = Request.Builder()
                    .url("$apiBase/$endpointSuffix")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("User-Agent", CHROME_UA)
                    .header("Origin", "https://enc-dec.app")
                    .build()
                client.newCall(req).awaitResponse()?.use { r -> if (r.isSuccessful) r.body.string() else null }
            }.getOrNull()
        }
        if (body.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(body)
            obj.opt("result")?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: body
        }.getOrDefault(body)
    }

    private suspend fun resolveEmbedViaWebViewFallback(
        sourceName: String,
        url: String,
        referer: String,
        hostLabel: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val sniffed = kotlinx.coroutines.withTimeoutOrNull(9000L) {
            runCatching {
                val hdrs = buildMap {
                    if (referer.isNotBlank()) put("Referer", referer)
                }
                com.lagradost.cloudstream3.network.WebViewResolver(
                    interceptUrl = Regex("""(?i)(?:\.(?:m3u8|mp4|mkv|mpd|webm)(?:\?|#|$)|/playlist\.m3u8|/master\.(?:txt|json)|abysscdn|iamcdn|hydrax|neocdn|vidsrc|cloudnestra|vidstack|p2pstream)"""),
                    timeout = 9000L
                ).withMediaContentTypeDetection().resolveUsingWebView(url, referer.ifBlank { null }, hdrs).first
            }.getOrNull()
        } ?: return emptyList()
        val sUrl = sniffed.url.toString()
        if (!sUrl.startsWith("http", ignoreCase = true) || isArchiveOrJunk(sUrl)) return emptyList()
        val outHeaders = linkedMapOf<String, String>()
        sniffed.headers.forEach { (k, v) -> if (v.isNotBlank()) outHeaders[k] = v }
        if (outHeaders.keys.none { it.equals("User-Agent", true) }) outHeaders["User-Agent"] = CHROME_UA
        if (referer.isNotBlank() && outHeaders.keys.none { it.equals("Referer", true) }) outHeaders["Referer"] = referer
        val fmt = if (sUrl.contains(".m3u8", true) || (!sUrl.contains(".mp4", true) && !sUrl.contains(".mkv", true) && !sUrl.contains(".webm", true) && !sUrl.contains(".mpd", true))) "hls" else inferFormat(sUrl)
        val q = parseResolutionOrNull(sUrl) ?: resolutionHint ?: if (fmt == "hls") 1080 else 720
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} ($hostLabel)",
                url = encodeSpaces(sUrl),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = fmt,
                headers = outHeaders,
                isSeekable = true,
                specTag = specHint
            )
        )
    }

    private fun decryptAesCbcHexOrB64(payload: String, key: String, iv: String): String? {
        val clean = payload.trim()
        val rawBytes = if (clean.length % 2 == 0 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            ByteArray(clean.length / 2) { i -> clean.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        } else {
            runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: runCatching { java.util.Base64.getDecoder().decode(clean) }.getOrNull()
                ?: return null
        }
        return runCatching {
            val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                javax.crypto.spec.SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"),
                javax.crypto.spec.IvParameterSpec(iv.toByteArray(Charsets.UTF_8))
            )
            String(cipher.doFinal(rawBytes), Charsets.UTF_8).trimEnd('\u0000')
        }.getOrNull()
    }

    private suspend fun extractVidStack(
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val origin = baseOrigin(url).ifBlank { return emptyList() }
        val frag = url.substringAfter("#", "")
        val id = frag.substringAfter("/").ifBlank {
            Regex("""[?&]id=([^&]+)""").find(url)?.groupValues?.getOrNull(1).orEmpty()
        }
        if (id.isNotBlank()) {
            val apiUrl = "$origin/api/v1/video?id=$id"
            val raw = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                httpGet(apiUrl, referer = "$origin/")
            }?.replace("\n", "")?.replace("\r", "")?.trim().orEmpty()
            if (raw.isNotBlank()) {
                val jsonCandidates = buildList {
                    if (raw.startsWith("{")) add(raw)
                    val keys = listOf("kiemtienmua911ca")
                    val ivs = listOf("1234567890oiuytr", "0123456789abcdef")
                    for (k in keys) {
                        for (iv in ivs) {
                            decryptAesCbcHexOrB64(raw, k, iv)?.takeIf { it.contains("source", true) || it.startsWith("{") }?.let { add(it) }
                        }
                    }
                }
                for (candidateJson in jsonCandidates) {
                    val src = runCatching {
                        JSONObject(candidateJson).optString("source")
                    }.getOrNull().orEmpty().replace("\\/", "/").trim()
                    if (src.startsWith("http", ignoreCase = true) && !isArchiveOrJunk(src)) {
                        val effSrc = src.replace("https://", "http://").let { s ->
                            // Preserve https unless explicitly broken; keep original valid https URL cleanly
                            if (src.contains("https://")) src else s
                        }
                        val q = parseResolutionOrNull(effSrc) ?: resolutionHint ?: 1080
                        return listOf(
                            ExtractedVideoLink(
                                source = sourceName,
                                label = "$sourceName · ${formatQualityLabel(q)} (VidStack)",
                                url = encodeSpaces(effSrc),
                                qualityLabel = formatQualityLabel(q),
                                resolutionNum = q,
                                format = inferFormat(effSrc).let { if (it == "mp4" && effSrc.contains(".m3u8", true)) "hls" else it },
                                headers = mapOf("Referer" to "$origin/", "Origin" to origin, "User-Agent" to CHROME_UA),
                                isSeekable = true,
                                specTag = specHint
                            )
                        )
                    }
                }
            }
        }
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(url, referer = referer.ifBlank { "$origin/" }) }.orEmpty()
        if (html.isNotBlank()) {
            val fromHtml = extractStreamsFromHtmlText(sourceName, url, referer, html, "VidStack", resolutionHint, specHint)
            if (fromHtml.isNotEmpty()) return fromHtml
        }
        return resolveEmbedViaWebViewFallback(sourceName, url, referer, "VidStack", resolutionHint, specHint)
    }

    private suspend fun extractRumbleLike(
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val origin = baseOrigin(url).ifBlank { "https://rumble.com" }
        val vid = Regex("""/embed/([^/?#]+)""").find(url)?.groupValues?.getOrNull(1).orEmpty()
        if (vid.isNotBlank()) {
            val jsonRaw = kotlinx.coroutines.withTimeoutOrNull(7000L) {
                httpGet("$origin/embedJS/u3/?request=video&ver=2&v=$vid", referer = "$origin/")
            }.orEmpty()
            if (jsonRaw.isNotBlank()) {
                val parsed = extractStreamsFromHtmlText(sourceName, url, "$origin/", jsonRaw, "Rumble", resolutionHint, specHint)
                if (parsed.isNotEmpty()) return parsed
            }
            val vodUrl = "$origin/hls-vod/$vid/playlist.m3u8?u=0&b=0"
            val q = resolutionHint ?: 1080
            return listOf(
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · ${formatQualityLabel(q)} (HLS)",
                    url = vodUrl,
                    qualityLabel = formatQualityLabel(q),
                    resolutionNum = q,
                    format = "hls",
                    headers = mapOf("Referer" to "$origin/", "User-Agent" to CHROME_UA),
                    isSeekable = true,
                    specTag = specHint
                )
            )
        }
        val html = kotlinx.coroutines.withTimeoutOrNull(7000L) { httpGet(url, referer = referer.ifBlank { "$origin/" }) }.orEmpty()
        if (html.isNotBlank()) {
            val fromHtml = extractStreamsFromHtmlText(sourceName, url, referer, html, "Rumble", resolutionHint, specHint)
            if (fromHtml.isNotEmpty()) return fromHtml
        }
        return emptyList()
    }

    private suspend fun extractHydraXOrAbyss(
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val origin = baseOrigin(url)
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
            httpGet(url, referer = referer.ifBlank { if (origin.isNotBlank()) "$origin/" else null })
        }.orEmpty()
        if (html.isNotBlank()) {
            val direct = extractStreamsFromHtmlText(sourceName, url, referer.ifBlank { url }, html, "HydraX", resolutionHint, specHint)
            if (direct.isNotEmpty()) return direct

            // Abyss `const datas = "..."` -> enc-dec.app `/dec-abyss` or base64 JSON sources
            val datas = Regex("""const\s+datas\s*=\s*["']([^"']+)["']""").find(html)?.groupValues?.getOrNull(1)
            if (!datas.isNullOrBlank()) {
                val b64Candidate = b64Decode(datas)
                if (b64Candidate.contains("http", true)) {
                    val b64Links = extractStreamsFromHtmlText(sourceName, url, url, b64Candidate, "Abyss", resolutionHint, specHint)
                    if (b64Links.isNotEmpty()) return b64Links
                }
                val decrypted = postEncDecDecrypt("dec-abyss", datas)
                if (!decrypted.isNullOrBlank()) {
                    val abyssLinks = extractStreamsFromHtmlText(sourceName, url, url, decrypted, "Abyss", resolutionHint, specHint)
                    if (abyssLinks.isNotEmpty()) return abyssLinks
                }
            }

            // Abyss / HydraX encoded sources JSON object (`"sources":...` or JSON payload in `/api/source/$slug`)
            val slug = Regex("""[?&]v=([A-Za-z0-9_-]+)""").find(url)?.groupValues?.getOrNull(1)
                ?: url.substringBefore("?").substringAfterLast("/").takeIf { it.isNotBlank() }
            if (!slug.isNullOrBlank() && origin.isNotBlank()) {
                val formEndpoints = listOf(
                    "$origin/api/source/$slug",
                    "https://api.hydrax.net/$slug",
                    "https://multi.idocdn.com/guest"
                )
                for (ep in formEndpoints) {
                    val body = kotlinx.coroutines.withTimeoutOrNull(4500L) {
                        runCatching {
                            val form = okhttp3.FormBody.Builder().add("slug", slug).add("r", referer).build()
                            val req = Request.Builder()
                                .url(ep)
                                .post(form)
                                .header("User-Agent", CHROME_UA)
                                .header("Referer", url)
                                .header("Origin", origin)
                                .build()
                            client.newCall(req).awaitResponse()?.use { r -> if (r.isSuccessful) r.body.string() else null }
                        }.getOrNull()
                    }.orEmpty()
                    if (body.isNotBlank()) {
                        val parsed = extractStreamsFromHtmlText(sourceName, ep, url, body, "HydraX", resolutionHint, specHint)
                        if (parsed.isNotEmpty()) return parsed
                    }
                }
            }
        }
        return resolveEmbedViaWebViewFallback(sourceName, url, referer, "HydraX", resolutionHint, specHint)
    }

    private suspend fun extractNeoCdn(
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
            httpGet(url, referer = referer.ifBlank { baseOrigin(url) + "/" })
        }.orEmpty()
        if (html.isNotBlank()) {
            val direct = extractStreamsFromHtmlText(sourceName, url, referer.ifBlank { url }, html, "NeoCDN", resolutionHint, specHint)
            if (direct.isNotEmpty()) return direct
        }
        val origin = baseOrigin(url)
        val vidId = Regex("""[?&](?:id|v|file)=([A-Za-z0-9_-]+)""").find(url)?.groupValues?.getOrNull(1)
            ?: url.substringBefore("?").substringAfterLast("/").takeIf { it.length >= 4 }
        if (origin.isNotBlank() && !vidId.isNullOrBlank()) {
            val apiUrl = "$origin/api/source/$vidId"
            val jsonResp = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                runCatching {
                    val form = okhttp3.FormBody.Builder().add("r", referer).add("d", origin.removePrefix("https://").removePrefix("http://")).build()
                    val req = Request.Builder()
                        .url(apiUrl)
                        .post(form)
                        .header("User-Agent", CHROME_UA)
                        .header("Referer", url)
                        .header("Origin", origin)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .build()
                    client.newCall(req).awaitResponse()?.use { r -> if (r.isSuccessful) r.body.string() else null }
                }.getOrNull()
            }.orEmpty()
            if (jsonResp.isNotBlank()) {
                val parsed = extractStreamsFromHtmlText(sourceName, apiUrl, url, jsonResp, "NeoCDN", resolutionHint, specHint)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return resolveEmbedViaWebViewFallback(sourceName, url, referer, "NeoCDN", resolutionHint, specHint)
    }

    private suspend fun extractVidSrc(
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val origin = baseOrigin(url)
        val html = kotlinx.coroutines.withTimeoutOrNull(8000L) {
            httpGet(url, referer = referer.ifBlank { if (origin.isNotBlank()) "$origin/" else null })
        }.orEmpty()
        if (html.isNotBlank()) {
            val direct = extractStreamsFromHtmlText(sourceName, url, referer.ifBlank { url }, html, "VidSrc", resolutionHint, specHint)
            if (direct.isNotEmpty()) return direct

            val doc = Jsoup.parse(html, url)
            val iframeSrc = doc.selectFirst("iframe#player_iframe[src], iframe[src*='rcp'], iframe[src]")?.attr("abs:src")
                ?.trim()?.takeIf { it.startsWith("http") && it != url }
            if (iframeSrc != null) {
                val nestedHtml = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                    httpGet(iframeSrc, referer = url)
                }.orEmpty()
                if (nestedHtml.isNotBlank()) {
                    val nestedDirect = extractStreamsFromHtmlText(sourceName, iframeSrc, url, nestedHtml, "VidSrc", resolutionHint, specHint)
                    if (nestedDirect.isNotEmpty()) return nestedDirect
                    val nestedOrigin = baseOrigin(iframeSrc)
                    val nextSrc = Regex("""src\s*:\s*['"]([^'"]*(?:prorcp|srcrcp)[^'"]*)['"]""").find(nestedHtml)?.groupValues?.getOrNull(1)
                        ?.let { rel ->
                            when {
                                rel.startsWith("http") -> rel
                                rel.startsWith("//") -> "https:$rel"
                                rel.startsWith("/") && nestedOrigin.isNotBlank() -> "$nestedOrigin$rel"
                                else -> null
                            }
                        }
                    if (nextSrc != null) {
                        val proHtml = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(nextSrc, referer = iframeSrc) }.orEmpty()
                        if (proHtml.isNotBlank()) {
                            val proDirect = extractStreamsFromHtmlText(sourceName, nextSrc, iframeSrc, proHtml, "VidSrc", resolutionHint, specHint)
                            if (proDirect.isNotEmpty()) return proDirect
                        }
                    }
                }
            }
        }
        return resolveEmbedViaWebViewFallback(sourceName, url, referer, "VidSrc", resolutionHint, specHint)
    }

    private suspend fun extractOkRu(
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
            httpGet(
                url = url,
                referer = referer.ifBlank { "https://ok.ru/" },
                extraHeaders = mapOf("Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            )
        }.orEmpty()
        if (html.isBlank()) return emptyList()
        val rawOpt = Jsoup.parse(html, url).selectFirst("[data-module=OKVideo], div[data-options]")
            ?.attr("data-options")
            .orEmpty()
            .ifBlank {
                Regex("""data-options="([^"]+)"""").find(html)?.groupValues?.getOrNull(1)
                    ?.replace("&quot;", "\"")
                    .orEmpty()
            }
        if (rawOpt.isNotBlank()) {
            val origRedirect = Regex(""""originalUrl"\s*:\s*"([^"]+)"""").find(rawOpt)?.groupValues?.getOrNull(1)
                ?.replace("\\/", "/")
            if (!origRedirect.isNullOrBlank() && origRedirect.startsWith("http") &&
                !origRedirect.contains("ok.ru") && !origRedirect.contains("odnoklassniki.")
            ) {
                val delegated = extractAny(sourceName, origRedirect, url, 1, resolutionHint, null, specHint)
                if (delegated.isNotEmpty()) return delegated
            }
            val videos = runCatching {
                val obj = JSONObject(rawOpt)
                val metaRaw = obj.optJSONObject("flashvars")?.optString("metadata").orEmpty()
                val meta = JSONObject(metaRaw)
                val okHeaders = mapOf(
                    "Referer" to "https://ok.ru/",
                    "Origin" to "https://ok.ru",
                    "User-Agent" to CHROME_UA
                )
                val out = mutableListOf<ExtractedVideoLink>()
                val hlsMaster = meta.optString("hlsMasterPlaylistUrl").ifBlank { meta.optString("hlsManifestUrl") }
                    .replace("\\u0026", "&").replace("\\/", "/")
                if (hlsMaster.startsWith("http")) {
                    val q = resolutionHint ?: 1080
                    out += ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName · HLS (OkRu)",
                        url = hlsMaster,
                        qualityLabel = formatQualityLabel(q),
                        resolutionNum = q,
                        format = "hls",
                        headers = okHeaders,
                        isSeekable = true,
                        specTag = specHint
                    )
                }
                val vArr = meta.optJSONArray("videos")
                if (vArr != null) {
                    val mp4s = mutableListOf<ExtractedVideoLink>()
                    for (i in 0 until vArr.length()) {
                        val vObj = vArr.optJSONObject(i) ?: continue
                        val vUrl = vObj.optString("url").replace("\\u0026", "&").replace("\\/", "/")
                        if (!vUrl.startsWith("http")) continue
                        val q = parseResolutionOrNull(vObj.optString("name")) ?: 720
                        mp4s += ExtractedVideoLink(
                            source = sourceName,
                            label = "$sourceName · ${formatQualityLabel(q)} (OkRu)",
                            url = vUrl,
                            qualityLabel = formatQualityLabel(q),
                            resolutionNum = q,
                            format = "mp4",
                            headers = okHeaders,
                            isSeekable = true,
                            specTag = specHint
                        )
                    }
                    out.addAll(mp4s.sortedByDescending { it.resolutionNum })
                }
                out
            }.getOrNull().orEmpty()
            if (videos.isNotEmpty()) return videos
        }
        return extractStreamsFromHtmlText(sourceName, url, referer, html, "OkRu", resolutionHint, specHint)
    }

    private suspend fun extractSibNet(
        sourceName: String,
        url: String,
        referer: String,
        resolutionHint: Int?,
        specHint: String
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
            httpGet(url, referer = referer.ifBlank { "https://video.sibnet.ru/" })
        }.orEmpty()
        if (html.isBlank()) return emptyList()
        val m = Regex("""player\.src\(\[\{\s*src:\s*["']([^"']+)["']""").find(html)?.groupValues?.getOrNull(1)
            ?: return extractStreamsFromHtmlText(sourceName, url, referer, html, "SibNet", resolutionHint, specHint)
        val abs = when {
            m.startsWith("http") -> m
            m.startsWith("//") -> "https:$m"
            else -> "https://video.sibnet.ru$m"
        }
        val q = resolutionHint ?: 720
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (SibNet)",
                url = encodeSpaces(abs),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = inferFormat(abs),
                headers = mapOf("Referer" to url, "User-Agent" to CHROME_UA),
                isSeekable = true,
                specTag = specHint
            )
        )
    }

    suspend fun decodeRedirectLinks(url: String): String {
        return runCatching {
            val html = httpGet(url) ?: return ""
            val regex = Regex("""s\('o','([A-Za-z0-9+/=]+)'\)|ck\('_wp_http_\d+','([^']+)'""")
            val combined = regex.findAll(html)
                .mapNotNull { it.groups[1]?.value ?: it.groups[2]?.value }
                .joinToString("")
            if (combined.isEmpty()) return ""
            val decodedJson = b64Decode(rot13(b64Decode(b64Decode(combined))))
            val obj = JSONObject(decodedJson)
            val oUrl = b64Decode(obj.optString("o", "")).trim()
            if (oUrl.startsWith("http")) return oUrl
            val data = b64Encode(obj.optString("data", ""))
            val blogUrl = obj.optString("blog_url", "").trim()
            if (blogUrl.isNotEmpty() && data.isNotEmpty()) {
                val reHtml = httpGet("$blogUrl?re=$data") ?: ""
                val direct = Jsoup.parse(reHtml).selectFirst("body")?.text()?.trim().orEmpty()
                if (direct.startsWith("http")) return direct
            }
            ""
        }.getOrDefault("")
    }

    fun unpackDeanEdwards(html: String): String? {
        val m = Regex("""eval\(function\(p,a,c,k,e,[dr]\)\{.*?\}\('(.*?)',(\d+),(\d+),'(.*?)'\.split\('\|'\)""", RegexOption.DOT_MATCHES_ALL)
            .find(html) ?: return null
        val payload = m.groupValues[1].replace("\\'", "'").replace("\\\\", "\\")
        val radix = m.groupValues[2].toIntOrNull() ?: return null
        val count = m.groupValues[3].toIntOrNull() ?: return null
        val symtab = m.groupValues[4].split('|')
        if (symtab.isEmpty()) return null

        val dict = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        fun unbase(tok: String): Int {
            if (radix in 2..36) return tok.toIntOrNull(radix) ?: -1
            var acc = 0
            for (ch in tok) {
                val digit = dict.indexOf(ch)
                if (digit < 0 || digit >= radix) return -1
                acc = acc * radix + digit
            }
            return acc
        }
        return Regex("""\b[0-9a-zA-Z]+\b""").replace(payload) { mr ->
            val idx = unbase(mr.value)
            if (idx in 0 until count && idx < symtab.size && symtab[idx].isNotEmpty()) {
                symtab[idx]
            } else {
                mr.value
            }
        }
    }

    fun parseSizeInfo(text: String?): Pair<Long, String>? {
        val raw = text?.trim().orEmpty()
        if (raw.isBlank()) return null
        val m = Regex("""(\d+(?:\.\d+)?)\s*(TB|GB|MB)\b""", RegexOption.IGNORE_CASE).find(raw) ?: return null
        val num = m.groupValues[1].toDoubleOrNull() ?: return null
        if (num <= 0.0) return null
        val unit = m.groupValues[2].uppercase()
        val mult = when (unit) {
            "TB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            "GB" -> 1024.0 * 1024.0 * 1024.0
            else -> 1024.0 * 1024.0
        }
        val bytes = (num * mult).toLong()
        return bytes to (formatBytes(bytes) ?: "$num $unit")
    }

    fun formatBytes(bytes: Long): String? {
        if (bytes <= 0L) return null
        return when {
            bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f GB", bytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.0f MB", bytes.toDouble() / (1024.0 * 1024.0))
            else -> null
        }
    }

    fun parseResolutionOrNull(text: String): Int? {
        val l = text.lowercase()
        return when {
            l.contains("2160") || Regex("""\b4k\b""").containsMatchIn(l) || l.contains("uhd") -> 2160
            l.contains("1440") || Regex("""\b2k\b""").containsMatchIn(l) -> 1440
            l.contains("1080") || l.contains("fhd") -> 1080
            l.contains("720") || Regex("""\bhd\b""").containsMatchIn(l) -> 720
            l.contains("480") -> 480
            l.contains("360") -> 360
            else -> null
        }
    }

    fun parseResolution(text: String): Int = parseResolutionOrNull(text) ?: 1080

    fun normalizeDimensionsToHeight(width: Int, height: Int): Int {
        return when {
            width >= 3500 || height >= 2000 -> 2160
            width >= 2400 || height >= 1400 -> 1440
            width >= 1800 || height >= 1000 -> 1080
            width >= 1200 || height >= 700 -> 720
            width >= 800 || height >= 450 -> 480
            width >= 600 || height >= 340 -> 360
            else -> height
        }
    }

    fun inferResolutionFromSize(bytes: Long?): Int? {
        if (bytes == null || bytes <= 0L) return null
        return when {
            bytes < 600L * 1024L * 1024L -> 480
            bytes < 1_350L * 1024L * 1024L -> 720
            else -> 1080
        }
    }

    fun extractBytesParam(url: String): Long? =
        Regex("""[?&]bytes=(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 0L }

    fun extractSpecTag(text: String?): String {
        if (text.isNullOrBlank()) return ""
        val l = text.lowercase()
        val coreTags = mutableListOf<String>()
        when {
            l.contains("remux") -> coreTags += "REMUX"
            l.contains("bluray") || l.contains("bdrip") || l.contains("brrip") -> coreTags += "BluRay"
            l.contains("web-dl") || l.contains("webdl") -> coreTags += "WEB-DL"
            l.contains("webrip") -> coreTags += "WEBRip"
            l.contains("hdts") || l.contains("hdcam") || l.contains("camrip") -> coreTags += "CAM"
        }
        when {
            l.contains("x265") || l.contains("hevc") || l.contains("h.265") || l.contains("h265") -> coreTags += "HEVC"
            l.contains("av1") -> coreTags += "AV1"
            l.contains("x264") || l.contains("h.264") || l.contains("h264") || l.contains("avc") -> coreTags += "x264"
        }
        if (l.contains("10bit") || l.contains("10-bit") || l.contains("10 bit")) coreTags += "10bit"
        val hdrTag = when {
            l.contains("dolby vision") || l.contains("dovi") || Regex("""\bdv\b""").containsMatchIn(l) -> "DV"
            l.contains("hdr10+") -> "HDR10+"
            l.contains("hdr10") -> "HDR10"
            l.contains("hdr") -> "HDR"
            else -> null
        }
        val audioTag = when {
            l.contains("truehd") && l.contains("atmos") -> "TrueHD Atmos"
            l.contains("atmos") -> "Atmos"
            l.contains("truehd") -> "TrueHD"
            l.contains("dts-hd") || l.contains("dtshd") || l.contains("dts hd") -> "DTS-HD"
            l.contains("ddp") || l.contains("dd+") || l.contains("e-ac-3") || l.contains("eac3") -> {
                if (l.contains("7.1") || Regex("""\b7\s+1\b""").containsMatchIn(l)) "DD+ 7.1"
                else if (l.contains("5.1") || Regex("""\b5\s+1\b""").containsMatchIn(l)) "DD+ 5.1"
                else "DD+"
            }
            l.contains("dd 5.1") || l.contains("dd5.1") || (l.contains("ac3") && l.contains("5.1")) -> "DD 5.1"
            l.contains("dts") -> "DTS"
            l.contains("7.1") -> "7.1"
            l.contains("5.1") -> "5.1"
            else -> null
        }
        return (coreTags.take(2) + listOfNotNull(hdrTag, audioTag)).joinToString(" ")
    }

    fun formatQualityLabel(res: Int): String = when {
        res >= 2160 -> "2160p 4K"
        res >= 1440 -> "1440p"
        res >= 1080 -> "1080p"
        res >= 720 -> "720p"
        res >= 480 -> "480p"
        else -> "${res}p"
    }

    fun baseOrigin(url: String): String = try {
        val u = URI(url)
        if (u.scheme != null && u.host != null) "${u.scheme}://${u.host}" else ""
    } catch (_: Exception) {
        ""
    }

    fun b64Decode(s: String): String = try {
        String(Base64.decode(s.trim(), Base64.DEFAULT), Charsets.UTF_8)
    } catch (_: Exception) {
        ""
    }

    fun b64Encode(s: String): String = try {
        Base64.encodeToString(s.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    } catch (_: Exception) {
        ""
    }

    private fun rot13(value: String): String = value.map { ch ->
        when (ch) {
            in 'A'..'Z' -> ('A'.code + (ch.code - 'A'.code + 13) % 26).toChar()
            in 'a'..'z' -> ('a'.code + (ch.code - 'a'.code + 13) % 26).toChar()
            else -> ch
        }
    }.joinToString("")

    internal fun isArchiveFileUrl(url: String): Boolean {
        val clean = url.substringBefore("?").substringBefore("#").lowercase().trim()
        return clean.endsWith(".zip") || clean.endsWith(".rar") || clean.endsWith(".7z") ||
            clean.endsWith(".tar") || clean.endsWith(".tar.gz")
    }

    private fun isNonDownloadableJunk(url: String): Boolean {
        val clean = url.substringBefore("?").substringBefore("#").lowercase().trim()
        return clean.endsWith(".apk") || clean.contains("/cflare/") || clean.contains("t.me/")
    }

    private fun isArchiveOrJunk(url: String): Boolean =
        isArchiveFileUrl(url) || isNonDownloadableJunk(url)

    internal fun inferArchiveFormat(textOrUrl: String, contentType: String = "", disposition: String = ""): String {
        val l = "$textOrUrl $disposition".lowercase()
        val ct = contentType.lowercase()
        return when {
            l.contains(".7z") || ct.contains("x-7z") -> "7z"
            l.contains(".rar") || ct.contains("rar") -> "rar"
            l.contains(".tar.gz") || l.contains(".tgz") -> "tar.gz"
            else -> "zip"
        }
    }

    private fun isArchiveContentOrMagic(
        cleanUrl: String,
        ct: String,
        disp: String,
        magic: ByteArray,
        n: Int
    ): Boolean {
        val hasPkZipMagic = n >= 2 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()
        val hasRarMagic = n >= 4 && magic[0] == 0x52.toByte() && magic[1] == 0x61.toByte() &&
            magic[2] == 0x72.toByte() && magic[3] == 0x21.toByte()
        val has7zMagic = n >= 4 && magic[0] == 0x37.toByte() && magic[1] == 0x7A.toByte() &&
            magic[2] == 0xBC.toByte() && magic[3] == 0xAF.toByte()
        return isArchiveFileUrl(cleanUrl) ||
            isArchiveFileUrl(disp) ||
            ct.contains("application/zip") ||
            ct.contains("x-zip") ||
            ct.contains("x-rar") ||
            ct.contains("vnd.rar") ||
            ct.contains("x-7z") ||
            hasPkZipMagic ||
            hasRarMagic ||
            has7zMagic
    }

    private fun isDirectVideoUrl(lower: String): Boolean {
        val clean = lower.substringBefore("?")
        return clean.endsWith(".mp4") || clean.endsWith(".mkv") || clean.endsWith(".m3u8") ||
            lower.contains("video-downloads.googleusercontent.com")
    }

    private fun inferFormat(textOrUrl: String): String {
        val l = textOrUrl.substringBefore("?").lowercase()
        return when {
            isArchiveFileUrl(l) -> inferArchiveFormat(l)
            l.contains(".m3u8") -> "hls"
            l.contains(".mkv") || l.contains("matroska") -> "mkv"
            else -> "mp4"
        }
    }

    /**
     * Probes candidate stream URLs concurrently with a small byte-range request so dead 404/403/500
     * mirrors or HTML error pages are removed, separating playable video streams from verified
     * non-streamable downloadable files (`.zip`, `.mkv.zip`, `.rar`, `.7z`, etc.).
     */
    private enum class ProbeStatus { LIVE, DOWNLOAD_ONLY, DEAD_DEFINITE, REJECTED_RANGE, TRANSIENT_ERROR }

    suspend fun filterPlayable(links: List<ExtractedVideoLink>): List<ExtractedVideoLink> =
        probePlayableAndDownloadable(links).playable

    internal suspend fun probePlayableAndDownloadable(links: List<ExtractedVideoLink>): PlayableProbeResult = coroutineScope {
        if (links.isEmpty()) return@coroutineScope PlayableProbeResult(emptyList())
        val probeClient = client.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        val confirmedDead = java.util.Collections.synchronizedSet(mutableSetOf<String>())

        suspend fun probeRequest(
            link: ExtractedVideoLink,
            useCustomHeaders: Boolean,
            rangeSpec: String?
        ): Pair<ProbeStatus, ExtractedVideoLink?> {
            val t0 = System.currentTimeMillis()
            return runCatching {
                val cleanTargetUrl = unwrapRedirectWrapperUrl(link.url)
                if (isNonDownloadableJunk(cleanTargetUrl)) return@runCatching ProbeStatus.DEAD_DEFINITE to null
                val customUa = if (useCustomHeaders) {
                    link.headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                        ?.value?.takeIf { it.isNotBlank() }
                } else null
                val effectiveUa = customUa ?: CHROME_UA
                val req = Request.Builder()
                    .url(encodeSpaces(cleanTargetUrl))
                    .header("User-Agent", effectiveUa)
                    .header("Accept-Encoding", "identity")
                    .apply {
                        if (!rangeSpec.isNullOrBlank()) header("Range", rangeSpec)
                        if (useCustomHeaders) {
                            link.headers.forEach { (k, v) ->
                                if (!k.equals("User-Agent", ignoreCase = true) &&
                                    !k.equals("Range", ignoreCase = true) &&
                                    !k.equals("Accept-Encoding", ignoreCase = true) &&
                                    v.isNotBlank()
                                ) header(k, v)
                            }
                        }
                    }
                    .build()
                probeClient.newCall(req).awaitResponse()?.use { resp ->
                    val code = resp.code
                    val finalResolved = unwrapRedirectWrapperUrl(resp.request.url.toString())
                    if (isNonDownloadableJunk(finalResolved)) {
                        return@runCatching ProbeStatus.DEAD_DEFINITE to null
                    }
                    if (!rangeSpec.isNullOrBlank() && code in listOf(400, 405, 416, 501)) {
                        return@runCatching ProbeStatus.REJECTED_RANGE to null
                    }
                    if (code in listOf(401, 403, 404, 410, 451, 500, 502, 503, 504)) {
                        return@runCatching ProbeStatus.DEAD_DEFINITE to null
                    }
                    if (code !in listOf(200, 206)) {
                        return@runCatching ProbeStatus.TRANSIENT_ERROR to null
                    }
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    val disp = resp.header("Content-Disposition").orEmpty()
                    val isM3uHint = link.format.equals("hls", ignoreCase = true) ||
                        link.format.equals("m3u8", ignoreCase = true) ||
                        cleanTargetUrl.contains(".m3u8", ignoreCase = true) ||
                        ct.contains("mpegurl")
                    val bytes = ByteArray(16)
                    val n = resp.body.byteStream().read(bytes)
                    val head = if (n >= 1) {
                        String(bytes, 0, n, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
                    } else ""
                    val isExtM3uBody = head.startsWith("#EXTM3U")
                    val isM3u = isM3uHint || isExtM3uBody
                    if (!isExtM3uBody && (
                        ct.contains("text/html") || ct.contains("application/xhtml") ||
                        ct.contains("application/json") || ct.contains("javascript") ||
                        (!isM3u && ct.startsWith("text/"))
                    )) {
                        return@runCatching ProbeStatus.DEAD_DEFINITE to null
                    }
                    if (n >= 1) {
                        if (head.startsWith("<") || head.startsWith("{")) {
                            return@runCatching ProbeStatus.DEAD_DEFINITE to null
                        }
                        if (isM3u && !head.startsWith("#EXT")) {
                            return@runCatching ProbeStatus.DEAD_DEFINITE to null
                        }
                    }
                    val acceptRanges = resp.header("Accept-Ranges").orEmpty()
                    val contentRange = resp.header("Content-Range").orEmpty()
                    val totalFromRange = contentRange.substringAfter("/", "").trim().toLongOrNull()?.takeIf { it > 0L }
                    val contentLen = resp.header("Content-Length")?.trim()?.toLongOrNull()?.takeIf { it > 65536L }
                    val discoveredBytes = link.sizeBytes ?: totalFromRange ?: if (code == 200) contentLen else null
                    val discoveredLabel = link.sizeLabel ?: discoveredBytes?.let { formatBytes(it) }
                    val hasByteRange = code == 206 ||
                        contentRange.startsWith("bytes", ignoreCase = true) ||
                        acceptRanges.equals("bytes", ignoreCase = true)
                    val explicitNoRange = !rangeSpec.isNullOrBlank() && code == 200 && !hasByteRange
                    val seekable = isM3u || hasByteRange || !explicitNoRange
                    val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                    val cleanHeaders = if (useCustomHeaders) {
                        link.headers.filterKeys { !it.equals("Range", ignoreCase = true) }
                    } else {
                        mapOf("User-Agent" to effectiveUa)
                    }
                    val isArchive = link.isDownloadOnly ||
                        isArchiveContentOrMagic(cleanTargetUrl, ct, disp, bytes, n) ||
                        isArchiveContentOrMagic(finalResolved, ct, disp, bytes, n)
                    if (isArchive) {
                        val arcFmt = inferArchiveFormat("$cleanTargetUrl $finalResolved $disp ${link.label}", ct, disp)
                        return@runCatching ProbeStatus.DOWNLOAD_ONLY to link.copy(
                            url = encodeSpaces(finalResolved),
                            format = arcFmt,
                            headers = cleanHeaders,
                            isSeekable = seekable,
                            responseMs = elapsed,
                            sizeBytes = discoveredBytes,
                            sizeLabel = discoveredLabel,
                            isDownloadOnly = true
                        )
                    }
                    val detectedFormat = if (isM3u) "hls" else link.format
                    ProbeStatus.LIVE to link.copy(
                        url = encodeSpaces(finalResolved),
                        format = detectedFormat,
                        headers = cleanHeaders,
                        isSeekable = seekable,
                        responseMs = elapsed,
                        sizeBytes = discoveredBytes,
                        sizeLabel = discoveredLabel,
                        isDownloadOnly = false
                    )
                } ?: (ProbeStatus.TRANSIENT_ERROR to null)
            }.getOrElse { ProbeStatus.TRANSIENT_ERROR to null }
        }

        suspend fun probeWithNonZeroRangeFallback(
            targetLink: ExtractedVideoLink,
            useCustomHeaders: Boolean
        ): Pair<ProbeStatus, ExtractedVideoLink?> {
            var res = probeRequest(targetLink, useCustomHeaders, "bytes=0-255")
            if (res.first == ProbeStatus.REJECTED_RANGE) {
                res = probeRequest(targetLink, useCustomHeaders, "bytes=1024-1279")
                if (res.first == ProbeStatus.REJECTED_RANGE) {
                    res = probeRequest(targetLink, useCustomHeaders, null)
                }
            } else if (res.first == ProbeStatus.LIVE && res.second?.isSeekable == false && res.second?.format != "hls") {
                val offsetCheck = probeRequest(targetLink, useCustomHeaders, "bytes=1024-1279")
                if (offsetCheck.first == ProbeStatus.LIVE && offsetCheck.second?.isSeekable == true) {
                    res = offsetCheck
                } else if (offsetCheck.first != ProbeStatus.LIVE && offsetCheck.first != ProbeStatus.DEAD_DEFINITE && offsetCheck.first != ProbeStatus.DOWNLOAD_ONLY) {
                    res = res.first to res.second?.copy(isSeekable = true)
                }
            }
            return res
        }

        val checks = links.take(28).map { link ->
            async(Dispatchers.IO) {
                kotlinx.coroutines.withTimeoutOrNull(8500L) {
                    var res = probeWithNonZeroRangeFallback(link, useCustomHeaders = true)
                    if (res.first != ProbeStatus.LIVE && res.first != ProbeStatus.DOWNLOAD_ONLY &&
                        link.headers.any { !it.key.equals("User-Agent", true) }
                    ) {
                        val noHdrRes = probeWithNonZeroRangeFallback(link, useCustomHeaders = false)
                        if (noHdrRes.first == ProbeStatus.LIVE || noHdrRes.first == ProbeStatus.DOWNLOAD_ONLY || noHdrRes.first == ProbeStatus.DEAD_DEFINITE) {
                            res = noHdrRes
                        }
                    }
                    if (res.first == ProbeStatus.DEAD_DEFINITE) {
                        confirmedDead.add(link.url)
                    }
                    res.second
                }
            }
        }.awaitAll().filterNotNull()

        val verifiedPlayable = checks.filterNot { it.isDownloadOnly }
        val verifiedDownloadOnly = checks.filter { it.isDownloadOnly }
        if (verifiedPlayable.isNotEmpty() || verifiedDownloadOnly.isNotEmpty()) {
            PlayableProbeResult(playable = verifiedPlayable, downloadableOnly = verifiedDownloadOnly)
        } else if (com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isUnverifiedCdnFallbackEnabled()) {
            val fallbackPlayable = links.filter { !it.isDownloadOnly && it.url !in confirmedDead && !isArchiveOrJunk(it.url) }.take(6)
            PlayableProbeResult(playable = fallbackPlayable, downloadableOnly = emptyList())
        } else {
            PlayableProbeResult(emptyList())
        }
    }

    private fun encodeSpaces(url: String): String = url.replace(" ", "%20")

    private val HTML_MEDIA_MP4_REGEX =
        Regex("""https?://[^\s"'<>\\`]+\.(?:mp4|webm|m4v)(?:\?[^\s"'<>\\`]*)?""", RegexOption.IGNORE_CASE)
    private val HTML_MEDIA_M3U8_REGEX =
        Regex("""https?://[^\s"'<>\\`]+\.m3u8(?:\?[^\s"'<>\\`]*)?""", RegexOption.IGNORE_CASE)
    private val HTML_VIDEO_SRC_REGEX =
        Regex("""<(?:video|source)[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)

    /**
     * Extracts plaintext SSR progressive MP4 / WebM / HLS media URLs directly from a watch page HTML
     * when a plugin returns encrypted/broken API tokens (e.g. XHamster `vi.xhspot.com` 404 HTML links).
     */
    internal fun extractDirectStreamsFromHtmlText(
        html: String,
        pageUrl: String,
        sourceName: String = "CS3",
        referer: String? = null
    ): List<ExtractedVideoLink> {
        if (html.isBlank()) return emptyList()

        val normalized = html
            .replace("\\/", "/")
            .replace("\\u0026", "&", ignoreCase = true)
            .replace("\\u002f", "/", ignoreCase = true)
            .replace("\\u003d", "=", ignoreCase = true)
            .replace("&amp;", "&")

        val base = referer?.takeIf { it.startsWith("http", ignoreCase = true) } ?: pageUrl
        val origin = baseOrigin(base)
        val refHeader = if (origin.isNotBlank()) "$origin/" else base

        data class RawMediaCand(
            val url: String,
            val format: String,
            val isAv1: Boolean,
            val resNum: Int
        )

        val candidates = LinkedHashMap<String, RawMediaCand>()

        fun consider(rawUrl: String, hintFormat: String? = null) {
            val clean = rawUrl.trim().trimEnd(')', ',', '.', ';', '\'', '"')
            if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
                return
            }
            if (clean.contains('{') || clean.contains('}')) return
            val lower = clean.lowercase()
            val noQuery = lower.substringBefore("?")
            if (Regex("""^https?://thumb[^/]*\.""", RegexOption.IGNORE_CASE).containsMatchIn(lower) ||
                Regex("""\.t\.(?:mp4|webm|m4v)$""", RegexOption.IGNORE_CASE).containsMatchIn(noQuery) ||
                Regex("""/(?:previews?|thumbs?|thumbnails?|sprites?|trailers?)/""", RegexOption.IGNORE_CASE).containsMatchIn(lower) ||
                Regex("""_(?:preview|thumb|teaser|sprite)\.(?:mp4|webm|m4v)""", RegexOption.IGNORE_CASE).containsMatchIn(lower)
            ) {
                return
            }

            val fmt = hintFormat ?: when {
                noQuery.endsWith(".m3u8") -> "hls"
                noQuery.endsWith(".webm") -> "webm"
                else -> "mp4"
            }
            if (fmt != "hls" && (lower.contains("_tpl_") || lower.contains("tpl_"))) {
                return
            }

            val resNum = parseResolutionOrNull(clean) ?: 0
            val isAv1 = Regex("""\.av1\.|[._-]av1[._-]""", RegexOption.IGNORE_CASE).containsMatchIn(noQuery)
            candidates.putIfAbsent(clean, RawMediaCand(clean, fmt, isAv1, resNum))
        }

        HTML_MEDIA_MP4_REGEX.findAll(normalized).forEach { consider(it.value) }
        HTML_MEDIA_M3U8_REGEX.findAll(normalized).forEach { consider(it.value, "hls") }
        HTML_VIDEO_SRC_REGEX.findAll(normalized).forEach { m ->
            val u = m.groupValues.getOrElse(1) { "" }
            val lower = u.lowercase()
            val fmt = when {
                lower.contains(".m3u8") -> "hls"
                lower.contains(".webm") -> "webm"
                else -> "mp4"
            }
            consider(u, fmt)
        }

        if (candidates.isEmpty()) return emptyList()

        val sorted = candidates.values.sortedByDescending { c ->
            (if (c.isAv1) 0 else 10_000) +
                (when (c.format) { "mp4" -> 2_000; "hls" -> 1_000; else -> 500 }) +
                (if (c.resNum > 0) c.resNum else 480)
        }

        return sorted.map { c ->
            val qLabel = when {
                c.resNum > 0 -> formatQualityLabel(c.resNum)
                c.format == "hls" -> "Auto (HLS)"
                else -> "Auto"
            }
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName ($qLabel)",
                url = c.url,
                qualityLabel = qLabel,
                resolutionNum = if (c.resNum > 0) c.resNum else if (c.format == "hls") 720 else 480,
                format = c.format,
                headers = mapOf("Referer" to refHeader),
                isSeekable = true,
                responseMs = 0L
            )
        }
    }

    internal suspend fun extractDirectStreamsFromPageHtml(
        pageUrl: String,
        sourceName: String = "CS3",
        referer: String? = null
    ): List<ExtractedVideoLink> {
        val html = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
            httpGet(pageUrl, referer ?: pageUrl)
        } ?: return emptyList()
        val candidates = extractDirectStreamsFromHtmlText(html, pageUrl, sourceName, referer)
        if (candidates.isEmpty()) return emptyList()
        return filterPlayable(candidates)
    }
}
