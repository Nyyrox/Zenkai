package com.nyyrox.aniverse.ui2.search

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nyyrox.aniverse.ui2.home.Media
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.searchPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenkai_search_prefs")

class SearchPrefsStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val recentKey = stringPreferencesKey("recent_queries_v1")
    private val chipKey = stringPreferencesKey("search_selected_chip_v1")

    val recentQueries: Flow<List<String>> = context.searchPrefsDataStore.data.map { prefs ->
        val raw = prefs[recentKey] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrElse { emptyList() }
    }

    val selectedChip: Flow<Media?> = context.searchPrefsDataStore.data.map { prefs ->
        val name = prefs[chipKey] ?: return@map null
        Media.entries.firstOrNull { it.name == name }
    }

    suspend fun recordRecentQuery(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.searchPrefsDataStore.edit { prefs ->
            val current = prefs[recentKey]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrElse { emptyList() }
            }.orEmpty()
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) })
                .take(MAX_RECENT)
            prefs[recentKey] = json.encodeToString(updated)
        }
    }

    suspend fun clearRecentQueries() {
        context.searchPrefsDataStore.edit { prefs ->
            prefs.remove(recentKey)
        }
    }

    suspend fun saveSelectedChip(media: Media?) {
        context.searchPrefsDataStore.edit { prefs ->
            if (media == null) prefs.remove(chipKey) else prefs[chipKey] = media.name
        }
    }

    companion object {
        const val MAX_RECENT = 10
    }
}
