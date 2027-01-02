package com.nyyrox.aniverse.ui.minimal.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui.minimal.theme.LocalChaiColors

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    SEARCH("Search", Icons.Outlined.Search),
    LIBRARY("Library", Icons.Outlined.VideoLibrary),
    PROFILE("Profile", Icons.Outlined.Person)
}

/**
 * Mobile Bottom Navigation Bar
 * 4 Tabs: Home, Search, Library, Profile
 * Active icon: textPrimary with small Sindoor Red dot directly below.
 * Inactive icon: textMuted.
 */
@Composable
fun MobileBottomBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalChaiColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(60.dp)
            .background(colors.surface)
            .border(width = 1.dp, color = colors.border, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MainTab.values().forEach { tab ->
            val isActive = tab == currentTab
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onTabSelected(tab) }
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (isActive) colors.textPrimary else colors.textMuted,
                    modifier = Modifier.size(22.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Active-tab Sindoor Red dot (#D62828)
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.brandRed)
                    )
                } else {
                    Spacer(modifier = Modifier.size(4.dp))
                }
            }
        }
    }
}

/**
 * Tablet Side Navigation Rail
 * Same 4 tabs, persistent on the left edge.
 */
@Composable
fun TabletSideNavRail(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalChaiColors.current

    Column(
        modifier = modifier
            .width(72.dp)
            .fillMaxHeight()
            .background(colors.surface)
            .border(width = 1.dp, color = colors.border, shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        // Logo Mark at top
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.border, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Z",
                fontSize = 18.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = colors.brandRed
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tabs
        MainTab.values().forEach { tab ->
            val isActive = tab == currentTab
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onTabSelected(tab) },
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (isActive) colors.textPrimary else colors.textMuted,
                    modifier = Modifier.size(24.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.brandRed)
                    )
                } else {
                    Spacer(modifier = Modifier.size(4.dp))
                }
            }
        }
    }
}

/**
 * TV Top Navigation Bar
 * Compact horizontal tab bar for 10-foot remote experience
 */
@Composable
fun TvTopBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalChaiColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Logo
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "ZENKAI",
                fontSize = 24.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = colors.textPrimary,
                letterSpacing = 2.sp
            )
            Box(
                modifier = Modifier
                    .padding(start = 6.dp, bottom = 4.dp)
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.brandRed)
            )
        }

        // Tabs
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            MainTab.values().forEach { tab ->
                val isActive = tab == currentTab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { onTabSelected(tab) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 15.sp,
                        fontWeight = if (isActive) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                        color = if (isActive) colors.textPrimary else colors.textMuted
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(colors.brandRed)
                        )
                    } else {
                        Spacer(modifier = Modifier.size(4.dp))
                    }
                }
            }
        }
    }
}
