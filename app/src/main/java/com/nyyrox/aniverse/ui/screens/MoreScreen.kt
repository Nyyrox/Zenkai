package com.nyyrox.aniverse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R

private object MoreTokens {
    val Bg = Color(0xFF0A0A0A)
    val GlassCard = Color(0x0AFFFFFF)
    val GlassIconBg = Color(0x12FFFFFF)
    val Line = Color(0x18FFFFFF)
    val Text = Color(0xFFF5F5F5)
    val Muted = Color(0x88FFFFFF)
    val Crimson = Color(0x66FFFFFF)
}

private data class MoreFeatureItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector? = null,
    val iconRes: Int? = null,
    val accentDot: Boolean = false,
)

@Composable
fun MoreScreen(
    onNavigate: (String) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp = 100.dp,
) {
    val primaryFeatures = listOf(
        MoreFeatureItem(
            route = "music",
            title = "Musics",
            subtitle = "Songs, anime OSTs & albums",
            icon = Icons.Default.MusicNote,
            accentDot = true,
        ),
        MoreFeatureItem(
            route = "airing",
            title = "Schedule",
            subtitle = "Weekly airing calendar",
            icon = Icons.Default.Schedule,
        ),
        MoreFeatureItem(
            route = "party",
            title = "WatchTogether",
            subtitle = "Sync rooms with friends",
            icon = Icons.Default.Groups,
        ),
        MoreFeatureItem(
            route = "wallet",
            title = "Zenkai Wallet",
            subtitle = "Coins, rewards & passes",
            icon = Icons.Default.AccountBalanceWallet,
        ),
    )

    val quickNavigation = listOf(
        MoreFeatureItem(
            route = "browse",
            title = "Explore & Browse",
            subtitle = "Genres, top charts & seasonal",
            icon = Icons.Default.Explore,
        ),
        MoreFeatureItem(
            route = "zenka_ai",
            title = "Zenkai Chatbot",
            subtitle = "Anime & episode AI companion",
            iconRes = R.drawable.ic_robot_chatbot,
        ),
        MoreFeatureItem(
            route = "community",
            title = "Zenkai Hub",
            subtitle = "Community threads & discussions",
            icon = Icons.Default.Forum,
        ),
        MoreFeatureItem(
            route = "downloads",
            title = "Downloads",
            subtitle = "Offline episodes & queue",
            icon = Icons.Default.Download,
        ),
        MoreFeatureItem(
            route = "profile",
            title = "Profile",
            subtitle = "Stats, badges & closet",
            icon = Icons.Default.Person,
        ),
        MoreFeatureItem(
            route = "settings",
            title = "Settings",
            subtitle = "Player, extensions & theme",
            icon = Icons.Default.Settings,
        ),
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .background(MoreTokens.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "MORE",
                        color = MoreTokens.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(Modifier.width(7.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MoreTokens.Crimson)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Music, Schedule, WatchTogether, Wallet & shortcuts",
                    color = MoreTokens.Muted,
                    fontSize = 12.5.sp,
                )
            }
        }

        item(span = { GridItemSpan(2) }) {
            SectionTitleLabel("ESSENTIALS")
        }

        items(primaryFeatures) { item ->
            MoreMonochromeCard(item = item, onClick = { onNavigate(item.route) })
        }

        item(span = { GridItemSpan(2) }) {
            Spacer(Modifier.height(4.dp))
            SectionTitleLabel("NAVIGATION")
        }

        items(quickNavigation) { item ->
            MoreMonochromeCard(item = item, onClick = { onNavigate(item.route) })
        }
    }
}

@Composable
private fun SectionTitleLabel(title: String) {
    Text(
        text = title,
        color = MoreTokens.Muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun MoreMonochromeCard(
    item: MoreFeatureItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MoreTokens.GlassCard)
            .border(1.dp, MoreTokens.Line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Monochrome transparent icon container
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MoreTokens.GlassIconBg)
                    .border(1.dp, MoreTokens.Line, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    item.iconRes != null -> Icon(
                        painter = painterResource(id = item.iconRes),
                        contentDescription = item.title,
                        tint = MoreTokens.Text.copy(alpha = 0.88f),
                        modifier = Modifier.size(20.dp),
                    )
                    item.icon != null -> Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = MoreTokens.Text.copy(alpha = 0.88f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (item.accentDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MoreTokens.Crimson)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = item.title,
            color = MoreTokens.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.subtitle,
            color = MoreTokens.Muted,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
