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

    companion object {
        val DEFAULT_TIMEOUT: Long = 60_000L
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
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                webReq: WebResourceRequest?
                            ): WebResourceResponse? {
                                val reqUrl = webReq?.url?.toString()?.takeIf { it.isNotBlank() } ?: return null
                                val reqHdrs = buildMap {
                                    webReq.requestHeaders?.forEach { (k, v) -> put(k, v) }
                                    if (!containsKey("User-Agent") && effUa.isNotBlank()) put("User-Agent", effUa)
                                    val cookieStr = runCatching { cm.getCookie(reqUrl) }.getOrNull()
                                    if (!cookieStr.isNullOrBlank() && !containsKey("Cookie")) put("Cookie", cookieStr)
                                }
                                val built = Request.Builder()
                                    .url(reqUrl)
                                    .headers(reqHdrs.toHeaders())
                                    .build()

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
                                        val mime = contentType.substringBefore(";").trim()
                                        val charset = contentType.substringAfter("charset=", "utf-8").substringBefore(";").trim()
                                        return WebResourceResponse(mime, charset, res.body.byteStream())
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
}
