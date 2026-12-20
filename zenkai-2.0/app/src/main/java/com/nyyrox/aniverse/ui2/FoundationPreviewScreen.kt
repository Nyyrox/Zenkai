package com.nyyrox.aniverse.ui2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.nyyrox.aniverse.ui2.components.FloatingNavBar
import com.nyyrox.aniverse.ui2.components.ZenkaiNavTab
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.rememberZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/**
 * PHASE 2 Foundation harness: pure black empty canvas + frosted glass FloatingNavBar.
 */
@Composable
fun FoundationShellScreen() {
    var selectedTab by remember { mutableStateOf(ZenkaiNavTab.Home) }
    val hazeState = remember { HazeState() }
    val haptics = rememberZenkaiHaptics()

    CompositionLocalProvider(LocalZenkaiHaptics provides haptics) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZenkaiTokens.Background),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
            )

            FloatingNavBar(
                selectedTab = selectedTab,
                onTabSelected = { tab, _ -> selectedTab = tab },
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun FoundationShellScreenPreview() {
    ZenkaiTheme {
        FoundationShellScreen()
    }
}
