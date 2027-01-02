package com.nyyrox.aniverse.data.movie

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI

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
 * Open-source build: HTTP helper & generic link utilities for external user-installed extensions.
 * Built-in third-party host extractors are excluded.
 */
internal object CloudStreamLinkExtractor {
    const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36"

    @Volatile
    var workerProxyFallbackEnabled: Boolean = true

    @Volatile
    var sessionCookieFetcher: (suspend (String) -> Map<String, String>)? = null

    private val client get() = com.nyyrox.aniverse.player.ZenkaiPlayerEngine.sharedOkHttpClient

    fun invalidateDynamicUrlCache() {}

    suspend fun getDynamicBaseUrl(key: String, fallback: String): String = fallback

    internal suspend fun fetchUrlsConfigJson(): JSONObject? = null

    suspend fun httpGet(
        url: String,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val b = Request.Builder().url(url).header("User-Agent", CHROME_UA)
            if (!referer.isNullOrBlank()) b.header("Referer", referer)
            extraHeaders.forEach { (k, v) -> b.header(k, v) }
            client.newCall(b.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    suspend fun httpPostJson(
        url: String,
        jsonBody: String,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val b = Request.Builder()
                .url(url)
                .header("User-Agent", CHROME_UA)
                .post(jsonBody.toRequestBody("application/json".toMediaType()))
            if (!referer.isNullOrBlank()) b.header("Referer", referer)
            extraHeaders.forEach { (k, v) -> b.header(k, v) }
            client.newCall(b.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    suspend fun resolveRedirectLocation(url: String, referer: String? = null): String? = null
    suspend fun resolveFinalUrl(url: String, referer: String? = null): String = url
    internal fun unwrapRedirectWrapperUrl(rawUrl: String): String = rawUrl
    internal fun extractCoreTitleHeadline(candidateTitle: String): String = candidateTitle
    internal fun isNonVideoLockerUrl(url: String): Boolean = false
    internal suspend fun verifyGdFlixDirectUrl(absHref: String, referer: String): String? = null
    fun canHandleUrl(lower: String): Boolean = false

    suspend fun extractAny(
        sourceName: String,
        rawUrl: String,
        referer: String = "",
        depth: Int = 0,
        resolutionHint: Int? = null,
        sizeHint: Pair<Long, String>? = null,
        specHint: String = "",
        extractorHint: String? = "",
        includeDownloadOnlyArchives: Boolean = false
    ): List<ExtractedVideoLink> = emptyList()

    internal suspend fun extractDirectStreamsFromPageHtml(
        pageUrl: String,
        sourceName: String = "CS3",
        referer: String? = null
    ): List<ExtractedVideoLink> = emptyList()

    suspend fun filterPlayable(links: List<ExtractedVideoLink>): List<ExtractedVideoLink> = links
    internal suspend fun probePlayableAndDownloadable(links: List<ExtractedVideoLink>): PlayableProbeResult =
        PlayableProbeResult(playable = links)

    fun parseSizeInfo(text: String?): Pair<Long, String>? = null
    fun formatBytes(bytes: Long): String? = null
    fun extractBytesParam(url: String): Long? = null
    fun parseResolutionOrNull(text: String): Int? {
        val s = text.lowercase()
        return when {
            "2160" in s || "4k" in s -> 2160
            "1440" in s || "2k" in s -> 1440
            "1080" in s -> 1080
            "720" in s -> 720
            "480" in s -> 480
            "360" in s -> 360
            else -> null
        }
    }
    fun parseResolution(text: String): Int = parseResolutionOrNull(text) ?: 1080
    fun inferResolutionFromSize(bytes: Long?): Int? = null
    fun normalizeDimensionsToHeight(width: Int, height: Int): Int = height
    fun extractSpecTag(text: String?): String = ""
    fun formatQualityLabel(res: Int): String = if (res >= 2160) "4K" else "${res}p"
    fun baseOrigin(url: String): String = runCatching {
        val u = URI(url)
        "${u.scheme}://${u.authority}"
    }.getOrDefault("")
    fun b64Decode(s: String): String = runCatching {
        String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8)
    }.getOrDefault("")
    fun b64Encode(s: String): String = runCatching {
        Base64.encodeToString(s.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }.getOrDefault("")
}
