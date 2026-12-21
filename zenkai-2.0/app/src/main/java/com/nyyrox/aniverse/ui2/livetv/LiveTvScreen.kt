package com.nyyrox.aniverse.ui2.livetv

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
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class LiveTvChannel(
    val name: String,
    val group: String,
    val logoUrl: String?,
    val streamUrl: String,
)

private val LiveTvCategories = listOf("All", "Entertainment", "Movies", "News", "Sports", "Music", "Kids", "Animation")

/**
 * Pure monochrome Mochy-style Live TV browser.
 * Parses public M3U playlists and routes any selected channel straight into ZenkaiVideoPlayerScreen.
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
    val haptics = LocalZenkaiHaptics.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var isLoading by remember(playlistUrl) { mutableStateOf(true) }
    var channels by remember(playlistUrl) { mutableStateOf<List<LiveTvChannel>>(emptyList()) }
    var errorMsg by remember(playlistUrl) { mutableStateOf<String?>(null) }

    LaunchedEffect(playlistUrl) {
        isLoading = true
        errorMsg = null
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val client = OkHttpClient.Builder()
                    .connectTimeout(12, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .build()
                val req = Request.Builder()
                    .url(playlistUrl)
                    .header("User-Agent", "Zenkai/2.0")
                    .build()
                val raw = client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code}")
                    r.body?.string().orEmpty()
                }
                parseM3uChannels(raw).take(400)
            }.getOrDefault(emptyList())
        }
        channels = loaded
        if (loaded.isEmpty()) errorMsg = "Couldn't load Live TV channels."
        isLoading = false
    }

    val visible = channels.filter { ch ->
        val okCat = selectedCategory == "All" ||
            playlistUrl.contains("/sports.m3u", ignoreCase = true) ||
            ch.group.contains(selectedCategory, ignoreCase = true)
        val okQuery = query.isBlank() || ch.name.contains(query, ignoreCase = true) || ch.group.contains(query, ignoreCase = true)
        okCat && okQuery
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(onClick = { haptics?.play(HapticCue.TAP); onBack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
            }
            Column {
                Text(
                    text = if (playlistUrl.contains("/sports.m3u", ignoreCase = true)) "Sports Live" else "Live TV",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    letterSpacing = (-0.05).em,
                )
                Text(
                    text = "${visible.size} channels · Direct HLS",
                    color = ZenkaiTokens.TextSubtitle,
                    fontSize = 11.sp,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF1A1A1C))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search channels...", color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp)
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

        LazyRow(
            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LiveTvCategories, key = { it }) { cat ->
                ZenkaiChip(cat, selected = selectedCategory == cat, onClick = { haptics?.play(HapticCue.TAP); selectedCategory = cat })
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
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp,
                ),
            ) {
                items(visible, key = { "${it.name}_${it.streamUrl}" }) { ch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics?.play(HapticCue.PLAY)
                                onPlayChannel(ch)
                            }
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF18181A)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!ch.logoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ch.logoUrl,
                                    contentDescription = ch.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(6.dp),
                                )
                            } else {
                                Icon(Icons.Outlined.LiveTv, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ch.group.ifBlank { "Live" }, color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp, maxLines = 1)
                        }
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, "Watch", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun parseM3uChannels(raw: String): List<LiveTvChannel> {
    val out = mutableListOf<LiveTvChannel>()
    val logoRegex = Regex("""tvg-logo="([^"]*)"""")
    val groupRegex = Regex("""group-title="([^"]*)"""")
    val lines = raw.lines()
    var lastName = ""
    var lastLogo: String? = null
    var lastGroup = "General"
    for (line in lines) {
        val t = line.trim()
        if (t.startsWith("#EXTINF")) {
            lastName = t.substringAfterLast(",").trim()
            lastLogo = logoRegex.find(t)?.groupValues?.getOrNull(1)?.takeIf { it.startsWith("http") }
            lastGroup = groupRegex.find(t)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "General"
        } else if (t.startsWith("http") && lastName.isNotBlank()) {
            out.add(LiveTvChannel(lastName, lastGroup, lastLogo, t))
            lastName = ""
        }
    }
    return out
}
