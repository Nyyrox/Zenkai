package com.nyyrox.aniverse.ui.screens

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.nyyrox.aniverse.data.ascension.*
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import com.nyyrox.aniverse.ui.components.decorations.resolveAvatarOverlayUrl
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.viewmodel.MainViewModel

// ============================================================================
// QUEST DATA MODEL
// ============================================================================

data class QuestItem(
    val id: String,
    val title: String,
    val description: String,
    val targetCount: Int,
    val currentCount: Int,
    val xpReward: Int,
    val isDaily: Boolean,
    val iconVector: androidx.compose.ui.graphics.vector.ImageVector
)

// ============================================================================
// MINIMAL MONOCHROME + RED BRAND DESIGN TOKENS
// ============================================================================

private val MonoBg = Color(0xFF0B0C0F)
private val MonoCard = Color(0xFF13151A)
private val MonoSurfaceElevated = Color(0xFF1A1D24)
private val MonoBorder = Color(0xFF242730)
private val MonoTextPrimary = Color(0xFFF4F4F5)
private val MonoTextSecondary = Color(0xFFD4D4D8)
private val MonoTextMuted = Color(0xFF71717A)

// Live App Theme accent tokens (follows preset AnimeTheme or Custom Dual-Color combination)
private val BrandRed: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand

private val BrandRedSubtle: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = BrandRed.copy(alpha = 0.16f)

private val BrandRedBorder: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = BrandRed.copy(alpha = 0.40f)

private val BrandOnAccent: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = com.nyyrox.aniverse.ui.components.contrastOnAccent(BrandRed)

// ============================================================================
// ASCENSION SCREEN (MINIMAL & MONOCHROME WITH RED BRANDING)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscensionScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenCustomize: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val userProfile = vm.userProfile

    // Authoritative level and XP matching web
    val effectiveXp = maxOf(userProfile.totalXp, userProfile.exp)
    val progress = remember(effectiveXp) { getLevelProgress(effectiveXp) }
    val effectiveLevel = progress.level
    val rank = remember(effectiveLevel) { getHunterRank(effectiveLevel) }

    val completedCount = remember(vm.watchlist) { vm.watchlist.count { it.status.equals("completed", true) } }
    val watchingCount = remember(vm.watchlist) { vm.watchlist.count { it.status.equals("watching", true) } }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Ladder, 1: Quests, 2: Armory
    var armorySubTab by remember { mutableIntStateOf(0) } // 0: Colors, 1: Fonts, 2: Effects, 3: Titles

    // Daily and Weekly quests
    val dailyQuests = remember(vm.history.size, vm.mangaHistory.size) {
        listOf(
            QuestItem("daily_watch", "Daily Screening", "Watch 1 episode today", 1,
                (if (vm.history.isNotEmpty()) 1 else 0), 25, true, Icons.Default.PlayArrow),
            QuestItem("daily_manga", "Chapter Sprint", "Read 1 manga chapter", 1,
                (if (vm.mangaHistory.isNotEmpty()) 1 else 0), 15, true, Icons.Default.AutoStories),
            QuestItem("daily_login", "Hunter Check-in", "Visit the app today", 1,
                1, 20, true, Icons.Default.Check),
            QuestItem("daily_novel", "Literary Voyage", "Read 2 novel chapters", 2,
                (if (vm.novelHistory.isNotEmpty()) 1 else 0), 30, true, Icons.Default.Book)
        )
    }

    val weeklyQuests = remember(completedCount, watchingCount) {
        listOf(
            QuestItem("weekly_watch", "Binge Marauder", "Watch 10 episodes this week", 10,
                minOf(vm.history.size, 10), 150, false, Icons.Default.Movie),
            QuestItem("weekly_manga", "Manga Marathon", "Read 10 manga chapters", 10,
                minOf(vm.mangaHistory.size, 10), 100, false, Icons.Default.AutoStories),
            QuestItem("weekly_quests", "Mission Vanguard", "Complete 10 daily quests", 10,
                minOf(completedCount, 10), 200, false, Icons.Default.Star)
        )
    }

    val frameUrl = remember(userProfile.avatarDecorationId, userProfile.avatarFrameId) {
        resolveAvatarOverlayUrl(userProfile.avatarDecorationId ?: userProfile.avatarFrameId)
    }

    LaunchedEffect(Unit) {
        vm.refreshCloudProfile()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MonoBg),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // ── 1. Minimal Top Header Bar ──
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MonoCard)
                            .border(1.dp, MonoBorder, CircleShape)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MonoTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ZENKAI ASCENSION",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = MonoTextPrimary,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = " // ",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandRed
                            )
                            Text(
                                text = "Hunter System",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MonoTextMuted
                            )
                        }
                    }
                }

                // Right Status: Streak chip + Hunter Rank Pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (userProfile.streakCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0x22F59E0B))
                                .border(1.dp, Color(0x55F59E0B), RoundedCornerShape(20.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Whatshot,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "${userProfile.streakCount}d",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF59E0B)
                                )
                            }
                        }
                    }

                    // Rank Pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(BrandRedSubtle)
                            .border(1.dp, BrandRedBorder, RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = rank.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandRed
                        )
                    }
                }
            }
        }

        // ── 2. Monochrome Hero Status Card with Red Accent ──
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MonoCard)
                    .border(1.dp, MonoBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Profile Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar with APNG frame
                        Box(
                            modifier = Modifier.size(68.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            SubcomposeAsyncImage(
                                model = userProfile.avatarUrl.ifBlank { ANILIST_TMDB_AVATARS[0] },
                                contentDescription = "Avatar",
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, MonoBorder, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            if (frameUrl != null) {
                                ApngDecorationImage(
                                    url = frameUrl,
                                    contentDescription = "Avatar Frame",
                                    modifier = Modifier
                                        .wrapContentSize(align = Alignment.Center, unbounded = true)
                                        .requiredSize(72.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        // Identity & Rank Info
                        Column(modifier = Modifier.weight(1f)) {
                            TextEffectRenderer(
                                effectId = userProfile.textEffectId,
                                text = userProfile.displayName.ifBlank { "Otaku" },
                                fontId = userProfile.equippedFontStyle,
                                colorId = userProfile.nameColor,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                            if (userProfile.username.isNotBlank()) {
                                Text(
                                    text = "@${userProfile.username.removePrefix("@")}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MonoTextMuted
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(BrandRedSubtle)
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = rank.name,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandRed
                                    )
                                }
                                Text(
                                    text = "·",
                                    fontSize = 10.sp,
                                    color = MonoTextMuted
                                )
                                Text(
                                    text = userProfile.equippedTitle ?: "Otaku",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MonoTextSecondary
                                )
                            }
                        }

                        // Total Energy XP
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TOTAL ENERGY",
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MonoTextMuted,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${effectiveXp} XP",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = MonoTextPrimary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = MonoBorder)
                    Spacer(Modifier.height(12.dp))

                    // Level XP Progress HUD
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LEVEL $effectiveLevel",
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = MonoTextPrimary,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "${progress.xpIntoCurrentLevel} / ${progress.xpNeededForThisLevel} XP (${progress.percent}%)",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MonoTextMuted
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    // Monochrome track with signature Brand Red fill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF20232B))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.percent / 100f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(BrandRed, Color(0xFFF43F5E), Color(0xFFF59E0B))
                                    )
                                )
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${progress.xpRemaining} XP to Level ${effectiveLevel + 1}",
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MonoTextMuted
                        )
                        Text(
                            text = "${rank.title}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MonoTextSecondary
                        )
                    }
                }
            }
        }

        // ── 3. Minimal Monochrome Tabs (with Brand Red active state) ──
        item {
            val tabs = listOf("Hunter Ranks", "Quests & Missions", "Cosmetic Armory")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { index, title ->
                    val isSelected = selectedTab == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) BrandRed else MonoCard)
                            .border(
                                1.dp,
                                if (isSelected) BrandRed else MonoBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedTab = index }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) BrandOnAccent else MonoTextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ── 4. Tab Content ──
        when (selectedTab) {
            // Tab 0: Hunter Ranks Ladder
            0 -> {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "HUNTER RANK LADDER",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MonoTextMuted,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }

                items(HUNTER_RANKS.values.toList()) { rankInfo ->
                    val minLvl = rankInfo.minLevel
                    val maxLvl = rankInfo.maxLevel
                    val isCurrent = effectiveLevel in minLvl..maxLvl
                    val isUnlocked = effectiveLevel >= minLvl

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCurrent) MonoSurfaceElevated else MonoCard)
                            .border(
                                1.dp,
                                if (isCurrent) BrandRed else MonoBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                val icon = when (rankInfo.tier) {
                                    HunterRankTier.E -> Icons.Default.Shield
                                    HunterRankTier.D -> Icons.Default.Bolt
                                    HunterRankTier.C -> Icons.Default.Security
                                    HunterRankTier.B -> Icons.Default.Diamond
                                    HunterRankTier.A -> Icons.Default.Whatshot
                                    HunterRankTier.S -> Icons.Default.Star
                                    HunterRankTier.SS -> Icons.Default.AutoAwesome
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isCurrent) BrandRed else if (isUnlocked) MonoTextPrimary else MonoTextMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(
                                        text = "${rankInfo.name} · ${rankInfo.title}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUnlocked) MonoTextPrimary else MonoTextMuted
                                    )
                                    Text(
                                        text = if (maxLvl < 999) "Level $minLvl - $maxLvl" else "Level $minLvl+",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MonoTextMuted
                                    )
                                }
                            }

                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(BrandRed)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "CURRENT",
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = BrandOnAccent
                                    )
                                }
                            } else if (isUnlocked) {
                                Text(
                                    text = "UNLOCKED",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MonoTextSecondary
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MonoTextMuted,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Lv $minLvl",
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MonoTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tab 1: Quests & Missions
            1 -> {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "DAILY COMMISSIONS",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MonoTextMuted,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }

                items(dailyQuests) { quest ->
                    MinimalQuestRow(
                        quest = quest,
                        isClaimed = vm.isQuestClaimedToday(quest.id),
                        onClaim = {
                            if (vm.claimQuestReward(quest.id, quest.xpReward)) {
                                Toast.makeText(context, "+${quest.xpReward} XP Claimed!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                item {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "WEEKLY EXPEDITIONS",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MonoTextMuted,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }

                items(weeklyQuests) { quest ->
                    MinimalQuestRow(
                        quest = quest,
                        isClaimed = vm.isQuestClaimedToday(quest.id),
                        onClaim = {
                            if (vm.claimQuestReward(quest.id, quest.xpReward)) {
                                Toast.makeText(context, "+${quest.xpReward} XP Claimed!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }

            // Tab 2: Cosmetic Armory (Colors, Fonts, Text Effects, Titles)
            2 -> {
                item {
                    Spacer(Modifier.height(6.dp))

                    // Open Full Profile Customizer button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BrandRed)
                            .clickable { onOpenCustomize() }
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Palette, null, tint = BrandOnAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "OPEN FULL PROFILE CUSTOMIZER",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandOnAccent,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Sub-tab selector
                    val subTabs = listOf("Colors", "Fonts", "Effects", "Titles")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subTabs.forEachIndexed { i, title ->
                            val active = armorySubTab == i
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) MonoSurfaceElevated else Color.Transparent)
                                    .border(1.dp, if (active) BrandRed else MonoBorder, RoundedCornerShape(8.dp))
                                    .clickable { armorySubTab = i }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) MonoTextPrimary else MonoTextMuted
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }

                when (armorySubTab) {
                    // Sub-tab 0: Name Colors
                    0 -> {
                        item {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 152.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(480.dp)
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(NAME_COLORS) { col ->
                                    val unlocked = isNameColorUnlocked(col.id, effectiveLevel)
                                    val isEquipped = userProfile.nameColor == col.id || (userProfile.nameColor == null && col.id == "default")

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isEquipped) BrandRedSubtle else MonoCard)
                                            .border(
                                                1.dp,
                                                if (isEquipped) BrandRed else MonoBorder,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (!unlocked) {
                                                    Toast.makeText(context, "🔒 Unlocks at Level ${col.minLevel}!", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    vm.equipNameColor(col.id)
                                                    Toast.makeText(context, "Equipped ${col.name}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(10.dp)
                                    ) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (col.isGradient && col.gradientColors.isNotEmpty())
                                                                Brush.horizontalGradient(col.gradientColors)
                                                            else
                                                                Brush.horizontalGradient(listOf(col.color, col.color))
                                                        )
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = col.name,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MonoTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (col.minLevel > 1) "Lv ${col.minLevel}" else "Free",
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = if (unlocked) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                                                )
                                                if (isEquipped) {
                                                    Text("ACTIVE", fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = BrandRed)
                                                } else if (!unlocked) {
                                                    Icon(Icons.Default.Lock, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sub-tab 1: Typography Fonts
                    1 -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FONT_STYLES.forEach { f ->
                                    val unlocked = isFontUnlocked(f.id, effectiveLevel)
                                    val isEquipped = userProfile.equippedFontStyle == f.id

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isEquipped) BrandRedSubtle else MonoCard)
                                            .border(
                                                1.dp,
                                                if (isEquipped) BrandRed else MonoBorder,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                if (!unlocked) {
                                                    Toast.makeText(context, "🔒 Unlocks at Level ${f.minLevel}!", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    vm.equipFontStyle(f.id)
                                                    Toast.makeText(context, "Equipped ${f.name}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = f.name,
                                                fontSize = 15.sp,
                                                fontFamily = f.fontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isEquipped) BrandRed else MonoTextPrimary
                                            )
                                            Text(
                                                text = f.description,
                                                fontSize = 10.5.sp,
                                                color = MonoTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isEquipped) {
                                            Text("ACTIVE", fontSize = 9.5.sp, fontWeight = FontWeight.Black, color = BrandRed)
                                        } else if (!unlocked) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Lock, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                                Spacer(Modifier.width(2.dp))
                                                Text("Lv ${f.minLevel}", fontSize = 10.sp, color = Color(0xFFF59E0B))
                                            }
                                        } else {
                                            Text("Free", fontSize = 10.sp, color = MonoTextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sub-tab 2: Text Effects
                    2 -> {
                        item {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 152.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(480.dp)
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(TEXT_EFFECTS) { eff ->
                                    val unlocked = isEffectUnlocked(eff.id, effectiveLevel)
                                    val isEquipped = userProfile.textEffectId == eff.id

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isEquipped) BrandRedSubtle else MonoCard)
                                            .border(
                                                1.dp,
                                                if (isEquipped) BrandRed else MonoBorder,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (!unlocked) {
                                                    Toast.makeText(context, "🔒 Unlocks at Level ${eff.minLevel}!", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    vm.equipTextEffect(eff.id)
                                                    Toast.makeText(context, "Equipped ${eff.name}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(10.dp)
                                    ) {
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = eff.name,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MonoTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isEquipped) {
                                                    Text("ACTIVE", fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = BrandRed)
                                                } else if (!unlocked) {
                                                    Icon(Icons.Default.Lock, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                                }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Box(
                                                modifier = Modifier.fillMaxWidth(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                TextEffectRenderer(
                                                    effectId = eff.id,
                                                    text = userProfile.displayName.ifBlank { "Zenkai" },
                                                    fontId = userProfile.equippedFontStyle,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sub-tab 3: Titles
                    3 -> {
                        item {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 152.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(480.dp)
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(HUNTER_TITLES) { t ->
                                    val unlocked = isTitleUnlocked(t.title, effectiveLevel)
                                    val isEquipped = userProfile.equippedTitle == t.title

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isEquipped) BrandRedSubtle else MonoCard)
                                            .border(
                                                1.dp,
                                                if (isEquipped) BrandRed else MonoBorder,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (!unlocked) {
                                                    Toast.makeText(context, "🔒 Unlocks at Level ${t.minLevel}!", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    vm.equipTitle(t.title)
                                                    Toast.makeText(context, "Equipped ${t.title}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(10.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = t.title,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MonoTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = t.description,
                                                fontSize = 9.5.sp,
                                                color = MonoTextMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (t.minLevel > 1) "Lv ${t.minLevel}" else "Free",
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = if (unlocked) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                                                )
                                                if (isEquipped) {
                                                    Text("ACTIVE", fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = BrandRed)
                                                } else if (!unlocked) {
                                                    Icon(Icons.Default.Lock, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// MINIMAL QUEST ROW COMPOSABLE
// ============================================================================

@Composable
private fun MinimalQuestRow(
    quest: QuestItem,
    isClaimed: Boolean = false,
    onClaim: () -> Unit = {}
) {
    val isDone = quest.currentCount >= quest.targetCount
    val progressRatio = (quest.currentCount.toFloat() / quest.targetCount.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MonoCard)
            .border(
                1.dp,
                if (isDone && !isClaimed) BrandRed.copy(alpha = 0.6f) else MonoBorder,
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Default.CheckCircle else quest.iconVector,
                        contentDescription = null,
                        tint = if (isClaimed) Color(0xFF22C55E) else if (isDone) BrandRed else MonoTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = quest.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MonoTextPrimary
                        )
                        Text(
                            text = quest.description,
                            fontSize = 10.5.sp,
                            color = MonoTextMuted
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                if (isDone && isClaimed) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x2222C55E))
                            .border(1.dp, Color(0x5522C55E), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "CLAIMED ✓",
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF22C55E)
                        )
                    }
                } else if (isDone && !isClaimed) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BrandRed)
                            .clickable { onClaim() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "CLAIM +${quest.xpReward} XP",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = BrandOnAccent
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BrandRedSubtle)
                            .border(1.dp, BrandRedBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "+${quest.xpReward} XP",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = BrandRed
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Progress bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF20232B))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressRatio)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (isClaimed) Color(0xFF22C55E) else BrandRed)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${quest.currentCount} / ${quest.targetCount}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (isDone) MonoTextPrimary else MonoTextMuted
                )
            }
        }
    }
}
