package com.nyyrox.aniverse.ui2.library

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

private val Context.watchlistDataStore by preferencesDataStore(name = "zenkai_watchlist")

enum class WatchStatus(val label: String) {
    WATCHING("Watching"),
    PLAN_TO_WATCH("Plan to Watch"),
    COMPLETED("Completed"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped"),
}

@Serializable
data class WatchlistEntry(
    val id: String,
    val mediaName: String,
    val title: String,
    val subtitle: String = "",
    val imageUrl: String? = null,
    val statusName: String = WatchStatus.PLAN_TO_WATCH.name,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val media: Media
        get() = runCatching { Media.valueOf(mediaName) }.getOrDefault(Media.ANIME)

    val status: WatchStatus
        get() = runCatching { WatchStatus.valueOf(statusName) }.getOrDefault(WatchStatus.PLAN_TO_WATCH)
}

object WatchlistStore {
    private val KEY_WATCHLIST = stringPreferencesKey("watchlist_v1")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun observe(context: Context): Flow<List<WatchlistEntry>> =
        context.watchlistDataStore.data.map { prefs ->
            val raw = prefs[KEY_WATCHLIST] ?: return@map emptyList()
            runCatching { json.decodeFromString<List<WatchlistEntry>>(raw) }
                .getOrDefault(emptyList())
                .sortedByDescending { it.updatedAtMs }
        }

    suspend fun setStatus(
        context: Context,
        id: String,
        media: Media,
        title: String,
        subtitle: String,
        imageUrl: String?,
        status: WatchStatus,
    ) {
        if (id.isBlank() || title.isBlank()) return
        context.watchlistDataStore.edit { prefs ->
            val current = prefs[KEY_WATCHLIST]
                ?.let { runCatching { json.decodeFromString<List<WatchlistEntry>>(it) }.getOrDefault(emptyList()) }
                .orEmpty()
                .filterNot { it.id == id && it.mediaName == media.name }
            val entry = WatchlistEntry(
                id = id,
                mediaName = media.name,
                title = title,
                subtitle = subtitle,
                imageUrl = imageUrl,
                statusName = status.name,
                updatedAtMs = System.currentTimeMillis(),
            )
            prefs[KEY_WATCHLIST] = json.encodeToString(listOf(entry) + current)
        }
    }

    suspend fun remove(context: Context, id: String, media: Media) {
        context.watchlistDataStore.edit { prefs ->
            val current = prefs[KEY_WATCHLIST]
                ?.let { runCatching { json.decodeFromString<List<WatchlistEntry>>(it) }.getOrDefault(emptyList()) }
                .orEmpty()
                .filterNot { it.id == id && it.mediaName == media.name }
            prefs[KEY_WATCHLIST] = json.encodeToString(current)
        }
    }
}
