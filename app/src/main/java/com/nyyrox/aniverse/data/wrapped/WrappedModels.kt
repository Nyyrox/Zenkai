package com.nyyrox.aniverse.data.wrapped

data class WrappedMediumShare(
    val label: String,
    val seconds: Long,
    val ratio: Float
)

data class WrappedGenreItem(
    val name: String,
    val weight: Int,
    val percent: Int
)

data class WrappedMusicSummary(
    val topArtist: String = "",
    val topArtistPlays: Int = 0,
    val favoritesCount: Int = 0,
    val playlistsCount: Int = 0,
    val recentCount: Int = 0,
    val preferredQuality: String = "Auto",
    val topTrackTitles: List<String> = emptyList(),
    val topTrackArtUrls: List<String> = emptyList()
) {
    val hasData: Boolean
        get() = topArtist.isNotBlank() || favoritesCount > 0 || playlistsCount > 0 || recentCount > 0
}

data class WrappedSnapshot(
    val year: Int,
    val displayName: String,
    val username: String,
    val avatarUrl: String,
    val memberSinceLabel: String,
    val isOgMember: Boolean,
    val isGuest: Boolean,

    // Time spent
    val totalSeconds: Long,
    val animeSeconds: Long,
    val moviesSeconds: Long,
    val mangaSeconds: Long,
    val novelSeconds: Long,
    val appSeconds: Long,
    val mediumShares: List<WrappedMediumShare>,
    val primaryMedium: String,
    val primaryMediumTitle: String,
    val timeComparison: String,

    // Anime
    val animeTitlesWatched: Int,
    val animeEpisodesWatched: Int,
    val watchlistTotal: Int,
    val watchlistCompleted: Int,
    val watchlistWatching: Int,
    val watchlistPlanning: Int,
    val topAnimeTitle: String,
    val topAnimeCover: String,
    val topAnimeEpisodes: Int,

    // Genres
    val topGenres: List<WrappedGenreItem>,

    // Movies, Series & Shorts
    val moviesWatchedCount: Int,
    val seriesWatchedCount: Int,
    val topMovieTitle: String,
    val topMoviePoster: String,
    val shortsStartedCount: Int,
    val shortsTopTitle: String,
    val shortsTopPoster: String,
    val shortsEpisodesSum: Int,

    // Reading
    val mangaReadCount: Int,
    val mangaBookmarksCount: Int,
    val novelReadCount: Int,
    val topMangaTitle: String,
    val topMangaCover: String,
    val topNovelTitle: String,
    val topNovelCover: String,

    // Music
    val music: WrappedMusicSummary,

    // Ascension & Streak
    val level: Int,
    val totalXp: Long,
    val rankTitle: String,
    val currentStreak: Int,
    val longestStreak: Int,
    val unlockedTagCount: Int,
    val highestTagTitle: String,

    // Server: Community, Leaderboard, Badges, Wallet
    val leaderboardRank: Int? = null,
    val leaderboardSize: Int = 0,
    val ownedBadgesCount: Int = 0,
    val claimedAchievementsCount: Int = 0,
    val totalAchievementsCount: Int = 0,
    val rarestBadgeName: String = "",
    val coinBalance: Int = 0,

    // Final persona
    val personaTitle: String,
    val personaSubtitle: String
)

enum class WrappedSlideType {
    INTRO,
    TOTAL_TIME,
    TOP_MEDIUM,
    ANIME,
    GENRES,
    MOVIES_SHORTS,
    READING,
    MUSIC,
    ASCENSION,
    COMMUNITY,
    PERSONA,
    SUMMARY
}
