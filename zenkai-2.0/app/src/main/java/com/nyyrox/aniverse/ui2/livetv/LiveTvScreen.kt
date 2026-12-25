package com.nyyrox.aniverse.ui2.livetv

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.movie.StreamFreeMatch
import com.nyyrox.aniverse.data.movie.StreamFreeRepository
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.launch

data class LiveTvChannel(
    val name: String,
    val group: String,
    val logoUrl: String?,
    val streamUrl: String,
)

/**
 * Legacy-Zenkai-accurate LIVE TV & SPORTS screen powered by StreamFreeRepository:
 * - Featured Hero Banner with red ● LIVE badge
 * - Category pills with counts: All (N), Live (N), Cricket (N), Soccer (N), Basketball (N)...
 * - Horizontal sport rows with wide 16:9 cards, ● LIVE badge or kickoff countdown (11h 40m)
 */
@Composable
fun LiveTvScreen(
    hasMiniPlayer: Boolean = false,
    initialCategory: String = "All",
    playlistUrl: String = "https://iptv-org.github.io/iptv/languages/eng.m3u",
    onBack: () -> Unit,
    onPlayChannel: (LiveTvChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalZenkaiHaptics.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var refreshToken by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var resolvingId by remember { mutableStateOf<String?>(null) }
    var catalog by remember { mutableStateOf<Map<String, List<StreamFreeMatch>>>(emptyMap()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshToken) {
        isLoading = true
        errorMsg = null
        val loaded = runCatching { StreamFreeRepository.fetchCatalog() }.getOrDefault(emptyMap())
        catalog = loaded
        if (loaded.isEmpty()) errorMsg = "Couldn't load live streams."
        isLoading = false
    }

    val allStreams = remember(catalog) { catalog.values.flatten() }
    val liveStreams = remember(allStreams) { allStreams.filter { it.isLive } }
    val q = query.trim().lowercase()

    val openMatch: (StreamFreeMatch) -> Unit = { match ->
        if (resolvingId == null) {
            haptics?.play(HapticCue.PLAY)
            resolvingId = match.id
            scope.launch {
                val sources = runCatching { StreamFreeRepository.resolveSources(match) }.getOrDefault(emptyList())
                var playableUrl = sources.firstOrNull { it.format == "HLS" && it.url.startsWith("http") }?.url
                if (playableUrl.isNullOrBlank()) {
                    val embedCand = sources.firstOrNull { it.format == "EMBED" && it.url.startsWith("http") }?.url
                    if (!embedCand.isNullOrBlank()) {
                        playableUrl = StreamFreeRepository.resolveBackupEmbedToM3u8(context, embedCand)
                    }
                }
                resolvingId = null
                if (!playableUrl.isNullOrBlank()) {
                    onPlayChannel(
                        LiveTvChannel(
                            name = match.name,
                            group = match.league.ifBlank { match.categoryDisplay },
                            logoUrl = match.thumbnailUrl.takeIf { it.isNotBlank() },
                            streamUrl = playableUrl,
                        ),
                    )
                } else {
                    Toast.makeText(context, "Stream offline or not started yet", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val chipItems = remember(catalog, allStreams, liveStreams) {
        buildList {
            add("All" to "All (${allStreams.size})")
            add("Live" to "Live (${liveStreams.size})")
            catalog.forEach { (cat, list) ->
                add(cat to "${StreamFreeRepository.categoryLabel(cat)} (${list.size})")
            }
        }
    }

    val heroMatch = remember(liveStreams, allStreams) { liveStreams.firstOrNull() ?: allStreams.firstOrNull() }

    val filteredSections = remember(catalog, selectedCategory, q) {
        catalog.entries.mapNotNull { (cat, list) ->
            if (selectedCategory != "All" && selectedCategory != "Live" && !cat.equals(selectedCategory, ignoreCase = true)) {
                return@mapNotNull null
            }
            val items = list.filter { m ->
                val okLive = selectedCategory != "Live" || m.isLive
                val okQ = q.isEmpty() || m.name.lowercase().contains(q) || m.league.lowercase().contains(q) || m.categoryDisplay.lowercase().contains(q)
                okLive && okQ
            }
            if (items.isEmpty()) null else (cat to items)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background)
            .statusBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { haptics?.play(HapticCue.TAP); onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(
                        text = "LIVE TV & SPORTS",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        letterSpacing = 0.02.em,
                    )
                    Text(
                        text = if (allStreams.isNotEmpty()) "${liveStreams.size} live · ${allStreams.size} streams" else "Categorized live sports & HD channels",
                        color = ZenkaiTokens.TextSubtitle,
                        fontSize = 12.sp,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable { haptics?.play(HapticCue.TAP); refreshToken++ },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        // Search input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF141416))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search matches, leagues, channels...", color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontFamily = ZenkaiInterFontFamily),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Close, "Clear", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Category pills with counts
        LazyRow(
            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(chipItems, key = { it.first }) { (key, label) ->
                ZenkaiChip(
                    label = label,
                    selected = selectedCategory.equals(key, ignoreCase = true),
                    onClick = { haptics?.play(HapticCue.TAP); selectedCategory = key },
                )
            }
        }

        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
            errorMsg != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorMsg.orEmpty(), color = ZenkaiTokens.TextIconMuted, fontSize = 14.sp)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp),
            ) {
                // Featured Hero Card
                if (heroMatch != null && selectedCategory == "All" && q.isEmpty()) {
                    item(key = "live_hero") {
                        LiveHeroBanner(
                            match = heroMatch,
                            isResolving = resolvingId == heroMatch.id,
                            onClick = { openMatch(heroMatch) },
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }

                // Sport Category Rows
                filteredSections.forEach { (cat, list) ->
                    item(key = "hdr_$cat") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = StreamFreeRepository.categoryLabel(cat),
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                            )
                            Text(
                                text = "See all (${list.size})",
                                color = ZenkaiTokens.TextSubtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    item(key = "row_$cat") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(list, key = { "${cat}_${it.id}" }) { match ->
                                LiveMatchCard(
                                    match = match,
                                    isResolving = resolvingId == match.id,
                                    onClick = { openMatch(match) },
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }

                if (filteredSections.isEmpty()) {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            Text("No matching live streams.", color = ZenkaiTokens.TextIconMuted, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveHeroBanner(
    match: StreamFreeMatch,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding)
            .height(168.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1A1214))
            .clickable(onClick = onClick),
    ) {
        if (match.thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = match.thumbnailUrl,
                contentDescription = match.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.88f),
                        0.6f to Color.Black.copy(alpha = 0.45f),
                        1.0f to Color.Black.copy(alpha = 0.25f),
                    ),
                ),
        )
        LiveStatusBadge(
            isLive = match.isLive,
            label = match.statusLabel,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            Text(
                text = "${match.categoryDisplay.uppercase()} · ${match.league.uppercase()}",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.04.em,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = match.name,
                color = Color.White,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            if (isResolving) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
                Text(
                    text = "Watch Live",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun LiveMatchCard(
    match: StreamFreeMatch,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(204.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF18181A)),
        ) {
            if (match.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = match.thumbnailUrl,
                    contentDescription = match.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            LiveStatusBadge(
                isLive = match.isLive,
                label = match.statusLabel,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            )
            if (isResolving) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = match.name,
            color = Color.White,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${match.league} · ${match.formattedStartTime}",
            color = ZenkaiTokens.TextSubtitle,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LiveStatusBadge(
    isLive: Boolean,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (isLive) Color(0xFFE50914) else Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (isLive) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
