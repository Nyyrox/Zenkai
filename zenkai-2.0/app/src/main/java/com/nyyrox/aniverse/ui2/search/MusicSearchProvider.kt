package com.nyyrox.aniverse.ui2.search

import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.ui2.home.Media

class MusicSearchProvider : SearchProvider {
    override val media: Media = Media.MUSIC

    override suspend fun search(q: String): List<SearchItem> {
        val page = MusicRepository.search(q, SearchFilter.SONGS).getOrThrow()
        return page.items.map { item ->
            val subtitle = when (item) {
                is SongItem -> item.artists.joinToString(", ") { it.name }.ifBlank { "Song" }
                else -> "Music"
            }
            SearchItem(
                id = item.id,
                media = Media.MUSIC,
                title = item.title,
                subtitle = subtitle,
                imageUrl = item.thumbnail,
                sourceKey = "ytmusic",
            )
        }
    }
}
