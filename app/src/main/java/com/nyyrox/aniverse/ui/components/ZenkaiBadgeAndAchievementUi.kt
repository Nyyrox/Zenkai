package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
private val SheetBg = Color(0xFF09090C)
private val CardBg = Color(0xFF121216)
private val SubtleBorder = Color(0xFF1F1F26)

fun parseBadgeColor(hex: String, fallback: Color = Color.White): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

fun rarityColor(rarity: String): Color = when (rarity.lowercase()) {
    "transcendent", "max" -> Color(0xFFF43F5E)
    "mythic" -> Color(0xFFF472B6)
    "legendary" -> Color(0xFFEAB308)
    "epic" -> Color(0xFFA855F7)
    "rare" -> Color(0xFF3B82F6)
    "uncommon" -> Color(0xFF22C55E)
    else -> Color(0xFF9CA3AF)
}

fun rarityPriority(rarity: String): Int = when (rarity.lowercase()) {
    "transcendent", "max" -> 6
    "mythic" -> 5
    "legendary" -> 4
    "epic" -> 3
    "rare" -> 2
    "uncommon" -> 1
    else -> 0
}

private val CrownVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "ZenkaiCrown",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.NonZero
        ) {
            moveTo(3f, 18f)
            lineTo(2f, 7f)
            lineTo(7.5f, 11.5f)
            lineTo(12f, 5f)
            lineTo(16.5f, 11.5f)
            lineTo(22f, 7f)
            lineTo(21f, 18f)
            close()
            moveTo(4f, 20f)
            horizontalLineTo(20f)
            verticalLineTo(21.5f)
            horizontalLineTo(4f)
            close()
        }
    }.build()
}

fun badgeIconForKey(key: String): ImageVector = when (key.lowercase()) {
    "architect" -> Icons.Default.WorkspacePremium
    "shield" -> Icons.Default.Shield
    "verified_trusted" -> Icons.Default.VerifiedUser
    "crown" -> CrownVector
    "clock" -> Icons.Default.Schedule
    "flame" -> Icons.Default.LocalFireDepartment
    "clapperboard" -> Icons.Default.MovieCreation
    "book" -> Icons.AutoMirrored.Filled.MenuBook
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

/**
 * Animated colourful icon with NO background box, NO border, and NO oscillation:
 * - Transcendent/Max: crisp shimmer sweep + gentle scale pulse
 * - Down tiers (Mythic/Legendary/Epic/Rare/Uncommon/Common): tiered shimmer sheen & gentle pulse
 */
@Composable
fun AnimatedBadgeIcon(
    iconKey: String,
    colorHex: String,
    rarity: String,
    size: Dp = 18.dp
) {
    val tint = parseBadgeColor(colorHex, Color.White)
    val inf = rememberInfiniteTransition(label = "badge_anim_$iconKey")
    val tier = rarity.lowercase()
    val isTranscendent = tier == "transcendent" || tier == "max"
    val isMythicOrLeg = tier == "mythic" || tier == "legendary"
    val isMid = tier == "epic" || tier == "rare"

    val pulse by inf.animateFloat(
        initialValue = if (isTranscendent) 0.96f else if (isMythicOrLeg) 0.97f else 0.98f,
        targetValue = if (isTranscendent) 1.09f else if (isMythicOrLeg) 1.06f else if (isMid) 1.04f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isTranscendent) 1500 else 2100, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val shimmerShift by inf.animateFloat(
        initialValue = -1.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isTranscendent) 1800 else if (isMythicOrLeg) 2500 else 3300,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer"
    )

    Icon(
        imageVector = badgeIconForKey(iconKey),
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                scaleX = pulse
                scaleY = pulse
            }
            .drawWithContent {
                drawContent()
                val w = this.size.width
                val h = this.size.height
                val startX = shimmerShift * w
                val shimmerAlpha = when {
                    isTranscendent -> 0.72f
                    isMythicOrLeg -> 0.45f
                    isMid -> 0.28f
                    else -> 0.16f
                }
                val shimmerColors = if (isTranscendent) {
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = shimmerAlpha),
                        Color(0xFFFDE047).copy(alpha = 0.55f),
                        Color.Transparent
                    )
                } else {
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = shimmerAlpha),
                        Color.Transparent
                    )
                }
                drawRect(
                    brush = Brush.linearGradient(
                        colors = shimmerColors,
                        start = Offset(startX - w * 0.45f, 0f),
                        end = Offset(startX + w * 0.45f, h)
                    ),
                    blendMode = BlendMode.SrcAtop
                )
            }
    )
}

/**
 * Minimal animated rarity label (gradient sweep on Transcendent / Mythic / Legendary, gentle pulse on Epic/Rare).
 */
@Composable
fun AnimatedRarityLabel(
    rarity: String,
    fontSize: androidx.compose.ui.unit.TextUnit = 11.sp
) {
    val base = rarityColor(rarity)
    val tier = rarity.lowercase()
    val isAnimatedGradient = tier == "transcendent" || tier == "max" || tier == "mythic" || tier == "legendary"

    if (isAnimatedGradient) {
        val inf = rememberInfiniteTransition(label = "rarity_$rarity")
        val shift by inf.animateFloat(
            initialValue = 0f,
            targetValue = 220f,
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
            label = "shift"
        )
        val colors = when (tier) {
            "transcendent", "max" -> listOf(Color(0xFFF43F5E), Color(0xFFFDE047), Color(0xFFEC4899), Color(0xFFF43F5E))
            "mythic" -> listOf(Color(0xFFF472B6), Color(0xFFA855F7), Color(0xFFF472B6))
            else -> listOf(Color(0xFFEAB308), Color(0xFFFEF08A), Color(0xFFEAB308))
        }
        Text(
            text = rarity,
            style = TextStyle(
                brush = Brush.linearGradient(
                    colors = colors,
                    start = Offset(shift - 110f, 0f),
                    end = Offset(shift + 60f, 0f)
                ),
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold
            )
        )
    } else {
        val inf = rememberInfiniteTransition(label = "rarity_alpha_$rarity")
        val alpha by inf.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "alpha"
        )
        Text(
            text = rarity,
            color = base.copy(alpha = if (tier == "epic" || tier == "rare") alpha else 0.95f),
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Renders ONLY tappable colourful animated icons beside the username (no background boxes, no borders, no full names).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileBadgesInlineRow(
    publicBadges: PublicProfileBadges,
    onBadgeClick: (ZenkaiBadge) -> Unit,
    modifier: Modifier = Modifier
) {
    if (publicBadges.officialBadges.isEmpty() && publicBadges.equippedBadges.isEmpty()) return

    val sortedOfficials = remember(publicBadges.officialBadges) {
        publicBadges.officialBadges.sortedByDescending { rarityPriority(it.rarity) }
    }
    val sortedEquipped = remember(publicBadges.equippedBadges) {
        publicBadges.equippedBadges
            .take(BadgeAndAchievementRepository.MAX_EQUIPPED_BADGES)
            .sortedByDescending { rarityPriority(it.rarity) }
    }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        sortedOfficials.forEach { official ->
            Box(
                modifier = Modifier
                    .clickable { onBadgeClick(official) }
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedBadgeIcon(
                    iconKey = official.iconKey,
                    colorHex = official.colorHex,
                    rarity = official.rarity,
                    size = 19.dp
                )
            }
        }
        sortedEquipped.forEach { badge ->
                Box(
                    modifier = Modifier
                        .clickable { onBadgeClick(badge) }
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedBadgeIcon(
                        iconKey = badge.iconKey,
                        colorHex = badge.colorHex,
                        rarity = badge.rarity,
                        size = 17.dp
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
    var holdersCount by remember(badge.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(badge.id) {
        holdersCount = BadgeAndAchievementRepository.fetchBadgeStats(badge.id)?.first
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(SheetBg)
                .border(0.75.dp, SubtleBorder, RoundedCornerShape(20.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Badge Info", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                AnimatedRarityLabel(rarity = badge.rarity, fontSize = 12.5.sp)
            }

            Spacer(Modifier.height(20.dp))
            AnimatedBadgeIcon(
                iconKey = badge.iconKey,
                colorHex = badge.colorHex,
                rarity = badge.rarity,
                size = 42.dp
            )
            Spacer(Modifier.height(14.dp))
            Text(badge.name, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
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

            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CardBg)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rarity", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                    AnimatedRarityLabel(rarity = badge.rarity, fontSize = 12.sp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Holders", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                    val holderLabel = when (val c = holdersCount) {
                        null -> "..."
                        0 -> "No holders yet"
                        1 -> "1 user (Exclusive)"
                        else -> "$c users"
                    }
                    Text(holderLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (!badge.unlockedAt.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Unlocked", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                        Text(badge.unlockedAt.take(10), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = RoundedCornerShape(14.dp),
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
                .clip(RoundedCornerShape(20.dp))
                .background(SheetBg)
                .border(0.75.dp, SubtleBorder, RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Achievement Details", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                val (pillText, pillFg) = when (state) {
                    "claimable" -> "Completed" to Color(0xFF34D399)
                    "claimed" -> "Claimed" to Color(0xFF34D399)
                    else -> "Locked" to Color(0xFFA1A1AA)
                }
                Text(pillText, color = pillFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedBadgeIcon(
                    iconKey = achievement.iconKey,
                    colorHex = achievement.colorHex,
                    rarity = achievement.rarity,
                    size = 36.dp
                )
                Spacer(Modifier.height(10.dp))
                Text(achievement.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(achievement.category, color = Color(0xFF9CA3AF), fontSize = 12.sp)
                    Text("·", color = Color(0xFF52525B), fontSize = 12.sp)
                    AnimatedRarityLabel(rarity = achievement.rarity, fontSize = 12.sp)
                }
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
                            .background(Color(0xFF1F1F26))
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
                            .clip(RoundedCornerShape(14.dp))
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF052E24))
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardBg)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedBadgeIcon(iconKey = achievement.iconKey, colorHex = achievement.colorHex, rarity = achievement.rarity, size = 22.dp)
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
                        shape = RoundedCornerShape(14.dp),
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardBg)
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("Manage in Badges", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Full-screen OLED My Collection (Badges & Achievements).
 */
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
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My Collection", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFFA1A1AA))
                }
            }

            Spacer(Modifier.height(12.dp))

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
                            .mochyPress { activeTab = idx }
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Color.White else Color.Transparent)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color(0xFFA1A1AA),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Badges are your collection. Achievements are the challenges you complete to earn them.",
                color = Color(0xFF9CA3AF),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(14.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CrimsonAccent, strokeWidth = 2.5.dp)
                }
            } else if (activeTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Equipped slots", color = Color(0xFFA1A1AA), fontSize = 12.5.sp)
                    Text(
                        "$equippedCount / ${BadgeAndAchievementRepository.MAX_EQUIPPED_BADGES}",
                        color = if (equippedCount >= BadgeAndAchievementRepository.MAX_EQUIPPED_BADGES) CrimsonAccent else Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val sortedBadges = badges.sortedWith(
                        compareByDescending<ZenkaiBadge> { rarityPriority(it.rarity) }
                            .thenByDescending { it.isEquipped }
                            .thenBy { it.name }
                    )
                    items(sortedBadges, key = { it.id }) { badge ->
                        val lockedOg = badge.firstMonthOnly && !badge.eligible
                        val canInteract = badge.owned && !badge.isStaffOnly && !lockedOg

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .mochyPress { selectedBadgeInfo = badge }
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardBg)
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AnimatedBadgeIcon(
                                iconKey = badge.iconKey,
                                colorHex = badge.colorHex,
                                rarity = badge.rarity,
                                size = 22.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(badge.name, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                                    AnimatedRarityLabel(rarity = badge.rarity, fontSize = 11.sp)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = badge.description,
                                    color = Color(0xFF9CA3AF),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (badge.isStaffOnly) {
                                Text("Official", color = CrimsonAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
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
                                                val tok = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken() ?: ""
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
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    if (busyBadgeId == badge.id) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = CrimsonAccent, strokeWidth = 2.dp)
                                    } else {
                                        Text(
                                            text = if (badge.isEquipped) "Equipped" else "Equip",
                                            color = if (badge.isEquipped) Color.Black else Color.White,
                                            fontSize = 12.sp,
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
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Achievements", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "$completedCount / ${achievements.size} completed",
                            color = Color(0xFF34D399),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF1F1F26))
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
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(achievements, key = { it.id }) { ach ->
                        val accent = parseBadgeColor(ach.colorHex, CrimsonAccent)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .mochyPress { selectedAchievement = ach }
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardBg)
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AnimatedBadgeIcon(
                                    iconKey = ach.iconKey,
                                    colorHex = ach.colorHex,
                                    rarity = ach.rarity,
                                    size = 21.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(ach.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                                        AnimatedRarityLabel(rarity = ach.rarity, fontSize = 10.5.sp)
                                        if (ach.status == "claimable") {
                                            Text("· Ready to claim", color = Color(0xFF34D399), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(ach.description, color = Color(0xFF9CA3AF), fontSize = 12.sp)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color(0xFF71717A), modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(9.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${ach.progressValue} / ${ach.targetValue} ${ach.unitLabel}", color = Color(0xFFA1A1AA), fontSize = 11.5.sp)
                                Text("${ach.progressPercent}%", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF1F1F26))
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
                    val tok = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken() ?: ""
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
