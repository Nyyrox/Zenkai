package com.nyyrox.aniverse.ui2.settings

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class MusicQualityOption(val label: String) {
    AUTO("Auto"),
    HIGH("High"),
    LOSSLESS("Lossless"),
}

@Serializable
data class MusicSettingsState(
    val quality: MusicQualityOption = MusicQualityOption.AUTO,
    val crossfadeSeconds: Int = 0,
    val keepPlaying: Boolean = true,
    val runInBackground: Boolean = true,
    val mixWithOtherApps: Boolean = false,
    val resumeBluetooth: Boolean = true,
    val pauseWhenMuted: Boolean = false,
    val savePlaybackState: Boolean = true,
    val persistentShuffle: Boolean = false,
    val skipSilence: Boolean = false,
    val dontSkipOnFailure: Boolean = false,
    val showFormatBadge: Boolean = true,
    val showSampleRate: Boolean = false,
    val syncLyricsWithVideo: Boolean = true,
    val romanizeLyrics: Boolean = false,
    val lyricsTranslations: Boolean = false,
    val floatingLyrics: Boolean = false,
    val animatedCanvas: Boolean = true,
    val canvasWifiOnly: Boolean = false,
    val sourcePriority: List<String> = listOf("monochrome", "jiosaavn", "innertubex", "youtube_ios", "youtube_fallback"),
)

private val Context.musicSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenkai_music_settings_prefs")

class MusicSettingsStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val key = stringPreferencesKey("music_settings_v1")

    val state: Flow<MusicSettingsState> = context.musicSettingsDataStore.data.map { prefs ->
        val raw = prefs[key] ?: return@map MusicSettingsState()
        runCatching { json.decodeFromString<MusicSettingsState>(raw) }.getOrElse { MusicSettingsState() }
    }

    suspend fun save(state: MusicSettingsState) {
        context.musicSettingsDataStore.edit { it[key] = json.encodeToString(state) }
    }
}

class MusicSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = MusicSettingsStore(application.applicationContext)

    val state: StateFlow<MusicSettingsState> = store.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MusicSettingsState(),
    )

    fun update(transform: (MusicSettingsState) -> MusicSettingsState) {
        val next = transform(state.value)
        viewModelScope.launch { store.save(next) }
    }
}
