@file:Suppress("unused")
@file:JvmName("RequestsKt")

package eu.kanade.tachiyomi.network

import okhttp3.CacheControl
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.RequestBody

private val DEFAULT_CACHE_CONTROL = CacheControl.Builder().build()

fun GET(
    url: String,
    headers: Headers = Headers.Builder().build(),
    cache: CacheControl = DEFAULT_CACHE_CONTROL
): Request {
    return Request.Builder()
        .url(url)
        .headers(headers)
        .cacheControl(cache)
        .get()
        .build()
}

fun GET(
    url: HttpUrl,
    headers: Headers = Headers.Builder().build(),
    cache: CacheControl = DEFAULT_CACHE_CONTROL
): Request {
    return Request.Builder()
        .url(url)
        .headers(headers)
        .cacheControl(cache)
        .get()
        .build()
}

fun POST(
    url: String,
    headers: Headers = Headers.Builder().build(),
    body: RequestBody,
    cache: CacheControl = DEFAULT_CACHE_CONTROL
): Request {
    return Request.Builder()
        .url(url)
        .headers(headers)
        .cacheControl(cache)
        .post(body)
        .build()
}

fun POST(
    url: HttpUrl,
    headers: Headers = Headers.Builder().build(),
    body: RequestBody,
    cache: CacheControl = DEFAULT_CACHE_CONTROL
): Request {
    return Request.Builder()
        .url(url)
        .headers(headers)
        .cacheControl(cache)
        .post(body)
        .build()
}
