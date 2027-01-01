package com.nyyrox.aniverse.data.extractor

import android.util.Base64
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
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object ReAnimeResolver {
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val client: OkHttpClient by lazy {
        com.nyyrox.aniverse.player.ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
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

        // Tier 0: Fast edge resolution via zenkai.cfd + Lovable HTTP/2 proxy (matches Web speed)
        val isFlix2 = preferredServer.contains("2")
        val fastEdge = runCatching {
            withTimeoutOrNull(5_500L) {
                ZenkaiBackendResolver.fetchStream(
                    anilistId = anilistId,
                    episode = episode,
                    server = if (isFlix2) "flixcloud-2" else "flixcloud",
                    isDub = targetAudio == "dub",
                    animeTitle = animeTitle
                )
            }
        }.getOrNull()
        if (fastEdge != null && !fastEdge.streamUrl.contains("slopnet")) {
            val tagged = fastEdge.copy(
                serverId = if (isFlix2) "flixcloud-2-$targetAudio" else "flixcloud-$targetAudio",
                serverName = if (isFlix2) "FlixCloud 2" else "FlixCloud 1",
                audio = targetAudio
            )
            streamCache[cacheKey] = tagged
            return@withContext tagged
        }

        // Tier 1: Client-Side Re:Anime Flix API + Local WASM/AES Decryption
        try {
            val reanimeStream = withTimeoutOrNull(65_000L) {
                resolveReanimeFlix(anilistId, episode, targetAudio, preferredServer)
            }
            if (reanimeStream == null) {
                android.util.Log.w("ReAnimeResolver", "resolveStream returned null for $anilistId ep=$episode audio=$targetAudio pref=$preferredServer")
            }
            if (reanimeStream != null && !reanimeStream.streamUrl.contains("slopnet")) {
                val isFlix2 = preferredServer.contains("2")
                val tagged = reanimeStream.copy(
                    serverId = if (isFlix2) "flixcloud-2-$targetAudio" else "flixcloud-$targetAudio",
                    serverName = if (isFlix2) "FlixCloud 2" else "FlixCloud 1",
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
                if (!resp.isSuccessful) {
                    android.util.Log.w("ReAnimeResolver", "reanime api HTTP ${resp.code} for $anilistId/$episode")
                    return@withContext null
                }
                JSONObject(resp.body.string())
            }

            if (!flixJson.optBoolean("success")) {
                android.util.Log.w("ReAnimeResolver", "reanime api success=false for $anilistId/$episode")
                return@withContext null
            }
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
                    val sName = if (isServer2) "FlixCloud 2" else "FlixCloud 1"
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
                        break
                    }
                }
            }

            primaryResult?.copy(availableServers = serverOptions)
        } catch (e: Exception) {
            android.util.Log.w("ReAnimeResolver", "resolveReanimeFlix error: ${e.message}", e)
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
            if (html.isBlank()) {
                android.util.Log.w("ReAnimeResolver", "Empty embed html for $dataLink")
                return@withContext null
            }

            val dataJsonStr = extractFlixCloudDataObject(html)
            if (dataJsonStr == null) {
                android.util.Log.w("ReAnimeResolver", "extractFlixCloudDataObject returned null for $dataLink (len=${html.length})")
                return@withContext null
            }
            // Quote unquoted JS keys robustly and normalize single quotes/trailing commas
            val fixedJson = dataJsonStr
                .replace(Regex("""([{,])(\s*)([a-zA-Z0-9_${'$'}_]+)(\s*:)"""), """$1$2"$3"$4""")
                .replace(Regex(""",(\s*[}\]])"""), "$1")
            val dataObj = JSONObject(fixedJson)
            val subtitlesArray = dataObj.optJSONArray("subtitles")

            // 100% local WASM + PBKDF2-HMAC-SHA256 + AES-CBC decryption (zero external decrypt API reliance)
            val localDec = decryptFlixcloudLocal(dataObj)
            val rawStream = localDec.first
            val pkB64 = localDec.second
            android.util.Log.w("ReAnimeResolver", "Decrypted ${serverObj.optString("serverName")}: url=${rawStream.take(60)} pkLen=${pkB64.length}")
            if (rawStream.isBlank() || !rawStream.startsWith("http")) return@withContext null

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

            val flixHeaders = buildMap {
                put("User-Agent", USER_AGENT)
                put("Referer", "https://flixcloud.cc/")
                put("Origin", "https://flixcloud.cc")
                put("Accept", "*/*")
                if (pkB64.isNotBlank()) put("X-Flix-Pk", pkB64)
            }
            val finalPlayableUrl = com.nyyrox.aniverse.player.StreamProxyServer.buildProxyUrl(rawStream, flixHeaders)

            val skipObj = dataObj.optJSONObject("skip")
            val introObj = skipObj?.optJSONObject("intro")
                ?: dataObj.optJSONObject("intro")
                ?: dataObj.optJSONObject("intro_chapter")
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
            var outroSkip: SkipInterval? = null
            if (outroObj != null) {
                val start = outroObj.optDouble("start", -1.0)
                val end = outroObj.optDouble("end", -1.0)
                if (start >= 0 && end > start) {
                    outroSkip = SkipInterval(Math.round(start * 1000.0), Math.round(end * 1000.0), "Outro (ED)")
                }
            }

            val isServer2 = serverObj.optString("serverName").contains("2")
            DirectStreamResult(
                serverId = if (isServer2) "flixcloud-2-$audio" else "flixcloud-$audio",
                serverName = if (isServer2) "FlixCloud 2" else "FlixCloud 1",
                streamUrl = finalPlayableUrl,
                isHls = true,
                audio = audio,
                headers = flixHeaders,
                subtitles = subtitles,
                introSkip = introSkip,
                outroSkip = outroSkip,
                isDirect = true
            )
        } catch (e: Exception) {
            android.util.Log.w("ReAnimeResolver", "resolveSingleFlixServer error for ${serverObj.optString("serverName")}: ${e.message}", e)
            null
        }
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, iterations: Int, keyLenBytes: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        val out = ByteArray(keyLenBytes)
        val blockLen = 32
        var offset = 0
        var blockIndex = 1
        while (offset < keyLenBytes) {
            val blockInput = ByteArray(salt.size + 4)
            System.arraycopy(salt, 0, blockInput, 0, salt.size)
            blockInput[salt.size] = ((blockIndex ushr 24) and 0xFF).toByte()
            blockInput[salt.size + 1] = ((blockIndex ushr 16) and 0xFF).toByte()
            blockInput[salt.size + 2] = ((blockIndex ushr 8) and 0xFF).toByte()
            blockInput[salt.size + 3] = (blockIndex and 0xFF).toByte()
            var u = mac.doFinal(blockInput)
            val t = u.copyOf()
            for (i in 1 until iterations) {
                u = mac.doFinal(u)
                for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
            }
            val copyLen = minOf(blockLen, keyLenBytes - offset)
            System.arraycopy(t, 0, out, offset, copyLen)
            offset += copyLen
            blockIndex++
        }
        return out
    }

    private fun readLeb(bytes: ByteArray, startIdx: Int): Pair<Int, Int> {
        var value = 0
        var shift = 0
        var idx = startIdx
        while (idx < bytes.size) {
            val b = bytes[idx++].toInt() and 0xFF
            value = value or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) break
            shift += 7
        }
        return value to idx
    }

    internal fun extractPkFromWasmB64(wPayloadB64: String): String = runCatching {
        if (wPayloadB64.isBlank()) return@runCatching ""
        extractPkFromWasm(Base64.decode(wPayloadB64, Base64.DEFAULT))
    }.getOrDefault("")

    private fun extractPkFromWasm(wasm: ByteArray): String {
        var pos = 8
        while (pos < wasm.size) {
            val section = wasm[pos++].toInt() and 0xFF
            val (size, nextPos) = readLeb(wasm, pos)
            pos = nextPos
            if (section == 11) {
                val (count, segStart) = readLeb(wasm, pos)
                if (count > 0) {
                    var p = segStart
                    val (_, afterMem) = readLeb(wasm, p)
                    p = afterMem
                    while (p < pos + size && (wasm[p].toInt() and 0xFF) != 0x0B) p++
                    if (p < pos + size) p++
                    val (dataLen, dataStart) = readLeb(wasm, p)
                    if (dataLen >= 64 && dataStart + 64 <= wasm.size) {
                        val pk = ByteArray(32)
                        for (i in 0 until 32) {
                            pk[i] = (wasm[dataStart + i].toInt() xor wasm[dataStart + 32 + i].toInt()).toByte()
                        }
                        return Base64.encodeToString(pk, Base64.NO_WRAP)
                    }
                }
                break
            }
            pos += size
        }
        return ""
    }

    private fun runWasmDecrypt(
        wasm: ByteArray,
        fragment: ByteArray,
        keyFragment: ByteArray,
        tokenBytes: ByteArray,
        seedNum: Long
    ): ByteArray {
        var pos = 8
        while (pos < wasm.size) {
            val section = wasm[pos++].toInt() and 0xFF
            val (size, nextPos) = readLeb(wasm, pos)
            pos = nextPos
            if (section == 10) {
                val (_, bodyMeta) = readLeb(wasm, pos)
                val (firstBodySize, firstBodyStart) = readLeb(wasm, bodyMeta)
                pos = firstBodyStart + firstBodySize
                break
            }
            pos += size
        }
        val (fnSize, fnStart) = readLeb(wasm, pos)
        val body = wasm.copyOfRange(fnStart, minOf(wasm.size, fnStart + fnSize))
        val xorEnd = intArrayOf(32, 2, 32, 5, 106, 45, 0, 0, 115, 33, 6)
        var transformStart = -1
        outer@ for (i in 0 until body.size - xorEnd.size) {
            for (j in xorEnd.indices) {
                if ((body[i + j].toInt() and 0xFF) != xorEnd[j]) continue@outer
            }
            transformStart = i + xorEnd.size
            break
        }
        require(transformStart >= 0) { "WASM transform start not found" }
        var transformEnd = -1
        var step = 36
        for (i in transformStart until body.size - 4) {
            if ((body[i].toInt() and 0xFF) == 32 && (body[i + 1].toInt() and 0xFF) == 5 && (body[i + 2].toInt() and 0xFF) == 65) {
                val (v, nextI) = readLeb(body, i + 3)
                if (nextI < body.size && (body[nextI].toInt() and 0xFF) == 108) {
                    transformEnd = i
                    step = v
                    break
                }
            }
        }
        require(transformEnd >= 0) { "WASM keystream not found" }
        val code = body.copyOfRange(transformStart, transformEnd)

        fun transform(inputByte: Int): Int {
            var local = inputByte and 0xFF
            val stack = ArrayList<Int>(16)
            var idx = 0
            while (idx < code.size) {
                when (code[idx++].toInt() and 0xFF) {
                    32 -> {
                        val (li, ni) = readLeb(code, idx); idx = ni
                        stack.add(if (li == 6) local else 0)
                    }
                    33 -> {
                        val (li, ni) = readLeb(code, idx); idx = ni
                        val v = stack.removeAt(stack.lastIndex)
                        if (li == 6) local = v and 0xFF
                    }
                    65 -> {
                        val (v, ni) = readLeb(code, idx); idx = ni
                        stack.add(v)
                    }
                    106 -> { val r = stack.removeAt(stack.lastIndex); val l = stack.removeAt(stack.lastIndex); stack.add((l + r) and 0xFF) }
                    107 -> { val r = stack.removeAt(stack.lastIndex); val l = stack.removeAt(stack.lastIndex); stack.add((l - r + 256) and 0xFF) }
                    113 -> { val r = stack.removeAt(stack.lastIndex); val l = stack.removeAt(stack.lastIndex); stack.add((l and r) and 0xFF) }
                    114 -> { val r = stack.removeAt(stack.lastIndex); val l = stack.removeAt(stack.lastIndex); stack.add((l or r) and 0xFF) }
                    115 -> { val r = stack.removeAt(stack.lastIndex); val l = stack.removeAt(stack.lastIndex); stack.add((l xor r) and 0xFF) }
                    116 -> { val r = stack.removeAt(stack.lastIndex); val l = stack.removeAt(stack.lastIndex); stack.add((l shl (r and 7)) and 0xFF) }
                    118 -> { val r = stack.removeAt(stack.lastIndex); val l = stack.removeAt(stack.lastIndex); stack.add((l ushr (r and 7)) and 0xFF) }
                }
            }
            return local
        }

        val out = ByteArray(fragment.size)
        for (i in fragment.indices) {
            val v = (fragment[i].toInt() and 0xFF) xor (keyFragment[i].toInt() and 0xFF) xor (tokenBytes[i].toInt() and 0xFF)
            out[i] = ((transform(v) xor ((i.toLong() * step.toLong() + seedNum).toInt())) and 0xFF).toByte()
        }
        return out
    }

    private fun decryptFlixcloudLocal(data: JSONObject): Pair<String, String> {
        val seed = data.optString("obfuscation_seed")
        require(seed.isNotBlank()) { "obfuscation_seed missing" }

        var first = seed
        repeat(3) { i -> first = sha256Hex(first + i) }
        var second = first
        repeat(3) { i -> second = sha256Hex(second + i) }

        val keyField = "kf_" + first.substring(8, 16)
        val ivField = "ivf_" + first.substring(16, 24)
        val containerName = "cd_" + first.substring(24, 32)
        val arrayName = "ad_" + first.substring(32, 40)
        val objectName = "od_" + first.substring(40, 48)
        val tokenField = first.substring(48, 64) + "_" + first.substring(56, 64)
        val keyFrag2Field = second.substring(0, 16) + "_" + second.substring(16, 24)

        val cryptoObj = data.getJSONObject("obfuscated_crypto_data")
            .getJSONObject(containerName)
            .getJSONArray(arrayName)
            .getJSONObject(0)
            .getJSONObject(objectName)

        val fragment = Base64.decode(cryptoObj.getString(keyField), Base64.DEFAULT)
        val iv = Base64.decode(cryptoObj.getString(ivField), Base64.DEFAULT)
        val keyFragment = Base64.decode(data.getString(keyFrag2Field), Base64.DEFAULT)
        val token = data.getString(tokenField)

        val tokenReq = Request.Builder()
            .url("https://flixcloud.cc/api/m3u8/$token")
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Referer", "https://flixcloud.cc/")
            .addHeader("Origin", "https://flixcloud.cc")
            .build()
        val tokenData = client.newCall(tokenReq).execute().use { resp ->
            check(resp.isSuccessful) { "Token API ${resp.code}" }
            JSONObject(resp.body?.string().orEmpty())
        }

        val videoKey = sha256Hex("${token}vid").substring(0, 10)
        val tokenKey = sha256Hex("${token}key").substring(0, 10)
        val videoBytes = Base64.decode(tokenData.getString(videoKey), Base64.DEFAULT)
        val tokenBytes = Base64.decode(tokenData.getString(tokenKey), Base64.DEFAULT)

        val wasmPayload = Base64.decode(data.optString("w_payload"), Base64.DEFAULT)
        require(wasmPayload.isNotEmpty()) { "w_payload missing" }

        val seedNumber = java.lang.Long.parseLong(seed.substring(0, 8), 16)
        val wasmOut = runWasmDecrypt(wasmPayload, fragment, keyFragment, tokenBytes, seedNumber)
        val pkB64 = extractPkFromWasm(wasmPayload)

        val derived = pbkdf2HmacSha256(wasmOut, seed.toByteArray(Charsets.UTF_8), 1000, 32)
        for (i in 0 until 32) {
            derived[i] = (derived[i].toInt() xor seed[i % seed.length].code).toByte()
        }
        val aesKeyBytes = MessageDigest.getInstance("SHA-256").digest(derived)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKeyBytes, "AES"), IvParameterSpec(iv))
        val plain = cipher.doFinal(videoBytes)
        val url = String(plain, Charsets.UTF_8).trim().trimEnd('\u0000')
        require(url.startsWith("http")) { "Unexpected decrypted URL" }
        return url to pkB64
    }
}
