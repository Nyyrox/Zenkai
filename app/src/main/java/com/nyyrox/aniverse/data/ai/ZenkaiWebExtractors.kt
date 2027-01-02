package com.nyyrox.aniverse.data.ai

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder
import kotlin.coroutines.resume

/**
 * On-device WebView extractors for Google Search (show/character info)
 * and Pinterest (character images & artwork with continuous query pagination).
 */
object ZenkaiWebExtractors {

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun searchGoogle(ctx: Context, query: String): JSONObject? =
        withTimeoutOrNull(7500L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val wv = WebView(ctx)
                    var fired = false
                    fun finish(obj: JSONObject?) {
                        if (cont.isActive) cont.resume(obj)
                        wv.post { wv.destroy() }
                    }
                    wv.settings.javaScriptEnabled = true
                    wv.settings.domStorageEnabled = true
                    wv.settings.userAgentString = DESKTOP_UA
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(v: WebView, url: String?) {
                            if (fired) return
                            fired = true
                            v.postDelayed({
                                val js = """
                                    (function(){
                                      try {
                                        var aiOverview = '';
                                        var aiSelectors = [
                                          '[data-subtree="aim"]',
                                          '[aria-label*="AI Overview"]',
                                          '[data-attrid="SGE"]',
                                          '.WaaZC',
                                          '.YzCcne',
                                          '.Fzsovc'
                                        ];
                                        for (var s = 0; s < aiSelectors.length; s++) {
                                          var el = document.querySelector(aiSelectors[s]);
                                          if (el && (el.innerText || '').trim().length > 40) {
                                            aiOverview = (el.innerText || '').trim().slice(0, 1800);
                                            break;
                                          }
                                        }
                                        var kp = '';
                                        var kpEl = document.querySelector('[data-attrid="description"], .kno-rdesc span, .hgKElc, .IZ6rdc');
                                        if (kpEl) kp = (kpEl.innerText || '').trim();
                                        var results = [];
                                        var cards = document.querySelectorAll('div.g, div.MjjYud');
                                        for (var i = 0; i < cards.length && results.length < 4; i++) {
                                          var h = cards[i].querySelector('h3');
                                          var a = cards[i].querySelector('a');
                                          var sn = cards[i].querySelector('.VwiC3b, .yXK7lf, [data-sncf]');
                                          if (h && a && a.href && a.href.indexOf('http') === 0) {
                                            results.push({
                                              title: (h.innerText || '').trim(),
                                              url: a.href,
                                              snippet: sn ? (sn.innerText || '').trim() : ''
                                            });
                                          }
                                        }
                                        return JSON.stringify({aiOverview: aiOverview, knowledge: kp, results: results});
                                      } catch(e) { return ''; }
                                    })()
                                """.trimIndent()
                                v.evaluateJavascript(js) { raw ->
                                    val parsed = runCatching {
                                        val str = JSONTokener(raw).nextValue() as? String ?: return@runCatching null
                                        if (str.isBlank()) return@runCatching null
                                        val obj = JSONObject(str)
                                        val aiOv = obj.optString("aiOverview").trim()
                                        val kp = obj.optString("knowledge").trim()
                                        val arr = obj.optJSONArray("results") ?: JSONArray()
                                        if (aiOv.isBlank() && kp.isBlank() && arr.length() == 0) null
                                        else obj.put("query", query)
                                    }.getOrNull()
                                    finish(parsed)
                                }
                            }, 1400)
                        }
                    }
                    cont.invokeOnCancellation { wv.post { wv.destroy() } }
                    val encoded = URLEncoder.encode(query, "UTF-8")
                    wv.loadUrl("https://www.google.com/search?q=$encoded&hl=en")
                }
            }
        } ?: searchWebFallback(query)

    private suspend fun searchWebFallback(query: String): JSONObject? = withContext(Dispatchers.IO) {
        runCatching {
            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val req = okhttp3.Request.Builder()
                .url("https://www.bing.com/search?q=${URLEncoder.encode(query, "UTF-8")}&setlang=en")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body.string().take(160_000)
                val snippets = Regex("""<li class="b_algo"[\s\S]*?<p[^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
                    .findAll(html)
                    .map { it.groupValues[1].replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim() }
                    .filter { it.length > 25 }
                    .take(4)
                    .toList()
                if (snippets.isEmpty()) null
                else JSONObject()
                    .put("query", query)
                    .put("knowledge", snippets.first())
                    .put("results", JSONArray().apply {
                        snippets.forEach { s -> put(JSONObject().put("snippet", s)) }
                    })
            }
        }.getOrNull()
    }

    private val apiHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun searchPinterestImages(
        ctx: Context,
        baseQuery: String,
        batchIndex: Int = 0,
        excludeUrls: Set<String> = emptySet()
    ): List<AiImageResult> {
        val apiHits = searchPinterestApi(baseQuery, batchIndex, excludeUrls)
        if (apiHits.isNotEmpty()) return apiHits
        return searchPinterestWebViewFallback(ctx, baseQuery, batchIndex, excludeUrls)
    }

    private suspend fun searchPinterestApi(
        baseQuery: String,
        batchIndex: Int = 0,
        excludeUrls: Set<String> = emptySet()
    ): List<AiImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val suffix = when (batchIndex % 3) {
                0 -> ""
                1 -> "wallpaper"
                else -> "art"
            }
            val fullQuery = "$baseQuery $suffix".trim()
            val encQuery = URLEncoder.encode(fullQuery, "UTF-8").replace("+", "%20")
            val pageUrl = "https://www.pinterest.com/search/pins/?q=$encQuery"
            val pageReq = okhttp3.Request.Builder()
                .url(pageUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            val csrf = apiHttpClient.newCall(pageReq).execute().use { resp ->
                resp.headers("Set-Cookie")
                    .firstNotNullOfOrNull { Regex("""csrftoken=([^;\s]+)""").find(it)?.groupValues?.get(1) }
                    .orEmpty()
            }
            if (csrf.isBlank()) return@runCatching emptyList()

            val dataJson = JSONObject().apply {
                put("options", JSONObject().apply {
                    put("query", fullQuery)
                    put("scope", "pins")
                    put("auto_correction_disabled", false)
                    put("page_size", 25)
                })
                put("context", JSONObject())
            }.toString()
            val apiUrl = "https://www.pinterest.com/resource/BaseSearchResource/get/?source_url=" +
                URLEncoder.encode("/search/pins/?q=$encQuery", "UTF-8") +
                "&data=" + URLEncoder.encode(dataJson, "UTF-8")
            val apiReq = okhttp3.Request.Builder()
                .url(apiUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("X-CSRFToken", csrf)
                .header("X-Pinterest-AppState", "active")
                .header("X-Pinterest-PWS-Handler", "www/search/[scope].js")
                .header("X-Pinterest-Source-Url", "/search/pins/?q=$encQuery")
                .header("Referer", pageUrl)
                .header("Cookie", "csrftoken=$csrf")
                .build()
            val body = apiHttpClient.newCall(apiReq).execute().use { resp ->
                if (!resp.isSuccessful) "" else resp.body.string()
            }
            if (body.isBlank()) return@runCatching emptyList()
            val results = JSONObject(body)
                .optJSONObject("resource_response")
                ?.optJSONObject("data")
                ?.optJSONArray("results") ?: return@runCatching emptyList()
            val out = mutableListOf<AiImageResult>()
            val seen = HashSet(excludeUrls)
            for (i in 0 until results.length()) {
                val p = results.optJSONObject(i) ?: continue
                if (p.optBoolean("is_promoted", false)) continue
                val imgs = p.optJSONObject("images") ?: continue
                val imgUrl = imgs.optJSONObject("orig")?.optString("url").orEmpty()
                    .ifBlank { imgs.optJSONObject("736x")?.optString("url").orEmpty() }
                    .ifBlank { imgs.optJSONObject("474x")?.optString("url").orEmpty() }
                if (!imgUrl.startsWith("http") || !seen.add(imgUrl)) continue
                val caption = p.optString("grid_title")
                    .ifBlank { p.optString("title") }
                    .ifBlank { p.optString("seo_alt_text") }
                    .ifBlank { baseQuery }
                out.add(AiImageResult(url = imgUrl, caption = caption, source = "Pinterest"))
                if (out.size >= 8) break
            }
            out
        }.getOrDefault(emptyList())
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun searchPinterestWebViewFallback(
        ctx: Context,
        baseQuery: String,
        batchIndex: Int = 0,
        excludeUrls: Set<String> = emptySet()
    ): List<AiImageResult> =
        withTimeoutOrNull(9000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val wv = WebView(ctx)
                    var fired = false
                    fun finish(list: List<AiImageResult>) {
                        if (cont.isActive) cont.resume(list)
                        wv.post { wv.destroy() }
                    }
                    val suffix = when (batchIndex % 3) {
                        0 -> ""
                        1 -> "wallpaper"
                        else -> "art"
                    }
                    val fullQuery = "$baseQuery $suffix".trim()
                    val scrollPx = (batchIndex % 3) * 1400

                    wv.settings.javaScriptEnabled = true
                    wv.settings.domStorageEnabled = true
                    wv.settings.userAgentString = DESKTOP_UA
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(v: WebView, url: String?) {
                            if (fired) return
                            fired = true
                            v.postDelayed({
                                if (scrollPx > 0) {
                                    v.evaluateJavascript("window.scrollTo(0, $scrollPx);", null)
                                }
                                v.postDelayed({
                                    val js = """
                                        (function(){
                                          try {
                                            var imgs = Array.from(document.querySelectorAll('[data-test-id="pin"] img, [data-grid-item="true"] img, div[role="listitem"] img'));
                                            if (imgs.length === 0) imgs = Array.from(document.querySelectorAll('img'));
                                            var out = [];
                                            var seen = {};
                                            for (var i = 0; i < imgs.length; i++) {
                                              var el = imgs[i];
                                              var src = el.currentSrc || el.src || '';
                                              if (!src || src.indexOf('i.pinimg.com') === -1) continue;
                                              if (src.indexOf('75x75') !== -1 || src.indexOf('30x30') !== -1 || src.indexOf('avatars') !== -1) continue;
                                              src = src.replace(/\/236x\//, '/736x/').replace(/\/474x\//, '/736x/').replace(/\/originals\//, '/736x/');
                                              if (seen[src]) continue;
                                              seen[src] = true;
                                              out.push({u: src, alt: (el.alt || '').slice(0, 80)});
                                              if (out.length >= 18) break;
                                            }
                                            if (out.length < 8) {
                                              var pws = document.getElementById('__PWS_DATA__');
                                              if (pws && pws.textContent) {
                                                var matches = pws.textContent.match(/https:\/\/i\.pinimg\.com\/[^"\\]+\.(?:jpg|jpeg|png|webp)/g) || [];
                                                for (var j = 0; j < matches.length && out.length < 18; j++) {
                                                  var m = matches[j].replace(/\/236x\//, '/736x/').replace(/\/474x\//, '/736x/').replace(/\/originals\//, '/736x/');
                                                  if (m.indexOf('75x75') !== -1 || m.indexOf('30x30') !== -1 || seen[m]) continue;
                                                  seen[m] = true;
                                                  out.push({u: m, alt: ''});
                                                }
                                              }
                                            }
                                            return JSON.stringify(out);
                                          } catch(e) { return '[]'; }
                                        })()
                                    """.trimIndent()
                                    v.evaluateJavascript(js) { raw ->
                                        val list = runCatching {
                                            val str = JSONTokener(raw).nextValue() as? String ?: "[]"
                                            val arr = JSONArray(str)
                                            buildList {
                                                for (i in 0 until arr.length()) {
                                                    val o = arr.optJSONObject(i) ?: continue
                                                    val u = o.optString("u").takeIf { it.startsWith("http") } ?: continue
                                                    if (u in excludeUrls) continue
                                                    add(
                                                        AiImageResult(
                                                            url = u,
                                                            caption = o.optString("alt").ifBlank { "$baseQuery · Pinterest" },
                                                            source = "Pinterest"
                                                        )
                                                    )
                                                }
                                            }
                                        }.getOrDefault(emptyList())
                                        finish(list)
                                    }
                                }, if (scrollPx > 0) 900L else 200L)
                            }, 1100L)
                        }
                    }
                    cont.invokeOnCancellation { wv.post { wv.destroy() } }
                    val encoded = URLEncoder.encode(fullQuery, "UTF-8")
                    wv.loadUrl("https://www.pinterest.com/search/pins/?q=$encoded")
                }
            }
        } ?: emptyList()

    data class SocialLinkPreview(
        val url: String,
        val platform: String, // "YouTube", "Pinterest", "Instagram"
        val title: String,
        val imageUrl: String?,
        val videoId: String? = null, // YouTube videoId
        val directVideoUrl: String? = null // Instagram / direct MP4
    )

    private val socialPreviewCache = java.util.concurrent.ConcurrentHashMap<String, SocialLinkPreview>()

    private fun hostOf(rawUrl: String): String = runCatching {
        java.net.URI(rawUrl.trim()).host.orEmpty().lowercase().removePrefix("www.")
    }.getOrDefault("")

    fun isSupportedSocialMediaUrl(url: String): Boolean {
        val u = url.trim().lowercase()
        return u.startsWith("http://") || u.startsWith("https://")
    }

    suspend fun extractSocialLinkPreview(ctx: Context, rawUrl: String): SocialLinkPreview? =
        withContext(Dispatchers.IO) {
            val url = rawUrl.trim()
            socialPreviewCache[url]?.let { return@withContext it }
            val h = hostOf(url)
            val preview = when {
                h == "youtu.be" || h.endsWith("youtube.com") -> extractYouTubeLinkPreview(url)
                h == "pin.it" || h.contains("pinterest.") -> extractPinterestLinkPreview(url)
                h == "instagr.am" || h.endsWith("instagram.com") -> extractInstagramLinkPreview(ctx, url)
                url.startsWith("http://", true) || url.startsWith("https://", true) -> extractGenericLinkPreview(url, h)
                else -> null
            }
            if (preview != null) socialPreviewCache[url] = preview
            preview
        }

    private fun extractGenericLinkPreview(url: String, host: String): SocialLinkPreview? {
        return runCatching {
            val client = okhttp3.OkHttpClient.Builder()
                .followRedirects(true)
                .connectTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val ctype = resp.header("Content-Type").orEmpty().lowercase()
                if (ctype.startsWith("image/")) {
                    return@use SocialLinkPreview(
                        url = url,
                        platform = host.ifBlank { "Image" },
                        title = url.substringAfterLast('/').substringBefore('?').ifBlank { "Shared Image" },
                        imageUrl = url
                    )
                }
                if (!ctype.contains("html") && !ctype.contains("text")) return@use null
                val html = resp.body.string().take(150_000)
                val ogTitle = Regex("""<meta[^>]+(?:property|name)=["'](?:og:title|twitter:title)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)?.trim()
                    ?: Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1)?.trim()
                val ogImg = Regex("""<meta[^>]+(?:property|name)=["'](?:og:image|twitter:image)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)?.trim()
                val title = ogTitle?.takeIf { it.isNotBlank() } ?: host.ifBlank { url }
                val absImg = when {
                    ogImg.isNullOrBlank() -> null
                    ogImg.startsWith("http", true) -> ogImg
                    ogImg.startsWith("//") -> "https:$ogImg"
                    else -> null
                }
                SocialLinkPreview(
                    url = url,
                    platform = host.removeSuffix(".com").removeSuffix(".org").replaceFirstChar { it.uppercase() }.ifBlank { "Web" },
                    title = title,
                    imageUrl = absImg
                )
            }
        }.getOrNull()
    }

    private fun extractYouTubeLinkPreview(url: String): SocialLinkPreview? {
        val vid = com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.extractVideoId(url) ?: return null
        val thumb = "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
        val title = runCatching {
            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val req = okhttp3.Request.Builder()
                .url("https://www.youtube.com/oembed?url=${URLEncoder.encode("https://www.youtube.com/watch?v=$vid", "UTF-8")}&format=json")
                .header("User-Agent", DESKTOP_UA)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) JSONObject(resp.body.string()).optString("title").takeIf { it.isNotBlank() } else null
            }
        }.getOrNull() ?: "YouTube Video"
        return SocialLinkPreview(url = url, platform = "YouTube", title = title, imageUrl = thumb, videoId = vid)
    }

    private fun extractPinterestLinkPreview(url: String): SocialLinkPreview? {
        return runCatching {
            val client = okhttp3.OkHttpClient.Builder()
                .followRedirects(true)
                .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body.string().take(180_000)
                val ogImg = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("""https://i\.pinimg\.com/(?:originals|736x|564x)/[^\s"'&<>\\]+?\.(?:jpg|jpeg|png|webp)""", RegexOption.IGNORE_CASE)
                        .find(html)?.value
                val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)?.trim()
                    ?: "Pinterest Pin"
                if (ogImg.isNullOrBlank()) null
                else SocialLinkPreview(url = url, platform = "Pinterest", title = ogTitle, imageUrl = ogImg)
            }
        }.getOrNull()
    }

    suspend fun searchInstagramReels(ctx: Context, query: String, limit: Int = 2): List<SocialLinkPreview> =
        withContext(Dispatchers.IO) {
            val urls = runCatching {
                val client = okhttp3.OkHttpClient.Builder()
                    .connectTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                val q = "site:instagram.com/reel $query"
                val req = okhttp3.Request.Builder()
                    .url("https://www.bing.com/search?q=${URLEncoder.encode(q, "UTF-8")}&setlang=en")
                    .header("User-Agent", DESKTOP_UA)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val html = resp.body.string().take(160_000)
                    Regex("""https://(?:www\.)?instagram\.com/reel/[A-Za-z0-9_-]+""", RegexOption.IGNORE_CASE)
                        .findAll(html).map { it.value }.distinct().take(limit + 2).toList()
                }
            }.getOrDefault(emptyList())
            urls.mapNotNull { u ->
                runCatching { extractInstagramLinkPreview(ctx, u) }.getOrNull()
            }.take(limit)
        }

    private suspend fun extractInstagramLinkPreview(ctx: Context, url: String): SocialLinkPreview? {
        val embedUrl = url.substringBefore("?").trimEnd('/')
            .replace("/reels/", "/reel/") + "/embed/captioned/"
        // 1. Try Instagram embed/captioned endpoint or page meta tags via HTTP
        val httpRes = runCatching {
            val client = okhttp3.OkHttpClient.Builder()
                .followRedirects(true)
                .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val req = okhttp3.Request.Builder()
                .url(embedUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body.string().take(320_000)
                val videoUrl = (Regex("""(?:video_url|playable_url)\\?":\\?"(https:[^"\\]+?\.mp4[^"\\]*)""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("""<meta[^>]+property=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1))
                    ?.replace("\\u0026", "&")?.replace("\\/", "/")?.replace("&amp;", "&")
                val imgUrl = (Regex("""<img[^>]+class=["'][^"']*EmbeddedMediaImage[^"']*["'][^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("""display_url\\?":\\?"(https:[^"\\]+)""", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1))
                    ?.replace("\\u0026", "&")?.replace("\\/", "/")?.replace("&amp;", "&")
                val title = Regex("""<div[^>]+class=["']Caption["'][^>]*>([\s\S]*?)</div>""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.replace(Regex("<[^>]+>"), " ")?.replace(Regex("\\s+"), " ")?.trim()
                    ?.take(100)?.ifBlank { null }
                    ?: if (videoUrl != null) "Instagram Reel / Video" else "Instagram Post"
                if (videoUrl == null && imgUrl == null) null
                else SocialLinkPreview(url = url, platform = "Instagram", title = title, imageUrl = imgUrl, directVideoUrl = videoUrl)
            }
        }.getOrNull()
        if (httpRes != null) return httpRes

        // 2. Fallback: offscreen WebView to read rendered Instagram video/image
        return withTimeoutOrNull(8000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<SocialLinkPreview?> { cont ->
                    val wv = WebView(ctx)
                    var fired = false
                    fun finish(p: SocialLinkPreview?) {
                        if (cont.isActive) cont.resume(p)
                        wv.post { wv.destroy() }
                    }
                    wv.settings.javaScriptEnabled = true
                    wv.settings.domStorageEnabled = true
                    wv.settings.userAgentString = DESKTOP_UA
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(v: WebView, pageUrl: String?) {
                            if (fired) return
                            fired = true
                            v.postDelayed({
                                val js = """
                                    (function(){
                                      try {
                                        var vid = document.querySelector('video');
                                        var vSrc = vid ? (vid.currentSrc || vid.src || '') : '';
                                        var img = document.querySelector('article img, img[src*="cdninstagram"]');
                                        var iSrc = img ? (img.currentSrc || img.src || '') : '';
                                        var t = (document.title || 'Instagram').slice(0, 90);
                                        return JSON.stringify({v: vSrc, i: iSrc, t: t});
                                      } catch(e) { return ''; }
                                    })()
                                """.trimIndent()
                                v.evaluateJavascript(js) { raw ->
                                    val parsed = runCatching {
                                        val str = JSONTokener(raw).nextValue() as? String ?: return@runCatching null
                                        val o = JSONObject(str)
                                        val vSrc = o.optString("v").takeIf { it.startsWith("http") }
                                        val iSrc = o.optString("i").takeIf { it.startsWith("http") }
                                        if (vSrc == null && iSrc == null) null
                                        else SocialLinkPreview(url, "Instagram", o.optString("t", "Instagram"), iSrc, directVideoUrl = vSrc)
                                    }.getOrNull()
                                    finish(parsed)
                                }
                            }, 1300L)
                        }
                    }
                    cont.invokeOnCancellation { wv.post { wv.destroy() } }
                    wv.loadUrl(embedUrl)
                }
            }
        }
    }
}
