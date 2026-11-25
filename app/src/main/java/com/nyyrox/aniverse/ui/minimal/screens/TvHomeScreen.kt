package com.nyyrox.aniverse.ui.minimal.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui.minimal.components.ChaiHeroBanner
import com.nyyrox.aniverse.ui.minimal.components.ChaiShelf
import com.nyyrox.aniverse.ui.minimal.data.MinimalHomeRepository
import com.nyyrox.aniverse.ui.minimal.model.HomeMediaItem
import com.nyyrox.aniverse.ui.minimal.model.HomeSection
import com.nyyrox.aniverse.ui.minimal.model.HomeScreenState
import com.nyyrox.aniverse.ui.minimal.navigation.MainTab
import com.nyyrox.aniverse.ui.minimal.navigation.TvTopBar
import com.nyyrox.aniverse.ui.minimal.theme.ChaiPillShape
import com.nyyrox.aniverse.ui.minimal.theme.LocalChaiColors

@Composable
fun TvHomeScreen(
    onMediaClick: (HomeMediaItem) -> Unit,
    onPlayClick: (HomeMediaItem) -> Unit,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // TV Top Bar
        TvTopBar(
            currentTab = currentTab,
            onTabSelected = onTabSelected
        )

        // TV Section Switcher Row (Anime, Movies, Series, Manga)
        Row(
            modifier = Modifier
                .padding(horizontal = 32.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HomeSection.values().forEach { sec ->
                val isSelected = sec == currentSection
                val interactionSource = remember { MutableInteractionSource() }
                val isFocused by interactionSource.collectIsFocusedAsState()

                Box(
                    modifier = Modifier
                        .clip(ChaiPillShape)
                        .border(
                            width = if (isFocused) 2.dp else 1.dp,
                            color = if (isFocused) colors.tvFocusBorder else if (isSelected) colors.textPrimary else colors.border,
                            shape = ChaiPillShape
                        )
                        .background(if (isSelected) colors.surfaceElevated else colors.surface)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            currentSection = sec
                        }
                        .focusable(interactionSource = interactionSource)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = sec.label,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected || isFocused) colors.textPrimary else colors.textMuted
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // 10-Foot Cinematic Spotlight Banner
            item {
                ChaiHeroBanner(
                    item = state.featured,
                    onPlayClick = { state.featured?.let(onPlayClick) },
                    onDetailsClick = { state.featured?.let(onMediaClick) },
                    modifier = Modifier.height(340.dp),
                    isTv = true
                )
            }

            // Continue Watching / Reading Row
            if (state.continueWatching.isNotEmpty()) {
                item {
                    val shelfTitle = if (currentSection == HomeSection.MANGA) "Continue Reading" else "Continue Watching"
                    ChaiShelf(
                        title = shelfTitle,
                        items = state.continueWatching,
                        onItemClick = onMediaClick,
                        cardWidth = 160.dp,
                        cardHeight = 230.dp,
                        isTv = true
                    )
                }
            }

            // TV Shelves with 1.08x Scale & White Focus Border
            state.shelves.forEach { shelf ->
                item(key = shelf.id) {
                    ChaiShelf(
                        title = shelf.title,
                        items = shelf.items,
                        onItemClick = onMediaClick,
                        cardWidth = 160.dp,
                        cardHeight = 230.dp,
                        isTv = true
                    )
                }
            }
        }
    }
}
