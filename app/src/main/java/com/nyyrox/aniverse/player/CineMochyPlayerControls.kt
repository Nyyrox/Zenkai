package com.nyyrox.aniverse.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import java.util.Locale

/**
 * Borderless spring-shrink player button matching PlayerScreen (3).kt's `Btn` tactile feel
 * and Mochy monochrome tokens (no background circles or borders).
 */
@Composable
internal fun CineMochyBtn(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hitSize: Dp = 44.dp,
    tiltDeg: Float = 0f,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.75f else 1f,
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cineMochyBtnScale"
    )
    val rot by animateFloatAsState(
        targetValue = if (pressed && enabled) tiltDeg else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cineMochyBtnTilt"
    )
    Box(
        modifier = modifier
            .size(hitSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rot
                alpha = if (enabled) 1f else 0.35f
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
internal fun CineMochyTopBar(
    visible: Boolean,
    title: String,
    season: Int,
    episode: Int,
    isMovie: Boolean,
    isSeries: Boolean,
    isTrailerMode: Boolean,
    isFullscreen: Boolean,
    isEffectiveLive: Boolean,
    isSettingsOpen: Boolean,
    hasEpisodesSheet: Boolean,
    showEpisodesOverlay: Boolean,
    showWatchPartyControls: Boolean,
    isLiveChatAllowed: Boolean,
    isLiveChatOpen: Boolean,
    unreadLiveChatCount: Int,
    partyMicActive: Boolean,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onCollapseToMiniPlayer: (() -> Unit)?,
    onToggleLiveChat: () -> Unit,
    onTogglePartyMic: () -> Unit,
    onToggleEpisodes: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gearRotation by animateFloatAsState(
        targetValue = if (isSettingsOpen) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "mochyGearRot"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150, easing = LinearEasing)),
        exit = fadeOut(tween(140, easing = LinearEasing)),
        modifier = modifier
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFullscreen) {
                        Modifier.background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.56f),
                                1.0f to Color.Transparent
                            )
                        )
                    } else Modifier
                )
                .then(
                    if (isFullscreen) {
                        val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
                        val cutoutPads = WindowInsets.displayCutout.asPaddingValues()
                        val symH = maxOf(cutoutPads.calculateLeftPadding(dir), cutoutPads.calculateRightPadding(dir))
                        Modifier.padding(start = symH, end = symH, top = cutoutPads.calculateTopPadding())
                    } else Modifier
                )
                .padding(
                    horizontal = if (isFullscreen) 16.dp else 10.dp,
                    vertical = if (isFullscreen) 10.dp else 8.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Back / Minimize + Title (or LIVE pill)
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val navIcon: ImageVector
                val navDesc: String
                val navAction: () -> Unit
                when {
                    isTrailerMode -> {
                        navIcon = if (isFullscreen) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close
                        navDesc = if (isFullscreen) "Exit Fullscreen" else "Close"
                        navAction = { if (isFullscreen) onToggleFullscreen() else onBack() }
                    }
                    !isFullscreen && onCollapseToMiniPlayer != null -> {
                        navIcon = Icons.Rounded.KeyboardArrowDown
                        navDesc = "Minimize"
                        navAction = onCollapseToMiniPlayer
                    }
                    isFullscreen -> {
                        navIcon = Icons.AutoMirrored.Rounded.ArrowBack
                        navDesc = "Exit Fullscreen"
                        navAction = onToggleFullscreen
                    }
                    else -> {
                        navIcon = Icons.AutoMirrored.Rounded.ArrowBack
                        navDesc = "Back"
                        navAction = onBack
                    }
                }

                CineMochyBtn(
                    onClick = navAction,
                    hitSize = if (isFullscreen) 44.dp else 40.dp,
                    modifier = Modifier.zenkaiFocus(CircleShape)
                ) {
                    Icon(
                        imageVector = navIcon,
                        contentDescription = navDesc,
                        tint = Color.White,
                        modifier = Modifier.size(if (isFullscreen) 22.dp else 20.dp)
                    )
                }

                if (isEffectiveLive) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Text(
                            text = "LIVE",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    }
                }

                if (isFullscreen && !isTrailerMode) {
                    val sub = when {
                        isEffectiveLive || isMovie -> null
                        isSeries && season > 0 && episode > 0 -> "S$season · Ep $episode"
                        episode > 0 -> "Ep $episode"
                        else -> null
                    }
                    val displayTitle = if (sub != null) "$title · $sub" else title
                    Text(
                        text = displayTitle,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            }

            // Right: Watch Party (optional) + Episodes Grid (optional) + Spinning Settings Gear
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showWatchPartyControls) {
                    if (isLiveChatAllowed) {
                        Box {
                            CineMochyBtn(
                                onClick = onToggleLiveChat,
                                hitSize = 40.dp,
                                modifier = Modifier.zenkaiFocus(CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (isLiveChatOpen) Icons.Rounded.ChatBubble else Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = "Live Chat",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            if (unreadLiveChatCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                    CineMochyBtn(
                        onClick = onTogglePartyMic,
                        hitSize = 40.dp,
                        modifier = Modifier.zenkaiFocus(CircleShape)
                    ) {
                        Icon(
                            imageVector = if (partyMicActive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = if (partyMicActive) "Mute Mic" else "Turn On Mic",
                            tint = if (partyMicActive) Color.White else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (hasEpisodesSheet) {
                    CineMochyBtn(
                        onClick = onToggleEpisodes,
                        hitSize = 40.dp,
                        modifier = Modifier.zenkaiFocus(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = "Episodes",
                            tint = if (showEpisodesOverlay) Color.White else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                CineMochyBtn(
                    onClick = onOpenSettings,
                    hitSize = if (isFullscreen) 44.dp else 40.dp,
                    modifier = Modifier.zenkaiFocus(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Player Settings",
                        tint = Color.White,
                        modifier = Modifier
                            .size(if (isFullscreen) 22.dp else 20.dp)
                            .graphicsLayer { rotationZ = gearRotation }
                    )
                }
            }
        }
    }
}

@Composable
internal fun CineMochyCenterControls(
    visible: Boolean,
    isAutoHideTransition: Boolean,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    isTabletOrTv: Boolean,
    isTrailerMode: Boolean,
    isMovie: Boolean,
    isEffectiveLive: Boolean,
    isExoSeekable: Boolean,
    isPartyGuest: Boolean,
    hasPreviousEpisode: Boolean,
    hasNextEpisode: Boolean,
    onPreviousEpisode: () -> Unit,
    onSeekBack10: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekForward10: () -> Unit,
    onNextEpisode: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.88f,
            animationSpec = tween(170, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(130, easing = LinearEasing)),
        exit = if (isAutoHideTransition) {
            scaleOut(
                targetScale = 0.92f,
                animationSpec = tween(160, easing = FastOutLinearInEasing)
            ) + fadeOut(tween(200, easing = LinearEasing))
        } else {
            fadeOut(tween(110, easing = LinearEasing))
        },
        modifier = modifier
    ) {
        val spacing = when {
            isTabletOrTv -> 26.dp
            isFullscreen -> 24.dp
            else -> 18.dp
        }
        val playIconSize = when {
            isTabletOrTv -> 52.dp
            isFullscreen -> 48.dp
            else -> 42.dp
        }
        val seekIconSize = when {
            isTabletOrTv -> 34.dp
            isFullscreen -> 30.dp
            else -> 26.dp
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            if (!isTrailerMode && !isMovie && !isEffectiveLive && hasPreviousEpisode) {
                CineMochyBtn(
                    onClick = onPreviousEpisode,
                    enabled = !isPartyGuest,
                    hitSize = 44.dp,
                    modifier = Modifier.zenkaiFocus(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous Episode",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            CineMochyBtn(
                onClick = onTogglePlayPause,
                hitSize = 64.dp,
                modifier = Modifier.zenkaiFocus(CircleShape)
            ) {
                // Material 3 shape morph: circle when paused, rounded square while playing.
                val corner by androidx.compose.animation.core.animateIntAsState(
                    if (isPlaying) 30 else 50, spring(dampingRatio = 0.55f, stiffness = 300f), label = "ppCorner"
                )
                androidx.compose.foundation.layout.Box(
                    Modifier.size(64.dp).background(
                        Color.White.copy(alpha = 0.16f),
                        androidx.compose.foundation.shape.RoundedCornerShape(percent = corner)
                    )
                )
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (scaleIn(
                            initialScale = 0.72f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
                        ) + fadeIn(tween(120))).togetherWith(
                            scaleOut(targetScale = 0.72f, animationSpec = tween(100)) + fadeOut(tween(100))
                        )
                    },
                    label = "cineMochyPlayPause"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(playIconSize)
                    )
                }
            }

            if (!isTrailerMode && !isMovie && !isEffectiveLive && hasNextEpisode) {
                CineMochyBtn(
                    onClick = onNextEpisode,
                    enabled = !isPartyGuest,
                    hitSize = 44.dp,
                    modifier = Modifier.zenkaiFocus(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next Episode",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CineMochyBottomBar(
    visible: Boolean,
    isScreenLocked: Boolean,
    showUnlockPrompt: Boolean,
    isAutoHideTransition: Boolean,
    isFullscreen: Boolean,
    isEffectiveLive: Boolean,
    isExoSeekable: Boolean,
    isTrailerMode: Boolean,
    isPartyGuest: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    isScrubbing: Boolean,
    scrubPositionMs: Long,
    showTimeRemaining: Boolean,
    playbackSpeed: Float,
    serverName: String,
    isCcOrAudioActive: Boolean,
    isResizeActive: Boolean,
    hasQualityTracks: Boolean,
    isQualityManual: Boolean,
    liveBehindMs: Long,
    skipMarkerRanges: List<Pair<Long, Long>>,
    onToggleTimeRemaining: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onSeekToLiveEdge: () -> Unit,
    onSuperSkip85s: () -> Unit,
    onLockScreen: () -> Unit,
    onUnlockScreen: () -> Unit,
    onOpenSpeedOrCycle: () -> Unit,
    onOpenCcAudioSheet: () -> Unit,
    onOpenServerSheet: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showBarContainer = visible || (isScreenLocked && showUnlockPrompt)
    AnimatedVisibility(
        visible = showBarContainer,
        enter = fadeIn(tween(150, easing = LinearEasing)),
        exit = if (isAutoHideTransition) {
            fadeOut(tween(200, easing = LinearEasing))
        } else {
            fadeOut(tween(140, easing = LinearEasing))
        },
        modifier = modifier
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (visible) {
                        Modifier.background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    } else Modifier
                )
                .then(
                    if (isFullscreen) {
                        val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
                        val cutoutPads = WindowInsets.displayCutout.asPaddingValues()
                        val symH = maxOf(cutoutPads.calculateLeftPadding(dir), cutoutPads.calculateRightPadding(dir))
                        Modifier.padding(start = symH, end = symH, bottom = cutoutPads.calculateBottomPadding())
                    } else Modifier
                )
                .padding(
                    horizontal = if (isFullscreen) 18.dp else 12.dp,
                    vertical = if (isFullscreen) 12.dp else 8.dp
                ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // 1. Timeline: faded out when locked so only the in-place Lock button remains
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(140))
            ) {
            Column(modifier = Modifier.fillMaxWidth()) {
            if (isEffectiveLive && !isExoSeekable) {
                val isAtLiveEdge = liveBehindMs <= 8_000L
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onSeekToLiveEdge)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isAtLiveEdge) Color.White else Color(0xFF9A9AA0))
                        )
                        Text(
                            text = if (isAtLiveEdge) "Live" else "Jump to Live",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            } else {
                val showHours = durationMs >= 3_600_000L
                val activePosMs = if (isScrubbing) scrubPositionMs else currentPositionMs
                val playedFrac = if (durationMs > 0L) (activePosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                val bufferedFrac = if (durationMs > 0L) (bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

                var isBarPressed by remember { mutableStateOf(false) }
                val isBarActive = isScrubbing || isBarPressed
                val trackHeight by animateDpAsState(
                    targetValue = if (isBarActive) 6.dp else 3.dp,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    label = "mochyTrackHeight"
                )
                val thumbSize by animateDpAsState(
                    targetValue = if (isBarActive) 16.dp else 10.dp,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                    label = "mochyThumbSize"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = formatMochyPlayerTime(activePosMs, showHours),
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val totalW = maxWidth
                        // Sleek razor-thin track: background -> buffered -> played -> skip markers
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(trackHeight)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            if (bufferedFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bufferedFrac)
                                        .height(trackHeight)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.28f))
                                )
                            }
                            if (playedFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(playedFrac)
                                        .height(trackHeight)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }

                        if (durationMs > 0L && skipMarkerRanges.isNotEmpty() && !isEffectiveLive) {
                            skipMarkerRanges.forEach { (startMs, endMs) ->
                                val sFrac = (startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                val eFrac = (endMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                val wFrac = (eFrac - sFrac).coerceAtLeast(0f)
                                if (wFrac > 0.005f) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = totalW * sFrac)
                                            .width(totalW * wFrac)
                                            .height(trackHeight)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.55f))
                                    )
                                }
                            }
                        }

                        // Crisp minimal thumb dot
                        val thumbOffset = (totalW * playedFrac - (thumbSize / 2)).coerceIn(0.dp, (totalW - thumbSize).coerceAtLeast(0.dp))
                        Box(
                            modifier = Modifier
                                .offset(x = thumbOffset)
                                .size(thumbSize)
                                .clip(CircleShape)
                                .background(Color.White)
                        )

                        // Floating scrub time preview pill above thumb
                        if (isScrubbing && durationMs > 0L) {
                            val pillOffset = (totalW * playedFrac - 24.dp).coerceIn(0.dp, (totalW - 48.dp).coerceAtLeast(0.dp))
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(x = pillOffset, y = (-26).dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF141416))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = formatMochyPlayerTime(scrubPositionMs, showHours),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }

                        // Immediate interactive press + tap + drag scrubber
                        val seekView = androidx.compose.ui.platform.LocalView.current
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(isPartyGuest, durationMs) {
                                    if (isPartyGuest || durationMs <= 0L) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        isBarPressed = true
                                        com.nyyrox.aniverse.util.AppHaptics.tick(seekView.context)
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        onScrubChange((down.position.x / w).coerceIn(0f, 1f))
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            if (!change.pressed) {
                                                change.consume()
                                                break
                                            }
                                            change.consume()
                                            onScrubChange((change.position.x / w).coerceIn(0f, 1f))
                                        }
                                        isBarPressed = false
                                        onScrubFinish()
                                    }
                                }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!isTrailerMode && !isEffectiveLive && durationMs > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable(onClick = onSuperSkip85s)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "+85s",
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = if (showTimeRemaining && durationMs > 0L) {
                                val rem = (durationMs - activePosMs).coerceAtLeast(0L)
                                "-${formatMochyPlayerTime(rem, showHours)}"
                            } else {
                                formatMochyPlayerTime(durationMs, showHours)
                            },
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.clickable(onClick = onToggleTimeRemaining)
                        )
                    }
                }
            }
            }
            }

            // 2. Clean Borderless Action Row: In-place Lock/Unlock stays put; other options fade out when locked
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CineMochyBtn(
                        onClick = { if (isScreenLocked) onUnlockScreen() else onLockScreen() },
                        hitSize = 38.dp,
                        modifier = Modifier.zenkaiFocus(CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isScreenLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (isScreenLocked) "Unlock Screen" else "Lock Screen",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(140))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (!isEffectiveLive) {
                                val speedLabel = if (playbackSpeed == 1f) "1×" else {
                                    String.format(Locale.US, "%.2f", playbackSpeed).trimEnd('0').trimEnd('.') + "×"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onOpenSpeedOrCycle)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = speedLabel,
                                        color = if (playbackSpeed != 1f) Color.White else Color.White.copy(alpha = 0.88f),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (!isTrailerMode) {
                                CineMochyBtn(
                                    onClick = onOpenCcAudioSheet,
                                    hitSize = 38.dp,
                                    modifier = Modifier.zenkaiFocus(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ClosedCaption,
                                        contentDescription = "Audio & Subtitles",
                                        tint = if (isCcOrAudioActive) Color.White else Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                if (isFullscreen && serverName.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .zenkaiFocus(CircleShape)
                                            .clickable(onClick = onOpenServerSheet)
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Dns,
                                            contentDescription = "Switch Server",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = serverName,
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(140))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CineMochyBtn(
                            onClick = onCycleAspectRatio,
                            hitSize = 38.dp,
                            modifier = Modifier.zenkaiFocus(CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AspectRatio,
                                contentDescription = "Aspect Ratio",
                                tint = if (isResizeActive) Color.White else Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (hasQualityTracks) {
                            CineMochyBtn(
                                onClick = onOpenQualitySheet,
                                hitSize = 38.dp,
                                modifier = Modifier.zenkaiFocus(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HighQuality,
                                    contentDescription = "Quality",
                                    tint = if (isQualityManual) Color.White else Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        CineMochyBtn(
                            onClick = onToggleFullscreen,
                            hitSize = 38.dp,
                            modifier = Modifier.zenkaiFocus(CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMochyPlayerTime(ms: Long, forceHours: Boolean): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0 || forceHours) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

data class CinePlayerEpisodeItem(
    val number: Int,
    val title: String? = null,
    val stillUrl: String? = null,
    val overview: String? = null
)

@Composable
internal fun CineMochyEpisodesDrawer(
    visible: Boolean,
    maxEpisode: Int,
    currentEpisode: Int,
    episodes: List<CinePlayerEpisodeItem>,
    fallbackPosterUrl: String?,
    isFullscreen: Boolean,
    onSelectEpisode: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCount = maxOf(maxEpisode, episodes.maxOfOrNull { it.number } ?: 1)
    val pageSize = 25
    val pageCount = ((totalCount + pageSize - 1) / pageSize).coerceAtLeast(1)
    var selectedRangePage by remember(visible, currentEpisode) {
        mutableIntStateOf(((currentEpisode - 1).coerceAtLeast(0) / pageSize).coerceIn(0, pageCount - 1))
    }

    val episodeMap = remember(episodes) { episodes.associateBy { it.number } }
    val startEp = selectedRangePage * pageSize + 1
    val endEp = minOf(startEp + pageSize - 1, totalCount)
    val pageItems = remember(startEp, endEp, episodeMap) {
        (startEp..endEp).map { num ->
            episodeMap[num] ?: CinePlayerEpisodeItem(number = num)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.slideInHorizontally(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        ) { it } + fadeIn(),
        exit = androidx.compose.animation.slideOutHorizontally { it } + fadeOut(),
        modifier = modifier
            .fillMaxHeight()
            .width(if (isFullscreen) 320.dp else 260.dp)
            .safeDrawingPadding()
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF2141416))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Episodes ($totalCount)",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                CineMochyBtn(
                    onClick = onDismiss,
                    hitSize = 36.dp,
                    modifier = Modifier.zenkaiFocus(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close episodes",
                        tint = Color(0xFF9A9AA0),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (pageCount > 1) {
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(pageCount) { pIdx ->
                        val s = pIdx * pageSize + 1
                        val e = minOf(s + pageSize - 1, totalCount)
                        val isSel = pIdx == selectedRangePage
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSel) Color.White else Color(0xFF1C1C1F))
                                .clickable { selectedRangePage = pIdx }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$s–$e",
                                color = if (isSel) Color.Black else Color(0xFF9A9AA0),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(pageItems, key = { it.number }) { item ->
                    val isCur = item.number == currentEpisode
                    val thumb = item.stillUrl?.takeIf { it.isNotBlank() } ?: fallbackPosterUrl
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCur) Color(0xFF232326) else Color(0xFF1C1C1F))
                            .zenkaiFocus(RoundedCornerShape(14.dp))
                            .clickable { onSelectEpisode(item.number) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(88.dp)
                                .height(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF121214))
                        ) {
                            if (!thumb.isNullOrBlank()) {
                                coil3.compose.AsyncImage(
                                    model = thumb,
                                    contentDescription = item.title ?: "Episode ${item.number}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isCur) Color.White else Color.Black.copy(alpha = 0.75f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${item.number}",
                                    color = if (isCur) Color.Black else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (!item.title.isNullOrBlank()) "${item.number}. ${item.title}" else "Episode ${item.number}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subLine = when {
                                isCur -> "Playing now"
                                !item.overview.isNullOrBlank() -> item.overview
                                else -> null
                            }
                            if (!subLine.isNullOrBlank()) {
                                Text(
                                    text = subLine,
                                    color = if (isCur) Color.White.copy(alpha = 0.75f) else Color(0xFF9A9AA0),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
