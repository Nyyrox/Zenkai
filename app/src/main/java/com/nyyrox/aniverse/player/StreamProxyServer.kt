package com.nyyrox.aniverse.player

import android.util.Log
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * Client-Side Local HTTP Stream Proxy Server.
 * Runs on http://127.0.0.1:$port inside the application.
 *
 * Solves CDN blocking, CORS errors, and player 403 Forbidden issues by:
 * 1. Listening on 127.0.0.1 loopback interface.
 * 2. Forwarding requests to upstream CDNs with authentic browser Referer, Origin,
 *    Cookie, and User-Agent headers.
 * 3. Dynamically parsing and rewriting HLS (.m3u8) playlists so all nested
 *    sub-playlists, encryption keys, and .ts segment chunks automatically route
 *    through the local proxy with appropriate headers.
 * 4. Handling Range request headers for native seeking support in ExoPlayer.
 */
object StreamProxyServer {
    private const val TAG = "StreamProxyServer"
    private const val DEFAULT_START_PORT = 8765
    private const val MAX_PORT = 8800

    @Volatile
    private var serverPort = DEFAULT_START_PORT

    @Volatile
    private var isRunning = false

    private var serverSocket: ServerSocket? = null
    private val threadPool = Executors.newCachedThreadPool()

    @Volatile
    private var watchdogStarted = false

    @Synchronized
    fun start() {
        startWatchdog()
        if (isRunning && serverSocket != null && serverSocket?.isClosed == false) return

        try {
            var port = DEFAULT_START_PORT
            while (port < MAX_PORT) {
                try {
                    val ss = ServerSocket()
                    ss.reuseAddress = true
                    ss.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 50)
                    serverSocket = ss
                    serverPort = port
                    break
                } catch (_: Exception) {
                    port++
                }
            }
            isRunning = true
            Log.i(TAG, "🚀 Local Stream Proxy listening on http://127.0.0.1:$serverPort")

            val listenerThread = Thread {
                while (isRunning) {
                    try {
                        val ss = serverSocket
                        if (ss == null || ss.isClosed) {
                            if (isRunning) {
                                isRunning = false
                                start()
                            }
                            break
                        }
                        val clientSocket = ss.accept()
                        threadPool.execute {
                            handleClient(clientSocket)
                        }
                    } catch (e: Exception) {
                        if (!isRunning) break
                        try { Thread.sleep(200) } catch (_: Exception) {}
                    }
                }
            }
            listenerThread.isDaemon = true
            listenerThread.name = "AniverseLocalStreamProxy"
            listenerThread.start()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start LocalStreamProxy: ${e.message}", e)
        }
    }

    private fun startWatchdog() {
        if (watchdogStarted) return
        watchdogStarted = true
        val watchdog = Thread {
            while (true) {
                try {
                    Thread.sleep(2500)
                    if (!isRunning || serverSocket == null || serverSocket?.isClosed == true) {
                        isRunning = false
                        try { serverSocket?.close() } catch (_: Exception) {}
                        serverSocket = null
                        start()
                    }
                } catch (_: Exception) {}
            }
        }
        watchdog.isDaemon = true
        watchdog.name = "AniverseProxyWatchdog"
        watchdog.start()
    }

    fun getPort(): Int = serverPort

    fun isServerRunning(): Boolean = isRunning && serverSocket != null && serverSocket?.isClosed == false

    /**
     * Converts a remote stream URL and its required headers into a client-side proxied URL.
     */
    fun buildProxyUrl(targetUrl: String, headers: Map<String, String>? = null): String {
        start()
        val port = getPort()
        val encUrl = URLEncoder.encode(targetUrl, "UTF-8")
        val sb = java.lang.StringBuilder("http://127.0.0.1:$port/proxy?url=$encUrl")
        if (!headers.isNullOrEmpty()) {
            val json = JSONObject(headers as Map<*, *>).toString()
            sb.append("&headers=").append(URLEncoder.encode(json, "UTF-8"))
        }
        return sb.toString()
    }

    /**
     * Converts target URL with optional referer/origin to client-side proxied URL.
     */
    fun buildApiProxyUrl(targetUrl: String, referer: String? = null, origin: String? = null): String {
        start()
        val port = getPort()
        val encUrl = URLEncoder.encode(targetUrl, "UTF-8")
        val sb = java.lang.StringBuilder("http://127.0.0.1:$port/api/proxy?url=$encUrl")
        if (!referer.isNullOrEmpty()) sb.append("&referer=").append(URLEncoder.encode(referer, "UTF-8"))
        if (!origin.isNullOrEmpty()) sb.append("&origin=").append(URLEncoder.encode(origin, "UTF-8"))
        return sb.toString()
    }

    private fun handleClient(socket: Socket) {
        try {
            socket.soTimeout = 30000
            val input = socket.getInputStream()
            val output = socket.getOutputStream()

            val reader = input.bufferedReader(Charsets.UTF_8)
            val requestLine = reader.readLine() ?: run {
                socket.close()
                return
            }

            val parts = requestLine.split(" ")
            if (parts.size < 2) {
                socket.close()
                return
            }

            val method = parts[0].uppercase()
            val fullPath = parts[1]

            if (method == "OPTIONS") {
                sendCorsOptionsResponse(output)
                socket.close()
                return
            }

            var rangeHeader: String? = null
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                if (line.isNullOrEmpty()) break
                if (line!!.startsWith("Range:", ignoreCase = true)) {
                    rangeHeader = line!!.substring(6).trim()
                }
            }

            val queryMap = HashMap<String, String>()
            val queryIdx = fullPath.indexOf("?")
            val pathOnly = if (queryIdx != -1) fullPath.substring(0, queryIdx) else fullPath
            if (queryIdx != -1) {
                val queryStr = fullPath.substring(queryIdx + 1)
                for (param in queryStr.split("&")) {
                    val eq = param.indexOf("=")
                    if (eq > 0) {
                        val key = param.substring(0, eq)
                        val value = param.substring(eq + 1)
                        try {
                            queryMap[URLDecoder.decode(key, "UTF-8")] = URLDecoder.decode(value, "UTF-8")
                        } catch (_: Exception) {
                            queryMap[key] = value
                        }
                    }
                }
            }

            // Route: /proxy, /api/proxy, /stream or query containing url
            if (pathOnly == "/proxy" || pathOnly == "/stream" || pathOnly == "/api/proxy" || queryMap.containsKey("url")) {
                val targetUrl = queryMap["url"]
                if (targetUrl.isNullOrEmpty()) {
                    sendHttpError(output, 400, "Missing 'url' parameter")
                    socket.close()
                    return
                }

                // Extract custom headers
                val customHeaders = mutableMapOf<String, String>()
                queryMap["headers"]?.let { hJson ->
                    try {
                        val obj = JSONObject(hJson)
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            customHeaders[k] = obj.optString(k)
                        }
                    } catch (_: Exception) {}
                }

                // Also check explicit query params
                queryMap["referer"]?.let { customHeaders["Referer"] = it }
                queryMap["origin"]?.let { customHeaders["Origin"] = it }
                queryMap["cookie"]?.let { customHeaders["Cookie"] = it }
                queryMap["ua"]?.let { customHeaders["User-Agent"] = it }
                if (queryMap["is_hls"] == "1" || queryMap["hls"] == "1" || queryMap["media"] == "video" || queryMap["media"] == "ts") {
                    customHeaders["X-Is-Hls"] = "1"
                }

                proxyRequest(targetUrl, customHeaders, rangeHeader, method, output)
                return
            }

            sendHttpError(output, 404, "Endpoint not found on StreamProxyServer")
        } catch (e: Exception) {
            // Client closed connection during playback or seek
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private fun proxyRequest(
        targetUrl: String,
        headers: Map<String, String>,
        rangeHeader: String?,
        method: String,
        output: OutputStream
    ) {
        val lowUrl = targetUrl.lowercase()
        val isM3u8 = (lowUrl.contains(".m3u8") || lowUrl.contains("/hls-proxy") || lowUrl.contains("/m3u8-proxy") ||
                lowUrl.contains("type=m3u8") || lowUrl.contains("format=m3u8") ||
                lowUrl.contains("/master") || lowUrl.contains("/playlist") ||
                lowUrl.contains("/hls") || lowUrl.contains("/index") || lowUrl.contains("parse-flixcloud")) &&
                !lowUrl.contains(".mp4") && !lowUrl.contains(".ts") && !lowUrl.contains(".mkv") && !lowUrl.contains(".webm") &&
                !lowUrl.contains(".jpg") && !lowUrl.contains(".jpeg") && !lowUrl.contains(".png") && !lowUrl.contains(".webp") &&
                !lowUrl.contains(".key") && !lowUrl.contains(".bin")

        if (isM3u8 && method != "HEAD") {
            proxyM3u8Playlist(targetUrl, headers, output)
        } else {
            proxyMediaStream(targetUrl, headers, rangeHeader, method, output)
        }
    }

    /**
     * Rewrites HLS .m3u8 playlists dynamically so all nested relative and absolute URIs
     * also route through this client-side proxy with the required headers.
     */
    private fun proxyM3u8Playlist(
        targetUrl: String,
        headers: Map<String, String>,
        output: OutputStream
    ) {
        var resp: Response? = null
        try {
            resp = executeWithRetries(targetUrl, headers, null, "GET")
            val code = resp.code
            if (code !in 200..299) {
                sendHttpError(output, code, "Upstream returned HTTP $code")
                resp.close()
                return
            }

            val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
            val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
            val isBinary = contentType.contains("video") || contentType.contains("mp4") || contentType.contains("octet-stream") || contentLength > 2 * 1024 * 1024L
            if (isBinary) {
                resp.close()
                proxyMediaStream(targetUrl, headers, null, "GET", output)
                return
            }

            val finalUrl = resp.request.url.toString()
            val rawText = resp.body.string()
            resp.close()

            val trimmedRaw = rawText.trim()
            if (!trimmedRaw.startsWith("#EXTM3U") && !trimmedRaw.contains("#EXT-X-") && !trimmedRaw.contains("#EXTINF")) {
                proxyMediaStream(targetUrl, headers, null, "GET", output)
                return
            }

            // If the URL is an enc-dec parser proxy (e.g. enc-dec.app/api/parse-flixcloud?url=...),
            // relative URIs inside the playlist (like key.bin or segments) must resolve against the
            // embedded upstream stream URL, NOT the parser endpoint itself.
            val embeddedStreamUrl = try {
                val candidate = if (targetUrl.contains("url=")) targetUrl else finalUrl
                val match = Regex("""[?&]url=([^&]+)""").find(candidate)
                match?.groupValues?.get(1)?.let { URLDecoder.decode(it, "UTF-8") }
            } catch (_: Exception) { null }

            val effectiveBaseUrlStr = embeddedStreamUrl ?: finalUrl
            val baseUrl = try { URL(effectiveBaseUrlStr) } catch (_: Exception) { URL(targetUrl) }
            val port = getPort()
            val headersJson = if (headers.isNotEmpty()) {
                URLEncoder.encode(JSONObject(headers as Map<*, *>).toString(), "UTF-8")
            } else ""

            // Regex supporting URI="...", URI='...', and URI=...
            val uriAttrRegex = Regex("""URI=(?:"([^"]+)"|'([^']+)'|([^,\s]+))""")
            val rewrittenLines = rawText.lines().map { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("#") -> {
                        if (trimmed.contains("URI=")) {
                            uriAttrRegex.replace(trimmed) { match ->
                                val subUri = match.groupValues[1].takeIf { it.isNotEmpty() }
                                    ?: match.groupValues[2].takeIf { it.isNotEmpty() }
                                    ?: match.groupValues[3]
                                val resolvedSub = try {
                                    URL(baseUrl, subUri).toString()
                                } catch (_: Exception) {
                                    subUri
                                }
                                val proxiedSub = "http://127.0.0.1:$port/proxy?url=${URLEncoder.encode(resolvedSub, "UTF-8")}&is_hls=1" +
                                        if (headersJson.isNotEmpty()) "&headers=$headersJson" else ""
                                """URI="$proxiedSub""""
                            }
                        } else {
                            trimmed
                        }
                    }
                    trimmed.isEmpty() -> {
                        trimmed
                    }
                    else -> {
                        // Segment or sub-playlist URI
                        val resolvedSegment = try {
                            URL(baseUrl, trimmed).toString()
                        } catch (_: Exception) {
                            trimmed
                        }
                        "http://127.0.0.1:$port/proxy?url=${URLEncoder.encode(resolvedSegment, "UTF-8")}&is_hls=1" +
                                if (headersJson.isNotEmpty()) "&headers=$headersJson" else ""
                    }
                }
            }

            val rewrittenContent = rewrittenLines.joinToString("\n")
            val contentBytes = rewrittenContent.toByteArray(Charsets.UTF_8)

            val headerSb = java.lang.StringBuilder()
            headerSb.append("HTTP/1.1 200 OK\r\n")
            headerSb.append("Access-Control-Allow-Origin: *\r\n")
            headerSb.append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
            headerSb.append("Access-Control-Allow-Headers: *\r\n")
            headerSb.append("Content-Type: application/vnd.apple.mpegurl\r\n")
            headerSb.append("Content-Length: ${contentBytes.size}\r\n")
            headerSb.append("Connection: close\r\n\r\n")

            output.write(headerSb.toString().toByteArray(Charsets.UTF_8))
            output.write(contentBytes)
            output.flush()

        } catch (e: Exception) {
            Log.w(TAG, "M3U8 proxy error: ${e.message}")
            try { resp?.close() } catch (_: Exception) {}
        }
    }

    /**
     * Streams binary video chunks (.ts, .mp4, keys) with Range header forwarding and CORS headers.
     */
    private fun proxyMediaStream(
        targetUrl: String,
        headers: Map<String, String>,
        rangeHeader: String?,
        method: String,
        output: OutputStream
    ) {
        var resp: Response? = null
        try {
            resp = executeWithRetries(targetUrl, headers, rangeHeader, method)
            val code = resp.code

            val upstreamType = resp.header("Content-Type")?.lowercase().orEmpty()
            if ((upstreamType.contains("mpegurl") || upstreamType.contains("application/x-mpegurl")) && method != "HEAD") {
                resp.close()
                proxyM3u8Playlist(targetUrl, headers, output)
                return
            }

            val statusMsg = when (code) {
                200 -> "OK"
                206 -> "Partial Content"
                else -> resp.message.ifBlank { "OK" }
            }

            val headerSb = java.lang.StringBuilder()
            headerSb.append("HTTP/1.1 $code $statusMsg\r\n")
            headerSb.append("Access-Control-Allow-Origin: *\r\n")
            headerSb.append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
            headerSb.append("Access-Control-Allow-Headers: *\r\n")
            headerSb.append("Access-Control-Expose-Headers: Content-Length, Content-Range, Content-Type, Accept-Ranges, ETag, Last-Modified\r\n")
            headerSb.append("Accept-Ranges: bytes\r\n")

            val low = targetUrl.lowercase()
            val isHlsMedia = headers["X-Is-Hls"] == "1" || low.contains("is_hls=1") || low.contains("is_segment=1")
            val isKey = low.endsWith(".bin") || low.endsWith(".key") || low.contains("key.bin") || low.contains("k=1")
            val isSubtitle = low.endsWith(".vtt") || low.endsWith(".srt") || low.contains("/subtitles/") || low.contains("type=vtt")
            val isMp4 = low.contains(".mp4") || low.contains(".m4s") || low.contains(".m4v")
            val isVideoSegment = isHlsMedia ||
                    low.contains("seg-") || low.contains("seg_") || low.contains("chunk") || low.contains("slice-") ||
                    low.contains("f1-v1") || low.contains("v1-a") || low.contains("v0-a") || low.contains("f0-v") || low.contains("f2-v") ||
                    low.contains("/anime/") || low.contains("/video/") || low.contains("/_v7/") || low.contains("/_v6/") ||
                    low.contains("rundowncdn") || low.contains("flixcloud") || low.contains("eclipseharbor") ||
                    low.contains("nexabloom") || low.contains("megaplay") || low.contains("vidstream") ||
                    low.contains(".ts") || low.contains(".m3u8")

            val isImage = !isVideoSegment && !isKey && !isSubtitle && !isMp4 && (
                    low.contains("/covers/") || low.contains("/chapters/") ||
                    low.contains("comick") || low.contains("asurascans") ||
                    low.contains("mangadex") || low.contains("weebcentral") ||
                    low.contains("/pages/") || low.contains("/manga/") ||
                    low.contains("/novel/") || low.contains("/avatars/") ||
                    (upstreamType.startsWith("image/") && !low.contains("rundowncdn") && !low.contains("flixcloud") && !low.contains("eclipseharbor") && !low.contains("nexabloom"))
            )

            val finalContentType = when {
                isKey -> "application/octet-stream"
                isSubtitle -> "text/vtt"
                isMp4 -> "video/mp4"
                isImage -> if (upstreamType.startsWith("image/")) upstreamType else if (low.endsWith(".png")) "image/png" else if (low.endsWith(".webp")) "image/webp" else "image/jpeg"
                upstreamType.contains("mp4") -> "video/mp4"
                upstreamType.contains("webm") -> "video/webm"
                // Crucial fix: Upstream CDNs (MegaPlay, Vidstream, FlixCloud, RundownCDN, TikTokCDN, etc.) disguise video TS chunks with
                // fake extensions like .jpg, .png, .webp, .html, .image and Content-Type: image/jpeg, image/png or text/html.
                // ExoPlayer requires video/MP2T for HLS MPEG-2 transport stream segments to decode properly.
                else -> "video/MP2T"
            }
            headerSb.append("Content-Type: $finalContentType\r\n")

            val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
            if (contentLength > 0) {
                headerSb.append("Content-Length: $contentLength\r\n")
            }

            resp.header("Content-Range")?.let { headerSb.append("Content-Range: $it\r\n") }
            resp.header("ETag")?.let { headerSb.append("ETag: $it\r\n") }
            resp.header("Last-Modified")?.let { headerSb.append("Last-Modified: $it\r\n") }

            headerSb.append("Connection: close\r\n\r\n")

            output.write(headerSb.toString().toByteArray(Charsets.UTF_8))
            output.flush()

            if (method == "HEAD") {
                resp.close()
                return
            }

            val stream: InputStream = resp.body.byteStream()

            val buffer = ByteArray(65536)
            var read: Int
            try {
                while (stream.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                }
                output.flush()
            } catch (_: SocketException) {
                // Client closed socket upon seek/pause
            } finally {
                try { stream.close() } catch (_: Exception) {}
                try { resp.close() } catch (_: Exception) {}
            }

        } catch (e: Exception) {
            Log.w(TAG, "Media proxy stream error: ${e.message}")
            try { resp?.close() } catch (_: Exception) {}
        }
    }

    private fun buildUpstreamRequest(
        currentUrl: String,
        headers: Map<String, String>,
        rangeHeader: String?,
        method: String,
        overrideReferer: String? = null,
        overrideOrigin: String? = null,
        useOverride: Boolean = false
    ): Request {
        val urlObj = URL(currentUrl)
        val host = urlObj.host
        val isAsCdn = host.contains("as-cdn") || currentUrl.contains("as-cdn") || host.contains("acdn.top") || currentUrl.contains("acdn.top") || host.contains("animesalt")
        val isRundownOrFlix = host.contains("rundowncdn") || currentUrl.contains("rundowncdn") || host.contains("flixcloud") || currentUrl.contains("flixcloud") || host.contains("atomic4cdn") || host.contains("vividcdn") || host.contains("fallencdn")
        val isMegaplayCdn = host.contains("eclipseharbor") || host.contains("nexabloom") || host.contains("megaplay") || host.contains("vidstream") || host.contains("stellarfrontier") || host.contains("silentforge") || host.contains("phantomharbor") || host.contains("shadowharbor") || host.contains("hiddenvertex") || host.contains("emeralddrift") || host.contains("shiora") || host.contains("akirax") || host.contains("imgnex") || host.contains("megap")
        val isWebMb = currentUrl.contains("bcdnxw") || currentUrl.contains("hakunaymatata.com/bt/") || host.contains("123moviesfree") || host.contains("sflix")
        val isNativeMb = (host.contains("hakunaymatata") || host.contains("aoneroom")) && !isWebMb
        val isMovieBoxCdn = isWebMb || isNativeMb

        val builder = Request.Builder().url(currentUrl)
        if (method == "HEAD") builder.head() else builder.get()

        if (isNativeMb) {
            builder.header("User-Agent", "ExoPlayerLib/2.19.1")
        } else {
            builder.header("User-Agent", headers["User-Agent"] ?: StreamSniffer.TARGET_UA)
            builder.header("Accept-Language", "en-US,en;q=0.9")
        }
        builder.header("Accept", "*/*")

        val effReferer = if (useOverride) {
            overrideReferer
        } else when {
            isNativeMb -> null
            !headers["Referer"].isNullOrBlank() -> headers["Referer"]
            isWebMb -> "https://123moviesfree.club/"
            isAsCdn -> "https://$host/"
            isRundownOrFlix -> "https://flixcloud.cc/"
            isMegaplayCdn -> "https://megaplay.buzz/"
            else -> null
        }
        val effOrigin = if (useOverride) {
            if (isNativeMb) null else overrideOrigin
        } else when {
            !headers["Origin"].isNullOrBlank() -> headers["Origin"]
            isMovieBoxCdn -> null
            isAsCdn -> "https://$host"
            isRundownOrFlix -> "https://flixcloud.cc"
            isMegaplayCdn -> "https://megaplay.buzz"
            else -> null
        }

        effReferer?.let { builder.header("Referer", it) }
        effOrigin?.let { builder.header("Origin", it) }
        if (!isMovieBoxCdn && !(useOverride && isWebMb)) {
            headers["Cookie"]?.let { builder.header("Cookie", it) }
        }
        headers.forEach { (k, v) ->
            val lk = k.lowercase()
            if (lk != "referer" && lk != "origin" && lk != "cookie" && lk != "user-agent" && lk != "range" && lk != "x-is-hls") {
                if (!isMovieBoxCdn || (!lk.startsWith("sec-") && lk != "accept-language")) {
                    builder.header(k, v)
                }
            }
        }
        if (!rangeHeader.isNullOrEmpty()) {
            builder.header("Range", rangeHeader)
        }
        return builder.build()
    }

    private fun executeWithRetries(
        targetUrl: String,
        headers: Map<String, String>,
        rangeHeader: String?,
        method: String
    ): Response {
        val http = ZenkaiPlayerEngine.sharedOkHttpClient
        val primaryResp = http.newCall(buildUpstreamRequest(targetUrl, headers, rangeHeader, method)).execute()
        val code = primaryResp.code
        val currentUrl = primaryResp.request.url.toString()

        if ((code == 403 || code == 404 || code == 401 || code == 428 || code == 429 || code == 503) &&
            (headers.containsKey("Referer") || headers.containsKey("Origin") ||
             currentUrl.contains("hakunaymatata") || currentUrl.contains("aoneroom") ||
             currentUrl.contains("megaplay") || currentUrl.contains("vidnest") ||
             currentUrl.contains("tryembed") || currentUrl.contains("zoko") ||
             currentUrl.contains("4animo") || currentUrl.contains("recloud") ||
             currentUrl.contains("yumezone") || currentUrl.contains("megacloud") ||
             currentUrl.contains("vidstream") || currentUrl.contains("eclipseharbor") ||
             currentUrl.contains("nexabloom") || currentUrl.contains("akirax") ||
             currentUrl.contains("stellarfrontier") || currentUrl.contains("silentforge") ||
             currentUrl.contains("phantomharbor") || currentUrl.contains("shadowharbor") ||
             currentUrl.contains("hiddenvertex") || currentUrl.contains("emeralddrift") ||
             currentUrl.contains("shiora") || currentUrl.contains("imgnex") ||
             currentUrl.contains("atomic4cdn") || currentUrl.contains("vividcdn") ||
             currentUrl.contains("fallencdn") || currentUrl.contains("as-cdn") ||
             currentUrl.contains("acdn.top") || currentUrl.contains("animesalt") ||
             currentUrl.contains("bcdnxw") ||
             currentUrl.contains("flixcloud") || currentUrl.contains("rundowncdn"))
        ) {
            primaryResp.close()
            val host = URL(currentUrl).host
            val isMegaplay = currentUrl.contains("megaplay") || currentUrl.contains("megacloud") ||
                    currentUrl.contains("vidstream") || currentUrl.contains("rapid-cloud") ||
                    currentUrl.contains("eclipseharbor") || currentUrl.contains("nexabloom") ||
                    currentUrl.contains("akirax") || currentUrl.contains("stellarfrontier") ||
                    currentUrl.contains("silentforge") || currentUrl.contains("phantomharbor") ||
                    currentUrl.contains("shadowharbor") || currentUrl.contains("hiddenvertex") ||
                    currentUrl.contains("emeralddrift") || currentUrl.contains("shiora") ||
                    currentUrl.contains("imgnex") || currentUrl.contains("atomic4cdn") ||
                    currentUrl.contains("vividcdn") || currentUrl.contains("fallencdn") ||
                    (headers["Referer"] ?: "").contains("megaplay")
            val isVidnest = currentUrl.contains("vidnest") || (headers["Referer"] ?: "").contains("vidnest")
            val isTryEmbed = currentUrl.contains("tryembed") || (headers["Referer"] ?: "").contains("tryembed")
            val isZoko = currentUrl.contains("zoko") || (headers["Referer"] ?: "").contains("zoko")
            val isReCloud = currentUrl.contains("4animo") || currentUrl.contains("recloud") || (headers["Referer"] ?: "").contains("4animo")
            val isYumeZone = currentUrl.contains("yumezone") || currentUrl.contains("yumizone") || (headers["Referer"] ?: "").contains("yumezone")
            val isAnimeSalt = currentUrl.contains("animesalt") || currentUrl.contains("as-cdn") || (headers["Referer"] ?: "").contains("animesalt")
            val isFlixCloud = currentUrl.contains("flixcloud") || currentUrl.contains("rundowncdn") || (headers["Referer"] ?: "").contains("flixcloud")

            val retryStrategies = mutableListOf<Pair<String?, String?>>()
            if (isMegaplay) {
                retryStrategies.add("https://megaplay.buzz/" to "https://megaplay.buzz")
                retryStrategies.add("https://megacloud.tv/" to "https://megacloud.tv")
                retryStrategies.add("https://vidstream.pro/" to "https://vidstream.pro")
            }
            if (isVidnest) retryStrategies.add("https://vidnest.fun/" to "https://vidnest.fun")
            if (isTryEmbed) retryStrategies.add("https://tryembed.us.cc/" to "https://tryembed.us.cc")
            if (isZoko) retryStrategies.add("https://zokoanime.video/" to "https://zokoanime.video")
            if (isReCloud) retryStrategies.add("https://cdn.4animo.xyz/" to "https://cdn.4animo.xyz")
            if (isYumeZone) retryStrategies.add("https://yumezone.qzz.io/" to "https://yumezone.qzz.io")
            if (isAnimeSalt) retryStrategies.add("https://animesalt.cc/" to "https://animesalt.cc")
            if (isFlixCloud) {
                retryStrategies.add("https://flixcloud.cc/" to "https://flixcloud.cc")
                retryStrategies.add("https://reanime.to/" to "https://reanime.to")
            }
            val isWebMb = currentUrl.contains("bcdnxw") || currentUrl.contains("hakunaymatata.com/bt/")
            val isNativeMb = (currentUrl.contains("hakunaymatata") || currentUrl.contains("aoneroom")) && !isWebMb
            if (isNativeMb) {
                retryStrategies.add(null to null)
                retryStrategies.add("https://123moviesfree.club/" to null)
            } else if (isWebMb) {
                retryStrategies.add("https://123moviesfree.club/" to null)
                retryStrategies.add("https://sflix.film/" to null)
                retryStrategies.add(null to null)
            }
            retryStrategies.add("https://$host/" to "https://$host")
            retryStrategies.add(null to null)

            for ((ref, orig) in retryStrategies) {
                try {
                    val retryResp = http.newCall(
                        buildUpstreamRequest(currentUrl, headers, rangeHeader, method, ref, orig, useOverride = true)
                    ).execute()
                    if (retryResp.code in 200..299 || retryResp.code == 206) {
                        return retryResp
                    }
                    retryResp.close()
                } catch (_: Exception) {}
            }
            return http.newCall(buildUpstreamRequest(currentUrl, headers, rangeHeader, method, null, null, useOverride = true)).execute()
        }
        return primaryResp
    }

    private fun sendCorsOptionsResponse(output: OutputStream) {
        val res = "HTTP/1.1 204 No Content\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Access-Control-Allow-Methods: GET, HEAD, OPTIONS, POST, PUT, DELETE\r\n" +
                "Access-Control-Allow-Headers: *\r\n" +
                "Access-Control-Allow-Credentials: true\r\n" +
                "Access-Control-Max-Age: 86400\r\n" +
                "Connection: close\r\n\r\n"
        output.write(res.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun sendHttpError(output: OutputStream, code: Int, message: String) {
        try {
            val json = "{\"error\":${JSONObject.quote(message)}}"
            val res = "HTTP/1.1 $code Error\r\n" +
                    "Content-Type: application/json\r\n" +
                    "Access-Control-Allow-Origin: *\r\n" +
                    "Content-Length: ${json.toByteArray().size}\r\n" +
                    "Connection: close\r\n\r\n$json"
            output.write(res.toByteArray(Charsets.UTF_8))
            output.flush()
        } catch (_: Exception) {}
    }
}
