package com.nyyrox.aniverse.ui.components

import android.widget.Toast
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nyyrox.aniverse.data.community.BadgeAndAchievementRepository
import com.nyyrox.aniverse.data.community.PublicProfileBadges
import com.nyyrox.aniverse.data.community.ZenkaiAchievement
import com.nyyrox.aniverse.data.community.ZenkaiBadge
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private val CrimsonAccent = Color(0xFFF43F5E)
private val SheetBg = Color(0xFF0B0B0E)
private val CardBg = Color(0xFF141418)
private val SubtleBorder = Color(0xFF23232A)

fun parseBadgeColor(hex: String, fallback: Color = Color.White): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

fun badgeIconForKey(key: String): ImageVector = when (key.lowercase()) {
    "architect" -> Icons.Default.WorkspacePremium
    "shield" -> Icons.Default.Shield
    "crown" -> Icons.Default.WorkspacePremium
    "clock" -> Icons.Default.Schedule
    "flame" -> Icons.Default.LocalFireDepartment
    "clapperboard" -> Icons.Default.MovieCreation
    "book" -> Icons.Default.MenuBook
    "heart" -> Icons.Default.Favorite
    "gem" -> Icons.Default.Diamond
    "sparkles" -> Icons.Default.AutoAwesome
    "swords" -> Icons.Default.Bolt
    "brain" -> Icons.Default.Psychology
    "ghost" -> Icons.Default.Explore
    "eye" -> Icons.Default.Visibility
    "chat" -> Icons.Default.ChatBubbleOutline
    "smile" -> Icons.Default.SentimentVerySatisfied
    "forum" -> Icons.Default.Forum
    "hand_heart" -> Icons.Default.Favorite
    "bolt" -> Icons.Default.Bolt
    "calendar" -> Icons.Default.CalendarMonth
    "star" -> Icons.Default.Star
    "calendar_heart" -> Icons.Default.CalendarMonth
    "medal" -> Icons.Default.MilitaryTech
    "trophy" -> Icons.Default.EmojiEvents
    else -> Icons.Default.AutoAwesome
}

@Composable
fun AnimatedBadgeIcon(
    iconKey: String,
    colorHex: String,
    rarity: String,
    size: Dp = 18.dp,
    showContainer: Boolean = false,
    containerSize: Dp = 32.dp
) {
    val tint = parseBadgeColor(colorHex, Color.White)
    val inf = rememberInfiniteTransition(label = "badge_anim_$iconKey")
    val isMax = rarity.equals("Max", ignoreCase = true)
    val isOfficial = rarity.equals("Official", ignoreCase = true)
    val isHighTier = isMax || isOfficial || rarity.equals("Epic", ignoreCase = true) || rarity.equals("Rare", ignoreCase = true)

    val pulse by inf.animateFloat(
        initialValue = if (isMax) 0.94f else 0.96f,
        targetValue = if (isMax) 1.09f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isMax) 1600 else 2400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val glowAlpha by inf.animateFloat(
        initialValue = if (isMax) 0.25f else 0.12f,
        targetValue = if (isMax) 0.55f else 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    val iconMod = Modifier
        .size(size)
        .graphicsLayer {
            if (isHighTier) {
                scaleX = pulse
                scaleY = pulse
            }
        }

    if (showContainer) {
        Box(
            modifier = Modifier
                .size(containerSize)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = if (isMax) 0.20f else 0.14f))
                .border(
                    width = if (isMax) 1.dp else 0.6.dp,
                    brush = Brush.linearGradient(
                        listOf(tint.copy(alpha = glowAlpha), Color.White.copy(alpha = 0.15f))
                    ),
                    shape = RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = badgeIconForKey(iconKey),
                contentDescription = null,
                tint = tint,
                modifier = iconMod
            )
        }
    } else {
        Icon(
            imageVector = badgeIconForKey(iconKey),
            contentDescription = null,
            tint = tint,
            modifier = iconMod
        )
    }
}

/**
 * Compact official Owner / Staff pill rendered independently when assigned.
 */
@Composable
fun OfficialBadgePill(
    badge: ZenkaiBadge,
    onClick: () -> Unit
) {
    val isOwner = badge.id == "owner" || badge.rarity.equals("Max", ignoreCase = true)
    val accent = parseBadgeColor(badge.colorHex, CrimsonAccent)
    val inf = rememberInfiniteTransition(label = "official_pill_${badge.id}")
    val borderPhase by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Reverse),
        label = "borderPhase"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (isOwner) Brush.horizontalGradient(listOf(Color(0xFF1F0A10), Color(0xFF141418)))
                else Brush.horizontalGradient(listOf(Color(0xFF0C1824), Color(0xFF141418)))
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(accent.copy(alpha = borderPhase), Color.White.copy(alpha = 0.22f))
                ),
                shape = RoundedCornerShape(999.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        AnimatedBadgeIcon(
            iconKey = badge.iconKey,
            colorHex = badge.colorHex,
            rarity = badge.rarity,
            size = 12.dp
        )
        Text(
            text = badge.name.uppercase(),
            color = Color.White,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp
        )
    }
}

/**
 * Renders only official badges (Owner/Staff) + up to 5 compact tappable equipped badge icons beside username.
 * Never renders badge names below username or locked achievements.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileBadgesInlineRow(
    publicBadges: PublicProfileBadges,
    onBadgeClick: (ZenkaiBadge) -> Unit,
    modifier: Modifier = Modifier
) {
    if (publicBadges.officialBadges.isEmpty() && publicBadges.equippedBadges.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        publicBadges.officialBadges.forEach { official ->
            OfficialBadgePill(badge = official, onClick = { onBadgeClick(official) })
        }
        publicBadges.equippedBadges
            .take(BadgeAndAchievementRepository.MAX_EQUIPPED_BADGES)
            .forEach { badge ->
                val tint = parseBadgeColor(badge.colorHex, Color.White)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.14f))
                        .border(0.75.dp, tint.copy(alpha = 0.35f), CircleShape)
                        .clickable { onBadgeClick(badge) },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedBadgeIcon(
                        iconKey = badge.iconKey,
                        colorHex = badge.colorHex,
                        rarity = badge.rarity,
                        size = 14.dp
                    )
                }
            }
    }
}

@Composable
fun BadgeInfoDialog(
    badge: ZenkaiBadge,
    onDismiss: () -> Unit
) {
    val tint = parseBadgeColor(badge.colorHex, CrimsonAccent)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(SheetBg)
                .border(1.dp, SubtleBorder, RoundedCornerShape(22.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Badge Info", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(tint.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badge.rarity,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            AnimatedBadgeIcon(
                iconKey = badge.iconKey,
                colorHex = badge.colorHex,
                rarity = badge.rarity,
                size = 28.dp,
                showContainer = true,
                containerSize = 58.dp
            )
            Spacer(Modifier.height(12.dp))
            Text(badge.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = badge.category.replace('_', ' ').replaceFirstChar { it.uppercase() },
                color = Color(0xFF9CA3AF),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = badge.description,
                color = Color(0xFFE4E4E7),
                fontSize = 13.5.sp
            )
            if (!badge.unlockedAt.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Unlocked: ${badge.unlockedAt.take(10)}",
                    color = Color(0xFF71717A),
                    fontSize = 11.5.sp
                )
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AchievementDetailsDialog(
    achievement: ZenkaiAchievement,
    isClaiming: Boolean,
    onClaim: () -> Unit,
    onEquipReward: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = parseBadgeColor(achievement.colorHex, CrimsonAccent)
    val state = achievement.status // "locked" | "claimable" | "claimed"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(SheetBg)
                .border(1.dp, SubtleBorder, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Achievement Details", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                val (pillText, pillBg, pillFg) = when (state) {
                    "claimable" -> Triple("Completed", Color(0xFF064E3B), Color(0xFF34D399))
                    "claimed" -> Triple("Claimed", Color(0xFF064E3B), Color(0xFF34D399))
                    else -> Triple("Locked", Color(0xFF1E1E24), Color(0xFFA1A1AA))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(pillText, color = pillFg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedBadgeIcon(
                    iconKey = achievement.iconKey,
                    colorHex = achievement.colorHex,
                    rarity = achievement.rarity,
                    size = 28.dp,
                    showContainer = true,
                    containerSize = 56.dp
                )
                Spacer(Modifier.height(10.dp))
                Text(achievement.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${achievement.category} · ${achievement.rarity}",
                    color = Color(0xFF9CA3AF),
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            when (state) {
                "locked" -> {
                    Text("How to unlock", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(achievement.howToUnlock, color = Color(0xFFD4D4D8), fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SubtleBorder))
                    Spacer(Modifier.height(14.dp))
                    Text("Your progress", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${achievement.progressValue} / ${achievement.targetValue} ${achievement.unitLabel}",
                            color = Color(0xFFA1A1AA),
                            fontSize = 12.sp
                        )
                        Text(
                            "${achievement.progressPercent}%",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF23232A))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(achievement.progressFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val remaining = (achievement.targetValue - achievement.progressValue).coerceAtLeast(1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF9CA3AF), modifier = Modifier.size(14.dp))
                        Text(
                            "Complete $remaining more ${achievement.unitLabel} to unlock this achievement.",
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1A1A20))
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Not yet unlocked", color = Color(0xFF71717A), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                "claimable" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF052E24))
                            .border(1.dp, Color(0xFF10B981).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                        Column {
                            Text("Requirement completed", color = Color(0xFF34D399), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(achievement.howToUnlock, color = Color(0xFFD1FAE5), fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Reward", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBg)
                            .border(1.dp, SubtleBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedBadgeIcon(iconKey = achievement.iconKey, colorHex = achievement.colorHex, rarity = achievement.rarity, size = 20.dp)
                        Column {
                            Text("${achievement.title} badge", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Text("Permanent collectible profile badge", color = Color(0xFF9CA3AF), fontSize = 11.5.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onClaim,
                        enabled = !isClaiming,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        if (isClaiming) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text("Claim Achievement", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBg)
                            .border(1.dp, SubtleBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                        Column {
                            Text("Achievement completed", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Claimed: ${achievement.claimedAt?.take(10) ?: "Collected"}",
                                color = Color(0xFF9CA3AF),
                                fontSize = 11.5.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onEquipReward,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("Manage in Badges", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MyCollectionDialog(
    vm: MainViewModel,
    userId: String,
    onDismiss: () -> Unit,
    onPublicBadgesChanged: (PublicProfileBadges) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Badges, 1 = Achievements
    var isLoading by remember { mutableStateOf(true) }
    var badges by remember { mutableStateOf<List<ZenkaiBadge>>(emptyList()) }
    var achievements by remember { mutableStateOf<List<ZenkaiAchievement>>(emptyList()) }
    var selectedBadgeInfo by remember { mutableStateOf<ZenkaiBadge?>(null) }
    var selectedAchievement by remember { mutableStateOf<ZenkaiAchievement?>(null) }
    var isClaiming by remember { mutableStateOf(false) }
    var busyBadgeId by remember { mutableStateOf<String?>(null) }

    suspend fun reloadCollection() {
        isLoading = true
        val tok = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken() ?: ""
        val res = BadgeAndAchievementRepository.fetchCollectionAndAchievements(context, tok, userId)
        if (res != null) {
            badges = res.badges
            achievements = res.achievements
            onPublicBadgesChanged(res.publicBadges)
        }
        isLoading = false
    }

    LaunchedEffect(userId) {
        reloadCollection()
    }

    val equippedCount = badges.count { !it.isStaffOnly && it.isEquipped }
    val completedCount = achievements.count { it.status == "claimed" || it.status == "claimable" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 680.dp)
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(SheetBg)
                .border(1.dp, SubtleBorder, RoundedCornerShape(24.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My Collection", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFFA1A1AA))
                }
            }

            Spacer(Modifier.height(10.dp))

            // Segmented Tabs: Badges | Achievements
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(CardBg)
                    .padding(4.dp)
            ) {
                listOf("Badges", "Achievements").forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Color.White else Color.Transparent)
                            .clickable { activeTab = idx }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color(0xFFA1A1AA),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Badges are your collection. Achievements are the challenges you complete to earn them.",
                color = Color(0xFF9CA3AF),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CrimsonAccent, strokeWidth = 2.5.dp)
                }
            } else if (activeTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Equipped slots", color = Color(0xFFA1A1AA), fontSize = 12.sp)
                    Text(
                        "$equippedCount / ${BadgeAndAchievementRepository.MAX_EQUIPPED_BADGES}",
                        color = if (equippedCount >= BadgeAndAchievementRepository.MAX_EQUIPPED_BADGES) CrimsonAccent else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(badges, key = { it.id }) { badge ->
                        val tint = parseBadgeColor(badge.colorHex, Color.White)
                        val lockedOg = badge.firstMonthOnly && !badge.eligible
                        val canInteract = badge.owned && !badge.isStaffOnly && !lockedOg

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardBg)
                                .border(
                                    width = if (badge.isEquipped) 1.dp else 0.75.dp,
                                    color = if (badge.isEquipped) tint.copy(alpha = 0.55f) else SubtleBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedBadgeInfo = badge }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AnimatedBadgeIcon(
                                iconKey = badge.iconKey,
                                colorHex = badge.colorHex,
                                rarity = badge.rarity,
                                size = 18.dp,
                                showContainer = true,
                                containerSize = 38.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(badge.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(badge.rarity, color = tint, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    text = badge.description,
                                    color = Color(0xFF9CA3AF),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (badge.isStaffOnly) {
                                Text("Official", color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            } else if (lockedOg || !badge.owned) {
                                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color(0xFF71717A), modifier = Modifier.size(18.dp))
                            } else {
                                val nextEquip = !badge.isEquipped
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (badge.isEquipped) Color.White else Color(0xFF23232A))
                                        .clickable(enabled = busyBadgeId != badge.id && canInteract) {
                                            if (nextEquip && !BadgeAndAchievementRepository.canEquipMore(equippedCount)) {
                                                Toast.makeText(context, "Maximum 5 badges can be equipped", Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            busyBadgeId = badge.id
                                            scope.launch {
                                                val tok = vm.supabaseRepo.getValidAuthToken() ?: ""
                                                val res = BadgeAndAchievementRepository.equipBadge(context, tok, userId, badge.id, nextEquip)
                                                res.onSuccess { pub ->
                                                    onPublicBadgesChanged(pub)
                                                    reloadCollection()
                                                }.onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Cannot update badge", Toast.LENGTH_SHORT).show()
                                                }
                                                busyBadgeId = null
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    if (busyBadgeId == badge.id) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = CrimsonAccent, strokeWidth = 2.dp)
                                    } else {
                                        Text(
                                            text = if (badge.isEquipped) "Equipped" else "Equip",
                                            color = if (badge.isEquipped) Color.Black else Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Achievements tab
                val totalAchs = achievements.size.coerceAtLeast(1)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardBg)
                        .border(0.75.dp, SubtleBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Achievements", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFF064E3B))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text("$completedCount / ${achievements.size} completed", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF23232A))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((completedCount.toFloat() / totalAchs.toFloat()).coerceIn(0.02f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(CrimsonAccent)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(achievements, key = { it.id }) { ach ->
                        val accent = parseBadgeColor(ach.colorHex, CrimsonAccent)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardBg)
                                .border(0.75.dp, SubtleBorder, RoundedCornerShape(14.dp))
                                .clickable { selectedAchievement = ach }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnimatedBadgeIcon(
                                    iconKey = ach.iconKey,
                                    colorHex = ach.colorHex,
                                    rarity = ach.rarity,
                                    size = 18.dp,
                                    showContainer = true,
                                    containerSize = 36.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(ach.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        if (ach.status == "claimable") {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color(0xFF064E3B))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text("Claim", color = Color(0xFF34D399), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    Text(ach.description, color = Color(0xFF9CA3AF), fontSize = 11.5.sp)
                                }
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color(0xFF71717A), modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${ach.progressValue} / ${ach.targetValue} ${ach.unitLabel}", color = Color(0xFFA1A1AA), fontSize = 11.sp)
                                Text("${ach.progressPercent}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF23232A))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ach.progressFraction.coerceAtLeast(0.02f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (ach.status == "claimed" || ach.status == "claimable") Color(0xFF34D399) else accent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedBadgeInfo?.let { b ->
        BadgeInfoDialog(badge = b, onDismiss = { selectedBadgeInfo = null })
    }

    selectedAchievement?.let { ach ->
        AchievementDetailsDialog(
            achievement = ach,
            isClaiming = isClaiming,
            onClaim = {
                isClaiming = true
                scope.launch {
                    val tok = vm.supabaseRepo.getValidAuthToken() ?: ""
                    val res = BadgeAndAchievementRepository.claimAchievement(context, tok, userId, ach.id)
                    res.onSuccess {
                        Toast.makeText(context, "${ach.title} badge unlocked!", Toast.LENGTH_SHORT).show()
                        selectedAchievement = null
                        reloadCollection()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Claim failed", Toast.LENGTH_SHORT).show()
                    }
                    isClaiming = false
                }
            },
            onEquipReward = {
                selectedAchievement = null
                activeTab = 0
            },
            onDismiss = { selectedAchievement = null }
        )
    }
}
