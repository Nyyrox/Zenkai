package com.nyyrox.aniverse.ui2.settings

import android.app.Application
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsSwitch
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ExtensionCategory(val label: String) {
    ALL("All"),
    ANIME("Anime"),
    MOVIES_TV("Movies & TV"),
    MANGA("Manga"),
    NOVELS("Novels"),
    MUSIC("Music"),
}

@Immutable
data class ExtensionSourceSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: ExtensionCategory,
    val icon: ImageVector,
    val defaultEnabled: Boolean = true,
)

object ExtensionCatalog {
    val all: List<ExtensionSourceSpec> = listOf(
        ExtensionSourceSpec("anilist", "AniList", "Primary anime & manga GraphQL catalog + tracker", ExtensionCategory.ANIME, Icons.Outlined.Public),
        ExtensionSourceSpec("mal_jikan", "MyAnimeList (Jikan)", "MAL metadata, rankings, and sync", ExtensionCategory.ANIME, Icons.Outlined.Public),
        ExtensionSourceSpec("kitsu", "Kitsu", "Fallback anime catalog & episode metadata", ExtensionCategory.ANIME, Icons.Outlined.Public),
        ExtensionSourceSpec("cloudstream_aniyomi", "Aniyomi / CloudStream JS", "External JS & CS3 stream plugins", ExtensionCategory.ANIME, Icons.Outlined.Extension),
        ExtensionSourceSpec("tmdb", "TMDB (aniversee.vercel.app)", "Movies, series, trending & season metadata", ExtensionCategory.MOVIES_TV, Icons.Outlined.Movie),
        ExtensionSourceSpec("moviebox", "MovieBox", "Direct HD movies, series & shorts streams", ExtensionCategory.MOVIES_TV, Icons.Outlined.LiveTv),
        ExtensionSourceSpec("stremio", "Stremio Addons", "Addon manifest & stream resolvers", ExtensionCategory.MOVIES_TV, Icons.Outlined.Extension),
        ExtensionSourceSpec("mangadex", "MangaDex", "Multilingual manga catalog & chapters", ExtensionCategory.MANGA, Icons.Outlined.MenuBook),
        ExtensionSourceSpec("weebcentral", "WeebCentral / ComicK / Asura", "High-speed manga & manhwa sources", ExtensionCategory.MANGA, Icons.Outlined.MenuBook),
        ExtensionSourceSpec("novelfire_lnori", "NovelFire / Lnori / RoyalRoad", "Light novel & web novel sources", ExtensionCategory.NOVELS, Icons.Outlined.Book),
        ExtensionSourceSpec("innertubex", "InnerTubeX (YouTube Music)", "Music search, charts & audio streams", ExtensionCategory.MUSIC, Icons.Outlined.MusicNote),
    )

    val defaultDisabledIds: Set<String> = emptySet()
}

private val Context.extensionsDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenkai_extensions_prefs")

class ExtensionsViewModel(application: Application) : AndroidViewModel(application) {
    private val disabledKey = stringSetPreferencesKey("disabled_extensions_v1")

    val disabledIds: Flow<Set<String>> = application.applicationContext.extensionsDataStore.data
        .map { it[disabledKey] ?: ExtensionCatalog.defaultDisabledIds }

    val disabledState: StateFlow<Set<String>> = disabledIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptySet(),
    )

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            getApplication<Application>().applicationContext.extensionsDataStore.edit { prefs ->
                val cur = prefs[disabledKey] ?: emptySet()
                prefs[disabledKey] = if (enabled) cur - id else cur + id
            }
        }
    }
}

@Composable
fun SettingsExtensionsScreen(
    disabledIds: Set<String>,
    onToggleExtension: (String, Boolean) -> Unit,
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember { mutableStateOf(ExtensionCategory.ALL) }
    val filtered = remember(selectedCategory) {
        if (selectedCategory == ExtensionCategory.ALL) {
            ExtensionCatalog.all
        } else {
            ExtensionCatalog.all.filter { it.category == selectedCategory }
        }
    }
    val grouped = remember(filtered) { filtered.groupBy { it.category } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
        ),
    ) {
        item(key = "ext_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExtensionCategory.entries.forEach { cat ->
                    ZenkaiChip(
                        label = cat.label,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        grouped.forEach { (cat, sources) ->
            item(key = "grp_${cat.name}") {
                SettingsGroupLabel(cat.label)
            }
            items(sources, key = { it.id }) { src ->
                val enabled = src.id !in disabledIds
                SettingsSwitch(
                    title = src.name,
                    subtitle = src.subtitle,
                    icon = src.icon,
                    checked = enabled,
                    onCheckedChange = { onToggleExtension(src.id, it) },
                )
            }
            item(key = "gap_${cat.name}") {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsExtensionsScreenPreview() {
    ZenkaiTheme {
        Column(Modifier.background(ZenkaiTokens.Background)) {
            SettingsExtensionsScreen(
                disabledIds = setOf("stremio"),
                onToggleExtension = { _, _ -> },
            )
        }
    }
}
