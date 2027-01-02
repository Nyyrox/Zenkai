package com.lagradost.cloudstream3.network

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.USER_AGENT
import com.nyyrox.aniverse.player.StreamSniffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Headers.Companion.toHeaders
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * CloudStream-compatible DDoS-Guard interceptor (handles aniworld.to, serienstream.to, etc.).
 * First attempts the lightweight `check.js` + `mark` HTTP handshake used by CloudStream,
 * and falls back to an offscreen Android WebView challenge solver if still gated by HTTP 403/ddos-guard.
 */
class DdosGuardKiller(private val alwaysBypass: Boolean = false) : Interceptor {

    val savedCookies: MutableMap<String, Map<String, String>> = ConcurrentHashMap()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (alwaysBypass) {
            return runBlocking { bypassDdosGuard(request, chain) }
        }

        val withCookies = attachCookies(request)
        val response = chain.proceed(withCookies)
        saveCookies(withCookies.url.host, response.headers("set-cookie"))

        if (!isDdosGuardChallenge(response)) {
            return response
        }

        response.close()
        return runBlocking { bypassDdosGuard(request, chain) }
    }

    private fun attachCookies(request: Request): Request {
        val hostCookies = savedCookies[request.url.host].orEmpty()
        if (hostCookies.isEmpty()) return request
        val merged = linkedMapOf<String, String>()
        merged.putAll(hostCookies)
        request.header("Cookie")?.let { existing ->
            merged.putAll(CloudflareKiller.parseCookieMap(existing))
        }
        val cookieLine = merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
        return request.newBuilder().header("Cookie", cookieLine).build()
    }

    private fun saveCookies(host: String, setCookies: List<String>) {
        if (setCookies.isEmpty()) return
        val merged = (savedCookies[host] ?: emptyMap()).toMutableMap()
        setCookies.forEach { raw ->
            val pair = raw.substringBefore(";").split("=", limit = 2)
            val k = pair.getOrNull(0)?.trim().orEmpty()
            val v = pair.getOrNull(1)?.trim().orEmpty()
            if (k.isNotBlank()) merged[k] = v
        }
        savedCookies[host] = merged
    }

    private fun isDdosGuardChallenge(response: Response): Boolean {
        if (response.code !in listOf(403, 503)) return false
        val serverHeader = response.header("Server").orEmpty()
        if (serverHeader.contains("ddos-guard", ignoreCase = true)) return true
        val setCookies = response.headers("set-cookie").joinToString(";")
        if (setCookies.contains("__ddg", ignoreCase = true)) return true
        val peek = runCatching { response.peekBody(32_768L).string() }.getOrNull().orEmpty()
        return peek.contains("ddos-guard", ignoreCase = true) ||
            peek.contains("check.ddos-guard.net", ignoreCase = true)
    }

    private suspend fun bypassDdosGuard(request: Request, chain: Interceptor.Chain): Response {
        val host = request.url.host
        val scheme = request.url.scheme
        val origin = "$scheme://$host/"
        val ua = request.header("User-Agent")?.takeIf { it.isNotBlank() }
            ?: StreamSniffer.TARGET_UA.ifBlank { USER_AGENT }

        // Fast HTTP handshake (CloudStream's check.js -> .well-known/ddos-guard/id/... flow)
        runCatching {
            val checkReq = Request.Builder()
                .url("https://check.ddos-guard.net/check.js")
                .header("User-Agent", ua)
                .header("Referer", origin)
                .header("Accept", "*/*")
                .build()
            val checkResp = chain.proceed(checkReq)
            saveCookies(host, checkResp.headers("set-cookie"))
            val bodyText = runCatching { checkResp.body.string() }.getOrNull().orEmpty()
            checkResp.close()

            val ddgId = Regex("'/\\.well-known/ddos-guard/id/([^']+)'")
                .find(bodyText)?.groupValues?.getOrNull(1)
            val markPath = Regex("'(https?://[^']*check\\.ddos-guard\\.net[^']*)'|'(/\\.well-known/ddos-guard/[^']+)'")
                .find(bodyText)
                ?.let { m -> m.groupValues[1].ifBlank { m.groupValues[2] } }

            if (!ddgId.isNullOrBlank()) {
                val idUrl = "$scheme://$host/.well-known/ddos-guard/id/$ddgId"
                val idResp = chain.proceed(
                    attachCookies(
                        Request.Builder()
                            .url(idUrl)
                            .header("User-Agent", ua)
                            .header("Referer", request.url.toString())
                            .build()
                    )
                )
                saveCookies(host, idResp.headers("set-cookie"))
                idResp.close()
            } else if (!markPath.isNullOrBlank()) {
                val markUrl = if (markPath.startsWith("http")) markPath else "$scheme://$host$markPath"
                val markResp = chain.proceed(
                    attachCookies(
                        Request.Builder()
                            .url(markUrl)
                            .header("User-Agent", ua)
                            .header("Referer", request.url.toString())
                            .build()
                    )
                )
                saveCookies(host, markResp.headers("set-cookie"))
                markResp.close()
            }
        }

        val httpAttempt = chain.proceed(attachCookies(request))
        saveCookies(host, httpAttempt.headers("set-cookie"))
        if (!isDdosGuardChallenge(httpAttempt)) {
            return httpAttempt
        }
        httpAttempt.close()

        // Fallback to WebView PoW solver when JS PoW challenge (__ddg8_/__ddg9_) is required
        val solved = solveViaWebView(request.url.toString(), ua)
        if (solved.isNotEmpty()) {
            val merged = (savedCookies[host] ?: emptyMap()).toMutableMap().apply { putAll(solved) }
            savedCookies[host] = merged
        }
        return chain.proceed(attachCookies(request))
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun solveViaWebView(targetUrl: String, userAgent: String): Map<String, String> {
        val appCtx = CloudStreamApp.appContext ?: return emptyMap()
        val existing = runCatching {
            CloudflareKiller.parseCookieMap(CookieManager.getInstance().getCookie(targetUrl).orEmpty())
        }.getOrDefault(emptyMap())
        if (existing.containsKey("__ddg2_") && existing.containsKey("__ddg1_")) {
            return existing
        }

        var webView: WebView? = null
        var pageTitle = ""
        val ready = CountDownLatch(1)
        val mainHandler = Handler(Looper.getMainLooper())
        try {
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
                        userAgentString = userAgent
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    }
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageTitle = view?.title.orEmpty()
                        }
                    }
                    webView = wv
                    wv.loadUrl(targetUrl)
                }
                ready.countDown()
            }
            withContext(Dispatchers.IO) { ready.await(2500L, TimeUnit.MILLISECONDS) }

            val deadline = System.currentTimeMillis() + 10_000L
            var latestCookies = existing
            while (System.currentTimeMillis() < deadline) {
                delay(400L)
                val raw = withContext(Dispatchers.Main) {
                    runCatching { CookieManager.getInstance().getCookie(targetUrl).orEmpty() }.getOrDefault("")
                }
                val parsed = CloudflareKiller.parseCookieMap(raw)
                if (parsed.isNotEmpty()) latestCookies = parsed
                val lowerTitle = pageTitle.lowercase()
                val hasClearance = parsed.containsKey("__ddg2_") || parsed.containsKey("__ddg1_")
                val titleOk = lowerTitle.isNotBlank() && !lowerTitle.contains("ddos-guard") && !lowerTitle.contains("just a moment")
                if (hasClearance && titleOk) {
                    return parsed
                }
            }
            return latestCookies
        } finally {
            mainHandler.post {
                runCatching {
                    webView?.stopLoading()
                    webView?.destroy()
                }
            }
        }
    }
}
