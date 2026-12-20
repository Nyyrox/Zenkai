package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.data.manga.MangaRepository
import com.nyyrox.aniverse.ui2.home.Media

class MangaSearchProvider : SearchProvider {
    override val media: Media = Media.MANGA

    override suspend fun search(q: String): List<SearchItem> =
        MangaRepository.search(q).map { card ->
            val subtitle = listOfNotNull(
                card.format?.takeIf { it.isNotBlank() } ?: card.type?.takeIf { it.isNotBlank() },
                card.chapter?.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifBlank { "Manga" }
            SearchItem(
                id = card.id,
                media = Media.MANGA,
                title = card.title,
                subtitle = subtitle,
                imageUrl = card.poster,
                sourceKey = card.source,
            )
        }
}
