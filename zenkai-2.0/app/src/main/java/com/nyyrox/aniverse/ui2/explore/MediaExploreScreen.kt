package com.nyyrox.aniverse.ui2.explore

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.home.HomeFeedRepository
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.home.Section
import com.nyyrox.aniverse.ui2.home.SectionKind
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.player.WatchHistoryItem
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

private val ExploreGenres = listOf("All", "Action", "Romance", "Fantasy", "Sci-Fi", "Thriller", "Comedy", "Drama")
private val ExploreYears = listOf("Any Year", "2026", "2025", "2024", "2023", "2020s")

/**
 * Dedicated standalone Explore / Home page for Anime, Movies, Series, Manga, or Novels.
 * Includes media-specific Continue Watching and inline Genre/Year filters.
 */
@Composable
fun MediaExploreScreen(
    media: Media,
    continueItems: List<WatchHistoryItem> = emptyList(),
    hasMiniPlayer: Boolean = false,
    onBack: () -> Unit,
    onOpenItem: (SearchItem) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit = {},
    onOpenSearchForMedia: (Media) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val repo = remember { HomeFeedRepository() }

    var reloadToken by remember { mutableIntStateOf(0) }
    var selectedGenre by remember(media) { mutableStateOf("All") }
    var selectedYear by remember(media) { mutableStateOf("Any Year") }
    var isLoading by remember(media) { mutableStateOf(true) }
    var trending by remember(media) { mutableStateOf<List<SearchItem>>(emptyList()) }
    var newest by remember(media) { mutableStateOf<List<SearchItem>>(emptyList()) }
    var errorMsg by remember(media) { mutableStateOf<String?>(null) }

    val filterItems: (List<SearchItem>) -> List<SearchItem> = { list ->
        list.filter { item ->
            val hay = "${item.title} ${item.subtitle}".lowercase()
            val okGenre = selectedGenre == "All" || hay.contains(selectedGenre.lowercase())
            val okYear = selectedYear == "Any Year" || when (selectedYear) {
                "2020s" -> Regex("202\\d").containsMatchIn(hay)
                else -> hay.contains(selectedYear)
            }
            okGenre && okYear
        }
    }
    val visibleTrending = filterItems(trending).ifEmpty { if (selectedGenre == "All" && selectedYear == "Any Year") trending else emptyList() }
    val visibleNewest = filterItems(newest).ifEmpty { if (selectedGenre == "All" && selectedYear == "Any Year") newest else emptyList() }

    LaunchedEffect(media, reloadToken) {
        isLoading = true
        errorMsg = null
        val tRes = runCatching {
            repo.loadSection(Section("explore_tr_${media.name}", SectionKind.TRENDING, media, true))
        }.getOrDefault(emptyList())
        val nRes = runCatching {
            repo.loadSection(Section("explore_nw_${media.name}", SectionKind.NEW, media, true))
        }.getOrDefault(emptyList())
        trending = tRes
        newest = nRes
        if (tRes.isEmpty() && nRes.isEmpty()) {
            errorMsg = "Couldn't load ${media.label.lowercase()} feed."
        }
        isLoading = false
    }

    val hero = trending.firstOrNull() ?: newest.firstOrNull()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp,
        ),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { haptics?.play(HapticCue.TAP); onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = media.label,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            letterSpacing = (-0.05).em,
                        )
                        Text(
                            text = "Trending & latest releases",
                            color = ZenkaiTokens.TextSubtitle,
                            fontSize = 11.sp,
                        )
                    }
                }
                IconButton(onClick = { haptics?.play(HapticCue.TAP); reloadToken++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                }
            }
        }

        if (isLoading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
        } else if (errorMsg != null) {
            item(key = "error") {
                Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                    Text(errorMsg.orEmpty(), color = ZenkaiTokens.TextIconMuted, fontSize = 14.sp)
                }
            }
        } else {
            if (hero != null) {
                item(key = "hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp)
                            .height(210.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF141414))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                onOpenItem(hero)
                            },
                    ) {
                        AsyncImage(
                            model = hero.imageUrl,
                            contentDescription = hero.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.45f to Color.Black.copy(alpha = 0.40f),
                                        1.0f to Color.Black.copy(alpha = 0.90f),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                        ) {
                            Text(
                                text = "Featured ${media.label}",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = hero.title,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Text("View", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }

            item(key = "filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ExploreGenres, key = { "g_$it" }) { genre ->
                        ZenkaiChip(
                            label = genre,
                            selected = selectedGenre == genre,
                            onClick = { haptics?.play(HapticCue.TAP); selectedGenre = genre },
                        )
                    }
                    items(ExploreYears, key = { "y_$it" }) { year ->
                        ZenkaiChip(
                            label = year,
                            selected = selectedYear == year,
                            onClick = { haptics?.play(HapticCue.TAP); selectedYear = year },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (continueItems.isNotEmpty()) {
                item(key = "cw_header") {
                    SectionRowTitle("Continue Watching ${media.label}") {}
                }
                item(key = "cw_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(continueItems.distinctBy { it.id }, key = { "cw_${it.id}" }) { cw ->
                            MediaExplorePosterCard(
                                SearchItem(
                                    id = cw.id,
                                    media = cw.media,
                                    title = cw.title,
                                    subtitle = if (cw.media == Media.MOVIES) "Resume" else "S${cw.season} · E${cw.episode}",
                                    imageUrl = cw.imageUrl,
                                ),
                            ) {
                                haptics?.play(HapticCue.PLAY)
                                onResumeHistory(cw)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }

            if (visibleTrending.isNotEmpty()) {
                item(key = "trending_header") {
                    SectionRowTitle("Trending ${media.label}") {
                        onOpenSearchForMedia(media)
                    }
                }
                item(key = "trending_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(visibleTrending, key = { "tr_${it.id}" }) { item ->
                            MediaExplorePosterCard(item) {
                                haptics?.play(HapticCue.TAP)
                                onOpenItem(item)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }

            if (visibleNewest.isNotEmpty()) {
                item(key = "new_header") {
                    SectionRowTitle("New & Popular ${media.label}") {
                        onOpenSearchForMedia(media)
                    }
                }
                item(key = "new_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(visibleNewest, key = { "nw_${it.id}" }) { item ->
                            MediaExplorePosterCard(item) {
                                haptics?.play(HapticCue.TAP)
                                onOpenItem(item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionRowTitle(title: String, onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSeeAll)
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.85f),
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            letterSpacing = (-0.03).em,
        )
        Text(
            text = "Search",
            color = ZenkaiTokens.TextSubtitle,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MediaExplorePosterCard(item: SearchItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(126.dp)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = item.imageUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF181818)),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = ZenkaiTokens.TextPrimaryCard,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank()) {
            Text(
                text = item.subtitle,
                color = ZenkaiTokens.TextSubtitle,
                fontFamily = ZenkaiInterFontFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
