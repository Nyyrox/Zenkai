package com.nyyrox.aniverse.data.movie

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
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

            coroutineScope {
                val srcApiDef = async { httpGet("$BASE_URL/api/v1/sources/$encKey") }
                val keyDef = async { httpGet("$BASE_URL/get-stream-key/$encKey", referer = "$BASE_URL/player/$encCat/$encKey") }
                val playerHtmlDef = async { httpGet("$BASE_URL/player/$encCat/$encKey") }

                val out = mutableListOf<MovieBoxResolver.MovieBoxLiveSource>()
                val srcRaw = srcApiDef.await()
                val srcArr = srcRaw?.let { runCatching { JSONObject(it).optJSONArray("sources") }.getOrNull() }
                val gskRaw = keyDef.await()
                val gskJson = gskRaw?.let { runCatching { JSONObject(it) }.getOrNull() }

                if (gskJson?.optBoolean("is_external") == true) {
                    val ext = gskJson.optString("external_url").trim()
                    if (ext.startsWith("http")) {
                        out.add(
                            MovieBoxResolver.MovieBoxLiveSource(
                                title = "Direct HD",
                                url = ext,
                                resolution = "Auto",
                                format = "HLS"
                            )
                        )
                    }
                } else if (srcArr != null && srcArr.length() > 0) {
                    val serverName = gskJson?.optString("server_name").orEmpty().ifBlank { "origin" }
                    val prefix = when (serverName) {
                        "externalcdn" -> "/live-externalcdn"
                        "origin" -> "/live"
                        else -> "/live-cdn"
                    }

                    data class ActiveSrc(val quality: String, val embedUrl: String, val variantKey: String)
                    val activeList = mutableListOf<ActiveSrc>()
                    for (i in 0 until srcArr.length()) {
                        val item = srcArr.optJSONObject(i) ?: continue
                        if (item.has("live") && !item.optBoolean("live", true)) continue
                        val rawUrl = item.optString("url").trim()
                        if (!rawUrl.startsWith("http")) continue
                        val normalizedEmbed = rawUrl
                            .replace("strmfree.st", "strmfree.pk")
                            .replace("streamfree.top", "strmfree.pk")
                        val variantKey = normalizedEmbed.substringAfterLast("/").substringBefore("?").trim()
                        val qualityLabel = item.optString("quality").ifBlank { "HD" }
                        activeList.add(ActiveSrc(qualityLabel, normalizedEmbed, variantKey))
                    }

                    if (activeList.isNotEmpty()) {
                        val firstEmbedHtml = httpGet(activeList.first().embedUrl)
                        val oxMatch = firstEmbedHtml?.let { Regex("""const\s+_0x\s*=\s*(\{.*?\});""").find(it) }
                        val oxJson = oxMatch?.groupValues?.getOrNull(1)?.let { runCatching { JSONObject(it) }.getOrNull() }

                        for ((idx, src) in activeList.withIndex()) {
                            var tokenObj = oxJson?.optJSONObject(src.variantKey)
                            if (tokenObj == null && idx > 0) {
                                val altHtml = httpGet(src.embedUrl)
                                val altOx = altHtml?.let { Regex("""const\s+_0x\s*=\s*(\{.*?\});""").find(it) }
                                    ?.groupValues?.getOrNull(1)?.let { runCatching { JSONObject(it) }.getOrNull() }
                                tokenObj = altOx?.optJSONObject(src.variantKey)
                            }
                            if (tokenObj == null) continue

                            val t = tokenObj.optString("_t")
                            val ta = tokenObj.optString("_ta")
                            val e = tokenObj.optString("_e")
                            val s = tokenObj.optString("_s")
                            val sa = tokenObj.optString("_sa")
                            if (t.isBlank() || e.isBlank()) continue

                            val encVariant = URLEncoder.encode(src.variantKey, "UTF-8").replace("+", "%20")
                            val m3uUrl = "$BASE_URL$prefix/$encVariant/index.m3u8?_t=$t&_ta=$ta&_e=$e&_s=$s&_sa=$sa"
                            val playlistBody = httpGet(m3uUrl, referer = src.embedUrl)
                            if (playlistBody.isNullOrBlank() || !playlistBody.contains("#EXTM3U")) {
                                Log.w(TAG, "Skipping non-live variant ${src.variantKey}")
                                continue
                            }

                            val resMatch = Regex("""(\d{3,4})p""").find(src.variantKey)
                            val resNum = resMatch?.groupValues?.getOrNull(1).orEmpty()
                            val label = if (activeList.size > 1) "Direct ${src.quality} · ${idx + 1}" else "Direct ${src.quality}"
                            out.add(
                                MovieBoxResolver.MovieBoxLiveSource(
                                    title = label,
                                    url = m3uUrl,
                                    resolution = resNum.ifBlank { src.quality },
                                    format = "HLS"
                                )
                            )
                        }
                    }
                }

                // Also append BACKUP_SOURCES from /player/<cat>/<key> (Willow HD/SD, Willow 2, etc.)
                val playerHtml = playerHtmlDef.await()
                val backupMatch = playerHtml?.let { Regex("""const\s+BACKUP_SOURCES\s*=\s*(\[.*?\]);""").find(it) }
                val backupArr = backupMatch?.groupValues?.getOrNull(1)?.let { runCatching { JSONArray(it) }.getOrNull() }
                if (backupArr != null) {
                    val nowMs = System.currentTimeMillis()
                    val allowBackups = match.matchTimestampSec <= 0L || nowMs >= (match.matchTimestampSec * 1000L - 120_000L)
                    if (allowBackups) {
                        for (i in 0 until backupArr.length()) {
                            val b = backupArr.optJSONObject(i) ?: continue
                            val bName = b.optString("name").trim()
                            val bQual = b.optString("quality").trim()
                            val bUrl = b.optString("url").trim()
                            if (bName.isBlank() || !bUrl.startsWith("http")) continue
                            val label = if (bQual.isNotBlank()) "$bName $bQual" else bName
                            out.add(
                                MovieBoxResolver.MovieBoxLiveSource(
                                    title = label,
                                    url = bUrl,
                                    resolution = bQual.ifBlank { "HD" },
                                    format = "EMBED"
                                )
                            )
                        }
                    }
                }
                out
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun resolveBackupEmbedToM3u8(context: Context, embedUrl: String): String? {
        val deferred = CompletableDeferred<String?>()
        val mainHandler = Handler(Looper.getMainLooper())
        var webView: WebView? = null
        mainHandler.post {
            runCatching {
                val wv = WebView(context.applicationContext)
                webView = wv
                wv.settings.javaScriptEnabled = true
                wv.settings.domStorageEnabled = true
                wv.settings.mediaPlaybackRequiresUserGesture = false
                wv.settings.userAgentString = MOBILE_UA
                wv.settings.setSupportMultipleWindows(false)
                wv.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                        val u = request?.url?.toString().orEmpty()
                        if (u.contains(".m3u8", ignoreCase = true) && !deferred.isCompleted) {
                            deferred.complete(u)
                        }
                        val low = u.lowercase()
                        if (low.contains("aclib") || low.contains("pop") || low.contains("wpnxis") || low.contains("ueuee")) {
                            return WebResourceResponse("text/plain", "utf-8", "".byteInputStream())
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                wv.loadUrl(embedUrl, mapOf("Referer" to "$BASE_URL/"))
            }.onFailure {
                if (!deferred.isCompleted) deferred.complete(null)
            }
        }
        val resolved = withTimeoutOrNull(10_000L) { deferred.await() }
        mainHandler.post {
            runCatching {
                webView?.stopLoading()
                webView?.destroy()
            }
        }
        return resolved
    }
}
