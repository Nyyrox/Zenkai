package com.nyyrox.aniverse.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.config.PluginRuleOverride
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.config.ZenkaiPluginState
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import kotlinx.coroutines.launch

private val MonoObsidian = Color(0xFF09090B)
private val MonoSurface = Color(0xFF111114)
private val MonoRecessed = Color(0xFF0C0C0F)
private val MonoBorder = Color(0x28FFFFFF)
private val MonoBorderSubtle = Color(0x16FFFFFF)
private val MonoMuted = Color(0xFF8E8E98)
private val MonoSilver = Color(0xFFD4D4DC)

internal fun isCatalogEntryInstalled(
    ext: com.nyyrox.aniverse.data.config.ExternalRepoPluginEntry,
    installed: List<com.nyyrox.aniverse.data.config.InstalledExtensionPlugin>
): Boolean {
    val normInternal = ext.internalName.lowercase().replace(Regex("""[^a-z0-9_]+"""), "_").trim('_')
    val dl = ext.downloadUrl.trim()
    return installed.any { item ->
        val kindMatches = ext.pluginKind == null || item.kind == ext.pluginKind
        val urlMatches = dl.isNotBlank() && (item.sourceUrl.equals(dl, ignoreCase = true) || item.manifestUrl.equals(dl, ignoreCase = true))
        val idMatches = normInternal.isNotBlank() && item.id.equals(normInternal, ignoreCase = true)
        kindMatches && (urlMatches || idMatches)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginsSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val plugins by ZenkaiPluginManager.plugins.collectAsState()
    val installedExtensions by ZenkaiPluginManager.installedExtensions.collectAsState()
    val repos by ZenkaiPluginManager.repos.collectAsState()
    val externalEntries by ZenkaiPluginManager.externalEntries.collectAsState()
    val isSyncing by ZenkaiPluginManager.isSyncing.collectAsState()
    val directDecryptFirst by ZenkaiPluginManager.directDecryptFirst.collectAsState()
    val unverifiedCdnFallback by ZenkaiPluginManager.unverifiedCdnFallback.collectAsState()
    val dohEnabled by ZenkaiPluginManager.dohEnabled.collectAsState()
    val workerProxyFallback by ZenkaiPluginManager.workerProxyFallback.collectAsState()
    val multiDecryptApiBase by ZenkaiPluginManager.multiDecryptApiBase.collectAsState()
    val showboxToken by ZenkaiPluginManager.showboxToken.collectAsState()
    val wyzieSubsKey by ZenkaiPluginManager.wyzieSubsKey.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingPlugin by remember { mutableStateOf<ZenkaiPluginState?>(null) }
    var catalogSearchQuery by remember { mutableStateOf("") }
    var catalogFilterMode by remember { mutableStateOf("all") } // "all", "ready", "active"
    var showExtensionsGuide by remember { mutableStateOf(false) }

    val filteredCatalogEntries = remember(externalEntries, catalogSearchQuery, catalogFilterMode, installedExtensions, plugins) {
        val q = catalogSearchQuery.trim().lowercase()
        externalEntries.filter { ext ->
            val matchesQuery = q.isBlank() ||
                ext.name.lowercase().contains(q) ||
                ext.internalName.lowercase().contains(q) ||
                ext.description.lowercase().contains(q) ||
                ext.repoName.lowercase().contains(q)
            if (!matchesQuery) return@filter false
            val isRunnable = ext.pluginKind != null ||
                ext.downloadUrl.endsWith(".cs3", true) ||
                ext.downloadUrl.endsWith(".js", true) ||
                ext.downloadUrl.endsWith("/manifest.json", true)
            when (catalogFilterMode) {
                "ready" -> isRunnable || ext.mappedBuiltinId != null
                "active" -> isCatalogEntryInstalled(ext, installedExtensions) ||
                    (ext.mappedBuiltinId != null && (plugins.firstOrNull { it.spec.id == ext.mappedBuiltinId }?.enabled == true))
                else -> true
            }
        }.take(250)
    }

    if (showExtensionsGuide) {
        ExtensionsGuideSheet(onDismiss = { showExtensionsGuide = false })
    }

    val monoFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color.White,
        unfocusedBorderColor = MonoBorderSubtle,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = MonoMuted,
        cursorColor = Color.White
    )

    val monoSwitchColors = SwitchDefaults.colors(
        checkedThumbColor = MonoObsidian,
        checkedTrackColor = Color.White,
        checkedBorderColor = Color.White,
        uncheckedThumbColor = MonoMuted,
        uncheckedTrackColor = MonoRecessed,
        uncheckedBorderColor = MonoBorder
    )

    LaunchedEffect(Unit) {
        ZenkaiPluginManager.init(context)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MonoObsidian,
        contentColor = Color.White,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plugins & Extensions",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${plugins.count { it.enabled }}/${plugins.size} built-in · ${installedExtensions.size} installed · ${repos.size} repos",
                        fontSize = 12.sp,
                        color = MonoMuted
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // How to use guide button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x18FFFFFF))
                            .border(0.7.dp, MonoBorder, RoundedCornerShape(18.dp))
                            .zenkaiFocus(shape = RoundedCornerShape(18.dp))
                            .clickable { showExtensionsGuide = true }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Info,
                            contentDescription = "Extensions Guide",
                            tint = MonoSilver,
                            modifier = Modifier.size(14.dp)
                        )
                        Text("Guide", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MonoSilver)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x18FFFFFF))
                            .border(0.7.dp, MonoBorder, RoundedCornerShape(18.dp))
                            .zenkaiFocus(shape = RoundedCornerShape(18.dp))
                            .clickable(enabled = !isSyncing) {
                                scope.launch {
                                    val updated = ZenkaiPluginManager.syncAllRepos(context)
                                    val extUpdates = ZenkaiPluginManager.checkInstalledExtensionUpdates(context)
                                    Toast.makeText(
                                        context,
                                        "Synced ${repos.size} repo(s) · $updated rule(s), $extUpdates update(s)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sync Repos",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = if (isSyncing) "Syncing" else "Sync",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp).zenkaiFocus(CircleShape)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MonoMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Monochrome Tab Switcher
            val tabs = listOf(
                "Plugins (${installedExtensions.size + plugins.size})",
                "Repos (${repos.size})",
                "Engine & Keys"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MonoSurface)
                    .border(0.7.dp, MonoBorderSubtle, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) Color.White else Color.Transparent)
                            .zenkaiFocus(shape = RoundedCornerShape(9.dp))
                            .clickable { selectedTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MonoObsidian else MonoMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (installedExtensions.isNotEmpty()) {
                            item {
                                Text(
                                    text = "INSTALLED EXTENSIONS (${installedExtensions.size})",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MonoMuted,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                            items(installedExtensions, key = { "${it.kind.name}:${it.id}" }) { ext ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MonoSurface)
                                        .border(1.dp, MonoBorder, RoundedCornerShape(14.dp))
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = ext.name,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (ext.enabled) Color.White else MonoMuted
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x18FFFFFF))
                                                        .border(0.6.dp, MonoBorderSubtle, RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "${ext.kind.badge} · v${ext.version}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MonoSilver
                                                    )
                                                }
                                                val displayTypes = ext.types.filter {
                                                    it !in setOf("no_stream", "subtitles_supported")
                                                }
                                                if (displayTypes.isNotEmpty()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(Color(0x10FFFFFF))
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = displayTypes.joinToString(" · "),
                                                            fontSize = 9.5.sp,
                                                            color = MonoMuted
                                                        )
                                                    }
                                                }
                                                // Metadata-only warning for Stremio addons without stream support
                                                if (ext.kind == com.nyyrox.aniverse.data.config.ExtensionKind.STREMIO_ADDON && ext.types.contains("no_stream")) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(Color(0x30FBBF24))
                                                            .border(0.6.dp, Color(0x40FBBF24), RoundedCornerShape(6.dp))
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = "⚠ Metadata only",
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFFFBBF24)
                                                        )
                                                    }
                                                }
                                            }
                                            if (ext.description.isNotBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = ext.description,
                                                    fontSize = 11.5.sp,
                                                    color = MonoMuted,
                                                    lineHeight = 15.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = ext.enabled,
                                            onCheckedChange = { checked ->
                                                ZenkaiPluginManager.setInstalledExtensionEnabled(context, ext.serverId, checked)
                                            },
                                            colors = monoSwitchColors
                                        )
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ext.sourceUrl.removePrefix("https://"),
                                            fontSize = 10.5.sp,
                                            color = MonoMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(if (ext.hasUpdate) Color.White else Color(0x18FFFFFF))
                                                    .clickable {
                                                        scope.launch {
                                                            val res = ZenkaiPluginManager.updateInstalledExtension(context, ext.serverId)
                                                            Toast.makeText(
                                                                context,
                                                                res.fold(
                                                                    onSuccess = { "Updated ${it.name} to v${it.version}" },
                                                                    onFailure = { it.message ?: "Update failed" }
                                                                ),
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.SystemUpdate,
                                                        contentDescription = "Update",
                                                        tint = if (ext.hasUpdate) MonoObsidian else MonoSilver,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = if (ext.hasUpdate) "Update v${ext.remoteVersion}" else "Refresh",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (ext.hasUpdate) MonoObsidian else MonoSilver
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(Color(0x18FFFFFF))
                                                    .clickable {
                                                        ZenkaiPluginManager.uninstallExtension(context, ext.serverId)
                                                        Toast.makeText(context, "Removed ${ext.name}", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove",
                                                    tint = MonoMuted,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "NATIVE & HYBRID EXTRACTORS (${plugins.size})",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MonoMuted,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(top = if (installedExtensions.isNotEmpty()) 6.dp else 0.dp, bottom = 2.dp)
                            )
                        }

                        items(plugins, key = { it.spec.id }) { state ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MonoSurface)
                                    .border(1.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = state.spec.name,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (state.enabled) Color.White else MonoMuted
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0x18FFFFFF))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = state.spec.category.label,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MonoSilver
                                                )
                                            }
                                            if (state.isTokenMissing) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x22FFFFFF))
                                                        .border(0.6.dp, MonoBorder, RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "Token Needed",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = state.spec.description,
                                            fontSize = 11.5.sp,
                                            color = MonoMuted,
                                            lineHeight = 15.sp
                                        )
                                    }
                                    Switch(
                                        checked = state.enabled,
                                        onCheckedChange = { checked ->
                                            ZenkaiPluginManager.setPluginEnabled(context, state.spec.id, checked)
                                        },
                                        colors = monoSwitchColors
                                    )
                                }

                                if (state.activeBaseUrl.isNotBlank() || state.spec.supportsFallbackSniffer) {
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (state.activeBaseUrl.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MonoRecessed)
                                                    .border(0.6.dp, MonoBorderSubtle, RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = state.activeBaseUrl.removePrefix("https://"),
                                                    fontSize = 10.5.sp,
                                                    color = MonoSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (state.customOverride != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.White)
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text("Custom Override", fontSize = 10.sp, color = MonoObsidian, fontWeight = FontWeight.Bold)
                                            }
                                        } else if (state.remoteOverride?.sourceRepo != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0x18FFFFFF))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = "Live: ${state.remoteOverride.sourceRepo}",
                                                    fontSize = 10.sp,
                                                    color = MonoSilver
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x14FFFFFF))
                                                .clickable { editingPlugin = state }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = "Hot-swap URL or CSS",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "Override Rule",
                                                    fontSize = 10.5.sp,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    var repoUrlInput by remember { mutableStateOf("") }
                    var repoNameInput by remember { mutableStateOf("") }
                    var isInstallingUrl by remember { mutableStateOf(false) }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MonoSurface)
                                    .border(1.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Add Stremio Addon, .cs3 / .js Plugin or Repo URL",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Paste an addon manifest URL, CloudStream .cs3 / .js plugin URL, or repo plugins.json.",
                                    fontSize = 11.5.sp,
                                    color = MonoMuted
                                )
                                OutlinedTextField(
                                    value = repoUrlInput,
                                    onValueChange = { repoUrlInput = it },
                                    label = { Text("Addon / .cs3 / .js / Repo URL") },
                                    placeholder = { Text("https://.../manifest.json, .cs3 or .js") },
                                    singleLine = true,
                                    colors = monoFieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = repoNameInput,
                                    onValueChange = { repoNameInput = it },
                                    label = { Text("Display Name (optional)") },
                                    singleLine = true,
                                    colors = monoFieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                var isImportingFile by remember { mutableStateOf(false) }
                                val localFileLauncher = rememberLauncherForActivityResult(
                                    contract = ActivityResultContracts.OpenDocument()
                                ) { uri ->
                                    if (uri != null) {
                                        isImportingFile = true
                                        scope.launch {
                                            val result = ZenkaiPluginManager.installFromLocalUri(context, uri, repoNameInput)
                                            isImportingFile = false
                                            Toast.makeText(
                                                context,
                                                result.fold(
                                                    onSuccess = {
                                                        repoNameInput = ""
                                                        it
                                                    },
                                                    onFailure = { it.message ?: "Failed to import file" }
                                                ),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                                Button(
                                    enabled = !isInstallingUrl && !isImportingFile,
                                    onClick = {
                                        isInstallingUrl = true
                                        scope.launch {
                                            val result = ZenkaiPluginManager.installFromUrl(context, repoUrlInput, repoNameInput)
                                            isInstallingUrl = false
                                            result.onSuccess { msg ->
                                                repoUrlInput = ""
                                                repoNameInput = ""
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Failed to install URL", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = MonoObsidian
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (isInstallingUrl) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MonoObsidian)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Installing...", fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add & Sync / Install", fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(
                                    enabled = !isInstallingUrl && !isImportingFile,
                                    onClick = { localFileLauncher.launch(arrayOf("*/*")) },
                                    border = BorderStroke(1.dp, MonoBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (isImportingFile) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Importing file...", fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import Local .cs3 / .js / .json File", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        items(repos, key = { it.id }) { repo ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MonoSurface)
                                    .border(1.dp, MonoBorderSubtle, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = repo.name,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = repo.url,
                                        fontSize = 11.sp,
                                        color = MonoMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val statusText = when {
                                        repo.lastError != null -> "Sync error: ${repo.lastError}"
                                        repo.lastSyncedAtMs > 0L -> "Synced · ${repo.discoveredCount} entries"
                                        else -> "Tap Sync to fetch latest rules"
                                    }
                                    Text(
                                        text = statusText,
                                        fontSize = 11.sp,
                                        color = if (repo.lastError != null) MonoSilver else Color.White
                                    )
                                }
                                if (!repo.isBuiltin) {
                                    IconButton(onClick = { ZenkaiPluginManager.removeCustomRepo(context, repo.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove Repo", tint = MonoMuted)
                                    }
                                }
                            }
                        }

                        if (externalEntries.isNotEmpty()) {
                            item {
                                Text(
                                    text = "REPO CATALOG (${externalEntries.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MonoMuted,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            // Search bar for filtering catalog entries
                            item {
                                OutlinedTextField(
                                    value = catalogSearchQuery,
                                    onValueChange = { catalogSearchQuery = it },
                                    placeholder = { Text("Filter ${externalEntries.size} repo entries...", fontSize = 12.sp) },
                                    singleLine = true,
                                    colors = monoFieldColors,
                                    modifier = Modifier.fillMaxWidth(),
                                    leadingIcon = { Icon(Icons.Default.Search, null, tint = MonoMuted, modifier = Modifier.size(16.dp)) },
                                    trailingIcon = {
                                        if (catalogSearchQuery.isNotBlank()) {
                                            IconButton(onClick = { catalogSearchQuery = "" }, modifier = Modifier.size(20.dp)) {
                                                Icon(Icons.Default.Close, null, tint = MonoMuted, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                )
                            }
                            val filteredEntries = filteredCatalogEntries
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "all" to "All (${externalEntries.size})",
                                        "ready" to "Runnable / Mapped",
                                        "active" to "Active"
                                    ).forEach { (modeId, label) ->
                                        val active = catalogFilterMode == modeId
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) Color.White else Color(0x18FFFFFF))
                                                .border(0.6.dp, if (active) Color.White else MonoBorderSubtle, RoundedCornerShape(8.dp))
                                                .clickable { catalogFilterMode = modeId }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (active) MonoObsidian else MonoSilver
                                            )
                                        }
                                    }
                                }
                            }
                            items(filteredEntries, key = { "${it.repoName}:${it.internalName}:${it.name}:${it.downloadUrl}" }) { ext ->
                                val alreadyInstalled = isCatalogEntryInstalled(ext, installedExtensions)
                                val canStandaloneInstall = ext.pluginKind != null ||
                                    ext.downloadUrl.endsWith(".cs3", true) ||
                                    ext.downloadUrl.endsWith(".js", true) ||
                                    ext.downloadUrl.endsWith("/manifest.json", true)
                                val isHighlighted = alreadyInstalled
                                var isInstallingItem by remember(ext.downloadUrl, ext.internalName) { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isHighlighted) Color(0x20FFFFFF) else MonoSurface)
                                        .border(
                                            if (isHighlighted) 1.dp else 0.7.dp,
                                            if (isHighlighted) Color.White else MonoBorderSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (alreadyInstalled) {
                                                Toast.makeText(context, "${ext.name} is already installed in Plugins tab", Toast.LENGTH_SHORT).show()
                                            } else if (ext.mappedBuiltinId != null) {
                                                val curEnabled = ZenkaiPluginManager.isPluginEnabled(ext.mappedBuiltinId)
                                                ZenkaiPluginManager.setPluginEnabled(context, ext.mappedBuiltinId, !curEnabled)
                                                Toast.makeText(
                                                    context,
                                                    "${ext.name} (pre-installed ${ext.mappedBuiltinId}) ${if (!curEnabled) "enabled" else "disabled"}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else if (canStandaloneInstall && !isInstallingItem) {
                                                isInstallingItem = true
                                                scope.launch {
                                                    val res = ZenkaiPluginManager.installCatalogEntry(context, ext)
                                                    isInstallingItem = false
                                                    Toast.makeText(
                                                        context,
                                                        res.fold(
                                                            onSuccess = { "Installed ${it.name} (${it.kind.badge})" },
                                                            onFailure = { it.message ?: "Install failed" }
                                                        ),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    "${ext.name} has an unsupported format; only .cs3, .js & Stremio addons can run.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "${ext.name} (v${ext.versionText})",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        if (ext.description.isNotBlank()) {
                                            Text(
                                                text = ext.description,
                                                fontSize = 11.sp,
                                                color = MonoMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val typeHint = ext.tvTypes.takeIf { it.isNotEmpty() }?.joinToString("/")
                                        Text(
                                            text = buildString {
                                                append(ext.repoName)
                                                if (ext.mappedBuiltinId != null) append(" · Pre-installed (${ext.mappedBuiltinId})")
                                                else if (ext.pluginKind != null) append(" · ${ext.pluginKind.badge}")
                                                if (!typeHint.isNullOrBlank()) append(" · $typeHint")
                                            },
                                            fontSize = 10.5.sp,
                                            color = MonoSilver
                                        )
                                    }
                                    when {
                                        isInstallingItem -> {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        }
                                        alreadyInstalled -> {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0x30FFFFFF))
                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                    Text("Installed", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                }
                                            }
                                        }
                                        ext.mappedBuiltinId != null -> {
                                            val builtinEnabled = plugins.firstOrNull { it.spec.id == ext.mappedBuiltinId }?.enabled ?: true
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (builtinEnabled) Color.White else Color(0x30FFFFFF))
                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    if (builtinEnabled) "Pre-installed" else "Enable",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (builtinEnabled) MonoObsidian else Color.White
                                                )
                                            }
                                        }
                                        canStandaloneInstall -> {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.White)
                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Default.Download, null, tint = MonoObsidian, modifier = Modifier.size(12.dp))
                                                    Text("Install", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MonoObsidian)
                                                }
                                            }
                                        }
                                        else -> {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0x18FFFFFF))
                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    "Unsupported",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MonoMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    var multiApiInput by remember(multiDecryptApiBase) { mutableStateOf(multiDecryptApiBase) }
                    var showboxInput by remember(showboxToken) { mutableStateOf(showboxToken) }
                    var wyzieInput by remember(wyzieSubsKey) { mutableStateOf(wyzieSubsKey) }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MonoSurface)
                                    .border(1.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Extraction Engine", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("Fast Direct Extraction First", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                        Text(
                                            "Tries fast direct stream links first before falling back to in-app web loading.",
                                            fontSize = 11.5.sp,
                                            color = MonoMuted
                                        )
                                    }
                                    Switch(
                                        checked = directDecryptFirst,
                                        onCheckedChange = { ZenkaiPluginManager.setDirectDecryptFirst(context, it) },
                                        colors = monoSwitchColors
                                    )
                                }
                                HorizontalDivider(color = MonoBorderSubtle)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("Keep All Working Mirrors", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                        Text(
                                            "Keeps extra stream mirrors active even when a host skips quick link checks.",
                                            fontSize = 11.5.sp,
                                            color = MonoMuted
                                        )
                                    }
                                    Switch(
                                        checked = unverifiedCdnFallback,
                                        onCheckedChange = { ZenkaiPluginManager.setUnverifiedCdnFallback(context, it) },
                                        colors = monoSwitchColors
                                    )
                                }
                                HorizontalDivider(color = MonoBorderSubtle)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("DNS-over-HTTPS (Cloudflare & Quad9)", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                        Text(
                                            "Bypasses ISP DNS blocks on streaming mirrors and .cs3 extractors.",
                                            fontSize = 11.5.sp,
                                            color = MonoMuted
                                        )
                                    }
                                    Switch(
                                        checked = dohEnabled,
                                        onCheckedChange = { ZenkaiPluginManager.setDohEnabled(context, it) },
                                        colors = monoSwitchColors
                                    )
                                }
                                HorizontalDivider(color = MonoBorderSubtle)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("Worker Proxy Fallback", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                        Text(
                                            "Retries direct HTTP fetches via Zenkai Cloudflare edge proxy if blocked.",
                                            fontSize = 11.5.sp,
                                            color = MonoMuted
                                        )
                                    }
                                    Switch(
                                        checked = workerProxyFallback,
                                        onCheckedChange = { ZenkaiPluginManager.setWorkerProxyFallback(context, it) },
                                        colors = monoSwitchColors
                                    )
                                }
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MonoSurface)
                                    .border(1.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("API Endpoints & Tokens", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                OutlinedTextField(
                                    value = multiApiInput,
                                    onValueChange = { multiApiInput = it },
                                    label = { Text("MultiDecrypt API Base") },
                                    singleLine = true,
                                    colors = monoFieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = wyzieInput,
                                    onValueChange = { wyzieInput = it },
                                    label = { Text("WyzieSubs API Key (optional)") },
                                    singleLine = true,
                                    colors = monoFieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = showboxInput,
                                    onValueChange = { showboxInput = it },
                                    label = { Text("ShowBox / FebBox ui Cookie (optional 4K)") },
                                    singleLine = true,
                                    colors = monoFieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        ZenkaiPluginManager.setMultiDecryptApiBase(context, multiApiInput)
                                        ZenkaiPluginManager.setWyzieSubsKey(context, wyzieInput)
                                        ZenkaiPluginManager.setShowboxToken(context, showboxInput)
                                        Toast.makeText(context, "Plugin engine & keys saved", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = MonoObsidian
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save Engine Settings", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingPlugin?.let { state ->
        val eff = state.effectiveRule
        var baseUrl by remember(state.spec.id) { mutableStateOf(eff.baseUrl.orEmpty()) }
        var searchPath by remember(state.spec.id) { mutableStateOf(eff.searchPath.orEmpty()) }
        var articleSel by remember(state.spec.id) { mutableStateOf(eff.articleSelector.orEmpty()) }
        var linkSel by remember(state.spec.id) { mutableStateOf(eff.linkSelector.orEmpty()) }

        AlertDialog(
            onDismissRequest = { editingPlugin = null },
            containerColor = MonoSurface,
            title = { Text("Hot-Swap ${state.spec.name}", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base Domain URL") },
                        singleLine = true,
                        colors = monoFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = searchPath,
                        onValueChange = { searchPath = it },
                        label = { Text("Search Path") },
                        singleLine = true,
                        colors = monoFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = articleSel,
                        onValueChange = { articleSel = it },
                        label = { Text("Article / Title CSS Selector") },
                        singleLine = true,
                        colors = monoFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkSel,
                        onValueChange = { linkSel = it },
                        label = { Text("Link CSS Selector") },
                        singleLine = true,
                        colors = monoFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ZenkaiPluginManager.saveCustomRuleOverride(
                            context,
                            state.spec.id,
                            PluginRuleOverride(
                                baseUrl = baseUrl.trim().takeIf { it.startsWith("http") },
                                searchPath = searchPath.trim().takeIf { it.isNotBlank() },
                                articleSelector = articleSel.trim().takeIf { it.isNotBlank() },
                                linkSelector = linkSel.trim().takeIf { it.isNotBlank() },
                                sourceRepo = "Custom"
                            )
                        )
                        editingPlugin = null
                        Toast.makeText(context, "Saved hot-swap rule for ${state.spec.name}", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = MonoObsidian
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        border = BorderStroke(1.dp, MonoBorder),
                        onClick = {
                            ZenkaiPluginManager.saveCustomRuleOverride(context, state.spec.id, null)
                            editingPlugin = null
                            Toast.makeText(context, "Reset ${state.spec.name} to default/repo rule", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Reset", color = MonoMuted)
                    }
                    TextButton(onClick = { editingPlugin = null }) {
                        Text("Cancel", color = MonoMuted)
                    }
                }
            }
        )
    }
}
