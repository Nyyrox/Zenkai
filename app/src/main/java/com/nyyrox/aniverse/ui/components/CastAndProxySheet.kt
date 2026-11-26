package com.nyyrox.aniverse.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.player.CastMediaRequest
import com.nyyrox.aniverse.player.StreamProxyServer
import com.nyyrox.aniverse.player.WifiProxyService
import com.nyyrox.aniverse.player.ZenkaiCastManager
import java.util.Locale

/**
 * Unified Glassmorphic Bottom Sheet for In-App Wi-Fi Proxy (LAN Bridge) & Chromecast Control.
 * Used both inside CinePlayer (casting active video + copying LAN stream URL) and Profile Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastAndProxySheet(
    onDismiss: () -> Unit,
    currentMedia: CastMediaRequest? = null,
    onCastStartedPauseLocal: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val castState by ZenkaiCastManager.state.collectAsState()
    val proxyStats by StreamProxyServer.statsFlow.collectAsState()
    val serviceRunning by WifiProxyService.isRunning.collectAsState()

    LaunchedEffect(Unit) {
        StreamProxyServer.attachContext(context)
        StreamProxyServer.refreshStats()
        ZenkaiCastManager.startDiscovery(context)
    }

    DisposableEffect(Unit) {
        onDispose {
            ZenkaiCastManager.stopActiveDiscovery()
        }
    }

    val currentStreamLanUrl = remember(currentMedia, proxyStats.lanUrl, proxyStats.wifiProxyEnabled) {
        val raw = currentMedia?.rawStreamUrl
        if (!raw.isNullOrBlank() && proxyStats.wifiProxyEnabled) {
            StreamProxyServer.buildLanProxyUrl(
                targetUrl = raw,
                headers = currentMedia.headers,
                castMode = true
            )
        } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0E131F),
        contentColor = Color.White,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (castState.isConnected) Color(0x2910B981) else Color(0x26FF4757)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (castState.isConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                            contentDescription = null,
                            tint = if (castState.isConnected) Color(0xFF10B981) else Color(0xFFFF4757),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Wi-Fi Proxy & Chromecast",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val statusSub = when {
                            castState.isConnected -> "Connected to ${castState.deviceName ?: "TV"}"
                            proxyStats.lanUrl != null -> "Online • ${proxyStats.lanUrl}"
                            !proxyStats.wifiProxyEnabled -> "LAN Bridge Disabled (Local Loopback Only)"
                            else -> "Connect to Wi-Fi or Hotspot to share"
                        }
                        Text(
                            text = statusSub,
                            color = if (castState.isConnected || proxyStats.lanUrl != null) Color(0xFF94A3B8) else Color(0xFFF59E0B),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                }
            }

            // Active Cast Remote Card
            if (castState.isConnected) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF151E30),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x4410B981))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CASTING TO ${(castState.deviceName ?: "TV").uppercase(Locale.US)}",
                                    color = Color(0xFF10B981),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = castState.mediaTitle ?: currentMedia?.title ?: "Ready to cast",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = castState.mediaSubtitle ?: currentMedia?.episodeTitle
                                if (!sub.isNullOrBlank()) {
                                    Text(
                                        text = sub,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (currentMedia != null) {
                                TextButton(onClick = {
                                    onCastStartedPauseLocal()
                                    ZenkaiCastManager.castCurrentMedia(context, currentMedia)
                                }) {
                                    Text("Load Video", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }

                        if (castState.durationMs > 0L) {
                            val progress = (castState.positionMs.toFloat() / castState.durationMs.toFloat()).coerceIn(0f, 1f)
                            Column {
                                Slider(
                                    value = progress,
                                    onValueChange = { frac ->
                                        ZenkaiCastManager.seekTo((frac * castState.durationMs).toLong())
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color(0xFF10B981),
                                        activeTrackColor = Color(0xFF10B981),
                                        inactiveTrackColor = Color(0x33FFFFFF)
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(formatCastDuration(castState.positionMs), color = Color(0xFF94A3B8), fontSize = 11.sp)
                                    Text(formatCastDuration(castState.durationMs), color = Color(0xFF94A3B8), fontSize = 11.sp)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { ZenkaiCastManager.seekBy(-10_000L) }) {
                                Icon(Icons.Default.Replay10, contentDescription = "Back 10s", tint = Color.White)
                            }
                            FilledIconButton(
                                onClick = { ZenkaiCastManager.togglePlayPause() },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF10B981))
                            ) {
                                Icon(
                                    imageVector = if (castState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (castState.isPlaying) "Pause" else "Play",
                                    tint = Color.Black
                                )
                            }
                            IconButton(onClick = { ZenkaiCastManager.seekBy(10_000L) }) {
                                Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                            }
                            IconButton(onClick = { ZenkaiCastManager.toggleMute() }) {
                                Icon(
                                    imageVector = if (castState.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = if (castState.isMuted) Color(0xFFF59E0B) else Color.White
                                )
                            }
                            IconButton(onClick = { ZenkaiCastManager.disconnect(stopMedia = true) }) {
                                Icon(Icons.Default.Stop, contentDescription = "Stop Casting", tint = Color(0xFFFF4757))
                            }
                        }
                    }
                }
            }

            if (!castState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x26EF4444),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x55EF4444))
                ) {
                    Text(
                        text = castState.errorMessage!!,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Chromecast Device Picker
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141B29),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x18FFFFFF))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CHROMECAST & GOOGLE TV DEVICES",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x1AFFFFFF))
                                .clickable { ZenkaiCastManager.startDiscovery(context) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(13.dp))
                            Text("Scan", color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (!castState.isSdkAvailable) {
                        Text(
                            text = "Google Cast SDK is unavailable on this device. Use the Wi-Fi LAN Stream URL below on your Smart TV browser or VLC.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    } else if (castState.routes.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFFFF4757)
                            )
                            Text(
                                text = "Searching Wi-Fi for Chromecast / Google TV devices...",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.5.sp
                            )
                        }
                    } else {
                        castState.routes.forEach { route ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (route.isSelected) Color(0x2210B981) else Color(0x14FFFFFF))
                                    .clickable {
                                        if (route.isSelected && castState.isConnected) {
                                            if (currentMedia != null) {
                                                onCastStartedPauseLocal()
                                                ZenkaiCastManager.castCurrentMedia(context, currentMedia)
                                            }
                                        } else {
                                            if (currentMedia != null) onCastStartedPauseLocal()
                                            ZenkaiCastManager.connectAndCast(context, route.id, currentMedia)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tv,
                                        contentDescription = null,
                                        tint = if (route.isSelected) Color(0xFF10B981) else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = route.name,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                route.isConnecting -> "Connecting..."
                                                route.isSelected && castState.isConnected -> if (currentMedia != null) "Tap to send video" else "Connected"
                                                else -> route.description
                                            },
                                            color = if (route.isSelected) Color(0xFF10B981) else Color(0xFF94A3B8),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                                Text(
                                    text = if (route.isSelected) "Cast" else "Connect",
                                    color = if (route.isSelected) Color(0xFF10B981) else Color(0xFFFF4757),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // In-App Wi-Fi Proxy (LAN Bridge) Controls
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141B29),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x18FFFFFF))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                            Column {
                                Text("Share on Local Wi-Fi", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Bind 0.0.0.0:${proxyStats.port} for TVs, PCs, phones & zenkai.cfd",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Switch(
                            checked = proxyStats.wifiProxyEnabled,
                            onCheckedChange = { enabled ->
                                StreamProxyServer.setWifiProxyEnabled(enabled, context)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF10B981)
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Keep Alive with Screen Off", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Runs foreground Wi-Fi lock while casting or streaming to another device",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.5.sp
                            )
                        }
                        Switch(
                            checked = serviceRunning || proxyStats.keepAliveEnabled,
                            onCheckedChange = { enabled ->
                                StreamProxyServer.setKeepAliveEnabled(enabled, context)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF38BDF8)
                            )
                        )
                    }

                    // LAN Bridge URL Box
                    if (proxyStats.lanUrl != null) {
                        val hubUrl = proxyStats.lanUrl!!
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A0F1A))
                                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "WI-FI CINEMA HUB URL",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = hubUrl,
                                color = Color(0xFF38BDF8),
                                fontSize = 13.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(context, "Zenkai Wi-Fi Proxy URL", hubUrl)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Hub URL", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hubUrl)))
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Browser", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Active Stream LAN URL Box (when launched inside player)
                    if (!currentStreamLanUrl.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A0F1A))
                                .border(1.dp, Color(0x22FF4757), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "DIRECT LAN VIDEO URL (VLC / KODI / SMART TV)",
                                color = Color(0xFFFF6B81),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = currentStreamLanUrl,
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        StreamProxyServer.setKeepAliveEnabled(true, context)
                                        copyToClipboard(context, "Zenkai Stream URL", currentStreamLanUrl)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4757))
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Stream URL", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Live telemetry strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryChip(
                            label = "Status",
                            value = if (proxyStats.running) "Running" else "Stopped",
                            dotColor = if (proxyStats.running) Color(0xFF10B981) else Color(0xFFEF4444),
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            label = "Served",
                            value = "${proxyStats.requestCount}",
                            dotColor = Color(0xFF38BDF8),
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            label = "Active",
                            value = "${proxyStats.activeConnections}",
                            dotColor = Color(0xFFF59E0B),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun TelemetryChip(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A0F1A))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(label, color = Color(0xFF94A3B8), fontSize = 11.sp)
        }
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

private fun formatCastDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hr = totalSec / 3600L
    val min = (totalSec % 3600L) / 60L
    val sec = totalSec % 60L
    return if (hr > 0) String.format(Locale.US, "%d:%02d:%02d", hr, min, sec)
    else String.format(Locale.US, "%d:%02d", min, sec)
}
