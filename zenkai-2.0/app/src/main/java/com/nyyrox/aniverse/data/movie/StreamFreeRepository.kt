package com.nyyrox.aniverse.data.movie

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class LiveSportSource(
    val title: String,
    val url: String,
    val resolution: String,
    val format: String = "HLS",
)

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
    val team2Logo: String = "",
) {
    val isLive: Boolean
        get() {
            val nowSec = System.currentTimeMillis() / 1000L
            return matchTimestampSec <= 0L || (matchTimestampSec - nowSec) <= 540L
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
        get() = StreamFreeRepository.categoryLabel(category)
}

/**
 * Ported from legacy Zenkai: fetches live matches & channels from strmfree.pk
 * grouped by sport category (Cricket, Soccer, Basketball, Football, Hockey, Racing, etc.).
 */
object StreamFreeRepository {
    const val BASE_URL = "https://strmfree.pk"
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    val STREAM_HEADERS: Map<String, String> = mapOf(
        "User-Agent" to MOBILE_UA,
        "Referer" to "$BASE_URL/",
        "Origin" to BASE_URL,
    )

    private val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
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

    private fun httpGet(url: String, referer: String = "$BASE_URL/"): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_UA)
            .header("Referer", referer)
            .header("Origin", BASE_URL)
            .build()
        apiClient.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull()

    suspend fun fetchCatalog(): Map<String, List<StreamFreeMatch>> = withContext(Dispatchers.IO) {
        val raw = httpGet("$BASE_URL/streams") ?: return@withContext emptyMap()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext emptyMap()
        val streamsObj = root.optJSONObject("streams") ?: return@withContext emptyMap()

        val preferredOrder = listOf(
            "cricket", "soccer", "basketball", "football", "hockey", "racing", "tennis", "combat", "baseball",
        )
        val allKeys = streamsObj.keys().asSequence().toList()
        val orderedKeys = preferredOrder.filter { it in allKeys } + allKeys.filter { it !in preferredOrder }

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
                        team2Logo = t2?.optString("logo").orEmpty(),
                    ),
                )
            }
            if (list.isNotEmpty()) {
                result[cat] = list.sortedWith(
                    compareByDescending<StreamFreeMatch> { it.isLive }
                        .thenByDescending { it.viewers }
                        .thenBy { it.matchTimestampSec },
                )
            }
        }
        result
    }

    suspend fun resolveSources(match: StreamFreeMatch): List<LiveSportSource> = withContext(Dispatchers.IO) {
        val encCat = URLEncoder.encode(match.category, "UTF-8").replace("+", "%20")
        val encKey = URLEncoder.encode(match.streamKey, "UTF-8").replace("+", "%20")

        coroutineScope {
            val srcApiDef = async { httpGet("$BASE_URL/api/v1/sources/$encKey") }
            val keyDef = async { httpGet("$BASE_URL/get-stream-key/$encKey", referer = "$BASE_URL/player/$encCat/$encKey") }
            val playerHtmlDef = async { httpGet("$BASE_URL/player/$encCat/$encKey") }

            val out = mutableListOf<LiveSportSource>()
            val srcArr = srcApiDef.await()?.let { runCatching { JSONObject(it).optJSONArray("sources") }.getOrNull() }
            val gskJson = keyDef.await()?.let { runCatching { JSONObject(it) }.getOrNull() }

            if (gskJson?.optBoolean("is_external") == true) {
                val ext = gskJson.optString("external_url").trim()
                if (ext.startsWith("http")) out.add(LiveSportSource("Direct HD", ext, "Auto", "HLS"))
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
                    activeList.add(ActiveSrc(item.optString("quality").ifBlank { "HD" }, normalizedEmbed, variantKey))
                }

                if (activeList.isNotEmpty()) {
                    val firstEmbedHtml = httpGet(activeList.first().embedUrl)
                    val oxJson = firstEmbedHtml
                        ?.let { Regex("""const\s+_0x\s*=\s*(\{.*?\});""").find(it)?.groupValues?.getOrNull(1) }
                        ?.let { runCatching { JSONObject(it) }.getOrNull() }

                    for ((idx, src) in activeList.withIndex()) {
                        var tokenObj = oxJson?.optJSONObject(src.variantKey)
                        if (tokenObj == null && idx > 0) {
                            val altHtml = httpGet(src.embedUrl)
                            val altOx = altHtml
                                ?.let { Regex("""const\s+_0x\s*=\s*(\{.*?\});""").find(it)?.groupValues?.getOrNull(1) }
                                ?.let { runCatching { JSONObject(it) }.getOrNull() }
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
                        val body = httpGet(m3uUrl, referer = src.embedUrl)
                        if (!body.isNullOrBlank() && body.contains("#EXTM3U")) {
                            val label = if (activeList.size > 1) "Direct ${src.quality} · ${idx + 1}" else "Direct ${src.quality}"
                            out.add(LiveSportSource(label, m3uUrl, src.quality, "HLS"))
                        }
                    }
                }
            }

            if (out.isEmpty()) {
                val playerHtml = playerHtmlDef.await()
                val backupArr = playerHtml
                    ?.let { Regex("""const\s+BACKUP_SOURCES\s*=\s*(\[.*?\]);""").find(it)?.groupValues?.getOrNull(1) }
                    ?.let { runCatching { JSONArray(it) }.getOrNull() }
                if (backupArr != null) {
                    for (i in 0 until backupArr.length()) {
                        val b = backupArr.optJSONObject(i) ?: continue
                        val bUrl = b.optString("url").trim()
                        if (!bUrl.startsWith("http")) continue
                        val fmt = if (bUrl.contains(".m3u8", ignoreCase = true)) "HLS" else "EMBED"
                        out.add(LiveSportSource(b.optString("name").ifBlank { "Backup" }, bUrl, b.optString("quality").ifBlank { "HD" }, fmt))
                    }
                }
            }
            out
        }
    }

    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    suspend fun resolveBackupEmbedToM3u8(context: android.content.Context, embedUrl: String): String? {
        val deferred = kotlinx.coroutines.CompletableDeferred<String?>()
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var webView: android.webkit.WebView? = null
        mainHandler.post {
            runCatching {
                val wv = android.webkit.WebView(context.applicationContext)
                webView = wv
                wv.settings.javaScriptEnabled = true
                wv.settings.domStorageEnabled = true
                wv.settings.mediaPlaybackRequiresUserGesture = false
                wv.settings.userAgentString = MOBILE_UA
                wv.settings.setSupportMultipleWindows(false)
                wv.webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?,
                    ): android.webkit.WebResourceResponse? {
                        val u = request?.url?.toString().orEmpty()
                        if (u.contains(".m3u8", ignoreCase = true) && !deferred.isCompleted) {
                            deferred.complete(u)
                        }
                        val low = u.lowercase()
                        if (low.contains("aclib") || low.contains("pop") || low.contains("wpnxis") || low.contains("ueuee")) {
                            return android.webkit.WebResourceResponse("text/plain", "utf-8", "".byteInputStream())
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                wv.loadUrl(embedUrl, mapOf("Referer" to "$BASE_URL/"))
            }.onFailure {
                if (!deferred.isCompleted) deferred.complete(null)
            }
        }
        val resolved = kotlinx.coroutines.withTimeoutOrNull(10_000L) { deferred.await() }
        mainHandler.post {
            runCatching {
                webView?.stopLoading()
                webView?.destroy()
            }
        }
        return resolved
    }
}
