package com.nyyrox.aniverse.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.config.ServerExtensionManager
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import kotlinx.coroutines.launch

private val SrvMonoObsidian = Color(0xFF09090B)
private val SrvMonoSurface = Color(0xFF111114)
private val SrvMonoRecessed = Color(0xFF0C0C0F)
private val SrvMonoBorder = Color(0x28FFFFFF)
private val SrvMonoBorderSubtle = Color(0x16FFFFFF)
private val SrvMonoMuted = Color(0xFF8E8E98)
private val SrvMonoSilver = Color(0xFFD4D4DC)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServersSheet(
    onRefreshRemoteConfig: (suspend () -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by ServerExtensionManager.items.collectAsState()
    val showUpdatesOption by ServerExtensionManager.showUpdatesOption.collectAsState()
    val isChecking by ServerExtensionManager.isChecking.collectAsState()
    val installedExtensions by ZenkaiPluginManager.installedExtensions.collectAsState()
    val pluginStates by ZenkaiPluginManager.plugins.collectAsState()

    var addonUrlInput by remember { mutableStateOf("") }
    var isInstallingAddon by remember { mutableStateOf(false) }
    var showExtensionsGuide by remember { mutableStateOf(false) }

    if (showExtensionsGuide) {
        ExtensionsGuideSheet(onDismiss = { showExtensionsGuide = false })
    }

    val monoSwitchColors = SwitchDefaults.colors(
        checkedThumbColor = SrvMonoObsidian,
        checkedTrackColor = Color.White,
        checkedBorderColor = Color.White,
        uncheckedThumbColor = SrvMonoMuted,
        uncheckedTrackColor = SrvMonoRecessed,
        uncheckedBorderColor = SrvMonoBorder
    )

    LaunchedEffect(Unit) {
        ServerExtensionManager.init(context)
        ZenkaiPluginManager.init(context)
        if (showUpdatesOption) {
            ServerExtensionManager.checkForUpdates(context, onRefreshRemoteConfig)
        }
    }

    val hasAnyUpdate = items.any { it.hasUpdate }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SrvMonoObsidian,
        contentColor = Color.White,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Servers",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { showExtensionsGuide = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "How to use Addons",
                            tint = SrvMonoMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (showUpdatesOption && hasAnyUpdate) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .clickable {
                                    scope.launch {
                                        ServerExtensionManager.updateAllAvailable(context, onRefreshRemoteConfig)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Update all",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SrvMonoObsidian
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    ServerExtensionManager.checkForUpdates(context, onRefreshRemoteConfig)
                                    ZenkaiPluginManager.checkInstalledExtensionUpdates(context)
                                }
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Check updates",
                                    tint = SrvMonoMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = SrvMonoMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quick Add Stremio Addon / Plugin Repo / JS Extension URL
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = addonUrlInput,
                    onValueChange = { addonUrlInput = it },
                    placeholder = { Text("Add Stremio / .cs3 / .js / repo URL...", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = SrvMonoBorderSubtle,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = !isInstallingAddon && addonUrlInput.isNotBlank(),
                    onClick = {
                        isInstallingAddon = true
                        scope.launch {
                            val res = ZenkaiPluginManager.installFromUrl(context, addonUrlInput)
                            isInstallingAddon = false
                            res.onSuccess { msg ->
                                addonUrlInput = ""
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = SrvMonoObsidian
                    )
                ) {
                    if (isInstallingAddon) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SrvMonoObsidian)
                    } else {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Option: Show available updates
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        val next = !showUpdatesOption
                        ServerExtensionManager.setShowUpdatesOption(context, next)
                        if (next) {
                            scope.launch { ServerExtensionManager.checkForUpdates(context, onRefreshRemoteConfig) }
                        }
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Show updates available",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Switch(
                    checked = showUpdatesOption,
                    onCheckedChange = { next ->
                        ServerExtensionManager.setShowUpdatesOption(context, next)
                        if (next) {
                            scope.launch { ServerExtensionManager.checkForUpdates(context, onRefreshRemoteConfig) }
                        }
                    },
                    colors = monoSwitchColors
                )
            }

            HorizontalDivider(color = SrvMonoBorderSubtle, thickness = 0.8.dp)
            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) {
                if (installedExtensions.isNotEmpty()) {
                    itemsIndexed(installedExtensions, key = { _, ext -> "ext_${ext.serverId}" }) { _, ext ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = ext.name,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (ext.enabled) Color.White else SrvMonoMuted
                                )
                                Text(
                                    text = "${ext.kind.badge} · v${ext.version}",
                                    fontSize = 11.sp,
                                    color = SrvMonoMuted
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (ext.hasUpdate) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable {
                                                scope.launch {
                                                    ZenkaiPluginManager.updateInstalledExtension(context, ext.serverId)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Update", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SrvMonoObsidian)
                                    }
                                }
                                IconButton(
                                    onClick = { ZenkaiPluginManager.uninstallExtension(context, ext.serverId) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = SrvMonoMuted, modifier = Modifier.size(16.dp))
                                }
                                Switch(
                                    checked = ext.enabled,
                                    onCheckedChange = { ZenkaiPluginManager.setInstalledExtensionEnabled(context, ext.serverId, it) },
                                    colors = monoSwitchColors
                                )
                            }
                        }
                        HorizontalDivider(color = SrvMonoBorderSubtle, thickness = 0.6.dp)
                    }
                }

                itemsIndexed(items, key = { _, item -> item.id }) { idx, item ->
                    val isSrvEnabled = remember(pluginStates, item.id) {
                        ZenkaiPluginManager.isPluginEnabled(item.id)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = item.name,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSrvEnabled) Color.White else SrvMonoMuted
                            )
                            Text(
                                text = when {
                                    !isSrvEnabled -> "Disabled"
                                    showUpdatesOption && item.hasUpdate -> "Update available"
                                    else -> "Active"
                                },
                                fontSize = 11.sp,
                                color = SrvMonoMuted
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                item.isUpdating -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                }
                                showUpdatesOption && item.hasUpdate -> {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable {
                                                scope.launch {
                                                    ServerExtensionManager.updateServer(context, item.id, onRefreshRemoteConfig)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Update",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SrvMonoObsidian
                                        )
                                    }
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = if (isSrvEnabled) SrvMonoSilver else SrvMonoMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Switch(
                                checked = isSrvEnabled,
                                onCheckedChange = { ZenkaiPluginManager.setPluginEnabled(context, item.id, it) },
                                colors = monoSwitchColors
                            )
                        }
                    }
                    if (idx < items.lastIndex) {
                        HorizontalDivider(
                            color = SrvMonoBorderSubtle,
                            thickness = 0.6.dp
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
