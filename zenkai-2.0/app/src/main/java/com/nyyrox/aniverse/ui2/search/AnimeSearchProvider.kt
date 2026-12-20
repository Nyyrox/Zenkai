package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.data.AniListRepository
import com.nyyrox.aniverse.ui2.home.Media

class AnimeSearchProvider(
    private val repo: AniListRepository = AniListRepository(),
) : SearchProvider {
    override val media: Media = Media.ANIME

    override suspend fun search(q: String): List<SearchItem> =
        repo.searchAnime(query = q, page = 1, perPage = 20).map { anime ->
            val subtitle = listOfNotNull(
                anime.format?.takeIf { it.isNotBlank() },
                anime.seasonYear?.takeIf { it > 0 }?.toString(),
                anime.episodes?.takeIf { it > 0 }?.let { "$it ep" },
            ).joinToString(" · ").ifBlank { "Anime" }
            SearchItem(
                id = anime.id.toString(),
                media = Media.ANIME,
                title = anime.displayTitle,
                subtitle = subtitle,
                imageUrl = anime.cover,
                sourceKey = "anilist",
            )
        }
}
