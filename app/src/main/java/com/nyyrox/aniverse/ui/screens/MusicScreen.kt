package com.nyyrox.aniverse.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.metrolist.innertubex.pages.*
import com.nyyrox.aniverse.data.music.MusicPlayerState
import com.nyyrox.aniverse.data.music.MusicRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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
    var miniArtCenterWindow by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(Unit) { MusicRepository.init(context) }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    val stack = remember { mutableStateListOf<YTItem>() }
    val saved = rememberSaveableStateHolder()
    val hasSong = playerValue { it.currentSong != null }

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
            Box {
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
                            onArtPositioned = { miniArtCenterWindow = it },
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

                AnimatedVisibility(
                    visible = playerOpen && hasSong,
                    enter = slideInVertically(tween(300)) { it },
                    exit = slideOutVertically(tween(250)) { it },
                ) {
                    NowPlayingScreen(
                        onMinimize = { playerOpen = false },
                        miniArtCenterWindow = miniArtCenterWindow,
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
            }
        }
    }
}
