package com.nyyrox.aniverse.ui2.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.download.DownloadStatus
import com.nyyrox.aniverse.data.download.ZenkaiDownloadManager
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.player.WatchHistoryItem
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    watchlist: List<WatchlistEntry>,
    continueItems: List<WatchHistoryItem>,
    hazeState: HazeState? = null,
    onOpenItem: (SearchItem) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit,
    onRequestRemoveHistory: (WatchHistoryItem) -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    var selectedStatus by remember { mutableStateOf<WatchStatus?>(null) } // null = All
    val downloads by ZenkaiDownloadManager.tasks.collectAsState()

    val filtered = remember(watchlist, selectedStatus) {
        if (selectedStatus == null) watchlist else watchlist.filter { it.status == selectedStatus }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background)
            .let { if (hazeState != null) it.hazeSource(hazeState) else it },
        contentPadding = PaddingValues(bottom = ZenkaiTokens.bottomChromeHeight(false) + 24.dp),
    ) {
        item(key = "lib_title") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp),
            ) {
                Text(
                    text = "Library",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = (-0.05).em,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${watchlist.size} saved · ${continueItems.size} recent",
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                )
            }
        }

        if (downloads.isNotEmpty()) {
            item(key = "lib_dl_hdr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { haptics?.play(HapticCue.TAP); onOpenDownloads() }
                        .padding(end = ZenkaiTokens.ScreenSidePadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsGroupLabel("Downloads (${downloads.size})")
                    Text(
                        text = "View all",
                        color = ZenkaiTokens.TextSubtitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            items(downloads, key = { "lib_dl_${it.id}" }) { task ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 5.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141416))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Download, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when (task.status) {
                                    DownloadStatus.QUEUED -> "${task.format.label} · Queued"
                                    DownloadStatus.DOWNLOADING -> "${task.format.label} · ${(task.progress * 100).toInt()}%"
                                    DownloadStatus.COMPLETED -> "${task.format.label} · Saved"
                                    DownloadStatus.FAILED -> "${task.format.label} · Failed"
                                },
                                color = ZenkaiTokens.TextSubtitle,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    if (task.status == DownloadStatus.DOWNLOADING) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { task.progress.coerceIn(0f, 1f) },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }
            item(key = "lib_dl_sp") { Spacer(Modifier.height(10.dp)) }
        }

        if (continueItems.isNotEmpty()) {
            val uniqueContinue = continueItems.distinctBy { "${it.mediaName}_${it.id}" }
            item(key = "lib_cw_hdr") {
                SettingsGroupLabel("Continue Watching")
            }
            item(key = "lib_cw_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                    horizontalArrangement = Arrangement.spacedBy(ZenkaiTokens.HomeCardSpacing),
                ) {
                    items(uniqueContinue, key = { "lib_cw_${it.mediaName}_${it.id}" }) { cw ->
                        Column(
                            modifier = Modifier
                                .width(168.dp)
                                .press3D(maxTilt = 4f, pressedScale = 0.97f)
                                .combinedClickable(
                                    onClick = {
                                        haptics?.play(HapticCue.TAP)
                                        onResumeHistory(cw)
                                    },
                                    onLongClick = {
                                        haptics?.play(HapticCue.TAP)
                                        onRequestRemoveHistory(cw)
                                    },
                                ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 168.dp, height = 98.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ZenkaiTokens.SurfaceVariant),
                            ) {
                                if (!cw.imageUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = cw.imageUrl,
                                        contentDescription = cw.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.62f))
                                        .clickable {
                                            haptics?.play(HapticCue.TAP)
                                            onRequestRemoveHistory(cw)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Close, "Remove", tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(Color.White.copy(alpha = 0.25f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(cw.progressFraction.coerceAtLeast(0.05f))
                                            .height(3.dp)
                                            .background(Color.White),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = cw.title,
                                color = ZenkaiTokens.TextPrimaryCard,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (cw.media == Media.MOVIES) "Resume" else "S${cw.season} · E${cw.episode}",
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        item(key = "lib_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ZenkaiChip(
                    label = "All",
                    selected = selectedStatus == null,
                    onClick = { haptics?.play(HapticCue.TAP); selectedStatus = null },
                )
                WatchStatus.entries.forEach { st ->
                    val count = watchlist.count { it.status == st }
                    ZenkaiChip(
                        label = if (count > 0) "${st.label} ($count)" else st.label,
                        selected = selectedStatus == st,
                        onClick = { haptics?.play(HapticCue.TAP); selectedStatus = st },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "lib_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (selectedStatus == null) {
                            "Your Watchlist is empty.\nOpen any show or movie to add it here."
                        } else {
                            "Nothing in ${selectedStatus?.label} yet."
                        },
                        color = ZenkaiTokens.TextIconMuted,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp,
                    )
                }
            }
        } else {
            val rows = filtered.chunked(3)
            items(rows.size, key = { "lib_row_${selectedStatus?.name ?: "all"}_$it" }) { rowIdx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rows[rowIdx].forEach { entry ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .press3D(maxTilt = 4f, pressedScale = 0.96f)
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    onOpenItem(
                                        SearchItem(
                                            id = entry.id,
                                            media = entry.media,
                                            title = entry.title,
                                            subtitle = entry.subtitle.ifBlank { entry.status.label },
                                            imageUrl = entry.imageUrl,
                                        ),
                                    )
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ZenkaiTokens.SurfaceVariant),
                            ) {
                                if (!entry.imageUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = entry.imageUrl,
                                        contentDescription = entry.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Text(
                                    text = entry.status.label,
                                    color = Color.Black,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.92f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = entry.title,
                                color = ZenkaiTokens.TextPrimaryCard,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    repeat(3 - rows[rowIdx].size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
