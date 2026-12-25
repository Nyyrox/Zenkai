package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.LayoutInflater
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.FilteringMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.extractor.ExtractedTrailerStream
import com.nyyrox.aniverse.data.extractor.HeroNetworkTier
import com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory
import com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor
import com.nyyrox.aniverse.player.CinePlayerProps
import com.nyyrox.aniverse.player.CinePlayerQualityOption
import com.nyyrox.aniverse.player.CinePlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Muted, control-free background trailer layer placed directly behind the details page hero.
 * Stays completely invisible (alpha 0) until ExoPlayer renders its first video frame so the
 * backdrop slideshow remains uninterrupted while extraction & buffering occur.
 */
@OptIn(UnstableApi::class)
@Composable
fun HeroTrailerBackground(
    trailerKeys: List<String>,
    shouldPlay: Boolean,
    isMuted: Boolean = true,
    modifier: Modifier = Modifier,
    onReadyChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var extracted by remember(trailerKeys) {
        mutableStateOf<ExtractedTrailerStream?>(YouTubeTrailerExtractor.getCached(trailerKeys))
    }
    var isVideoReady by remember(trailerKeys) { mutableStateOf(false) }

    LaunchedEffect(trailerKeys) {
        isVideoReady = false
        onReadyChange(false)
        if (trailerKeys.isEmpty()) {
            extracted = null
            return@LaunchedEffect
        }
        val cached = YouTubeTrailerExtractor.getCached(trailerKeys)
        if (cached != null) {
            extracted = cached
        } else {
            extracted = withContext(Dispatchers.IO) {
                YouTubeTrailerExtractor.extractFirstPlayable(trailerKeys)
            }
        }
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (isVideoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "heroTrailerFade"
    )

    val stream = extracted
    if (stream != null) {
        val networkTier = remember(stream.videoId) { YouTubeTrailerExtractor.detectHeroNetworkTier(context) }
        val maxHwHeight = remember(stream.videoId, context) {
            YouTubeTrailerExtractor.detectSafeAutoMaxHeight(context)
        }
        var heroMaxHeightOverride by remember(stream.videoId) { mutableStateOf<Int?>(null) }
        var heroForceProgressive by remember(stream.videoId) { mutableStateOf(false) }
        val effectiveHeroMaxHeight = heroMaxHeightOverride ?: maxHwHeight

        val activeHeroVariant = remember(stream, networkTier, effectiveHeroMaxHeight, heroForceProgressive) {
            if (heroForceProgressive && stream.progressiveFallback != null) {
                stream.progressiveFallback
            } else if (stream.variants.none { !it.isHls } && stream.hlsUrl != null) {
                null // HLS adaptive manifest + TrackSelector picks highest quality permitted by networkTier
            } else {
                YouTubeTrailerExtractor.pickVariantForNetwork(
                    variants = stream.variants,
                    tier = networkTier,
                    maxAutoHeight = effectiveHeroMaxHeight
                )
            }
        }
        val activeUrl = activeHeroVariant?.streamUrl ?: stream.streamUrl
        val activeAudioUrl = activeHeroVariant?.audioUrl ?: if (activeHeroVariant == null && !stream.isHls) stream.audioUrl else null
        val activeUa = activeHeroVariant?.userAgent ?: stream.userAgent
        val activeAudioUa = activeHeroVariant?.audioUserAgent ?: stream.audioUserAgent ?: activeUa
        val activeAudioIsMuxed = activeHeroVariant?.audioIsMuxed ?: stream.audioIsMuxed
        val activeIsHls = if (activeHeroVariant != null) activeHeroVariant.isHls else stream.isHls
        val activeIsAdaptiveVideoOnly = activeHeroVariant?.isAdaptiveVideoOnly ?: (!activeIsHls && stream.isAdaptiveVideoOnly)

        val playerHolder = remember(activeUrl, activeAudioUrl, activeIsAdaptiveVideoOnly) {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(activeUa)
                .setConnectTimeoutMs(12_000)
                .setReadTimeoutMs(15_000)
                .setAllowCrossProtocolRedirects(true)

            val rawDataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
            val videoDataSourceFactory = if (activeIsAdaptiveVideoOnly) {
                YouTubeChunkedDataSourceFactory(rawDataSourceFactory)
            } else {
                rawDataSourceFactory
            }

            val trackSelector = DefaultTrackSelector(context).apply {
                parameters = buildUponParameters().apply {
                    when (networkTier) {
                        HeroNetworkTier.HIGH -> {
                            clearVideoSizeConstraints()
                            setMaxVideoBitrate(Int.MAX_VALUE)
                        }
                        HeroNetworkTier.MEDIUM -> {
                            setMaxVideoSize(1280, 720)
                            setMaxVideoBitrate(3_500_000)
                        }
                        HeroNetworkTier.LOW -> {
                            setMaxVideoSize(854, 480)
                            setMaxVideoBitrate(1_400_000)
                        }
                    }
                }.build()
            }

            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    8_000,
                    20_000,
                    500,
                    1_000
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()

            val player = ExoPlayer.Builder(context)
                .setTrackSelector(trackSelector)
                .setLoadControl(loadControl)
                .build().apply {
                    setAudioAttributes(AudioAttributes.DEFAULT, false)
                    volume = if (isMuted) 0f else 1f
                    repeatMode = Player.REPEAT_MODE_ONE
                    playWhenReady = true
                }

            val mediaItemBuilder = MediaItem.Builder().setUri(activeUrl)
            if (activeIsHls) mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            val mediaItem = mediaItemBuilder.build()

            val source: MediaSource = if (activeIsHls) {
                HlsMediaSource.Factory(rawDataSourceFactory).createMediaSource(mediaItem)
            } else {
                val videoSource = ProgressiveMediaSource.Factory(videoDataSourceFactory).createMediaSource(mediaItem)
                if (!activeAudioUrl.isNullOrBlank()) {
                    val audioHttp = DefaultHttpDataSource.Factory()
                        .setUserAgent(activeAudioUa)
                        .setConnectTimeoutMs(12_000)
                        .setReadTimeoutMs(15_000)
                        .setAllowCrossProtocolRedirects(true)
                    val audioRawFactory = DefaultDataSource.Factory(context, audioHttp)
                    val audioFactory = if (activeAudioIsMuxed) {
                        audioRawFactory
                    } else {
                        YouTubeChunkedDataSourceFactory(audioRawFactory)
                    }
                    val audioItem = MediaItem.Builder().setUri(activeAudioUrl).build()
                    val audioSource = ProgressiveMediaSource.Factory(audioFactory).createMediaSource(audioItem)
                    val audioOnlySource: MediaSource = if (activeAudioIsMuxed) {
                        FilteringMediaSource(audioSource, C.TRACK_TYPE_AUDIO)
                    } else {
                        audioSource
                    }
                    MergingMediaSource(true, false, videoSource, audioOnlySource)
                } else {
                    videoSource
                }
            }
            player.setMediaSource(source)

            val playerView = (LayoutInflater.from(context).inflate(R.layout.cine_player_texture, null, false) as PlayerView).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
                subtitleView?.visibility = View.GONE
                keepScreenOn = false
                isClickable = false
                isFocusable = false
                this.player = player
            }

            player to playerView
        }

        val player = playerHolder.first
        val playerView = playerHolder.second

        DisposableEffect(activeUrl, activeAudioUrl, activeIsAdaptiveVideoOnly) {
            val listener = object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    isVideoReady = true
                    onReadyChange(true)
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && isVideoReady) {
                        onReadyChange(true)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if ((activeHeroVariant?.height ?: 0) > 1080 && heroMaxHeightOverride == null && !heroForceProgressive) {
                        isVideoReady = false
                        heroMaxHeightOverride = 1080
                    } else if (activeIsAdaptiveVideoOnly && stream.progressiveFallback != null && !heroForceProgressive) {
                        isVideoReady = false
                        heroForceProgressive = true
                    } else {
                        YouTubeTrailerExtractor.invalidate(stream.videoId)
                        isVideoReady = false
                        onReadyChange(false)
                    }
                }
            }
            player.addListener(listener)
            player.prepare()

            onDispose {
                isVideoReady = false
                onReadyChange(false)
                playerView.player = null
                try {
                    player.removeListener(listener)
                    player.stop()
                    player.release()
                } catch (_: Exception) {}
            }
        }

        val activeShouldPlay = shouldPlay && isLifecycleResumed
        LaunchedEffect(player, isMuted) {
            try {
                player.volume = if (isMuted) 0f else 1f
            } catch (_: Exception) {}
        }
        LaunchedEffect(player, activeShouldPlay, isVideoReady) {
            try {
                if (activeShouldPlay) {
                    player.playWhenReady = true
                    if (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING) {
                        player.play()
                    }
                } else {
                    player.playWhenReady = false
                    player.pause()
                }
            } catch (_: Exception) {}
        }

        Box(
            modifier = modifier.graphicsLayer { alpha = videoAlpha }
        ) {
            AndroidView(
                factory = { playerView },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

data class TrailerOverlayVideo(
    val key: String,
    val name: String,
    val type: String = "Trailer",
    val fallbackKeys: List<String> = emptyList()
)

/**
 * Native CinePlayer overlay for trailers & clips opened from the Details page.
 * Supports true landscape fullscreen and limits player controls to trailer-only options.
 */
@Composable
fun TrailerPlayerOverlay(
    video: TrailerOverlayVideo,
    showTitle: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) break
            ctx = ctx.baseContext
        }
        ctx as? Activity
    }

    var isFullscreen by remember { mutableStateOf(false) }

    fun applyFullscreen(targetFullscreen: Boolean) {
        isFullscreen = targetFullscreen
        activity?.let { act ->
            val insets = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (targetFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insets.hide(WindowInsetsCompat.Type.systemBars())
                insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                insets.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                val insets = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insets.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = true) {
        if (isFullscreen) {
            applyFullscreen(false)
        } else {
            onDismiss()
        }
    }

    val allKeys = remember(video.key, video.fallbackKeys) {
        (listOf(video.key) + video.fallbackKeys).distinct()
    }
    var retryTick by remember { mutableIntStateOf(0) }
    var extracted by remember(allKeys) {
        mutableStateOf<ExtractedTrailerStream?>(YouTubeTrailerExtractor.getCached(allKeys))
    }
    var isExtracting by remember(allKeys, retryTick) {
        mutableStateOf(extracted == null)
    }
    var extractError by remember(allKeys, retryTick) { mutableStateOf(false) }

    LaunchedEffect(allKeys, retryTick) {
        val currentCached = YouTubeTrailerExtractor.getCached(allKeys)
        if (currentCached != null && retryTick == 0) {
            extracted = currentCached
            isExtracting = false
            extractError = false
            return@LaunchedEffect
        }
        isExtracting = true
        extractError = false
        val res = withContext(Dispatchers.IO) {
            YouTubeTrailerExtractor.extractFirstPlayable(allKeys)
        }
        extracted = res
        isExtracting = false
        extractError = (res == null)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (isFullscreen) 1f else 0.94f))
    ) {
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = video.type.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8),
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = video.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .zenkaiFocus(CircleShape, scaleOnFocus = 1.1f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Trailer",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        val playerModifier = if (isFullscreen) {
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        } else {
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
        }

        Box(
            modifier = playerModifier,
            contentAlignment = Alignment.Center
        ) {
            val stream = extracted
            when {
                isExtracting -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Loading ${video.name}...",
                            fontSize = 12.5.sp,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
                extractError || stream == null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "Unable to load trailer stream",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White)
                                    .clickable {
                                        allKeys.forEach { YouTubeTrailerExtractor.invalidate(it) }
                                        retryTick++
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Text("Retry", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .mochyPress { onDismiss() }
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text("Close", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                else -> {
                    val networkTier = remember(stream.videoId) { YouTubeTrailerExtractor.detectHeroNetworkTier(context) }
                    val safeMaxHeight = remember(stream.videoId, context) {
                        YouTubeTrailerExtractor.detectSafeAutoMaxHeight(context)
                    }
                    var autoMaxHeightOverride by remember(stream.videoId) { mutableStateOf<Int?>(null) }
                    var forceHlsFallback by remember(stream.videoId) { mutableStateOf(false) }
                    var forceProgressiveFallback by remember(stream.videoId) { mutableStateOf(false) }
                    var autoRefreshedOnce by remember(stream.videoId) { mutableStateOf(false) }
                    val maxAutoHeight = autoMaxHeightOverride ?: safeMaxHeight
                    val autoVariant = remember(stream, networkTier, maxAutoHeight) {
                        YouTubeTrailerExtractor.pickVariantForNetwork(
                            variants = stream.variants,
                            tier = networkTier,
                            maxAutoHeight = maxAutoHeight
                        )
                    }
                    var selectedQualityId by remember(stream.videoId) { mutableStateOf("__auto__") }
                    val activeVariant = remember(stream, selectedQualityId, autoVariant, forceProgressiveFallback, forceHlsFallback) {
                        if (forceHlsFallback && !stream.hlsUrl.isNullOrBlank()) {
                            null
                        } else if (forceProgressiveFallback && stream.progressiveFallback != null) {
                            stream.progressiveFallback
                        } else if (selectedQualityId == "__auto__") {
                            autoVariant
                        } else {
                            stream.variants.find { "v_${it.height}_${it.isHls}" == selectedQualityId } ?: autoVariant
                        }
                    }
                    val playStreamUrl = if (forceHlsFallback && !stream.hlsUrl.isNullOrBlank()) {
                        stream.hlsUrl!!
                    } else {
                        activeVariant?.streamUrl ?: stream.hlsUrl ?: stream.streamUrl
                    }
                    val playIsHls = (forceHlsFallback && !stream.hlsUrl.isNullOrBlank()) ||
                        (activeVariant?.isHls ?: (stream.hlsUrl != null && activeVariant == null))
                    val playIsAdaptiveVideoOnly = activeVariant?.isAdaptiveVideoOnly ?: (!playIsHls && stream.isAdaptiveVideoOnly)
                    val playAudioUrl = when {
                        playIsHls -> null
                        activeVariant != null -> activeVariant.audioUrl
                        else -> stream.audioUrl
                    }
                    val playAudioUa = activeVariant?.audioUserAgent ?: stream.audioUserAgent
                    val playAudioIsMuxed = activeVariant?.audioIsMuxed ?: stream.audioIsMuxed
                    val playUserAgent = activeVariant?.userAgent ?: stream.userAgent
                    val autoLabel = autoVariant?.let { "Auto (${it.label})" } ?: "Auto"
                    val explicitVariants = remember(stream.variants) { stream.variants.filter { !it.isHls } }
                    val externalQuals = remember(explicitVariants, selectedQualityId, autoLabel, forceProgressiveFallback, stream.progressiveFallback) {
                        if (explicitVariants.isEmpty()) {
                            emptyList()
                        } else {
                            val effectiveSelectedId = if (forceProgressiveFallback && stream.progressiveFallback != null) {
                                "v_${stream.progressiveFallback.height}_${stream.progressiveFallback.isHls}"
                            } else {
                                selectedQualityId
                            }
                            buildList {
                                add(
                                    CinePlayerQualityOption(
                                        id = "__auto__",
                                        label = autoLabel,
                                        isSelected = effectiveSelectedId == "__auto__"
                                    )
                                )
                                explicitVariants.forEach { v ->
                                    val optId = "v_${v.height}_${v.isHls}"
                                    add(
                                        CinePlayerQualityOption(
                                            id = optId,
                                            label = v.label,
                                            isSelected = effectiveSelectedId == optId
                                        )
                                    )
                                }
                            }
                        }
                    }

                    CinePlayerView(
                        props = CinePlayerProps(
                            title = showTitle,
                            episode = 1,
                            episodeTitle = "${video.name} · ${video.type}",
                            streamUrl = playStreamUrl,
                            externalAudioUrl = playAudioUrl,
                            externalAudioUserAgent = playAudioUa,
                            externalAudioTrackOnly = playAudioIsMuxed,
                            isChunkedAdaptiveVideo = playIsAdaptiveVideoOnly,
                            isDirectStream = true,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { applyFullscreen(!isFullscreen) },
                            onBack = {
                                if (isFullscreen) applyFullscreen(false) else onDismiss()
                            },
                            onPlaybackFailed = {
                                if ((activeVariant?.height ?: 0) > 1080 && autoMaxHeightOverride == null && !forceHlsFallback && !forceProgressiveFallback) {
                                    autoMaxHeightOverride = 1080
                                    selectedQualityId = "__auto__"
                                } else if (!forceHlsFallback && !stream.hlsUrl.isNullOrBlank()) {
                                    forceHlsFallback = true
                                } else if (playIsAdaptiveVideoOnly && stream.progressiveFallback != null && !forceProgressiveFallback) {
                                    forceHlsFallback = false
                                    forceProgressiveFallback = true
                                } else if (!autoRefreshedOnce) {
                                    autoRefreshedOnce = true
                                    allKeys.forEach { YouTubeTrailerExtractor.invalidate(it) }
                                    retryTick++
                                }
                            },
                            headers = mapOf("User-Agent" to playUserAgent),
                            externalQualityTracks = externalQuals,
                            onSelectQualityTrack = { opt ->
                                forceProgressiveFallback = false
                                selectedQualityId = opt.id
                            },
                            isTrailerMode = true
                        ),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
