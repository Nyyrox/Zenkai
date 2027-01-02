package com.zenkai.v2.ui.screens

import androidx.compose.foundation.layout.fillMaxHeight
import com.zenkai.v2.ui.theme.focusRing
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.activity.compose.BackHandler
import android.content.res.Configuration
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.util.TypedValue
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.zenkai.v2.R
import com.zenkai.v2.data.EpisodeItem
import com.zenkai.v2.data.MediaCardItem
import com.zenkai.v2.data.MediaKind
import com.zenkai.v2.data.PlayerPrefs
import com.zenkai.v2.data.PlayerUiState
import com.zenkai.v2.data.StreamServerOption
import com.zenkai.v2.ui.theme.ZenkaiIcons
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private data class TrackOption(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val isSelected: Boolean
)

private enum class AspectOption(val label: String, val resizeMode: Int, val fixedRatio: Float?) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT, null),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL, null),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, null),
    RATIO_16_9("16:9", AspectRatioFrameLayout.RESIZE_MODE_FILL, 16f / 9f),
    RATIO_4_3("4:3", AspectRatioFrameLayout.RESIZE_MODE_FILL, 4f / 3f)
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    item: MediaCardItem,
    state: PlayerUiState,
    servers: List<StreamServerOption>,
    episodes: List<EpisodeItem> = emptyList(),
    prefs: PlayerPrefs = PlayerPrefs(),
    onUpdatePrefs: ((PlayerPrefs) -> PlayerPrefs) -> Unit = {},
    onSaveProgress: (season: Int, episode: Int, positionMs: Long, durationMs: Long) -> Unit = { _, _, _, _ -> },
    onBack: () -> Unit,
    onSelectServer: (String) -> Unit,
    onSelectEpisode: (Int) -> Unit = {},
    onToggleDub: (Boolean) -> Unit,
    onWrongShow: (String) -> Unit = {},
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val okHttp = remember { OkHttpClient() }

    var selectedSubUrl by remember(state.stream?.streamUrl, prefs.preferredSubtitleLang) {
        val subs = state.stream?.subtitles.orEmpty()
        val match = if (prefs.preferredSubtitleLang.isBlank()) null
        else subs.firstOrNull { normalizeSubtitleGroup(it.label, it.language).equals(prefs.preferredSubtitleLang, true) }
            ?: subs.firstOrNull()
        mutableStateOf(match?.url)
    }
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var isLocked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playbackError by remember(state.stream?.streamUrl) { mutableStateOf<String?>(null) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderPos by remember { mutableFloatStateOf(0f) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectOption by remember(prefs.aspectOption) {
        mutableStateOf(AspectOption.entries.firstOrNull { it.name == prefs.aspectOption } ?: AspectOption.FIT)
    }

    var videoQualities by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }

    // Sheets & Dialogs
    var showServerSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSubtitleStyleSheet by remember { mutableStateOf(false) }
    var showAspectSheet by remember { mutableStateOf(false) }
    var showGestureSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showEpisodeGridSheet by remember { mutableStateOf(false) }
    var showWrongShowDialog by remember { mutableStateOf(false) }
    var wrongShowInput by remember(item.title) { mutableStateOf(item.title) }

    // Subtitle Style state (initialized from saved prefs)
    var subtitleFontSizeSp by remember(prefs.subtitleFontSizeSp) { mutableFloatStateOf(prefs.subtitleFontSizeSp) }
    var subtitleTextColor by remember(prefs.subtitleTextColor) { mutableIntStateOf(prefs.subtitleTextColor) }
    var subtitleEdgeType by remember(prefs.subtitleEdgeType) { mutableIntStateOf(prefs.subtitleEdgeType) }
    var subtitleBgMode by remember(prefs.subtitleBgMode) { mutableIntStateOf(prefs.subtitleBgMode) }
    var subtitleBottomPadding by remember(prefs.subtitleBottomPadding) { mutableFloatStateOf(prefs.subtitleBottomPadding) }

    // Gesture Settings state (initialized from saved prefs)
    var gesturesEnabled by remember(prefs.gesturesEnabled) { mutableStateOf(prefs.gesturesEnabled) }
    var doubleTapSeekEnabled by remember(prefs.doubleTapSeek) { mutableStateOf(prefs.doubleTapSeek) }
    var swipeSeekEnabled by remember(prefs.swipeSeek) { mutableStateOf(prefs.swipeSeek) }
    var brightnessGestureEnabled by remember(prefs.brightnessGesture) { mutableStateOf(prefs.brightnessGesture) }
    var volumeGestureEnabled by remember(prefs.volumeGesture) { mutableStateOf(prefs.volumeGesture) }
    var longPress2xEnabled by remember(prefs.longPress2x) { mutableStateOf(prefs.longPress2x) }

    // Gesture HUD feedback
    var hudText by remember { mutableStateOf<String?>(null) }
    var isLongPressSpeed by remember { mutableStateOf(false) }

    LaunchedEffect(hudText) {
        if (hudText != null && !isLongPressSpeed) {
            delay(1100)
            hudText = null
        }
    }

    DisposableEffect(activity, view) {
        val prevOrientation = activity?.requestedOrientation
        val prevBrightness = activity?.window?.attributes?.screenBrightness
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (window != null) WindowCompat.setDecorFitsSystemWindows(window, false)
            view.requestApplyInsets()
            if (prevOrientation != null) activity.requestedOrientation = prevOrientation
            if (prevBrightness != null) {
                val lp = activity.window.attributes
                lp.screenBrightness = prevBrightness
                activity.window.attributes = lp
            }
        }
    }

    LaunchedEffect(controlsVisible, activity, view) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (controlsVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    val latestEpisodes by rememberUpdatedState(episodes)
    val latestEpisodeNum by rememberUpdatedState(state.episode)
    val latestOnSelectEpisode by rememberUpdatedState(onSelectEpisode)
    var subtitleStatus by remember(state.stream?.streamUrl) { mutableStateOf("") }

    LaunchedEffect(selectedSubUrl) {
        val url = selectedSubUrl
        if (url == null) {
            subtitleStatus = "Subtitles Off"
            return@LaunchedEffect
        }
        val track = state.stream?.subtitles?.firstOrNull { it.url == url }
        val langLabel = track?.let { normalizeSubtitleGroup(it.label, it.language) } ?: "Subtitle"
        subtitleStatus = "Downloading $langLabel…"
        val check = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val req = okhttp3.Request.Builder().url(url).build()
                okHttp.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) "Active: $langLabel"
                    else "Download failed (HTTP ${resp.code})"
                }
            }.getOrElse { err ->
                "Download error: ${err.localizedMessage ?: "Network error"}"
            }
        }
        subtitleStatus = check
        hudText = check
    }

    val player = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = player.duration.coerceAtLeast(0L)
                    playbackError = null
                } else if (playbackState == Player.STATE_ENDED) {
                    val curIdx = latestEpisodes.indexOfFirst { it.number == latestEpisodeNum }
                    val nextEp = if (curIdx >= 0 && curIdx + 1 < latestEpisodes.size) latestEpisodes[curIdx + 1] else null
                    if (nextEp != null) {
                        hudText = "Auto-playing Ep ${nextEp.number}"
                        latestOnSelectEpisode(nextEp.number)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val vList = mutableListOf<TrackOption>()
                val aList = mutableListOf<TrackOption>()
                for (g in tracks.groups) {
                    if (g.type == C.TRACK_TYPE_VIDEO) {
                        for (i in 0 until g.length) {
                            if (!g.isTrackSupported(i)) continue
                            val fmt = g.getTrackFormat(i)
                            val h = fmt.height
                            val label = if (h > 0) "${h}p" else "Track ${i + 1}"
                            vList += TrackOption(label, g, i, g.isTrackSelected(i))
                        }
                    } else if (g.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until g.length) {
                            if (!g.isTrackSupported(i)) continue
                            val fmt = g.getTrackFormat(i)
                            val lang = fmt.language?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() }
                            val label = listOfNotNull(fmt.label, lang).distinct().joinToString(" · ")
                                .ifBlank { "Audio ${aList.size + 1}" }
                            aList += TrackOption(label, g, i, g.isTrackSelected(i))
                        }
                    }
                }
                videoQualities = vList.distinctBy { it.label }
                audioTracks = aList
                val prefQ = prefs.preferredQuality
                if (prefQ.isNotBlank() && videoQualities.none { it.isSelected && it.label == prefQ }) {
                    videoQualities.firstOrNull { it.label == prefQ }?.let { match ->
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(TrackSelectionOverride(match.group.mediaTrackGroup, match.trackIndex))
                            .build()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: "Playback failed (${error.errorCodeName})"
                isBuffering = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, isPlaying) {
        var tick = 0
        while (true) {
            if (!isSeeking) {
                currentPosMs = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.coerceAtLeast(0L)
                if (dur > 0L) durationMs = dur
                if (isPlaying && tick % 10 == 0) {
                    onSaveProgress(state.season, state.episode, currentPosMs, durationMs)
                }
            }
            tick++
            delay(500)
        }
    }

    DisposableEffect(state.season, state.episode) {
        onDispose {
            onSaveProgress(state.season, state.episode, currentPosMs, durationMs)
        }
    }

    LaunchedEffect(state.stream) {
        val stream = state.stream ?: return@LaunchedEffect
        playbackError = null
        runCatching {
            val dsFactory = OkHttpDataSource.Factory(okHttp)
                .setDefaultRequestProperties(stream.headers)
            val mediaSourceFactory = DefaultMediaSourceFactory(dsFactory)

            val subConfigs = stream.subtitles.map { track ->
                val subUrl = track.url
                val mime = when {
                    subUrl.contains(".srt", true) -> MimeTypes.APPLICATION_SUBRIP
                    subUrl.contains(".ass", true) || subUrl.contains(".ssa", true) -> MimeTypes.TEXT_SSA
                    else -> MimeTypes.TEXT_VTT
                }
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                    .setId(subUrl)
                    .setMimeType(mime)
                    .setLanguage(track.language.ifBlank { "en" })
                    .setLabel(track.label.ifBlank { "Subtitle" })
                    .apply {
                        if (subUrl == selectedSubUrl) setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    }
                    .build()
            }

            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(stream.streamUrl))
                .apply {
                    if (stream.isHls) setMimeType(MimeTypes.APPLICATION_M3U8)
                    if (subConfigs.isNotEmpty()) setSubtitleConfigurations(subConfigs)
                }
                .build()

            player.setMediaSource(mediaSourceFactory.createMediaSource(mediaItem))
            player.prepare()
            player.playWhenReady = true
        }.onFailure { err ->
            playbackError = err.localizedMessage ?: "Failed to prepare stream"
        }
    }

    LaunchedEffect(selectedSubUrl) {
        val targetUrl = selectedSubUrl
        val builder = player.trackSelectionParameters.buildUpon()
        if (targetUrl == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            var matched = false
            for (g in player.currentTracks.groups) {
                if (g.type == C.TRACK_TYPE_TEXT) {
                    for (i in 0 until g.length) {
                        val fmt = g.getTrackFormat(i)
                        if (fmt.id == targetUrl) {
                            builder.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                            matched = true
                            break
                        }
                    }
                }
                if (matched) break
            }
        }
        player.trackSelectionParameters = builder.build()
    }

    // Remote control: focus, media keys, auto-hide and Back
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val rootFocus = remember { FocusRequester() }
    val topBarFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val seekBarFocus = remember { FocusRequester() }
    val bottomPillsFocus = remember { FocusRequester() }
    var swallowed by remember { mutableStateOf<Key?>(null) }
    val sheetOpen = showServerSheet || showSubtitleSheet || showSubtitleStyleSheet || showAspectSheet ||
        showGestureSheet || showQualitySheet || showAudioSheet || showEpisodeGridSheet || showWrongShowDialog
    val seekBy: (Long) -> Unit = { delta ->
        val max = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        player.seekTo((player.currentPosition + delta).coerceIn(0L, max))
        hudText = if (delta > 0) "+10s" else "-10s"
    }
    LaunchedEffect(controlsVisible, isPlaying, isLocked, sheetOpen, interaction) {
        if (controlsVisible && isPlaying && !isLocked && !sheetOpen) {
            delay(5000)
            controlsVisible = false
        }
    }
    LaunchedEffect(controlsVisible, sheetOpen, state.isResolving, state.error, playbackError, isLocked) {
        if (!sheetOpen) {
            delay(80)
            if (!controlsVisible || runCatching { playFocus.requestFocus() }.isFailure) {
                runCatching { rootFocus.requestFocus() }
            }
        }
    }
    BackHandler(enabled = sheetOpen || (isTv && controlsVisible && isPlaying)) {
        if (sheetOpen) {
            showServerSheet = false; showSubtitleSheet = false; showSubtitleStyleSheet = false
            showAspectSheet = false; showGestureSheet = false; showQualitySheet = false
            showAudioSheet = false; showEpisodeGridSheet = false; showWrongShowDialog = false
        } else controlsVisible = false
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                val key = event.key
                if (event.type == KeyEventType.KeyUp) {
                    return@onPreviewKeyEvent (swallowed == key).also { if (it) swallowed = null }
                }
                interaction++
                var used = true
                when {
                    key == Key.MediaPlayPause -> if (player.isPlaying) player.pause() else player.play()
                    key == Key.MediaPlay -> player.play()
                    key == Key.MediaPause -> player.pause()
                    key == Key.MediaFastForward -> seekBy(10_000L)
                    key == Key.MediaRewind -> seekBy(-10_000L)
                    controlsVisible || sheetOpen || state.error || playbackError != null -> used = false
                    key == Key.DirectionLeft && !isLocked -> seekBy(-10_000L)
                    key == Key.DirectionRight && !isLocked -> seekBy(10_000L)
                    key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter ||
                        key == Key.DirectionUp || key == Key.DirectionDown -> controlsVisible = true
                    else -> used = false
                }
                if (used) swallowed = key
                used
            }
            .focusRequester(rootFocus)
            .focusable()
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val gestureModifier = Modifier
            .fillMaxSize()
            .pointerInput(isLocked, gesturesEnabled, doubleTapSeekEnabled, longPress2xEnabled, playbackSpeed) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (isLocked || !gesturesEnabled || !doubleTapSeekEnabled) return@detectTapGestures
                        val zone = offset.x / widthPx
                        when {
                            zone < 0.33f -> {
                                player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                                hudText = "-10s"
                            }
                            zone > 0.67f -> {
                                val max = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                                player.seekTo((player.currentPosition + 10_000L).coerceAtMost(max))
                                hudText = "+10s"
                            }
                            else -> {
                                if (player.isPlaying) {
                                    player.pause()
                                    hudText = "Paused"
                                } else {
                                    player.play()
                                    hudText = "Playing"
                                }
                            }
                        }
                    },
                    onLongPress = {
                        if (isLocked || !gesturesEnabled || !longPress2xEnabled) return@detectTapGestures
                        isLongPressSpeed = true
                        player.setPlaybackSpeed(2.0f)
                        hudText = "2.0x Speed"
                    },
                    onPress = {
                        tryAwaitRelease()
                        if (isLongPressSpeed) {
                            isLongPressSpeed = false
                            player.setPlaybackSpeed(playbackSpeed)
                            hudText = null
                        }
                    }
                )
            }
            .pointerInput(isLocked, gesturesEnabled, swipeSeekEnabled, brightnessGestureEnabled, volumeGestureEnabled) {
                var dragMode = 0 // 0=none, 1=seek, 2=bright, 3=vol
                var startPos = 0L
                var accumX = 0f
                var brightnessVal = activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.01f..1f } ?: 0.5f
                var volumeVal = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)?.toFloat() ?: 5f
                val maxVol = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)

                detectDragGestures(
                    onDragStart = { startOffset ->
                        dragMode = 0
                        startPos = player.currentPosition.coerceAtLeast(0L)
                        accumX = 0f
                        brightnessVal = activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.01f..1f } ?: 0.5f
                        volumeVal = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)?.toFloat() ?: 5f
                    },
                    onDragEnd = {
                        if (dragMode == 1 && durationMs > 0L) {
                            val deltaMs = (accumX / widthPx * 90_000L).toLong()
                            player.seekTo((startPos + deltaMs).coerceIn(0L, durationMs))
                        }
                        dragMode = 0
                    },
                    onDragCancel = { dragMode = 0 },
                    onDrag = { change, dragAmount ->
                        if (isLocked || !gesturesEnabled) return@detectDragGestures
                        change.consume()
                        if (dragMode == 0) {
                            dragMode = if (abs(dragAmount.x) > abs(dragAmount.y) * 1.15f) {
                                if (swipeSeekEnabled) 1 else 0
                            } else {
                                if (change.position.x < widthPx * 0.5f) {
                                    if (brightnessGestureEnabled) 2 else 0
                                } else {
                                    if (volumeGestureEnabled) 3 else 0
                                }
                            }
                        }
                        when (dragMode) {
                            1 -> {
                                accumX += dragAmount.x
                                val deltaSec = (accumX / widthPx * 90f).roundToInt()
                                val target = (startPos + deltaSec * 1000L).coerceIn(0L, durationMs.coerceAtLeast(1L))
                                val sign = if (deltaSec >= 0) "+" else ""
                                hudText = "${formatPlayerTime(target)} (${sign}${deltaSec}s)"
                            }
                            2 -> {
                                brightnessVal = (brightnessVal - dragAmount.y / heightPx).coerceIn(0.02f, 1f)
                                activity?.window?.let { w ->
                                    val lp = w.attributes
                                    lp.screenBrightness = brightnessVal
                                    w.attributes = lp
                                }
                                hudText = "Brightness ${(brightnessVal * 100).roundToInt()}%"
                            }
                            3 -> {
                                volumeVal = (volumeVal - (dragAmount.y / heightPx) * maxVol).coerceIn(0f, maxVol.toFloat())
                                val vInt = volumeVal.roundToInt()
                                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, vInt, 0)
                                hudText = "Volume ${(vInt * 100 / maxVol)}%"
                            }
                        }
                    }
                )
            }

        Box(
            modifier = gestureModifier,
            contentAlignment = Alignment.Center
        ) {
            if (state.stream != null) {
                val videoMod = aspectOption.fixedRatio?.let { ratio ->
                    Modifier.aspectRatio(ratio)
                } ?: Modifier.fillMaxSize()

                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            useController = false
                            this.resizeMode = aspectOption.resizeMode
                            this.player = player
                        }
                    },
                    update = { pv ->
                        pv.player = player
                        pv.resizeMode = aspectOption.resizeMode
                        pv.subtitleView?.apply {
                            setApplyEmbeddedStyles(false)
                            setApplyEmbeddedFontSizes(false)
                            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleFontSizeSp)
                            val clamped = subtitleBottomPadding.coerceIn(0.02f, 0.50f)
                            setBottomPaddingFraction(clamped)
                            pv.post {
                                val shiftY = -(pv.height * (clamped - 0.08f).coerceAtLeast(0f))
                                translationY = shiftY
                            }
                            val bg = when (subtitleBgMode) {
                                0 -> AndroidColor.TRANSPARENT
                                2 -> AndroidColor.BLACK
                                else -> AndroidColor.argb(150, 0, 0, 0)
                            }
                            setStyle(
                                CaptionStyleCompat(
                                    subtitleTextColor,
                                    bg,
                                    AndroidColor.TRANSPARENT,
                                    subtitleEdgeType,
                                    AndroidColor.BLACK,
                                    null
                                )
                            )
                            requestLayout()
                            invalidate()
                        }
                    },
                    modifier = videoMod
                )
            }
        }

        // Gesture HUD Pill
        if (hudText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = hudText.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val nextEpisode = episodes.map { it.number }.filter { it > state.episode }.minOrNull()
        if (!isLocked && !state.isResolving && !state.error && isPlaying && nextEpisode != null && durationMs > 0L && durationMs - currentPosMs < 90_000L) {
            Button(
                onClick = { onSelectEpisode(nextEpisode) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 150.dp).focusRing(RoundedCornerShape(12.dp))
            ) {
                Icon(ZenkaiIcons.Forward10, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_play_episode, nextEpisode), fontWeight = FontWeight.Bold)
            }
        }

        if (isBuffering && !state.isResolving && !state.error && playbackError == null) {
            Box(Modifier.align(Alignment.Center)) { BufferingRing() }
        }

        AnimatedVisibility(
            visible = controlsVisible || state.isResolving || state.error || playbackError != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (!isLocked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .focusProperties { down = playFocus }
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.focusRequester(topBarFocus).focusRing(CircleShape)) {
                            Icon(ZenkaiIcons.Back, contentDescription = stringResource(R.string.action_back), tint = Color.White)
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subMeta = buildString {
                                if (item.kind == MediaKind.SERIES) append("S${state.season} · Ep ${state.episode}")
                                else if (item.kind == MediaKind.ANIME) append("Ep ${state.episode}")
                                val srvLabel = servers.firstOrNull { it.id == state.serverId }?.label
                                if (!srvLabel.isNullOrBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(srvLabel)
                                }
                            }
                            if (subMeta.isNotBlank()) {
                                Text(
                                    text = subMeta,
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (episodes.size > 1) {
                            PlayerPillButton(
                                icon = ZenkaiIcons.Grid,
                                label = stringResource(R.string.label_episodes),
                                onClick = { showEpisodeGridSheet = true }
                            )
                            Spacer(Modifier.width(6.dp))
                        }

                        IconButton(onClick = { showAspectSheet = true }, modifier = Modifier.focusRing(CircleShape)) {
                            Icon(ZenkaiIcons.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                        }

                        IconButton(onClick = { isLocked = true }, modifier = Modifier.focusRing(CircleShape)) {
                            Icon(ZenkaiIcons.LockOpen, contentDescription = "Lock", tint = Color.White)
                        }
                    }
                } else {
                    IconButton(
                        onClick = { isLocked = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .focusRequester(playFocus)
                            .focusRing(CircleShape)
                            .padding(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(ZenkaiIcons.Lock, contentDescription = "Unlock", tint = Color.White)
                    }
                }

                when {
                    state.isResolving -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BufferingRing()
                            if (state.isResolving) {
                                Text(stringResource(R.string.loading_stream), color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                    state.error || playbackError != null -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = playbackError ?: stringResource(R.string.error_stream),
                                color = Color.White,
                                fontSize = 14.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onRetry,
                                    modifier = Modifier.focusRequester(playFocus).focusRing(RoundedCornerShape(12.dp)),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                                ) {
                                    Text(stringResource(R.string.action_retry), fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { showServerSheet = true },
                                    modifier = Modifier.focusRing(RoundedCornerShape(12.dp)),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.2f), contentColor = Color.White)
                                ) {
                                    Text(stringResource(R.string.label_servers))
                                }
                            }
                        }
                    }
                    !isLocked && state.stream != null -> {
                        val curIdx = episodes.indexOfFirst { it.number == state.episode }
                        val prevEp = if (curIdx > 0) episodes[curIdx - 1] else null
                        val nextEp = if (curIdx >= 0 && curIdx + 1 < episodes.size) episodes[curIdx + 1] else null

                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .focusProperties {
                                    up = topBarFocus
                                    down = seekBarFocus
                                },
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (prevEp != null) {
                                IconButton(
                                    onClick = { onSelectEpisode(prevEp.number) },
                                    modifier = Modifier
                                        .focusRing(CircleShape)
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                ) {
                                    Icon(ZenkaiIcons.SkipPrevious, contentDescription = "Previous Episode", tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }

                            IconButton(
                                onClick = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) },
                                modifier = Modifier
                                    .focusRing(CircleShape)
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                            ) {
                                Icon(ZenkaiIcons.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(28.dp))
                            }

                            IconButton(
                                onClick = { if (player.isPlaying) player.pause() else player.play() },
                                modifier = Modifier
                                    .focusRequester(playFocus)
                                    .focusRing(CircleShape)
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) ZenkaiIcons.Pause else ZenkaiIcons.Play,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.Black,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    val max = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                                    player.seekTo((player.currentPosition + 10_000L).coerceAtMost(max))
                                },
                                modifier = Modifier
                                    .focusRing(CircleShape)
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                            ) {
                                Icon(ZenkaiIcons.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(28.dp))
                            }

                            if (nextEp != null) {
                                IconButton(
                                    onClick = { onSelectEpisode(nextEp.number) },
                                    modifier = Modifier
                                        .focusRing(CircleShape)
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                ) {
                                    Icon(ZenkaiIcons.SkipNext, contentDescription = "Next Episode", tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }
                        }
                    }
                }

                val introStart = state.stream?.introStartMs
                val introEnd = state.stream?.introEndMs
                if (!isLocked && introStart != null && introEnd != null && currentPosMs in introStart..introEnd) {
                    Button(
                        onClick = { player.seekTo(introEnd) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 18.dp, bottom = 96.dp)
                            .focusRing(RoundedCornerShape(12.dp))
                    ) {
                        Text(stringResource(R.string.action_skip_intro), fontWeight = FontWeight.Bold)
                    }
                }

                if (!isLocked) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = formatPlayerTime(if (isSeeking) seekSliderPos.toLong() else currentPosMs),
                                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (durationMs > 0L) "-" + formatPlayerTime((durationMs - currentPosMs).coerceAtLeast(0L)) else "--:--",
                                color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp
                            )
                        }
                        SeekBar(
                            value = if (isSeeking) seekSliderPos else currentPosMs.toFloat(),
                            max = durationMs.toFloat().coerceAtLeast(1f),
                            onChange = { if (durationMs > 0L) { isSeeking = true; seekSliderPos = it; interaction++ } },
                            onDone = { if (durationMs > 0L) player.seekTo(seekSliderPos.toLong()); isSeeking = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(seekBarFocus)
                                .focusRing(RoundedCornerShape(12.dp))
                                .onPreviewKeyEvent {
                                    when (it.key) {
                                        Key.DirectionLeft -> {
                                            if (it.type == KeyEventType.KeyDown) seekBy(-10_000L)
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            if (it.type == KeyEventType.KeyDown) seekBy(10_000L)
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            if (it.type == KeyEventType.KeyDown) runCatching { bottomPillsFocus.requestFocus() }
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            if (it.type == KeyEventType.KeyDown) runCatching { playFocus.requestFocus() }
                                            true
                                        }
                                        else -> false
                                    }
                                }
                        )

                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .focusProperties { up = seekBarFocus },
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "srv") {
                                PlayerPillButton(
                                    icon = ZenkaiIcons.Servers,
                                    label = servers.firstOrNull { it.id == state.serverId }?.label
                                        ?: stringResource(R.string.label_servers),
                                    onClick = { showServerSheet = true },
                                    modifier = Modifier.focusRequester(bottomPillsFocus)
                                )
                            }
                            if (videoQualities.isNotEmpty()) {
                                item(key = "qual") {
                                    val activeQ = videoQualities.firstOrNull { it.isSelected }?.label ?: "Auto"
                                    PlayerPillButton(
                                        icon = ZenkaiIcons.Quality,
                                        label = activeQ,
                                        onClick = { showQualitySheet = true }
                                    )
                                }
                            }
                            if (audioTracks.isNotEmpty() || item.kind == MediaKind.ANIME) {
                                item(key = "aud") {
                                    PlayerPillButton(
                                        icon = ZenkaiIcons.Audio,
                                        label = stringResource(R.string.label_audio),
                                        onClick = { showAudioSheet = true }
                                    )
                                }
                            }
                            if (state.stream?.subtitles?.isNotEmpty() == true) {
                                item(key = "sub") {
                                    PlayerPillButton(
                                        icon = ZenkaiIcons.Subtitles,
                                        label = stringResource(R.string.label_subtitles),
                                        onClick = { showSubtitleSheet = true }
                                    )
                                }
                            }
                            item(key = "sub_style") {
                                PlayerPillButton(
                                    icon = ZenkaiIcons.Subtitles,
                                    label = "Sub Style",
                                    onClick = { showSubtitleStyleSheet = true }
                                )
                            }
                            item(key = "aspect") {
                                PlayerPillButton(
                                    icon = ZenkaiIcons.AspectRatio,
                                    label = aspectOption.label,
                                    onClick = { showAspectSheet = true }
                                )
                            }
                            item(key = "gestures") {
                                PlayerPillButton(
                                    icon = ZenkaiIcons.Settings,
                                    label = "Gestures",
                                    onClick = { showGestureSheet = true }
                                )
                            }
                            item(key = "spd") {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                        .clickable {
                                            playbackSpeed = when (playbackSpeed) {
                                                1.0f -> 1.25f
                                                1.25f -> 1.5f
                                                1.5f -> 2.0f
                                                else -> 1.0f
                                            }
                                            player.setPlaybackSpeed(playbackSpeed)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "${playbackSpeed}x",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showServerSheet) {
        PlayerModalOverlay(title = stringResource(R.string.label_servers), onDismiss = { showServerSheet = false }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                servers.forEach { srv ->
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                        selected = srv.id == state.serverId,
                        onClick = { showServerSheet = false; onSelectServer(srv.id) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(srv.label, maxLines = 1) }
                    )
                }
            }
        }
    }

    if (showQualitySheet) {
        PlayerModalOverlay(title = "Video Quality", onDismiss = { showQualitySheet = false }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                    selected = videoQualities.none { it.isSelected },
                    onClick = {
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO).build()
                        onUpdatePrefs { it.copy(preferredQuality = "") }
                        showQualitySheet = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Auto") }
                )
                videoQualities.forEach { opt ->
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                        selected = opt.isSelected,
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon().setOverrideForType(TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex)).build()
                            onUpdatePrefs { it.copy(preferredQuality = opt.label) }
                            showQualitySheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(opt.label) }
                    )
                }
            }
        }
    }

    if (showAudioSheet) {
        PlayerModalOverlay(title = stringResource(R.string.label_audio), onDismiss = { showAudioSheet = false }) {
            if (item.kind == MediaKind.ANIME) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), selected = !state.isDub, onClick = { showAudioSheet = false; onToggleDub(false) }, shape = RoundedCornerShape(12.dp), label = { Text(stringResource(R.string.label_sub)) })
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), selected = state.isDub, onClick = { showAudioSheet = false; onToggleDub(true) }, shape = RoundedCornerShape(12.dp), label = { Text(stringResource(R.string.label_dub)) })
                }
            }
            if (audioTracks.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    audioTracks.forEach { opt ->
                        FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                            selected = opt.isSelected,
                            onClick = {
                                player.trackSelectionParameters = player.trackSelectionParameters
                                    .buildUpon().setOverrideForType(TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex)).build()
                                showAudioSheet = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(opt.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        }
    }

    if (showSubtitleSheet) {
        val subs = state.stream?.subtitles.orEmpty()
        val grouped = remember(subs) { subs.groupBy { normalizeSubtitleGroup(it.label, it.language) } }
        var expandedLang by remember(subs) {
            val active = subs.firstOrNull { it.url == selectedSubUrl }
            mutableStateOf(active?.let { normalizeSubtitleGroup(it.label, it.language) } ?: grouped.keys.firstOrNull())
        }
        PlayerModalOverlay(title = stringResource(R.string.label_subtitles), onDismiss = { showSubtitleSheet = false }) {
            if (subtitleStatus.isNotBlank()) {
                Text(
                    text = subtitleStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (subtitleStatus.contains("fail", true) || subtitleStatus.contains("error", true))
                        MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                    selected = selectedSubUrl == null,
                    onClick = {
                        selectedSubUrl = null
                        onUpdatePrefs { it.copy(preferredSubtitleLang = "") }
                        showSubtitleSheet = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.label_off), maxLines = 1) }
                )
                grouped.forEach { (langName, tracks) ->
                    val isActiveGroup = tracks.any { it.url == selectedSubUrl }
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                        selected = isActiveGroup || expandedLang == langName,
                        onClick = {
                            onUpdatePrefs { it.copy(preferredSubtitleLang = langName) }
                            if (tracks.size == 1) {
                                selectedSubUrl = tracks.first().url
                                showSubtitleSheet = false
                            } else {
                                expandedLang = langName
                                if (!isActiveGroup) selectedSubUrl = tracks.first().url
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        label = {
                            Text(
                                text = if (tracks.size > 1) "$langName (${tracks.size})" else langName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
            val activeTracks = expandedLang?.let { grouped[it] }.orEmpty()
            if (activeTracks.size > 1) {
                Text("$expandedLang tracks", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeTracks.forEachIndexed { idx, sub ->
                        FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                            selected = selectedSubUrl == sub.url,
                            onClick = { selectedSubUrl = sub.url; showSubtitleSheet = false },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text("$expandedLang #${idx + 1}", maxLines = 1) }
                        )
                    }
                }
            }
        }
    }

    if (showSubtitleStyleSheet) {
        PlayerModalOverlay(title = "Subtitle Style", onDismiss = { showSubtitleStyleSheet = false }) {
            Text("Font Size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(14f to "Small", 18f to "Medium", 22f to "Large", 26f to "XL", 30f to "Huge").forEach { (sp, lbl) ->
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), selected = subtitleFontSizeSp == sp, onClick = { subtitleFontSizeSp = sp; onUpdatePrefs { it.copy(subtitleFontSizeSp = sp) } }, shape = RoundedCornerShape(12.dp), label = { Text(lbl) })
                }
            }
            Text(
                text = "Placing (Bottom -> Center): ${(subtitleBottomPadding * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = subtitleBottomPadding.coerceIn(0.02f, 0.48f),
                onValueChange = { pct ->
                    subtitleBottomPadding = pct
                },
                onValueChangeFinished = {
                    onUpdatePrefs { it.copy(subtitleBottomPadding = subtitleBottomPadding) }
                },
                valueRange = 0.02f..0.48f,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Text Color", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    AndroidColor.WHITE to "White",
                    AndroidColor.YELLOW to "Yellow",
                    AndroidColor.CYAN to "Cyan",
                    AndroidColor.LTGRAY to "Light Gray"
                ).forEach { (col, lbl) ->
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), selected = subtitleTextColor == col, onClick = { subtitleTextColor = col; onUpdatePrefs { it.copy(subtitleTextColor = col) } }, shape = RoundedCornerShape(12.dp), label = { Text(lbl) })
                }
            }
            Text("Edge Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE to "Outline",
                    CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW to "Shadow",
                    CaptionStyleCompat.EDGE_TYPE_RAISED to "Raised",
                    CaptionStyleCompat.EDGE_TYPE_NONE to "None"
                ).forEach { (edge, lbl) ->
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), selected = subtitleEdgeType == edge, onClick = { subtitleEdgeType = edge; onUpdatePrefs { it.copy(subtitleEdgeType = edge) } }, shape = RoundedCornerShape(12.dp), label = { Text(lbl) })
                }
            }
            Text("Background", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "None", 1 to "Dim", 2 to "Black").forEach { (mode, lbl) ->
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), selected = subtitleBgMode == mode, onClick = { subtitleBgMode = mode; onUpdatePrefs { it.copy(subtitleBgMode = mode) } }, shape = RoundedCornerShape(12.dp), label = { Text(lbl) })
                }
            }
        }
    }

    if (showAspectSheet) {
        PlayerModalOverlay(title = "Aspect Ratio", onDismiss = { showAspectSheet = false }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectOption.entries.forEach { opt ->
                    FilterChip(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                        selected = aspectOption == opt,
                        onClick = {
                            aspectOption = opt
                            onUpdatePrefs { it.copy(aspectOption = opt.name) }
                            showAspectSheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(opt.label) }
                    )
                }
            }
        }
    }

    if (showGestureSheet) {
        PlayerModalOverlay(title = "Player Gestures", onDismiss = { showGestureSheet = false }) {
            GestureToggleRow("Enable All Gestures", gesturesEnabled) { v -> gesturesEnabled = v; onUpdatePrefs { it.copy(gesturesEnabled = v) } }
            GestureToggleRow("Double-Tap Seek (±10s / Play)", doubleTapSeekEnabled) { v -> doubleTapSeekEnabled = v; onUpdatePrefs { it.copy(doubleTapSeek = v) } }
            GestureToggleRow("Horizontal Swipe to Seek", swipeSeekEnabled) { v -> swipeSeekEnabled = v; onUpdatePrefs { it.copy(swipeSeek = v) } }
            GestureToggleRow("Left Swipe Brightness", brightnessGestureEnabled) { v -> brightnessGestureEnabled = v; onUpdatePrefs { it.copy(brightnessGesture = v) } }
            GestureToggleRow("Right Swipe Volume", volumeGestureEnabled) { v -> volumeGestureEnabled = v; onUpdatePrefs { it.copy(volumeGesture = v) } }
            GestureToggleRow("Long-Press 2.0x Speed", longPress2xEnabled) { v -> longPress2xEnabled = v; onUpdatePrefs { it.copy(longPress2x = v) } }
        }
    }

    if (showEpisodeGridSheet) {
        val totalEps = episodes.size
        val chunkCount = ((totalEps + 24) / 25).coerceAtLeast(1)
        var selectedChunk by remember(totalEps) {
            val curIdx = episodes.indexOfFirst { it.number == state.episode }.coerceAtLeast(0)
            mutableIntStateOf(curIdx / 25)
        }
        var showRangeMenu by remember { mutableStateOf(false) }
        val visibleEpisodes = if (totalEps > 25) {
            val startIdx = (selectedChunk * 25).coerceAtMost((totalEps - 1).coerceAtLeast(0))
            val endIdx = (startIdx + 25).coerceAtMost(totalEps)
            episodes.subList(startIdx, endIdx)
        } else episodes

        PlayerModalOverlay(
            title = stringResource(R.string.label_episodes),
            onDismiss = { showEpisodeGridSheet = false },
            scrollable = false,
            headerTrailing = {
                if (totalEps > 25) {
                    Box {
                        val sN = episodes.getOrNull(selectedChunk * 25)?.number ?: (selectedChunk * 25 + 1)
                        val eN = episodes.getOrNull(((selectedChunk + 1) * 25 - 1).coerceAtMost(totalEps - 1))?.number ?: totalEps
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
                                .clickable { showRangeMenu = true }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("$sN–$eN ▾", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                        DropdownMenu(expanded = showRangeMenu, onDismissRequest = { showRangeMenu = false }) {
                            for (c in 0 until chunkCount) {
                                val cStart = episodes.getOrNull(c * 25)?.number ?: (c * 25 + 1)
                                val cEnd = episodes.getOrNull(((c + 1) * 25 - 1).coerceAtMost(totalEps - 1))?.number ?: totalEps
                                DropdownMenuItem(text = { Text("$cStart–$cEnd") }, onClick = { selectedChunk = c; showRangeMenu = false })
                            }
                        }
                    }
                }
            }
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                modifier = Modifier.heightIn(max = 260.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleEpisodes, key = { it.number }) { ep ->
                    val active = ep.number == state.episode
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable { showEpisodeGridSheet = false; onSelectEpisode(ep.number) }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (ep.stillUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.25f))
                            ) {
                                AsyncImage(
                                    model = ep.stillUrl,
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Text(
                            text = "Ep ${ep.number} · ${ep.title}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showWrongShowDialog) {
        AlertDialog(
            onDismissRequest = { showWrongShowDialog = false },
            title = { Text("Wrong Show / Manual Search") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the exact title to search on ${servers.firstOrNull { it.id == state.serverId }?.label ?: "this server"}:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = wrongShowInput,
                        onValueChange = { wrongShowInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), 
                    onClick = {
                        val q = wrongShowInput.trim()
                        if (q.isNotBlank()) {
                            showWrongShowDialog = false
                            onWrongShow(q)
                        }
                    }
                ) { Text("Search & Play") }
            },
            dismissButton = {
                TextButton(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), onClick = { showWrongShowDialog = false }) { Text(stringResource(R.string.action_back)) }
            }
        )
    }
}

@kotlin.OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun PlayerModalOverlay(
    title: String,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    headerTrailing: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val dialogFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { dialogFocus.requestFocus() } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss)
            .padding(12.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .focusRequester(dialogFocus)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (headerTrailing != null) headerTrailing()
                        IconButton(onClick = onDismiss, modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground).size(32.dp)) {
                            Icon(ZenkaiIcons.Close, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                }
                Column(
                    modifier = if (scrollable) {
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun GestureToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun PlayerPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .focusRing(RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun normalizeSubtitleGroup(label: String, lang: String): String {
    val combined = "$lang $label".lowercase()
    return when {
        combined.contains("hindi") || Regex("""\bhin\b""").containsMatchIn(combined) -> "Hindi"
        combined.contains("english") || Regex("""\b(?:eng|en)\b""").containsMatchIn(combined) || combined.contains(".en.") -> "English"
        combined.contains("spanish") || combined.contains("español") || Regex("""\b(?:spa|es)\b""").containsMatchIn(combined) -> "Spanish"
        combined.contains("french") || combined.contains("français") || Regex("""\b(?:fre|fra|fr)\b""").containsMatchIn(combined) -> "French"
        combined.contains("japanese") || Regex("""\b(?:jpn|ja)\b""").containsMatchIn(combined) -> "Japanese"
        combined.contains("arabic") || Regex("""\b(?:ara|ar)\b""").containsMatchIn(combined) -> "Arabic"
        combined.contains("portuguese") || Regex("""\b(?:por|pob|pt)\b""").containsMatchIn(combined) -> "Portuguese"
        combined.contains("indonesian") || Regex("""\b(?:ind|id)\b""").containsMatchIn(combined) -> "Indonesian"
        combined.contains("german") || Regex("""\b(?:deu|ger|de)\b""").containsMatchIn(combined) -> "German"
        combined.contains("korean") || Regex("""\b(?:kor|ko)\b""").containsMatchIn(combined) -> "Korean"
        combined.endsWith(".srt") || combined.endsWith(".vtt") -> "English"
        else -> label.trim().ifBlank { "English" }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
