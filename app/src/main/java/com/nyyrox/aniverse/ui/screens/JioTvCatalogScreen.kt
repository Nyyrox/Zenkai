package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.jiotv.JioTvAuthState
import com.nyyrox.aniverse.data.jiotv.JioTvChannel
import com.nyyrox.aniverse.data.jiotv.JioTvConstants
import com.nyyrox.aniverse.data.jiotv.JioTvEpgProgramme
import com.nyyrox.aniverse.data.jiotv.JioTvGoManager
import com.nyyrox.aniverse.data.jiotv.JioTvGoRepository
import com.nyyrox.aniverse.data.jiotv.JioTvGoService
import com.nyyrox.aniverse.data.jiotv.JioTvQuality
import com.nyyrox.aniverse.data.jiotv.JioTvServerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private object JioTokens {
    val Bg = Color(0xFF070709)
    val Card = Color(0xFF111216)
    val Chip = Color(0xFF181A20)
    val Border = Color(0x1FFFFFFF)
    val Crimson = Color(0xFFE50914)
    val Text = Color(0xFFF5F5F7)
    val Muted = Color(0xFF8E929B)
    val Ok = Color(0xFF22C55E)
}

private const val PREFS_JIOTV = "zenkai_jiotv_prefs"
private const val KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted_v1"

@Composable
fun JioTvCatalogScreen(
    onBack: () -> Unit,
    onOpenCommunity: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences(PREFS_JIOTV, Context.MODE_PRIVATE) }
    var disclaimerAccepted by remember { mutableStateOf(prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false)) }
    var showInfoDialog by remember { mutableStateOf(!disclaimerAccepted) }

    val serverState by JioTvGoManager.state.collectAsState()
    var authState by remember { mutableStateOf<JioTvAuthState>(JioTvAuthState.Unknown) }
    var channels by remember { mutableStateOf<List<JioTvChannel>>(emptyList()) }
    var epgMap by remember { mutableStateOf<Map<String, List<JioTvEpgProgramme>>>(emptyMap()) }
    var isLoadingChannels by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedQuality by remember { mutableStateOf(JioTvQuality.AUTO) }
    var activeChannel by remember { mutableStateOf<JioTvChannel?>(null) }
    var showLogs by remember { mutableStateOf(false) }

    val activeBaseUrl = (serverState as? JioTvServerState.Running)?.baseUrl

    suspend fun loadCatalog(baseUrl: String) {
        isLoadingChannels = true
        try {
            val res = JioTvGoRepository.fetchChannels(baseUrl)
            res.onSuccess { list ->
                channels = list
                authState = JioTvAuthState.LoggedIn
                scope.launch {
                    epgMap = JioTvGoRepository.fetchEpg(baseUrl)
                }
            }.onFailure { err ->
                if (err.message == "AUTH_REQUIRED") {
                    channels = emptyList()
                    authState = JioTvAuthState.LoggedOut
                } else {
                    authState = JioTvAuthState.Error(err.message ?: "Failed to load channels")
                }
            }
        } finally {
            isLoadingChannels = false
        }
    }

    // Start local server automatically once user accepts disclaimer
    LaunchedEffect(disclaimerAccepted) {
        if (disclaimerAccepted) {
            JioTvGoService.startService(context)
        }
    }

    // Fetch catalog whenever local server reaches Running state
    LaunchedEffect(activeBaseUrl) {
        if (activeBaseUrl != null) {
            loadCatalog(activeBaseUrl)
        }
    }

    BackHandler(enabled = activeChannel != null) {
        activeChannel = null
    }

    if (showInfoDialog) {
        JioTvDisclaimerDialog(
            showAcceptButton = !disclaimerAccepted,
            onAccept = {
                prefs.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, true).apply()
                disclaimerAccepted = true
                showInfoDialog = false
            },
            onDismiss = {
                if (disclaimerAccepted) showInfoDialog = false else onBack()
            },
            onOpenRepo = { openExternalUrl(context, JioTvConstants.UPSTREAM_REPO_URL) },
            onOpenTelegram = { openExternalUrl(context, JioTvConstants.DEVELOPER_TELEGRAM_URL) },
            onOpenCommunity = {
                showInfoDialog = false
                onOpenCommunity()
            }
        )
    }

    activeChannel?.let { ch ->
        if (activeBaseUrl != null) {
            JioTvChannelPlayerPage(
                channel = ch,
                baseUrl = activeBaseUrl,
                allChannels = channels,
                epgMap = epgMap,
                selectedQuality = selectedQuality,
                onSelectQuality = { selectedQuality = it },
                onSelectChannel = { activeChannel = it },
                onBack = { activeChannel = null }
            )
            return
        }
    }

    val categories = remember(channels) {
        listOf("All") + channels.map { it.category }.distinct().sorted()
    }
    val filteredChannels = remember(channels, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        channels.filter { ch ->
            val catOk = selectedCategory == "All" || ch.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isBlank() || ch.name.lowercase().contains(q) || ch.language.lowercase().contains(q) || ch.category.lowercase().contains(q)
            catOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JioTokens.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(JioTokens.Chip)
                        .border(1.dp, JioTokens.Border, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(
                        text = "JIOTV CATALOG",
                        color = JioTokens.Text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "Local JioTV-Go ${JioTvConstants.PINNED_VERSION}",
                        color = JioTokens.Muted,
                        fontSize = 11.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { showInfoDialog = true },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(JioTokens.Chip)
                        .border(1.dp, JioTokens.Border, CircleShape)
                ) {
                    Icon(Icons.Default.Info, contentDescription = "Info & DMCA", tint = JioTokens.Text, modifier = Modifier.size(18.dp))
                }
                if (authState is JioTvAuthState.LoggedIn && activeBaseUrl != null) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                JioTvGoRepository.logout(activeBaseUrl)
                                channels = emptyList()
                                epgMap = emptyMap()
                                authState = JioTvAuthState.LoggedOut
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(JioTokens.Chip)
                            .border(1.dp, JioTokens.Border, CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = JioTokens.Text, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Local server status card
        JioTvServerStatusCard(
            state = serverState,
            showLogs = showLogs,
            onToggleLogs = { showLogs = !showLogs },
            onStart = { JioTvGoService.startService(context) },
            onStop = { JioTvGoService.stopService(context) },
            onRefresh = {
                if (activeBaseUrl != null) scope.launch { loadCatalog(activeBaseUrl) }
                else JioTvGoService.startService(context)
            },
            logs = if (showLogs) JioTvGoManager.getRecentLogs(context) else emptyList()
        )

        Spacer(Modifier.height(10.dp))

        when {
            !disclaimerAccepted -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Review and accept the notice to continue.",
                        color = JioTokens.Muted,
                        fontSize = 13.sp
                    )
                }
            }
            activeBaseUrl == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (serverState is JioTvServerState.Starting || serverState is JioTvServerState.Crashed) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            text = when (val st = serverState) {
                                is JioTvServerState.Starting -> "Starting local server on 127.0.0.1:${st.port}..."
                                is JioTvServerState.Crashed -> st.message
                                is JioTvServerState.Error -> st.message
                                else -> "Tap Start to launch the local JioTV-Go server."
                            },
                            color = JioTokens.Muted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            authState is JioTvAuthState.LoggedOut || authState is JioTvAuthState.OtpSent || authState is JioTvAuthState.Error -> {
                JioTvLoginCard(
                    baseUrl = activeBaseUrl,
                    authState = authState,
                    onAuthStateChange = { authState = it },
                    onLoginSuccess = { scope.launch { loadCatalog(activeBaseUrl) } }
                )
            }
            isLoadingChannels && channels.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                }
            }
            else -> {
                // Search bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(JioTokens.Chip)
                        .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = JioTokens.Muted, modifier = Modifier.size(18.dp))
                    Box(Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text("Search channels or languages...", color = JioTokens.Muted, fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                            cursorBrush = SolidColor(JioTokens.Crimson),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = JioTokens.Muted,
                            modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                        )
                    }
                }

                // Category chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { cat ->
                        val sel = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) Color.White else JioTokens.Chip)
                                .border(1.dp, if (sel) Color.Transparent else JioTokens.Border, RoundedCornerShape(999.dp))
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = cat,
                                color = if (sel) Color.Black else JioTokens.Text,
                                fontSize = 12.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Channel list
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredChannels.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No channels found.", color = JioTokens.Muted, fontSize = 13.sp)
                            }
                        }
                    } else {
                        items(filteredChannels, key = { "jio_${it.id}" }) { ch ->
                            val guide = remember(epgMap, ch.id) { JioTvGoRepository.getChannelGuide(epgMap, ch.id) }
                            JioTvChannelRow(
                                channel = ch,
                                nowTitle = guide.now?.title,
                                nowProgress = guide.now?.progressAt(System.currentTimeMillis()),
                                nextTitle = guide.next?.title,
                                nextStartMs = guide.next?.startMs,
                                onClick = { activeChannel = ch }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JioTvDisclaimerDialog(
    showAcceptButton: Boolean,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    onOpenRepo: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenCommunity: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF101115))
                .border(1.dp, JioTokens.Border, RoundedCornerShape(20.dp))
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Notice & Attribution",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Zenkai does not own any rights to JioTV, its trademarks, channels, or any third-party streams accessed through this feature. This integration bundles the unmodified open-source JioTV-Go repository (${JioTvConstants.PINNED_VERSION}, ${JioTvConstants.LICENSE_NAME}) found online and runs it locally on your device.",
                color = Color(0xFFD0D3DC),
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            HorizontalDivider(color = JioTokens.Border)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Upstream Repository (DMCA / Source)", color = JioTokens.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = JioTvConstants.UPSTREAM_REPO_URL,
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { onOpenRepo() }
                )
                Text(
                    text = "For DMCA or copyright-related inquiries, please contact the original repository maintainers directly.",
                    color = JioTokens.Muted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            HorizontalDivider(color = JioTokens.Border)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "If you are still not satisfied, you can reach the developer through the in-app Community Hub or Telegram.",
                    color = Color(0xFFD0D3DC),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(JioTokens.Chip)
                            .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
                            .clickable { onOpenCommunity() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("In-App Community", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(JioTokens.Chip)
                            .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
                            .clickable { onOpenTelegram() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Telegram", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showAcceptButton) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(JioTokens.Chip)
                            .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
                            .clickable { onDismiss() }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Cancel", color = JioTokens.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .mochyPress { if (showAcceptButton) onAccept() else onDismiss() }
                        .clip(RoundedCornerShape(14.dp))
                        .background(JioTokens.Crimson)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (showAcceptButton) "I Understand" else "Close",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun JioTvServerStatusCard(
    state: JioTvServerState,
    showLogs: Boolean,
    onToggleLogs: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRefresh: () -> Unit,
    logs: List<String>
) {
    val dotColor = when (state) {
        is JioTvServerState.Running -> JioTokens.Ok
        is JioTvServerState.Starting, is JioTvServerState.Crashed -> Color(0xFFF59E0B)
        is JioTvServerState.Error -> JioTokens.Crimson
        JioTvServerState.Stopped -> JioTokens.Muted
    }
    val label = when (state) {
        is JioTvServerState.Running -> "Running · ${state.baseUrl}"
        is JioTvServerState.Starting -> "Starting on 127.0.0.1:${state.port}..."
        is JioTvServerState.Crashed -> "Restarting (${state.restartAttempt}/${JioTvConstants.MAX_AUTO_RESTARTS})..."
        is JioTvServerState.Error -> "Error"
        JioTvServerState.Stopped -> "Stopped"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(JioTokens.Card)
            .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Text(label, color = JioTokens.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (showLogs) "Hide Logs" else "Logs",
                    color = JioTokens.Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { onToggleLogs() }.padding(horizontal = 6.dp, vertical = 4.dp)
                )
                if (state is JioTvServerState.Running) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(18.dp).clickable { onRefresh() })
                    Text(
                        text = "Stop",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(JioTokens.Chip)
                            .border(1.dp, JioTokens.Border, RoundedCornerShape(8.dp))
                            .clickable { onStop() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                } else {
                    Text(
                        text = "Start",
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .mochyPress { onStart() }
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        if (showLogs && logs.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0A0B0E))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                logs.takeLast(8).forEach { line ->
                    Text(line, color = JioTokens.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun JioTvLoginCard(
    baseUrl: String,
    authState: JioTvAuthState,
    onAuthStateChange: (JioTvAuthState) -> Unit,
    onLoginSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var mobile by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    val otpSent = authState is JioTvAuthState.OtpSent
    val errMsg = (authState as? JioTvAuthState.Error)?.message

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(JioTokens.Card)
            .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Connect Jio Account", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            text = "Sign in directly with your local JioTV-Go server via OTP. Credentials stay on this device only and are never sent to Zenkai servers.",
            color = JioTokens.Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(JioTokens.Chip)
                .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            if (mobile.isEmpty()) Text("10-digit Jio mobile number", color = JioTokens.Muted, fontSize = 13.sp)
            BasicTextField(
                value = mobile,
                onValueChange = { if (it.length <= 12) mobile = it.filter { ch -> ch.isDigit() } },
                singleLine = true,
                enabled = !isBusy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(JioTokens.Crimson),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (otpSent) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(JioTokens.Chip)
                    .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                if (otp.isEmpty()) Text("Enter OTP", color = JioTokens.Muted, fontSize = 13.sp)
                BasicTextField(
                    value = otp,
                    onValueChange = { if (it.length <= 8) otp = it.filter { ch -> ch.isDigit() } },
                    singleLine = true,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(JioTokens.Crimson),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (!errMsg.isNullOrBlank()) {
            Text(errMsg, color = JioTokens.Crimson, fontSize = 12.sp)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (isBusy) JioTokens.Chip else Color.White)
                .clickable(enabled = !isBusy) {
                    scope.launch {
                        isBusy = true
                        try {
                            if (!otpSent) {
                                JioTvGoRepository.sendOtp(baseUrl, mobile)
                                    .onSuccess { masked -> onAuthStateChange(JioTvAuthState.OtpSent(masked)) }
                                    .onFailure { e -> onAuthStateChange(JioTvAuthState.Error(e.message ?: "Failed to send OTP")) }
                            } else {
                                JioTvGoRepository.verifyOtp(baseUrl, mobile, otp)
                                    .onSuccess { onLoginSuccess() }
                                    .onFailure { e -> onAuthStateChange(JioTvAuthState.Error(e.message ?: "OTP verification failed")) }
                            }
                        } finally {
                            isBusy = false
                        }
                    }
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Text(
                    text = if (otpSent) "Verify OTP & Login" else "Send OTP",
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun JioTvChannelRow(
    channel: JioTvChannel,
    nowTitle: String?,
    nowProgress: Float?,
    nextTitle: String?,
    nextStartMs: Long?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(JioTokens.Card)
            .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(JioTokens.Chip),
            contentAlignment = Alignment.Center
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(6.dp)
                )
            } else {
                Icon(Icons.Default.LiveTv, contentDescription = null, tint = JioTokens.Muted, modifier = Modifier.size(22.dp))
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = channel.name,
                    color = JioTokens.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (channel.isHd) {
                    Text(
                        text = "HD",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(JioTokens.Crimson)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = "${channel.category} · ${channel.language}",
                color = JioTokens.Muted,
                fontSize = 11.sp
            )
            if (!nowTitle.isNullOrBlank()) {
                Text(
                    text = "Now: $nowTitle",
                    color = Color(0xFFD6D9E2),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (nowProgress != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232630))
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(nowProgress)
                                .background(JioTokens.Crimson)
                        )
                    }
                }
            }
            if (!nextTitle.isNullOrBlank() && nextStartMs != null) {
                Text(
                    text = "Next ${formatEpgTime(nextStartMs)}: $nextTitle",
                    color = JioTokens.Muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun JioTvChannelPlayerPage(
    channel: JioTvChannel,
    baseUrl: String,
    allChannels: List<JioTvChannel>,
    epgMap: Map<String, List<JioTvEpgProgramme>>,
    selectedQuality: JioTvQuality,
    onSelectQuality: (JioTvQuality) -> Unit,
    onSelectChannel: (JioTvChannel) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val streamUrl = remember(channel.id, baseUrl, selectedQuality) {
        channel.urlForQuality(baseUrl, selectedQuality)
    }
    var isFullscreen by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var useZoom by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var streamError by remember(streamUrl) { mutableStateOf<String?>(null) }

    val localClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val player = remember(streamUrl) {
        val factory = DefaultMediaSourceFactory(OkHttpDataSource.Factory(localClient))
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(factory)
            .build().apply {
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setMediaItem(MediaItem.fromUri(streamUrl))
                prepare()
                playWhenReady = true
            }
    }

    LaunchedEffect(player, isPaused, isMuted) {
        player.playWhenReady = !isPaused
        player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(showControls, isPaused) {
        if (showControls && !isPaused) {
            delay(3500L)
            showControls = false
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) streamError = null
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                streamError = "Channel unavailable or protected (DRM/auth)"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    DisposableEffect(isFullscreen) {
        val act = context as? Activity
        act?.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onDispose {
            if (isFullscreen) act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    DisposableEffect(Unit) {
        val act = context as? Activity
        onDispose { act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    val guide = remember(epgMap, channel.id) { JioTvGoRepository.getChannelGuide(epgMap, channel.id) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JioTokens.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(JioTokens.Chip)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(channel.name, color = JioTokens.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        val playerContent: @Composable (Modifier) -> Unit = { mod ->
            JioTvPlayerSurface(
                player = player,
                title = channel.name,
                subtitle = "${channel.category} · ${channel.language}",
                selectedQuality = selectedQuality,
                onSelectQuality = onSelectQuality,
                isFullscreen = isFullscreen,
                isPaused = isPaused,
                isMuted = isMuted,
                useZoom = useZoom,
                showControls = showControls,
                isBuffering = isBuffering,
                streamError = streamError,
                onToggleControls = { showControls = !showControls },
                onTogglePause = { isPaused = !isPaused; showControls = true },
                onToggleMute = { isMuted = !isMuted; showControls = true },
                onToggleZoom = { useZoom = !useZoom; showControls = true },
                onToggleFullscreen = { isFullscreen = !isFullscreen; showControls = true },
                modifier = mod
            )
        }

        if (!isFullscreen) {
            playerContent(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        } else {
            Dialog(
                onDismissRequest = { isFullscreen = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                BackHandler { isFullscreen = false }
                playerContent(Modifier.fillMaxSize())
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (guide.now != null || guide.next != null) {
                item(key = "epg_info") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(JioTokens.Card)
                            .border(1.dp, JioTokens.Border, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        guide.now?.let {
                            Text("NOW PLAYING", color = JioTokens.Crimson, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(it.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            if (it.description.isNotBlank()) Text(it.description, color = JioTokens.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        guide.next?.let {
                            HorizontalDivider(color = JioTokens.Border)
                            Text("UP NEXT · ${formatEpgTime(it.startMs)}", color = JioTokens.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(it.title, color = JioTokens.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            item(key = "switch_hdr") {
                Text("Channels", color = JioTokens.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            items(allChannels, key = { "sw_${it.id}" }) { other ->
                val g = remember(epgMap, other.id) { JioTvGoRepository.getChannelGuide(epgMap, other.id) }
                JioTvChannelRow(
                    channel = other,
                    nowTitle = g.now?.title,
                    nowProgress = g.now?.progressAt(System.currentTimeMillis()),
                    nextTitle = g.next?.title,
                    nextStartMs = g.next?.startMs,
                    onClick = { onSelectChannel(other) }
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun JioTvPlayerSurface(
    player: ExoPlayer,
    title: String,
    subtitle: String,
    selectedQuality: JioTvQuality,
    onSelectQuality: (JioTvQuality) -> Unit,
    isFullscreen: Boolean,
    isPaused: Boolean,
    isMuted: Boolean,
    useZoom: Boolean,
    showControls: Boolean,
    isBuffering: Boolean,
    streamError: String?,
    onToggleControls: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleZoom: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val playerView = remember {
        (LayoutInflater.from(context).inflate(R.layout.cine_player_texture, null, false) as PlayerView).apply {
            useController = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
            findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
        }
    }
    DisposableEffect(playerView, player) {
        playerView.player = player
        onDispose { if (playerView.player === player) playerView.player = null }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onTap = { onToggleControls() }) }
    ) {
        AndroidView(
            factory = { playerView },
            update = { it.resizeMode = if (useZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT },
            modifier = Modifier.fillMaxSize()
        )

        if (streamError != null) {
            Text(streamError, color = Color(0xFFD0D3DC), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(20.dp))
        } else if (isBuffering) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.align(Alignment.Center).size(30.dp))
        }

        AnimatedVisibility(visible = showControls || isPaused, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0f to Color(0xAA000000), 0.5f to Color(0x22000000), 1f to Color(0xCC000000)))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, color = Color(0xFFB8BCC8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        var showQMenu by remember { mutableStateOf(false) }
                        Box {
                            Text(
                                text = selectedQuality.label,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .mochyPress { showQMenu = true }
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0x44FFFFFF))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            DropdownMenu(expanded = showQMenu, onDismissRequest = { showQMenu = false }, modifier = Modifier.background(Color(0xFF16181F))) {
                                JioTvQuality.entries.forEach { q ->
                                    DropdownMenuItem(
                                        text = { Text(q.label, color = if (q == selectedQuality) JioTokens.Crimson else Color.White, fontWeight = if (q == selectedQuality) FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { showQMenu = false; onSelectQuality(q) }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onToggleZoom, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                IconButton(onClick = onTogglePause, modifier = Modifier.align(Alignment.Center).size(56.dp)) {
                    Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                }

                Row(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(JioTokens.Crimson).padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                        Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onToggleMute, modifier = Modifier.size(32.dp)) {
                            Icon(if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Mute", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(32.dp)) {
                            Icon(if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun formatEpgTime(ms: Long): String {
    return runCatching { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms)) }.getOrDefault("")
}
