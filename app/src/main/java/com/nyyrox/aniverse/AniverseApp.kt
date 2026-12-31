package com.nyyrox.aniverse

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.nyyrox.aniverse.ui.components.LocalAppHazeState
import com.nyyrox.aniverse.ui.components.LocalChromeScrollState
import com.nyyrox.aniverse.ui.components.rememberLightweightBlurSupported
import com.nyyrox.aniverse.ui.theme.rememberGlassEnabled
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.components.CompulsoryUsernameDialog
import com.nyyrox.aniverse.ui.components.OttBottomDock
import com.nyyrox.aniverse.ui.components.OttProfileBubble
import com.nyyrox.aniverse.ui.screens.rememberHomePalette
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import com.styropyr0.prismal.LocalPrismalBackdrop
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.rememberZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.components.OttNavDrawer
import com.nyyrox.aniverse.ui.components.OttTopBar
import com.nyyrox.aniverse.ui.components.AniverseSidebarDrawer
import com.nyyrox.aniverse.ui.components.ZenkaiAdaptiveRail
import com.nyyrox.aniverse.ui.components.rememberChromeScrollState
import com.nyyrox.aniverse.ui.screens.AiringScreen
import com.nyyrox.aniverse.ui.screens.AvatarPickerScreen
import com.nyyrox.aniverse.ui.screens.BannerPickerScreen
import com.nyyrox.aniverse.ui.screens.BrowseScreen
import com.nyyrox.aniverse.ui.screens.DiscoverScreen
import com.nyyrox.aniverse.ui.screens.AscensionScreen
import com.nyyrox.aniverse.ui.screens.CommunityScreen
import com.nyyrox.aniverse.ui.screens.ZenkaiHubScreen
import com.nyyrox.aniverse.ui.screens.MessagesInboxScreen
import com.nyyrox.aniverse.ui.screens.MovieHomeScreen
import com.nyyrox.aniverse.ui.screens.MovieDetailsScreen
import com.nyyrox.aniverse.ui.screens.MoviePlayerScreen
import com.nyyrox.aniverse.ui.screens.SearchScreen
import com.nyyrox.aniverse.ui.screens.DecorationClosetScreen
import com.nyyrox.aniverse.ui.screens.DirectChatScreen
import com.nyyrox.aniverse.ui.screens.DiscordHubScreen
import com.nyyrox.aniverse.ui.screens.DetailScreen
import com.nyyrox.aniverse.ui.screens.DownloadsScreen
import com.nyyrox.aniverse.ui.screens.HomeScreen
import com.nyyrox.aniverse.ui.screens.LoginScreen
import com.nyyrox.aniverse.ui.screens.MangaDetailScreen
import com.nyyrox.aniverse.ui.screens.MangaHomeScreen
import com.nyyrox.aniverse.ui.screens.MangaReaderScreen
import com.nyyrox.aniverse.ui.screens.NotificationScreen
import com.nyyrox.aniverse.ui.screens.NovelDetailScreen
import com.nyyrox.aniverse.ui.screens.NovelHomeScreen
import com.nyyrox.aniverse.ui.screens.NovelReaderScreen
import com.nyyrox.aniverse.ui.screens.PlayerScreen
import com.nyyrox.aniverse.ui.screens.ProfileScreen
import com.nyyrox.aniverse.ui.screens.PublicProfileScreen
import com.nyyrox.aniverse.ui.screens.WatchlistScreen
import com.nyyrox.aniverse.ui.screens.ZenkaiOnboardingOverlay
import com.nyyrox.aniverse.ui.screens.ZenkaiSplashScreen
import com.nyyrox.aniverse.ui.screens.ZenkaiUpdateDialog
import com.nyyrox.aniverse.ui.screens.ZenkaiRelease
import com.nyyrox.aniverse.ui.screens.isNewerVersion
import com.nyyrox.aniverse.ui.animation.LocalSharedPosterCoordinator
import com.nyyrox.aniverse.ui.animation.SharedPosterOverlay
import com.nyyrox.aniverse.ui.animation.SharedTransitionPhase
import com.nyyrox.aniverse.ui.animation.rememberSharedPosterCoordinator
import com.nyyrox.aniverse.ui.theme.AniverseTheme
import com.nyyrox.aniverse.ui.theme.LocalAnimeOnlyMode
import com.nyyrox.aniverse.ui.theme.ThemeEngineProvider
import com.nyyrox.aniverse.ui.theme.getThemeColors
import com.nyyrox.aniverse.viewmodel.MainViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun App(vm: MainViewModel = viewModel(), deepLinkUri: String? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME,
                Lifecycle.Event.ON_START -> {
                    vm.setAppForeground(true)
                    vm.checkDailyStreakOnResume()
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    vm.setAppForeground(false)
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activity = remember(context) {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) return@remember ctx
            ctx = ctx.baseContext
        }
        null
    }

    // Reactively enforce refresh rate across the entire app
    LaunchedEffect(vm.themeSettings.preferredRefreshRate, vm.themeSettings.isPowerSavingEnabled) {
        activity?.let { act ->
            com.nyyrox.aniverse.util.DisplayRefreshRateManager.applyRefreshRate(
                act,
                vm.themeSettings.preferredRefreshRate,
                vm.themeSettings.isPowerSavingEnabled
            )
        }
    }

    var navStack by remember { mutableStateOf(listOf("home")) }
    val currentRoute = navStack.last()
    val deviceProfile = rememberZenkaiDeviceProfile()
    var isRailCollapsed by rememberSaveable(deviceProfile.isTv) {
        mutableStateOf(!deviceProfile.isTv && deviceProfile.widthDp in 600..959)
    }
    val railFocusRequester = remember { FocusRequester() }
    LaunchedEffect(deviceProfile.isTv) {
        if (deviceProfile.isTv) {
            runCatching { railFocusRequester.requestFocus() }
        }
    }
    // Scroll direction of the visible screen drives the collapsing top bar and bottom dock.
    val chrome = rememberChromeScrollState()
    LaunchedEffect(currentRoute) { chrome.reset() }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var showGlobalPluginsSheet by remember { mutableStateOf(false) }
    val sharedPosterCoordinator = rememberSharedPosterCoordinator()

    val isDetailOverlayOpen = vm.activeDetailAnimeId != null || vm.activeDetailMangaId != null || vm.activeDetailNovelSlug != null
    val isDetailRoute = currentRoute.startsWith("detail:") ||
        currentRoute.startsWith("manga_detail:") ||
        currentRoute.startsWith("novel_detail:") ||
        currentRoute.startsWith("movie_detail:") ||
        currentRoute.startsWith("movie_detail_ext:")
    val isPlayerRoute = currentRoute.startsWith("player:") ||
        currentRoute.startsWith("movie_player:") ||
        currentRoute.startsWith("movie_player_ext:") ||
        currentRoute.startsWith("manga_reader:") ||
        currentRoute.startsWith("novel_reader:")
    // Keep screen awake only while actively watching or reading.
    DisposableEffect(isPlayerRoute) {
        val window = (context as? android.app.Activity)?.window
        if (isPlayerRoute) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (isPlayerRoute) {
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
    var promptedNotificationsOnce by rememberSaveable { mutableStateOf(false) }
    val needsNotificationPermission = currentRoute == "notifications" || currentRoute == "downloads" || isPlayerRoute
    LaunchedEffect(needsNotificationPermission) {
        if (needsNotificationPermission && !promptedNotificationsOnce && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                promptedNotificationsOnce = true
                (context as? android.app.Activity)?.let { act ->
                    androidx.core.app.ActivityCompat.requestPermissions(
                        act,
                        arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                        1001
                    )
                }
            }
        }
    }
    val isRootRoute = listOf("home", "search", "hub", "community", "library", "watchlist", "more", "profile").contains(currentRoute) && !isDetailOverlayOpen && !isPlayerRoute && currentRoute != "music"
    val isFullscreenOverlayRoute = isPlayerRoute || currentRoute == "login" || currentRoute == "splash"

    val detailId = if (currentRoute.startsWith("detail:")) {
        currentRoute.removePrefix("detail:").toIntOrNull() ?: 0
    } else 0

    val playerParts = if (currentRoute.startsWith("player:")) {
        currentRoute.removePrefix("player:").split(":")
    } else emptyList()

    val playerId = playerParts.getOrNull(0)?.toIntOrNull() ?: 0
    val playerEpisode = playerParts.getOrNull(1)?.toIntOrNull() ?: 1
    val playerProviderId = playerParts.getOrNull(2)?.takeIf { it.isNotBlank() }
    val remainingPartyParts = playerParts.drop(3).filter { it.isNotBlank() }
    val playerPartyParam = remainingPartyParts.firstOrNull()
    val playerPartyRoomId = if (!playerPartyParam.isNullOrBlank() && playerPartyParam != "host") playerPartyParam.trim().lowercase() else null
    val playerHostPartyOnStart = playerPartyParam == "host"

    val moviePlayerParts = if (currentRoute.startsWith("movie_player:")) {
        currentRoute.removePrefix("movie_player:").split(":")
    } else emptyList()
    val moviePlayerId = moviePlayerParts.getOrNull(0)?.toIntOrNull() ?: 0
    val moviePlayerType = moviePlayerParts.getOrNull(1) ?: "movie"
    val moviePlayerSeason = moviePlayerParts.getOrNull(2)?.toIntOrNull() ?: 1
    val moviePlayerEpisode = moviePlayerParts.getOrNull(3)?.toIntOrNull() ?: 1
    val moviePlayerPartyParam = moviePlayerParts.drop(4).firstOrNull()?.takeIf { it.isNotBlank() }
    val moviePlayerPartyRoomId = if (!moviePlayerPartyParam.isNullOrBlank() && moviePlayerPartyParam != "host") moviePlayerPartyParam.trim().lowercase() else null
    val moviePlayerHostPartyOnStart = moviePlayerPartyParam == "host"

    val isExtMoviePlayer = currentRoute.startsWith("movie_player_ext:")
    val extMoviePlayerParts = if (isExtMoviePlayer) {
        currentRoute.removePrefix("movie_player_ext:").split(":")
    } else emptyList()
    val extPlayerToken = extMoviePlayerParts.getOrNull(0)?.takeIf { it.isNotBlank() }
    val extPlayerSeason = extMoviePlayerParts.getOrNull(1)?.toIntOrNull() ?: 1
    val extPlayerEpisode = extMoviePlayerParts.getOrNull(2)?.toIntOrNull() ?: 1
    val extPlayerAudio = extMoviePlayerParts.getOrNull(3)?.takeIf { it.isNotBlank() }
    val extPlayerReq = remember(extPlayerToken) {
        com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(extPlayerToken)
    }

    val mangaReaderParts = if (currentRoute.startsWith("manga_reader:")) {
        val payload = currentRoute.removePrefix("manga_reader:")
        val lastColon = payload.lastIndexOf(':')
        if (lastColon > 0) {
            listOf(
                android.net.Uri.decode(payload.substring(0, lastColon)),
                android.net.Uri.decode(payload.substring(lastColon + 1))
            )
        } else {
            listOf(android.net.Uri.decode(payload), "")
        }
    } else emptyList()
    val mangaReaderId = com.nyyrox.aniverse.data.manga.MangaRepository.cleanWeebId(mangaReaderParts.getOrNull(0).orEmpty())
    val mangaReaderChapterId = com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(mangaReaderParts.getOrNull(1).orEmpty())

    val novelReaderParts = if (currentRoute.startsWith("novel_reader:")) {
        val payload = currentRoute.removePrefix("novel_reader:")
        val lastColon = payload.lastIndexOf(':')
        if (lastColon > 0) {
            listOf(payload.substring(0, lastColon), payload.substring(lastColon + 1))
        } else {
            listOf(payload, "")
        }
    } else emptyList()
    val novelReaderSlug = novelReaderParts.getOrNull(0).orEmpty()
    val novelReaderChapterSlug = novelReaderParts.getOrNull(1).orEmpty()

    var playerOpenedFromDetail by remember { mutableStateOf(false) }

    fun push(route: String) {
        if (!route.startsWith("player:")) {
            playerOpenedFromDetail = false
        }
        if (route.startsWith("search") && navStack.lastOrNull() != route) {
            vm.discoverSearchSession.reset()
        }
        navStack = navStack + route
    }

    fun pop() {
        if (navStack.size > 1) {
            navStack = navStack.dropLast(1)
        }
    }

    // Mini player "expand" -> open the full player for the parked episode or movie/series
    DisposableEffect(Unit) {
        com.nyyrox.aniverse.player.MiniPlayerManager.onExpand = { id, ep, prov ->
            if (!navStack.last().startsWith("player:")) {
                playerOpenedFromDetail = false
                push("player:$id:$ep:${prov.orEmpty()}")
            }
        }
        com.nyyrox.aniverse.player.MiniPlayerManager.onExpandMovie = { mId, mType, mSeason, mEp ->
            if (!navStack.last().startsWith("movie_player:")) {
                push("movie_player:$mId:$mType:$mSeason:$mEp")
            }
        }
        onDispose {
            com.nyyrox.aniverse.player.MiniPlayerManager.onExpand = null
            com.nyyrox.aniverse.player.MiniPlayerManager.onExpandMovie = null
        }
    }

    fun switchTab(tab: String) {
        if (vm.activeDetailAnimeId != null) vm.closeAnimeDetail()
        if (vm.activeDetailMangaId != null) vm.closeMangaDetail()
        if (vm.activeDetailNovelSlug != null) vm.closeNovelDetail()
        if (tab == "zenka_ai") {
            if (navStack.lastOrNull() != "zenka_ai") push("zenka_ai")
            return
        }
        if (navStack.lastOrNull() != tab) {
            navStack = listOf(tab)
            when (tab) {
                "home" -> if (vm.trending.isEmpty()) vm.loadHome()
                "search", "browse" -> {}
                "hub", "community" -> {}
                "movies" -> {}
                "manga" -> vm.loadMangaHome()
                "novel" -> vm.loadNovelHome()
                "airing" -> if (vm.airing.isEmpty()) vm.loadAiring()
                "party" -> {}
                "more" -> {}
                "profile" -> vm.refreshStorageData()
                "watchlist", "library" -> vm.refreshStorageData()
            }
        }
    }

    BackHandler(enabled = isPlayerRoute || isDetailOverlayOpen || navStack.size > 1 || currentRoute != "home") {
        if (isPlayerRoute) {
            if (!playerOpenedFromDetail && vm.activeDetailAnimeId != null) {
                vm.closeAnimeDetail()
            }
            pop()
        } else if (vm.activeDetailAnimeId != null) {
            if (sharedPosterCoordinator.phase == SharedTransitionPhase.PRESENTED || sharedPosterCoordinator.phase == SharedTransitionPhase.FORWARD) {
                sharedPosterCoordinator.returnBack { vm.closeAnimeDetail() }
            } else {
                vm.closeAnimeDetail()
            }
        } else if (vm.activeDetailMangaId != null) {
            if (sharedPosterCoordinator.phase == SharedTransitionPhase.PRESENTED || sharedPosterCoordinator.phase == SharedTransitionPhase.FORWARD) {
                sharedPosterCoordinator.returnBack { vm.closeMangaDetail() }
            } else {
                vm.closeMangaDetail()
            }
        } else if (vm.activeDetailNovelSlug != null) {
            if (sharedPosterCoordinator.phase == SharedTransitionPhase.PRESENTED || sharedPosterCoordinator.phase == SharedTransitionPhase.FORWARD) {
                sharedPosterCoordinator.returnBack { vm.closeNovelDetail() }
            } else {
                vm.closeNovelDetail()
            }
        } else if (currentRoute.startsWith("detail:") && (sharedPosterCoordinator.phase == SharedTransitionPhase.PRESENTED || sharedPosterCoordinator.phase == SharedTransitionPhase.FORWARD)) {
            sharedPosterCoordinator.returnBack { pop() }
        } else if (navStack.size > 1) {
            pop()
        } else if (currentRoute != "home") {
            switchTab("home")
        }
    }

    var pendingUpdateRelease by remember { mutableStateOf<ZenkaiRelease?>(null) }
    var dismissedUpdateThisSession by remember { mutableStateOf(false) }
    var postUpdateChangelogRelease by remember { mutableStateOf<ZenkaiRelease?>(null) }
    var postUpdateStampToAck by remember { mutableStateOf<String?>(null) }
    var showAllChangelogsAfterUpdate by remember { mutableStateOf(false) }
    var lastUpdateCheckAtMs by remember { mutableStateOf(0L) }
    var dismissedBroadcastId by remember { mutableStateOf<String?>(null) }
    val activeBroadcastAnnouncement = remember(vm.notifications, pendingUpdateRelease, postUpdateChangelogRelease, dismissedBroadcastId, currentRoute) {
        if (pendingUpdateRelease != null || postUpdateChangelogRelease != null || currentRoute.startsWith("player") || currentRoute.startsWith("movie_player") || currentRoute.startsWith("manga_reader") || currentRoute.startsWith("novel_reader")) {
            null
        } else {
            val prefs = context.getSharedPreferences("zenkai_notifs_cache", android.content.Context.MODE_PRIVATE)
            vm.notifications.firstOrNull { n ->
                val isGlobalBroadcast = n.userId.isNullOrBlank() &&
                    (n.type.equals("broadcast", ignoreCase = true) ||
                        n.type.equals("announcement", ignoreCase = true) ||
                        n.type.equals("global", ignoreCase = true))
                isGlobalBroadcast &&
                    !n.isRead &&
                    n.id != dismissedBroadcastId &&
                    !prefs.getBoolean("shown_broadcast_modal_${n.id}", false)
            }
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.nyyrox.aniverse.data.config.ZenkaiPluginManager.init(context)
            com.nyyrox.aniverse.player.StreamProxyServer.attachContext(context)
        }
        com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.sessionCookieFetcher = { targetUrl ->
            com.nyyrox.aniverse.player.StreamSniffer.resolveSessionCookies(context.applicationContext, targetUrl)
        }
        vm.loadInitial()
        vm.loadNotifications(isSilent = true)
        val storageMgr = com.nyyrox.aniverse.data.StorageManager(context)
        try {
            lastUpdateCheckAtMs = System.currentTimeMillis()
            if (!dismissedUpdateThisSession && !storageMgr.isUpdateReminderSnoozed()) {
                val latest = com.nyyrox.aniverse.data.update.GithubReleaseExtractor.fetchLatestRelease(context, forceRefresh = false)
                val currentVer = com.nyyrox.aniverse.BuildConfig.VERSION_NAME
                if (latest != null && latest.tag.isNotBlank() && isNewerVersion(latest.tag, currentVer)) {
                    pendingUpdateRelease = latest
                }
            }
        } catch (_: Exception) {}
        try {
            val pkgInfo = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }.getOrNull()
            val currentStamp = "${com.nyyrox.aniverse.BuildConfig.VERSION_CODE}:${com.nyyrox.aniverse.BuildConfig.VERSION_NAME}:${pkgInfo?.lastUpdateTime ?: 0L}"
            if (storageMgr.getLastSeenAppInstallStamp() != currentStamp) {
                val installedRel = com.nyyrox.aniverse.data.update.GithubReleaseExtractor.fetchReleaseForCurrentBuild(
                    com.nyyrox.aniverse.BuildConfig.VERSION_NAME
                )
                postUpdateStampToAck = currentStamp
                postUpdateChangelogRelease = installedRel
            }
        } catch (_: Exception) {}
    }

    LaunchedEffect(vm.isAppInForeground) {
        if (vm.isAppInForeground &&
            pendingUpdateRelease == null &&
            !dismissedUpdateThisSession &&
            (System.currentTimeMillis() - lastUpdateCheckAtMs) >= 6 * 60 * 60 * 1000L
        ) {
            try {
                lastUpdateCheckAtMs = System.currentTimeMillis()
                if (!com.nyyrox.aniverse.data.StorageManager(context).isUpdateReminderSnoozed()) {
                    val latest = com.nyyrox.aniverse.data.update.GithubReleaseExtractor.fetchLatestRelease(context, forceRefresh = false)
                    val currentVer = com.nyyrox.aniverse.BuildConfig.VERSION_NAME
                    if (latest != null && latest.tag.isNotBlank() && isNewerVersion(latest.tag, currentVer)) {
                        pendingUpdateRelease = latest
                    }
                }
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(vm.pendingPublicProfileId) {
        val target = vm.pendingPublicProfileId ?: return@LaunchedEffect
        vm.pendingPublicProfileId = null
        push("public_profile:$target")
    }

    LaunchedEffect(deepLinkUri) {
        if (!deepLinkUri.isNullOrBlank()) {
            try {
                if (deepLinkUri.contains("access_token=") && (deepLinkUri.contains("anilist") || deepLinkUri.contains("zenkai.cfd"))) {
                    val token = deepLinkUri.substringAfter("access_token=").substringBefore("&").substringBefore("#")
                    if (token.isNotBlank()) {
                        vm.handleAniListAuthToken(token)
                        switchTab("profile")
                        return@LaunchedEffect
                    }
                }
                // If URL contains login-callback, let existing auth handler own it and resume pending share
                if (deepLinkUri.contains("login-callback")) {
                    vm.checkExistingSession()
                    val storageManager = StorageManager(context)
                    val pending = storageManager.getPendingShare()
                    if (!pending.isNullOrBlank()) {
                        storageManager.setPendingShare(null)
                        push(pending)
                    } else {
                        switchTab("profile")
                    }
                    return@LaunchedEffect
                }

                val uri = android.net.Uri.parse(deepLinkUri)
                val scheme = uri.scheme?.lowercase(java.util.Locale.US)
                val host = uri.host?.lowercase(java.util.Locale.US)
                val segments = uri.pathSegments

                // Check share links: https://<host>/s/... or aniverse://s/...
                // (for the custom scheme the path is "/" + url.host + url.pathname)
                val normalizedPath = when {
                    scheme == "aniverse" && host == "s" -> "/s" + (uri.path ?: "")
                    scheme == "https" && (host == "zenkai-auth-worker.ammhfoo.workers.dev" || uri.path?.startsWith("/s/") == true) -> uri.path.orEmpty()
                    else -> null
                }

                val shareMatch = normalizedPath?.let { Regex("^/s/(anime|manga|novel)/([\\w-]{1,64})/?$").find(it) }
                if (shareMatch != null) {
                    val kind = shareMatch.groupValues[1]
                    val id = shareMatch.groupValues[2]
                    val epParam = uri.getQueryParameter("ep")?.takeIf { it.matches(Regex("^\\d{1,5}$")) }?.toIntOrNull()
                    val chParam = uri.getQueryParameter("ch")?.takeIf { it.matches(Regex("^\\d{1,5}$")) }?.toIntOrNull()

                    val targetRoute = when (kind) {
                        "anime" -> if (epParam != null && epParam > 0) "player:$id:$epParam:" else "detail:$id"
                        "manga" -> "manga_detail:$id"
                        "novel" -> "novel_detail:$id"
                        else -> null
                    }

                    if (targetRoute != null) {
                        val hasSession = vm.authState is AuthState.LoggedIn || (vm.userProfile.id?.takeIf { it.isNotBlank() && it != "guest" } != null)
                        if (hasSession) {
                            if (currentRoute != targetRoute) {
                                push(targetRoute)
                            }
                        } else {
                            StorageManager(context).setPendingShare(targetRoute)
                            push("login")
                        }
                    }
                    return@LaunchedEffect
                }

                val targetRoute = when {
                    scheme == "zenkai" || scheme == "aniverse" -> {
                        val targetType = host ?: segments.firstOrNull()
                        val targetId = if (host != null) segments.firstOrNull() else segments.getOrNull(1)
                        if (targetType == "login-callback" || targetType == "callback" || targetType == "auth") {
                            vm.checkExistingSession()
                            val storageManager = StorageManager(context)
                            val pending = storageManager.getPendingShare()
                            if (!pending.isNullOrBlank()) {
                                storageManager.setPendingShare(null)
                                push(pending)
                            } else {
                                switchTab("profile")
                            }
                            null
                        } else if (targetType == "anilist-auth") {
                            val fragment = uri.fragment.orEmpty()
                            val token = if (fragment.contains("access_token=")) {
                                fragment.substringAfter("access_token=").substringBefore("&")
                            } else {
                                uri.getQueryParameter("access_token")
                            }
                            if (!token.isNullOrBlank()) {
                                vm.handleAniListAuthToken(token)
                                switchTab("profile")
                            }
                            null
                        } else if (targetType == "mal-auth") {
                            val code = uri.getQueryParameter("code")
                            if (!code.isNullOrBlank()) {
                                vm.handleMalAuthCode(code)
                                switchTab("profile")
                            }
                            null
                        } else if (targetType == "notifications") {
                            "notifications"
                        } else if (targetType == "community") {
                            "community"
                        } else if (targetType == "rewards" || targetType == "reward" || targetType == "profile") {
                            switchTab("profile")
                            null
                        } else if (targetType == "downloads") {
                            "downloads"
                        } else if (targetType == "watch") {
                            val aId = targetId?.toIntOrNull()
                                ?: uri.getQueryParameter("animeId")?.toIntOrNull()
                                ?: segments.firstOrNull { it.all { c -> c.isDigit() } }?.toIntOrNull()
                            val room = uri.getQueryParameter("room")?.trim()?.lowercase()
                            val ep = uri.getQueryParameter("ep")?.toIntOrNull() ?: 1
                            if (aId != null && !room.isNullOrBlank()) {
                                "player:$aId:$ep::$room"
                            } else if (aId != null) {
                                "player:$aId:$ep:"
                            } else {
                                "party"
                            }
                        } else if (targetType == "party" || targetType == "watch_together") {
                            val room = uri.getQueryParameter("room")?.trim()?.lowercase()
                                ?: targetId?.takeIf { !it.all { c -> c.isDigit() } }?.trim()?.lowercase()
                            val aId = uri.getQueryParameter("animeId")?.toIntOrNull()
                                ?: targetId?.toIntOrNull()
                                ?: segments.firstOrNull { it.all { c -> c.isDigit() } }?.toIntOrNull()
                            val ep = uri.getQueryParameter("ep")?.toIntOrNull() ?: 1
                            if (aId != null && !room.isNullOrBlank()) "player:$aId:$ep::$room" else "party"
                        } else if ((targetType == "direct_chat" || targetType == "dm") && !targetId.isNullOrBlank()) {
                            "direct_chat:$targetId"
                        } else if (targetType == "anime" && targetId?.toIntOrNull() != null) {
                            "detail:$targetId"
                        } else if (targetType == "manga" && !targetId.isNullOrBlank()) {
                            "manga_detail:$targetId"
                        } else if (targetType == "novel" && !targetId.isNullOrBlank()) {
                            "novel_detail:$targetId"
                        } else null
                    }
                    segments.isNotEmpty() && (segments[0] == "login-callback" || segments[0] == "callback") -> {
                        vm.checkExistingSession()
                        val storageManager = StorageManager(context)
                        val pending = storageManager.getPendingShare()
                        if (!pending.isNullOrBlank()) {
                            storageManager.setPendingShare(null)
                            push(pending)
                        } else {
                            switchTab("profile")
                        }
                        null
                    }
                    segments.size >= 4 && segments[0].equals("movies", true) && segments[1].equals("watch", true) -> {
                        val mType = segments[2].lowercase(java.util.Locale.US)
                        val mId = segments[3].toIntOrNull()
                        val roomParam = uri.getQueryParameter("room")?.trim()?.lowercase()
                        val s = uri.getQueryParameter("s")?.toIntOrNull() ?: 1
                        val e = uri.getQueryParameter("e")?.toIntOrNull() ?: 1
                        if (mId != null && (mType == "movie" || mType == "tv")) {
                            if (!roomParam.isNullOrBlank()) "movie_player:$mId:$mType:$s:$e:$roomParam"
                            else "movie_player:$mId:$mType:$s:$e"
                        } else null
                    }
                    segments.size >= 3 && segments[0].equals("movies", true) -> {
                        val mType = segments[1].lowercase(java.util.Locale.US)
                        val mId = segments[2].toIntOrNull()
                        if (mId != null && (mType == "movie" || mType == "tv")) "movie_detail:$mId:$mType" else null
                    }
                    segments.size >= 2 -> {
                        val section = segments[0].lowercase(java.util.Locale.US)
                        val id = segments[1]
                        val roomParam = uri.getQueryParameter("room")
                        if ((section == "watch" || section == "anime") && !roomParam.isNullOrBlank() && id.toIntOrNull() != null) {
                            val ep = uri.getQueryParameter("ep")?.toIntOrNull() ?: 1
                            "player:$id:$ep::$roomParam"
                        } else if (section == "anime" && id.toIntOrNull() != null) {
                            "detail:$id"
                        } else if (section == "manga" && id.isNotBlank()) {
                            "manga_detail:$id"
                        } else if (section == "novel" && id.isNotBlank()) {
                            "novel_detail:$id"
                        } else null
                    }
                    deepLinkUri.startsWith("detail:") || deepLinkUri.startsWith("manga_detail:") ||
                    deepLinkUri.startsWith("novel_detail:") || deepLinkUri.startsWith("movie_detail:") ||
                    deepLinkUri.startsWith("direct_chat:") || deepLinkUri.startsWith("player:") ||
                    deepLinkUri.startsWith("movie_player:") -> deepLinkUri
                    segments.firstOrNull()?.equals("hub-beta", true) == true || segments.firstOrNull()?.equals("hub_beta", true) == true || uri.host.equals("hub_beta", true) || uri.host.equals("hub-beta", true) -> "hub_beta"
                    segments.firstOrNull()?.equals("hub", true) == true || uri.host.equals("hub", true) -> {
                        val pid = uri.getQueryParameter("post")?.toLongOrNull()
                            ?: segments.drop(1).firstOrNull()?.toLongOrNull()
                            ?: segments.firstOrNull { it.all { c -> c.isDigit() } }?.toLongOrNull()
                        if (pid != null) "hub:$pid" else "hub"
                    }
                    segments.firstOrNull()?.equals("u", true) == true || uri.host.equals("u", true) -> {
                        val handle = if (uri.host.equals("u", true)) {
                            segments.firstOrNull()
                        } else {
                            segments.drop(1).firstOrNull()
                        }?.trim()?.removePrefix("@")
                        if (!handle.isNullOrBlank()) "public_profile:$handle" else null
                    }
                    deepLinkUri == "community" || deepLinkUri == "hub" || deepLinkUri.startsWith("hub:") || deepLinkUri == "notifications" || deepLinkUri.startsWith("notifications:") || deepLinkUri == "downloads" || deepLinkUri == "party" || deepLinkUri == "watch_together" -> deepLinkUri
                    uri.getQueryParameter("room") != null -> {
                        val room = uri.getQueryParameter("room")
                        val aId = uri.getQueryParameter("animeId")?.toIntOrNull()
                            ?: segments.firstOrNull { it.all { c -> c.isDigit() } }?.toIntOrNull()
                        val ep = uri.getQueryParameter("ep")?.toIntOrNull() ?: 1
                        if (aId != null && !room.isNullOrBlank()) "player:$aId:$ep::$room" else "party"
                    }
                    deepLinkUri == "profile" -> {
                        switchTab("profile")
                        null
                    }
                    else -> null
                }

                if (targetRoute != null && currentRoute != targetRoute) {
                    push(targetRoute)
                }
            } catch (_: Exception) {
                // Ignore malformed URI
            }
        }
    }

    ThemeEngineProvider(settings = vm.themeSettings) {
        val currentThemeColors = getThemeColors(vm.themeSettings)
        val isReducedMotion = vm.themeSettings.isReducedMotionEnabled
        val appBackdropLayer = com.styropyr0.prismal.sources.rememberPrismalGlassLayer()
        val glassEnabled = rememberGlassEnabled()
        val lightweightBlur = rememberLightweightBlurSupported()
        // the frosted dock needs a backdrop whether or not liquid glass is on
        val appHazeState = remember(lightweightBlur) {
            if (lightweightBlur) HazeState() else null
        }

        CompositionLocalProvider(
            LocalOverscrollConfiguration provides null,
            LocalSharedPosterCoordinator provides sharedPosterCoordinator,
            com.styropyr0.prismal.LocalPrismalBackdrop provides appBackdropLayer,
            LocalAppHazeState provides appHazeState,
            LocalChromeScrollState provides chrome,
            LocalAnimeOnlyMode provides vm.isAnimeOnlyMode,
            LocalZenkaiDeviceProfile provides deviceProfile
        ) {
            AniverseTheme(settings = vm.themeSettings) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = currentThemeColors.bg
                ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (deviceProfile.usesRail && !isFullscreenOverlayRoute) {
                        val allTasksForBadge by vm.downloadManager.tasks.collectAsState()
                        val activeDlCount = remember(allTasksForBadge) {
                            allTasksForBadge.count {
                                it.status == com.nyyrox.aniverse.data.download.DownloadStatus.DOWNLOADING ||
                                    it.status == com.nyyrox.aniverse.data.download.DownloadStatus.QUEUED
                            }
                        }
                        ZenkaiAdaptiveRail(
                            currentRoute = currentRoute,
                            collapsed = isRailCollapsed,
                            onToggleCollapse = { isRailCollapsed = !isRailCollapsed },
                            canGoBack = navStack.size > 1 || isDetailOverlayOpen,
                            onBack = {
                                when {
                                    vm.activeDetailNovelSlug != null -> vm.closeNovelDetail()
                                    vm.activeDetailMangaId != null -> vm.closeMangaDetail()
                                    vm.activeDetailAnimeId != null -> vm.closeAnimeDetail()
                                    navStack.size > 1 -> pop()
                                }
                            },
                            onNavigate = { target ->
                                if (target in listOf("home", "movies", "browse", "airing", "manga", "novel", "party", "profile")) {
                                    switchTab(target)
                                } else {
                                    if (vm.activeDetailAnimeId != null) vm.closeAnimeDetail()
                                    if (vm.activeDetailMangaId != null) vm.closeMangaDetail()
                                    if (vm.activeDetailNovelSlug != null) vm.closeNovelDetail()
                                    push(target)
                                }
                            },
                            palette = rememberHomePalette(),
                            isAnimeOnlyMode = vm.isAnimeOnlyMode,
                            isTv = deviceProfile.isTv,
                            activeDownloadCount = activeDlCount,
                            unreadNotificationCount = vm.unreadNotificationsCount,
                            userAvatarUrl = vm.userProfile.avatarUrl,
                            avatarDecorationId = vm.userProfile.avatarDecorationId,
                            avatarFrameId = vm.userProfile.avatarFrameId,
                            username = vm.userProfile.username,
                            initialFocusRequester = railFocusRequester
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Shared-Element Floating Poster Transition Overlay
                    SharedPosterOverlay(coordinator = sharedPosterCoordinator)

                    // Main View Screen Container (Edge-to-edge behind status bar)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(chrome.connection)
                            .prismalGlassLayer(appBackdropLayer)
                            .then(if (appHazeState != null) Modifier.hazeSource(appHazeState) else Modifier)
                    ) {
                        val baseRoute = if (
                            currentRoute.startsWith("player:") ||
                            currentRoute.startsWith("movie_player:") ||
                            currentRoute.startsWith("movie_player_ext:") ||
                            currentRoute.startsWith("manga_reader:") ||
                            currentRoute.startsWith("novel_reader:")
                        ) {
                            navStack.lastOrNull { r ->
                                !r.startsWith("player:") &&
                                    !r.startsWith("movie_player:") &&
                                    !r.startsWith("movie_player_ext:") &&
                                    !r.startsWith("manga_reader:") &&
                                    !r.startsWith("novel_reader:")
                            } ?: "home"
                        } else {
                            currentRoute
                        }
                        // Shared-axis page change: forward slides left, back slides right.
                        val lastDepth = remember { intArrayOf(navStack.size) }
                        val direction = remember(baseRoute) {
                            (if (navStack.size >= lastDepth[0]) 1 else -1).also { lastDepth[0] = navStack.size }
                        }
                        AnimatedContent(
                            targetState = baseRoute,
                            transitionSpec = {
                                val enter = fadeIn(tween(220)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = tween(240))
                                val exit = fadeOut(tween(160))
                                (enter togetherWith exit).apply { targetContentZIndex = 1f }
                            },
                            label = "route_transition"
                        ) { screen ->
                            when {
                                screen == "splash" -> {
                                    LaunchedEffect(Unit) {
                                        if (vm.trending.isEmpty()) vm.loadHome()
                                    }
                                    ZenkaiSplashScreen(
                                        onSplashFinished = {
                                            navStack = listOf("home")
                                        }
                                    )
                                }

                                screen == "home" -> {
                                    HomeScreen(
                                        vm = vm,
                                        onAnimeClick = { vm.openAnimeDetail(it) },
                                        onPlayClick = { id, ep -> push("player:$id:$ep:") },
                                        onMovieClick = { id, type, title, poster ->
                                            vm.openMovieDetail(id, type, title, poster)
                                            push("movie_detail:$id:$type")
                                        },
                                        onPlayMovie = { id, type, season, episode -> push("movie_player:$id:$type:$season:$episode") },
                                        onSearchClick = { push("search") },
                                        onMangaClick = { id, title, poster -> vm.openMangaDetail(id, title, poster) },
                                        onMangaReadClick = { mId, chId ->
                                            val cm = com.nyyrox.aniverse.data.manga.MangaRepository.cleanWeebId(mId)
                                            val cc = com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(chId)
                                            push("manga_reader:${android.net.Uri.encode(cm)}:${android.net.Uri.encode(cc)}")
                                        },
                                        onNovelClick = { slug, title, poster -> vm.openNovelDetail(slug, title, poster) },
                                        onNovelReadClick = { nSlug, chSlug -> push("novel_reader:$nSlug:$chSlug") },
                                        onDownloadsClick = { push("downloads") },
                                        onOpenHub = { switchTab("hub") },
                                        onOpenMoments = { push("hub:moments") },
                                        onOpenHubPost = { pid -> push("hub:$pid") }
                                    )
                                }

                                screen == "movies" -> {
                                    if (vm.isAnimeOnlyMode) {
                                        LaunchedEffect(Unit) { switchTab("home") }
                                    } else {
                                        MovieHomeScreen(
                                            vm = vm,
                                            onMovieClick = { id, type, title, poster ->
                                                vm.openMovieDetail(id, type, title, poster)
                                                push("movie_detail:$id:$type")
                                            },
                                            onPlayMovie = { id, type, season, episode -> push("movie_player:$id:$type:$season:$episode") },
                                            onSearchClick = { push("search:movies") }
                                        )
                                    }
                                }

                                screen == "manga" -> {
                                    MangaHomeScreen(
                                        vm = vm,
                                        onMangaClick = { id, title, poster -> vm.openMangaDetail(id, title, poster) },
                                        onReadClick = { mId, chId ->
                                            val cm = com.nyyrox.aniverse.data.manga.MangaRepository.cleanWeebId(mId)
                                            val cc = com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(chId)
                                            push("manga_reader:${android.net.Uri.encode(cm)}:${android.net.Uri.encode(cc)}")
                                        },
                                        onDownloadsClick = { push("downloads") }
                                    )
                                }

                                screen == "novel" -> {
                                    NovelHomeScreen(
                                        vm = vm,
                                        onNovelClick = { slug, title, poster -> vm.openNovelDetail(slug, title, poster) },
                                        onReadClick = { nSlug, chSlug -> push("novel_reader:$nSlug:$chSlug") },
                                        onDownloadsClick = { push("downloads") }
                                    )
                                }

                                screen == "browse" || screen.startsWith("browse:") -> {
                                    val isBrowseExt = screen.startsWith("browse:extensions")
                                    val extIdArg = screen.removePrefix("browse:extensions:").takeIf {
                                        screen.startsWith("browse:extensions:") && it.isNotBlank()
                                    }
                                    DiscoverScreen(
                                        vm = vm,
                                        initialTab = if (isBrowseExt) "extensions" else "anime",
                                        initialExtensionId = extIdArg,
                                        session = vm.discoverBrowseSession,
                                        onBack = if (navStack.size > 1 && navStack.last().startsWith("browse")) { { pop() } } else null,
                                        onAnimeClick = { vm.openAnimeDetail(it) },
                                        onMovieClick = { id, type, title, poster ->
                                            vm.openMovieDetail(id, type, title, poster)
                                            push("movie_detail:$id:$type")
                                        },
                                        onMangaClick = { id, title, poster -> vm.openMangaDetail(id, title, poster) },
                                        onNovelClick = { slug, title, poster -> vm.openNovelDetail(slug, title, poster) },
                                        onExtensionItemClick = { item ->
                                            val tok = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.registerLaunchRequest(item)
                                            push("movie_detail_ext:$tok")
                                        },
                                        onOpenPlugins = { showGlobalPluginsSheet = true },
                                        bottomPadding = if (deviceProfile.usesRail) 28.dp else 100.dp,
                                    )
                                }

                                screen.startsWith("search") -> {
                                    val searchExtArg = screen.removePrefix("search:extensions:").takeIf {
                                        screen.startsWith("search:extensions:") && it.isNotBlank()
                                    }
                                    val initialTab = when {
                                        screen.startsWith("search:extensions") || screen.endsWith(":ext") -> "extensions"
                                        screen.endsWith(":manga") -> "manga"
                                        screen.endsWith(":novel") -> "novel"
                                        !vm.isAnimeOnlyMode && (screen.endsWith(":movie") || screen.endsWith(":movies")) -> "movies"
                                        !vm.isAnimeOnlyMode && (screen.endsWith(":tv") || screen.endsWith(":series")) -> "series"
                                        else -> "anime"
                                    }
                                    DiscoverScreen(
                                        vm = vm,
                                        initialTab = initialTab,
                                        initialExtensionId = searchExtArg,
                                        session = vm.discoverSearchSession,
                                        onBack = if (navStack.size > 1) { { pop() } } else null,
                                        onAnimeClick = { vm.openAnimeDetail(it) },
                                        onMovieClick = { id, type, title, poster ->
                                            vm.openMovieDetail(id, type, title, poster)
                                            push("movie_detail:$id:$type")
                                        },
                                        onMangaClick = { id, title, poster -> vm.openMangaDetail(id, title, poster) },
                                        onNovelClick = { slug, title, poster -> vm.openNovelDetail(slug, title, poster) },
                                        onExtensionItemClick = { item ->
                                            val tok = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.registerLaunchRequest(item)
                                            push("movie_detail_ext:$tok")
                                        },
                                        onOpenPlugins = { showGlobalPluginsSheet = true },
                                        bottomPadding = if (deviceProfile.usesRail) 28.dp else 100.dp,
                                    )
                                }

                                screen == "airing" -> {
                                    AiringScreen(
                                        vm = vm,
                                        onAnimeClick = { vm.openAnimeDetail(it) }
                                    )
                                }

                                screen == "profile" -> {
                                    ProfileScreen(
                                        vm = vm,
                                        onAnimeClick = { vm.openAnimeDetail(it) },
                                        onPlayEpisode = { id, ep -> push("player:$id:$ep:") },
                                        onMangaClick = { vm.openMangaDetail(it) },
                                        onOpenSavedManga = { push("watchlist:manga") },
                                        onOpenNovelHistory = { push("watchlist:novel") },
                                        onBack = { switchTab("home") },
                                        onSeeAllWatchlist = { push("watchlist") },
                                        onLogin = { push("login") },
                                        onAvatarPicker = { push("avatar_picker") },
                                        onBannerPicker = { push("banner_picker") },
                                        onOpenDecorations = { push("decorations") },
                                        onOpenCustomize = { tab -> push("customize_profile:$tab") },
                                        onOpenNotifications = { push("notifications") },
                                        onOpenRankings = { push("community_rankings") },
                                        onOpenUserProfile = { push("public_profile:$it") },
                                        onBrowseExtension = { ext ->
                                            push("browse:extensions:${ext.serverId}")
                                        },
                                        onNavigate = { target ->
                                            if (listOf("home", "browse", "manga", "novel", "profile").contains(target)) {
                                                switchTab(target)
                                            } else {
                                                push(target)
                                            }
                                        }
                                    )
                                }

                                screen == "hub_beta" -> {
                                    com.nyyrox.aniverse.ui.screens.ZenkaiHubBetaScreen(
                                        onBack = { pop() },
                                        onOpenHub = { push("hub") },
                                        onOpenCommunity = { push("discord_hub") }
                                    )
                                }

                                screen == "community_chat" -> {
                                    CommunityScreen(
                                        vm = vm,
                                        onBack = { pop() },
                                        onAnimeClick = { animeId -> vm.openAnimeDetail(animeId) },
                                        onOpenUserProfile = { uname -> push("public_profile:$uname") },
                                        onOpenAscension = { push("ascension") },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                screen == "community" || screen == "hub" || screen.startsWith("hub:") -> {
                                    ZenkaiHubScreen(
                                        vm = vm,
                                        initialTab = 0,
                                        initialHubTab = if (screen == "hub:moments") 3 else 0,
                                        focusPostId = screen.removePrefix("hub:").toLongOrNull(),
                                        onBack = { switchTab("home") },
                                        onAnimeClick = { animeId -> vm.openAnimeDetail(animeId) },
                                        onOpenUserProfile = { uname -> push("public_profile:$uname") },
                                        onOpenAscension = { push("ascension") },
                                        onOpenCustomize = { push("customize_profile:0") },
                                        onNavigate = { push(it) }
                                    )
                                }

                                screen == "notifications" || screen.startsWith("notifications:") -> {
                                    val notifId = screen.removePrefix("notifications:").takeIf { it != "notifications" && it.isNotBlank() }
                                    NotificationScreen(
                                        vm = vm,
                                        initialNotificationId = notifId,
                                        onBack = { pop() },
                                        onNavigateToCommunity = { _ ->
                                            push("discord_hub")
                                        },
                                        onNavigateToDirectChat = { partnerId ->
                                            push("direct_chat:$partnerId")
                                        },
                                        onNavigateToLogin = { push("login") },
                                        onNavigate = { push(it) }
                                    )
                                }

                                screen == "downloads" -> {
                                    DownloadsScreen(
                                        vm = vm,
                                        onBack = { pop() },
                                        onPlayAnimeEpisode = { animeId, episode ->
                                            push("player:$animeId:$episode:")
                                        },
                                        onReadNovelChapter = { novelSlug, chapterSlug ->
                                            push("novel_reader:$novelSlug:$chapterSlug")
                                        },
                                        onReadMangaChapter = { mangaId, chapterId ->
                                            val cm = com.nyyrox.aniverse.data.manga.MangaRepository.cleanWeebId(mangaId)
                                            val cc = com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(chapterId)
                                            push("manga_reader:${android.net.Uri.encode(cm)}:${android.net.Uri.encode(cc)}")
                                        },
                                        onPlayMovie = { movieId, type, season, episode ->
                                            push("movie_player:$movieId:$type:$season:$episode")
                                        }
                                    )
                                }

                                screen == "my_profile" -> {
                                    val uid = (vm.authState as? AuthState.LoggedIn)?.userId
                                        ?: vm.supabaseRepo.getCurrentUserId()
                                    if (!uid.isNullOrBlank()) {
                                        PublicProfileScreen(
                                            userId = uid,
                                            vm = vm,
                                            onBack = { pop() },
                                            onAnimeClick = { vm.openAnimeDetail(it) },
                                            onMangaClick = { vm.openMangaDetail(it) },
                                            onNovelClick = { vm.openNovelDetail(it) },
                                            onCustomizeClick = { push("customize_profile:0") }
                                        )
                                    } else {
                                        ProfileScreen(
                                            vm = vm,
                                            onAnimeClick = { vm.openAnimeDetail(it) },
                                            onPlayEpisode = { id, ep -> push("player:$id:$ep:") },
                                            onMangaClick = { vm.openMangaDetail(it) },
                                            onOpenSavedManga = { push("watchlist:manga") },
                                            onOpenNovelHistory = { push("watchlist:novel") },
                                            onBack = { pop() },
                                            onSeeAllWatchlist = { push("watchlist") },
                                            onLogin = { push("login") },
                                            onAvatarPicker = { push("avatar_picker") },
                                            onBannerPicker = { push("banner_picker") },
                                            onOpenDecorations = { push("decorations") },
                                            onOpenCustomize = { tab -> push("customize_profile:$tab") },
                                            onOpenNotifications = { push("notifications") },
                                            onOpenRankings = { push("community_rankings") },
                                            onOpenUserProfile = { push("public_profile:$it") },
                                            onBrowseExtension = { ext -> push("browse:extensions:${ext.serverId}") },
                                            onNavigate = { target ->
                                                if (listOf("home", "browse", "manga", "novel", "profile").contains(target)) {
                                                    switchTab(target)
                                                } else {
                                                    push(target)
                                                }
                                            }
                                        )
                                    }
                                }

                                screen == "settings" -> {
                                    ProfileScreen(
                                        vm = vm,
                                        onAnimeClick = { vm.openAnimeDetail(it) },
                                        onPlayEpisode = { id, ep -> push("player:$id:$ep:") },
                                        onMangaClick = { vm.openMangaDetail(it) },
                                        onOpenSavedManga = { push("watchlist:manga") },
                                        onOpenNovelHistory = { push("watchlist:novel") },
                                        onBack = { pop() },
                                        onSeeAllWatchlist = { push("watchlist") },
                                        onLogin = { push("login") },
                                        onAvatarPicker = { push("avatar_picker") },
                                        onBannerPicker = { push("banner_picker") },
                                        onOpenDecorations = { push("decorations") },
                                        onOpenCustomize = { tab -> push("customize_profile:$tab") },
                                        onOpenNotifications = { push("notifications") },
                                        onOpenRankings = { push("community_rankings") },
                                        onOpenUserProfile = { push("public_profile:$it") },
                                        onBrowseExtension = { ext -> push("browse:extensions:${ext.serverId}") },
                                        onNavigate = { target ->
                                            if (listOf("home", "browse", "manga", "novel", "profile").contains(target)) {
                                                switchTab(target)
                                            } else {
                                                push(target)
                                            }
                                        }
                                    )
                                }

                                screen == "customize_profile" || screen.startsWith("customize_profile:") -> {
                                    val initTab = screen.substringAfter(":", "0").toIntOrNull() ?: 0
                                    com.nyyrox.aniverse.ui.screens.ProfileCustomizeScreen(
                                        vm = vm,
                                        initialTab = initTab,
                                        onBack = { pop() },
                                        onNavigate = { push(it) }
                                    )
                                }

                                screen == "decorations" -> {
                                    DecorationClosetScreen(
                                        vm = vm,
                                        onBack = { pop() }
                                    )
                                }

                                screen == "wallet" -> {
                                    com.nyyrox.aniverse.ui.screens.WalletScreen(
                                        vm = vm,
                                        onBack = { pop() },
                                        onOpenMarketplace = { push("customize_profile:5") }
                                    )
                                }

                                screen == "more" -> {
                                    com.nyyrox.aniverse.ui.screens.MoreScreen(
                                        onNavigate = { target ->
                                            when (target) {
                                                "home", "library", "more", "profile" -> switchTab(target)
                                                else -> push(target)
                                            }
                                        },
                                        bottomPadding = if (deviceProfile.usesRail) 28.dp else 100.dp
                                    )
                                }

                                screen == "music" -> {
                                    com.nyyrox.aniverse.ui.screens.MusicScreen(
                                        onBack = { pop() }
                                    )
                                }

                                screen == "shorts_tv" -> {
                                    com.nyyrox.aniverse.ui.screens.ShortsTvScreen(
                                        onBack = { pop() }
                                    )
                                }

                                screen == "live_tv" -> {
                                    com.nyyrox.aniverse.ui.screens.LiveTvScreen(
                                        onBack = { pop() }
                                    )
                                }

                                screen == "wrapped" -> {
                                    com.nyyrox.aniverse.ui.screens.WrappedScreen(
                                        vm = vm,
                                        onBack = { pop() }
                                    )
                                }

                                screen == "moviebox_hub" -> {
                                    val isAdultUser = remember { com.nyyrox.aniverse.util.UserPreferences.isAdultCached(context) }
                                    if (isAdultUser) {
                                        com.nyyrox.aniverse.ui.screens.MovieBoxCatalogScreen(
                                            onBack = { pop() },
                                            onOpenTmdb = { id, type -> push("movie_detail:$id:$type") }
                                        )
                                    } else {
                                        LaunchedEffect(Unit) { pop() }
                                    }
                                }

                                screen == "zenka_ai" -> {
                                    com.nyyrox.aniverse.ui.screens.ZenkaAiScreen(
                                        vm = vm,
                                        onBack = { if (navStack.size > 1) pop() else switchTab("home") },
                                        onAnimeClick = { id -> push("detail:$id") },
                                        onOpenSettings = { push("zenka_ai_settings") }
                                    )
                                }

                                screen == "zenka_ai_settings" -> {
                                    com.nyyrox.aniverse.ui.screens.ZenkaAiSettingsScreen(
                                        vm = vm,
                                        onBack = { pop() }
                                    )
                                }

                                screen == "character_hub" -> {
                                    com.nyyrox.aniverse.ui.screens.character.CharacterIntelligenceHubScreen(
                                        onBack = { pop() },
                                        onOpenCharacter = { cid -> push("character_intel:$cid") },
                                        onOpenBattle = { a, b -> push("character_battle:$a:$b") }
                                    )
                                }

                                screen == "anime_battle" -> {
                                    com.nyyrox.aniverse.ui.screens.character.AnimeBattleScreen(
                                        onBack = { pop() },
                                        onOpenHub = { switchTab("hub") }
                                    )
                                }

                                screen.startsWith("character_intel:") -> {
                                    val cid = screen.removePrefix("character_intel:").toIntOrNull() ?: 0
                                    com.nyyrox.aniverse.ui.screens.character.CharacterIntelligenceDetailScreen(
                                        characterId = cid,
                                        onBack = { pop() },
                                        onOpenCharacter = { nextCid -> push("character_intel:$nextCid") },
                                        onOpenAnime = { aid -> push("detail:$aid") },
                                        onOpenBattle = { a, b -> push("character_battle:$a:$b") }
                                    )
                                }

                                screen.startsWith("character_battle:") -> {
                                    val parts = screen.removePrefix("character_battle:").split(":")
                                    val idA = parts.getOrNull(0)?.toIntOrNull() ?: 0
                                    val idB = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                    com.nyyrox.aniverse.ui.screens.character.CharacterBattleScreen(
                                        charIdA = idA,
                                        charIdB = idB,
                                        onBack = { pop() },
                                        onOpenCharacter = { cid -> push("character_intel:$cid") }
                                    )
                                }

                                screen == "ascension" -> {
                                    AscensionScreen(
                                        vm = vm,
                                        onBack = { pop() },
                                        onOpenCustomize = {
                                            push("customize_profile:4")
                                        }
                                    )
                                }

                                screen == "messages" -> {
                                    MessagesInboxScreen(
                                        vm = vm,
                                        onBack = { pop() },
                                        onOpenChat = { partnerId -> push("direct_chat:$partnerId") },
                                        onOpenUserProfile = { uname -> push("public_profile:$uname") }
                                    )
                                }

                                screen == "party" || screen == "watch_together" -> {
                                    LaunchedEffect(Unit) { if (!vm.isAnimeOnlyMode) vm.loadMovieHistory() }
                                    val combinedRecent = remember(vm.history, vm.movieHistory, vm.isAnimeOnlyMode) {
                                        val animeEntries = vm.history.map { item ->
                                            item.timestamp to com.nyyrox.aniverse.party.PartyHostItem(
                                                animeId = item.animeId,
                                                title = item.displayTitle,
                                                episode = item.lastEpisode,
                                                image = item.episodeStill ?: item.banner ?: item.cover,
                                                mediaType = "anime",
                                                season = 1
                                            )
                                        }
                                        val movieEntries = if (vm.isAnimeOnlyMode) emptyList() else vm.movieHistory.map { m ->
                                            m.timestamp to com.nyyrox.aniverse.party.PartyHostItem(
                                                animeId = m.id,
                                                title = m.title,
                                                episode = m.episode,
                                                image = m.backdropUrl ?: m.posterUrl,
                                                mediaType = m.type.lowercase(),
                                                season = m.season
                                            )
                                        }
                                        (animeEntries + movieEntries)
                                            .sortedByDescending { it.first }
                                            .take(6)
                                            .map { it.second }
                                    }
                                    com.nyyrox.aniverse.party.WatchPartyScreen(
                                        recent = combinedRecent,
                                        onBack = {
                                            if (navStack.size > 1) pop() else switchTab("home")
                                        },
                                        onBrowse = { push("browse") },
                                        openPlayer = { aId, ep, room ->
                                            val partyTag = room?.trim()?.lowercase() ?: "host"
                                            push("player:$aId:$ep::$partyTag")
                                        },
                                        openMoviePlayer = { mId, mType, s, e, room ->
                                            val partyTag = room?.trim()?.lowercase() ?: "host"
                                            push("movie_player:$mId:$mType:$s:$e:$partyTag")
                                        }
                                    )
                                }



                                screen == "discord_hub" || screen == "discord" || screen == "community_rankings" || screen == "rankings" -> {
                                    DiscordHubScreen(
                                        onBack = { pop() }
                                    )
                                }

                                screen.startsWith("direct_chat:") -> {
                                    val targetUserId = screen.removePrefix("direct_chat:")
                                    DirectChatScreen(
                                        partnerUserId = targetUserId,
                                        vm = vm,
                                        onBack = { pop() },
                                        onUserProfileClick = { push("public_profile:$it") },
                                        onAnimeClick = { vm.openAnimeDetail(it) }
                                    )
                                }

                                screen.startsWith("public_profile:") -> {
                                    val targetUserId = screen.removePrefix("public_profile:")
                                    PublicProfileScreen(
                                        userId = targetUserId,
                                        vm = vm,
                                        onBack = { pop() },
                                        onAnimeClick = { vm.openAnimeDetail(it) },
                                        onMangaClick = { vm.openMangaDetail(it) },
                                        onNovelClick = { vm.openNovelDetail(it) },
                                        onDirectChatClick = { push("direct_chat:$it") },
                                        onOpenHubPost = { pid -> push("hub:$pid") },
                                        onOpenMoments = { push("hub:moments") }
                                    )
                                }



                                screen == "login" -> {
                                    LoginScreen(
                                        vm = vm,
                                        onLoginSuccess = {
                                            val pending = StorageManager(context).getPendingShare()
                                            if (!pending.isNullOrBlank()) {
                                                StorageManager(context).setPendingShare(null)
                                                push(pending)
                                            } else {
                                                pop()
                                            }
                                        },
                                        onContinueAsGuest = {
                                            val pending = StorageManager(context).getPendingShare()
                                            if (!pending.isNullOrBlank()) {
                                                StorageManager(context).setPendingShare(null)
                                                push(pending)
                                            } else {
                                                pop()
                                            }
                                        }
                                    )
                                }

                                screen == "avatar_picker" -> {
                                    AvatarPickerScreen(
                                        currentAvatarUrl = vm.userProfile.avatarUrl,
                                        onAvatarSelected = { url ->
                                            vm.updateCloudProfile(avatarUrl = url)
                                            pop()
                                        },
                                        onBack = { pop() }
                                    )
                                }

                                screen == "banner_picker" -> {
                                    BannerPickerScreen(
                                        currentBannerUrl = vm.userProfile.bannerUrl,
                                        onBannerSelected = { url ->
                                            vm.updateCloudProfile(bannerUrl = url)
                                            pop()
                                        },
                                        onBack = { pop() }
                                    )
                                }

                                screen.startsWith("watchlist") || screen.startsWith("library") -> {
                                    val initialTab = when {
                                        screen.contains(":manga_history") -> 3
                                        screen.contains(":manga") -> 2
                                        screen.contains(":anime_history") -> 1
                                        screen.contains(":novel") -> 4
                                        else -> 0
                                    }
                                    WatchlistScreen(
                                        vm = vm,
                                        initialTab = initialTab,
                                        onAnimeClick = { vm.openAnimeDetail(it) },
                                        onPlay = { id, ep -> push("player:$id:$ep:") },
                                        onMangaClick = { vm.openMangaDetail(it) },
                                        onReadManga = { mId, chId ->
                                            val cm = com.nyyrox.aniverse.data.manga.MangaRepository.cleanWeebId(mId)
                                            val cc = com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(chId)
                                            push("manga_reader:${android.net.Uri.encode(cm)}:${android.net.Uri.encode(cc)}")
                                        },
                                        onNovelClick = { vm.openNovelDetail(it) },
                                        onReadNovel = { nSlug, chSlug -> push("novel_reader:$nSlug:$chSlug") },
                                        onMovieClick = { mId, mType -> push("movie_detail:$mId:$mType") },
                                        onBack = if (navStack.size > 1) { { pop() } } else null
                                    )
                                }

                                screen.startsWith("detail:") -> {
                                    val id = detailId
                                    LaunchedEffect(id) {
                                        if (id > 0) vm.openAnimeDetail(id)
                                        val withoutDetail = navStack.filterNot { it.startsWith("detail:") }
                                        navStack = if (withoutDetail.isNotEmpty()) withoutDetail else listOf("home")
                                    }
                                }

                                screen.startsWith("manga_detail:") -> {
                                    val mId = screen.removePrefix("manga_detail:")
                                    LaunchedEffect(mId) {
                                        if (mId.isNotBlank()) vm.openMangaDetail(mId)
                                        val withoutDetail = navStack.filterNot { it.startsWith("manga_detail:") }
                                        navStack = if (withoutDetail.isNotEmpty()) withoutDetail else listOf("manga")
                                    }
                                }

                                screen.startsWith("novel_detail:") -> {
                                    val nSlug = screen.removePrefix("novel_detail:")
                                    LaunchedEffect(nSlug) {
                                        if (nSlug.isNotBlank()) vm.openNovelDetail(nSlug)
                                        val withoutDetail = navStack.filterNot { it.startsWith("novel_detail:") }
                                        navStack = if (withoutDetail.isNotEmpty()) withoutDetail else listOf("novel")
                                    }
                                }

                                screen.startsWith("movie_detail_ext:") -> {
                                    val extToken = screen.removePrefix("movie_detail_ext:")
                                    val extReq = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(extToken)
                                    val synthId = extReq?.let {
                                        it.item.tmdbIdHint?.takeIf { tid -> tid > 0 }
                                            ?: com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.stableSyntheticMovieId(
                                                it.item.serverId, it.item.url, it.item.title
                                            )
                                    } ?: 0
                                    val extType = extReq?.item?.type ?: "movie"
                                    val isMovieCovered = currentRoute.startsWith("player:") ||
                                        currentRoute.startsWith("movie_player:") ||
                                        currentRoute.startsWith("movie_player_ext:") ||
                                        currentRoute.startsWith("manga_reader:") ||
                                        currentRoute.startsWith("novel_reader:") ||
                                        vm.activeDetailAnimeId != null ||
                                        vm.activeDetailMangaId != null ||
                                        vm.activeDetailNovelSlug != null
                                    MovieDetailsScreen(
                                        id = synthId,
                                        type = extType,
                                        onBack = { pop() },
                                        onPlay = { mId, mType, s, e -> push("movie_player:$mId:$mType:$s:$e") },
                                        onMovieClick = { mId, mType, mTitle, mPoster ->
                                            vm.openMovieDetail(mId, mType, mTitle, mPoster)
                                            push("movie_detail:$mId:$mType")
                                        },
                                        cachedTitle = extReq?.item?.title,
                                        cachedPoster = extReq?.item?.posterUrl,
                                        isCovered = isMovieCovered,
                                        extensionRequestToken = extToken,
                                        onPlayExtension = { tok, s, e, aud ->
                                            push("movie_player_ext:$tok:$s:$e:${aud.orEmpty()}")
                                        },
                                        onExtensionMovieClick = { nextItem ->
                                            val nextTok = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.registerLaunchRequest(nextItem)
                                            push("movie_detail_ext:$nextTok")
                                        },
                                        onBookmarksChanged = { vm.refreshMovieBookmarks() }
                                    )
                                }

                                screen.startsWith("movie_detail:") -> {
                                    val payload = screen.removePrefix("movie_detail:")
                                    val parts = payload.split(":")
                                    val mId = parts.getOrNull(0)?.toIntOrNull() ?: 0
                                    val mType = parts.getOrNull(1) ?: "movie"
                                    val knownItem = vm.findKnownAnime(mId)
                                    val knownHistory = vm.movieHistory.firstOrNull { it.id == mId && it.type.equals(mType, ignoreCase = true) }
                                    val cachedTitle = vm.pendingMovieTitleHint ?: knownItem?.displayTitle ?: knownHistory?.title
                                    val cachedPoster = vm.pendingMoviePosterHint ?: knownItem?.cover ?: knownHistory?.poster
                                    val isMovieCovered = currentRoute.startsWith("player:") ||
                                        currentRoute.startsWith("movie_player:") ||
                                        currentRoute.startsWith("movie_player_ext:") ||
                                        currentRoute.startsWith("manga_reader:") ||
                                        currentRoute.startsWith("novel_reader:") ||
                                        vm.activeDetailAnimeId != null ||
                                        vm.activeDetailMangaId != null ||
                                        vm.activeDetailNovelSlug != null
                                    MovieDetailsScreen(
                                        id = mId,
                                        type = mType,
                                        onBack = {
                                            vm.closeMovieDetail()
                                            pop()
                                        },
                                        onPlay = { id, type, s, e -> push("movie_player:$id:$type:$s:$e") },
                                        onMovieClick = { id, type, title, poster ->
                                            vm.openMovieDetail(id, type, title, poster)
                                            push("movie_detail:$id:$type")
                                        },
                                        cachedTitle = cachedTitle,
                                        cachedPoster = cachedPoster,
                                        isCovered = isMovieCovered,
                                        onBookmarksChanged = { vm.refreshMovieBookmarks() }
                                    )
                                }

                                screen.startsWith("player:") ||
                                screen.startsWith("movie_player:") ||
                                screen.startsWith("movie_player_ext:") ||
                                screen.startsWith("manga_reader:") ||
                                screen.startsWith("novel_reader:") -> {
                                    // Fullscreen media player and readers are rendered in the dedicated top layer above detail overlays
                                    Box(modifier = Modifier.fillMaxSize())
                                }
                            }
                        }

                        // ── IN-PLACE DETAIL OVERLAYS (Continuous, zero unmounting) ──
                        // 1. Anime Detail Overlay
                        val activeAnimeId = vm.activeDetailAnimeId
                        val isDetailCovered = currentRoute.startsWith("player:") ||
                            currentRoute.startsWith("movie_player:") ||
                            currentRoute.startsWith("movie_player_ext:") ||
                            currentRoute.startsWith("character_intel:") ||
                            currentRoute.startsWith("character_battle:") ||
                            currentRoute == "character_hub" ||
                            currentRoute.startsWith("manga_reader:") ||
                            currentRoute.startsWith("novel_reader:") ||
                            vm.activeDetailMangaId != null ||
                            vm.activeDetailNovelSlug != null
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeAnimeId != null &&
                                !currentRoute.startsWith("character_intel:") &&
                                !currentRoute.startsWith("character_battle:"),
                            enter = fadeIn(tween(220)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = tween(240)),
                            exit = fadeOut(tween(160))
                        ) {
                            if (activeAnimeId != null) {
                                DetailScreen(
                                    vm = vm,
                                    animeId = activeAnimeId,
                                    onBack = {
                                        if (sharedPosterCoordinator.phase == SharedTransitionPhase.PRESENTED || sharedPosterCoordinator.phase == SharedTransitionPhase.FORWARD) {
                                            sharedPosterCoordinator.returnBack { vm.closeAnimeDetail() }
                                        } else {
                                            vm.closeAnimeDetail()
                                        }
                                    },
                                    onPlay = { id, ep, prov ->
                                        playerOpenedFromDetail = true
                                        push("player:$id:$ep:${prov.id}")
                                    },
                                    isCovered = isDetailCovered,
                                    onCharacterClick = { cid -> push("character_intel:$cid") }
                                )
                            }
                        }

                        // 2. Manga Detail Overlay
                        val activeMangaId = vm.activeDetailMangaId
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeMangaId != null,
                            enter = fadeIn(tween(220)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = tween(240)),
                            exit = fadeOut(tween(160))
                        ) {
                            if (activeMangaId != null) {
                                MangaDetailScreen(
                                    vm = vm,
                                    mangaId = activeMangaId,
                                    onBack = {
                                        if (sharedPosterCoordinator.phase == SharedTransitionPhase.PRESENTED || sharedPosterCoordinator.phase == SharedTransitionPhase.FORWARD) {
                                            sharedPosterCoordinator.returnBack { vm.closeMangaDetail() }
                                        } else {
                                            vm.closeMangaDetail()
                                        }
                                    },
                                    onReadChapter = { mId, chId ->
                                        val cm = com.nyyrox.aniverse.data.manga.MangaRepository.cleanWeebId(mId)
                                        val cc = com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(chId)
                                        push("manga_reader:${android.net.Uri.encode(cm)}:${android.net.Uri.encode(cc)}")
                                    },
                                    onAnimeClick = { animeId ->
                                        sharedPosterCoordinator.reset()
                                        vm.closeMangaDetail()
                                        vm.openAnimeDetail(animeId)
                                    },
                                    onNovelClick = { novelSlug, title, poster ->
                                        sharedPosterCoordinator.reset()
                                        vm.closeMangaDetail()
                                        vm.openNovelDetail(novelSlug, title, poster)
                                    },
                                    onMangaClick = { newMangaId, title, poster ->
                                        sharedPosterCoordinator.reset()
                                        vm.closeMangaDetail()
                                        vm.openMangaDetail(newMangaId, title, poster)
                                    }
                                )
                            }
                        }

                        // 3. Novel Detail Overlay
                        val activeNovelSlug = vm.activeDetailNovelSlug
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeNovelSlug != null,
                            enter = fadeIn(tween(220)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = tween(240)),
                            exit = fadeOut(tween(160))
                        ) {
                            if (activeNovelSlug != null) {
                                NovelDetailScreen(
                                    vm = vm,
                                    novelSlug = activeNovelSlug,
                                    onBack = {
                                        if (sharedPosterCoordinator.phase == SharedTransitionPhase.PRESENTED || sharedPosterCoordinator.phase == SharedTransitionPhase.FORWARD) {
                                            sharedPosterCoordinator.returnBack { vm.closeNovelDetail() }
                                        } else {
                                            vm.closeNovelDetail()
                                        }
                                    },
                                    onReadChapter = { nSlug, chSlug ->
                                        push("novel_reader:$nSlug:$chSlug")
                                    },
                                    onAnimeClick = { animeId ->
                                        sharedPosterCoordinator.reset()
                                        vm.closeNovelDetail()
                                        vm.openAnimeDetail(animeId)
                                    },
                                    onMangaClick = { mangaId, title, poster ->
                                        sharedPosterCoordinator.reset()
                                        vm.closeNovelDetail()
                                        vm.openMangaDetail(mangaId, title, poster)
                                    },
                                    onNovelClick = { newSlug, title, poster ->
                                        sharedPosterCoordinator.reset()
                                        vm.closeNovelDetail()
                                        vm.openNovelDetail(newSlug, title, poster)
                                    }
                                )
                            }
                        }

                        // ── FULLSCREEN MEDIA PLAYER & READERS (Topmost Layer - Rendered above Detail Overlays) ──
                        // 1. CinePlayer Screen
                        val isPlayerActive = currentRoute.startsWith("player:")
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isPlayerActive,
                            enter = fadeIn(tween(220)),
                            exit = androidx.compose.animation.ExitTransition.None
                        ) {
                            if (isPlayerActive) {
                                PlayerScreen(
                                    vm = vm,
                                    animeId = playerId,
                                    initialEpisode = playerEpisode,
                                    initialProviderId = playerProviderId,
                                    partyRoomId = playerPartyRoomId,
                                    hostPartyOnStart = playerHostPartyOnStart,
                                    onPlayAnime = { nextId, nextEp ->
                                        push("player:$nextId:$nextEp:")
                                    },
                                    onBack = {
                                        if (!playerOpenedFromDetail && vm.activeDetailAnimeId != null) {
                                            vm.closeAnimeDetail()
                                        }
                                        pop()
                                    }
                                )
                            }
                        }

                        // 1b. Movie CinePlayer Screen
                        val isMoviePlayerActive = currentRoute.startsWith("movie_player:") || currentRoute.startsWith("movie_player_ext:")
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isMoviePlayerActive,
                            enter = fadeIn(tween(220)),
                            exit = androidx.compose.animation.ExitTransition.None
                        ) {
                            if (isMoviePlayerActive) {
                                if (isExtMoviePlayer && extPlayerToken != null) {
                                    val cachedState = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getCachedDetailState(extPlayerToken)
                                    val synthId = cachedState?.details?.id?.takeIf { it != 0 }
                                        ?: extPlayerReq?.let {
                                            it.item.tmdbIdHint?.takeIf { tid -> tid > 0 }
                                                ?: com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.stableSyntheticMovieId(
                                                    it.item.serverId, it.item.url, it.item.title
                                                )
                                        }
                                        ?: 0
                                    val effType = cachedState?.details?.type ?: extPlayerReq?.item?.type ?: "movie"
                                    MoviePlayerScreen(
                                        id = synthId,
                                        type = effType,
                                        initialSeason = extPlayerSeason,
                                        initialEpisode = extPlayerEpisode,
                                        onOpenMovie = { mId, mType, _, _ -> push("movie_detail:$mId:$mType") },
                                        extensionRequestToken = extPlayerToken,
                                        initialAudio = extPlayerAudio,
                                        vm = vm,
                                        onBack = { pop() }
                                    )
                                } else {
                                    MoviePlayerScreen(
                                        id = moviePlayerId,
                                        type = moviePlayerType,
                                        initialSeason = moviePlayerSeason,
                                        initialEpisode = moviePlayerEpisode,
                                        partyRoomId = moviePlayerPartyRoomId,
                                        hostPartyOnStart = moviePlayerHostPartyOnStart,
                                        onOpenMovie = { mId, mType, _, _ -> push("movie_detail:$mId:$mType") },
                                        vm = vm,
                                        onBack = { pop() }
                                    )
                                }
                            }
                        }

                        // 2. Manga Reader Screen
                        val isMangaReaderActive = currentRoute.startsWith("manga_reader:")
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isMangaReaderActive,
                            enter = fadeIn(tween(220)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = tween(240)),
                            exit = fadeOut(tween(160))
                        ) {
                            if (isMangaReaderActive) {
                                MangaReaderScreen(
                                    vm = vm,
                                    mangaId = mangaReaderId,
                                    chapterId = mangaReaderChapterId,
                                    onBack = {
                                        vm.refreshStorageData()
                                        val withoutReader = navStack.filterNot { it.startsWith("manga_reader:") }
                                        navStack = if (withoutReader.isNotEmpty()) withoutReader else listOf("manga")
                                    },
                                     onSelectChapter = { newCh ->
                                         val cleanCh = com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(newCh)
                                         val withoutReader = navStack.filterNot { it.startsWith("manga_reader:") }
                                         navStack = withoutReader + "manga_reader:${android.net.Uri.encode(mangaReaderId)}:${android.net.Uri.encode(cleanCh)}"
                                     }
                                )
                            }
                        }

                        // 3. Novel Reader Screen
                        val isNovelReaderActive = currentRoute.startsWith("novel_reader:")
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isNovelReaderActive,
                            enter = fadeIn(tween(220)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = tween(240)),
                            exit = fadeOut(tween(160))
                        ) {
                            if (isNovelReaderActive) {
                                NovelReaderScreen(
                                    vm = vm,
                                    novelSlug = novelReaderSlug,
                                    chapterSlug = novelReaderChapterSlug,
                                    onBack = {
                                        val withoutReader = navStack.filterNot { it.startsWith("novel_reader:") }
                                        navStack = if (withoutReader.isNotEmpty()) withoutReader else listOf("novel")
                                    },
                                    onSelectChapter = { newCh ->
                                        val withoutReader = navStack.filterNot { it.startsWith("novel_reader:") }
                                        navStack = withoutReader + "novel_reader:$novelReaderSlug:$newCh"
                                    }
                                )
                            }
                        }
                    }

                    // Fixed Glassmorphic Bottom Dock on mobile only (smoothly slides away when keyboard/IME opens)
                    val isImeVisible = WindowInsets.ime.getBottom(
                        androidx.compose.ui.platform.LocalDensity.current
                    ) > 0
                    val dockImeProgress by animateFloatAsState(
                        targetValue = if (isImeVisible) 0f else 1f,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "dockImeHide"
                    )
                    if (isRootRoute && !deviceProfile.usesRail && dockImeProgress > 0.01f) {
                        OttBottomDock(
                            currentRoute = currentRoute,
                            onNavigate = { switchTab(it) },
                            userAvatarUrl = vm.userProfile.avatarUrl,
                            avatarDecorationId = vm.userProfile.avatarDecorationId,
                            avatarFrameId = vm.userProfile.avatarFrameId,
                            backdrop = appBackdropLayer,
                            collapsed = chrome.bottomCollapsed,
                            onExpand = { chrome.expandBottom() },
                            onCommunityClick = { push("community") },
                            onSearchClick = { push("search") },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .graphicsLayer {
                                    translationY = (1f - dockImeProgress) * 110.dp.toPx()
                                    alpha = dockImeProgress
                                    scaleX = 0.94f + 0.06f * dockImeProgress
                                    scaleY = 0.94f + 0.06f * dockImeProgress
                                }
                        )
                    }

                    // Dedicated Circular Notification, Download and Profile Buttons pinned at top-right (mobile only)
                    val topChromeVisible = currentRoute != "home" || chrome.topExpanded
                    val topChromeProgress by animateFloatAsState(
                        targetValue = if (topChromeVisible) 1f else 0f,
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                        label = "topChromeVisible"
                    )
                    val isHubRoute = currentRoute == "hub" || currentRoute == "community" || currentRoute.startsWith("hub:")
                    if (!deviceProfile.usesRail && isRootRoute && !isHubRoute && currentRoute != "profile" && currentRoute != "browse" && topChromeProgress > 0.01f) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .graphicsLayer {
                                    val t = topChromeProgress.coerceIn(0f, 1f)
                                    translationY = -72.dp.toPx() * (1f - t)
                                    alpha = t
                                }
                                .statusBarsPadding()
                                .padding(end = 16.dp, top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OttDownloadBubble(
                                vm = vm,
                                p = rememberHomePalette(),
                                onClick = { push("downloads") }
                            )
                            OttNotificationBubble(
                                p = rememberHomePalette(),
                                unreadCount = vm.unreadNotificationsCount,
                                onClick = { push("notifications") }
                            )
                            OttProfileBubble(
                                p = rememberHomePalette(),
                                avatarUrl = vm.userProfile.avatarUrl,
                                decorationId = vm.userProfile.avatarDecorationId,
                                frameId = vm.userProfile.avatarFrameId,
                                onClick = { switchTab("profile") },
                                size = 40.dp
                            )
                        }
                    }

                    val showZenkaOnboarding = (!vm.isFirstTimeSetupCompleted && !isFullscreenOverlayRoute) || vm.showOnboardingSetupOverlay

                    // Compulsory username setup overlay for logged in users who do not have a username yet
                    if (!showZenkaOnboarding && vm.authState is AuthState.LoggedIn && (vm.isUsernameSetupRequired || vm.userProfile.username.isBlank()) && !vm.authLoading && currentRoute != "login") {
                        CompulsoryUsernameDialog(
                            vm = vm,
                            onUsernameSet = { }
                        )
                    }

                    // In-App Release Update Dialog (Prompted if installed version < latest GitHub release)
                    pendingUpdateRelease?.let { release ->
                        ZenkaiUpdateDialog(
                            release = release,
                            onDontRemindToday = {
                                dismissedUpdateThisSession = true
                                pendingUpdateRelease = null
                            },
                            onDismiss = {
                                dismissedUpdateThisSession = true
                                pendingUpdateRelease = null
                            }
                        )
                    }

                    // Automatic Post-Update What's New Changelog Modal (shown once per new build/update)
                    val isPlayerOrReaderRoute = currentRoute.startsWith("player") ||
                        currentRoute.startsWith("movie_player") ||
                        currentRoute.startsWith("manga_reader") ||
                        currentRoute.startsWith("novel_reader")
                    LaunchedEffect(isPlayerOrReaderRoute) {
                        if (isPlayerOrReaderRoute) {
                            com.nyyrox.aniverse.data.music.MusicRepository.pausePlayback()
                        }
                    }
                    if (currentRoute != "music" && currentRoute != "shorts_tv" && currentRoute != "live_tv" && currentRoute != "wrapped" && !isPlayerOrReaderRoute && currentRoute != "login" && currentRoute != "splash") {
                        com.nyyrox.aniverse.ui.screens.MusicEdgeMiniOverlay(
                            onOpenMusic = { push("music") },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }

                    // One-time "Check your Wrapped" prompt shown on Home after first open of this release
                    val wrappedPromptPrefs = remember(context) {
                        context.getSharedPreferences("zenkai_wrapped_prefs", android.content.Context.MODE_PRIVATE)
                    }
                    var showWrappedPrompt by remember { mutableStateOf(false) }
                    LaunchedEffect(currentRoute) {
                        if (currentRoute == "home" && !wrappedPromptPrefs.getBoolean("seen_wrapped_prompt_181", false)) {
                            kotlinx.coroutines.delay(900L)
                            showWrappedPrompt = true
                        }
                    }
                    if (showWrappedPrompt && currentRoute == "home") {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xB3000000))
                                .clickable {
                                    wrappedPromptPrefs.edit().putBoolean("seen_wrapped_prompt_181", true).apply()
                                    showWrappedPrompt = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier
                                    .padding(horizontal = 28.dp)
                                    .fillMaxWidth(0.90f)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                    .background(Color(0xFF0A0A0C))
                                    .border(1.dp, Color(0xFF232327), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                    .clickable(enabled = false) {}
                                    .padding(24.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "ZENKAI 2026 WRAPPED",
                                    color = Color(0xFFE50914),
                                    fontSize = 11.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.8.sp
                                )
                                Text(
                                    text = "Check your Wrapped",
                                    color = Color(0xFFF5F5F7),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "Your anime, movies, shorts, music, streak and rank summary is ready.",
                                    color = Color(0xFF8C8C93),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Later",
                                        color = Color(0xFF8C8C93),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .clickable {
                                                wrappedPromptPrefs.edit().putBoolean("seen_wrapped_prompt_181", true).apply()
                                                showWrappedPrompt = false
                                            }
                                            .padding(vertical = 6.dp)
                                    )
                                    Text(
                                        text = "Open Wrapped",
                                        color = Color(0xFFE50914),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clickable {
                                                wrappedPromptPrefs.edit().putBoolean("seen_wrapped_prompt_181", true).apply()
                                                showWrappedPrompt = false
                                                push("wrapped")
                                            }
                                            .padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (showGlobalPluginsSheet) {
                        com.nyyrox.aniverse.ui.components.PluginsSheet(
                            onDismiss = { showGlobalPluginsSheet = false },
                            onBrowseExtension = { ext ->
                                showGlobalPluginsSheet = false
                                push("browse:extensions:${ext.serverId}")
                            }
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showZenkaOnboarding,
                        enter = slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 6 } +
                            scaleIn(initialScale = 0.94f, animationSpec = tween(360, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(300)),
                        exit = slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it / 8 } +
                            scaleOut(targetScale = 0.96f, animationSpec = tween(240)) +
                            fadeOut(tween(220))
                    ) {
                        ZenkaiOnboardingOverlay(
                            vm = vm,
                            onOpenFullPluginsSheet = { showGlobalPluginsSheet = true },
                            onFinished = { }
                        )
                    }
                    if (pendingUpdateRelease == null && !isPlayerOrReaderRoute) {
                        postUpdateChangelogRelease?.let { installedRelease ->
                            val ackPostUpdate = {
                                postUpdateStampToAck?.let {
                                    com.nyyrox.aniverse.data.StorageManager(context).setLastSeenAppInstallStamp(it)
                                }
                                postUpdateChangelogRelease = null
                            }
                            com.nyyrox.aniverse.ui.screens.ZenkaiWhatsNewDialog(
                                release = installedRelease,
                                onOpenAllChangelogs = {
                                    ackPostUpdate()
                                    showAllChangelogsAfterUpdate = true
                                },
                                onDismiss = { ackPostUpdate() }
                            )
                        }
                    }

                    if (showAllChangelogsAfterUpdate) {
                        com.nyyrox.aniverse.ui.screens.ZenkaiChangelogsOverlay(
                            onDismiss = { showAllChangelogsAfterUpdate = false }
                        )
                    }

                    // Polite In-App Broadcast Announcement Modal (shown once per new Supabase broadcast)
                    activeBroadcastAnnouncement?.let { broadcast ->
                        val markBroadcastSeen = {
                            dismissedBroadcastId = broadcast.id
                            runCatching {
                                context.getSharedPreferences("zenkai_notifs_cache", android.content.Context.MODE_PRIVATE)
                                    .edit().putBoolean("shown_broadcast_modal_${broadcast.id}", true).apply()
                            }
                            vm.markNotificationAsRead(broadcast.id)
                        }
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { markBroadcastSeen() },
                            containerColor = Color(0xFF14161F),
                            titleContentColor = Color.White,
                            textContentColor = Color(0xFFD6DAE6),
                            title = {
                                Text(
                                    text = broadcast.title.ifBlank { "Zenkai Announcement" },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            },
                            text = {
                                Text(
                                    text = broadcast.message,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    color = Color(0xFFD6DAE6)
                                )
                            },
                            confirmButton = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val shareTarget = broadcast.actionUrl?.takeIf { it.startsWith("http") }
                                        ?: "https://github.com/Nyyrox/Zenkai/releases/latest"
                                    androidx.compose.material3.TextButton(
                                        onClick = {
                                            markBroadcastSeen()
                                            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    android.content.Intent.EXTRA_TEXT,
                                                    "Hey! Check out Zenkai for anime, movies & series (with Chromecast, offline folder downloads & Skip Intro/Outro). Grab the latest release here: $shareTarget"
                                                )
                                            }
                                            runCatching {
                                                context.startActivity(
                                                    android.content.Intent.createChooser(shareIntent, "Share Zenkai with friends")
                                                )
                                            }
                                        }
                                    ) {
                                        Text("Share", color = Color(0xFF38BDF8), fontWeight = FontWeight.SemiBold)
                                    }
                                    if (!broadcast.actionUrl.isNullOrBlank()) {
                                        androidx.compose.material3.Button(
                                            onClick = {
                                                markBroadcastSeen()
                                                runCatching {
                                                    val intent = android.content.Intent(
                                                        android.content.Intent.ACTION_VIEW,
                                                        android.net.Uri.parse(broadcast.actionUrl)
                                                    ).apply {
                                                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                }
                                            },
                                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = Color.Black
                                            )
                                        ) {
                                            Text(
                                                text = broadcast.actionLabel?.ifBlank { "Open" } ?: "Open",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = { markBroadcastSeen() }) {
                                    Text("Later", color = Color(0xFF94A3B8))
                                }
                            }
                        )
                    }
                    } // close workspace Box(weight(1f))
                } // close outer Row
            }
        }
    }
}
}


@Composable
private fun OttCommunityBubble(
    p: com.nyyrox.aniverse.ui.screens.HomePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "communityBubblePress"
    )

    Box(
        modifier = modifier
            .size(size)
            .zenkaiFocus(androidx.compose.foundation.shape.CircleShape, scaleOnFocus = 1.08f, interactionSource = source)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = source,
                indication = null
            ) {
                com.nyyrox.aniverse.util.AppHaptics.tick(context)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(p.flatFill)
                .border(1.dp, p.glassBorder, androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Forum,
                contentDescription = "Zenkai Lounge",
                tint = p.textMuted,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun OttNotificationBubble(
    p: com.nyyrox.aniverse.ui.screens.HomePalette,
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "notifBubblePress"
    )
    Box(
        modifier = modifier
            .size(size)
            .zenkaiFocus(androidx.compose.foundation.shape.CircleShape, scaleOnFocus = 1.08f, interactionSource = source)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = source, indication = null) {
                com.nyyrox.aniverse.util.AppHaptics.tick(context)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(p.flatFill)
                .border(1.dp, p.glassBorder, androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = "Notifications",
                tint = if (unreadCount > 0) Color.White else p.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        if (unreadCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0xFFE11D48)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}


@Composable
private fun OttDownloadBubble(
    vm: MainViewModel,
    p: com.nyyrox.aniverse.ui.screens.HomePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val allTasks by vm.downloadManager.tasks.collectAsState()
    val activeTasks = remember(allTasks) {
        allTasks.filter {
            it.status == com.nyyrox.aniverse.data.download.DownloadStatus.DOWNLOADING ||
            it.status == com.nyyrox.aniverse.data.download.DownloadStatus.QUEUED
        }
    }
    val isDownloading = activeTasks.isNotEmpty()
    val dlAccent = if (p.dark) Color(0xFFC82236) else Color(0xFFB91C2E)
    val dlTrack = if (p.dark) Color(0x28FFFFFF) else Color(0x1F000000)

    val rawProgress = remember(activeTasks) {
        if (activeTasks.isEmpty()) 0f
        else {
            val downloading = activeTasks.filter { it.status == com.nyyrox.aniverse.data.download.DownloadStatus.DOWNLOADING }
            val list = if (downloading.isNotEmpty()) downloading else activeTasks
            val avg = list.map {
                val p = it.progress
                if (p.isNaN() || !p.isFinite()) 0f else p.coerceIn(0f, 1f)
            }.average().toFloat()
            if (avg.isNaN() || !avg.isFinite()) 0f else avg.coerceIn(0f, 1f)
        }
    }

    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "dlBubbleProgress"
    )
    val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)

    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "dlPulse")
    val pulseY by infiniteTransition.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(650, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "dlArrowPulse"
    )

    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "dlBubblePress"
    )

    Box(
        modifier = modifier
            .size(40.dp)
            .zenkaiFocus(androidx.compose.foundation.shape.CircleShape, scaleOnFocus = 1.08f, interactionSource = source)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(p.flatFill)
            .border(
                width = 1.dp,
                color = if (isDownloading) dlAccent.copy(alpha = 0.45f) else p.glassBorder,
                shape = androidx.compose.foundation.shape.CircleShape
            )
            .clickable(interactionSource = source, indication = null) {
                com.nyyrox.aniverse.util.AppHaptics.tick(context)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (isDownloading) {
            androidx.compose.material3.CircularProgressIndicator(
                progress = { animatedProgress.coerceIn(0.06f, 1f) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.5.dp),
                color = dlAccent,
                strokeWidth = 2.4.dp,
                trackColor = dlTrack
            )
            if (percent > 0) {
                Text(
                    text = "$percent%",
                    color = p.text,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            } else {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = "Downloading",
                    tint = dlAccent,
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer { translationY = pulseY }
                )
            }
        } else {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = "Downloads",
                tint = p.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
