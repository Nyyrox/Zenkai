package com.zenkai.v2.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

enum class MediaKind { ANIME, MOVIE, SERIES }

enum class ThemeMode { SYSTEM, DARK, LIGHT }

enum class TopDestination { HOME, ANIME, MOVIES, SERIES, SEARCH, LIBRARY, SETTINGS }

enum class WatchStatus(val label: String) {
    WATCHING("Watching"),
    PLAN_TO_WATCH("Plan to Watch"),
    COMPLETED("Completed"),
    PAUSED("On Hold"),
    DROPPED("Dropped")
}

@Serializable
data class LibraryEntry(
    val card: MediaCardItem,
    val status: WatchStatus,
    val updatedAt: Long = 0L
)

@Parcelize
@Serializable
data class MediaCardItem(
    val id: Int,
    val kind: MediaKind,
    val title: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val logoUrl: String = "",
    val year: String = "",
    val rating: Double? = null,
    val overview: String = "",
    val episodeCount: Int? = null
) : Parcelable

data class SeasonItem(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int
)

data class EpisodeItem(
    val number: Int,
    val title: String,
    val overview: String = "",
    val stillUrl: String = "",
    val runtimeMin: Int? = null
)

data class MediaDetail(
    val card: MediaCardItem,
    val genres: List<String> = emptyList(),
    val imdbId: String? = null,
    val status: String = "",
    val runtimeMin: Int? = null,
    val seasons: List<SeasonItem> = emptyList(),
    val episodes: List<EpisodeItem> = emptyList(),
    val recommendations: List<MediaCardItem> = emptyList()
)

data class SubtitleTrack(
    val url: String,
    val label: String,
    val language: String
)

data class StreamServerOption(
    val id: String,
    val label: String
)

data class ResolvedStream(
    val serverId: String,
    val serverLabel: String,
    val streamUrl: String,
    val isHls: Boolean = true,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val introStartMs: Long? = null,
    val introEndMs: Long? = null
)

data class AppLanguageOption(
    val code: String,
    val nativeName: String,
    val englishName: String
)

@Serializable
data class ContinueWatchingItem(
    val card: MediaCardItem,
    val season: Int = 1,
    val episode: Int = 1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = 0L
)
