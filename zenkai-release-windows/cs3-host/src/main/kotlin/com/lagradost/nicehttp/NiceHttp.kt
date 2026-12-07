package com.lagradost.nicehttp

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CompletionHandler
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dns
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
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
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
    val body: ResponseBody get() = okhttpResponse.body!!
    val code: Int get() = okhttpResponse.code
    val headers: Headers get() = okhttpResponse.headers
    val size: Long? by lazy {
        okhttpResponse.headers["content-length"]?.toLongOrNull()
            ?: okhttpResponse.body?.contentLength()?.takeIf { it >= 0L }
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
            OkioHelper.readLimited(okhttpResponse.body!!, MAX_TEXT_SIZE)
        }
    }

    val textLarge: String by lazy {
        synchronized(this) {
            if (consumedBody) {
                return@lazy text
            }
            consumedBody = true
            okhttpResponse.body!!.string().also { okhttpResponse.body?.closeQuietly() }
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
    val body = buildRequestBody(m, data, files, json, requestBody, responseParser, headers)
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
    responseParser: ResponseParser?,
    headers: Map<String, String> = emptyMap()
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
        val wantsJson = headers.entries.any { (k, v) ->
            k.equals("content-type", ignoreCase = true) && v.contains("application/json", ignoreCase = true)
        }
        if (wantsJson) {
            val jsonStr = responseParser?.writeValueAsString(data)
                ?: com.lagradost.cloudstream3.utils.AppUtils.toJson(data)
            return jsonStr.toRequestBody(RequestBodyTypes.JSON.toMediaTypeOrNull())
        }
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

        private object ZenkaiDohDns : Dns {
            private data class CachedEntry(
                val addresses: List<InetAddress>,
                val expiresAtMs: Long
            )

            private data class DohEndpoint(
                val name: String,
                val baseUrl: String
            )

            private val endpoints = listOf(
                DohEndpoint("cloudflare", "https://1.1.1.1/dns-query"),
                DohEndpoint("cloudflare-alt", "https://1.0.0.1/dns-query"),
                DohEndpoint("google", "https://8.8.8.8/resolve"),
                DohEndpoint("google-alt", "https://8.8.4.4/resolve"),
                DohEndpoint("quad9", "https://9.9.9.9:5053/dns-query")
            )

            private val cache = ConcurrentHashMap<String, CachedEntry>()
            private val cooldownUntilMs = ConcurrentHashMap<String, Long>()
            private val IPV4_LITERAL = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

            private val dohClient: OkHttpClient by lazy {
                OkHttpClient.Builder()
                    .dns(Dns.SYSTEM)
                    .connectTimeout(4, TimeUnit.SECONDS)
                    .readTimeout(5, TimeUnit.SECONDS)
                    .writeTimeout(5, TimeUnit.SECONDS)
                    .followRedirects(false)
                    .build()
            }

            private fun isIpLiteral(host: String): Boolean {
                return IPV4_LITERAL.matches(host) || host.contains(':')
            }

            private fun isLocalHostname(host: String): Boolean {
                val lower = host.lowercase()
                return lower == "localhost" ||
                    lower.endsWith(".local") ||
                    lower.endsWith(".internal") ||
                    lower.endsWith(".lan") ||
                    !lower.contains('.')
            }

            private fun isBlockedOrSinkhole(addr: InetAddress): Boolean {
                val ip = addr.hostAddress ?: return false
                // Common regional ISP DNS sinkholes / RFC1918 / loopback leaked for public hosts
                if (ip == "0.0.0.0" || ip == "::" || ip.startsWith("49.44.79.")) return true
                return addr.isAnyLocalAddress ||
                    addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isMulticastAddress
            }

            private fun queryEndpoint(endpoint: DohEndpoint, hostname: String, recordType: String): List<InetAddress> {
                val encodedHost = URLEncoder.encode(hostname, StandardCharsets.UTF_8.name())
                val req = Request.Builder()
                    .url("${endpoint.baseUrl}?name=$encodedHost&type=$recordType")
                    .header("Accept", "application/dns-json")
                    .header("User-Agent", "Zenkai-Desktop-DoH/1.0")
                    .get()
                    .build()

                dohClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IOException("DoH ${endpoint.name} HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return emptyList()
                    val json = JSONObject(body)
                    val status = json.optInt("Status", 0)
                    if (status != 0) {
                        // NXDOMAIN / NOERROR-empty is an authoritative answer, not a resolver outage
                        return emptyList()
                    }
                    val answers = json.optJSONArray("Answer") ?: return emptyList()
                    val desiredType = if (recordType == "A") 1 else 28
                    val out = mutableListOf<InetAddress>()
                    for (i in 0 until answers.length()) {
                        val ans = answers.optJSONObject(i) ?: continue
                        if (ans.optInt("type") != desiredType) continue
                        val data = ans.optString("data").trim()
                        if (data.isBlank()) continue
                        runCatching {
                            val parsed = InetAddress.getByName(data)
                            if (!isBlockedOrSinkhole(parsed)) {
                                out.add(parsed)
                            }
                        }
                    }
                    return out
                }
            }

            private fun resolveViaDoh(hostname: String): List<InetAddress> {
                val now = System.currentTimeMillis()
                for (endpoint in endpoints) {
                    val cooldown = cooldownUntilMs[endpoint.name] ?: 0L
                    if (now < cooldown) continue
                    try {
                        val ipv4 = queryEndpoint(endpoint, hostname, "A")
                        if (ipv4.isNotEmpty()) {
                            return ipv4
                        }
                        val ipv6 = queryEndpoint(endpoint, hostname, "AAAA")
                        if (ipv6.isNotEmpty()) {
                            return ipv6
                        }
                    } catch (_: IOException) {
                        cooldownUntilMs[endpoint.name] = now + 15_000L
                    } catch (_: Throwable) {
                        cooldownUntilMs[endpoint.name] = now + 15_000L
                    }
                }
                return emptyList()
            }

            override fun lookup(hostname: String): List<InetAddress> {
                val clean = hostname.trim().removePrefix("[").removeSuffix("]")
                if (clean.isEmpty()) throw UnknownHostException(hostname)
                if (isIpLiteral(clean) || isLocalHostname(clean)) {
                    return Dns.SYSTEM.lookup(clean)
                }

                val key = clean.lowercase()
                val now = System.currentTimeMillis()
                cache[key]?.let { entry ->
                    if (now < entry.expiresAtMs && entry.addresses.isNotEmpty()) {
                        return entry.addresses
                    }
                }

                val dohResolved = resolveViaDoh(key)
                if (dohResolved.isNotEmpty()) {
                    val ordered = dohResolved.sortedBy { if (it is Inet4Address) 0 else 1 }
                    cache[key] = CachedEntry(ordered, now + 5 * 60_000L)
                    return ordered
                }

                val sysResolved = Dns.SYSTEM.lookup(clean)
                val cleanSys = sysResolved.filterNot { isBlockedOrSinkhole(it) }
                if (cleanSys.isNotEmpty()) {
                    val ordered = cleanSys.sortedBy { if (it is Inet4Address) 0 else 1 }
                    cache[key] = CachedEntry(ordered, now + 60_000L)
                    return ordered
                }

                throw UnknownHostException("Blocked or unresolvable host: $hostname")
            }
        }

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .dns(ZenkaiDohDns)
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
