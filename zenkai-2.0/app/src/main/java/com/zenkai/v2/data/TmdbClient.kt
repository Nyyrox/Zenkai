package com.zenkai.v2.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class TmdbClient(private val http: HttpClient) {

    companion object {
        private const val VERCEL_PROXY = "https://aniversee.vercel.app/api/tmdb"
        private const val ZENKAI_PROXY = "https://zenkai.cfd/api/movies"
        private const val DIRECT_BASE = "https://api.themoviedb.org/3"
        private const val API_KEY = "c7db6169bfdd3fc9f7dd6c44ea8ad100"
        private const val BARRIER_TOKEN = "zenkai-barrier-apk-2026-v1"
        private const val CLIENT_ID = "Zenkai-Android-v1.6.5"
        private const val APP_UA = "Zenkai/1.6.5 (Android; Mobile)"
        private const val IMG_W500 = "https://image.tmdb.org/t/p/w500"
        private const val IMG_W1280 = "https://image.tmdb.org/t/p/w1280"
    }

    private suspend inline fun <reified T> tmdbGet(
        path: String,
        params: Map<String, String> = emptyMap()
    ): T {
        val clean = path.trimStart('/')
        runCatching {
            return http.get("$VERCEL_PROXY/$clean") {
                header("Accept", "application/json")
                header("User-Agent", APP_UA)
                params.forEach { (k, v) -> parameter(k, v) }
            }.body<T>()
        }
        runCatching {
            return http.get("$ZENKAI_PROXY/$clean") {
                header("Accept", "application/json")
                header("X-Zenkai-Barrier", BARRIER_TOKEN)
                header("X-Zenkai-Client", CLIENT_ID)
                header("User-Agent", APP_UA)
                params.forEach { (k, v) -> parameter(k, v) }
            }.body<T>()
        }
        return http.get("$DIRECT_BASE/$clean") {
            parameter("api_key", API_KEY)
            params.forEach { (k, v) -> parameter(k, v) }
        }.body<T>()
    }

    @Serializable
    private data class PagedResp(val results: List<TmdbEntry> = emptyList())

    @Serializable
    private data class TmdbEntry(
        val id: Int = 0,
        @SerialName("media_type") val mediaType: String? = null,
        val title: String? = null,
        val name: String? = null,
        @SerialName("poster_path") val posterPath: String? = null,
        @SerialName("backdrop_path") val backdropPath: String? = null,
        @SerialName("release_date") val releaseDate: String? = null,
        @SerialName("first_air_date") val firstAirDate: String? = null,
        @SerialName("vote_average") val voteAverage: Double? = null,
        val overview: String? = null
    )

    @Serializable
    private data class TmdbDetailResp(
        val id: Int = 0,
        val title: String? = null,
        val name: String? = null,
        @SerialName("poster_path") val posterPath: String? = null,
        @SerialName("backdrop_path") val backdropPath: String? = null,
        @SerialName("release_date") val releaseDate: String? = null,
        @SerialName("first_air_date") val firstAirDate: String? = null,
        @SerialName("vote_average") val voteAverage: Double? = null,
        val overview: String? = null,
        val status: String? = null,
        val runtime: Int? = null,
        @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
        val genres: List<GenreDto> = emptyList(),
        val seasons: List<SeasonDto> = emptyList(),
        @SerialName("external_ids") val externalIds: ExternalIdsDto? = null,
        val recommendations: PagedResp? = null,
        val images: ImagesDto? = null
    )

    @Serializable
    private data class ImagesDto(
        val logos: List<LogoDto> = emptyList()
    )

    @Serializable
    private data class LogoDto(
        @SerialName("file_path") val filePath: String = "",
        @SerialName("iso_639_1") val iso6391: String? = null,
        @SerialName("vote_average") val voteAverage: Double = 0.0
    )

    @Serializable
    private data class GenreDto(val name: String = "")

    @Serializable
    private data class ExternalIdsDto(@SerialName("imdb_id") val imdbId: String? = null)

    @Serializable
    private data class SeasonDto(
        @SerialName("season_number") val seasonNumber: Int = 0,
        val name: String = "",
        @SerialName("episode_count") val episodeCount: Int = 0
    )

    @Serializable
    private data class SeasonDetailResp(val episodes: List<EpisodeDto> = emptyList())

    @Serializable
    private data class EpisodeDto(
        @SerialName("episode_number") val episodeNumber: Int = 0,
        val name: String = "",
        val overview: String? = null,
        @SerialName("still_path") val stillPath: String? = null,
        val runtime: Int? = null
    )

    private fun TmdbEntry.toCard(forcedKind: MediaKind? = null): MediaCardItem? {
        val k = forcedKind ?: when (mediaType?.lowercase()) {
            "movie" -> MediaKind.MOVIE
            "tv" -> MediaKind.SERIES
            else -> return null
        }
        val t = (title ?: name).orEmpty().trim()
        if (t.isBlank() || id <= 0) return null
        val rawDate = (releaseDate ?: firstAirDate).orEmpty().trim()
        if (rawDate.isBlank()) return null
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        if (rawDate.take(10) > today) return null
        return MediaCardItem(
            id = id,
            kind = k,
            title = t,
            posterUrl = posterPath?.let { "$IMG_W500$it" }.orEmpty(),
            backdropUrl = backdropPath?.let { "$IMG_W1280$it" }.orEmpty(),
            year = rawDate.take(4),
            rating = voteAverage?.takeIf { it > 0.0 },
            overview = overview.orEmpty()
        )
    }

    suspend fun getTrendingMovies(): List<MediaCardItem> = runCatching {
        tmdbGet<PagedResp>("trending/movie/week").results.mapNotNull { it.toCard(MediaKind.MOVIE) }
    }.getOrDefault(emptyList())

    suspend fun getTopMovies(): List<MediaCardItem> = runCatching {
        tmdbGet<PagedResp>("movie/top_rated").results.mapNotNull { it.toCard(MediaKind.MOVIE) }
    }.getOrDefault(emptyList())

    suspend fun getTrendingSeries(): List<MediaCardItem> = runCatching {
        tmdbGet<PagedResp>("trending/tv/week").results.mapNotNull { it.toCard(MediaKind.SERIES) }
    }.getOrDefault(emptyList())

    suspend fun getTopSeries(): List<MediaCardItem> = runCatching {
        tmdbGet<PagedResp>("tv/top_rated").results.mapNotNull { it.toCard(MediaKind.SERIES) }
    }.getOrDefault(emptyList())

    private fun pickBestPngLogoUrl(logos: List<LogoDto>): String {
        var bestScore = -1
        var bestPath = ""
        for (l in logos) {
            val path = l.filePath
            if (path.isBlank() || path.endsWith(".svg", ignoreCase = true)) continue
            val langScore = when {
                l.iso6391 == "en" -> 10
                l.iso6391.isNullOrBlank() -> 5
                else -> 1
            }
            val score = langScore + l.voteAverage.toInt()
            if (score > bestScore) {
                bestScore = score
                bestPath = path
            }
        }
        return if (bestPath.isNotBlank()) "$IMG_W500$bestPath" else ""
    }

    suspend fun fetchLogoUrl(id: Int, kind: MediaKind): String {
        if (kind == MediaKind.ANIME) return ""
        return runCatching {
            val path = if (kind == MediaKind.MOVIE) "movie/$id/images" else "tv/$id/images"
            val images = tmdbGet<ImagesDto>(path, mapOf("include_image_language" to "en,null"))
            pickBestPngLogoUrl(images.logos)
        }.getOrDefault("")
    }

    suspend fun discover(
        kind: MediaKind,
        genreId: Int? = null,
        sortBy: String = "popularity.desc"
    ): List<MediaCardItem> = runCatching {
        val path = if (kind == MediaKind.MOVIE) "discover/movie" else "discover/tv"
        val p = buildMap {
            put("sort_by", sortBy)
            put("include_adult", "false")
            if (genreId != null) put("with_genres", genreId.toString())
        }
        tmdbGet<PagedResp>(path, p).results.mapNotNull { it.toCard(kind) }
    }.getOrDefault(emptyList())

    suspend fun searchMulti(query: String): List<MediaCardItem> = runCatching {
        tmdbGet<PagedResp>("search/multi", mapOf("query" to query, "include_adult" to "false"))
            .results.mapNotNull { it.toCard() }
    }.getOrDefault(emptyList())

    suspend fun getDetails(id: Int, kind: MediaKind): MediaDetail? = runCatching {
        val path = if (kind == MediaKind.MOVIE) "movie/$id" else "tv/$id"
        val resp = tmdbGet<TmdbDetailResp>(
            path,
            mapOf(
                "append_to_response" to "external_ids,recommendations,images",
                "include_image_language" to "en,null"
            )
        )
        val title = (resp.title ?: resp.name).orEmpty().ifBlank { "Untitled" }
        val logoUrl = pickBestPngLogoUrl(resp.images?.logos.orEmpty())
        val card = MediaCardItem(
            id = resp.id.takeIf { it > 0 } ?: id,
            kind = kind,
            title = title,
            posterUrl = resp.posterPath?.let { "$IMG_W500$it" }.orEmpty(),
            backdropUrl = resp.backdropPath?.let { "$IMG_W1280$it" }.orEmpty(),
            logoUrl = logoUrl,
            year = (resp.releaseDate ?: resp.firstAirDate).orEmpty().take(4),
            rating = resp.voteAverage?.takeIf { it > 0.0 },
            overview = resp.overview.orEmpty()
        )
        val seasons = resp.seasons
            .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
            .map { SeasonItem(it.seasonNumber, it.name.ifBlank { "Season ${it.seasonNumber}" }, it.episodeCount) }
        val firstSeason = seasons.firstOrNull()?.seasonNumber ?: 1
        val episodes = if (kind == MediaKind.SERIES) getSeasonEpisodes(id, firstSeason) else emptyList()
        val recs = resp.recommendations?.results.orEmpty().mapNotNull { it.toCard(kind) }.take(12)

        MediaDetail(
            card = card,
            genres = resp.genres.mapNotNull { g -> g.name.takeIf { it.isNotBlank() } },
            imdbId = resp.externalIds?.imdbId?.takeIf { it.isNotBlank() },
            status = resp.status.orEmpty(),
            runtimeMin = resp.runtime ?: resp.episodeRunTime.firstOrNull(),
            seasons = seasons,
            episodes = episodes,
            recommendations = recs
        )
    }.getOrNull()

    suspend fun getSeasonEpisodes(tvId: Int, seasonNumber: Int): List<EpisodeItem> = runCatching {
        tmdbGet<SeasonDetailResp>("tv/$tvId/season/$seasonNumber").episodes.map { ep ->
            EpisodeItem(
                number = ep.episodeNumber,
                title = ep.name.ifBlank { "Episode ${ep.episodeNumber}" },
                overview = ep.overview.orEmpty(),
                stillUrl = ep.stillPath?.let { "$IMG_W500$it" }.orEmpty(),
                runtimeMin = ep.runtime
            )
        }
    }.getOrDefault(emptyList())
}
