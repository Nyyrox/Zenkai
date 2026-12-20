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
 * Binds any screen's [LazyListState] to the universal top scroll blur progress.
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
 * Place directly inside a screen at zIndex(1f), BELOW its zIndex(2f) header / back button,
 * so the blur softens scrolling content behind the header without covering interactive controls.
 */
@Composable
fun TopScrollBlurLayer(
    hazeState: HazeState?,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    if (progress <= 0.01f) return
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBar + 104.dp)
            .zIndex(1f)
            .graphicsLayer { alpha = progress }
            .let { base ->
                if (hazeState != null) {
                    base.hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = Color.Transparent,
                            tint = HazeTint(Color.Black.copy(alpha = 0.08f)),
                            blurRadius = CollapsingTopBarDefaults.HazeProgressiveBlurRadius,
                        ),
                    ) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 0.72f,
                            endIntensity = 0f,
                        )
                    }
                } else {
                    base
                }
            }
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.22f),
                    0.35f to Color.Black.copy(alpha = 0.10f),
                    0.68f to Color.Black.copy(alpha = 0.02f),
                    1f to Color.Transparent,
                ),
            ),
    )
}

/**
 * Kept for compatibility with any caller; uses the same softer translucent fade.
 */
@Composable
fun UniversalTopScrollBlurOverlay(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    TopScrollBlurLayer(
        hazeState = hazeState,
        progress = LocalTopScrollProgress.current.floatValue,
        modifier = modifier,
    )
}
