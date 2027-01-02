package com.zenkai.v2.ui.screens

import com.zenkai.v2.ui.theme.focusRing
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.zenkai.v2.R
import com.zenkai.v2.data.DetailUiState
import com.zenkai.v2.data.MediaCardItem
import com.zenkai.v2.data.MediaKind
import com.zenkai.v2.data.WatchStatus
import com.zenkai.v2.ui.theme.ZenkaiIcons

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    state: DetailUiState,
    libraryStatus: WatchStatus? = null,
    onSetLibraryStatus: (WatchStatus?) -> Unit = {},
    onBack: (() -> Unit)?,
    onSeasonSelect: (tvId: Int, season: Int) -> Unit,
    onPlay: (item: MediaCardItem, season: Int, episode: Int, imdbId: String?) -> Unit,
    onRecommendationClick: (MediaCardItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val detail = state.detail
    if (detail == null) {
        LoadingState(modifier)
        return
    }
    val card = detail.card
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(card.id) {
        runCatching { playFocus.requestFocus() }
    }
    val totalEps = state.episodes.size
    val chunkCount = ((totalEps + 24) / 25).coerceAtLeast(1)
    var selectedChunk by remember(totalEps, state.selectedSeason) { mutableIntStateOf(0) }
    var showRangeMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().wrapContentWidth().widthIn(max = 960.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((LocalConfiguration.current.screenHeightDp * 0.55f).dp.coerceIn(260.dp, 440.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = card.backdropUrl.ifBlank { card.posterUrl },
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.35f),
                                0.5f to Color.Black.copy(alpha = 0.45f),
                                0.85f to Color.Black.copy(alpha = 0.88f),
                                1.0f to MaterialTheme.colorScheme.background
                            )
                        )
                )
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground)
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(ZenkaiIcons.Back, contentDescription = stringResource(R.string.action_back), tint = Color.White)
                    }
                }
                // Poster beside the title: identity and facts read as one block
                Row(
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    AsyncImage(
                        model = card.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(104.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp))
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (card.logoUrl.isNotBlank()) AsyncImage(
                            model = card.logoUrl,
                            contentDescription = card.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier.fillMaxWidth().height(68.dp)
                        ) else Text(
                            text = card.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            card.year.takeIf { it.isNotBlank() },
                            detail.runtimeMin?.let { "${it}m" },
                            card.rating?.let { String.format("%.1f ★", it) },
                            detail.status.takeIf { it.isNotBlank() }
                        ).joinToString("   ")
                        Text(meta, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                        if (detail.genres.isNotEmpty()) {
                            Text(
                                text = detail.genres.take(3).joinToString(", "),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }

        if (state.isLoading) {
            item(key = "loading") {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 18.dp))
            }
        }

        item(key = "cta") {
            val firstEp = state.episodes.firstOrNull()?.number ?: 1
            var showStatusMenu by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onPlay(card, state.selectedSeason, firstEp, detail.imdbId) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .focusRequester(playFocus)
                        .focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground)
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(ZenkaiIcons.Play, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (card.kind == MediaKind.MOVIE) stringResource(R.string.action_watch_now)
                        else stringResource(R.string.action_play_episode, firstEp),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showStatusMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground)
                            .height(52.dp)
                    ) {
                        Icon(ZenkaiIcons.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = libraryStatus?.label ?: "Add to Library",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = showStatusMenu,
                        onDismissRequest = { showStatusMenu = false }
                    ) {
                        WatchStatus.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.label) },
                                onClick = {
                                    showStatusMenu = false
                                    onSetLibraryStatus(st)
                                }
                            )
                        }
                        if (libraryStatus != null) {
                            DropdownMenuItem(
                                text = { Text("Remove from Library") },
                                onClick = {
                                    showStatusMenu = false
                                    onSetLibraryStatus(null)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (card.overview.isNotBlank()) {
            item(key = "overview") {
                Text(
                    text = card.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
        }

        if (detail.seasons.isNotEmpty()) {
            item(key = "seasons") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(detail.seasons, key = { it.seasonNumber }) { s ->
                        FilterChip(
                            modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground),
                            selected = s.seasonNumber == state.selectedSeason,
                            onClick = { onSeasonSelect(card.id, s.seasonNumber) },
                            label = {
                                Text(
                                    text = stringResource(R.string.label_season, s.seasonNumber),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }

        if (state.episodes.isNotEmpty()) {
            val visibleEpisodes = if (totalEps > 25) {
                val startIdx = (selectedChunk * 25).coerceAtMost((totalEps - 1).coerceAtLeast(0))
                val endIdx = (startIdx + 25).coerceAtMost(totalEps)
                state.episodes.subList(startIdx, endIdx)
            } else state.episodes

            item(key = "ep_title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_episodes),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (totalEps > 25) {
                        Box {
                            val startNum = state.episodes.getOrNull(selectedChunk * 25)?.number ?: (selectedChunk * 25 + 1)
                            val endNum = state.episodes.getOrNull(((selectedChunk + 1) * 25 - 1).coerceAtMost(totalEps - 1))?.number ?: totalEps
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
                                    .clickable { showRangeMenu = true }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$startNum–$endNum ▾",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showRangeMenu,
                                onDismissRequest = { showRangeMenu = false }
                            ) {
                                for (c in 0 until chunkCount) {
                                    val sN = state.episodes.getOrNull(c * 25)?.number ?: (c * 25 + 1)
                                    val eN = state.episodes.getOrNull(((c + 1) * 25 - 1).coerceAtMost(totalEps - 1))?.number ?: totalEps
                                    DropdownMenuItem(
                                        text = { Text("$sN–$eN") },
                                        onClick = {
                                            selectedChunk = c
                                            showRangeMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            items(visibleEpisodes, key = { it.number }) { ep ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .clickable { onPlay(card, state.selectedSeason, ep.number, detail.imdbId) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (ep.stillUrl.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .height(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = ep.stillUrl,
                                contentDescription = ep.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${ep.number}",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${ep.number}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ep.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ep.overview.isNotBlank()) {
                            Text(
                                text = ep.overview,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = ZenkaiIcons.Play,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (detail.recommendations.isNotEmpty()) {
            item(key = "recs") {
                MediaRail(
                    title = stringResource(R.string.section_top_movies).takeIf { card.kind == MediaKind.MOVIE }
                        ?: stringResource(R.string.section_popular_anime).takeIf { card.kind == MediaKind.ANIME }
                        ?: stringResource(R.string.section_top_series),
                    items = detail.recommendations,
                    onItemClick = onRecommendationClick
                )
            }
        }
    }
}
