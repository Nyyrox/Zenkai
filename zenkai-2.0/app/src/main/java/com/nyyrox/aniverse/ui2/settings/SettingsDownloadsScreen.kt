package com.nyyrox.aniverse.ui2.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.download.ZenkaiDownloadManager
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.components.SettingsSwitch
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

@Composable
fun SettingsDownloadsScreen(
    hasMiniPlayer: Boolean = false,
    onOpenDownloadsPage: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tasks by ZenkaiDownloadManager.tasks.collectAsState()
    var wifiOnly by remember { mutableStateOf(ZenkaiDownloadManager.wifiOnly) }
    var preferredQuality by remember { mutableStateOf(ZenkaiDownloadManager.preferredQuality) }
    var maxConcurrent by remember { mutableIntStateOf(ZenkaiDownloadManager.maxConcurrent) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp),
    ) {
        item {
            SettingsGroupLabel("Downloads Manager")
            SettingsRow(
                title = "Open Downloads Page",
                subtitle = "${tasks.size} total items · Manage active & saved files",
                icon = Icons.Outlined.Download,
                onClick = onOpenDownloadsPage,
            )
            SettingsRow(
                title = "Clear completed",
                subtitle = "Remove finished entries from the queue list",
                icon = Icons.Outlined.DeleteOutline,
                onClick = {
                    ZenkaiDownloadManager.clearCompleted()
                    Toast.makeText(context, "Cleared completed downloads", Toast.LENGTH_SHORT).show()
                },
            )
        }
        item {
            Spacer(Modifier.height(10.dp))
            SettingsGroupLabel("Network & Queue")
            SettingsSwitch(
                title = "Wi-Fi only",
                subtitle = "Pause downloads when on mobile data",
                icon = Icons.Outlined.Wifi,
                checked = wifiOnly,
                onCheckedChange = {
                    wifiOnly = it
                    ZenkaiDownloadManager.wifiOnly = it
                },
            )
            Column(modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp)) {
                Text("Preferred Quality", color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Best", "1080p", "720p", "480p").forEach { q ->
                        ZenkaiChip(q, selected = preferredQuality == q, onClick = {
                            preferredQuality = q
                            ZenkaiDownloadManager.preferredQuality = q
                        })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Simultaneous Downloads", color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { n ->
                        ZenkaiChip("$n", selected = maxConcurrent == n, onClick = {
                            maxConcurrent = n
                            ZenkaiDownloadManager.maxConcurrent = n
                        })
                    }
                }
            }
        }
    }
}
