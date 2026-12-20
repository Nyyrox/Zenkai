package com.nyyrox.aniverse.ui2.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class VideoServer(
    val id: String,
    val name: String,
    val tag: String,
    val url: String,
    val isDirectStream: Boolean = false,
)

data class PlayerAudioTrack(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val detail: String,
    val isSelected: Boolean,
    val group: Tracks.Group,
)

data class VideoPlayerRequest(
    val id: String,
    val media: Media,
    val title: String,
    val season: Int = 1,
    val episode: Int = 1,
    val episodeTitle: String? = null,
    val directStreamUrl: String? = null,
)

private fun buildPreinstalledServers(req: VideoPlayerRequest): List<VideoServer> = buildList {
    if (!req.directStreamUrl.isNullOrBlank()) {
        add(
            VideoServer(
                id = "direct",
                name = "Direct Stream",
                tag = detectStreamBadge(req.directStreamUrl),
                url = req.directStreamUrl,
                isDirectStream = true,
            ),
        )
    }
    when (req.media) {
        Media.ANIME -> {
            add(
                VideoServer(
                    id = "vidlink_sub",
                    name = "Server 1 · VidLink",
                    tag = "Sub",
                    url = "https://vidlink.pro/anime/${req.id}/${req.episode}/sub",
                ),
            )
            add(
                VideoServer(
                    id = "vidlink_dub",
                    name = "Server 2 · VidLink",
                    tag = "Dub",
                    url = "https://vidlink.pro/anime/${req.id}/${req.episode}/dub",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_anime",
                    name = "Server 3 · VidSrc",
                    tag = "Auto",
                    url = "https://vidsrc.icu/embed/anime/${req.id}/${req.episode}/0",
                ),
            )
            add(
                VideoServer(
                    id = "multiembed_anime",
                    name = "Server 4 · MultiEmbed",
                    tag = "Backup",
                    url = "https://multiembed.mov/directstream.php?video_id=${req.id}&anilist=1&s=${req.season}&e=${req.episode}",
                ),
            )
        }
        Media.MOVIES -> {
            add(
                VideoServer(
                    id = "vidlink_movie",
                    name = "Server 1 · VidLink",
                    tag = "HD",
                    url = "https://vidlink.pro/movie/${req.id}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_movie",
                    name = "Server 2 · VidSrc",
                    tag = "Auto",
                    url = "https://vidsrc.xyz/embed/movie?tmdb=${req.id}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_icu_movie",
                    name = "Server 3 · VidSrc ICU",
                    tag = "Fast",
                    url = "https://vidsrc.icu/embed/movie/${req.id}",
                ),
            )
            add(
                VideoServer(
                    id = "multiembed_movie",
                    name = "Server 4 · MultiEmbed",
                    tag = "Backup",
                    url = "https://multiembed.mov/?video_id=${req.id}&tmdb=1",
                ),
            )
        }
        else -> {
            add(
                VideoServer(
                    id = "vidlink_tv",
                    name = "Server 1 · VidLink",
                    tag = "HD",
                    url = "https://vidlink.pro/tv/${req.id}/${req.season}/${req.episode}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_tv",
                    name = "Server 2 · VidSrc",
                    tag = "Auto",
                    url = "https://vidsrc.xyz/embed/tv?tmdb=${req.id}&season=${req.season}&episode=${req.episode}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_icu_tv",
                    name = "Server 3 · VidSrc ICU",
                    tag = "Fast",
                    url = "https://vidsrc.icu/embed/tv/${req.id}/${req.season}/${req.episode}",
                ),
            )
            add(
                VideoServer(
                    id = "multiembed_tv",
                    name = "Server 4 · MultiEmbed",
                    tag = "Backup",
                    url = "https://multiembed.mov/?video_id=${req.id}&tmdb=1&s=${req.season}&e=${req.episode}",
                ),
            )
        }
    }
}

private fun detectMimeType(url: String): String? {
    val clean = url.substringBefore('?').substringBefore('#').lowercase()
    return when {
        clean.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
        clean.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
        clean.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
        clean.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
        clean.endsWith(".mp4") || clean.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
        clean.endsWith(".ts") -> MimeTypes.VIDEO_MP2T
        clean.endsWith(".avi") -> MimeTypes.VIDEO_AVI
        else -> null
    }
}

private fun detectStreamBadge(url: String): String {
    val clean = url.substringBefore('?').lowercase()
    return when {
        clean.endsWith(".m3u8") -> "HLS"
        clean.endsWith(".mpd") -> "DASH"
        clean.endsWith(".mkv") -> "MKV"
        clean.endsWith(".webm") -> "WebM"
        clean.endsWith(".mp4") -> "MP4"
        else -> "Stream"
    }
}

/**
 * Pure monochrome video player with:
 * - Media3 ExoPlayer supporting MP4, HLS (.m3u8), DASH (.mpd), MKV, WebM, TS
 * - Surface Native HDR toggle (SurfaceView HDR vs TextureView)
 * - Audio track switching (language-mapped)
 * - Pre-installed Source/Server switching for Anime, Movies, and Series
 * - Language-mapped external subtitles via SubtitleRepository
 */
@OptIn(UnstableApi::class)
@Composable
fun ZenkaiVideoPlayerScreen(
    request: VideoPlayerRequest,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalZenkaiHaptics.current
    val activity = remember(context) { context.findActivity() }

    val servers = remember(request) { buildPreinstalledServers(request) }
    var selectedServer by remember(request) { mutableStateOf(servers.first()) }
    var subtitles by remember(request) { mutableStateOf<List<SubtitleTrack>>(emptyList()) }
    var subtitlesLoading by remember(request) { mutableStateOf(true) }
    var selectedSubtitle by remember(request) { mutableStateOf<SubtitleTrack?>(null) }
    var audioTracks by remember { mutableStateOf<List<PlayerAudioTrack>>(emptyList()) }

    var hdrSurfaceEnabled by remember { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var showServerSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var isZoomed by remember { mutableStateOf(false) }
    var speedIndex by remember { mutableIntStateOf(0) }
    val speeds = remember { listOf(1.0f, 1.25f, 1.5f, 2.0f) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var cueText by remember { mutableStateOf("") }
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    BackHandler {
        when {
            showServerSheet -> showServerSheet = false
            showSubtitleSheet -> showSubtitleSheet = false
            showAudioSheet -> showAudioSheet = false
            else -> onBack()
        }
    }

    // Keep screen on & hide status bar; restore cleanly on exit
    DisposableEffect(activity, view) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window?.colorMode = ActivityInfo.COLOR_MODE_DEFAULT
            }
            controller?.show(WindowInsetsCompat.Type.statusBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Apply Surface Native HDR window color mode
    LaunchedEffect(hdrSurfaceEnabled, activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity?.window?.colorMode = if (hdrSurfaceEnabled) {
                ActivityInfo.COLOR_MODE_HDR
            } else {
                ActivityInfo.COLOR_MODE_DEFAULT
            }
        }
    }

    LaunchedEffect(isLandscape) {
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Fetch language-mapped subtitles
    LaunchedEffect(request) {
        subtitlesLoading = true
        val fetched = runCatching {
            val numericId = request.id.toIntOrNull() ?: 0
            when (request.media) {
                Media.ANIME -> SubtitleRepository.fetchSubtitlesForAnime(
                    anilistId = numericId,
                    title = request.title,
                    isMovie = false,
                    season = request.season,
                    episode = request.episode,
                )
                Media.MOVIES -> SubtitleRepository.fetchSubtitlesForTmdb(
                    tmdbId = numericId,
                    isMovie = true,
                )
                else -> SubtitleRepository.fetchSubtitlesForTmdb(
                    tmdbId = numericId,
                    isMovie = false,
                    season = request.season,
                    episode = request.episode,
                )
            }
        }.getOrDefault(emptyList())
        subtitles = fetched
        selectedSubtitle = fetched.firstOrNull { it.isDefault }
        subtitlesLoading = false
    }

    // OkHttp-backed ExoPlayer configured for MP4, HLS, DASH, MKV, WebM, TS
    val exoPlayer = remember(context) {
        val okClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(okClient)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) Zenkai/2.0")
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory))
            .build()
            .apply { playWhenReady = true }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    errorMessage = null
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                audioTracks = extractAudioTracks(tracks)
            }

            override fun onCues(cueGroup: CueGroup) {
                cueText = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = error.localizedMessage ?: "Stream playback error"
            }
        }
        exoPlayer.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Load direct stream (with MIME hint & selected subtitle track)
    LaunchedEffect(selectedServer, selectedSubtitle) {
        if (selectedServer.isDirectStream) {
            errorMessage = null
            isBuffering = true
            val resumeAt = exoPlayer.currentPosition.coerceAtLeast(0L)
            val builder = MediaItem.Builder().setUri(selectedServer.url)
            detectMimeType(selectedServer.url)?.let(builder::setMimeType)
            selectedSubtitle?.let { sub ->
                val mime = if (sub.url.contains(".vtt", ignoreCase = true)) {
                    MimeTypes.TEXT_VTT
                } else {
                    MimeTypes.APPLICATION_SUBRIP
                }
                val config = MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                    .setMimeType(mime)
                    .setLanguage(sub.langCode)
                    .setLabel(sub.language)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                builder.setSubtitleConfigurations(listOf(config))
            }
            exoPlayer.setMediaItem(builder.build(), resumeAt)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.pause()
            isBuffering = false
            errorMessage = null
        }
    }

    LaunchedEffect(speedIndex) {
        exoPlayer.setPlaybackSpeed(speeds[speedIndex])
    }

    LaunchedEffect(selectedServer, isPlaying) {
        while (selectedServer.isDirectStream) {
            if (!isSeeking) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(350L)
        }
    }

    LaunchedEffect(showControls, isPlaying, showServerSheet, showSubtitleSheet, showAudioSheet) {
        if (showControls && selectedServer.isDirectStream && isPlaying &&
            !showServerSheet && !showSubtitleSheet && !showAudioSheet
        ) {
            delay(3500L)
            showControls = false
        }
    }

    val subtitleLabel = remember(request, selectedServer) {
        when (request.media) {
            Media.MOVIES -> "Movie · ${selectedServer.tag}"
            else -> {
                val epLabel = request.episodeTitle?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                "S${request.season} · E${request.episode}$epLabel"
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (selectedServer.isDirectStream) {
            // Switch between SurfaceView HDR and TextureView cleanly when Surface HDR toggles
            key(hdrSurfaceEnabled) {
                val layoutRes = if (hdrSurfaceEnabled) {
                    R.layout.zenkai_player_surface
                } else {
                    R.layout.zenkai_player_texture
                }
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
                            subtitleView?.visibility = View.GONE
                            player = exoPlayer
                            resizeMode = if (isZoomed) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { pv ->
                        pv.resizeMode = if (isZoomed) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { showControls = !showControls },
                )
            }

            if (cueText.isNotBlank() && selectedSubtitle != null) {
                Text(
                    text = cueText,
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = if (showControls) 104.dp else 32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        } else {
            EmbedServerWebView(
                url = selectedServer.url,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top controls bar
        AnimatedVisibility(
            visible = showControls || !selectedServer.isDirectStream,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.80f),
                            1f to Color.Transparent,
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable {
                            haptics?.play(HapticCue.TAP)
                            onBack()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.title,
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = (-0.03).em,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitleLabel,
                        color = ZenkaiTokens.TextSubtitle,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                PlayerActionPill(
                    icon = Icons.Rounded.Dns,
                    label = "Source",
                    onClick = {
                        haptics?.play(HapticCue.TAP)
                        showServerSheet = true
                    },
                )
                if (selectedServer.isDirectStream && audioTracks.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    PlayerActionPill(
                        icon = Icons.Rounded.Audiotrack,
                        label = "Audio",
                        onClick = {
                            haptics?.play(HapticCue.TAP)
                            showAudioSheet = true
                        },
                    )
                }
                Spacer(Modifier.width(6.dp))
                PlayerActionPill(
                    icon = Icons.Rounded.ClosedCaption,
                    label = selectedSubtitle?.langCode?.uppercase() ?: "CC",
                    onClick = {
                        haptics?.play(HapticCue.TAP)
                        showSubtitleSheet = true
                    },
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable {
                            haptics?.play(HapticCue.TAP)
                            isLandscape = !isLandscape
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ScreenRotation,
                        contentDescription = "Rotate",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Center ExoPlayer transport controls
        if (selectedServer.isDirectStream) {
            AnimatedVisibility(
                visible = showControls && errorMessage == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = "Back 10s",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                val target = (exoPlayer.currentPosition + 10_000L)
                                    .coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                                exoPlayer.seekTo(target)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = "Forward 10s",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            // Bottom seek & options bar (includes Surface Native HDR toggle)
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.85f),
                            ),
                        )
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    val displayedFraction = if (isSeeking) {
                        seekFraction
                    } else if (durationMs > 0L) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    Slider(
                        value = displayedFraction,
                        onValueChange = {
                            isSeeking = true
                            seekFraction = it
                        },
                        onValueChangeFinished = {
                            if (durationMs > 0L) {
                                exoPlayer.seekTo((seekFraction * durationMs).toLong())
                            }
                            isSeeking = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${formatDuration(positionMs)} / ${formatDuration(durationMs)}",
                            color = ZenkaiTokens.TextPrimaryCard,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerActionPill(
                                icon = Icons.Rounded.HdrOn,
                                label = if (hdrSurfaceEnabled) "HDR ON" else "HDR OFF",
                                active = hdrSurfaceEnabled,
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    hdrSurfaceEnabled = !hdrSurfaceEnabled
                                },
                            )
                            PlayerActionPill(
                                label = "${speeds[speedIndex]}x",
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    speedIndex = (speedIndex + 1) % speeds.size
                                },
                            )
                            PlayerActionPill(
                                icon = Icons.Rounded.AspectRatio,
                                label = if (isZoomed) "Fill" else "Fit",
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    isZoomed = !isZoomed
                                },
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF141414))
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = errorMessage ?: "Playback failed",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    PlayerActionPill(
                        icon = Icons.Rounded.Dns,
                        label = "Switch Source",
                        onClick = { showServerSheet = true },
                    )
                }
            }
        }

        // Source / Server Picker overlay
        if (showServerSheet) {
            MonochromePickerOverlay(
                title = "Sources & Servers",
                onDismiss = { showServerSheet = false },
            ) {
                items(servers, key = { it.id }) { srv ->
                    val active = srv.id == selectedServer.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                selectedServer = srv
                                showServerSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = srv.name,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = srv.tag,
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontSize = 12.sp,
                            )
                        }
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Audio Track Switching overlay
        if (showAudioSheet) {
            MonochromePickerOverlay(
                title = "Audio Tracks (${audioTracks.size})",
                onDismiss = { showAudioSheet = false },
            ) {
                items(audioTracks, key = { it.id }) { tr ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (tr.isSelected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                val override = TrackSelectionOverride(tr.group.mediaTrackGroup, listOf(tr.trackIndex))
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setOverrideForType(override)
                                    .build()
                                showAudioSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.label,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            if (tr.detail.isNotBlank()) {
                                Text(
                                    text = tr.detail,
                                    color = ZenkaiTokens.TextSubtitle,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        if (tr.isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Language-mapped Subtitles Picker overlay
        if (showSubtitleSheet) {
            MonochromePickerOverlay(
                title = "Subtitles (${subtitles.size})",
                onDismiss = { showSubtitleSheet = false },
            ) {
                item(key = "sub_off") {
                    val active = selectedSubtitle == null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                selectedSubtitle = null
                                showSubtitleSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Off",
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (subtitlesLoading) {
                    item(key = "sub_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else if (subtitles.isEmpty()) {
                    item(key = "sub_empty") {
                        Text(
                            text = "No external subtitles found for this title.",
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                        )
                    }
                } else {
                    items(subtitles, key = { it.id }) { track ->
                        val active = selectedSubtitle?.id == track.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    selectedSubtitle = track
                                    showSubtitleSheet = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.language,
                                    color = Color.White,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                                Text(
                                    text = "${track.langCode.uppercase()} · ${track.source}",
                                    color = ZenkaiTokens.TextSubtitle,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 11.sp,
                                )
                            }
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun extractAudioTracks(tracks: Tracks): List<PlayerAudioTrack> {
    val result = mutableListOf<PlayerAudioTrack>()
    tracks.groups.forEachIndexed { groupIdx, group ->
        if (group.type == C.TRACK_TYPE_AUDIO) {
            for (t in 0 until group.length) {
                val fmt = group.getTrackFormat(t)
                val rawLang = fmt.language?.takeIf { it.isNotBlank() && it != "und" }
                val langName = rawLang?.let(SubtitleRepository::normalizeLanguage) ?: "Track ${result.size + 1}"
                val channels = when (fmt.channelCount) {
                    1 -> "Mono"
                    2 -> "Stereo"
                    6 -> "5.1"
                    8 -> "7.1"
                    else -> if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                }
                val codec = fmt.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty()
                val label = fmt.label?.takeIf { it.isNotBlank() } ?: langName
                result.add(
                    PlayerAudioTrack(
                        id = "audio_${groupIdx}_$t",
                        groupIndex = groupIdx,
                        trackIndex = t,
                        label = label,
                        detail = listOf(langName, channels, codec).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                        isSelected = group.isTrackSelected(t),
                        group = group,
                    ),
                )
            }
        }
    }
    return result
}

@Composable
private fun PlayerActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val fg = if (active) Color.Black else Color.White
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = label,
            color = fg,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun MonochromePickerOverlay(
    title: String,
    onDismiss: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141414))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    letterSpacing = (-0.03).em,
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = content,
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbedServerWebView(
    url: String,
    modifier: Modifier = Modifier,
) {
    var loading by remember(url) { mutableStateOf(true) }
    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false
                        }
                    }
                    loadUrl(url)
                }
            },
            update = { webView ->
                if (webView.url != url) {
                    loading = true
                    webView.loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(26.dp),
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) {
        String.format("%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format("%02d:%02d", mins, secs)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
