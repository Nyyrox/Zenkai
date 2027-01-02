package com.lagradost.cloudstream3.network

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.app
import com.lagradost.nicehttp.NiceResponse
import com.nyyrox.aniverse.player.StreamSniffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * CloudStream-compatible Cloudflare challenge interceptor backed by Android WebView.
 */
class CloudflareKiller : Interceptor {

    val savedCookies: MutableMap<String, Map<String, String>> = ConcurrentHashMap()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val host = original.url.host
        val reqWithCookies = applySavedCookies(original, host)

        val response = chain.proceed(reqWithCookies)
        saveSetCookies(host, response.headers("set-cookie"))

        if (!isCloudflareChallenge(response)) {
            return response
        }

        val ua = original.header("User-Agent") ?: StreamSniffer.TARGET_UA
        response.close()

        val solved = runBlocking { solveClearanceCookies(original.url.toString(), ua, forceRefresh = true) }
        if (solved.isNotEmpty()) {
            val merged = (savedCookies[host] ?: emptyMap()).toMutableMap().apply { putAll(solved) }
            savedCookies[host] = merged
        }

        val retryReq = applySavedCookies(original, host, ua)
        return chain.proceed(retryReq)
    }

    suspend fun bypassCloudflare(request: Request): NiceResponse? {
        val ua = request.header("User-Agent") ?: StreamSniffer.TARGET_UA
        val host = request.url.host
        val cookies = solveClearanceCookies(request.url.toString(), ua, forceRefresh = true)
        if (cookies.isNotEmpty()) {
            val merged = (savedCookies[host] ?: emptyMap()).toMutableMap().apply { putAll(cookies) }
            savedCookies[host] = merged
        }
        return runCatching {
            val retryReq = applySavedCookies(request, host, ua)
            val resp = app.baseClient.newCall(retryReq).execute()
            NiceResponse(resp, app.responseParser)
        }.getOrNull()
    }

    private fun applySavedCookies(request: Request, host: String, fallbackUa: String? = null): Request {
        val merged = linkedMapOf<String, String>()
        savedCookies.entries.forEach { (savedHost, cookieMap) ->
            if (host.equals(savedHost, ignoreCase = true) ||
                host.endsWith(".$savedHost", ignoreCase = true) ||
                savedHost.endsWith(".$host", ignoreCase = true)
            ) {
                merged.putAll(cookieMap)
            }
        }
        val webViewCookieStr = runCatching {
            CookieManager.getInstance().getCookie(request.url.toString())
        }.getOrNull()
        if (!webViewCookieStr.isNullOrBlank()) {
            merged.putAll(parseCookieMap(webViewCookieStr))
        }
        val existingCookieHeader = request.header("Cookie")
        if (!existingCookieHeader.isNullOrBlank()) {
            merged.putAll(parseCookieMap(existingCookieHeader))
        }
        val builder = request.newBuilder()
        if (merged.isNotEmpty()) {
            builder.header("Cookie", merged.entries.joinToString("; ") { "${it.key}=${it.value}" })
        }
        if (!fallbackUa.isNullOrBlank() && request.header("User-Agent").isNullOrBlank()) {
            builder.header("User-Agent", fallbackUa)
        }
        return builder.build()
    }

    private fun saveSetCookies(host: String, setCookies: List<String>) {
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

    private fun isCloudflareChallenge(response: Response): Boolean {
        if (response.header("cf-mitigated").equals("challenge", ignoreCase = true)) return true
        if (response.code !in listOf(403, 503, 429)) return false
        val server = response.header("Server").orEmpty()
        if (server.contains("cloudflare", ignoreCase = true)) {
            val peek = runCatching { response.peekBody(32_768L).string() }.getOrNull().orEmpty()
            return peek.contains("Just a moment", ignoreCase = true) ||
                peek.contains("cf_chl_", ignoreCase = true) ||
                peek.contains("challenge-platform", ignoreCase = true) ||
                peek.contains("Enable JavaScript and cookies to continue", ignoreCase = true)
        }
        return false
    }

    companion object {
        private val solveMutex = Mutex()

        fun parseCookieMap(cookie: String): Map<String, String> {
            val out = linkedMapOf<String, String>()
            cookie.split(";").forEach { part ->
                val kv = part.trim().split("=", limit = 2)
                val k = kv.getOrNull(0)?.trim().orEmpty()
                val v = kv.getOrNull(1)?.trim().orEmpty()
                if (k.isNotBlank()) out[k] = v
            }
            return out
        }

        @SuppressLint("SetJavaScriptEnabled")
        suspend fun solveClearanceCookies(
            targetUrl: String,
            userAgent: String = StreamSniffer.TARGET_UA,
            forceRefresh: Boolean = false
        ): Map<String, String> = solveMutex.withLock {
            val appCtx = CloudStreamApp.appContext ?: return emptyMap()
            val existing = runCatching {
                parseCookieMap(CookieManager.getInstance().getCookie(targetUrl).orEmpty())
            }.getOrDefault(emptyMap())
            val previousClearance = existing["cf_clearance"]
            if (!forceRefresh && !previousClearance.isNullOrBlank()) {
                return existing
            }

            var webView: WebView? = null
            var pageLoadedTitle = ""
            val mainHandler = Handler(Looper.getMainLooper())
            val ready = CountDownLatch(1)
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
                                pageLoadedTitle = view?.title.orEmpty()
                            }
                        }
                        webView = wv
                        wv.loadUrl(targetUrl)
                    }
                    ready.countDown()
                }
                withContext(Dispatchers.IO) { ready.await(2500L, TimeUnit.MILLISECONDS) }

                val challengeTitleMarkers = listOf("just a moment", "attention required", "checking your browser")
                var settledCookies = existing
                val deadline = System.currentTimeMillis() + 12_000L
                while (System.currentTimeMillis() < deadline) {
                    delay(400L)
                    val rawCookie = withContext(Dispatchers.Main) {
                        runCatching { CookieManager.getInstance().getCookie(targetUrl).orEmpty() }.getOrDefault("")
                    }
                    val parsed = parseCookieMap(rawCookie)
                    if (parsed.isNotEmpty()) settledCookies = parsed
                    val newCf = parsed["cf_clearance"]?.takeIf { it.isNotBlank() }
                    val titleNow = pageLoadedTitle.lowercase()
                    val titleCleared = titleNow.isNotBlank() &&
                        challengeTitleMarkers.none { titleNow.contains(it) }
                    if (newCf != null && (newCf != previousClearance || titleCleared)) {
                        return parsed
                    }
                }
                return settledCookies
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
}
