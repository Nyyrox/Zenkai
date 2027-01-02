package com.lagradost.cloudstream3.network

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Headers.Companion.toHeaders
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CloudStream-compatible WebView network resolver.
 * Supports all 3 upstream `resolveUsingWebView` overloads plus `Interceptor` usage.
 */
class WebViewResolver(
    val interceptUrl: Regex,
    val additionalUrls: List<Regex> = emptyList(),
    val userAgent: String? = USER_AGENT,
    val useOkhttp: Boolean = true,
    val script: String? = null,
    val scriptCallback: ((String) -> Unit)? = null,
    val timeout: Long = DEFAULT_TIMEOUT
) : Interceptor {

    @Volatile
    private var autoDetectMediaContentType: Boolean = false

    fun withMediaContentTypeDetection(): WebViewResolver = apply {
        autoDetectMediaContentType = true
    }

    companion object {
        val DEFAULT_TIMEOUT: Long = 60_000L
        private val AD_HOST_MARKERS = listOf(
            "doubleclick", "googlesyndication", "google-analytics", "moatads",
            "scorecardresearch", "popads", "popcash", "clickadu", "propellerads",
            "adsterra", "monetag", "adnxs", "criteo", "trafficjunky", "exoclick"
        )
        private val STATIC_ASSET_EXTS = listOf(
            ".js", ".css", ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg",
            ".woff", ".woff2", ".ttf", ".ico", ".map"
        )
        var webViewUserAgent: String? = null

        @JvmOverloads
        fun resolveDefaultUserAgent(context: Context? = CloudStreamApp.appContext): String {
            webViewUserAgent?.let { return it }
            if (context != null) {
                runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        webViewUserAgent = it
                        return it
                    }
            }
            return USER_AGENT
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val reqBuilder = original.newBuilder()
        if (!userAgent.isNullOrBlank() && original.header("User-Agent").isNullOrBlank()) {
            reqBuilder.header("User-Agent", userAgent)
        }
        val builtReq = reqBuilder.build()

        // If the requested URL does not yet match `interceptUrl`, resolve inside WebView until it does.
        if (!interceptUrl.containsMatchIn(builtReq.url.toString())) {
            val (resolvedReq, _) = runBlocking {
                resolveUsingWebView(builtReq) { true }
            }
            if (resolvedReq != null) {
                return chain.proceed(resolvedReq)
            }
        }
        return chain.proceed(builtReq)
    }

    suspend fun resolveUsingWebView(
        url: String,
        referer: String? = null,
        method: String = "GET",
        requestCallBack: (Request) -> Boolean = { false }
    ): Pair<Request?, List<Request>> {
        val req = buildRequest(url, referer, emptyMap(), method) ?: return null to emptyList()
        return resolveUsingWebView(req, requestCallBack)
    }

    suspend fun resolveUsingWebView(
        url: String,
        referer: String? = null,
        headers: Map<String, String> = emptyMap(),
        method: String = "GET",
        requestCallBack: (Request) -> Boolean = { false }
    ): Pair<Request?, List<Request>> {
        val req = buildRequest(url, referer, headers, method) ?: return null to emptyList()
        return resolveUsingWebView(req, requestCallBack)
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun resolveUsingWebView(
        request: Request,
        requestCallBack: (Request) -> Boolean = { false }
    ): Pair<Request?, List<Request>> {
        val appCtx = CloudStreamApp.appContext ?: return null to emptyList()
        val capturedAdditional = CopyOnWriteArrayList<Request>()
        val effTimeout = timeout.coerceIn(3_000L, DEFAULT_TIMEOUT)
        val effUa = userAgent?.takeIf { it.isNotBlank() }
            ?: request.header("User-Agent")?.takeIf { it.isNotBlank() }
            ?: resolveDefaultUserAgent(appCtx)

        var webView: WebView? = null
        val mainHandler = Handler(Looper.getMainLooper())
        val doneSignal = CompletableDeferred<Request?>()
        val finished = AtomicBoolean(false)

        fun cleanup() {
            mainHandler.post {
                runCatching {
                    webView?.stopLoading()
                    webView?.destroy()
                }
                webView = null
            }
        }

        val initialHeaders = buildMap {
            request.headers.forEach { (k, v) -> put(k, v) }
            if (!containsKey("User-Agent") && effUa.isNotBlank()) {
                put("User-Agent", effUa)
            }
        }

        val resolved = withTimeoutOrNull(effTimeout) {
            mainHandler.post {
                runCatching {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        val wv = WebView(appCtx)
                        cm.setAcceptThirdPartyCookies(wv, true)
                        wv.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            userAgentString = effUa
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        }

                        wv.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString()?.lowercase().orEmpty()
                                return u.isNotBlank() && !u.startsWith("http://") && !u.startsWith("https://")
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                webReq: WebResourceRequest?
                            ): WebResourceResponse? {
                                val reqUrl = webReq?.url?.toString()?.takeIf { it.isNotBlank() } ?: return null
                                val reqLow = reqUrl.lowercase()
                                if (reqLow.startsWith("about:") || reqLow.startsWith("data:") || reqLow.startsWith("blob:")) {
                                    return null
                                }
                                if (!reqLow.startsWith("http://") && !reqLow.startsWith("https://")) {
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }
                                if (AD_HOST_MARKERS.any { reqLow.contains(it) }) {
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }
                                val reqHdrs = buildMap {
                                    webReq.requestHeaders?.forEach { (k, v) -> put(k, v) }
                                    if (!containsKey("User-Agent") && effUa.isNotBlank()) put("User-Agent", effUa)
                                    val cookieStr = runCatching { cm.getCookie(reqUrl) }.getOrNull()
                                    if (!cookieStr.isNullOrBlank() && !containsKey("Cookie")) put("Cookie", cookieStr)
                                }
                                if (useOkhttp && webReq.method.equals("OPTIONS", ignoreCase = true)) {
                                    val reqOrigin = reqHdrs.entries.firstOrNull { it.key.equals("origin", ignoreCase = true) }?.value
                                    val preflightHdrs = mapOf(
                                        "Access-Control-Allow-Origin" to (reqOrigin?.takeIf { it.isNotBlank() } ?: "*"),
                                        "Access-Control-Allow-Credentials" to "true",
                                        "Access-Control-Allow-Methods" to "GET, POST, OPTIONS, HEAD",
                                        "Access-Control-Allow-Headers" to "*",
                                        "Access-Control-Max-Age" to "86400"
                                    )
                                    return WebResourceResponse("text/plain", "utf-8", 200, "OK", preflightHdrs, ByteArrayInputStream(ByteArray(0)))
                                }
                                val built = runCatching {
                                    Request.Builder()
                                        .url(reqUrl)
                                        .headers(reqHdrs.toHeaders())
                                        .build()
                                }.getOrNull() ?: return null

                                val matchesIntercept = interceptUrl.containsMatchIn(reqUrl)
                                val matchesAdditional = additionalUrls.any { it.containsMatchIn(reqUrl) }

                                if (matchesAdditional) {
                                    capturedAdditional.add(built)
                                    val stopNow = runCatching { requestCallBack(built) }.getOrDefault(false)
                                    if (stopNow && finished.compareAndSet(false, true)) {
                                        doneSignal.complete(built)
                                        cleanup()
                                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                    }
                                }

                                if (matchesIntercept) {
                                    runCatching { requestCallBack(built) }
                                    if (finished.compareAndSet(false, true)) {
                                        doneSignal.complete(built)
                                        cleanup()
                                    }
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }

                                if (useOkhttp && webReq.method.equals("GET", ignoreCase = true) && !webReq.isForMainFrame) {
                                    val res = runCatching {
                                        app.baseClient.newCall(built).execute()
                                    }.getOrNull()
                                    if (res != null && res.isSuccessful) {
                                        val contentType = res.header("Content-Type") ?: "application/octet-stream"
                                        val ctLow = contentType.lowercase()
                                        val cleanPath = reqLow.substringBefore("?").substringBefore("#")
                                        val isAssetOrSegment = STATIC_ASSET_EXTS.any { cleanPath.endsWith(it) } ||
                                            cleanPath.endsWith(".ts") || cleanPath.endsWith(".m4s") ||
                                            cleanPath.endsWith(".vtt") || cleanPath.endsWith(".srt")
                                        if (autoDetectMediaContentType && !isAssetOrSegment) {
                                            val isPlaylistOrMediaMime = ctLow.contains("mpegurl") ||
                                                ctLow.contains("dash+xml") ||
                                                (ctLow.startsWith("video/") && !ctLow.contains("mp2t"))
                                            val isHlsMagic = !isPlaylistOrMediaMime &&
                                                (ctLow.contains("text/plain") || ctLow.contains("octet-stream") || ctLow.isBlank()) &&
                                                runCatching { res.peekBody(64).string().trimStart().startsWith("#EXTM3U") }.getOrDefault(false)
                                            if (isPlaylistOrMediaMime || isHlsMagic) {
                                                res.close()
                                                runCatching { requestCallBack(built) }
                                                if (finished.compareAndSet(false, true)) {
                                                    doneSignal.complete(built)
                                                    cleanup()
                                                }
                                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                            }
                                        }
                                        val mime = contentType.substringBefore(";").trim()
                                        val charset = contentType.substringAfter("charset=", "utf-8").substringBefore(";").trim()
                                        val reqOrigin = reqHdrs.entries.firstOrNull { it.key.equals("origin", ignoreCase = true) }?.value
                                        val corsHdrs = buildMap<String, String> {
                                            res.headers.toMultimap().forEach { (k, vals) ->
                                                if (vals.isNotEmpty() && !k.equals("content-encoding", true) && !k.equals("content-length", true)) {
                                                    put(k, vals.joinToString(", "))
                                                }
                                            }
                                            put("Access-Control-Allow-Origin", reqOrigin?.takeIf { it.isNotBlank() } ?: "*")
                                            put("Access-Control-Allow-Credentials", "true")
                                            put("Access-Control-Allow-Methods", "GET, POST, OPTIONS, HEAD")
                                            put("Access-Control-Allow-Headers", "*")
                                            put("Access-Control-Expose-Headers", "*")
                                        }
                                        return WebResourceResponse(
                                            mime,
                                            charset,
                                            res.code.coerceIn(200, 599),
                                            res.message.ifBlank { "OK" },
                                            corsHdrs,
                                            res.body.byteStream()
                                        )
                                    }
                                    res?.close()
                                }
                                return null
                            }

                            override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                if (!script.isNullOrBlank() && view != null) {
                                    view.evaluateJavascript(script) { value ->
                                        val clean = value?.trim()?.let { raw ->
                                            if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
                                                raw.substring(1, raw.length - 1)
                                                    .replace("\\\"", "\"")
                                                    .replace("\\n", "\n")
                                                    .replace("\\\\", "\\")
                                            } else raw
                                        }
                                        if (!clean.isNullOrBlank() && clean != "null") {
                                            scriptCallback?.invoke(clean)
                                        }
                                    }
                                }
                                if (autoDetectMediaContentType && view != null && !finished.get()) {
                                    val wakeScript = """
                                        (function(){
                                            try {
                                                var sels = ['.vjs-big-play-button','.plyr__control--overlaid','.jw-icon-display','.art-icon-play','button[aria-label*=Play i]','[class*=play-btn]','[class*=playBtn]','video'];
                                                sels.forEach(function(s){
                                                    var el = document.querySelector(s);
                                                    if (el && typeof el.click === 'function') { try { el.click(); } catch(_){} }
                                                });
                                                var v = document.querySelector('video');
                                                if (v) {
                                                    try { v.muted = true; if (typeof v.play === 'function') v.play(); } catch(_){}
                                                    var u = v.currentSrc || v.src || '';
                                                    if (u.indexOf('http') === 0) return u;
                                                    var srcEl = v.querySelector('source[src^="http"]');
                                                    if (srcEl && srcEl.src) return srcEl.src;
                                                }
                                            } catch(e) {}
                                            return '';
                                        })();
                                    """.trimIndent()
                                    view.evaluateJavascript(wakeScript) { resStr ->
                                        val cleanDomUrl = resStr?.trim()?.trim('"')?.replace("\\/", "/").orEmpty()
                                        if (cleanDomUrl.startsWith("http", ignoreCase = true) && finished.compareAndSet(false, true)) {
                                            val ref = finishedUrl?.takeIf { it.startsWith("http") }
                                                ?: request.url.toString()
                                            val domReq = buildRequest(cleanDomUrl, ref, reqHeadersFrom(ref, effUa), "GET")
                                            if (domReq != null) {
                                                runCatching { requestCallBack(domReq) }
                                                doneSignal.complete(domReq)
                                                cleanup()
                                            } else {
                                                finished.set(false)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        webView = wv
                        wv.loadUrl(request.url.toString(), initialHeaders)
                    }.onFailure {
                        doneSignal.complete(null)
                    }
            }
            doneSignal.await()
        }

        if (finished.compareAndSet(false, true)) {
            cleanup()
        }
        return resolved to capturedAdditional.toList()
    }

    private fun buildRequest(
        url: String,
        referer: String?,
        headers: Map<String, String>,
        method: String
    ): Request? {
        return runCatching {
            val builder = Request.Builder().url(url)
            headers.forEach { (k, v) -> builder.header(k, v) }
            if (!referer.isNullOrBlank() && headers.keys.none { it.equals("referer", ignoreCase = true) }) {
                builder.header("Referer", referer)
            }
            if (!userAgent.isNullOrBlank() && headers.keys.none { it.equals("user-agent", ignoreCase = true) }) {
                builder.header("User-Agent", userAgent)
            }
            val m = method.uppercase()
            if (m != "GET" && m != "HEAD") {
                builder.method(m, ByteArray(0).toRequestBody(null))
            } else {
                builder.method(m, null)
            }
            builder.build()
        }.getOrNull()
    }

    private fun reqHeadersFrom(referer: String, ua: String): Map<String, String> = buildMap {
        if (referer.isNotBlank()) put("Referer", referer)
        if (ua.isNotBlank()) put("User-Agent", ua)
    }
}
