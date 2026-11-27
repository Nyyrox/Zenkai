package com.nyyrox.aniverse.ui.components

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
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
import com.nyyrox.aniverse.data.config.PluginCategory
import com.nyyrox.aniverse.data.config.PluginRuleOverride
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.config.ZenkaiPluginState
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginsSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalAppColors.current

    val plugins by ZenkaiPluginManager.plugins.collectAsState()
    val repos by ZenkaiPluginManager.repos.collectAsState()
    val externalEntries by ZenkaiPluginManager.externalEntries.collectAsState()
    val isSyncing by ZenkaiPluginManager.isSyncing.collectAsState()
    val directDecryptFirst by ZenkaiPluginManager.directDecryptFirst.collectAsState()
    val unverifiedCdnFallback by ZenkaiPluginManager.unverifiedCdnFallback.collectAsState()
    val multiDecryptApiBase by ZenkaiPluginManager.multiDecryptApiBase.collectAsState()
    val showboxToken by ZenkaiPluginManager.showboxToken.collectAsState()
    val wyzieSubsKey by ZenkaiPluginManager.wyzieSubsKey.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingPlugin by remember { mutableStateOf<ZenkaiPluginState?>(null) }

    LaunchedEffect(Unit) {
        ZenkaiPluginManager.init(context)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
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
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${plugins.count { it.enabled }}/${plugins.size} active · ${repos.size} repos",
                        fontSize = 12.sp,
                        color = colors.textMuted
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.brand.copy(alpha = 0.16f))
                            .clickable(enabled = !isSyncing) {
                                scope.launch {
                                    val updated = ZenkaiPluginManager.syncAllRepos(context)
                                    Toast.makeText(
                                        context,
                                        "Synced ${repos.size} repo(s) · $updated live rules",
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
                                color = colors.brand
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sync Repos",
                                tint = colors.brand,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = if (isSyncing) "Syncing" else "Sync",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.brand
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = colors.textMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Tab switcher
            val tabs = listOf(
                "Plugins (${plugins.size})",
                "Repos (${repos.size})",
                "Engine & Keys"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) colors.accent else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) colors.onAccent else colors.textMuted,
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
                        items(plugins, key = { it.spec.id }) { state ->
                            val badgeColor = when (state.spec.category) {
                                PluginCategory.DIRECT_EXTRACTOR -> Color(0xFF22C55E)
                                PluginCategory.STREAM_API -> Color(0xFF3B82F6)
                                PluginCategory.EMBED_DECRYPTOR -> Color(0xFFA855F7)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceElevated.copy(alpha = 0.72f))
                                    .border(1.dp, colors.glass.border, RoundedCornerShape(14.dp))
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
                                                color = if (state.enabled) colors.textPrimary else colors.textMuted
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(badgeColor.copy(alpha = 0.16f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = state.spec.category.label,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = badgeColor
                                                )
                                            }
                                            if (state.isTokenMissing) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x33F59E0B))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "Token Needed",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFFF59E0B)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = state.spec.description,
                                            fontSize = 11.5.sp,
                                            color = colors.textMuted,
                                            lineHeight = 15.sp
                                        )
                                    }
                                    Switch(
                                        checked = state.enabled,
                                        onCheckedChange = { checked ->
                                            ZenkaiPluginManager.setPluginEnabled(context, state.spec.id, checked)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.onAccent,
                                            checkedTrackColor = colors.brand
                                        )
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
                                                    .background(colors.bg.copy(alpha = 0.55f))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = state.activeBaseUrl.removePrefix("https://"),
                                                    fontSize = 10.5.sp,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (state.customOverride != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(colors.brand.copy(alpha = 0.16f))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text("Custom Override", fontSize = 10.sp, color = colors.brand, fontWeight = FontWeight.SemiBold)
                                            }
                                        } else if (state.remoteOverride?.sourceRepo != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0x1E22C55E))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = "Live: ${state.remoteOverride.sourceRepo}",
                                                    fontSize = 10.sp,
                                                    color = Color(0xFF22C55E)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.glass.tint)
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
                                                    tint = colors.textPrimary,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "Override Rule",
                                                    fontSize = 10.5.sp,
                                                    color = colors.textPrimary,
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

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceElevated.copy(alpha = 0.72f))
                                    .border(1.dp, colors.glass.border, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Add CloudStream Repo / Override JSON",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Paste a CloudStream plugins.json repo URL or a hot-swappable Zenkai domain/selector manifest.",
                                    fontSize = 11.5.sp,
                                    color = colors.textMuted
                                )
                                OutlinedTextField(
                                    value = repoUrlInput,
                                    onValueChange = { repoUrlInput = it },
                                    label = { Text("Repository JSON URL") },
                                    placeholder = { Text("https://.../plugins.json") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = repoNameInput,
                                    onValueChange = { repoNameInput = it },
                                    label = { Text("Display Name (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        if (ZenkaiPluginManager.addCustomRepo(context, repoUrlInput, repoNameInput)) {
                                            repoUrlInput = ""
                                            repoNameInput = ""
                                            scope.launch {
                                                val applied = ZenkaiPluginManager.syncAllRepos(context)
                                                Toast.makeText(context, "Repo added & synced ($applied rules)", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            Toast.makeText(context, "Enter a valid http(s) JSON URL", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add & Sync Repository", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        items(repos, key = { it.id }) { repo ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceElevated.copy(alpha = 0.65f))
                                    .border(1.dp, colors.glass.border, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = repo.name,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = repo.url,
                                        fontSize = 11.sp,
                                        color = colors.textMuted,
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
                                        color = if (repo.lastError != null) colors.error else Color(0xFF22C55E)
                                    )
                                }
                                if (!repo.isBuiltin) {
                                    IconButton(onClick = { ZenkaiPluginManager.removeCustomRepo(context, repo.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove Repo", tint = colors.textMuted)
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
                                    color = colors.textMuted,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            items(externalEntries.take(40), key = { "${it.repoName}:${it.internalName}:${it.name}" }) { ext ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.glass.tint)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ext.name} (v${ext.version})",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        if (ext.description.isNotBlank()) {
                                            Text(
                                                text = ext.description,
                                                fontSize = 11.sp,
                                                color = colors.textMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = ext.repoName + if (ext.mappedBuiltinId != null) " · Linked to ${ext.mappedBuiltinId}" else "",
                                            fontSize = 10.5.sp,
                                            color = if (ext.mappedBuiltinId != null) Color(0xFF22C55E) else colors.textSecondary
                                        )
                                    }
                                    if (ext.mappedBuiltinId != null) {
                                        Icon(Icons.Default.Check, null, tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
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
                                    .background(colors.surfaceElevated.copy(alpha = 0.72f))
                                    .border(1.dp, colors.glass.border, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Extraction Engine", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("Direct HTTP / AES Decrypt First", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        Text(
                                            "Runs pure HTTP/AES extraction on VidLink, VidFast, VidCore & VidZee first, falling back to WebView StreamSniffer if needed.",
                                            fontSize = 11.5.sp,
                                            color = colors.textMuted
                                        )
                                    }
                                    Switch(
                                        checked = directDecryptFirst,
                                        onCheckedChange = { ZenkaiPluginManager.setDirectDecryptFirst(context, it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.brand)
                                    )
                                }
                                HorizontalDivider(color = colors.glass.border)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("Expose Picky CDNs Without Range", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        Text(
                                            "Keeps mirrors that reject partial bytes=0-63 probes instead of dropping them, matching CloudStream mirror exposure.",
                                            fontSize = 11.5.sp,
                                            color = colors.textMuted
                                        )
                                    }
                                    Switch(
                                        checked = unverifiedCdnFallback,
                                        onCheckedChange = { ZenkaiPluginManager.setUnverifiedCdnFallback(context, it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.brand)
                                    )
                                }
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceElevated.copy(alpha = 0.72f))
                                    .border(1.dp, colors.glass.border, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("API Endpoints & Tokens", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                OutlinedTextField(
                                    value = multiApiInput,
                                    onValueChange = { multiApiInput = it },
                                    label = { Text("MultiDecrypt API Base") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = wyzieInput,
                                    onValueChange = { wyzieInput = it },
                                    label = { Text("WyzieSubs API Key (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = showboxInput,
                                    onValueChange = { showboxInput = it },
                                    label = { Text("ShowBox / FebBox ui Cookie (optional 4K)") },
                                    singleLine = true,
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
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save Engine Settings", fontWeight = FontWeight.SemiBold)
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
            containerColor = colors.surface,
            title = { Text("Hot-Swap ${state.spec.name}", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base Domain URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = searchPath,
                        onValueChange = { searchPath = it },
                        label = { Text("Search Path") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = articleSel,
                        onValueChange = { articleSel = it },
                        label = { Text("Article / Title CSS Selector") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkSel,
                        onValueChange = { linkSel = it },
                        label = { Text("Link CSS Selector") },
                        singleLine = true,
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
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            ZenkaiPluginManager.saveCustomRuleOverride(context, state.spec.id, null)
                            editingPlugin = null
                            Toast.makeText(context, "Reset ${state.spec.name} to default/repo rule", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Reset", color = colors.textMuted)
                    }
                    TextButton(onClick = { editingPlugin = null }) {
                        Text("Cancel", color = colors.textMuted)
                    }
                }
            }
        )
    }
}
