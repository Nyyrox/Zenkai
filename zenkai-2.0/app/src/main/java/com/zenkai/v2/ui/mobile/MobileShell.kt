package com.zenkai.v2.ui.mobile

import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.zenkai.v2.R
import com.zenkai.v2.data.ContinueWatchingItem
import com.zenkai.v2.data.DetailUiState
import com.zenkai.v2.data.HomeUiState
import com.zenkai.v2.data.LibraryEntry
import com.zenkai.v2.data.MediaCardItem
import com.zenkai.v2.data.MediaKind
import com.zenkai.v2.data.SearchUiState
import com.zenkai.v2.data.ThemeMode
import com.zenkai.v2.data.TopDestination
import com.zenkai.v2.data.WatchStatus
import com.zenkai.v2.ui.screens.DetailScreen
import com.zenkai.v2.ui.screens.HomeScreen
import com.zenkai.v2.ui.screens.LibraryScreen
import com.zenkai.v2.ui.screens.SearchScreen
import com.zenkai.v2.ui.screens.SettingsScreen
import com.zenkai.v2.ui.theme.ZenkaiIcons
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MobileShell(
    currentTab: TopDestination,
    isTablet: Boolean,
    homeState: HomeUiState,
    searchState: SearchUiState,
    detailState: DetailUiState,
    continueWatching: List<ContinueWatchingItem> = emptyList(),
    library: List<LibraryEntry> = emptyList(),
    themeMode: ThemeMode,
    languageCode: String,
    onTabSelected: (TopDestination) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectBrowseKind: (MediaKind?) -> Unit,
    onSelectBrowseGenre: (Int?) -> Unit,
    onRetryHome: () -> Unit,
    onSelectItem: (MediaCardItem) -> Unit,
    onContinueClick: (ContinueWatchingItem) -> Unit = {},
    onSetLibraryStatus: (MediaCardItem, WatchStatus?) -> Unit = { _, _ -> },
    onImportAniList: suspend (String) -> Int = { 0 },
    onImportJson: (String) -> Int = { 0 },
    onExportJson: () -> String = { "[]" },
    onSeasonSelect: (Int, Int) -> Unit,
    onPlay: (MediaCardItem, Int, Int, String?) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (String) -> Unit,
    sharedScope: SharedTransitionScope? = null,
    animatedScope: AnimatedVisibilityScope? = null
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<MediaCardItem>()
    val scope = rememberCoroutineScope()

    val openDetail: (MediaCardItem) -> Unit = { item ->
        onSelectItem(item)
        scope.launch {
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, item)
        }
    }

    BackHandler(enabled = currentTab != TopDestination.SETTINGS && navigator.canNavigateBack()) {
        scope.launch { navigator.navigateBack() }
    }

    val navItems = listOf(
        Triple(TopDestination.HOME, R.string.nav_home, ZenkaiIcons.Home),
        Triple(TopDestination.ANIME, R.string.nav_anime, ZenkaiIcons.Spark),
        Triple(TopDestination.MOVIES, R.string.nav_movies, ZenkaiIcons.Movie),
        Triple(TopDestination.SERIES, R.string.nav_series, ZenkaiIcons.Tv),
        Triple(TopDestination.SEARCH, R.string.nav_search, ZenkaiIcons.Search),
        Triple(TopDestination.LIBRARY, R.string.nav_library, ZenkaiIcons.Bookmark),
        Triple(TopDestination.SETTINGS, R.string.nav_settings, ZenkaiIcons.Settings)
    )

    val scheme = MaterialTheme.colorScheme
    val itemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = scheme.background, indicatorColor = scheme.onBackground,
            selectedTextColor = scheme.onBackground, unselectedIconColor = scheme.onSurfaceVariant
        ),
        navigationRailItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = scheme.background, indicatorColor = scheme.onBackground,
            selectedTextColor = scheme.onBackground, unselectedIconColor = scheme.onSurfaceVariant
        )
    )

    NavigationSuiteScaffold(
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = scheme.background,
            navigationRailContainerColor = scheme.background
        ),
        navigationSuiteItems = {
            navItems.forEach { (dest, labelRes, icon) ->
                item(
                    selected = currentTab == dest,
                    alwaysShowLabel = false,
                    colors = itemColors,
                    onClick = {
                        scope.launch { while (navigator.canNavigateBack()) navigator.navigateBack() }
                        onTabSelected(dest)
                    },
                    icon = { Icon(icon, contentDescription = stringResource(labelRes)) },
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (currentTab == TopDestination.SETTINGS) {
                    SettingsScreen(
                        themeMode = themeMode,
                        languageCode = languageCode,
                        onThemeChange = onThemeChange,
                        onLanguageChange = onLanguageChange,
                        onImportAniList = onImportAniList,
                        onImportJson = onImportJson,
                        onExportJson = onExportJson
                    )
                } else {
                    ListDetailPaneScaffold(
                        directive = navigator.scaffoldDirective,
                        value = navigator.scaffoldValue,
                        listPane = {
                            AnimatedPane {
                                when (currentTab) {
                                    TopDestination.LIBRARY -> LibraryScreen(
                                        entries = library,
                                        onItemClick = openDetail,
                                        onOpenImport = { onTabSelected(TopDestination.SETTINGS) }
                                    )
                                    TopDestination.SEARCH -> SearchScreen(
                                        state = searchState,
                                        onQueryChange = onQueryChange,
                                        onSelectKind = onSelectBrowseKind,
                                        onSelectGenre = onSelectBrowseGenre,
                                        onItemClick = openDetail,
                                        sharedScope = sharedScope,
                                        animatedScope = animatedScope
                                    )
                                    else -> {
                                        val filter = when (currentTab) {
                                            TopDestination.ANIME -> MediaKind.ANIME
                                            TopDestination.MOVIES -> MediaKind.MOVIE
                                            TopDestination.SERIES -> MediaKind.SERIES
                                            else -> null
                                        }
                                        HomeScreen(
                                            state = homeState,
                                            filterKind = filter,
                                            continueWatching = continueWatching,
                                            onContinueClick = onContinueClick,
                                            onItemClick = openDetail,
                                            onRetry = onRetryHome,
                                            sharedScope = sharedScope,
                                            animatedScope = animatedScope
                                        )
                                    }
                                }
                            }
                        },
                        detailPane = {
                            AnimatedPane {
                                if (detailState.detail != null) {
                                    val curStatus = library.firstOrNull {
                                        it.card.id == detailState.detail.card.id && it.card.kind == detailState.detail.card.kind
                                    }?.status
                                    DetailScreen(
                                        state = detailState,
                                        libraryStatus = curStatus,
                                        onSetLibraryStatus = { st -> onSetLibraryStatus(detailState.detail.card, st) },
                                        onBack = if (!isTablet && navigator.canNavigateBack()) {
                                            { scope.launch { navigator.navigateBack() } }
                                        } else null,
                                        onSeasonSelect = onSeasonSelect,
                                        onPlay = onPlay,
                                        onRecommendationClick = openDetail
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
