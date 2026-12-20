package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.data.novel.UnifiedNovelRepository
import com.nyyrox.aniverse.ui2.home.Media

class NovelsSearchProvider(
    private val repo: UnifiedNovelRepository = UnifiedNovelRepository(),
) : SearchProvider {
    override val media: Media = Media.NOVELS

    override suspend fun search(q: String): List<SearchItem> =
        repo.search(query = q, page = 1).map { novel ->
            val subtitle = listOfNotNull(
                novel.source.takeIf { it.isNotBlank() },
                novel.stats?.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifBlank { "Novel" }
            SearchItem(
                id = novel.slug,
                media = Media.NOVELS,
                title = novel.title,
                subtitle = subtitle,
                imageUrl = novel.cover,
                sourceKey = novel.source,
            )
        }
}
