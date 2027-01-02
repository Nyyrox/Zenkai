package com.nyyrox.aniverse.ui.minimal.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.nyyrox.aniverse.ui.minimal.navigation.TabletSideNavRail
import com.nyyrox.aniverse.ui.minimal.theme.LocalChaiColors

@Composable
fun TabletHomeScreen(
    onMediaClick: (HomeMediaItem) -> Unit,
    onPlayClick: (HomeMediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onTabSelected: (MainTab) -> Unit,
    currentTab: MainTab = MainTab.HOME,
    modifier: Modifier = Modifier
) {
    val colors = LocalChaiColors.current
    var currentSection by remember { mutableStateOf(HomeSection.ANIME) }
    var state by remember { mutableStateOf(HomeScreenState(selectedSection = currentSection, isLoading = true)) }

    LaunchedEffect(currentSection) {
        state = state.copy(isLoading = true)
        val data = MinimalHomeRepository.getHomeData(currentSection)
        state = data
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Persistent Left Side Navigation Rail
        TabletSideNavRail(
            currentTab = currentTab,
            onTabSelected = onTabSelected
        )

        // Main Content View
        Column(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            ChaiTopBar(
                currentSection = currentSection,
                onSectionSelected = { newSec -> currentSection = newSec },
                onSearchClick = onSearchClick
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Wide Hero Banner
                item {
                    ChaiHeroBanner(
                        item = state.featured,
                        onPlayClick = { state.featured?.let(onPlayClick) },
                        onDetailsClick = { state.featured?.let(onMediaClick) },
                        modifier = Modifier.height(300.dp)
                    )
                }

                // Continue Watching Shelf (Wider Cards)
                if (state.continueWatching.isNotEmpty()) {
                    item {
                        val shelfTitle = if (currentSection == HomeSection.MANGA) "Continue Reading" else "Continue Watching"
                        ChaiShelf(
                            title = shelfTitle,
                            items = state.continueWatching,
                            onItemClick = onMediaClick,
                            cardWidth = 145.dp,
                            cardHeight = 210.dp
                        )
                    }
                }

                // Shelves with Tablet Proportions
                state.shelves.forEach { shelf ->
                    item(key = shelf.id) {
                        ChaiShelf(
                            title = shelf.title,
                            items = shelf.items,
                            onItemClick = onMediaClick,
                            cardWidth = 145.dp,
                            cardHeight = 210.dp
                        )
                    }
                }
            }
        }
    }
}
