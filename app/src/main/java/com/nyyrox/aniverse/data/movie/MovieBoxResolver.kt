package com.nyyrox.aniverse.data.movie

import android.content.Context
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.player.StreamProxyServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Arrays
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * Native MovieBox Stream Resolver for Android.
 * Runs directly on the device with zero dependency on external workers or shield barriers.
 * Implements HMAC-MD5 request signing, token bootstrap, TMDB-to-MovieBox matching,
 * multi-audio dub discovery (Hindi, Tamil, Telugu, Spanish, etc.), and 4K/1080p CDN stream extraction.
 */
object MovieBoxResolver {

    private const val TAG = "MovieBoxResolver"

    private const val SECRET_KEY_DEFAULT_B64 = "NzZpUmwwN3MweFNOOWpxbUVXQXQ3OUVCSlp1bElRSXNWNjRGWnIyTw=="
    private const val SECRET_KEY_ALT_B64 = "WHFuMm5uTzQxL0w5Mm8xaXVYaFNMSFRiWHZZNFo1Wlo2Mm04bVNMQQ=="
    private const val CLIENT_BUILD_SALT = "03d4b741632d136bc23e2de4c6adcdb7712f1980b619c183221801730bbd0410oneroom"
    private const val MODERN_USER_AGENT = "com.community.oneroom/50020132 (Linux; U; Android 14; en_IN; Pixel 8; Build/UD1A.230803.041; Cronet/145.0.7582.0)"
    private const val WEB_USER_AGENT = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Mobile Safari/537.36"
    private const val NATIVE_API_BASE = "https://api6.aoneroom.com"
    private const val MOBILE_CONFIG_URL = "$NATIVE_API_BASE/wefeed-mobile-bff/app/config"
    private const val BOOTSTRAP_HOST = "https://apig.inmoviebox.com"
    private const val BOOTSTRAP_URL = "$BOOTSTRAP_HOST/wefeed-mobile-bff/tab/ranking-list?tabId=0&categoryType=4516404531735022304&page=1&perPage=1"
    private const val H5_API_BASE = "https://h5-api.aoneroom.com"
    private const val H5_BOOTSTRAP_URL = "$H5_API_BASE/wefeed-h5api-bff/app/get-latest-app-pkgs?app_name=moviebox"
    private const val H5_WEB_BASE = "https://h5.aoneroom.com"
    private const val H5_WEB_MIRROR_BASE = "https://themovie.top"

    val LIVE_STREAM_HEADERS: Map<String, String> = mapOf(
        "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36",
        "Referer" to "https://moviebox.ph/",
        "Origin" to "https://moviebox.ph"
    )

    private const val HIGHLIGHT_PLACEHOLDER_TOKEN = "80da52722ee7de7a4303290af6783424.mp4"

    private val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .dns(com.nyyrox.aniverse.player.ZenkaiPlayerEngine.dohDns)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
        runCatching {
            val trustAll = arrayOf<javax.net.ssl.TrustManager>(
                object : javax.net.ssl.X509TrustManager {
                    override fun checkClientTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                    override fun checkServerTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                    override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
                }
            )
            val ssl = javax.net.ssl.SSLContext.getInstance("TLS").apply {
                init(null, trustAll, SecureRandom())
            }
            builder.sslSocketFactory(ssl.socketFactory, trustAll[0] as javax.net.ssl.X509TrustManager)
            builder.hostnameVerifier { _, _ -> true }
        }
        builder.build()
    }

    private data class MbHttpResponse(
        val code: Int,
        val headers: Map<String, List<String>>,
        val body: String
    )

    private fun executeHttp(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        bodyStr: String? = null,
        readTimeoutMs: Int = 7500
    ): MbHttpResponse {
        val upperMethod = method.uppercase()
        val mediaType = (headers.entries.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }?.value
            ?: "application/json").toMediaType()
        val reqBody = if (upperMethod == "POST" || upperMethod == "PUT") {
            (bodyStr ?: "").toByteArray(Charsets.UTF_8).toRequestBody(mediaType)
        } else null
        val req = Request.Builder()
            .url(url)
            .method(upperMethod, reqBody)
            .apply { headers.forEach { (k, v) -> if (v.isNotBlank()) header(k, v) } }
            .build()
        val callClient = if (readTimeoutMs == 7500) okHttpClient else okHttpClient.newBuilder()
            .readTimeout(readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .build()
        return callClient.newCall(req).execute().use { resp ->
            val map = linkedMapOf<String, MutableList<String>>()
            for (i in 0 until resp.headers.size) {
                val k = resp.headers.name(i).lowercase()
                map.getOrPut(k) { mutableListOf() }.add(resp.headers.value(i))
            }
            MbHttpResponse(resp.code, map, resp.body.string())
        }
    }

    internal fun extractTokenFromResponseHeaders(headers: Map<String, List<String>>): String? {
        val xUser = headers["x-user"]?.firstOrNull()
        val fromHeaderJson = xUser?.let { raw ->
            runCatching { JSONObject(raw).optString("token") }.getOrNull()
        }?.takeIf { it.isNotBlank() }
        if (fromHeaderJson != null) return fromHeaderJson

        val cookies = headers["set-cookie"].orEmpty()
        for (c in cookies) {
            val m = Regex("""(?:^|[;\s])token=([^;\s]+)""").find(c)
            val tok = m?.groupValues?.get(1)?.trim()
            if (!tok.isNullOrBlank()) return tok
        }
        return null
    }

    private val WEB_DOMAINS = listOf(
        "https://123moviesfree.club",
        "https://fmoviesunblocked.net",
        "https://sflix.film",
        "https://movieboxonline.net"
    )

    private val VALID_DUB_REGEX = Regex("hindi|\\bhin\\b|tamil|\\btam\\b|telugu|\\btel\\b|kannada|\\bkan\\b|malayalam|\\bmal\\b|bengali|bangla|\\bben\\b|marathi|punjabi|english|\\beng\\b|spanish|esla|\\bspa\\b|\\besp\\b|portuguese|ptbr|\\bpor\\b|french|\\bfre\\b|\\bfra\\b|german|\\bger\\b|italian|\\bita\\b|russian|\\brus\\b|japanese|\\bjpn\\b|\\bjap\\b|korean|\\bkor\\b|chinese|mandarin|cantonese|\\bchi\\b|arabic|\\bara\\b|turkish|\\btur\\b|thai|\\btha\\b|indonesian|bahasa|\\bind\\b|vietnamese|\\bvie\\b|tagalog|filipino|\\bfil\\b|\\btgl\\b|dub|dual\\s*audio|multi\\s*audio|original", RegexOption.IGNORE_CASE)
    private val IGNORE_TAG_REGEX = Regex("spoilers?|cameos?|full\\s*movie|clips?|trailers?|teasers?|scenes?|review|bts|behind\\s*the\\s*scenes", RegexOption.IGNORE_CASE)
    private val BRACKET_GROUP_REGEX = Regex("""\[([^\[\]]+)\]|\{([^{}]+)\}|\(([^()]+)\)""")
    private val DUB_LANG_MAP = linkedMapOf(
        "eng" to "English", "english" to "English",
        "hin" to "Hindi", "hindi" to "Hindi",
        "tam" to "Tamil", "tamil" to "Tamil",
        "tel" to "Telugu", "telugu" to "Telugu",
        "mal" to "Malayalam", "malayalam" to "Malayalam",
        "kan" to "Kannada", "kannada" to "Kannada",
        "ben" to "Bengali", "bengali" to "Bengali", "bangla" to "Bengali",
        "mar" to "Marathi", "marathi" to "Marathi",
        "pun" to "Punjabi", "punjabi" to "Punjabi",
        "kor" to "Korean", "korean" to "Korean",
        "jpn" to "Japanese", "jap" to "Japanese", "japanese" to "Japanese",
        "chi" to "Chinese", "chinese" to "Chinese", "mandarin" to "Mandarin", "cantonese" to "Cantonese",
        "spa" to "Spanish", "esp" to "Spanish", "esla" to "Spanish", "spanish" to "Spanish",
        "por" to "Portuguese", "ptbr" to "Portuguese", "portuguese" to "Portuguese",
        "fre" to "French", "fra" to "French", "french" to "French",
        "ger" to "German", "deu" to "German", "german" to "German",
        "ita" to "Italian", "italian" to "Italian",
        "rus" to "Russian", "russian" to "Russian",
        "ara" to "Arabic", "arabic" to "Arabic",
        "tur" to "Turkish", "turkish" to "Turkish",
        "tha" to "Thai", "thai" to "Thai",
        "ind" to "Indonesian", "bahasa" to "Indonesian", "indonesian" to "Indonesian",
        "vie" to "Vietnamese", "vietnamese" to "Vietnamese",
        "fil" to "Filipino", "tgl" to "Filipino", "tagalog" to "Filipino", "filipino" to "Filipino",
        "dual audio" to "Dual Audio", "dual" to "Dual Audio",
        "multi audio" to "Multi Audio", "multi" to "Multi Audio",
        "original" to "Original", "orig" to "Original"
    )

    internal fun extractMovieBoxDubLabels(title: String): List<String> {
        if (title.isBlank()) return emptyList()
        val labels = mutableListOf<String>()
        for (match in BRACKET_GROUP_REGEX.findAll(title)) {
            val rawGroup = (match.groupValues[1].ifBlank { match.groupValues[2] }.ifBlank { match.groupValues[3] }).trim()
            if (rawGroup.isBlank() || IGNORE_TAG_REGEX.containsMatchIn(rawGroup)) continue
            val lowerGroup = rawGroup.lowercase().replace(Regex("\\s+"), " ")
            if (lowerGroup == "sub" || lowerGroup == "subbed" || lowerGroup == "eng sub" || lowerGroup == "english sub" || lowerGroup == "esub") {
                if ("Eng Sub" !in labels) labels.add("Eng Sub")
                continue
            }
            if (!VALID_DUB_REGEX.containsMatchIn(lowerGroup)) continue
            val cleanedGroup = lowerGroup.replace(Regex("\\bdub(bed)?\\b"), "").replace(Regex("\\s+"), " ").trim()
            val mappedDirect = DUB_LANG_MAP[cleanedGroup]
            if (mappedDirect != null) {
                if (mappedDirect !in labels) labels.add(mappedDirect)
                continue
            }
            for (part in cleanedGroup.split(Regex("""\s*[-+/&|,]\s*"""))) {
                val p = part.trim()
                if (p.isBlank()) continue
                val mapped = DUB_LANG_MAP[p]
                if (mapped != null && mapped !in labels) {
                    labels.add(mapped)
                }
            }
        }
        return labels
    }

    internal fun formatDubOptionLabel(labels: List<String>, fallbackRaw: String = ""): String {
        if (labels.isNotEmpty()) {
            val joined = labels.joinToString(" / ")
            return when {
                labels.size == 1 && (labels[0] == "Original" || labels[0] == "Dual Audio" || labels[0] == "Multi Audio" || labels[0] == "Eng Sub") -> labels[0]
                joined.contains("dub", ignoreCase = true) || joined.contains("audio", ignoreCase = true) -> joined
                else -> "$joined Dub"
            }
        }
        val clean = fallbackRaw.trim()
        if (clean.isBlank()) return "Original"
        val lower = clean.lowercase()
        val mapped = DUB_LANG_MAP[lower.replace(Regex("\\bdub(bed)?\\b"), "").trim()]
        return when {
            mapped != null -> formatDubOptionLabel(listOf(mapped))
            lower.startsWith("esla") -> "Spanish Dub"
            lower.startsWith("ptbr") -> "Portuguese Dub"
            !lower.contains("dub") && !lower.contains("audio") -> "${clean.replaceFirstChar { it.uppercase() }} Dub"
            else -> clean.replaceFirstChar { it.uppercase() }
        }
    }

    @Volatile
    private var cachedToken: String? = null
    @Volatile
    private var tokenExpiresAt: Long = 0L
    @Volatile
    private var cachedH5Token: String? = null
    @Volatile
    private var h5TokenExpiresAt: Long = 0L
    @Volatile
    private var deviceId: String? = null
    private val captionCache = java.util.concurrent.ConcurrentHashMap<String, List<MovieSubtitle>>()

    private fun getDeviceId(): String {
        var id = deviceId
        if (id == null) {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            val sb = StringBuilder()
            for (b in bytes) {
                sb.append(String.format("%02x", b.toInt() and 0xFF))
            }
            id = sb.toString()
            deviceId = id
        }
        return id
    }

    private fun md5Hex(data: ByteArray): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(data)
        val sb = StringBuilder()
        for (b in digest) {
            sb.append(String.format("%02x", b.toInt() and 0xFF))
        }
        return sb.toString()
    }

    private fun hmacMd5Base64(key: ByteArray, data: String): String {
        val mac = Mac.getInstance("HmacMD5")
        val secretKey = SecretKeySpec(key, "HmacMD5")
        mac.init(secretKey)
        val hash = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    private fun getSecretBytes(useAlt: Boolean = false): ByteArray {
        val outer = if (useAlt) SECRET_KEY_ALT_B64 else SECRET_KEY_DEFAULT_B64
        val innerBytes = Base64.decode(outer, Base64.DEFAULT)
        val innerStr = String(innerBytes, Charsets.UTF_8)
        return Base64.decode(innerStr, Base64.DEFAULT)
    }

    private fun generateXClientToken(ts: Long): String {
        val tsStr = ts.toString()
        val reversed = tsStr.reversed()
        val hash = md5Hex(reversed.toByteArray(Charsets.UTF_8))
        return "$tsStr,$hash"
    }

    private fun generateXClientBuild(ts: Long): String {
        val tsSec = ts / 1000L
        val rand = SecureRandom().nextInt(1000)
        val base = String.format(java.util.Locale.US, "%d%06d%d", tsSec, 0, rand)
        val hash = md5Hex((CLIENT_BUILD_SALT + base).toByteArray(Charsets.UTF_8))
        return "$base.$hash"
    }

    private fun generateClientInfo(devId: String): String {
        return """{"package_name":"com.community.oneroom","version_name":"4.0.03.1028.03","version_code":50020132,"os":"android","os_version":"14","device_id":"$devId","install_store":"gp","gaid":"1b2212c1-dadf-43c3-a0c8-bd6ce48ae22d","brand":"Google","model":"Pixel 8","system_language":"en","net":"NETWORK_WIFI","region":"IN","timezone":"Asia/Calcutta","sp_code":""}"""
    }

    private fun buildCanonicalString(
        method: String,
        accept: String,
        contentType: String,
        urlStr: String,
        body: String?,
        ts: Long
    ): String {
        val uri = URI(urlStr)
        val path = if (uri.rawPath.isNullOrEmpty()) "/" else uri.rawPath
        var canonicalUrl = path
        val rawQuery = uri.rawQuery
        if (!rawQuery.isNullOrBlank()) {
            val qParts = rawQuery.split("&").toTypedArray()
            Arrays.sort(qParts)
            canonicalUrl = "$path?${qParts.joinToString("&")}"
        }

        var bodyLength = ""
        var bodyHash = ""
        if (!body.isNullOrEmpty()) {
            val bodyBytes = body.toByteArray(Charsets.UTF_8)
            bodyLength = bodyBytes.size.toString()
            val sliceLen = Math.min(bodyBytes.size, 102400)
            bodyHash = md5Hex(bodyBytes.copyOfRange(0, sliceLen))
        }

        return listOf(
            method.uppercase(),
            accept,
            contentType,
            bodyLength,
            ts.toString(),
            bodyHash,
            canonicalUrl
        ).joinToString("\n")
    }

    private fun generateXTrSignature(
        method: String,
        accept: String,
        contentType: String,
        urlStr: String,
        body: String?,
        ts: Long,
        useAlt: Boolean = false
    ): String {
        val canonical = buildCanonicalString(method, accept, contentType, urlStr, body, ts)
        val key = getSecretBytes(useAlt)
        val sigB64 = hmacMd5Base64(key, canonical)
        return "$ts|2|$sigB64"
    }

    private fun buildAuthHeaders(
        method: String,
        urlStr: String,
        body: String? = null,
        token: String? = null,
        devId: String? = null
    ): Map<String, String> {
        val ts = System.currentTimeMillis()
        val effectiveDevId = devId ?: getDeviceId()
        val accept = "application/json"
        val contentType = if (body != null) "application/json" else ""

        val headers = mutableMapOf(
            "Accept" to accept,
            "User-Agent" to MODERN_USER_AGENT,
            "x-client-info" to generateClientInfo(effectiveDevId),
            "x-client-status" to "0",
            "x-client-token" to generateXClientToken(ts),
            "X-Client-Build" to generateXClientBuild(ts),
            "x-device-id" to effectiveDevId,
            "x-request-lang" to "en",
            "x-source" to "moviebox",
            "x-tr-signature" to generateXTrSignature(method, accept, contentType, urlStr, body, ts)
        )

        if (contentType.isNotEmpty()) headers["Content-Type"] = contentType
        if (!token.isNullOrEmpty()) headers["authorization"] = "Bearer $token"

        return headers
    }

    private suspend fun bootstrapToken(): String = withContext(Dispatchers.IO) {
        val cur = cachedToken
        if (!cur.isNullOrEmpty() && System.currentTimeMillis() < tokenExpiresAt) {
            return@withContext cur
        }

        val devId = getDeviceId()
        var resolvedToken: String? = null
        var lastError: Throwable? = null

        for (url in listOf(MOBILE_CONFIG_URL, BOOTSTRAP_URL)) {
            val tok = withTimeoutOrNull(4500L) {
                runCatching {
                    val headers = buildAuthHeaders("GET", url, null, null, devId)
                    val resp = executeHttp("GET", url, headers = headers, readTimeoutMs = 4500)
                    if (resp.code in 200..299) {
                        extractTokenFromResponseHeaders(resp.headers)
                    } else null
                }.onFailure { lastError = it }.getOrNull()
            }
            if (!tok.isNullOrBlank()) {
                resolvedToken = tok
                break
            }
        }

        val finalToken = resolvedToken
            ?: throw IllegalStateException("MovieBox bootstrap failed: ${lastError?.message ?: "empty x-user token"}")

        cachedToken = finalToken
        tokenExpiresAt = System.currentTimeMillis() + (2 * 3600 * 1000L)
        Log.d(TAG, "MovieBox mobile token bootstrapped successfully: ${finalToken.take(15)}...")
        finalToken
    }

    /**
     * Public entrypoint to pre-warm or retrieve the active MovieBox token.
     */
    suspend fun ensureTokenBootstrapped(): String = bootstrapToken()

    private suspend fun apiRequest(
        method: String,
        pathOrUrl: String,
        bodyStr: String? = null,
        retryCount: Int = 0
    ): JSONObject = withContext(Dispatchers.IO) {
        val fullUrl = if (pathOrUrl.startsWith("http")) pathOrUrl else "$NATIVE_API_BASE$pathOrUrl"
        val token = bootstrapToken()
        val headers = buildAuthHeaders(method, fullUrl, bodyStr, token, getDeviceId())

        val resp = executeHttp(method, fullUrl, headers = headers, bodyStr = bodyStr, readTimeoutMs = 8000)
        if (retryCount == 0 && (resp.code == 401 || resp.code == 441 || resp.code == 407)) {
            cachedToken = null
            Log.w(TAG, "MovieBox API returned HTTP ${resp.code}, retrying once with fresh bootstrap token")
            return@withContext apiRequest(method, pathOrUrl, bodyStr, retryCount + 1)
        }

        val text = resp.body.ifBlank { "{}" }
        runCatching { JSONObject(text) }.getOrDefault(JSONObject())
    }

    private data class MbCandidate(
        val subjectId: String,
        val title: String,
        val type: String, // "movie" or "tv"
        val releaseDate: String?,
        val detailPath: String,
        val posterUrl: String = ""
    )

    private suspend fun searchMovieBox(query: String): List<MbCandidate> = withContext(Dispatchers.IO) {
        val escaped = query.replace("\"", "\\\"").trim()
        val body = """{"keyword":"$escaped","page":1,"perPage":15}"""

        val res = apiRequest("POST", "/wefeed-mobile-bff/subject-api/search", body)
        val data = res.optJSONObject("data")
        val items = data?.optJSONArray("items") ?: data?.optJSONArray("list") ?: JSONArray()

        val list = mutableListOf<MbCandidate>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val sub = item.optJSONObject("subject") ?: item
            val subId = sub.optString("subjectId")
            val subTitle = sub.optString("title")
            val subType = if (sub.optInt("subjectType", 1) == 1) "movie" else "tv"
            val relDate = sub.optString("releaseDate")
            val detailUrl = sub.optString("detailUrl").ifBlank { item.optString("detailUrl") }
            val detailPath = sub.optString("detailPath").ifBlank { detailUrl.substringAfterLast("/", "") }
            val coverUrl = sub.optJSONObject("cover")?.optString("url").orEmpty()
                .ifBlank { item.optJSONObject("cover")?.optString("url").orEmpty() }

            if (subId.isNotBlank() && subTitle.isNotBlank()) {
                list.add(
                    MbCandidate(
                        subjectId = subId,
                        title = subTitle,
                        type = subType,
                        releaseDate = relDate.takeIf { it.isNotBlank() },
                        detailPath = detailPath,
                        posterUrl = coverUrl
                    )
                )
            }
        }
        list
    }

    private suspend fun bootstrapH5Token(forceRefresh: Boolean = false): String? = withContext(Dispatchers.IO) {
        val cur = cachedH5Token
        if (!forceRefresh && !cur.isNullOrEmpty() && System.currentTimeMillis() < h5TokenExpiresAt) {
            return@withContext cur
        }
        val bootstrapUrls = listOf(
            H5_BOOTSTRAP_URL,
            "$H5_WEB_MIRROR_BASE/wefeed-h5api-bff/app/get-latest-app-pkgs?app_name=moviebox"
        )
        for (url in bootstrapUrls) {
            val tok = runCatching {
                val resp = executeHttp(
                    method = "GET",
                    url = url,
                    headers = mapOf(
                        "User-Agent" to WEB_USER_AGENT,
                        "Accept" to "application/json"
                    ),
                    readTimeoutMs = 5500
                )
                if (resp.code in 200..299) extractTokenFromResponseHeaders(resp.headers) else null
            }.getOrNull()
            if (!tok.isNullOrBlank()) {
                cachedH5Token = tok
                h5TokenExpiresAt = System.currentTimeMillis() + (2 * 3600 * 1000L)
                return@withContext tok
            }
        }
        null
    }

    private suspend fun searchMovieBoxH5(query: String, targetType: String): List<MbCandidate> = withContext(Dispatchers.IO) {
        val tok = bootstrapH5Token() ?: return@withContext emptyList()
        val escaped = query.replace("\"", "\\\"").trim()
        val isTvTarget = targetType.equals("tv", ignoreCase = true) || targetType.equals("series", ignoreCase = true)
        val subjectType = if (isTvTarget) 2 else 1
        suspend fun runSearchOnBase(apiBase: String, sType: Int, authToken: String): Pair<Int, List<MbCandidate>> {
            val payload = """{"keyword":"$escaped","page":1,"perPage":30,"subjectType":$sType}"""
            val resp = executeHttp(
                method = "POST",
                url = "$apiBase/wefeed-h5api-bff/subject/search",
                headers = mapOf(
                    "User-Agent" to WEB_USER_AGENT,
                    "Accept" to "application/json",
                    "Accept-Language" to "en-US,en;q=0.5",
                    "Content-Type" to "application/json",
                    "Referer" to "$apiBase/",
                    "X-Client-Info" to """{"timezone":"Africa/Nairobi"}""",
                    "Authorization" to "Bearer $authToken",
                    "Cookie" to "token=$authToken"
                ),
                bodyStr = payload,
                readTimeoutMs = 6500
            )
            if (resp.code !in 200..299) return resp.code to emptyList()
            val root = runCatching { JSONObject(resp.body) }.getOrNull() ?: return resp.code to emptyList()
            val dataObj = root.optJSONObject("data")?.let { d -> d.optJSONObject("data") ?: d }
            val items = dataObj?.optJSONArray("items") ?: JSONArray()
            val out = mutableListOf<MbCandidate>()
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val sub = item.optJSONObject("subject") ?: item
                val subId = sub.optString("subjectId")
                val subTitle = sub.optString("title")
                val subType = if (sub.optInt("subjectType", subjectType) == 1) "movie" else "tv"
                val relDate = sub.optString("releaseDate")
                val detailPath = sub.optString("detailPath")
                    .ifBlank { sub.optString("detailUrl").substringAfterLast("/", "") }
                    .ifBlank { item.optString("detailPath") }
                val coverUrl = sub.optJSONObject("cover")?.optString("url").orEmpty()
                    .ifBlank { item.optJSONObject("cover")?.optString("url").orEmpty() }
                if (subId.isNotBlank() && subTitle.isNotBlank()) {
                    out.add(MbCandidate(subId, subTitle, subType, relDate.takeIf { it.isNotBlank() }, detailPath, coverUrl))
                }
            }
            return resp.code to out
        }

        suspend fun runSearchAcrossMirrors(sType: Int): List<MbCandidate> {
            var activeTok = tok
            for (base in listOf(H5_API_BASE, H5_WEB_MIRROR_BASE)) {
                val (code, hits) = runCatching { runSearchOnBase(base, sType, activeTok) }.getOrDefault(0 to emptyList())
                if (hits.isNotEmpty()) return hits
                if (code == 400 || code == 401) {
                    val refreshed = bootstrapH5Token(forceRefresh = true)
                    if (!refreshed.isNullOrBlank() && refreshed != activeTok) {
                        activeTok = refreshed
                        val (_, retryHits) = runCatching { runSearchOnBase(base, sType, activeTok) }.getOrDefault(0 to emptyList())
                        if (retryHits.isNotEmpty()) return retryHits
                    }
                }
            }
            return emptyList()
        }

        val first = runSearchAcrossMirrors(subjectType)
        first.ifEmpty { runSearchAcrossMirrors(0) }
    }

    private suspend fun fetchH5DetailPath(subjectId: String): String = withContext(Dispatchers.IO) {
        for (base in listOf(H5_WEB_MIRROR_BASE, H5_API_BASE, H5_WEB_BASE)) {
            val path = runCatching {
                val resp = executeHttp(
                    method = "GET",
                    url = "$base/wefeed-h5-bff/web/post/list/subject?id=$subjectId",
                    headers = mapOf(
                        "User-Agent" to WEB_USER_AGENT,
                        "Accept" to "application/json"
                    ),
                    readTimeoutMs = 4500
                )
                if (resp.code !in 200..299 || resp.body.isBlank()) return@runCatching ""
                val items = JSONObject(resp.body).optJSONObject("data")?.optJSONArray("items") ?: return@runCatching ""
                items.optJSONObject(0)?.optJSONObject("subject")?.optString("detailPath", "").orEmpty()
            }.getOrDefault("")
            if (path.isNotBlank()) return@withContext path
        }
        ""
    }

    private data class MbDetails(
        val subjectId: String,
        val title: String,
        val detailPath: String,
        val resourceDetectors: JSONArray,
        val dubs: List<Pair<String, String>> // (subjectId, label)
    )

    private suspend fun getMovieBoxDetails(subjectId: String): MbDetails = withContext(Dispatchers.IO) {
        val res = apiRequest("GET", "/wefeed-mobile-bff/subject-api/get?subjectId=$subjectId")
        val data = res.optJSONObject("data") ?: JSONObject()
        val title = data.optString("title")
        val detailUrl = data.optString("detailUrl")
        val detailPath = detailUrl.substringAfterLast("/", "")
        val detectors = data.optJSONArray("resourceDetectors") ?: JSONArray()

        val dubs = mutableListOf<Pair<String, String>>()
        val dubsArr = data.optJSONArray("dubs")
        if (dubsArr != null) {
            for (i in 0 until dubsArr.length()) {
                val d = dubsArr.optJSONObject(i) ?: continue
                val dId = d.optString("subjectId")
                val dName = d.optString("lanName").ifBlank { d.optString("language") }
                if (dId.isNotBlank()) {
                    val extracted = extractMovieBoxDubLabels("[$dName]")
                    val cleanLabel = formatDubOptionLabel(extracted, dName)
                    dubs.add(dId to cleanLabel)
                }
            }
        }

        MbDetails(
            subjectId = subjectId,
            title = title,
            detailPath = detailPath,
            resourceDetectors = detectors,
            dubs = dubs
        )
    }

    private fun isFakeStream(url: String, duration: Double, size: Long): Boolean {
        if (url.isBlank()) return true
        val low = url.lowercase()
        if (low.contains("80da52722ee7de7a") ||
            low.contains("b164fbfb4347792950bdfbfb563d39d9") ||
            low.contains("/other/2026/10/10/")) return true
        if (low.contains("fzmovies") || low.contains("ailok.pe") || low.contains(".cms") || low.contains("fake")) return true
        // Any short clip under 30s (regardless of file size) is an update-notification / placeholder video
        if (duration in 1.0..30.0) return true
        return false
    }

    private fun formatSize(bytes: Long): String? {
        if (bytes <= 0) return null
        return if (bytes >= 1024L * 1024L * 1024L) {
            String.format("%.1f GB", bytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
        } else {
            String.format("%d MB", bytes / (1024 * 1024))
        }
    }

    fun normalizeTitle(t: String?): String {
        if (t.isNullOrBlank()) return ""
        return Normalizer.normalize(t, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .lowercase()
            .replace(Regex("\\[.*?\\]|\\{.*?\\}|\\(.*?\\)"), "")
            .replace(Regex("\\b(part|episode|season)\\s+ii\\b"), "$1 2")
            .replace(Regex("\\b(part|episode|season)\\s+iii\\b"), "$1 3")
            .replace(Regex("\\b(part|episode|season)\\s+iv\\b"), "$1 4")
            .replace(Regex("\\b(part|episode|season)\\s+v\\b"), "$1 5")
            .replace(Regex("\\bii\\b"), "2")
            .replace(Regex("\\biii\\b"), "3")
            .replace(Regex("\\biv\\b"), "4")
            .replace(Regex("\\bv\\b"), "5")
            .replace("&", "and")
            .replace(Regex("[^a-z0-9]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun parseExtCaptionsArray(
        arr: JSONArray?,
        out: MutableList<MovieSubtitle>,
        seenUrls: MutableSet<String>
    ) {
        if (arr == null || arr.length() == 0) return
        val perLangCount = mutableMapOf<String, Int>()
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            val url = c.optString("url").ifBlank { c.optString("file") }.trim()
            if (url.isBlank() || !seenUrls.add(url)) continue
            val lan = c.optString("lan").ifBlank { c.optString("language") }.trim()
            val lanName = c.optString("lanName").ifBlank { c.optString("label") }.trim()
            val normLang = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(
                lan.ifBlank { lanName }.ifBlank { "English" }
            )
            val idx = (perLangCount[normLang] ?: 0) + 1
            perLangCount[normLang] = idx
            val displayLabel = when {
                lanName.isNotBlank() && !lanName.equals(normLang, ignoreCase = true) -> "$normLang ($lanName)"
                idx > 1 -> "$normLang #$idx"
                else -> normLang
            }
            val subId = c.optString("id").takeIf { it.isNotBlank() } ?: "mb_${url.hashCode().toUInt().toString(16)}_$i"
            out.add(
                MovieSubtitle(
                    id = "mb_${subId}_${url.hashCode().toUInt().toString(16)}",
                    label = displayLabel,
                    language = normLang,
                    url = url,
                    source = "MovieBox"
                )
            )
        }
    }

    private suspend fun fetchMovieBoxCaptions(
        domain: String,
        subjectId: String,
        streamId: String,
        format: String,
        detailPath: String,
        token: String
    ): List<MovieSubtitle> = withContext(Dispatchers.IO) {
        if (streamId.isBlank() || subjectId.isBlank()) return@withContext emptyList()
        val list = mutableListOf<MovieSubtitle>()
        val seenUrls = mutableSetOf<String>()
        try {
            val encFormat = java.net.URLEncoder.encode(format.ifBlank { "MP4" }, "UTF-8")
            val primaryDomain = domain.trimEnd('/')
            val altDomain = if (primaryDomain.contains("aoneroom", ignoreCase = true)) H5_WEB_MIRROR_BASE else H5_API_BASE
            for (baseDomain in listOf(primaryDomain, altDomain).distinct()) {
                val capUrl = "$baseDomain/wefeed-h5api-bff/subject/caption?format=$encFormat&id=$streamId&subjectId=$subjectId"
                val refDomain = if (baseDomain.contains("aoneroom", ignoreCase = true)) H5_WEB_MIRROR_BASE else baseDomain
                val refUrl = if (detailPath.isNotBlank()) "$refDomain/movies/$detailPath" else "$refDomain/"
                val hdrs = linkedMapOf(
                    "User-Agent" to WEB_USER_AGENT,
                    "Referer" to refUrl,
                    "Accept" to "application/json",
                    "x-client-info" to """{"timezone":"Asia/Calcutta"}""",
                    "x-request-lang" to "en",
                    "x-source" to "moviebox"
                )
                if (token.isNotBlank()) {
                    hdrs["Authorization"] = "Bearer $token"
                    hdrs["Cookie"] = "token=$token"
                }
                val resp = executeHttp("GET", capUrl, headers = hdrs, readTimeoutMs = 5500)
                if (resp.code in 200..299 && resp.body.trimStart().startsWith("{")) {
                    val dataObj = JSONObject(resp.body).optJSONObject("data")
                    parseExtCaptionsArray(
                        dataObj?.optJSONArray("captions") ?: dataObj?.optJSONArray("subtitles"),
                        list,
                        seenUrls
                    )
                    if (list.isNotEmpty()) break
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "MovieBox caption fetch error: ${e.message}")
        }
        list
    }

    /**
     * Fetches MovieBox captions directly for download pre-scan or player subtitle modal.
     */
    suspend fun fetchSubtitlesOnly(
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        year: String? = null,
        dubId: String? = null
    ): List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack> = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) "tv" else "movie"
        val cacheKey = "$tmdbId:$targetType:$season:$episode:${dubId.orEmpty()}"
        val subs = captionCache[cacheKey] ?: try {
            resolveStream(
                tmdbId = tmdbId,
                type = targetType,
                season = season,
                episode = episode,
                title = title,
                year = year,
                dubId = dubId
            ).subtitles
        } catch (_: Exception) {
            emptyList()
        }
        subs.mapIndexed { idx, s ->
            com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                id = s.id,
                label = s.label,
                language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(s.language),
                url = s.url,
                isDefault = s.language.equals("English", ignoreCase = true) && idx == 0,
                source = "MovieBox"
            )
        }
    }

    suspend fun searchManualCandidates(
        query: String,
        type: String = "movie"
    ): List<MovieManualCandidate> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val targetType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) "tv" else "movie"
        coroutineScope {
            val nativeDef = async { runCatching { withTimeoutOrNull(7000L) { searchMovieBox(clean) }.orEmpty() }.getOrDefault(emptyList()) }
            val h5Def = async { runCatching { withTimeoutOrNull(7000L) { searchMovieBoxH5(clean, targetType) }.orEmpty() }.getOrDefault(emptyList()) }
            (nativeDef.await() + h5Def.await())
                .distinctBy { it.subjectId }
                .take(15)
                .map { cand ->
                    MovieManualCandidate(
                        id = cand.subjectId,
                        title = cand.title.trim(),
                        url = cand.detailPath.orEmpty(),
                        year = cand.releaseDate?.take(4)?.toIntOrNull(),
                        type = if (cand.type == "tv") "tv" else "movie",
                        posterUrl = cand.posterUrl,
                        sourceServerId = "moviebox"
                    )
                }
        }
    }

    /**
     * Resolves MovieBox stream directly using native Android cryptographic authentication.
     */
    suspend fun resolveStream(
        tmdbId: Int,
        type: String, // "movie" or "tv"
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        year: String? = null,
        dubId: String? = null,
        overrideSubjectId: String? = null,
        overrideDetailPath: String? = null
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        var callerTitle = title?.trim().orEmpty()
        var resolvedTitle = callerTitle
        var resolvedYear = year?.trim()?.take(4).orEmpty()
        var originalTitle = ""
        var expectedRuntimeSec = 0.0
        val altTitles = mutableListOf<String>()
        val targetType = if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) "tv" else "movie"

        // 1. Fetch canonical TMDB title, premiere year & alternate titles whenever tmdbId > 0
        // (essential for anime sequel/Romaji titles like "Solo Leveling Season 2 -Arise from the Shadow-")
        if (tmdbId > 0) {
            try {
                val tmdbRes = TmdbRepository.executeTmdbGet("/$targetType/$tmdbId", "language=en-US&append_to_response=alternative_titles")
                if (!tmdbRes.isNullOrBlank()) {
                    val root = JSONObject(tmdbRes)
                    val tmdbCanon = root.optString("title").ifBlank { root.optString("name") }.trim()
                    if (tmdbCanon.isNotBlank()) {
                        if (resolvedTitle.isBlank()) {
                            resolvedTitle = tmdbCanon
                        } else if (!tmdbCanon.equals(resolvedTitle, ignoreCase = true)) {
                            altTitles.add(0, resolvedTitle)
                            resolvedTitle = tmdbCanon
                        }
                    }
                    originalTitle = root.optString("original_title").ifBlank { root.optString("original_name") }
                    val tmdbDate = root.optString("release_date").ifBlank { root.optString("first_air_date") }.take(4)
                    if (tmdbDate.isNotBlank()) {
                        resolvedYear = tmdbDate
                    }
                    val runtimeMins = if (targetType == "tv") {
                        val epRuns = root.optJSONArray("episode_run_time")
                        if (epRuns != null && epRuns.length() > 0) epRuns.optInt(0, 0) else 0
                    } else {
                        root.optInt("runtime", 0)
                    }
                    if (runtimeMins > 0) {
                        expectedRuntimeSec = runtimeMins * 60.0
                    }
                    val altObj = root.optJSONObject("alternative_titles")
                    val altArr = altObj?.optJSONArray(if (targetType == "tv") "results" else "titles")
                    if (altArr != null) {
                        for (i in 0 until altArr.length()) {
                            val at = altArr.optJSONObject(i)?.optString("title")?.ifBlank { altArr.optJSONObject(i)?.optString("name") }
                            if (!at.isNullOrBlank()) altTitles.add(at)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "TMDB lookup error in MovieBoxResolver: ${e.message}")
            }
        }
        if (resolvedTitle.isBlank()) resolvedTitle = callerTitle.ifBlank { "Movie" }
        val targetYearNum = resolvedYear.toIntOrNull() ?: 0

        Log.d(TAG, "Resolving MovieBox stream for '$resolvedTitle' ($targetType, year=$resolvedYear, dub=$dubId)")

        // 2. Expand queries: canonical TMDB title, caller title, original title, subDivider, alternate titles
        val searchQueries = mutableListOf<String>()
        fun addQuery(q: String?) {
            val clean = q?.trim().orEmpty()
            if (clean.length >= 2 && searchQueries.none { it.equals(clean, ignoreCase = true) }) {
                searchQueries.add(clean)
            }
        }
        addQuery(resolvedTitle)
        addQuery(callerTitle)
        addQuery(originalTitle)
        addQuery(resolvedTitle.split(Regex("[:\\-–]")).firstOrNull())
        addQuery(callerTitle.split(Regex("[:\\-–]")).firstOrNull())
        addQuery(resolvedTitle.replace(Regex("[^a-zA-Z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim())
        for (alt in altTitles.take(4)) addQuery(alt)

        // Clean & robust title matcher
        val normTarget = normalizeTitle(resolvedTitle)
        val normOriginal = if (originalTitle.isNotBlank()) normalizeTitle(originalTitle) else null
        val normAlts = altTitles.map { normalizeTitle(it) }
        val validNormTargets = listOfNotNull(normTarget, normOriginal) + normAlts

        val stopWords = setOf("the", "a", "an", "of", "and", "or", "in", "on", "at", "to", "for", "by", "with", "from")

        fun meaningfulTokens(norm: String): Set<String> {
            val all = norm.split(" ").filter { it.length > 1 }
            val filtered = all.filter { it !in stopWords }.toSet()
            return filtered.ifEmpty { all.toSet() }
        }

        fun tokenOverlap(a: String, b: String): Float {
            val ta = meaningfulTokens(a)
            val tb = meaningfulTokens(b)
            if (ta.isEmpty() || tb.isEmpty()) return 0f
            val shared = ta.intersect(tb).size
            return shared.toFloat() / maxOf(ta.size, tb.size)
        }

        fun editDistance(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            var prev = IntArray(b.length + 1) { it }
            var curr = IntArray(b.length + 1)
            for (i in 1..a.length) {
                curr[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
                }
                val tmp = prev; prev = curr; curr = tmp
            }
            return prev[b.length]
        }

        fun fuzzyTokensMatched(tCore: Set<String>, cCore: Set<String>): Boolean {
            if (tCore.isEmpty() || cCore.isEmpty()) return false
            return tCore.all { tw ->
                tw in cCore || cCore.any { cw ->
                    val maxDist = when {
                        tw.length >= 8 -> 2
                        tw.length >= 4 -> 1
                        else -> 0
                    }
                    maxDist > 0 && kotlin.math.abs(tw.length - cw.length) <= maxDist && editDistance(tw, cw) <= maxDist
                }
            }
        }

        fun isTargetMatch(candTitle: String): Int {
            val cNorm = normalizeTitle(candTitle)
            if (cNorm.isBlank()) return 0
            val cCore = meaningfulTokens(cNorm)
            var best = 0
            for (target in validNormTargets) {
                if (target.isBlank()) continue
                if (cNorm == target) return 100
                val tCore = meaningfulTokens(target)
                val allTargetCoreMatched = tCore.isNotEmpty() && tCore.all { it in cCore }
                if ((cNorm.startsWith("$target ") || target.startsWith("$cNorm ")) && allTargetCoreMatched) {
                    best = maxOf(best, 85)
                }
                val overlap = tokenOverlap(cNorm, target)
                if ((cNorm.contains(target) || target.contains(cNorm)) && overlap >= 0.7f && allTargetCoreMatched) {
                    best = maxOf(best, 75)
                }
                if (tCore.size <= 3 && allTargetCoreMatched && overlap >= 0.6f) {
                    best = maxOf(best, 70)
                } else if (overlap >= 0.75f && cCore.intersect(tCore).size >= minOf(2, tCore.size)) {
                    best = maxOf(best, 65)
                } else if (fuzzyTokensMatched(tCore, cCore) && kotlin.math.abs(cCore.size - tCore.size) <= 1) {
                    val normDist = editDistance(cNorm, target)
                    val maxNormDist = maxOf(2, (target.length * 0.18f).toInt())
                    if (normDist <= maxNormDist) {
                        best = maxOf(best, if (normDist <= 1) 92 else 78)
                    } else if (tCore.size >= 2) {
                        best = maxOf(best, 70)
                    }
                }
            }
            return best
        }

        fun hasBrackets(t: String) = BRACKET_GROUP_REGEX.containsMatchIn(t)
        val targetHasBrackets = hasBrackets(resolvedTitle)
        val targetIsTrailer = IGNORE_TAG_REGEX.containsMatchIn(resolvedTitle)
        val trailerTitleRegex = Regex("""\b(official\s+)?(trailer|teaser|promo|sneak\s*peek|featurette|clip|preview|recap)\b""", RegexOption.IGNORE_CASE)

        fun scoreCandidate(c: MbCandidate): Int {
            if (c.type.isNotBlank() && !c.type.equals(targetType, ignoreCase = true)) return 0
            // Never match trailers, teasers, clips, or BTS uploads as the full movie/series
            if (!targetIsTrailer && (IGNORE_TAG_REGEX.containsMatchIn(c.title) || trailerTitleRegex.containsMatchIn(c.title))) {
                return 0
            }
            val cNorm = normalizeTitle(c.title)
            val cCore = meaningfulTokens(cNorm)
            // For 1-core-word titles like "The Odyssey", require exact core-word match (reject "Space Odyssey", etc.)
            val primaryCore = meaningfulTokens(normalizeTitle(resolvedTitle))
            if (primaryCore.size == 1 && cCore.size > 1 && cNorm !in validNormTargets) {
                return 0
            }
            val baseMatch = isTargetMatch(c.title)
            if (baseMatch == 0) return 0
            var score = baseMatch

            val cYear = c.releaseDate?.take(4)?.toIntOrNull() ?: 0
            if (targetYearNum > 0 && cYear > 0) {
                val diff = abs(cYear - targetYearNum)
                val maxAllowedDiff = when {
                    targetType == "tv" -> 3
                    targetYearNum >= 2025 -> 0
                    else -> 1
                }
                when {
                    diff == 0 -> score += 50
                    diff == 1 -> score += 15
                    diff <= maxAllowedDiff -> score -= 30
                    else -> return 0
                }
            } else if (targetYearNum > 0 && cYear == 0) {
                score -= 25
            }

            val clean = c.title.trim()
            if (clean.equals(resolvedTitle, ignoreCase = true)) {
                score += 70
            } else if (!targetHasBrackets && !hasBrackets(clean)) {
                score += 45
            } else if (!targetHasBrackets && hasBrackets(clean)) {
                score -= 60
            }
            if (!c.detailPath.isNullOrBlank()) score += 20
            if (c.type == targetType) score += 25

            return score
        }

        val allCandidates = mutableListOf<MbCandidate>()
        val matched: MbCandidate = if (!overrideSubjectId.isNullOrBlank()) {
            MbCandidate(
                subjectId = overrideSubjectId,
                title = resolvedTitle,
                detailPath = overrideDetailPath.orEmpty(),
                releaseDate = resolvedYear.takeIf { it.isNotBlank() },
                type = targetType
            )
        } else {
            val seenSubIds = mutableSetOf<String>()
            for (q in searchQueries) {
                coroutineScope {
                    val nativeDef = async { runCatching { withTimeoutOrNull(7000L) { searchMovieBox(q) }.orEmpty() }.getOrDefault(emptyList()) }
                    val h5Def = async { runCatching { withTimeoutOrNull(7000L) { searchMovieBoxH5(q, targetType) }.orEmpty() }.getOrDefault(emptyList()) }
                    val combined = nativeDef.await() + h5Def.await()
                    combined.forEach { if (seenSubIds.add(it.subjectId)) allCandidates += it }
                }
                if (allCandidates.any { scoreCandidate(it) >= 70 }) break
            }

            if (allCandidates.isEmpty()) {
                throw IllegalStateException("No MovieBox results found for '$resolvedTitle'")
            }

            val sortedCandidates = allCandidates.filter { scoreCandidate(it) > 0 }.sortedByDescending { scoreCandidate(it) }
            sortedCandidates.firstOrNull()
                ?: throw IllegalStateException("No matching MovieBox result for '$resolvedTitle' ($targetType, year=$resolvedYear). ${allCandidates.size} candidates rejected.")
        }
        val candidates: List<MbCandidate> = allCandidates

        Log.d(TAG, "Matched candidate: '${matched.title}' (ID: ${matched.subjectId})")

        // 3. Discover Dubs (tolerate native subject-api errors so H5 web engine still resolves!)
        val details = runCatching {
            withTimeoutOrNull(if (matched.detailPath.isNotBlank()) 5000L else 6500L) { getMovieBoxDetails(matched.subjectId) }
        }.getOrNull() ?: MbDetails(
            subjectId = matched.subjectId,
            title = matched.title,
            detailPath = matched.detailPath,
            resourceDetectors = JSONArray(),
            dubs = emptyList()
        )
        val formattedDubs = mutableListOf<MovieDub>()
        val primaryDubLabels = extractMovieBoxDubLabels(matched.title)
        val primaryDubLabel = if (primaryDubLabels.isNotEmpty()) formatDubOptionLabel(primaryDubLabels) else "Original"
        formattedDubs.add(MovieDub(matched.subjectId, primaryDubLabel, selected = (dubId == null || dubId == matched.subjectId), detailPath = matched.detailPath))

        // Dubs from subject API
        details.dubs.forEach { (dId, dLabel) ->
            if (dId != matched.subjectId && formattedDubs.none { it.id == dId || it.label.equals(dLabel, ignoreCase = true) }) {
                val sibPath = candidates.find { it.subjectId == dId }?.detailPath
                formattedDubs.add(MovieDub(dId, dLabel, selected = (dubId == dId), detailPath = sibPath))
            }
        }

        // Sibling dub candidates from search results (preferring entries with detailPath for H5 playback)
        val maxDubYearDiff = if (targetType == "tv") 12 else 2
        val orderedDubCandidates = candidates.sortedWith(
            compareByDescending<MbCandidate> { !it.detailPath.isNullOrBlank() }
                .thenByDescending { isTargetMatch(it.title) }
        )
        for (sr in orderedDubCandidates) {
            if (sr.subjectId == matched.subjectId) continue
            if (IGNORE_TAG_REGEX.containsMatchIn(sr.title)) continue
            val srYear = sr.releaseDate?.take(4)?.toIntOrNull() ?: 0
            if (targetYearNum > 0 && srYear > 0 && abs(srYear - targetYearNum) > maxDubYearDiff) continue
            val matchScore = isTargetMatch(sr.title)
            if (matchScore <= 0) continue

            val dubLabels = extractMovieBoxDubLabels(sr.title)
            val cleanLabel = when {
                dubLabels.isNotEmpty() -> formatDubOptionLabel(dubLabels)
                !hasBrackets(sr.title) && matchScore >= 85 -> "Original"
                else -> null
            } ?: continue

            if (formattedDubs.none { it.id == sr.subjectId || it.label.equals(cleanLabel, ignoreCase = true) }) {
                formattedDubs.add(MovieDub(sr.subjectId, cleanLabel, selected = (dubId == sr.subjectId), detailPath = sr.detailPath))
            }
        }

        // 3. Select Subject to Play (either selected dub or original matched)
        val cleanDubId = dubId?.replace(Regex("^-"), "")?.trim()
        val targetDub = if (!cleanDubId.isNullOrBlank()) {
            formattedDubs.find { it.id == cleanDubId }
        } else null
        val playSubjectId = targetDub?.id ?: matched.subjectId
        val playDetailPath = targetDub?.detailPath?.takeIf { it.isNotBlank() } ?: matched.detailPath

        // Update selected flag on dubs
        val finalDubs = formattedDubs.map { it.copy(selected = (it.id == playSubjectId)) }

        // 4. Extract Streams from resourceDetectors
        val activeDetails = if (playSubjectId == matched.subjectId) {
            details
        } else {
            runCatching { withTimeoutOrNull(if (playDetailPath.isNotBlank()) 3500L else 6000L) { getMovieBoxDetails(playSubjectId) } }.getOrNull()
                ?: MbDetails(playSubjectId, matched.title, playDetailPath, JSONArray(), emptyList())
        }
        val detectors = activeDetails.resourceDetectors

        data class RawStream(
            val quality: String,
            val resolutionNum: Int,
            val url: String,
            val size: Long,
            val duration: Double,
            val referer: String? = null,
            val codec: String = "",
            val signCookie: String = "",
            val streamFormat: String = ""
        )

        fun normalizeCodecLabel(raw: String?): String {
            val l = raw?.lowercase().orEmpty()
            return when {
                l.contains("hevc") || l.contains("h265") || l.contains("265") -> "HEVC"
                l.contains("h264") || l.contains("avc") || l.contains("264") -> "H264"
                l.contains("av1") -> "AV1"
                else -> ""
            }
        }

        fun parseResolution(raw: String?, fallbackInt: Int = 1080): Pair<Int, String> {
            val s = raw?.trim().orEmpty()
            if (s.contains("4k", ignoreCase = true) || s.contains("2160")) {
                return Pair(2160, "4K")
            }
            val num = s.filter { it.isDigit() }.toIntOrNull() ?: fallbackInt
            return if (num >= 2160 || num == 4) {
                Pair(2160, "4K")
            } else {
                Pair(num, "${num}p")
            }
        }

        val rawStreams = mutableListOf<RawStream>()
        val seenUrls = mutableSetOf<String>()
        val seenQualities = mutableSetOf<Int>()
        val extractedSubtitles = mutableListOf<MovieSubtitle>()
        val seenSubUrls = mutableSetOf<String>()

        for (i in 0 until detectors.length()) {
            val rd = detectors.optJSONObject(i) ?: continue
            parseExtCaptionsArray(rd.optJSONArray("extCaptions"), extractedSubtitles, seenSubUrls)
            val resList = rd.optJSONArray("resolutionList") ?: JSONArray()
            for (j in 0 until resList.length()) {
                val r = resList.optJSONObject(j) ?: continue
                if (targetType == "tv") {
                    val itemSe = r.optInt("se", r.optInt("season", 0))
                    val itemEp = r.optInt("ep", r.optInt("episode", 0))
                    if (itemSe > 0 && itemEp > 0 && (itemSe != season || itemEp != episode)) continue
                }
                parseExtCaptionsArray(r.optJSONArray("extCaptions"), extractedSubtitles, seenSubUrls)
                val resLink = r.optString("resourceLink")
                if (resLink.isBlank() || seenUrls.contains(resLink)) continue

                val dur = r.optDouble("duration", 0.0)
                val size = r.optLong("size", 0L)
                if (isFakeStream(resLink, dur, size)) continue

                seenUrls.add(resLink)
                val (resVal, qualLabel) = parseResolution(r.optString("resolution"), 1080)
                seenQualities.add(resVal)

                rawStreams.add(
                    RawStream(
                        quality = qualLabel,
                        resolutionNum = resVal,
                        url = resLink,
                        size = size,
                        duration = dur
                    )
                )
            }

            // Also check direct downloadUrl or resourceLink if resolutionList was empty
            val directUrl = rd.optString("downloadUrl").ifBlank { rd.optString("resourceLink") }
            if (directUrl.isNotBlank() && !seenUrls.contains(directUrl)) {
                val rdSize = rd.optLong("firstSize", rd.optLong("totalSize", 0L))
                val rdDur = rd.optDouble("duration", 0.0)
                if (!isFakeStream(directUrl, rdDur, rdSize)) {
                    seenUrls.add(directUrl)
                    val (resVal, qualLabel) = parseResolution(rd.optString("resolution"), 1080)
                    seenQualities.add(resVal)
                    rawStreams.add(
                        RawStream(
                            quality = qualLabel,
                            resolutionNum = resVal,
                            url = directUrl,
                            size = rdSize,
                            duration = rdDur
                        )
                    )
                }
            }
        }

        var activeReferer = "https://123moviesfree.club/"
        var captionDomain = "https://123moviesfree.club"
        var captionStreamId: String? = null
        var captionFormat = "MP4"

        // Query Web CDN mirrors & CloudStream H5 API concurrently for fast Series/Movie playback + captions
        var effectiveDetailPath = playDetailPath.ifBlank { activeDetails.detailPath }
        if (effectiveDetailPath.isBlank()) {
            effectiveDetailPath = fetchH5DetailPath(playSubjectId)
        }
        val needWebStreams = targetType == "tv" ||
            rawStreams.size < 3 ||
            rawStreams.none { it.resolutionNum <= 720 } ||
            rawStreams.none { it.resolutionNum >= 1080 }
        if (needWebStreams || extractedSubtitles.isEmpty()) {
            try {
                val token = bootstrapH5Token() ?: runCatching { bootstrapToken() }.getOrNull().orEmpty()
                val querySe = if (targetType == "tv") season else 0
                val queryEp = if (targetType == "tv") episode else 0
                val encPath = if (effectiveDetailPath.isNotBlank()) URLEncoder.encode(effectiveDetailPath, "UTF-8") else ""

                data class MirrorFetch(
                    val domain: String,
                    val referer: String,
                    val streams: List<RawStream>,
                    val captions: List<MovieSubtitle>,
                    val streamId: String?,
                    val format: String
                )

                suspend fun queryMirror(
                    domain: String,
                    urlPath: String,
                    refererHeader: String,
                    originHeader: String? = null,
                    subId: String = playSubjectId,
                    subPath: String = effectiveDetailPath,
                    collectStreams: Boolean = needWebStreams
                ): MirrorFetch? =
                    withTimeoutOrNull(5000L) {
                        runCatching {
                            val pageDomain = if (domain.contains("h5-api.aoneroom.com", ignoreCase = true)) H5_WEB_MIRROR_BASE else domain
                            val refPage = if (subPath.isNotBlank()) {
                                "$pageDomain/spa/videoPlayPage/movies/$subPath?id=$subId&type=/movie/detail"
                            } else {
                                "$pageDomain/"
                            }
                            val reqHdrs = linkedMapOf(
                                "User-Agent" to WEB_USER_AGENT,
                                "Referer" to refPage,
                                "Accept" to "application/json",
                                "x-client-info" to """{"timezone":"Africa/Nairobi"}""",
                                "x-request-lang" to "en",
                                "x-source" to "moviebox"
                            )
                            if (!originHeader.isNullOrBlank()) reqHdrs["Origin"] = originHeader
                            if (token.isNotBlank()) {
                                reqHdrs["Authorization"] = "Bearer $token"
                                reqHdrs["Cookie"] = "token=$token"
                            }
                            val resp = executeHttp("GET", "$domain$urlPath", headers = reqHdrs, readTimeoutMs = 8500)
                            val code = resp.code
                            val text = resp.body
                            if (code !in 200..299 || !text.trimStart().startsWith("{")) return@runCatching null

                            val root = JSONObject(text)
                            val dataObj = root.optJSONObject("data")?.let { d -> d.optJSONObject("data") ?: d }
                                ?: return@runCatching null
                            val caps = mutableListOf<MovieSubtitle>()
                            val localSeenSub = mutableSetOf<String>()
                            parseExtCaptionsArray(dataObj.optJSONArray("captions") ?: dataObj.optJSONArray("subtitles"), caps, localSeenSub)

                            val collected = mutableListOf<RawStream>()
                            var firstId: String? = null
                            var firstFmt = "MP4"
                            val arrays = listOfNotNull(dataObj.optJSONArray("streams"), dataObj.optJSONArray("downloads"))
                            for (arr in arrays) {
                                for (k in 0 until arr.length()) {
                                    val st = arr.optJSONObject(k) ?: continue
                                    if (firstId.isNullOrBlank()) {
                                        firstId = st.optString("id").takeIf { it.isNotBlank() }
                                        firstFmt = st.optString("format", "MP4").ifBlank { "MP4" }
                                    }
                                    if (!collectStreams) continue
                                    val stUrl = st.optString("url")
                                    val stDur = st.optDouble("duration", 0.0)
                                    val stSize = st.optLong("size", 0L)
                                    if (isFakeStream(stUrl, stDur, stSize)) continue
                                    if (st.optBoolean("vipLocked", false) && collected.isNotEmpty()) continue
                                    val rawResStr = st.optString("resolutions").ifBlank { st.optString("resolution") }
                                    val fallback = st.optInt("resolution", 1080)
                                    val (resVal, qualLabel) = parseResolution(rawResStr, fallback)
                                    val codecLbl = normalizeCodecLabel(st.optString("codecName").ifBlank { stUrl })
                                    // Edge CDN bcdnxw requires 123moviesfree.club Referer; native bcdn.hakunaymatata.com rejects Referer (429)
                                    val cdnRef = when {
                                        stUrl.contains("bcdnxw", ignoreCase = true) ||
                                            stUrl.contains("123moviesfree", ignoreCase = true) ||
                                            stUrl.contains("/bt/", ignoreCase = true) -> "https://123moviesfree.club/"
                                        stUrl.contains("hakunaymatata", ignoreCase = true) -> null
                                        else -> refererHeader
                                    }
                                    collected.add(RawStream(qualLabel, resVal, stUrl, stSize, stDur, referer = cdnRef, codec = codecLbl))
                                }
                            }
                            MirrorFetch(domain, refererHeader, collected, caps, firstId, firstFmt)
                        }.getOrNull()
                    }

                val h5Params = if (targetType == "tv") {
                    "subjectId=$playSubjectId&se=$season&ep=$episode&detailPath=$encPath"
                } else {
                    "subjectId=$playSubjectId&detailPath=$encPath"
                }
                val primaryMirrors = coroutineScope {
                    listOf(
                        async { queryMirror(H5_WEB_MIRROR_BASE, "/wefeed-h5api-bff/subject/play?subjectId=$playSubjectId&se=$querySe&ep=$queryEp&detailPath=$encPath&streamSignType=0&supportCodecs%5Bhevc%5D=1&supportCodecs%5Bh264%5D=1", "$H5_WEB_MIRROR_BASE/") },
                        async { queryMirror(H5_API_BASE, "/wefeed-h5api-bff/subject/play?$h5Params", "$H5_WEB_MIRROR_BASE/", "https://fmoviesunblocked.net") },
                        async { queryMirror(H5_API_BASE, "/wefeed-h5api-bff/subject/download?subjectId=$playSubjectId&se=$querySe&ep=$queryEp&detailPath=$encPath", "$H5_WEB_MIRROR_BASE/", "https://fmoviesunblocked.net") }
                    ).awaitAll().filterNotNull()
                }
                val mirrorJobs = if (primaryMirrors.any { it.streams.isNotEmpty() }) {
                    primaryMirrors
                } else if (effectiveDetailPath.isNotBlank()) {
                    val backupMirror = queryMirror("https://movieboxonline.net", "/wefeed-h5api-bff/subject/play?subjectId=$playSubjectId&se=$querySe&ep=$queryEp&detailPath=$encPath", "https://movieboxonline.net/")
                    if (backupMirror != null) primaryMirrors + backupMirror else primaryMirrors
                } else {
                    primaryMirrors
                }

                val seenResCodecs = mutableSetOf<Pair<Int, String>>()
                rawStreams.forEach { seenResCodecs.add(it.resolutionNum to it.codec) }
                for (mf in mirrorJobs) {
                    for (cap in mf.captions) {
                        if (seenSubUrls.add(cap.url)) extractedSubtitles.add(cap)
                    }
                    if (captionStreamId.isNullOrBlank() && !mf.streamId.isNullOrBlank()) {
                        captionStreamId = mf.streamId
                        captionFormat = mf.format
                        captionDomain = mf.domain
                    }
                    if (needWebStreams) {
                        for (rs in mf.streams) {
                            val keyPair = rs.resolutionNum to rs.codec
                            if (seenUrls.contains(rs.url)) continue
                            val existingIdx = rawStreams.indexOfFirst { it.resolutionNum == rs.resolutionNum && it.codec == rs.codec }
                            if (existingIdx >= 0) {
                                val existing = rawStreams[existingIdx]
                                val betterDuration = rs.duration > existing.duration + 60.0
                                val betterSize = rs.duration >= existing.duration - 5.0 && rs.size > existing.size && existing.duration in 1.0..960.0
                                if (betterDuration || betterSize) {
                                    seenUrls.add(rs.url)
                                    rawStreams[existingIdx] = rs
                                    if (!rs.referer.isNullOrBlank()) activeReferer = rs.referer
                                }
                                continue
                            }
                            seenUrls.add(rs.url)
                            seenQualities.add(rs.resolutionNum)
                            seenResCodecs.add(keyPair)
                            rawStreams.add(rs)
                            if (!rs.referer.isNullOrBlank()) activeReferer = rs.referer
                        }
                    }
                }

                if (rawStreams.isEmpty() && targetType == "tv" && season == 1 && effectiveDetailPath.isNotBlank()) {
                    val se0Params = "subjectId=$playSubjectId&se=0&ep=$episode" +
                        if (encPath.isNotBlank()) "&detailPath=$encPath" else ""
                    val se0Mirrors = coroutineScope {
                        listOf(
                            async { queryMirror(H5_WEB_MIRROR_BASE, "/wefeed-h5api-bff/subject/play?$se0Params&streamSignType=0&supportCodecs%5Bhevc%5D=1&supportCodecs%5Bh264%5D=1", "$H5_WEB_MIRROR_BASE/") },
                            async { queryMirror(H5_API_BASE, "/wefeed-h5api-bff/subject/play?$se0Params", "$H5_WEB_MIRROR_BASE/", "https://fmoviesunblocked.net") }
                        ).awaitAll().filterNotNull()
                    }
                    for (mf in se0Mirrors) {
                        for (cap in mf.captions) {
                            if (seenSubUrls.add(cap.url)) extractedSubtitles.add(cap)
                        }
                        for (rs in mf.streams) {
                            val keyPair = rs.resolutionNum to rs.codec
                            if (seenUrls.contains(rs.url) || seenResCodecs.contains(keyPair)) continue
                            seenUrls.add(rs.url)
                            seenQualities.add(rs.resolutionNum)
                            seenResCodecs.add(keyPair)
                            rawStreams.add(rs)
                            if (!rs.referer.isNullOrBlank()) activeReferer = rs.referer
                        }
                    }
                }

                if (!captionStreamId.isNullOrBlank() && extractedSubtitles.isEmpty()) {
                    val webCaps = withTimeoutOrNull(5000L) {
                        fetchMovieBoxCaptions(
                            domain = captionDomain,
                            subjectId = playSubjectId,
                            streamId = captionStreamId!!,
                            format = captionFormat,
                            detailPath = effectiveDetailPath,
                            token = token
                        )
                    }.orEmpty()
                    for (cap in webCaps) {
                        if (seenSubUrls.add(cap.url)) extractedSubtitles.add(cap)
                    }
                }

                // Fallback to original subject's captions if dubbed version carries no subtitle tracks
                if (extractedSubtitles.isEmpty() && playSubjectId != matched.subjectId) {
                    val origPath = matched.detailPath.ifBlank { details.detailPath }.ifBlank { fetchH5DetailPath(matched.subjectId) }
                    if (origPath.isNotBlank()) {
                        val encOrigPath = URLEncoder.encode(origPath, "UTF-8")
                        val origPathQuery = if (targetType == "tv") {
                            "subjectId=${matched.subjectId}&se=$season&ep=$episode&detailPath=$encOrigPath"
                        } else {
                            "subjectId=${matched.subjectId}&detailPath=$encOrigPath"
                        }
                        val origMirror = queryMirror(
                            H5_WEB_MIRROR_BASE,
                            "/wefeed-h5api-bff/subject/play?subjectId=${matched.subjectId}&se=$querySe&ep=$queryEp&detailPath=$encOrigPath",
                            "$H5_WEB_MIRROR_BASE/",
                            subId = matched.subjectId,
                            subPath = origPath,
                            collectStreams = false
                        ) ?: queryMirror(
                            H5_API_BASE,
                            "/wefeed-h5api-bff/subject/play?$origPathQuery",
                            "$H5_WEB_MIRROR_BASE/",
                            "https://fmoviesunblocked.net",
                            subId = matched.subjectId,
                            subPath = origPath,
                            collectStreams = false
                        )
                        origMirror?.captions?.forEach { if (seenSubUrls.add(it.url)) extractedSubtitles.add(it) }
                        if (extractedSubtitles.isEmpty() && !origMirror?.streamId.isNullOrBlank()) {
                            val origCaps = withTimeoutOrNull(5000L) {
                                fetchMovieBoxCaptions(
                                    domain = origMirror!!.domain,
                                    subjectId = matched.subjectId,
                                    streamId = origMirror.streamId!!,
                                    format = origMirror.format,
                                    detailPath = origPath,
                                    token = token
                                )
                            }.orEmpty()
                            origCaps.forEach { if (seenSubUrls.add(it.url)) extractedSubtitles.add(it) }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Web bootstrapToken/H5 error: ${e.message}")
            }
        }

        val hasPreviewOnlyStreams = rawStreams.isNotEmpty() && rawStreams.all { it.duration in 60.0..960.0 }
        if (targetType == "tv" && (rawStreams.isEmpty() || hasPreviewOnlyStreams)) {
            // 3. Mobile Native CDN fallback (play-info/v2)
            try {
                val nativeRes = apiRequest("GET", "/wefeed-mobile-bff/subject-api/play-info/v2?isVip=false&subjectId=$playSubjectId&se=$season&ep=$episode")
                val nativeData = nativeRes.optJSONObject("data")
                parseExtCaptionsArray(nativeData?.optJSONArray("captions") ?: nativeData?.optJSONArray("subtitles"), extractedSubtitles, seenSubUrls)
                val rawArr = nativeData?.optJSONArray("streams")
                if (rawArr != null) {
                    for (k in 0 until rawArr.length()) {
                        val st = rawArr.optJSONObject(k) ?: continue
                        val stUrl = st.optString("url")
                        val stDur = st.optDouble("duration", 0.0)
                        val stSize = st.optLong("size", 0L)
                        if (isFakeStream(stUrl, stDur, stSize) || seenUrls.contains(stUrl)) continue
                        val rawResStr = st.optString("resolutions").ifBlank { st.optString("resolution") }
                        val fallback = st.optInt("resolution", 1080)
                        val (resVal, qualLabel) = parseResolution(rawResStr, fallback)
                        val codecLbl = normalizeCodecLabel(st.optString("codecName"))
                        val existingIdx = rawStreams.indexOfFirst { it.resolutionNum == resVal && it.codec == codecLbl }
                        if (existingIdx >= 0) {
                            val existing = rawStreams[existingIdx]
                            val betterDuration = stDur > existing.duration + 60.0
                            val betterSize = stDur >= existing.duration - 5.0 && stSize > existing.size && existing.duration in 1.0..960.0
                            if (betterDuration || betterSize) {
                                seenUrls.add(stUrl)
                                rawStreams[existingIdx] = RawStream(
                                    quality = qualLabel,
                                    resolutionNum = resVal,
                                    url = stUrl,
                                    size = stSize,
                                    duration = stDur,
                                    codec = codecLbl,
                                    signCookie = st.optString("signCookie").trim(),
                                    streamFormat = st.optString("format").trim()
                                )
                            }
                            continue
                        }

                        seenUrls.add(stUrl)
                        seenQualities.add(resVal)
                        rawStreams.add(
                            RawStream(
                                quality = qualLabel,
                                resolutionNum = resVal,
                                url = stUrl,
                                size = stSize,
                                duration = stDur,
                                codec = codecLbl,
                                signCookie = st.optString("signCookie").trim(),
                                streamFormat = st.optString("format").trim()
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Mobile play-info fallback error: ${e.message}")
            }
        }

        // Additional fallback: try play-info/v2, play-info, and download-info (including when H5 only returned 15-min preview)
        val stillPreviewOnly = rawStreams.isNotEmpty() && rawStreams.all { it.duration in 60.0..960.0 }
        if (rawStreams.isEmpty() || stillPreviewOnly) {
            val seList = if (targetType == "tv" && season == 1) listOf(1, 0) else listOf(if (targetType == "tv") season else 0)
            val epVal = if (targetType == "tv") episode else 0
            for (seTry in seList) {
                if (rawStreams.any { it.duration > 960.0 || it.duration <= 0.0 }) break
                val endpoints = listOf(
                    "/wefeed-mobile-bff/subject-api/download-info?subjectId=$playSubjectId&se=$seTry&ep=$epVal",
                    "/wefeed-mobile-bff/subject-api/play-info/v2?isVip=false&subjectId=$playSubjectId&se=$seTry&ep=$epVal",
                    "/wefeed-mobile-bff/subject-api/play-info?subjectId=$playSubjectId&se=$seTry&ep=$epVal"
                )
                for (epUrl in endpoints) {
                    if (seTry == season && epUrl.contains("/play-info?")) continue
                    if (rawStreams.any { it.duration > 960.0 || it.duration <= 0.0 }) break
                    try {
                        val nativeRes = apiRequest("GET", epUrl)
                        val nativeData = nativeRes.optJSONObject("data")
                        parseExtCaptionsArray(nativeData?.optJSONArray("captions") ?: nativeData?.optJSONArray("subtitles"), extractedSubtitles, seenSubUrls)
                        val arrays = listOfNotNull(
                            nativeData?.optJSONArray("streams"),
                            nativeData?.optJSONArray("downloads"),
                            nativeData?.optJSONArray("list")
                        )
                        for (rawArr in arrays) {
                            for (k in 0 until rawArr.length()) {
                                val st = rawArr.optJSONObject(k) ?: continue
                                val stUrl = st.optString("url").ifBlank { st.optString("resourceLink") }
                                val stDur = st.optDouble("duration", 0.0)
                                val stSize = st.optLong("size", 0L)
                                if (isFakeStream(stUrl, stDur, stSize) || seenUrls.contains(stUrl)) continue
                                val rawResStr = st.optString("resolutions").ifBlank { st.optString("resolution") }
                                val fallback = st.optInt("resolution", 1080)
                                val (resVal, qualLabel) = parseResolution(rawResStr, fallback)
                                val codecLbl = normalizeCodecLabel(st.optString("codecName"))
                                val existingIdx = rawStreams.indexOfFirst { it.resolutionNum == resVal && it.codec == codecLbl }
                                if (existingIdx >= 0) {
                                    val existing = rawStreams[existingIdx]
                                    val betterDuration = stDur > existing.duration + 60.0
                                    val betterSize = stDur >= existing.duration - 5.0 && stSize > existing.size && existing.duration in 1.0..960.0
                                    if (betterDuration || betterSize) {
                                        seenUrls.add(stUrl)
                                        rawStreams[existingIdx] = RawStream(
                                            quality = qualLabel,
                                            resolutionNum = resVal,
                                            url = stUrl,
                                            size = stSize,
                                            duration = stDur,
                                            codec = codecLbl,
                                            signCookie = st.optString("signCookie").trim(),
                                            streamFormat = st.optString("format").trim()
                                        )
                                    }
                                    continue
                                }
                                seenUrls.add(stUrl)
                                seenQualities.add(resVal)
                                rawStreams.add(
                                    RawStream(
                                        quality = qualLabel,
                                        resolutionNum = resVal,
                                        url = stUrl,
                                        size = stSize,
                                        duration = stDur,
                                        codec = codecLbl,
                                        signCookie = st.optString("signCookie").trim(),
                                        streamFormat = st.optString("format").trim()
                                    )
                                )
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        }

        val sortedSubtitles = extractedSubtitles.sortedWith(
            compareByDescending<MovieSubtitle> { it.language.equals("English", ignoreCase = true) }
                .thenBy { it.language }
        )
        captionCache["$tmdbId:$targetType:$season:$episode:${dubId.orEmpty()}"] = sortedSubtitles
        if (sortedSubtitles.isNotEmpty()) {
            Log.d(TAG, "MovieBox extracted ${sortedSubtitles.size} native captions for '${matched.title}'")
        }

        // Filter out true short trailer/clip streams (< 5 min & < 80 MB) for feature-length movies.
        // Note: MovieBox /preview/ DASH streams report duration=900 even for 450MB-1GB+ full streams.
        if (rawStreams.isNotEmpty()) {
            val withKnownDur = rawStreams.filter { it.duration > 0.0 }
            if (targetType == "movie") {
                if (withKnownDur.isNotEmpty() && withKnownDur.all { it.duration < 300.0 && it.size < 80_000_000L }) {
                    throw IllegalStateException("MovieBox only has a trailer/clip for '${matched.title}'")
                }
                val fullLengthOnly = rawStreams.filter { it.duration <= 0.0 || it.duration >= 300.0 || it.size >= 80_000_000L }
                if (fullLengthOnly.isNotEmpty()) {
                    rawStreams.retainAll(fullLengthOnly.toSet())
                }
                if (rawStreams.any { it.duration > 960.0 }) {
                    rawStreams.removeAll { it.duration in 1.0..960.0 }
                }
            }
            if (expectedRuntimeSec > 0.0 && withKnownDur.isNotEmpty()) {
                val toleranceSec = if (targetType == "tv") {
                    maxOf(expectedRuntimeSec * 0.40, 600.0)
                } else {
                    maxOf(expectedRuntimeSec * 0.35, 1200.0)
                }
                fun durationMatches(dur: Double): Boolean =
                    dur <= 0.0 || dur == 900.0 || abs(dur - expectedRuntimeSec) <= toleranceSec

                if (rawStreams.none { it.duration > 0.0 && durationMatches(it.duration) } &&
                    rawStreams.all { it.duration > 0.0 && it.duration != 900.0 }
                ) {
                    throw IllegalStateException(
                        "Wrong stream on MovieBox for '${matched.title}' (duration mismatch vs ${expectedRuntimeSec.toInt() / 60}m)"
                    )
                }
                val timingMatched = rawStreams.filter { durationMatches(it.duration) }
                if (timingMatched.isNotEmpty()) {
                    rawStreams.retainAll(timingMatched.toSet())
                }
            }
        }

        // Sort descending by resolution (2160p -> 1080p -> 720p -> 480p -> 360p), preferring bcdnxw (play) over bcdnw (download)
        rawStreams.sortWith(
            compareByDescending<RawStream> { it.resolutionNum }
                .thenBy { if (it.url.contains("bcdnw.", ignoreCase = true)) 1 else 0 }
                .thenBy { if (it.size > 0) it.size else Long.MAX_VALUE }
        )

        if (rawStreams.isEmpty()) {
            if (playSubjectId != matched.subjectId) {
                Log.w(TAG, "Selected dub '$playSubjectId' had no streams. Falling back to primary stream.")
                return@withContext resolveStream(
                    tmdbId = tmdbId,
                    type = type,
                    season = season,
                    episode = episode,
                    title = title,
                    year = year,
                    dubId = null
                )
            }
            throw IllegalStateException("No valid streams available on MovieBox for '${matched.title}'")
        }

        // Build stream items with distinct quality labels (e.g. "1080p · HEVC" vs "1080p · H264")
        val isTv = targetType == "tv"
        val epTag = if (isTv) "S%02dE%02d".format(season, episode) else (if (!resolvedYear.isNullOrBlank()) "($resolvedYear)" else "")
        val activeDubObj = finalDubs.find { it.id == playSubjectId }
        val dubTag = if (activeDubObj != null && !activeDubObj.label.startsWith("Original")) "[${activeDubObj.label}]" else ""

        val usedQualLabels = mutableMapOf<String, Int>()
        val formattedStreams = rawStreams.map { s ->
            val baseQual = buildList {
                add(s.quality)
                if (s.codec.isNotBlank()) add(s.codec)
                add(if (s.streamFormat.equals("DASH", true) || s.url.contains(".mpd", true)) "DASH" else "MP4")
            }.joinToString(" · ")
            val qCnt = (usedQualLabels[baseQual] ?: 0) + 1
            usedQualLabels[baseQual] = qCnt
            val uniqueQuality = if (qCnt > 1) "$baseQual #$qCnt" else baseQual

            val fileBase = listOf(matched.title, epTag, dubTag, "[$uniqueQuality]").filter { it.isNotBlank() }.joinToString(" ").trim()
            val downloadFileName = "$fileBase.mp4"

            // Web CDN (bcdnxw / bcdnw / H5 web streams) requires explicit Referer
            // Native mobile CDN (api3 mobile without referer) uses ExoPlayer UA + optional signCookie
            val host = try { android.net.Uri.parse(s.url).host?.lowercase().orEmpty() } catch (_: Exception) { "" }
            val hasWebReferer = !s.referer.isNullOrBlank()
            val isWebCdn = hasWebReferer || host.contains("bcdnxw") || host.contains("123moviesfree") || host.contains("sflix") || s.url.contains("/bt/")
            val isNativeCdn = !isWebCdn && (host.contains("hakunaymatata") || host.contains("aoneroom"))

            val baseHeaders = when {
                isNativeCdn -> mapOf(
                    "User-Agent" to "ExoPlayerLib/2.19.1"
                )
                isWebCdn -> mapOf(
                    "Referer" to (s.referer?.takeIf { it.isNotBlank() } ?: activeReferer.ifBlank { "$H5_WEB_MIRROR_BASE/" }),
                    "User-Agent" to com.nyyrox.aniverse.player.StreamSniffer.TARGET_UA
                )
                else -> emptyMap()
            }
            val streamHeaders = if (s.signCookie.isNotBlank()) {
                baseHeaders + ("Cookie" to s.signCookie)
            } else {
                baseHeaders
            }
            val streamFmt = if (s.streamFormat.equals("DASH", true) || s.url.contains(".mpd", true)) "dash" else "mp4"

            MovieStream(
                quality = uniqueQuality,
                resolutionNum = s.resolutionNum,
                format = streamFmt,
                size = s.size.takeIf { it > 0 },
                sizeLabel = formatSize(s.size),
                duration = s.duration.takeIf { it > 0 },
                streamUrl = s.url,
                downloadUrl = s.url,
                downloadFileName = downloadFileName,
                headers = streamHeaders
            )
        }

        val best = pickOptimalAutoStream(formattedStreams) ?: formattedStreams.first()

        MovieStreamResult(
            success = true,
            server = "MovieBox",
            title = matched.title,
            streamUrl = best.streamUrl,
            downloadUrl = best.downloadUrl,
            quality = best.quality,
            format = best.format,
            duration = best.duration,
            dubs = finalDubs,
            streams = formattedStreams,
            subtitles = sortedSubtitles,
            headers = best.headers
        )
    }

    data class MovieBoxFilterGroup(
        val filterType: String,
        val title: String,
        val options: List<String>
    )

    data class MovieBoxCatalogItem(
        val subjectId: String,
        val subjectType: Int,
        val title: String,
        val description: String,
        val posterUrl: String,
        val releaseDate: String,
        val genre: String,
        val countryName: String,
        val detailPath: String,
        val totalEpisode: Int,
        val firstEpUrl: String?
    )

    data class MovieBoxShortQuality(
        val resolution: String,
        val url: String
    )

    data class MovieBoxShortEpisode(
        val miniId: String,
        val subjectId: String,
        val season: Int,
        val episode: Int,
        val title: String,
        val videoUrl: String,
        val durationSec: Int,
        val qualities: List<MovieBoxShortQuality> = emptyList()
    )

    suspend fun fetchFilterItems(): List<MovieBoxFilterGroup> = withContext(Dispatchers.IO) {
        val res = runCatching {
            apiRequest("GET", "/wefeed-mobile-bff/subject-api/filter-items?channelId=1")
        }.getOrNull() ?: return@withContext emptyList()
        val typeList = res.optJSONObject("data")?.optJSONArray("typeList") ?: return@withContext emptyList()
        val out = mutableListOf<MovieBoxFilterGroup>()
        val firstType = typeList.optJSONObject(0) ?: return@withContext emptyList()
        val items = firstType.optJSONArray("items") ?: return@withContext emptyList()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val fType = obj.optString("filterType")
            val title = obj.optString("title").ifBlank { fType }
            val valsArr = obj.optJSONArray("filterVals") ?: JSONArray()
            val vals = mutableListOf<String>()
            for (j in 0 until valsArr.length()) {
                val v = valsArr.optString(j)
                if (v.isNotBlank()) vals.add(v)
            }
            if (fType.isNotBlank() && vals.isNotEmpty()) {
                out.add(MovieBoxFilterGroup(fType, title, vals))
            }
        }
        out
    }

    private fun parseCatalogItems(arr: JSONArray?): List<MovieBoxCatalogItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<MovieBoxCatalogItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val sub = obj.optJSONObject("subject") ?: obj
            val id = sub.optString("subjectId")
            val title = sub.optString("title")
            if (id.isBlank() || title.isBlank()) continue
            val coverUrl = sub.optJSONObject("cover")?.optString("url").orEmpty()
            val detailPath = sub.optString("detailPath")
                .ifBlank { sub.optString("detailUrl").substringAfterLast("/", "") }
            val firstEpUrl = sub.optJSONObject("firstEp")
                ?.optJSONObject("video")
                ?.optJSONObject("videoAddress")
                ?.optString("url")
                ?.takeIf { it.startsWith("http") }
            list.add(
                MovieBoxCatalogItem(
                    subjectId = id,
                    subjectType = sub.optInt("subjectType", 1),
                    title = title,
                    description = sub.optString("description"),
                    posterUrl = coverUrl,
                    releaseDate = sub.optString("releaseDate"),
                    genre = sub.optString("genre"),
                    countryName = sub.optString("countryName"),
                    detailPath = detailPath,
                    totalEpisode = sub.optInt("totalEpisode", 0),
                    firstEpUrl = firstEpUrl
                )
            )
        }
        return list
    }

    suspend fun fetchCatalogList(
        subjectType: Int = 1,
        page: Int = 1,
        perPage: Int = 18,
        genre: String? = null,
        country: String? = null,
        year: String? = null,
        classify: String? = null,
        sort: String? = null
    ): List<MovieBoxCatalogItem> = withContext(Dispatchers.IO) {
        val safePerPage = perPage.coerceIn(1, 20)
        val body = JSONObject().apply {
            put("page", page)
            put("perPage", safePerPage)
            put("subjectType", subjectType)
            if (!genre.isNullOrBlank() && !genre.equals("All", true)) put("genre", genre)
            if (!country.isNullOrBlank() && !country.equals("All", true)) put("country", country)
            if (!year.isNullOrBlank() && !year.equals("All", true)) put("year", year)
            if (!classify.isNullOrBlank() && !classify.equals("All", true)) put("classify", classify)
            if (!sort.isNullOrBlank() && !sort.equals("All", true)) put("sort", sort)
        }.toString()
        val res = runCatching {
            apiRequest("POST", "/wefeed-mobile-bff/subject-api/list", body)
        }.getOrNull() ?: return@withContext emptyList()
        parseCatalogItems(res.optJSONObject("data")?.optJSONArray("items"))
    }

    suspend fun searchShorts(
        query: String,
        page: Int = 1,
        perPage: Int = 20
    ): List<MovieBoxCatalogItem> = withContext(Dispatchers.IO) {
        searchCatalog(query = query, subjectType = 7, page = page, perPage = perPage)
            .filter { it.subjectType == 7 }
    }

    suspend fun searchCatalog(
        query: String,
        subjectType: Int = 1,
        page: Int = 1,
        perPage: Int = 20
    ): List<MovieBoxCatalogItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val body = JSONObject().apply {
            put("keyword", clean)
            put("page", page)
            put("perPage", perPage.coerceIn(1, 20))
            put("subjectType", subjectType)
        }.toString()
        val res = runCatching {
            apiRequest("POST", "/wefeed-mobile-bff/subject-api/search", body)
        }.getOrNull() ?: return@withContext emptyList()
        parseCatalogItems(res.optJSONObject("data")?.optJSONArray("items"))
    }

    suspend fun fetchShortsReel(
        page: Int = 1,
        perPage: Int = 10
    ): List<MovieBoxCatalogItem> = withContext(Dispatchers.IO) {
        val safePerPage = perPage.coerceIn(1, 10)
        val body = """{"page":$page,"perPage":$safePerPage}"""
        val res = runCatching {
            apiRequest("POST", "/wefeed-mobile-bff/shorts/reel", body)
        }.getOrNull()
        val parsed = parseCatalogItems(res?.optJSONObject("data")?.optJSONArray("items"))
        if (parsed.isNotEmpty()) parsed
        else fetchCatalogList(subjectType = 7, page = page, perPage = safePerPage)
    }

    suspend fun fetchShortEpisodes(
        subjectId: String,
        season: Int = 1,
        page: Int = 1,
        perPage: Int = 20
    ): List<MovieBoxShortEpisode> = withContext(Dispatchers.IO) {
        val safePerPage = perPage.coerceIn(1, 20)
        val out = mutableListOf<MovieBoxShortEpisode>()
        val seenEps = mutableSetOf<Int>()
        var curPage = page.coerceAtLeast(1)
        val maxPages = 15

        while (curPage < page + maxPages) {
            val res = runCatching {
                apiRequest("GET", "/wefeed-mobile-bff/shorts/mini-list?subjectId=$subjectId&se=$season&page=$curPage&perPage=$safePerPage")
            }.getOrNull() ?: break
            val dataObj = res.optJSONObject("data") ?: break
            val arr = dataObj.optJSONArray("items") ?: break
            if (arr.length() == 0) break

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val vObj = item.optJSONObject("video")
                val primaryAddr = vObj?.optJSONObject("videoAddress")
                val primaryUrl = primaryAddr?.optString("url").orEmpty()
                val primaryRes = primaryAddr?.optString("resolution").orEmpty().ifBlank { "360" }

                val quals = mutableListOf<MovieBoxShortQuality>()
                val seenRes = mutableSetOf<String>()
                val addrList = vObj?.optJSONArray("addressList")
                if (addrList != null) {
                    for (qIdx in 0 until addrList.length()) {
                        val qObj = addrList.optJSONObject(qIdx) ?: continue
                        val qUrl = qObj.optString("url").trim()
                        val qRes = qObj.optString("resolution").trim().ifBlank { "360" }
                        if (qUrl.startsWith("http") && seenRes.add(qRes)) {
                            quals.add(MovieBoxShortQuality(qRes, qUrl))
                        }
                    }
                }
                if (primaryUrl.startsWith("http") && seenRes.add(primaryRes)) {
                    quals.add(MovieBoxShortQuality(primaryRes, primaryUrl))
                }
                val sortedQuals = quals.sortedByDescending { it.resolution.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
                val bestUrl = sortedQuals.firstOrNull()?.url ?: primaryUrl
                if (!bestUrl.startsWith("http")) continue
                val epNum = item.optInt("ep", out.size + 1)
                if (!seenEps.add(epNum)) continue
                out.add(
                    MovieBoxShortEpisode(
                        miniId = item.optString("miniId"),
                        subjectId = item.optString("subjectId").ifBlank { subjectId },
                        season = item.optInt("se", season),
                        episode = epNum,
                        title = item.optString("title").ifBlank { "Episode $epNum" },
                        videoUrl = bestUrl,
                        durationSec = vObj?.optInt("duration", 0) ?: 0,
                        qualities = sortedQuals
                    )
                )
            }

            val hasMore = dataObj.optJSONObject("pager")?.optBoolean("hasMore", false) == true
            if (!hasMore) break
            curPage++
        }
        out.sortedBy { it.episode }
    }

    data class ShortWatchHistoryItem(
        val subjectId: String,
        val title: String,
        val posterUrl: String,
        val genre: String = "",
        val totalEpisode: Int = 0,
        val episodeIndex: Int = 0,
        val episodeNumber: Int = 1,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val updatedAt: Long = System.currentTimeMillis()
    ) {
        fun toCatalogItem(): MovieBoxCatalogItem = MovieBoxCatalogItem(
            subjectId = subjectId,
            subjectType = 7,
            title = title,
            description = "",
            posterUrl = posterUrl,
            releaseDate = "",
            genre = genre,
            countryName = "",
            detailPath = "",
            totalEpisode = totalEpisode,
            firstEpUrl = null
        )
    }

    var shortsHistory by mutableStateOf<List<ShortWatchHistoryItem>>(emptyList())
        private set

    private const val SHORTS_HIST_PREF = "zenkai_shorts_history"
    private const val SHORTS_HIST_KEY = "items_v1"

    fun loadShortsHistory(context: Context): List<ShortWatchHistoryItem> {
        val raw = context.applicationContext
            .getSharedPreferences(SHORTS_HIST_PREF, Context.MODE_PRIVATE)
            .getString(SHORTS_HIST_KEY, null)
            .orEmpty()
        if (raw.isBlank()) {
            shortsHistory = emptyList()
            return emptyList()
        }
        val list = mutableListOf<ShortWatchHistoryItem>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("subjectId")
                val title = o.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                list.add(
                    ShortWatchHistoryItem(
                        subjectId = id,
                        title = title,
                        posterUrl = o.optString("posterUrl"),
                        genre = o.optString("genre"),
                        totalEpisode = o.optInt("totalEpisode", 0),
                        episodeIndex = o.optInt("episodeIndex", 0),
                        episodeNumber = o.optInt("episodeNumber", 1),
                        positionMs = o.optLong("positionMs", 0L),
                        durationMs = o.optLong("durationMs", 0L),
                        updatedAt = o.optLong("updatedAt", 0L)
                    )
                )
            }
        }
        val sorted = list.sortedByDescending { it.updatedAt }
        shortsHistory = sorted
        return sorted
    }

    private fun persistShortsHistory(context: Context, list: List<ShortWatchHistoryItem>) {
        val capped = list.sortedByDescending { it.updatedAt }.take(30)
        shortsHistory = capped
        val arr = JSONArray()
        capped.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("subjectId", item.subjectId)
                    put("title", item.title)
                    put("posterUrl", item.posterUrl)
                    put("genre", item.genre)
                    put("totalEpisode", item.totalEpisode)
                    put("episodeIndex", item.episodeIndex)
                    put("episodeNumber", item.episodeNumber)
                    put("positionMs", item.positionMs)
                    put("durationMs", item.durationMs)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(SHORTS_HIST_PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(SHORTS_HIST_KEY, arr.toString())
            .apply()
    }

    fun saveShortsProgress(
        context: Context,
        item: MovieBoxCatalogItem,
        episodeIndex: Int,
        episodeNumber: Int,
        positionMs: Long,
        durationMs: Long
    ) {
        if (item.subjectId.isBlank() || item.title.isBlank()) return
        val current = if (shortsHistory.isEmpty()) loadShortsHistory(context) else shortsHistory
        val updated = ShortWatchHistoryItem(
            subjectId = item.subjectId,
            title = item.title,
            posterUrl = item.posterUrl,
            genre = item.genre,
            totalEpisode = item.totalEpisode,
            episodeIndex = episodeIndex.coerceAtLeast(0),
            episodeNumber = episodeNumber.coerceAtLeast(1),
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            updatedAt = System.currentTimeMillis()
        )
        val next = listOf(updated) + current.filterNot { it.subjectId == item.subjectId }
        persistShortsHistory(context, next)
    }

    fun removeShortsHistory(context: Context, subjectId: String) {
        val current = if (shortsHistory.isEmpty()) loadShortsHistory(context) else shortsHistory
        persistShortsHistory(context, current.filterNot { it.subjectId == subjectId })
    }

    // ─────────────────────────── Live TV & Sports ───────────────────────────

    data class MovieBoxLiveTeam(
        val id: String,
        val name: String,
        val abbreviation: String,
        val score: String,
        val regularScore: String,
        val avatar: String,
        val voteCount: Int,
        val type: String,
        val crtRunsScored: String = "",
        val crtWicketsLost: String = "",
        val crtOvers: String = "",
        val scores: List<Int> = emptyList()
    )

    data class MovieBoxLiveSource(
        val title: String,
        val url: String,
        val resolution: String = "",
        val format: String = "",
        val audioUrl: String? = null,
        val userAgent: String = "",
        val audioUserAgent: String = "",
        val youtubeVideoId: String? = null,
        val headers: Map<String, String> = emptyMap(),
        val clearKey: String = ""
    )

    data class MovieBoxLiveMatch(
        val id: String,
        val type: String,
        val league: String,
        val round: String,
        val status: String,
        val statusLive: String,
        val startTimeMs: Long,
        val endTimeMs: Long,
        val timeDesc: String,
        val team1: MovieBoxLiveTeam,
        val team2: MovieBoxLiveTeam,
        val imageUrl: String,
        val playType: String,
        val playPath: String,
        val sources: List<MovieBoxLiveSource> = emptyList(),
        val hasReplay: Boolean = false,
        val season: String = "",
        val ftStatus: String = "",
        val stageMode: String = "",
        val leagueAvatarUrl: String = "",
        val oddsHome: Double? = null,
        val oddsDraw: Double? = null,
        val oddsAway: Double? = null
    ) {
        val isLive: Boolean
            get() = statusLive.equals("Live", ignoreCase = true) ||
                statusLive.equals("Living", ignoreCase = true) ||
                status.equals("MatchIng", ignoreCase = true) ||
                status.equals("InPlay", ignoreCase = true)
        val isEnded: Boolean
            get() = status.equals("MatchEnded", ignoreCase = true)
    }

    data class MovieBoxSportHighlight(
        val subjectId: String,
        val title: String,
        val imageUrl: String,
        val durationSec: Int = 0,
        val category: String = ""
    )

    data class MovieBoxLiveHomeData(
        val matches: List<MovieBoxLiveMatch>,
        val highlights: List<MovieBoxSportHighlight>
    )

    private fun parseLiveTeam(
        obj: JSONObject?,
        info: JSONObject? = null
    ): MovieBoxLiveTeam {
        val scoresArr = info?.optJSONArray("scores")
        val scoresList = mutableListOf<Int>()
        if (scoresArr != null) {
            for (i in 0 until scoresArr.length()) {
                scoresList.add(scoresArr.optInt(i, 0))
            }
        }
        val score = info?.optString("score")?.takeIf { it.isNotBlank() }
            ?: obj?.optString("score")?.ifBlank { "0" }
            ?: "0"
        return MovieBoxLiveTeam(
            id = obj?.optString("id").orEmpty(),
            name = obj?.optString("name").orEmpty().ifBlank { "Team" },
            abbreviation = obj?.optString("abbreviation").orEmpty().ifBlank {
                obj?.optString("name").orEmpty().take(3).uppercase()
            },
            score = score,
            regularScore = obj?.optString("regularScore").orEmpty().ifBlank { score },
            avatar = obj?.optString("avatar").orEmpty(),
            voteCount = obj?.optString("voteCount")?.toIntOrNull() ?: obj?.optInt("voteCount", 0) ?: 0,
            type = obj?.optString("type").orEmpty().lowercase(),
            crtRunsScored = info?.optString("crtRunsScored").orEmpty(),
            crtWicketsLost = info?.optString("crtWicketsLost").orEmpty(),
            crtOvers = info?.optString("crtOvers").orEmpty(),
            scores = scoresList
        )
    }

    private fun parseLiveMatchObject(obj: JSONObject): MovieBoxLiveMatch? {
        val id = obj.optString("id").ifBlank { obj.optString("matchId") }
        if (id.isBlank()) return null
        val t1 = parseLiveTeam(obj.optJSONObject("team1"), obj.optJSONObject("teamMatchInfo1"))
        val t2 = parseLiveTeam(obj.optJSONObject("team2"), obj.optJSONObject("teamMatchInfo2"))
        val leagueObj = obj.optJSONObject("leagueItem")
        val league = obj.optString("league").ifBlank {
            leagueObj?.optString("name").orEmpty()
        }.ifBlank { "Sports" }
        val leagueAvatarUrl = leagueObj?.optString("avatar").orEmpty()
        val sources = mutableListOf<MovieBoxLiveSource>()
        val seenUrls = mutableSetOf<String>()

        val liveLinesArr = obj.optJSONArray("liveLines")
        if (liveLinesArr != null) {
            for (i in 0 until liveLinesArr.length()) {
                val line = liveLinesArr.optJSONObject(i) ?: continue
                val u = line.optString("playUrl").ifBlank { line.optString("url") }.trim()
                if (u.startsWith("http") && seenUrls.add(u)) {
                    val lineName = line.optString("lineName").ifBlank { "Line ${sources.size + 1}" }
                    val lineType = when (line.optString("type").uppercase()) {
                        "LT_DEVICE" -> "Direct"
                        "LT_RELAY" -> "Relay"
                        else -> ""
                    }
                    val label = if (lineType.isNotBlank()) "$lineName ($lineType)" else lineName
                    sources.add(MovieBoxLiveSource(label, u, "Auto", "HLS"))
                }
            }
        }

        val liveSourceUrl = obj.optString("liveSourceUrl").trim()
        if (liveSourceUrl.startsWith("http") && seenUrls.add(liveSourceUrl)) {
            sources.add(MovieBoxLiveSource("Main Feed", liveSourceUrl, "Auto", "HLS"))
        }

        val playPath = obj.optString("playPath").trim()
        if (playPath.startsWith("http") && seenUrls.add(playPath)) {
            sources.add(MovieBoxLiveSource(if (sources.isEmpty()) "Live Stream" else "Backup", playPath, "Auto", "HLS"))
        }
        val playSourceArr = obj.optJSONArray("playSource")
        if (playSourceArr != null) {
            for (i in 0 until playSourceArr.length()) {
                val s = playSourceArr.optJSONObject(i) ?: continue
                val u = s.optString("url").ifBlank { s.optString("playPath") }.trim()
                if (u.startsWith("http") && seenUrls.add(u)) {
                    sources.add(
                        MovieBoxLiveSource(
                            title = s.optString("title").ifBlank { s.optString("name") }.ifBlank { "Stream ${sources.size + 1}" },
                            url = u,
                            resolution = s.optString("resolution").ifBlank { s.optString("quality") },
                            format = s.optString("format")
                        )
                    )
                }
            }
        }
        for (arrName in listOf("replay", "highlights")) {
            val arr = obj.optJSONArray(arrName) ?: continue
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                val u = r.optString("url").ifBlank { r.optString("playUrl") }.trim()
                if (u.startsWith("http") && seenUrls.add(u)) {
                    sources.add(
                        MovieBoxLiveSource(
                            title = r.optString("title").ifBlank { arrName.replaceFirstChar { it.uppercase() } },
                            url = u,
                            resolution = r.optString("resolution"),
                            format = r.optString("format")
                        )
                    )
                }
            }
        }

        var oddsHome: Double? = null
        var oddsDraw: Double? = null
        var oddsAway: Double? = null
        val oddsArr = obj.optJSONObject("oddsInfo")?.optJSONArray("oddsList")
        if (oddsArr != null) {
            for (i in 0 until oddsArr.length()) {
                val o = oddsArr.optJSONObject(i) ?: continue
                val valStr = o.optString("odds").trim()
                val parsed = valStr.toDoubleOrNull() ?: o.optDouble("odds", Double.NaN).takeIf { !it.isNaN() }
                if (parsed == null || parsed <= 0.0) continue
                when (o.optInt("type", -1)) {
                    1 -> oddsHome = parsed
                    2 -> oddsDraw = parsed
                    3 -> oddsAway = parsed
                }
            }
        }

        val img = obj.optJSONObject("image")?.optString("url").orEmpty()
        return MovieBoxLiveMatch(
            id = id,
            type = obj.optString("type").ifBlank { t1.type }.ifBlank { "football" },
            league = league,
            round = obj.optString("matchRound"),
            status = obj.optString("status"),
            statusLive = obj.optString("statusLive"),
            startTimeMs = obj.optString("startTime").toLongOrNull() ?: obj.optLong("startTime", 0L),
            endTimeMs = obj.optString("endTime").toLongOrNull() ?: obj.optLong("endTime", 0L),
            timeDesc = obj.optString("timeDesc"),
            team1 = t1,
            team2 = t2,
            imageUrl = img,
            playType = obj.optString("playType"),
            playPath = playPath,
            sources = sources,
            hasReplay = obj.optBoolean("hasReplay", false),
            season = obj.optString("season"),
            ftStatus = obj.optString("ftStatus"),
            stageMode = obj.optString("stageMode"),
            leagueAvatarUrl = leagueAvatarUrl,
            oddsHome = oddsHome,
            oddsDraw = oddsDraw,
            oddsAway = oddsAway
        )
    }

    suspend fun fetchLiveSportsHome(): MovieBoxLiveHomeData = withContext(Dispatchers.IO) {
        coroutineScope {
            val tab33Def = async {
                runCatching { apiRequest("GET", "/wefeed-mobile-bff/tab-operating?tabId=33") }.getOrNull()
            }
            val tab32Def = async {
                runCatching { apiRequest("GET", "/wefeed-mobile-bff/tab-operating?tabId=32") }.getOrNull()
            }
            val list1Def = async {
                runCatching { apiRequest("GET", "/wefeed-mobile-bff/live/match-list?page=1&perPage=20") }.getOrNull()
            }
            val list2Def = async {
                runCatching { apiRequest("GET", "/wefeed-mobile-bff/live/match-list?page=2&perPage=20") }.getOrNull()
            }

            val matchesMap = linkedMapOf<String, MovieBoxLiveMatch>()
            val highlightsMap = linkedMapOf<String, MovieBoxSportHighlight>()

            fun extractTab(tabJson: JSONObject?, defaultCat: String) {
                val items = tabJson?.optJSONObject("data")?.optJSONArray("items") ?: return
                for (i in 0 until items.length()) {
                    val block = items.optJSONObject(i) ?: continue
                    val blockTitle = block.optString("title").ifBlank { defaultCat }
                    val liveList = block.optJSONArray("liveList")
                    if (liveList != null) {
                        for (j in 0 until liveList.length()) {
                            val m = parseLiveMatchObject(liveList.optJSONObject(j) ?: continue)
                            if (m != null && !matchesMap.containsKey(m.id)) {
                                matchesMap[m.id] = m
                            }
                        }
                    }
                    val customItems = block.optJSONObject("customData")?.optJSONArray("items")
                    if (customItems != null) {
                        for (j in 0 until customItems.length()) {
                            val ci = customItems.optJSONObject(j) ?: continue
                            val sub = ci.optJSONObject("subject")
                            val sid = ci.optString("subjectId").ifBlank { sub?.optString("subjectId").orEmpty() }
                            if (sid.isBlank() || sid == "0") continue
                            val title = ci.optString("content").ifBlank { sub?.optString("title").orEmpty() }
                            if (title.isBlank()) continue
                            val img = ci.optJSONObject("image")?.optString("url")
                                ?.ifBlank { sub?.optJSONObject("cover")?.optString("url").orEmpty() }
                                .orEmpty()
                            val dur = sub?.optInt("duration", 0) ?: 0
                            if (!highlightsMap.containsKey(sid)) {
                                highlightsMap[sid] = MovieBoxSportHighlight(
                                    subjectId = sid,
                                    title = title,
                                    imageUrl = img,
                                    durationSec = dur,
                                    category = blockTitle
                                )
                            }
                        }
                    }
                }
            }

            extractTab(tab33Def.await(), "Football")
            extractTab(tab32Def.await(), "Cricket")

            for (listRes in listOf(list1Def.await(), list2Def.await())) {
                val arr = listRes?.optJSONObject("data")?.optJSONArray("list") ?: continue
                for (i in 0 until arr.length()) {
                    val m = parseLiveMatchObject(arr.optJSONObject(i) ?: continue)
                    if (m != null && !matchesMap.containsKey(m.id)) {
                        matchesMap[m.id] = m
                    }
                }
            }

            val sortedMatches = matchesMap.values.sortedWith(
                compareByDescending<MovieBoxLiveMatch> { it.isLive }
                    .thenBy { it.isEnded }
                    .thenBy { it.startTimeMs }
            )
            MovieBoxLiveHomeData(sortedMatches, highlightsMap.values.toList())
        }
    }

    suspend fun fetchLiveMatchDetail(matchId: String): MovieBoxLiveMatch? = withContext(Dispatchers.IO) {
        val res = runCatching {
            apiRequest("GET", "/wefeed-mobile-bff/live/match-detail?id=$matchId")
        }.getOrNull()
        val dataObj = res?.optJSONObject("data")
        if (dataObj != null) {
            return@withContext parseLiveMatchObject(dataObj)
        }
        val h5Res = runCatching {
            val resp = executeHttp("GET", "$H5_API_BASE/wefeed-h5api-bff/live/match-detail?id=$matchId")
            if (resp.code in 200..299) JSONObject(resp.body) else null
        }.getOrNull()
        h5Res?.optJSONObject("data")?.let { parseLiveMatchObject(it) }
    }

    suspend fun fetchSportVideoStreams(subjectId: String): List<MovieBoxLiveSource> = withContext(Dispatchers.IO) {
        val res = runCatching {
            apiRequest("GET", "/wefeed-mobile-bff/subject-api/play-info/v2?subjectId=$subjectId&se=0&ep=0")
        }.getOrNull() ?: return@withContext emptyList()
        val streams = res.optJSONObject("data")?.optJSONArray("streams") ?: return@withContext emptyList()
        val out = mutableListOf<MovieBoxLiveSource>()
        for (i in 0 until streams.length()) {
            val s = streams.optJSONObject(i) ?: continue
            val u = s.optString("url").trim()
            if (!u.startsWith("http")) continue
            val size = s.optLong("size", 0L)
            val duration = s.optInt("duration", 0)
            if (u.contains(HIGHLIGHT_PLACEHOLDER_TOKEN) || (size == 824720L && duration == 23)) {
                Log.w(TAG, "Skipping MovieBox update-placeholder highlight stream for $subjectId")
                continue
            }
            val r = s.optString("resolutions").ifBlank { "Auto" }
            out.add(
                MovieBoxLiveSource(
                    title = if (r.all { it.isDigit() }) "${r}p" else r,
                    url = u,
                    resolution = r,
                    format = s.optString("format").ifBlank { "MP4" }
                )
            )
        }
        out.sortedByDescending { it.resolution.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
    }
}
