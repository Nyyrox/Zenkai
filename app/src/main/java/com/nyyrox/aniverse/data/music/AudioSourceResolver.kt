package com.nyyrox.aniverse.data.music

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.abs

enum class AudioSource(
    val id: String,
    val label: String,
    val qualityTag: String,
) {
    MONOCHROME("monochrome", "Lossless", "FLAC · 16/24-bit"),
    JIOSAAVN("jiosaavn", "JioSaavn Hi-Quality", "320 kbps M4A"),
    INNERTUBEX("innertubex", "YouTube Music (InnerTubeX)", "160 kbps Opus"),
    YOUTUBE_IOS("youtube_ios", "YouTube iOS Direct", "143 kbps Opus / M4A"),
    YOUTUBE_FALLBACK("youtube_fallback", "YouTube Fallback", "128 kbps M4A / HLS");

    companion object {
        val defaultPriority: List<AudioSource> = listOf(MONOCHROME, JIOSAAVN, INNERTUBEX, YOUTUBE_IOS, YOUTUBE_FALLBACK)

        fun fromIds(ids: List<String>): List<AudioSource> {
            val picked = ids.mapNotNull { id -> values().firstOrNull { it.id == id } }.distinct()
            val missing = defaultPriority.filter { it !in picked }
            return picked + missing
        }
    }
}

data class AudioCandidate(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val source: String,
    val bitrateKbps: Int,
    val mimeType: String,
    val audioSource: AudioSource = AudioSource.INNERTUBEX,
)

/**
 * Resolves an ordered list of verified, same-track audio stream candidates prioritized
 * by audio quality (320kbps M4A -> highest bitrate Opus/M4A -> fallback streams).
 * Never substitutes an unrelated/alternative song.
 */
object AudioSourceResolver {

    private const val INNERTUBE_PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val IOS_UA = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    private const val SAAVN_SEARCH_URL = "https://jiosaavn-api-privatecvc2.vercel.app/search/songs?query="
    private const val SAAVN_FALLBACK_URL = "https://saavn.sumit.co/api/search/songs?query="
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    suspend fun resolveCandidates(
        song: SongItem,
        quality: AudioQuality,
        innerTubeExtractor: InnerTubeExtractor,
        client: OkHttpClient,
        sourcePriority: List<AudioSource> = AudioSource.defaultPriority,
        prewarmIfNeeded: Boolean = true,
        includeMonochrome: Boolean = true,
    ): List<AudioCandidate> = withContext(Dispatchers.IO) {
        coroutineScope {
            val monochromeDef = async {
                if (!includeMonochrome || quality == AudioQuality.LOW || !MonochromeSessionManager.hasActiveSession()) {
                    emptyList()
                } else {
                    listOfNotNull(MonochromeSessionManager.searchAndOpenFlac(song, client))
                }
            }
            val saavnDef = async {
                if (quality == AudioQuality.LOW) emptyList() else fetchJioSaavnMatch(song, quality, client)
            }
            val iosDef = async {
                fetchDirectIosAudio(song.id, quality, client)
            }
            val innerTubeDef = async {
                fetchInnerTubeX(song, quality, innerTubeExtractor, prewarmIfNeeded)
            }
            val fallbackDef = async {
                val trailer = runCatching { YouTubeTrailerExtractor.extract(song.id) }.getOrNull()
                val tUrl = trailer?.audioUrl?.takeIf { it.isNotBlank() }
                    ?: trailer?.streamUrl?.takeIf { it.isNotBlank() }
                if (tUrl != null) {
                    val ua = trailer?.audioUserAgent ?: trailer?.userAgent.orEmpty()
                    val hdrs = if (ua.isNotBlank()) mapOf("User-Agent" to ua) else emptyMap()
                    listOf(
                        AudioCandidate(
                            url = tUrl,
                            headers = hdrs,
                            source = "YouTubeFallback",
                            bitrateKbps = 128,
                            mimeType = if (trailer?.isHls == true) "application/x-mpegURL" else "audio/mp4",
                            audioSource = AudioSource.YOUTUBE_FALLBACK,
                        )
                    )
                } else emptyList()
            }

            val combined = mutableListOf<AudioCandidate>()
            combined += monochromeDef.await()
            combined += saavnDef.await()
            combined += innerTubeDef.await()
            combined += iosDef.await()
            combined += fallbackDef.await()

            val deduped = combined
                .filter { it.url.isNotBlank() }
                .distinctBy { it.url }

            val priorityOrder = AudioSource.fromIds(sourcePriority.map { it.id })
            fun reliabilityTier(c: AudioCandidate): Int = when {
                c.audioSource == AudioSource.MONOCHROME ||
                    c.audioSource == AudioSource.JIOSAAVN ||
                    c.audioSource == AudioSource.INNERTUBEX -> 0
                c.mimeType.contains("mpegURL", ignoreCase = true) -> 0
                else -> 1 // Raw YouTube iOS / Fallback adaptive URLs without PO-Token fail mid-stream
            }
            fun priorityRank(c: AudioCandidate): Int =
                priorityOrder.indexOf(c.audioSource).let { idx -> if (idx < 0) Int.MAX_VALUE else idx }

            val comparator = when (quality) {
                AudioQuality.LOW -> compareBy<AudioCandidate> { reliabilityTier(it) }
                    .thenBy { priorityRank(it) }
                    .thenBy { it.bitrateKbps }
                AudioQuality.MP4 -> compareBy<AudioCandidate> { reliabilityTier(it) }
                    .thenBy { priorityRank(it) }
                    .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
                    .thenByDescending { it.bitrateKbps }
                else -> compareBy<AudioCandidate> { reliabilityTier(it) }
                    .thenBy { priorityRank(it) }
                    .thenByDescending { it.bitrateKbps }
            }
            deduped.sortedWith(comparator)
        }
    }

    private suspend fun fetchInnerTubeX(
        song: SongItem,
        quality: AudioQuality,
        extractor: InnerTubeExtractor,
        prewarmIfNeeded: Boolean,
    ): List<AudioCandidate> {
        val out = mutableListOf<AudioCandidate>()
        val first = runCatching {
            val hints = ContentHints(isExplicit = song.explicit, wantVideo = false)
                .withStreamCapabilities(
                    allowHls = true,
                    allowSabr = false,
                    allowBoundedRange = true,
                    allowProgressive = true,
                )
            extractor.extract(videoId = song.id, hints = hints, audioQuality = quality)
        }.getOrNull()

        if (first != null && first.audioUrl.isNotBlank()) {
            out += AudioCandidate(
                url = first.audioUrl,
                headers = first.headers,
                source = "InnerTubeX(${first.clientName})",
                bitrateKbps = 160,
                mimeType = "audio/webm",
                audioSource = AudioSource.INNERTUBEX,
            )
            return out
        }

        if (prewarmIfNeeded) {
            runCatching { extractor.prewarm() }
            val retry = runCatching {
                val hints = ContentHints(isExplicit = song.explicit, wantVideo = false)
                    .withStreamCapabilities(
                        allowHls = true,
                        allowSabr = true,
                        allowBoundedRange = true,
                        allowProgressive = true,
                    )
                extractor.extract(videoId = song.id, hints = hints, audioQuality = quality)
            }.getOrNull()

            if (retry != null && retry.audioUrl.isNotBlank()) {
                out += AudioCandidate(
                    url = retry.audioUrl,
                    headers = retry.headers,
                    source = "InnerTubeX(${retry.clientName})",
                    bitrateKbps = 144,
                    mimeType = "audio/webm",
                    audioSource = AudioSource.INNERTUBEX,
                )
            }
        }
        return out
    }

    private fun fetchDirectIosAudio(
        videoId: String,
        quality: AudioQuality,
        client: OkHttpClient,
    ): List<AudioCandidate> {
        return runCatching {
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
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", clientJson))
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }
            val req = Request.Builder()
                .url(INNERTUBE_PLAYER_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .header("Content-Type", "application/json")
                .header("User-Agent", IOS_UA)
                .header("X-YouTube-Client-Name", "5")
                .header("X-YouTube-Client-Version", "20.10.4")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body.string()
                if (body.isBlank()) return@runCatching emptyList()
                val root = JSONObject(body)
                val status = root.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                if (!status.equals("OK", ignoreCase = true)) return@runCatching emptyList()

                val sd = root.optJSONObject("streamingData") ?: return@runCatching emptyList()
                val adaptive = sd.optJSONArray("adaptiveFormats")
                val list = mutableListOf<AudioCandidate>()
                if (adaptive != null) {
                    for (i in 0 until adaptive.length()) {
                        val fmt = adaptive.optJSONObject(i) ?: continue
                        val mime = fmt.optString("mimeType")
                        if (!mime.startsWith("audio/", ignoreCase = true)) continue
                        val url = fmt.optString("url")
                        if (!url.startsWith("http")) continue
                        val bitrateKbps = (fmt.optInt("bitrate", 128_000) / 1000).coerceAtLeast(32)
                        list += AudioCandidate(
                            url = url,
                            headers = mapOf("User-Agent" to IOS_UA),
                            source = "YouTube-IOS",
                            bitrateKbps = bitrateKbps,
                            mimeType = mime.substringBefore(";"),
                            audioSource = AudioSource.YOUTUBE_IOS,
                        )
                    }
                }
                val hls = sd.optString("hlsManifestUrl")
                if (hls.startsWith("http")) {
                    list += AudioCandidate(
                        url = hls,
                        headers = mapOf("User-Agent" to IOS_UA),
                        source = "YouTube-IOS-HLS",
                        bitrateKbps = 128,
                        mimeType = "application/x-mpegURL",
                        audioSource = AudioSource.YOUTUBE_IOS,
                    )
                }
                if (quality == AudioQuality.LOW) list.sortedBy { it.bitrateKbps }
                else list.sortedByDescending { it.bitrateKbps }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchJioSaavnMatch(
        song: SongItem,
        quality: AudioQuality,
        client: OkHttpClient,
    ): List<AudioCandidate> {
        return runCatching {
            val primaryArtist = song.artists.firstOrNull()?.name
                ?.replace(" - Topic", "", ignoreCase = true)
                ?.trim()
                .orEmpty()
            val cleanTitle = normalizeTitle(song.title)
            if (cleanTitle.isBlank()) return@runCatching emptyList()

            val query = listOf(cleanTitle, primaryArtist).filter { it.isNotBlank() }.joinToString(" ")
            val encoded = URLEncoder.encode(query, "UTF-8")

            for (baseUrl in listOf(SAAVN_SEARCH_URL, SAAVN_FALLBACK_URL)) {
                val parsed = querySaavnEndpoint("$baseUrl$encoded", cleanTitle, primaryArtist, song.durationSeconds, quality, client)
                if (parsed.isNotEmpty()) return@runCatching parsed
            }
            emptyList()
        }.getOrDefault(emptyList())
    }

    private fun querySaavnEndpoint(
        url: String,
        cleanTitle: String,
        primaryArtist: String,
        expectedDur: Int?,
        quality: AudioQuality,
        client: OkHttpClient,
    ): List<AudioCandidate> {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body.string()
                if (body.isBlank()) return@runCatching emptyList()
                val root = JSONObject(body)
                val ok = root.optString("status").equals("SUCCESS", ignoreCase = true) ||
                    root.optBoolean("success", false)
                if (!ok) {
                    return@runCatching emptyList()
                }
                val results = root.optJSONObject("data")?.optJSONArray("results")
                    ?: return@runCatching emptyList()

                var bestItem: JSONObject? = null
                var bestDurDiff = Int.MAX_VALUE
                for (i in 0 until minOf(results.length(), 6)) {
                    val item = results.optJSONObject(i) ?: continue
                    val itemTitle = decodeHtml(item.optString("name"))
                    if (!titlesMatch(cleanTitle, normalizeTitle(itemTitle))) continue

                    // Allow up to +-45s difference (YouTube Music videos often include intros/outros)
                    val actualDur = item.optInt("duration", -1)
                    val durDiff = if (expectedDur != null && expectedDur > 0 && actualDur > 0) {
                        abs(expectedDur - actualDur)
                    } else 0
                    if (expectedDur != null && expectedDur > 0 && actualDur > 0 && durDiff > 45) {
                        continue
                    }

                    // Verify artist overlap if artist is known
                    if (primaryArtist.isNotBlank()) {
                        val artistText = buildString {
                            val artistsObj = item.optJSONObject("artists")
                            val primaryArr = artistsObj?.optJSONArray("primary")
                            if (primaryArr != null) {
                                for (j in 0 until primaryArr.length()) {
                                    append(primaryArr.optJSONObject(j)?.optString("name").orEmpty()).append(' ')
                                }
                            }
                            append(item.optString("primaryArtists"))
                        }.lowercase()
                        val expectedFirst = primaryArtist.lowercase().trim()
                        if (artistText.isNotBlank() && !artistsMatch(primaryArtist, artistText)) {
                            continue
                        }
                    }

                    if (durDiff < bestDurDiff) {
                        bestDurDiff = durDiff
                        bestItem = item
                    }
                }

                val candidates = mutableListOf<AudioCandidate>()
                val urls = bestItem?.optJSONArray("downloadUrl") ?: return@runCatching emptyList()
                for (uIdx in urls.length() - 1 downTo 0) {
                    val uObj = urls.optJSONObject(uIdx) ?: continue
                    val dlUrl = uObj.optString("url").ifBlank { uObj.optString("link") }
                    if (!dlUrl.startsWith("http")) continue
                    val qStr = uObj.optString("quality")
                    val kbps = qStr.replace("kbps", "", ignoreCase = true).trim().toIntOrNull() ?: 160
                    if (quality == AudioQuality.LOW && kbps > 128) continue
                    candidates += AudioCandidate(
                        url = dlUrl,
                        headers = emptyMap(),
                        source = "JioSaavn-${kbps}k",
                        bitrateKbps = kbps,
                        mimeType = "audio/mp4",
                        audioSource = AudioSource.JIOSAAVN,
                    )
                }
                candidates
            }
        }.getOrDefault(emptyList())
    }

    private fun normalizeTitle(raw: String): String =
        decodeHtml(raw)
            .lowercase()
            .replace(Regex("\\s*[\\[(].*?[\\])]"), "")
            .replace(Regex("[^a-z0-9.\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun artistsMatch(expected: String, actual: String): Boolean {
        val expNorm = normalizeTitle(expected)
        val actNorm = normalizeTitle(actual)
        if (expNorm.isBlank() || actNorm.isBlank()) return true
        if (actNorm.contains(expNorm) || expNorm.contains(actNorm)) return true
        val stopWords = setOf("the", "and", "feat", "ft", "with")
        val expTokens = expNorm.split(" ").filter { it.length >= 2 && it !in stopWords }
        if (expTokens.isEmpty()) return true
        val actTokens = actNorm.split(" ").filter { it.length >= 2 && it !in stopWords }.toSet()
        val matched = expTokens.count { t -> t in actTokens || actNorm.contains(t) }
        return matched * 2 >= expTokens.size
    }

    private fun titlesMatch(a: String, b: String): Boolean {
        if (a.isBlank() || b.isBlank()) return false
        return a == b || a.contains(b) || b.contains(a)
    }

    private fun decodeHtml(s: String): String =
        s.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
}
