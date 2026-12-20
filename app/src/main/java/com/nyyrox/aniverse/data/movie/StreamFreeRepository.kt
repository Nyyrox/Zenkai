package com.nyyrox.aniverse.data.movie

import android.util.Log
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object StreamFreeRepository {

    private const val TAG = "StreamFreeRepo"
    const val BASE_URL = "https://strmfree.pk"
    private const val LIVE_WINDOW_SEC = 540L // 9 minutes before kickoff

    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    val STREAM_HEADERS: Map<String, String> = mapOf(
        "User-Agent" to MOBILE_UA,
        "Referer" to "$BASE_URL/",
        "Origin" to BASE_URL
    )

    private val hlsRewriteInterceptor = Interceptor { chain ->
        val orig = chain.request()
        val req = orig.newBuilder()
            .header("User-Agent", MOBILE_UA)
            .header("Referer", "$BASE_URL/")
            .header("Origin", BASE_URL)
            .build()
        val resp = chain.proceed(req)
        val urlStr = req.url.toString()
        val ct = resp.header("Content-Type").orEmpty().lowercase()
        if (resp.isSuccessful && (urlStr.contains(".m3u8", ignoreCase = true) || ct.contains("mpegurl"))) {
            val raw = resp.body.string()
            val rewritten = rewritePlaylistSegments(raw)
            val mediaType = resp.body.contentType() ?: "application/vnd.apple.mpegurl".toMediaTypeOrNull()
            resp.newBuilder()
                .body(rewritten.toResponseBody(mediaType))
                .removeHeader("Content-Length")
                .build()
        } else {
            resp
        }
    }

    val playerOkHttpClient: OkHttpClient by lazy {
        ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .addInterceptor(hlsRewriteInterceptor)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val apiClient: OkHttpClient by lazy {
        ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    data class StreamFreeMatch(
        val id: String,
        val name: String,
        val streamKey: String,
        val category: String,
        val league: String,
        val matchTimestampSec: Long,
        val viewers: Int,
        val thumbnailUrl: String,
        val team1Name: String = "",
        val team1Logo: String = "",
        val team2Name: String = "",
        val team2Logo: String = ""
    ) {
        val isLive: Boolean
            get() {
                val nowSec = System.currentTimeMillis() / 1000L
                return matchTimestampSec <= 0L || (matchTimestampSec - nowSec) <= LIVE_WINDOW_SEC
            }

        val statusLabel: String
            get() {
                if (isLive) return "LIVE"
                val diff = (matchTimestampSec - (System.currentTimeMillis() / 1000L)).coerceAtLeast(0L)
                val h = diff / 3600L
                val m = (diff % 3600L) / 60L
                return if (h > 0) "${h}h ${m}m" else "${m}m"
            }

        val formattedStartTime: String
            get() {
                if (matchTimestampSec <= 0L) return "Live Channel"
                return runCatching {
                    SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(matchTimestampSec * 1000L))
                }.getOrDefault("Live")
            }

        val categoryDisplay: String
            get() = categoryLabel(category)
    }

    fun categoryLabel(cat: String): String = when (cat.lowercase()) {
        "soccer" -> "Soccer"
        "cricket" -> "Cricket"
        "basketball" -> "Basketball"
        "football" -> "Football (NFL)"
        "hockey" -> "Hockey"
        "racing" -> "F1 & Racing"
        "tennis" -> "Tennis"
        "combat" -> "Combat & UFC"
        "baseball" -> "Baseball"
        else -> cat.replaceFirstChar { it.uppercase() }
    }

    private fun rewritePlaylistSegments(playlist: String): String {
        val lines = playlist.lines()
        val out = StringBuilder(playlist.length)
        for (i in lines.indices) {
            var line = lines[i]
            val trimmed = line.trim()
            if (trimmed.startsWith("http") && trimmed.contains("#sf=")) {
                val encodedFallback = trimmed.substringAfter("#sf=").trim()
                val decoded = runCatching { URLDecoder.decode(encodedFallback, "UTF-8") }.getOrDefault(encodedFallback)
                if (decoded.startsWith("http")) {
                    line = decoded
                }
            }
            out.append(line)
            if (i < lines.lastIndex) out.append('\n')
        }
        return out.toString()
    }

    private fun httpGet(url: String, referer: String = "$BASE_URL/"): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", MOBILE_UA)
                .header("Referer", referer)
                .header("Origin", BASE_URL)
                .build()
            apiClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            }
        }.getOrNull()
    }

    suspend fun fetchCatalog(): Map<String, List<StreamFreeMatch>> = withContext(Dispatchers.IO) {
        val raw = httpGet("$BASE_URL/streams") ?: return@withContext emptyMap()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext emptyMap()
        val streamsObj = root.optJSONObject("streams") ?: return@withContext emptyMap()

        val preferredOrder = listOf(
            "cricket", "soccer", "basketball", "football", "hockey", "racing", "tennis", "combat", "baseball"
        )
        val allKeys = streamsObj.keys().asSequence().toList()
        val orderedKeys = (preferredOrder.filter { it in allKeys } + allKeys.filter { it !in preferredOrder })

        val result = linkedMapOf<String, List<StreamFreeMatch>>()
        for (cat in orderedKeys) {
            val arr = streamsObj.optJSONArray(cat) ?: continue
            val list = mutableListOf<StreamFreeMatch>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("stream_key").trim()
                val name = o.optString("name").trim()
                if (key.isBlank() || name.isBlank()) continue
                val thumbRaw = o.optString("thumbnail_url").trim()
                val thumb = when {
                    thumbRaw.startsWith("http") -> thumbRaw
                    thumbRaw.startsWith("/") -> "$BASE_URL$thumbRaw"
                    else -> ""
                }
                val t1 = o.optJSONObject("team1")
                val t2 = o.optJSONObject("team2")
                list.add(
                    StreamFreeMatch(
                        id = o.optString("id").ifBlank { key },
                        name = name,
                        streamKey = key,
                        category = o.optString("category").ifBlank { cat }.lowercase(),
                        league = o.optString("league").ifBlank { categoryLabel(cat) },
                        matchTimestampSec = o.optLong("match_timestamp", 0L),
                        viewers = o.optInt("viewers", 0),
                        thumbnailUrl = thumb,
                        team1Name = t1?.optString("name").orEmpty(),
                        team1Logo = t1?.optString("logo").orEmpty(),
                        team2Name = t2?.optString("name").orEmpty(),
                        team2Logo = t2?.optString("logo").orEmpty()
                    )
                )
            }
            if (list.isNotEmpty()) {
                result[cat] = list.sortedWith(
                    compareByDescending<StreamFreeMatch> { it.isLive }
                        .thenByDescending { it.viewers }
                        .thenBy { it.matchTimestampSec }
                )
            }
        }
        result
    }

    suspend fun resolveSources(match: StreamFreeMatch): List<MovieBoxResolver.MovieBoxLiveSource> =
        withContext(Dispatchers.IO) {
            val encCat = URLEncoder.encode(match.category, "UTF-8").replace("+", "%20")
            val encKey = URLEncoder.encode(match.streamKey, "UTF-8").replace("+", "%20")
            val defaultVariant = "${match.streamKey}1080p"
            val encVar = URLEncoder.encode(defaultVariant, "UTF-8").replace("+", "%20")
            val embedUrl = "$BASE_URL/embed/$encCat/$encVar"

            coroutineScope {
                val htmlDef = async { httpGet(embedUrl) }
                val keyDef = async { httpGet("$BASE_URL/get-stream-key/$encKey", referer = embedUrl) }
                val srcApiDef = async { httpGet("$BASE_URL/api/v1/sources/$encKey") }

                var html = htmlDef.await()
                if (html.isNullOrBlank()) {
                    // Fallback: check /api/v1/sources/<key> for exact embed path
                    val srcRaw = srcApiDef.await()
                    val firstUrl = runCatching {
                        JSONObject(srcRaw.orEmpty()).optJSONArray("sources")?.optJSONObject(0)?.optString("url")
                    }.getOrNull().orEmpty()
                    if (firstUrl.startsWith("http")) {
                        val normalized = firstUrl
                            .replace("strmfree.st", "strmfree.pk")
                            .replace("streamfree.top", "strmfree.pk")
                        html = httpGet(normalized)
                    }
                } else {
                    srcApiDef.cancel()
                }

                val gskRaw = keyDef.await()
                val gskJson = gskRaw?.let { runCatching { JSONObject(it) }.getOrNull() }
                if (gskJson?.optBoolean("is_external") == true) {
                    val ext = gskJson.optString("external_url").trim()
                    if (ext.startsWith("http")) {
                        return@coroutineScope listOf(
                            MovieBoxResolver.MovieBoxLiveSource(
                                title = "External HD",
                                url = ext,
                                resolution = "Auto",
                                format = "HLS"
                            )
                        )
                    }
                }

                val serverName = gskJson?.optString("server_name").orEmpty().ifBlank { "origin" }
                val prefix = when (serverName) {
                    "externalcdn" -> "/live-externalcdn"
                    "origin" -> "/live"
                    else -> "/live-cdn"
                }

                val oxMatch = html?.let { Regex("""const\s+_0x\s*=\s*(\{.*?\});""").find(it) }
                val oxJson = oxMatch?.groupValues?.getOrNull(1)?.let { runCatching { JSONObject(it) }.getOrNull() }
                if (oxJson == null || oxJson.length() == 0) {
                    Log.w(TAG, "No _0x token map for ${match.streamKey}")
                    return@coroutineScope emptyList()
                }

                val out = mutableListOf<MovieBoxResolver.MovieBoxLiveSource>()
                val keys = oxJson.keys().asSequence().toList()
                for (variantKey in keys) {
                    val p = oxJson.optJSONObject(variantKey) ?: continue
                    val t = p.optString("_t")
                    val ta = p.optString("_ta")
                    val e = p.optString("_e")
                    val s = p.optString("_s")
                    val sa = p.optString("_sa")
                    if (t.isBlank() || e.isBlank()) continue

                    val encVariant = URLEncoder.encode(variantKey, "UTF-8").replace("+", "%20")
                    val m3uUrl = "$BASE_URL$prefix/$encVariant/index.m3u8?_t=$t&_ta=$ta&_e=$e&_s=$s&_sa=$sa"
                    val suffix = variantKey.removePrefix(match.streamKey)
                    val resMatch = Regex("""(\d{3,4})p(\d*)""").find(suffix)
                    val resNum = resMatch?.groupValues?.getOrNull(1).orEmpty()
                    val srvNum = resMatch?.groupValues?.getOrNull(2).orEmpty()
                    val label = buildString {
                        if (resNum.isNotBlank()) append("${resNum}p") else append(suffix.ifBlank { "Auto" })
                        if (srvNum.isNotBlank()) append(" · Server $srvNum")
                    }
                    out.add(
                        MovieBoxResolver.MovieBoxLiveSource(
                            title = label,
                            url = m3uUrl,
                            resolution = resNum.ifBlank { "Auto" },
                            format = "HLS"
                        )
                    )
                }

                // Order: prefer 1080p Server 1, then 720p, then 540p, then backup servers, then 2160p
                out.sortedWith(
                    compareBy<MovieBoxResolver.MovieBoxLiveSource> {
                        when {
                            it.title == "1080p" -> 0
                            it.title == "720p" -> 1
                            it.title == "540p" -> 2
                            it.title == "2160p" -> 3
                            else -> 4
                        }
                    }.thenByDescending { it.resolution.toIntOrNull() ?: 0 }
                        .thenBy { it.title }
                )
            }
        }
}
