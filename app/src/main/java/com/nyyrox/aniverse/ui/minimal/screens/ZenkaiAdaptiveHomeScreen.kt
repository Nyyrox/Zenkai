package com.nyyrox.aniverse.ui.minimal.screens

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.nyyrox.aniverse.ui.minimal.model.HomeMediaItem
import com.nyyrox.aniverse.ui.minimal.navigation.MainTab

@Composable
fun ZenkaiAdaptiveHomeScreen(
    onMediaClick: (HomeMediaItem) -> Unit,
    onPlayClick: (HomeMediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onTabSelected: (MainTab) -> Unit,
    currentTab: MainTab = MainTab.HOME,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current

    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val isTablet = config.screenWidthDp >= 600

    when {
        isTv -> {
            TvHomeScreen(
                onMediaClick = onMediaClick,
                onPlayClick = onPlayClick,
                onTabSelected = onTabSelected,
                currentTab = currentTab,
                modifier = modifier
            )
        }
        isTablet -> {
            TabletHomeScreen(
                onMediaClick = onMediaClick,
                onPlayClick = onPlayClick,
                onSearchClick = onSearchClick,
                onTabSelected = onTabSelected,
                currentTab = currentTab,
                modifier = modifier
            )
        }
        else -> {
            MobileHomeScreen(
                onMediaClick = onMediaClick,
                onPlayClick = onPlayClick,
                onSearchClick = onSearchClick,
                onTabSelected = onTabSelected,
                currentTab = currentTab,
                modifier = modifier
            )
        }
    }
}
