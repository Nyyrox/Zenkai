package com.zenkai.v2.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.zenkai.v2.ui.tv.TvFocusIndication
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.dp
import com.zenkai.v2.BuildConfig
import com.zenkai.v2.data.ZenkaiUpdateInfo
import com.zenkai.v2.data.ZenkaiUpdater
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import com.zenkai.v2.data.MediaCardItem
import com.zenkai.v2.data.TopDestination
import com.zenkai.v2.data.ZenkaiViewModel
import com.zenkai.v2.ui.mobile.MobileShell
import com.zenkai.v2.ui.screens.DetailScreen
import com.zenkai.v2.ui.screens.PlayerScreen
import com.zenkai.v2.ui.theme.ZenkaiTheme
import com.zenkai.v2.ui.tv.TvShell

sealed interface ZenkaiRoute {
    data object Root : ZenkaiRoute
    data class Detail(val item: MediaCardItem) : ZenkaiRoute
    data class Player(
        val item: MediaCardItem,
        val season: Int,
        val episode: Int,
        val imdbId: String?
    ) : ZenkaiRoute
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppRoot(
    vm: ZenkaiViewModel,
    widthSizeClass: WindowWidthSizeClass,
    forceTv: Boolean = false
) {
    val context = LocalContext.current
    val isTv = remember(context, forceTv) {
        val uiMode = (context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType
        forceTv || uiMode == Configuration.UI_MODE_TYPE_TELEVISION
    }
    val isTablet = !isTv && widthSizeClass >= WindowWidthSizeClass.Medium

    val themeMode by vm.themeMode.collectAsState()
    val languageCode by vm.languageCode.collectAsState()
    val homeState by vm.homeState.collectAsState()
    val searchState by vm.searchState.collectAsState()
    val detailState by vm.detailState.collectAsState()
    val playerState by vm.playerState.collectAsState()
    val continueWatching by vm.continueWatching.collectAsState()
    val playerPrefs by vm.playerPrefs.collectAsState()
    val library by vm.library.collectAsState()

    var currentTab by rememberSaveable { mutableStateOf(TopDestination.HOME) }
    val backStack = remember { mutableStateListOf<ZenkaiRoute>(ZenkaiRoute.Root) }
    val updateScope = rememberCoroutineScope()
    var pendingUpdate by remember { mutableStateOf<ZenkaiUpdateInfo?>(null) }
    var updateProgress by remember { mutableStateOf<Int?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val info = ZenkaiUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
        if (info?.isNewer == true) {
            pendingUpdate = info
        }
    }

    val startPlayer: (MediaCardItem, Int, Int, String?) -> Unit = { item, s, ep, imdb ->
        vm.playItem(item = item, season = s, episode = ep, imdbId = imdb)
        backStack.add(ZenkaiRoute.Player(item, s, ep, imdb))
    }

    val changeLanguage: (String) -> Unit = { code ->
        if (code != languageCode) {
            vm.setLanguage(code)
            (context as? Activity)?.recreate()
        }
    }
    val popDetail: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            (backStack.last() as? ZenkaiRoute.Detail)?.let { vm.loadDetail(it.item) }
        }
    }
    BackHandler(enabled = backStack.size == 1 && currentTab != TopDestination.HOME) {
        currentTab = TopDestination.HOME
    }

    ZenkaiTheme(themeMode = themeMode) {
        val ring = MaterialTheme.colorScheme.onBackground
        CompositionLocalProvider(
            LocalIndication provides if (isTv) TvFocusIndication(ring) else LocalIndication.current
        ) {
        SharedTransitionLayout {
            NavDisplay(
                backStack = backStack,
                onBack = {
                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                },
                transitionSpec = {
                    (fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f)) togetherWith fadeOut(tween(200))
                },
                popTransitionSpec = {
                    fadeIn(tween(260)) togetherWith (fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.96f))
                },
                entryProvider = { route ->
                    when (route) {
                        is ZenkaiRoute.Root -> NavEntry(route, contentKey = "root") {
                            if (isTv) {
                                TvShell(
                                    currentTab = currentTab,
                                    homeState = homeState,
                                    searchState = searchState,
                                    library = library,
                                    themeMode = themeMode,
                                    languageCode = languageCode,
                                    onTabSelected = { currentTab = it },
                                    onQueryChange = vm::search,
                                    onSelectBrowseKind = { k -> vm.setBrowseFilter(k) },
                                    onSelectBrowseGenre = { g -> vm.setBrowseFilter(searchState.selectedKind, g) },
                                    onRetryHome = vm::loadHome,
                                    onItemClick = { item ->
                                        vm.loadDetail(item)
                                        backStack.add(ZenkaiRoute.Detail(item))
                                    },
                                    onThemeChange = vm::setThemeMode,
                                    onLanguageChange = changeLanguage,
                                    onImportAniList = vm::importAniListWatchlist,
                                    onImportJson = vm::importLibraryJson,
                                    onExportJson = vm::exportLibraryJson
                                )
                            } else {
                                MobileShell(
                                    currentTab = currentTab,
                                    isTablet = isTablet,
                                    homeState = homeState,
                                    searchState = searchState,
                                    detailState = detailState,
                                    continueWatching = continueWatching,
                                    library = library,
                                    themeMode = themeMode,
                                    languageCode = languageCode,
                                    onTabSelected = { currentTab = it },
                                    onQueryChange = vm::search,
                                    onSelectBrowseKind = { k -> vm.setBrowseFilter(k) },
                                    onSelectBrowseGenre = { g -> vm.setBrowseFilter(searchState.selectedKind, g) },
                                    onRetryHome = vm::loadHome,
                                    onSelectItem = vm::loadDetail,
                                    onContinueClick = { cw ->
                                        vm.loadDetail(cw.card)
                                        startPlayer(cw.card, cw.season, cw.episode, null)
                                    },
                                    onSetLibraryStatus = vm::setLibraryStatus,
                                    onImportAniList = vm::importAniListWatchlist,
                                    onImportJson = vm::importLibraryJson,
                                    onExportJson = vm::exportLibraryJson,
                                    onSeasonSelect = vm::selectSeason,
                                    onPlay = startPlayer,
                                    onThemeChange = vm::setThemeMode,
                                    onLanguageChange = changeLanguage,
                                    sharedScope = this@SharedTransitionLayout
                                )
                            }
                        }

                        is ZenkaiRoute.Detail -> NavEntry(
                            route,
                            contentKey = "detail_${route.item.kind}_${route.item.id}"
                        ) {
                            val focus = remember { FocusRequester() }
                            LaunchedEffect(detailState.detail != null) {
                                if (isTv) runCatching { focus.requestFocus() }
                            }
                            Box(
                                Modifier.fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                                    .focusRequester(focus)
                                    .focusGroup()
                            ) {
                            val curStatus = library.firstOrNull {
                                it.card.id == route.item.id && it.card.kind == route.item.kind
                            }?.status
                            DetailScreen(
                                state = detailState,
                                libraryStatus = curStatus,
                                onSetLibraryStatus = { st -> vm.setLibraryStatus(detailState.detail?.card ?: route.item, st) },
                                onBack = popDetail,
                                onSeasonSelect = vm::selectSeason,
                                onPlay = startPlayer,
                                onRecommendationClick = { rec ->
                                    vm.loadDetail(rec)
                                    backStack.add(ZenkaiRoute.Detail(rec))
                                }
                            )
                            }
                        }

                        is ZenkaiRoute.Player -> NavEntry(
                            route,
                            contentKey = "player_${route.item.kind}_${route.item.id}_${route.season}_${route.episode}"
                        ) {
                            PlayerScreen(
                                item = route.item,
                                state = playerState,
                                servers = vm.extractor.serversFor(route.item.kind),
                                episodes = detailState.episodes,
                                prefs = playerPrefs,
                                onUpdatePrefs = vm::updatePlayerPrefs,
                                onSaveProgress = { s, ep, pos, dur ->
                                    vm.saveWatchProgress(route.item, s, ep, pos, dur)
                                },
                                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
                                onSelectServer = { srv ->
                                    vm.playItem(
                                        item = route.item,
                                        season = playerState.season,
                                        episode = playerState.episode,
                                        serverId = srv,
                                        isDub = playerState.isDub,
                                        imdbId = route.imdbId
                                    )
                                },
                                onSelectEpisode = { epNum ->
                                    vm.playItem(
                                        item = route.item,
                                        season = playerState.season,
                                        episode = epNum,
                                        serverId = playerState.serverId,
                                        isDub = playerState.isDub,
                                        imdbId = route.imdbId
                                    )
                                },
                                onToggleDub = { dub ->
                                    vm.playItem(
                                        item = route.item,
                                        season = playerState.season,
                                        episode = playerState.episode,
                                        serverId = playerState.serverId,
                                        isDub = dub,
                                        imdbId = route.imdbId
                                    )
                                },
                                onWrongShow = { customTitle ->
                                    vm.playItem(
                                        item = route.item,
                                        season = playerState.season,
                                        episode = playerState.episode,
                                        serverId = playerState.serverId,
                                        isDub = playerState.isDub,
                                        imdbId = null,
                                        overrideTitle = customTitle
                                    )
                                },
                                onRetry = {
                                    vm.playItem(
                                        item = route.item,
                                        season = playerState.season,
                                        episode = playerState.episode,
                                        serverId = playerState.serverId,
                                        isDub = playerState.isDub,
                                        imdbId = route.imdbId
                                    )
                                }
                            )
                        }
                    }
                }
            )
        }
    }
    pendingUpdate?.let { upd ->
        AlertDialog(
            onDismissRequest = { if (updateProgress == null) { pendingUpdate = null; updateError = null } },
            title = { Text("Zenkai Update Available") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${upd.title} (${upd.tag})", style = MaterialTheme.typography.labelLarge)
                    if (updateProgress != null) {
                        Text("Downloading APK... ${updateProgress}%", style = MaterialTheme.typography.bodySmall)
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (updateProgress ?: 0) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!updateError.isNullOrBlank()) {
                        Text("Download failed: $updateError", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    com.zenkai.v2.ui.screens.MarkdownReleaseNotes(
                        markdown = upd.changelog.ifBlank { "A new zenkai-tv release is available." }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = updateProgress == null,
                    onClick = {
                        val dl = upd.apkUrl
                        if (dl.contains(".apk", ignoreCase = true)) {
                            updateError = null
                            updateProgress = 0
                            updateScope.launch {
                                val res = ZenkaiUpdater.downloadAndInstallApk(context, dl) { pct ->
                                    updateProgress = pct
                                }
                                updateProgress = null
                                if (res.isSuccess) {
                                    pendingUpdate = null
                                } else {
                                    updateError = res.exceptionOrNull()?.message ?: "Error"
                                }
                            }
                        } else {
                            pendingUpdate = null
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dl))) }
                        }
                    }
                ) { Text(if (updateProgress != null) "Installing..." else "Install Update") }
            },
            dismissButton = {
                if (updateProgress == null) {
                    TextButton(onClick = { pendingUpdate = null; updateError = null }) { Text("Later") }
                }
            }
        )
    }
        }
}
