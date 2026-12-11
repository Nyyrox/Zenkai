@file:Suppress("unused")

package eu.kanade.tachiyomi.animesource.model

import okhttp3.Headers
import java.io.Serializable

interface SAnime : Serializable {
    var url: String
    var title: String
    var artist: String?
    var author: String?
    var description: String?
    var genre: String?
    var status: Int
    var thumbnail_url: String?
    var update_strategy: AnimeUpdateStrategy
    var fetch_type: FetchType
    var season_number: Double
    var initialized: Boolean

    fun copy(): SAnime = SAnimeImpl().also {
        it.url = url
        it.title = title
        it.artist = artist
        it.author = author
        it.description = description
        it.genre = genre
        it.status = status
        it.thumbnail_url = thumbnail_url
        it.update_strategy = update_strategy
        it.fetch_type = fetch_type
        it.season_number = season_number
        it.initialized = initialized
    }

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6

        fun create(): SAnime = SAnimeImpl()
    }
}

enum class AnimeUpdateStrategy {
    ALWAYS_UPDATE,
    ONLY_FETCH_ONCE
}

enum class FetchType {
    Episodes,
    Seasons
}

class SAnimeImpl : SAnime {
    override lateinit var url: String
    override lateinit var title: String
    override var artist: String? = null
    override var author: String? = null
    override var description: String? = null
    override var genre: String? = null
    override var status: Int = SAnime.UNKNOWN
    override var thumbnail_url: String? = null
    override var update_strategy: AnimeUpdateStrategy = AnimeUpdateStrategy.ALWAYS_UPDATE
    override var fetch_type: FetchType = FetchType.Episodes
    override var season_number: Double = -1.0
    override var initialized: Boolean = false
}

interface SEpisode : Serializable {
    var url: String
    var name: String
    var date_upload: Long
    var episode_number: Float
    var scanlator: String?
    var fillermark: Boolean

    fun copy(): SEpisode = SEpisodeImpl().also {
        it.url = url
        it.name = name
        it.date_upload = date_upload
        it.episode_number = episode_number
        it.scanlator = scanlator
        it.fillermark = fillermark
    }

    companion object {
        fun create(): SEpisode = SEpisodeImpl()
    }
}

class SEpisodeImpl : SEpisode {
    override lateinit var url: String
    override lateinit var name: String
    override var date_upload: Long = 0L
    override var episode_number: Float = -1f
    override var scanlator: String? = null
    override var fillermark: Boolean = false
}

enum class ChapterType {
    Opening,
    Ending,
    Recap,
    MixedOp,
    Other
}

data class TimeStamp(
    val start: Double,
    val end: Double,
    val name: String,
    val type: ChapterType = ChapterType.Other
) : Serializable

data class Track(
    val url: String,
    val lang: String
) : Serializable

data class TileInfo(
    val duration: Int,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val columns: Int,
    val rows: Int
) : Serializable

data class ThumbnailInfo(
    val tiles: List<TileInfo> = emptyList(),
    val urls: List<String> = emptyList()
) : Serializable

data class AnimeRelation(
    val name: String = "",
    val animes: List<SAnime> = emptyList()
) : Serializable

data class SAnimeEpisodeUpdate(
    val anime: SAnime,
    val episodes: List<SEpisode>
) : Serializable

data class SAnimeSeasonUpdate(
    val anime: SAnime,
    val seasons: List<SAnime>
) : Serializable

open class HttpServer : fi.iki.elonen.NanoHTTPD(0)

data class Hoster(
    val hosterUrl: String = "",
    val hosterName: String = "",
    val videoList: List<Video>? = null,
    val internalData: String = "",
    val lazy: Boolean = false
) : Serializable {
    companion object {
        fun List<Video>.toHosterList(): List<Hoster> =
            if (isEmpty()) emptyList() else listOf(Hoster(hosterName = "Default", videoList = this))
    }
}

data class Video(
    var videoUrl: String = "",
    val videoTitle: String = "",
    val resolution: Int? = null,
    val bitrate: Int? = null,
    val headers: Headers? = null,
    val preferred: Boolean = false,
    val subtitleTracks: List<Track> = emptyList(),
    val audioTracks: List<Track> = emptyList(),
    val timestamps: List<TimeStamp> = emptyList(),
    val mpvArgs: List<Pair<String, String>> = emptyList(),
    val ffmpegStreamArgs: List<Pair<String, String>> = emptyList(),
    val ffmpegVideoArgs: List<Pair<String, String>> = emptyList(),
    val internalData: String = "",
    val initialized: Boolean = false
) : Serializable {
    val url: String
        get() = videoUrl

    val quality: String
        get() = videoTitle

    @JvmOverloads
    constructor(
        url: String,
        quality: String,
        videoUrl: String?,
        headers: Headers? = null,
        subtitleTracks: List<Track> = emptyList(),
        audioTracks: List<Track> = emptyList()
    ) : this(
        videoUrl = videoUrl ?: url,
        videoTitle = quality,
        headers = headers,
        subtitleTracks = subtitleTracks,
        audioTracks = audioTracks,
        initialized = !videoUrl.isNullOrBlank()
    )
}

data class AnimesPage(
    val animes: List<SAnime>,
    val hasNextPage: Boolean
)

sealed class AnimeFilter<T>(val name: String, var state: T) {
    open class Header(name: String) : AnimeFilter<Any>(name, 0)
    open class Separator(name: String = "") : AnimeFilter<Any>(name, 0)
    open class Select<V>(name: String, val values: Array<V>, state: Int = 0) : AnimeFilter<Int>(name, state)
    open class Text(name: String, state: String = "") : AnimeFilter<String>(name, state)
    open class CheckBox(name: String, state: Boolean = false) : AnimeFilter<Boolean>(name, state)
    open class TriState(name: String, state: Int = STATE_IGNORE) : AnimeFilter<Int>(name, state) {
        fun isIgnored() = state == STATE_IGNORE
        fun isIncluded() = state == STATE_INCLUDE
        fun isExcluded() = state == STATE_EXCLUDE

        companion object {
            const val STATE_IGNORE = 0
            const val STATE_INCLUDE = 1
            const val STATE_EXCLUDE = 2
        }
    }
    open class Group<V>(name: String, state: List<V>) : AnimeFilter<List<V>>(name, state)
    open class Sort(name: String, val values: Array<String>, state: Selection? = null) :
        AnimeFilter<AnimeFilter.Sort.Selection?>(name, state) {
        data class Selection(val index: Int, val ascending: Boolean)
    }
}

class AnimeFilterList(val list: List<AnimeFilter<*>>) : List<AnimeFilter<*>> by list {
    constructor(vararg filters: AnimeFilter<*>) : this(filters.toList())
    override fun equals(other: Any?): Boolean = false
    override fun hashCode(): Int = list.hashCode()
}
