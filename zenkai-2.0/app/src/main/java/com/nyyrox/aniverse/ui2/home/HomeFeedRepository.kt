package com.nyyrox.aniverse.ui2.home

import androidx.compose.runtime.Immutable
import com.nyyrox.aniverse.data.AniListRepository
import com.nyyrox.aniverse.data.manga.MangaRepository
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.data.novel.UnifiedNovelRepository
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui2.search.SearchItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Immutable
data class HomeHeroItem(
    val id: String,
    val media: Media,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val logoUrl: String? = null,
    val sourceKey: String,
)

sealed interface HomeSectionState {
    data object Loading : HomeSectionState
    data class Data(val items: List<SearchItem>) : HomeSectionState
    data object Error : HomeSectionState
}

class HomeFeedRepository(
    private val aniList: AniListRepository = AniListRepository(),
    private val novels: UnifiedNovelRepository = UnifiedNovelRepository(),
) {
    companion object {
        private val sectionCache = java.util.concurrent.ConcurrentHashMap<String, List<SearchItem>>()
        private val heroCache = java.util.concurrent.ConcurrentHashMap<String, HomeHeroItem>()

        fun clearCache() {
            sectionCache.clear()
            heroCache.clear()
        }
    }

    suspend fun loadSection(section: Section): List<SearchItem> = withContext(Dispatchers.IO) {
        if (section.kind == SectionKind.CONTINUE || section.kind == SectionKind.HUB) return@withContext emptyList()
        val cacheKey = "${section.kind.name}_${section.media?.name ?: "ALL"}"
        sectionCache[cacheKey]?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
        val loaded = when (section.kind) {
            SectionKind.TRENDING -> loadMedia(section.media, isNew = false)
            SectionKind.NEW -> loadMedia(section.media, isNew = true)
            else -> emptyList()
        }
        if (loaded.isNotEmpty()) sectionCache[cacheKey] = loaded
        loaded
    }

    private suspend fun loadMedia(media: Media?, isNew: Boolean): List<SearchItem> = when (media) {
        Media.ANIME -> {
            val sort = if (isNew) "START_DATE_DESC" else "TRENDING_DESC"
            // TMDB-first Anime discovery with automatic TMDB -> AniList ID mapping via animap.id
            val list = aniList.listFromTmdb(sort = sort, page = 1, perPage = 16)
                .ifEmpty { aniList.listFromKitsu(sort = sort, page = 1, perPage = 16) }
            list.map { anime ->
                SearchItem(
                    id = anime.id.toString(),
                    media = Media.ANIME,
                    title = anime.displayTitle,
                    subtitle = listOfNotNull(
                        anime.displayFormat,
                        anime.seasonYear?.toString(),
                        anime.episodes?.let { "$it ep" },
                    ).joinToString(" · "),
                    imageUrl = anime.banner ?: anime.cover,
                    sourceKey = "tmdb",
                )
            }
        }
        Media.MANGA -> {
            val home = MangaRepository.getHome()
            val cards = if (isNew) home.newRelease.ifEmpty { home.latest } else home.trending
            cards.take(16).map { card ->
                SearchItem(
                    id = card.id,
                    media = Media.MANGA,
                    title = card.title,
                    subtitle = listOfNotNull(
                        card.format ?: card.type,
                        card.chapter,
                    ).joinToString(" · ").ifBlank { "Manga" },
                    imageUrl = card.poster,
                    sourceKey = card.source,
                )
            }
        }
        Media.MOVIES -> {
            val endpoint = if (isNew) "/movie/now_playing" else "/trending/movie/week"
            parseTmdbItems(endpoint, isTv = false)
        }
        Media.SERIES -> {
            val endpoint = if (isNew) "/tv/on_the_air" else "/trending/tv/week"
            parseTmdbItems(endpoint, isTv = true)
        }
        Media.NOVELS -> {
            val list = if (isNew) novels.getLatest(1) else novels.getLightNovels(1)
            list.take(16).map { novel ->
                SearchItem(
                    id = novel.slug,
                    media = Media.NOVELS,
                    title = novel.title,
                    subtitle = listOfNotNull(novel.source, novel.stats).joinToString(" · ").ifBlank { "Novel" },
                    imageUrl = novel.cover,
                    sourceKey = novel.source,
                )
            }
        }
        Media.MUSIC -> {
            val page = if (isNew) {
                MusicRepository.getCharts().getOrNull()
            } else {
                MusicRepository.getHome().getOrNull()
            }
            page?.sections
                ?.flatMap { it.items }
                ?.distinctBy { it.id }
                ?.take(16)
                ?.map { item ->
                    SearchItem(
                        id = item.id,
                        media = Media.MUSIC,
                        title = item.title,
                        subtitle = "Music",
                        imageUrl = item.thumbnail,
                        sourceKey = "ytmusic",
                    )
                }.orEmpty()
        }
        null -> emptyList()
    }

    suspend fun enrichHero(item: SearchItem): HomeHeroItem = withContext(Dispatchers.IO) {
        val hKey = "${item.media.name}_${item.id}"
        heroCache[hKey]?.let { return@withContext it }
        var backdrop: String? = item.imageUrl
        var logo: String? = null
        when (item.media) {
            Media.ANIME -> {
                val aniId = item.id.toIntOrNull() ?: 0
                val art = runCatching {
                    TmdbRepository.getArtwork(anilistId = aniId, title = item.title)
                }.getOrNull()
                if (!art?.backdropUrl.isNullOrBlank()) backdrop = art?.backdropUrl
                if (!art?.logoUrl.isNullOrBlank()) logo = art?.logoUrl
            }
            Media.MOVIES, Media.SERIES -> {
                val type = if (item.media == Media.SERIES) "tv" else "movie"
                val raw = runCatching {
                    TmdbRepository.executeTmdbGet("/$type/${item.id}/images", "include_image_language=en,null")
                }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    val obj = JSONObject(raw)
                    val bd = obj.optJSONArray("backdrops")?.optJSONObject(0)?.optString("file_path")
                        ?.takeIf { it.isNotBlank() && it != "null" }
                    if (bd != null) backdrop = "https://image.tmdb.org/t/p/w1280$bd"
                    val lg = obj.optJSONArray("logos")?.optJSONObject(0)?.optString("file_path")
                        ?.takeIf { it.isNotBlank() && it != "null" }
                    if (lg != null) logo = "https://image.tmdb.org/t/p/w500$lg"
                }
            }
            else -> Unit
        }
        val result = HomeHeroItem(
            id = item.id,
            media = item.media,
            title = item.title,
            subtitle = item.subtitle,
            imageUrl = backdrop,
            logoUrl = logo,
            sourceKey = item.sourceKey,
        )
        heroCache[hKey] = result
        result
    }

    private suspend fun parseTmdbItems(endpoint: String, isTv: Boolean): List<SearchItem> {
        val raw = TmdbRepository.executeTmdbGet(endpoint, "page=1") ?: return emptyList()
        val arr = JSONObject(raw).optJSONArray("results") ?: return emptyList()
        return buildList(minOf(arr.length(), 16)) {
            for (i in 0 until minOf(arr.length(), 16)) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString(if (isTv) "name" else "title")
                    .takeIf { it.isNotBlank() && it != "null" } ?: continue
                val poster = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "https://image.tmdb.org/t/p/w500$it" }
                val year = obj.optString(if (isTv) "first_air_date" else "release_date")
                    .take(4).takeIf { it.length == 4 }
                val rating = obj.optDouble("vote_average", 0.0).takeIf { it > 0.0 }
                    ?.let { String.format("%.1f", it) }
                add(
                    SearchItem(
                        id = obj.optInt("id").toString(),
                        media = if (isTv) Media.SERIES else Media.MOVIES,
                        title = title,
                        subtitle = listOfNotNull(if (isTv) "Series" else "Movie", year, rating).joinToString(" · "),
                        imageUrl = poster,
                        sourceKey = if (isTv) "tmdb:tv" else "tmdb:movie",
                    ),
                )
            }
        }
    }
}
