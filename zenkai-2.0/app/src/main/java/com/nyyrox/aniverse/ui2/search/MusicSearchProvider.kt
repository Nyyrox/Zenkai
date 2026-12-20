package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.ui2.home.Media

/**
 * Placeholder provider until MusicRepository / innertubex from c:\zenkai is wired into zenkai-2.0.
 */
class MusicSearchProvider : SearchProvider {
    override val media: Media = Media.MUSIC

    override suspend fun search(q: String): List<SearchItem> = emptyList()
}
