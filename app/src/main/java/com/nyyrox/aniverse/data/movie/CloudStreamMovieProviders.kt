package com.nyyrox.aniverse.data.movie

/**
 * Open-source build: built-in third-party movie/series scrapers are excluded.
 * Streams are provided by user-installed external extensions.
 */
internal object CloudStreamMovieProviders {
    data class AnimeTmdbImdbMatch(
        val tmdbId: Int,
        val tmdbType: String,
        val season: Int,
        val episode: Int,
        val imdbId: String?
    )

    suspend fun lookupImdbId(tmdbId: Int, type: String): String? = null
    fun isSupportedHostUrl(url: String): Boolean = false

    suspend fun resolveByServer(
        serverId: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        year: String? = null,
        overridePostUrl: String? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult? = null

    suspend fun resolveEmbedDirect(
        serverId: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        year: String? = null
    ): MovieStreamResult? = null

    suspend fun resolveEasyFallback(
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        year: String? = null,
        imdbId: String? = null
    ): MovieStreamResult? = null

    suspend fun resolveAnimeTmdbImdb(
        anilistId: Int,
        episode: Int,
        title: String,
        year: Int? = null,
        format: String? = null
    ): AnimeTmdbImdbMatch? = null

    internal suspend fun buildResult(
        serverId: String,
        tmdbId: Int,
        targetType: String,
        season: Int,
        episode: Int,
        title: String,
        imdbId: String,
        links: List<ExtractedVideoLink>,
        nativeSubtitles: List<MovieSubtitle> = emptyList(),
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult? = null

    suspend fun searchManualCandidates(
        serverId: String,
        query: String,
        type: String
    ): List<MovieManualCandidate> = emptyList()
}
