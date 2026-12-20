package com.nyyrox.aniverse.ui2.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.flow.collectLatest

val LocalTopScrollProgress = compositionLocalOf<MutableFloatState> { mutableFloatStateOf(0f) }

/**
 * Binds any screen's [LazyListState] to the universal top scroll blur overlay.
 */
@Composable
fun BindTopScrollBlur(listState: LazyListState, thresholdPx: Float = 260f) {
    val progressState = LocalTopScrollProgress.current
    LaunchedEffect(listState, thresholdPx) {
        snapshotFlow {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / thresholdPx).coerceIn(0f, 1f)
        }.collectLatest { progressState.floatValue = it }
    }
    DisposableEffect(Unit) {
        onDispose { progressState.floatValue = 0f }
    }
}

/**
 * Universal progressive Haze blur + scrim overlay across the status bar area on scroll.
 */
@Composable
fun UniversalTopScrollBlurOverlay(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val progress = LocalTopScrollProgress.current.floatValue
    if (progress <= 0.01f) return
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBar + 56.dp)
            .zIndex(1.5f)
            .graphicsLayer { alpha = progress }
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = ZenkaiTokens.Background,
                    tint = HazeTint(ZenkaiTokens.Background.copy(alpha = 0.45f)),
                    blurRadius = CollapsingTopBarDefaults.HazeProgressiveBlurRadius,
                ),
            ) {
                progressive = HazeProgressive.verticalGradient(
                    startIntensity = 1f,
                    endIntensity = 0f,
                )
            }
            .background(
                Brush.verticalGradient(
                    0f to ZenkaiTokens.Background.copy(alpha = 0.85f),
                    1f to Color.Transparent,
                ),
            ),
    )
}
