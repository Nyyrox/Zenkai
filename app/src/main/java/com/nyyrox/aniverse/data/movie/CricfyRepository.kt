package com.nyyrox.aniverse.data.movie

import android.util.Base64
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object CricfyRepository {
    private const val CRICFY_UA = "Mozilla/5.0 CricfyTV/7.5"
    private val STARTUP_URLS = listOf(
        "https://s1.crickfy.xyz/c/7.5-zk/5k-dx.json",
        "https://c.cricfy.sbs/c/7.5-zk/5k-dx.json"
    )

    private val S2_KEYS = listOf(
        "3hHzxYAgSGI8/ham" to "UqCvkvjecEIz842V",
        "MqeYGCT4AYKoHKrT" to "oHKrTQuPx8zl8oJ+"
    )
    private const val AG_KEY = "WT1sdkEvUlR4ckd2"
    private const val AG_IV = "Q7sKcm9LR4VaX2pN"

    private val CFJ1_T0 = byteArrayOf(
        0x1d, 0x58, 0x11, 0x68, 0x42, 0x07, 0x5b, 0x22, 0x71, 0x05, 0x2f, 0x60
    )
    private val CFJ1_T3 = byteArrayOf(
        0x47, 0x0c, 0x53, 0x2c, 0x09, 0x79, 0x24, 0x3a, 0x65, 0x16, 0x3f
    )
    private val CFJ1_T5 = byteArrayOf(
        0x06, 0x27, 0x5f, 0x0e, 0x4a, 0x34, 0x75, 0x1b, 0x44, 0x03, 0x56, 0x29, 0x6d
    )

    private val dohCache = ConcurrentHashMap<String, List<InetAddress>>()

    private val bootstrapClient: OkHttpClient by lazy {
        ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val dohDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val sys = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull()
            if (!sys.isNullOrEmpty()) return sys
            dohCache[hostname]?.let { return it }
            val resolved = resolveViaDoh(hostname)
            if (resolved.isNotEmpty()) {
                dohCache[hostname] = resolved
                return resolved
            }
            throw UnknownHostException("Unable to resolve $hostname via system DNS or DoH")
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .dns(dohDns)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    data class CricfyChannel(
        val id: String,
        val name: String,
        val slug: String,
        val category: String,
        val thumbnailUrl: String,
        val isEvent: Boolean = false,
        val directUrl: String = "",
        val directHeaders: Map<String, String> = emptyMap(),
        val clearKey: String = "",
        val team1Name: String = "",
        val team2Name: String = "",
        val team1LogoUrl: String = "",
        val team2LogoUrl: String = "",
        val sportCategory: String = "",
        val eventLeague: String = "",
        val startTimeText: String = "",
        val startTimeMs: Long = 0L,
        val endTimeMs: Long = 0L,
        val isHot: Boolean = false,
        val formatTitles: List<String> = emptyList()
    ) {
        val streamKey: String get() = if (slug.isNotBlank()) slug else id
        val categoryDisplay: String get() = if (isEvent && sportCategory.isNotBlank()) sportCategory else categoryLabel(category)
        val league: String get() = when {
            eventLeague.isNotBlank() -> eventLeague
            isEvent -> "Live Event"
            else -> categoryDisplay
        }
        val isLive: Boolean
            get() {
                if (!isEvent || startTimeMs <= 0L) return true
                val now = System.currentTimeMillis()
                val end = if (endTimeMs > startTimeMs) endTimeMs else startTimeMs + 3 * 3600_000L
                return now in startTimeMs..end
            }
        val isUpcoming: Boolean
            get() = isEvent && startTimeMs > 0L && System.currentTimeMillis() < startTimeMs
        val isEnded: Boolean
            get() {
                if (!isEvent || startTimeMs <= 0L) return false
                val end = if (endTimeMs > startTimeMs) endTimeMs else startTimeMs + 3 * 3600_000L
                return System.currentTimeMillis() > end
            }
        val statusLabel: String
            get() = when {
                !isEvent -> "LIVE"
                isLive -> "LIVE"
                isUpcoming -> countdownLabel()
                else -> "ENDED"
            }
        val formattedStartTime: String
            get() = when {
                startTimeMs > 0L -> runCatching {
                    SimpleDateFormat("hh:mm a · dd/MM", Locale.getDefault()).format(Date(startTimeMs))
                }.getOrDefault(startTimeText.ifBlank { "Scheduled" })
                startTimeText.isNotBlank() -> startTimeText
                isEvent -> "Live Event"
                else -> "Live Channel"
            }
        fun countdownLabel(): String {
            if (startTimeMs <= 0L) return "UPCOMING"
            val diff = (startTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
            val mins = diff / 60_000L
            val hrs = mins / 60L
            val days = hrs / 24L
            return when {
                days >= 1L -> "Starts in ${days}d"
                hrs >= 1L -> "Starts in ${hrs}h ${mins % 60L}m"
                mins >= 1L -> "Starts in ${mins}m"
                else -> "Starting soon"
            }
        }
        val viewers: Int get() = if (isLive) 2 else if (isHot) 1 else 0
        val team1Logo: String get() = team1LogoUrl
        val team2Logo: String get() = team2LogoUrl
    }

    data class CricfySource(
        val title: String,
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val clearKey: String = "",
        val format: String = "LIVE"
    )

    private data class StartupConfig(
        val apiUrl: String,
        val categoriesBaseUrl: String,
        val categoriesPath: String,
        val eventsPath: String,
        val sportsSlugPath: String
    )

    @Volatile
    private var cachedConfig: StartupConfig? = null

    fun categoryLabel(cat: String): String = when (cat.lowercase()) {
        "live-events" -> "Live Events"
        "sports" -> "Sports"
        "india" -> "India"
        "pakistan" -> "Pakistan"
        "bangla" -> "Bangla"
        "kolkata" -> "Kolkata"
        "news" -> "News"
        "discovery" -> "Discovery"
        "kids" -> "Kids"
        "musics" -> "Music"
        else -> cat.replace("-", " ").split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        val urls = listOf(
            "https://cloudflare-dns.com/dns-query?name=$hostname&type=A",
            "https://dns.google/resolve?name=$hostname&type=A"
        )
        for (u in urls) {
            val res = runCatching {
                val req = Request.Builder()
                    .url(u)
                    .header("Accept", "application/dns-json")
                    .build()
                bootstrapClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val json = JSONObject(resp.body.string())
                    val ans = json.optJSONArray("Answer") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until ans.length()) {
                            val obj = ans.optJSONObject(i) ?: continue
                            if (obj.optInt("type") == 1) {
                                val ip = obj.optString("data").trim()
                                if (ip.isNotBlank()) add(InetAddress.getByName(ip))
                            }
                        }
                    }
                }
            }.getOrNull()
            if (!res.isNullOrEmpty()) return res
        }
        return emptyList()
    }

    private fun httpGet(url: String, ua: String = CRICFY_UA): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            }
        }.getOrNull()
    }

    private fun decodeCfj1(raw: String): String {
        val trimmed = raw.trim().removePrefix("\uFEFF")
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return trimmed
        if (!trimmed.startsWith("cfj1:")) return trimmed
        val key32 = ByteArray(32)
        for (v8 in 0 until 32) {
            val v9 = CFJ1_T0[v8 % 12].toInt() and 0xFF
            val v10Raw = CFJ1_T3[(v8 * 3 + 1) % 11].toInt() and 0xFF
            val v11 = CFJ1_T5[(v8 * 5 + 2) % 13].toInt() and 0xFF
            val v12 = v8 and 7
            val v10 = ((v10Raw shl v12) or (v10Raw ushr (8 - v12))) and 0xFF
            key32[v8] = (v10 xor v9 xor v11 xor 90 xor v8).toByte()
        }
        val b64 = trimmed.substring(5)
            .replace("\r", "")
            .replace("\n", "")
            .replace("\t", "")
            .replace(" ", "")
        val decoded = Base64.decode(b64, Base64.DEFAULT)
        val n = decoded.size
        val out = ByteArray(n)
        for (i in 0 until n) {
            val k = key32[i % 32].toInt() and 0xFF
            val c = (i * 29 + 71) and 0xFF
            out[n - 1 - i] = ((decoded[i].toInt() and 0xFF) xor k xor c).toByte()
        }
        return String(out, Charsets.UTF_8)
    }

    private fun decodeS2(rawB64: String): String? {
        val trimmed = rawB64.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return trimmed
        val ct = runCatching { Base64.decode(trimmed, Base64.DEFAULT) }.getOrNull() ?: return null
        for ((k, iv) in S2_KEYS) {
            val pt = runCatching {
                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    SecretKeySpec(k.toByteArray(Charsets.US_ASCII), "AES"),
                    IvParameterSpec(iv.toByteArray(Charsets.US_ASCII))
                )
                String(cipher.doFinal(ct), Charsets.UTF_8).trim()
            }.getOrNull()
            if (pt != null && (pt.startsWith("{") || pt.startsWith("["))) return pt
        }
        return null
    }

    private fun swapAndReverse(s: String): String {
        val arr = s.toCharArray()
        var i = 0
        while (i < arr.size - 1) {
            val tmp = arr[i]
            arr[i] = arr[i + 1]
            arr[i + 1] = tmp
            i += 2
        }
        arr.reverse()
        return String(arr)
    }

    private fun decodeEventsPayload(rawB64: String): String? {
        val trimmed = rawB64.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return trimmed
        val s1 = runCatching {
            String(Base64.decode(trimmed, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull() ?: return null
        val u1 = swapAndReverse(s1)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(AG_KEY.toByteArray(Charsets.US_ASCII), "AES"),
            IvParameterSpec(AG_IV.toByteArray(Charsets.US_ASCII))
        )
        if (u1.endsWith("abcdefghijklmnop")) {
            val ct = Base64.decode(u1.dropLast(16).trim(), Base64.DEFAULT)
            val pt = String(cipher.doFinal(ct), Charsets.UTF_8)
            val u2 = swapAndReverse(pt).replace(Regex("[^A-Za-z0-9+/=]"), "").replace("=", "")
            val padded = u2 + "=".repeat((4 - u2.length % 4) % 4)
            return String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
        }
        val ct = runCatching { Base64.decode(u1, Base64.DEFAULT) }.getOrNull() ?: return null
        val pt = runCatching { cipher.doFinal(ct) }.getOrNull() ?: return null
        if (pt.size <= 16) return null
        val tail = String(pt, 16, pt.size - 16, Charsets.UTF_8)
        return when {
            tail.startsWith(":") -> "[{\"event\"$tail"
            tail.startsWith("\"") -> "[{\"e\":$tail"
            else -> {
                val idx = listOf(tail.indexOf('['), tail.indexOf('{')).filter { it >= 0 }.minOrNull() ?: return null
                tail.substring(idx)
            }
        }
    }

    private suspend fun getConfig(): StartupConfig? {
        cachedConfig?.let { return it }
        for (url in STARTUP_URLS) {
            val raw = httpGet(url) ?: continue
            val dec = runCatching { decodeCfj1(raw) }.getOrNull() ?: continue
            val obj = runCatching { JSONObject(dec) }.getOrNull() ?: continue
            val apiUrl = ensureTrailingSlash(obj.optString("api_url"))
            val catsBase = ensureTrailingSlash(obj.optString("categories_base_url").ifBlank { apiUrl })
            val cfg = StartupConfig(
                apiUrl = apiUrl,
                categoriesBaseUrl = catsBase,
                categoriesPath = obj.optString("categories_path", "cats.txt").trimStart('/'),
                eventsPath = obj.optString("events_path", "events.txt").trimStart('/'),
                sportsSlugPath = obj.optString("sports_slug_path", "categories/sports.txt").trimStart('/')
            )
            cachedConfig = cfg
            return cfg
        }
        return null
    }

    private fun ensureTrailingSlash(url: String): String =
        if (url.isBlank() || url.endsWith("/")) url else "$url/"

    private fun cleanImageUrl(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isBlank() || s.equals("null", ignoreCase = true)) return ""
        return if (s.startsWith("http://", ignoreCase = true)) "https://${s.substring(7)}" else s
    }

    private fun parseCricfyTimestampMs(raw: String?): Long {
        val s = raw?.trim().orEmpty()
        if (s.isBlank() || s.equals("null", ignoreCase = true)) return 0L
        val formats = listOf(
            "yyyy/MM/dd HH:mm:ss Z",
            "yyyy-MM-dd HH:mm:ss Z",
            "yyyy/MM/dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in formats) {
            val ms = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    if (!pattern.contains("Z")) {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }
                }.parse(s)?.time ?: 0L
            }.getOrDefault(0L)
            if (ms > 0L) return ms
        }
        return 0L
    }

    private fun parseS2ChannelArray(jsonText: String, catKey: String, isEvent: Boolean): List<CricfyChannel> {
        val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<CricfyChannel>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("publish", "1") == "0") continue
            val id = o.optString("id").trim()
            val title = o.optString("title").trim()
            val slug = o.optString("slug").trim()
            if (title.isBlank() || slug.isBlank()) continue

            val evInfo = o.optJSONObject("eventInfo")
            val eventLogo = cleanImageUrl(evInfo?.optString("eventLogo"))
            val img = cleanImageUrl(o.optString("image")).ifBlank { eventLogo }
            val sportCat = evInfo?.optString("eventCat")?.trim().orEmpty()
                .ifBlank { evInfo?.optString("eventName")?.trim().orEmpty() }
            val league = evInfo?.optString("eventType")?.trim().orEmpty()
                .ifBlank { evInfo?.optString("eventName")?.trim().orEmpty() }
            val teamA = evInfo?.optString("teamA")?.trim().orEmpty()
            val teamB = evInfo?.optString("teamB")?.trim().orEmpty()
            val teamAFlag = cleanImageUrl(evInfo?.optString("teamAFlag"))
            val teamBFlag = cleanImageUrl(evInfo?.optString("teamBFlag"))
            val startTime = evInfo?.optString("startTime")?.trim().orEmpty()
                .takeIf { it.isNotBlank() && !it.equals("null", true) }.orEmpty()
            val endTime = evInfo?.optString("endTime")?.trim().orEmpty()
                .takeIf { it.isNotBlank() && !it.equals("null", true) }.orEmpty()
            val startMs = parseCricfyTimestampMs(startTime)
            val endMs = parseCricfyTimestampMs(endTime)
            val isHot = (evInfo?.optInt("isHot", 0) ?: 0) > 0
            val fmtArr = o.optJSONArray("formats")
            val fmtTitles = buildList {
                if (fmtArr != null) {
                    for (j in 0 until fmtArr.length()) {
                        val ft = fmtArr.optJSONObject(j)?.optString("title")?.trim().orEmpty()
                        if (ft.isNotBlank()) add(ft)
                    }
                }
            }

            out.add(
                CricfyChannel(
                    id = id.ifBlank { slug },
                    name = title,
                    slug = slug,
                    category = catKey,
                    thumbnailUrl = img,
                    isEvent = isEvent,
                    team1Name = teamA,
                    team2Name = teamB,
                    team1LogoUrl = teamAFlag,
                    team2LogoUrl = teamBFlag,
                    sportCategory = sportCat,
                    eventLeague = league,
                    startTimeText = startTime,
                    startTimeMs = startMs,
                    endTimeMs = endMs,
                    isHot = isHot,
                    formatTitles = fmtTitles
                )
            )
        }
        return if (isEvent) {
            out.sortedWith(
                compareBy<CricfyChannel> {
                    when {
                        it.isLive -> 0
                        it.isUpcoming -> 1
                        else -> 2
                    }
                }.thenBy { if (it.startTimeMs > 0L) it.startTimeMs else Long.MAX_VALUE }
            )
        } else {
            out
        }
    }

    suspend fun fetchCatalog(): Map<String, List<CricfyChannel>> = withContext(Dispatchers.IO) {
        val cfg = getConfig() ?: return@withContext emptyMap()
        val result = linkedMapOf<String, List<CricfyChannel>>()

        coroutineScope {
            val liveEventsDef = async {
                val raw = httpGet("${cfg.categoriesBaseUrl}categories/live-events.txt") ?: return@async emptyList()
                val dec = decodeS2(raw) ?: return@async emptyList()
                parseS2ChannelArray(dec, "live-events", isEvent = true)
            }
            val sportsDef = async {
                val raw = httpGet("${cfg.categoriesBaseUrl}${cfg.sportsSlugPath}") ?: return@async emptyList()
                val dec = decodeS2(raw) ?: return@async emptyList()
                parseS2ChannelArray(dec, "sports", isEvent = false)
            }
            val eventsList = liveEventsDef.await()
            if (eventsList.isNotEmpty()) result["live-events"] = eventsList

            val sportsList = sportsDef.await()
            if (sportsList.isNotEmpty()) result["sports"] = sportsList
        }

        result
    }

    suspend fun resolveSources(channel: CricfyChannel): List<CricfySource> = withContext(Dispatchers.IO) {
        if (channel.directUrl.isNotBlank()) {
            return@withContext listOf(
                CricfySource(
                    title = channel.name,
                    url = channel.directUrl,
                    headers = channel.directHeaders,
                    clearKey = channel.clearKey
                )
            )
        }
        val cfg = getConfig() ?: return@withContext emptyList()
        val raw = httpGet("${cfg.categoriesBaseUrl}channels/${channel.slug}.txt") ?: return@withContext emptyList()
        val dec = decodeS2(raw) ?: return@withContext emptyList()
        val root = runCatching { JSONObject(dec) }.getOrNull() ?: return@withContext emptyList()
        val arr = root.optJSONArray("streamUrls") ?: return@withContext emptyList()

        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "Stream ${i + 1}").trim()
                val rawLink = o.optString("link").trim()
                if (rawLink.isBlank()) continue
                val (cleanUrl, headers) = splitLinkAndHeaders(rawLink)
                val clearKey = o.optString("api").trim()
                add(
                    CricfySource(
                        title = title,
                        url = cleanUrl,
                        headers = headers,
                        clearKey = clearKey,
                        format = if (cleanUrl.contains(".mpd", ignoreCase = true)) "DASH" else "HLS"
                    )
                )
            }
        }
    }

    private fun splitLinkAndHeaders(rawLink: String): Pair<String, Map<String, String>> {
        val parts = rawLink.split("|")
        val baseUrl = parts.firstOrNull()?.trim().orEmpty()
        if (parts.size <= 1) return baseUrl to emptyMap()
        val headers = linkedMapOf<String, String>()
        for (i in 1 until parts.size) {
            val token = parts[i].trim()
            val eqIdx = token.indexOf('=')
            if (eqIdx <= 0) continue
            val k = token.substring(0, eqIdx).trim().lowercase()
            val v = token.substring(eqIdx + 1).trim()
            if (v.isBlank()) continue
            when (k) {
                "user-agent" -> headers["User-Agent"] = v
                "referer", "referrer" -> headers["Referer"] = v
                "origin" -> headers["Origin"] = v
                "cookie" -> headers["Cookie"] = v
                else -> headers[token.substring(0, eqIdx).trim()] = v
            }
        }
        return baseUrl to headers
    }
}
