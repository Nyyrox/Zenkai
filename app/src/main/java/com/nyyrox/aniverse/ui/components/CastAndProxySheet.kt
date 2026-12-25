package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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

private val CastMonoObsidian = Color(0xFF09090B)
private val CastMonoSurface = Color(0xFF111114)
private val CastMonoRecessed = Color(0xFF0C0C0F)
private val CastMonoBorder = Color(0x28FFFFFF)
private val CastMonoBorderSubtle = Color(0x16FFFFFF)
private val CastMonoMuted = Color(0xFF8E8E98)
private val CastMonoSilver = Color(0xFFD4D4DC)

/**
 * Unified Monochrome Bottom Sheet for In-App Wi-Fi Proxy (LAN Bridge) & Chromecast Control.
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
    val isBatteryUnrestricted = remember(serviceRunning) {
        WifiProxyService.isIgnoringBatteryOptimizations(context)
    }

    LaunchedEffect(Unit) {
        StreamProxyServer.attachContext(context)
        StreamProxyServer.refreshStats()
        ZenkaiCastManager.startDiscovery(context)
    }

    LaunchedEffect(proxyStats.wifiProxyEnabled, proxyStats.lanUrl) {
        if (proxyStats.wifiProxyEnabled) {
            StreamProxyServer.refreshStats()
            if (proxyStats.lanUrl == null) {
                while (proxyStats.wifiProxyEnabled && proxyStats.lanUrl == null) {
                    kotlinx.coroutines.delay(2000L)
                    StreamProxyServer.refreshStats()
                }
            }
        }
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

    val monoSwitchColors = SwitchDefaults.colors(
        checkedThumbColor = CastMonoObsidian,
        checkedTrackColor = Color.White,
        checkedBorderColor = Color.White,
        uncheckedThumbColor = CastMonoMuted,
        uncheckedTrackColor = CastMonoRecessed,
        uncheckedBorderColor = CastMonoBorder
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CastMonoObsidian,
        contentColor = Color.White,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(CastMonoSurface)
                            .border(0.8.dp, CastMonoBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (castState.isConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                            contentDescription = null,
                            tint = Color.White,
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
                            proxyStats.lanUrl != null -> "Online · ${proxyStats.lanUrl}"
                            !proxyStats.wifiProxyEnabled -> "LAN Bridge Disabled (Local Loopback Only)"
                            else -> "Connect to Wi-Fi or Hotspot to share"
                        }
                        Text(
                            text = statusSub,
                            color = if (castState.isConnected || proxyStats.lanUrl != null) CastMonoSilver else CastMonoMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = CastMonoMuted)
                }
            }

            // Active Cast Remote Card
            if (castState.isConnected) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CastMonoSurface,
                    border = BorderStroke(1.dp, CastMonoBorder)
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
                                    color = CastMonoSilver,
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
                                        color = CastMonoMuted,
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
                                    Text("Load Video", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White,
                                        inactiveTrackColor = Color(0x33FFFFFF)
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(formatCastDuration(castState.positionMs), color = CastMonoMuted, fontSize = 11.sp)
                                    Text(formatCastDuration(castState.durationMs), color = CastMonoMuted, fontSize = 11.sp)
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
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White)
                            ) {
                                Icon(
                                    imageVector = if (castState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (castState.isPlaying) "Pause" else "Play",
                                    tint = CastMonoObsidian
                                )
                            }
                            IconButton(onClick = { ZenkaiCastManager.seekBy(10_000L) }) {
                                Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                            }
                            IconButton(onClick = { ZenkaiCastManager.toggleMute() }) {
                                Icon(
                                    imageVector = if (castState.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = if (castState.isMuted) CastMonoMuted else Color.White
                                )
                            }
                            IconButton(onClick = { ZenkaiCastManager.disconnect(stopMedia = true) }) {
                                Icon(Icons.Default.Stop, contentDescription = "Stop Casting", tint = Color.White)
                            }
                        }
                    }
                }
            }

            if (!castState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CastMonoSurface,
                    border = BorderStroke(1.dp, CastMonoBorder)
                ) {
                    Text(
                        text = castState.errorMessage!!,
                        color = CastMonoSilver,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Chromecast Device Picker
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CastMonoSurface,
                border = BorderStroke(1.dp, CastMonoBorderSubtle)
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
                            color = CastMonoMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Row(
                            modifier = Modifier
                                .mochyPress { ZenkaiCastManager.startDiscovery(context) }
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x18FFFFFF))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = CastMonoSilver, modifier = Modifier.size(13.dp))
                            Text("Scan", color = CastMonoSilver, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (!castState.isSdkAvailable) {
                        Text(
                            text = "Google Cast SDK is unavailable on this device. Use the Wi-Fi LAN URL below on your Smart TV browser or VLC.",
                            color = CastMonoMuted,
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
                                color = Color.White
                            )
                            Text(
                                text = "Searching Wi-Fi for Chromecast / Google TV devices...",
                                color = CastMonoMuted,
                                fontSize = 12.5.sp
                            )
                        }
                    } else {
                        castState.routes.forEach { route ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (route.isSelected) Color(0x1FFFFFFF) else CastMonoRecessed)
                                    .border(0.7.dp, if (route.isSelected) Color.White else CastMonoBorderSubtle, RoundedCornerShape(14.dp))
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
                                        tint = Color.White,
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
                                            color = CastMonoMuted,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                                Text(
                                    text = if (route.isSelected) "Cast" else "Connect",
                                    color = Color.White,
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
                shape = RoundedCornerShape(14.dp),
                color = CastMonoSurface,
                border = BorderStroke(1.dp, CastMonoBorderSubtle)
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
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Share on Local Wi-Fi", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (proxyStats.lanUrl != null) {
                                        "Active on ${proxyStats.lanUrl} for TVs, PCs & browsers"
                                    } else {
                                        "Exposes port ${proxyStats.port} on local Wi-Fi or Hotspot"
                                    },
                                    color = CastMonoMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Switch(
                            checked = proxyStats.wifiProxyEnabled,
                            onCheckedChange = { enabled ->
                                StreamProxyServer.setWifiProxyEnabled(enabled, context)
                            },
                            colors = monoSwitchColors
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
                                text = "Runs foreground CPU + Wi-Fi lock while streaming to another device",
                                color = CastMonoMuted,
                                fontSize = 11.5.sp
                            )
                        }
                        Switch(
                            checked = serviceRunning || proxyStats.keepAliveEnabled,
                            onCheckedChange = { enabled ->
                                StreamProxyServer.setKeepAliveEnabled(enabled, context)
                            },
                            colors = monoSwitchColors
                        )
                    }

                    if (!isBatteryUnrestricted) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CastMonoRecessed)
                                .border(0.7.dp, CastMonoBorderSubtle, RoundedCornerShape(14.dp))
                                .clickable { WifiProxyService.requestIgnoreBatteryOptimizations(context) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Allow Background Running", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Prevent system sleep from stopping LAN streams on other devices",
                                    color = CastMonoMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Text("Enable", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // LAN Bridge URL Box (+ all reachable Wi-Fi / Hotspot URLs + fallback refresh when enabled)
                    val urls = proxyStats.allLanUrls.ifEmpty { listOfNotNull(proxyStats.lanUrl) }
                    if (proxyStats.wifiProxyEnabled) {
                        val localFallbackUrl = "http://127.0.0.1:${proxyStats.port}"
                        val primaryDisplayUrls = if (urls.isNotEmpty()) urls else listOf(localFallbackUrl)
                        val hubUrl = primaryDisplayUrls.first()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CastMonoRecessed)
                                .border(1.dp, CastMonoBorderSubtle, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (urls.isNotEmpty()) "WI-FI CINEMA HUB URL" else "LOCAL HUB URL (NO WI-FI LAN IP)",
                                    color = CastMonoMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Row(
                                    modifier = Modifier
                                        .mochyPress { StreamProxyServer.refreshStats() }
                                        .clip(RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh IP", tint = CastMonoSilver, modifier = Modifier.size(12.dp))
                                    Text("Refresh IP", color = CastMonoSilver, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (urls.isEmpty()) {
                                Text(
                                    text = "Connect to Wi-Fi or turn on Hotspot so TVs, PCs and other phones can reach this URL. Using loopback for this device until LAN IP is ready.",
                                    color = CastMonoMuted,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            primaryDisplayUrls.forEach { candidate ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .border(0.8.dp, CastMonoBorderSubtle, RoundedCornerShape(14.dp))
                                        .clickable { copyToClipboard(context, "Zenkai Wi-Fi Proxy URL", candidate) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = candidate,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Default.ContentCopy, null, tint = CastMonoSilver, modifier = Modifier.size(14.dp))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(context, "Zenkai Wi-Fi Proxy URL", hubUrl)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, CastMonoBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Hub URL", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hubUrl)))
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = CastMonoObsidian)
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Browser", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Active Stream LAN URL Box (when launched inside player)
                    if (!currentStreamLanUrl.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CastMonoRecessed)
                                .border(1.dp, CastMonoBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "DIRECT LAN VIDEO URL (VLC / KODI / SMART TV)",
                                color = CastMonoSilver,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = currentStreamLanUrl,
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Button(
                                onClick = {
                                    StreamProxyServer.setKeepAliveEnabled(true, context)
                                    copyToClipboard(context, "Zenkai Stream URL", currentStreamLanUrl)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = CastMonoObsidian)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Stream URL", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                            dotColor = if (proxyStats.running) Color.White else CastMonoMuted,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            label = "Served",
                            value = "${proxyStats.requestCount}",
                            dotColor = CastMonoSilver,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            label = "Active",
                            value = "${proxyStats.activeConnections}",
                            dotColor = CastMonoMuted,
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CastMonoRecessed)
            .border(0.6.dp, CastMonoBorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(label, color = CastMonoMuted, fontSize = 10.5.sp, maxLines = 1, softWrap = false)
        }
        Text(value, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
