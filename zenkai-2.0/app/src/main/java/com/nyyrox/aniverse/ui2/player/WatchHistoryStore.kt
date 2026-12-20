package com.nyyrox.aniverse.ui2.player

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nyyrox.aniverse.ui2.home.Media
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.watchHistoryDataStore by preferencesDataStore(name = "zenkai_watch_history")

@Serializable
data class WatchHistoryItem(
    val id: String,
    val mediaName: String,
    val title: String,
    val imageUrl: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val episodeTitle: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val media: Media
        get() = runCatching { Media.valueOf(mediaName) }.getOrDefault(Media.ANIME)

    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

object WatchHistoryStore {
    private val KEY_HISTORY = stringPreferencesKey("watch_history_v1")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun observe(context: Context): Flow<List<WatchHistoryItem>> =
        context.watchHistoryDataStore.data.map { prefs ->
            val raw = prefs[KEY_HISTORY] ?: return@map emptyList()
            runCatching { json.decodeFromString<List<WatchHistoryItem>>(raw) }
                .getOrDefault(emptyList())
                .sortedByDescending { it.updatedAtMs }
        }

    suspend fun save(context: Context, entry: WatchHistoryItem) {
        if (entry.id.isBlank() || entry.title.isBlank()) return
        context.watchHistoryDataStore.edit { prefs ->
            val current = prefs[KEY_HISTORY]
                ?.let { runCatching { json.decodeFromString<List<WatchHistoryItem>>(it) }.getOrDefault(emptyList()) }
                .orEmpty()
                .filterNot {
                    it.id == entry.id &&
                        it.mediaName == entry.mediaName &&
                        it.season == entry.season &&
                        it.episode == entry.episode
                }
            val updated = (listOf(entry.copy(updatedAtMs = System.currentTimeMillis())) + current).take(40)
            prefs[KEY_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun removeShow(context: Context, id: String, mediaName: String) {
        context.watchHistoryDataStore.edit { prefs ->
            val current = prefs[KEY_HISTORY]
                ?.let { runCatching { json.decodeFromString<List<WatchHistoryItem>>(it) }.getOrDefault(emptyList()) }
                .orEmpty()
                .filterNot { it.id == id && it.mediaName == mediaName }
            prefs[KEY_HISTORY] = json.encodeToString(current)
        }
    }

    suspend fun getSavedPosition(
        context: Context,
        id: String,
        mediaName: String,
        season: Int,
        episode: Int,
    ): Long {
        var found = 0L
        context.watchHistoryDataStore.edit { prefs ->
            val list = prefs[KEY_HISTORY]
                ?.let { runCatching { json.decodeFromString<List<WatchHistoryItem>>(it) }.getOrDefault(emptyList()) }
                .orEmpty()
            found = list.firstOrNull {
                it.id == id && it.mediaName == mediaName && it.season == season && it.episode == episode
            }?.positionMs ?: 0L
        }
        return found
    }
}
