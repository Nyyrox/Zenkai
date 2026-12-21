package com.nyyrox.aniverse.ui2.downloads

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.download.DownloadStatus
import com.nyyrox.aniverse.data.download.DownloadTask
import com.nyyrox.aniverse.data.download.ZenkaiDownloadManager
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit = {},
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val tasks by ZenkaiDownloadManager.tasks.collectAsState()
    var filterTab by remember { mutableStateOf(0) } // 0 = All, 1 = Downloading, 2 = Completed

    val activeTasks = tasks.filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING }
    val doneTasks = tasks.filter { it.status == DownloadStatus.COMPLETED }
    val failedTasks = tasks.filter { it.status == DownloadStatus.FAILED }

    val visibleTasks = when (filterTab) {
        1 -> activeTasks
        2 -> doneTasks
        else -> tasks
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { haptics?.play(HapticCue.TAP); onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(
                        text = "Downloads",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.04).em,
                    )
                    Text(
                        text = "${activeTasks.size} active · ${doneTasks.size} saved",
                        color = ZenkaiTokens.TextSubtitle,
                        fontSize = 11.sp,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (doneTasks.isNotEmpty()) {
                    Text(
                        text = "Clear",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                ZenkaiDownloadManager.clearCompleted()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
                IconButton(onClick = { haptics?.play(HapticCue.TAP); onOpenSettings() }) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Download Settings", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZenkaiChip("All (${tasks.size})", selected = filterTab == 0, onClick = { filterTab = 0 })
            ZenkaiChip("Downloading (${activeTasks.size})", selected = filterTab == 1, onClick = { filterTab = 1 })
            ZenkaiChip("Saved (${doneTasks.size})", selected = filterTab == 2, onClick = { filterTab = 2 })
        }

        if (visibleTasks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Download, null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(40.dp))
                    Text(
                        text = when (filterTab) {
                            1 -> "No active downloads"
                            2 -> "No completed downloads yet"
                            else -> "Nothing downloaded yet.\nTap Download or Download All in any player."
                        },
                        color = ZenkaiTokens.TextIconMuted,
                        fontSize = 14.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ZenkaiTokens.ScreenSidePadding,
                    end = ZenkaiTokens.ScreenSidePadding,
                    top = 8.dp,
                    bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (filterTab == 0 && activeTasks.isNotEmpty()) {
                    item { SettingsGroupLabel("Downloading") }
                    items(activeTasks.chunked(2), key = { row -> "act_${row.joinToString { it.id }}" }) { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { t -> DownloadGridCard(t, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (filterTab == 0 && doneTasks.isNotEmpty()) {
                    item { SettingsGroupLabel("Saved") }
                    items(doneTasks.chunked(2), key = { row -> "done_${row.joinToString { it.id }}" }) { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { t -> DownloadGridCard(t, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (filterTab == 0 && failedTasks.isNotEmpty()) {
                    item { SettingsGroupLabel("Failed") }
                    items(failedTasks, key = { "fail_${it.id}" }) { t ->
                        DownloadGridCard(t, Modifier.fillMaxWidth())
                    }
                }
                if (filterTab != 0) {
                    items(visibleTasks.chunked(2), key = { row -> "f_${filterTab}_${row.joinToString { it.id }}" }) { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { t -> DownloadGridCard(t, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadGridCard(task: DownloadTask, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141416))
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = task.format.label,
                color = Color.Black,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.90f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            IconButton(
                onClick = { ZenkaiDownloadManager.removeTask(task.id) },
                modifier = Modifier.size(24.dp),
            ) {
                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = task.title,
            color = Color.White,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (task.subtitle.isNotBlank()) {
            Text(
                text = task.subtitle,
                color = ZenkaiTokens.TextSubtitle,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        when (task.status) {
            DownloadStatus.DOWNLOADING -> {
                LinearProgressIndicator(
                    progress = { task.progress.coerceIn(0f, 1f) },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                )
                Spacer(Modifier.height(4.dp))
                Text("${(task.progress * 100).toInt()}% downloading", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp)
            }
            DownloadStatus.QUEUED -> Text("Queued", color = ZenkaiTokens.TextSubtitle, fontSize = 11.sp)
            DownloadStatus.COMPLETED -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Color.White, modifier = Modifier.size(13.dp))
                Text("Saved offline", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
            }
            DownloadStatus.FAILED -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(13.dp))
                Text(task.error ?: "Failed", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
