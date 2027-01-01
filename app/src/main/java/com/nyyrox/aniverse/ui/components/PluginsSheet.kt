package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.nyyrox.aniverse.util.UserPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.config.CommunityDirectoryRepo
import com.nyyrox.aniverse.data.config.ExtensionKind
import com.nyyrox.aniverse.data.config.ExternalRepoPluginEntry
import com.nyyrox.aniverse.data.config.InstalledExtensionPlugin
import com.nyyrox.aniverse.data.config.PluginRepoSource
import com.nyyrox.aniverse.data.config.PluginRuleOverride
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.config.ZenkaiPluginState
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import kotlinx.coroutines.launch
import java.util.Locale

private val MonoObsidian = Color(0xFF070709)
private val MonoSurface = Color(0xFF101014)
private val MonoRecessed = Color(0xFF16161C)
private val MonoHairline = Color(0x18FFFFFF)
private val MonoTextPrimary = Color(0xFFF4F4F7)
private val MonoTextSecondary = Color(0xFFA0A0AC)
private val MonoTextMuted = Color(0xFF6A6A76)
private val SheetBrand: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.brand

private val SheetOnBrand: Color
    @Composable
    @ReadOnlyComposable
    get() = contrastOnAccent(SheetBrand)

private val SheetBrandSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = SheetBrand.copy(alpha = 0.16f)

private val SheetBrandMuted: Color
    @Composable
    @ReadOnlyComposable
    get() = SheetBrand.copy(alpha = 0.42f)

internal fun isCatalogEntryInstalled(
    ext: ExternalRepoPluginEntry,
    installed: List<InstalledExtensionPlugin>
): Boolean = findInstalledMatch(ext, installed) != null

internal fun findInstalledMatch(
    ext: ExternalRepoPluginEntry,
    installed: List<InstalledExtensionPlugin>
): InstalledExtensionPlugin? {
    val normInternal = ext.internalName.lowercase().replace(Regex("""[^a-z0-9_]+"""), "_").trim('_')
    val dl = ext.downloadUrl.trim()
    return installed.firstOrNull { item ->
        val kindMatches = ext.pluginKind == null || item.kind == ext.pluginKind
        val urlMatches = dl.isNotBlank() && (item.sourceUrl.equals(dl, ignoreCase = true) || item.manifestUrl.equals(dl, ignoreCase = true))
        val idMatches = normInternal.isNotBlank() && item.id.equals(normInternal, ignoreCase = true)
        kindMatches && (urlMatches || idMatches)
    }
}

private fun repoOwnsEntry(repo: PluginRepoSource, entry: ExternalRepoPluginEntry): Boolean {
    if (entry.repoName.equals(repo.name, ignoreCase = true)) return true
    if (entry.repoName.startsWith("${repo.name} > ", ignoreCase = true)) return true
    if (repo.url.isNotBlank() && entry.repoUrl.equals(repo.url, ignoreCase = true)) return true
    return false
}

private fun categoryTagsForEntry(tvTypes: List<String>): Set<String> {
    if (tvTypes.isEmpty()) return setOf("Movies", "TV Series")
    val out = linkedSetOf<String>()
    tvTypes.forEach { raw ->
        when (raw.trim().lowercase(Locale.US)) {
            "movie", "movies", "film" -> out += "Movies"
            "animemovie", "animemovies" -> {
                out += "Anime"
                out += "Movies"
            }
            "tvseries", "tv", "series", "show" -> out += "TV Series"
            "anime", "ova", "donghua" -> out += "Anime"
            "live", "livetv", "iptv", "channel" -> out += "Live TV"
            "torrent", "torrents" -> out += "Torrents"
            "manga", "manhwa", "manhua" -> out += "Manga"
            "novel", "novels", "lightnovel" -> out += "Novels"
            "asiandrama" -> out += "Asian Dramas"
            "cartoon" -> out += "Cartoons"
            "documentary" -> out += "Documentaries"
        }
    }
    return out.ifEmpty { setOf("Movies", "TV Series") }
}

private sealed interface PluginDetailTarget {
    data class Catalog(val entry: ExternalRepoPluginEntry) : PluginDetailTarget
    data class Installed(val ext: InstalledExtensionPlugin) : PluginDetailTarget
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginsSheet(
    onDismiss: () -> Unit,
    onBrowseExtension: ((InstalledExtensionPlugin) -> Unit)? = null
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

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Repositories, 1 = Installed, 2 = Engine
    var openedRepo by remember { mutableStateOf<PluginRepoSource?>(null) }
    var showAddRepoSheet by remember { mutableStateOf(false) }
    var showExtensionsGuide by remember { mutableStateOf(false) }
    var showMirrorsExpanded by remember { mutableStateOf(false) }
    var showRepoWarning by remember { mutableStateOf<PluginRepoSource?>(null) }
    var inspectedDetail by remember { mutableStateOf<PluginDetailTarget?>(null) }
    var editingPlugin by remember { mutableStateOf<ZenkaiPluginState?>(null) }
    var installingUrls by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(Unit) {
        ZenkaiPluginManager.init(context)
    }

    val crimsonSwitchColors = SwitchDefaults.colors(
        checkedThumbColor = SheetOnBrand,
        checkedTrackColor = SheetBrand,
        checkedBorderColor = SheetBrand,
        uncheckedThumbColor = MonoTextSecondary,
        uncheckedTrackColor = MonoRecessed,
        uncheckedBorderColor = MonoHairline
    )

    val pluginRepos = remember(repos) { repos.filter { it.kind != "csx_urls" } }
    val urlMirrorRepos = remember(repos) { repos.filter { it.kind == "csx_urls" } }

    fun installEntry(entry: ExternalRepoPluginEntry) {
        val key = entry.downloadUrl.ifBlank { entry.internalName }
        if (key in installingUrls) return
        installingUrls = installingUrls + key
        scope.launch {
            val res = ZenkaiPluginManager.installCatalogEntry(context, entry)
            installingUrls = installingUrls - key
            Toast.makeText(
                context,
                res.fold(
                    onSuccess = { "Installed ${it.name}" },
                    onFailure = { it.message ?: "Install failed" }
                ),
                if (res.isFailure) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
        }
    }

    val mainSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = mainSheetState,
        containerColor = MonoObsidian,
        contentColor = MonoTextPrimary,
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0) },
        dragHandle = null
    ) {
        Crossfade(
            targetState = openedRepo,
            label = "plugins_root_or_repo",
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
        ) { activeRepo ->
            if (activeRepo != null) {
                RepositoryPluginsBrowser(
                    repo = activeRepo,
                    entries = externalEntries.filter { repoOwnsEntry(activeRepo, it) },
                    installedExtensions = installedExtensions,
                    plugins = plugins,
                    installingUrls = installingUrls,
                    isSyncing = isSyncing,
                    onBack = { openedRepo = null },
                    onRefresh = {
                        scope.launch {
                            ZenkaiPluginManager.syncAllRepos(context)
                        }
                    },
                    onInstallEntry = { installEntry(it) },
                    onUninstallExtension = { serverId, name ->
                        ZenkaiPluginManager.uninstallExtension(context, serverId)
                        Toast.makeText(context, "Removed $name", Toast.LENGTH_SHORT).show()
                    },
                    onToggleBuiltin = { builtinId ->
                        val next = !ZenkaiPluginManager.isPluginEnabled(builtinId)
                        ZenkaiPluginManager.setPluginEnabled(context, builtinId, next)
                    },
                    onOpenDetails = { inspectedDetail = PluginDetailTarget.Catalog(it) }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Extensions",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = MonoTextPrimary
                            )
                            Text(
                                text = "${installedExtensions.size} installed · ${plugins.count { it.enabled }} built-in · ${pluginRepos.size} repos",
                                fontSize = 12.sp,
                                color = MonoTextMuted
                            )
                        }
                        IconButton(
                            enabled = !isSyncing,
                            onClick = {
                                scope.launch {
                                    val updated = ZenkaiPluginManager.syncAllRepos(context)
                                    val extUpdates = ZenkaiPluginManager.checkInstalledExtensionUpdates(context)
                                    val autoUpdated = if (ZenkaiPluginManager.isAutoUpdateExtensionsEnabled(context) && extUpdates > 0) {
                                        ZenkaiPluginManager.autoUpdateExtensionsIfNeeded(context)
                                    } else 0
                                    Toast.makeText(
                                        context,
                                        if (autoUpdated > 0) {
                                            "Synced repositories · $autoUpdated extension(s) auto-updated"
                                        } else {
                                            "Synced repositories · $updated rule(s), $extUpdates update(s)"
                                        },
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = SheetBrand
                                )
                            } else {
                                Icon(Icons.Default.Refresh, "Sync Repositories", tint = MonoTextPrimary)
                            }
                        }
                        IconButton(onClick = { showExtensionsGuide = true }) {
                            Icon(Icons.Outlined.Info, "Extensions Guide", tint = MonoTextSecondary)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, "Close", tint = MonoTextSecondary)
                        }
                    }

                    val mangaInstalled = remember(installedExtensions) {
                        installedExtensions.filter { it.kind == ExtensionKind.JS_MANGA_PLUGIN }
                    }
                    val novelInstalled = remember(installedExtensions) {
                        installedExtensions.filter { it.kind == ExtensionKind.JS_NOVEL_PLUGIN }
                    }
                    val videoInstalled = remember(installedExtensions) {
                        installedExtensions.filter {
                            it.kind != ExtensionKind.JS_MANGA_PLUGIN && it.kind != ExtensionKind.JS_NOVEL_PLUGIN
                        }
                    }

                    // Minimalist underlined monochrome + crimson tabs
                    val tabs = listOf(
                        "Repos",
                        "Video (${videoInstalled.size})",
                        "Manga (${mangaInstalled.size})",
                        "Novel (${novelInstalled.size})",
                        "Engine"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            val active = selectedTab == idx
                            Column(
                                modifier = Modifier
                                    .zenkaiFocus(shape = RoundedCornerShape(6.dp))
                                    .mochyPress { selectedTab = idx }
                                    .padding(top = 8.dp, bottom = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MonoTextPrimary else MonoTextMuted
                                )
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (active) 28.dp else 0.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(if (active) SheetBrand else Color.Transparent)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MonoHairline, thickness = 0.7.dp)

                    var autoUpdateExtensions by remember {
                        mutableStateOf(ZenkaiPluginManager.isAutoUpdateExtensionsEnabled(context))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !autoUpdateExtensions
                                autoUpdateExtensions = next
                                ZenkaiPluginManager.setAutoUpdateExtensionsEnabled(context, next)
                            }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Auto-update extensions",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MonoTextPrimary
                            )
                            Text(
                                text = "Automatically update installed extensions when syncing",
                                fontSize = 11.sp,
                                color = MonoTextMuted
                            )
                        }
                        Switch(
                            checked = autoUpdateExtensions,
                            onCheckedChange = { next ->
                                autoUpdateExtensions = next
                                ZenkaiPluginManager.setAutoUpdateExtensionsEnabled(context, next)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = Color.White,
                                uncheckedThumbColor = MonoTextMuted,
                                uncheckedTrackColor = Color(0xFF1A1A1F)
                            )
                        )
                    }
                    HorizontalDivider(color = MonoHairline, thickness = 0.7.dp)

                    when (selectedTab) {
                        0 -> {
                            val mangaNovelCuratedUrls = remember {
                                ZenkaiPluginManager.curatedReposCatalog
                                    .filter { "Manga" in it.categories || "Novel" in it.categories }
                                    .map { it.url.trim().lowercase() }
                                    .toSet()
                            }
                            val videoRepos = remember(pluginRepos, externalEntries) {
                                pluginRepos.filter { repo ->
                                    val urlNorm = repo.url.trim().lowercase()
                                    if (urlNorm in mangaNovelCuratedUrls) return@filter false
                                    val entries = externalEntries.filter { repoOwnsEntry(repo, it) }
                                    if (entries.isNotEmpty() && entries.all {
                                            it.pluginKind == ExtensionKind.JS_MANGA_PLUGIN ||
                                                it.pluginKind == ExtensionKind.JS_NOVEL_PLUGIN
                                        }
                                    ) {
                                        return@filter false
                                    }
                                    true
                                }
                            }
                            RepositoriesOverviewTab(
                                modifier = Modifier.weight(1f),
                                pluginRepos = videoRepos,
                                urlMirrorRepos = urlMirrorRepos,
                                showMirrorsExpanded = showMirrorsExpanded,
                                externalEntries = externalEntries,
                                installedExtensions = videoInstalled,
                                onToggleMirrors = { showMirrorsExpanded = !showMirrorsExpanded },
                                onOpenRepo = { repo ->
                                    if (repo.isBuiltin) {
                                        openedRepo = repo
                                    } else {
                                        showRepoWarning = repo
                                    }
                                },
                                onDeleteRepo = { repo ->
                                    ZenkaiPluginManager.removeCustomRepo(context, repo.id)
                                    Toast.makeText(context, "Removed ${repo.name}", Toast.LENGTH_SHORT).show()
                                },
                                onAddRepoClick = { showAddRepoSheet = true },
                                onLocalImportSuccess = { msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            )
                        }

                        1 -> {
                            InstalledAndBuiltinTab(
                                modifier = Modifier.weight(1f),
                                installedExtensions = videoInstalled,
                                builtinPlugins = plugins,
                                switchColors = crimsonSwitchColors,
                                onToggleInstalled = { serverId, checked ->
                                    ZenkaiPluginManager.setInstalledExtensionEnabled(context, serverId, checked)
                                },
                                onInspectInstalled = { ext ->
                                    inspectedDetail = PluginDetailTarget.Installed(ext)
                                },
                                onBrowseInstalled = onBrowseExtension?.let { cb ->
                                    { ext ->
                                        onDismiss()
                                        cb(ext)
                                    }
                                },
                                onToggleBuiltin = { id, checked ->
                                    ZenkaiPluginManager.setPluginEnabled(context, id, checked)
                                },
                                onEditBuiltin = { editingPlugin = it }
                            )
                        }

                        2 -> {
                            KindExtensionsTab(
                                modifier = Modifier.weight(1f),
                                kindLabel = "Manga",
                                targetKind = ExtensionKind.JS_MANGA_PLUGIN,
                                installedExtensions = mangaInstalled,
                                allRepos = pluginRepos,
                                externalEntries = externalEntries,
                                installingUrls = installingUrls,
                                switchColors = crimsonSwitchColors,
                                onToggleInstalled = { serverId, checked ->
                                    ZenkaiPluginManager.setInstalledExtensionEnabled(context, serverId, checked)
                                },
                                onInspectInstalled = { ext ->
                                    inspectedDetail = PluginDetailTarget.Installed(ext)
                                },
                                onBrowseInstalled = onBrowseExtension?.let { cb ->
                                    { ext ->
                                        onDismiss()
                                        cb(ext)
                                    }
                                },
                                onInstallEntry = { installEntry(it) },
                                onOpenRepo = { repo ->
                                    if (repo.isBuiltin) openedRepo = repo else showRepoWarning = repo
                                },
                                onDeleteRepo = { repo ->
                                    ZenkaiPluginManager.removeCustomRepo(context, repo.id)
                                    Toast.makeText(context, "Removed ${repo.name}", Toast.LENGTH_SHORT).show()
                                },
                                onAddRepoClick = { showAddRepoSheet = true }
                            )
                        }

                        3 -> {
                            KindExtensionsTab(
                                modifier = Modifier.weight(1f),
                                kindLabel = "Novel",
                                targetKind = ExtensionKind.JS_NOVEL_PLUGIN,
                                installedExtensions = novelInstalled,
                                allRepos = pluginRepos,
                                externalEntries = externalEntries,
                                installingUrls = installingUrls,
                                switchColors = crimsonSwitchColors,
                                onToggleInstalled = { serverId, checked ->
                                    ZenkaiPluginManager.setInstalledExtensionEnabled(context, serverId, checked)
                                },
                                onInspectInstalled = { ext ->
                                    inspectedDetail = PluginDetailTarget.Installed(ext)
                                },
                                onBrowseInstalled = onBrowseExtension?.let { cb ->
                                    { ext ->
                                        onDismiss()
                                        cb(ext)
                                    }
                                },
                                onInstallEntry = { installEntry(it) },
                                onOpenRepo = { repo ->
                                    if (repo.isBuiltin) openedRepo = repo else showRepoWarning = repo
                                },
                                onDeleteRepo = { repo ->
                                    ZenkaiPluginManager.removeCustomRepo(context, repo.id)
                                    Toast.makeText(context, "Removed ${repo.name}", Toast.LENGTH_SHORT).show()
                                },
                                onAddRepoClick = { showAddRepoSheet = true }
                            )
                        }

                        else -> {
                            EngineAndKeysTab(
                                modifier = Modifier.weight(1f),
                                directDecryptFirst = directDecryptFirst,
                                unverifiedCdnFallback = unverifiedCdnFallback,
                                dohEnabled = dohEnabled,
                                workerProxyFallback = workerProxyFallback,
                                multiDecryptApiBase = multiDecryptApiBase,
                                showboxToken = showboxToken,
                                wyzieSubsKey = wyzieSubsKey,
                                switchColors = crimsonSwitchColors
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExtensionsGuide) {
        ExtensionsGuideSheet(onDismiss = { showExtensionsGuide = false })
    }

    showRepoWarning?.let { repo ->
        AlertDialog(
            onDismissRequest = { showRepoWarning = null },
            containerColor = MonoSurface,
            title = { Text(repo.name, color = MonoTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Third-party repositories are community-maintained and external to Zenkai. Only open repositories you trust.",
                    color = MonoTextSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = repo
                        showRepoWarning = null
                        openedRepo = target
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SheetBrand, contentColor = SheetOnBrand),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Open repository", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRepoWarning = null }) {
                    Text("Dismiss", color = MonoTextSecondary)
                }
            }
        )
    }

    if (showAddRepoSheet) {
        AddRepositoryModalSheet(
            onDismiss = { showAddRepoSheet = false },
            onRepoAdded = { addedRepo ->
                showAddRepoSheet = false
                openedRepo = addedRepo
            },
            onDirectInstalled = { msg ->
                showAddRepoSheet = false
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    inspectedDetail?.let { target ->
        PluginDetailsBottomSheet(
            target = target,
            installedExtensions = installedExtensions,
            builtinPlugins = plugins,
            installingUrls = installingUrls,
            switchColors = crimsonSwitchColors,
            onDismiss = { inspectedDetail = null },
            onInstallEntry = { installEntry(it) },
            onUpdateExtension = { serverId ->
                scope.launch {
                    val res = ZenkaiPluginManager.updateInstalledExtension(context, serverId)
                    Toast.makeText(
                        context,
                        res.fold(
                            onSuccess = { "Updated ${it.name} to v${it.version}" },
                            onFailure = { it.message ?: "Update failed" }
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onUninstallExtension = { serverId, name ->
                ZenkaiPluginManager.uninstallExtension(context, serverId)
                inspectedDetail = null
                Toast.makeText(context, "Removed $name", Toast.LENGTH_SHORT).show()
            },
            onToggleInstalled = { serverId, checked ->
                ZenkaiPluginManager.setInstalledExtensionEnabled(context, serverId, checked)
            },
            onToggleBuiltin = { id, checked ->
                ZenkaiPluginManager.setPluginEnabled(context, id, checked)
            },
            onBrowseExtension = onBrowseExtension?.let { cb ->
                { ext ->
                    inspectedDetail = null
                    onDismiss()
                    cb(ext)
                }
            }
        )
    }

    editingPlugin?.let { state ->
        PluginOverrideRuleDialog(
            state = state,
            onDismiss = { editingPlugin = null }
        )
    }
}

@Composable
private fun PluginArtworkIcon(
    iconUrl: String,
    name: String,
    size: Dp = 42.dp,
    accentTinted: Boolean = false
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(if (accentTinted) SheetBrandSoft else MonoRecessed),
        contentAlignment = Alignment.Center
    ) {
        val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        Text(
            text = letter,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
            color = if (accentTinted) SheetBrand else MonoTextSecondary
        )
        if (iconUrl.startsWith("http", ignoreCase = true)) {
            AsyncImage(
                model = iconUrl,
                contentDescription = name,
                modifier = Modifier.fillMaxSize().clip(shape),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun RepositoriesOverviewTab(
    modifier: Modifier = Modifier,
    pluginRepos: List<PluginRepoSource>,
    urlMirrorRepos: List<PluginRepoSource>,
    showMirrorsExpanded: Boolean,
    externalEntries: List<ExternalRepoPluginEntry>,
    installedExtensions: List<InstalledExtensionPlugin>,
    onToggleMirrors: () -> Unit,
    onOpenRepo: (PluginRepoSource) -> Unit,
    onDeleteRepo: (PluginRepoSource) -> Unit,
    onAddRepoClick: () -> Unit,
    onLocalImportSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isImportingFile by remember { mutableStateOf(false) }

    val localFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isImportingFile = true
            scope.launch {
                val res = ZenkaiPluginManager.installFromLocalUri(context, uri, null)
                isImportingFile = false
                onLocalImportSuccess(res.fold(onSuccess = { it }, onFailure = { it.message ?: "Import failed" }))
            }
        }
    }

    val runnableEntries = remember(externalEntries) {
        externalEntries.filter {
            it.pluginKind != ExtensionKind.JS_MANGA_PLUGIN &&
                it.pluginKind != ExtensionKind.JS_NOVEL_PLUGIN &&
                (it.pluginKind != null ||
                    it.downloadUrl.endsWith(".cs3", true) ||
                    it.downloadUrl.endsWith(".js", true) ||
                    it.downloadUrl.endsWith("/manifest.json", true))
        }
    }
    val downloadedCount = installedExtensions.size
    val disabledCount = installedExtensions.count { !it.enabled }
    val notDownloadedCount = remember(runnableEntries, installedExtensions) {
        runnableEntries.count { !isCatalogEntryInstalled(it, installedExtensions) }
    }
    val totalBar = (downloadedCount + notDownloadedCount).coerceAtLeast(1).toFloat()
    val enabledFraction = ((downloadedCount - disabledCount).coerceAtLeast(0) / totalBar).coerceIn(0f, 1f)
    val disabledFraction = (disabledCount / totalBar).coerceIn(0f, 1f - enabledFraction)
    val notDlFraction = (1f - enabledFraction - disabledFraction).coerceAtLeast(0f)

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(pluginRepos.distinctBy { it.id }, key = { "repo_${it.id}" }) { repo ->
                val repoEntries = externalEntries.filter { repoOwnsEntry(repo, it) }
                val installedHere = repoEntries.count { isCatalogEntryInstalled(it, installedExtensions) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenRepo(repo) }
                        .padding(horizontal = 20.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PluginArtworkIcon(
                        iconUrl = "",
                        name = repo.name,
                        size = 44.dp,
                        accentTinted = !repo.isBuiltin
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = repo.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MonoTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = repo.url.removePrefix("https://"),
                            fontSize = 11.5.sp,
                            color = MonoTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        val statusLine = when {
                            repo.lastError != null -> "Sync error · ${repo.lastError}"
                            repoEntries.isNotEmpty() -> "${repoEntries.size} extensions" +
                                if (installedHere > 0) " · $installedHere installed" else ""
                            repo.discoveredCount > 0 -> "${repo.discoveredCount} entries synced"
                            else -> "Tap to inspect or sync"
                        }
                        Text(
                            text = statusLine,
                            fontSize = 11.5.sp,
                            color = if (repo.lastError != null) SheetBrand else MonoTextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (!repo.isBuiltin) {
                        IconButton(onClick = { onDeleteRepo(repo) }) {
                            Icon(Icons.Default.DeleteOutline, "Remove Repository", tint = MonoTextMuted)
                        }
                    }
                }
                HorizontalDivider(
                    color = MonoHairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            item(key = "recommended_and_directory") {
                var showRecExpanded by remember { mutableStateOf(true) }
                var showDirExpanded by remember { mutableStateOf(false) }
                var dirQuery by remember { mutableStateOf("") }
                var dirLoading by remember { mutableStateOf(false) }
                var dirRepos by remember { mutableStateOf<List<CommunityDirectoryRepo>>(emptyList()) }
                var busyRepoUrl by remember { mutableStateOf<String?>(null) }
                val recRepos = remember(pluginRepos) {
                    ZenkaiPluginManager.getRecommendedRepos().filter { rec ->
                        pluginRepos.none { existing ->
                            existing.url.equals(rec.url, ignoreCase = true) ||
                                existing.name.equals(rec.name, ignoreCase = true)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (recRepos.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .mochyPress { showRecExpanded = !showRecExpanded }
                                .clip(RoundedCornerShape(14.dp))
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(Icons.Default.Explore, contentDescription = null, tint = SheetBrand, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "RECOMMENDED FOR YOU (${recRepos.size})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = SheetBrand
                                )
                            }
                            Icon(
                                imageVector = if (showRecExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MonoTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(visible = showRecExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                recRepos.take(4).forEach { rec ->
                                    val isBusy = busyRepoUrl == rec.url
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MonoSurface)
                                            .border(1.dp, MonoHairline, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rec.name, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MonoTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(rec.description, fontSize = 11.sp, color = MonoTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            if (rec.shortcode.isNotBlank()) {
                                                Text("Shortcode: ${rec.shortcode} • ${rec.badge}", fontSize = 10.5.sp, color = SheetBrand, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                        val addBtnBg = SheetBrand
                                        val addBtnFg = SheetOnBrand
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(addBtnBg)
                                                .clickable(enabled = !isBusy) {
                                                    scope.launch {
                                                        busyRepoUrl = rec.url
                                                        val res = ZenkaiPluginManager.addAndSyncRepository(context, rec.url, rec.name)
                                                        busyRepoUrl = null
                                                        onLocalImportSuccess(
                                                            res.fold(
                                                                onSuccess = { "Synced ${rec.name} (${it.discoveredCount} items)" },
                                                                onFailure = { it.message ?: "Sync failed" }
                                                            )
                                                        )
                                                    }
                                                }
                                                .padding(horizontal = 11.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = addBtnFg)
                                            } else {
                                                Icon(Icons.Default.Add, contentDescription = null, tint = addBtnFg, modifier = Modifier.size(14.dp))
                                            }
                                            Text(if (isBusy) "..." else "Add", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = addBtnFg)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MonoRecessed)
                            .border(1.dp, MonoHairline, RoundedCornerShape(14.dp))
                            .clickable {
                                showDirExpanded = !showDirExpanded
                                if (showDirExpanded && dirRepos.isEmpty()) {
                                    scope.launch {
                                        dirLoading = true
                                        dirRepos = ZenkaiPluginManager.searchCommunityReposDirectory(dirQuery)
                                        dirLoading = false
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = SheetBrand, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (showDirExpanded) "Hide Community Repo Directory" else "Browse Community Repos (cs-repos)",
                                color = MonoTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (showDirExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MonoTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showDirExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MonoSurface)
                                    .border(1.dp, MonoHairline, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = MonoTextMuted, modifier = Modifier.size(16.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (dirQuery.isEmpty()) {
                                        Text("Search community repos...", color = MonoTextMuted, fontSize = 12.5.sp)
                                    }
                                    BasicTextField(
                                        value = dirQuery,
                                        onValueChange = { q ->
                                            dirQuery = q
                                            scope.launch {
                                                dirLoading = true
                                                dirRepos = ZenkaiPluginManager.searchCommunityReposDirectory(q)
                                                dirLoading = false
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = TextStyle(color = MonoTextPrimary, fontSize = 12.5.sp),
                                        cursorBrush = SolidColor(SheetBrand),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            if (dirLoading) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SheetBrand)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Fetching cs-repos directory...", color = MonoTextSecondary, fontSize = 12.sp)
                                }
                            } else {
                                dirRepos.take(15).forEach { dir ->
                                    val added = pluginRepos.any { it.url.equals(dir.url, ignoreCase = true) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MonoSurface)
                                            .border(1.dp, MonoHairline, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Text(dir.name, color = MonoTextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                if (dir.verified) {
                                                    Icon(Icons.Default.Verified, contentDescription = "Verified", tint = SheetBrand, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                            Text(dir.url.removePrefix("https://"), color = MonoTextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            text = if (added) "Added" else "Add",
                                            color = if (added) MonoTextMuted else SheetBrand,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable(enabled = !added) {
                                                    scope.launch {
                                                        val res = ZenkaiPluginManager.addAndSyncRepository(context, dir.url, dir.name)
                                                        onLocalImportSuccess(
                                                            res.fold(
                                                                onSuccess = { "Synced ${dir.name} (${it.discoveredCount} items)" },
                                                                onFailure = { it.message ?: "Sync failed" }
                                                            )
                                                        )
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (urlMirrorRepos.isNotEmpty()) {
                item(key = "mirrors_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggleMirrors)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Domain Mirror Sources (${urlMirrorRepos.size})",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MonoTextMuted
                        )
                        Icon(
                            imageVector = if (showMirrorsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MonoTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (showMirrorsExpanded) {
                    items(urlMirrorRepos.distinctBy { it.id }, key = { "mirror_${it.id}" }) { mirror ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mirror.name, fontSize = 13.sp, color = MonoTextSecondary, fontWeight = FontWeight.Medium)
                                Text(
                                    mirror.url.removePrefix("https://"),
                                    fontSize = 11.sp,
                                    color = MonoTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (mirror.lastError != null) "Error" else "Active",
                                fontSize = 11.sp,
                                color = if (mirror.lastError != null) SheetBrand else MonoTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // CloudStream-inspired bottom CTA + Segmented Extensions Summary Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MonoSurface)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = onAddRepoClick,
                    colors = ButtonDefaults.buttonColors(containerColor = SheetBrand, contentColor = SheetOnBrand),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add repository", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }

                IconButton(
                    enabled = !isImportingFile,
                    onClick = { localFileLauncher.launch(arrayOf("*/*")) }
                ) {
                    if (isImportingFile) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SheetBrand)
                    } else {
                        Icon(Icons.Default.UploadFile, "Import local .cs3 / .js / .json", tint = MonoTextSecondary)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Extensions", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MonoTextPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(MonoRecessed),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (enabledFraction > 0f) {
                        Box(Modifier.weight(enabledFraction).fillMaxHeight().background(MonoTextPrimary))
                    }
                    if (disabledFraction > 0f) {
                        Box(Modifier.weight(disabledFraction).fillMaxHeight().background(SheetBrandMuted))
                    }
                    if (notDlFraction > 0f) {
                        Box(Modifier.weight(notDlFraction).fillMaxHeight().background(Color(0xFF282830)))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SummaryLegendDot(MonoTextPrimary, "Downloaded: $downloadedCount")
                    SummaryLegendDot(SheetBrand, "Disabled: $disabledCount")
                    SummaryLegendDot(MonoTextMuted, "Not downloaded: $notDownloadedCount")
                }
            }
        }
    }
}

@Composable
private fun SummaryLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, fontSize = 11.sp, color = MonoTextSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RepositoryPluginsBrowser(
    repo: PluginRepoSource,
    entries: List<ExternalRepoPluginEntry>,
    installedExtensions: List<InstalledExtensionPlugin>,
    plugins: List<ZenkaiPluginState>,
    installingUrls: Set<String>,
    isSyncing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onInstallEntry: (ExternalRepoPluginEntry) -> Unit,
    onUninstallExtension: (String, String) -> Unit,
    onToggleBuiltin: (String) -> Unit,
    onOpenDetails: (ExternalRepoPluginEntry) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val allowNsfwExt = UserPreferences.canViewNsfwCached(context)
    val safeEntries = remember(entries, allowNsfwExt) {
        if (allowNsfwExt) entries
        else entries.filterNot { ext ->
            ext.tvTypes.any { it.contains("nsfw", true) || it.contains("18+", true) } ||
                ext.name.contains("nsfw", true) ||
                ext.name.contains("hentai", true) ||
                ext.description.contains("nsfw", true)
        }
    }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedLanguage by remember { mutableStateOf<String?>(null) }
    var showLanguageSheet by remember { mutableStateOf(false) }

    val availableCategories = remember(entries) {
        val order = listOf("Anime", "Movies", "TV Series", "Live TV", "Torrents", "Manga", "Novels", "Asian Dramas", "Cartoons", "Documentaries")
        val present = entries.flatMapTo(linkedSetOf()) { categoryTagsForEntry(it.tvTypes) }
        order.filter { it in present } + present.filter { it !in order }
    }

    val availableLanguages = remember(entries) {
        entries.map { it.lang.trim().lowercase() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    val filteredEntries = remember(safeEntries, searchQuery, selectedCategories, selectedLanguage) {
        val q = searchQuery.trim().lowercase()
        safeEntries.filter { ext ->
            val matchesQ = q.isBlank() ||
                ext.name.lowercase().contains(q) ||
                ext.description.lowercase().contains(q) ||
                ext.authors.any { it.lowercase().contains(q) }
            val matchesCat = selectedCategories.isEmpty() ||
                categoryTagsForEntry(ext.tvTypes).any { it in selectedCategories }
            val matchesLang = selectedLanguage.isNullOrBlank() ||
                ext.lang.trim().equals(selectedLanguage, ignoreCase = true)
            matchesQ && matchesCat && matchesLang
        }.sortedBy { it.name.lowercase() }
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        // CloudStream-style top bar without boxed button clutter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MonoTextPrimary)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = repo.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MonoTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${filteredEntries.size} extensions",
                    fontSize = 11.5.sp,
                    color = MonoTextMuted
                )
            }
            IconButton(onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" }) {
                Icon(
                    Icons.Default.Search,
                    "Search Repository",
                    tint = if (showSearchBar || searchQuery.isNotBlank()) SheetBrand else MonoTextPrimary
                )
            }
            IconButton(onClick = { showLanguageSheet = true }) {
                Box {
                    Icon(
                        Icons.Default.Language,
                        "Filter Language",
                        tint = if (selectedLanguage != null) SheetBrand else MonoTextPrimary
                    )
                    if (selectedLanguage != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SheetBrand)
                        )
                    }
                }
            }
            IconButton(enabled = !isSyncing, onClick = onRefresh) {
                if (isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SheetBrand)
                } else {
                    Icon(Icons.Default.Refresh, "Sync", tint = MonoTextPrimary)
                }
            }
        }

        AnimatedVisibility(visible = showSearchBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MonoRecessed)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null, tint = MonoTextMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = MonoTextPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(SheetBrand),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) Text("Filter ${repo.name} extensions...", color = MonoTextMuted, fontSize = 14.sp)
                        inner()
                    }
                )
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        "Clear",
                        tint = MonoTextMuted,
                        modifier = Modifier.size(16.dp).clickable { searchQuery = "" }
                    )
                }
            }
        }

        if (availableCategories.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableCategories.forEach { cat ->
                    val active = cat in selectedCategories
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) SheetBrand else MonoRecessed)
                            .clickable {
                                selectedCategories = if (active) selectedCategories - cat else selectedCategories + cat
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = cat,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) SheetOnBrand else MonoTextSecondary
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MonoHairline, thickness = 0.6.dp)

        if (filteredEntries.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (entries.isEmpty()) "No extensions loaded yet. Tap Sync above." else "No matching extensions found.",
                    color = MonoTextMuted,
                    fontSize = 13.5.sp
                )
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filteredEntries, key = { "${it.repoName}:${it.internalName}:${it.name}:${it.downloadUrl}" }) { ext ->
                    val installedMatch = findInstalledMatch(ext, installedExtensions)
                    val isBusy = (ext.downloadUrl.ifBlank { ext.internalName }) in installingUrls
                    val (flag, langLabel) = ZenkaiPluginManager.languageDisplay(ext.lang)
                    val sizeLabel = ZenkaiPluginManager.formatFileSizeCompact(ext.fileSizeBytes)
                    val builtinState = ext.mappedBuiltinId?.let { bid -> plugins.firstOrNull { it.spec.id == bid } }
                    val isRunnable = ext.pluginKind != null ||
                        ext.downloadUrl.endsWith(".cs3", true) ||
                        ext.downloadUrl.endsWith(".js", true) ||
                        ext.downloadUrl.endsWith("/manifest.json", true)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetails(ext) }
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PluginArtworkIcon(iconUrl = ext.iconUrl, name = ext.name, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = ext.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MonoTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (ext.status != 1) {
                                    Text("Down", fontSize = 10.sp, color = SheetBrand, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            val metaLine = buildList {
                                add("$flag $langLabel")
                                add("v${ext.versionText}")
                                if (sizeLabel.isNotBlank()) add(sizeLabel)
                            }.joinToString(" · ")
                            Text(
                                text = metaLine,
                                fontSize = 12.sp,
                                color = MonoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (ext.description.isNotBlank()) {
                                Text(
                                    text = ext.description,
                                    fontSize = 11.5.sp,
                                    color = MonoTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        when {
                            isBusy -> {
                                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SheetBrand)
                                }
                            }
                            installedMatch != null -> {
                                IconButton(
                                    onClick = { onUninstallExtension(installedMatch.serverId, installedMatch.name) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Uninstall",
                                        tint = MonoTextSecondary
                                    )
                                }
                            }
                            builtinState != null -> {
                                IconButton(onClick = { onToggleBuiltin(builtinState.spec.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Pre-installed Built-in",
                                        tint = if (builtinState.enabled) SheetBrand else MonoTextMuted
                                    )
                                }
                            }
                            isRunnable -> {
                                IconButton(onClick = { onInstallEntry(ext) }) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "Download",
                                        tint = MonoTextPrimary
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MonoHairline,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 76.dp, end = 18.dp)
                    )
                }
            }
        }
    }

    if (showLanguageSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLanguageSheet = false },
            containerColor = MonoSurface,
            contentColor = MonoTextPrimary,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text("Filter by Language", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MonoTextPrimary)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().height(340.dp)) {
                    item {
                        val allActive = selectedLanguage == null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLanguage = null; showLanguageSheet = false }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🌐 All Languages (${entries.size})", fontSize = 14.sp, color = MonoTextPrimary, fontWeight = FontWeight.Medium)
                            if (allActive) Icon(Icons.Default.Check, null, tint = SheetBrand, modifier = Modifier.size(18.dp))
                        }
                    }
                    items(availableLanguages, key = { it.first }) { (code, count) ->
                        val (flag, fullName) = ZenkaiPluginManager.languageDisplay(code)
                        val active = selectedLanguage.equals(code, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLanguage = code; showLanguageSheet = false }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$flag $fullName ($count)", fontSize = 14.sp, color = MonoTextPrimary)
                            if (active) Icon(Icons.Default.Check, null, tint = SheetBrand, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KindExtensionsTab(
    modifier: Modifier = Modifier,
    kindLabel: String,
    targetKind: ExtensionKind,
    installedExtensions: List<InstalledExtensionPlugin>,
    allRepos: List<PluginRepoSource>,
    externalEntries: List<ExternalRepoPluginEntry>,
    installingUrls: Set<String>,
    switchColors: androidx.compose.material3.SwitchColors,
    onToggleInstalled: (String, Boolean) -> Unit,
    onInspectInstalled: (InstalledExtensionPlugin) -> Unit,
    onBrowseInstalled: ((InstalledExtensionPlugin) -> Unit)?,
    onInstallEntry: (ExternalRepoPluginEntry) -> Unit,
    onOpenRepo: (PluginRepoSource) -> Unit,
    onDeleteRepo: (PluginRepoSource) -> Unit,
    onAddRepoClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterQuery by remember { mutableStateOf("") }
    var syncingUrl by remember { mutableStateOf<String?>(null) }

    val curatedRepos = remember(kindLabel) {
        ZenkaiPluginManager.curatedReposCatalog.filter { kindLabel in it.categories }
    }
    val curatedUrls = remember(curatedRepos) {
        curatedRepos.map { it.url.trim().lowercase() }.toSet()
    }
    val customKindRepos = remember(allRepos, externalEntries, targetKind, curatedUrls) {
        allRepos.filter { repo ->
            val norm = repo.url.trim().lowercase()
            if (norm in curatedUrls) return@filter false
            val entries = externalEntries.filter { repoOwnsEntry(repo, it) }
            entries.any { it.pluginKind == targetKind }
        }
    }

    val q = filterQuery.trim().lowercase()
    val filteredInstalled = remember(installedExtensions, q) {
        installedExtensions.filter {
            q.isBlank() || it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
        }
    }
    val availableEntries = remember(externalEntries, installedExtensions, targetKind, q) {
        externalEntries.filter { entry ->
            entry.pluginKind == targetKind &&
                !isCatalogEntryInstalled(entry, installedExtensions) &&
                (q.isBlank() || entry.name.lowercase().contains(q) || entry.description.lowercase().contains(q))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MonoRecessed)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = MonoTextMuted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = MonoTextPrimary, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(SheetBrand),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (filterQuery.isEmpty()) {
                                Text("Filter $kindLabel extensions & repos...", color = MonoTextMuted, fontSize = 13.5.sp)
                            }
                            inner()
                        }
                    )
                    if (filterQuery.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close,
                            "Clear",
                            tint = MonoTextMuted,
                            modifier = Modifier.size(16.dp).clickable { filterQuery = "" }
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "INSTALLED ${kindLabel.uppercase()} (${filteredInstalled.size})",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = MonoTextMuted,
                letterSpacing = 0.9.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }

        if (filteredInstalled.isEmpty()) {
            item {
                Text(
                    text = "No $kindLabel extensions installed yet. Add a trending $kindLabel repository below and tap Install.",
                    fontSize = 12.5.sp,
                    color = MonoTextMuted,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                )
            }
        } else {
            items(filteredInstalled, key = { "inst_${it.serverId}" }) { ext ->
                val (flag, langName) = ZenkaiPluginManager.languageDisplay(ext.lang)
                val sizeStr = ZenkaiPluginManager.formatFileSizeCompact(ext.fileSizeBytes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onInspectInstalled(ext) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PluginArtworkIcon(iconUrl = ext.iconUrl, name = ext.name, size = 42.dp, accentTinted = ext.enabled)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ext.name,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ext.enabled) MonoTextPrimary else MonoTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            add(ext.kind.badge)
                            add("$flag $langName")
                            add("v${ext.version}")
                            if (sizeStr.isNotBlank()) add(sizeStr)
                        }.joinToString(" · ")
                        Text(meta, fontSize = 11.5.sp, color = MonoTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (onBrowseInstalled != null) {
                        IconButton(onClick = { onBrowseInstalled(ext) }) {
                            Icon(Icons.Default.Explore, "Browse $kindLabel", tint = MonoTextSecondary)
                        }
                    }
                    Switch(
                        checked = ext.enabled,
                        onCheckedChange = { onToggleInstalled(ext.serverId, it) },
                        colors = switchColors
                    )
                }
                HorizontalDivider(color = MonoHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 18.dp))
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRENDING ${kindLabel.uppercase()} REPOSITORIES",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MonoTextMuted,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "+ Custom Repo",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SheetBrand,
                    modifier = Modifier.clickable { onAddRepoClick() }
                )
            }
        }

        items(curatedRepos, key = { "cur_${it.id}" }) { rec ->
            val addedRepo = allRepos.firstOrNull { it.url.equals(rec.url, ignoreCase = true) }
            val repoCount = if (addedRepo != null) {
                externalEntries.count { repoOwnsEntry(addedRepo, it) && it.pluginKind == targetKind }
            } else 0
            val isAdding = syncingUrl == rec.url
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (addedRepo != null) onOpenRepo(addedRepo)
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PluginArtworkIcon(iconUrl = "", name = rec.name, size = 40.dp, accentTinted = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = rec.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MonoTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        rec.badge?.let { badge ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SheetBrand.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(badge, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = SheetBrand)
                            }
                        }
                    }
                    Text(
                        text = rec.description,
                        fontSize = 11.5.sp,
                        color = MonoTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (addedRepo != null) {
                        Text(
                            text = if (repoCount > 0) "$repoCount $kindLabel sources synced · Tap to open" else "Added · Tap to sync",
                            fontSize = 11.sp,
                            color = SheetBrand
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (addedRepo != null) {
                    Text(
                        text = "Open",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MonoTextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MonoRecessed)
                            .clickable { onOpenRepo(addedRepo) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(SheetBrand)
                            .clickable(enabled = !isAdding) {
                                syncingUrl = rec.url
                                scope.launch {
                                    ZenkaiPluginManager.addCustomRepo(context, rec.url, rec.name)
                                    ZenkaiPluginManager.syncAllRepos(context)
                                    syncingUrl = null
                                    Toast.makeText(context, "Added & synced ${rec.name}", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isAdding) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SheetOnBrand)
                        } else {
                            Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SheetOnBrand)
                        }
                    }
                }
            }
            HorizontalDivider(color = MonoHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 18.dp))
        }

        items(customKindRepos.distinctBy { it.id }, key = { "cust_${it.id}" }) { repo ->
            val repoCount = externalEntries.count { repoOwnsEntry(repo, it) && it.pluginKind == targetKind }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenRepo(repo) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PluginArtworkIcon(iconUrl = "", name = repo.name, size = 40.dp, accentTinted = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(repo.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MonoTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$repoCount $kindLabel sources · ${repo.url.removePrefix("https://")}", fontSize = 11.sp, color = MonoTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onDeleteRepo(repo) }) {
                    Icon(Icons.Default.Close, "Remove repo", tint = MonoTextMuted, modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = MonoHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 18.dp))
        }

        if (availableEntries.isNotEmpty()) {
            item {
                Text(
                    text = "AVAILABLE ${kindLabel.uppercase()} EXTENSIONS (${availableEntries.size})",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MonoTextMuted,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
            items(availableEntries.take(80), key = { "avail_${it.downloadUrl}_${it.internalName}" }) { entry ->
                val key = entry.downloadUrl.ifBlank { entry.internalName }
                val isInstalling = key in installingUrls
                val (flag, langName) = ZenkaiPluginManager.languageDisplay(entry.lang)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PluginArtworkIcon(iconUrl = entry.iconUrl, name = entry.name, size = 38.dp, accentTinted = false)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MonoTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "$flag $langName · v${entry.version}",
                            fontSize = 11.5.sp,
                            color = MonoTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MonoRecessed)
                            .clickable(enabled = !isInstalling) { onInstallEntry(entry) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isInstalling) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SheetBrand)
                        } else {
                            Text("Install", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MonoTextPrimary)
                        }
                    }
                }
                HorizontalDivider(color = MonoHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 18.dp))
            }
        }
    }
}

@Composable
private fun InstalledAndBuiltinTab(
    modifier: Modifier = Modifier,
    installedExtensions: List<InstalledExtensionPlugin>,
    builtinPlugins: List<ZenkaiPluginState>,
    switchColors: androidx.compose.material3.SwitchColors,
    onToggleInstalled: (String, Boolean) -> Unit,
    onInspectInstalled: (InstalledExtensionPlugin) -> Unit,
    onBrowseInstalled: ((InstalledExtensionPlugin) -> Unit)?,
    onToggleBuiltin: (String, Boolean) -> Unit,
    onEditBuiltin: (ZenkaiPluginState) -> Unit
) {
    var filterQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    val categories = listOf("All", "Enabled", "Movies", "TV Series", "Anime")

    val filteredInstalled = remember(installedExtensions, filterQuery, categoryFilter) {
        val q = filterQuery.trim().lowercase()
        installedExtensions.filter { ext ->
            val matchesQ = q.isBlank() || ext.name.lowercase().contains(q) || ext.description.lowercase().contains(q)
            val matchesCat = when (categoryFilter) {
                "Enabled" -> ext.enabled
                "Movies" -> ext.supportsMediaType("movie")
                "TV Series" -> ext.supportsMediaType("series")
                "Anime" -> ext.supportsMediaType("anime")
                else -> true
            }
            matchesQ && matchesCat
        }
    }

    val filteredBuiltins = remember(builtinPlugins, filterQuery, categoryFilter) {
        val q = filterQuery.trim().lowercase()
        builtinPlugins.filter { st ->
            val matchesQ = q.isBlank() || st.spec.name.lowercase().contains(q) || st.spec.description.lowercase().contains(q)
            val matchesCat = when (categoryFilter) {
                "Enabled" -> st.enabled
                "Movies" -> "movie" in st.spec.supportedTypes
                "TV Series" -> "series" in st.spec.supportedTypes
                else -> true
            }
            matchesQ && matchesCat
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MonoRecessed)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = MonoTextMuted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = MonoTextPrimary, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(SheetBrand),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (filterQuery.isEmpty()) Text("Filter installed & built-in...", color = MonoTextMuted, fontSize = 13.5.sp)
                            inner()
                        }
                    )
                    if (filterQuery.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close,
                            "Clear",
                            tint = MonoTextMuted,
                            modifier = Modifier.size(16.dp).clickable { filterQuery = "" }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val active = categoryFilter == cat
                        Box(
                            modifier = Modifier
                                .mochyPress { categoryFilter = cat }
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) SheetBrand else MonoRecessed)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) SheetOnBrand else MonoTextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (filteredInstalled.isNotEmpty()) {
            item {
                Text(
                    text = "INSTALLED EXTENSIONS (${filteredInstalled.size})",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MonoTextMuted,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
            items(filteredInstalled, key = { it.serverId }) { ext ->
                val (flag, langName) = ZenkaiPluginManager.languageDisplay(ext.lang)
                val sizeStr = ZenkaiPluginManager.formatFileSizeCompact(ext.fileSizeBytes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onInspectInstalled(ext) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PluginArtworkIcon(iconUrl = ext.iconUrl, name = ext.name, size = 42.dp, accentTinted = ext.enabled)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ext.name,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ext.enabled) MonoTextPrimary else MonoTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            add(ext.kind.badge)
                            add("$flag $langName")
                            add("v${ext.version}")
                            if (sizeStr.isNotBlank()) add(sizeStr)
                        }.joinToString(" · ")
                        Text(meta, fontSize = 11.5.sp, color = MonoTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (ext.description.isNotBlank()) {
                            Text(
                                text = ext.description,
                                fontSize = 11.sp,
                                color = MonoTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onBrowseInstalled != null) {
                        IconButton(onClick = { onBrowseInstalled(ext) }) {
                            Icon(Icons.Default.Explore, "Browse Extension", tint = MonoTextSecondary)
                        }
                    }
                    Switch(
                        checked = ext.enabled,
                        onCheckedChange = { onToggleInstalled(ext.serverId, it) },
                        colors = switchColors
                    )
                }
                HorizontalDivider(color = MonoHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 18.dp))
            }
        }

        item {
            Text(
                text = "BUILT-IN CORE SOURCES (${filteredBuiltins.size})",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = MonoTextMuted,
                letterSpacing = 0.9.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
        items(filteredBuiltins, key = { it.spec.id }) { state ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PluginArtworkIcon(iconUrl = "", name = state.spec.name, size = 40.dp, accentTinted = false)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.spec.name,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.enabled) MonoTextPrimary else MonoTextMuted
                    )
                    Text(
                        text = state.activeBaseUrl.removePrefix("https://").ifBlank { state.spec.category.label },
                        fontSize = 11.5.sp,
                        color = MonoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onEditBuiltin(state) }) {
                    Icon(Icons.Default.Edit, "Override Rule", tint = MonoTextSecondary, modifier = Modifier.size(18.dp))
                }
                Switch(
                    checked = state.enabled,
                    onCheckedChange = { onToggleBuiltin(state.spec.id, it) },
                    colors = switchColors
                )
            }
            HorizontalDivider(color = MonoHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 18.dp))
        }
    }
}

@Composable
private fun EngineAndKeysTab(
    modifier: Modifier = Modifier,
    directDecryptFirst: Boolean,
    unverifiedCdnFallback: Boolean,
    dohEnabled: Boolean,
    workerProxyFallback: Boolean,
    multiDecryptApiBase: String,
    showboxToken: String,
    wyzieSubsKey: String,
    switchColors: androidx.compose.material3.SwitchColors
) {
    val context = LocalContext.current
    var multiApiInput by remember(multiDecryptApiBase) { mutableStateOf(multiDecryptApiBase) }
    var showboxInput by remember(showboxToken) { mutableStateOf(showboxToken) }
    var wyzieInput by remember(wyzieSubsKey) { mutableStateOf(wyzieSubsKey) }

    val monoFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = SheetBrand,
        unfocusedBorderColor = MonoHairline,
        focusedTextColor = MonoTextPrimary,
        unfocusedTextColor = MonoTextPrimary,
        focusedLabelColor = SheetBrand,
        unfocusedLabelColor = MonoTextMuted,
        cursorColor = SheetBrand
    )

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MonoSurface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Extraction Engine", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = MonoTextPrimary)
                EngineToggleRow(
                    title = "Fast Direct Extraction First",
                    subtitle = "Tries direct link resolvers before web playback fallback.",
                    checked = directDecryptFirst,
                    colors = switchColors
                ) { ZenkaiPluginManager.setDirectDecryptFirst(context, it) }
                HorizontalDivider(color = MonoHairline)
                EngineToggleRow(
                    title = "Keep All Working Mirrors",
                    subtitle = "Keeps extra mirrors active even if fast header probe skips.",
                    checked = unverifiedCdnFallback,
                    colors = switchColors
                ) { ZenkaiPluginManager.setUnverifiedCdnFallback(context, it) }
                HorizontalDivider(color = MonoHairline)
                EngineToggleRow(
                    title = "DNS-over-HTTPS (Cloudflare & Quad9)",
                    subtitle = "Bypasses ISP DNS blocks across mirrors & .cs3 plugins.",
                    checked = dohEnabled,
                    colors = switchColors
                ) { ZenkaiPluginManager.setDohEnabled(context, it) }
                HorizontalDivider(color = MonoHairline)
                EngineToggleRow(
                    title = "Worker Proxy Fallback",
                    subtitle = "Retries blocked fetches through Zenkai edge proxy.",
                    checked = workerProxyFallback,
                    colors = switchColors
                ) { ZenkaiPluginManager.setWorkerProxyFallback(context, it) }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MonoSurface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("API Endpoints & Keys", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = MonoTextPrimary)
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
                        Toast.makeText(context, "Engine settings saved", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SheetBrand, contentColor = SheetOnBrand),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Engine Settings", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun EngineToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    colors: androidx.compose.material3.SwitchColors,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MonoTextPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = MonoTextMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = colors)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRepositoryModalSheet(
    onDismiss: () -> Unit,
    onRepoAdded: (PluginRepoSource) -> Unit,
    onDirectInstalled: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var repoName by remember { mutableStateOf("") }
    var repoInput by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }

    val localFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isWorking = true
            scope.launch {
                val res = ZenkaiPluginManager.installFromLocalUri(context, uri, repoName.ifBlank { null })
                isWorking = false
                res.onSuccess { onDirectInstalled(it) }
                    .onFailure { Toast.makeText(context, it.message ?: "Import failed", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = SheetBrand,
        unfocusedIndicatorColor = MonoHairline,
        focusedTextColor = MonoTextPrimary,
        unfocusedTextColor = MonoTextPrimary,
        focusedPlaceholderColor = MonoTextMuted,
        unfocusedPlaceholderColor = MonoTextMuted,
        cursorColor = SheetBrand
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MonoSurface,
        contentColor = MonoTextPrimary,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Add repository", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MonoTextPrimary)
            TextField(
                value = repoName,
                onValueChange = { repoName = it },
                placeholder = { Text("Repository name (Optional)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            TextField(
                value = repoInput,
                onValueChange = { repoInput = it },
                placeholder = { Text("Repository URL or Shortcode (e.g. phisher, csx)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Accepts repo.json, plugins.json, .cs3, .js, Stremio manifest.json, or shortcodes (phisher, csx).",
                fontSize = 11.5.sp,
                color = MonoTextMuted
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isWorking) { localFileLauncher.launch(arrayOf("*/*")) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.UploadFile, null, tint = SheetBrand, modifier = Modifier.size(18.dp))
                Text("Or import local .cs3 / .js / .json file", fontSize = 13.sp, color = MonoTextSecondary)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(enabled = !isWorking, onClick = onDismiss) {
                    Text("Cancel", color = MonoTextSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = !isWorking && repoInput.isNotBlank(),
                    onClick = {
                        isWorking = true
                        scope.launch {
                            val clean = repoInput.trim()
                            val lowerNoQ = clean.substringBefore("?").lowercase()
                            val isDirectFile = lowerNoQ.endsWith(".cs3") ||
                                lowerNoQ.endsWith(".js") ||
                                lowerNoQ.endsWith("/manifest.json") ||
                                clean.startsWith("stremio://", ignoreCase = true)
                            if (isDirectFile) {
                                val res = ZenkaiPluginManager.installFromUrl(context, clean, repoName.ifBlank { null })
                                isWorking = false
                                res.onSuccess { onDirectInstalled(it) }
                                    .onFailure { Toast.makeText(context, it.message ?: "Install failed", Toast.LENGTH_SHORT).show() }
                            } else {
                                val res = ZenkaiPluginManager.addAndSyncRepository(context, clean, repoName.ifBlank { null })
                                isWorking = false
                                res.onSuccess { onRepoAdded(it) }
                                    .onFailure { Toast.makeText(context, it.message ?: "Failed to add repo", Toast.LENGTH_SHORT).show() }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SheetBrand, contentColor = SheetOnBrand),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isWorking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SheetOnBrand)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Add repository", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PluginDetailsBottomSheet(
    target: PluginDetailTarget,
    installedExtensions: List<InstalledExtensionPlugin>,
    builtinPlugins: List<ZenkaiPluginState>,
    installingUrls: Set<String>,
    switchColors: androidx.compose.material3.SwitchColors,
    onDismiss: () -> Unit,
    onInstallEntry: (ExternalRepoPluginEntry) -> Unit,
    onUpdateExtension: (String) -> Unit,
    onUninstallExtension: (String, String) -> Unit,
    onToggleInstalled: (String, Boolean) -> Unit,
    onToggleBuiltin: (String, Boolean) -> Unit,
    onBrowseExtension: ((InstalledExtensionPlugin) -> Unit)?
) {
    val context = LocalContext.current
    val catalogEntry = (target as? PluginDetailTarget.Catalog)?.entry
    val liveInstalled = when (target) {
        is PluginDetailTarget.Installed -> installedExtensions.firstOrNull { it.serverId == target.ext.serverId } ?: target.ext
        is PluginDetailTarget.Catalog -> findInstalledMatch(target.entry, installedExtensions)
    }

    val name = liveInstalled?.name ?: catalogEntry?.name.orEmpty()
    val iconUrl = liveInstalled?.iconUrl?.ifBlank { catalogEntry?.iconUrl.orEmpty() } ?: catalogEntry?.iconUrl.orEmpty()
    val description = catalogEntry?.description?.ifBlank { liveInstalled?.description.orEmpty() }
        ?: liveInstalled?.description.orEmpty()
    val authors = catalogEntry?.authors?.joinToString(", ")?.ifBlank { liveInstalled?.author.orEmpty() }
        ?: liveInstalled?.author.orEmpty()
    val version = liveInstalled?.version ?: catalogEntry?.versionText.orEmpty()
    val statusText = if (catalogEntry != null && catalogEntry.status != 1) "Down / Broken" else "Ok"
    val sizeBytes = liveInstalled?.fileSizeBytes?.takeIf { it > 0L } ?: catalogEntry?.fileSizeBytes ?: 0L
    val sizeText = ZenkaiPluginManager.formatFileSizeCompact(sizeBytes).ifBlank { "Unknown" }
    val supportedList = catalogEntry?.tvTypes?.takeIf { it.isNotEmpty() }?.joinToString(", ")
        ?: liveInstalled?.types?.filter { !it.startsWith("stremio_cat:") && it != "stream_supported" }?.joinToString(", ")
        ?: "Movies, Series"
    val langRaw = liveInstalled?.lang?.ifBlank { catalogEntry?.lang.orEmpty() } ?: catalogEntry?.lang.orEmpty()
    val (flag, langName) = ZenkaiPluginManager.languageDisplay(langRaw)
    val repoName = catalogEntry?.repoName?.ifBlank { liveInstalled?.repoUrl.orEmpty() } ?: liveInstalled?.repoUrl.orEmpty()
    val sourceLink = liveInstalled?.repositoryUrl?.ifBlank { liveInstalled.sourceUrl }
        ?: catalogEntry?.repositoryUrl?.ifBlank { catalogEntry.downloadUrl }
        ?: ""
    val builtinState = catalogEntry?.mappedBuiltinId?.let { bid -> builtinPlugins.firstOrNull { it.spec.id == bid } }
    val isBusy = catalogEntry?.let { (it.downloadUrl.ifBlank { it.internalName }) in installingUrls } ?: false

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MonoSurface,
        contentColor = MonoTextPrimary,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PluginArtworkIcon(iconUrl = iconUrl, name = name, size = 54.dp, accentTinted = true)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MonoTextPrimary)
                    if (liveInstalled != null) {
                        Text(
                            text = if (liveInstalled.enabled) "Active · ${liveInstalled.kind.badge}" else "Disabled · ${liveInstalled.kind.badge}",
                            fontSize = 12.sp,
                            color = if (liveInstalled.enabled) SheetBrand else MonoTextMuted
                        )
                    } else if (builtinState != null) {
                        Text("Built-in Provider", fontSize = 12.sp, color = MonoTextSecondary)
                    }
                }
                if (sourceLink.startsWith("http", ignoreCase = true)) {
                    IconButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceLink)))
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open Source Link", tint = MonoTextSecondary)
                    }
                }
            }

            HorizontalDivider(color = MonoHairline, thickness = 0.6.dp)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (description.isNotBlank()) DetailMetaRow("Description", description)
                if (authors.isNotBlank()) DetailMetaRow("Authors", authors)
                val verValue = if (liveInstalled?.hasUpdate == true) "$version (Update v${liveInstalled.remoteVersion})" else version
                DetailMetaRow("Version", verValue, highlight = liveInstalled?.hasUpdate == true)
                DetailMetaRow("Status", statusText, highlight = statusText != "Ok")
                DetailMetaRow("Size", sizeText)
                DetailMetaRow("Supported", supportedList)
                DetailMetaRow("Language", "$flag $langName")
                if (repoName.isNotBlank()) DetailMetaRow("Repository", repoName)
            }

            HorizontalDivider(color = MonoHairline, thickness = 0.6.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    liveInstalled != null -> {
                        Switch(
                            checked = liveInstalled.enabled,
                            onCheckedChange = { onToggleInstalled(liveInstalled.serverId, it) },
                            colors = switchColors
                        )
                        if (onBrowseExtension != null) {
                            Button(
                                onClick = { onBrowseExtension(liveInstalled) },
                                colors = ButtonDefaults.buttonColors(containerColor = SheetBrand, contentColor = SheetOnBrand),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Open Extension", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        IconButton(onClick = { onUninstallExtension(liveInstalled.serverId, liveInstalled.name) }) {
                            Icon(Icons.Default.DeleteOutline, "Uninstall", tint = SheetBrand)
                        }
                    }

                    builtinState != null -> {
                        Text("Enabled", fontSize = 13.5.sp, color = MonoTextSecondary, modifier = Modifier.weight(1f))
                        Switch(
                            checked = builtinState.enabled,
                            onCheckedChange = { onToggleBuiltin(builtinState.spec.id, it) },
                            colors = switchColors
                        )
                    }

                    catalogEntry != null -> {
                        Button(
                            enabled = !isBusy,
                            onClick = { onInstallEntry(catalogEntry) },
                            colors = ButtonDefaults.buttonColors(containerColor = SheetBrand, contentColor = SheetOnBrand),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SheetOnBrand)
                                Spacer(Modifier.width(8.dp))
                                Text("Installing...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Text("Install Extension", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(92.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(MonoRecessed)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MonoTextSecondary,
                maxLines = 1
            )
        }
        Text(
            text = value,
            fontSize = 13.sp,
            color = if (highlight) SheetBrand else MonoTextPrimary,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f).padding(top = 2.dp)
        )
    }
}

@Composable
private fun PluginOverrideRuleDialog(
    state: ZenkaiPluginState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val eff = state.effectiveRule
    var baseUrl by remember(state.spec.id) { mutableStateOf(eff.baseUrl.orEmpty()) }
    var searchPath by remember(state.spec.id) { mutableStateOf(eff.searchPath.orEmpty()) }
    var articleSel by remember(state.spec.id) { mutableStateOf(eff.articleSelector.orEmpty()) }
    var linkSel by remember(state.spec.id) { mutableStateOf(eff.linkSelector.orEmpty()) }

    val monoFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = SheetBrand,
        unfocusedBorderColor = MonoHairline,
        focusedTextColor = MonoTextPrimary,
        unfocusedTextColor = MonoTextPrimary,
        focusedLabelColor = SheetBrand,
        unfocusedLabelColor = MonoTextMuted,
        cursorColor = SheetBrand
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MonoSurface,
        title = { Text("Hot-Swap ${state.spec.name}", color = MonoTextPrimary, fontWeight = FontWeight.Bold) },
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
                    onDismiss()
                    Toast.makeText(context, "Saved hot-swap rule for ${state.spec.name}", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SheetBrand, contentColor = SheetOnBrand),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    border = BorderStroke(1.dp, MonoHairline),
                    onClick = {
                        ZenkaiPluginManager.saveCustomRuleOverride(context, state.spec.id, null)
                        onDismiss()
                        Toast.makeText(context, "Reset ${state.spec.name}", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Reset", color = MonoTextSecondary)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MonoTextMuted)
                }
            }
        }
    )
}
