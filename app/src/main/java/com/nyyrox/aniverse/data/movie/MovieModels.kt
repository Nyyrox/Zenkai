package com.nyyrox.aniverse.data.movie

data class MovieItem(
    val id: Int,
    val type: String, // "movie" or "tv"
    val title: String,
    val poster: String?,
    val backdrop: String?,
    val year: String?,
    val rating: Double?,
    val overview: String,
    val genreIds: List<Int> = emptyList()
) {
    val posterUrl: String?
        get() = poster?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it" }

    val backdropUrl: String?
        get() = backdrop?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w1280$it" }
}

fun MovieItem.toAnime(): com.nyyrox.aniverse.data.Anime {
    val yearInt = year?.take(4)?.toIntOrNull()
    val scoreInt = rating?.let { (it * 10).toInt() }
    val formatStr = if (type.equals("tv", ignoreCase = true)) "TV" else "MOVIE"
    val genreNames = genreIds.mapNotNull { MovieRepository.allGenresMap[it] }
    return com.nyyrox.aniverse.data.Anime(
        id = id,
        title = title,
        cover = posterUrl ?: "",
        banner = backdropUrl,
        score = scoreInt,
        description = overview,
        seasonYear = yearInt,
        format = formatStr,
        status = "RELEASED",
        genres = genreNames
    )
}

fun MovieDetails.toAnime(): com.nyyrox.aniverse.data.Anime {
    val yearInt = year?.take(4)?.toIntOrNull()
    val scoreInt = rating?.let { (it * 10).toInt() }
    val formatStr = if (type.equals("tv", ignoreCase = true)) "TV" else "MOVIE"
    return com.nyyrox.aniverse.data.Anime(
        id = id,
        title = title,
        cover = posterUrl ?: "",
        banner = backdropUrl,
        score = scoreInt,
        description = overview,
        seasonYear = yearInt,
        format = formatStr,
        duration = runtime,
        status = status ?: "FINISHED",
        genres = genres.map { it.name },
        characters = cast.map { c ->
            com.nyyrox.aniverse.data.AnimeCharacter(
                id = c.id,
                name = c.name,
                image = c.photoUrl,
                role = c.character
            )
        },
        recommendations = similar.map { s ->
            com.nyyrox.aniverse.data.AnimeRecommendation(
                id = s.id,
                title = s.title,
                cover = s.posterUrl ?: "",
                banner = s.backdropUrl,
                score = s.rating?.let { (it * 10).toInt() },
                format = if (s.type.equals("tv", ignoreCase = true)) "TV" else "MOVIE"
            )
        }
    )
}

data class MovieGenre(
    val id: Int,
    val name: String
)

data class MovieCast(
    val id: Int,
    val name: String,
    val character: String,
    val photo: String?
) {
    val photoUrl: String?
        get() = photo?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w185$it" }
}

data class MovieSeason(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int
)

data class MovieEpisode(
    val episodeNumber: Int,
    val name: String,
    val overview: String,
    val still: String?,
    val runtime: Int?,
    val airDate: String?
) {
    val stillUrl: String?
        get() = still?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it" }
}

data class MovieDetails(
    val id: Int,
    val type: String, // "movie" or "tv"
    val title: String,
    val poster: String?,
    val backdrop: String?,
    val year: String?,
    val rating: Double?,
    val overview: String,
    val tagline: String?,
    val runtime: Int?,
    val status: String?,
    val genres: List<MovieGenre> = emptyList(),
    val logo: String? = null,
    val trailerKey: String? = null,
    val trailerKeys: List<String> = emptyList(),
    val videos: List<com.nyyrox.aniverse.data.tmdb.TmdbVideo> = emptyList(),
    val backdrops: List<String> = emptyList(),
    val seasons: List<MovieSeason> = emptyList(),
    val cast: List<MovieCast> = emptyList(),
    val similar: List<MovieItem> = emptyList(),
    val collection: List<MovieItem> = emptyList(),
    val imdbId: String? = null
) {
    val posterUrl: String?
        get() = poster?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it" }

    val backdropUrl: String?
        get() = backdrop?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w1280$it" }

    val logoUrl: String?
        get() = logo?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it" }
}

data class MovieDub(
    val id: String,
    val label: String,
    val selected: Boolean = false,
    val detailPath: String? = null
)

data class MovieStream(
    val quality: String,
    val resolutionNum: Int? = null,
    val format: String = "mp4",
    val size: Long? = null,
    val sizeLabel: String? = null,
    val duration: Double? = null,
    val streamUrl: String,
    val downloadUrl: String,
    val downloadFileName: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val isSeekable: Boolean = true
)

data class MovieSubtitle(
    val id: String,
    val label: String,
    val language: String,
    val url: String,
    val source: String? = null
)

data class MovieStreamResult(
    val success: Boolean,
    val server: String,
    val title: String,
    val streamUrl: String,
    val downloadUrl: String? = null,
    val quality: String,
    val format: String = "mp4",
    val duration: Double? = null,
    val dubs: List<MovieDub> = emptyList(),
    val streams: List<MovieStream> = emptyList(),
    val subtitles: List<MovieSubtitle> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val error: String? = null
)

data class MovieServerOption(
    val id: String,
    val label: String,
    val tags: List<String> = emptyList(),
    val isDirect: Boolean = false,
    val embedUrl: String = ""
)

data class MovieHistoryItem(
    val id: Int,
    val type: String = "movie", // "movie" or "tv"
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
) {
    val posterUrl: String?
        get() = poster?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it" }

    val backdropUrl: String?
        get() = backdrop?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w1280$it" }
}

/**
 * Selects a balanced starting stream for Auto mode:
 * avoids heavyweight 4K (2160p) and multi-GB bloated files by default so low-end
 * devices and slower connections start cleanly at 1080p/720p while keeping 4K
 * selectable manually and allowing playback buffer step-down.
 */
fun pickOptimalAutoStream(streams: List<MovieStream>): MovieStream? {
    if (streams.isEmpty()) return null
    val non4k = streams.filter { (it.resolutionNum ?: 1080) <= 1080 }
    val pool = non4k.ifEmpty { streams }
    return pool.minWithOrNull(
        compareBy<MovieStream>(
            // 1. Prefer seekable mirrors (Range-supporting CDNs) over unseekable (e.g. googleusercontent)
            { if (it.isSeekable) 0 else 1 },
            // 2. Prefer reasonable bitrates/sizes (<= 2.4 GB or unknown size/HLS) before multi-GB raw rips
            { if (it.format.equals("hls", ignoreCase = true) || it.size == null || it.size <= 2_400_000_000L) 0 else 1 },
            // 3. Prefer highest resolution within pool (e.g. 1080 -> 720 -> 480 -> 360)
            { -(it.resolutionNum ?: 1080) },
            // 4. Prefer 8-bit H.264 over 10bit HEVC (better HW decoder compat on most Android devices)
            { val q = it.quality; if (q.contains("HEVC", true) || q.contains("10bit", true) || q.contains("x265", true)) 1 else 0 },
            // 5. Prefer lighter/faster encode when multiple variants share the same resolution
            { it.size ?: Long.MAX_VALUE }
        )
    ) ?: streams.firstOrNull()
}
