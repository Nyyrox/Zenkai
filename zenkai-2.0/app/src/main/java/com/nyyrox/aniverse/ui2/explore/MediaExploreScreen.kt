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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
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
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.player.WatchHistoryItem
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

private val ExploreGenres = listOf("All", "Action", "Romance", "Fantasy", "Sci-Fi", "Thriller", "Comedy", "Drama", "Adventure", "Mystery")
private val ExploreYears = listOf("Any Year", "2026", "2025", "2024", "2023", "2020s")
private val ExploreRatings = listOf("Any Rating", "8.0+", "7.0+", "6.0+")

/**
 * Full-bleed Home-style Explore page for Anime, Movies, Series, Manga, and Novels.
 * Matches the main Home hero aesthetic, with media-specific Continue Watching,
 * scoped local search (no universal search), and Genre / Year / Rating filters.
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
    var searchQuery by remember(media) { mutableStateOf("") }
    var selectedGenre by remember(media) { mutableStateOf("All") }
    var selectedYear by remember(media) { mutableStateOf("Any Year") }
    var selectedRating by remember(media) { mutableStateOf("Any Rating") }
    var isLoading by remember(media) { mutableStateOf(true) }
    var trending by remember(media) { mutableStateOf<List<SearchItem>>(emptyList()) }
    var newest by remember(media) { mutableStateOf<List<SearchItem>>(emptyList()) }
    var errorMsg by remember(media) { mutableStateOf<String?>(null) }

    val parseRating: (String) -> Float? = { text ->
        Regex("""(\d\.\d)""").find(text)?.groupValues?.getOrNull(1)?.toFloatOrNull()
    }

    val filterItems: (List<SearchItem>) -> List<SearchItem> = { list ->
        list.filter { item ->
            val hay = "${item.title} ${item.subtitle}".lowercase()
            val okQuery = searchQuery.isBlank() || hay.contains(searchQuery.trim().lowercase())
            val okGenre = selectedGenre == "All" || hay.contains(selectedGenre.lowercase())
            val okYear = selectedYear == "Any Year" || when (selectedYear) {
                "2020s" -> Regex("202\\d").containsMatchIn(hay)
                else -> hay.contains(selectedYear)
            }
            val minRating = when (selectedRating) {
                "8.0+" -> 8.0f
                "7.0+" -> 7.0f
                "6.0+" -> 6.0f
                else -> null
            }
            val okRating = if (minRating == null) true else {
                val r = parseRating(item.subtitle)
                r == null || r >= minRating
            }
            okQuery && okGenre && okYear && okRating
        }
    }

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

    val isFiltering = searchQuery.isNotBlank() || selectedGenre != "All" || selectedYear != "Any Year" || selectedRating != "Any Rating"
    val visibleTrending = filterItems(trending)
    val visibleNewest = filterItems(newest)
    val hero = trending.firstOrNull() ?: newest.firstOrNull()
    val listState = rememberLazyListState()
    val topCollapse by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 340f).coerceIn(0f, 1f)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(ZenkaiTokens.Background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp,
            ),
        ) {
            if (isLoading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    }
                }
            } else if (errorMsg != null) {
                item(key = "error") {
                    Box(Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
                        Text(errorMsg.orEmpty(), color = ZenkaiTokens.TextIconMuted, fontSize = 14.sp)
                    }
                }
            } else {
                // Full-bleed Home-style Hero Banner
                if (hero != null && !isFiltering) {
                    item(key = "hero") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    onOpenItem(hero)
                                },
                        ) {
                            AsyncImage(
                                model = hero.imageUrl,
                                contentDescription = hero.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationY = (topCollapse * 70f)
                                        alpha = (1f - topCollapse * 0.45f).coerceIn(0.45f, 1f)
                                    },
                            )
                            // Constant dark top scrim for status bar readability
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent),
                                        ),
                                    ),
                            )
                            // Bottom seamless fade to pure #000000
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Transparent,
                                            0.48f to Color.Black.copy(alpha = 0.35f),
                                            0.82f to Color.Black.copy(alpha = 0.90f),
                                            1.0f to ZenkaiTokens.Background,
                                        ),
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 20.dp),
                            ) {
                                Text(
                                    text = "Featured ${media.label}",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = hero.title,
                                    color = Color.White,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    letterSpacing = (-0.04).em,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (hero.subtitle.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = hero.subtitle,
                                        color = ZenkaiTokens.TextSubtitle,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White)
                                            .padding(horizontal = 18.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                        Text("Play", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .padding(horizontal = 18.dp, vertical = 9.dp),
                                    ) {
                                        Text("View", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item { Spacer(Modifier.statusBarsPadding().height(62.dp)) }
                }

                // Scoped search field (searches ONLY this media — no universal search)
                item(key = "scoped_search") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1A1A1C))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("Search ${media.label}...", color = Color.White.copy(alpha = 0.45f), fontSize = 14.sp)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                cursorBrush = SolidColor(Color.White),
                                textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = ZenkaiInterFontFamily),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, "Clear", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Genre / Year / Rating filter rows
                item(key = "filter_genres") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(ExploreGenres, key = { "g_$it" }) { genre ->
                            ZenkaiChip(genre, selected = selectedGenre == genre, onClick = { haptics?.play(HapticCue.TAP); selectedGenre = genre })
                        }
                    }
                }
                item(key = "filter_year_rating") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(ExploreYears, key = { "y_$it" }) { year ->
                            ZenkaiChip(year, selected = selectedYear == year, onClick = { haptics?.play(HapticCue.TAP); selectedYear = year })
                        }
                        items(ExploreRatings, key = { "r_$it" }) { rating ->
                            ZenkaiChip(rating, selected = selectedRating == rating, onClick = { haptics?.play(HapticCue.TAP); selectedRating = rating })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (continueItems.isNotEmpty() && !isFiltering) {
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

                if (visibleTrending.isEmpty() && visibleNewest.isEmpty()) {
                    item(key = "empty_filter") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            Text("No ${media.label.lowercase()} match these filters.", color = ZenkaiTokens.TextIconMuted, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        // Soft feathered top status-bar gradient scrim that intensifies smoothly on scroll
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = (0.40f + 0.54f * topCollapse).coerceIn(0f, 0.94f)),
                        0.58f to Color.Black.copy(alpha = (0.14f + 0.56f * topCollapse).coerceIn(0f, 0.72f)),
                        1.0f to Color.Transparent,
                    ),
                ),
        )
        // Floating top bar over hero
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .clickable { haptics?.play(HapticCue.TAP); onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = media.label,
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = (-0.04).em,
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable { haptics?.play(HapticCue.TAP); reloadToken++ },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(20.dp))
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
            text = "See all",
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
            .press3D(maxTilt = 4f, pressedScale = 0.97f)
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
