package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.nyyrox.aniverse.data.ascension.getHunterRank
import com.nyyrox.aniverse.data.ranking.RankedUser
import com.nyyrox.aniverse.data.ranking.RankingRepository
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import com.nyyrox.aniverse.ui.components.decorations.resolveAvatarOverlayUrl
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityLeaderboardSheet(
    onDismiss: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    myUserId: String?,
    myUsername: String,
    onOpenAscension: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDark.current
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var users by remember { mutableStateOf<List<RankedUser>?>(null) }
    var myRankPair by remember { mutableStateOf<Pair<RankedUser, Int>?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }

    fun load(force: Boolean = false) {
        scope.launch {
            isLoading = true
            loadFailed = false
            try {
                val list = RankingRepository.fetchLeaderboard(forceRefresh = force)
                users = list
                if (!myUserId.isNullOrBlank()) {
                    myRankPair = RankingRepository.fetchMyRank(myUserId, list)
                }
            } catch (_: Exception) {
                loadFailed = true
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        load()
    }

    val bgSheet = if (isDark) Color(0xFF0D0E12) else Color(0xFFF8FAFC)
    val cardBg = if (isDark) Color(0xFF141721) else Color(0xFFFFFFFF)
    val borderColor = if (isDark) Color(0x28FFFFFF) else Color(0x18000000)
    val textPrimary = colors.textPrimary
    val textMuted = colors.textMuted
    val accent = colors.accent

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = bgSheet,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0x40888888))
            )
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = Color(0xFFFFD700),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "RANKING",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFD700),
                            letterSpacing = 1.5.sp
                        )
                    }
                    Text(
                        text = "Hall of Hunters",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = textPrimary
                    )
                    Text(
                        text = "Top 50 by level · Earn XP by watching and reading",
                        fontSize = 11.5.sp,
                        color = textMuted
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { load(force = true) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            when {
                isLoading && users == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = Color(0xFFFFD700),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Loading ranking…",
                                fontSize = 13.sp,
                                color = textMuted
                            )
                        }
                    }
                }

                loadFailed && users.isNullOrEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Couldn't load the ranking right now.",
                                fontSize = 13.5.sp,
                                color = textMuted
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = { load(force = true) }) {
                                Text("Retry", color = textPrimary)
                            }
                        }
                    }
                }

                users.isNullOrEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No ranked hunters yet. Watch something to earn XP!",
                            fontSize = 13.5.sp,
                            color = textMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    val list = users!!
                    val top3 = list.take(3)
                    val rest = if (list.size > 3) list.drop(3) else emptyList()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        // Top 3 Podium
                        if (top3.isNotEmpty()) {
                            item(key = "podium") {
                                PodiumHighlightRow(
                                    topUsers = top3,
                                    onUserClick = onOpenUserProfile,
                                    myUserId = myUserId,
                                    myUsername = myUsername
                                )
                                Spacer(Modifier.height(14.dp))
                            }
                        }

                        // Ranks 4 to 50
                        if (rest.isNotEmpty()) {
                            item(key = "rank_header") {
                                Text(
                                    text = "HUNTERS (4–${list.size})",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                )
                            }

                            itemsIndexed(rest, key = { _, u -> u.id }) { index, u ->
                                val rankNum = index + 4
                                val isMe = (myUserId != null && u.id == myUserId) ||
                                        (myUsername.isNotBlank() && u.username.equals(myUsername, ignoreCase = true))

                                LeaderboardRow(
                                    user = u,
                                    rankNum = rankNum,
                                    isMe = isMe,
                                    onUserClick = onOpenUserProfile
                                )
                            }
                        }
                    }
                }
            }

            myRankPair?.let { (meUser, myRankNum) ->
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.08f))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "YOUR RANK",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        letterSpacing = 0.9.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
                    )
                    LeaderboardRow(
                        user = meUser,
                        rankNum = myRankNum,
                        isMe = true,
                        onUserClick = onOpenUserProfile
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumHighlightRow(
    topUsers: List<RankedUser>,
    onUserClick: (String) -> Unit,
    myUserId: String?,
    myUsername: String,
    modifier: Modifier = Modifier
) {
    val u1 = topUsers.getOrNull(0)
    val u2 = topUsers.getOrNull(1)
    val u3 = topUsers.getOrNull(2)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // #2 Silver (Left)
        if (u2 != null) {
            PodiumCard(
                user = u2,
                rankNumber = 2,
                medalColor = Color(0xFFC0C0C0),
                medalEmoji = "#2",
                badgeBorder = Color(0xFF94A3B8),
                cardHeight = 174.dp,
                avatarSize = 46.dp,
                modifier = Modifier.weight(1f),
                onUserClick = onUserClick,
                isMe = (myUserId != null && u2.id == myUserId) ||
                        (myUsername.isNotBlank() && u2.username.equals(myUsername, ignoreCase = true))
            )
        } else {
            Spacer(Modifier.weight(1f))
        }

        // #1 Gold (Center - Elevated & Taller)
        if (u1 != null) {
            PodiumCard(
                user = u1,
                rankNumber = 1,
                medalColor = Color(0xFFFFD700),
                medalEmoji = "#1",
                badgeBorder = Color(0xFFFFD700),
                cardHeight = 196.dp,
                avatarSize = 54.dp,
                modifier = Modifier.weight(1.15f),
                onUserClick = onUserClick,
                isMe = (myUserId != null && u1.id == myUserId) ||
                        (myUsername.isNotBlank() && u1.username.equals(myUsername, ignoreCase = true))
            )
        }

        // #3 Bronze (Right)
        if (u3 != null) {
            PodiumCard(
                user = u3,
                rankNumber = 3,
                medalColor = Color(0xFFCD7F32),
                medalEmoji = "#3",
                badgeBorder = Color(0xFFD97706),
                cardHeight = 168.dp,
                avatarSize = 44.dp,
                modifier = Modifier.weight(1f),
                onUserClick = onUserClick,
                isMe = (myUserId != null && u3.id == myUserId) ||
                        (myUsername.isNotBlank() && u3.username.equals(myUsername, ignoreCase = true))
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun PodiumCard(
    user: RankedUser,
    rankNumber: Int,
    medalColor: Color,
    medalEmoji: String,
    badgeBorder: Color,
    cardHeight: androidx.compose.ui.unit.Dp,
    avatarSize: androidx.compose.ui.unit.Dp,
    isMe: Boolean,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDark.current
    val hunterRank = remember(user.level) { getHunterRank(user.level) }
    val frameOverlayUrl = remember(user.frame) { resolveAvatarOverlayUrl(user.frame) }

    Box(
        modifier = modifier
            .height(cardHeight)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (rankNumber == 1) {
                        listOf(Color(0xFF231C08), Color(0xFF14120B))
                    } else {
                        listOf(Color(0xFF171A24), Color(0xFF0F1118))
                    }
                )
            )
            .border(
                width = if (rankNumber == 1) 1.5.dp else 1.dp,
                brush = if (rankNumber == 1) {
                    Brush.verticalGradient(listOf(Color(0xFFFFD700), Color(0x33FFD700)))
                } else {
                    Brush.verticalGradient(listOf(badgeBorder.copy(alpha = 0.6f), Color(0x18FFFFFF)))
                },
                shape = RoundedCornerShape(20.dp)
            )
            .clickable { onUserClick(user.username) }
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!user.profileEffect.isNullOrBlank()) {
            com.nyyrox.aniverse.ui.components.decorations.BannerOverlayRenderer(
                effectId = user.profileEffect,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize()
        ) {
            // Rank badge tag
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(medalColor.copy(alpha = 0.18f))
                    .border(1.dp, medalColor.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "#$rankNumber",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = medalColor,
                    letterSpacing = 0.5.sp
                )
            }

            // Avatar with frame
            Box(
                modifier = Modifier.size(avatarSize + 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val safeAvatar = user.avatarUrl?.takeIf { it.isNotBlank() && it != "null" }
                    ?: "https://s4.anilist.co/file/anilistcdn/character/large/b40-8D6V25dI379y.png"
                SubcomposeAsyncImage(
                    model = safeAvatar,
                    contentDescription = user.name,
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(medalColor.copy(alpha = 0.14f), CircleShape)
                        .border(1.5.dp, medalColor.copy(alpha = 0.6f), CircleShape),
                    contentScale = ContentScale.Crop,
                    error = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = user.name.trim().firstOrNull()?.uppercase() ?: "?",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = medalColor
                            )
                        }
                    }
                )
                if (frameOverlayUrl != null) {
                    ApngDecorationImage(
                        url = frameOverlayUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .wrapContentSize(align = Alignment.Center, unbounded = true)
                            .requiredSize(avatarSize + 22.dp)
                    )
                }
            }

            // Name + Rank title
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TextEffectRenderer(
                    effectId = user.equippedTextEffect,
                    text = user.name,
                    fontId = user.equippedFontStyle,
                    colorId = user.nameColor,
                    fontSize = if (rankNumber == 1) 13.5.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = hunterRank.title,
                    fontSize = 10.sp,
                    color = hunterRank.color,
                    maxLines = 1,
                    fontWeight = FontWeight.Medium
                )
            }

            // Level & XP pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x22FFFFFF))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Lv ${user.level}",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "•",
                    fontSize = 8.sp,
                    color = Color(0x66FFFFFF)
                )
                Text(
                    text = "${user.totalXp} XP",
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xCCFFFFFF),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun LeaderboardRow(
    user: RankedUser,
    rankNum: Int,
    isMe: Boolean,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDark.current
    val hunterRank = remember(user.level) { getHunterRank(user.level) }
    val frameOverlayUrl = remember(user.frame) { resolveAvatarOverlayUrl(user.frame) }

    val rowBg = if (isMe) {
        if (isDark) Color(0x2038BDF8) else Color(0x180284C7)
    } else {
        if (isDark) Color(0xFF12141C) else Color(0xFFFFFFFF)
    }

    val rowBorder = if (isMe) {
        Color(0xFF38BDF8).copy(alpha = 0.6f)
    } else {
        if (isDark) Color(0x1FFFFFFF) else Color(0x14000000)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.5.dp)
            .mochyPress { onUserClick(user.username) }
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rank Number
        Text(
            text = "$rankNum",
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            color = if (isMe) Color(0xFF38BDF8) else Color(0xFF888899),
            modifier = Modifier.width(26.dp)
        )

        // Avatar with frame
        Box(
            modifier = Modifier.size(46.dp),
            contentAlignment = Alignment.Center
        ) {
            SubcomposeAsyncImage(
                model = user.avatarUrl ?: "https://s4.anilist.co/file/anilistcdn/character/large/b40-8D6V25dI379y.png",
                contentDescription = user.name,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            if (frameOverlayUrl != null) {
                ApngDecorationImage(
                    url = frameOverlayUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .wrapContentSize(align = Alignment.Center, unbounded = true)
                        .requiredSize(50.dp)
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        // Name & Subtitle
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextEffectRenderer(
                    effectId = user.equippedTextEffect,
                    text = user.name,
                    fontId = user.equippedFontStyle,
                    colorId = user.nameColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isMe) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF38BDF8).copy(alpha = 0.25f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "YOU",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF38BDF8)
                        )
                    }
                }
            }

            Text(
                text = "${hunterRank.name} · ${hunterRank.title}",
                fontSize = 11.sp,
                color = hunterRank.color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        // Level & XP
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "Lv ${user.level}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                text = "${user.totalXp} XP",
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF94A3B8)
            )
        }
    }
}
