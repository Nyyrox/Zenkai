package com.nyyrox.aniverse.ui2.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.motion.pressBounce
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    More("more", "More", Icons.Outlined.Menu, Icons.Filled.Menu, 24),
}

private val NavRowPadding = 8.dp  // components.md: inset 8dp from bar edges
private val NavSlotGap = 4.dp     // components.md: gap 4dp between slots
private const val TapSettleTimeoutMs = 450L

/**
 * Floating stadium frosted-glass bottom navigation bar.
 * Tabs: Home, Search, Library, More (icon-only, Zenkai's Material icons).
 * Reference: AppNavigation.kt:168-370, NavPill.kt, components.md.
 */
@Composable
fun FloatingNavBar(
    selectedTab: ZenkaiNavTab,
    onTabSelected: (ZenkaiNavTab, Boolean) -> Unit,
    onSearchDoubleTap: (() -> Unit)? = null,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    val tabs = ZenkaiNavTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val scope = rememberCoroutineScope()
    val haptics = LocalZenkaiHaptics.current

    val pillLead = remember { Animatable(selectedIndex.toFloat()) }
    val pillTrail = remember { Animatable(selectedIndex.toFloat()) }
    val pillLift = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var rowWidthPx by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(selectedIndex) {
        if (!isDragging) {
            launch { pillLead.animateTo(selectedIndex.toFloat(), ZenkaiMotion.NavPillLeadSpring) }
            launch { pillTrail.animateTo(selectedIndex.toFloat(), ZenkaiMotion.NavPillTrailSpring) }
        }
    }

    // Tap settle timeout 450ms (components.md)
    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            delay(TapSettleTimeoutMs)
            if (pillLead.value != selectedIndex.toFloat() || pillTrail.value != selectedIndex.toFloat()) {
                launch { pillLead.animateTo(selectedIndex.toFloat(), ZenkaiMotion.NavPillLeadSpring) }
                launch { pillTrail.animateTo(selectedIndex.toFloat(), ZenkaiMotion.NavPillTrailSpring) }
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
                    .pointerInput(tabs.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                val slotW = rowWidthPx / tabs.size
                                dragFrac = (offset.x / slotW - 0.5f).coerceIn(0f, (tabs.size - 1).toFloat())
                                scope.launch {
                                    pillLift.animateTo(1f, ZenkaiMotion.NavPillRiseSpring)
                                }
                            },
                            onDragEnd = {
                                val targetIdx = dragFrac.let { kotlin.math.round(it).toInt() }
                                    .coerceIn(0, tabs.lastIndex)
                                isDragging = false
                                scope.launch {
                                    launch { pillLift.animateTo(0f, ZenkaiMotion.NavPillSettleSpring) }
                                    launch { pillLead.animateTo(targetIdx.toFloat(), ZenkaiMotion.NavPillLeadSpring) }
                                    launch { pillTrail.animateTo(targetIdx.toFloat(), ZenkaiMotion.NavPillTrailSpring) }
                                }
                                val tab = tabs[targetIdx]
                                haptics?.play(HapticCue.TAP)
                                onTabSelected(tab, targetIdx == selectedIndex)
                            },
                            onDragCancel = {
                                isDragging = false
                                scope.launch {
                                    launch { pillLift.animateTo(0f, ZenkaiMotion.NavPillSettleSpring) }
                                    launch { pillLead.animateTo(selectedIndex.toFloat(), ZenkaiMotion.NavPillLeadSpring) }
                                    launch { pillTrail.animateTo(selectedIndex.toFloat(), ZenkaiMotion.NavPillTrailSpring) }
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
    onClick: () -> Unit,
    onDoubleTap: (() -> Unit)?,
) {
    val viewConfig = LocalViewConfiguration.current
    val haptics = LocalZenkaiHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val lastTap = remember { longArrayOf(0L) }
    val lit by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = ZenkaiMotion.DurationState), // AppNavigation.kt:305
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
    }
}
