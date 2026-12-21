package com.nyyrox.aniverse.data.extractor

import com.nyyrox.aniverse.data.SkipInterval
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object ReAnimeResolver {
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val client: OkHttpClient by lazy {
        val bootstrap = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val doh = runCatching {
            okhttp3.dnsoverhttps.DnsOverHttps.Builder()
                .client(bootstrap)
                .url(okhttp3.HttpUrl.Builder().scheme("https").host("cloudflare-dns.com").addPathSegment("dns-query").build())
                .bootstrapDnsHosts(
                    java.net.InetAddress.getByName("1.1.1.1"),
                    java.net.InetAddress.getByName("1.0.0.1"),
                )
                .build()
        }.getOrNull()
        OkHttpClient.Builder()
            .apply { if (doh != null) dns(doh) }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(50, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val streamCache = ConcurrentHashMap<String, DirectStreamResult>()

    fun clearStreamCache(anilistId: Int? = null, episode: Int? = null) {
        if (anilistId != null && episode != null) {
            val prefix = "$anilistId:$episode:"
            streamCache.keys.removeIf { it.startsWith(prefix) }
        } else {
            streamCache.clear()
        }
    }

    /**
     * Resolves Re:Anime direct stream mapped natively by AniList ID and episode.
     */
    suspend fun resolveStream(
        anilistId: Int,
        episode: Int,
        audio: String = "sub",
        animeTitle: String = "",
        preferredServer: String = ""
    ): DirectStreamResult? = withContext(Dispatchers.IO) {
        val targetAudio = audio.lowercase()
        val cacheKey = "$anilistId:$episode:$targetAudio:$preferredServer"
        val cached = streamCache[cacheKey]
        if (cached != null && !cached.streamUrl.contains("slopnet")) {
            return@withContext cached
        }

        // Tier 1: Client-Side Re:Anime Flix API + EncDec Decryption (Genuine FlixCloud with native + english-2 audio)
        try {
            val reanimeStream = withTimeoutOrNull(45_000L) {
                resolveReanimeFlix(anilistId, episode, targetAudio, preferredServer)
            }
            if (reanimeStream != null && !reanimeStream.streamUrl.contains("slopnet")) {
                val tagged = reanimeStream.copy(
                    serverId = "flixcloud-$targetAudio",
                    serverName = "FlixCloud",
                    audio = targetAudio
                )
                streamCache[cacheKey] = tagged
                return@withContext tagged
            }
        } catch (_: Exception) {}

        null
    }

    private suspend fun resolveReanimeFlix(
        anilistId: Int,
        episode: Int,
        audio: String,
        preferredServer: String = ""
    ): DirectStreamResult? = withContext(Dispatchers.IO) {
        try {
            val flixReq = Request.Builder()
                .url("https://reanime.to/api/flix/$anilistId/$episode")
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Referer", "https://reanime.to/")
                .addHeader("Accept", "application/json")
                .build()

            val flixJson = client.newCall(flixReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                JSONObject(resp.body.string())
            }

            if (!flixJson.optBoolean("success")) return@withContext null
            val servers = flixJson.optJSONArray("servers") ?: return@withContext null
            if (servers.length() == 0) return@withContext null

            val matchingServers = mutableListOf<JSONObject>()
            for (i in 0 until servers.length()) {
                val s = servers.optJSONObject(i) ?: continue
                val dataType = s.optString("dataType")
                if (dataType.equals(audio, ignoreCase = true) ||
                    (audio == "dub" && dataType.contains("dub", ignoreCase = true)) ||
                    (audio == "sub" && (dataType.contains("sub", ignoreCase = true) || dataType.contains("raw", ignoreCase = true)))) {
                    matchingServers.add(s)
                }
            }

            if (matchingServers.isEmpty()) {
                servers.optJSONObject(0)?.let { matchingServers.add(it) }
            }

            val sortedServers = if (preferredServer.contains("2")) {
                matchingServers.sortedByDescending { it.optString("serverName").contains("2") }
            } else {
                matchingServers.sortedByDescending { it.optString("serverName").contains("1") }
            }

            var primaryResult: DirectStreamResult? = null
            val serverOptions = mutableListOf<StreamServerOption>()

            for (server in sortedServers) {
                val res = resolveSingleFlixServer(server, audio, anilistId, episode)
                if (res != null) {
                    val isServer2 = server.optString("serverName").contains("2")
                    val sName = if (isServer2) "FlixCloud-2" else "FlixCloud"
                    val optionId = if (isServer2) "flixcloud-2-$audio" else "flixcloud-$audio"
                    serverOptions.add(
                        StreamServerOption(
                            serverId = optionId,
                            serverName = sName,
                            streamUrl = res.streamUrl,
                            isHls = true,
                            headers = res.headers
                        )
                    )
                    if (primaryResult == null) {
                        primaryResult = res
                    }
                }
            }

            primaryResult?.copy(availableServers = serverOptions)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractFlixCloudDataObject(html: String): String? {
        // CSX FlixCloud approach: find script containing video_id / data:{ and count balanced braces
        val doc = org.jsoup.Jsoup.parse(html)
        val scriptText = doc.selectFirst("script:containsData(video_id)")?.data()
            ?: doc.select("script").map { it.data() }.firstOrNull { it.contains("data:{") || it.contains("data: {") }
            ?: html

        val dataMatch = Regex("""(?:type\s*:\s*["']data["']\s*,\s*)?data\s*:\s*\{""").find(scriptText) ?: return null
        val from = scriptText.indexOf('{', dataMatch.range.first)
        if (from == -1) return null

        var depth = 0
        var inString = false
        var stringChar = '\u0000'
        var escaped = false
        var end = -1

        for (i in from until scriptText.length) {
            val ch = scriptText[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == stringChar) {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"', '\'' -> {
                    inString = true
                    stringChar = ch
                }
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        end = i
                        break
                    }
                }
            }
        }
        if (end == -1) return null
        return scriptText.substring(from, end + 1)
    }

    private fun postJsonWithRetry(
        url: String,
        body: String,
        jsonMedia: okhttp3.MediaType,
        attempts: Int = 2,
    ): JSONObject? {
        repeat(attempts) { attempt ->
            val res = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", USER_AGENT)
                    .post(body.toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    JSONObject(resp.body?.string().orEmpty())
                }
            }.getOrNull()
            if (res != null) return res
            if (attempt < attempts - 1) Thread.sleep(450L)
        }
        return null
    }

    private suspend fun resolveSingleFlixServer(
        serverObj: JSONObject,
        audio: String,
        anilistId: Int = 0,
        episode: Int = 0
    ): DirectStreamResult? = withContext(Dispatchers.IO) {
        try {
            val dataLink = serverObj.optString("dataLink")
            if (dataLink.isBlank()) return@withContext null

            // Fetch FlixCloud Embed Page (try FlixCloud referer first like CSX, fallback to ReAnime)
            var html = ""
            for (ref in listOf("https://flixcloud.cc/", "https://reanime.to/")) {
                val embedReq = Request.Builder()
                    .url(dataLink)
                    .addHeader("User-Agent", USER_AGENT)
                    .addHeader("Referer", ref)
                    .build()
                val fetched = runCatching {
                    client.newCall(embedReq).execute().use { resp ->
                        if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
                    }
                }.getOrDefault("")
                if (fetched.isNotBlank()) {
                    html = fetched
                    break
                }
            }
            if (html.isBlank()) return@withContext null

            val dataJsonStr = extractFlixCloudDataObject(html) ?: return@withContext null
            // Quote unquoted JS keys robustly and normalize single quotes/trailing commas
            val fixedJson = dataJsonStr
                .replace(Regex("""([{,])(\s*)([a-zA-Z0-9_${'$'}_]+)(\s*:)"""), """$1$2"$3"$4""")
                .replace(Regex(""",(\s*[}\]])"""), "$1")
            val dataObj = JSONObject(fixedJson)
            val subtitlesArray = dataObj.optJSONArray("subtitles")
            dataObj.remove("subtitles")

            // Decrypt Token via enc-dec.app (with 1x retry on transient timeout)
            val jsonMedia = "application/json; charset=utf-8".toMediaType()
            val tokenPayload = JSONObject().apply { put("data", dataObj) }.toString()
            val tokenRespJson = postJsonWithRetry(
                url = "https://enc-dec.app/api/dec-flixcloud?type=token",
                body = tokenPayload,
                jsonMedia = jsonMedia,
            ) ?: return@withContext null

            if (tokenRespJson.optInt("status") != 200) return@withContext null
            val tokenResult = tokenRespJson.optJSONObject("result") ?: return@withContext null
            val token = tokenResult.optString("token")
            val context = tokenResult.optJSONObject("context") ?: return@withContext null
            if (token.isBlank()) return@withContext null

            // Fetch Token M3u8 Response from Flixcloud
            val m3u8Req = Request.Builder()
                .url("https://flixcloud.cc/api/m3u8/$token")
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Referer", "https://flixcloud.cc/")
                .addHeader("Origin", "https://flixcloud.cc")
                .build()

            val streamData = client.newCall(m3u8Req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                JSONObject(resp.body?.string().orEmpty())
            }

            // Decrypt Stream URL via enc-dec.app (with 1x retry on transient timeout)
            val streamPayload = JSONObject().apply {
                val d = JSONObject().apply {
                    put("context", context)
                    put("stream_response", streamData)
                }
                put("data", d)
            }.toString()

            val streamDecResp = postJsonWithRetry(
                url = "https://enc-dec.app/api/dec-flixcloud?type=stream",
                body = streamPayload,
                jsonMedia = jsonMedia,
            ) ?: return@withContext null

            if (streamDecResp.optInt("status") != 200) return@withContext null
            val decResult = streamDecResp.optJSONObject("result") ?: return@withContext null
            val rawStream = decResult.optString("stream")
            if (rawStream.isBlank() || !rawStream.startsWith("http")) return@withContext null
            val wPayload = decResult.optJSONObject("context")?.optString("w_payload").orEmpty()

            val manifestUrl = if (wPayload.isBlank()) {
                rawStream
            } else {
                val parsedUrl = "https://enc-dec.app/api/parse-flixcloud?url=" +
                    URLEncoder.encode(rawStream, "UTF-8") +
                    "&w_payload=" + URLEncoder.encode(wPayload, "UTF-8")
                // Verify parse-flixcloud actually answers with a valid #EXTM3U; fall back to rawStream if it fails
                val parseOk = runCatching {
                    val probeReq = Request.Builder()
                        .url(parsedUrl)
                        .addHeader("User-Agent", USER_AGENT)
                        .build()
                    client.newCall(probeReq).execute().use { resp ->
                        if (!resp.isSuccessful) false
                        else resp.body?.string()?.trimStart()?.startsWith("#EXTM3U") == true
                    }
                }.getOrDefault(false)
                if (parseOk) parsedUrl else rawStream
            }

            val subtitles = mutableListOf<SubtitleTrack>()
            if (subtitlesArray != null) {
                for (i in 0 until subtitlesArray.length()) {
                    val s = subtitlesArray.optJSONObject(i) ?: continue
                    val subUrl = s.optString("url")
                    val subLabel = s.optString("language", "English")
                    if (subUrl.isNotBlank()) {
                        val urlHash = subUrl.hashCode().toUInt().toString(16)
                        subtitles.add(
                            SubtitleTrack(
                                id = "reanime-$anilistId-$episode-$urlHash-$i",
                                label = subLabel,
                                language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(subLabel),
                                url = subUrl,
                                isDefault = s.optBoolean("default", i == 0),
                                source = "FlixCloud"
                            )
                        )
                    }
                }
            }

            val flixHeaders = mapOf(
                "User-Agent" to USER_AGENT,
                "Referer" to "https://flixcloud.cc/",
                "Origin" to "https://flixcloud.cc",
                "Accept" to "*/*"
            )
            val finalPlayableUrl = DirectStreamResolver.buildProxiedStreamUrl(manifestUrl, "https://flixcloud.cc/")

            val skipObj = dataObj.optJSONObject("skip") ?: streamData.optJSONObject("skip") ?: decResult.optJSONObject("skip")
            val introObj = skipObj?.optJSONObject("intro")
                ?: dataObj.optJSONObject("intro")
                ?: dataObj.optJSONObject("intro_chapter")
                ?: streamData.optJSONObject("intro")
                ?: streamData.optJSONObject("intro_chapter")
                ?: decResult.optJSONObject("intro")
                ?: decResult.optJSONObject("intro_chapter")
            var introSkip: SkipInterval? = null
            if (introObj != null) {
                val start = introObj.optDouble("start", -1.0)
                val end = introObj.optDouble("end", -1.0)
                if (start >= 0 && end > start) {
                    introSkip = SkipInterval(Math.round(start * 1000.0), Math.round(end * 1000.0), "Intro (OP)")
                }
            }

            val outroObj = skipObj?.optJSONObject("outro")
                ?: dataObj.optJSONObject("outro")
                ?: dataObj.optJSONObject("outro_chapter")
                ?: streamData.optJSONObject("outro")
                ?: streamData.optJSONObject("outro_chapter")
                ?: decResult.optJSONObject("outro")
                ?: decResult.optJSONObject("outro_chapter")
            var outroSkip: SkipInterval? = null
            if (outroObj != null) {
                val start = outroObj.optDouble("start", -1.0)
                val end = outroObj.optDouble("end", -1.0)
                if (start >= 0 && end > start) {
                    outroSkip = SkipInterval(Math.round(start * 1000.0), Math.round(end * 1000.0), "Outro (ED)")
                }
            }

            DirectStreamResult(
                serverId = "flixcloud-$audio",
                serverName = "FlixCloud",
                streamUrl = finalPlayableUrl,
                isHls = true,
                audio = audio,
                headers = flixHeaders,
                subtitles = subtitles,
                introSkip = introSkip,
                outroSkip = outroSkip,
                isDirect = true
            )
        } catch (_: Exception) {
            null
        }
    }
}
