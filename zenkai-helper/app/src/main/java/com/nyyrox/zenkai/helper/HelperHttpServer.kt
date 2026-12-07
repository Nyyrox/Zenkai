package com.nyyrox.zenkai.helper

import android.content.Context
import android.net.Uri
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class HelperServerStats(
    val running: Boolean,
    val port: Int,
    val requestsServed: Long,
    val activeStreams: Int,
    val lastActivity: String,
    val tokenCached: Boolean,
    val tokenExpiresAt: Long,
    val lanIp: String? = null,
    val lanUrl: String? = null
)

/**
 * Local loopback HTTP/1.1 + CORS/Private-Network-Access compliant server on 127.0.0.1:48912.
 * Allows Zenkai Web (and local clients) to resolve MovieBox + CloudStream direct servers,
 * bootstrap auth tokens, and stream/download CDN media directly from the Android device.
 */
object HelperHttpServer {
    private const val TAG = "HelperHttpServer"
    const val PRIMARY_PORT = 48912
    private const val MAX_PORT = 48920
    private const val STREAM_CACHE_TTL_MS = 2 * 60 * 1000L

    @Volatile
    private var serverPort: Int = PRIMARY_PORT

    @Volatile
    private var isRunning: Boolean = false

    @Volatile
    private var serverSocket: ServerSocket? = null

    private val threadPool = Executors.newCachedThreadPool()
    private val requestsServed = AtomicLong(0L)
    private val activeStreams = AtomicInteger(0)

    @Volatile
    private var lastActivity: String = "Idle"

    private data class CachedResolve(val timestampMs: Long, val payload: String)
    private val resolveCache = ConcurrentHashMap<String, CachedResolve>()
    private val listeners = ConcurrentHashMap.newKeySet<(HelperServerStats) -> Unit>()

    @Volatile
    private var loggedFirstHealthCheck = false

    @Volatile
    private var appContext: Context? = null

    fun attachContext(ctx: Context) {
        appContext = ctx.applicationContext
    }

    private inline fun <T> withWakeLock(tagSuffix: String, block: () -> T): T {
        val pm = appContext?.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wl = runCatching {
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZenkaiHelper::$tagSuffix")?.apply {
                setReferenceCounted(false)
                acquire(90_000L)
            }
        }.getOrNull()
        return try {
            block()
        } finally {
            runCatching { if (wl?.isHeld == true) wl.release() }
        }
    }

    fun addListener(listener: (HelperServerStats) -> Unit) {
        listeners.add(listener)
        listener(stats())
    }

    fun removeListener(listener: (HelperServerStats) -> Unit) {
        listeners.remove(listener)
    }

    fun stats(): HelperServerStats {
        val ip = detectLanIp()
        val running = isRunning && serverSocket != null && serverSocket?.isClosed == false
        return HelperServerStats(
            running = running,
            port = serverPort,
            requestsServed = requestsServed.get(),
            activeStreams = activeStreams.get(),
            lastActivity = lastActivity,
            tokenCached = HelperMovieBoxResolver.hasValidCachedToken(),
            tokenExpiresAt = HelperMovieBoxResolver.cachedExpiry(),
            lanIp = ip,
            lanUrl = if (running && !ip.isNullOrBlank()) "http://$ip:$serverPort" else null
        )
    }

    fun detectLanIp(): String? = runCatching {
        val ifaces = Collections.list(NetworkInterface.getNetworkInterfaces() ?: return@runCatching null)
        val candidates = mutableListOf<Pair<Int, String>>()
        for (nif in ifaces) {
            if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
            val name = nif.name.lowercase()
            val prio = when {
                name.startsWith("wlan") -> 0
                name.startsWith("ap") || name.startsWith("softap") -> 1
                name.startsWith("eth") || name.startsWith("en") -> 2
                name.contains("tun") || name.contains("rmnet") || name.contains("ccmni") -> 9
                else -> 5
            }
            for (addr in Collections.list(nif.inetAddresses)) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress && addr.isSiteLocalAddress) {
                    val ip = addr.hostAddress.orEmpty()
                    if (ip.isNotBlank()) candidates += prio to ip
                }
            }
        }
        candidates.minByOrNull { it.first }?.second
    }.getOrNull()

    private fun notifyListeners() {
        val snap = stats()
        listeners.forEach { runCatching { it(snap) } }
    }

    fun getPort(): Int = serverPort
    fun baseUrl(): String = "http://127.0.0.1:$serverPort"
    fun lanBaseUrl(): String? = detectLanIp()?.let { "http://$it:$serverPort" }
    fun isServerRunning(): Boolean = isRunning && serverSocket != null && serverSocket?.isClosed == false

    @Synchronized
    fun start(): Boolean {
        if (isServerRunning()) {
            notifyListeners()
            return true
        }
        return try {
            var boundSocket: ServerSocket? = null
            var chosenPort = PRIMARY_PORT
            for (port in PRIMARY_PORT..MAX_PORT) {
                try {
                    val ss = ServerSocket()
                    ss.reuseAddress = true
                    // Bind 0.0.0.0 so both localhost (127.0.0.1) and same-Wi-Fi devices can reach the bridge
                    ss.bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), port), 64)
                    boundSocket = ss
                    chosenPort = port
                    break
                } catch (_: Exception) {
                }
            }
            val ss = boundSocket ?: return false
            serverSocket = ss
            serverPort = chosenPort
            isRunning = true
            loggedFirstHealthCheck = false
            val lan = detectLanIp()
            lastActivity = if (lan != null) "Listening on 127.0.0.1:$chosenPort & Wi-Fi $lan:$chosenPort" else "Listening on 127.0.0.1:$chosenPort"
            HelperLogBuffer.ok(
                "Server",
                if (lan != null) "Bridge ready: http://127.0.0.1:$chosenPort (Wi-Fi LAN: http://$lan:$chosenPort)" else "Bridge ready: http://127.0.0.1:$chosenPort"
            )
            notifyListeners()

            Thread {
                while (isRunning) {
                    try {
                        val activeSocket = serverSocket ?: break
                        if (activeSocket.isClosed) break
                        val client = activeSocket.accept()
                        threadPool.execute { handleClient(client) }
                    } catch (_: Exception) {
                        if (!isRunning) break
                    }
                }
            }.apply {
                isDaemon = true
                name = "ZenkaiHelperHttpAccept"
                start()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start server: ${e.message}", e)
            HelperLogBuffer.err("Server", "Failed to bind port: ${e.message}")
            isRunning = false
            notifyListeners()
            false
        }
    }

    @Synchronized
    fun stop() {
        isRunning = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        lastActivity = "Stopped"
        HelperLogBuffer.warn("Server", "Local bridge stopped")
        notifyListeners()
    }

    private fun handleClient(socket: Socket) {
        try {
            socket.soTimeout = 30000
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            val requestLine = readLine(input) ?: return
            val parts = requestLine.trim().split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawTarget = parts[1]

            val reqHeaders = linkedMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val idx = line.indexOf(':')
                if (idx > 0) {
                    reqHeaders[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                }
            }

            val reqOrigin = reqHeaders["origin"]
            val reqHostHeader = reqHeaders["host"]?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("0.0.0.0") }
            val proxyBaseOrigin = if (reqHostHeader != null) "http://$reqHostHeader" else "http://127.0.0.1:$serverPort"

            if (method == "OPTIONS") {
                sendOptions(output, reqOrigin)
                return
            }

            val contentLen = reqHeaders["content-length"]?.toIntOrNull()?.coerceIn(0, 1024 * 1024) ?: 0
            val bodyBytes = if (contentLen > 0) readExact(input, contentLen) else ByteArray(0)

            val uri = Uri.parse("$proxyBaseOrigin$rawTarget")
            val path = uri.path ?: "/"

            requestsServed.incrementAndGet()

            when (path) {
                "/" -> {
                    if (!loggedFirstHealthCheck) {
                        loggedFirstHealthCheck = true
                        HelperLogBuffer.info("Bridge", "Local dashboard / client connected (${reqOrigin ?: reqHostHeader ?: "browser"})")
                    }
                    val wantsJson = uri.getQueryParameter("format").equals("json", true) ||
                        reqHeaders["accept"]?.contains("application/json", true) == true
                    if (wantsJson) {
                        sendJson(output, 200, buildHealthJson(), reqOrigin)
                    } else {
                        sendHtml(output, 200, buildDashboardHtml(proxyBaseOrigin), reqOrigin)
                    }
                }

                "/health", "/api/health", "/status" -> {
                    if (!loggedFirstHealthCheck) {
                        loggedFirstHealthCheck = true
                        HelperLogBuffer.info("Bridge", "Web client connected (${reqOrigin ?: "browser"})")
                    }
                    sendJson(output, 200, buildHealthJson(), reqOrigin)
                }

                "/api/logs" -> {
                    val logs = HelperLogBuffer.snapshot()
                    val arr = JSONArray()
                    logs.forEach { e ->
                        arr.put(JSONObject().apply {
                            put("id", e.id)
                            put("time", e.timestamp)
                            put("level", e.level.name)
                            put("tag", e.tag)
                            put("message", e.message)
                        })
                    }
                    sendJson(output, 200, JSONObject().put("ok", true).put("logs", arr).toString(), reqOrigin)
                }

                "/api/moviebox/token" -> {
                    val force = uri.getQueryParameter("force") == "1" || uri.getQueryParameter("refresh") == "1"
                    lastActivity = if (force) "Refreshing MovieBox auth token" else "Serving MovieBox auth token"
                    notifyListeners()
                    val json = runCatching {
                        runBlocking { HelperMovieBoxResolver.getTokenSnapshot(force) }.toString()
                    }.getOrElse { err ->
                        JSONObject().put("success", false).put("error", err.message ?: "Token bootstrap failed").toString()
                    }
                    notifyListeners()
                    sendJson(output, 200, json, reqOrigin)
                }

                "/api/moviebox/sign" -> {
                    val targetUrl = uri.getQueryParameter("url").orEmpty()
                    if (targetUrl.isBlank()) {
                        sendJson(output, 400, """{"success":false,"error":"Missing url"}""", reqOrigin)
                        return
                    }
                    val reqMethod = uri.getQueryParameter("method") ?: "GET"
                    val reqBody = uri.getQueryParameter("body")
                    val json = runBlocking { HelperMovieBoxResolver.signRequest(reqMethod, targetUrl, reqBody) }.toString()
                    sendJson(output, 200, json, reqOrigin)
                }

                "/api/movies/servers", "/api/providers" -> {
                    val arr = JSONArray().apply {
                        put(JSONObject().put("id", "moviebox").put("label", "MovieBox").put("tags", JSONArray(listOf("Direct", "Multi audio"))))
                        put(JSONObject().put("id", "hdhub4u").put("label", "HDHub4u").put("tags", JSONArray(listOf("Direct", "IMDb", "4K"))))
                        put(JSONObject().put("id", "moviesdrive").put("label", "MoviesDrive").put("tags", JSONArray(listOf("Direct", "IMDb", "4K"))))
                        put(JSONObject().put("id", "bollyflix").put("label", "Bollyflix").put("tags", JSONArray(listOf("Direct", "Hindi", "Dual Audio"))))
                        put(JSONObject().put("id", "rogmovies").put("label", "RogMovies").put("tags", JSONArray(listOf("Direct", "Bollywood", "CDN"))))
                    }
                    sendJson(output, 200, JSONObject().put("success", true).put("servers", arr).toString(), reqOrigin)
                }

                "/api/movies/stream" -> {
                    handleMoviesStream(uri, output, reqOrigin, proxyBaseOrigin)
                }

                "/api/fetch" -> {
                    handleFetch(method, uri, reqHeaders, bodyBytes, output, reqOrigin)
                }

                "/proxy" -> {
                    handleProxy(method, uri, reqHeaders, output, reqOrigin, proxyBaseOrigin)
                }

                else -> {
                    proxyZenkaiWeb(method, rawTarget, reqHeaders, bodyBytes, output, reqOrigin)
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun handleMoviesStream(uri: Uri, output: OutputStream, reqOrigin: String?, proxyBaseOrigin: String) {
        val tmdbId = uri.getQueryParameter("id")?.toIntOrNull() ?: 0
        val type = if (uri.getQueryParameter("type").equals("tv", true)) "tv" else "movie"
        val season = (uri.getQueryParameter("s") ?: uri.getQueryParameter("season"))?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val episode = (uri.getQueryParameter("e") ?: uri.getQueryParameter("episode"))?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val title = uri.getQueryParameter("title")?.takeIf { it.isNotBlank() }
        val year = uri.getQueryParameter("year")?.takeIf { it.isNotBlank() }
        val dubId = uri.getQueryParameter("dub")?.takeIf { it.isNotBlank() }
        val imdbId = uri.getQueryParameter("imdb")?.takeIf { it.isNotBlank() }
        val server = (uri.getQueryParameter("server") ?: "moviebox").trim().lowercase()
        val fresh = uri.getQueryParameter("fresh") == "1"
        val regional = uri.getQueryParameter("regional").equals("true", true) || uri.getQueryParameter("regional") == "1"

        if (tmdbId <= 0 && title.isNullOrBlank()) {
            sendJson(output, 400, """{"success":false,"error":"Missing id or title"}""", reqOrigin)
            return
        }

        val cacheKey = "$proxyBaseOrigin|$server:$tmdbId:$type:$season:$episode:${dubId.orEmpty()}:$regional"
        if (!fresh) {
            val cached = resolveCache[cacheKey]
            if (cached != null && System.currentTimeMillis() - cached.timestampMs < STREAM_CACHE_TTL_MS) {
                lastActivity = "Served cached $server stream (${title ?: tmdbId})"
                HelperLogBuffer.info("Resolve", "Cache hit $server: ${title ?: "TMDB #$tmdbId"}")
                notifyListeners()
                sendJson(output, 200, cached.payload, reqOrigin)
                return
            }
        } else {
            resolveCache.remove(cacheKey)
            if (server == "moviebox") HelperMovieBoxResolver.invalidateToken()
        }

        lastActivity = "Resolving $server: ${title ?: "TMDB #$tmdbId"}"
        HelperLogBuffer.info("Resolve", "Fetching $server for '${title ?: "TMDB #$tmdbId"}' ($type S${season}E${episode})")
        notifyListeners()

        fun runResolveOnce(): HelperStreamResult = runCatching {
            runBlocking {
                when (server) {
                    "hdhub4u", "moviesdrive", "bollyflix", "rogmovies" -> {
                        HelperCloudStreamProviders.resolveByServer(server, tmdbId, type, season, episode, title, imdbId)
                            ?: HelperStreamResult(
                                success = false,
                                server = server,
                                title = title.orEmpty(),
                                streamUrl = "",
                                quality = "Auto",
                                error = "$server found no playable streams for this title."
                            )
                    }
                    else -> {
                        HelperMovieBoxResolver.resolveStream(tmdbId, type, season, episode, title, year, dubId, imdbId, regional)
                    }
                }
            }
        }.getOrElse { err ->
            HelperStreamResult(
                success = false,
                server = server,
                title = title.orEmpty(),
                streamUrl = "",
                quality = "Auto",
                error = err.message ?: "Stream extraction failed"
            )
        }

        var result = withWakeLock("Resolve") {
            var res = runResolveOnce()
            // Auto-retry once on failure (refreshing MovieBox token if MovieBox failed)
            if (!res.success || res.streams.isEmpty()) {
                HelperLogBuffer.warn("Resolve", "$server 1st attempt failed (${res.error ?: "empty"}), auto-retrying...")
                if (server == "moviebox") HelperMovieBoxResolver.invalidateToken()
                res = runResolveOnce()
            }
            res
        }

        val jsonPayload = serializeStreamResult(result, proxyBaseOrigin)
        if (result.success && result.streams.isNotEmpty()) {
            resolveCache[cacheKey] = CachedResolve(System.currentTimeMillis(), jsonPayload)
            lastActivity = "Ready ($server): ${result.title}"
            HelperLogBuffer.ok("Resolve", "$server ready: ${result.streams.size} stream(s), top=${result.quality}")
        } else {
            lastActivity = "Failed ($server): ${result.error ?: "No stream"}"
            HelperLogBuffer.err("Resolve", "$server failed: ${result.error ?: "No playable stream"}")
        }
        notifyListeners()
        sendJson(output, 200, jsonPayload, reqOrigin)
    }

    private fun serializeStreamResult(result: HelperStreamResult, proxyBaseOrigin: String = "http://127.0.0.1:$serverPort"): String {
        val root = JSONObject().apply {
            put("success", result.success)
            put("server", result.server)
            put("title", result.title)
            put("subjectId", result.subjectId)
            put("quality", result.quality)
            put("format", result.format)
            if (result.duration != null) put("duration", result.duration)
            put("referer", result.referer)
            put("viaHelper", true)
            if (!result.error.isNullOrBlank()) put("error", result.error)
        }

        if (!result.success || result.streams.isEmpty()) {
            root.put("streamUrl", "")
            root.put("rawStreamUrl", "")
            root.put("streams", JSONArray())
            root.put("dubs", JSONArray())
            root.put("subtitles", JSONArray())
            return root.toString()
        }

        val primaryProxied = buildProxyUrl(result.streamUrl, result.headers, format = result.format, baseOrigin = proxyBaseOrigin)
        val primaryDl = result.downloadUrl?.let { buildProxyUrl(it, result.headers, dl = true, fileName = result.downloadFileName, format = result.format, baseOrigin = proxyBaseOrigin) }
        root.put("streamUrl", primaryProxied)
        root.put("proxyStreamUrl", primaryProxied)
        root.put("rawStreamUrl", result.streamUrl)
        if (!primaryDl.isNullOrBlank()) root.put("downloadUrl", primaryDl)
        if (!result.downloadFileName.isNullOrBlank()) root.put("downloadFileName", result.downloadFileName)

        val dubsArr = JSONArray()
        result.dubs.forEach { dubsArr.put(it.toJson()) }
        root.put("dubs", dubsArr)

        val streamsArr = JSONArray()
        result.streams.forEach { s ->
            val pUrl = buildProxyUrl(s.streamUrl, s.headers, format = s.format, baseOrigin = proxyBaseOrigin)
            val dlUrl = buildProxyUrl(s.downloadUrl.ifBlank { s.streamUrl }, s.headers, dl = true, fileName = s.downloadFileName, format = s.format, baseOrigin = proxyBaseOrigin)
            streamsArr.put(JSONObject().apply {
                put("quality", s.quality)
                if (s.resolutionNum != null) put("resolutionNum", s.resolutionNum)
                put("format", s.format)
                if (s.size != null) put("size", s.size)
                if (!s.sizeLabel.isNullOrBlank()) put("sizeLabel", s.sizeLabel)
                if (s.duration != null) put("duration", s.duration)
                put("url", s.streamUrl)
                put("rawStreamUrl", s.streamUrl)
                put("streamUrl", pUrl)
                put("proxyStreamUrl", pUrl)
                put("downloadUrl", dlUrl)
                if (!s.downloadFileName.isNullOrBlank()) put("downloadFileName", s.downloadFileName)
            })
        }
        root.put("streams", streamsArr)

        val subsArr = JSONArray()
        result.subtitles.forEach { sub ->
            val subHeaders = if (sub.source.equals("MovieBox", true)) {
                mapOf("Referer" to (result.referer.ifBlank { "https://123moviesfree.club/" }), "User-Agent" to HelperHttp.CHROME_UA)
            } else {
                mapOf("Referer" to "https://opensubtitles.org/", "User-Agent" to HelperHttp.CHROME_UA)
            }
            subsArr.put(JSONObject().apply {
                put("id", sub.id)
                put("label", sub.label)
                put("language", sub.language)
                put("lang", sub.language.lowercase())
                put("url", buildProxyUrl(sub.url, subHeaders, baseOrigin = proxyBaseOrigin))
                put("rawUrl", sub.url)
                put("source", sub.source)
            })
        }
        root.put("subtitles", subsArr)
        return root.toString()
    }

    fun buildProxyUrl(
        targetUrl: String,
        headers: Map<String, String>? = null,
        dl: Boolean = false,
        fileName: String? = null,
        format: String? = null,
        baseOrigin: String = "http://127.0.0.1:$serverPort"
    ): String {
        val sb = StringBuilder("${baseOrigin.trimEnd('/')}/proxy?url=")
            .append(URLEncoder.encode(targetUrl, "UTF-8"))
        if (!headers.isNullOrEmpty()) {
            val json = JSONObject(headers as Map<*, *>).toString()
            sb.append("&headers=").append(URLEncoder.encode(json, "UTF-8"))
        }
        if (!format.isNullOrBlank() && !format.equals("hls", true)) {
            sb.append("&fmt=").append(URLEncoder.encode(format.lowercase(), "UTF-8"))
        }
        if (dl) {
            sb.append("&dl=1")
            if (!fileName.isNullOrBlank()) {
                sb.append("&fn=").append(URLEncoder.encode(fileName, "UTF-8"))
            }
        }
        return sb.toString()
    }

    private fun isSafePublicHttpUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        return host != "127.0.0.1" && host != "localhost" && host != "0.0.0.0" && host != "::1"
    }

    private fun resolveUpstreamHeaders(
        targetUrl: String,
        headersParam: String?,
        refererParam: String?,
        originParam: String?,
        uaParam: String?
    ): MutableMap<String, String> {
        val map = linkedMapOf<String, String>()
        if (!headersParam.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(headersParam)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optString(k)
                }
            }
        }
        if (!refererParam.isNullOrBlank() && map.keys.none { it.equals("referer", true) }) {
            map["Referer"] = refererParam
        }
        if (!originParam.isNullOrBlank() && map.keys.none { it.equals("origin", true) }) {
            map["Origin"] = originParam
        }
        if (!uaParam.isNullOrBlank() && map.keys.none { it.equals("user-agent", true) }) {
            map["User-Agent"] = uaParam
        }

        val host = runCatching { Uri.parse(targetUrl).host?.lowercase().orEmpty() }.getOrDefault("")
        val isWebMb = host.contains("bcdnxw") || host.contains("123moviesfree") || host.contains("sflix")
        val isNativeMb = !isWebMb && (host.contains("hakunaymatata") || host.contains("aoneroom"))
        val isAnimeSalt = host.contains("animesalt") || host.contains("ravok") || host.contains("as-cdn") || host.contains("acdn")

        if (isNativeMb) {
            map.keys.filter { it.equals("referer", true) || it.equals("origin", true) }.toList().forEach { map.remove(it) }
            map["User-Agent"] = "ExoPlayerLib/2.19.1"
        } else if (isWebMb) {
            if (map.keys.none { it.equals("referer", true) }) map["Referer"] = "https://123moviesfree.club/"
            if (map.keys.none { it.equals("user-agent", true) }) map["User-Agent"] = HelperHttp.CHROME_UA
        } else if (isAnimeSalt) {
            if (map.keys.none { it.equals("referer", true) }) map["Referer"] = "https://animesalt.cx/"
            if (map.keys.none { it.equals("user-agent", true) }) map["User-Agent"] = HelperHttp.CHROME_UA
        } else {
            if (map.keys.none { it.equals("user-agent", true) }) map["User-Agent"] = HelperHttp.CHROME_UA
        }
        return map
    }

    private fun handleFetch(
        method: String,
        uri: Uri,
        reqHeaders: Map<String, String>,
        bodyBytes: ByteArray,
        output: OutputStream,
        reqOrigin: String?
    ) {
        val targetUrl = uri.getQueryParameter("url")
        if (!isSafePublicHttpUrl(targetUrl)) {
            sendJson(output, 403, """{"error":"Invalid or disallowed target URL"}""", reqOrigin)
            return
        }
        val headersMap = resolveUpstreamHeaders(
            targetUrl!!,
            uri.getQueryParameter("headers"),
            uri.getQueryParameter("referer"),
            uri.getQueryParameter("origin"),
            uri.getQueryParameter("ua")
        )
        val reqBuilder = Request.Builder().url(targetUrl)
        headersMap.forEach { (k, v) -> if (v.isNotBlank()) reqBuilder.header(k, v) }
        reqHeaders["accept"]?.let { if (headersMap.keys.none { k -> k.equals("accept", true) }) reqBuilder.header("Accept", it) }

        if (method == "POST") {
            val ct = reqHeaders["content-type"] ?: "application/json"
            reqBuilder.post(bodyBytes.toRequestBody(ct.toMediaTypeOrNull()))
        } else {
            reqBuilder.get()
        }

        try {
            HelperHttp.sharedClient.newCall(reqBuilder.build()).execute().use { resp ->
                val respBytes = resp.body.bytes()
                val contentType = resp.header("Content-Type") ?: "application/octet-stream"
                val hdr = buildCorsHeaders(reqOrigin) +
                    "Content-Type: $contentType\r\n" +
                    "Content-Length: ${respBytes.size}\r\n" +
                    "Cache-Control: no-store\r\n"
                writeHeader(output, resp.code, reasonFor(resp.code), hdr)
                output.write(respBytes)
                output.flush()
            }
        } catch (e: Exception) {
            sendJson(output, 502, """{"error":"Fetch failed: ${e.message?.replace("\"", "'")}"}""", reqOrigin)
        }
    }

    private fun handleProxy(
        method: String,
        uri: Uri,
        reqHeaders: Map<String, String>,
        output: OutputStream,
        reqOrigin: String?,
        proxyBaseOrigin: String
    ) {
        val targetUrl = uri.getQueryParameter("url")
        if (!isSafePublicHttpUrl(targetUrl)) {
            sendJson(output, 403, """{"error":"Invalid or disallowed target URL"}""", reqOrigin)
            return
        }
        val dl = uri.getQueryParameter("dl") == "1"
        val fileName = uri.getQueryParameter("fn")?.takeIf { it.isNotBlank() }
        val customHeadersParam = uri.getQueryParameter("headers")
        val headersMap = resolveUpstreamHeaders(
            targetUrl!!,
            customHeadersParam,
            uri.getQueryParameter("referer"),
            uri.getQueryParameter("origin"),
            uri.getQueryParameter("ua")
        )

        val reqBuilder = Request.Builder().url(targetUrl)
        headersMap.forEach { (k, v) -> if (v.isNotBlank()) reqBuilder.header(k, v) }
        reqBuilder.header("Accept", "*/*")
        reqBuilder.header("Accept-Encoding", "identity")
        val rangeHeader = reqHeaders["range"]
        if (!rangeHeader.isNullOrBlank()) reqBuilder.header("Range", rangeHeader)
        if (method == "HEAD") reqBuilder.head() else reqBuilder.get()

        activeStreams.incrementAndGet()
        var headersSent = false
        withWakeLock("Proxy") {
        try {
            HelperHttp.sharedClient.newCall(reqBuilder.build()).execute().use { resp ->
                val rawCt = resp.header("Content-Type") ?: "application/octet-stream"
                val lowerPath = targetUrl.substringBefore('?').lowercase()
                val fmtHint = uri.getQueryParameter("fmt")?.lowercase().orEmpty()
                val isPlaylist = rawCt.contains("mpegurl", true) || lowerPath.endsWith(".m3u8") || lowerPath.endsWith(".m3u")

                if (isPlaylist && resp.isSuccessful && method != "HEAD") {
                    val m3u8Text = resp.body.string()
                    val rewritten = rewriteM3u8(m3u8Text, targetUrl, headersMap, proxyBaseOrigin)
                    val bytes = rewritten.toByteArray(Charsets.UTF_8)
                    val hdr = buildCorsHeaders(reqOrigin) +
                        "Content-Type: application/vnd.apple.mpegurl\r\n" +
                        "Content-Length: ${bytes.size}\r\n" +
                        "Cache-Control: no-cache\r\n"
                    headersSent = true
                    writeHeader(output, 200, "OK", hdr)
                    output.write(bytes)
                    output.flush()
                    return
                }

                // Normalize generic octet-stream content types when format is known so browser <video> decodes smoothly
                val contentType = when {
                    !rawCt.contains("octet-stream", true) -> rawCt
                    fmtHint == "mkv" || lowerPath.endsWith(".mkv") -> "video/x-matroska"
                    fmtHint == "webm" || lowerPath.endsWith(".webm") -> "video/webm"
                    fmtHint == "mp4" || lowerPath.endsWith(".mp4") -> "video/mp4"
                    else -> rawCt
                }

                val extra = StringBuilder(buildCorsHeaders(reqOrigin))
                extra.append("Content-Type: $contentType\r\n")
                resp.header("Content-Length")?.let { extra.append("Content-Length: $it\r\n") }
                resp.header("Content-Range")?.let { extra.append("Content-Range: $it\r\n") }
                val acceptRanges = resp.header("Accept-Ranges") ?: "bytes"
                extra.append("Accept-Ranges: $acceptRanges\r\n")
                if (dl) {
                    val safeFn = (fileName ?: "video.mp4").replace(Regex("[^a-zA-Z0-9._()\\[\\] -]"), "_")
                    extra.append("Content-Disposition: attachment; filename=\"$safeFn\"\r\n")
                }

                headersSent = true
                writeHeader(output, resp.code, reasonFor(resp.code), extra.toString())
                if (method != "HEAD") {
                    val bodyStream = resp.body.byteStream()
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = bodyStream.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                    }
                    output.flush()
                }
            }
        } catch (_: Exception) {
            if (!headersSent) {
                runCatching {
                    sendJson(output, 502, """{"error":"Upstream stream connection interrupted"}""", reqOrigin)
                }
            }
        } finally {
            activeStreams.decrementAndGet()
        }
        }
    }

    private fun rewriteM3u8(content: String, baseUrl: String, headers: Map<String, String>, proxyBaseOrigin: String): String {
        val baseUri = runCatching { java.net.URI(baseUrl) }.getOrNull()
        val uriAttrRegex = Regex("""URI="([^"]+)"""")
        return content.lines().joinToString("\n") { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> rawLine
                trimmed.startsWith("#") -> {
                    uriAttrRegex.replace(rawLine) { mr ->
                        val abs = resolveRelative(baseUri, mr.groupValues[1])
                        """URI="${buildProxyUrl(abs, headers, baseOrigin = proxyBaseOrigin)}""""
                    }
                }
                else -> {
                    val abs = resolveRelative(baseUri, trimmed)
                    buildProxyUrl(abs, headers, baseOrigin = proxyBaseOrigin)
                }
            }
        }
    }

    private fun resolveRelative(baseUri: java.net.URI?, ref: String): String {
        if (ref.startsWith("http://") || ref.startsWith("https://")) return ref
        return try {
            baseUri?.resolve(ref)?.toString() ?: ref
        } catch (_: Exception) {
            ref
        }
    }

    private fun buildCorsHeaders(origin: String?): String {
        val allowOrigin = if (!origin.isNullOrBlank()) origin else "*"
        return "Access-Control-Allow-Origin: $allowOrigin\r\n" +
            "Access-Control-Allow-Methods: GET, POST, HEAD, OPTIONS\r\n" +
            "Access-Control-Allow-Headers: *\r\n" +
            "Access-Control-Allow-Private-Network: true\r\n" +
            "Access-Control-Expose-Headers: Content-Range, Content-Length, Accept-Ranges, Content-Type, Content-Disposition\r\n" +
            "Vary: Origin, Access-Control-Request-Private-Network\r\n"
    }

    private fun sendOptions(output: OutputStream, origin: String?) {
        val hdr = buildCorsHeaders(origin) +
            "Access-Control-Max-Age: 86400\r\n" +
            "Content-Length: 0\r\n"
        writeHeader(output, 204, "No Content", hdr)
        output.flush()
    }

    private fun buildHealthJson(): String {
        val lanIp = detectLanIp()
        val lan = lanIp?.let { "http://$it:$serverPort" }
        return JSONObject().apply {
            put("ok", true)
            put("active", true)
            put("service", "zenkai-helper")
            put("name", "Zenkai Helper")
            put("version", BuildConfig.VERSION_NAME)
            put("port", serverPort)
            put("lanIp", lanIp ?: JSONObject.NULL)
            put("lanUrl", lan ?: JSONObject.NULL)
            put("capabilities", JSONArray(listOf(
                "direct-cdn",
                "header-rewrite",
                "moviebox-direct",
                "moviebox-token",
                "cloudstream-movies",
                "hdhub4u",
                "moviesdrive",
                "bollyflix",
                "rogmovies",
                "bcdnxw-direct",
                "hakunaymatata-direct",
                "acdn-client",
                "direct-download",
                "cors-bypass",
                "hls-rewrite",
                "proxy-fetch",
                "wifi-lan-bridge"
            )))
            put("stats", JSONObject().apply {
                put("requests", requestsServed.get())
                put("activeStreams", activeStreams.get())
                put("lastActivity", lastActivity)
                put("tokenCached", HelperMovieBoxResolver.hasValidCachedToken())
                put("tokenExpiresAt", HelperMovieBoxResolver.cachedExpiry())
            })
        }.toString()
    }

    private fun buildDashboardHtml(requestOrigin: String = "http://127.0.0.1:$serverPort"): String {
        val lanUrl = lanBaseUrl()
        val openMoviesUrl = if (lanUrl != null) "https://example.com/movies?helper=${URLEncoder.encode(lanUrl, "UTF-8")}" else "https://example.com/movies"
        val safeLanUrl = lanUrl ?: "Connect this phone to Wi-Fi to get a LAN URL"
        val lanConnected = lanUrl != null
        return """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>Zenkai Helper · Local Bridge Active</title>
<style>
  :root{--bg:#08080a;--card:#121319;--card2:#181a22;--border:rgba(255,255,255,.09);--text:#f5f5f7;--muted:#9aa0ad;--accent:#e50914;--ok:#10b981;--warn:#f59e0b;--err:#f43f5e}
  *{box-sizing:border-box}
  body{margin:0;min-height:100vh;background:radial-gradient(ellipse at top right,rgba(229,9,20,.14),transparent 45%),radial-gradient(ellipse at bottom left,rgba(16,185,129,.09),transparent 45%),var(--bg);color:var(--text);font-family:Inter,system-ui,-apple-system,Segoe UI,Roboto,sans-serif;padding:24px 16px 48px}
  .wrap{max-width:780px;margin:0 auto}
  .top{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:20px}
  .brand{display:flex;align-items:center;gap:12px}
  .logo{width:42px;height:42px;border-radius:12px;background:linear-gradient(135deg,#e50914,#991b1b);display:grid;place-items:center;font-weight:900;font-size:20px;box-shadow:0 10px 25px rgba(229,9,20,.3)}
  h1{margin:0;font-size:20px;font-weight:800;letter-spacing:-.02em}
  .sub{font-size:12px;color:var(--muted);margin-top:2px}
  .pill{display:inline-flex;align-items:center;gap:8px;padding:7px 14px;border-radius:999px;font-size:12px;font-weight:700;border:1px solid rgba(16,185,129,.35);background:rgba(16,185,129,.12);color:#6ee7b7}
  .dot{width:8px;height:8px;border-radius:50%;background:var(--ok);box-shadow:0 0 10px var(--ok);animation:pulse 1.8s infinite}
  @keyframes pulse{0%,100%{opacity:1;transform:scale(1)}50%{opacity:.5;transform:scale(.85)}}
  .hero{background:var(--card);border:1px solid var(--border);border-radius:20px;padding:20px;box-shadow:0 20px 50px rgba(0,0,0,.45)}
  .hero p{margin:6px 0 16px;color:var(--muted);font-size:13.5px;line-height:1.55}
  .cta-row{display:flex;flex-wrap:wrap;gap:10px}
  .btn{display:inline-flex;align-items:center;justify-content:center;gap:8px;padding:11px 18px;border-radius:999px;font-size:13px;font-weight:700;text-decoration:none;border:1px solid transparent;cursor:pointer;transition:.15s}
  .btn:active{transform:scale(.97)}
  .btn-primary{background:var(--accent);color:#fff;box-shadow:0 10px 25px rgba(229,9,20,.32)}
  .btn-primary:hover{background:#f6121d}
  .btn-ghost{background:var(--card2);color:var(--text);border-color:var(--border)}
  .btn-ghost:hover{border-color:rgba(255,255,255,.22)}
  .lan-box{margin-top:16px;background:rgba(16,185,129,.07);border:1px solid rgba(16,185,129,.22);border-radius:16px;padding:14px 16px;font-size:12.5px}
  .lan-code{display:inline-block;margin-top:6px;padding:6px 10px;border-radius:8px;background:#08090d;border:1px solid var(--border);font-family:ui-monospace,monospace;color:#6ee7b7;font-size:12px}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:12px;margin-top:16px}
  .stat{background:var(--card);border:1px solid var(--border);border-radius:16px;padding:14px 16px}
  .stat .k{font-size:11px;text-transform:uppercase;letter-spacing:.08em;color:var(--muted)}
  .stat .v{margin-top:6px;font-size:18px;font-weight:800}
  .card{background:var(--card);border:1px solid var(--border);border-radius:18px;padding:18px;margin-top:16px}
  .card h2{margin:0 0 12px;font-size:13px;text-transform:uppercase;letter-spacing:.09em;color:var(--muted);display:flex;align-items:center;justify-content:space-between}
  .tags{display:flex;flex-wrap:wrap;gap:8px}
  .tag{padding:6px 12px;border-radius:999px;background:var(--card2);border:1px solid var(--border);font-size:12px;font-weight:600;color:#e5e7eb}
  .tag b{color:#34d399}
  pre.logs{margin:0;max-height:290px;overflow:auto;background:#06070a;border:1px solid var(--border);border-radius:12px;padding:12px;font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:11.5px;line-height:1.55;white-space:pre-wrap;word-break:break-word}
  .l-OK{color:#6ee7b7}.l-INFO{color:#93c5fd}.l-WARN{color:#fcd34d}.l-ERR{color:#fda4af}
</style>
</head>
<body>
<div class="wrap">
  <div class="top">
    <div class="brand">
      <div class="logo">Z</div>
      <div>
        <h1>Zenkai Helper</h1>
        <div class="sub">Local &amp; Wi-Fi Bridge · $requestOrigin · v${BuildConfig.VERSION_NAME}</div>
      </div>
    </div>
    <div id="statusPill" class="pill"><span class="dot"></span><span id="statusTxt">Bridge Active &amp; Ready</span></div>
  </div>

  <div class="hero">
    <strong style="font-size:16px">Connected &amp; Ready</strong>
    <p>MovieBox auth tokens auto-refresh in the background, and HDHub4u, MoviesDrive, Bollyflix, and RogMovies streams proxy directly without Cloudflare timeouts.</p>
    <div class="cta-row">
      <a class="btn btn-primary" href="/movies">Open Zenkai Movies (Same-Wi-Fi · Instant) →</a>
      <a class="btn btn-ghost" href="https://example.com/movies" target="_blank" rel="noopener">Open Zenkai Web (HTTPS)</a>
      <button class="btn btn-ghost" onclick="refreshToken(this)">Refresh MovieBox Token</button>
    </div>
    <div class="lan-box">
      <strong>Use on any PC, Laptop, Smart TV, or other phone on the same Wi-Fi:</strong><br/>
      <span class="lan-code" id="lanCode">$safeLanUrl</span>
      ${if (lanConnected) """<div style="margin-top:8px;color:#cbd5e1;font-size:12px">Best option: open <a href="$lanUrl/movies" style="color:#6ee7b7;font-weight:700">$lanUrl/movies</a> in your PC/TV browser (no HTTPS Mixed-Content setup needed), or open <a href="$openMoviesUrl" target="_blank" rel="noopener" style="color:#93c5fd;font-weight:600">HTTPS Paired Link</a> and allow Insecure Content.</div>""" else ""}
    </div>
  </div>

  <div class="grid">
    <div class="stat"><div class="k">Requests Served</div><div class="v" id="sReq">${requestsServed.get()}</div></div>
    <div class="stat"><div class="k">Active Streams</div><div class="v" id="sStr">${activeStreams.get()}</div></div>
    <div class="stat"><div class="k">MovieBox Auth</div><div class="v" id="sTok" style="font-size:14px">Checking…</div></div>
    <div class="stat"><div class="k">Last Activity</div><div class="v" id="sAct" style="font-size:13px;font-weight:600;color:#d1d5db">Listening</div></div>
  </div>

  <div class="card">
    <h2>Direct Servers Online</h2>
    <div class="tags">
      <span class="tag"><b>●</b> MovieBox Direct</span>
      <span class="tag"><b>●</b> HDHub4u</span>
      <span class="tag"><b>●</b> MoviesDrive</span>
      <span class="tag"><b>●</b> Bollyflix</span>
      <span class="tag"><b>●</b> RogMovies</span>
      <span class="tag"><b>●</b> Same Wi-Fi Bridge</span>
    </div>
  </div>

  <div class="card">
    <h2>Live Helper Logs <button class="btn btn-ghost" style="padding:4px 10px;font-size:11px" onclick="poll()">Refresh</button></h2>
    <pre class="logs" id="logBox">Loading logs…</pre>
  </div>
</div>
<script>
async function refreshToken(btn){
  btn.disabled=true; const old=btn.textContent; btn.textContent='Refreshing…';
  try{ await fetch('/api/moviebox/token?force=1'); }catch(e){}
  btn.textContent=old; btn.disabled=false; poll();
}
function esc(s){return String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')}
async function poll(){
  try{
    const r = await fetch('/health',{cache:'no-store'});
    const d = await r.json();
    const st = d.stats||{};
    document.getElementById('sReq').textContent = st.requests ?? 0;
    document.getElementById('sStr').textContent = st.activeStreams ?? 0;
    document.getElementById('sAct').textContent = st.lastActivity || 'Idle';
    if(d.lanUrl){ document.getElementById('lanCode').textContent = d.lanUrl; }
    const tokEl = document.getElementById('sTok');
    if(st.tokenCached && st.tokenExpiresAt){
      const mins = Math.max(0, Math.round((st.tokenExpiresAt - Date.now())/60000));
      tokEl.textContent = 'Ready (' + mins + 'm left)';
      tokEl.style.color = '#6ee7b7';
    } else {
      tokEl.textContent = 'Auto-bootstrapping';
      tokEl.style.color = '#fcd34d';
    }
  }catch(e){}
  try{
    const lr = await fetch('/api/logs',{cache:'no-store'});
    const ld = await lr.json();
    const box = document.getElementById('logBox');
    const items = ld.logs || [];
    if(!items.length){ box.textContent = 'No logs yet.'; return; }
    box.innerHTML = items.map(x => '<div class="l-'+esc(x.level)+'">['+esc(x.time)+'] ['+esc(x.tag)+'] '+esc(x.message)+'</div>').join('');
  }catch(e){}
}
poll();
setInterval(poll, 3500);
</script>
</body>
</html>"""
    }

    private fun proxyZenkaiWeb(
        method: String,
        rawTarget: String,
        reqHeaders: Map<String, String>,
        bodyBytes: ByteArray,
        output: OutputStream,
        reqOrigin: String?
    ) {
        val cleanTarget = if (rawTarget.startsWith("/")) rawTarget else "/$rawTarget"
        val upstreamUrl = "https://example.com$cleanTarget"
        val reqBuilder = Request.Builder().url(upstreamUrl)
        reqBuilder.header("User-Agent", HelperHttp.CHROME_UA)
        reqHeaders["accept"]?.let { reqBuilder.header("Accept", it) }
        if (method == "POST" || method == "PUT" || method == "PATCH") {
            val ct = reqHeaders["content-type"] ?: "application/json"
            reqBuilder.method(method, bodyBytes.toRequestBody(ct.toMediaTypeOrNull()))
        } else if (method == "HEAD") {
            reqBuilder.head()
        } else {
            reqBuilder.get()
        }
        try {
            HelperHttp.sharedClient.newCall(reqBuilder.build()).execute().use { resp ->
                val respBytes = if (method == "HEAD") ByteArray(0) else resp.body.bytes()
                val contentType = resp.header("Content-Type") ?: "text/html; charset=utf-8"
                val isAsset = cleanTarget.startsWith("/assets/")
                val cacheHdr = if (isAsset) "public, max-age=86400" else "no-cache"
                val hdr = buildCorsHeaders(reqOrigin) +
                    "Content-Type: $contentType\r\n" +
                    "Content-Length: ${respBytes.size}\r\n" +
                    "Cache-Control: $cacheHdr\r\n"
                writeHeader(output, resp.code, reasonFor(resp.code), hdr)
                if (method != "HEAD" && respBytes.isNotEmpty()) {
                    output.write(respBytes)
                }
                output.flush()
            }
        } catch (e: Exception) {
            sendJson(output, 502, """{"ok":false,"error":"Failed to reach Zenkai Web: ${e.message?.replace("\"", "'")}"}""", reqOrigin)
        }
    }

    private fun sendHtml(output: OutputStream, code: Int, html: String, origin: String?) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val hdr = buildCorsHeaders(origin) +
            "Content-Type: text/html; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\n"
        writeHeader(output, code, reasonFor(code), hdr)
        output.write(bytes)
        output.flush()
    }

    private fun sendJson(output: OutputStream, code: Int, json: String, origin: String?) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        val hdr = buildCorsHeaders(origin) +
            "Content-Type: application/json; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\n"
        writeHeader(output, code, reasonFor(code), hdr)
        output.write(bytes)
        output.flush()
    }

    private fun writeHeader(output: OutputStream, code: Int, reason: String, extraHeaders: String) {
        val sb = StringBuilder()
            .append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
            .append("Connection: close\r\n")
            .append(extraHeaders)
            .append("\r\n")
        output.write(sb.toString().toByteArray(Charsets.US_ASCII))
    }

    private fun reasonFor(code: Int): String = when (code) {
        200 -> "OK"
        204 -> "No Content"
        206 -> "Partial Content"
        400 -> "Bad Request"
        403 -> "Forbidden"
        404 -> "Not Found"
        500 -> "Internal Server Error"
        502 -> "Bad Gateway"
        else -> "OK"
    }

    private fun readLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream()
        var b = input.read()
        if (b == -1) return null
        while (b != -1 && b != '\n'.code) {
            if (b != '\r'.code) buf.write(b)
            b = input.read()
        }
        return buf.toString("UTF-8")
    }

    private fun readExact(input: InputStream, length: Int): ByteArray {
        val out = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val n = input.read(out, offset, length - offset)
            if (n <= 0) break
            offset += n
        }
        return if (offset == length) out else out.copyOf(offset)
    }
}
