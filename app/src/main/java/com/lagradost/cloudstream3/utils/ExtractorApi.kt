@file:Suppress("DEPRECATION", "DEPRECATION_ERROR", "unused")

package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.IDownloadableMinimum
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.extractors.builtInExtractorApis
import com.lagradost.cloudstream3.mvvm.logError
import java.util.UUID
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlin.uuid.toJavaUuid
import kotlin.uuid.toKotlinUuid

enum class ExtractorLinkType {
    VIDEO,
    M3U8,
    DASH,
    TORRENT,
    MAGNET
}

// Keep non-null for existing unit tests while still auto-inferring inside newExtractorLink
val INFER_TYPE: ExtractorLinkType = ExtractorLinkType.VIDEO

val CLEARKEY_UUID: UUID = UUID(-0x1d8e62a7567a4c37L, 0x781AB030AF78D30EL)
val WIDEVINE_UUID: UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)
val PLAYREADY_UUID: UUID = UUID(-0x65fb0f8667bfbd7aL, -0x546d19a41f77a06bL)

@OptIn(ExperimentalUuidApi::class)
val CLEARKEY_DRM_UUID: Uuid = CLEARKEY_UUID.toKotlinUuid()

@OptIn(ExperimentalUuidApi::class)
val WIDEVINE_DRM_UUID: Uuid = WIDEVINE_UUID.toKotlinUuid()

@OptIn(ExperimentalUuidApi::class)
val PLAYREADY_DRM_UUID: Uuid = PLAYREADY_UUID.toKotlinUuid()

enum class Qualities(val value: Int, val defaultPriority: Int = 1) {
    Unknown(400),
    P144(144),
    P240(240),
    P360(360),
    P480(480),
    P720(720),
    P1080(1080),
    P1440(1440),
    P2160(2160);

    companion object {
        fun getStringByQuality(quality: Int): String = "${quality}p"
    }
}

open class ExtractorLink(
    open val source: String,
    open val name: String,
    override val url: String,
    override var referer: String = "",
    open var quality: Int = Qualities.Unknown.value,
    override var headers: Map<String, String> = mapOf(),
    open var extractorData: String? = null,
    open var type: ExtractorLinkType = inferTypeFromUrl(url),
    open var audioTracks: List<Any> = emptyList()
) : IDownloadableMinimum {
    val isM3u8: Boolean get() = type == ExtractorLinkType.M3U8
    val isDash: Boolean get() = type == ExtractorLinkType.DASH

    fun getAllHeaders(): Map<String, String> {
        return if (referer.isBlank()) {
            headers
        } else if (headers.keys.none { it.equals("referer", ignoreCase = true) }) {
            headers + mapOf("referer" to referer)
        } else {
            headers
        }
    }

    suspend fun getVideoSize(timeoutSeconds: Long = 3L): Long? {
        if (this.type != ExtractorLinkType.VIDEO) return null
        return runCatching {
            val response = app.head(this.url, headers = headers, referer = referer, timeout = timeoutSeconds)
            response.headers["Content-Length"]?.toLongOrNull()
        }.getOrNull()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExtractorLink) return false
        return url == other.url && source == other.source && name == other.name && type == other.type
    }

    override fun hashCode(): Int {
        var result = source.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + url.hashCode()
        result = 31 * result + type.hashCode()
        return result
    }

    override fun toString(): String =
        "ExtractorLink(source=$source, name=$name, quality=$quality, type=$type, url=$url)"
}

@OptIn(ExperimentalUuidApi::class)
open class DrmExtractorLink(
    source: String,
    name: String,
    url: String,
    referer: String = "",
    quality: Int = Qualities.Unknown.value,
    headers: Map<String, String> = mapOf(),
    extractorData: String? = null,
    type: ExtractorLinkType = inferTypeFromUrl(url),
    open var kid: String? = null,
    open var key: String? = null,
    open var uuid: Uuid = CLEARKEY_DRM_UUID,
    open var kty: String? = "oct",
    open var keyRequestParameters: HashMap<String, String> = hashMapOf(),
    open var licenseUrl: String? = null,
    audioTracks: List<Any> = emptyList()
) : ExtractorLink(source, name, url, referer, quality, headers, extractorData, type, audioTracks) {
    fun setUuid(uuid: UUID) {
        this.uuid = uuid.toKotlinUuid()
    }

    fun getUuid(): UUID = this.uuid.toJavaUuid()
}

fun inferTypeFromUrl(url: String, requested: ExtractorLinkType? = null): ExtractorLinkType {
    val clean = url.substringBefore("?").lowercase()
    return when {
        clean.startsWith("magnet:") -> ExtractorLinkType.MAGNET
        clean.endsWith(".torrent") -> ExtractorLinkType.TORRENT
        clean.contains(".m3u8") || clean.contains("/m3u8") || clean.endsWith(".m3u") -> ExtractorLinkType.M3U8
        clean.contains(".mpd") -> ExtractorLinkType.DASH
        requested != null -> requested
        else -> ExtractorLinkType.VIDEO
    }
}

val extractorApis: AtomicMutableList<ExtractorApi> by lazy {
    AtomicMutableList(builtInExtractorApis)
}

abstract class ExtractorApi {
    open val name: String = ""
    open val mainUrl: String = ""
    open val requiresReferer: Boolean = false
    var sourcePlugin: String? = null

    open fun getExtractorUrl(id: String): String = id

    @Throws(Exception::class)
    open suspend fun getUrl(url: String, referer: String? = null): List<ExtractorLink>? = emptyList()

    @Throws(Exception::class)
    open suspend fun getUrl(
        url: String,
        referer: String? = null,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        getUrl(url, referer)?.forEach(callback)
    }

    suspend fun getSafeUrl(
        url: String,
        referer: String? = null,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        try {
            getUrl(url, referer, subtitleCallback, callback)
        } catch (e: Exception) {
            logError(e)
        }
    }
}

fun ExtractorApi.fixUrl(url: String): String {
    if (url.startsWith("http") || url.startsWith("{\"")) return url
    if (url.isEmpty()) return ""
    if (url.startsWith("//")) return "https:$url"
    return if (url.startsWith('/')) mainUrl.trimEnd('/') + url else "${mainUrl.trimEnd('/')}/$url"
}

fun getExtractorApiFromName(name: String): ExtractorApi {
    return extractorApis.firstOrNull { it.name == name } ?: extractorApis.first()
}

fun requireReferer(name: String): Boolean = getExtractorApiFromName(name).requiresReferer

fun httpsify(url: String): String {
    val trimmed = url.trim()
    return when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("http://") -> trimmed
        trimmed.startsWith("https://") -> trimmed
        else -> trimmed
    }
}

fun getPacked(string: String): String? {
    val idx = string.indexOf("eval(function(p,a,c,k,e,")
    if (idx < 0) return null
    return string.substring(idx)
}

fun getAndUnpack(string: String): String {
    val packed = getPacked(string) ?: string
    return JsUnpacker(packed).unpack() ?: string
}

fun getQualityFromName(qualityName: String?): Int {
    val upper = qualityName?.uppercase().orEmpty()
    return when {
        upper.contains("2160") || upper.contains("4K") || upper.contains("UHD") -> Qualities.P2160.value
        upper.contains("1440") || upper.contains("2K") || upper.contains("QHD") -> Qualities.P1440.value
        upper.contains("1080") || upper.contains("FHD") -> Qualities.P1080.value
        upper.contains("720") || upper == "HD" -> Qualities.P720.value
        upper.contains("480") || upper == "SD" -> Qualities.P480.value
        upper.contains("360") -> Qualities.P360.value
        upper.contains("240") -> Qualities.P240.value
        upper.contains("144") -> Qualities.P144.value
        else -> Regex("""(\d{3,4})p""", RegexOption.IGNORE_CASE).find(upper)?.groupValues?.get(1)?.toIntOrNull()
            ?: Qualities.Unknown.value
    }
}

suspend fun newExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType? = null,
    initializer: suspend ExtractorLink.() -> Unit = { }
): ExtractorLink {
    val resolvedType = inferTypeFromUrl(url, type)
    val link = ExtractorLink(
        source = source,
        name = name,
        url = url,
        referer = "",
        quality = Qualities.Unknown.value,
        headers = mapOf(),
        extractorData = null,
        type = resolvedType
    )
    link.initializer()
    return link
}

@OptIn(ExperimentalUuidApi::class)
suspend fun newDrmExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType? = null,
    uuid: UUID,
    initializer: suspend DrmExtractorLink.() -> Unit = { }
): DrmExtractorLink = newDrmExtractorLink(
    source = source,
    name = name,
    url = url,
    type = type,
    uuid = uuid.toKotlinUuid(),
    initializer = initializer
)

@OptIn(ExperimentalUuidApi::class)
suspend fun newDrmExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType? = null,
    uuid: Uuid,
    initializer: suspend DrmExtractorLink.() -> Unit = { }
): DrmExtractorLink {
    val resolvedType = inferTypeFromUrl(url, type)
    val link = DrmExtractorLink(
        source = source,
        name = name,
        url = url,
        referer = "",
        quality = Qualities.Unknown.value,
        headers = mapOf(),
        extractorData = null,
        type = resolvedType,
        uuid = uuid
    )
    link.initializer()
    return link
}

suspend fun loadExtractor(
    url: String,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (ExtractorLink) -> Unit
): Boolean = loadExtractor(url, null, subtitleCallback, callback)

private fun extractHostBrand(urlOrHost: String): String {
    val raw = urlOrHost.trim().lowercase()
    val host = raw.substringAfter("://", raw).substringBefore("/").substringBefore(":").removePrefix("www.")
    val labels = host.split('.').filter { part ->
        part.isNotBlank() &&
            part != "*" &&
            !part.contains('*') &&
            !Regex("""^(?:new\d*|ww\d*|dl|cdn|play|embed|v\d+|s\d+)$""").matches(part)
    }
    return labels.firstOrNull { it.length >= 4 } ?: labels.firstOrNull().orEmpty()
}

internal fun apiMatchesUrl(api: ExtractorApi, cleanUrl: String): Boolean {
    val base = api.mainUrl.trimEnd('/')
    if (base.isBlank()) return false
    if (!base.contains('*') && cleanUrl.startsWith(base, ignoreCase = true)) return true
    val apiHost = base.substringAfter("://", base).substringBefore("/").substringBefore(":").removePrefix("www.").lowercase()
    val urlHost = cleanUrl.substringAfter("://", cleanUrl).substringBefore("/").substringBefore(":").removePrefix("www.").lowercase()
    if (!apiHost.contains('*') && apiHost.isNotBlank() && (urlHost == apiHost || urlHost.endsWith(".$apiHost"))) return true
    if (apiHost.contains('*')) {
        val wildcardPattern = "^" + Regex.escape(apiHost).replace("\\*", ".*") + "$"
        if (runCatching { Regex(wildcardPattern).matches(urlHost) }.getOrDefault(false)) return true
    }
    val apiBrand = extractHostBrand(apiHost)
    val urlBrand = extractHostBrand(urlHost)
    return apiBrand.length >= 4 && apiBrand == urlBrand
}

internal fun extractedVideoToExtractorLink(
    item: com.nyyrox.aniverse.data.movie.ExtractedVideoLink,
    fallbackSource: String,
    fallbackReferer: String?
): ExtractorLink {
    val inferredType = if (item.format.equals("hls", ignoreCase = true)) {
        ExtractorLinkType.M3U8
    } else if (item.format.equals("dash", ignoreCase = true)) {
        ExtractorLinkType.DASH
    } else {
        inferTypeFromUrl(item.url)
    }
    val itemReferer = item.headers["Referer"] ?: item.headers["referer"] ?: fallbackReferer.orEmpty()
    return ExtractorLink(
        source = item.source.ifBlank { fallbackSource },
        name = item.source.ifBlank { fallbackSource },
        url = item.url,
        referer = itemReferer,
        quality = item.resolutionNum ?: Qualities.Unknown.value,
        headers = item.headers,
        type = inferredType
    )
}

@OptIn(ExperimentalUuidApi::class)
internal fun normalizeEmittedExtractorLink(link: ExtractorLink): ExtractorLink? {
    val unwrapped = com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.unwrapRedirectWrapperUrl(link.url)
    val cleanNoQuery = unwrapped.substringBefore("?").lowercase()
    if (cleanNoQuery.endsWith(".zip") || cleanNoQuery.endsWith(".rar") ||
        cleanNoQuery.endsWith(".7z") || cleanNoQuery.endsWith(".apk")
    ) {
        return null
    }
    val cleanHeaders = link.headers.filterKeys { !it.equals("range", ignoreCase = true) }
    val resolvedType = inferTypeFromUrl(unwrapped, link.type)
    if (unwrapped == link.url) {
        link.headers = cleanHeaders
        link.type = resolvedType
        return link
    }
    if (link is DrmExtractorLink) {
        return DrmExtractorLink(
            source = link.source,
            name = link.name,
            url = unwrapped,
            referer = link.referer,
            quality = link.quality,
            headers = cleanHeaders,
            extractorData = link.extractorData,
            type = resolvedType,
            kid = link.kid,
            key = link.key,
            uuid = link.uuid,
            kty = link.kty,
            keyRequestParameters = link.keyRequestParameters,
            licenseUrl = link.licenseUrl,
            audioTracks = link.audioTracks
        )
    }
    return ExtractorLink(
        source = link.source,
        name = link.name,
        url = unwrapped,
        referer = link.referer,
        quality = link.quality,
        headers = cleanHeaders,
        extractorData = link.extractorData,
        type = resolvedType,
        audioTracks = link.audioTracks
    )
}

internal fun isPlayableRemoteStreamUrl(url: String): Boolean {
    val lower = url.trim().lowercase()
    return lower.startsWith("http://") ||
        lower.startsWith("https://") ||
        lower.startsWith("rtsp://") ||
        lower.startsWith("rtmp://") ||
        lower.startsWith("rtmps://") ||
        lower.startsWith("udp://") ||
        lower.startsWith("rtp://") ||
        lower.startsWith("srt://") ||
        lower.startsWith("mms://")
}

suspend fun loadExtractor(
    url: String,
    referer: String? = null,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (ExtractorLink) -> Unit
): Boolean {
    if (url.isBlank()) return false
    val cleanUrl = httpsify(url.trim())
    if (cleanUrl.isBlank()) return false

    var emitted = false
    val wrappedCallback: (ExtractorLink) -> Unit = { rawLink ->
        val normalized = normalizeEmittedExtractorLink(rawLink)
        if (normalized != null && isPlayableRemoteStreamUrl(normalized.url)) {
            emitted = true
            callback(normalized)
        }
    }

    val matchingApis = extractorApis.filter { apiMatchesUrl(it, cleanUrl) }
    val customFirst = matchingApis.filter {
        it !is com.lagradost.cloudstream3.extractors.ZenkaiDelegatedExtractor
    }.reversed()
    for (api in customFirst) {
        try {
            api.getUrl(cleanUrl, referer, subtitleCallback, wrappedCallback)
        } catch (t: Throwable) {
            logError(t)
        }
        if (emitted) return true
    }

    val delegatedHint = matchingApis.filterIsInstance<com.lagradost.cloudstream3.extractors.ZenkaiDelegatedExtractor>()
        .firstOrNull()?.name
    val extracted = runCatching {
        com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.extractAny(
            sourceName = matchingApis.firstOrNull()?.name ?: extractHostBrand(cleanUrl).ifBlank { "Stream" },
            rawUrl = cleanUrl,
            referer = referer.orEmpty(),
            depth = 0,
            extractorHint = delegatedHint
        )
    }.getOrDefault(emptyList())

    for (item in extracted) {
        val link = extractedVideoToExtractorLink(item, matchingApis.firstOrNull()?.name ?: "Stream", referer)
        emitted = true
        callback(link)
    }
    if (emitted) return true

    for (api in matchingApis.filterIsInstance<com.lagradost.cloudstream3.extractors.ZenkaiDelegatedExtractor>()) {
        try {
            api.getUrl(cleanUrl, referer, subtitleCallback, wrappedCallback)
        } catch (t: Throwable) {
            logError(t)
        }
        if (emitted) return true
    }

    val cleanNoQuery = cleanUrl.substringBefore("?").lowercase()
    val isStaticBinary = cleanNoQuery.endsWith(".zip") || cleanNoQuery.endsWith(".rar") ||
        cleanNoQuery.endsWith(".7z") || cleanNoQuery.endsWith(".apk") ||
        cleanNoQuery.endsWith(".torrent")
    if (!isStaticBinary) {
        val hdrs = buildMap {
            if (!referer.isNullOrBlank()) put("Referer", referer)
        }
        val sniffed = kotlinx.coroutines.withTimeoutOrNull(8_500L) {
            com.lagradost.cloudstream3.network.WebViewResolver(
                interceptUrl = Regex("""(?i)(?:\.(?:m3u8|mp4|mkv|mpd|webm)(?:\?|#|$)|googleusercontent\.com/videoplayback|video-downloads\.googleusercontent\.com|/api/file/|\.r2\.dev/|\.r2\.cloudflarestorage\.com/|/master\.(?:txt|json)|/playlist\.m3u8|abysscdn|iamcdn|hydrax|neocdn|vidsrc|cloudnestra|vidstack|p2pstream)"""),
                timeout = 8_500L
            ).withMediaContentTypeDetection().resolveUsingWebView(cleanUrl, referer, hdrs).first
        }
        if (sniffed != null) {
            val sniffUrl = sniffed.url.toString()
            val outHeaders = linkedMapOf<String, String>()
            sniffed.headers.forEach { (k, v) -> outHeaders[k] = v }
            if (!referer.isNullOrBlank() && outHeaders.keys.none { it.equals("Referer", true) }) {
                outHeaders["Referer"] = referer
            }
            val inferred = if (sniffUrl.contains(".m3u8", ignoreCase = true)) {
                ExtractorLinkType.M3U8
            } else {
                inferTypeFromUrl(sniffUrl)
            }
            wrappedCallback(
                ExtractorLink(
                    source = matchingApis.firstOrNull()?.name ?: extractHostBrand(cleanUrl).ifBlank { "Stream" },
                    name = matchingApis.firstOrNull()?.name ?: extractHostBrand(cleanUrl).ifBlank { "Stream" },
                    url = sniffUrl,
                    referer = outHeaders["Referer"] ?: referer.orEmpty(),
                    quality = Qualities.Unknown.value,
                    type = inferred,
                    headers = outHeaders
                )
            )
        }
    }
    return emitted
}
