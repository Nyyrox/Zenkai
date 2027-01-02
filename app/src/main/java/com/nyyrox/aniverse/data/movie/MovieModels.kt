package com.nyyrox.aniverse.data.movie

internal fun resolveMovieArtUrl(raw: String?, tmdbSize: String): String? {
    val clean = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return when {
        clean.startsWith("http", ignoreCase = true) ||
            clean.startsWith("file:", ignoreCase = true) ||
            clean.startsWith("content:", ignoreCase = true) ||
            clean.startsWith("/data/") ||
            clean.startsWith("/storage/") -> clean
        else -> "https://image.tmdb.org/t/p/$tmdbSize$clean"
    }
}

data class MovieItem(
    val id: Int,
    val type: String, // "movie" or "tv"
    val title: String,
    val poster: String?,
    val backdrop: String?,
    val year: String?,
    val rating: Double?,
    val overview: String,
    val genreIds: List<Int> = emptyList(),
    val releaseDate: String? = null
) {
    val posterUrl: String?
        get() = resolveMovieArtUrl(poster, "w500")

    val backdropUrl: String?
        get() = resolveMovieArtUrl(backdrop, "w1280")

    fun isUnreleased(): Boolean {
        val today = runCatching { java.time.LocalDate.now().toString() }.getOrNull() ?: return false
        val rd = releaseDate?.trim().orEmpty()
        if (rd.length >= 10 && Regex("""^\d{4}-\d{2}-\d{2}$""").matches(rd.take(10))) {
            return rd.take(10) > today
        }
        val yr = year?.trim()?.take(4)?.toIntOrNull() ?: return false
        val curYear = runCatching { java.time.LocalDate.now().year }.getOrNull() ?: return false
        return yr > curYear
    }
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
    val episodeCount: Int,
    val airDate: String? = null
) {
    fun isReleased(): Boolean {
        if (episodeCount <= 0) return false
        val raw = airDate?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: return true
        val dateOnly = raw.take(10)
        if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(dateOnly)) return true
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getDefault()
        }.format(java.util.Date())
        return dateOnly <= today
    }
}

data class MovieEpisode(
    val episodeNumber: Int,
    val name: String,
    val overview: String,
    val still: String?,
    val runtime: Int?,
    val airDate: String?
) {
    val stillUrl: String?
        get() = resolveMovieArtUrl(still, "w500")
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
        get() = resolveMovieArtUrl(poster, "w500")

    val backdropUrl: String?
        get() = resolveMovieArtUrl(backdrop, "w1280")

    val logoUrl: String?
        get() = resolveMovieArtUrl(logo, "w500")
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
    val isSeekable: Boolean = true,
    val useProxy: Boolean = false,
    val isDownloadOnly: Boolean = false,
    val drmScheme: String? = null,
    val drmKeyId: String? = null,
    val drmKey: String? = null,
    val drmLicenseUrl: String? = null,
    val drmHeaders: Map<String, String> = emptyMap()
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
    val downloadableFiles: List<MovieStream> = emptyList(),
    val subtitles: List<MovieSubtitle> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val externalTorrentUris: List<String> = emptyList(),
    val isLive: Boolean = false,
    val error: String? = null
)

data class MovieServerOption(
    val id: String,
    val label: String,
    val tags: List<String> = emptyList(),
    val isDirect: Boolean = false,
    val embedUrl: String = ""
)

data class MovieManualCandidate(
    val id: String,
    val title: String,
    val url: String = "",
    val year: Int? = null,
    val type: String = "movie",
    val posterUrl: String = "",
    val sourceServerId: String = "",
    val tmdbId: Int? = null,
    val imdbId: String? = null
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
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "plan_to_watch"
) {
    val posterUrl: String?
        get() = poster?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it" }

    val backdropUrl: String?
        get() = backdrop?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w1280$it" }
}

private fun isDownloadMirrorLabel(quality: String?): Boolean {
    val l = quality.orEmpty().lowercase()
    return l.contains("[download]") || l.contains("download server") || l.contains("direct download")
}

private fun mirrorSeekPriority(stream: MovieStream): Int {
    if (!stream.isSeekable) return 2
    if (isDownloadMirrorLabel(stream.quality)) return 1
    return 0
}

/**
 * Selects a balanced starting stream for Auto mode:
 * avoids heavyweight 4K (2160p) and multi-GB bloated files by default so low-end
 * devices and slower connections start cleanly at 1080p/720p while keeping 4K
 * selectable manually and allowing playback buffer step-down.
 */
fun pickOptimalAutoStream(streams: List<MovieStream>): MovieStream? {
    val streamable = streams.filterNot { it.isDownloadOnly }
    if (streamable.isEmpty()) return null
    val non4k = streamable.filter { (it.resolutionNum ?: 1080) <= 1080 }
    val pool = non4k.ifEmpty { streamable }
    return pool.minWithOrNull(
        compareBy<MovieStream>(
            // 1. Prefer seekable streaming mirrors over [Download] and unseekable mirrors
            { mirrorSeekPriority(it) },
            // 2. Prefer reasonable bitrates/sizes (<= 2.4 GB or unknown size/HLS) before multi-GB raw rips
            { if (it.format.equals("hls", ignoreCase = true) || it.size == null || it.size <= 2_400_000_000L) 0 else 1 },
            // 3. Prefer highest resolution within pool (e.g. 1080 -> 720 -> 480 -> 360)
            { -(it.resolutionNum ?: 1080) },
            // 4. Prefer 8-bit H.264 over 10bit HEVC (better HW decoder compat on most Android devices)
            { val q = it.quality; if (q.contains("HEVC", true) || q.contains("10bit", true) || q.contains("x265", true)) 1 else 0 },
            // 5. Prefer lighter/faster encode when multiple variants share the same resolution
            { it.size ?: Long.MAX_VALUE }
        )
    ) ?: streamable.firstOrNull()
}

fun scoreHdrSpec(quality: String?): Int {
    val l = quality.orEmpty().lowercase()
    return when {
        l.contains("dolby vision") || Regex("""\bdv\b""").containsMatchIn(l) || l.contains("dovi") -> 4
        l.contains("hdr10+") -> 3
        l.contains("hdr10") -> 2
        l.contains("hdr") || l.contains("hlg") -> 1
        else -> 0
    }
}

fun scoreAudioSpec(quality: String?): Int {
    val l = quality.orEmpty().lowercase()
    return when {
        l.contains("truehd") || l.contains("atmos") -> 5
        l.contains("dts-hd") || l.contains("dtshd") || l.contains("dts hd") -> 4
        l.contains("dd+ 5.1") || l.contains("ddp 5.1") || l.contains("ddp5.1") || l.contains("eac3") || l.contains("e-ac-3") || l.contains("dd+") -> 3
        l.contains("5.1") || l.contains("7.1") || l.contains("dts") || l.contains("ac3") -> 2
        else -> 0
    }
}

/**
 * Selects the highest-fidelity video & audio stream (4K/2K/1080p, HDR10/Dolby Vision,
 * E-AC-3 5.1/Atmos/TrueHD, 10-bit HEVC/AV1), breaking ties in favor of seekable CDNs and richer bitrates.
 */
fun pickBestQualityStream(streams: List<MovieStream>): MovieStream? {
    val streamable = streams.filterNot { it.isDownloadOnly }
    if (streamable.isEmpty()) return null
    return streamable.minWithOrNull(
        compareBy<MovieStream>(
            // 1. Highest resolution first (2160 > 1440 > 1080 > 720)
            { -(it.resolutionNum ?: 1080) },
            // 2. Prefer seekable streaming mirrors over [Download] / unseekable mirrors at the same resolution
            { mirrorSeekPriority(it) },
            // 3. HDR10 / HDR10+ / Dolby Vision first
            { -scoreHdrSpec(it.quality) },
            // 4. Best multi-channel audio (TrueHD/Atmos > DD+ 5.1/EAC3 > 5.1/DTS/AC3)
            { -scoreAudioSpec(it.quality) },
            // 5. 10-bit HEVC / AV1 before 8-bit x264 at equal resolution/HDR/audio
            { val q = it.quality; if (q.contains("HEVC", true) || q.contains("10bit", true) || q.contains("x265", true) || q.contains("AV1", true)) 0 else 1 },
            // 6. Larger encode / REMUX bitrate first (with unknown/HLS treated cleanly after explicit high-bitrate files)
            { -(it.size ?: 0L) }
        )
    ) ?: streamable.firstOrNull()
}
