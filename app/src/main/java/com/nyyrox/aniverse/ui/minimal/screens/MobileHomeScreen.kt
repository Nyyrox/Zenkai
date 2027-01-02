package com.nyyrox.aniverse.ui.minimal.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nyyrox.aniverse.ui.minimal.components.ChaiHeroBanner
import com.nyyrox.aniverse.ui.minimal.components.ChaiShelf
import com.nyyrox.aniverse.ui.minimal.components.ChaiTopBar
import com.nyyrox.aniverse.ui.minimal.data.MinimalHomeRepository
import com.nyyrox.aniverse.ui.minimal.model.HomeMediaItem
import com.nyyrox.aniverse.ui.minimal.model.HomeSection
import com.nyyrox.aniverse.ui.minimal.model.HomeScreenState
import com.nyyrox.aniverse.ui.minimal.navigation.MainTab
import com.nyyrox.aniverse.ui.minimal.navigation.MobileBottomBar
import com.nyyrox.aniverse.ui.minimal.theme.LocalChaiColors
import kotlinx.coroutines.launch

@Composable
fun MobileHomeScreen(
    onMediaClick: (HomeMediaItem) -> Unit,
    onPlayClick: (HomeMediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onTabSelected: (MainTab) -> Unit,
    currentTab: MainTab = MainTab.HOME,
    modifier: Modifier = Modifier
) {
    val colors = LocalChaiColors.current
    val coroutineScope = rememberCoroutineScope()
    var currentSection by remember { mutableStateOf(HomeSection.ANIME) }
    var state by remember { mutableStateOf(HomeScreenState(selectedSection = currentSection, isLoading = true)) }

    // Load home data when current section changes
    LaunchedEffect(currentSection) {
        state = state.copy(isLoading = true)
        val data = MinimalHomeRepository.getHomeData(currentSection)
        state = data
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChaiTopBar(
                currentSection = currentSection,
                onSectionSelected = { newSec -> currentSection = newSec },
                onSearchClick = onSearchClick
            )
        },
        bottomBar = {
            MobileBottomBar(
                currentTab = currentTab,
                onTabSelected = onTabSelected
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Hero Spotlight Banner
            item {
                ChaiHeroBanner(
                    item = state.featured,
                    onPlayClick = { state.featured?.let(onPlayClick) },
                    onDetailsClick = { state.featured?.let(onMediaClick) }
                )
            }

            // Continue Watching Shelf (if any)
            if (state.continueWatching.isNotEmpty()) {
                item {
                    val shelfTitle = if (currentSection == HomeSection.MANGA) "Continue Reading" else "Continue Watching"
                    ChaiShelf(
                        title = shelfTitle,
                        items = state.continueWatching,
                        onItemClick = onMediaClick
                    )
                }
            }

            // Category Shelves (Trending, Top Rated, Popular)
            state.shelves.forEach { shelf ->
                item(key = shelf.id) {
                    ChaiShelf(
                        title = shelf.title,
                        items = shelf.items,
                        onItemClick = onMediaClick
                    )
                }
            }
        }
    }
}
