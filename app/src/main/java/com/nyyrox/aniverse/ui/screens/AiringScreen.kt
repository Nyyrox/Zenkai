package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.Airing
import com.nyyrox.aniverse.ui.theme.GlassBackdropHost
import com.nyyrox.aniverse.ui.theme.OttAccentGold
import com.nyyrox.aniverse.ui.theme.OttPillShape
import com.nyyrox.aniverse.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ScheduleDay(
    val dayName: String,
    val dateNumber: String,
    val monthFormatted: String,
    val fullDateFormatted: String,
    val displayHeader: String,
    val startOfDaySec: Long,
    val endOfDaySec: Long,
    val isToday: Boolean
)

@Composable
fun AiringScreen(
    vm: MainViewModel,
    onAnimeClick: (Int) -> Unit
) {
    LaunchedEffect(Unit) {
        if (vm.airing.isEmpty()) {
            vm.loadAiring()
        }
    }

    val p = rememberHomePalette()

    val body: @Composable () -> Unit = {
        when {
            vm.airingLoading && vm.airing.isEmpty() -> AiringSkeleton(p)
            vm.airingError != null && vm.airing.isEmpty() -> AiringError(vm, p)
            else -> AiringContent(vm, p, onAnimeClick)
        }
    }

    if (p.glassOn) {
        GlassBackdropHost(background = { HomeBackdrop(p) }) { body() }
    } else {
        Box(Modifier.fillMaxSize()) {
            HomeBackdrop(p)
            body()
        }
    }
}

@Composable
private fun Modifier.airingShimmer(p: HomePalette): Modifier {
    val transition = rememberInfiniteTransition(label = "airing_shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "airing_shimmer_offset"
    )
    val base = p.skeleton
    val highlight = p.skeletonHi
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translateAnim - 450f, translateAnim - 450f),
        end = Offset(translateAnim, translateAnim)
    )
    return this.background(brush)
}

@Composable
private fun AiringSkeleton(p: HomePalette) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Header placeholder
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Box(Modifier.width(130.dp).height(24.dp).clip(RoundedCornerShape(6.dp)).airingShimmer(p))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(180.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).airingShimmer(p))
            }
            Box(Modifier.size(38.dp).clip(CircleShape).airingShimmer(p))
        }

        Spacer(Modifier.height(8.dp))

        // Days row placeholder
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            repeat(5) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .airingShimmer(p)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Cards placeholders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .airingShimmer(p)
                )
            }
        }
    }
}

@Composable
private fun AiringError(vm: MainViewModel, p: HomePalette) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(if (p.dark) Color(0x22FFFFFF) else Color(0x14000000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = p.textSub,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Schedule Unavailable",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = p.text
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = vm.airingError ?: "Unable to fetch the latest anime broadcast timetable.",
                fontSize = 13.sp,
                color = p.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { vm.loadAiring() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = p.accentA,
                    contentColor = p.onAccent
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = p.onAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Retry", color = p.onAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun AiringContent(
    vm: MainViewModel,
    p: HomePalette,
    onAnimeClick: (Int) -> Unit
) {
    // 5 days in past + Today + 8 days upcoming
    val days = remember {
        val list = mutableListOf<ScheduleDay>()
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStartSec = cal.timeInMillis / 1000

        cal.add(Calendar.DAY_OF_YEAR, -5)

        val dayFormat = SimpleDateFormat("EEE", Locale.US)
        val numFormat = SimpleDateFormat("dd", Locale.US)
        val monthFormat = SimpleDateFormat("MMM", Locale.US)
        val fullDateFormat = SimpleDateFormat("MMM d", Locale.US)
        val headerFormat = SimpleDateFormat("EEEE, MMMM d", Locale.US)

        for (i in -5..8) {
            val startSec = cal.timeInMillis / 1000
            val dayName = dayFormat.format(cal.time).uppercase()
            val dateNumber = numFormat.format(cal.time)
            val monthFormatted = monthFormat.format(cal.time)
            val fullDate = fullDateFormat.format(cal.time)
            val displayHeader = headerFormat.format(cal.time)
            val isToday = startSec == todayStartSec

            cal.add(Calendar.DAY_OF_YEAR, 1)
            val endSec = (cal.timeInMillis / 1000) - 1
            list.add(
                ScheduleDay(
                    dayName = dayName,
                    dateNumber = dateNumber,
                    monthFormatted = monthFormatted,
                    fullDateFormatted = fullDate,
                    displayHeader = displayHeader,
                    startOfDaySec = startSec,
                    endOfDaySec = endSec,
                    isToday = isToday
                )
            )
        }
        list
    }

    val todayIndex = remember(days) {
        val idx = days.indexOfFirst { it.isToday }
        if (idx >= 0) idx else 0
    }
    var selectedDayIndex by remember(todayIndex) { mutableIntStateOf(todayIndex) }
    val selectedDay = days.getOrNull(selectedDayIndex) ?: days.getOrNull(todayIndex)

    val rowListState = rememberLazyListState()
    LaunchedEffect(todayIndex) {
        if (todayIndex > 0) {
            rowListState.scrollToItem((todayIndex - 1).coerceAtLeast(0))
        }
    }

    // Filter airing anime for selected day
    val dayAiring = remember(vm.airing, selectedDay) {
        if (selectedDay == null) emptyList()
        else {
            vm.airing.filter { it.at in selectedDay.startOfDaySec..selectedDay.endOfDaySec }
                .sortedBy { it.at }
        }
    }

    // Group items by hour marker
    val groupedByHour = remember(dayAiring) {
        val hourFormat = SimpleDateFormat("HH:00", Locale.getDefault())
        dayAiring.groupBy { airing ->
            hourFormat.format(Date(airing.at * 1000))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // ── Clean Proper Header ──────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Schedule",
                    color = p.text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
                Text(
                    text = selectedDay?.displayHeader ?: "Broadcast Timetable",
                    color = p.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (p.dark) Color(0x1FFFFFFF) else Color(0x10000000))
                    .zenkaiFocus(shape = CircleShape)
                    .mochyPress { vm.loadAiring() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Refresh timetable",
                    tint = p.text,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // ── Sleek Day Selector Pills ─────────────────────────────────────────
        LazyRow(
            state = rowListState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(days) { index, day ->
                val isSelected = index == selectedDayIndex
                val pillBg by animateColorAsState(
                    if (isSelected) p.accentA else if (p.dark) Color(0x16FFFFFF) else Color(0x0C000000),
                    label = "pill_bg"
                )
                val pillBorder = if (isSelected) Color.Transparent else if (p.dark) Color(0x1AFFFFFF) else Color(0x12000000)
                val textPrimary = if (isSelected) p.onAccent else p.text
                val textSecondary = if (isSelected) p.onAccent.copy(alpha = 0.75f) else p.textMuted

                Box(
                    modifier = Modifier
                        .width(66.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(pillBg)
                        .border(1.dp, pillBorder, RoundedCornerShape(14.dp))
                        .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                        .mochyPress { selectedDayIndex = index }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (day.isToday) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isSelected) p.onAccent.copy(alpha = 0.2f) else Color(0xFFDC143C))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "TODAY",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isSelected) p.onAccent else Color.White
                                )
                            }
                        } else {
                            Text(
                                text = day.dayName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary
                            )
                        }

                        Text(
                            text = day.dateNumber,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            lineHeight = 22.sp
                        )

                        Text(
                            text = day.monthFormatted.uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // ── Timetable Broadcast List ─────────────────────────────────────────
        if (dayAiring.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(if (p.dark) Color(0x1AFFFFFF) else Color(0x10000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = p.textMuted,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "No Broadcasts Scheduled",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.text
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "No episodes airing on ${selectedDay?.displayHeader ?: "this day"}.",
                        color = p.textMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val profile = LocalZenkaiDeviceProfile.current
            val gridCols = if (profile.isCompactPhone) 1 else if (profile.isTv) 3 else 2
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridCols),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = profile.horizontalPadding,
                    end = profile.horizontalPadding,
                    top = 4.dp,
                    bottom = if (profile.usesRail) 28.dp else 110.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                groupedByHour.forEach { (hourKey, itemsForHour) ->
                    item(key = "hour_header_$hourKey", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = hourKey,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.textMuted
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(if (p.dark) Color(0x1AFFFFFF) else Color(0x14000000))
                            )
                        }
                    }

                    items(itemsForHour, key = { "airing_${it.anime.id}_${it.episode}_${it.at}" }) { airing ->
                        AiringCard(
                            airing = airing,
                            p = p,
                            onClick = { onAnimeClick(airing.anime.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiringCard(
    airing: Airing,
    p: HomePalette,
    onClick: () -> Unit
) {
    val anime = airing.anime
    val now = System.currentTimeMillis() / 1000
    val diffSeconds = airing.at - now
    val timeFormatted = remember(airing.at) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(airing.at * 1000))
    }

    val isAiringNow = diffSeconds in 0..3600
    val isAired = diffSeconds < 0

    val countdownText = remember(diffSeconds) {
        when {
            diffSeconds < 0 -> "Aired"
            diffSeconds in 0..3600 -> "Airing Now"
            diffSeconds < 86400 -> {
                val hours = diffSeconds / 3600
                val mins = (diffSeconds % 3600) / 60
                "in ${hours}h ${mins}m"
            }
            else -> {
                val days = diffSeconds / 86400
                "in ${days}d"
            }
        }
    }

    val cardShape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (p.dark) Color(0xFF141418) else Color(0xFFF7F5F6))
            .border(
                width = 1.dp,
                color = if (isAiringNow) Color(0x55DC143C) else if (p.dark) Color(0x1AFFFFFF) else Color(0x12000000),
                shape = cardShape
            )
            .zenkaiFocus(shape = cardShape)
            .mochyPress(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Poster thumbnail
            AsyncImage(
                model = anime.cover,
                contentDescription = anime.title,
                modifier = Modifier
                    .size(width = 66.dp, height = 88.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )

            Spacer(Modifier.width(14.dp))

            // Info column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = anime.displayTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val airingBrand = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                    val airingOnBrand = com.nyyrox.aniverse.ui.components.contrastOnAccent(airingBrand)
                    // Episode Pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(airingBrand)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "EP ${airing.episode}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = airingOnBrand
                        )
                    }

                    // Format Pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (p.dark) Color(0x22FFFFFF) else Color(0x14000000))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (anime.isMovie) "MOVIE" else anime.displayFormat.uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textSub
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            // Time & Countdown column
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = timeFormatted,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    color = p.text
                )

                Spacer(Modifier.height(6.dp))

                val statusBrand = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                isAiringNow -> statusBrand.copy(alpha = 0.14f)
                                isAired -> if (p.dark) Color(0x16FFFFFF) else Color(0x0E000000)
                                else -> if (p.dark) Color(0x26FFFFFF) else Color(0x18000000)
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAiringNow) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusBrand)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = countdownText,
                            fontSize = 10.5.sp,
                            fontWeight = if (isAiringNow) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isAiringNow -> statusBrand
                                isAired -> p.textMuted
                                else -> p.textSub
                            }
                        )
                    }
                }
            }
        }
    }
}
