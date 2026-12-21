package com.nyyrox.aniverse.ui2.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui2.components.BindTopScrollBlur
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.home.HomeConfig
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Immutable
data class ZenkaiUserProfile(
    val displayName: String = "Nyyrox",
    val username: String = "@nyyrox",
    val avatarUrl: String? = null,
    val joinedLabel: String = "12/20/26",
    val cardNumber: String = "USR #0000000001",
    val verified: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: ZenkaiUserProfile,
    homeConfig: HomeConfig,
    recentSearchCount: Int,
    enabledExtensionCount: Int,
    totalExtensionCount: Int,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenMedia: (Media) -> Unit = {},
    onOpenLiveTv: () -> Unit = {},
    onOpenSportsLive: () -> Unit = {},
    onOpenExtensions: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val listState = rememberLazyListState()
    BindTopScrollBlur(listState)
    var showUserSheet by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    val greeting = remember(user.displayName) {
        listOf(
            "Hello, ${user.displayName}",
            "Hey, ${user.displayName}",
            "Konnichiwa, ${user.displayName}",
            "Namaste, ${user.displayName}",
            "Hola, ${user.displayName}",
            "Bonjour, ${user.displayName}",
            "What's up, ${user.displayName}!",
        ).random()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 20.dp,
            ),
        ) {
            item(key = "profile_header") {
                ProfileIdHeader(
                    user = user,
                    onCardClick = {
                        haptics?.play(HapticCue.SHEET_OPEN)
                        showUserSheet = true
                    },
                )
            }

            item(key = "what_to_do") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = greeting,
                        color = ZenkaiTokens.TextSubtitle,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "What you want to do?",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.04).em,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProfileQuickCard(
                            title = "Open settings",
                            icon = Icons.Outlined.Settings,
                            onClick = {
                                haptics?.play(HapticCue.TAP)
                                onOpenSettings()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ProfileQuickCard(
                            title = "Local stats",
                            icon = Icons.Outlined.BarChart,
                            onClick = {
                                haptics?.play(HapticCue.SHEET_OPEN)
                                showStatsSheet = true
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "media_hub_combined") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "live",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = (-0.04).em,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProfileQuickCard(
                            title = "Live TV",
                            icon = Icons.Outlined.LiveTv,
                            onClick = { haptics?.play(HapticCue.TAP); onOpenLiveTv() },
                            modifier = Modifier.weight(1f),
                        )
                        ProfileQuickCard(
                            title = "Sports Live",
                            icon = Icons.Outlined.SportsSoccer,
                            onClick = { haptics?.play(HapticCue.TAP); onOpenSportsLive() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "zenkai_stuff") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "zenkai stuff",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = (-0.04).em,
                    )
                    Spacer(Modifier.height(12.dp))
                    VersionCard(onClick = onOpenAbout)
                }
            }
        }
    }

    if (showUserSheet) {
        ModalBottomSheet(
            onDismissRequest = { showUserSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZenkaiTokens.ChromeGlassColor,
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(ZenkaiTokens.SettingsIconBgColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!user.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = user.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = user.displayName,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                            )
                            if (user.verified) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = "Verified",
                                    tint = ZenkaiTokens.TextPrimaryCard,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = user.username,
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 13.sp,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                SettingsGroupLabel("Member Card")
                SettingsRow(
                    title = user.cardNumber,
                    subtitle = "Joined ${user.joinedLabel}",
                    showChevron = false,
                    onClick = {},
                )
                SettingsRow(
                    title = "Open all settings",
                    subtitle = "Home, Appearance, Playback, Extensions",
                    icon = Icons.Outlined.Settings,
                    onClick = {
                        showUserSheet = false
                        onOpenSettings()
                    },
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showStatsSheet) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val history by remember(ctx) { com.nyyrox.aniverse.ui2.player.WatchHistoryStore.observe(ctx) }.collectAsState(initial = emptyList())
        val watchlist by remember(ctx) { com.nyyrox.aniverse.ui2.library.WatchlistStore.observe(ctx) }.collectAsState(initial = emptyList())
        val totalMs = history.sumOf { it.positionMs.coerceAtLeast(0L) }
        val totalHours = totalMs / 3_600_000L
        val totalMins = (totalMs % 3_600_000L) / 60_000L
        val distinctShows = history.distinctBy { "${it.mediaName}_${it.id}" }

        ModalBottomSheet(
            onDismissRequest = { showStatsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZenkaiTokens.ChromeGlassColor,
            contentColor = Color.White,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
                contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            ) {
                item {
                    Text(
                        text = "Local stats",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    SettingsRow(
                        title = "Total watch time",
                        subtitle = if (totalHours > 0) "${totalHours}h ${totalMins}m watched" else "${totalMins}m watched",
                        showChevron = false,
                        onClick = {},
                    )
                    SettingsRow(
                        title = "Shows & movies watched",
                        subtitle = "${distinctShows.size} titles · ${history.size} entries",
                        showChevron = false,
                        onClick = {},
                    )
                    SettingsRow(
                        title = "Watchlist saved",
                        subtitle = "${watchlist.size} shows saved locally",
                        showChevron = false,
                        onClick = {},
                    )
                    SettingsRow(
                        title = "Saved recent searches",
                        subtitle = "$recentSearchCount queries stored locally",
                        showChevron = false,
                        onClick = {},
                    )
                }
                if (distinctShows.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        SettingsGroupLabel("Recently Watched Breakdown")
                    }
                    distinctShows.take(20).forEach { item ->
                        val mins = (item.positionMs / 60_000L).coerceAtLeast(0L)
                        val durMins = (item.durationMs / 60_000L).coerceAtLeast(0L)
                        val epLabel = if (item.media == Media.MOVIES) "Movie" else "S${item.season} · E${item.episode}"
                        item(key = "stat_${item.mediaName}_${item.id}") {
                            SettingsRow(
                                title = item.title,
                                subtitle = if (durMins > 0) "$epLabel · ${mins}m / ${durMins}m" else "$epLabel · ${mins}m watched",
                                showChevron = false,
                                onClick = {},
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileIdHeader(
    user: ZenkaiUserProfile,
    onCardClick: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val loopItemHeight = 72.dp
    val loopItemHeightPx = with(density) { loopItemHeight.toPx() }
    val slideOffset = if (reduceMotion) {
        0f
    } else {
        val inf = rememberInfiniteTransition(label = "zenkai_col")
        val y by inf.animateFloat(
            initialValue = 0f,
            targetValue = -loopItemHeightPx,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "col_y",
        )
        y
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(270.dp)
            .background(Color(0xFF0A0A0C)),
    ) {
        // Dot grid background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 18.dp.toPx()
            val radius = 1.dp.toPx()
            var x = step / 2f
            while (x < size.width) {
                var y = step / 2f
                while (y < size.height) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = radius,
                        center = Offset(x, y),
                    )
                    y += step
                }
                x += step
            }
        }

        // Seamless infinite-looping vertical ZENKAI background column
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 10.dp)
                .graphicsLayer { translationY = slideOffset },
        ) {
            repeat(8) {
                Box(modifier = Modifier.height(loopItemHeight), contentAlignment = Alignment.CenterEnd) {
                    Text(
                        text = "ZENKAI",
                        color = Color.White.copy(alpha = 0.05f),
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 54.sp,
                        letterSpacing = (-0.06).em,
                    )
                }
            }
        }

        // Profile ID Card
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .height(168.dp)
                .press3D(maxTilt = 7f, pressedScale = 0.97f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF151517))
                .clickable(onClick = onCardClick),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(16.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.zenkai_mark),
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.TopStart),
                )

                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD9D9DC)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!user.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = user.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = user.displayName,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                letterSpacing = (-0.04).em,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (user.verified) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = "Verified",
                                    tint = ZenkaiTokens.TextPrimaryCard,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = user.joinedLabel,
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                Text(
                    text = user.cardNumber,
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }

            // Right ticket stub strip
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF1E1E22)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "ZENKAI",
                    color = Color.White.copy(alpha = 0.78f),
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.14.em,
                    modifier = Modifier.graphicsLayer { rotationZ = -90f },
                )
            }
        }
    }
}

@Composable
private fun ProfileQuickCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(ZenkaiTokens.SettingsBubbleCornerRadius))
            .background(ZenkaiTokens.SettingsBubbleColor)
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            color = Color.White,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = (-0.03).em,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ProfileScreenPreview() {
    ZenkaiTheme {
        ProfileScreen(
            user = ZenkaiUserProfile(),
            homeConfig = HomeConfig.default(),
            recentSearchCount = 4,
            enabledExtensionCount = 11,
            totalExtensionCount = 11,
            onOpenSettings = {},
            onOpenAbout = {},
        )
    }
}
