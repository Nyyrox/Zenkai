package com.nyyrox.aniverse.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.nyyrox.aniverse.data.AniListRepository
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.data.extractor.ServerType
import com.nyyrox.aniverse.data.movie.CloudStreamMovieProviders
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class LocalMediaEntry(
    val id: String,
    val uriString: String,
    val mimeType: String,
    val fileName: String
)

data class NowPlayingSubtitle(
    val id: String,
    val label: String,
    val language: String,
    val url: String,
    val source: String = ""
)

data class NowPlayingStreamOption(
    val quality: String,
    val url: String,
    val format: String = "mp4",
    val headers: Map<String, String> = emptyMap(),
    val sizeLabel: String? = null
)

data class NowPlayingState(
    val title: String,
    val episodeTitle: String? = null,
    val posterUrl: String? = null,
    val rawStreamUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val subtitleUrl: String? = null,
    val isHls: Boolean = false,
    val isLocal: Boolean = false,
    val subtitles: List<NowPlayingSubtitle> = emptyList(),
    val streams: List<NowPlayingStreamOption> = emptyList(),
    val tmdbId: Int? = null,
    val anilistId: Int? = null,
    val audioMode: String = "sub",
    val mediaType: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val serverId: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ProxyServerStats(
    val running: Boolean = false,
    val port: Int = 8765,
    val bindAddress: String = "0.0.0.0",
    val lanIp: String? = null,
    val lanUrl: String? = null,
    val allLanUrls: List<String> = emptyList(),
    val wifiProxyEnabled: Boolean = true,
    val keepAliveEnabled: Boolean = false,
    val requestCount: Long = 0L,
    val activeConnections: Int = 0,
    val localMediaCount: Int = 0,
    val nowPlayingTitle: String? = null
)

/**
 * In-App HTTP Stream Proxy & Wi-Fi / Chromecast Bridge Server.
 *
 * Serves on `0.0.0.0:$port` when Wi-Fi Proxy is enabled (or `127.0.0.1:$port` when local-only),
 * powering:
 * 1. On-device ExoPlayer playback via loopback `http://127.0.0.1:$port/proxy?...`
 * 2. Chromecast receivers & Smart TVs / Wi-Fi devices via `http://<lan-ip>:$port/proxy` & `/local`
 * 3. Dynamic Host-aware M3U8 rewriting + CORS + Private Network Access headers + SRT->WebVTT
 * 4. Built-in Wi-Fi Cinema Web Hub (`/`, `/watch`, `/status`, `/health`) + MovieBox/provider bridge (`/api/movies/...`)
 */
object StreamProxyServer {
    private const val TAG = "StreamProxyServer"
    private const val PREFS_NAME = "zenkai_wifi_proxy"
    private const val KEY_WIFI_PROXY_ENABLED = "wifi_proxy_enabled"
    private const val KEY_KEEP_ALIVE_ENABLED = "keep_alive_enabled"
    private const val DEFAULT_START_PORT = 8765
    private const val MAX_PORT = 8800

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var serverPort = DEFAULT_START_PORT

    @Volatile
    private var currentBindHost = "0.0.0.0"

    @Volatile
    private var isRunning = false

    @Volatile
    private var wifiProxyEnabled = true

    @Volatile
    private var keepAliveEnabled = false

    private var serverSocket: ServerSocket? = null
    private val threadPool = Executors.newCachedThreadPool()
    private val safeHostCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Boolean, Long>>()

    @Volatile
    private var watchdogStarted = false

    @Volatile
    private var networkCallbackRegistered = false

    private val requestCounter = AtomicLong(0L)
    private val activeConnections = AtomicInteger(0)
    private val localMediaRegistry = ConcurrentHashMap<String, LocalMediaEntry>()
    private val localMediaByUri = ConcurrentHashMap<String, String>()
    private val cs3VideoInterceptors = ConcurrentHashMap<String, okhttp3.Interceptor>()
    private val cs3InterceptorByUrl = ConcurrentHashMap<String, String>()
    private val anilistRepo by lazy { AniListRepository() }

    private val permissiveProxyClient: okhttp3.OkHttpClient by lazy {
        val trustAll = arrayOf<javax.net.ssl.TrustManager>(
            object : javax.net.ssl.X509TrustManager {
                override fun checkClientTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                override fun checkServerTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
            }
        )
        val ssl = javax.net.ssl.SSLContext.getInstance("TLS").apply {
            init(null, trustAll, java.security.SecureRandom())
        }
        ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .cookieJar(com.lagradost.nicehttp.SharedPluginCookieJar)
            .sslSocketFactory(ssl.socketFactory, trustAll[0] as javax.net.ssl.X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    fun registerCs3VideoInterceptor(streamUrl: String, interceptor: okhttp3.Interceptor): String {
        val key = "cs3_${streamUrl.hashCode().toUInt().toString(16)}"
        if (cs3VideoInterceptors.size > 64) {
            cs3VideoInterceptors.clear()
            cs3InterceptorByUrl.clear()
        }
        cs3VideoInterceptors[key] = interceptor
        cs3InterceptorByUrl[streamUrl] = key
        return key
    }

    @Volatile
    private var nowPlaying: NowPlayingState? = null

    private val _statsFlow = MutableStateFlow(ProxyServerStats())
    val statsFlow: StateFlow<ProxyServerStats> = _statsFlow.asStateFlow()

    fun attachContext(context: Context) {
        val appCtx = context.applicationContext
        val firstAttach = appContext == null
        appContext = appCtx
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedWifi = prefs.getBoolean(KEY_WIFI_PROXY_ENABLED, true)
        val savedKeepAlive = prefs.getBoolean(KEY_KEEP_ALIVE_ENABLED, false)
        val bindChanged = savedWifi != wifiProxyEnabled
        wifiProxyEnabled = savedWifi
        keepAliveEnabled = savedKeepAlive

        if (firstAttach || bindChanged) {
            threadPool.execute {
                if (isServerRunning() && bindChanged) {
                    restartInternal()
                } else {
                    start()
                }
                publishStats()
            }
            if (wifiProxyEnabled && keepAliveEnabled && !WifiProxyService.isRunning.value) {
                WifiProxyService.start(appCtx)
            }
        }
        registerNetworkCallbackIfNeeded(appCtx)
        publishStats()
    }

    private fun registerNetworkCallbackIfNeeded(appCtx: Context) {
        if (networkCallbackRegistered) return
        networkCallbackRegistered = true
        runCatching {
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                .build()
            cm.registerNetworkCallback(req, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    publishStats()
                }
                override fun onLost(network: Network) {
                    publishStats()
                }
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    publishStats()
                }
                override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                    publishStats()
                }
            })
        }
    }

    fun isWifiProxyEnabled(): Boolean = wifiProxyEnabled

    fun isKeepAliveEnabled(): Boolean = keepAliveEnabled

    fun setWifiProxyEnabled(enabled: Boolean, context: Context? = null) {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) appContext = ctx
        wifiProxyEnabled = enabled
        ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()?.apply {
            putBoolean(KEY_WIFI_PROXY_ENABLED, enabled)
            if (!enabled) putBoolean(KEY_KEEP_ALIVE_ENABLED, false)
            apply()
        }
        if (!enabled) {
            keepAliveEnabled = false
            ctx?.let { WifiProxyService.stop(it) }
        }
        publishStats()
        threadPool.execute {
            restartInternal()
            publishStats()
        }
    }

    fun setKeepAliveEnabled(enabled: Boolean, context: Context? = null) {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) appContext = ctx
        keepAliveEnabled = enabled
        if (enabled && !wifiProxyEnabled) {
            wifiProxyEnabled = true
        }
        ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()?.apply {
            putBoolean(KEY_KEEP_ALIVE_ENABLED, enabled)
            if (enabled) putBoolean(KEY_WIFI_PROXY_ENABLED, true)
            apply()
        }
        if (enabled) {
            ctx?.let { WifiProxyService.start(it) }
            publishStats()
            threadPool.execute {
                restartInternal()
                publishStats()
            }
        } else {
            ctx?.let { WifiProxyService.stop(it) }
            publishStats()
        }
    }

    internal fun onForegroundServiceStopped() {
        keepAliveEnabled = false
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean(KEY_KEEP_ALIVE_ENABLED, false)
            ?.apply()
        publishStats()
    }

    fun setNowPlaying(state: NowPlayingState?) {
        nowPlaying = state
        publishStats()
        appContext?.let { WifiProxyService.refreshNotification(it) }
    }

    fun getNowPlaying(): NowPlayingState? = nowPlaying

    fun refreshStats() {
        publishStats()
    }

    @Synchronized
    private fun restartInternal() {
        isRunning = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverSocket = null
        start()
    }

    @Synchronized
    fun start() {
        startWatchdog()
        val desiredHost = if (wifiProxyEnabled) "0.0.0.0" else "127.0.0.1"
        if (isRunning && serverSocket != null && serverSocket?.isClosed == false && currentBindHost == desiredHost) {
            return
        }
        if (serverSocket != null && serverSocket?.isClosed == false && currentBindHost != desiredHost) {
            try { serverSocket?.close() } catch (_: Exception) {}
            serverSocket = null
        }

        try {
            var boundHost = desiredHost
            var port = DEFAULT_START_PORT
            var boundSocket: ServerSocket? = null
            while (port < MAX_PORT) {
                try {
                    val ss = ServerSocket()
                    ss.reuseAddress = true
                    val bindAddr = if (desiredHost == "0.0.0.0") {
                        InetSocketAddress(port) // True wildcard across all interfaces/IPv4/dual-stack
                    } else {
                        InetSocketAddress(InetAddress.getByName(desiredHost), port)
                    }
                    ss.bind(bindAddr, 128)
                    boundSocket = ss
                    serverPort = port
                    break
                } catch (_: Exception) {
                    port++
                }
            }
            if (boundSocket == null && desiredHost != "127.0.0.1") {
                // Fallback to loopback if interface wildcard bind is denied on exotic OEM firmware
                boundHost = "127.0.0.1"
                port = DEFAULT_START_PORT
                while (port < MAX_PORT) {
                    try {
                        val ss = ServerSocket()
                        ss.reuseAddress = true
                        ss.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 64)
                        boundSocket = ss
                        serverPort = port
                        break
                    } catch (_: Exception) {
                        port++
                    }
                }
            }
            serverSocket = boundSocket
            currentBindHost = boundHost
            isRunning = boundSocket != null
            publishStats()
            Log.i(TAG, "Stream Proxy listening on http://$currentBindHost:$serverPort (LAN: ${lanBaseUrl() ?: "none"})")

            val acceptedSocket = boundSocket ?: return
            val listenerThread = Thread {
                while (isRunning && serverSocket === acceptedSocket) {
                    try {
                        if (acceptedSocket.isClosed) {
                            if (isRunning) {
                                isRunning = false
                                start()
                            }
                            break
                        }
                        val clientSocket = acceptedSocket.accept()
                        threadPool.execute {
                            activeConnections.incrementAndGet()
                            try {
                                handleClient(clientSocket)
                            } finally {
                                activeConnections.decrementAndGet()
                                publishStats()
                            }
                        }
                    } catch (_: Exception) {
                        if (!isRunning || serverSocket !== acceptedSocket) break
                        try { Thread.sleep(150) } catch (_: Exception) {}
                    }
                }
            }
            listenerThread.isDaemon = true
            listenerThread.name = "ZenkaiStreamProxy"
            listenerThread.start()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start StreamProxyServer: ${e.message}", e)
            publishStats()
        }
    }

    private fun startWatchdog() {
        if (watchdogStarted) return
        watchdogStarted = true
        val watchdog = Thread {
            while (true) {
                try {
                    Thread.sleep(2500)
                    val desiredHost = if (wifiProxyEnabled) "0.0.0.0" else "127.0.0.1"
                    if (!isRunning || serverSocket == null || serverSocket?.isClosed == true || currentBindHost != desiredHost) {
                        isRunning = false
                        try { serverSocket?.close() } catch (_: Exception) {}
                        serverSocket = null
                        start()
                    }
                } catch (_: Exception) {}
            }
        }
        watchdog.isDaemon = true
        watchdog.name = "ZenkaiProxyWatchdog"
        watchdog.start()
    }

    fun getPort(): Int = serverPort

    fun isServerRunning(): Boolean = isRunning && serverSocket != null && serverSocket?.isClosed == false

    /**
     * Detects active LAN IPv4 addresses prioritizing active Wi-Fi / Ethernet via ConnectivityManager +
     * WifiManager first, then Hotspot/USB interfaces (strictly excluding cellular/carrier CGNAT/VPN tunnels).
     */
    fun getAllLanIps(): List<String> {
        val ranked = mutableListOf<Pair<Int, String>>()

        fun addCandidate(score: Int, host: String?) {
            val clean = host?.trim()?.substringBefore('%') ?: return
            if (clean.isBlank() || clean == "0.0.0.0" || clean == "127.0.0.1") return
            if (clean.startsWith("169.254.") || clean.startsWith("192.0.0.")) return // Link-local / CLAT
            if (clean.startsWith("100.") && clean.substringAfter("100.").substringBefore(".").toIntOrNull() in 64..127) return // Carrier CGNAT
            ranked.add(score to clean)
        }

        // 1. Android ConnectivityManager active Wi-Fi / Ethernet transports
        appContext?.let { ctx ->
            runCatching {
                val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val activeNet = cm?.activeNetwork
                if (activeNet != null) {
                    val activeCaps = cm.getNetworkCapabilities(activeNet)
                    if (activeCaps == null || !activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        cm.getLinkProperties(activeNet)?.linkAddresses?.forEach { la ->
                            val addr = la.address
                            if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                                addCandidate(8, addr.hostAddress)
                            }
                        }
                    }
                }
                cm?.allNetworks?.forEach { net ->
                    val caps = cm.getNetworkCapabilities(net) ?: return@forEach
                    val lp = cm.getLinkProperties(net) ?: return@forEach
                    val netScore = when {
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 10
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> 9
                        else -> -1
                    }
                    if (netScore > 0) {
                        lp.linkAddresses.forEach { la ->
                            val addr = la.address
                            if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                                addCandidate(netScore, addr.hostAddress)
                            }
                        }
                    }
                }
            }
            @Suppress("DEPRECATION")
            runCatching {
                val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
                val ipCandidates = listOf(wm?.connectionInfo?.ipAddress ?: 0, wm?.dhcpInfo?.ipAddress ?: 0)
                ipCandidates.forEach { ipInt ->
                    if (ipInt != 0) {
                        val ip = String.format(
                            Locale.US,
                            "%d.%d.%d.%d",
                            ipInt and 0xff,
                            ipInt shr 8 and 0xff,
                            ipInt shr 16 and 0xff,
                            ipInt shr 24 and 0xff
                        )
                        addCandidate(9, ip)
                    }
                }
            }
        }

        // 2. Fallback interface enumeration (includes Wi-Fi Direct / SoftAP Hotspot 192.168.43.1 / USB)
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return ranked.sortedByDescending { it.first }.map { it.second }.distinct()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase(Locale.US)
                if (name.contains("rmnet") || name.contains("ccmni") || name.contains("clat") ||
                    name.startsWith("v4-") || name.contains("tun") || name.contains("tap") ||
                    name.startsWith("ppp") || name.startsWith("wg") || name.contains("tailscale") ||
                    name.startsWith("dummy") || name.startsWith("lo")
                ) {
                    continue
                }
                val score = when {
                    name.startsWith("wlan") || name.startsWith("wifi") -> 7
                    name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") -> 6
                    name.startsWith("p2p") -> 5
                    name.startsWith("eth") || name.startsWith("en") -> 5
                    name.startsWith("rndis") || name.startsWith("usb") -> 4
                    else -> 2
                }
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        if (addr.isSiteLocalAddress || host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                            addCandidate(score, host)
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        return ranked.sortedByDescending { it.first }.map { it.second }.distinct()
    }

    fun detectLanIp(): String? = getAllLanIps().firstOrNull()

    fun lanBaseUrl(): String? {
        start()
        if (!wifiProxyEnabled) return null
        val ip = detectLanIp() ?: return null
        return "http://$ip:${getPort()}"
    }

    private fun publishStats() {
        val port = getPort()
        val ips = if (wifiProxyEnabled) getAllLanIps() else emptyList()
        val primaryIp = ips.firstOrNull()
        _statsFlow.value = ProxyServerStats(
            running = isServerRunning(),
            port = port,
            bindAddress = currentBindHost,
            lanIp = primaryIp,
            lanUrl = primaryIp?.let { "http://$it:$port" },
            allLanUrls = ips.map { "http://$it:$port" },
            wifiProxyEnabled = wifiProxyEnabled,
            keepAliveEnabled = keepAliveEnabled,
            requestCount = requestCounter.get(),
            activeConnections = activeConnections.get().coerceAtLeast(0),
            localMediaCount = localMediaRegistry.size,
            nowPlayingTitle = nowPlaying?.title
        )
    }

    /**
     * Converts a remote stream URL and its required headers into a local loopback proxied URL
     * for on-device ExoPlayer playback.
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
     * Converts target URL with optional referer/origin to local loopback proxied URL.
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

    /**
     * Registers an offline file path, file:// URI, or content:// URI for LAN / Chromecast HTTP streaming.
     */
    fun registerLocalMedia(
        uriOrPath: String,
        mimeType: String? = null,
        fileName: String? = null
    ): String {
        localMediaByUri[uriOrPath]?.let { existingId ->
            if (localMediaRegistry.containsKey(existingId)) return existingId
        }
        val cleanName = fileName?.takeIf { it.isNotBlank() } ?: run {
            if (uriOrPath.startsWith("content://")) {
                appContext?.let { ctx ->
                    try {
                        DocumentFile.fromSingleUri(ctx, Uri.parse(uriOrPath))?.name
                    } catch (_: Exception) { null }
                } ?: "video.mp4"
            } else {
                uriOrPath.substringAfterLast('/').substringAfterLast('\\').substringBefore('?').ifBlank { "video.mp4" }
            }
        }
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: inferMimeFromNameOrUri(cleanName, uriOrPath)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(uriOrPath.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(16)
        localMediaRegistry[digest] = LocalMediaEntry(
            id = digest,
            uriString = uriOrPath,
            mimeType = resolvedMime,
            fileName = cleanName
        )
        localMediaByUri[uriOrPath] = digest
        publishStats()
        return digest
    }

    /**
     * Converts any local file/SAF URI, already-loopback-proxied URL, or remote URL into an
     * externally reachable `http://<lan-ip>:<port>/...` URL for Chromecast or LAN Wi-Fi clients.
     */
    fun buildLanProxyUrl(
        targetUrl: String,
        headers: Map<String, String>? = null,
        convertSrtToVtt: Boolean = false,
        castMode: Boolean = false,
        mimeHint: String? = null
    ): String? {
        val base = lanBaseUrl() ?: return null
        val trimmed = targetUrl.trim()
        if (trimmed.isEmpty()) return null

        // Local file path, file:// URI, or content:// SAF / MediaStore URI
        if (trimmed.startsWith("/") || trimmed.startsWith("file://") || trimmed.startsWith("content://")) {
            val id = registerLocalMedia(trimmed, mimeHint)
            return "$base/local?id=$id" + if (convertSrtToVtt) "&vtt=1" else ""
        }

        // Unwrap loopback proxy URL to avoid double-proxying (e.g. ExoPlayer's 127.0.0.1 URL)
        val low = trimmed.lowercase(Locale.US)
        if (low.startsWith("http://127.0.0.1:") || low.startsWith("http://localhost:")) {
            try {
                val u = URL(trimmed)
                val path = u.path.orEmpty()
                if (path == "/local") {
                    val q = u.query.orEmpty()
                    val vttSuffix = if (convertSrtToVtt && !q.contains("vtt=1")) "&vtt=1" else ""
                    return "$base/local?$q$vttSuffix"
                }
                val qp = parseQueryString(u.query.orEmpty())
                val innerUrl = qp["url"]
                if (!innerUrl.isNullOrBlank()) {
                    val mergedHeaders = LinkedHashMap<String, String>()
                    qp["headers"]?.let { hJson ->
                        runCatching {
                            val obj = JSONObject(hJson)
                            val keys = obj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                mergedHeaders[k] = obj.optString(k)
                            }
                        }
                    }
                    qp["referer"]?.let { mergedHeaders["Referer"] = it }
                    qp["origin"]?.let { mergedHeaders["Origin"] = it }
                    qp["cookie"]?.let { mergedHeaders["Cookie"] = it }
                    qp["ua"]?.let { mergedHeaders["User-Agent"] = it }
                    if (!headers.isNullOrEmpty()) mergedHeaders.putAll(headers)
                    return encodeProxyUrl(
                        baseOrigin = base,
                        targetUrl = innerUrl,
                        headers = mergedHeaders,
                        convertSrtToVtt = convertSrtToVtt || qp["vtt"] == "1",
                        castMode = castMode || qp["cast"] == "1",
                        mimeHint = mimeHint ?: qp["mime"]
                    )
                }
            } catch (_: Exception) {}
        }

        return encodeProxyUrl(
            baseOrigin = base,
            targetUrl = trimmed,
            headers = headers.orEmpty(),
            convertSrtToVtt = convertSrtToVtt,
            castMode = castMode,
            mimeHint = mimeHint
        )
    }

    private fun encodeProxyUrl(
        baseOrigin: String,
        targetUrl: String,
        headers: Map<String, String>,
        convertSrtToVtt: Boolean,
        castMode: Boolean,
        mimeHint: String?
    ): String {
        val sb = java.lang.StringBuilder("$baseOrigin/proxy?url=")
            .append(URLEncoder.encode(targetUrl, "UTF-8"))
        val hadHlsFlag = headers["X-Is-Hls"] == "1"
        if (headers.isNotEmpty()) {
            val clean = headers.filterKeys {
                !it.equals("X-Is-Hls", ignoreCase = true) && !it.equals("X-Is-Segment", ignoreCase = true)
            }
            if (clean.isNotEmpty()) {
                val json = JSONObject(clean as Map<*, *>).toString()
                sb.append("&headers=").append(URLEncoder.encode(json, "UTF-8"))
            }
        }
        if (hadHlsFlag) sb.append("&is_hls=1")
        if (convertSrtToVtt) sb.append("&vtt=1")
        if (castMode) sb.append("&cast=1")
        if (!mimeHint.isNullOrBlank()) sb.append("&mime=").append(URLEncoder.encode(mimeHint, "UTF-8"))
        return sb.toString()
    }

    internal fun resolveProxyBaseOrigin(hostHeader: String?, port: Int = getPort()): String {
        val raw = hostHeader?.trim().orEmpty()
        if (raw.isNotEmpty() && Regex("""^[a-zA-Z0-9.\[\]:-]+$""").matches(raw) && !raw.contains("..")) {
            return "http://$raw"
        }
        return "http://127.0.0.1:$port"
    }

    internal fun isSafePublicHttpUrl(rawUrl: String): Boolean {
        val u = try {
            URL(rawUrl.trim())
        } catch (_: Exception) {
            return false
        }
        val scheme = u.protocol.lowercase(Locale.US)
        if (scheme != "http" && scheme != "https") return false
        val host = u.host.lowercase(Locale.US).trim('[', ']')
        if (host.isEmpty()) return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        if (host == "0.0.0.0" || host == "::" || host == "::1" || host == "metadata.google.internal") return false
        // Fast literal IP check
        val ipv4Match = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(host)
        if (ipv4Match != null) {
            val o1 = ipv4Match.groupValues[1].toIntOrNull() ?: return false
            val o2 = ipv4Match.groupValues[2].toIntOrNull() ?: return false
            if (o1 == 0 || o1 == 10 || o1 == 127) return false
            if (o1 == 169 && o2 == 254) return false
            if (o1 == 172 && o2 in 16..31) return false
            if (o1 == 192 && o2 == 168) return false
            if (o1 == 100 && o2 in 64..127) return false
        }
        val cached = safeHostCache[host]
        val now = System.currentTimeMillis()
        if (cached != null && now - cached.second < 5 * 60 * 1000L) {
            return cached.first
        }
        return try {
            val resolved = InetAddress.getAllByName(host)
            val ok = resolved.none { addr ->
                addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isMulticastAddress
            }
            safeHostCache[host] = ok to now
            ok
        } catch (_: Exception) {
            false
        }
    }

    internal fun convertSrtToVtt(raw: String): String {
        val cleaned = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').trim()
        if (cleaned.startsWith("WEBVTT", ignoreCase = true)) {
            return cleaned + "\n"
        }
        val tsRegex = Regex("""^(\d{1,2}:\d{2}:\d{2}),(\d{3})\s*-->\s*(\d{1,2}:\d{2}:\d{2}),(\d{3})(.*)$""")
        val out = java.lang.StringBuilder("WEBVTT\n\n")
        for (line in cleaned.lines()) {
            val t = line.trim()
            val m = tsRegex.matchEntire(t)
            if (m != null) {
                out.append("${m.groupValues[1]}.${m.groupValues[2]} --> ${m.groupValues[3]}.${m.groupValues[4]}${m.groupValues[5]}\n")
            } else {
                out.append(line).append('\n')
            }
        }
        return out.toString()
    }

    internal fun rewriteM3u8Playlist(
        rawText: String,
        baseUrl: URL,
        proxyBaseOrigin: String,
        headersJson: String,
        castMode: Boolean = false
    ): String {
        val uriAttrRegex = Regex("""URI=(?:"([^"]+)"|'([^']+)'|([^,\s]+))""")
        val hlsExtra = buildString {
            append("&is_hls=1")
            if (castMode) append("&cast=1")
            if (headersJson.isNotEmpty()) append("&headers=").append(headersJson)
        }
        val segmentExtra = buildString {
            if (castMode) append("&cast=1")
            append("&is_segment=1")
            if (headersJson.isNotEmpty()) append("&headers=").append(headersJson)
        }
        var nextIsSegment = false
        var nextIsVariant = false
        return rawText.lines().joinToString("\n") { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#") -> {
                    if (trimmed.startsWith("#EXTINF", ignoreCase = true)) {
                        nextIsSegment = true
                        nextIsVariant = false
                    } else if (trimmed.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                        nextIsVariant = true
                        nextIsSegment = false
                    }
                    if (trimmed.contains("URI=")) {
                        val attrExtra = if (trimmed.contains("TYPE=SUBTITLES", true) ||
                            trimmed.contains("TYPE=AUDIO", true) ||
                            trimmed.contains("TYPE=VIDEO", true)
                        ) hlsExtra else segmentExtra
                        uriAttrRegex.replace(trimmed) { match ->
                            val subUri = match.groupValues[1].takeIf { it.isNotEmpty() }
                                ?: match.groupValues[2].takeIf { it.isNotEmpty() }
                                ?: match.groupValues[3]
                            val resolvedSub = try {
                                URL(baseUrl, subUri).toString()
                            } catch (_: Exception) {
                                subUri
                            }
                            val proxiedSub = "$proxyBaseOrigin/proxy?url=${URLEncoder.encode(resolvedSub, "UTF-8")}$attrExtra"
                            """URI="$proxiedSub""""
                        }
                    } else {
                        trimmed
                    }
                }
                trimmed.isEmpty() -> trimmed
                else -> {
                    val resolvedSegment = try {
                        URL(baseUrl, trimmed).toString()
                    } catch (_: Exception) {
                        trimmed
                    }
                    val lineExtra = when {
                        nextIsVariant -> hlsExtra
                        nextIsSegment && !resolvedSegment.contains(".m3u8", ignoreCase = true) -> segmentExtra
                        resolvedSegment.contains(".m3u8", ignoreCase = true) -> hlsExtra
                        else -> segmentExtra
                    }
                    nextIsSegment = false
                    nextIsVariant = false
                    "$proxyBaseOrigin/proxy?url=${URLEncoder.encode(resolvedSegment, "UTF-8")}$lineExtra"
                }
            }
        }
    }

    private fun parseQueryString(query: String): Map<String, String> {
        if (query.isEmpty()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (param in query.split("&")) {
            val eq = param.indexOf("=")
            if (eq > 0) {
                val key = param.substring(0, eq)
                val value = param.substring(eq + 1)
                try {
                    map[URLDecoder.decode(key, "UTF-8")] = URLDecoder.decode(value, "UTF-8")
                } catch (_: Exception) {
                    map[key] = value
                }
            }
        }
        return map
    }

    private data class ParsedHttpRequest(
        val method: String,
        val fullPath: String,
        val headers: Map<String, String>,
        val body: ByteArray
    )

    private fun readHttpRequest(input: InputStream): ParsedHttpRequest? {
        val headerBuf = ByteArrayOutputStream()
        var matchState = 0
        val one = ByteArray(1)
        var total = 0
        while (total < 32768) {
            val r = input.read(one)
            if (r == -1) return null
            val b = one[0]
            headerBuf.write(b.toInt())
            total++
            matchState = when (matchState) {
                0 -> if (b == '\r'.code.toByte()) 1 else if (b == '\n'.code.toByte()) 4 else 0
                1 -> if (b == '\n'.code.toByte()) 2 else if (b == '\r'.code.toByte()) 1 else 0
                2 -> if (b == '\r'.code.toByte()) 3 else if (b == '\n'.code.toByte()) 99 else 0
                3 -> if (b == '\n'.code.toByte()) 99 else 0
                4 -> if (b == '\n'.code.toByte()) 99 else if (b == '\r'.code.toByte()) 1 else 0
                else -> 0
            }
            if (matchState == 99) break
        }
        val rawHeaderStr = headerBuf.toString("UTF-8")
        val lines = rawHeaderStr.split("\r\n", "\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val reqParts = lines[0].split(" ")
        if (reqParts.size < 2) return null

        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val colon = lines[i].indexOf(':')
            if (colon > 0) {
                headers[lines[i].substring(0, colon).trim().lowercase(Locale.US)] =
                    lines[i].substring(colon + 1).trim()
            }
        }

        val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 262_144) ?: 0
        val bodyBytes = if (contentLength > 0) {
            val buf = ByteArray(contentLength)
            var off = 0
            while (off < contentLength) {
                val r = input.read(buf, off, contentLength - off)
                if (r == -1) break
                off += r
            }
            if (off == contentLength) buf else buf.copyOf(off)
        } else {
            ByteArray(0)
        }

        return ParsedHttpRequest(
            method = reqParts[0].uppercase(Locale.US),
            fullPath = reqParts[1],
            headers = headers,
            body = bodyBytes
        )
    }

    private fun handleClient(socket: Socket) {
        try {
            socket.soTimeout = 30000
            val input = socket.getInputStream()
            val output = socket.getOutputStream()

            val req = readHttpRequest(input) ?: run {
                socket.close()
                return
            }

            if (req.method == "OPTIONS") {
                sendCorsOptionsResponse(output)
                socket.close()
                return
            }

            requestCounter.incrementAndGet()
            val rangeHeader = req.headers["range"]
            val proxyBaseOrigin = resolveProxyBaseOrigin(req.headers["host"])

            val queryIdx = req.fullPath.indexOf("?")
            val pathOnly = if (queryIdx != -1) req.fullPath.substring(0, queryIdx) else req.fullPath
            val queryMap = if (queryIdx != -1) parseQueryString(req.fullPath.substring(queryIdx + 1)) else emptyMap()

            // Route 1: Proxy endpoints (/proxy, /api/proxy, /stream, /m3u8-proxy or any url= query)
            if (pathOnly == "/proxy" || pathOnly == "/stream" || pathOnly == "/api/proxy" || pathOnly == "/m3u8-proxy" || queryMap.containsKey("url")) {
                val targetUrl = queryMap["url"]
                if (targetUrl.isNullOrEmpty()) {
                    sendHttpError(output, 400, "Missing 'url' parameter")
                    socket.close()
                    return
                }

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

                queryMap["referer"]?.let { customHeaders["Referer"] = it }
                queryMap["origin"]?.let { customHeaders["Origin"] = it }
                queryMap["cookie"]?.let { customHeaders["Cookie"] = it }
                queryMap["ua"]?.let { customHeaders["User-Agent"] = it }
                if (queryMap["is_segment"] == "1") {
                    customHeaders["X-Is-Segment"] = "1"
                } else if (queryMap["is_hls"] == "1" || queryMap["hls"] == "1" || queryMap["media"] == "video" || queryMap["media"] == "ts") {
                    customHeaders["X-Is-Hls"] = "1"
                }

                proxyRequest(
                    targetUrl = targetUrl,
                    headers = customHeaders,
                    rangeHeader = rangeHeader,
                    method = req.method,
                    proxyBaseOrigin = proxyBaseOrigin,
                    convertSrtToVtt = queryMap["vtt"] == "1",
                    castMode = queryMap["cast"] == "1",
                    mimeHint = queryMap["mime"],
                    output = output
                )
                return
            }

            // Route 2: Local offline file / content:// URI streaming for Chromecast & LAN
            if (pathOnly == "/local") {
                val mediaId = queryMap["id"]
                if (mediaId.isNullOrBlank()) {
                    sendHttpError(output, 400, "Missing local media 'id'")
                    socket.close()
                    return
                }
                serveLocalMedia(
                    id = mediaId,
                    rangeHeader = rangeHeader,
                    method = req.method,
                    convertVtt = queryMap["vtt"] == "1",
                    output = output
                )
                return
            }

            // Route 3: Health & Status JSON
            if (pathOnly == "/health" || pathOnly == "/api/health") {
                val stats = _statsFlow.value
                val json = JSONObject().apply {
                    put("ok", true)
                    put("status", "ok")
                    put("service", "zenkai-in-app-proxy")
                    put("version", "1.7.5")
                    put("port", stats.port)
                    put("host", currentBindHost)
                    put("lanIp", stats.lanIp ?: JSONObject.NULL)
                    put("lanUrl", stats.lanUrl ?: JSONObject.NULL)
                    put("allLanUrls", JSONArray(stats.allLanUrls))
                    put("wifiProxyEnabled", wifiProxyEnabled)
                    put("keepAliveEnabled", keepAliveEnabled)
                    put("hasNowPlaying", nowPlaying != null)
                    put("requestCount", requestCounter.get())
                    put("activeConnections", activeConnections.get().coerceAtLeast(0))
                }
                sendJson(output, 200, json.toString())
                return
            }

            if (pathOnly == "/status") {
                val npJson = buildNowPlayingJson(proxyBaseOrigin)

                val stats = _statsFlow.value
                val json = JSONObject().apply {
                    put("ok", true)
                    put("lanUrl", stats.lanUrl ?: JSONObject.NULL)
                    put("allLanUrls", JSONArray(stats.allLanUrls))
                    put("bindAddress", currentBindHost)
                    put("port", stats.port)
                    put("wifiProxyEnabled", wifiProxyEnabled)
                    put("foregroundServiceActive", WifiProxyService.isRunning.value)
                    put("requestCount", requestCounter.get())
                    put("localMediaCount", localMediaRegistry.size)
                    put("nowPlaying", npJson)
                }
                sendJson(output, 200, json.toString())
                return
            }

            // Route 4: LAN Movie, Anime & Captions Extractor Bridge API
            if (pathOnly == "/api/movies/servers") {
                val tmdbId = (queryMap["id"] ?: queryMap["tmdbId"])?.toIntOrNull() ?: 1
                val type = queryMap["type"] ?: "movie"
                val s = queryMap["season"]?.toIntOrNull() ?: 1
                val e = queryMap["episode"]?.toIntOrNull() ?: 1
                val arr = JSONArray().apply {
                    MovieRepository.getMovieServers(tmdbId, type, s, e).forEach { srv ->
                        put(JSONObject().apply {
                            put("id", srv.id)
                            put("name", srv.label)
                            put("isDirect", srv.isDirect)
                            put("embedUrl", srv.embedUrl)
                            put("tags", JSONArray(srv.tags))
                        })
                    }
                }
                sendJson(output, 200, JSONObject().put("ok", true).put("servers", arr).toString())
                return
            }

            if (pathOnly == "/api/movies/trending") {
                val mType = queryMap["type"] ?: "all"
                val page = queryMap["page"]?.toIntOrNull() ?: 1
                val items = runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(12_000L) { MovieRepository.getTrending(mType, page) }.orEmpty()
                }
                sendJson(output, 200, JSONObject().put("ok", true).put("items", movieItemsToJson(items)).toString())
                return
            }

            if (pathOnly == "/api/movies/search") {
                val q = queryMap["q"] ?: queryMap["query"] ?: ""
                val mType = queryMap["type"] ?: "multi"
                val page = queryMap["page"]?.toIntOrNull() ?: 1
                val items = runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(12_000L) { MovieRepository.search(q, mType, page) }.orEmpty()
                }
                sendJson(output, 200, JSONObject().put("ok", true).put("items", movieItemsToJson(items)).toString())
                return
            }

            if (pathOnly == "/api/movies/details") {
                val id = (queryMap["id"] ?: queryMap["tmdbId"])?.toIntOrNull() ?: 0
                val mType = queryMap["type"] ?: "movie"
                val details = if (id > 0) runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(12_000L) { MovieRepository.getDetails(id, mType) }
                } else null
                if (details == null) {
                    sendHttpError(output, 404, "Title details not found")
                    return
                }
                val json = JSONObject().apply {
                    put("ok", true)
                    put("id", details.id)
                    put("type", details.type)
                    put("title", details.title)
                    put("year", details.year ?: "")
                    put("imdbId", details.imdbId ?: "")
                    put("poster", details.posterUrl ?: "")
                    put("backdrop", details.backdropUrl ?: "")
                    put("seasons", JSONArray().apply {
                        details.seasons.forEach { s ->
                            put(JSONObject().apply {
                                put("seasonNumber", s.seasonNumber)
                                put("name", s.name)
                                put("episodeCount", s.episodeCount)
                            })
                        }
                    })
                }
                sendJson(output, 200, json.toString())
                return
            }

            if (pathOnly == "/api/movies/episodes") {
                val id = (queryMap["id"] ?: queryMap["tmdbId"])?.toIntOrNull() ?: 0
                val season = queryMap["season"]?.toIntOrNull() ?: 1
                val eps = if (id > 0) runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(12_000L) { MovieRepository.getEpisodes(id, season) }.orEmpty()
                } else emptyList()
                val arr = JSONArray().apply {
                    eps.forEach { ep ->
                        put(JSONObject().apply {
                            put("episodeNumber", ep.episodeNumber)
                            put("name", ep.name)
                            put("still", ep.stillUrl ?: "")
                        })
                    }
                }
                sendJson(output, 200, JSONObject().put("ok", true).put("episodes", arr).toString())
                return
            }

            if (pathOnly == "/api/subtitles") {
                val tmdbId = queryMap["tmdbId"]?.toIntOrNull() ?: 0
                val type = queryMap["type"] ?: "movie"
                val season = queryMap["season"]?.toIntOrNull() ?: 1
                val episode = queryMap["episode"]?.toIntOrNull() ?: 1
                val imdbId = queryMap["imdbId"]
                val title = queryMap["title"] ?: ""
                val subs = if (tmdbId > 0) runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(10_000L) {
                        SubtitleRepository.fetchOpenSubtitlesByTmdb(tmdbId, type, title, season, episode, imdbId)
                    }.orEmpty()
                } else emptyList()
                val arr = JSONArray().apply {
                    subs.forEach { sub ->
                        put(JSONObject().apply {
                            put("id", sub.id)
                            put("url", sub.url)
                            put("proxiedVttUrl", encodeProxyUrl(proxyBaseOrigin, sub.url, emptyMap(), true, false, null))
                            put("lang", sub.language)
                            put("label", sub.label)
                            put("source", sub.source)
                        })
                    }
                }
                sendJson(output, 200, JSONObject().put("ok", true).put("subtitles", arr).toString())
                return
            }

            if (pathOnly == "/api/anime/search") {
                val q = queryMap["q"] ?: queryMap["query"] ?: ""
                val items: List<com.nyyrox.aniverse.data.Anime> = runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(12_000L) {
                        if (q.isBlank()) anilistRepo.list(sort = "TRENDING_DESC", page = 1, perPage = 24)
                        else anilistRepo.searchAnime(q, page = 1, perPage = 24)
                    }.orEmpty()
                }
                val arr = JSONArray().apply {
                    items.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id)
                            put("title", a.title)
                            put("type", a.format ?: "TV")
                            put("year", a.seasonYear?.toString() ?: "")
                            put("poster", a.cover)
                            put("episodes", a.episodes ?: 12)
                        })
                    }
                }
                sendJson(output, 200, JSONObject().put("ok", true).put("items", arr).toString())
                return
            }

            if (pathOnly == "/api/anime/details") {
                val id = queryMap["id"]?.toIntOrNull() ?: 0
                val anime = if (id > 0) runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(12_000L) { runCatching { anilistRepo.detail(id) }.getOrNull() }
                } else null
                if (anime == null) {
                    sendHttpError(output, 404, "Anime not found")
                    return
                }
                val json = JSONObject().apply {
                    put("ok", true)
                    put("id", anime.id)
                    put("title", anime.title)
                    put("episodes", anime.episodes ?: 12)
                    put("poster", anime.cover)
                    put("year", anime.seasonYear?.toString() ?: "")
                }
                sendJson(output, 200, json.toString())
                return
            }

            if (pathOnly == "/api/anime/servers") {
                val id = queryMap["id"]?.toIntOrNull() ?: 0
                val audio = queryMap["audio"] ?: "sub"
                val providers = DirectStreamResolver.getDefaultDirectProviders(audio, id)
                val arr = JSONArray().apply {
                    providers.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("isDirect", p.isDirectStream)
                            put("tags", JSONArray(listOf(if (p.isMultiAudio) "Multi-Audio" else audio.uppercase(), p.serverBadge)))
                        })
                    }
                    MovieRepository.ANIME_TMDB_DIRECT_SERVERS.forEach { (k, label) ->
                        put(JSONObject().apply {
                            put("id", "tmdb:$k")
                            put("name", label)
                            put("isDirect", true)
                            put("tags", JSONArray(listOf("TMDB Bridge", "Multi-Audio")))
                        })
                    }
                }
                sendJson(output, 200, JSONObject().put("ok", true).put("servers", arr).toString())
                return
            }

            if (pathOnly == "/api/anime/stream") {
                handleApiAnimeStream(queryMap, proxyBaseOrigin, output)
                return
            }

            if (pathOnly == "/api/movies/stream") {
                handleApiMovieStream(queryMap, proxyBaseOrigin, output)
                return
            }

            if (pathOnly == "/api/moviebox/token") {
                val token = runBlocking(Dispatchers.IO) {
                    withTimeoutOrNull(8_000L) {
                        runCatching { MovieBoxResolver.ensureTokenBootstrapped() }.getOrNull()
                    }
                }
                val json = JSONObject().apply {
                    put("ok", !token.isNullOrBlank())
                    put("tokenLength", token?.length ?: 0)
                }
                sendJson(output, if (!token.isNullOrBlank()) 200 else 502, json.toString())
                return
            }

            if (pathOnly == "/api/fetch") {
                handleApiFetch(req, queryMap, output)
                return
            }

            // Route 5: In-App LAN Cinema Hub (open http://<phone-ip>:8765 from Smart TV / browser)
            if (pathOnly == "/" || pathOnly == "/watch" || pathOnly == "/index.html") {
                serveLanHubHtml(proxyBaseOrigin, output)
                return
            }

            sendHttpError(output, 404, "Endpoint not found on StreamProxyServer")
        } catch (_: Exception) {
            // Client closed connection during playback or seek
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private fun movieItemsToJson(items: List<com.nyyrox.aniverse.data.movie.MovieItem>): JSONArray = JSONArray().apply {
        items.forEach { m ->
            put(JSONObject().apply {
                put("id", m.id)
                put("type", m.type)
                put("title", m.title)
                put("year", m.year ?: "")
                put("poster", m.posterUrl ?: "")
            })
        }
    }

    private fun subtitleHeadersForProxy(url: String, fallbackHeaders: Map<String, String>): Map<String, String> {
        val low = url.lowercase(Locale.US)
        return if (low.contains("opensubtitles") || low.contains("wyzie") || low.contains("strem.io")) {
            emptyMap()
        } else {
            fallbackHeaders
        }
    }

    private fun handleApiAnimeStream(
        queryMap: Map<String, String>,
        proxyBaseOrigin: String,
        output: OutputStream
    ) {
        val anilistId = queryMap["id"]?.toIntOrNull()
        if (anilistId == null || anilistId <= 0) {
            sendHttpError(output, 400, "Missing or invalid anime 'id'")
            return
        }
        val ep = queryMap["ep"]?.toIntOrNull() ?: 1
        val audio = queryMap["audio"] ?: "sub"
        val isDub = audio.equals("dub", ignoreCase = true)
        val server = queryMap["server"] ?: "flixcloud-sub"

        if (server.startsWith("tmdb:", ignoreCase = true)) {
            val tmdbSrv = server.removePrefix("tmdb:")
            val res = runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(35_000L) {
                    val anime = runCatching { anilistRepo.detail(anilistId) }.getOrNull()
                    val target = MovieRepository.resolveAnimeTmdbTarget(
                        anilistId = anilistId,
                        episode = ep,
                        title = anime?.title.orEmpty(),
                        year = anime?.seasonYear,
                        format = anime?.format
                    ) ?: return@withTimeoutOrNull null
                    MovieRepository.fetchMovieStream(
                        id = target.tmdbId,
                        type = target.tmdbType,
                        season = target.season,
                        episode = target.episode,
                        title = anime?.title,
                        year = anime?.seasonYear?.toString(),
                        imdbId = target.imdbId,
                        serverId = tmdbSrv
                    )
                }
            }
            if (res == null || !res.success || res.streamUrl.isBlank()) {
                sendJson(output, 404, JSONObject().put("success", false).put("error", res?.error ?: "TMDB anime bridge returned no streams").toString())
                return
            }
            val json = JSONObject().apply {
                put("success", true)
                put("server", res.server)
                put("title", res.title)
                put("quality", res.quality)
                put("format", res.format)
                put("proxiedUrl", encodeProxyUrl(proxyBaseOrigin, res.streamUrl, res.headers, false, false, null))
                put("streams", JSONArray().apply {
                    res.streams.forEach { opt ->
                        put(JSONObject().apply {
                            put("quality", opt.quality)
                            put("url", opt.streamUrl)
                            put("proxiedUrl", encodeProxyUrl(proxyBaseOrigin, opt.streamUrl, opt.headers.ifEmpty { res.headers }, false, false, null))
                            put("format", opt.format)
                            put("sizeLabel", opt.sizeLabel ?: JSONObject.NULL)
                        })
                    }
                })
                put("subtitles", JSONArray().apply {
                    res.subtitles.forEach { sub ->
                        val hdrs = subtitleHeadersForProxy(sub.url, res.headers)
                        put(JSONObject().apply {
                            put("id", sub.id)
                            put("url", sub.url)
                            put("proxiedVttUrl", encodeProxyUrl(proxyBaseOrigin, sub.url, hdrs, true, false, null))
                            put("lang", sub.language)
                            put("label", sub.label)
                            put("source", sub.source ?: res.server)
                        })
                    }
                })
            }
            sendJson(output, 200, json.toString())
            return
        }

        val resolved = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(25_000L) {
                val anime = runCatching { anilistRepo.detail(anilistId) }.getOrNull()
                val title = anime?.title.orEmpty()
                val srvType = when {
                    server.contains("acdn", true) || server.contains("salt", true) -> ServerType.ACDN
                    server.contains("flixcloud-2", true) || server.contains("flixcloud 2", true) || server.contains("flixcloud2", true) -> ServerType.FLIXCLOUD_2
                    server.contains("flix", true) -> ServerType.FLIXCLOUD
                    server.contains("vidstream", true) -> ServerType.VIDSTREAM
                    server.contains("mega", true) -> ServerType.MEGAPLAY
                    else -> null
                }
                val prio = DirectStreamResolver.resolvePriorityStream(
                    anilistId = anilistId,
                    episode = ep,
                    isDub = isDub,
                    animeTitle = title,
                    preferredServer = srvType
                )?.result ?: DirectStreamResolver.resolveDirectStream(anilistId, ep, server, isDub, title)
                val extraSubs = SubtitleRepository.fetchAllSubtitles(
                    anilistId = anilistId,
                    title = title,
                    episode = ep,
                    isMovie = anime?.format.equals("MOVIE", ignoreCase = true),
                    audio = audio,
                    activeServerName = server,
                    romajiTitle = anime?.romajiTitle
                )
                prio to extraSubs
            }
        }
        val streamRes = resolved?.first
        val subs = ((streamRes?.subtitles.orEmpty()) + resolved?.second.orEmpty()).distinctBy { it.url }
        if (streamRes == null || streamRes.streamUrl.isBlank()) {
            sendJson(output, 404, JSONObject().put("success", false).put("error", "Anime stream unavailable on $server").toString())
            return
        }
        val proxiedMain = encodeProxyUrl(proxyBaseOrigin, streamRes.streamUrl, streamRes.headers, false, false, null)
        val json = JSONObject().apply {
            put("success", true)
            put("server", server)
            put("quality", "Auto HLS")
            put("format", "hls")
            put("proxiedUrl", proxiedMain)
            put("streams", JSONArray().apply {
                put(JSONObject().apply {
                    put("quality", "Auto HLS")
                    put("url", streamRes.streamUrl)
                    put("proxiedUrl", proxiedMain)
                    put("format", "hls")
                })
            })
            put("subtitles", JSONArray().apply {
                subs.forEach { sub ->
                    val hdrs = subtitleHeadersForProxy(sub.url, streamRes.headers)
                    put(JSONObject().apply {
                        put("id", sub.id)
                        put("url", sub.url)
                        put("proxiedVttUrl", encodeProxyUrl(proxyBaseOrigin, sub.url, hdrs, true, false, null))
                        put("lang", sub.language)
                        put("label", sub.label)
                        put("source", sub.source)
                    })
                }
            })
        }
        sendJson(output, 200, json.toString())
    }

    private fun handleApiMovieStream(
        queryMap: Map<String, String>,
        proxyBaseOrigin: String,
        output: OutputStream
    ) {
        val tmdbId = (queryMap["tmdbId"] ?: queryMap["id"])?.toIntOrNull()
        val type = (queryMap["type"] ?: "movie").lowercase(Locale.US)
        if (tmdbId == null || tmdbId <= 0) {
            sendHttpError(output, 400, "Missing or invalid 'tmdbId'")
            return
        }
        val season = queryMap["season"]?.toIntOrNull() ?: 1
        val episode = queryMap["episode"]?.toIntOrNull() ?: 1
        val server = queryMap["server"] ?: "moviebox"
        val title = queryMap["title"]
        val year = queryMap["year"]
        val imdbId = queryMap["imdbId"]
        val dub = queryMap["dub"]?.takeIf { it.isNotBlank() }

        val serverOption = MovieRepository.getMovieServers(tmdbId, type, season, episode)
            .firstOrNull { it.id.equals(server, ignoreCase = true) }

        val res = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(40_000L) {
                MovieRepository.fetchMovieStream(
                    id = tmdbId,
                    type = type,
                    season = season,
                    episode = episode,
                    title = title,
                    year = year,
                    dubId = dub,
                    imdbId = imdbId,
                    serverId = server
                )
            }
        }

        // If hybrid/embed server had no direct URL or failed direct decryption, sniff on phone WebView if available!
        var sniffedUrl: String? = null
        var sniffedHeaders: Map<String, String> = emptyMap()
        var sniffedSubs: List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack> = emptyList()
        val needSniff = (res == null || !res.success || res.streamUrl.isBlank()) &&
            serverOption != null && !serverOption.isDirect && serverOption.embedUrl.isNotBlank() &&
            queryMap["sniff"] != "0"

        if (needSniff && appContext != null) {
            val sniffed = runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(16_000L) {
                    runCatching { StreamSniffer.sniff(appContext!!, serverOption!!.embedUrl, timeoutMs = 15_000L) }.getOrNull()
                }
            }
            if (sniffed != null && sniffed.streamUrl.isNotBlank()) {
                sniffedUrl = sniffed.streamUrl
                sniffedHeaders = sniffed.headers
                sniffedSubs = sniffed.subtitles
            }
        }

        val osFallbackSubs = if (res == null || res.subtitles.isEmpty()) {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(6_000L) {
                    SubtitleRepository.fetchOpenSubtitlesByTmdb(tmdbId, type, title.orEmpty(), season, episode, imdbId)
                }.orEmpty()
            }
        } else emptyList()

        if (res != null && res.success && res.streamUrl.isNotBlank()) {
            val allSubs = (res.subtitles + osFallbackSubs.map {
                com.nyyrox.aniverse.data.movie.MovieSubtitle(it.id, it.label, it.language, it.url, it.source)
            }).distinctBy { it.url }

            val json = JSONObject().apply {
                put("success", true)
                put("server", res.server)
                put("title", res.title)
                put("quality", res.quality)
                put("format", res.format)
                put("streamUrl", res.streamUrl)
                put("proxiedUrl", encodeProxyUrl(proxyBaseOrigin, res.streamUrl, res.headers, false, false, null))
                put("embedUrl", serverOption?.embedUrl ?: "")
                put("error", JSONObject.NULL)
                put("headers", JSONObject(res.headers as Map<*, *>))
                put("dubs", JSONArray().apply {
                    res.dubs.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id)
                            put("label", d.label)
                            put("selected", d.selected)
                        })
                    }
                })
                put("streams", JSONArray().apply {
                    res.streams.forEach { opt ->
                        val h = opt.headers.ifEmpty { res.headers }
                        put(JSONObject().apply {
                            put("id", "${opt.quality}_${opt.format}")
                            put("quality", opt.quality)
                            put("url", opt.streamUrl)
                            put("proxiedUrl", encodeProxyUrl(proxyBaseOrigin, opt.streamUrl, h, false, false, null))
                            put("format", opt.format)
                            put("resolutionNum", opt.resolutionNum ?: JSONObject.NULL)
                            put("sizeLabel", opt.sizeLabel ?: JSONObject.NULL)
                            put("specTag", opt.quality)
                        })
                    }
                })
                put("subtitles", JSONArray().apply {
                    allSubs.forEach { sub ->
                        val hdrs = subtitleHeadersForProxy(sub.url, res.headers)
                        put(JSONObject().apply {
                            put("id", sub.id)
                            put("url", sub.url)
                            put("proxiedVttUrl", encodeProxyUrl(proxyBaseOrigin, sub.url, hdrs, true, false, null))
                            put("lang", sub.language)
                            put("label", sub.label)
                            put("source", sub.source ?: "")
                        })
                    }
                })
            }
            sendJson(output, 200, json.toString())
            return
        }

        if (!sniffedUrl.isNullOrBlank()) {
            val proxiedMain = encodeProxyUrl(proxyBaseOrigin, sniffedUrl!!, sniffedHeaders, false, false, null)
            val allSubs = (sniffedSubs + osFallbackSubs).distinctBy { it.url }
            val json = JSONObject().apply {
                put("success", true)
                put("server", server)
                put("title", title ?: "")
                put("quality", "Auto")
                put("format", if (sniffedUrl!!.contains(".m3u8", true)) "hls" else "mp4")
                put("streamUrl", sniffedUrl)
                put("proxiedUrl", proxiedMain)
                put("embedUrl", serverOption?.embedUrl ?: "")
                put("streams", JSONArray().apply {
                    put(JSONObject().apply {
                        put("quality", "Sniffed HD")
                        put("url", sniffedUrl)
                        put("proxiedUrl", proxiedMain)
                        put("format", if (sniffedUrl!!.contains(".m3u8", true)) "hls" else "mp4")
                    })
                })
                put("subtitles", JSONArray().apply {
                    allSubs.forEach { sub ->
                        val hdrs = subtitleHeadersForProxy(sub.url, sniffedHeaders)
                        put(JSONObject().apply {
                            put("id", sub.id)
                            put("url", sub.url)
                            put("proxiedVttUrl", encodeProxyUrl(proxyBaseOrigin, sub.url, hdrs, true, false, null))
                            put("lang", sub.language)
                            put("label", sub.label)
                            put("source", sub.source)
                        })
                    }
                })
            }
            sendJson(output, 200, json.toString())
            return
        }

        val errJson = JSONObject().apply {
            put("success", false)
            put("server", server)
            put("title", title ?: "")
            put("embedUrl", serverOption?.embedUrl ?: "")
            put("error", res?.error ?: "Could not extract direct stream from $server")
            put("subtitles", JSONArray().apply {
                osFallbackSubs.forEach { sub ->
                    put(JSONObject().apply {
                        put("id", sub.id)
                        put("url", sub.url)
                        put("proxiedVttUrl", encodeProxyUrl(proxyBaseOrigin, sub.url, emptyMap(), true, false, null))
                        put("lang", sub.language)
                        put("label", sub.label)
                        put("source", sub.source)
                    })
                }
            })
        }
        sendJson(output, if (serverOption?.embedUrl?.isNotBlank() == true) 200 else 404, errJson.toString())
    }

    private fun handleApiFetch(
        req: ParsedHttpRequest,
        queryMap: Map<String, String>,
        output: OutputStream
    ) {
        var targetUrl = queryMap["url"]
        var upstreamMethod = "GET"
        var upstreamBody: String? = null
        val customHeaders = mutableMapOf<String, String>()

        if (req.method == "POST" && req.body.isNotEmpty()) {
            try {
                val bodyJson = JSONObject(String(req.body, Charsets.UTF_8))
                if (targetUrl.isNullOrBlank()) targetUrl = bodyJson.optString("url")
                upstreamMethod = bodyJson.optString("method", "GET").uppercase(Locale.US)
                if (bodyJson.has("body") && !bodyJson.isNull("body")) {
                    upstreamBody = bodyJson.optString("body")
                }
                bodyJson.optJSONObject("headers")?.let { hObj ->
                    val keys = hObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        customHeaders[k] = hObj.optString(k)
                    }
                }
            } catch (_: Exception) {}
        }

        val urlStr = targetUrl?.trim().orEmpty()
        if (urlStr.isEmpty() || !isSafePublicHttpUrl(urlStr)) {
            sendHttpError(output, 403, "Target URL blocked or invalid")
            return
        }

        try {
            val builder = Request.Builder().url(urlStr)
            if (upstreamMethod == "POST") {
                val rb = (upstreamBody ?: "").toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                builder.post(rb)
            } else {
                builder.get()
            }
            if (!customHeaders.containsKey("User-Agent")) {
                builder.header("User-Agent", StreamSniffer.TARGET_UA)
            }
            customHeaders.forEach { (k, v) -> builder.header(k, v) }

            ZenkaiPlayerEngine.sharedOkHttpClient.newCall(builder.build()).execute().use { resp ->
                val text = resp.body.string()
                val result = JSONObject().apply {
                    put("ok", resp.code in 200..299)
                    put("status", resp.code)
                    put("url", resp.request.url.toString())
                    put("contentType", resp.header("Content-Type") ?: "")
                    put("body", text)
                }
                sendJson(output, 200, result.toString())
            }
        } catch (e: Exception) {
            sendHttpError(output, 502, "Fetch failed: ${e.message ?: "error"}")
        }
    }

    private fun serveLocalMedia(
        id: String,
        rangeHeader: String?,
        method: String,
        convertVtt: Boolean,
        output: OutputStream
    ) {
        val entry = localMediaRegistry[id]
        if (entry == null) {
            sendHttpError(output, 404, "Local media entry expired or not found")
            return
        }

        if (convertVtt) {
            val rawText = try {
                if (entry.uriString.startsWith("content://")) {
                    appContext?.contentResolver?.openInputStream(Uri.parse(entry.uriString))?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                } else {
                    val file = localFileFromUriOrPath(entry.uriString)
                    if (file != null && file.exists()) file.readText(Charsets.UTF_8) else null
                }
            } catch (_: Exception) { null }
            if (rawText == null) {
                sendHttpError(output, 404, "Could not read local subtitle")
                return
            }
            val vttBytes = convertSrtToVtt(rawText).toByteArray(Charsets.UTF_8)
            val sb = java.lang.StringBuilder()
            sb.append("HTTP/1.1 200 OK\r\n")
            appendCommonCorsHeaders(sb)
            sb.append("Content-Type: text/vtt; charset=utf-8\r\n")
            sb.append("Content-Length: ${vttBytes.size}\r\n")
            sb.append("Connection: close\r\n\r\n")
            output.write(sb.toString().toByteArray(Charsets.UTF_8))
            if (method != "HEAD") output.write(vttBytes)
            output.flush()
            return
        }

        if (entry.uriString.startsWith("content://")) {
            val ctx = appContext
            if (ctx == null) {
                sendHttpError(output, 500, "App context unavailable")
                return
            }
            val uri = Uri.parse(entry.uriString)
            val mime = ctx.contentResolver.getType(uri)?.takeIf { it.isNotBlank() && it != "application/octet-stream" } ?: entry.mimeType
            val afd = try { ctx.contentResolver.openAssetFileDescriptor(uri, "r") } catch (_: Exception) { null }
            val totalLen = afd?.length ?: -1L
            val input = afd?.createInputStream() ?: try { ctx.contentResolver.openInputStream(uri) } catch (_: Exception) { null }
            if (input == null) {
                try { afd?.close() } catch (_: Exception) {}
                sendHttpError(output, 404, "Local SAF/MediaStore file unavailable")
                return
            }

            try {
                if (totalLen > 0L) {
                    val range = parseByteRange(rangeHeader, totalLen)
                    if (range == null) {
                        sendRangeNotSatisfiable(output, totalLen)
                        return
                    }
                    val (start, end) = range
                    val isPartial = !rangeHeader.isNullOrBlank()
                    val len = end - start + 1
                    val sb = java.lang.StringBuilder()
                    sb.append(if (isPartial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                    appendCommonCorsHeaders(sb)
                    sb.append("Accept-Ranges: bytes\r\n")
                    sb.append("Content-Type: $mime\r\n")
                    sb.append("Content-Length: $len\r\n")
                    if (isPartial) sb.append("Content-Range: bytes $start-$end/$totalLen\r\n")
                    sb.append("Connection: close\r\n\r\n")
                    output.write(sb.toString().toByteArray(Charsets.UTF_8))
                    output.flush()
                    if (method != "HEAD") {
                        skipFully(input, start)
                        copyBounded(input, output, len)
                        output.flush()
                    }
                } else {
                    val sb = java.lang.StringBuilder()
                    sb.append("HTTP/1.1 200 OK\r\n")
                    appendCommonCorsHeaders(sb)
                    sb.append("Content-Type: $mime\r\n")
                    sb.append("Connection: close\r\n\r\n")
                    output.write(sb.toString().toByteArray(Charsets.UTF_8))
                    output.flush()
                    if (method != "HEAD") {
                        input.copyTo(output, 65536)
                        output.flush()
                    }
                }
            } finally {
                try { input.close() } catch (_: Exception) {}
                try { afd?.close() } catch (_: Exception) {}
            }
            return
        }

        val file = localFileFromUriOrPath(entry.uriString)
        if (file == null || !file.exists() || !file.isFile) {
            sendHttpError(output, 404, "Local media file not found")
            return
        }
        val totalLen = file.length()
        val range = parseByteRange(rangeHeader, totalLen)
        if (range == null) {
            sendRangeNotSatisfiable(output, totalLen)
            return
        }
        val (start, end) = range
        val isPartial = !rangeHeader.isNullOrBlank()
        val len = end - start + 1

        val sb = java.lang.StringBuilder()
        sb.append(if (isPartial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
        appendCommonCorsHeaders(sb)
        sb.append("Accept-Ranges: bytes\r\n")
        sb.append("Content-Type: ${entry.mimeType}\r\n")
        sb.append("Content-Length: $len\r\n")
        if (isPartial) sb.append("Content-Range: bytes $start-$end/$totalLen\r\n")
        sb.append("Connection: close\r\n\r\n")
        output.write(sb.toString().toByteArray(Charsets.UTF_8))
        output.flush()

        if (method != "HEAD") {
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(start)
                val buf = ByteArray(65536)
                var remaining = len
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val r = raf.read(buf, 0, toRead)
                    if (r == -1) break
                    output.write(buf, 0, r)
                    remaining -= r
                }
                output.flush()
            }
        }
    }

    private fun localFileFromUriOrPath(uriOrPath: String): File? {
        return when {
            uriOrPath.startsWith("file://") -> Uri.parse(uriOrPath).path?.let { File(it) }
            uriOrPath.startsWith("/") -> File(uriOrPath)
            else -> null
        }
    }

    private fun parseByteRange(rangeHeader: String?, totalLen: Long): Pair<Long, Long>? {
        if (totalLen <= 0L) return 0L to 0L
        if (rangeHeader.isNullOrBlank()) return 0L to (totalLen - 1L)
        val clean = rangeHeader.trim().removePrefix("bytes=").substringBefore(",").trim()
        val dash = clean.indexOf('-')
        if (dash < 0) return null
        val startStr = clean.substring(0, dash).trim()
        val endStr = clean.substring(dash + 1).trim()
        return try {
            if (startStr.isEmpty()) {
                val suffix = endStr.toLong()
                val start = (totalLen - suffix).coerceAtLeast(0L)
                start to (totalLen - 1L)
            } else {
                val start = startStr.toLong()
                val end = if (endStr.isEmpty()) totalLen - 1L else endStr.toLong().coerceAtMost(totalLen - 1L)
                if (start > end || start < 0L || start >= totalLen) null else start to end
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val discard = ByteArray(16384)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val r = input.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
                if (r == -1) break
                remaining -= r
            }
        }
    }

    private fun copyBounded(input: InputStream, output: OutputStream, length: Long) {
        val buf = ByteArray(65536)
        var remaining = length
        while (remaining > 0L) {
            val r = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
            if (r == -1) break
            output.write(buf, 0, r)
            remaining -= r
        }
    }

    private fun inferMimeFromNameOrUri(name: String, uri: String): String {
        val low = "$name $uri".lowercase(Locale.US)
        return when {
            low.contains(".m3u8") -> "application/vnd.apple.mpegurl"
            low.contains(".mkv") -> "video/x-matroska"
            low.contains(".webm") -> "video/webm"
            low.contains(".ts") -> "video/MP2T"
            low.contains(".vtt") -> "text/vtt"
            low.contains(".srt") -> "application/x-subrip"
            else -> "video/mp4"
        }
    }

    private fun proxyRequest(
        targetUrl: String,
        headers: Map<String, String>,
        rangeHeader: String?,
        method: String,
        proxyBaseOrigin: String,
        convertSrtToVtt: Boolean,
        castMode: Boolean,
        mimeHint: String?,
        output: OutputStream
    ) {
        val lowUrl = targetUrl.lowercase(Locale.US)
        val cleanNoQuery = lowUrl.substringBefore("?")
        val isSegment = headerIgnoreCase(headers, "X-Is-Segment") == "1"
        val explicitHls = headerIgnoreCase(headers, "X-Is-Hls") == "1"
        val isM3u8 = !convertSrtToVtt && !isSegment && (explicitHls ||
                ((lowUrl.contains(".m3u8") || lowUrl.contains("/hls-proxy") || lowUrl.contains("/m3u8-proxy") ||
                lowUrl.contains("type=m3u8") || lowUrl.contains("format=m3u8") || lowUrl.contains("parse-flixcloud")) &&
                !cleanNoQuery.endsWith(".mp4") && !cleanNoQuery.endsWith(".ts") && !cleanNoQuery.endsWith(".mkv") && !cleanNoQuery.endsWith(".webm") &&
                !cleanNoQuery.endsWith(".mpd") && !cleanNoQuery.endsWith(".m4s") &&
                !cleanNoQuery.endsWith(".jpg") && !cleanNoQuery.endsWith(".jpeg") && !cleanNoQuery.endsWith(".png") && !cleanNoQuery.endsWith(".webp") &&
                !cleanNoQuery.endsWith(".key") && !cleanNoQuery.endsWith(".bin") && !cleanNoQuery.endsWith(".vtt") && !cleanNoQuery.endsWith(".srt")))

        if (isM3u8 && method != "HEAD") {
            proxyM3u8Playlist(targetUrl, headers, proxyBaseOrigin, castMode, output)
        } else {
            proxyMediaStream(targetUrl, headers, rangeHeader, method, proxyBaseOrigin, convertSrtToVtt, castMode, mimeHint, output)
        }
    }

    private fun proxyM3u8Playlist(
        targetUrl: String,
        headers: Map<String, String>,
        proxyBaseOrigin: String,
        castMode: Boolean,
        output: OutputStream
    ) {
        var resp: Response? = null
        var headersSent = false
        try {
            resp = executeWithRetries(targetUrl, headers, null, "GET")
            val code = resp.code
            if (code !in 200..299) {
                sendHttpError(output, code, "Upstream returned HTTP $code")
                resp.close()
                return
            }

            val contentType = resp.header("Content-Type")?.lowercase(Locale.US).orEmpty()
            val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
            val isBinary = contentType.contains("video") || contentType.contains("mp4") || contentType.contains("octet-stream") || contentLength > 2 * 1024 * 1024L
            if (isBinary) {
                resp.close()
                proxyMediaStream(targetUrl, headers, null, "GET", proxyBaseOrigin, false, castMode, null, output)
                return
            }

            val flixPk = headerIgnoreCase(headers, "X-Flix-Pk").orEmpty().trim()
            val isM3u8Url = targetUrl.contains(".m3u8", ignoreCase = true)
            val peeked = runCatching { resp.peekBody(256).string().removePrefix("\uFEFF").trimStart() }.getOrNull().orEmpty()
            if (!peeked.startsWith("#EXTM3U") && !peeked.contains("#EXT-X-") && (!isM3u8Url || flixPk.isBlank())) {
                resp.close()
                proxyMediaStream(targetUrl, headers, null, "GET", proxyBaseOrigin, false, castMode, null, output)
                return
            }

            val finalUrl = resp.request.url.toString()
            var rawText = resp.body.string()
            resp.close()

            if (!rawText.removePrefix("\uFEFF").trimStart().startsWith("#EXTM3U") && flixPk.isNotBlank()) {
                val decoded = runCatching {
                    val keyBytes = android.util.Base64.decode(flixPk, android.util.Base64.DEFAULT)
                    val encBytes = android.util.Base64.decode(rawText.trim(), android.util.Base64.DEFAULT)
                    if (keyBytes.isNotEmpty() && encBytes.isNotEmpty()) {
                        val out = ByteArray(encBytes.size)
                        for (i in encBytes.indices) {
                            out[i] = (encBytes[i].toInt() xor keyBytes[i % keyBytes.size].toInt()).toByte()
                        }
                        String(out, Charsets.UTF_8)
                    } else null
                }.getOrNull()
                if (!decoded.isNullOrBlank() && (decoded.trimStart().startsWith("#EXTM3U") || decoded.contains("#EXT-X-"))) {
                    rawText = decoded
                }
            }

            val trimmedRaw = rawText.removePrefix("\uFEFF").trim()
            if (!trimmedRaw.startsWith("#EXTM3U") && !trimmedRaw.contains("#EXT-X-") && !trimmedRaw.contains("#EXTINF")) {
                proxyMediaStream(targetUrl, headers, null, "GET", proxyBaseOrigin, false, castMode, null, output)
                return
            }

            val embeddedStreamUrl = try {
                val candidate = if (targetUrl.contains("url=")) targetUrl else finalUrl
                val match = Regex("""[?&]url=([^&]+)""").find(candidate)
                match?.groupValues?.get(1)?.let { URLDecoder.decode(it, "UTF-8") }
            } catch (_: Exception) { null }

            val effectiveBaseUrlStr = embeddedStreamUrl ?: finalUrl
            val baseUrl = try { URL(effectiveBaseUrlStr) } catch (_: Exception) { URL(targetUrl) }
            val cleanHeaders = headers.filterKeys {
                !it.equals("X-Is-Hls", ignoreCase = true) && !it.equals("X-Is-Segment", ignoreCase = true)
            }
            val headersJson = if (cleanHeaders.isNotEmpty()) {
                URLEncoder.encode(JSONObject(cleanHeaders as Map<*, *>).toString(), "UTF-8")
            } else ""

            val rewrittenContent = rewriteM3u8Playlist(
                rawText = rawText,
                baseUrl = baseUrl,
                proxyBaseOrigin = proxyBaseOrigin,
                headersJson = headersJson,
                castMode = castMode
            )
            val contentBytes = rewrittenContent.toByteArray(Charsets.UTF_8)

            val headerSb = java.lang.StringBuilder()
            headerSb.append("HTTP/1.1 200 OK\r\n")
            appendCommonCorsHeaders(headerSb)
            headerSb.append("Content-Type: application/vnd.apple.mpegurl\r\n")
            headerSb.append("Cache-Control: no-cache, no-store\r\n")
            headerSb.append("Content-Length: ${contentBytes.size}\r\n")
            headerSb.append("Connection: close\r\n\r\n")

            headersSent = true
            output.write(headerSb.toString().toByteArray(Charsets.UTF_8))
            output.write(contentBytes)
            output.flush()
        } catch (e: Exception) {
            Log.w(TAG, "M3U8 proxy error: ${e.message}")
            try { resp?.close() } catch (_: Exception) {}
            if (!headersSent) {
                sendHttpError(output, 502, e.message ?: "Upstream playlist error")
            }
        }
    }

    private fun proxyMediaStream(
        targetUrl: String,
        headers: Map<String, String>,
        rangeHeader: String?,
        method: String,
        proxyBaseOrigin: String,
        convertSrtToVtt: Boolean,
        castMode: Boolean,
        mimeHint: String?,
        output: OutputStream
    ) {
        var resp: Response? = null
        var headersSent = false
        try {
            resp = executeWithRetries(targetUrl, headers, rangeHeader, method)
            val code = resp.code

            val upstreamType = resp.header("Content-Type")?.lowercase(Locale.US).orEmpty()
            val cleanTarget = targetUrl.lowercase(Locale.US).substringBefore("?")
            val noMediaExt = !cleanTarget.endsWith(".mp4") && !cleanTarget.endsWith(".mkv") && !cleanTarget.endsWith(".ts") &&
                !cleanTarget.endsWith(".m4s") && !cleanTarget.endsWith(".aac") && !cleanTarget.endsWith(".key") && !cleanTarget.endsWith(".bin")
            val isSegment = headerIgnoreCase(headers, "X-Is-Segment") == "1"
            val mightBeHlsPlaylist = !isSegment && !convertSrtToVtt && method != "HEAD" && noMediaExt && (
                upstreamType.contains("mpegurl") || upstreamType.contains("application/x-mpegurl") ||
                    headers["X-Is-Hls"] == "1" || upstreamType.contains("text/plain") ||
                    upstreamType.contains("application/octet-stream") || upstreamType.isBlank()
                )
            if (mightBeHlsPlaylist) {
                val peekText = if (upstreamType.contains("mpegurl") || upstreamType.contains("application/x-mpegurl")) {
                    "#EXTM3U"
                } else {
                    runCatching { resp.peekBody(96).string().removePrefix("\uFEFF").trimStart() }.getOrNull().orEmpty()
                }
                if (peekText.startsWith("#EXTM3U") || peekText.contains("#EXT-X-")) {
                    resp.close()
                    proxyM3u8Playlist(targetUrl, headers, proxyBaseOrigin, castMode, output)
                    return
                }
            }

            if (convertSrtToVtt && method != "HEAD" && code in 200..299) {
                val contentLen = resp.header("Content-Length")?.toLongOrNull() ?: 0L
                if (contentLen <= 5 * 1024 * 1024L) {
                    val rawSub = resp.body.string()
                    resp.close()
                    val vttBytes = convertSrtToVtt(rawSub).toByteArray(Charsets.UTF_8)
                    val sb = java.lang.StringBuilder()
                    sb.append("HTTP/1.1 200 OK\r\n")
                    appendCommonCorsHeaders(sb)
                    sb.append("Content-Type: text/vtt; charset=utf-8\r\n")
                    sb.append("Content-Length: ${vttBytes.size}\r\n")
                    sb.append("Connection: close\r\n\r\n")
                    headersSent = true
                    output.write(sb.toString().toByteArray(Charsets.UTF_8))
                    output.write(vttBytes)
                    output.flush()
                    return
                }
            }

            val reqStartByte = rangeHeader?.trim()
                ?.takeIf { it.startsWith("bytes=", ignoreCase = true) }
                ?.substringAfter("=")
                ?.substringBefore("-")
                ?.trim()
                ?.toLongOrNull() ?: 0L
            val contentLengthRaw = resp.header("Content-Length")?.toLongOrNull() ?: -1L
            val contentRangeHdr = resp.header("Content-Range").orEmpty()
            val derivedRangeLength = Regex("""bytes\s+(\d+)-(\d+)/""", RegexOption.IGNORE_CASE)
                .find(contentRangeHdr)
                ?.let { mr ->
                    val s = mr.groupValues[1].toLongOrNull()
                    val e = mr.groupValues[2].toLongOrNull()
                    if (s != null && e != null && e >= s) (e - s + 1L) else null
                } ?: -1L
            val contentLength = if (contentLengthRaw > 0L) contentLengthRaw else derivedRangeLength

            if (code == 200 && reqStartByte > 0L) {
                // Upstream ignored our non-zero Range seek and started from byte 0; fail fast with 416 rather than feeding byte 0 for an EOF/mid seek
                resp.close()
                sendRangeNotSatisfiable(output, contentLength.coerceAtLeast(0L))
                return
            }

            val statusMsg = when (code) {
                200 -> "OK"
                206 -> "Partial Content"
                else -> resp.message.ifBlank { "OK" }
            }

            val upstreamAcceptRanges = resp.header("Accept-Ranges").orEmpty().lowercase(Locale.US)
            val upstreamIgnoredRange = !rangeHeader.isNullOrBlank() && code == 200
            val supportsRanges = !upstreamIgnoredRange && (
                code == 206 || upstreamAcceptRanges == "bytes" ||
                    (upstreamAcceptRanges != "none" && contentLength > 0L)
                )

            val headerSb = java.lang.StringBuilder()
            headerSb.append("HTTP/1.1 $code $statusMsg\r\n")
            appendCommonCorsHeaders(headerSb)
            headerSb.append("Accept-Ranges: ${if (supportsRanges) "bytes" else "none"}\r\n")

            val low = targetUrl.lowercase(Locale.US)
            val isHlsMedia = headers["X-Is-Hls"] == "1" || low.contains("is_hls=1") || low.contains("is_segment=1")
            val isKey = low.endsWith(".bin") || low.endsWith(".key") || low.contains("key.bin") || low.contains("k=1")
            val isSubtitle = convertSrtToVtt || low.endsWith(".vtt") || low.endsWith(".srt") || low.contains("/subtitles/") || low.contains("type=vtt")
            val isMp4 = low.contains(".mp4") || low.contains(".m4s") || low.contains(".m4v")
            val isMkv = low.contains(".mkv")
            val isVideoSegment = isHlsMedia ||
                    low.contains("seg-") || low.contains("seg_") || low.contains("chunk") || low.contains("slice-") ||
                    low.contains("f1-v1") || low.contains("v1-a") || low.contains("v0-a") || low.contains("f0-v") || low.contains("f2-v") ||
                    low.contains("/anime/") || low.contains("/video/") || low.contains("/_v7/") || low.contains("/_v6/") ||
                    low.contains("rundowncdn") || low.contains("flixcloud") || low.contains("eclipseharbor") ||
                    low.contains("nexabloom") || low.contains("megaplay") || low.contains("vidstream") ||
                    low.contains(".ts") || low.contains(".m3u8")

            val isImage = !isVideoSegment && !isKey && !isSubtitle && !isMp4 && !isMkv && (
                    low.contains("/covers/") || low.contains("/chapters/") ||
                    low.contains("comick") || low.contains("asurascans") ||
                    low.contains("mangadex") || low.contains("weebcentral") ||
                    low.contains("/pages/") || low.contains("/manga/") ||
                    low.contains("/novel/") || low.contains("/avatars/") ||
                    (upstreamType.startsWith("image/") && !low.contains("rundowncdn") && !low.contains("flixcloud") && !low.contains("eclipseharbor") && !low.contains("nexabloom"))
            )

            val finalContentType = when {
                !mimeHint.isNullOrBlank() -> mimeHint
                isKey -> "application/octet-stream"
                isSubtitle -> "text/vtt; charset=utf-8"
                isMp4 -> "video/mp4"
                isMkv -> "video/x-matroska"
                isImage -> if (upstreamType.startsWith("image/")) upstreamType else if (low.endsWith(".png")) "image/png" else if (low.endsWith(".webp")) "image/webp" else "image/jpeg"
                upstreamType.contains("mp4") -> "video/mp4"
                upstreamType.contains("webm") -> "video/webm"
                upstreamType.contains("matroska") || upstreamType.contains("mkv") -> "video/x-matroska"
                else -> "video/MP2T"
            }
            headerSb.append("Content-Type: $finalContentType\r\n")

            if (contentLength > 0) {
                headerSb.append("Content-Length: $contentLength\r\n")
            }

            if (contentRangeHdr.isNotBlank()) {
                headerSb.append("Content-Range: $contentRangeHdr\r\n")
            }
            resp.header("ETag")?.let { headerSb.append("ETag: $it\r\n") }
            resp.header("Last-Modified")?.let { headerSb.append("Last-Modified: $it\r\n") }
            headerSb.append("Connection: close\r\n\r\n")

            headersSent = true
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
            if (!headersSent) {
                sendHttpError(output, 502, e.message ?: "Upstream stream error")
            }
        }
    }

    private fun headerIgnoreCase(headers: Map<String, String>, name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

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
        val explicitReferer = headerIgnoreCase(headers, "Referer")?.trim()?.takeIf { it.isNotBlank() }
        val explicitOrigin = headerIgnoreCase(headers, "Origin")?.trim()?.takeIf { it.isNotBlank() }
        val explicitUa = headerIgnoreCase(headers, "User-Agent")?.trim()?.takeIf { it.isNotBlank() }
        val explicitCookie = headerIgnoreCase(headers, "Cookie")?.trim()?.takeIf { it.isNotBlank() }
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
            builder.header("User-Agent", explicitUa ?: StreamSniffer.TARGET_UA)
            builder.header("Accept-Language", "en-US,en;q=0.9")
        }
        builder.header("Accept", "*/*")
        builder.header("Accept-Encoding", "identity")

        val effReferer = if (useOverride) {
            overrideReferer
        } else when {
            isNativeMb -> null
            explicitReferer != null -> explicitReferer
            isWebMb -> "https://123moviesfree.club/"
            isAsCdn -> "https://$host/"
            isRundownOrFlix -> "https://flixcloud.cc/"
            isMegaplayCdn -> "https://megaplay.buzz/"
            else -> null
        }
        val effOrigin = if (useOverride) {
            if (isNativeMb) null else overrideOrigin
        } else when {
            explicitOrigin != null -> explicitOrigin
            isMovieBoxCdn -> null
            isAsCdn -> "https://$host"
            isRundownOrFlix -> "https://flixcloud.cc"
            isMegaplayCdn -> "https://megaplay.buzz"
            else -> null
        }

        effReferer?.let { builder.header("Referer", it) }
        effOrigin?.let { builder.header("Origin", it) }
        if (!isMovieBoxCdn && !(useOverride && isWebMb)) {
            val cookieHeader = explicitCookie ?: runCatching {
                android.webkit.CookieManager.getInstance().getCookie(currentUrl)
            }.getOrNull()
            cookieHeader?.takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }
        }
        headers.forEach { (k, v) ->
            val lk = k.lowercase(Locale.US)
            if (lk != "referer" && lk != "origin" && lk != "cookie" && lk != "user-agent" &&
                lk != "range" && lk != "x-is-hls" && lk != "x-is-segment" && lk != "x-cs3-int" && lk != "x-cs3-stream"
            ) {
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
        val cs3IntKey = headerIgnoreCase(headers, "X-Cs3-Int") ?: cs3InterceptorByUrl[targetUrl]
        val cs3Interceptor = cs3IntKey?.let { cs3VideoInterceptors[it] }
        val isCs3Stream = headerIgnoreCase(headers, "X-Cs3-Stream") == "1" || cs3Interceptor != null
        val baseHttp = when {
            cs3Interceptor != null -> permissiveProxyClient.newBuilder().addInterceptor(cs3Interceptor).build()
            isCs3Stream -> permissiveProxyClient
            else -> ZenkaiPlayerEngine.sharedOkHttpClient
        }
        val http = if (targetUrl.contains("parse-flixcloud", ignoreCase = true) ||
            targetUrl.contains("enc-dec.app", ignoreCase = true)
        ) {
            baseHttp.newBuilder().readTimeout(45, java.util.concurrent.TimeUnit.SECONDS).build()
        } else {
            baseHttp
        }
        val primaryResp = try {
            http.newCall(buildUpstreamRequest(targetUrl, headers, rangeHeader, method)).execute()
        } catch (sslOrNet: javax.net.ssl.SSLException) {
            if (http === ZenkaiPlayerEngine.sharedOkHttpClient) {
                permissiveProxyClient.newCall(buildUpstreamRequest(targetUrl, headers, rangeHeader, method)).execute()
            } else throw sslOrNet
        }
        val code = primaryResp.code
        val currentUrl = primaryResp.request.url.toString()
        val refHeader = headerIgnoreCase(headers, "Referer").orEmpty()

        if ((code == 403 || code == 404 || code == 401 || code == 428 || code == 429 || code == 503) &&
            (isCs3Stream || refHeader.isNotBlank() || !headerIgnoreCase(headers, "Origin").isNullOrBlank() ||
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

    private fun appendCommonCorsHeaders(sb: java.lang.StringBuilder) {
        sb.append("Access-Control-Allow-Origin: *\r\n")
        sb.append("Access-Control-Allow-Methods: GET, HEAD, POST, OPTIONS\r\n")
        sb.append("Access-Control-Allow-Headers: *\r\n")
        sb.append("Access-Control-Allow-Private-Network: true\r\n")
        sb.append("Access-Control-Expose-Headers: Content-Length, Content-Range, Content-Type, Accept-Ranges, ETag, Last-Modified\r\n")
    }

    private fun sendCorsOptionsResponse(output: OutputStream) {
        val res = "HTTP/1.1 204 No Content\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Access-Control-Allow-Methods: GET, HEAD, OPTIONS, POST, PUT, DELETE\r\n" +
                "Access-Control-Allow-Headers: *\r\n" +
                "Access-Control-Allow-Credentials: true\r\n" +
                "Access-Control-Allow-Private-Network: true\r\n" +
                "Access-Control-Max-Age: 86400\r\n" +
                "Connection: close\r\n\r\n"
        output.write(res.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun sendJson(output: OutputStream, code: Int, json: String) {
        try {
            val bytes = json.toByteArray(Charsets.UTF_8)
            val statusMsg = if (code == 200) "OK" else "Error"
            val sb = java.lang.StringBuilder()
            sb.append("HTTP/1.1 $code $statusMsg\r\n")
            appendCommonCorsHeaders(sb)
            sb.append("Content-Type: application/json; charset=utf-8\r\n")
            sb.append("Content-Length: ${bytes.size}\r\n")
            sb.append("Connection: close\r\n\r\n")
            output.write(sb.toString().toByteArray(Charsets.UTF_8))
            output.write(bytes)
            output.flush()
        } catch (_: Exception) {}
    }

    private fun sendRangeNotSatisfiable(output: OutputStream, totalLen: Long) {
        val sb = java.lang.StringBuilder()
        sb.append("HTTP/1.1 416 Range Not Satisfiable\r\n")
        appendCommonCorsHeaders(sb)
        sb.append("Content-Range: bytes */$totalLen\r\n")
        sb.append("Content-Length: 0\r\n")
        sb.append("Connection: close\r\n\r\n")
        output.write(sb.toString().toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun sendHttpError(output: OutputStream, code: Int, message: String) {
        try {
            val json = "{\"error\":${JSONObject.quote(message)}}"
            sendJson(output, code, json)
        } catch (_: Exception) {}
    }

    private fun htmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun buildNowPlayingJson(proxyBaseOrigin: String): Any {
        val np = nowPlaying ?: return JSONObject.NULL
        val useOrigin = proxyBaseOrigin.takeUnless {
            it.contains("127.0.0.1") || it.contains("localhost")
        }
        fun lanOriginUrl(rawTarget: String, headers: Map<String, String>, convertSrtToVtt: Boolean, castMode: Boolean): String {
            if (useOrigin != null) {
                val trimmed = rawTarget.trim()
                if (trimmed.startsWith("/") || trimmed.startsWith("file://") || trimmed.startsWith("content://")) {
                    val id = registerLocalMedia(trimmed, null)
                    return "$useOrigin/local?id=$id" + if (convertSrtToVtt) "&vtt=1" else ""
                }
                val unwrapped = if (trimmed.startsWith("http://127.0.0.1:", true) || trimmed.startsWith("http://localhost:", true)) {
                    runCatching {
                        val u = URL(trimmed)
                        if (u.path == "/local") return "$useOrigin/local?${u.query.orEmpty()}" + if (convertSrtToVtt && !u.query.orEmpty().contains("vtt=1")) "&vtt=1" else ""
                        parseQueryString(u.query.orEmpty())["url"]
                    }.getOrNull() ?: trimmed
                } else trimmed
                return encodeProxyUrl(useOrigin, unwrapped, headers, convertSrtToVtt, castMode, null)
            }
            return buildLanProxyUrl(rawTarget, headers, convertSrtToVtt, castMode)
                ?: encodeProxyUrl(proxyBaseOrigin, rawTarget, headers, convertSrtToVtt, castMode, null)
        }
        val lanStream = lanOriginUrl(np.rawStreamUrl, np.headers, false, true)
        val lanSub = np.subtitleUrl?.takeIf { it.isNotBlank() }?.let { sub ->
            val hdrs = subtitleHeadersForProxy(sub, np.headers)
            lanOriginUrl(sub, hdrs, true, false)
        }
        return JSONObject().apply {
            put("title", np.title)
            put("episodeTitle", np.episodeTitle ?: "")
            put("posterUrl", np.posterUrl ?: "")
            put("streamUrl", lanStream)
            put("subtitleUrl", lanSub ?: "")
            put("isHls", np.isHls)
            put("isLocal", np.isLocal)
            put("tmdbId", np.tmdbId ?: JSONObject.NULL)
            put("anilistId", np.anilistId ?: JSONObject.NULL)
            put("audioMode", np.audioMode)
            put("mediaType", np.mediaType ?: JSONObject.NULL)
            put("season", np.season)
            put("episode", np.episode)
            put("serverId", np.serverId ?: "")
            put("updatedAtMs", np.updatedAtMs)
            put("streams", JSONArray().apply {
                if (np.streams.isNotEmpty()) {
                    np.streams.forEach { st ->
                        val pUrl = lanOriginUrl(st.url, st.headers.ifEmpty { np.headers }, false, true)
                        put(JSONObject().apply {
                            put("quality", st.quality)
                            put("proxiedUrl", pUrl)
                            put("format", st.format)
                            put("sizeLabel", st.sizeLabel ?: JSONObject.NULL)
                        })
                    }
                } else {
                    put(JSONObject().apply {
                        put("quality", "Auto")
                        put("proxiedUrl", lanStream)
                        put("format", if (np.isHls) "hls" else "mp4")
                    })
                }
            })
            put("subtitles", JSONArray().apply {
                np.subtitles.forEach { sub ->
                    val hdrs = subtitleHeadersForProxy(sub.url, np.headers)
                    val pSub = lanOriginUrl(sub.url, hdrs, true, false)
                    put(JSONObject().apply {
                        put("id", sub.id)
                        put("label", sub.label)
                        put("lang", sub.language)
                        put("source", sub.source)
                        put("proxiedVttUrl", pSub)
                    })
                }
            })
        }
    }

    private fun serveLanHubHtml(proxyBaseOrigin: String, output: OutputStream) {
        val npJsonObj = buildNowPlayingJson(proxyBaseOrigin)
        val html = LanCinePlayerHub.buildHtml(
            proxyBaseOrigin = proxyBaseOrigin,
            stats = _statsFlow.value,
            nowPlayingJson = if (npJsonObj == JSONObject.NULL) "null" else npJsonObj.toString()
        )
        val bytes = html.toByteArray(Charsets.UTF_8)
        val headerSb = java.lang.StringBuilder()
        headerSb.append("HTTP/1.1 200 OK\r\n")
        appendCommonCorsHeaders(headerSb)
        headerSb.append("Content-Type: text/html; charset=utf-8\r\n")
        headerSb.append("Content-Length: ${bytes.size}\r\n")
        headerSb.append("Connection: close\r\n\r\n")
        output.write(headerSb.toString().toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }
}
