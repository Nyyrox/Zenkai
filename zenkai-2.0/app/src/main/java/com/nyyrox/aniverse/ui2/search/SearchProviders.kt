package com.nyyrox.aniverse.ui2.search

object SearchProviders {
    val all: List<SearchProvider> = listOf(
        AnimeSearchProvider(),
        MangaSearchProvider(),
        MoviesSearchProvider(),
        SeriesSearchProvider(),
        NovelsSearchProvider(),
        MusicSearchProvider(),
    )
}
