package com.lagradost.cloudstream3.network

import com.lagradost.cloudstream3.USER_AGENT
import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap

/**
 * Desktop JVM compatibility shim for DdosGuardKiller.
 * Preserves binary API signatures cleanly without anti-bot circumvention.
 */
class DdosGuardKiller(private val alwaysBypass: Boolean = false) : Interceptor {
    val savedCookies: MutableMap<String, Map<String, String>> = ConcurrentHashMap()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
        if (original.header("User-Agent").isNullOrBlank()) {
            builder.header("User-Agent", USER_AGENT)
        }
        return chain.proceed(builder.build())
    }
}
