package com.nyyrox.aniverse.data.extractor

import android.util.Log
import com.nyyrox.aniverse.data.SkipInterval
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.player.StreamProxyServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ServerAvailability(
    val sub: Boolean,
    val dub: Boolean,
    val multi: Boolean = false
)

object ZenkaiBackendResolver {
    private const val TAG = "ZenkaiBackendResolver"
    private val BASE_URLS = listOf("https://zenkai.cfd", "https://zenkaii.pages.dev")
    private const val BASE_URL = "https://zenkai.cfd"
    private const val BARRIER_TOKEN = "zenkai-barrier-apk-2026-v1"
    private const val CLIENT_SIGNATURE = "Zenkai-Android-v1"
    private const val USER_AGENT = "Zenkai/1.0.0 (Android)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val serversCache = ConcurrentHashMap<String, Map<String, ServerAvailability>>()
    private val streamCache = ConcurrentHashMap<String, DirectStreamResult>()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /**
     * Checks available streaming servers for this episode directly from the backend
     * so only valid and working servers are presented to the user.
     */
    suspend fun getAvailableServers(
        anilistId: Int,
        episode: Int,
        animeTitle: String
    ): Map<String, ServerAvailability> = withContext(Dispatchers.IO) {
        val cacheKey = "$anilistId:$episode"
        serversCache[cacheKey]?.let { return@withContext it }

        val titleParam = if (animeTitle.isNotBlank()) "&title=${enc(animeTitle)}" else ""
        val url = "$BASE_URL/api/servers-available?id=$anilistId&ep=$episode$titleParam"

        try {
            val req = Request.Builder()
                .url(url)
                .header("X-Zenkai-Barrier", BARRIER_TOKEN)
                .header("X-Zenkai-Client", CLIENT_SIGNATURE)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyMap()
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (!json.optBoolean("success", false)) return@withContext emptyMap()

                val serversObj = json.optJSONObject("servers") ?: return@withContext emptyMap()
                val map = mutableMapOf<String, ServerAvailability>()
                val keys = serversObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val sObj = serversObj.optJSONObject(k) ?: continue
                    map[k.lowercase()] = ServerAvailability(
                        sub = sObj.optBoolean("sub", false),
                        dub = sObj.optBoolean("dub", false),
                        multi = sObj.optBoolean("multi", false)
                    )
                }

                if (map.isNotEmpty()) {
                    serversCache[cacheKey] = map
                }
                map
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query servers-available: ${e.message}")
            emptyMap()
        }
    }

    /**
     * Fetches the stream URL, headers, and metadata from the backend API in milliseconds.
     * Proxies the raw HLS stream locally inside the APK using StreamProxyServer,
     * without routing video bandwidth through the web server.
     */
    suspend fun fetchStream(
        anilistId: Int,
        episode: Int,
        server: String,
        isDub: Boolean,
        animeTitle: String
    ): DirectStreamResult? = withContext(Dispatchers.IO) {
        val audio = if (isDub) "dub" else "sub"
        val serverNorm = when {
            server.contains("flixcloud", ignoreCase = true) && server.contains("2") -> "flixcloud-2"
            server.contains("flixcloud", ignoreCase = true) || server.startsWith("hd-1", ignoreCase = true) -> "flixcloud"
            server.contains("vidstream", ignoreCase = true) || server.startsWith("hd-3", ignoreCase = true) -> "vidstream"
            server.contains("megaplay", ignoreCase = true) || server.startsWith("hd-2", ignoreCase = true) -> "megaplay"
            server.contains("acdn", ignoreCase = true) || server.contains("salt", ignoreCase = true) -> "acdn"
            else -> server.lowercase().replace("-direct-sub", "").replace("-direct-dub", "")
        }

        val cacheKey = "$anilistId:$episode:$serverNorm:$audio"
        streamCache[cacheKey]?.let { return@withContext it }

        val titleParam = if (animeTitle.isNotBlank()) "&title=${enc(animeTitle)}" else ""

        for (baseOrigin in BASE_URLS) {
            val url = "$baseOrigin/api/stream?id=$anilistId&ep=$episode&server=$serverNorm&audio=$audio$titleParam"
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("X-Zenkai-Barrier", BARRIER_TOKEN)
                    .header("X-Zenkai-Client", CLIENT_SIGNATURE)
                    .header("User-Agent", USER_AGENT)
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val bodyStr = resp.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    if (!json.optBoolean("success", false)) return@use

                    val edgeStreamUrlRaw = json.optString("streamUrl").trim()
                    val edgeStreamUrl = when {
                        edgeStreamUrlRaw.startsWith("/api/") -> "$baseOrigin$edgeStreamUrlRaw"
                        else -> edgeStreamUrlRaw
                    }
                    val rawStreamUrl = json.optString("rawStreamUrl").ifBlank { edgeStreamUrl }
                    if (rawStreamUrl.isBlank() && edgeStreamUrl.isBlank()) return@use

                    val referer = json.optString("referer").ifBlank {
                        when (serverNorm) {
                            "megaplay" -> "https://megaplay.buzz/"
                            "vidstream" -> "https://vidstream.buzz/"
                            "flixcloud", "flixcloud-2" -> "https://flixcloud.cc/"
                            "acdn" -> "https://animesalt.cx/"
                            else -> "https://megaplay.buzz/"
                        }
                    }

                    val isFlix = serverNorm == "flixcloud" || serverNorm == "flixcloud-2"
                    val flixLocalPair = if (isFlix && rawStreamUrl.contains("parse-flixcloud", ignoreCase = true)) {
                        runCatching {
                            val parsed = android.net.Uri.parse(rawStreamUrl)
                            val inner = parsed.getQueryParameter("url").orEmpty()
                            val wp = parsed.getQueryParameter("w_payload").orEmpty()
                            val pkB64 = if (wp.isNotBlank()) ReAnimeResolver.extractPkFromWasmB64(wp) else ""
                            if (inner.startsWith("http", ignoreCase = true) && pkB64.isNotBlank()) inner to pkB64 else null
                        }.getOrNull()
                    } else null

                    val useEdgeDirect = flixLocalPair == null && (
                        edgeStreamUrl.contains("webpage-launchpad.lovable.app/api/public/proxy", ignoreCase = true) ||
                        edgeStreamUrl.contains("/api/flixcloud/m3u8", ignoreCase = true)
                    )
                    val extraHeaders = if (flixLocalPair != null) {
                        mapOf(
                            "Referer" to "https://flixcloud.cc/",
                            "Origin" to "https://flixcloud.cc",
                            "X-Flix-Pk" to flixLocalPair.second,
                            "X-Is-Hls" to "1"
                        )
                    } else if (useEdgeDirect) {
                        mapOf("Referer" to "https://zenkai.cfd/", "Origin" to "https://zenkai.cfd")
                    } else {
                        buildMap {
                            put("Referer", referer)
                            val originBase = referer.trimEnd('/')
                            if (originBase.startsWith("http")) put("Origin", originBase)
                        }
                    }
                    val finalStreamUrl = when {
                        flixLocalPair != null -> StreamProxyServer.buildProxyUrl(
                            targetUrl = flixLocalPair.first,
                            headers = extraHeaders
                        )
                        useEdgeDirect -> edgeStreamUrl
                        else -> StreamProxyServer.buildProxyUrl(
                            targetUrl = rawStreamUrl,
                            headers = extraHeaders
                        )
                    }

                // Subtitles
                val subsList = mutableListOf<SubtitleTrack>()
                val subsArray = json.optJSONArray("subtitles")
                if (subsArray != null) {
                    for (i in 0 until subsArray.length()) {
                        val subObj = subsArray.optJSONObject(i) ?: continue
                        val file = subObj.optString("file")
                        val label = subObj.optString("label", "English")
                        val isDefault = subObj.optBoolean("default", false)
                        if (file.isNotBlank()) {
                            val urlHash = file.hashCode().toUInt().toString(16)
                            subsList.add(
                                SubtitleTrack(
                                    id = "zenkai_${anilistId}_${episode}_${urlHash}_${subsList.size}",
                                    label = label,
                                    language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(label),
                                    url = file,
                                    isDefault = isDefault
                                )
                            )
                        }
                    }
                }

                // Skip intervals (start/end in seconds from API -> converted to ms for SkipInterval)
                val introObj = json.optJSONObject("intro")
                val outroObj = json.optJSONObject("outro")
                val introSkip = if (introObj != null && introObj.has("start") && introObj.has("end")) {
                    SkipInterval(
                        startTimeMs = introObj.optLong("start") * 1000L,
                        endTimeMs = introObj.optLong("end") * 1000L,
                        skipType = "Intro"
                    )
                } else null
                val outroSkip = if (outroObj != null && outroObj.has("start") && outroObj.has("end")) {
                    SkipInterval(
                        startTimeMs = outroObj.optLong("start") * 1000L,
                        endTimeMs = outroObj.optLong("end") * 1000L,
                        skipType = "Outro"
                    )
                } else null

                val displayName = when (serverNorm) {
                    "flixcloud" -> "FlixCloud 1"
                    "flixcloud-2" -> "FlixCloud 2"
                    "vidstream" -> "Vidstream"
                    "megaplay" -> "MegaPlay"
                    "acdn" -> "ACDN"
                    else -> json.optString("server", "HD Stream")
                }

                val result = DirectStreamResult(
                    serverId = "$serverNorm-direct-$audio",
                    serverName = displayName,
                    streamUrl = finalStreamUrl,
                    isHls = true,
                    audio = audio,
                    headers = extraHeaders,
                    subtitles = subsList,
                    introSkip = introSkip,
                    outroSkip = outroSkip,
                    isDirect = true
                )

                streamCache[cacheKey] = result
                Log.i(TAG, "⚡ Stream resolved instantly via edge ($baseOrigin) for $displayName ep $episode")
                return@withContext result
                }
            } catch (e: Exception) {
                Log.w(TAG, "Backend stream fetch failed ($baseOrigin): ${e.message}")
            }
        }
        null
    }
}
