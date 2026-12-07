@file:Suppress("UNUSED_PARAMETER", "DEPRECATION", "DEPRECATION_ERROR", "unused")

package com.lagradost.cloudstream3

import android.util.Base64
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.json.JsonMapper
import com.fasterxml.jackson.module.kotlin.kotlinModule
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.syncproviders.SyncIdName
import com.lagradost.cloudstream3.utils.AppUtils
import com.lagradost.cloudstream3.utils.ExtractorLink
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.format.DateTimeComponents
import kotlinx.datetime.format.FormatStringsInDatetimeFormats
import kotlinx.datetime.format.byUnicodePattern
import kotlinx.datetime.format.parse
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.EnumSet
import java.util.Locale

const val AllLanguagesName = "universal"
const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

val json: Json = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
}

val mapper: JsonMapper = JsonMapper.builder()
    .addModule(kotlinModule())
    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
    .build()!!

abstract class MainAPI {
    open var name: String = "API"
    open var mainUrl: String = "NONE"
    open var storedCredentials: String? = null
    open var canBeOverridden: Boolean = true
    open var lang: String = "en"
    open val instantLinkLoading: Boolean = false
    open val hasMainPage: Boolean = false
    open val hasQuickSearch: Boolean = false
    open val hasDownloadSupport: Boolean = true
    open val hasChromecastSupport: Boolean = true
    open val sequentialMainPage: Boolean = false
    open val sequentialMainPageDelay: Long = 0L
    open val sequentialMainPageScrollDelay: Long = 0L
    var lastHomepageRequest: Long = 0L
    open val usesWebView: Boolean = false
    open val vpnStatus: VPNStatus = VPNStatus.None
    open val providerType: ProviderType = ProviderType.DirectProvider
    open val supportedTypes: Set<TvType> = setOf(TvType.Movie, TvType.TvSeries, TvType.Cartoon, TvType.Anime, TvType.OVA)
    open val supportedSyncNames: Set<SyncIdName> = emptySet()
    open val mainPage: List<MainPageData> = listOf(MainPageData("", "", false))
    open val loadLinksTimeoutMs: Long? = null
    open val getMainPageTimeoutMs: Long? = null
    open val searchTimeoutMs: Long? = null
    open val quickSearchTimeoutMs: Long? = null
    open val loadTimeoutMs: Long? = null

    var sourcePlugin: String? = null

    open fun init() {}

    open suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? = null

    open suspend fun quickSearch(query: String): List<SearchResponse>? = null

    open suspend fun search(query: String): List<SearchResponse>? = null

    open suspend fun search(query: String, page: Int): SearchResponseList? {
        val searchResults = search(query) ?: return null
        return newSearchResponseList(searchResults, false)
    }

    open suspend fun load(url: String): LoadResponse? = null

    open suspend fun getLoadUrl(name: SyncIdName, id: String): String? = null

    open suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean = false

    open fun getVideoInterceptor(extractorLink: ExtractorLink): Interceptor? = null

    open suspend fun extractorVerifierJob(extractorData: String?) {}

    companion object {
        @JvmField
        val `$stable`: Int = 0

        fun getSettingsForProvider(): SettingsJson = SettingsJson()
    }
}

fun TvType.isMovieType(): Boolean =
    this == TvType.AnimeMovie || this == TvType.Live || this == TvType.Movie || this == TvType.Torrent || this == TvType.Video

fun TvType.isAudioType(): Boolean =
    this == TvType.Audio || this == TvType.AudioBook || this == TvType.Music || this == TvType.Podcast

fun TvType.isLiveStream(): Boolean = this == TvType.Live

fun TvType.isAnimeOp(): Boolean = this == TvType.Anime || this == TvType.OVA

fun MainAPI.fixUrl(url: String): String = fixUrlNull(url) ?: url

fun MainAPI.fixUrlNull(url: String?): String? {
    val trimmed = url?.trim() ?: return null
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase(Locale.US)
    val isNonRelativeScheme = lower.startsWith("http://") ||
        lower.startsWith("https://") ||
        lower.startsWith("magnet:") ||
        lower.startsWith("rtmp://") ||
        lower.startsWith("rtmps://") ||
        lower.startsWith("rtsp://") ||
        lower.startsWith("udp://") ||
        lower.startsWith("rtp://") ||
        lower.startsWith("srt://") ||
        lower.startsWith("mms://") ||
        lower.startsWith("data:") ||
        lower.startsWith("file://") ||
        lower.startsWith("content://") ||
        lower.startsWith("intent:")
    val isJsonPayload = (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
        (trimmed.startsWith("[") && trimmed.endsWith("]")) ||
        trimmed.startsWith("{\"") ||
        trimmed.startsWith("[{") ||
        trimmed.startsWith("[\"")
    if (isNonRelativeScheme || isJsonPayload) {
        return trimmed
    }
    val startsWithNoHttp = trimmed.startsWith("//")
    if (startsWithNoHttp) return "https:$trimmed"
    val base = mainUrl.trimEnd('/')
    return if (trimmed.startsWith('/')) "$base$trimmed" else "$base/$trimmed"
}

fun MainAPI.updateUrl(url: String): String {
    return try {
        val original = URI(url)
        val updated = URI(mainUrl)
        URI(
            updated.scheme,
            original.userInfo,
            updated.host,
            updated.port,
            original.rawPath,
            original.rawQuery,
            original.rawFragment
        ).toString()
    } catch (_: Throwable) {
        url
    }
}

fun fixTitle(title: String): String {
    return title.split(" ").joinToString(" ") { w ->
        w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }
}

fun capitalizeString(str: String): String =
    str.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

fun capitalizeStringNullable(str: String?): String? = str?.let { capitalizeString(it) }

fun base64Decode(string: String): String = String(base64DecodeArray(string), Charsets.UTF_8)

fun base64DecodeArray(string: String): ByteArray {
    val clean = string.trim()
        .replace('-', '+')
        .replace('_', '/')
        .let {
            val pad = (4 - it.length % 4) % 4
            if (pad == 0) it else it + "=".repeat(pad)
        }
    return runCatching { Base64.decode(clean, Base64.DEFAULT) }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() || clean.isEmpty() }
        ?: java.util.Base64.getDecoder().decode(clean)
}

fun base64Encode(array: ByteArray): String =
    runCatching { Base64.encodeToString(array, Base64.NO_WRAP) }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() || array.isEmpty() }
        ?: java.util.Base64.getEncoder().encodeToString(array)

fun imdbUrlToId(url: String): String? =
    Regex("/title/(tt[a-zA-Z0-9]+)", RegexOption.IGNORE_CASE).find(url)?.groupValues?.getOrNull(1)
        ?: Regex("(tt\\d{5,12})", RegexOption.IGNORE_CASE).find(url)?.groupValues?.getOrNull(1)

fun imdbUrlToIdNullable(url: String?): String? = url?.let { imdbUrlToId(it) }

fun fetchUrls(text: String?): List<String> {
    if (text.isNullOrEmpty()) return emptyList()
    val linkRegex = Regex(
        "(https?://(www\\.)?[-a-zA-Z0-9@:%._+~#=]{1,256}\\.[a-zA-Z0-9()]{1,6}\\b([-a-zA-Z0-9()@:%_+.~#?&/=]*))",
        RegexOption.IGNORE_CASE
    )
    return linkRegex.findAll(text).map { it.value }.toList()
}

fun getQualityFromString(string: String?): SearchQuality? {
    val check = (string ?: return null).trim().lowercase().replace(" ", "")
    return when (check) {
        "cam" -> SearchQuality.Cam
        "camrip" -> SearchQuality.CamRip
        "hdcam", "hdtc", "hdts" -> SearchQuality.HdCam
        "highquality", "hq" -> SearchQuality.HQ
        "highdefinition", "hdrip", "hd", "hdtv", "fhd" -> SearchQuality.HD
        "rip" -> SearchQuality.CamRip
        "telecine", "tc" -> SearchQuality.Telecine
        "telesync", "ts" -> SearchQuality.Telesync
        "dvd", "dvdrip", "dvdscr" -> SearchQuality.DVD
        "blueray", "bluray", "blu", "br", "blue" -> SearchQuality.BlueRay
        "standard", "sd" -> SearchQuality.SD
        "4k" -> SearchQuality.FourK
        "uhd" -> SearchQuality.UHD
        "wp", "workprint" -> SearchQuality.WorkPrint
        "webrip", "webdl", "web" -> SearchQuality.WebRip
        "hdr" -> SearchQuality.HDR
        "sdr" -> SearchQuality.SDR
        else -> null
    }
}

fun getDurationFromString(input: String?): Int? {
    val cleanInput = input?.trim()?.replace(" ", "") ?: return null
    Regex("(\\d+\\shr)|(\\d+\\shour)|(\\d+\\smin)|(\\d+\\ssec)").findAll(input).let { values ->
        var seconds = 0
        values.forEach { m ->
            val timeText = m.value
            if (timeText.isNotBlank()) {
                val time = timeText.filter { it.isDigit() }.trim().toIntOrNull() ?: 0
                val scale = timeText.filter { !it.isDigit() }.trim()
                seconds += when (scale) {
                    "hr", "hour" -> time * 3600
                    "min" -> time * 60
                    "sec" -> time
                    else -> 0
                }
            }
        }
        if (seconds > 0) return seconds / 60
    }
    Regex("([0-9]*)h.*?([0-9]*)m").find(cleanInput)?.groupValues?.let { values ->
        if (values.size == 3) {
            val h = values[1].toIntOrNull()
            val m = values[2].toIntOrNull()
            if (h != null && m != null) return h * 60 + m
        }
    }
    Regex("([0-9]*)m").find(cleanInput)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    return null
}

fun mainPage(url: String, name: String, horizontalImages: Boolean = false): MainPageData =
    MainPageData(name = name, data = url, horizontalImages = horizontalImages)

fun mainPageOf(vararg elements: MainPageData): List<MainPageData> = elements.toList()

fun mainPageOf(vararg elements: Pair<String, String>): List<MainPageData> =
    elements.map { (data, name) -> MainPageData(name = name, data = data) }

fun newMovieSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Movie,
    fix: Boolean = true,
    initializer: MovieSearchResponse.() -> Unit = { }
): MovieSearchResponse {
    val api = APIHolder.allProviders.firstOrNull()
    val fixedUrl = if (fix && api != null) api.fixUrl(url) else url
    return MovieSearchResponse(
        name = name,
        url = fixedUrl,
        apiName = api?.name ?: "CloudStream",
        type = type
    ).apply(initializer)
}

fun MainAPI.newMovieSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Movie,
    fix: Boolean = true,
    initializer: MovieSearchResponse.() -> Unit = { }
): MovieSearchResponse {
    val fixedUrl = if (fix) fixUrl(url) else url
    return MovieSearchResponse(
        name = name,
        url = fixedUrl,
        apiName = this.name,
        type = type
    ).apply(initializer)
}

fun MainAPI.newTvSeriesSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.TvSeries,
    fix: Boolean = true,
    initializer: TvSeriesSearchResponse.() -> Unit = { }
): TvSeriesSearchResponse {
    val fixedUrl = if (fix) fixUrl(url) else url
    return TvSeriesSearchResponse(
        name = name,
        url = fixedUrl,
        apiName = this.name,
        type = type
    ).apply(initializer)
}

fun MainAPI.newAnimeSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Anime,
    fix: Boolean = true,
    initializer: AnimeSearchResponse.() -> Unit = { }
): AnimeSearchResponse {
    val fixedUrl = if (fix) fixUrl(url) else url
    return AnimeSearchResponse(
        name = name,
        url = fixedUrl,
        apiName = this.name,
        type = type
    ).apply(initializer)
}

fun MainAPI.newLiveSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Live,
    fix: Boolean = true,
    initializer: LiveSearchResponse.() -> Unit = { }
): LiveSearchResponse {
    val fixedUrl = if (fix) fixUrl(url) else url
    return LiveSearchResponse(
        name = name,
        url = fixedUrl,
        apiName = this.name,
        type = type
    ).apply(initializer)
}

fun MainAPI.newTorrentSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Torrent,
    fix: Boolean = true,
    initializer: TorrentSearchResponse.() -> Unit = { }
): TorrentSearchResponse {
    val fixedUrl = if (fix) fixUrl(url) else url
    return TorrentSearchResponse(
        name = name,
        url = fixedUrl,
        apiName = this.name,
        type = type
    ).apply(initializer)
}

fun SearchResponse.addQuality(quality: String) {
    this.quality = getQualityFromString(quality)
}

fun SearchResponse.addPoster(url: String?, headers: Map<String, String>? = null) {
    this.posterUrl = url
    this.posterHeaders = headers
}

fun LoadResponse.addPoster(url: String?, headers: Map<String, String>? = null) {
    this.posterUrl = url
    this.posterHeaders = headers
}

fun newSearchResponseList(
    list: List<SearchResponse>,
    hasNext: Boolean? = null
): SearchResponseList = SearchResponseList(items = list, hasNext = hasNext ?: list.isNotEmpty())

fun List<SearchResponse>.toNewSearchResponseList(hasNext: Boolean? = null): SearchResponseList =
    newSearchResponseList(this, hasNext)

fun newHomePageResponse(
    name: String,
    list: List<SearchResponse>,
    hasNext: Boolean? = null
): HomePageResponse = HomePageResponse(
    items = listOf(HomePageList(name = name, list = list)),
    hasNext = hasNext ?: list.isNotEmpty()
)

fun newHomePageResponse(
    data: MainPageRequest,
    list: List<SearchResponse>,
    hasNext: Boolean? = null
): HomePageResponse = HomePageResponse(
    items = listOf(HomePageList(name = data.name, list = list, isHorizontalImages = data.horizontalImages)),
    hasNext = hasNext ?: list.isNotEmpty()
)

fun newHomePageResponse(
    list: HomePageList,
    hasNext: Boolean? = null
): HomePageResponse = HomePageResponse(
    items = listOf(list),
    hasNext = hasNext ?: list.list.isNotEmpty()
)

fun newHomePageResponse(
    list: List<HomePageList>,
    hasNext: Boolean? = null
): HomePageResponse = HomePageResponse(
    items = list,
    hasNext = hasNext ?: list.any { it.list.isNotEmpty() }
)

suspend fun <T> MainAPI.newMovieLoadResponse(
    name: String,
    url: String,
    type: TvType,
    data: T,
    initializer: suspend MovieLoadResponse.() -> Unit = { }
): MovieLoadResponse {
    val serialized = when (data) {
        null -> ""
        is String -> data
        else -> AppUtils.toJson(data)
    }
    return MovieLoadResponse(
        name = name,
        url = fixUrl(url),
        apiName = this.name,
        type = type,
        dataUrl = serialized
    ).apply { initializer() }
}

suspend fun MainAPI.newMovieLoadResponse(
    name: String,
    url: String,
    type: TvType,
    dataUrl: String,
    initializer: suspend MovieLoadResponse.() -> Unit = { }
): MovieLoadResponse = MovieLoadResponse(
    name = name,
    url = fixUrl(url),
    apiName = this.name,
    type = type,
    dataUrl = dataUrl
).apply { initializer() }

suspend fun MainAPI.newTvSeriesLoadResponse(
    name: String,
    url: String,
    type: TvType,
    episodes: List<Episode>,
    initializer: suspend TvSeriesLoadResponse.() -> Unit = { }
): TvSeriesLoadResponse = TvSeriesLoadResponse(
    name = name,
    url = fixUrl(url),
    apiName = this.name,
    type = type,
    episodes = episodes
).apply { initializer() }

suspend fun MainAPI.newAnimeLoadResponse(
    name: String,
    url: String,
    type: TvType,
    comingSoonIfNone: Boolean = true,
    initializer: suspend AnimeLoadResponse.() -> Unit = { }
): AnimeLoadResponse {
    val builder = AnimeLoadResponse(
        name = name,
        url = fixUrl(url),
        apiName = this.name,
        type = type
    )
    builder.initializer()
    if (comingSoonIfNone) {
        builder.comingSoon = builder.episodes.values.all { it.isEmpty() }
    }
    return builder
}

suspend fun MainAPI.newLiveStreamLoadResponse(
    name: String,
    url: String,
    dataUrl: String,
    initializer: suspend LiveStreamLoadResponse.() -> Unit = { }
): LiveStreamLoadResponse = LiveStreamLoadResponse(
    name = name,
    url = fixUrl(url),
    apiName = this.name,
    dataUrl = dataUrl,
    comingSoon = dataUrl.isBlank()
).apply { initializer() }

suspend fun MainAPI.newTorrentLoadResponse(
    name: String,
    url: String,
    magnet: String? = null,
    torrent: String? = null,
    initializer: suspend TorrentLoadResponse.() -> Unit = { }
): TorrentLoadResponse = TorrentLoadResponse(
    name = name,
    url = fixUrl(url),
    apiName = this.name,
    dataUrl = magnet ?: torrent ?: "",
    magnet = magnet,
    torrent = torrent,
    comingSoon = magnet.isNullOrBlank() && torrent.isNullOrBlank()
).apply { initializer() }

fun AnimeSearchResponse.addEpisodes(status: DubStatus, episodes: Int?) {
    if (episodes != null) {
        val next = (this.episodes ?: emptyMap()).toMutableMap()
        next[status] = episodes
        this.episodes = next
    }
}

fun AnimeSearchResponse.addDub(episodes: Int?) {
    if (episodes == null || episodes <= 0) return
    addDubStatus(DubStatus.Dubbed, episodes)
}

fun AnimeSearchResponse.addSub(episodes: Int?) {
    if (episodes == null || episodes <= 0) return
    addDubStatus(DubStatus.Subbed, episodes)
}

fun AnimeSearchResponse.addDubStatus(status: DubStatus, episodes: Int? = null) {
    val set = this.dubStatus?.let { EnumSet.copyOf(it) } ?: EnumSet.noneOf(DubStatus::class.java)
    set.add(status)
    this.dubStatus = set
    if (this.type?.isMovieType() != true && episodes != null && episodes > 0) {
        addEpisodes(status, episodes)
    }
}

fun AnimeSearchResponse.addDubStatus(isDub: Boolean, episodes: Int? = null) {
    addDubStatus(if (isDub) DubStatus.Dubbed else DubStatus.Subbed, episodes)
}

fun AnimeSearchResponse.addDubStatus(
    dubExist: Boolean,
    subExist: Boolean,
    dubEpisodes: Int? = null,
    subEpisodes: Int? = null
) {
    if (dubExist) addDubStatus(DubStatus.Dubbed, dubEpisodes)
    if (subExist) addDubStatus(DubStatus.Subbed, subEpisodes)
}

fun AnimeSearchResponse.addDubStatus(status: String, episodes: Int? = null) {
    if (status.contains("(dub)", ignoreCase = true) || status.equals("dub", ignoreCase = true)) {
        addDubStatus(DubStatus.Dubbed, episodes)
    } else if (status.contains("(sub)", ignoreCase = true) || status.equals("sub", ignoreCase = true)) {
        addDubStatus(DubStatus.Subbed, episodes)
    }
}

fun AnimeLoadResponse.addEpisodes(status: DubStatus, episodes: List<Episode>?) {
    if (episodes.isNullOrEmpty()) return
    this.episodes[status] = (this.episodes[status] ?: emptyList()) + episodes
}

fun MainAPI.newEpisode(
    url: String,
    initializer: Episode.() -> Unit = { },
    fix: Boolean = true
): Episode {
    val ep = Episode(data = if (fix) fixUrl(url) else url)
    ep.initializer()
    return ep
}

fun <T> MainAPI.newEpisode(
    data: T,
    initializer: Episode.() -> Unit = { }
): Episode {
    if (data is String) return newEpisode(url = data, initializer = initializer, fix = true)
    val serialized = data?.let { AppUtils.toJson(it) } ?: throw ErrorLoadingException("invalid newEpisode")
    return Episode(data = serialized).apply(initializer)
}

@OptIn(FormatStringsInDatetimeFormats::class)
fun Episode.addDate(date: String?, format: String = "yyyy-MM-dd") {
    val raw = date?.trim()?.takeIf { it.isNotBlank() } ?: return
    this.date = runCatching {
        runCatching { Instant.parse(raw).toEpochMilliseconds() }.getOrElse {
            runCatching {
                val fmt = DateTimeComponents.Format { byUnicodePattern(format) }
                val components = runCatching {
                    DateTimeComponents.parse(raw, fmt)
                }.recoverCatching {
                    DateTimeComponents.parse(raw.trimStart().take(format.length), fmt)
                }.getOrThrow()
                runCatching { components.toInstantUsingOffset().toEpochMilliseconds() }
                    .recoverCatching {
                        components.toLocalDateTime().toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
                    }
                    .getOrElse {
                        components.toLocalDate().atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds()
                    }
            }.getOrElse {
                SimpleDateFormat(format, Locale.US).parse(raw)?.time
            }
        }
    }.onFailure { logError(it) }.getOrNull()
}

fun Episode.addDate(date: LocalDate?) {
    this.date = date?.atStartOfDayIn(TimeZone.currentSystemDefault())?.toEpochMilliseconds()
}

fun Episode.addDate(date: Instant?) {
    this.date = date?.toEpochMilliseconds()
}

fun Episode.addDate(date: Date?) {
    this.date = date?.time
}

fun Episode.addDate(timestamp: Long?) {
    this.date = timestamp
}

suspend fun newSubtitleFile(
    lang: String,
    url: String,
    initializer: suspend SubtitleFile.() -> Unit = { }
): SubtitleFile = SubtitleFile(lang = lang, url = url).apply { initializer() }

suspend fun newAudioFile(
    lang: String,
    url: String,
    initializer: suspend AudioFile.() -> Unit = { }
): AudioFile = AudioFile(lang = lang, url = url).apply { initializer() }
