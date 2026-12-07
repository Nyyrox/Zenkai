package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.LoadResponse.Companion.addAniListId
import com.lagradost.cloudstream3.LoadResponse.Companion.addActors
import com.lagradost.cloudstream3.LoadResponse.Companion.addDuration
import com.lagradost.cloudstream3.LoadResponse.Companion.addImdbId
import com.lagradost.cloudstream3.LoadResponse.Companion.addImdbUrl
import com.lagradost.cloudstream3.LoadResponse.Companion.addKitsuId
import com.lagradost.cloudstream3.LoadResponse.Companion.addMalId
import com.lagradost.cloudstream3.LoadResponse.Companion.addScore
import com.lagradost.cloudstream3.LoadResponse.Companion.addSimklId
import com.lagradost.cloudstream3.LoadResponse.Companion.addTMDbId
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.cloudstream3.utils.AppUtils
import com.lagradost.cloudstream3.utils.AppUtils.tryParseJson
import com.lagradost.cloudstream3.utils.ExtractorLink
import java.util.EnumSet
import kotlin.math.roundToInt

enum class TvType(val value: Int? = null) {
    Movie(1),
    AnimeMovie(2),
    TvSeries(3),
    Cartoon(4),
    Anime(5),
    OVA(6),
    Torrent(7),
    Documentary(8),
    AsianDrama(9),
    Live(10),
    NSFW(11),
    Others(12),
    Music(13),
    AudioBook(14),
    CustomMedia(15),
    Audio(16),
    Podcast(17),
    Video(18);

    fun isMovieType(): Boolean =
        this == Movie || this == AnimeMovie || this == Live || this == Torrent || this == Video || this == Documentary

    fun isAudioType(): Boolean =
        this == Audio || this == AudioBook || this == Music || this == Podcast

    fun isLiveStream(): Boolean = this == Live
    fun isAnimeOp(): Boolean = this == Anime || this == OVA
}

enum class AutoDownloadMode(val value: Int) {
    Disable(0),
    FilterByLang(1),
    All(2),
    NsfwOnly(3);

    companion object {
        infix fun getEnum(value: Int): AutoDownloadMode? = entries.firstOrNull { it.value == value }
    }
}

enum class ShowStatus {
    Completed,
    Ongoing
}

enum class DubStatus(val id: Int) {
    None(-1),
    Dubbed(1),
    Subbed(0)
}

@Suppress("UNUSED_PARAMETER")
enum class SearchQuality(value: Int? = null) {
    Cam(1),
    CamRip(2),
    HdCam(3),
    Telesync(4),
    WorkPrint(5),
    Telecine(6),
    HQ(7),
    HD(8),
    HDR(9),
    BlueRay(10),
    DVD(11),
    SD(12),
    FourK(13),
    UHD(14),
    SDR(15),
    WebRip(16),
    LQ(17)
}

enum class VPNStatus {
    None,
    MightBeNeeded,
    Torrent
}

enum class ProviderType {
    DirectProvider,
    MetaProvider
}

enum class SimklSyncServices(val originalName: String) {
    AniList("AniList"),
    Mal("MyAnimeList"),
    Simkl("Simkl"),
    Imdb("IMDb"),
    Tmdb("TMDB")
}

data class SettingsJson(
    var enableAdult: Boolean = false
)

enum class ActorRole {
    Main,
    Supporting,
    Background
}

data class Actor(
    var name: String,
    var image: String? = null
)

data class ActorData(
    var actor: Actor,
    var role: ActorRole? = null,
    var roleString: String? = null,
    var voiceActor: Actor? = null
)

data class Score private constructor(val value: Int) {
    fun toFloat(max: Int = 10): Float = (value / 100f) * max
    fun toDouble(max: Int = 10): Double = (value / 100.0) * max
    fun toInt(max: Int = 10): Int = ((value / 100.0) * max).roundToInt()
    fun toOld(): Int = value * 10
    override fun toString(): String = toFloat(10).toString()

    companion object {
        @JvmField
        val `$stable`: Int = 0

        fun from(score: Double?, max: Int): Score? {
            if (score == null || max <= 0 || score.isNaN()) return null
            val pct = ((score / max.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
            return Score(pct)
        }

        fun from(score: String?, max: Int = 10): Score? =
            score?.trim()?.toDoubleOrNull()?.let { from(it, max) }

        fun from(score: Int?, max: Int = 10): Score? =
            score?.toDouble()?.let { from(it, max) }

        fun from10(score: Double?): Score? = from(score, 10)
        fun from10(score: Float?): Score? = score?.toDouble()?.let { from(it, 10) }
        fun from10(score: Int?): Score? = score?.toDouble()?.let { from(it, 10) }
        fun from10(score: String?): Score? = score?.trim()?.toDoubleOrNull()?.let { from(it, 10) }

        fun from100(score: Int?): Score? = score?.let { Score(it.coerceIn(0, 100)) }
        fun from100(score: Double?): Score? = score?.let { Score(it.roundToInt().coerceIn(0, 100)) }
        fun from100(score: String?): Score? = score?.trim()?.toDoubleOrNull()?.let { Score(it.roundToInt().coerceIn(0, 100)) }

        fun fromOld(score: Int?): Score? = score?.let { from(it.toDouble(), 100) }
    }
}

data class TrailerData(
    var mirros: List<Any> = emptyList(),
    var subtitles: List<SubtitleFile> = emptyList(),
    var raw: Boolean = false
) {
    constructor(
        trailerUrl: String,
        referer: String? = null,
        raw: Boolean = false,
        headers: Map<String, String> = mapOf()
    ) : this(
        mirros = listOf(ExtractorLink("Trailer", "Trailer", trailerUrl, referer ?: "", headers = headers)),
        subtitles = emptyList(),
        raw = raw
    )
}

data class SubtitleFile(
    val lang: String,
    val url: String,
    var headers: Map<String, String>? = null
)

data class AudioFile(
    val lang: String,
    val url: String,
    var headers: Map<String, String>? = null
)

interface IDownloadableMinimum {
    val url: String
    val referer: String
    val headers: Map<String, String>
}

interface SearchResponse {
    var name: String
    var url: String
    var apiName: String
    var type: TvType?
    var posterUrl: String?
    var posterHeaders: Map<String, String>?
    var id: Int?
    var quality: SearchQuality?
    var score: Score?
}

data class MovieSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Movie,
    override var posterUrl: String? = null,
    var year: Int? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

data class TvSeriesSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.TvSeries,
    override var posterUrl: String? = null,
    var year: Int? = null,
    var episodes: Int? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

data class AnimeSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Anime,
    override var posterUrl: String? = null,
    var year: Int? = null,
    var dubStatus: EnumSet<DubStatus>? = null,
    var episodes: Map<DubStatus, Int>? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null,
    var otherName: String? = null
) : SearchResponse

data class LiveSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Live,
    override var posterUrl: String? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    var lang: String? = null,
    override var score: Score? = null
) : SearchResponse

data class TorrentSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Torrent,
    override var posterUrl: String? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

data class SearchResponseList(
    val items: List<SearchResponse>,
    var hasNext: Boolean? = null
) : List<SearchResponse> by items

data class HomePageList(
    var name: String,
    var list: List<SearchResponse>,
    var isHorizontalImages: Boolean = false
) {
    val horizontalImages: Boolean get() = isHorizontalImages
}

data class HomePageResponse(
    var items: List<HomePageList>,
    var hasNext: Boolean = false
)

data class MainPageData(
    val name: String,
    val data: String,
    val horizontalImages: Boolean = false
) {
    val isHorizontalImages: Boolean get() = horizontalImages
}

data class MainPageRequest(
    val name: String,
    val data: String,
    val horizontalImages: Boolean = false
) {
    val isHorizontalImages: Boolean get() = horizontalImages
}

data class Episode(
    var data: String,
    var name: String? = null,
    var season: Int? = null,
    var episode: Int? = null,
    var posterUrl: String? = null,
    var score: Score? = null,
    var description: String? = null,
    var date: Long? = null,
    var runTime: Int? = null
) {
    var headers: Map<String, String>? = null
    var downloadUrl: String? = null

    @Deprecated("Use score instead")
    var rating: Int?
        set(value) {
            this.score = Score.from(value, 100)
        }
        get() = score?.toInt(100)
}

data class NextAiring(
    val episode: Int,
    val unixTime: Long,
    val season: Int? = null
)

data class SeasonData(
    val season: Int,
    val name: String? = null,
    val displaySeason: Int? = null
)

interface EpisodeResponse {
    var nextAiring: NextAiring?
    var seasonNames: List<SeasonData>?
    fun getLatestEpisodes(): Map<DubStatus, Int?>
    fun getTotalEpisodeIndex(episode: Int, season: Int): Int
}

interface LoadResponse {
    var name: String
    var url: String
    var apiName: String
    var type: TvType
    var posterUrl: String?
    var backgroundPosterUrl: String?
    var logoUrl: String?
    var year: Int?
    var plot: String?
    var score: Score?
    var tags: List<String>?
    var duration: Int?
    var trailers: MutableList<TrailerData>
    var recommendations: List<SearchResponse>?
    var actors: List<ActorData>?
    var comingSoon: Boolean
    var syncData: MutableMap<String, String>
    var posterHeaders: Map<String, String>?
    var contentRating: String?
    var uniqueUrl: String

    @Deprecated("Use score instead")
    var rating: Int?
        set(value) {
            this.score = Score.fromOld(value)
        }
        get() = score?.toOld()

    companion object {
        private val imdbIdRegex = Regex("""(tt\d{5,12})""", RegexOption.IGNORE_CASE)
        var malIdPrefix: String = ""
        var kitsuIdPrefix: String = ""
        var aniListIdPrefix: String = ""
        var simklIdPrefix: String = ""
        var isTrailersEnabled: Boolean = true

        fun addIdToString(idString: String?, database: SimklSyncServices, id: String?): String? {
            if (id == null) return idString
            return AppUtils.toJson(readIdFromString(idString) + mapOf(database to id))
        }

        fun readIdFromString(idString: String?): Map<SimklSyncServices, String> =
            tryParseJson<Map<SimklSyncServices, String>>(idString) ?: emptyMap()

        fun LoadResponse.isMovie(): Boolean = this.type.isMovieType() || this is MovieLoadResponse

        @JvmName("addActors")
        fun LoadResponse.addActors(actors: List<Pair<Actor, String?>>?) {
            this.actors = actors?.map { (actor, role) -> ActorData(actor = actor, roleString = role) }
        }

        @JvmName("addActorsOnly")
        fun LoadResponse.addActors(actors: List<Actor>?) {
            this.actors = actors?.map { ActorData(actor = it) }
        }

        @JvmName("addActorsRole")
        fun LoadResponse.addActors(actors: List<Pair<Actor, ActorRole?>>?) {
            this.actors = actors?.map { (actor, role) -> ActorData(actor = actor, role = role) }
        }

        fun LoadResponse.addActorsData(actors: List<ActorData>?) {
            this.actors = actors
        }

        fun LoadResponse.addActorNames(actors: List<String>?) {
            this.actors = actors?.map { ActorData(actor = Actor(name = it)) }
        }

        private fun LoadResponse.addSimklIdInternal(database: SimklSyncServices, id: String?) {
            safe {
                syncData[simklIdPrefix] = addIdToString(syncData[simklIdPrefix], database, id) ?: return@safe
            }
        }

        fun LoadResponse.getMalId(): String? = syncData[malIdPrefix] ?: syncData["malId"]
        fun LoadResponse.getKitsuId(): String? = syncData[kitsuIdPrefix] ?: syncData["kitsuId"]
        fun LoadResponse.getAniListId(): String? = syncData[aniListIdPrefix] ?: syncData["aniListId"]
        fun LoadResponse.getImdbId(): String? =
            syncData["imdbId"] ?: safe { readIdFromString(syncData[simklIdPrefix])[SimklSyncServices.Imdb] }
        fun LoadResponse.getTMDbId(): String? =
            syncData["tmdbId"] ?: safe { readIdFromString(syncData[simklIdPrefix])[SimklSyncServices.Tmdb] }

        fun LoadResponse.addImdbId(id: String?) {
            val clean = id?.trim()?.takeIf { it.isNotBlank() } ?: return
            syncData["imdbId"] = clean
            addSimklIdInternal(SimklSyncServices.Imdb, clean)
        }

        fun LoadResponse.addImdbUrl(url: String?) {
            val raw = url?.trim()?.takeIf { it.isNotBlank() } ?: return
            val id = imdbIdRegex.find(raw)?.groupValues?.getOrNull(1) ?: return
            addImdbId(id)
        }

        fun LoadResponse.addTMDbId(id: String?) {
            val clean = id?.trim()?.takeIf { it.isNotBlank() } ?: return
            syncData["tmdbId"] = clean
            addSimklIdInternal(SimklSyncServices.Tmdb, clean)
        }

        fun LoadResponse.addAniListId(id: Int?) {
            if (id != null) {
                syncData["aniListId"] = id.toString()
                if (aniListIdPrefix.isNotEmpty()) syncData[aniListIdPrefix] = id.toString()
                addSimklIdInternal(SimklSyncServices.AniList, id.toString())
            }
        }

        fun LoadResponse.addMalId(id: Int?) {
            if (id != null) {
                syncData["malId"] = id.toString()
                if (malIdPrefix.isNotEmpty()) syncData[malIdPrefix] = id.toString()
                addSimklIdInternal(SimklSyncServices.Mal, id.toString())
            }
        }

        fun LoadResponse.addKitsuId(id: Int?) {
            if (id != null) {
                syncData["kitsuId"] = id.toString()
                if (kitsuIdPrefix.isNotEmpty()) syncData[kitsuIdPrefix] = id.toString()
            }
        }

        fun LoadResponse.addKitsuId(id: String?) {
            val clean = id?.trim()?.takeIf { it.isNotBlank() } ?: return
            syncData["kitsuId"] = clean
            if (kitsuIdPrefix.isNotEmpty()) syncData[kitsuIdPrefix] = clean
        }

        fun LoadResponse.addTraktId(id: String?) {
            val clean = id?.trim()?.takeIf { it.isNotBlank() } ?: return
            syncData["traktId"] = clean
        }

        fun LoadResponse.addSimklId(id: Int?) {
            if (id != null) {
                syncData["simklId"] = id.toString()
                addSimklIdInternal(SimklSyncServices.Simkl, id.toString())
            }
        }

        fun LoadResponse.addScore(score: String?, maxValue: Int = 10) {
            this.score = Score.from(score, maxValue)
        }

        fun LoadResponse.addScore(score: Score?) {
            this.score = score
        }

        fun LoadResponse.addDuration(input: String?) {
            this.duration = getDurationFromString(input) ?: this.duration
        }

        @Deprecated("Use addScore")
        fun LoadResponse.addRating(text: String?) {
            this.score = Score.from10(text)
        }

        @Deprecated("Use addScore")
        fun LoadResponse.addRating(value: Int?) {
            this.score = Score.fromOld(value)
        }

        suspend fun LoadResponse.addTrailer(
            trailerUrl: String?,
            referer: String? = null,
            addRaw: Boolean = false
        ) {
            if (!isTrailersEnabled || trailerUrl.isNullOrBlank()) return
            trailers.add(TrailerData(trailerUrl, referer, addRaw))
        }

        suspend fun LoadResponse.addTrailer(
            trailerUrl: String?,
            referer: String? = null,
            addRaw: Boolean = false,
            headers: Map<String, String> = mapOf()
        ) {
            if (!isTrailersEnabled || trailerUrl.isNullOrBlank()) return
            trailers.add(TrailerData(trailerUrl, referer, addRaw, headers))
        }

        suspend fun LoadResponse.addTrailer(
            trailerUrls: List<String>?,
            referer: String? = null,
            addRaw: Boolean = false
        ) {
            if (!isTrailersEnabled || trailerUrls.isNullOrEmpty()) return
            trailers.addAll(trailerUrls.filter { it.isNotBlank() }.map { TrailerData(it, referer, addRaw) })
        }
    }
}

data class MovieLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType,
    var dataUrl: String,
    override var posterUrl: String? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    override var duration: Int? = null,
    override var score: Score? = null,
    override var tags: List<String>? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    override var contentRating: String? = null,
    override var uniqueUrl: String = url
) : LoadResponse

data class TvSeriesLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType,
    var episodes: List<Episode>,
    override var posterUrl: String? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    var showStatus: ShowStatus? = null,
    override var duration: Int? = null,
    override var score: Score? = null,
    override var tags: List<String>? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    override var contentRating: String? = null,
    override var nextAiring: NextAiring? = null,
    override var seasonNames: List<SeasonData>? = null,
    override var uniqueUrl: String = url
) : LoadResponse, EpisodeResponse {
    override fun getLatestEpisodes(): Map<DubStatus, Int?> {
        val maxSeason = episodes.maxOfOrNull { it.season ?: Int.MIN_VALUE }.takeUnless { it == Int.MIN_VALUE }
        val maxEp = episodes.filter { it.season == maxSeason }
            .maxOfOrNull { it.episode ?: Int.MIN_VALUE }.takeUnless { it == Int.MIN_VALUE }
        return mapOf(DubStatus.None to maxEp)
    }

    override fun getTotalEpisodeIndex(episode: Int, season: Int): Int {
        val displayMap = seasonNames?.associate { it.season to it.displaySeason } ?: emptyMap()
        return episodes.count { ep ->
            val s = displayMap[ep.season] ?: ep.season ?: Int.MIN_VALUE
            s in 1 until season
        } + episode
    }
}

data class AnimeLoadResponse(
    var engName: String? = null,
    var japName: String? = null,
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.Anime,
    var episodes: MutableMap<DubStatus, List<Episode>> = mutableMapOf(),
    override var posterUrl: String? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    var showStatus: ShowStatus? = null,
    override var duration: Int? = null,
    override var score: Score? = null,
    override var tags: List<String>? = null,
    var synonyms: List<String>? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    override var contentRating: String? = null,
    override var nextAiring: NextAiring? = null,
    override var seasonNames: List<SeasonData>? = null,
    override var uniqueUrl: String = url
) : LoadResponse, EpisodeResponse {
    override fun getLatestEpisodes(): Map<DubStatus, Int?> {
        return episodes.mapValues { (_, list) ->
            val maxSeason = list.maxOfOrNull { it.season ?: Int.MIN_VALUE }.takeUnless { it == Int.MIN_VALUE }
            list.filter { it.season == maxSeason }
                .maxOfOrNull { it.episode ?: Int.MIN_VALUE }.takeUnless { it == Int.MIN_VALUE }
        }
    }

    override fun getTotalEpisodeIndex(episode: Int, season: Int): Int {
        val displayMap = seasonNames?.associate { it.season to it.displaySeason } ?: emptyMap()
        return episodes.maxOfOrNull { (_, list) ->
            list.count { ep ->
                val s = displayMap[ep.season] ?: ep.season ?: Int.MIN_VALUE
                s in 1 until season
            }
        }?.plus(episode) ?: episode
    }
}

data class LiveStreamLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.Live,
    var dataUrl: String,
    override var posterUrl: String? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    override var duration: Int? = null,
    override var score: Score? = null,
    override var tags: List<String>? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    override var contentRating: String? = null,
    override var uniqueUrl: String = url
) : LoadResponse

data class TorrentLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.Torrent,
    var dataUrl: String = "",
    var magnet: String? = null,
    var torrent: String? = null,
    override var posterUrl: String? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    override var duration: Int? = null,
    override var score: Score? = null,
    override var tags: List<String>? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    override var contentRating: String? = null,
    override var uniqueUrl: String = url
) : LoadResponse
