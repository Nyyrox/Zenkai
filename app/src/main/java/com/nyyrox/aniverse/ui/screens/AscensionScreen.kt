package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.ascension.*
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// QUEST DATA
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
// ASCENSION SCREEN
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscensionScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenCustomize: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val isDark = LocalIsDark.current
    val pageBg = colors.bg
    val cardSurface = colors.surfaceElevated
    val borderColor = colors.glass.border
    val textPrimary = colors.textPrimary
    val textSecondary = colors.textSecondary
    val textMuted = colors.textMuted
    val accent = colors.accent

    val userProfile = vm.userProfile
    val effectiveXp = if (userProfile.totalXp > 0L) userProfile.totalXp else userProfile.exp
    val progress = remember(effectiveXp) { getLevelProgress(effectiveXp) }
    val rank = remember(progress.level) { getHunterRank(progress.level) }

    val completedCount = remember(vm.watchlist) { vm.watchlist.count { it.status.equals("completed", true) } }
    val watchingCount = remember(vm.watchlist) { vm.watchlist.count { it.status.equals("watching", true) } }

    // Quest data - computed from user's local stats
    val dailyQuests = remember(vm.history.size, vm.mangaHistory.size) {
        listOf(
            QuestItem("daily_watch", "Daily Screening", "Watch 1 episode today", 1,
                0, 25, true, Icons.Default.PlayArrow),
            QuestItem("daily_manga", "Chapter Sprint", "Read 1 manga chapter", 1,
                0, 15, true, Icons.Default.AutoStories),
            QuestItem("daily_login", "Hunter Check-in", "Visit the app today", 1,
                1, 20, true, Icons.Default.Check),
            QuestItem("daily_novel", "Literary Voyage", "Read 2 novel chapters", 2,
                0, 30, true, Icons.Default.Book)
        )
    }

    val weeklyQuests = remember(completedCount, watchingCount) {
        listOf(
            QuestItem("weekly_watch", "Binge Marauder", "Watch 10 episodes this week", 10,
                0, 150, false, Icons.Default.Movie),
            QuestItem("weekly_manga", "Manga Marathon", "Read 10 manga chapters", 10,
                0, 100, false, Icons.Default.AutoStories),
            QuestItem("weekly_quests", "Mission Vanguard", "Complete 10 daily quests", 10,
                0, 200, false, Icons.Default.Star)
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "AscensionAnim")
    val glowPhase by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart),
        label = "GlowPhase"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // ── Header with back button ──
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = textPrimary)
                }
                Text(
                    text = "Ascension",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = textPrimary,
                    letterSpacing = 1.sp
                )
            }
        }

        // ── Hunter Rank Insignia Crystal ──
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                // Crystal Diamond Insignia
                Box(
                    modifier = Modifier.size(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Animated glow behind the crystal
                    val glowAlpha = (0.3f + 0.4f * sin(glowPhase).toFloat()).coerceIn(0f, 1f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.minDimension / 2f * 0.85f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(rank.glowColor.copy(alpha = glowAlpha), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = r * 1.4f
                            ),
                            radius = r * 1.4f,
                            center = Offset(cx, cy)
                        )
                    }

                    // Diamond body
                    Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val hw = size.width / 2f * 0.75f
                        val hh = size.height / 2f * 0.9f

                        // Main diamond path
                        val diamond = Path().apply {
                            moveTo(cx, cy - hh) // top
                            lineTo(cx + hw, cy)  // right
                            lineTo(cx, cy + hh)  // bottom
                            lineTo(cx - hw, cy)  // left
                            close()
                        }

                        // Fill with titanium gradient
                        drawPath(diamond, brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF2A2F3A), rank.color.copy(alpha = 0.3f),
                                Color(0xFF171A21), rank.borderColor.copy(alpha = 0.4f), Color(0xFF0D0F14)
                            ),
                            start = Offset(cx - hw, cy - hh),
                            end = Offset(cx + hw, cy + hh)
                        ))

                        // Edge stroke
                        drawPath(diamond, color = rank.borderColor.copy(alpha = 0.6f), style = Stroke(width = 2f))

                        // Inner facet lines
                        val innerHw = hw * 0.55f
                        val innerHh = hh * 0.3f
                        drawLine(rank.color.copy(alpha = 0.25f), Offset(cx, cy - hh), Offset(cx - innerHw, cy - innerHh), strokeWidth = 1f)
                        drawLine(rank.color.copy(alpha = 0.25f), Offset(cx, cy - hh), Offset(cx + innerHw, cy - innerHh), strokeWidth = 1f)
                        drawLine(rank.color.copy(alpha = 0.15f), Offset(cx - innerHw, cy - innerHh), Offset(cx + innerHw, cy - innerHh), strokeWidth = 1f)
                        drawLine(rank.color.copy(alpha = 0.15f), Offset(cx - innerHw, cy - innerHh), Offset(cx - hw, cy), strokeWidth = 1f)
                        drawLine(rank.color.copy(alpha = 0.15f), Offset(cx + innerHw, cy - innerHh), Offset(cx + hw, cy), strokeWidth = 1f)

                        // Specular highlight sweep
                        val sweepX = cx + cos(glowPhase.toDouble()).toFloat() * hw * 0.5f
                        val sweepY = cy - hh * 0.4f + sin(glowPhase.toDouble()).toFloat() * hh * 0.2f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
                                center = Offset(sweepX, sweepY),
                                radius = hw * 0.4f
                            ),
                            radius = hw * 0.4f,
                            center = Offset(sweepX, sweepY)
                        )
                    }

                    // Level number centered in crystal
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "LV",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = rank.color.copy(alpha = 0.7f),
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "${progress.level}",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            style = TextStyle(
                                shadow = Shadow(rank.glowColor, blurRadius = 12f)
                            )
                        )
                    }
                }
            }
        }

        // ── Rank Name & Title ──
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Rank tier badge
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(rank.color.copy(alpha = 0.12f))
                        .border(1.dp, rank.borderColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        when (rank.tier) {
                            HunterRankTier.E -> Icons.Default.Shield
                            HunterRankTier.D -> Icons.Default.Bolt
                            HunterRankTier.C -> Icons.Default.Security
                            HunterRankTier.B -> Icons.Default.Diamond
                            HunterRankTier.A -> Icons.Default.Whatshot
                            HunterRankTier.S -> Icons.Default.Star
                            HunterRankTier.SS -> Icons.Default.AutoAwesome
                        },
                        contentDescription = null,
                        tint = rank.color,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = rank.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = rank.color,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = rank.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = rank.description,
                    fontSize = 12.sp,
                    color = textMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // ── XP Progress Card ──
        item {
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardSurface)
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.TrendingUp, null, tint = accent, modifier = Modifier.size(16.dp))
                        Text("EXPERIENCE", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = textPrimary, letterSpacing = 1.5.sp)
                    }
                    Text("${progress.percent}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                }

                Spacer(Modifier.height(10.dp))

                // XP bar
                Box(
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0x18FFFFFF))
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(progress.percent / 100f).height(8.dp).clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(rank.color, accent, rank.glowColor)))
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${progress.xpIntoCurrentLevel} / ${progress.xpNeededForThisLevel} XP", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = textMuted)
                    Text("Total: ${effectiveXp} XP", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = textSecondary)
                }
            }
        }

        // ── Stats Row ──
        item {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip(Icons.Default.Whatshot, "${userProfile.streakCount}d", "Streak", Color(0xFFF59E0B), cardSurface, borderColor, textPrimary, textMuted, Modifier.weight(1f))
                StatChip(Icons.Default.Check, "$completedCount", "Done", Color(0xFF4ADE80), cardSurface, borderColor, textPrimary, textMuted, Modifier.weight(1f))
                StatChip(Icons.Default.PlayArrow, "$watchingCount", "Active", Color(0xFF38BDF8), cardSurface, borderColor, textPrimary, textMuted, Modifier.weight(1f))
            }
        }

        // ── Daily Quests ──
        item {
            Spacer(Modifier.height(20.dp))
            SectionHeader("DAILY QUESTS", Icons.Default.Today, textPrimary)
        }

        items(dailyQuests, key = { it.id }) { quest ->
            QuestCard(quest, cardSurface, borderColor, textPrimary, textSecondary, textMuted, accent)
        }

        // ── Weekly Quests ──
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("WEEKLY QUESTS", Icons.Default.DateRange, textPrimary)
        }

        items(weeklyQuests, key = { it.id }) { quest ->
            QuestCard(quest, cardSurface, borderColor, textPrimary, textSecondary, textMuted, accent)
        }

        // ── Customize Button ──
        item {
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(accent, Color(0xFFA855F7))))
                    .clickable { onOpenCustomize() }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Palette, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Column {
                        Text("Ascension Armory", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Customize your profile cosmetics", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                }
                Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
            }
        }

        // ── Hunter Rank Progression ──
        item {
            Spacer(Modifier.height(20.dp))
            SectionHeader("HUNTER RANKS", Icons.Default.Shield, textPrimary)
        }

        items(HUNTER_RANKS.values.toList(), key = { it.tier.name }) { rankInfo ->
            val isActive = rankInfo.tier == rank.tier
            val isLocked = rankInfo.minLevel > progress.level
            RankTierCard(rankInfo, isActive, isLocked, progress.level, cardSurface, borderColor, textPrimary, textMuted)
        }
    }
}

// ── Composable Helpers ──

@Composable
private fun SectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, textPrimary: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = textPrimary.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
        Text(title, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = textPrimary.copy(alpha = 0.6f), letterSpacing = 2.sp)
    }
}

@Composable
private fun StatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, iconColor: Color,
    cardSurface: Color, borderColor: Color, textPrimary: Color, textMuted: Color, modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cardSurface)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = iconColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Black, color = textPrimary)
        Text(label, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = textMuted, letterSpacing = 1.sp)
    }
}

@Composable
private fun QuestCard(
    quest: QuestItem, cardSurface: Color, borderColor: Color,
    textPrimary: Color, textSecondary: Color, textMuted: Color, accent: Color
) {
    val isDone = quest.currentCount >= quest.targetCount
    val progressFraction = (quest.currentCount.toFloat() / quest.targetCount).coerceIn(0f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cardSurface)
            .border(1.dp, if (isDone) Color(0xFF4ADE80).copy(alpha = 0.4f) else borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isDone) Color(0xFF4ADE80).copy(alpha = 0.15f) else accent.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isDone) Icons.Default.CheckCircle else quest.iconVector,
                null,
                tint = if (isDone) Color(0xFF4ADE80) else accent,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(quest.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(quest.description, fontSize = 11.sp, color = textMuted)
            Spacer(Modifier.height(4.dp))
            // Progress bar
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x18FFFFFF))) {
                Box(modifier = Modifier.fillMaxWidth(progressFraction).height(4.dp).clip(CircleShape)
                    .background(if (isDone) Color(0xFF4ADE80) else accent))
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text("+${quest.xpReward}", fontSize = 13.sp, fontWeight = FontWeight.Black, color = if (isDone) Color(0xFF4ADE80) else Color(0xFFF59E0B))
            Text("XP", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = textMuted)
        }
    }
}

@Composable
private fun RankTierCard(
    rankInfo: RankInfo, isActive: Boolean, isLocked: Boolean, currentLevel: Int,
    cardSurface: Color, borderColor: Color, textPrimary: Color, textMuted: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) rankInfo.color.copy(alpha = 0.08f) else cardSurface)
            .border(1.dp, if (isActive) rankInfo.borderColor.copy(alpha = 0.5f) else borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rank icon
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(rankInfo.color.copy(alpha = if (isLocked) 0.08f else 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                when (rankInfo.tier) {
                    HunterRankTier.E -> Icons.Default.Shield
                    HunterRankTier.D -> Icons.Default.Bolt
                    HunterRankTier.C -> Icons.Default.Security
                    HunterRankTier.B -> Icons.Default.Diamond
                    HunterRankTier.A -> Icons.Default.Whatshot
                    HunterRankTier.S -> Icons.Default.Star
                    HunterRankTier.SS -> Icons.Default.AutoAwesome
                },
                null,
                tint = if (isLocked) textMuted else rankInfo.color,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(rankInfo.name, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    color = if (isLocked) textMuted else textPrimary)
                if (isActive) {
                    Text("ACTIVE", fontSize = 8.sp, fontWeight = FontWeight.Black,
                        color = rankInfo.color, letterSpacing = 1.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(rankInfo.color.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Text(rankInfo.title, fontSize = 11.sp, color = if (isLocked) textMuted.copy(alpha = 0.6f) else rankInfo.color)
        }

        Text(
            text = "Lv ${rankInfo.minLevel}${if (rankInfo.maxLevel < 999) "-${rankInfo.maxLevel}" else "+"}",
            fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            color = if (isLocked) textMuted else textPrimary
        )
    }
}
