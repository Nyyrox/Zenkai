package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.ui2.home.Media

/**
 * Placeholder provider until UnifiedNovelRepository from c:\zenkai\app is wired into zenkai-2.0.
 */
class NovelsSearchProvider : SearchProvider {
    override val media: Media = Media.NOVELS

    override suspend fun search(q: String): List<SearchItem> = emptyList()
}
