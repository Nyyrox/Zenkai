package com.nyyrox.aniverse.ui.minimal.model

enum class HomeSection(val label: String, val badge: String) {
    ANIME("Anime", "AniList"),
    MOVIES("Movies", "TMDB"),
    SERIES("Series", "TMDB"),
    MANGA("Manga", "AniList")
}

data class HomeMediaItem(
    val id: String,
    val title: String,
    val posterUrl: String,
    val backdropUrl: String? = null,
    val rating: String? = null,
    val year: String? = null,
    val genres: List<String> = emptyList(),
    val type: String = "Anime",
    val progress: Float? = null, // 0.0 to 1.0 for continue watching
    val episodeBadge: String? = null, // e.g. "Ep 12" or "Ch. 45"
    val anilistId: Int? = null,
    val tmdbId: Int? = null
)

data class HomeCategoryRow(
    val id: String,
    val title: String,
    val items: List<HomeMediaItem>
)

data class HomeScreenState(
    val selectedSection: HomeSection = HomeSection.ANIME,
    val featured: HomeMediaItem? = null,
    val continueWatching: List<HomeMediaItem> = emptyList(),
    val shelves: List<HomeCategoryRow> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)
