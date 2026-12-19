package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R
import kotlinx.coroutines.delay

private object MoreTokens {
    val Bg = Color(0xFF0A0A0A)
    val Press = Color(0x12FFFFFF)
    val Line = Color(0x14FFFFFF)
    val Text = Color(0xFFF5F5F5)
    val Muted = Color(0x88FFFFFF)
    val Dim = Color(0x55FFFFFF)
    val Accent = Color(0xFFFFFFFF)
    val Font = FontFamily.SansSerif
}

private data class MoreFeatureItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector? = null,
    val iconRes: Int? = null,
    val accentDot: Boolean = false,
)

/** Slide-up + fade-in with a spring, staggered by [order]. Re-plays whenever the row scrolls into view. */
@Composable
private fun rememberEntrance(order: Int): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(order.coerceAtMost(10) * 45L)
        progress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow))
    }
    return progress
}

@Composable
fun MoreScreen(
    onNavigate: (String) -> Unit,
    bottomPadding: Dp = 100.dp,
) {
    val essentials = listOf(
        MoreFeatureItem("music", "Musics", "Songs, anime OSTs & albums", icon = Icons.Default.MusicNote, accentDot = true),
        MoreFeatureItem("wrapped", "Zenkai Wrapped", "Your year in anime, music & stats", icon = Icons.Default.AutoAwesome),
        MoreFeatureItem("live_tv", "Live TV & Sports", "Live matches, scorecards & highlights", icon = Icons.Default.LiveTv),
        MoreFeatureItem("shorts_tv", "Shorts TV", "Mini dramas, vertical player & filters", icon = Icons.Default.Slideshow),
        MoreFeatureItem("moviebox_hub", "MovieBox Catalog", "Sorts, language dubs & posters", icon = Icons.Default.MovieFilter),
        MoreFeatureItem("airing", "Schedule", "Weekly airing calendar", icon = Icons.Default.Schedule),
        MoreFeatureItem("party", "WatchTogether", "Sync rooms with friends", icon = Icons.Default.Groups),
        MoreFeatureItem("wallet", "Zenkai Wallet", "Coins, rewards & passes", icon = Icons.Default.AccountBalanceWallet),
    )

    val navigation = listOf(
        MoreFeatureItem("browse", "Explore & Browse", "Genres, top charts & seasonal", icon = Icons.Default.Explore),
        MoreFeatureItem("zenka_ai", "Zenkai Chatbot", "Anime & episode AI companion", iconRes = R.drawable.ic_robot_chatbot),
        MoreFeatureItem("community", "Zenkai Hub", "Community threads & discussions", icon = Icons.Default.Forum),
        MoreFeatureItem("downloads", "Downloads", "Offline episodes & queue", icon = Icons.Default.Download),
        MoreFeatureItem("profile", "Profile", "Stats, badges & closet", icon = Icons.Default.Person),
        MoreFeatureItem("settings", "Settings", "Player, extensions & theme", icon = Icons.Default.Settings),
    )

    // 12 static rows: a plain scrolling Column is cheaper than LazyColumn here, and each row's
    // entrance plays exactly once (lazy items would replay it and flash invisible while scrolling).
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MoreTokens.Bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 24.dp, bottom = bottomPadding),
    ) {
        MoreHeader()

        SectionLabel("ESSENTIALS", order = 1)
        essentials.forEachIndexed { i, item ->
            MoreRow(
                item = item,
                order = i + 2,
                large = true,
                showDivider = i < essentials.lastIndex,
                onClick = { onNavigate(item.route) },
            )
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("NAVIGATION", order = essentials.size + 2)
        navigation.forEachIndexed { i, item ->
            MoreRow(
                item = item,
                order = essentials.size + 3 + i,
                large = false,
                showDivider = i < navigation.lastIndex,
                onClick = { onNavigate(item.route) },
            )
        }
    }
}

@Composable
private fun MoreHeader() {
    val enter = rememberEntrance(0)
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp)
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 20.dp.toPx()
            },
    ) {
        Text(
            text = "More",
            color = MoreTokens.Text,
            fontFamily = MoreTokens.Font,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.9).sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Music, schedule, rooms, wallet & shortcuts",
            color = MoreTokens.Muted,
            fontFamily = MoreTokens.Font,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
        )
    }
}

@Composable
private fun SectionLabel(title: String, order: Int) {
    val enter = rememberEntrance(order)
    Text(
        text = title,
        color = MoreTokens.Dim,
        fontFamily = MoreTokens.Font,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.8.sp,
        modifier = Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 6.dp)
            .graphicsLayer {
                alpha = enter.value
                translationX = (1f - enter.value) * -16.dp.toPx()
            },
    )
}

@Composable
private fun MoreRow(
    item: MoreFeatureItem,
    order: Int,
    large: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val enter = rememberEntrance(order)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // press feedback: soft highlight sweeps in, icon pops + tilts, chevron nudges right
    val highlight by animateColorAsState(if (pressed) MoreTokens.Press else Color.Transparent, tween(140), label = "rowHighlight")
    val iconPop by animateFloatAsState(
        targetValue = if (pressed) 1.18f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "iconPop",
    )
    val iconTilt by animateFloatAsState(
        targetValue = if (pressed) -8f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "iconTilt",
    )
    val chevronShift by animateFloatAsState(
        targetValue = if (pressed) 6f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "chevronShift",
    )

    Column(
        modifier = Modifier.graphicsLayer {
            alpha = enter.value
            translationY = (1f - enter.value) * 28.dp.toPx()
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(highlight)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = if (large) 16.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // no container, no border: just the icon
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center,
            ) {
                val iconMod = Modifier
                    .size(if (large) 26.dp else 23.dp)
                    .graphicsLayer {
                        scaleX = iconPop
                        scaleY = iconPop
                        rotationZ = iconTilt
                    }
                when {
                    item.iconRes != null -> Icon(
                        painter = painterResource(id = item.iconRes),
                        contentDescription = item.title,
                        tint = MoreTokens.Text,
                        modifier = iconMod,
                    )
                    item.icon != null -> Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = MoreTokens.Text,
                        modifier = iconMod,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp, end = 8.dp),
            ) {
                Text(
                    text = item.title,
                    color = MoreTokens.Text,
                    fontFamily = MoreTokens.Font,
                    fontSize = if (large) 17.sp else 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.subtitle,
                    color = MoreTokens.Muted,
                    fontFamily = MoreTokens.Font,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.accentDot) LivePulseDot()

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MoreTokens.Dim,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { translationX = chevronShift.dp.toPx() },
            )
        }

        if (showDivider) {
            Box(
                modifier = Modifier
                    .padding(start = 80.dp, end = 20.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(MoreTokens.Line),
            )
        }
    }
}

/** Small breathing dot used to flag the music row. */
@Composable
private fun LivePulseDot() {
    val t = rememberInfiniteTransition(label = "pulseDot")
    val pulse by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Box(
        modifier = Modifier.padding(end = 6.dp).size(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(14.dp)
                .graphicsLayer {
                    scaleX = 0.6f + pulse * 0.6f
                    scaleY = 0.6f + pulse * 0.6f
                    alpha = 0.35f * (1f - pulse)
                }
                .clip(CircleShape)
                .background(MoreTokens.Accent),
        )
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MoreTokens.Accent),
        )
    }
}
