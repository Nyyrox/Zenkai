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
    val isSeekable: Boolean = false,
    val responseMs: Long = Long.MAX_VALUE,
    val sizeBytes: Long? = null,
    val sizeLabel: String? = null,
    val specTag: String = ""
)

/**
 * Shared HTTP / Jsoup / Extractor hub adapted from CloudStream CSX extractors.
 * Resolves HubCloud, VCloud, GDFlix, HubDrive, HBLinks, FastDL, NexDrive, Pixeldrain,
 * BuzzServer, and VidHidePro/HDStream4u links into direct ExoPlayer-ready MP4/MKV/M3U8 streams.
 */
internal object CloudStreamLinkExtractor {

    private const val TAG = "CSLinkExtractor"
    private const val URLS_CONFIG_ENDPOINT =
        "https://raw.githubusercontent.com/SaurabhKaperwan/Utils/refs/heads/main/urls.json"
    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"

    private const val URL_CACHE_TTL_MS = 60 * 60 * 1000L // 1 hour

    @Volatile
    private var cachedDynamicUrls: JSONObject? = null

    @Volatile
    private var dynamicUrlsExpiresAtMs: Long = 0L

    private val client = OkHttpClient.Builder()
        .dispatcher(okhttp3.Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .connectTimeout(9, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    @Volatile
    internal var sessionCookieFetcher: (suspend (String) -> Map<String, String>)? = null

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
            cfg = runCatching {
                val raw = httpGet(URLS_CONFIG_ENDPOINT)
                if (!raw.isNullOrBlank()) JSONObject(raw) else null
            }.getOrNull()
            if (cfg != null) {
                cachedDynamicUrls = cfg
                dynamicUrlsExpiresAtMs = now + URL_CACHE_TTL_MS
            }
        }
        val resolved = cfg?.optString(key).orEmpty().trim().trimEnd('/')
        if (resolved.startsWith("http")) resolved else fallback.trimEnd('/')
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

    suspend fun httpGet(
        url: String,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        origin: String? = null
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(encodeSpaces(url))
                .header("User-Agent", CHROME_UA)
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

    suspend fun extractAny(
        sourceName: String,
        rawUrl: String,
        referer: String = "",
        depth: Int = 0,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        val url = rawUrl.trim()
        if (!url.startsWith("http") || depth > 4) return emptyList()
        if (isArchiveOrJunk(url)) return emptyList()

        val lower = url.lowercase()
        return when {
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
                extractDriveSeedOrLeech(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("thenaukriadda.") -> {
                val unmasked = bypassUhdRedirect(url, referer)
                if (!unmasked.isNullOrBlank() && unmasked != url) {
                    extractAny(sourceName, unmasked, url, depth + 1, resolutionHint, sizeHint, specHint)
                } else {
                    emptyList()
                }
            }
            lower.contains("video-seed.") ->
                extractInstantDlRedirect(sourceName, url, referer, "", resolutionHint, sizeHint, specHint)
            lower.contains("hubcloud.") || lower.contains("vcloud.") ->
                extractHubCloud(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("gdflix.") || lower.contains("gdlink.") ->
                extractGdFlix(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("fastdlserver.") -> {
                val loc = resolveRedirectLocation(url, referer) ?: return emptyList()
                extractAny(sourceName, loc, url, depth + 1, resolutionHint, sizeHint, specHint)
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
                val html = kotlinx.coroutines.withTimeoutOrNull(6500L) { httpGet(url, referer) } ?: return emptyList()
                val doc = Jsoup.parse(html, url)
                val anchors = doc.select("div#primary p a[href], div.entry-content a[href]")
                    .map { it.attr("abs:href") }
                    .filter { it.startsWith("http") && !it.contains("hblinks.", true) && !isArchiveOrJunk(it) }
                    .distinct()
                    .take(8)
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
            lower.contains("nexdrive.") || lower.contains("fastdl.") ->
                extractFastDlOrNexDrive(sourceName, url, depth, resolutionHint, sizeHint, specHint)
            lower.contains("hdstream4u.") || lower.contains("hubstream.") || lower.contains("vidhide") ->
                extractVidHidePacked(sourceName, url, resolutionHint, specHint)
            lower.contains("dood.") || lower.contains("d000d.") || lower.contains("d0o0d.") ||
                lower.contains("ds2play.") || lower.contains("doood.") || lower.contains("dooood.") ||
                lower.contains("doodstream.") || lower.contains("doodapi.") || lower.contains("doodcdn.") ->
                extractDoodStream(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("gdmirrorbot.") || lower.contains("techinmind.") ->
                extractGdMirrorBot(sourceName, url, referer, depth, resolutionHint, sizeHint, specHint)
            lower.contains("wootly.") ->
                extractWootly(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("videostr.") || lower.contains("streameeeeee.") ->
                extractVideostr(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("streamtape.") -> extractStreamTape(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("gofile.") -> extractGoFile(sourceName, url, resolutionHint ?: 1080, specHint = specHint)
            lower.contains("hubcdn.") -> extractHubCdn(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("instadl.") -> extractInstantDlRedirect(sourceName, url, referer, "", resolutionHint, sizeHint, specHint)
            lower.contains("fuckingfast.") -> extractBuzzServer(sourceName, url, resolutionHint, sizeHint, specHint)
            lower.contains("dflinks.") -> extractDudeFilmsLinks(sourceName, url, referer, resolutionHint, sizeHint, specHint)
            lower.contains("workers.dev") && !lower.contains("?id=") -> {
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
            lower.contains("greenmount") || lower.contains("greenmotors") || lower.contains("techyboy") || lower.contains("cryptoinsights") || lower.contains("gadgetweb") -> {
                val unmasked = decodeRedirectLinks(url)
                if (unmasked.startsWith("http") && unmasked != url) {
                    extractAny(sourceName, unmasked, url, depth + 1, resolutionHint, sizeHint, specHint)
                } else emptyList()
            }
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
        val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
            httpGet(url, referer.ifBlank { null })
        } ?: return@coroutineScope emptyList()
        val doc = Jsoup.parse(html, url)
        val targets = doc.select("a[href]")
            .map { it.attr("abs:href").trim() to it.text().trim() }
            .filter { (href, txt) ->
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
                        l.contains("fastdl.") ||
                        txt.contains("Worker", ignoreCase = true) ||
                        txt.contains("HubCloud", ignoreCase = true) ||
                        txt.contains("Google Drive", ignoreCase = true))
            }
            .distinctBy { it.first }
            .take(6)

        targets.map { (targetUrl, _) ->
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
        val rawUrlParam = runCatching { URI(url).rawQuery.orEmpty() }.getOrDefault("")
            .split("&").firstOrNull { it.startsWith("url=") }?.substringAfter("url=")
            ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        val finalUrl = if (!rawUrlParam.isNullOrBlank() && rawUrlParam.startsWith("http")) {
            url
        } else {
            val directLoc = resolveRedirectLocation(url, referer.ifBlank { null })
            when {
                !directLoc.isNullOrBlank() && (directLoc.contains("url=") || isDirectVideoUrl(directLoc.lowercase()) || directLoc.contains("googleusercontent.com") || directLoc.contains("r2.")) -> directLoc
                else -> resolveFinalUrl(url, referer.ifBlank { null }) ?: directLoc ?: url
            }
        }
        val query = runCatching { URI(finalUrl).rawQuery.orEmpty() }.getOrDefault("")
        val rawParam = query.split("&").firstOrNull { it.startsWith("url=") }?.substringAfter("url=")
        val queryUrl = rawParam?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        val direct = when {
            !queryUrl.isNullOrBlank() && queryUrl.startsWith("http") -> queryUrl
            finalUrl != url && (isDirectVideoUrl(finalUrl.lowercase()) || finalUrl.contains("googleusercontent.com") || finalUrl.contains("r2.")) -> finalUrl
            else -> return emptyList()
        }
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
                isSeekable = !direct.contains("googleusercontent.com", ignoreCase = true),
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
        specHint: String = ""
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        runCatching {
            val base = baseOrigin(url).ifBlank { "https://driveseed.org" }
            var pageUrl = url
            var html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                httpGet(pageUrl, referer = referer.ifBlank { "$base/" })
            } ?: return@withContext emptyList()

            if (pageUrl.contains("r?key=", ignoreCase = true) || !html.contains("list-group-item")) {
                val redirPath = parseDriveSeedRedirectPath(html)
                if (!redirPath.isNullOrBlank() && redirPath != "/404") {
                    pageUrl = if (redirPath.startsWith("http")) redirPath else "$base/${redirPath.trimStart('/')}"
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

            fun makeLink(directUrl: String, mirrorTag: String, seekable: Boolean = true, hdrs: Map<String, String> = mapOf("User-Agent" to CHROME_UA)): ExtractedVideoLink =
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · $qLabel ($mirrorTag)",
                    url = encodeSpaces(directUrl),
                    qualityLabel = qLabel,
                    resolutionNum = q,
                    format = if (directUrl.contains(".mkv", true) || fileName.contains(".mkv", true)) "mkv" else extFmt,
                    headers = hdrs,
                    isSeekable = seekable && !directUrl.contains("googleusercontent.com", ignoreCase = true),
                    sizeBytes = parsedSize?.first,
                    sizeLabel = parsedSize?.second,
                    specTag = effSpec
                )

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
                                if (isArchiveOrJunk(href)) emptyList() else listOf(makeLink(href, "Cloud", seekable = true))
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
                                                .filter { it.startsWith("http") && !isArchiveOrJunk(it) }
                                                .map { makeLink(it, "CF Direct", seekable = true) }
                                        }.orEmpty()
                                    }
                                }.awaitAll().flatten()
                            }
                            txt.contains("Resume Cloud", ignoreCase = true) -> {
                                kotlinx.coroutines.withTimeoutOrNull(6500L) {
                                    val rcHtml = httpGet(href, referer = pageUrl) ?: return@withTimeoutOrNull emptyList()
                                    val rcUrl = Jsoup.parse(rcHtml, href).selectFirst("a.btn-success[href]")?.attr("abs:href").orEmpty()
                                    if (rcUrl.startsWith("http") && !isArchiveOrJunk(rcUrl)) listOf(makeLink(rcUrl, "ResumeCloud", seekable = true)) else emptyList()
                                }.orEmpty()
                            }
                            txt.contains("Resume Worker Bot", ignoreCase = true) -> {
                                kotlinx.coroutines.withTimeoutOrNull(8500L) {
                                    var phpsessid = ""
                                    val botGetReq = Request.Builder().url(encodeSpaces(href)).header("User-Agent", CHROME_UA).header("Referer", pageUrl).build()
                                    val botHtml = client.newCall(botGetReq).awaitResponse()?.use { resp ->
                                        resp.headers("Set-Cookie").firstOrNull { it.contains("PHPSESSID=", true) }
                                            ?.substringAfter("PHPSESSID=", "")?.substringBefore(";")
                                            ?.let { phpsessid = it.trim() }
                                        if (resp.isSuccessful) resp.body.string() else null
                                    } ?: return@withTimeoutOrNull emptyList()
                                    val token = Regex("""formData\.append\(\s*['"]token['"]\s*,\s*['"]([a-f0-9]+)['"]\s*\)""").find(botHtml)?.groupValues?.get(1) ?: return@withTimeoutOrNull emptyList()
                                    val pathId = Regex("""fetch\(\s*['"]/download\?id=([^'"]+)['"]""").find(botHtml)?.groupValues?.get(1) ?: return@withTimeoutOrNull emptyList()
                                    val botBase = href.substringBefore("/download").ifBlank { baseOrigin(href) }
                                    val postBody = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
                                        .addFormDataPart("token", token).build()
                                    val postReq = Request.Builder()
                                        .url("$botBase/download?id=$pathId")
                                        .post(postBody)
                                        .header("User-Agent", CHROME_UA)
                                        .header("Accept", "*/*")
                                        .header("Origin", botBase)
                                        .header("Referer", href)
                                        .apply { if (phpsessid.isNotBlank()) header("Cookie", "PHPSESSID=$phpsessid") }
                                        .build()
                                    val jsonRaw = client.newCall(postReq).awaitResponse()?.use { resp ->
                                        if (resp.isSuccessful) resp.body.string() else null
                                    } ?: return@withTimeoutOrNull emptyList()
                                    val directBot = JSONObject(jsonRaw).optString("url").trim()
                                    if (directBot.startsWith("http") && !isArchiveOrJunk(directBot)) {
                                        listOf(makeLink(directBot, "WorkerBot", seekable = true))
                                    } else emptyList()
                                }.orEmpty()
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

    suspend fun extractHubCloud(
        sourceName: String,
        url: String,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = ""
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

            // Try the exact live URL with tight 4.8s cap, falling back quickly to dynamic mirror
            val firstHtml = kotlinx.coroutines.withTimeoutOrNull(4800L) { httpGet(url) }
            var effectiveTarget = url
            var step1Html = firstHtml
            if (step1Html.isNullOrBlank() && altUrl != url) {
                step1Html = kotlinx.coroutines.withTimeoutOrNull(4800L) { httpGet(altUrl) }
                if (!step1Html.isNullOrBlank()) effectiveTarget = altUrl
            }
            if (step1Html.isNullOrBlank()) return emptyList()
            val effectiveBase = baseOrigin(effectiveTarget).ifBlank { latestBase }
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
            val resolvedLists = coroutineScope {
                anchors.map { a ->
                    async {
                        val text = a.text().trim()
                        val href = a.attr("abs:href").ifBlank { a.attr("href") }.trim()
                        if (href.isBlank() || !href.startsWith("http")) return@async emptyList<ExtractedVideoLink>()
                        val btnSize = parseSizeInfo(text) ?: parsedSize
                        val mirrorLinks = mutableListOf<ExtractedVideoLink>()

                        when {
                            text.contains("FSL", ignoreCase = true) ||
                                text.contains("Mega Server", ignoreCase = true) ||
                                text.contains("Download File", ignoreCase = true) ||
                                text.contains("Direct", ignoreCase = true) -> {
                                if (!isArchiveOrJunk(href)) {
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
                                        format = inferFormat(href.ifBlank { headerTitle }),
                                        headers = hdrs,
                                        isSeekable = true,
                                        sizeBytes = btnSize?.first,
                                        sizeLabel = btnSize?.second,
                                        specTag = fileSpecTag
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
                                val rawClean = if (current.contains("link=")) {
                                    runCatching {
                                        java.net.URLDecoder.decode(current.substringAfter("link=").substringBefore("&"), "UTF-8")
                                    }.getOrElse { current.substringAfter("link=") }
                                } else {
                                    current
                                }
                                val cleanLink = rawClean.trim()
                                val stillHtmlWorker = cleanLink.contains("pixel.hubcloud", true) ||
                                    (cleanLink.contains("workers.dev", true) && cleanLink.contains("?id="))
                                if (cleanLink.startsWith("http") && cleanLink != href && !stillHtmlWorker && resolvedNonHtml && !isArchiveOrJunk(cleanLink)) {
                                    mirrorLinks += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel (10Gbps Direct)",
                                        url = encodeSpaces(cleanLink),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = inferFormat(headerTitle.ifBlank { cleanLink }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = btnSize?.first,
                                        sizeLabel = btnSize?.second,
                                        specTag = fileSpecTag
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
        specHint: String = ""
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
                                if (absHref.startsWith("http") && !isArchiveOrJunk(absHref)) {
                                    localResults += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel (R2 Cloud)",
                                        url = encodeSpaces(absHref),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = inferFormat(fileName.ifBlank { absHref }),
                                        headers = mapOf("User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = effBytes,
                                        sizeLabel = effSizeLabel,
                                        specTag = fileSpecTag
                                    )
                                }
                            }
                            text.contains("FSL", ignoreCase = true) ||
                                text.contains("DIRECT DL", ignoreCase = true) ||
                                text.contains("DIRECT SERVER", ignoreCase = true) -> {
                                if (absHref.startsWith("http") && !isArchiveOrJunk(absHref)) {
                                    localResults += ExtractedVideoLink(
                                        source = sourceName,
                                        label = "$sourceName · $qualityLabel ($text)",
                                        url = encodeSpaces(absHref),
                                        qualityLabel = qualityLabel,
                                        resolutionNum = qualityNum,
                                        format = inferFormat(fileName.ifBlank { absHref }),
                                        headers = mapOf("Referer" to targetUrl, "User-Agent" to CHROME_UA),
                                        isSeekable = true,
                                        sizeBytes = effBytes,
                                        sizeLabel = effSizeLabel,
                                        specTag = fileSpecTag
                                    )
                                }
                            }
                            text.contains("Instant DL", ignoreCase = true) || absHref.contains("instadl.", ignoreCase = true) -> {
                                if (absHref.contains("url=")) {
                                    val direct = runCatching {
                                        java.net.URLDecoder.decode(absHref.substringAfter("url=").substringBefore("&"), "UTF-8")
                                    }.getOrNull()
                                    if (!direct.isNullOrBlank() && direct.startsWith("http") && !isArchiveOrJunk(direct)) {
                                        localResults += ExtractedVideoLink(
                                            source = sourceName,
                                            label = "$sourceName · $qualityLabel (Instant)",
                                            url = encodeSpaces(direct),
                                            qualityLabel = qualityLabel,
                                            resolutionNum = qualityNum,
                                            format = inferFormat(fileName.ifBlank { direct }),
                                            headers = mapOf("User-Agent" to CHROME_UA),
                                            isSeekable = !direct.contains("googleusercontent.com", ignoreCase = true),
                                            sizeBytes = effBytes,
                                            sizeLabel = effSizeLabel,
                                            specTag = fileSpecTag
                                        )
                                    }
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
                                if (absHref.contains("gofile.", ignoreCase = true)) {
                                    localResults += extractGoFile(sourceName, absHref, qualityNum, fileName, fileSpecTag)
                                } else {
                                    val goHtml = kotlinx.coroutines.withTimeoutOrNull(4500L) { httpGet(absHref, referer = targetUrl) }
                                    val goLink = goHtml?.let {
                                        Jsoup.parse(it, absHref).selectFirst("div.row div.row a[href], a[href*='gofile.']")?.attr("abs:href")
                                    }
                                    if (!goLink.isNullOrBlank()) {
                                        localResults += extractGoFile(sourceName, goLink, qualityNum, fileName, fileSpecTag)
                                    }
                                }
                            }
                            text.contains("GD Index", ignoreCase = true) ||
                                text.contains("FAST CLOUD", ignoreCase = true) ||
                                absHref.contains("/cloud/", ignoreCase = true) -> {
                                val cloudPageUrl = absHref.replace("/cflare/", "/cloud/", ignoreCase = true)
                                val fcHtml = kotlinx.coroutines.withTimeoutOrNull(5000L) { httpGet(cloudPageUrl, referer = targetUrl) }
                                if (!fcHtml.isNullOrBlank()) {
                                    val fcDoc = Jsoup.parse(fcHtml, cloudPageUrl)
                                    val fcCardSize = parseSizeInfo(fcDoc.select("div.card-header").text()) ?: parsedFileSize
                                    fcDoc.select("div.card-body a[href], a.btn[href], a[href*='workers.dev'], a[href*='cloudpaglu']").forEach { btn ->
                                        val link = btn.attr("abs:href").ifBlank { btn.attr("href") }
                                        val isRawMkv = (link.contains("cloudpaglu", true) || link.contains("workers.dev", true)) &&
                                            (link.contains(".mkv", true) || link.contains(".mp4", true))
                                        if (link.startsWith("http") && (isRawMkv || !isArchiveOrJunk(link)) &&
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
                                                format = if (link.contains(".mkv", true)) "mkv" else inferFormat(fileName.ifBlank { link }),
                                                headers = mapOf("User-Agent" to CHROME_UA),
                                                isSeekable = true,
                                                sizeBytes = effFCBytes,
                                                sizeLabel = effFCLabel,
                                                specTag = fileSpecTag
                                            )
                                        }
                                    }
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
            val token = client.newCall(acctReq).awaitResponse()?.use { resp ->
                if (!resp.isSuccessful) null else JSONObject(resp.body.string()).optJSONObject("data")?.optString("token")
            } ?: return@withContext emptyList()
            if (token.isBlank()) return@withContext emptyList()

            val websiteToken = generateGofileWebsiteToken(CHROME_UA, token)
            val signedReq = Request.Builder()
                .url("https://api.gofile.io/contents/$contentId?page=1&pageSize=100&sortField=name&sortDirection=1")
                .header("Referer", "https://gofile.io/")
                .header("User-Agent", CHROME_UA)
                .header("Authorization", "Bearer $token")
                .header("X-BL", "en-GB")
                .header("X-Website-Token", websiteToken)
                .build()
            var contentJson = client.newCall(signedReq).awaitResponse()?.use { resp ->
                if (!resp.isSuccessful) null else JSONObject(resp.body.string())
            }
            if (contentJson?.optJSONObject("data")?.optJSONObject("children") == null) {
                val legacyReq = Request.Builder()
                    .url("https://api.gofile.io/contents/$contentId?wt=4fd6sg89d7s6")
                    .header("Authorization", "Bearer $token")
                    .header("User-Agent", CHROME_UA)
                    .build()
                contentJson = client.newCall(legacyReq).awaitResponse()?.use { resp ->
                    if (!resp.isSuccessful) null else JSONObject(resp.body.string())
                }
            }

            val children = contentJson?.optJSONObject("data")?.optJSONObject("children") ?: return@withContext emptyList()
            val out = mutableListOf<ExtractedVideoLink>()
            val keys = children.keys()
            while (keys.hasNext()) {
                val obj = children.optJSONObject(keys.next()) ?: continue
                val directLink = obj.optString("link").trim()
                val name = obj.optString("name", fileNameHint)
                val sizeB = obj.optLong("size", 0L).takeIf { it > 0L }
                if (directLink.startsWith("http") && !isArchiveOrJunk(directLink)) {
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
                            "Cookie" to "accountToken=$token"
                        ),
                        isSeekable = true,
                        sizeBytes = sizeB,
                        sizeLabel = sizeB?.let { formatBytes(it) },
                        specTag = effSpec
                    )
                }
            }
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
                isSeekable = !googleDirect.contains("googleusercontent.com", ignoreCase = true),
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
        specHint: String = ""
    ): List<ExtractedVideoLink> {
        return try {
            val html = kotlinx.coroutines.withTimeoutOrNull(5500L) { httpGet(url) } ?: return emptyList()
            val unpacked = unpackDeanEdwards(html) ?: html
            val origin = baseOrigin(url).ifBlank { url }
            val pageTitle = Jsoup.parse(html).select("title").text()
            val titleRes = parseResolutionOrNull(pageTitle) ?: resolutionHint
            val titleSpec = extractSpecTag(pageTitle).ifBlank { specHint }

            val candidates = linkedSetOf<String>()
            Regex("""["']((?:https?://|/)[^"']+\.m3u8[^"']*)["']""").findAll(unpacked).forEach { mr ->
                val raw = mr.groupValues[1].trim()
                val abs = when {
                    raw.startsWith("http://") || raw.startsWith("https://") -> raw
                    raw.startsWith("/") -> "$origin$raw"
                    else -> ""
                }
                if (abs.startsWith("http")) candidates += abs
            }
            if (candidates.isEmpty()) return emptyList()

            // Prefer direct external CDN (hls2/hls3) over origin proxy (hls4) when available
            val ordered = candidates.sortedBy { if (baseOrigin(it).equals(origin, true)) 1 else 0 }.take(2)
            val reqHdrs = mapOf("Referer" to "$origin/", "Origin" to origin, "User-Agent" to CHROME_UA)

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

    private fun isArchiveOrJunk(url: String): Boolean {
        val clean = url.substringBefore("?").lowercase()
        return clean.endsWith(".zip") || clean.endsWith(".rar") || clean.endsWith(".7z") ||
            clean.endsWith(".apk") || clean.contains("/cflare/") || clean.contains("t.me/")
    }

    private fun isDirectVideoUrl(lower: String): Boolean {
        val clean = lower.substringBefore("?")
        return clean.endsWith(".mp4") || clean.endsWith(".mkv") || clean.endsWith(".m3u8") ||
            lower.contains("video-downloads.googleusercontent.com")
    }

    private fun inferFormat(textOrUrl: String): String {
        val l = textOrUrl.substringBefore("?").lowercase()
        return when {
            l.contains(".m3u8") -> "hls"
            l.contains(".mkv") || l.contains("matroska") -> "mkv"
            else -> "mp4"
        }
    }

    /**
     * Probes candidate stream URLs concurrently with a small byte-range request so dead 404/403/500
     * mirrors or HTML error pages are removed before reaching ExoPlayer, while measuring speed and
     * HTTP Range seekability (`206 Partial Content` / `Accept-Ranges: bytes`).
     */
    suspend fun filterPlayable(links: List<ExtractedVideoLink>): List<ExtractedVideoLink> = coroutineScope {
        if (links.isEmpty()) return@coroutineScope emptyList()
        val probeClient = client.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        val confirmedDead = java.util.Collections.synchronizedSet(mutableSetOf<String>())

        suspend fun probeOnce(link: ExtractedVideoLink, useCustomHeaders: Boolean): ExtractedVideoLink? {
            val t0 = System.currentTimeMillis()
            return runCatching {
                val req = Request.Builder()
                    .url(encodeSpaces(link.url))
                    .header("User-Agent", CHROME_UA)
                    .header("Range", "bytes=0-63")
                    .apply {
                        if (useCustomHeaders) {
                            link.headers.forEach { (k, v) ->
                                if (!k.equals("User-Agent", ignoreCase = true)) header(k, v)
                            }
                        }
                    }
                    .build()
                probeClient.newCall(req).awaitResponse()?.use { resp ->
                    if (resp.code in listOf(404, 410)) {
                        confirmedDead.add(link.url)
                        return@runCatching null
                    }
                    // Picky CDNs rejecting Range requests (405 Method Not Allowed / 416 / 501): keep alive without discarding!
                    if (resp.code in listOf(405, 416, 501)) {
                        val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        val finalHeaders = if (useCustomHeaders) link.headers else mapOf("User-Agent" to CHROME_UA)
                        return@runCatching link.copy(
                            headers = finalHeaders,
                            isSeekable = link.format == "hls",
                            responseMs = elapsed
                        )
                    }
                    if (resp.code !in listOf(200, 206)) return@runCatching null
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    val isM3u = link.format == "hls" || link.url.contains(".m3u8", ignoreCase = true)
                    if (ct.contains("text/html") || ct.contains("application/json") || ct.contains("javascript") ||
                        ct.contains("application/zip") || ct.contains("x-zip") ||
                        (!isM3u && ct.startsWith("text/"))
                    ) {
                        confirmedDead.add(link.url)
                        return@runCatching null
                    }
                    val bytes = ByteArray(16)
                    val n = resp.body.byteStream().read(bytes)
                    if (n >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                        confirmedDead.add(link.url)
                        return@runCatching null // PK ZIP archive
                    }
                    if (n >= 1) {
                        val head = String(bytes, 0, n, Charsets.UTF_8).trimStart()
                        if (head.startsWith("<") || head.startsWith("{")) {
                            confirmedDead.add(link.url)
                            return@runCatching null
                        }
                        if (isM3u && !head.startsWith("#EXT")) {
                            confirmedDead.add(link.url)
                            return@runCatching null
                        }
                    }
                    val acceptRanges = resp.header("Accept-Ranges").orEmpty()
                    val contentRange = resp.header("Content-Range").orEmpty()
                    val totalFromRange = contentRange.substringAfter("/", "").trim().toLongOrNull()?.takeIf { it > 0L }
                    val contentLen = resp.header("Content-Length")?.trim()?.toLongOrNull()?.takeIf { it > 65536L }
                    val discoveredBytes = link.sizeBytes ?: totalFromRange ?: if (resp.code == 200) contentLen else null
                    val discoveredLabel = link.sizeLabel ?: discoveredBytes?.let { formatBytes(it) }
                    val seekable = isM3u || resp.code == 206 || acceptRanges.equals("bytes", ignoreCase = true)
                    val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                    val finalHeaders = if (useCustomHeaders) link.headers else mapOf("User-Agent" to CHROME_UA)
                    link.copy(
                        headers = finalHeaders,
                        isSeekable = seekable,
                        responseMs = elapsed,
                        sizeBytes = discoveredBytes,
                        sizeLabel = discoveredLabel
                    )
                }
            }.getOrNull()
        }

        val checks = links.take(28).map { link ->
            async(Dispatchers.IO) {
                kotlinx.coroutines.withTimeoutOrNull(7500L) {
                    probeOnce(link, useCustomHeaders = true)
                        ?: if (link.headers.any { !it.key.equals("User-Agent", true) }) {
                            probeOnce(link, useCustomHeaders = false)
                        } else {
                            null
                        }
                }
            }
        }.awaitAll()

        val verified = checks.filterNotNull()
        if (verified.isNotEmpty()) {
            verified
        } else if (com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isUnverifiedCdnFallbackEnabled()) {
            // Unfiltered fallback for picky CDNs if none passed the Range probe (skipping explicit 404/HTML/ZIP)
            links.filter { it.url !in confirmedDead }.take(8)
        } else {
            emptyList()
        }
    }

    private fun encodeSpaces(url: String): String = url.replace(" ", "%20")
}
