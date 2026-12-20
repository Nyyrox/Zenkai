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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.AniListRepository
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.data.extractor.ReAnimeResolver
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.detail.DetailSeason
import com.nyyrox.aniverse.ui2.detail.DetailUnit
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class VideoServer(
    val id: String,
    val name: String,
    val tag: String,
    val url: String,
    val isDirectStream: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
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
    val metaLine: String = "",
    val synopsis: String = "",
    val season: Int = 1,
    val episode: Int = 1,
    val episodeTitle: String? = null,
    val directStreamUrl: String? = null,
    val seasons: List<DetailSeason> = emptyList(),
    val units: List<DetailUnit> = emptyList(),
    val related: List<SearchItem> = emptyList(),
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
                    name = "VidLink Anime (Sub)",
                    tag = "Sub · HD",
                    url = "https://vidlink.pro/anime/${req.id}/${req.episode}/sub",
                ),
            )
            add(
                VideoServer(
                    id = "vidlink_dub",
                    name = "VidLink Anime (Dub)",
                    tag = "Dub · HD",
                    url = "https://vidlink.pro/anime/${req.id}/${req.episode}/dub",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_anime",
                    name = "VidSrc Anime",
                    tag = "Auto",
                    url = "https://vidsrc.icu/embed/anime/${req.id}/${req.episode}/0",
                ),
            )
            add(
                VideoServer(
                    id = "animesalt_acdn",
                    name = "ACDN · AnimeSalt",
                    tag = "Multi-Audio",
                    url = "https://animesalt.cx",
                ),
            )
            add(
                VideoServer(
                    id = "flixcloud_reanime",
                    name = "FlixCloud · ReAnime",
                    tag = "HD",
                    url = "https://reanime.to",
                ),
            )
            add(
                VideoServer(
                    id = "multiembed_anime",
                    name = "MultiEmbed",
                    tag = "Backup",
                    url = "https://multiembed.mov/directstream.php?video_id=${req.id}&anilist=1&s=${req.season}&e=${req.episode}",
                ),
            )
        }
        Media.MOVIES -> {
            add(
                VideoServer(
                    id = "vidlink_movie",
                    name = "VidLink",
                    tag = "HD",
                    url = "https://vidlink.pro/movie/${req.id}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_movie",
                    name = "VidSrc",
                    tag = "Auto",
                    url = "https://vidsrc.xyz/embed/movie?tmdb=${req.id}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_icu_movie",
                    name = "VidSrc ICU",
                    tag = "Fast",
                    url = "https://vidsrc.icu/embed/movie/${req.id}",
                ),
            )
            add(
                VideoServer(
                    id = "multiembed_movie",
                    name = "MultiEmbed",
                    tag = "Backup",
                    url = "https://multiembed.mov/?video_id=${req.id}&tmdb=1",
                ),
            )
        }
        else -> {
            add(
                VideoServer(
                    id = "vidlink_tv",
                    name = "VidLink",
                    tag = "HD",
                    url = "https://vidlink.pro/tv/${req.id}/${req.season}/${req.episode}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_tv",
                    name = "VidSrc",
                    tag = "Auto",
                    url = "https://vidsrc.xyz/embed/tv?tmdb=${req.id}&season=${req.season}&episode=${req.episode}",
                ),
            )
            add(
                VideoServer(
                    id = "vidsrc_icu_tv",
                    name = "VidSrc ICU",
                    tag = "Fast",
                    url = "https://vidsrc.icu/embed/tv/${req.id}/${req.season}/${req.episode}",
                ),
            )
            add(
                VideoServer(
                    id = "multiembed_tv",
                    name = "MultiEmbed",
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

private fun parseEpisodeNum(unitId: String): Int =
    Regex("""_e(\d+)|ep_(\d+)""").find(unitId)?.groupValues
        ?.drop(1)?.firstOrNull { it.isNotBlank() }?.toIntOrNull() ?: 1

/**
 * Full monochrome Watch / Player Page:
 * - Portrait mode: clean status bar gap -> 16:9 player -> Show Info, Controls strip,
 *   Wrong Show search, Watch Order / Seasons, Episodes list, and Related shows.
 * - Fullscreen landscape mode: expands video player cleanly across the screen.
 * - Media3 ExoPlayer (MP4, HLS, DASH, MKV, WebM, TS) + Surface Native HDR toggle +
 *   Audio track switching + Source switching + Language-mapped subtitles.
 */
@OptIn(UnstableApi::class)
@Composable
fun ZenkaiVideoPlayerScreen(
    request: VideoPlayerRequest,
    onBack: () -> Unit,
    onSelectRelated: (SearchItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalZenkaiHaptics.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    var activeReq by remember(request.id, request.media) { mutableStateOf(request) }
    var extractedServers by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf<List<VideoServer>>(emptyList())
    }
    var extractingStreams by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf(activeReq.media == Media.ANIME)
    }
    val servers = remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode, activeReq.directStreamUrl, extractedServers) {
        (extractedServers + buildPreinstalledServers(activeReq)).distinctBy { "${it.id}_${it.url}" }
    }
    var selectedServer by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf(servers.first())
    }
    var subtitles by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf<List<SubtitleTrack>>(emptyList())
    }
    var subtitlesLoading by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf(true)
    }
    var selectedSubtitle by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf<SubtitleTrack?>(null)
    }
    var audioTracks by remember { mutableStateOf<List<PlayerAudioTrack>>(emptyList()) }

    var hdrSurfaceEnabled by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showServerSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showWrongShowSheet by remember { mutableStateOf(false) }
    var isZoomed by remember { mutableStateOf(false) }
    var speedIndex by remember { mutableIntStateOf(0) }
    val speeds = remember { listOf(1.0f, 1.25f, 1.5f, 2.0f) }
    var selectedChunk by remember(activeReq.id, activeReq.season) { mutableIntStateOf(0) }
    var synopsisExpanded by remember(activeReq.id) { mutableStateOf(false) }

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
            showWrongShowSheet -> showWrongShowSheet = false
            showServerSheet -> showServerSheet = false
            showSubtitleSheet -> showSubtitleSheet = false
            showAudioSheet -> showAudioSheet = false
            isFullscreen -> isFullscreen = false
            else -> onBack()
        }
    }

    // System bars & orientation management
    DisposableEffect(activity, view) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window?.colorMode = ActivityInfo.COLOR_MODE_DEFAULT
            }
            window?.let {
                WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.statusBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(isFullscreen, activity, view) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (isFullscreen) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.statusBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            controller?.show(WindowInsetsCompat.Type.statusBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(hdrSurfaceEnabled, activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity?.window?.colorMode = if (hdrSurfaceEnabled) {
                ActivityInfo.COLOR_MODE_HDR
            } else {
                ActivityInfo.COLOR_MODE_DEFAULT
            }
        }
    }

    // Real Zenkai direct stream & subtitle extraction (FlixCloud / ReAnime + ACDN / AnimeSalt + YumeZone)
    LaunchedEffect(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        if (activeReq.media == Media.ANIME) {
            val aniId = activeReq.id.toIntOrNull() ?: 0
            if (aniId > 0) {
                extractingStreams = true
                val foundServers = mutableListOf<VideoServer>()
                val foundSubs = mutableListOf<SubtitleTrack>()

                // 1) ReAnime / FlixCloud direct HLS stream + native captions
                runCatching {
                    val res = ReAnimeResolver.resolveStream(
                        anilistId = aniId,
                        episode = activeReq.episode,
                        audio = "sub",
                    )
                    if (res != null && res.streamUrl.startsWith("http")) {
                        foundServers.add(
                            VideoServer(
                                id = "reanime_sub",
                                name = "FlixCloud · ${res.serverName}",
                                tag = "ExoPlayer · Sub",
                                url = res.streamUrl,
                                isDirectStream = true,
                                headers = res.headers,
                            ),
                        )
                        res.availableServers.forEachIndexed { idx, opt ->
                            if (opt.streamUrl.startsWith("http") && opt.streamUrl != res.streamUrl) {
                                foundServers.add(
                                    VideoServer(
                                        id = "reanime_opt_$idx",
                                        name = "FlixCloud · ${opt.serverName}",
                                        tag = "ExoPlayer",
                                        url = opt.streamUrl,
                                        isDirectStream = true,
                                        headers = opt.headers.ifEmpty { res.headers },
                                    ),
                                )
                            }
                        }
                        foundSubs.addAll(res.subtitles)
                    }
                }

                // 2) DirectStreamResolver (ACDN / AnimeSalt / YumeZone)
                if (foundServers.isEmpty()) {
                    runCatching {
                        val direct = DirectStreamResolver.resolveDirectStream(
                            anilistId = aniId,
                            episode = activeReq.episode,
                            providerId = "animesalt-direct-dub",
                            isDub = false,
                            animeTitle = activeReq.title,
                        )
                        if (direct != null && direct.streamUrl.startsWith("http")) {
                            foundServers.add(
                                VideoServer(
                                    id = direct.serverId,
                                    name = direct.serverName,
                                    tag = "ExoPlayer · ${detectStreamBadge(direct.streamUrl)}",
                                    url = direct.streamUrl,
                                    isDirectStream = true,
                                    headers = direct.headers,
                                ),
                            )
                            foundSubs.addAll(direct.subtitles)
                        }
                    }
                }

                if (foundSubs.isNotEmpty()) {
                    subtitles = (foundSubs + subtitles).distinctBy { "${it.language}:${it.url}" }
                    if (selectedSubtitle == null) {
                        selectedSubtitle = subtitles.firstOrNull { it.isDefault } ?: subtitles.firstOrNull()
                    }
                }
                if (foundServers.isNotEmpty()) {
                    extractedServers = foundServers
                    selectedServer = foundServers.first()
                }
                extractingStreams = false
            }
        } else {
            extractedServers = emptyList()
            extractingStreams = false
        }
    }

    // Fetch language-mapped subtitles (MegaPlay + OpenSubtitles v3)
    LaunchedEffect(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        subtitlesLoading = true
        val fetched = runCatching {
            val numericId = activeReq.id.toIntOrNull() ?: 0
            when (activeReq.media) {
                Media.ANIME -> SubtitleRepository.fetchSubtitlesForAnime(
                    anilistId = numericId,
                    title = activeReq.title,
                    isMovie = false,
                    season = activeReq.season,
                    episode = activeReq.episode,
                )
                Media.MOVIES -> SubtitleRepository.fetchSubtitlesForTmdb(
                    tmdbId = numericId,
                    isMovie = true,
                )
                else -> SubtitleRepository.fetchSubtitlesForTmdb(
                    tmdbId = numericId,
                    isMovie = false,
                    season = activeReq.season,
                    episode = activeReq.episode,
                )
            }
        }.getOrDefault(emptyList())
        subtitles = fetched
        selectedSubtitle = fetched.firstOrNull { it.isDefault }
        subtitlesLoading = false
    }

    // Shared OkHttp-backed ExoPlayer for MP4, HLS, DASH, MKV, WebM, TS
    val okDataSourceFactory = remember {
        val okClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
        OkHttpDataSource.Factory(okClient)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) Zenkai/2.0")
    }
    val exoPlayer = remember(context) {
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(okDataSourceFactory, extractorsFactory))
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
            if (event == Lifecycle.Event.ON_STOP) exoPlayer.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(selectedServer, selectedSubtitle) {
        if (selectedServer.isDirectStream) {
            errorMessage = null
            isBuffering = true
            // Apply extractor Referer / Origin / User-Agent headers cleanly to OkHttpDataSource
            okDataSourceFactory.setDefaultRequestProperties(selectedServer.headers)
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

    LaunchedEffect(speedIndex) { exoPlayer.setPlaybackSpeed(speeds[speedIndex]) }

    LaunchedEffect(selectedServer, isPlaying) {
        while (selectedServer.isDirectStream) {
            if (!isSeeking) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(350L)
        }
    }

    LaunchedEffect(showControls, isPlaying, showServerSheet, showSubtitleSheet, showAudioSheet, showWrongShowSheet) {
        if (showControls && selectedServer.isDirectStream && isPlaying &&
            !showServerSheet && !showSubtitleSheet && !showAudioSheet && !showWrongShowSheet
        ) {
            delay(3500L)
            showControls = false
        }
    }

    val playerViewport: @Composable (Modifier) -> Unit = { vpModifier ->
        Box(modifier = vpModifier.background(Color.Black)) {
            if (selectedServer.isDirectStream) {
                key(hdrSurfaceEnabled) {
                    val layoutRes = if (hdrSurfaceEnabled) R.layout.zenkai_player_surface else R.layout.zenkai_player_texture
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                                useController = false
                                setShutterBackgroundColor(android.graphics.Color.BLACK)
                                findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
                                subtitleView?.visibility = View.GONE
                                player = exoPlayer
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                        },
                        update = { pv ->
                            pv.resizeMode = if (isZoomed) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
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
                        fontSize = if (isFullscreen) 16.sp else 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 18.dp, vertical = if (showControls) 64.dp else 16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            } else if (extractingStreams) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Extracting direct stream...",
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                }
            } else {
                EmbedServerWebView(url = selectedServer.url, modifier = Modifier.fillMaxSize())
            }

            // Player overlay top bar (Back + Fullscreen toggle)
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
                            Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.72f), 1f to Color.Transparent),
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                if (isFullscreen) isFullscreen = false else onBack()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                isFullscreen = !isFullscreen
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = "Fullscreen",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Center transport controls for ExoPlayer
            if (selectedServer.isDirectStream) {
                AnimatedVisibility(
                    visible = showControls && errorMessage == null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Replay10, "Back 10s", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.Black,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                                    exoPlayer.seekTo(target)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Forward10, "Forward 10s", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                    }
                }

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
                                Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f)),
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        val frac = if (isSeeking) seekFraction else if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        Slider(
                            value = frac,
                            onValueChange = { isSeeking = true; seekFraction = it },
                            onValueChangeFinished = {
                                if (durationMs > 0L) exoPlayer.seekTo((seekFraction * durationMs).toLong())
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
                                fontSize = 11.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlayerActionPill(
                                    label = "${speeds[speedIndex]}x",
                                    onClick = { speedIndex = (speedIndex + 1) % speeds.size },
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.AspectRatio,
                                    label = if (isZoomed) "Fill" else "Fit",
                                    onClick = { isZoomed = !isZoomed },
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF141414))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(errorMessage ?: "Playback failed", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        PlayerActionPill(icon = Icons.Rounded.Dns, label = "Switch Source", onClick = { showServerSheet = true })
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        if (isFullscreen) {
            playerViewport(Modifier.fillMaxSize())
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                // Player cleanly starts BELOW the status bar in 16:9 portrait frame
                playerViewport(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )

                // Scrollable Watch Page content below the video player
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp),
                ) {
                    item(key = "wp_info") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp),
                        ) {
                            Text(
                                text = activeReq.title,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                letterSpacing = (-0.04).em,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            val epSummary = if (activeReq.media == Media.MOVIES) {
                                activeReq.metaLine.ifBlank { "Movie · ${selectedServer.name}" }
                            } else {
                                val epName = activeReq.episodeTitle?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                                "S${activeReq.season} · E${activeReq.episode}$epName"
                            }
                            Text(
                                text = epSummary,
                                color = ZenkaiTokens.TextPrimaryCard,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (activeReq.metaLine.isNotBlank() && activeReq.media != Media.MOVIES) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = activeReq.metaLine,
                                    color = ZenkaiTokens.TextSubtitle,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    // Action strip: Source, Audio, CC, Wrong show?, HDR Surface
                    item(key = "wp_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlayerActionPill(
                                icon = Icons.Rounded.Dns,
                                label = selectedServer.name.substringBefore(" · "),
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    showServerSheet = true
                                },
                            )
                            PlayerActionPill(
                                icon = Icons.Rounded.ClosedCaption,
                                label = selectedSubtitle?.let { "CC: ${it.language}" } ?: "Subtitles",
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    showSubtitleSheet = true
                                },
                            )
                            if (selectedServer.isDirectStream && audioTracks.isNotEmpty()) {
                                PlayerActionPill(
                                    icon = Icons.Rounded.Audiotrack,
                                    label = "Audio",
                                    onClick = {
                                        haptics?.play(HapticCue.TAP)
                                        showAudioSheet = true
                                    },
                                )
                            }
                            PlayerActionPill(
                                icon = Icons.Rounded.Search,
                                label = "Wrong show?",
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    showWrongShowSheet = true
                                },
                            )
                            PlayerActionPill(
                                icon = Icons.Rounded.HdrOn,
                                label = if (hdrSurfaceEnabled) "HDR ON" else "HDR OFF",
                                active = hdrSurfaceEnabled,
                                onClick = {
                                    haptics?.play(HapticCue.TAP)
                                    hdrSurfaceEnabled = !hdrSurfaceEnabled
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (activeReq.synopsis.isNotBlank()) {
                        item(key = "wp_synopsis") {
                            Text(
                                text = activeReq.synopsis,
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
                                    .clickable { synopsisExpanded = !synopsisExpanded },
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    // Watch Order / Seasons chips
                    if (activeReq.seasons.size > 1) {
                        item(key = "wp_seasons_hdr") {
                            SettingsGroupLabel("Watch Order · Seasons")
                        }
                        item(key = "wp_seasons") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                activeReq.seasons.forEach { season ->
                                    ZenkaiChip(
                                        label = season.name,
                                        selected = season.seasonNumber == activeReq.season,
                                        onClick = {
                                            haptics?.play(HapticCue.TAP)
                                            activeReq = activeReq.copy(season = season.seasonNumber, episode = 1)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Episodes list right inside the watch page
                    if (activeReq.units.isNotEmpty()) {
                        val chunkSize = 25
                        val totalChunks = ((activeReq.units.size - 1) / chunkSize) + 1
                        val safeChunk = selectedChunk.coerceIn(0, (totalChunks - 1).coerceAtLeast(0))
                        val visibleUnits = if (activeReq.units.size > chunkSize) {
                            val start = safeChunk * chunkSize
                            activeReq.units.subList(start, minOf(start + chunkSize, activeReq.units.size))
                        } else {
                            activeReq.units
                        }

                        item(key = "wp_ep_hdr") {
                            Spacer(Modifier.height(8.dp))
                            SettingsGroupLabel("Episodes (${activeReq.units.size})")
                        }
                        if (activeReq.units.size > chunkSize) {
                            item(key = "wp_ep_chunks") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    repeat(totalChunks) { idx ->
                                        val s = idx * chunkSize + 1
                                        val e = minOf((idx + 1) * chunkSize, activeReq.units.size)
                                        ZenkaiChip(
                                            label = "$s–$e",
                                            selected = idx == safeChunk,
                                            onClick = { selectedChunk = idx },
                                        )
                                    }
                                }
                            }
                        }
                        items(visibleUnits, key = { it.id }) { unit ->
                            val epNum = parseEpisodeNum(unit.id)
                            val isCurrent = epNum == activeReq.episode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 5.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isCurrent) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        activeReq = activeReq.copy(episode = epNum, episodeTitle = unit.title)
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 112.dp, height = 64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ZenkaiTokens.SurfaceVariant),
                                ) {
                                    if (!unit.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = unit.thumbnailUrl,
                                            contentDescription = unit.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = unit.title,
                                        color = if (isCurrent) Color.White else ZenkaiTokens.TextPrimaryCard,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!unit.subtitle.isNullOrBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = unit.subtitle,
                                            color = ZenkaiTokens.TextSubtitle,
                                            fontFamily = ZenkaiInterFontFamily,
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Playing",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Related / More Like This
                    if (activeReq.related.isNotEmpty()) {
                        item(key = "wp_rel_hdr") {
                            Spacer(Modifier.height(14.dp))
                            SettingsGroupLabel("More Like This")
                        }
                        item(key = "wp_rel_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(activeReq.related, key = { "${it.media.name}_${it.id}" }) { rel ->
                                    Column(
                                        modifier = Modifier
                                            .width(110.dp)
                                            .clickable {
                                                haptics?.play(HapticCue.TAP)
                                                onSelectRelated(rel)
                                            },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 110.dp, height = 148.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(ZenkaiTokens.SurfaceVariant),
                                        ) {
                                            if (!rel.imageUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = rel.imageUrl,
                                                    contentDescription = rel.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = rel.title,
                                            color = ZenkaiTokens.TextPrimaryCard,
                                            fontFamily = ZenkaiInterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Source / Server Picker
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
                            Text(srv.name, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(srv.tag, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp)
                        }
                        if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Audio Track Picker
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
                            Text(tr.label, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            if (tr.detail.isNotBlank()) Text(tr.detail, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp)
                        }
                        if (tr.isSelected) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Subtitles Picker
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
                        Text("Off", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                if (subtitlesLoading) {
                    item(key = "sub_loading") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        }
                    }
                } else if (subtitles.isEmpty()) {
                    item(key = "sub_empty") {
                        Text("No external subtitles found.", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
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
                                Text(track.language, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("${track.langCode.uppercase()} · ${track.source}", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp)
                            }
                            if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Wrong Show? Search Modal
        if (showWrongShowSheet) {
            WrongShowSearchOverlay(
                initialQuery = activeReq.title,
                media = activeReq.media,
                scope = scope,
                onDismiss = { showWrongShowSheet = false },
                onPick = { picked ->
                    activeReq = activeReq.copy(
                        id = picked.id,
                        media = picked.media,
                        title = picked.title,
                        metaLine = picked.subtitle,
                    )
                    showWrongShowSheet = false
                },
            )
        }
    }
}

@Composable
private fun WrongShowSearchOverlay(
    initialQuery: String,
    media: Media,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismiss: () -> Unit,
    onPick: (SearchItem) -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SearchItem>>(emptyList()) }
    val aniList = remember { AniListRepository() }

    val runSearch: () -> Unit = {
        val q = query.trim()
        if (q.length >= 2) {
            searching = true
            scope.launch {
                results = withContext(Dispatchers.IO) {
                    runCatching {
                        if (media == Media.ANIME) {
                            aniList.searchAnime(q).take(12).map { a ->
                                SearchItem(
                                    id = a.id.toString(),
                                    media = Media.ANIME,
                                    title = a.displayTitle,
                                    subtitle = listOfNotNull(a.displayFormat, a.seasonYear?.toString()).joinToString(" · "),
                                    imageUrl = a.cover,
                                    sourceKey = "anilist",
                                )
                            }
                        } else {
                            val enc = URLEncoder.encode(q, "UTF-8")
                            val raw = TmdbRepository.executeTmdbGet("/search/multi", "query=$enc") ?: return@runCatching emptyList()
                            val arr = JSONObject(raw).optJSONArray("results") ?: return@runCatching emptyList()
                            buildList {
                                for (i in 0 until minOf(arr.length(), 15)) {
                                    val o = arr.optJSONObject(i) ?: continue
                                    val mt = o.optString("media_type")
                                    if (mt != "movie" && mt != "tv") continue
                                    val mk = if (mt == "tv") Media.SERIES else Media.MOVIES
                                    val t = o.optString(if (mt == "tv") "name" else "title").takeIf { it.isNotBlank() && it != "null" } ?: continue
                                    val p = o.optString("poster_path").takeIf { it.isNotBlank() && it != "null" && it.startsWith("/") }
                                        ?.let { "https://image.tmdb.org/t/p/w185$it" }
                                    val yr = o.optString(if (mt == "tv") "first_air_date" else "release_date").take(4)
                                    add(
                                        SearchItem(
                                            id = o.optInt("id").toString(),
                                            media = mk,
                                            title = t,
                                            subtitle = listOfNotNull(if (mt == "tv") "Series" else "Movie", yr.takeIf { it.length == 4 }).joinToString(" · "),
                                            imageUrl = p,
                                            sourceKey = "tmdb",
                                        ),
                                    )
                                }
                            }
                        }
                    }.getOrDefault(emptyList())
                }
                searching = false
            }
        }
    }

    LaunchedEffect(Unit) { runSearch() }

    MonochromePickerOverlay(
        title = "Wrong show? Search",
        onDismiss = onDismiss,
    ) {
        item(key = "ws_input") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1F1F1F))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(color = Color.White, fontFamily = ZenkaiInterFontFamily, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Go",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = runSearch),
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        if (searching) {
            item(key = "ws_loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            }
        } else {
            items(results, key = { "${it.media.name}_${it.id}" }) { r ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPick(r) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ZenkaiTokens.SurfaceVariant),
                    ) {
                        if (!r.imageUrl.isNullOrBlank()) {
                            AsyncImage(model = r.imageUrl, contentDescription = r.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(r.subtitle, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp, maxLines = 1)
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
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val fg = if (active) Color.Black else Color.White
        if (icon != null) {
            Icon(icon, label, tint = fg, modifier = Modifier.size(15.dp))
        }
        Text(label, color = fg, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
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
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .heightIn(max = 460.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141414))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.03).em)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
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
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.align(Alignment.Center).size(26.dp))
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) String.format("%d:%02d:%02d", hrs, mins, secs) else String.format("%02d:%02d", mins, secs)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
