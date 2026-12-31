package com.nyyrox.aniverse.data.extractor

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class TrailerQualityVariant(
    val label: String,
    val height: Int,
    val streamUrl: String,
    val userAgent: String,
    val isHls: Boolean = false,
    val isAdaptiveVideoOnly: Boolean = false,
    val audioUrl: String? = null,
    val audioUserAgent: String? = null,
    val audioIsMuxed: Boolean = false
)

data class YouTubeSearchHit(
    val videoId: String,
    val title: String,
    val channel: String,
    val durationText: String? = null,
    val thumbnailUrl: String
)

data class ExtractedTrailerStream(
    val videoId: String,
    val streamUrl: String,
    val userAgent: String,
    val isHls: Boolean = false,
    val isAdaptiveVideoOnly: Boolean = false,
    val qualityLabel: String? = null,
    val hlsUrl: String? = null,
    val mpdUrl: String? = null,
    val audioUrl: String? = null,
    val audioUserAgent: String? = null,
    val audioIsMuxed: Boolean = false,
    val progressiveFallback: TrailerQualityVariant? = null,
    val variants: List<TrailerQualityVariant> = emptyList()
)

enum class HeroNetworkTier { HIGH, MEDIUM, LOW }

/**
 * Pure-Kotlin YouTube stream extractor backed by Innertube player endpoints.
 * Extracts adaptive HLS (1080p/720p/480p/360p) alongside progressive MP4 variants
 * so both background hero playback (network-adaptive) and TrailerPlayerOverlay (user quality picker)
 * work smoothly without WebView or external browser redirects.
 */
object YouTubeTrailerExtractor {

    private const val INNERTUBE_PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val STREAM_CACHE_TTL_MS = 2 * 60 * 60 * 1000L // 2 hours
    private const val NEGATIVE_CACHE_TTL_MS = 15 * 60 * 1000L // 15 minutes

    private const val ANDROID_UA = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip"
    private const val IOS_UA = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)"

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private data class CacheEntry(
        val stream: ExtractedTrailerStream?,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun detectHeroNetworkTier(context: Context): HeroNetworkTier {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return HeroNetworkTier.HIGH
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return HeroNetworkTier.MEDIUM
            val isUnmeteredOrWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            val downKbps = caps.linkDownstreamBandwidthKbps
            when {
                isUnmeteredOrWifi || downKbps >= 10_000 -> HeroNetworkTier.HIGH
                downKbps in 3_000..9_999 -> HeroNetworkTier.MEDIUM
                else -> HeroNetworkTier.LOW
            }
        } catch (_: Exception) {
            HeroNetworkTier.HIGH
        }
    }

    /**
     * Determines a safe automatic ceiling height based on device tier (RAM + OS + hardware codecs):
     * - Low-end / budget devices (<= 4.5 GB RAM, lowRamDevice, Android < 10, or no 4K/1440p HW decoder)
     *   safely cap Auto selection to 1080p H.264 so playback never stutters or drops frames.
     * - Capable devices with hardware VP9 4K/1440p support unlock up to 2160p/1440p automatically on fast networks.
     */
    fun detectSafeAutoMaxHeight(context: Context): Int {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                if (am.isLowRamDevice) return 1080
                val memInfo = ActivityManager.MemoryInfo()
                am.getMemoryInfo(memInfo)
                if (memInfo.totalMem in 1L..4_500_000_000L) return 1080
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 1080

            var maxHeight = 1080
            val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            for (info in infos) {
                if (info.isEncoder) continue
                if (info.isSoftwareOnly) continue
                for (type in info.supportedTypes) {
                    if (!type.equals("video/x-vnd.on2.vp9", ignoreCase = true) &&
                        !type.equals("video/avc", ignoreCase = true)
                    ) continue
                    val videoCaps = try {
                        info.getCapabilitiesForType(type)?.videoCapabilities
                    } catch (_: Exception) {
                        null
                    } ?: continue
                    if (videoCaps.isSizeSupported(3840, 2160)) {
                        return 2160
                    } else if (videoCaps.isSizeSupported(2560, 1440)) {
                        maxHeight = maxOf(maxHeight, 1440)
                    }
                }
            }
            maxHeight
        } catch (_: Throwable) {
            1080
        }
    }

    fun pickVariantForNetwork(
        variants: List<TrailerQualityVariant>,
        tier: HeroNetworkTier,
        maxAutoHeight: Int = 2160
    ): TrailerQualityVariant? {
        // Prefer HLS in Auto mode: each .ts segment is an independent HTTP 200 request with muxed audio+video,
        // avoiding mid-stream 403s and MergingMediaSource stalls on raw adaptive googlevideo URLs.
        variants.firstOrNull { it.isHls }?.let { return it }
        val nonHls = variants.filter { !it.isHls }.sortedByDescending { it.height }
        if (nonHls.isEmpty()) return variants.firstOrNull()
        val targetMax = when (tier) {
            HeroNetworkTier.HIGH -> maxAutoHeight
            HeroNetworkTier.MEDIUM -> minOf(720, maxAutoHeight)
            HeroNetworkTier.LOW -> minOf(480, maxAutoHeight)
        }
        return nonHls.firstOrNull { it.height <= targetMax } ?: nonHls.last()
    }

    /** Normalizes a TMDB/AniList YouTube key or full watch/share/embed URL to a bare 11-char ID. */
    fun extractVideoId(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.equals("null", ignoreCase = true) || trimmed.equals("undefined", ignoreCase = true)) {
            return null
        }
        val extracted = when {
            trimmed.contains("v=") -> trimmed.substringAfter("v=").substringBefore("&").substringBefore("#").substringBefore("?")
            trimmed.contains("youtu.be/") -> trimmed.substringAfter("youtu.be/").substringBefore("?").substringBefore("&").substringBefore("#").substringBefore("/")
            trimmed.contains("embed/") -> trimmed.substringAfter("embed/").substringBefore("?").substringBefore("&").substringBefore("#").substringBefore("/")
            trimmed.contains("shorts/") -> trimmed.substringAfter("shorts/").substringBefore("?").substringBefore("&").substringBefore("#").substringBefore("/")
            else -> trimmed
        }.trim()
        return extracted.takeIf { it.length in 6..32 && !it.contains(" ") && !it.contains("/") }
    }

    fun getCached(keys: List<String>): ExtractedTrailerStream? {
        val now = System.currentTimeMillis()
        for (raw in keys) {
            val id = extractVideoId(raw) ?: continue
            val entry = cache[id]
            if (entry != null && entry.expiresAtMs > now && entry.stream != null) {
                return entry.stream
            }
        }
        return null
    }

    fun invalidate(videoKeyOrId: String?) {
        val id = extractVideoId(videoKeyOrId) ?: return
        cache.remove(id)
    }

    suspend fun extractFirstPlayable(keys: List<String>): ExtractedTrailerStream? = withContext(Dispatchers.IO) {
        val normalized = keys.mapNotNull { extractVideoId(it) }.distinct()
        for (id in normalized) {
            val stream = extract(id)
            if (stream != null) return@withContext stream
        }
        null
    }

    @Volatile
    var innerTubeVideoResolver: (suspend (String) -> ExtractedTrailerStream?)? = null

    suspend fun extract(videoKeyOrUrl: String): ExtractedTrailerStream? = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoKeyOrUrl) ?: return@withContext null
        val now = System.currentTimeMillis()
        cache[videoId]?.let { entry ->
            if (entry.expiresAtMs > now) return@withContext entry.stream
        }

        val resolved = coroutineScope {
            val itxDef = async { runCatching { innerTubeVideoResolver?.invoke(videoId) }.getOrNull() }
            val iosDef = async { queryIosClient(videoId) }
            val androidDef = async { queryAndroidClient(videoId) }
            val vrDef = async { queryAndroidVrClient(videoId) }
            val embDef = async { queryEmbeddedClient(videoId) }
            val itx = itxDef.await()
            val ios = iosDef.await()
            val android = androidDef.await()
            val vr = vrDef.await()
            val emb = embDef.await()
            val legacy = mergeStreams(videoId, ios, vr ?: android ?: emb)
            when {
                itx != null && legacy != null -> itx.copy(
                    hlsUrl = itx.hlsUrl ?: legacy.hlsUrl,
                    mpdUrl = itx.mpdUrl ?: legacy.mpdUrl,
                    progressiveFallback = itx.progressiveFallback ?: legacy.progressiveFallback,
                    variants = (itx.variants + legacy.variants).distinctBy { v -> "${v.height}-${v.isHls}" }.sortedByDescending { v -> v.height },
                )
                itx != null -> itx
                legacy != null -> legacy
                else -> queryPipedFallback(videoId)
            }
        }

        val ttl = if (resolved != null) STREAM_CACHE_TTL_MS else NEGATIVE_CACHE_TTL_MS
        cache[videoId] = CacheEntry(resolved, now + ttl)
        resolved
    }

    private fun mergeStreams(
        videoId: String,
        ios: ExtractedTrailerStream?,
        android: ExtractedTrailerStream?
    ): ExtractedTrailerStream? {
        val hlsUrl = ios?.hlsUrl ?: android?.hlsUrl
        val hlsUa = if (ios?.hlsUrl != null) ios.userAgent else android?.userAgent ?: IOS_UA

        // Muxed progressive MP4 (ANDROID itag=18, 360p) never suffers adaptive PO-Token 403s.
        // Use it both as guaranteed fallback and as unthrottled audio source for adaptive video tiers.
        val progFallback = android?.progressiveFallback
            ?: ios?.progressiveFallback
            ?: (android?.variants.orEmpty() + ios?.variants.orEmpty())
                .firstOrNull { !it.isHls && !it.isAdaptiveVideoOnly }

        val mergedRaw = (ios?.variants.orEmpty() + android?.variants.orEmpty())
            .filter { !it.isHls }
            .map { v ->
                if (v.isAdaptiveVideoOnly && progFallback != null) {
                    v.copy(
                        audioUrl = progFallback.streamUrl,
                        audioUserAgent = progFallback.userAgent,
                        audioIsMuxed = true
                    )
                } else {
                    v
                }
            }
            .distinctBy { it.height }
            .sortedByDescending { it.height }

        val withProgReplaced = if (progFallback != null) {
            mergedRaw.map { v ->
                if (v.height == progFallback.height) progFallback else v
            }.let { list ->
                if (list.any { it.height == progFallback.height }) list else (list + progFallback).sortedByDescending { it.height }
            }
        } else {
            mergedRaw
        }

        val selectableVariants = if (withProgReplaced.any { it.height >= 240 }) {
            withProgReplaced.filter { it.height >= 240 }
        } else {
            withProgReplaced
        }

        val allVariants = buildList {
            if (hlsUrl != null) {
                add(
                    TrailerQualityVariant(
                        label = "Auto (HLS)",
                        height = 1080,
                        streamUrl = hlsUrl,
                        userAgent = hlsUa,
                        isHls = true
                    )
                )
            }
            addAll(selectableVariants)
        }

        val topVariant = selectableVariants.firstOrNull()
        return when {
            hlsUrl != null -> ExtractedTrailerStream(
                videoId = videoId,
                streamUrl = hlsUrl,
                userAgent = hlsUa,
                isHls = true,
                qualityLabel = "Auto (HLS)",
                hlsUrl = hlsUrl,
                progressiveFallback = progFallback,
                variants = allVariants
            )
            progFallback != null -> ExtractedTrailerStream(
                videoId = videoId,
                streamUrl = progFallback.streamUrl,
                userAgent = progFallback.userAgent,
                isHls = false,
                isAdaptiveVideoOnly = false,
                qualityLabel = progFallback.label,
                hlsUrl = hlsUrl,
                progressiveFallback = progFallback,
                variants = allVariants
            )
            topVariant != null -> ExtractedTrailerStream(
                videoId = videoId,
                streamUrl = topVariant.streamUrl,
                userAgent = topVariant.userAgent,
                isHls = false,
                isAdaptiveVideoOnly = topVariant.isAdaptiveVideoOnly,
                qualityLabel = topVariant.label,
                hlsUrl = hlsUrl,
                audioUrl = topVariant.audioUrl,
                audioUserAgent = topVariant.audioUserAgent,
                audioIsMuxed = topVariant.audioIsMuxed,
                progressiveFallback = progFallback,
                variants = allVariants
            )
            else -> null
        }
    }

    private fun queryAndroidClient(videoId: String): ExtractedTrailerStream? {
        val clientJson = JSONObject().apply {
            put("clientName", "ANDROID")
            put("clientVersion", "20.10.38")
            put("androidSdkVersion", 34)
            put("userAgent", ANDROID_UA)
            put("osName", "Android")
            put("osVersion", "14")
            put("hl", "en")
            put("gl", "US")
        }
        return executeInnertubePlayer(videoId, clientJson, ANDROID_UA, clientHeaderName = "3", clientHeaderVersion = "20.10.38")
    }

    private fun queryIosClient(videoId: String): ExtractedTrailerStream? {
        val clientJson = JSONObject().apply {
            put("clientName", "IOS")
            put("clientVersion", "20.10.4")
            put("deviceMake", "Apple")
            put("deviceModel", "iPhone16,2")
            put("userAgent", IOS_UA)
            put("osName", "iPhone")
            put("osVersion", "18.3.2.22D82")
            put("hl", "en")
            put("gl", "US")
        }
        return executeInnertubePlayer(videoId, clientJson, IOS_UA, clientHeaderName = "5", clientHeaderVersion = "20.10.4")
    }

    suspend fun searchYouTube(query: String, limit: Int = 6): List<YouTubeSearchHit> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        return@withContext try {
            val payload = JSONObject().apply {
                put(
                    "context",
                    JSONObject().put(
                        "client",
                        JSONObject()
                            .put("clientName", "WEB")
                            .put("clientVersion", "2.20240726.00.00")
                            .put("hl", "en")
                            .put("gl", "US")
                    )
                )
                put("query", q)
            }
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .addHeader("Content-Type", "application/json")
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body.string()
                val out = mutableListOf<YouTubeSearchHit>()
                val seen = HashSet<String>()
                fun walk(node: Any?) {
                    if (out.size >= limit) return
                    when (node) {
                        is JSONObject -> {
                            val vr = node.optJSONObject("videoRenderer")
                            val rr = node.optJSONObject("reelItemRenderer")
                            val sl = node.optJSONObject("shortsLockupViewModel")
                            when {
                                vr != null -> {
                                    val vid = vr.optString("videoId").trim()
                                    if (vid.length in 6..32 && seen.add(vid)) {
                                        val title = vr.optJSONObject("title")?.optJSONArray("runs")
                                            ?.optJSONObject(0)?.optString("text").orEmpty()
                                        val channel = vr.optJSONObject("ownerText")?.optJSONArray("runs")
                                            ?.optJSONObject(0)?.optString("text").orEmpty()
                                        val dur = vr.optJSONObject("lengthText")?.optString("simpleText")
                                            ?.takeIf { it.isNotBlank() && it != "null" }
                                        val thumb = "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                                        if (title.isNotBlank()) {
                                            out += YouTubeSearchHit(vid, title, channel, dur, thumb)
                                        }
                                    }
                                }
                                rr != null -> {
                                    val vid = rr.optString("videoId").trim()
                                    if (vid.length in 6..32 && seen.add(vid)) {
                                        val title = rr.optJSONObject("headline")?.optString("simpleText")
                                            ?.takeIf { it.isNotBlank() } ?: "YouTube Short"
                                        val thumb = "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                                        out += YouTubeSearchHit(vid, title, "Shorts", "Short", thumb)
                                    }
                                }
                                sl != null -> {
                                    val vid = sl.optJSONObject("onTap")
                                        ?.optJSONObject("innertubeCommand")
                                        ?.optJSONObject("reelWatchEndpoint")
                                        ?.optString("videoId")?.trim().orEmpty()
                                    if (vid.length in 6..32 && seen.add(vid)) {
                                        val title = sl.optJSONObject("overlayMetadata")
                                            ?.optJSONObject("primaryText")?.optString("content")
                                            ?.takeIf { it.isNotBlank() } ?: "YouTube Short"
                                        val thumb = "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                                        out += YouTubeSearchHit(vid, title, "Shorts", "Short", thumb)
                                    }
                                }
                                else -> {
                                    val keys = node.keys()
                                    while (keys.hasNext()) {
                                        walk(node.opt(keys.next()))
                                    }
                                }
                            }
                        }
                        is JSONArray -> {
                            for (i in 0 until node.length()) walk(node.opt(i))
                        }
                    }
                }
                walk(JSONObject(raw))
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun queryEmbeddedClient(videoId: String): ExtractedTrailerStream? {
        val embedUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        return try {
            val payload = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject()
                                .put("clientName", "TVHTML5_SIMPLY_EMBEDDED_PLAYER")
                                .put("clientVersion", "2.0")
                                .put("hl", "en")
                                .put("gl", "US")
                        )
                        put("thirdParty", JSONObject().put("embedUrl", "https://www.youtube.com/embed/$videoId"))
                    }
                )
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }
            val request = Request.Builder()
                .url(INNERTUBE_PLAYER_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .addHeader("Content-Type", "application/json")
                .addHeader("User-Agent", embedUa)
                .addHeader("X-YouTube-Client-Name", "85")
                .addHeader("X-YouTube-Client-Version", "2.0")
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                parseInnertubePlayerBody(videoId, resp.body.string(), embedUa)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryAndroidVrClient(videoId: String): ExtractedTrailerStream? {
        val vrUa = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        val clientJson = JSONObject().apply {
            put("clientName", "ANDROID_VR")
            put("clientVersion", "1.60.19")
            put("androidSdkVersion", 32)
            put("deviceMake", "Oculus")
            put("deviceModel", "Quest 3")
            put("userAgent", vrUa)
            put("osName", "Android")
            put("osVersion", "12L")
            put("hl", "en")
            put("gl", "US")
        }
        return executeInnertubePlayer(videoId, clientJson, vrUa, clientHeaderName = "28", clientHeaderVersion = "1.60.19")
    }

    private fun executeInnertubePlayer(
        videoId: String,
        clientJson: JSONObject,
        userAgent: String,
        clientHeaderName: String,
        clientHeaderVersion: String
    ): ExtractedTrailerStream? {
        return try {
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", clientJson))
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }
            val request = Request.Builder()
                .url(INNERTUBE_PLAYER_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .addHeader("Content-Type", "application/json")
                .addHeader("User-Agent", userAgent)
                .addHeader("X-YouTube-Client-Name", clientHeaderName)
                .addHeader("X-YouTube-Client-Version", clientHeaderVersion)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body.string()
                parseInnertubePlayerBody(videoId, body, userAgent)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseInnertubePlayerBody(videoId: String, body: String, userAgent: String): ExtractedTrailerStream? {
        return try {
            if (body.isBlank()) return null

            val root = JSONObject(body)
            val status = root.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
            if (!status.equals("OK", ignoreCase = true)) return null

            val streamingData = root.optJSONObject("streamingData") ?: return null
            val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.startsWith("http") }
            val mpdUrl = streamingData.optString("dashManifestUrl").takeIf { it.startsWith("http") }
            val adaptiveArray = streamingData.optJSONArray("adaptiveFormats")
            val adaptiveVariants = parseAdaptiveFormats(adaptiveArray, userAgent)
            val progressiveVariants = parseProgressiveFormats(streamingData.optJSONArray("formats"), userAgent)
            val directAudioUrl = findBestAdaptiveAudioUrl(adaptiveArray)

            val combinedByHeight = linkedMapOf<Int, TrailerQualityVariant>()
            adaptiveVariants.forEach { combinedByHeight[it.height] = it }
            progressiveVariants.forEach { combinedByHeight.putIfAbsent(it.height, it) }
            val variants = combinedByHeight.values.sortedByDescending { it.height }

            val primaryVariant = variants.firstOrNull()
            val primaryUrl = primaryVariant?.streamUrl ?: hlsUrl ?: mpdUrl ?: directAudioUrl ?: return null
            val primaryLabel = primaryVariant?.label ?: if (hlsUrl != null) "Auto (HLS)" else if (mpdUrl != null) "Auto (MPD)" else if (directAudioUrl != null) "Audio" else null
            val progFallback = progressiveVariants.firstOrNull()
            ExtractedTrailerStream(
                videoId = videoId,
                streamUrl = primaryUrl,
                userAgent = userAgent,
                isHls = primaryVariant == null && hlsUrl != null,
                isAdaptiveVideoOnly = primaryVariant?.isAdaptiveVideoOnly == true,
                qualityLabel = primaryLabel,
                hlsUrl = hlsUrl,
                mpdUrl = mpdUrl,
                audioUrl = primaryVariant?.audioUrl ?: directAudioUrl,
                audioUserAgent = primaryVariant?.audioUserAgent ?: if (directAudioUrl != null) userAgent else null,
                audioIsMuxed = primaryVariant?.audioIsMuxed == true,
                progressiveFallback = progFallback,
                variants = variants
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun formatTrailerQualityLabel(rawLabel: String, height: Int): String {
        val base = rawLabel.takeIf { it.isNotBlank() } ?: "${height}p"
        return when {
            height >= 2160 && !base.contains("4K", ignoreCase = true) -> "$base (4K)"
            height >= 1440 && !base.contains("HD", ignoreCase = true) -> "$base HD"
            height >= 1080 && !base.contains("HD", ignoreCase = true) -> "$base HD"
            else -> base
        }
    }

    private fun findBestAdaptiveAudioUrl(adaptiveFormats: JSONArray?): String? {
        if (adaptiveFormats == null || adaptiveFormats.length() == 0) return null
        var bestAudioUrl: String? = null
        var bestAudioScore = -1
        for (i in 0 until adaptiveFormats.length()) {
            val fmt = adaptiveFormats.optJSONObject(i) ?: continue
            val url = fmt.optString("url")
            if (!url.startsWith("http")) continue
            val mimeType = fmt.optString("mimeType")
            if (!mimeType.startsWith("audio/", ignoreCase = true)) continue
            val isMp4a = mimeType.contains("mp4a", ignoreCase = true) || mimeType.contains("audio/mp4", ignoreCase = true)
            val isAacLc = mimeType.contains("mp4a.40.2", ignoreCase = true)
            val bitrateKbps = (fmt.optInt("bitrate", 0) / 1000).coerceAtLeast(0)
            val score = (if (isMp4a) 100_000 else 20_000) + (if (isAacLc) 10_000 else 0) + bitrateKbps
            if (score > bestAudioScore) {
                bestAudioScore = score
                bestAudioUrl = url
            }
        }
        return bestAudioUrl
    }

    private fun parseAdaptiveFormats(adaptiveFormats: JSONArray?, userAgent: String): List<TrailerQualityVariant> {
        if (adaptiveFormats == null || adaptiveFormats.length() == 0) return emptyList()

        // Find highest-compatibility audio track on the same client (AAC mp4a preferred over Opus)
        var bestAudioUrl: String? = null
        var bestAudioScore = -1
        for (i in 0 until adaptiveFormats.length()) {
            val fmt = adaptiveFormats.optJSONObject(i) ?: continue
            val url = fmt.optString("url")
            if (!url.startsWith("http")) continue
            val mimeType = fmt.optString("mimeType")
            if (!mimeType.startsWith("audio/", ignoreCase = true)) continue
            val isMp4a = mimeType.contains("mp4a", ignoreCase = true) || mimeType.contains("audio/mp4", ignoreCase = true)
            val isAacLc = mimeType.contains("mp4a.40.2", ignoreCase = true)
            val bitrateKbps = (fmt.optInt("bitrate", 0) / 1000).coerceAtLeast(0)
            val score = (if (isMp4a) 100_000 else 20_000) + (if (isAacLc) 10_000 else 0) + bitrateKbps
            if (score > bestAudioScore) {
                bestAudioScore = score
                bestAudioUrl = url
            }
        }
        if (bestAudioUrl == null) return emptyList()

        val bestByHeight = linkedMapOf<Int, Pair<Int, TrailerQualityVariant>>()
        for (i in 0 until adaptiveFormats.length()) {
            val fmt = adaptiveFormats.optJSONObject(i) ?: continue
            val url = fmt.optString("url")
            if (!url.startsWith("http")) continue
            val mimeType = fmt.optString("mimeType")
            if (!mimeType.startsWith("video/", ignoreCase = true)) continue
            val height = fmt.optInt("height", 0)
            if (height <= 0) continue

            val isAvc = mimeType.contains("avc1", ignoreCase = true)
            val isVp9 = mimeType.contains("vp9", ignoreCase = true) || mimeType.contains("vp09", ignoreCase = true)
            val isAv1 = mimeType.contains("av01", ignoreCase = true)
            val isMp4 = mimeType.contains("video/mp4", ignoreCase = true)
            val fps = fmt.optInt("fps", 30).coerceIn(1, 120)
            val codecScore = when {
                isAvc -> 30_000
                isVp9 -> 20_000
                isAv1 -> 5_000
                else -> 10_000
            } + (if (isMp4) 1_000 else 0) + (fps * 10)

            val label = formatTrailerQualityLabel(fmt.optString("qualityLabel"), height)
            val prev = bestByHeight[height]
            if (prev == null || codecScore > prev.first) {
                bestByHeight[height] = codecScore to TrailerQualityVariant(
                    label = label,
                    height = height,
                    streamUrl = url,
                    userAgent = userAgent,
                    isHls = false,
                    isAdaptiveVideoOnly = true,
                    audioUrl = bestAudioUrl,
                    audioUserAgent = userAgent,
                    audioIsMuxed = false
                )
            }
        }

        return bestByHeight.values
            .map { it.second }
            .sortedByDescending { it.height }
    }

    private fun parseProgressiveFormats(formats: JSONArray?, userAgent: String): List<TrailerQualityVariant> {
        if (formats == null || formats.length() == 0) return emptyList()
        val bestByHeight = linkedMapOf<Int, Pair<Int, TrailerQualityVariant>>()

        for (i in 0 until formats.length()) {
            val fmt = formats.optJSONObject(i) ?: continue
            val url = fmt.optString("url")
            if (!url.startsWith("http")) continue
            val mimeType = fmt.optString("mimeType")
            val height = fmt.optInt("height", 0)
            if (height <= 0) continue
            val isMp4 = mimeType.contains("video/mp4", ignoreCase = true)
            val isAvc = mimeType.contains("avc1", ignoreCase = true)
            val codecScore = (if (isMp4) 10_000 else 0) + (if (isAvc) 5_000 else 0) + height
            val label = fmt.optString("qualityLabel").takeIf { it.isNotBlank() } ?: "${height}p"

            val prev = bestByHeight[height]
            if (prev == null || codecScore > prev.first) {
                bestByHeight[height] = codecScore to TrailerQualityVariant(
                    label = label,
                    height = height,
                    streamUrl = url,
                    userAgent = userAgent,
                    isHls = false
                )
            }
        }

        return bestByHeight.values
            .map { it.second }
            .sortedByDescending { it.height }
    }

    private fun queryPipedFallback(videoId: String): ExtractedTrailerStream? {
        val hosts = listOf("https://pipedapi.kavin.rocks", "https://api.piped.private.coffee")
        val ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        for (base in hosts) {
            try {
                val req = Request.Builder()
                    .url("$base/streams/$videoId")
                    .addHeader("User-Agent", ua)
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) continue
                    val root = JSONObject(resp.body.string())
                    val hls = root.optString("hls").takeIf { it.startsWith("http") }
                    val audioStreams = root.optJSONArray("audioStreams")
                    var bestAudio: String? = null
                    if (audioStreams != null) {
                        for (i in 0 until audioStreams.length()) {
                            val a = audioStreams.optJSONObject(i) ?: continue
                            val u = a.optString("url")
                            if (u.startsWith("http") && a.optString("mimeType").contains("mp4", ignoreCase = true)) {
                                bestAudio = u
                                break
                            }
                        }
                    }
                    val videoStreams = root.optJSONArray("videoStreams")
                    val variants = mutableListOf<TrailerQualityVariant>()
                    if (videoStreams != null) {
                        for (i in 0 until videoStreams.length()) {
                            val v = videoStreams.optJSONObject(i) ?: continue
                            val u = v.optString("url")
                            if (!u.startsWith("http")) continue
                            val q = v.optString("quality")
                            val h = Regex("(\\d+)p").find(q)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: continue
                            val videoOnly = v.optBoolean("videoOnly", true)
                            if (videoOnly && bestAudio == null) continue
                            variants += TrailerQualityVariant(
                                label = q.ifBlank { "${h}p" },
                                height = h,
                                streamUrl = u,
                                userAgent = ua,
                                isHls = false,
                                isAdaptiveVideoOnly = videoOnly,
                                audioUrl = if (videoOnly) bestAudio else null,
                                audioUserAgent = if (videoOnly) ua else null,
                                audioIsMuxed = !videoOnly
                            )
                        }
                    }
                    val sorted = variants.distinctBy { it.height }.sortedByDescending { it.height }
                    val prog = sorted.firstOrNull { !it.isAdaptiveVideoOnly }
                    val top = sorted.firstOrNull()
                    if (hls != null || top != null) {
                        return ExtractedTrailerStream(
                            videoId = videoId,
                            streamUrl = hls ?: top!!.streamUrl,
                            userAgent = ua,
                            isHls = hls != null && top == null,
                            isAdaptiveVideoOnly = top?.isAdaptiveVideoOnly == true,
                            qualityLabel = top?.label ?: "Auto (HLS)",
                            hlsUrl = hls,
                            audioUrl = top?.audioUrl,
                            audioUserAgent = top?.audioUserAgent,
                            audioIsMuxed = top?.audioIsMuxed == true,
                            progressiveFallback = prog,
                            variants = sorted
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        return null
    }
}
