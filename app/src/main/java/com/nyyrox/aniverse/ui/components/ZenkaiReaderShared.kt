package com.nyyrox.aniverse.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.config.ExtensionKind
import com.nyyrox.aniverse.data.config.ExternalRepoPluginEntry
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.ui.screens.HomePalette
import com.nyyrox.aniverse.ui.screens.SectionTitle
import com.nyyrox.aniverse.ui.screens.rememberHomePalette
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

object ZenkaiReaderTokens {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val edge = 18.dp
    val xl = 32.dp
    val cardRadius = 22.dp
    val innerRadius = 14.dp
}

/**
 * Direction-aware 3D page-flipping transition for HorizontalPager (supports both RTL and LTR).
 * Cleanly becomes a no-op when [enabled] is false.
 */
fun Modifier.zenkaiPageFlipTransition(
    pagerState: PagerState,
    page: Int,
    isRtl: Boolean,
    enabled: Boolean
): Modifier {
    if (!enabled) return this
    return this.graphicsLayer {
        val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
        val clamped = offset.coerceIn(-1f, 1f)
        cameraDistance = 14f * density
        val dir = if (isRtl) -1f else 1f
        if (clamped < 0f) {
            // Exiting / turning page
            transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, 0.5f)
            rotationY = clamped * 48f * dir
            alpha = (1f - clamped.absoluteValue * 0.35f).coerceIn(0.45f, 1f)
        } else {
            // Entering page from underneath
            transformOrigin = TransformOrigin(if (isRtl) 0f else 1f, 0.5f)
            rotationY = clamped * 28f * dir
            val scale = 1f - (clamped.absoluteValue * 0.06f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - clamped.absoluteValue * 0.25f).coerceIn(0.55f, 1f)
        }
    }
}

/**
 * Recommended & Installed JS Extensions strip for Manga/Novel Home & Detail screens.
 * Automatically syncs curated repos when none of [kind] are installed yet.
 */
@Composable
internal fun ZenkaiRecommendedSourcesStrip(
    p: HomePalette,
    kindLabel: String,
    kind: ExtensionKind,
    onOpenExtensionsSheet: (() -> Unit)? = null,
    onSourceInstalled: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installed by ZenkaiPluginManager.installedExtensions.collectAsState()
    val externalEntries by ZenkaiPluginManager.externalEntries.collectAsState()
    val isSyncing by ZenkaiPluginManager.isSyncing.collectAsState()
    var installingUrls by remember { mutableStateOf<Set<String>>(emptySet()) }

    val installedKind = remember(installed, kind) {
        installed.filter { it.kind == kind && it.enabled }
    }
    val recommended = remember(externalEntries, installed, kind) {
        val installedNames = installed.map { it.name.lowercase() }.toSet()
        externalEntries
            .filter { it.pluginKind == kind && it.name.lowercase() !in installedNames }
            .sortedBy { entry ->
                when {
                    entry.lang.equals("en", ignoreCase = true) -> 0
                    entry.lang.equals("all", ignoreCase = true) -> 1
                    else -> 2
                }
            }
            .take(12)
    }

    LaunchedEffect(kind, installedKind.size) {
        if (installedKind.isEmpty() && recommended.isEmpty()) {
            ZenkaiPluginManager.ensureRecommendedKindReposSynced(context, kind)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle(
            title = if (installedKind.isNotEmpty()) "Installed $kindLabel Sources" else "Recommended $kindLabel Sources",
            p = p,
            subtitle = if (installedKind.isNotEmpty()) {
                "${installedKind.size} active extension(s) · Tap to manage"
            } else {
                "Install a JS extension to read chapters & pages"
            },
            onSeeAll = onOpenExtensionsSheet
        )
        Spacer(Modifier.height(ZenkaiReaderTokens.s))

        if (installedKind.isEmpty() && recommended.isEmpty() && isSyncing) {
            Row(
                modifier = Modifier
                    .padding(horizontal = ZenkaiReaderTokens.edge)
                    .clip(RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
                    .background(p.flatFill)
                    .border(1.dp, p.glassBorder, RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.accentA)
                Text("Fetching recommended $kindLabel extensions...", color = p.textSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = ZenkaiReaderTokens.edge),
                horizontalArrangement = Arrangement.spacedBy(ZenkaiReaderTokens.s)
            ) {
                items(installedKind, key = { "inst_${it.serverId}" }) { ext ->
                    Surface(
                        shape = CircleShape,
                        color = p.accentA,
                        contentColor = p.onAccent,
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clickable { onOpenExtensionsSheet?.invoke() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(15.dp))
                            Text(
                                text = ext.name,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                        }
                    }
                }
                items(recommended, key = { "rec_${it.downloadUrl}_${it.internalName}" }) { entry ->
                    val key = entry.downloadUrl.ifBlank { entry.internalName }
                    val isInstalling = key in installingUrls
                    Surface(
                        shape = CircleShape,
                        color = p.flatFill,
                        contentColor = p.text,
                        border = BorderStroke(1.dp, p.glassBorder),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clickable(enabled = !isInstalling) {
                                installingUrls = installingUrls + key
                                scope.launch {
                                    val res = ZenkaiPluginManager.installCatalogEntry(context, entry)
                                    installingUrls = installingUrls - key
                                    Toast.makeText(
                                        context,
                                        res.fold(onSuccess = { "Installed ${it.name}" }, onFailure = { it.message ?: "Install failed" }),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    if (res.isSuccess) onSourceInstalled?.invoke()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isInstalling) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = p.accentA)
                            } else {
                                Icon(Icons.Default.Download, null, tint = p.accentA, modifier = Modifier.size(15.dp))
                            }
                            Text(
                                text = entry.name,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared Material 3 Detail Hero & 4-Button Action Bar (matching Mihon hierarchy + Zenkai HomePalette).
 */
@Composable
internal fun ZenkaiDetailHeaderCard(
    p: HomePalette,
    coverUrl: String?,
    title: String,
    author: String?,
    statusLine: String,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpenSources: () -> Unit,
    onDownloadClick: () -> Unit,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiReaderTokens.edge)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZenkaiReaderTokens.l),
            verticalAlignment = Alignment.Top
        ) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(120.dp)
                    .height(175.dp)
                    .clip(RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
                    .background(p.flatFill)
                    .border(1.dp, p.glassBorder, RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.text,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 25.sp
                )
                if (!author.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Person, null, tint = p.textSub, modifier = Modifier.size(15.dp))
                        Text(
                            text = author,
                            fontSize = 13.sp,
                            color = p.textSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = statusLine,
                    fontSize = 12.5.sp,
                    color = p.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(ZenkaiReaderTokens.l))

        // 4 equal-width M3 action buttons (48dp+ touch targets, never overflowing)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZenkaiReaderTokens.s)
        ) {
            ZenkaiDetailActionTile(
                p = p,
                icon = if (isBookmarked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                label = if (isBookmarked) "In Library" else "Library",
                highlighted = isBookmarked,
                onClick = onToggleBookmark,
                modifier = Modifier.weight(1f)
            )
            ZenkaiDetailActionTile(
                p = p,
                icon = Icons.Outlined.Extension,
                label = "Sources",
                highlighted = false,
                onClick = onOpenSources,
                modifier = Modifier.weight(1f)
            )
            ZenkaiDetailActionTile(
                p = p,
                icon = Icons.Outlined.Download,
                label = "Download",
                highlighted = false,
                onClick = onDownloadClick,
                modifier = Modifier.weight(1f)
            )
            ZenkaiDetailActionTile(
                p = p,
                icon = Icons.Outlined.FilterList,
                label = "Filter",
                highlighted = false,
                onClick = onFilterClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ZenkaiDetailActionTile(
    p: HomePalette,
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
            .background(if (highlighted) p.accentA.copy(alpha = 0.14f) else p.flatFill)
            .border(1.dp, if (highlighted) p.accentA else p.glassBorder, RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) p.accentA else p.textSub,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            color = if (highlighted) p.accentA else p.textSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Shared spacious single-column Material 3 Chapter row (56dp+ height, 48dp download button).
 */
@Composable
internal fun ZenkaiChapterRow(
    p: HomePalette,
    title: String,
    subtitle: String?,
    isRead: Boolean,
    isCurrent: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
            .background(if (isCurrent) p.accentA.copy(alpha = 0.12f) else p.flatFill)
            .border(1.dp, if (isCurrent) p.accentA else p.glassBorder, RoundedCornerShape(ZenkaiReaderTokens.innerRadius))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isCurrent -> p.accentA
                        isRead -> p.textMuted
                        else -> p.text
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isCurrent) {
                    Surface(
                        shape = CircleShape,
                        color = p.accentA,
                        contentColor = p.onAccent
                    ) {
                        Text(
                            text = "CURRENT",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = p.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onDownloadClick,
            modifier = Modifier.size(48.dp)
        ) {
            when {
                isDownloading -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = p.accentA)
                isDownloaded -> Icon(Icons.Default.CheckCircle, "Downloaded", tint = p.accentA, modifier = Modifier.size(20.dp))
                else -> Icon(Icons.Outlined.DownloadForOffline, "Download chapter", tint = p.textSub, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * Shared Chapter Filter ModalBottomSheet (Unread, Downloaded, Sort Order).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ZenkaiChapterFilterSheet(
    unreadOnly: Boolean,
    downloadedOnly: Boolean,
    sortDescending: Boolean,
    onToggleUnread: (Boolean) -> Unit,
    onToggleDownloaded: (Boolean) -> Unit,
    onChangeSort: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val p = rememberHomePalette()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = p.flatFill,
        contentColor = p.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ZenkaiReaderTokens.edge, vertical = ZenkaiReaderTokens.m),
            verticalArrangement = Arrangement.spacedBy(ZenkaiReaderTokens.m)
        ) {
            Text("Filter & Sort Chapters", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.text)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = unreadOnly,
                    onClick = { onToggleUnread(!unreadOnly) },
                    label = { Text("Unread", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                FilterChip(
                    selected = downloadedOnly,
                    onClick = { onToggleDownloaded(!downloadedOnly) },
                    label = { Text("Downloaded", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
            Text("Sort Order", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.textSub)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = sortDescending,
                    onClick = { onChangeSort(true) },
                    label = { Text("Newest First", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                FilterChip(
                    selected = !sortDescending,
                    onClick = { onChangeSort(false) },
                    label = { Text("Oldest First", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Unified 3-Tab Material 3 Reader Settings Sheet (Reading mode, General, Display)
 * shared by both Manga & Novel Readers. Zero overflowing buttons via FlowRow + maxLines = 1.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ZenkaiUnifiedReaderSettingsSheet(
    title: String,
    isNovel: Boolean,
    // Reading Mode Tab
    readingModeOptions: List<Pair<String, String>>, // key to label
    selectedReadingMode: String,
    onSelectReadingMode: (String) -> Unit,
    tapZoneMode: String,
    onSelectTapZoneMode: (String) -> Unit,
    // Manga-specific Reading Mode options
    scaleOptions: List<Pair<String, String>> = emptyList(),
    selectedScale: String = "",
    onSelectScale: (String) -> Unit = {},
    gapOptions: List<Pair<Int, String>> = emptyList(),
    selectedGapIdx: Int = 1,
    onSelectGapIdx: (Int) -> Unit = {},
    // Novel-specific Typography options
    fontSize: Float = 17f,
    onFontSizeChange: (Float) -> Unit = {},
    fontFamilyOptions: List<Pair<String, String>> = emptyList(),
    selectedFontFamily: String = "",
    onSelectFontFamily: (String) -> Unit = {},
    lineHeightOptions: List<Pair<Float, String>> = emptyList(),
    selectedLineHeight: Float = 1.75f,
    onSelectLineHeight: (Float) -> Unit = {},
    // General Tab
    bgOptions: List<Pair<String, Color>>,
    selectedBgIndex: Int,
    onSelectBgIndex: (Int) -> Unit,
    pageFlipAnimation: Boolean,
    onTogglePageFlipAnimation: (Boolean) -> Unit,
    showPageNumber: Boolean,
    onToggleShowPageNumber: (Boolean) -> Unit,
    fullscreen: Boolean,
    onToggleFullscreen: (Boolean) -> Unit,
    keepScreenOn: Boolean,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    // Display / Filter Tab
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
    filterOptions: List<Pair<String, String>> = emptyList(), // e.g. NONE, GRAYSCALE, INVERTED or PLAIN, PAPER, LINED
    selectedFilter: String = "",
    onSelectFilter: (String) -> Unit = {},
    indentParagraphs: Boolean = true,
    onToggleIndentParagraphs: (Boolean) -> Unit = {},
    onOpenTtsSheet: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val p = rememberHomePalette()
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Reading mode", "General", "Display")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = p.flatFill,
        contentColor = p.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            PrimaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = p.flatFill,
                contentColor = p.accentA
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiReaderTokens.edge, vertical = ZenkaiReaderTokens.l),
                verticalArrangement = Arrangement.spacedBy(ZenkaiReaderTokens.m)
            ) {
                when (activeTab) {
                    0 -> {
                        SettingsLabel(p, "Reading mode")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            readingModeOptions.forEach { (key, label) ->
                                SettingsPillChip(p, label, selectedReadingMode == key) {
                                    onSelectReadingMode(key)
                                }
                            }
                        }

                        SettingsLabel(p, "Tap zones")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("DEFAULT" to "Default", "EDGE" to "Edge", "DISABLED" to "Disabled").forEach { (k, lbl) ->
                                SettingsPillChip(p, lbl, tapZoneMode == k) { onSelectTapZoneMode(k) }
                            }
                        }

                        if (!isNovel) {
                            if (scaleOptions.isNotEmpty()) {
                                SettingsLabel(p, "Scale type")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    scaleOptions.forEach { (k, lbl) ->
                                        SettingsPillChip(p, lbl, selectedScale == k) { onSelectScale(k) }
                                    }
                                }
                            }
                            if (gapOptions.isNotEmpty()) {
                                SettingsLabel(p, "Page spacing")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    gapOptions.forEach { (idx, lbl) ->
                                        SettingsPillChip(p, lbl, selectedGapIdx == idx) { onSelectGapIdx(idx) }
                                    }
                                }
                            }
                        } else {
                            SettingsLabel(p, "Font size · ${fontSize.toInt()}sp")
                            Slider(
                                value = fontSize,
                                onValueChange = onFontSizeChange,
                                valueRange = 12f..28f,
                                colors = SliderDefaults.colors(thumbColor = p.accentA, activeTrackColor = p.accentA)
                            )
                            if (fontFamilyOptions.isNotEmpty()) {
                                SettingsLabel(p, "Font family")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    fontFamilyOptions.forEach { (k, lbl) ->
                                        SettingsPillChip(p, lbl, selectedFontFamily == k) { onSelectFontFamily(k) }
                                    }
                                }
                            }
                            if (lineHeightOptions.isNotEmpty()) {
                                SettingsLabel(p, "Line spacing")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    lineHeightOptions.forEach { (lh, lbl) ->
                                        SettingsPillChip(p, lbl, kotlin.math.abs(selectedLineHeight - lh) < 0.05f) {
                                            onSelectLineHeight(lh)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        SettingsLabel(p, "Background color")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            bgOptions.forEachIndexed { idx, (name, swatchColor) ->
                                val selected = idx == selectedBgIndex
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) p.accentA.copy(alpha = 0.16f) else p.chipBg,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) p.accentA else p.glassBorder
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clickable { onSelectBgIndex(idx) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(1.dp, p.textMuted, CircleShape)
                                        )
                                        Text(
                                            text = name,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = p.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        SettingsSwitchRow(
                            p = p,
                            title = "Page flip animation (RTL & LTR)",
                            subtitle = "3D page turn transition when swiping pages",
                            checked = pageFlipAnimation,
                            onCheckedChange = onTogglePageFlipAnimation
                        )
                        SettingsSwitchRow(
                            p = p,
                            title = "Show page / progress number",
                            subtitle = null,
                            checked = showPageNumber,
                            onCheckedChange = onToggleShowPageNumber
                        )
                        SettingsSwitchRow(
                            p = p,
                            title = "Fullscreen immersive mode",
                            subtitle = null,
                            checked = fullscreen,
                            onCheckedChange = onToggleFullscreen
                        )
                        SettingsSwitchRow(
                            p = p,
                            title = "Keep screen on",
                            subtitle = null,
                            checked = keepScreenOn,
                            onCheckedChange = onToggleKeepScreenOn
                        )
                    }

                    2 -> {
                        SettingsLabel(p, "Custom brightness · ${(brightness * 100).toInt()}%")
                        Slider(
                            value = brightness,
                            onValueChange = onBrightnessChange,
                            valueRange = 0.25f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = p.accentA, activeTrackColor = p.accentA)
                        )
                        if (filterOptions.isNotEmpty()) {
                            SettingsLabel(p, if (isNovel) "Paper style" else "Color filter")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                filterOptions.forEach { (k, lbl) ->
                                    SettingsPillChip(p, lbl, selectedFilter == k) { onSelectFilter(k) }
                                }
                            }
                        }
                        if (isNovel) {
                            SettingsSwitchRow(
                                p = p,
                                title = "Indent paragraphs",
                                subtitle = null,
                                checked = indentParagraphs,
                                onCheckedChange = onToggleIndentParagraphs
                            )
                            if (onOpenTtsSheet != null) {
                                FilledTonalButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenTtsSheet()
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.RecordVoiceOver, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Voice / TTS Settings", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsLabel(p: HomePalette, text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = p.textSub,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SettingsPillChip(
    p: HomePalette,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) p.accentA else p.chipBg,
        contentColor = if (selected) p.onAccent else p.text,
        border = BorderStroke(1.dp, if (selected) p.accentA else p.glassBorder),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    p: HomePalette,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = p.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = p.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.onAccent,
                checkedTrackColor = p.accentA,
                uncheckedThumbColor = p.textSub,
                uncheckedTrackColor = p.chipBg
            )
        )
    }
}
