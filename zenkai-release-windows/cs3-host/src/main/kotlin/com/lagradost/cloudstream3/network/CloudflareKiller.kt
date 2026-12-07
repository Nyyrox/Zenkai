package com.lagradost.cloudstream3.network

import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.nicehttp.NiceResponse
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap

/**
 * Desktop JVM compatibility shim for CloudStream's CloudflareKiller.
 * Preserves public signatures without anti-bot challenge circumvention.
 */
class CloudflareKiller : Interceptor {
    val savedCookies: MutableMap<String, Map<String, String>> = ConcurrentHashMap()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
        if (original.header("User-Agent").isNullOrBlank()) {
            builder.header("User-Agent", USER_AGENT)
        }
        return chain.proceed(builder.build())
    }

    suspend fun bypassCloudflare(request: Request): NiceResponse? = null

    companion object {
        fun parseCookieMap(cookie: String): Map<String, String> =
            cookie.split(";")
                .map { it.trim() }
                .filter { it.contains("=") }
                .associate {
                    val idx = it.indexOf('=')
                    it.substring(0, idx).trim() to it.substring(idx + 1).trim()
                }

        suspend fun solveClearanceCookies(
            targetUrl: String,
            userAgent: String = USER_AGENT,
            forceRefresh: Boolean = false
        ): Map<String, String> = emptyMap()
    }
}
