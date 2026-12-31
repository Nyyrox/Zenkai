package com.nyyrox.aniverse.ui.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Material 3 emphasized curves: fast launch, long soft landing (out) / quick tuck (back).
private val EmphasizedOut = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedBack = CubicBezierEasing(0.2f, 0f, 0f, 1f)

enum class SharedTransitionPhase {
    IDLE,
    FORWARD,
    PRESENTED,
    BACKWARD
}

@Stable
class SharedPosterCoordinator(
    private val scope: CoroutineScope
) {
    var phase by mutableStateOf(SharedTransitionPhase.IDLE)
        private set

    var activeItemKey by mutableStateOf<String?>(null)
        private set

    val activeAnimeId: Int?
        get() = activeItemKey?.removePrefix("anime_")?.toIntOrNull()

    var activePosterUrl by mutableStateOf<String?>(null)
        private set

    var sourceBounds by mutableStateOf<Rect?>(null)
        private set

    var targetBounds by mutableStateOf<Rect?>(null)
        private set

    val progress = Animatable(0f)

    // 1→0 after landing: overlay dissolves over the real screen instead of vanishing (no handoff pop).
    val settle = Animatable(0f)

    val isTransitioning: Boolean
        get() = phase == SharedTransitionPhase.FORWARD || phase == SharedTransitionPhase.BACKWARD

    fun isItemActive(itemKey: String): Boolean = false

    fun isItemActive(animeId: Int): Boolean = false

    fun startForwardTransition(
        itemKey: String,
        posterUrl: String?,
        bounds: Rect,
        estimatedTargetBounds: Rect? = null,
        onNavigate: () -> Unit
    ) {
        reset()
        onNavigate()
    }

    fun startForwardTransition(
        animeId: Int,
        posterUrl: String?,
        bounds: Rect,
        estimatedTargetBounds: Rect? = null,
        onNavigate: () -> Unit
    ) {
        startForwardTransition(
            itemKey = "anime_$animeId",
            posterUrl = posterUrl,
            bounds = bounds,
            estimatedTargetBounds = estimatedTargetBounds,
            onNavigate = onNavigate
        )
    }

    fun updateTargetBounds(bounds: Rect) {
        if (bounds.width > 0 && bounds.height > 0) {
            if (targetBounds == null || (phase == SharedTransitionPhase.FORWARD && progress.value < 0.05f)) {
                targetBounds = bounds
            }
        }
    }

    fun returnBack(onComplete: () -> Unit) {
        reset()
        onComplete()
    }

    fun reset() {
        phase = SharedTransitionPhase.IDLE
        activeItemKey = null
        activePosterUrl = null
        sourceBounds = null
        targetBounds = null
        scope.launch {
            progress.snapTo(0f)
            settle.snapTo(0f)
        }
    }
}

val LocalSharedPosterCoordinator = compositionLocalOf<SharedPosterCoordinator?> {
    null
}

@Composable
fun rememberSharedPosterCoordinator(): SharedPosterCoordinator {
    val scope = rememberCoroutineScope()
    return remember { SharedPosterCoordinator(scope) }
}

/**
 * High-performance window-level overlay that renders the shared anime poster
 * traveling smoothly between card position and hero banner without any recomposition
 * jank, real-time blurs, or duplicate image decodes.
 */
@Composable
fun SharedPosterOverlay(
    coordinator: SharedPosterCoordinator,
    modifier: Modifier = Modifier
) {
    // Disabled: replaced by clean unified screen transitions without overlapping cards
    return
}
