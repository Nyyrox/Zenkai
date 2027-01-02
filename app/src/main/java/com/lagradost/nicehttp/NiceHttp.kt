package com.lagradost.nicehttp

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CompletionHandler
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.internal.closeQuietly
import okio.BufferedSource
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.reflect.KClass

interface ResponseParser {
    fun <T : Any> parse(text: String, kClass: KClass<T>): T
    fun <T : Any> parseSafe(text: String, kClass: KClass<T>): T?
    fun writeValueAsString(obj: Any): String
}

data class JsonAsString(val string: String)

object RequestBodyTypes {
    const val JSON = "application/json;charset=utf-8"
    const val TEXT = "text/plain;charset=utf-8"
}

data class NiceFile(
    val name: String,
    val fileName: String,
    val bytes: ByteArray? = null,
    val fileType: String? = null
)

fun Headers.getCookies(cookieKey: String): Map<String, String> {
    val cookieList = this.filter { it.first.equals(cookieKey, ignoreCase = true) }
    val out = linkedMapOf<String, String>()
    for ((_, raw) in cookieList) {
        val parts = if (cookieKey.equals("set-cookie", ignoreCase = true)) {
            listOf(raw.substringBefore(";"))
        } else {
            raw.split(";")
        }
        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            val idx = trimmed.indexOf('=')
            if (idx <= 0) continue
            val k = trimmed.substring(0, idx).trim()
            val v = trimmed.substring(idx + 1).trim()
            if (k.isNotEmpty()) out[k] = v
        }
    }
    return out
}

val Response.cookies: Map<String, String>
    get() = this.headers.getCookies("set-cookie")

val Request.cookies: Map<String, String>
    get() = this.headers.getCookies("Cookie")

private object OkioHelper {
    fun readLimited(body: ResponseBody, maxSize: Long): String {
        return try {
            val source: BufferedSource = body.source()
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = source.read(chunk)
                if (read == -1) break
                total += read
                if (total > maxSize) {
                    throw IllegalStateException(
                        "Called .text on a text file with size > $maxSize bytes; use .body or .textLarge instead"
                    )
                }
                buffer.write(chunk, 0, read)
            }
            val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
            String(buffer.toByteArray(), charset)
        } finally {
            body.closeQuietly()
        }
    }
}

class NiceResponse(
    val okhttpResponse: Response,
    val parser: ResponseParser? = null
) {
    companion object {
        const val MAX_TEXT_SIZE: Long = 5_000_000L // 5 MB
    }

    @Volatile
    private var consumedBody = false

    val url: String by lazy { okhttpResponse.request.url.toString() }
    val cookies: Map<String, String> by lazy { okhttpResponse.cookies }
    val body: ResponseBody get() = okhttpResponse.body
    val code: Int get() = okhttpResponse.code
    val headers: Headers get() = okhttpResponse.headers
    val size: Long? by lazy {
        okhttpResponse.headers["content-length"]?.toLongOrNull()
            ?: okhttpResponse.body.contentLength().takeIf { it >= 0L }
    }
    val isSuccessful: Boolean get() = okhttpResponse.isSuccessful

    val text: String by lazy {
        synchronized(this) {
            if (consumedBody) {
                return@lazy textLarge
            }
            consumedBody = true
            val contentLength = okhttpResponse.headers["content-length"]?.toLongOrNull()
            if (contentLength != null && contentLength > MAX_TEXT_SIZE) {
                throw IllegalStateException(
                    "Called .text on a text file with Content-Length > $MAX_TEXT_SIZE bytes; use .body/textLarge/documentLarge instead"
                )
            }
            OkioHelper.readLimited(okhttpResponse.body, MAX_TEXT_SIZE)
        }
    }

    val textLarge: String by lazy {
        synchronized(this) {
            if (consumedBody) {
                return@lazy text
            }
            consumedBody = true
            okhttpResponse.body.string().also { okhttpResponse.body.closeQuietly() }
        }
    }

    val document: Document by lazy { Jsoup.parse(text, url) }
    val documentLarge: Document by lazy { Jsoup.parse(textLarge, url) }

    inline fun <reified T : Any> parsed(): T = parser!!.parse(this.text, T::class)

    inline fun <reified T : Any> parsedSafe(): T? = try {
        parser?.parseSafe(this.text, T::class)
    } catch (e: Exception) {
        null
    }

    inline fun <reified T : Any> parsedLarge(): T = parser!!.parse(this.textLarge, T::class)

    inline fun <reified T : Any> parsedSafeLarge(): T? = try {
        parser?.parseSafe(this.textLarge, T::class)
    } catch (e: Exception) {
        null
    }

    fun header(name: String): String? = headers[name]

    override fun toString(): String = text
}

class ContinuationCallback(
    private val call: Call,
    private val continuation: CancellableContinuation<Response>
) : Callback, CompletionHandler {

    override fun onResponse(call: Call, response: Response) {
        if (continuation.isActive) {
            continuation.resume(response)
        } else {
            response.closeQuietly()
        }
    }

    override fun onFailure(call: Call, e: IOException) {
        if (!call.isCanceled() && continuation.isActive) {
            continuation.resumeWithException(e)
        }
    }

    override fun invoke(cause: Throwable?) {
        runCatching { call.cancel() }
    }
}

private class CacheInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val cacheControl = request.cacheControl.toString()
        return if (cacheControl.isNotBlank() && !cacheControl.contains("no-store", ignoreCase = true)) {
            response.newBuilder()
                .removeHeader("Pragma")
                .header("Cache-Control", cacheControl)
                .build()
        } else {
            response
        }
    }
}

fun OkHttpClient.Builder.ignoreAllSSLErrors(): OkHttpClient.Builder {
    val trustAll = arrayOf<TrustManager>(
        object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
    )
    val sslCtx = SSLContext.getInstance("TLS").apply {
        init(null, trustAll, SecureRandom())
    }
    return this
        .sslSocketFactory(sslCtx.socketFactory, trustAll[0] as X509TrustManager)
        .hostnameVerifier { _, _ -> true }
}

internal object SharedPluginCookieJar : CookieJar {
    private val jar = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val now = System.currentTimeMillis()
        cookies.forEach { cookie ->
            val bucketKey = cookie.domain.trimStart('.').lowercase().ifBlank { url.host.lowercase() }
            val list = jar.computeIfAbsent(bucketKey) { java.util.Collections.synchronizedList(mutableListOf()) }
            synchronized(list) {
                list.removeAll { it.expiresAt < now || (it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path) }
                if (cookie.expiresAt >= now && cookie.value.isNotEmpty()) {
                    list.add(cookie)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val matched = linkedMapOf<String, Cookie>()
        jar.entries.forEach { (_, list) ->
            synchronized(list) {
                list.removeAll { it.expiresAt < now }
                list.forEach { cookie ->
                    if (cookie.matches(url)) {
                        matched["${cookie.name}|${cookie.path}"] = cookie
                    }
                }
            }
        }
        return matched.values.toList()
    }
}

fun requestCreator(
    method: String,
    url: String,
    headers: Map<String, String> = emptyMap(),
    referer: String? = null,
    params: Map<String, String> = emptyMap(),
    cookies: Map<String, String> = emptyMap(),
    data: Map<String, String>? = null,
    files: List<NiceFile>? = null,
    json: Any? = null,
    requestBody: RequestBody? = null,
    cacheTime: Int? = null,
    cacheUnit: TimeUnit? = null,
    responseParser: ResponseParser? = null
): Request {
    val finalUrl = buildFinalUrl(url, params)
    val hdrBuilder = Headers.Builder()
    val mergedCookies = linkedMapOf<String, String>()
    headers.forEach { (k, v) ->
        if (k.equals("cookie", ignoreCase = true)) {
            v.split(";").forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    mergedCookies[part.substring(0, idx).trim()] = part.substring(idx + 1).trim()
                }
            }
        } else {
            hdrBuilder[k] = v
        }
    }
    mergedCookies.putAll(cookies)
    if (mergedCookies.isNotEmpty()) {
        hdrBuilder["Cookie"] = mergedCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }
    if (!referer.isNullOrBlank() && headers.keys.none { it.equals("referer", ignoreCase = true) }) {
        hdrBuilder["Referer"] = referer
    }

    val m = method.uppercase()
    val body = buildRequestBody(m, data, files, json, requestBody, responseParser)
    return Request.Builder()
        .url(finalUrl)
        .headers(hdrBuilder.build())
        .method(m, body)
        .apply {
            if (cacheTime != null && cacheTime > 0 && cacheUnit != null) {
                cacheControl(CacheControl.Builder().maxStale(cacheTime, cacheUnit).maxAge(cacheTime, cacheUnit).build())
            }
        }
        .build()
}

private fun buildFinalUrl(url: String, params: Map<String, String>): String {
    if (params.isEmpty()) return url
    val parsed = url.toHttpUrlOrNull() ?: return url
    val builder = parsed.newBuilder()
    params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
    return builder.build().toString()
}

private fun buildRequestBody(
    method: String,
    data: Map<String, String>?,
    files: List<NiceFile>?,
    json: Any?,
    requestBody: RequestBody?,
    responseParser: ResponseParser?
): RequestBody? {
    if (method == "GET" || method == "HEAD") return null
    if (requestBody != null) return requestBody
    if (!files.isNullOrEmpty()) {
        val mp = MultipartBody.Builder().setType(MultipartBody.FORM)
        data?.forEach { (k, v) -> mp.addFormDataPart(k, v) }
        files.forEach { f ->
            val mt = f.fileType?.toMediaTypeOrNull() ?: "application/octet-stream".toMediaTypeOrNull()
            val bytes = f.bytes ?: ByteArray(0)
            mp.addFormDataPart(f.name, f.fileName, bytes.toRequestBody(mt))
        }
        return mp.build()
    }
    if (json != null) {
        val jsonStr = when (json) {
            is JsonAsString -> json.string
            is String -> json
            else -> responseParser?.writeValueAsString(json) ?: json.toString()
        }
        val mt = (if (json is String) RequestBodyTypes.TEXT else RequestBodyTypes.JSON)
            .toMediaTypeOrNull()
        return jsonStr.toRequestBody(mt)
    }
    if (data != null) {
        val form = FormBody.Builder()
        data.forEach { (k, v) -> form.add(k, v) }
        return form.build()
    }
    return if (method == "POST" || method == "PUT" || method == "PATCH") {
        FormBody.Builder().build()
    } else {
        null
    }
}

open class Requests(
    var baseClient: OkHttpClient = defaultOkHttpClient(),
    var defaultHeaders: Map<String, String> = mapOf(
        "user-agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
    ),
    var defaultReferer: String? = null,
    var defaultData: Map<String, String> = emptyMap(),
    var defaultCookies: Map<String, String> = emptyMap(),
    var defaultCacheTime: Int = 0,
    var defaultCacheTimeUnit: TimeUnit = TimeUnit.MINUTES,
    var defaultTimeOut: Long = 0L,
    var responseParser: ResponseParser? = null
) {
    var interceptors: MutableList<Interceptor> = mutableListOf()

    companion object {
        suspend inline fun Call.await(): Response {
            return suspendCancellableCoroutine { continuation ->
                val callback = ContinuationCallback(this, continuation)
                enqueue(callback)
                continuation.invokeOnCancellation(callback)
            }
        }

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .dns(com.nyyrox.aniverse.player.ZenkaiPlayerEngine.dohDns)
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .cookieJar(SharedPluginCookieJar)
                .build()
        }
    }

    fun addInterceptor(interceptor: Interceptor) {
        interceptors.add(interceptor)
    }

    fun removeInterceptor(interceptor: Interceptor) {
        interceptors.remove(interceptor)
    }

    open suspend fun custom(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse {
        val clientBuilder = baseClient.newBuilder()
            .followRedirects(allowRedirects)
            .followSslRedirects(allowRedirects)
            .addNetworkInterceptor(CacheInterceptor())

        if (timeout > 0L) {
            clientBuilder
                .callTimeout(timeout, TimeUnit.SECONDS)
                .connectTimeout(timeout, TimeUnit.SECONDS)
                .writeTimeout(timeout, TimeUnit.SECONDS)
                .readTimeout(timeout, TimeUnit.SECONDS)
        }
        if (!verify) {
            clientBuilder.ignoreAllSSLErrors()
        }
        interceptors.forEach { clientBuilder.addInterceptor(it) }
        if (interceptor != null) {
            clientBuilder.addInterceptor(interceptor)
        }

        val request = requestCreator(
            method = method,
            url = url,
            headers = defaultHeaders + headers,
            referer = referer ?: defaultReferer,
            params = params,
            cookies = defaultCookies + cookies,
            data = data,
            files = files,
            json = json,
            requestBody = requestBody,
            cacheTime = cacheTime,
            cacheUnit = cacheUnit,
            responseParser = responseParser
        )

        val response = clientBuilder.build().newCall(request).await()
        return NiceResponse(response, responseParser)
    }

    suspend fun get(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "GET", url, headers, referer, params, cookies, null, null, null, null,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun post(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "POST", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun put(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "PUT", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun delete(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "DELETE", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun head(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "HEAD", url, headers, referer, params, cookies, null, null, null, null,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun patch(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "PATCH", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun options(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "OPTIONS", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )
}

class Session(client: OkHttpClient) : Requests() {
    init {
        this.baseClient = client
            .newBuilder()
            .cookieJar(CustomCookieJar())
            .build()
    }

    open inner class CustomCookieJar : CookieJar {
        var cookies = mapOf<String, Cookie>()

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            return cookies.values.filter { it.expiresAt >= now && it.matches(url) }
        }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            this.cookies += cookies.map { it.name to it }
        }
    }
}
