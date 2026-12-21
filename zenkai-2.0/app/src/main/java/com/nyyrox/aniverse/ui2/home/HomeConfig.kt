package com.nyyrox.aniverse.ui2.home

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class Media(val label: String) {
    ANIME("Anime"),
    MANGA("Manga"),
    MOVIES("Movies"),
    SERIES("Series"),
    NOVELS("Novels"),
    MUSIC("Music"),
}

@Serializable
enum class SectionKind(val label: String) {
    CONTINUE("Continue"),
    HUB("From the Hub"),
    TRENDING("Trending"),
    NEW("New"),
}

@Serializable
data class Section(
    val id: String,
    val kind: SectionKind,
    val media: Media? = null,
    val on: Boolean,
) {
    fun displayTitle(followedMedia: List<Media> = Media.entries): String = when (kind) {
        SectionKind.CONTINUE -> {
            val hasVideo = followedMedia.any { it == Media.ANIME || it == Media.MOVIES || it == Media.SERIES }
            val hasAudio = Media.MUSIC in followedMedia
            val hasRead = followedMedia.any { it == Media.MANGA || it == Media.NOVELS }
            when {
                hasVideo && hasAudio -> "Recently watched & played"
                hasAudio && !hasVideo && !hasRead -> "Recently played"
                hasRead && !hasVideo && !hasAudio -> "Recently read"
                else -> "Recently watched"
            }
        }
        SectionKind.HUB -> "From the Hub"
        SectionKind.TRENDING -> "Trending ${media?.label.orEmpty()}".trim()
        SectionKind.NEW -> "New ${media?.label.orEmpty()}".trim()
    }
}

@Serializable
data class HomeConfig(
    val media: List<Media> = Media.entries,
    val sections: List<Section> = defaultSections(),
) {
    fun activeSections(): List<Section> =
        sections.filter { it.on && (it.media == null || it.media in media) }

    fun mergeWithDefaults(): HomeConfig {
        val allowedMedia = setOf(Media.ANIME, Media.MOVIES, Media.SERIES)
        val defaults = default()
        val keptSections = sections.filter { it.media == null || it.media in allowedMedia }
        val existingSectionIds = keptSections.mapTo(HashSet()) { it.id }
        val mergedSections = keptSections + defaults.sections.filter { it.id !in existingSectionIds }
        val keptMedia = media.filter { it in allowedMedia }
        val existingMedia = keptMedia.toSet()
        val mergedMedia = keptMedia + defaults.media.filter { it !in existingMedia }
        return copy(media = mergedMedia, sections = mergedSections)
    }

    fun withReorderedSections(fromIndex: Int, toIndex: Int): HomeConfig {
        if (fromIndex == toIndex) return this
        if (fromIndex !in sections.indices || toIndex !in sections.indices) return this
        val mutable = sections.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return copy(sections = mutable)
    }

    companion object {
        fun default(): HomeConfig = HomeConfig(
            media = listOf(Media.ANIME, Media.MOVIES, Media.SERIES),
            sections = defaultSections(),
        )

        fun defaultSections(): List<Section> = buildList {
            add(Section(id = "continue", kind = SectionKind.CONTINUE, media = null, on = true))
            add(Section(id = "hub", kind = SectionKind.HUB, media = null, on = true))
            listOf(Media.ANIME, Media.MOVIES, Media.SERIES).forEach { m ->
                add(Section(id = "trending_${m.name.lowercase()}", kind = SectionKind.TRENDING, media = m, on = true))
            }
            listOf(Media.ANIME, Media.MOVIES, Media.SERIES).forEach { m ->
                add(Section(id = "new_${m.name.lowercase()}", kind = SectionKind.NEW, media = m, on = false))
            }
        }
    }
}

private val Context.homeConfigDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenkai_home_prefs")

class HomeConfigStore(private val context: Context) {

    // TODO: Sync HomeConfig to a jsonb column on Supabase profiles so web and app share it.

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val key = stringPreferencesKey(KEY_HOME_CONFIG)

    val config: Flow<HomeConfig> = context.homeConfigDataStore.data.map { prefs ->
        val raw = prefs[key] ?: return@map HomeConfig.default()
        runCatching { json.decodeFromString<HomeConfig>(raw).mergeWithDefaults() }
            .getOrElse { HomeConfig.default() }
    }

    suspend fun save(config: HomeConfig) {
        val encoded = json.encodeToString(HomeConfig.serializer(), config)
        context.homeConfigDataStore.edit { prefs ->
            prefs[key] = encoded
        }
    }

    companion object {
        const val KEY_HOME_CONFIG = "home_config_v1"
    }
}
