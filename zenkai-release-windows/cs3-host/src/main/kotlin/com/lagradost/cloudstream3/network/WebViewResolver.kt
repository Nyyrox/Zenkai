package com.lagradost.cloudstream3.network

import android.content.Context
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.USER_AGENT
import okhttp3.Headers.Companion.toHeaders
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Desktop JVM compatibility shim for CloudStream WebViewResolver.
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

    private var autoDetectMediaContentType: Boolean = false

    fun withMediaContentTypeDetection(): WebViewResolver = apply {
        autoDetectMediaContentType = true
    }

    companion object {
        val DEFAULT_TIMEOUT: Long = 60_000L
        var webViewUserAgent: String? = USER_AGENT

        @JvmOverloads
        fun resolveDefaultUserAgent(context: Context? = CloudStreamApp.appContext): String {
            return webViewUserAgent ?: USER_AGENT
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val reqBuilder = original.newBuilder()
        if (!userAgent.isNullOrBlank() && original.header("User-Agent").isNullOrBlank()) {
            reqBuilder.header("User-Agent", userAgent)
        }
        return chain.proceed(reqBuilder.build())
    }

    suspend fun resolveUsingWebView(
        url: String,
        referer: String? = null,
        method: String = "GET",
        requestCallBack: (Request) -> Boolean = { true }
    ): Pair<Request?, List<Request>> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent ?: USER_AGENT)
            .apply {
                if (!referer.isNullOrBlank()) header("Referer", referer)
                if (!method.equals("GET", ignoreCase = true)) {
                    method(method, ByteArray(0).toRequestBody(null))
                }
            }
            .build()
        return req to listOf(req)
    }

    suspend fun resolveUsingWebView(
        url: String,
        headers: Map<String, String> = emptyMap(),
        method: String = "GET",
        requestCallBack: (Request) -> Boolean = { true }
    ): Pair<Request?, List<Request>> {
        val req = Request.Builder()
            .url(url)
            .headers(headers.toHeaders())
            .apply {
                if (!headers.keys.any { it.equals("User-Agent", ignoreCase = true) }) {
                    header("User-Agent", userAgent ?: USER_AGENT)
                }
                if (!method.equals("GET", ignoreCase = true)) {
                    method(method, ByteArray(0).toRequestBody(null))
                }
            }
            .build()
        return req to listOf(req)
    }

    suspend fun resolveUsingWebView(
        request: Request,
        requestCallBack: (Request) -> Boolean = { true }
    ): Pair<Request?, List<Request>> = request to listOf(request)
}
