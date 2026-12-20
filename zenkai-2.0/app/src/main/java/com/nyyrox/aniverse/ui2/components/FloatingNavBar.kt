package com.nyyrox.aniverse.ui2.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.motion.pressBounce
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Mochy's 4 tabs: Home, Search, Library, Settings (Screens.kt:17-43).
 */
@Immutable
enum class ZenkaiNavTab(
    val route: String,
    val title: String,
    val iconInactive: ImageVector,
    val iconActive: ImageVector,
    val iconSizeDp: Int,
) {
    Home("home", "Home", Icons.Outlined.Home, Icons.Filled.Home, 22),
    Search("search", "Search", Icons.Outlined.Search, Icons.Filled.Search, 22),
    Library("library", "Library", Icons.Outlined.VideoLibrary, Icons.Filled.VideoLibrary, 24),
    Settings("settings", "Settings", Icons.Outlined.Settings, Icons.Filled.Settings, 24),
}

private val NavRowPadding = 8.dp  // components.md: inset 8dp from bar edges
private val NavSlotGap = 4.dp     // components.md: gap 4dp between slots
private const val TapSettleTimeoutMs = 450L

/**
 * Floating stadium frosted-glass bottom navigation bar.
 * Tabs: Home, Search, Library (with optional download-progress badge), Settings.
 * Reference: AppNavigation.kt:168-370, NavPill.kt, motion.md, components.md.
 */
@Composable
fun FloatingNavBar(
    selectedTab: ZenkaiNavTab,
    onTabSelected: (ZenkaiNavTab, Boolean) -> Unit,
    onSearchDoubleTap: (() -> Unit)? = null,
    libraryDownloadProgress: Float? = null,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    val tabs = ZenkaiNavTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val scope = rememberCoroutineScope()
    val haptics = LocalZenkaiHaptics.current
    val reduceMotion = LocalReduceMotion.current

    val pillLead = remember { Animatable(selectedIndex.toFloat()) }
    val pillTrail = remember { Animatable(selectedIndex.toFloat()) }
    val pillLift = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var rowWidthPx by remember { mutableFloatStateOf(1f) }

    val leadSpec = ZenkaiMotion.floatSpec(ZenkaiMotion.NavPillLeadSpring, reduceMotion)
    val trailSpec = ZenkaiMotion.floatSpec(ZenkaiMotion.NavPillTrailSpring, reduceMotion)
    val riseSpec = ZenkaiMotion.floatSpec(ZenkaiMotion.NavPillRiseSpring, reduceMotion)
    val settleSpec = ZenkaiMotion.floatSpec(ZenkaiMotion.NavPillSettleSpring, reduceMotion)

    LaunchedEffect(selectedIndex, reduceMotion) {
        if (!isDragging) {
            launch { pillLead.animateTo(selectedIndex.toFloat(), leadSpec) }
            launch { pillTrail.animateTo(selectedIndex.toFloat(), trailSpec) }
        }
    }

    // Tap settle timeout 450ms (components.md)
    LaunchedEffect(selectedIndex, isDragging, reduceMotion) {
        if (!isDragging) {
            delay(TapSettleTimeoutMs)
            if (pillLead.value != selectedIndex.toFloat() || pillTrail.value != selectedIndex.toFloat()) {
                launch { pillLead.animateTo(selectedIndex.toFloat(), leadSpec) }
                launch { pillTrail.animateTo(selectedIndex.toFloat(), trailSpec) }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = ZenkaiTokens.NavBarMarginH, vertical = ZenkaiTokens.NavBarMarginV),
    ) {
        FrostedChromeGlass(
            hazeState = hazeState,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .height(ZenkaiTokens.NavBarHeight)
                .press3D(maxTilt = 4f, pressedScale = 0.985f), // AppNavigation.kt:230
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = NavRowPadding)
                    .onSizeChanged { rowWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(tabs.size, reduceMotion) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                val slotW = rowWidthPx / tabs.size
                                dragFrac = (offset.x / slotW - 0.5f).coerceIn(0f, (tabs.size - 1).toFloat())
                                scope.launch {
                                    pillLift.animateTo(1f, riseSpec)
                                }
                            },
                            onDragEnd = {
                                val targetIdx = kotlin.math.round(dragFrac).toInt()
                                    .coerceIn(0, tabs.lastIndex)
                                isDragging = false
                                scope.launch {
                                    launch { pillLift.animateTo(0f, settleSpec) }
                                    launch { pillLead.animateTo(targetIdx.toFloat(), leadSpec) }
                                    launch { pillTrail.animateTo(targetIdx.toFloat(), trailSpec) }
                                }
                                val tab = tabs[targetIdx]
                                haptics?.play(HapticCue.TAP)
                                onTabSelected(tab, targetIdx == selectedIndex)
                            },
                            onDragCancel = {
                                isDragging = false
                                scope.launch {
                                    launch { pillLift.animateTo(0f, settleSpec) }
                                    launch { pillLead.animateTo(selectedIndex.toFloat(), leadSpec) }
                                    launch { pillTrail.animateTo(selectedIndex.toFloat(), trailSpec) }
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val slotW = rowWidthPx / tabs.size
                                dragFrac = (change.position.x / slotW - 0.5f).coerceIn(0f, (tabs.size - 1).toFloat())
                                scope.launch {
                                    pillLead.snapTo(dragFrac)
                                    pillTrail.snapTo(dragFrac)
                                }
                            },
                        )
                    }
                    .drawBehind {
                        val count = tabs.size
                        val gapPx = NavSlotGap.toPx()
                        val slotW = size.width / count
                        val leftIdx = minOf(pillLead.value, pillTrail.value)
                        val rightIdx = maxOf(pillLead.value, pillTrail.value)
                        val lift = pillLift.value
                        val padV = (6.dp.toPx() - 2.dp.toPx() * lift).coerceAtLeast(2.dp.toPx())
                        val left = leftIdx * slotW + gapPx / 2f
                        val right = (rightIdx + 1f) * slotW - gapPx / 2f
                        val pillH = size.height - padV * 2f
                        val radius = pillH / 2f
                        drawRoundRect(
                            color = ZenkaiTokens.ChromePillHighlight,
                            topLeft = Offset(left, padV),
                            size = Size((right - left).coerceAtLeast(pillH), pillH),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    NavTabItem(
                        tab = tab,
                        isSelected = tab == selectedTab,
                        downloadProgress = if (tab == ZenkaiNavTab.Library) libraryDownloadProgress else null,
                        onClick = { onTabSelected(tab, tab == selectedTab) },
                        onDoubleTap = onSearchDoubleTap.takeIf { tab == ZenkaiNavTab.Search },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.NavTabItem(
    tab: ZenkaiNavTab,
    isSelected: Boolean,
    downloadProgress: Float?,
    onClick: () -> Unit,
    onDoubleTap: (() -> Unit)?,
) {
    val viewConfig = LocalViewConfiguration.current
    val haptics = LocalZenkaiHaptics.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val lastTap = remember { longArrayOf(0L) }
    val lit by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) ZenkaiMotion.DurationMicroFast else ZenkaiMotion.DurationState,
        ), // AppNavigation.kt:305
        label = "nav_tab_lit",
    )
    val iconSize = tab.iconSizeDp.dp

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressBounce(interactionSource, pressedScale = 0.85f) // AppNavigation.kt:318
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val now = SystemClock.uptimeMillis()
                    if (onDoubleTap != null && now - lastTap[0] < viewConfig.doubleTapTimeoutMillis) {
                        lastTap[0] = 0L
                        haptics?.play(HapticCue.CONFIRM)
                        onDoubleTap()
                    } else {
                        lastTap[0] = now
                        haptics?.play(HapticCue.TAP)
                        onClick()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (tab == ZenkaiNavTab.Settings) {
                Icon(
                    painter = painterResource(R.drawable.zenkai_mark),
                    contentDescription = "More",
                    tint = Color.White,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer {
                            alpha = 0.70f + (0.30f * lit)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                )
            } else {
                Icon(
                    imageVector = tab.iconInactive,
                    contentDescription = tab.title,
                    tint = Color.White,
                    modifier = Modifier
                        .size(iconSize)
                        .graphicsLayer {
                            alpha = 0.70f * (1f - lit) // AppNavigation.kt:355
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                )
                Icon(
                    imageVector = tab.iconActive,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(iconSize)
                        .graphicsLayer {
                            alpha = lit // AppNavigation.kt:366
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                )
            }
            if (downloadProgress != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(ZenkaiTokens.Background),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { downloadProgress.coerceIn(0f, 1f) },
                        color = Color.White,
                        trackColor = ZenkaiTokens.OverlayFillMedium,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun FloatingNavOverScrollingContentPreview() {
    ZenkaiTheme {
        var selected by remember { mutableStateOf(ZenkaiNavTab.Home) }
        val hazeState = remember { HazeState() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZenkaiTokens.Background),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState),
                contentPadding = PaddingValues(
                    start = ZenkaiTokens.ScreenSidePadding,
                    end = ZenkaiTokens.ScreenSidePadding,
                    top = 24.dp,
                    bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer = false),
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(14) { idx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ZenkaiTokens.RowHeight)
                            .clip(RoundedCornerShape(ZenkaiTokens.HomeRowCornerRadius))
                            .background(if (idx % 2 == 0) ZenkaiTokens.SurfaceVariant else ZenkaiTokens.PrimaryContainer)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ZenkaiTokens.DefaultCoverColor),
                        )
                        Spacer(Modifier.size(12.dp))
                        Column {
                            Text("Sample Item ${idx + 1}", color = ZenkaiTokens.TextPrimaryCard, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Subtitle · Scroll behind bar", color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp)
                        }
                    }
                }
            }
            FloatingNavBar(
                selectedTab = selected,
                onTabSelected = { t, _ -> selected = t },
                libraryDownloadProgress = 0.65f,
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
