package com.nyyrox.aniverse.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.metrolist.innertubex.pages.*
import com.nyyrox.aniverse.data.music.MusicPlayerState
import com.nyyrox.aniverse.data.music.MusicRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val MusicColors = darkColorScheme(
    primary = Color(0xFFF5F5F5),
    onPrimary = Color(0xFF000000),
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceVariant = Color(0xFF111113),
    surfaceContainer = Color(0xFF000000),
    secondaryContainer = Color(0x22FFFFFF),
    onSecondaryContainer = Color(0xFFF5F5F5),
    onBackground = Color(0xFFF5F5F5),
    onSurface = Color(0xFFF5F5F5),
    onSurfaceVariant = Color(0x99FFFFFF),
)

/** Recomposes only when the selected value changes, not on every position tick. */
@Composable
internal fun <T> playerValue(select: (MusicPlayerState) -> T): T {
    val flow = remember { MusicRepository.playerState.map(select).distinctUntilChanged() }
    return flow.collectAsState(select(MusicRepository.playerState.value)).value
}

private data class Dest(val key: String, val depth: Int, val tab: Int, val item: YTItem?)

@Composable
fun MusicScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    var miniArtBounds by remember { mutableStateOf(Rect.Zero) }
    var fullArtBounds by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(Unit) { MusicRepository.init(context) }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    val morphAnim = remember { Animatable(if (playerOpen) 0f else 1f) }
    val stack = remember { mutableStateListOf<YTItem>() }
    val saved = rememberSaveableStateHolder()
    val currentSong = playerValue { it.currentSong }
    val hasSong = currentSong != null

    LaunchedEffect(playerOpen, hasSong) {
        if (!hasSong) {
            playerOpen = false
            morphAnim.snapTo(1f)
            return@LaunchedEffect
        }
        val target = if (playerOpen) 0f else 1f
        if (morphAnim.value != target) {
            morphAnim.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = if (playerOpen) 340 else 280,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    val morphValue = morphAnim.value.coerceIn(0f, 1f)
    val isPlayerMounted = hasSong && (playerOpen || morphValue < 0.999f)
    val isSharedMorphing = isPlayerMounted &&
        morphValue > 0.001f &&
        morphValue < 0.999f &&
        miniArtBounds.width > 1f &&
        fullArtBounds.width > 1f

    val open: (YTItem, List<SongItem>) -> Unit = { item, queue ->
        if (item is SongItem) MusicRepository.playSong(item, queue.ifEmpty { listOf(item) })
        else stack.add(item)
    }

    BackHandler {
        when {
            playerOpen -> playerOpen = false
            stack.isNotEmpty() -> stack.removeAt(stack.lastIndex)
            tab != 0 -> tab = 0
            else -> onBack()
        }
    }

    MaterialTheme(colorScheme = MusicColors) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.onGloballyPositioned { rootOffset = it.positionInRoot() }) {
                Column(Modifier.fillMaxSize()) {
                    val item = stack.lastOrNull()
                    val dest = Dest(
                        key = if (item == null) "tab$tab" else "d${stack.size}-${item.title}",
                        depth = stack.size,
                        tab = tab,
                        item = item,
                    )

                    val isEdgeToEdgeHero = dest.item is ArtistItem
                    AnimatedContent(
                        targetState = dest,
                        contentKey = { it.key },
                        transitionSpec = {
                            val dir = targetState.depth.compareTo(initialState.depth)
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { dir * it / 5 }) togetherWith fadeOut(tween(120))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(if (isEdgeToEdgeHero) Modifier else Modifier.statusBarsPadding()),
                        label = "nav",
                    ) { d ->
                        saved.SaveableStateProvider(d.key) {
                            val back: () -> Unit = { stack.removeLastOrNull() }
                            when {
                                d.item is BrowseLink -> GenreScreen(d.item, back, open)
                                d.item != null -> CollectionScreen(d.item, back, open)
                                d.tab == 0 -> ListenNowScreen(onBack, open)
                                d.tab == 1 -> BrowseScreen(open)
                                d.tab == 2 -> DownloadsLibraryScreen(open)
                                else -> SearchScreen(open)
                            }
                        }
                    }

                    AnimatedVisibility(hasSong) {
                        MiniPlayer(
                            onExpand = { playerOpen = true },
                            onArtBoundsPositioned = { miniArtBounds = it },
                            hideArt = isSharedMorphing,
                        )
                    }

                    NavigationBar(
                        containerColor = Color(0xFF000000),
                        modifier = Modifier.pointerInput(hasSong) {
                            if (!hasSong) return@pointerInput
                            var accY = 0f
                            detectVerticalDragGestures(
                                onDragStart = { accY = 0f },
                                onDragEnd = {
                                    if (accY < -44f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        playerOpen = true
                                    }
                                    accY = 0f
                                },
                                onDragCancel = { accY = 0f },
                            ) { _, dy -> accY += dy }
                        },
                    ) {
                        listOf(
                            "Listen Now" to Icons.Default.PlayCircle,
                            "Explore" to Icons.Default.GridView,
                            "Downloads" to Icons.Default.Download,
                            "Search" to Icons.Default.Search,
                        ).forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    tab = i
                                    stack.clear()
                                },
                                icon = { Icon(icon, null) },
                                label = { Text(label, maxLines = 1) },
                            )
                        }
                    }
                }

                if (isPlayerMounted) {
                    NowPlayingScreen(
                        onMinimize = { playerOpen = false },
                        morph = morphValue,
                        hideArt = isSharedMorphing,
                        onFullArtPositioned = { fullArtBounds = it },
                        onDragMorph = { m ->
                            scope.launch { morphAnim.snapTo(m.coerceIn(0f, 1f)) }
                        },
                        onDragSettle = { commit ->
                            if (commit) {
                                playerOpen = false
                            } else {
                                scope.launch {
                                    morphAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                                    )
                                }
                            }
                        },
                        onOpenArtist = { artist ->
                            playerOpen = false
                            stack.add(artist)
                        },
                        onOpenAlbum = { album ->
                            playerOpen = false
                            stack.add(album)
                        },
                    )
                }

                if (isSharedMorphing && currentSong != null) {
                    val t = morphValue
                    val left = fullArtBounds.left + (miniArtBounds.left - fullArtBounds.left) * t - rootOffset.x
                    val top = fullArtBounds.top + (miniArtBounds.top - fullArtBounds.top) * t - rootOffset.y
                    val widthPx = fullArtBounds.width + (miniArtBounds.width - fullArtBounds.width) * t
                    val heightPx = fullArtBounds.height + (miniArtBounds.height - fullArtBounds.height) * t
                    val corner = lerp(24.dp, 13.dp, t)
                    with(density) {
                        Art(
                            url = currentSong.thumbnail,
                            modifier = Modifier
                                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                                .size(width = widthPx.toDp(), height = heightPx.toDp()),
                            shape = RoundedCornerShape(corner),
                        )
                    }
                }
            }
        }
    }
}
