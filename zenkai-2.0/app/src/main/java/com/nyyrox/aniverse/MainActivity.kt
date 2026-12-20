package com.nyyrox.aniverse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nyyrox.aniverse.ui2.components.FloatingNavBar
import com.nyyrox.aniverse.ui2.components.ZenkaiNavTab
import com.nyyrox.aniverse.ui2.home.HomeConfigViewModel
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.rememberZenkaiHaptics
import com.nyyrox.aniverse.ui2.search.HomeSearchPill
import com.nyyrox.aniverse.ui2.search.UnifiedSearchRoute
import com.nyyrox.aniverse.ui2.search.UnifiedSearchViewModel
import com.nyyrox.aniverse.ui2.settings.AppearanceViewModel
import com.nyyrox.aniverse.ui2.settings.MusicSettingsViewModel
import com.nyyrox.aniverse.ui2.settings.SettingsRoute
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            ZenkaiTheme {
                ZenkaiAppShell()
            }
        }
    }
}

@Composable
private fun ZenkaiAppShell(
    homeConfigViewModel: HomeConfigViewModel = viewModel(),
    searchViewModel: UnifiedSearchViewModel = viewModel(),
    appearanceViewModel: AppearanceViewModel = viewModel(),
    musicSettingsViewModel: MusicSettingsViewModel = viewModel(),
) {
    val appearance by appearanceViewModel.state.collectAsState()
    val homeConfig by homeConfigViewModel.config.collectAsState()
    val haptics = rememberZenkaiHaptics(appearance.hapticStrength)
    val hazeState = remember { HazeState() }

    var selectedTab by rememberSaveable { mutableStateOf(ZenkaiNavTab.Home) }
    var searchFocusToken by rememberSaveable { mutableIntStateOf(0) }

    CompositionLocalProvider(
        LocalZenkaiHaptics provides haptics,
        LocalReduceMotion provides appearance.reduceMotion,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZenkaiTokens.Background),
        ) {
            when (selectedTab) {
                ZenkaiNavTab.Home -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(hazeState)
                            .statusBarsPadding()
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 16.dp),
                    ) {
                        Text(
                            text = "Zenkai",
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            letterSpacing = (-0.05).em,
                        )
                        Spacer(Modifier.height(16.dp))
                        HomeSearchPill(
                            onClick = {
                                selectedTab = ZenkaiNavTab.Search
                                searchFocusToken++
                            },
                        )
                        Spacer(Modifier.height(24.dp))
                        Text(
                            text = "Active Home sections: ${homeConfig.activeSections().joinToString(" · ") { it.displayTitle() }}",
                            color = ZenkaiTokens.TextIconMuted,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                ZenkaiNavTab.Search -> {
                    UnifiedSearchRoute(
                        viewModel = searchViewModel,
                        homeConfig = homeConfig,
                        focusRequestToken = searchFocusToken,
                        hazeState = hazeState,
                    )
                }
                ZenkaiNavTab.Library -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(hazeState),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Library",
                            color = ZenkaiTokens.TextIconMuted,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                ZenkaiNavTab.Settings -> {
                    SettingsRoute(
                        homeConfigViewModel = homeConfigViewModel,
                        appearanceViewModel = appearanceViewModel,
                        musicSettingsViewModel = musicSettingsViewModel,
                        hazeState = hazeState,
                    )
                }
            }

            FloatingNavBar(
                selectedTab = selectedTab,
                onTabSelected = { tab, _ -> selectedTab = tab },
                onSearchDoubleTap = {
                    selectedTab = ZenkaiNavTab.Search
                    searchFocusToken++
                },
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
