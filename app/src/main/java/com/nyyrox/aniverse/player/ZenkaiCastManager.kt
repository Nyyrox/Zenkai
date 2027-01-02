package com.nyyrox.aniverse.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.HlsSegmentFormat
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.Executors

data class CastRouteInfo(
    val id: String,
    val name: String,
    val description: String,
    val isSelected: Boolean,
    val isConnecting: Boolean
)

data class CastMediaRequest(
    val title: String,
    val episodeTitle: String? = null,
    val posterUrl: String? = null,
    val rawStreamUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val subtitleUrl: String? = null,
    val subtitleLabel: String = "English",
    val isHls: Boolean = false,
    val positionMs: Long = 0L
)

data class CastPlaybackState(
    val isSdkAvailable: Boolean = true,
    val isDiscovering: Boolean = false,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val deviceName: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val mediaTitle: String? = null,
    val mediaSubtitle: String? = null,
    val posterUrl: String? = null,
    val isMuted: Boolean = false,
    val volume: Double = 1.0,
    val errorMessage: String? = null,
    val routes: List<CastRouteInfo> = emptyList()
)

/**
 * Unified Chromecast discovery, LAN-proxied media loading, and remote playback controller.
 * Matches web/src/lib/cast.ts semantics (LAN IP proxy + CORS + SRT->WebVTT + TS/fMP4 HLS fallback).
 */
object ZenkaiCastManager {
    private const val TAG = "ZenkaiCastManager"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val castInitExecutor = Executors.newSingleThreadExecutor()

    private val _state = MutableStateFlow(CastPlaybackState())
    val state: StateFlow<CastPlaybackState> = _state.asStateFlow()

    @Volatile
    private var initialized = false
    private var appContext: Context? = null
    private var castContext: CastContext? = null
    private var mediaRouter: MediaRouter? = null
    private var routeSelector: MediaRouteSelector? = null
    private var activeSession: CastSession? = null
    private var pendingRequest: CastMediaRequest? = null
    private var lastAttemptedRequest: CastMediaRequest? = null
    private var usedFmp4Fallback = false
    private var tickerJob: Job? = null

    private val routeCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshRoutes()
        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshRoutes()
    }

    private val remoteClientCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            syncRemoteMediaStatus()
        }

        override fun onMetadataUpdated() {
            syncRemoteMediaStatus()
        }

        override fun onQueueStatusUpdated() {}
        override fun onPreloadStatusUpdated() {}
        override fun onSendingRemoteMediaRequest() {
            _state.value = _state.value.copy(isBuffering = true, errorMessage = null)
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            _state.value = _state.value.copy(
                isConnecting = true,
                deviceName = session.castDevice?.friendlyName,
                errorMessage = null
            )
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            attachSession(session)
            val pending = pendingRequest
            pendingRequest = null
            if (pending != null) {
                loadMediaOnSession(session, pending, forceFmp4 = false)
            }
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            _state.value = _state.value.copy(
                isConnecting = false,
                isConnected = false,
                errorMessage = "Cast connection failed (code $error). Check that phone and TV are on the same Wi-Fi."
            )
        }

        override fun onSessionEnding(session: CastSession) {}

        override fun onSessionEnded(session: CastSession, error: Int) {
            detachSession(session)
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) {
            _state.value = _state.value.copy(isConnecting = true)
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            attachSession(session)
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            detachSession(session)
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            _state.value = _state.value.copy(isConnecting = true)
        }
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        StreamProxyServer.attachContext(ctx)
        if (initialized) {
            refreshRoutes()
            return
        }
        initialized = true
        scope.launch {
            try {
                routeSelector = MediaRouteSelector.Builder()
                    .addControlCategory(CastMediaControlIntent.categoryForCast(ZenkaiCastOptionsProvider.DEFAULT_MEDIA_RECEIVER_APP_ID))
                    .build()
                mediaRouter = MediaRouter.getInstance(ctx)
                startDiscovery()
            } catch (e: Throwable) {
                Log.w(TAG, "MediaRouter init failed: ${e.message}")
            }

            try {
                CastContext.getSharedInstance(ctx, castInitExecutor)
                    .addOnSuccessListener { cc ->
                        scope.launch {
                            castContext = cc
                            try {
                                cc.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)
                                cc.sessionManager.currentCastSession?.let { attachSession(it) }
                                _state.value = _state.value.copy(isSdkAvailable = true)
                            } catch (e: Throwable) {
                                Log.w(TAG, "Cast SessionManager attach error: ${e.message}")
                            }
                            refreshRoutes()
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Cast SDK unavailable on this device: ${e.message}")
                        _state.value = _state.value.copy(isSdkAvailable = false)
                    }
            } catch (e: Throwable) {
                Log.w(TAG, "CastContext init error: ${e.message}")
                _state.value = _state.value.copy(isSdkAvailable = false)
            }
        }
    }

    fun startDiscovery(context: Context? = null) {
        context?.let { init(it) }
        val mr = mediaRouter ?: return
        val sel = routeSelector ?: return
        try {
            mr.removeCallback(routeCallback)
            mr.addCallback(
                sel,
                routeCallback,
                MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
            )
            _state.value = _state.value.copy(isDiscovering = true)
            refreshRoutes()
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to start route discovery: ${e.message}")
        }
    }

    fun stopActiveDiscovery() {
        val mr = mediaRouter ?: return
        val sel = routeSelector ?: return
        try {
            mr.removeCallback(routeCallback)
            mr.addCallback(sel, routeCallback, 0)
            _state.value = _state.value.copy(isDiscovering = false)
        } catch (_: Throwable) {}
    }

    fun refreshRoutes() {
        val mr = mediaRouter ?: return
        val sel = routeSelector ?: return
        try {
            val found = mr.routes
                .filter { !it.isDefault && it.isEnabled && it.matchesSelector(sel) }
                .map { r ->
                    CastRouteInfo(
                        id = r.id,
                        name = r.name,
                        description = r.description?.takeIf { it.isNotBlank() } ?: "Chromecast / Google TV",
                        isSelected = r.isSelected,
                        isConnecting = r.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING
                    )
                }
            _state.value = _state.value.copy(routes = found)
        } catch (_: Throwable) {}
    }

    fun connectAndCast(
        context: Context,
        routeId: String,
        media: CastMediaRequest?
    ) {
        init(context)
        StreamProxyServer.setWifiProxyEnabled(true, context)
        WifiProxyService.start(context)
        if (media != null) {
            pendingRequest = media
        }
        val route = mediaRouter?.routes?.firstOrNull { it.id == routeId }
        if (route == null) {
            _state.value = _state.value.copy(errorMessage = "Device no longer visible on Wi-Fi.")
            refreshRoutes()
            return
        }
        if (activeSession?.isConnected == true && route.isSelected && media != null) {
            pendingRequest = null
            loadMediaOnSession(activeSession!!, media, forceFmp4 = false)
            return
        }
        _state.value = _state.value.copy(
            isConnecting = true,
            deviceName = route.name,
            errorMessage = null
        )
        mediaRouter?.selectRoute(route)
    }

    fun castCurrentMedia(context: Context, media: CastMediaRequest) {
        init(context)
        StreamProxyServer.setWifiProxyEnabled(true, context)
        WifiProxyService.start(context)
        val sess = activeSession ?: castContext?.sessionManager?.currentCastSession
        if (sess != null && sess.isConnected) {
            loadMediaOnSession(sess, media, forceFmp4 = false)
        } else {
            pendingRequest = media
        }
    }

    private fun attachSession(session: CastSession) {
        activeSession = session
        session.remoteMediaClient?.unregisterCallback(remoteClientCallback)
        session.remoteMediaClient?.registerCallback(remoteClientCallback)
        appContext?.let { WifiProxyService.start(it) }
        _state.value = _state.value.copy(
            isConnected = true,
            isConnecting = false,
            deviceName = session.castDevice?.friendlyName ?: "Chromecast",
            isMuted = session.isMute,
            volume = session.volume,
            errorMessage = null
        )
        syncRemoteMediaStatus()
        startTicker()
        refreshRoutes()
    }

    private fun detachSession(session: CastSession) {
        try {
            session.remoteMediaClient?.unregisterCallback(remoteClientCallback)
        } catch (_: Throwable) {}
        if (activeSession === session) {
            activeSession = null
        }
        tickerJob?.cancel()
        tickerJob = null
        pendingRequest = null
        _state.value = _state.value.copy(
            isConnected = false,
            isConnecting = false,
            deviceName = null,
            isPlaying = false,
            isBuffering = false,
            mediaTitle = null,
            mediaSubtitle = null,
            posterUrl = null,
            positionMs = 0L,
            durationMs = 0L
        )
        refreshRoutes()
    }

    private fun loadMediaOnSession(
        session: CastSession,
        req: CastMediaRequest,
        forceFmp4: Boolean
    ) {
        val ctx = appContext ?: return
        val client = session.remoteMediaClient
        if (client == null) {
            _state.value = _state.value.copy(errorMessage = "Remote media client unavailable.")
            return
        }
        StreamProxyServer.setWifiProxyEnabled(true, ctx)
        StreamProxyServer.start()

        lastAttemptedRequest = req
        usedFmp4Fallback = forceFmp4

        val lowUrl = req.rawStreamUrl.lowercase(Locale.US)
        val isLocal = req.rawStreamUrl.startsWith("/") || req.rawStreamUrl.startsWith("file://") || req.rawStreamUrl.startsWith("content://")
        val looksHls = !isLocal && (req.isHls || lowUrl.contains(".m3u8") || lowUrl.contains("/hls") || lowUrl.contains("parse-flixcloud"))

        val mimeHint = when {
            looksHls -> "application/x-mpegURL"
            lowUrl.contains(".mkv") -> "video/x-matroska"
            lowUrl.contains(".webm") -> "video/webm"
            else -> "video/mp4"
        }

        val lanStreamUrl = StreamProxyServer.buildLanProxyUrl(
            targetUrl = req.rawStreamUrl,
            headers = req.headers,
            castMode = true,
            mimeHint = if (looksHls) null else mimeHint
        )
        if (lanStreamUrl.isNullOrBlank()) {
            _state.value = _state.value.copy(
                errorMessage = "Connect phone and Chromecast to the same Wi-Fi network first.",
                isBuffering = false
            )
            return
        }

        val lanSubUrl = req.subtitleUrl?.takeIf { it.isNotBlank() }?.let { sub ->
            StreamProxyServer.buildLanProxyUrl(
                targetUrl = sub,
                headers = req.headers,
                convertSrtToVtt = true
            )
        }

        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE, req.title)
            if (!req.episodeTitle.isNullOrBlank()) {
                putString(MediaMetadata.KEY_SUBTITLE, req.episodeTitle)
            }
            req.posterUrl?.takeIf { it.startsWith("http") }?.let { img ->
                addImage(WebImage(Uri.parse(img)))
            }
        }

        val builder = MediaInfo.Builder(lanStreamUrl)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(mimeHint)
            .setMetadata(metadata)

        if (looksHls) {
            builder.setHlsSegmentFormat(
                if (forceFmp4) HlsSegmentFormat.FMP4 else HlsSegmentFormat.TS
            )
        }

        val activeTracks = if (!lanSubUrl.isNullOrBlank()) {
            val subTrack = MediaTrack.Builder(1L, MediaTrack.TYPE_TEXT)
                .setName(req.subtitleLabel.ifBlank { "Subtitles" })
                .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                .setContentId(lanSubUrl)
                .setContentType("text/vtt")
                .setLanguage("en")
                .build()
            builder.setMediaTracks(listOf(subTrack))
            longArrayOf(1L)
        } else {
            longArrayOf()
        }

        val loadRequest = MediaLoadRequestData.Builder()
            .setMediaInfo(builder.build())
            .setAutoplay(true)
            .setCurrentTime(req.positionMs.coerceAtLeast(0L))
            .apply {
                if (activeTracks.isNotEmpty()) setActiveTrackIds(activeTracks)
            }
            .build()

        _state.value = _state.value.copy(
            isBuffering = true,
            mediaTitle = req.title,
            mediaSubtitle = req.episodeTitle,
            posterUrl = req.posterUrl,
            errorMessage = null
        )

        client.load(loadRequest).setResultCallback { result ->
            if (!result.status.isSuccess) {
                val msg = result.status.statusMessage ?: "Receiver failed to load stream (${result.status.statusCode})"
                if (looksHls && !usedFmp4Fallback) {
                    Log.w(TAG, "Cast TS HLS load failed ($msg), retrying with fMP4 segment format...")
                    loadMediaOnSession(session, req, forceFmp4 = true)
                } else {
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        errorMessage = msg
                    )
                }
            } else {
                syncRemoteMediaStatus()
            }
        }
    }

    private fun syncRemoteMediaStatus() {
        val sess = activeSession ?: return
        val client = sess.remoteMediaClient ?: return
        val status = client.mediaStatus
        val info = client.mediaInfo
        val playerState = status?.playerState ?: MediaStatus.PLAYER_STATE_IDLE
        val isPlaying = playerState == MediaStatus.PLAYER_STATE_PLAYING
        val isBuffering = playerState == MediaStatus.PLAYER_STATE_BUFFERING || playerState == MediaStatus.PLAYER_STATE_LOADING
        val dur = info?.streamDuration?.takeIf { it > 0L } ?: _state.value.durationMs
        val pos = client.approximateStreamPosition.takeIf { it >= 0L } ?: _state.value.positionMs
        val meta = info?.metadata

        _state.value = _state.value.copy(
            isConnected = sess.isConnected,
            isConnecting = false,
            deviceName = sess.castDevice?.friendlyName ?: _state.value.deviceName,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            positionMs = pos,
            durationMs = dur,
            mediaTitle = meta?.getString(MediaMetadata.KEY_TITLE) ?: _state.value.mediaTitle,
            mediaSubtitle = meta?.getString(MediaMetadata.KEY_SUBTITLE) ?: _state.value.mediaSubtitle,
            isMuted = runCatching { sess.isMute }.getOrDefault(_state.value.isMuted),
            volume = runCatching { sess.volume }.getOrDefault(_state.value.volume)
        )
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (activeSession?.isConnected == true) {
                delay(1000L)
                val client = activeSession?.remoteMediaClient ?: continue
                val pos = client.approximateStreamPosition
                val dur = client.streamDuration
                if (pos >= 0L || dur > 0L) {
                    _state.value = _state.value.copy(
                        positionMs = if (pos >= 0L) pos else _state.value.positionMs,
                        durationMs = if (dur > 0L) dur else _state.value.durationMs
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val client = activeSession?.remoteMediaClient ?: return
        if (_state.value.isPlaying) {
            client.pause()
        } else {
            client.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val client = activeSession?.remoteMediaClient ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        _state.value = _state.value.copy(positionMs = clamped)
        client.seek(clamped)
    }

    fun seekBy(deltaMs: Long) {
        val dur = _state.value.durationMs
        val target = (_state.value.positionMs + deltaMs).let {
            if (dur > 0L) it.coerceIn(0L, dur) else it.coerceAtLeast(0L)
        }
        seekTo(target)
    }

    fun toggleMute() {
        val sess = activeSession ?: return
        try {
            val next = !sess.isMute
            sess.isMute = next
            _state.value = _state.value.copy(isMuted = next)
        } catch (_: Throwable) {}
    }

    fun setVolume(volume: Double) {
        val sess = activeSession ?: return
        try {
            val clamped = volume.coerceIn(0.0, 1.0)
            sess.volume = clamped
            _state.value = _state.value.copy(volume = clamped)
        } catch (_: Throwable) {}
    }

    fun disconnect(stopMedia: Boolean = true) {
        try {
            if (stopMedia) {
                activeSession?.remoteMediaClient?.stop()
            }
            castContext?.sessionManager?.endCurrentSession(true)
            mediaRouter?.unselect(MediaRouter.UNSELECT_REASON_DISCONNECTED)
        } catch (_: Throwable) {}
        activeSession?.let { detachSession(it) }
    }
}
