@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.nyyrox.aniverse.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.ui.AspectRatioFrameLayout

/**
 * Right-hand frosted slide-in settings drawer matching PlayerScreen (3).kt,
 * wired directly to Zenkai's real ExoPlayer instance and callbacks.
 */
@Composable
fun CineMochySettingsDrawer(
    visible: Boolean,
    player: Player?,
    playbackSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    resizeMode: Int,
    onResizeModeChange: (Int) -> Unit,
    sleepTimerMinutes: Int,
    onSleepTimerChange: (Int) -> Unit,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    gestures: PlayerGestureSettings,
    onGesturesChange: (PlayerGestureSettings) -> Unit,
    upscaleLevel: UpscaleLevel = UpscaleLevel.OFF,
    onUpscaleChange: (UpscaleLevel) -> Unit = {},
    hdrSurfaceEnabled: Boolean = false,
    useHdrSurfaceActive: Boolean = false,
    onToggleHdrSurface: (Boolean) -> Unit = {},
    streamPlaybackInfo: StreamPlaybackInfo = StreamPlaybackInfo(),
    initialPage: String = "",
    externalQualityTracks: List<CinePlayerQualityOption> = emptyList(),
    isAutoQuality: Boolean = true,
    onSelectAutoQuality: (() -> Unit)? = null,
    onSelectQualityTrack: ((CinePlayerQualityOption) -> Unit)? = null,
    onVideoQualityHeightSelected: ((Int) -> Unit)? = null,
    availableServers: List<com.nyyrox.aniverse.data.extractor.StreamServerOption> = emptyList(),
    currentServerName: String = "",
    onSelectServer: ((com.nyyrox.aniverse.data.extractor.StreamServerOption) -> Unit)? = null,
    onOpenCaptions: () -> Unit,
    onOpenCaptionStyle: () -> Unit,
    onOpenServersAndAudio: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var page by remember(visible, initialPage) { mutableStateOf(initialPage) }
    var trackRev by remember { mutableIntStateOf(0) }

    BackHandler(enabled = visible) {
        if (page.isNotEmpty()) page = "" else onDismiss()
    }

    if (!visible) return
    val aspectOptions = remember {
        listOf(
            "Fit" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
            "Crop" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            "Stretch" to AspectRatioFrameLayout.RESIZE_MODE_FILL
        )
    }
    val currentAspectLabel = aspectOptions.firstOrNull { it.second == resizeMode }?.first ?: "Fit"

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ApplyCineDialogBlurAndInsets(blurRadiusPx = 14)
        Box(modifier = modifier.fillMaxSize()) {
        // Scrim tap closes drawer
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(12.dp)
                    .width(320.dp)
                    .wrapContentHeight()
                    .heightIn(max = 560.dp)
                    .animateContentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xF0141416))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (page.isNotEmpty()) {
                        MochyPlayerIconBtn(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            label = "Back",
                            size = 44
                        ) { page = "" }
                    }
                    Text(
                        text = page.ifEmpty { "Settings" },
                        modifier = Modifier.weight(1f).padding(start = 10.dp),
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    MochyPlayerIconBtn(
                        icon = Icons.Rounded.Close,
                        label = "Close",
                        size = 44,
                        tilt = 90f
                    ) { onDismiss() }
                }

                AnimatedContent(
                    targetState = page,
                    label = "mochySettingsPage",
                    transitionSpec = {
                        val dir = if (targetState.isEmpty()) -1 else 1
                        (slideInHorizontally { it * dir / 3 } + fadeIn()) togetherWith fadeOut()
                    }
                ) { p ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        when (p) {
                            "" -> {
                                val qualitySummary = if (externalQualityTracks.size > 1) {
                                    if (isAutoQuality) {
                                        val activeLabel = externalQualityTracks.firstOrNull { it.isSelected }?.label
                                            ?: player?.videoSize?.height?.takeIf { it > 0 }?.let { "${it}p" }
                                        if (!activeLabel.isNullOrBlank()) "Auto ($activeLabel)" else "Auto"
                                    } else {
                                        externalQualityTracks.firstOrNull { it.isSelected }?.label ?: "Auto"
                                    }
                                } else {
                                    player?.let { selectedTrackLabel(it, C.TRACK_TYPE_VIDEO, trackRev) } ?: "Auto"
                                }
                                MochyDrawerItem(
                                    label = "Quality",
                                    icon = Icons.Rounded.HighQuality,
                                    value = qualitySummary
                                ) { page = "Quality" }
                                MochyDrawerItem(
                                    label = "Audio",
                                    icon = Icons.Rounded.Audiotrack,
                                    value = player?.let { selectedTrackLabel(it, C.TRACK_TYPE_AUDIO, trackRev) } ?: "Auto"
                                ) { page = "Audio" }
                                MochyDrawerItem(
                                    label = "Subtitles",
                                    icon = Icons.Rounded.Subtitles,
                                    value = player?.let { selectedTrackLabel(it, C.TRACK_TYPE_TEXT, trackRev) } ?: "Off"
                                ) { page = "Subtitles" }
                                MochyDrawerItem(
                                    label = "Caption style",
                                    icon = Icons.Rounded.Palette
                                ) {
                                    onDismiss()
                                    onOpenCaptionStyle()
                                }
                                MochyDrawerItem(
                                    label = "Speed",
                                    icon = Icons.Rounded.Speed,
                                    value = "${playbackSpeed}×"
                                ) { page = "Speed" }
                                MochyDrawerItem(
                                    label = "Aspect ratio",
                                    icon = Icons.Rounded.AspectRatio,
                                    value = currentAspectLabel
                                ) { page = "Aspect ratio" }
                                MochyDrawerItem(
                                    label = "Sleep timer",
                                    icon = Icons.Rounded.Bedtime,
                                    value = if (sleepTimerMinutes <= 0) "Off" else "$sleepTimerMinutes min"
                                ) { page = "Sleep timer" }
                                if (player != null) {
                                    val loopOn = player.repeatMode == Player.REPEAT_MODE_ONE
                                    MochyDrawerItem(
                                        label = "Loop",
                                        icon = Icons.Rounded.Repeat,
                                        value = if (loopOn) "On" else "Off"
                                    ) {
                                        player.repeatMode = if (loopOn) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
                                        trackRev++
                                    }
                                }
                                MochyDrawerItem(
                                    label = "Gestures",
                                    icon = Icons.Rounded.TouchApp,
                                    value = if (gestures.masterEnabled) "On" else "Off"
                                ) { page = "Gestures" }
                                MochyDrawerItem(
                                    label = "Upscaler",
                                    icon = Icons.Rounded.AutoAwesome,
                                    value = upscaleLevel.label
                                ) { page = "Upscaler" }
                                MochyDrawerItem(
                                    label = "HDR Surface",
                                    icon = Icons.Rounded.HdrOn,
                                    value = if (hdrSurfaceEnabled) "On" else "Off"
                                ) { page = "HDR Surface" }
                                MochyDrawerItem(
                                    label = "Video & Audio Info",
                                    icon = Icons.Rounded.Analytics,
                                    value = if (streamPlaybackInfo.height > 0) "${streamPlaybackInfo.height}p" else "Stats"
                                ) { page = "Video & Audio Info" }
                                MochyDrawerItem(
                                    label = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                                    icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen
                                ) {
                                    onDismiss()
                                    onToggleFullscreen()
                                }
                                MochyDrawerItem(
                                    label = "Server & audio",
                                    icon = Icons.Rounded.Dns,
                                    value = currentServerName.ifBlank { "Auto" }
                                ) {
                                    if (availableServers.isNotEmpty() && onSelectServer != null) {
                                        page = "Server"
                                    } else {
                                        onDismiss()
                                        onOpenServersAndAudio()
                                    }
                                }
                            }

                            "Speed" -> {
                                listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { sp ->
                                    MochyDrawerItem(
                                        label = "${sp}×",
                                        selected = sp == playbackSpeed
                                    ) { onSpeedChange(sp) }
                                }
                            }

                            "Aspect ratio" -> {
                                aspectOptions.forEach { (lbl, mode) ->
                                    MochyDrawerItem(
                                        label = lbl,
                                        selected = mode == resizeMode
                                    ) { onResizeModeChange(mode) }
                                }
                            }

                            "Sleep timer" -> {
                                listOf(0, 15, 30, 45, 60).forEach { mins ->
                                    MochyDrawerItem(
                                        label = if (mins == 0) "Off" else "$mins min",
                                        selected = mins == sleepTimerMinutes
                                    ) { onSleepTimerChange(mins) }
                                }
                            }

                            "Quality" -> {
                                val hlsVideoTrackCount = player?.currentTracks?.groups
                                    ?.filter { it.type == C.TRACK_TYPE_VIDEO }
                                    ?.sumOf { g -> (0 until g.length).count { g.isTrackSupported(it) } } ?: 0
                                if (player != null && hlsVideoTrackCount > 1) {
                                    MochyTrackList(player, C.TRACK_TYPE_VIDEO, trackRev) { pickedH ->
                                        trackRev++
                                        if (pickedH != null) onVideoQualityHeightSelected?.invoke(pickedH)
                                        onDismiss()
                                    }
                                } else if (externalQualityTracks.size > 1) {
                                    MochyDrawerItem(
                                        label = "Auto",
                                        selected = isAutoQuality
                                    ) {
                                        onSelectAutoQuality?.invoke()
                                        onDismiss()
                                    }
                                    externalQualityTracks.forEach { opt ->
                                        MochyDrawerItem(
                                            label = opt.label,
                                            selected = !isAutoQuality && opt.isSelected
                                        ) {
                                            onSelectQualityTrack?.invoke(opt)
                                            onDismiss()
                                        }
                                    }
                                } else if (player != null) {
                                    MochyTrackList(player, C.TRACK_TYPE_VIDEO, trackRev) { pickedH ->
                                        trackRev++
                                        if (pickedH != null) onVideoQualityHeightSelected?.invoke(pickedH)
                                        onDismiss()
                                    }
                                } else if (externalQualityTracks.isNotEmpty()) {
                                    externalQualityTracks.forEach { opt ->
                                        MochyDrawerItem(
                                            label = opt.label,
                                            selected = opt.isSelected
                                        ) {
                                            onSelectQualityTrack?.invoke(opt)
                                            onDismiss()
                                        }
                                    }
                                }
                            }

                            "Audio" -> {
                                if (player != null) {
                                    MochyTrackList(player, C.TRACK_TYPE_AUDIO, trackRev) { trackRev++ }
                                }
                                MochyDrawerItem(
                                    label = "Audio & Subtitles sheet",
                                    icon = Icons.Rounded.Subtitles
                                ) {
                                    onDismiss()
                                    onOpenServersAndAudio()
                                }
                            }

                            "Subtitles" -> {
                                if (player != null) {
                                    MochyTrackList(player, C.TRACK_TYPE_TEXT, trackRev) { trackRev++ }
                                }
                                MochyDrawerItem(
                                    label = "Online subtitles & search",
                                    icon = Icons.Rounded.Subtitles
                                ) {
                                    onDismiss()
                                    onOpenCaptions()
                                }
                                MochyDrawerItem(
                                    label = "Caption style & presets",
                                    icon = Icons.Rounded.Palette
                                ) {
                                    onDismiss()
                                    onOpenCaptionStyle()
                                }
                            }

                            "Server" -> {
                                availableServers.forEach { srv ->
                                    MochyDrawerItem(
                                        label = srv.serverName,
                                        selected = srv.serverName.equals(currentServerName, ignoreCase = true)
                                    ) {
                                        onSelectServer?.invoke(srv)
                                        onDismiss()
                                    }
                                }
                                MochyDrawerItem(
                                    label = "Audio & Subtitles sheet",
                                    icon = Icons.Rounded.Audiotrack
                                ) {
                                    onDismiss()
                                    onOpenServersAndAudio()
                                }
                            }

                            "Gestures" -> {
                                MochyGestureToggleRow(
                                    label = "Enable gestures",
                                    checked = gestures.masterEnabled,
                                    onCheckedChange = { onGesturesChange(gestures.copy(masterEnabled = it)) }
                                )
                                val subEnabled = gestures.masterEnabled
                                MochyGestureToggleRow(
                                    label = "Volume swipe",
                                    checked = gestures.volumeEnabled,
                                    enabled = subEnabled,
                                    onCheckedChange = { onGesturesChange(gestures.copy(volumeEnabled = it)) }
                                )
                                MochyGestureToggleRow(
                                    label = "Brightness swipe",
                                    checked = gestures.brightnessEnabled,
                                    enabled = subEnabled,
                                    onCheckedChange = { onGesturesChange(gestures.copy(brightnessEnabled = it)) }
                                )
                                MochyGestureToggleRow(
                                    label = "Horizontal swipe seek",
                                    checked = gestures.swipeSeekEnabled,
                                    enabled = subEnabled,
                                    onCheckedChange = { onGesturesChange(gestures.copy(swipeSeekEnabled = it)) }
                                )
                                MochyGestureToggleRow(
                                    label = "Hold for 2× speed",
                                    checked = gestures.holdTo2xEnabled,
                                    enabled = subEnabled,
                                    onCheckedChange = { onGesturesChange(gestures.copy(holdTo2xEnabled = it)) }
                                )
                                MochyGestureToggleRow(
                                    label = "Double-tap ±10s",
                                    checked = gestures.doubleTapSeekEnabled,
                                    enabled = subEnabled,
                                    onCheckedChange = { onGesturesChange(gestures.copy(doubleTapSeekEnabled = it)) }
                                )
                                MochyGestureToggleRow(
                                    label = "Pinch to zoom",
                                    checked = gestures.pinchToZoomEnabled,
                                    enabled = subEnabled,
                                    onCheckedChange = { onGesturesChange(gestures.copy(pinchToZoomEnabled = it)) }
                                )
                            }

                            "Upscaler" -> {
                                UpscaleLevel.entries.forEach { lvl ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onUpscaleChange(lvl) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = lvl.label,
                                                modifier = Modifier.weight(1f),
                                                color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = if (lvl == upscaleLevel) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (lvl == upscaleLevel) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = lvl.desc,
                                            color = Color(0xFF9A9AA0),
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            "HDR Surface" -> {
                                MochyGestureToggleRow(
                                    label = "Hardware HDR Surface",
                                    checked = hdrSurfaceEnabled,
                                    onCheckedChange = onToggleHdrSurface
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF1C1C1F))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (useHdrSurfaceActive) "Active: SurfaceView HDR" else "Active: TextureView Shader",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (upscaleLevel != UpscaleLevel.OFF) {
                                            "Upscaler (${upscaleLevel.label}) is active and uses TextureView. Set Upscaler to Normal to enable Hardware HDR Surface."
                                        } else {
                                            "Uses hardware SurfaceView for HDR10/HLG tone mapping and lower battery draw."
                                        },
                                        color = Color(0xFF9A9AA0),
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            "Video & Audio Info" -> {
                                MochyStreamStatsPage(
                                    player = player,
                                    info = streamPlaybackInfo
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun MochyPlayerIconBtn(
    icon: ImageVector,
    label: String,
    size: Int = 48,
    tilt: Float = 0f,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.78f else 1f, spring(dampingRatio = 0.45f), label = "mpScale")
    val angle by animateFloatAsState(if (pressed) tilt else 0f, spring(dampingRatio = 0.45f), label = "mpTilt")
    IconButton(onClick = onClick, modifier = Modifier.size(size.dp), interactionSource = source) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier
                .size((size * 0.56f).dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = angle
                }
        )
    }
}

@Composable
private fun MochyDrawerItem(
    label: String,
    icon: ImageVector? = null,
    value: String = "",
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.let {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.padding(end = 14.dp).size(22.dp)
            )
        }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (value.isNotBlank()) {
            Text(
                text = value,
                color = Color(0xFF9A9AA0),
                fontSize = 13.sp,
                maxLines = 1,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
        } else if (icon != null) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0xFF77777D), modifier = Modifier.size(18.dp))
        }
    }
}

private fun mochyTrackLabel(f: Format, type: Int, index: Int): String =
    if (type == C.TRACK_TYPE_VIDEO && (f.height > 0 || f.width > 0)) {
        when {
            f.width >= 3800 || f.height >= 2100 -> "4K"
            f.width >= 2500 || f.height >= 1400 -> "1440p"
            f.width >= 1900 || f.height >= 1000 -> "1080p"
            f.width >= 1260 || f.height >= 700 -> "720p"
            f.width >= 840 || f.height >= 460 -> "480p"
            f.height > 0 -> "${f.height}p"
            else -> "${f.width}w"
        }
    } else f.label?.takeIf { it.isNotBlank() } ?: f.language?.takeIf { it.isNotBlank() } ?: "Track ${index + 1}"

private fun selectedTrackLabel(player: Player, type: Int, @Suppress("UNUSED_PARAMETER") rev: Int): String {
    val params = player.trackSelectionParameters
    if (type in params.disabledTrackTypes) return "Off"
    val override = params.overrides.values.firstOrNull { it.type == type }
    if (override == null) {
        if (type == C.TRACK_TYPE_VIDEO) {
            val h = player.videoSize.height
            if (h > 0) return "Auto (${h}p)"
        }
        return "Auto"
    }
    val i = override.trackIndices.firstOrNull() ?: return "Auto"
    return mochyTrackLabel(override.mediaTrackGroup.getFormat(i), type, i)
}

@Composable
private fun MochyTrackList(player: Player, type: Int, @Suppress("UNUSED_PARAMETER") rev: Int, onPicked: (Int?) -> Unit) {
    val params = player.trackSelectionParameters
    val off = type in params.disabledTrackTypes
    val override = params.overrides.values.firstOrNull { it.type == type }

    fun apply(selectedHeight: Int?, block: TrackSelectionParameters.Builder.() -> Unit) {
        onPicked(selectedHeight)
        player.trackSelectionParameters = params.buildUpon()
            .setTrackTypeDisabled(type, false)
            .clearOverridesOfType(type)
            .apply(block)
            .build()
        if (type == C.TRACK_TYPE_VIDEO && player.isCurrentMediaItemSeekable && player.currentPosition > 500L) {
            player.seekTo((player.currentPosition - 50L).coerceAtLeast(0L))
        }
    }

    MochyDrawerItem(label = "Auto", selected = !off && override == null) {
        apply(if (type == C.TRACK_TYPE_VIDEO) 0 else null) {
            if (type == C.TRACK_TYPE_VIDEO) {
                setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                setMaxVideoBitrate(Int.MAX_VALUE)
                setForceHighestSupportedBitrate(false)
            }
        }
    }
    if (type == C.TRACK_TYPE_TEXT) {
        MochyDrawerItem(label = "Off", selected = off) { apply(null) { setTrackTypeDisabled(type, true) } }
    }
    val trackEntries = buildList {
        val seenHeights = mutableSetOf<Int>()
        val candidates = mutableListOf<Triple<androidx.media3.common.TrackGroup, Int, androidx.media3.common.Format>>()
        player.currentTracks.groups.filter { it.type == type }.forEach { group ->
            for (i in 0 until group.length) {
                if (group.isTrackSupported(i)) {
                    candidates += Triple(group.mediaTrackGroup, i, group.getTrackFormat(i))
                }
            }
        }
        val sorted = if (type == C.TRACK_TYPE_VIDEO) {
            candidates.sortedWith(
                compareByDescending<Triple<androidx.media3.common.TrackGroup, Int, androidx.media3.common.Format>> {
                    !off && override?.mediaTrackGroup == it.first && it.second in override.trackIndices
                }.thenByDescending { it.third.height }
                    .thenByDescending { it.third.bitrate }
            )
        } else candidates
        for (entry in sorted) {
            val h = entry.third.height
            if (type == C.TRACK_TYPE_VIDEO && h > 0 && !seenHeights.add(h)) continue
            add(entry)
        }
    }
    trackEntries.forEach { (mediaGroup, i, fmt) ->
        MochyDrawerItem(
            label = mochyTrackLabel(fmt, type, i),
            selected = !off && override?.mediaTrackGroup == mediaGroup && i in override.trackIndices
        ) {
            val pickedH = if (type == C.TRACK_TYPE_VIDEO && fmt.height > 0) fmt.height else null
            apply(pickedH) {
                if (type == C.TRACK_TYPE_VIDEO) {
                    setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                    setMaxVideoBitrate(Int.MAX_VALUE)
                    setForceHighestSupportedBitrate(false)
                }
                setOverrideForType(TrackSelectionOverride(mediaGroup, i))
            }
        }
    }
}

@Composable
private fun MochyGestureToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.40f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF141416),
                checkedTrackColor = Color.White,
                checkedBorderColor = Color.White,
                uncheckedThumbColor = Color(0xFF9A9AA0),
                uncheckedTrackColor = Color(0xFF1C1C1F),
                uncheckedBorderColor = Color(0xFF232326),
                disabledCheckedThumbColor = Color(0xFF141416),
                disabledCheckedTrackColor = Color.White.copy(alpha = 0.35f),
                disabledUncheckedThumbColor = Color(0xFF55555A),
                disabledUncheckedTrackColor = Color(0xFF18181B)
            )
        )
    }
}

@Composable
private fun MochyStreamStatsPage(
    player: Player?,
    info: StreamPlaybackInfo
) {
    val bufferSamples = remember { mutableStateListOf<Float>() }
    var bufferAheadSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(player) {
        while (true) {
            val bufMs = if (player != null && player.bufferedPosition > player.currentPosition) {
                (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
            } else 0L
            val sec = (bufMs / 1000f)
            bufferAheadSec = sec.toInt()
            bufferSamples.add(sec.coerceIn(0f, 60f))
            if (bufferSamples.size > 28) bufferSamples.removeAt(0)
            kotlinx.coroutines.delay(900L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live Buffer Health Sparkline Graph
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1C1C1F))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Buffer Health",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${bufferAheadSec}s ahead",
                    color = Color(0xFF9A9AA0),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                val w = size.width
                val h = size.height
                // Subtle horizontal baseline guides
                for (frac in listOf(0.25f, 0.5f, 0.75f)) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.06f),
                        start = Offset(0f, h * frac),
                        end = Offset(w, h * frac),
                        strokeWidth = 1f
                    )
                }
                if (bufferSamples.size >= 2) {
                    val maxV = (bufferSamples.maxOrNull() ?: 10f).coerceAtLeast(10f)
                    val stepX = w / (bufferSamples.size - 1).coerceAtLeast(1)
                    val linePath = Path()
                    val fillPath = Path()
                    bufferSamples.forEachIndexed { idx, v ->
                        val x = idx * stepX
                        val y = h - ((v / maxV).coerceIn(0f, 1f) * (h - 6f)) - 3f
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo((bufferSamples.size - 1) * stepX, h)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = Color.White,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        // Video Info Card
        MochyStatsCard(
            title = "Video",
            rows = buildList {
                if (info.width > 0 && info.height > 0) add("Resolution" to "${info.width}×${info.height}")
                if (info.fps > 0f) add("Frame rate" to "${"%.1f".format(info.fps).trimEnd('0').trimEnd('.')} fps")
                if (info.videoCodec.isNotBlank()) add("Codec" to info.videoCodec.uppercase())
                add("Dynamic range" to "${info.colorFormat} · ${info.bitDepth}-bit")
                if (info.videoBitrateBps > 0L) {
                    val mbps = info.videoBitrateBps / 1_000_000f
                    add("Bitrate" to if (mbps >= 1f) "${"%.2f".format(mbps)} Mbps" else "${info.videoBitrateBps / 1000L} kbps")
                }
                if (info.surfaceMode.isNotBlank()) add("Surface" to info.surfaceMode)
                if (info.server.isNotBlank()) add("Server" to info.server)
            }
        )

        // Audio Info Card
        MochyStatsCard(
            title = "Audio",
            rows = buildList {
                add("Codec" to info.audioCodec.ifBlank { "Auto" }.uppercase())
                val chLabel = when (info.audioChannels) {
                    1 -> "1.0 Mono"
                    2 -> "2.0 Stereo"
                    6 -> "5.1 Surround"
                    8 -> "7.1 Surround"
                    else -> if (info.audioChannels > 0) "${info.audioChannels} ch" else "Auto"
                }
                add("Channels" to chLabel)
                if (info.audioSampleRateHz > 0) {
                    add("Sample rate" to "${"%.1f".format(info.audioSampleRateHz / 1000f)} kHz")
                }
                if (info.audioBitrateBps > 0L) {
                    add("Bitrate" to "${info.audioBitrateBps / 1000L} kbps")
                }
            }
        )
    }
}

@Composable
private fun MochyStatsCard(
    title: String,
    rows: List<Pair<String, String>>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1C1C1F))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        rows.forEach { (k, v) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = k, color = Color(0xFF9A9AA0), fontSize = 12.sp)
                Text(
                    text = v,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
