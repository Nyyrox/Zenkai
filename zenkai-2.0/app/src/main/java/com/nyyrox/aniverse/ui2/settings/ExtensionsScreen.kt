package com.nyyrox.aniverse.ui2.settings

import android.app.Application
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ExtensionCategory(val label: String) {
    ALL("All"),
    ANIME("Anime"),
    MOVIES_TV("Movies & Series"),
    MANGA("Manga"),
    NOVELS("Novels"),
    MUSIC("Music"),
    LIVE_TV("Live TV"),
}

@Serializable
enum class ExtensionType(val badge: String) {
    BUILTIN("Built-in"),
    CS3("CS3"),
    ANIYOMI("Aniyomi"),
    STREMIO("Stremio"),
}

@Serializable
data class CustomExtensionEntry(
    val id: String,
    val name: String,
    val url: String,
    val type: ExtensionType,
    val categoryName: String = ExtensionCategory.MOVIES_TV.name,
)

@Immutable
data class ExtensionSourceSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: ExtensionCategory,
    val icon: ImageVector,
    val type: ExtensionType = ExtensionType.BUILTIN,
    val isCustom: Boolean = false,
    val url: String = "",
    val defaultEnabled: Boolean = true,
)

object ExtensionCatalog {
    val all: List<ExtensionSourceSpec> = listOf(
        ExtensionSourceSpec("flixcloud", "FlixCloud", "Direct multi-audio HLS anime streams", ExtensionCategory.ANIME, Icons.Outlined.LiveTv),
        ExtensionSourceSpec("megaplay", "MegaPlay", "Direct anime stream with captions", ExtensionCategory.ANIME, Icons.Outlined.LiveTv),
        ExtensionSourceSpec("vidstream", "Vidstream", "High-speed anime fallback server", ExtensionCategory.ANIME, Icons.Outlined.LiveTv),
        ExtensionSourceSpec("acdn", "ACDN (Mapped)", "AniBridge mapped anime mirror", ExtensionCategory.ANIME, Icons.Outlined.LiveTv),
        ExtensionSourceSpec("anilist", "AniList", "Primary anime & manga GraphQL catalog + tracker", ExtensionCategory.ANIME, Icons.Outlined.Public),
        ExtensionSourceSpec("mal_jikan", "MyAnimeList (Jikan)", "MAL metadata, rankings, and sync", ExtensionCategory.ANIME, Icons.Outlined.Public),
        ExtensionSourceSpec("kitsu", "Kitsu", "Fallback anime catalog & episode metadata", ExtensionCategory.ANIME, Icons.Outlined.Public),
        ExtensionSourceSpec("tmdb", "TMDB", "Movies, series, trending, cast & episode stills", ExtensionCategory.MOVIES_TV, Icons.Outlined.Movie),
        ExtensionSourceSpec("moviebox", "MovieBox", "Direct HD movies & series MP4/HLS streams", ExtensionCategory.MOVIES_TV, Icons.Outlined.LiveTv),
        ExtensionSourceSpec("mangadex", "MangaDex", "Multilingual manga catalog & chapters", ExtensionCategory.MANGA, Icons.AutoMirrored.Outlined.MenuBook),
        ExtensionSourceSpec("weebcentral", "WeebCentral / ComicK / Asura", "High-speed manga & manhwa sources", ExtensionCategory.MANGA, Icons.AutoMirrored.Outlined.MenuBook),
        ExtensionSourceSpec("novelfire_lnori", "NovelFire / Lnori / RoyalRoad", "Light novel & web novel sources", ExtensionCategory.NOVELS, Icons.Outlined.Book),
        ExtensionSourceSpec("innertubex", "InnerTubeX", "Music search, charts & audio streams", ExtensionCategory.MUSIC, Icons.Outlined.MusicNote),
        ExtensionSourceSpec("monochrome", "Lossless", "Verified FLAC lossless music source", ExtensionCategory.MUSIC, Icons.Outlined.MusicNote),
        ExtensionSourceSpec("jiosaavn", "JioSaavn", "320 kbps M4A music source", ExtensionCategory.MUSIC, Icons.Outlined.MusicNote),
        ExtensionSourceSpec("jiotv", "Live TV", "HLS live television channels", ExtensionCategory.LIVE_TV, Icons.Outlined.LiveTv),
    )

    val defaultDisabledIds: Set<String> = emptySet()
}

private val Context.extensionsDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenkai_extensions_prefs")

class ExtensionsViewModel(application: Application) : AndroidViewModel(application) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val disabledKey = stringSetPreferencesKey("disabled_extensions_v1")
    private val customKey = stringPreferencesKey("custom_extensions_v1")
    private val priorityKey = stringPreferencesKey("extension_priority_v1")

    val disabledIds: Flow<Set<String>> = application.applicationContext.extensionsDataStore.data
        .map { it[disabledKey] ?: ExtensionCatalog.defaultDisabledIds }

    val disabledState: StateFlow<Set<String>> = disabledIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptySet(),
    )

    val customExtensions: StateFlow<List<CustomExtensionEntry>> = application.applicationContext.extensionsDataStore.data
        .map { prefs ->
            val raw = prefs[customKey] ?: return@map emptyList()
            runCatching { json.decodeFromString<List<CustomExtensionEntry>>(raw) }.getOrDefault(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val priorityOrder: StateFlow<List<String>> = application.applicationContext.extensionsDataStore.data
        .map { prefs ->
            val raw = prefs[priorityKey] ?: return@map emptyList()
            runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            getApplication<Application>().applicationContext.extensionsDataStore.edit { prefs ->
                val cur = prefs[disabledKey] ?: emptySet()
                prefs[disabledKey] = if (enabled) cur - id else cur + id
            }
        }
    }

    fun addCustomExtension(name: String, url: String, type: ExtensionType, category: ExtensionCategory) {
        val cleanUrl = url.trim()
        val cleanName = name.trim().ifBlank { type.badge + " Extension" }
        if (!cleanUrl.startsWith("http")) return
        viewModelScope.launch {
            val id = "custom_${type.name.lowercase()}_${cleanUrl.hashCode().toUInt().toString(16)}"
            val entry = CustomExtensionEntry(id, cleanName, cleanUrl, type, category.name)
            getApplication<Application>().applicationContext.extensionsDataStore.edit { prefs ->
                val current = runCatching {
                    prefs[customKey]?.let { json.decodeFromString<List<CustomExtensionEntry>>(it) }
                }.getOrNull().orEmpty()
                val updated = (current.filterNot { it.id == id } + entry)
                prefs[customKey] = json.encodeToString(updated)
            }
        }
    }

    fun removeCustomExtension(id: String) {
        viewModelScope.launch {
            getApplication<Application>().applicationContext.extensionsDataStore.edit { prefs ->
                val current = runCatching {
                    prefs[customKey]?.let { json.decodeFromString<List<CustomExtensionEntry>>(it) }
                }.getOrNull().orEmpty()
                prefs[customKey] = json.encodeToString(current.filterNot { it.id == id })
                prefs[disabledKey] = (prefs[disabledKey] ?: emptySet()) - id
            }
        }
    }

    fun movePriority(id: String, direction: Int, allIds: List<String>) {
        viewModelScope.launch {
            val current = priorityOrder.value.ifEmpty { allIds }.toMutableList()
            allIds.forEach { if (it !in current) current.add(it) }
            val idx = current.indexOf(id)
            val target = idx + direction
            if (idx !in current.indices || target !in current.indices) return@launch
            val tmp = current[idx]
            current[idx] = current[target]
            current[target] = tmp
            getApplication<Application>().applicationContext.extensionsDataStore.edit { prefs ->
                prefs[priorityKey] = json.encodeToString(current)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsExtensionsScreen(
    disabledIds: Set<String>,
    onToggleExtension: (String, Boolean) -> Unit,
    customExtensions: List<CustomExtensionEntry> = emptyList(),
    priorityOrder: List<String> = emptyList(),
    onAddExtension: (String, String, ExtensionType, ExtensionCategory) -> Unit = { _, _, _, _ -> },
    onRemoveExtension: (String) -> Unit = {},
    onMovePriority: (String, Int, List<String>) -> Unit = { _, _, _ -> },
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    var selectedCategory by remember { mutableStateOf(ExtensionCategory.ALL) }
    var search by remember { mutableStateOf("") }
    var showAddSheet by remember { mutableStateOf(false) }

    val customSpecs = customExtensions.map { c ->
        val cat = runCatching { ExtensionCategory.valueOf(c.categoryName) }.getOrDefault(ExtensionCategory.MOVIES_TV)
        ExtensionSourceSpec(
            id = c.id,
            name = c.name,
            subtitle = c.url,
            category = cat,
            icon = Icons.Outlined.Extension,
            type = c.type,
            isCustom = true,
            url = c.url,
        )
    }

    val combined = remember(customSpecs, priorityOrder) {
        val all = customSpecs + ExtensionCatalog.all
        if (priorityOrder.isEmpty()) all
        else all.sortedBy { spec ->
            priorityOrder.indexOf(spec.id).let { if (it < 0) Int.MAX_VALUE else it }
        }
    }
    val allIds = combined.map { it.id }

    val visible = combined.filter { spec ->
        val okCat = selectedCategory == ExtensionCategory.ALL || spec.category == selectedCategory
        val okSearch = search.isBlank() ||
            spec.name.contains(search, true) ||
            spec.subtitle.contains(search, true) ||
            spec.type.badge.contains(search, true)
        okCat && okSearch
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp,
        ),
    ) {
        item(key = "ext_top_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF1A1A1C))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Search, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (search.isEmpty()) {
                            Text("Search extensions & sources...", color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            cursorBrush = SolidColor(Color.White),
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontFamily = ZenkaiInterFontFamily),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.Close, "Clear", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            haptics?.play(HapticCue.SHEET_OPEN)
                            showAddSheet = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add extension", tint = Color.Black, modifier = Modifier.size(22.dp))
                }
            }
        }

        item(key = "ext_cats") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExtensionCategory.entries.forEach { cat ->
                    ZenkaiChip(
                        label = cat.label,
                        selected = selectedCategory == cat,
                        onClick = {
                            haptics?.play(HapticCue.TAP)
                            selectedCategory = cat
                        },
                    )
                }
            }
        }

        item(key = "ext_group_label") {
            SettingsGroupLabel("Installed & priority (${visible.size})")
        }

        itemsIndexed(visible, key = { _, s -> s.id }) { idx, spec ->
            val enabled = spec.id !in disabledIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 5.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF161618))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(spec.icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = spec.name,
                            color = Color.White.copy(alpha = if (enabled) 0.95f else 0.45f),
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(spec.type.badge, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = spec.subtitle,
                        color = ZenkaiTokens.TextSubtitle,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column {
                    IconButton(
                        onClick = { haptics?.play(HapticCue.TICK); onMovePriority(spec.id, -1, allIds) },
                        enabled = idx > 0,
                        modifier = Modifier.size(26.dp),
                    ) {
                        Icon(Icons.Outlined.ArrowUpward, "Move up", tint = Color.White.copy(alpha = if (idx > 0) 0.72f else 0.2f), modifier = Modifier.size(15.dp))
                    }
                    IconButton(
                        onClick = { haptics?.play(HapticCue.TICK); onMovePriority(spec.id, 1, allIds) },
                        enabled = idx < visible.lastIndex,
                        modifier = Modifier.size(26.dp),
                    ) {
                        Icon(Icons.Outlined.ArrowDownward, "Move down", tint = Color.White.copy(alpha = if (idx < visible.lastIndex) 0.72f else 0.2f), modifier = Modifier.size(15.dp))
                    }
                }
                if (spec.isCustom) {
                    IconButton(
                        onClick = { haptics?.play(HapticCue.CONFIRM); onRemoveExtension(spec.id) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, "Remove", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        haptics?.play(if (it) HapticCue.TOGGLE_ON else HapticCue.TOGGLE_OFF)
                        onToggleExtension(spec.id, it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = Color.White,
                        uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                        uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                    ),
                )
            }
        }
    }

    if (showAddSheet) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(ExtensionType.CS3) }
        var category by remember { mutableStateOf(ExtensionCategory.MOVIES_TV) }

        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF101012),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text("Add Extension", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(4.dp))
                Text("Install a CS3 repo JSON, Aniyomi extension repo, or Stremio addon manifest URL.", color = ZenkaiTokens.TextSubtitle, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ExtensionType.CS3, ExtensionType.ANIYOMI, ExtensionType.STREMIO).forEach { t ->
                        ZenkaiChip(t.badge, selected = type == t, onClick = { haptics?.play(HapticCue.TAP); type = t })
                    }
                }
                Spacer(Modifier.height(12.dp))

                SheetField(label = "Name", value = name, placeholder = "e.g. StreamPlay Repo", onValueChange = { name = it })
                Spacer(Modifier.height(10.dp))
                SheetField(
                    label = "Manifest / Repo URL",
                    value = url,
                    placeholder = when (type) {
                        ExtensionType.STREMIO -> "https://.../manifest.json"
                        else -> "https://.../repo.json"
                    },
                    onValueChange = { url = it },
                )
                Spacer(Modifier.height(12.dp))

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ExtensionCategory.ANIME, ExtensionCategory.MOVIES_TV, ExtensionCategory.MANGA, ExtensionCategory.LIVE_TV).forEach { c ->
                        ZenkaiChip(c.label, selected = category == c, onClick = { haptics?.play(HapticCue.TAP); category = c })
                    }
                }
                Spacer(Modifier.height(18.dp))

                val canSave = url.trim().startsWith("http")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (canSave) Color.White else Color.White.copy(alpha = 0.2f))
                        .clickable(enabled = canSave) {
                            haptics?.play(HapticCue.CONFIRM)
                            onAddExtension(name, url, type, category)
                            showAddSheet = false
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Add Extension",
                        color = if (canSave) Color.Black else Color.White.copy(alpha = 0.5f),
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
                Spacer(Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun SheetField(label: String, value: String, placeholder: String, onValueChange: (String) -> Unit) {
    Column {
        Text(label, color = ZenkaiTokens.TextSubtitle, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1A1A1C))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(placeholder, color = Color.White.copy(alpha = 0.4f), fontSize = 13.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(Color.White),
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontFamily = ZenkaiInterFontFamily),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
