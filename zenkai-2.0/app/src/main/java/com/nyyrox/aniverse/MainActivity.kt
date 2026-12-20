package com.nyyrox.aniverse

import android.app.PictureInPictureParams
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.geometry.Rect
import com.nyyrox.aniverse.data.mapping.AnimeMappingRepository
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.ui2.cast.CastDetailScreen
import com.nyyrox.aniverse.ui2.cast.CastDetailViewModel
import com.nyyrox.aniverse.ui2.music.FullMusicPlayerScreen
import com.nyyrox.aniverse.ui2.music.MusicPlayerViewModel
import com.nyyrox.aniverse.ui2.components.FloatingNavBar
import com.nyyrox.aniverse.ui2.components.LocalTopScrollProgress
import com.nyyrox.aniverse.ui2.components.ZenkaiConfirmDialog
import com.nyyrox.aniverse.ui2.components.ZenkaiMiniPlayer
import com.nyyrox.aniverse.ui2.components.ZenkaiNavTab
import com.nyyrox.aniverse.ui2.detail.CardToDetailTransitionOverlay
import com.nyyrox.aniverse.ui2.detail.CardTransitionKind
import com.nyyrox.aniverse.ui2.detail.CardTransitionRequest
import com.nyyrox.aniverse.ui2.detail.MediaDetailScreen
import com.nyyrox.aniverse.ui2.detail.MediaDetailViewModel
import com.nyyrox.aniverse.ui2.home.HomeConfigViewModel
import com.nyyrox.aniverse.ui2.home.HomeFeedViewModel
import com.nyyrox.aniverse.ui2.home.HomeRoute
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.library.LibraryScreen
import com.nyyrox.aniverse.ui2.library.WatchStatus
import com.nyyrox.aniverse.ui2.library.WatchlistStore
import com.nyyrox.aniverse.ui2.motion.LocalAnimSpeed
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.motion.rememberZenkaiHaptics
import com.nyyrox.aniverse.ui2.player.PlaybackNotificationHelper
import com.nyyrox.aniverse.ui2.player.VideoPlayerRequest
import com.nyyrox.aniverse.ui2.player.WatchHistoryItem
import com.nyyrox.aniverse.ui2.player.WatchHistoryStore
import com.nyyrox.aniverse.ui2.player.ZenkaiVideoPlayerScreen
import kotlinx.coroutines.launch
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.search.UnifiedSearchRoute
import com.nyyrox.aniverse.ui2.search.UnifiedSearchViewModel
import com.nyyrox.aniverse.ui2.settings.AppearanceViewModel
import com.nyyrox.aniverse.ui2.settings.ExtensionsViewModel
import com.nyyrox.aniverse.ui2.settings.MusicSettingsViewModel
import com.nyyrox.aniverse.ui2.settings.SettingsPageId
import com.nyyrox.aniverse.ui2.settings.SettingsRoute
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

class MainActivity : ComponentActivity() {
    companion object {
        @Volatile
        var isVideoPlayerActive: Boolean = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        AnimeMappingRepository.init(applicationContext)
        MonochromeSessionManager.init(applicationContext)
        PlaybackNotificationHelper.ensureChannel(applicationContext)
        setContent {
            ZenkaiTheme {
                ZenkaiAppShell()
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isVideoPlayerActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }
}

@Composable
private fun ZenkaiAppShell(
    homeConfigViewModel: HomeConfigViewModel = viewModel(),
    homeFeedViewModel: HomeFeedViewModel = viewModel(),
    searchViewModel: UnifiedSearchViewModel = viewModel(),
    detailViewModel: MediaDetailViewModel = viewModel(),
    castDetailViewModel: CastDetailViewModel = viewModel(),
    appearanceViewModel: AppearanceViewModel = viewModel(),
    musicSettingsViewModel: MusicSettingsViewModel = viewModel(),
    musicPlayerViewModel: MusicPlayerViewModel = viewModel(),
    extensionsViewModel: ExtensionsViewModel = viewModel(),
) {
    val appearance by appearanceViewModel.state.collectAsState()
    val homeConfig by homeConfigViewModel.config.collectAsState()
    val detailState by detailViewModel.state.collectAsState()
    val castDetailState by castDetailViewModel.state.collectAsState()
    val musicSettings by musicSettingsViewModel.state.collectAsState()
    val musicState by musicPlayerViewModel.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val watchHistory by remember(context) { WatchHistoryStore.observe(context) }.collectAsState(initial = emptyList())
    val watchlist by remember(context) { WatchlistStore.observe(context) }.collectAsState(initial = emptyList())
    val haptics = rememberZenkaiHaptics(appearance.hapticStrength)
    val hazeState = remember { HazeState() }
    val topScrollProgress = remember { mutableFloatStateOf(0f) }

    var selectedTab by rememberSaveable { mutableStateOf(ZenkaiNavTab.Home) }
    var searchFocusToken by rememberSaveable { mutableIntStateOf(0) }
    var settingsInitialPage by remember { mutableStateOf<SettingsPageId?>(null) }
    var activeDetailItem by remember { mutableStateOf<SearchItem?>(null) }
    var activeCastItem by remember { mutableStateOf<SearchItem?>(null) }
    var activePlayerRequest by remember { mutableStateOf<VideoPlayerRequest?>(null) }
    var isVideoMinimized by remember { mutableStateOf(false) }
    var activeTransition by remember { mutableStateOf<CardTransitionRequest?>(null) }
    var pendingRemoveHistory by remember { mutableStateOf<WatchHistoryItem?>(null) }

    val parseEpisodeNumber: (String) -> Int = { unitId ->
        Regex("""_e(\d+)|ep_(\d+)""").find(unitId)?.groupValues
            ?.drop(1)?.firstOrNull { it.isNotBlank() }?.toIntOrNull() ?: 1
    }

    val openCast: (SearchItem) -> Unit = { cast ->
        activeCastItem = cast
        castDetailViewModel.load(cast)
    }

    val openDetailWithOrigin: (SearchItem, CardTransitionKind, Rect?) -> Unit = { item, kind, bounds ->
        if (item.media == Media.MUSIC) {
            activeCastItem = null
            activePlayerRequest = null
            isVideoMinimized = false
            musicPlayerViewModel.playSearchItem(item, expand = true)
        } else {
            activeCastItem = null
            activeTransition = CardTransitionRequest(item = item, kind = kind, sourceBounds = bounds)
            detailViewModel.load(item)
        }
    }

    val openDetail: (SearchItem) -> Unit = { item ->
        openDetailWithOrigin(item, CardTransitionKind.MEDIA_CARD, null)
    }

    CompositionLocalProvider(
        LocalZenkaiHaptics provides haptics,
        LocalReduceMotion provides appearance.reduceMotion,
        LocalAnimSpeed provides appearance.animationSpeed,
        LocalTopScrollProgress provides topScrollProgress,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZenkaiTokens.Background),
        ) {
            androidx.compose.runtime.LaunchedEffect(musicSettings.quality, musicSettings.sourcePriority) {
                musicPlayerViewModel.applySettings(musicSettings.quality, musicSettings.sourcePriority)
            }
            androidx.compose.runtime.LaunchedEffect(activePlayerRequest, isVideoMinimized) {
                MainActivity.isVideoPlayerActive = activePlayerRequest != null && !isVideoMinimized
                if (activePlayerRequest == null && !musicState.hasTrack) {
                    PlaybackNotificationHelper.dismiss(context)
                }
            }

            AnimatedContent(
                targetState = activeDetailItem,
                transitionSpec = {
                    if (appearance.reduceMotion) {
                        fadeIn(tween(140)) togetherWith fadeOut(tween(140))
                    } else if (activeTransition != null) {
                        fadeIn(tween(420, easing = ZenkaiMotion.FastOutSlowIn)) togetherWith
                            fadeOut(tween(420, easing = ZenkaiMotion.FastOutSlowIn))
                    } else {
                        val easing = ZenkaiMotion.FastOutSlowIn
                        if (targetState != null) {
                            (fadeIn(tween(380, easing = easing)) + scaleIn(tween(380, easing = easing), initialScale = 0.97f)) togetherWith
                                (fadeOut(tween(320, easing = easing)) + scaleOut(tween(320, easing = easing), targetScale = 1.02f))
                        } else {
                            // Smooth fade + gentle scale exit when returning to the previous page
                            val backDur = ZenkaiMotion.scaledDuration(420, appearance.animationSpeed)
                            (fadeIn(tween(backDur, easing = easing)) + scaleIn(tween(backDur, easing = easing), initialScale = 1.02f)) togetherWith
                                (fadeOut(tween(backDur, easing = easing)) + scaleOut(tween(backDur, easing = easing), targetScale = 0.95f))
                        }
                    }
                },
                label = "root_detail_nav",
            ) { detailTarget ->
                if (detailTarget != null && detailState != null) {
                    val curDetail = detailState!!
                    val savedStatus = watchlist.firstOrNull {
                        it.id == curDetail.item.id && it.mediaName == curDetail.item.media.name
                    }?.status
                    MediaDetailScreen(
                        state = curDetail,
                        hazeState = hazeState,
                        onBack = { activeDetailItem = null },
                        onSelectSeason = detailViewModel::selectSeason,
                        currentWatchStatus = savedStatus,
                        onSetWatchStatus = { status ->
                            scope.launch {
                                if (status == null) {
                                    WatchlistStore.remove(context, curDetail.item.id, curDetail.item.media)
                                } else {
                                    WatchlistStore.setStatus(
                                        context = context,
                                        id = curDetail.item.id,
                                        media = curDetail.item.media,
                                        title = curDetail.title,
                                        subtitle = curDetail.metaLine,
                                        imageUrl = curDetail.posterUrl ?: curDetail.backdropUrl,
                                        status = status,
                                    )
                                }
                            }
                        },
                        onPrimaryAction = { st ->
                            if (st.item.media == Media.ANIME || st.item.media == Media.MOVIES || st.item.media == Media.SERIES) {
                                val firstEp = st.units.firstOrNull()
                                activePlayerRequest = VideoPlayerRequest(
                                    id = st.item.id,
                                    media = st.item.media,
                                    title = st.title,
                                    metaLine = st.metaLine,
                                    synopsis = st.synopsis,
                                    posterUrl = st.posterUrl ?: st.backdropUrl,
                                    season = st.selectedSeason,
                                    episode = firstEp?.let { parseEpisodeNumber(it.id) } ?: 1,
                                    episodeTitle = firstEp?.title,
                                    seasons = st.seasons,
                                    units = st.units,
                                    related = st.related,
                                )
                            }
                        },
                        onSelectUnit = { st, unit ->
                            if (st.item.media == Media.ANIME || st.item.media == Media.MOVIES || st.item.media == Media.SERIES) {
                                activePlayerRequest = VideoPlayerRequest(
                                    id = st.item.id,
                                    media = st.item.media,
                                    title = st.title,
                                    metaLine = st.metaLine,
                                    synopsis = st.synopsis,
                                    posterUrl = st.posterUrl ?: st.backdropUrl,
                                    season = st.selectedSeason,
                                    episode = parseEpisodeNumber(unit.id),
                                    episodeTitle = unit.title,
                                    seasons = st.seasons,
                                    units = st.units,
                                    related = st.related,
                                )
                            }
                        },
                        onSelectRelated = openDetail,
                        onSelectCast = openCast,
                    )
                } else {
                    androidx.compose.runtime.LaunchedEffect(musicSettings.quality, musicSettings.sourcePriority) {
                musicPlayerViewModel.applySettings(musicSettings.quality, musicSettings.sourcePriority)
            }
            androidx.compose.runtime.LaunchedEffect(activePlayerRequest, isVideoMinimized) {
                MainActivity.isVideoPlayerActive = activePlayerRequest != null && !isVideoMinimized
                if (activePlayerRequest == null && !musicState.hasTrack) {
                    PlaybackNotificationHelper.dismiss(context)
                }
            }

            AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val d = if (appearance.reduceMotion) 120 else 260
                            fadeIn(tween(d, easing = ZenkaiMotion.FastOutSlowIn)) togetherWith
                                fadeOut(tween((d * 0.85f).toInt(), easing = ZenkaiMotion.FastOutSlowIn))
                        },
                        label = "tab_fade_nav",
                    ) { tab ->
                        when (tab) {
                            ZenkaiNavTab.Home -> {
                                HomeRoute(
                                    homeConfig = homeConfig,
                                    feedViewModel = homeFeedViewModel,
                                    hazeState = hazeState,
                                    onSearchClick = {
                                        selectedTab = ZenkaiNavTab.Search
                                        searchFocusToken++
                                    },
                                    onOpenExtensions = {
                                        settingsInitialPage = SettingsPageId.EXTENSIONS
                                        selectedTab = ZenkaiNavTab.Settings
                                    },
                                    onOpenSection = { section ->
                                        section.media?.let { m ->
                                            searchViewModel.selectChip(m)
                                        }
                                        selectedTab = ZenkaiNavTab.Search
                                    },
                                    onOpenItem = openDetail,
                                    onOpenItemWithOrigin = openDetailWithOrigin,
                                    onPlayHeroDirect = { h ->
                                        if (h.media == Media.ANIME || h.media == Media.MOVIES || h.media == Media.SERIES) {
                                            activePlayerRequest = VideoPlayerRequest(
                                                id = h.id,
                                                media = h.media,
                                                title = h.title,
                                                metaLine = h.subtitle,
                                                posterUrl = h.imageUrl,
                                            )
                                        } else {
                                            openDetail(
                                                SearchItem(h.id, h.media, h.title, h.subtitle, h.imageUrl, h.sourceKey),
                                            )
                                        }
                                    },
                                    continueItems = watchHistory,
                                    onResumeHistory = { cw ->
                                        activePlayerRequest = VideoPlayerRequest(
                                            id = cw.id,
                                            media = cw.media,
                                            title = cw.title,
                                            posterUrl = cw.imageUrl,
                                            season = cw.season,
                                            episode = cw.episode,
                                            episodeTitle = cw.episodeTitle,
                                            initialPositionMs = cw.positionMs,
                                        )
                                    },
                                    onRequestRemoveHistory = { cw -> pendingRemoveHistory = cw },
                                )
                            }
                            ZenkaiNavTab.Search -> {
                                UnifiedSearchRoute(
                                    viewModel = searchViewModel,
                                    homeConfig = homeConfig,
                                    trendingItems = homeFeedViewModel.trendingForSearch(),
                                    focusRequestToken = searchFocusToken,
                                    hazeState = hazeState,
                                    onOpenResult = openDetail,
                                    onAvatarClick = {
                                        settingsInitialPage = null
                                        selectedTab = ZenkaiNavTab.Settings
                                    },
                                )
                            }
                            ZenkaiNavTab.Library -> {
                                LibraryScreen(
                                    watchlist = watchlist,
                                    continueItems = watchHistory,
                                    hazeState = hazeState,
                                    onOpenItem = openDetail,
                                    onResumeHistory = { cw ->
                                        activePlayerRequest = VideoPlayerRequest(
                                            id = cw.id,
                                            media = cw.media,
                                            title = cw.title,
                                            posterUrl = cw.imageUrl,
                                            season = cw.season,
                                            episode = cw.episode,
                                            episodeTitle = cw.episodeTitle,
                                            initialPositionMs = cw.positionMs,
                                        )
                                    },
                                    onRequestRemoveHistory = { cw -> pendingRemoveHistory = cw },
                                )
                            }
                            ZenkaiNavTab.Settings -> {
                                val recentQueries by searchViewModel.recentQueries.collectAsState()
                                SettingsRoute(
                                    homeConfigViewModel = homeConfigViewModel,
                                    appearanceViewModel = appearanceViewModel,
                                    musicSettingsViewModel = musicSettingsViewModel,
                                    extensionsViewModel = extensionsViewModel,
                                    recentSearchCount = recentQueries.size,
                                    initialPage = settingsInitialPage,
                                    hazeState = hazeState,
                                )
                            }
                        }
                    }
                }
            }

            androidx.compose.runtime.LaunchedEffect(musicSettings.quality, musicSettings.sourcePriority) {
                musicPlayerViewModel.applySettings(musicSettings.quality, musicSettings.sourcePriority)
            }
            androidx.compose.runtime.LaunchedEffect(activePlayerRequest, isVideoMinimized) {
                MainActivity.isVideoPlayerActive = activePlayerRequest != null && !isVideoMinimized
                if (activePlayerRequest == null && !musicState.hasTrack) {
                    PlaybackNotificationHelper.dismiss(context)
                }
            }

            AnimatedContent(
                targetState = activeCastItem,
                transitionSpec = {
                    val easing = ZenkaiMotion.FastOutSlowIn
                    if (appearance.reduceMotion) {
                        fadeIn(tween(140)) togetherWith fadeOut(tween(140))
                    } else if (targetState != null) {
                        (fadeIn(tween(360, easing = easing)) + scaleIn(tween(360, easing = easing), initialScale = 0.97f)) togetherWith
                            fadeOut(tween(240, easing = easing))
                    } else {
                        val backDur = ZenkaiMotion.scaledDuration(400, appearance.animationSpeed)
                        fadeIn(tween(backDur, easing = easing)) togetherWith
                            (fadeOut(tween(backDur, easing = easing)) + scaleOut(tween(backDur, easing = easing), targetScale = 0.95f))
                    }
                },
                label = "cast_bio_overlay",
            ) { castTarget ->
                if (castTarget != null && castDetailState != null) {
                    CastDetailScreen(
                        state = castDetailState!!,
                        onBack = { activeCastItem = null },
                        onSelectWork = { work, kind, bounds ->
                            openDetailWithOrigin(work, kind, bounds)
                        },
                    )
                }
            }

            activeTransition?.let { req ->
                CardToDetailTransitionOverlay(
                    request = req,
                    detailState = detailState,
                    onDetailReadyToReveal = {
                        activeDetailItem = req.item
                    },
                    onFinished = {
                        activeTransition = null
                    },
                )
            }

            androidx.compose.runtime.LaunchedEffect(musicSettings.quality, musicSettings.sourcePriority) {
                musicPlayerViewModel.applySettings(musicSettings.quality, musicSettings.sourcePriority)
            }
            androidx.compose.runtime.LaunchedEffect(activePlayerRequest, isVideoMinimized) {
                MainActivity.isVideoPlayerActive = activePlayerRequest != null && !isVideoMinimized
                if (activePlayerRequest == null && !musicState.hasTrack) {
                    PlaybackNotificationHelper.dismiss(context)
                }
            }

            // Keep ZenkaiVideoPlayerScreen mounted even when minimized so ExoPlayer NEVER reloads!
            activePlayerRequest?.let { playerReq ->
                androidx.compose.runtime.key(playerReq.id, playerReq.media) {
                    ZenkaiVideoPlayerScreen(
                        request = playerReq,
                        isMinimized = isVideoMinimized,
                        onMinimizedChange = { isVideoMinimized = it },
                        onBack = {
                            isVideoMinimized = false
                            activePlayerRequest = null
                        },
                        onMinimize = {
                            isVideoMinimized = true
                        },
                        onSelectRelated = { rel ->
                            isVideoMinimized = false
                            activePlayerRequest = null
                            openDetail(rel)
                        },
                    )
                }
            }

            ZenkaiConfirmDialog(
                visible = pendingRemoveHistory != null,
                title = "Remove from Continue Watching?",
                message = pendingRemoveHistory?.let { "Remove \"${it.title}\" from your Continue Watching history?" }.orEmpty(),
                confirmLabel = "Remove",
                cancelLabel = "Cancel",
                onConfirm = {
                    val target = pendingRemoveHistory
                    pendingRemoveHistory = null
                    if (target != null) {
                        scope.launch {
                            WatchHistoryStore.removeShow(context, target.id, target.mediaName)
                        }
                    }
                },
                onDismiss = { pendingRemoveHistory = null },
            )

            if (activeDetailItem == null && activeTransition == null && (activePlayerRequest == null || isVideoMinimized) && !musicState.isExpanded) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    val activeMusicTrack = musicState.currentTrack
                    if (activeMusicTrack != null && (activePlayerRequest == null || !isVideoMinimized)) {
                        ZenkaiMiniPlayer(
                            title = activeMusicTrack.title,
                            subtitle = buildString {
                                append(activeMusicTrack.artist)
                                musicState.qualityBadge?.let { append(" · $it") }
                            },
                            artworkUrl = activeMusicTrack.imageUrl,
                            isPlaying = musicState.isPlaying,
                            onTogglePlayPause = musicPlayerViewModel::togglePlayPause,
                            onNext = musicPlayerViewModel::next,
                            onPrev = musicPlayerViewModel::prev,
                            onExpand = musicPlayerViewModel::expand,
                            onDismiss = musicPlayerViewModel::dismiss,
                            hazeState = hazeState,
                        )
                    }
                    FloatingNavBar(
                        selectedTab = selectedTab,
                        onTabSelected = { tab, _ ->
                            if (tab == ZenkaiNavTab.Settings) {
                                settingsInitialPage = null
                            }
                            selectedTab = tab
                        },
                        onSearchDoubleTap = {
                            selectedTab = ZenkaiNavTab.Search
                            searchFocusToken++
                        },
                        hazeState = hazeState,
                    )
                }
            }

            BackHandler(enabled = musicState.isExpanded) {
                musicPlayerViewModel.collapse()
            }

            AnimatedVisibility(
                visible = musicState.isExpanded && musicState.hasTrack,
                enter = slideInVertically(
                    animationSpec = ZenkaiMotion.NavSlide,
                    initialOffsetY = { it / 2 },
                ) + fadeIn(animationSpec = tween(220)) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = ZenkaiMotion.Morph,
                ),
                exit = slideOutVertically(
                    animationSpec = ZenkaiMotion.NavSlide,
                    targetOffsetY = { it / 2 },
                ) + fadeOut(animationSpec = tween(180)) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = ZenkaiMotion.Morph,
                ),
            ) {
                FullMusicPlayerScreen(
                    state = musicState,
                    onCollapse = musicPlayerViewModel::collapse,
                    onTogglePlayPause = musicPlayerViewModel::togglePlayPause,
                    onNext = musicPlayerViewModel::next,
                    onPrev = musicPlayerViewModel::prev,
                    onSeek = musicPlayerViewModel::seekTo,
                    onToggleShuffle = musicPlayerViewModel::toggleShuffle,
                    onCycleRepeat = musicPlayerViewModel::cycleRepeat,
                    onToggleLyrics = musicPlayerViewModel::toggleLyrics,
                    onSelectCandidate = musicPlayerViewModel::selectCandidate,
                    onRetry = musicPlayerViewModel::retryCurrent,
                )
            }
        }
    }
}
