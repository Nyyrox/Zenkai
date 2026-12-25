package com.nyyrox.aniverse.data.jiotv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Localhost API client for the pinned JioTV-Go v3.22.0 server.
 * Talks exclusively to http://127.0.0.1:<port>. Never logs mobile numbers,
 * OTPs, cookies, or tokens, and never transmits credentials externally.
 */
object JioTvGoRepository {

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val localClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }

    private val CATEGORY_NAMES = mapOf(
        5 to "Entertainment",
        6 to "Movies",
        7 to "Kids",
        8 to "Sports",
        9 to "Lifestyle",
        10 to "Infotainment",
        12 to "News",
        13 to "Music",
        15 to "Devotional",
        16 to "Business",
        17 to "Educational",
        18 to "Shopping",
        19 to "JioDarshan"
    )

    private val LANGUAGE_NAMES = mapOf(
        1 to "Hindi",
        2 to "Marathi",
        3 to "Punjabi",
        4 to "Urdu",
        5 to "Bengali",
        6 to "English",
        7 to "Malayalam",
        8 to "Tamil",
        9 to "Gujarati",
        10 to "Odia",
        11 to "Telugu",
        12 to "Bhojpuri",
        13 to "Kannada",
        14 to "Assamese",
        15 to "Nepali",
        16 to "French"
    )

    suspend fun sendOtp(baseUrl: String, mobileNumber: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = mobileNumber.filter { it.isDigit() }
        if (clean.length < 10) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid 10-digit Jio mobile number"))
        }
        val body = JSONObject().put("number", clean).toString()
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/login/sendOTP")
                .post(body.toRequestBody(JSON_MEDIA))
                .build()
            localClient.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()
                    throw IllegalStateException(msg?.ifBlank { null } ?: "OTP request failed (HTTP ${resp.code})")
                }
                val masked = if (clean.length >= 4) "******${clean.takeLast(4)}" else "****"
                masked
            }
        }
    }

    suspend fun verifyOtp(baseUrl: String, mobileNumber: String, otp: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanNum = mobileNumber.filter { it.isDigit() }
        val cleanOtp = otp.filter { it.isDigit() }
        if (cleanNum.length < 10) {
            return@withContext Result.failure(IllegalArgumentException("Invalid mobile number"))
        }
        if (cleanOtp.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("Enter the OTP received via SMS"))
        }
        val body = JSONObject()
            .put("number", cleanNum)
            .put("otp", cleanOtp)
            .toString()
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/login/verifyOTP")
                .post(body.toRequestBody(JSON_MEDIA))
                .build()
            localClient.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()
                    throw IllegalStateException(msg?.ifBlank { null } ?: "OTP verification failed (HTTP ${resp.code})")
                }
            }
        }
    }

    suspend fun logout(baseUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/logout")
                .get()
                .build()
            localClient.newCall(req).execute().use { _ -> Unit }
        }
    }

    /**
     * Fetches channels from GET /channels (JSON), falling back to GET /playlist.m3u.
     * Returns Failure with message "AUTH_REQUIRED" when session is missing or expired.
     */
    suspend fun fetchChannels(baseUrl: String): Result<List<JioTvChannel>> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        runCatching {
            val req = Request.Builder()
                .url("$cleanBase/channels")
                .header("Accept", "application/json")
                .get()
                .build()
            localClient.newCall(req).execute().use { resp ->
                if (resp.code in listOf(301, 302, 401, 403)) {
                    throw IllegalStateException("AUTH_REQUIRED")
                }
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}")
                }
                val parsed = parseChannelsJson(cleanBase, raw)
                if (parsed.isNotEmpty()) {
                    parsed
                } else {
                    fetchChannelsFromM3u(cleanBase)
                }
            }
        }
    }

    private fun parseChannelsJson(baseUrl: String, raw: String): List<JioTvChannel> {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("result") ?: return emptyList()
        val out = ArrayList<JioTvChannel>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("channel_id").ifBlank { obj.optString("id") }.trim()
            val name = obj.optString("channel_name").ifBlank { obj.optString("name") }.trim()
            if (id.isBlank() || name.isBlank()) continue

            val catId = obj.optInt("channelCategoryId", -1)
            val catStr = obj.optString("category_name").ifBlank { CATEGORY_NAMES[catId] ?: "General" }
            val langId = obj.optInt("channelLanguageId", -1)
            val langStr = obj.optString("language_name").ifBlank { LANGUAGE_NAMES[langId] ?: "Other" }
            val logoRaw = obj.optString("logoUrl").ifBlank { obj.optString("logo") }.trim()
            val logoUrl = when {
                logoRaw.startsWith("http") -> logoRaw
                logoRaw.isNotBlank() -> "$baseUrl/jtvimage/${logoRaw.trimStart('/')}"
                else -> ""
            }
            out.add(
                JioTvChannel(
                    id = id,
                    name = name,
                    category = catStr,
                    language = langStr,
                    logoUrl = logoUrl,
                    streamUrl = "$baseUrl/live/$id",
                    isHd = obj.optBoolean("isHD", false) || name.contains("HD", ignoreCase = true),
                    isCatchupAvailable = obj.optBoolean("isCatchupAvailable", false)
                )
            )
        }
        return out
    }

    private fun fetchChannelsFromM3u(baseUrl: String): List<JioTvChannel> {
        val req = Request.Builder()
            .url("$baseUrl/playlist.m3u")
            .get()
            .build()
        val raw = localClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body.string()
        }
        val out = mutableListOf<JioTvChannel>()
        var pendingName = ""
        var pendingGroup = "General"
        var pendingLogo = ""
        var pendingId = ""
        var pendingLang = "Other"
        for (line in raw.lines()) {
            val t = line.trim()
            if (t.startsWith("#EXTINF", ignoreCase = true)) {
                pendingName = t.substringAfterLast(",").trim()
                pendingGroup = Regex("""group-title="([^"]*)"""").find(t)?.groupValues?.get(1)?.ifBlank { "General" } ?: "General"
                pendingLogo = Regex("""tvg-logo="([^"]*)"""").find(t)?.groupValues?.get(1).orEmpty()
                pendingId = Regex("""tvg-id="([^"]*)"""").find(t)?.groupValues?.get(1).orEmpty()
                pendingLang = Regex("""tvg-language="([^"]*)"""").find(t)?.groupValues?.get(1)?.ifBlank { "Other" } ?: "Other"
            } else if (t.startsWith("http") && pendingName.isNotBlank()) {
                val id = pendingId.ifBlank { t.substringAfterLast("/").substringBefore("?") }
                out.add(
                    JioTvChannel(
                        id = id,
                        name = pendingName,
                        category = pendingGroup,
                        language = pendingLang,
                        logoUrl = pendingLogo,
                        streamUrl = t,
                        isHd = pendingName.contains("HD", ignoreCase = true)
                    )
                )
                pendingName = ""
            }
        }
        return out
    }

    /**
     * Streams and parses /epg.xml.gz keeping only programmes within [now-2h, now+18h]
     * to keep memory usage small.
     */
    suspend fun fetchEpg(baseUrl: String): Map<String, List<JioTvEpgProgramme>> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val req = Request.Builder()
            .url("$cleanBase/epg.xml.gz")
            .get()
            .build()
        runCatching {
            localClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyMap()
                val bodyStream: InputStream = resp.body.byteStream()
                GZIPInputStream(bodyStream).use { gz ->
                    parseEpgXml(gz)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseEpgXml(input: InputStream): Map<String, List<JioTvEpgProgramme>> {
        val now = System.currentTimeMillis()
        val windowStart = now - 2L * 3600_000L
        val windowEnd = now + 18L * 3600_000L
        val dateFmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)

        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        val map = HashMap<String, MutableList<JioTvEpgProgramme>>()
        var event = parser.eventType
        var curChannel = ""
        var curStart = 0L
        var curEnd = 0L
        var curTitle = ""
        var curDesc = ""
        var curTag = ""
        var inProgramme = false

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    curTag = parser.name.orEmpty()
                    if (curTag == "programme") {
                        inProgramme = true
                        curChannel = parser.getAttributeValue(null, "channel").orEmpty()
                        curStart = runCatching {
                            dateFmt.parse(parser.getAttributeValue(null, "start").orEmpty())?.time ?: 0L
                        }.getOrDefault(0L)
                        curEnd = runCatching {
                            dateFmt.parse(parser.getAttributeValue(null, "stop").orEmpty())?.time ?: 0L
                        }.getOrDefault(0L)
                        curTitle = ""
                        curDesc = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inProgramme) {
                        val txt = parser.text.orEmpty()
                        if (curTag == "title") curTitle += txt
                        else if (curTag == "desc") curDesc += txt
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endName = parser.name.orEmpty()
                    if (endName == "programme" && inProgramme) {
                        if (curChannel.isNotBlank() && curTitle.isNotBlank() && curEnd >= windowStart && curStart <= windowEnd) {
                            val list = map.getOrPut(curChannel) { mutableListOf() }
                            if (list.size < 6) {
                                list.add(
                                    JioTvEpgProgramme(
                                        channelId = curChannel,
                                        title = curTitle.trim(),
                                        description = curDesc.trim(),
                                        startMs = curStart,
                                        endMs = curEnd
                                    )
                                )
                            }
                        }
                        inProgramme = false
                    }
                    curTag = ""
                }
            }
            event = parser.next()
        }
        return map
    }

    fun getChannelGuide(
        epgMap: Map<String, List<JioTvEpgProgramme>>,
        channelId: String,
        nowMs: Long = System.currentTimeMillis()
    ): JioTvChannelGuide {
        val list = epgMap[channelId]?.sortedBy { it.startMs } ?: return JioTvChannelGuide()
        val nowProg = list.firstOrNull { nowMs in it.startMs..it.endMs }
        val nextProg = list.firstOrNull { it.startMs > (nowProg?.endMs ?: nowMs) }
        return JioTvChannelGuide(now = nowProg, next = nextProg)
    }
}
