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
import okhttp3.OkHttpClient
import okhttp3.Request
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
    val sizeLabel: String? = null
)

/**
 * Shared HTTP / Jsoup / Extractor hub adapted from CloudStream CSX extractors.
 * Resolves HubCloud, VCloud, GDFlix, HubDrive, HBLinks, FastDL, NexDrive, Pixeldrain,
 * and VidHidePro/HDStream4u links into direct ExoPlayer-ready MP4/MKV/M3U8 streams.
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
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun invalidateDynamicUrlCache() {
        cachedDynamicUrls = null
        dynamicUrlsExpiresAtMs = 0L
    }

    suspend fun getDynamicBaseUrl(key: String, fallback: String): String = withContext(Dispatchers.IO) {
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
        depth: Int = 0
    ): List<ExtractedVideoLink> {
        val url = rawUrl.trim()
        if (!url.startsWith("http") || depth > 3) return emptyList()
        if (isArchiveOrJunk(url)) return emptyList()

        val lower = url.lowercase()
        return when {
            isDirectVideoUrl(lower) -> {
                val q = parseResolution(url)
                listOf(
                    ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName (${formatQualityLabel(q)})",
                        url = encodeSpaces(url),
                        qualityLabel = formatQualityLabel(q),
                        resolutionNum = q,
                        format = inferFormat(url),
                        headers = if (referer.isNotBlank()) mapOf("Referer" to referer, "User-Agent" to CHROME_UA) else mapOf("User-Agent" to CHROME_UA)
                    )
                )
            }
            lower.contains("hubcloud.") || lower.contains("vcloud.") -> extractHubCloud(sourceName, url)
            lower.contains("gdflix.") || lower.contains("gdlink.") -> extractGdFlix(sourceName, url)
            lower.contains("fastdlserver.") -> {
                val loc = resolveRedirectLocation(url, referer) ?: return emptyList()
                extractAny(sourceName, loc, url, depth + 1)
            }
            lower.contains("hubdrive.") -> {
                val html = httpGet(url, referer) ?: return emptyList()
                val doc = Jsoup.parse(html, url)
                val next = doc.selectFirst("a[href*='hubcloud.'], a[href*='gdflix.'], a.btn-success1[href], a:contains(HubCloud)[href], a:contains(Direct)[href]")
                    ?.attr("abs:href")
                if (!next.isNullOrBlank()) extractAny(sourceName, next, url, depth + 1) else emptyList()
            }
            lower.contains("hblinks.") -> {
                val html = httpGet(url, referer) ?: return emptyList()
                val doc = Jsoup.parse(html, url)
                val anchors = doc.select("div#primary p a[href], div.entry-content a[href]").map { it.attr("abs:href") }.distinct().take(6)
                coroutineScope {
                    anchors.map { async { extractAny(sourceName, it, url, depth + 1) } }.awaitAll().flatten()
                }
            }
            lower.contains("nexdrive.") || lower.contains("fastdl.") -> extractFastDlOrNexDrive(sourceName, url, depth)
            lower.contains("hdstream4u.") || lower.contains("vidhide") -> extractVidHidePacked(sourceName, url)
            lower.contains("streamtape.") -> extractStreamTape(sourceName, url)
            lower.contains("gofile.") -> extractGoFile(sourceName, url)
            lower.contains("hubcdn.") -> extractHubCdn(sourceName, url)
            lower.contains("instadl.") -> extractInstantDlRedirect(sourceName, url, referer)
            lower.contains("greenmount") || lower.contains("greenmotors") || lower.contains("techyboy") || lower.contains("cryptoinsights") || lower.contains("gadgetweb") -> {
                val unmasked = decodeRedirectLinks(url)
                if (unmasked.startsWith("http") && unmasked != url) {
                    extractAny(sourceName, unmasked, url, depth + 1)
                } else emptyList()
            }
            else -> emptyList()
        }
    }

    private suspend fun extractHubCdn(sourceName: String, url: String): List<ExtractedVideoLink> {
        val html = httpGet(url) ?: return emptyList()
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
                val q = parseResolution(url)
                return listOf(
                    ExtractedVideoLink(
                        source = sourceName,
                        label = "$sourceName · ${formatQualityLabel(q)} (R2 Direct)",
                        url = encodeSpaces(direct),
                        qualityLabel = formatQualityLabel(q),
                        resolutionNum = q,
                        format = inferFormat(direct),
                        headers = mapOf("User-Agent" to CHROME_UA)
                    )
                )
            }
        }
        val unmasked = decodeRedirectLinks(url)
        return if (unmasked.startsWith("http") && unmasked != url) {
            extractAny(sourceName, unmasked, url, 1)
        } else {
            emptyList()
        }
    }

    private suspend fun extractInstantDlRedirect(
        sourceName: String,
        url: String,
        referer: String = "",
        fileNameHint: String = ""
    ): List<ExtractedVideoLink> {
        val directLoc = resolveRedirectLocation(url, referer.ifBlank { null })
        val finalUrl = when {
            !directLoc.isNullOrBlank() && (directLoc.contains("url=") || isDirectVideoUrl(directLoc.lowercase()) || directLoc.contains("googleusercontent.com") || directLoc.contains("r2.")) -> directLoc
            else -> resolveFinalUrl(url, referer.ifBlank { null }) ?: directLoc ?: url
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
        val q = parseResolution(fileNameHint.ifBlank { direct })
        return listOf(
            ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · ${formatQualityLabel(q)} (Instant)",
                url = encodeSpaces(direct),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = if (fileNameHint.contains(".mkv", true)) "mkv" else inferFormat(fileNameHint.ifBlank { direct }),
                headers = mapOf("User-Agent" to CHROME_UA),
                isSeekable = true
            )
        )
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

    suspend fun extractHubCloud(sourceName: String, url: String): List<ExtractedVideoLink> {
        return try {
            val origBase = baseOrigin(url)
            val key = if (url.contains("vcloud", ignoreCase = true)) "vcloud" else "hubcloud"
            val latestBase = getDynamicBaseUrl(key, origBase)
            val altUrl = if (origBase.isNotBlank() && !origBase.equals(latestBase, ignoreCase = true)) {
                url.replaceFirst(origBase, latestBase)
            } else {
                url
            }

            // Try the exact live URL first if same base or quick-fetch with 7.5s cap, then dynamic mirror
            val firstHtml = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(url) }
            var effectiveTarget = url
            var step1Html = firstHtml
            if (step1Html.isNullOrBlank() && altUrl != url) {
                step1Html = kotlinx.coroutines.withTimeoutOrNull(7500L) { httpGet(altUrl) }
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

            val step2Html = kotlinx.coroutines.withTimeoutOrNull(8000L) { httpGet(step2Url, referer = effectiveTarget) } ?: return emptyList()
            val step2Doc = Jsoup.parse(step2Html, step2Url)
            val headerTitle = step2Doc.select("div.card-header").text().trim()
            val sizeNodeText = step2Doc.select("i#size, span#size").text().trim()
            val qualityNum = parseResolution(headerTitle.ifBlank { step2Url })
            val qualityLabel = formatQualityLabel(qualityNum)
            val parsedSize = parseSizeInfo(sizeNodeText.ifBlank { headerTitle })
            val results = mutableListOf<ExtractedVideoLink>()

            val anchors = step2Doc.select("h2 a.btn[href], a.btn[href], a#download[href]")
            for (a in anchors) {
                val text = a.text().trim()
                val href = a.attr("abs:href").ifBlank { a.attr("href") }.trim()
                if (href.isBlank() || !href.startsWith("http")) continue
                val btnSize = parseSizeInfo(text) ?: parsedSize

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
                            results += ExtractedVideoLink(
                                source = sourceName,
                                label = "$sourceName · $qualityLabel ($text)",
                                url = encodeSpaces(href),
                                qualityLabel = qualityLabel,
                                resolutionNum = qualityNum,
                                format = inferFormat(href.ifBlank { headerTitle }),
                                headers = hdrs,
                                isSeekable = true,
                                sizeBytes = btnSize?.first,
                                sizeLabel = btnSize?.second
                            )
                        }
                    }
                    href.contains("pixeldra", ignoreCase = true) ||
                        text.contains("Pixeldrain", ignoreCase = true) ||
                        text.contains("PixelServer", ignoreCase = true) -> {
                        val pxl = Regex("""var\s+pxl\s*=\s*["']([^"']+)["']""").find(step2Html)?.groupValues?.get(1) ?: href
                        val pBase = baseOrigin(pxl).ifBlank { "https://pixeldrain.dev" }
                        val finalPxl = if (pxl.contains("/api/file/", true) || pxl.contains("download", ignoreCase = true)) {
                            pxl
                        } else {
                            "$pBase/api/file/${pxl.substringAfterLast("/")}"
                        }
                        results += ExtractedVideoLink(
                            source = sourceName,
                            label = "$sourceName · $qualityLabel (Pixeldrain)",
                            url = encodeSpaces(finalPxl),
                            qualityLabel = qualityLabel,
                            resolutionNum = qualityNum,
                            format = inferFormat(headerTitle),
                            headers = mapOf("User-Agent" to CHROME_UA),
                            isSeekable = true,
                            sizeBytes = btnSize?.first,
                            sizeLabel = btnSize?.second
                        )
                    }
                    text.contains("10Gbps", ignoreCase = true) ||
                        href.contains("pixel.hubcloud", ignoreCase = true) ||
                        href.contains("gpdl", ignoreCase = true) -> {
                        var current = href
                        var ref = step2Url
                        for (hop in 0 until 4) {
                            val nextLoc = resolveRedirectLocation(current, ref) ?: run {
                                val hopHtml = httpGet(current, ref)
                                if (!hopHtml.isNullOrBlank()) {
                                    Regex("""window\.location(?:\.href)?\s*=\s*['"]([^'"]+)['"]|location\.replace\(['"]([^'"]+)['"]\)|var\s+(?:url|link)\s*=\s*['"]([^'"]+)['"]""")
                                        .find(hopHtml)?.let { mr ->
                                            mr.groupValues[1].ifBlank { mr.groupValues[2] }.ifBlank { mr.groupValues[3] }
                                        }?.takeIf { it.startsWith("http") }
                                } else null
                            } ?: break
                            ref = current
                            current = nextLoc
                            if (current.contains("link=") || current.contains("googleusercontent") || current.contains("r2.", true)) break
                        }
                        val rawClean = if (current.contains("link=")) {
                            runCatching {
                                java.net.URLDecoder.decode(current.substringAfter("link=").substringBefore("&"), "UTF-8")
                            }.getOrElse { current.substringAfter("link=") }
                        } else {
                            current
                        }
                        val cleanLink = rawClean.trim()
                        if (cleanLink.startsWith("http") && cleanLink != href && !isArchiveOrJunk(cleanLink)) {
                            results += ExtractedVideoLink(
                                source = sourceName,
                                label = "$sourceName · $qualityLabel (10Gbps Direct)",
                                url = encodeSpaces(cleanLink),
                                qualityLabel = qualityLabel,
                                resolutionNum = qualityNum,
                                format = inferFormat(headerTitle.ifBlank { cleanLink }),
                                headers = mapOf("User-Agent" to CHROME_UA),
                                isSeekable = true,
                                sizeBytes = btnSize?.first,
                                sizeLabel = btnSize?.second
                            )
                        }
                    }
                }
            }
            results.distinctBy { it.url }
        } catch (e: Exception) {
            Log.w(TAG, "HubCloud extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    suspend fun extractGdFlix(sourceName: String, url: String): List<ExtractedVideoLink> = coroutineScope {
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
            val fileName = doc.select("ul > li.list-group-item:contains(Name)").text()
                .substringAfter("Name :", "").trim()
            val sizeText = doc.select("ul > li.list-group-item:contains(Size)").text()
                .substringAfter("Size :", "").trim()
            val parsedFileSize = parseSizeInfo(sizeText.ifBlank { fileName })
            val qualityNum = parseResolution(fileName.ifBlank { targetUrl })
            val qualityLabel = formatQualityLabel(qualityNum)

            val anchors = doc.select("div.text-center a[href], a.btn[href]")
            val linkLists = anchors.map { a ->
                async {
                    kotlinx.coroutines.withTimeoutOrNull(9000L) {
                        val text = a.text().trim()
                        val href = a.attr("href").trim()
                        if (href.isBlank()) return@withTimeoutOrNull emptyList()
                        val absHref = if (href.startsWith("http")) href else effectiveBase.trimEnd('/') + "/" + href.trimStart('/')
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
                                        sizeBytes = parsedFileSize?.first,
                                        sizeLabel = parsedFileSize?.second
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
                                        sizeBytes = parsedFileSize?.first,
                                        sizeLabel = parsedFileSize?.second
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
                                            isSeekable = true,
                                            sizeBytes = parsedFileSize?.first,
                                            sizeLabel = parsedFileSize?.second
                                        )
                                    }
                                } else {
                                    localResults += extractInstantDlRedirect(sourceName, absHref, targetUrl, fileName)
                                        .map { it.copy(sizeBytes = it.sizeBytes ?: parsedFileSize?.first, sizeLabel = it.sizeLabel ?: parsedFileSize?.second) }
                                }
                            }
                            absHref.contains("pixeldra", ignoreCase = true) || text.contains("PixelDrain", ignoreCase = true) -> {
                                val pBase = baseOrigin(absHref).ifBlank { "https://pixeldrain.dev" }
                                val finalPxl = if (absHref.contains("/api/file/")) absHref else "$pBase/api/file/${absHref.substringAfterLast("/")}"
                                localResults += ExtractedVideoLink(
                                    source = sourceName,
                                    label = "$sourceName · $qualityLabel (Pixeldrain)",
                                    url = encodeSpaces(finalPxl),
                                    qualityLabel = qualityLabel,
                                    resolutionNum = qualityNum,
                                    format = inferFormat(fileName),
                                    headers = mapOf("User-Agent" to CHROME_UA),
                                    isSeekable = true,
                                    sizeBytes = parsedFileSize?.first,
                                    sizeLabel = parsedFileSize?.second
                                )
                            }
                            text.contains("GoFile", ignoreCase = true) || absHref.contains("gofile.", ignoreCase = true) -> {
                                if (absHref.contains("gofile.", ignoreCase = true)) {
                                    localResults += extractGoFile(sourceName, absHref, qualityNum, fileName)
                                } else {
                                    val goHtml = httpGet(absHref, referer = targetUrl)
                                    val goLink = goHtml?.let {
                                        Jsoup.parse(it, absHref).selectFirst("div.row div.row a[href], a[href*='gofile.']")?.attr("abs:href")
                                    }
                                    if (!goLink.isNullOrBlank()) {
                                        localResults += extractGoFile(sourceName, goLink, qualityNum, fileName)
                                    }
                                }
                            }
                            text.contains("GD Index", ignoreCase = true) ||
                                text.contains("FAST CLOUD", ignoreCase = true) ||
                                absHref.contains("/cloud/", ignoreCase = true) -> {
                                val cloudPageUrl = absHref.replace("/cflare/", "/cloud/", ignoreCase = true)
                                val fcHtml = httpGet(cloudPageUrl, referer = targetUrl)
                                if (!fcHtml.isNullOrBlank()) {
                                    val fcDoc = Jsoup.parse(fcHtml, cloudPageUrl)
                                    val fcCardSize = parseSizeInfo(fcDoc.select("div.card-header").text()) ?: parsedFileSize
                                    fcDoc.select("div.card-body a[href], a.btn[href], a[href*='workers.dev'], a[href*='cloudpaglu']").forEach { btn ->
                                        val link = btn.attr("abs:href").ifBlank { btn.attr("href") }
                                        val isRawMkv = link.contains("cloudpaglu", true) && (link.contains(".mkv", true) || link.contains(".mp4", true))
                                        if (link.startsWith("http") && (isRawMkv || !isArchiveOrJunk(link)) &&
                                            !link.contains("about-us", true) && !link.contains("/login", true)
                                        ) {
                                            val bytesQ = Regex("""[?&]bytes=(\d+)""").find(link)?.groupValues?.get(1)?.toLongOrNull()
                                            val effBytes = bytesQ ?: fcCardSize?.first
                                            val effLabel = effBytes?.let { formatBytes(it) } ?: fcCardSize?.second
                                            localResults += ExtractedVideoLink(
                                                source = sourceName,
                                                label = "$sourceName · $qualityLabel (FastCloud)",
                                                url = encodeSpaces(link),
                                                qualityLabel = qualityLabel,
                                                resolutionNum = qualityNum,
                                                format = if (link.contains(".mkv", true)) "mkv" else inferFormat(fileName.ifBlank { link }),
                                                headers = mapOf("User-Agent" to CHROME_UA),
                                                isSeekable = true,
                                                sizeBytes = effBytes,
                                                sizeLabel = effLabel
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

    suspend fun extractGoFile(
        sourceName: String,
        url: String,
        fallbackQuality: Int = 1080,
        fileNameHint: String = ""
    ): List<ExtractedVideoLink> = withContext(Dispatchers.IO) {
        try {
            val contentId = Regex("""/d/([a-zA-Z0-9_-]+)""").find(url)?.groupValues?.get(1) ?: return@withContext emptyList()
            val acctReq = Request.Builder()
                .url("https://api.gofile.io/accounts")
                .post(okhttp3.RequestBody.create(null, ByteArray(0)))
                .header("User-Agent", CHROME_UA)
                .build()
            val token = client.newCall(acctReq).awaitResponse()?.use { resp ->
                if (!resp.isSuccessful) null else JSONObject(resp.body.string()).optJSONObject("data")?.optString("token")
            } ?: return@withContext emptyList()
            if (token.isBlank()) return@withContext emptyList()

            val contentReq = Request.Builder()
                .url("https://api.gofile.io/contents/$contentId?wt=4fd6sg89d7s6")
                .header("Authorization", "Bearer $token")
                .header("User-Agent", CHROME_UA)
                .build()
            val contentJson = client.newCall(contentReq).awaitResponse()?.use { resp ->
                if (!resp.isSuccessful) null else JSONObject(resp.body.string())
            } ?: return@withContext emptyList()

            val children = contentJson.optJSONObject("data")?.optJSONObject("children") ?: return@withContext emptyList()
            val out = mutableListOf<ExtractedVideoLink>()
            val keys = children.keys()
            while (keys.hasNext()) {
                val obj = children.optJSONObject(keys.next()) ?: continue
                val directLink = obj.optString("link").trim()
                val name = obj.optString("name", fileNameHint)
                val sizeB = obj.optLong("size", 0L).takeIf { it > 0L }
                if (directLink.startsWith("http") && !isArchiveOrJunk(directLink)) {
                    val q = parseResolution(name).takeIf { it > 0 } ?: fallbackQuality
                    val qLabel = formatQualityLabel(q)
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
                        sizeLabel = sizeB?.let { formatBytes(it) }
                    )
                }
            }
            out
        } catch (e: Exception) {
            Log.w(TAG, "GoFile extract failed for $url: ${e.message}")
            emptyList()
        }
    }

    suspend fun extractStreamTape(sourceName: String, url: String): List<ExtractedVideoLink> {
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
            val q = parseResolution(url)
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
                    isSeekable = true
                )
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun extractFastDlOrNexDrive(
        sourceName: String,
        url: String,
        depth: Int = 0
    ): List<ExtractedVideoLink> {
        if (depth < 3 && url.contains("fastdlserver.", ignoreCase = true)) {
            val loc = resolveRedirectLocation(url)
            if (!loc.isNullOrBlank() && loc != url) {
                return extractAny(sourceName, loc, url, depth + 1)
            }
        }
        val html = httpGet(url) ?: return emptyList()
        // Check direct Google CDN link embedded in fastdl pages
        val googleDirect = Regex("""(https://video-downloads\.googleusercontent\.com/[^\s"'<>]+)""")
            .find(html)?.groupValues?.get(1)
        val out = mutableListOf<ExtractedVideoLink>()
        if (!googleDirect.isNullOrBlank()) {
            val q = parseResolution(url)
            out += ExtractedVideoLink(
                source = sourceName,
                label = "$sourceName · Google CDN",
                url = encodeSpaces(googleDirect),
                qualityLabel = formatQualityLabel(q),
                resolutionNum = q,
                format = "mkv",
                headers = mapOf("User-Agent" to CHROME_UA)
            )
        }
        val doc = Jsoup.parse(html, url)
        val subLinks = doc.select("a[href]")
            .map { it.attr("abs:href") }
            .filter { href ->
                val l = href.lowercase()
                href != url && (l.contains("fastdl.") || l.contains("vcloud.") || l.contains("hubcloud.") || l.contains("gdflix."))
            }
            .distinct()
            .take(5)
        if (subLinks.isNotEmpty() && depth < 3) {
            coroutineScope {
                out += subLinks.map { async { extractAny(sourceName, it, url, depth + 1) } }.awaitAll().flatten()
            }
        }
        return out.distinctBy { it.url }
    }

    suspend fun extractVidHidePacked(sourceName: String, url: String): List<ExtractedVideoLink> {
        return try {
            val html = httpGet(url) ?: return emptyList()
            val unpacked = unpackDeanEdwards(html) ?: html
            val origin = baseOrigin(url).ifBlank { url }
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
            candidates.take(3).map { m3u8Url ->
                val qNum = parseResolution(m3u8Url).takeIf { it > 0 } ?: 1080
                val qLabel = formatQualityLabel(qNum)
                ExtractedVideoLink(
                    source = sourceName,
                    label = "$sourceName · HLS ($qLabel)",
                    url = encodeSpaces(m3u8Url),
                    qualityLabel = qLabel,
                    resolutionNum = qNum,
                    format = "hls",
                    headers = mapOf("Referer" to "$origin/", "User-Agent" to CHROME_UA),
                    isSeekable = true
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

    fun parseResolution(text: String): Int {
        val l = text.lowercase()
        return when {
            l.contains("2160") || l.contains("4k") || l.contains("uhd") -> 2160
            l.contains("1440") || l.contains("2k") -> 1440
            l.contains("1080") || l.contains("fhd") -> 1080
            l.contains("720") || l.contains("hd") -> 720
            l.contains("480") -> 480
            l.contains("360") -> 360
            else -> 1080
        }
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
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()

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
                    if (resp.code !in listOf(200, 206)) return@runCatching null
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    val isM3u = link.format == "hls" || link.url.contains(".m3u8", ignoreCase = true)
                    if (ct.contains("text/html") || ct.contains("application/json") || ct.contains("javascript") ||
                        ct.contains("application/zip") || ct.contains("x-zip") ||
                        (!isM3u && ct.startsWith("text/"))
                    ) {
                        return@runCatching null
                    }
                    val bytes = ByteArray(16)
                    val n = resp.body.byteStream().read(bytes)
                    if (n >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                        return@runCatching null // PK ZIP archive
                    }
                    if (n >= 1) {
                        val head = String(bytes, 0, n, Charsets.UTF_8).trimStart()
                        if (head.startsWith("<") || head.startsWith("{")) {
                            return@runCatching null
                        }
                        if (isM3u && !head.startsWith("#EXT")) {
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

        val checks = links.take(12).map { link ->
            async(Dispatchers.IO) {
                kotlinx.coroutines.withTimeoutOrNull(5500L) {
                    probeOnce(link, useCustomHeaders = true)
                        ?: if (link.headers.any { !it.key.equals("User-Agent", true) }) {
                            probeOnce(link, useCustomHeaders = false)
                        } else {
                            null
                        }
                }
            }
        }.awaitAll()

        checks.filterNotNull()
    }

    private fun encodeSpaces(url: String): String = url.replace(" ", "%20")
}
