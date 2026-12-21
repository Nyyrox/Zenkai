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
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.geometry.Rect
import com.nyyrox.aniverse.data.download.ZenkaiDownloadManager
import com.nyyrox.aniverse.data.mapping.AnimeMappingRepository
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.ui2.cast.CastDetailScreen
import com.nyyrox.aniverse.ui2.cast.CastDetailViewModel
import com.nyyrox.aniverse.ui2.explore.MediaExploreScreen
import com.nyyrox.aniverse.ui2.hub.ZenkaiHubMoreScreen
import com.nyyrox.aniverse.ui2.livetv.LiveTvScreen
import com.nyyrox.aniverse.ui2.music.FullMusicPlayerScreen
import com.nyyrox.aniverse.ui2.music.MusicAppModeScreen
import com.nyyrox.aniverse.ui2.music.MusicAppTab
import com.nyyrox.aniverse.ui2.music.MusicCollectionRequest
import com.nyyrox.aniverse.ui2.music.MusicCollectionScreen
import com.nyyrox.aniverse.ui2.music.MusicExploreScreen
import com.nyyrox.aniverse.ui2.music.MusicPlayerViewModel
import com.nyyrox.aniverse.ui2.music.detectMusicCollectionKind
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
        ZenkaiDownloadManager.ensureChannel(applicationContext)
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
    var videoCollapseProgress by remember { mutableFloatStateOf(1f) }
    var activeMusicCollection by remember { mutableStateOf<MusicCollectionRequest?>(null) }
    var showMusicExplore by remember { mutableStateOf(false) }
    var musicAppTab by remember { mutableStateOf(MusicAppTab.HOME) }
    var activeAppMode by remember { mutableStateOf<Media?>(null) }
    var activeMediaExplore by remember { mutableStateOf<Media?>(null) }
    var mediaExploreSearchMode by remember { mutableStateOf(false) }
    var showLiveTv by remember { mutableStateOf(false) }
    var liveTvSportsMode by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var isOnboarded by remember(context) { mutableStateOf(com.nyyrox.aniverse.ui2.settings.ZenkaiUserPrefs.isOnboarded(context)) }
    val monochromeVerified by MonochromeSessionManager.hasValidSession.collectAsState()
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
            val colKind = detectMusicCollectionKind(item.id, item.subtitle)
            if (colKind != null) {
                activeMusicCollection = MusicCollectionRequest(
                    id = item.id,
                    title = item.title,
                    subtitle = item.subtitle,
                    imageUrl = item.imageUrl,
                    kind = colKind,
                )
            } else {
                activePlayerRequest = null
                isVideoMinimized = false
                musicPlayerViewModel.playSearchItem(item, expand = true)
            }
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
                        modifier = Modifier.hazeSource(hazeState),
                        transitionSpec = {
                            val d = if (appearance.reduceMotion) 120 else 260
                            fadeIn(tween(d, easing = ZenkaiMotion.FastOutSlowIn)) togetherWith
                                fadeOut(tween((d * 0.85f).toInt(), easing = ZenkaiMotion.FastOutSlowIn))
                        },
                        label = "tab_fade_nav",
                    ) { tab ->
                        when (tab) {
                            ZenkaiNavTab.Home -> {
                                val scopedMode = activeAppMode?.takeIf { it != Media.MUSIC }
                                val effectiveHomeConfig = remember(homeConfig, scopedMode) {
                                    if (scopedMode == null) homeConfig
                                    else homeConfig.copy(
                                        media = listOf(scopedMode),
                                        sections = homeConfig.sections.filter {
                                            it.media == scopedMode || it.kind == com.nyyrox.aniverse.ui2.home.SectionKind.CONTINUE
                                        },
                                    )
                                }
                                val effectiveContinue = remember(watchHistory, scopedMode) {
                                    if (scopedMode == null) watchHistory
                                    else watchHistory.filter { it.media == scopedMode }
                                }
                                HomeRoute(
                                    homeConfig = effectiveHomeConfig,
                                    feedViewModel = homeFeedViewModel,
                                    hazeState = hazeState,
                                    onSearchClick = {
                                        scopedMode?.let { searchViewModel.selectChip(it) }
                                        selectedTab = ZenkaiNavTab.Search
                                        searchFocusToken++
                                    },
                                    onOpenExtensions = {
                                        settingsInitialPage = SettingsPageId.EXTENSIONS
                                        selectedTab = ZenkaiNavTab.Settings
                                    },
                                    onOpenSection = { section ->
                                        (section.media ?: scopedMode)?.let { m ->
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
                                    continueItems = effectiveContinue,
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
                                    scopedMedia = activeAppMode?.takeIf { it != Media.MUSIC },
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
                                    hasMiniPlayer = musicState.hasTrack || (activePlayerRequest != null && isVideoMinimized),
                                    hazeState = hazeState,
                                    onOpenMedia = { media ->
                                        activeAppMode = media
                                        if (media == Media.MUSIC) {
                                            activeMediaExplore = null
                                            musicAppTab = MusicAppTab.HOME
                                            showMusicExplore = true
                                        } else {
                                            showMusicExplore = false
                                            mediaExploreSearchMode = false
                                            activeMediaExplore = null
                                            selectedTab = ZenkaiNavTab.Home
                                        }
                                    },
                                    onOpenLiveTv = {
                                        liveTvSportsMode = false
                                        showLiveTv = true
                                    },
                                    onOpenSportsLive = {
                                        liveTvSportsMode = true
                                        showLiveTv = true
                                    },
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
                // Transition always renders above Explore overlays
                Box(modifier = Modifier.fillMaxSize()) {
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

            BackHandler(enabled = showSettingsOverlay) {
                showSettingsOverlay = false
            }

            AnimatedVisibility(
                visible = showSettingsOverlay,
                enter = fadeIn(tween(200)) + slideInVertically(ZenkaiMotion.NavSlide) { it / 6 },
                exit = fadeOut(tween(160)) + slideOutVertically(ZenkaiMotion.NavSlide) { it / 6 },
            ) {
                val recentQueries by searchViewModel.recentQueries.collectAsState()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZenkaiTokens.Background)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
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

            BackHandler(enabled = showLiveTv && activePlayerRequest == null) {
                showLiveTv = false
            }

            AnimatedVisibility(
                visible = showLiveTv && activePlayerRequest == null,
                enter = fadeIn(tween(220)) + slideInVertically(ZenkaiMotion.NavSlide) { it / 10 },
                exit = fadeOut(tween(180)) + slideOutVertically(ZenkaiMotion.NavSlide) { it / 10 },
            ) {
                LiveTvScreen(
                    hasMiniPlayer = musicState.hasTrack || (activePlayerRequest != null && isVideoMinimized),
                    initialCategory = if (liveTvSportsMode) "Sports" else "All",
                    playlistUrl = if (liveTvSportsMode) "https://iptv-org.github.io/iptv/categories/sports.m3u" else "https://iptv-org.github.io/iptv/languages/eng.m3u",
                    onBack = { showLiveTv = false },
                    onPlayChannel = { ch ->
                        activePlayerRequest = VideoPlayerRequest(
                            id = "livetv_${ch.streamUrl.hashCode()}",
                            media = Media.SERIES,
                            title = ch.name,
                            metaLine = "Live TV · ${ch.group}",
                            posterUrl = ch.logoUrl,
                            directStreamUrl = ch.streamUrl,
                        )
                    },
                    modifier = Modifier
                        .hazeSource(hazeState)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                )
            }

            BackHandler(enabled = showDownloads && !musicState.isExpanded) {
                showDownloads = false
            }

            AnimatedVisibility(
                visible = showDownloads,
                enter = fadeIn(tween(220)) + slideInVertically(ZenkaiMotion.NavSlide) { it / 10 },
                exit = fadeOut(tween(180)) + slideOutVertically(ZenkaiMotion.NavSlide) { it / 10 },
            ) {
                com.nyyrox.aniverse.ui2.downloads.DownloadsScreen(
                    onBack = { showDownloads = false },
                    onOpenSettings = {
                        showDownloads = false
                        settingsInitialPage = SettingsPageId.DOWNLOADS_STORAGE
                        selectedTab = ZenkaiNavTab.Settings
                    },
                    hasMiniPlayer = musicState.hasTrack || (activePlayerRequest != null && isVideoMinimized),
                    modifier = Modifier
                        .hazeSource(hazeState)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                )
            }

            BackHandler(enabled = activeMediaExplore != null && !musicState.isExpanded) {
                if (mediaExploreSearchMode) {
                    mediaExploreSearchMode = false
                } else {
                    activeMediaExplore = null
                }
            }

            AnimatedVisibility(
                visible = activeMediaExplore != null && activeDetailItem == null && activeCastItem == null,
                enter = fadeIn(tween(220)) + slideInVertically(ZenkaiMotion.NavSlide) { it / 10 },
                exit = fadeOut(tween(180)) + slideOutVertically(ZenkaiMotion.NavSlide) { it / 10 },
            ) {
                activeMediaExplore?.let { media ->
                    MediaExploreScreen(
                        media = media,
                        continueItems = watchHistory.filter { it.media == media },
                        hasMiniPlayer = musicState.hasTrack || (activePlayerRequest != null && isVideoMinimized),
                        searchMode = mediaExploreSearchMode,
                        onBack = {
                            if (mediaExploreSearchMode) {
                                mediaExploreSearchMode = false
                            } else {
                                activeMediaExplore = null
                            }
                        },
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
                        onOpenSearchForMedia = { m ->
                            activeMediaExplore = null
                            mediaExploreSearchMode = false
                            searchViewModel.selectChip(m)
                            selectedTab = ZenkaiNavTab.Search
                        },
                        modifier = Modifier.hazeSource(hazeState),
                    )
                }
            }

            BackHandler(enabled = showMusicExplore && activeMusicCollection == null && !musicState.isExpanded) {
                showMusicExplore = false
            }

            AnimatedVisibility(
                visible = showMusicExplore && activeDetailItem == null && activeCastItem == null && !showSettingsOverlay,
                enter = fadeIn(tween(220)) + slideInVertically(ZenkaiMotion.NavSlide) { it / 10 },
                exit = fadeOut(tween(180)) + slideOutVertically(ZenkaiMotion.NavSlide) { it / 10 },
            ) {
                MusicAppModeScreen(
                    activeTab = musicAppTab,
                    musicState = musicState,
                    hasMiniPlayer = musicState.hasTrack || (activePlayerRequest != null && isVideoMinimized),
                    onPlayTrack = { track, list, idx ->
                        activePlayerRequest = null
                        isVideoMinimized = false
                        musicPlayerViewModel.playTrack(track, list, idx, expand = true)
                    },
                    onPlayNext = musicPlayerViewModel::playNext,
                    onAddToQueue = musicPlayerViewModel::addToQueue,
                    onOpenCollection = { req -> activeMusicCollection = req },
                    onOpenMusicSettings = {
                        settingsInitialPage = SettingsPageId.MUSIC
                        showSettingsOverlay = true
                    },
                    modifier = Modifier.hazeSource(hazeState),
                )
            }

            BackHandler(enabled = activeMusicCollection != null) {
                activeMusicCollection = null
            }

            AnimatedVisibility(
                visible = activeMusicCollection != null,
                enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = ZenkaiMotion.Morph),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = ZenkaiMotion.Morph),
            ) {
                activeMusicCollection?.let { req ->
                    MusicCollectionScreen(
                        request = req,
                        hasMiniPlayer = musicState.hasTrack,
                        onBack = { activeMusicCollection = null },
                        onPlayTrack = { track, list, idx ->
                            activePlayerRequest = null
                            isVideoMinimized = false
                            musicPlayerViewModel.playTrack(track, list, idx, expand = true)
                        },
                        onPlayNext = musicPlayerViewModel::playNext,
                        onAddToQueue = musicPlayerViewModel::addToQueue,
                        onOpenCollection = { nested -> activeMusicCollection = nested },
                    )
                }
            }

            // Keep ZenkaiVideoPlayerScreen mounted even when minimized so ExoPlayer NEVER reloads!
            activePlayerRequest?.let { playerReq ->
                androidx.compose.runtime.key(playerReq.id, playerReq.media) {
                    ZenkaiVideoPlayerScreen(
                        request = playerReq,
                        isMinimized = isVideoMinimized,
                        onMinimizedChange = { isVideoMinimized = it },
                        onCollapseProgress = { p -> videoCollapseProgress = p },
                        hazeState = hazeState,
                        onBack = {
                            isVideoMinimized = false
                            videoCollapseProgress = 1f
                            activePlayerRequest = null
                        },
                        onMinimize = {
                            isVideoMinimized = true
                        },
                        onSelectRelated = { rel ->
                            isVideoMinimized = false
                            videoCollapseProgress = 1f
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

            val navSlideFraction = when {
                musicState.isExpanded -> 1f
                activePlayerRequest != null && !isVideoMinimized -> (1f - videoCollapseProgress).coerceIn(0f, 1f)
                else -> 0f
            }
            if (activeDetailItem == null && activeTransition == null && navSlideFraction < 0.99f) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            translationY = navSlideFraction * 180.dp.toPx()
                            alpha = (1f - navSlideFraction * 1.4f).coerceIn(0f, 1f)
                        },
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
                        selectedTab = if (showMusicExplore) {
                            when (musicAppTab) {
                                MusicAppTab.HOME -> ZenkaiNavTab.Home
                                MusicAppTab.SEARCH -> ZenkaiNavTab.Search
                                MusicAppTab.LIBRARY -> ZenkaiNavTab.Library
                            }
                        } else selectedTab,
                        onTabSelected = { tab, _ ->
                            if (showMusicExplore) {
                                when (tab) {
                                    ZenkaiNavTab.Home -> musicAppTab = MusicAppTab.HOME
                                    ZenkaiNavTab.Search -> musicAppTab = MusicAppTab.SEARCH
                                    ZenkaiNavTab.Library -> musicAppTab = MusicAppTab.LIBRARY
                                    ZenkaiNavTab.Settings -> {
                                        // Z opens Profile while REMEMBERING activeAppMode = Media.MUSIC!
                                        showMusicExplore = false
                                        selectedTab = ZenkaiNavTab.Settings
                                    }
                                }
                            } else if (activeAppMode == Media.MUSIC && selectedTab == ZenkaiNavTab.Settings) {
                                when (tab) {
                                    ZenkaiNavTab.Home -> { musicAppTab = MusicAppTab.HOME; showMusicExplore = true }
                                    ZenkaiNavTab.Search -> { musicAppTab = MusicAppTab.SEARCH; showMusicExplore = true }
                                    ZenkaiNavTab.Library -> { musicAppTab = MusicAppTab.LIBRARY; showMusicExplore = true }
                                    ZenkaiNavTab.Settings -> { settingsInitialPage = null }
                                }
                            } else {
                                when (tab) {
                                    ZenkaiNavTab.Settings -> {
                                        activeMediaExplore = null
                                        mediaExploreSearchMode = false
                                        settingsInitialPage = null
                                        selectedTab = ZenkaiNavTab.Settings
                                    }
                                    ZenkaiNavTab.Search -> {
                                        val mode = activeMediaExplore ?: activeAppMode
                                        if (mode != null && mode != Media.MUSIC) {
                                            searchViewModel.selectChip(mode)
                                        }
                                        activeMediaExplore = null
                                        mediaExploreSearchMode = false
                                        selectedTab = ZenkaiNavTab.Search
                                    }
                                    ZenkaiNavTab.Library -> {
                                        activeMediaExplore = null
                                        mediaExploreSearchMode = false
                                        selectedTab = ZenkaiNavTab.Library
                                    }
                                    ZenkaiNavTab.Home -> {
                                        activeMediaExplore = null
                                        mediaExploreSearchMode = false
                                        selectedTab = ZenkaiNavTab.Home
                                    }
                                }
                            }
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
                    onJumpToQueueIndex = musicPlayerViewModel::jumpToQueueIndex,
                    onRemoveFromQueue = musicPlayerViewModel::removeFromQueue,
                    onClearUpcoming = musicPlayerViewModel::clearUpcomingQueue,
                    onSetSpeed = musicPlayerViewModel::setPlaybackSpeed,
                    onSetSleepTimer = musicPlayerViewModel::setSleepTimerMinutes,
                    onSelectLyricsIndex = musicPlayerViewModel::selectLyricsOption,
                )
            }

            if (!isOnboarded) {
                com.nyyrox.aniverse.ui2.settings.WelcomeOnboardingScreen(
                    onFinished = { name ->
                        com.nyyrox.aniverse.ui2.settings.ZenkaiUserPrefs.saveUsername(context, name)
                        isOnboarded = true
                    },
                )
            }
        }
    }
}
