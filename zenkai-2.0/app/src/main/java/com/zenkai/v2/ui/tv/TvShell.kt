package com.zenkai.v2.ui.tv

import androidx.activity.compose.BackHandler
import androidx.tv.material3.NavigationDrawerItemDefaults
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.tv.material3.MaterialTheme as TvTheme
import androidx.tv.material3.Text as TvText
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.NavigationDrawer
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.rememberDrawerState
import coil3.compose.AsyncImage
import com.zenkai.v2.R
import com.zenkai.v2.data.HomeUiState
import com.zenkai.v2.data.LibraryEntry
import com.zenkai.v2.data.MediaCardItem
import com.zenkai.v2.data.MediaKind
import com.zenkai.v2.data.SearchUiState
import com.zenkai.v2.data.ThemeMode
import com.zenkai.v2.data.TopDestination
import com.zenkai.v2.ui.screens.ErrorRetryState
import com.zenkai.v2.ui.screens.LibraryScreen
import com.zenkai.v2.ui.screens.LoadingState
import com.zenkai.v2.ui.screens.SearchScreen
import com.zenkai.v2.ui.screens.SettingsScreen
import com.zenkai.v2.ui.theme.ZenkaiIcons
import com.zenkai.v2.ui.theme.ZenkaiSpacing

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvShell(
    currentTab: TopDestination,
    homeState: HomeUiState,
    searchState: SearchUiState,
    library: List<LibraryEntry> = emptyList(),
    themeMode: ThemeMode,
    languageCode: String,
    onTabSelected: (TopDestination) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectBrowseKind: (MediaKind?) -> Unit,
    onSelectBrowseGenre: (Int?) -> Unit,
    onRetryHome: () -> Unit,
    onItemClick: (MediaCardItem) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (String) -> Unit,
    onImportAniList: suspend (String) -> Int = { 0 },
    onImportJson: (String) -> Int = { 0 },
    onExportJson: () -> String = { "[]" }
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val navItems = listOf(
        Triple(TopDestination.HOME, R.string.nav_home, ZenkaiIcons.Home),
        Triple(TopDestination.ANIME, R.string.nav_anime, ZenkaiIcons.Spark),
        Triple(TopDestination.MOVIES, R.string.nav_movies, ZenkaiIcons.Movie),
        Triple(TopDestination.SERIES, R.string.nav_series, ZenkaiIcons.Tv),
        Triple(TopDestination.SEARCH, R.string.nav_search, ZenkaiIcons.Search),
        Triple(TopDestination.LIBRARY, R.string.nav_library, ZenkaiIcons.Bookmark),
        Triple(TopDestination.SETTINGS, R.string.nav_settings, ZenkaiIcons.Settings)
    )

    var lastKey by rememberSaveable { mutableStateOf<String?>(null) }
    var backdrop by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = currentTab != TopDestination.HOME) {
        lastKey = ""
        backdrop = null
        onTabSelected(TopDestination.HOME)
    }
    val scheme = MaterialTheme.colorScheme
    val tvColors = if (scheme.background.luminance() > 0.5f) {
        lightColorScheme(primary = scheme.primary, onPrimary = scheme.onPrimary, surface = scheme.surface, onSurface = scheme.onSurface, inverseSurface = scheme.primary, inverseOnSurface = scheme.onPrimary, secondaryContainer = scheme.surfaceVariant, onSecondaryContainer = scheme.onSurface)
    } else {
        darkColorScheme(primary = scheme.primary, onPrimary = scheme.onPrimary, surface = scheme.surface, onSurface = scheme.onSurface, inverseSurface = scheme.primary, inverseOnSurface = scheme.onPrimary, secondaryContainer = scheme.surfaceVariant, onSecondaryContainer = scheme.onSurface)
    }

    TvTheme(colorScheme = tvColors) {
    NavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(scheme.background, scheme.surface)))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(painterResource(R.drawable.ic_zenkai_logo), contentDescription = null, Modifier.padding(8.dp).size(30.dp))
                Spacer(Modifier.height(4.dp))
                navItems.forEach { (dest, labelRes, icon) ->
                    NavigationDrawerItem(
                        selected = currentTab == dest,
                        colors = NavigationDrawerItemDefaults.colors(
                            inactiveContentColor = scheme.onSurfaceVariant,
                            selectedContainerColor = scheme.onSurface.copy(alpha = 0.14f),
                            selectedContentColor = scheme.onSurface,
                            focusedContainerColor = scheme.onSurface,
                            focusedContentColor = scheme.background
                        ),
                        onClick = { lastKey = ""; backdrop = null; onTabSelected(dest) },
                        leadingContent = {
                            Icon(icon, contentDescription = stringResource(labelRes))
                        }
                    ) {
                        TvText(
                            text = stringResource(labelRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Soft blurred artwork of the focused title (Android 12+)
            if (Build.VERSION.SDK_INT >= 31 && backdrop != null) {
                Crossfade(backdrop, animationSpec = tween(500), label = "backdrop") { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.18f,
                        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                        modifier = Modifier.fillMaxSize().blur(48.dp)
                    )
                }
            }
            when (currentTab) {
                TopDestination.SETTINGS -> SettingsScreen(
                    themeMode = themeMode,
                    languageCode = languageCode,
                    onThemeChange = onThemeChange,
                    onLanguageChange = onLanguageChange,
                    onImportAniList = onImportAniList,
                    onImportJson = onImportJson,
                    onExportJson = onExportJson
                )
                TopDestination.LIBRARY -> LibraryScreen(
                    entries = library,
                    onItemClick = onItemClick,
                    onOpenImport = { onTabSelected(TopDestination.SETTINGS) }
                )
                TopDestination.SEARCH -> SearchScreen(
                    state = searchState,
                    onQueryChange = onQueryChange,
                    onSelectKind = onSelectBrowseKind,
                    onSelectGenre = onSelectBrowseGenre,
                    onItemClick = onItemClick
                )
                else -> when {
                    homeState.isLoading -> LoadingState()
                    homeState.error -> ErrorRetryState(stringResource(R.string.error_network), onRetryHome)
                    else -> {
                        val rows = when (currentTab) {
                            TopDestination.ANIME -> listOf(
                                stringResource(R.string.section_trending_anime) to homeState.trendingAnime,
                                stringResource(R.string.section_popular_anime) to homeState.popularAnime
                            )
                            TopDestination.MOVIES -> listOf(
                                stringResource(R.string.section_trending_movies) to homeState.trendingMovies,
                                stringResource(R.string.section_top_movies) to homeState.topMovies
                            )
                            TopDestination.SERIES -> listOf(
                                stringResource(R.string.section_trending_series) to homeState.trendingSeries,
                                stringResource(R.string.section_top_series) to homeState.topSeries
                            )
                            else -> listOf(
                                stringResource(R.string.section_trending_anime) to homeState.trendingAnime,
                                stringResource(R.string.section_trending_movies) to homeState.trendingMovies,
                                stringResource(R.string.section_trending_series) to homeState.trendingSeries,
                                stringResource(R.string.section_popular_anime) to homeState.popularAnime
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = ZenkaiSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(ZenkaiSpacing.lg)
                        ) {
                            itemsIndexed(rows, key = { _, row -> row.first }) { index, (title, list) ->
                                TvMediaRow(
                                    title = title,
                                    items = list.distinctBy { "${it.kind}_${it.id}" },
                                    isFirst = index == 0,
                                    lastKey = lastKey,
                                    onFocused = { key, url -> lastKey = key; backdrop = url },
                                    onItemClick = onItemClick
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvMediaRow(
    title: String,
    items: List<MediaCardItem>,
    isFirst: Boolean,
    lastKey: String?,
    onFocused: (String, String?) -> Unit,
    onItemClick: (MediaCardItem) -> Unit
) {
    if (items.isEmpty()) return
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = ZenkaiSpacing.lg)
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = ZenkaiSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            itemsIndexed(items, key = { _, it -> "${it.kind}_${it.id}" }) { index, item ->
                val key = "${title}_${item.kind}_${item.id}"
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    if (key == lastKey || (lastKey == null && isFirst && index == 0)) {
                        runCatching { focus.requestFocus() }
                    }
                }
                Card(
                    onClick = { onItemClick(item) },
                    scale = CardDefaults.scale(focusedScale = 1.06f),
                    border = CardDefaults.border(
                        focusedBorder = Border(
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(16.dp)
                        )
                    ),
                    shape = CardDefaults.shape(RoundedCornerShape(16.dp)),
                    modifier = Modifier
                        .width(172.dp)
                        .focusRequester(focus)
                        .onFocusChanged { if (it.isFocused) onFocused(key, item.posterUrl) }
                ) {
                    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                        )
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.year.isNotBlank()) {
                                Text(
                                    text = item.year,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
