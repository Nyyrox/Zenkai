@file:Suppress("unused")

package eu.kanade.tachiyomi.network

import android.content.Context
import okhttp3.Headers
import okhttp3.OkHttpClient
import java.io.IOException

open class NetworkHelper(
    val context: Context,
    open val client: OkHttpClient,
    open val cloudflareClient: OkHttpClient = client
) {
    open val headers: Headers = Headers.Builder()
        .add("User-Agent", DEFAULT_USER_AGENT)
        .build()

    fun defaultUserAgentProvider(): String = DEFAULT_USER_AGENT

    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}

class HttpException(val code: Int) : IOException("HTTP error $code")
