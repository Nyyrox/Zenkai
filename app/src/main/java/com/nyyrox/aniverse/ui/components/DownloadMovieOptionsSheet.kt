package com.nyyrox.aniverse.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.data.download.DownloadAudioInspector
import com.nyyrox.aniverse.data.download.DownloadPreferences
import com.nyyrox.aniverse.data.download.DownloadStreamInspection
import com.nyyrox.aniverse.data.download.ExternalDownloaderMode
import com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository
import com.nyyrox.aniverse.data.movie.ExtensionLaunchRequest
import com.nyyrox.aniverse.data.movie.MovieDub
import com.nyyrox.aniverse.data.movie.MovieManualCandidate
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.movie.MovieSeason
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.util.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MonoObsidian = Color(0xFF09090B)
private val MonoSurface = Color(0xFF111114)
private val MonoRecessed = Color(0xFF0C0C0F)
private val MonoBorder = Color(0x26FFFFFF)
private val MonoBorderSubtle = Color(0x14FFFFFF)
private val MonoMuted = Color(0xFF8E8E98)
private val MonoSilver = Color(0xFFD4D4DC)

data class MovieQualityOption(
    val id: String,
    val label: String,
    val resolution: String,
    val approxSize: String,
    val streamUrl: String? = null,
    val formatTag: String = "",
    val specTag: String = "",
    val resolutionNum: Int? = null
)

val MOVIE_QUALITY_OPTIONS = listOf(
    MovieQualityOption("4K", "4K", "3840x2160", "~4.5 GB", resolutionNum = 2160),
    MovieQualityOption("1080p", "1080p", "1920x1080", "~1.8 GB", resolutionNum = 1080),
    MovieQualityOption("720p", "720p", "1280x720", "~950 MB", resolutionNum = 720),
    MovieQualityOption("480p", "480p", "854x480", "~500 MB", resolutionNum = 480),
    MovieQualityOption("360p", "360p", "640x360", "~260 MB", resolutionNum = 360),
    MovieQualityOption("Auto HD", "Auto HD", "Best Quality", "Optimal")
)

private fun formatDownloadSizeBytes(bytes: Long?): String? {
    val b = bytes ?: return null
    if (b <= 0L) return null
    val gb = b / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return String.format(java.util.Locale.US, "%.2f GB", gb)
    val mb = b / (1024.0 * 1024.0)
    return String.format(java.util.Locale.US, "%.0f MB", mb)
}

internal fun buildMovieQualityOptions(
    streams: List<MovieStream>,
    inspection: DownloadStreamInspection?
): List<MovieQualityOption> {
    val hlsScanned = inspection?.qualities.orEmpty()
    if (streams.size <= 1 && hlsScanned.isNotEmpty()) {
        return hlsScanned.map { q ->
            MovieQualityOption(
                id = q.id,
                label = q.label,
                resolution = q.resolution,
                approxSize = q.approxSize,
                formatTag = "HLS"
            )
        }
    }
    if (streams.isEmpty()) return emptyList()

    val uniqueStreams = streams.distinctBy { s ->
        val u = s.downloadUrl?.takeIf { it.isNotBlank() } ?: s.streamUrl
        if (u.isNotBlank()) u else "${s.quality}|${s.size ?: 0}|${s.sizeLabel.orEmpty()}"
    }

    val usedIds = mutableMapOf<String, Int>()
    val streamOpts = uniqueStreams.map { s ->
        val rawQ = s.quality.trim().ifBlank { "1080p" }
        val qLow = rawQ.lowercase()
        val uLow = (s.downloadUrl ?: s.streamUrl).lowercase()
        val resNum = s.resolutionNum ?: when {
            qLow.contains("2160") || qLow.contains("4k") -> 2160
            qLow.contains("1440") || qLow.contains("2k") -> 1440
            qLow.contains("1080") -> 1080
            qLow.contains("720") -> 720
            qLow.contains("480") -> 480
            qLow.contains("360") -> 360
            else -> null
        }
        val resDim = when {
            resNum != null && resNum >= 2160 -> "3840x2160"
            resNum != null && resNum >= 1440 -> "2560x1440"
            resNum == 1080 || qLow.contains("1080") -> "1920x1080"
            resNum == 720 || qLow.contains("720") -> "1280x720"
            resNum == 480 || qLow.contains("480") -> "854x480"
            resNum == 360 || qLow.contains("360") -> "640x360"
            else -> "${resNum ?: 1080}p"
        }
        val shortLabel = when {
            resNum != null && resNum >= 2160 -> "4K · 2160p"
            resNum != null && resNum >= 1440 -> "2K · 1440p"
            resNum != null -> "${resNum}p"
            else -> rawQ
        }
        val fmtTag = when {
            s.format.equals("7z", true) || uLow.contains(".7z") -> "7Z"
            s.format.equals("rar", true) || uLow.contains(".rar") -> "RAR"
            s.format.equals("zip", true) || s.isDownloadOnly || uLow.contains(".zip") -> "ZIP"
            s.format.equals("mkv", true) || uLow.contains(".mkv") -> "MKV"
            s.format.equals("hls", true) || uLow.contains(".m3u8") -> "HLS"
            s.format.equals("webm", true) || uLow.contains(".webm") -> "WEBM"
            else -> "MP4"
        }
        val strippedSpec = rawQ
            .replace(Regex("""(?i)\b(2160p|1440p|1080p|720p|480p|360p|4k|2k)\b"""), "")
            .replace(Regex("""\s*[·|•-]+\s*"""), " · ")
            .trim(' ', '·', '-', '|')
        val sizeStr = s.sizeLabel?.takeIf { it.isNotBlank() }
            ?: formatDownloadSizeBytes(s.size)
            ?: when {
                resNum != null && resNum >= 2160 -> "~8.0 GB"
                resNum != null && resNum >= 1440 -> "~3.5 GB"
                resNum == 1080 -> "~1.8 GB"
                resNum == 720 -> "~950 MB"
                else -> "~1.2 GB"
            }
        val baseId = rawQ
        val cnt = (usedIds[baseId] ?: 0) + 1
        usedIds[baseId] = cnt
        val uniqueId = if (cnt > 1) "$baseId #$cnt" else baseId
        MovieQualityOption(
            id = uniqueId,
            label = shortLabel,
            resolution = resDim,
            approxSize = sizeStr,
            streamUrl = s.downloadUrl?.takeIf { it.isNotBlank() } ?: s.streamUrl,
            formatTag = fmtTag,
            specTag = strippedSpec,
            resolutionNum = resNum
        )
    }

    if (streams.all { it.isDownloadOnly }) return streamOpts
    val hasAuto = streamOpts.any { it.id.equals("Auto HD", ignoreCase = true) || it.id.equals("Auto", ignoreCase = true) }
    return if (hasAuto) streamOpts else streamOpts + MovieQualityOption(
        id = "Auto HD",
        label = "Auto HD",
        resolution = "Best Available",
        approxSize = "Optimal"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadMovieOptionsSheet(
    movieId: Int,
    title: String,
    type: String = "movie",
    season: Int = 1,
    episode: Int = 1,
    episodeTitle: String? = null,
    episodesRange: IntRange? = null,
    availableSeasons: List<MovieSeason> = emptyList(),
    poster: String? = null,
    backdrop: String? = null,
    overview: String? = null,
    year: String? = null,
    imdbId: String? = null,
    initialQuality: String? = null,
    initialDubId: String? = null,
    initialServerId: String = "moviebox",
    onServerChange: (String) -> Unit = {},
    availableDubs: List<MovieDub>? = null,
    availableStreams: List<MovieStream>? = null,
    initialStreamUrl: String? = null,
    initialExtensionToken: String? = null,
    initialPinnedCandidate: MovieManualCandidate? = null,
    initialPinnedExtensionReq: ExtensionLaunchRequest? = null,
    onDismiss: () -> Unit,
    onSelectionHint: ((com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint) -> Unit)? = null,
    onStartDownload: (quality: String, dubId: String?, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit,
    onStartBatchDownload: ((season: Int, episodes: List<Int>, quality: String, dubId: String?, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit)? = null,
    onStartAllSeasonsDownload: ((seasons: List<MovieSeason>, quality: String, dubId: String?, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val storage = remember { StorageManager(context) }
    val uiScope = androidx.compose.runtime.rememberCoroutineScope()

    val directServers = remember(movieId, type, initialPinnedExtensionReq, initialServerId) {
        val base = MovieRepository.getDownloadDirectServers(movieId, type)
        val extItem = initialPinnedExtensionReq?.item
        if (extItem != null && base.none { it.first.equals(extItem.serverId, ignoreCase = true) }) {
            listOf(extItem.serverId to extItem.pluginName) + base
        } else base
    }

    var selectedServerId by remember(initialServerId) {
        mutableStateOf(
            initialServerId.takeIf {
                MovieRepository.isTmdbDirectServerId(it) ||
                    initialPinnedExtensionReq?.item?.serverId.equals(it, ignoreCase = true)
            } ?: "moviebox"
        )
    }

    var resolvedDubs by remember(availableDubs) {
        mutableStateOf(availableDubs ?: emptyList())
    }
    var isLoadingDubs by remember {
        mutableStateOf(availableDubs == null)
    }

    var selectedDub by remember(initialDubId, resolvedDubs) {
        mutableStateOf(
            initialDubId ?: resolvedDubs.firstOrNull { it.selected }?.id
        )
    }

    var currentStreams by remember(availableStreams) {
        mutableStateOf(availableStreams ?: emptyList())
    }
    var isLoadingStreams by remember {
        mutableStateOf(availableStreams.isNullOrEmpty())
    }
    var rescanNonce by remember { mutableStateOf(0) }
    val isTv = type.equals("tv", ignoreCase = true)
    val showSeasonScope = isTv && availableSeasons.isNotEmpty() && episodesRange != null && onStartAllSeasonsDownload != null
    var downloadAllSeasons by remember(showSeasonScope) {
        mutableStateOf(showSeasonScope && availableSeasons.size > 1)
    }
    var activeBatchSeason by remember(season) { mutableStateOf(season) }
    val scanEpisode = episodesRange?.first ?: episode

    var streamInspection by remember(selectedServerId, movieId, activeBatchSeason, scanEpisode) {
        mutableStateOf<DownloadStreamInspection?>(null)
    }
    var isInspectingAudio by remember { mutableStateOf(false) }

    var availableSubtitles by remember { mutableStateOf<List<SubtitleTrack>>(emptyList()) }
    var isScanningCaptions by remember { mutableStateOf(true) }
    var selectedCaptionLangs by remember { mutableStateOf(setOf("English")) }
    var hasUserEditedCaptions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val pref = withContext(Dispatchers.IO) { UserPreferences.getSubLanguageSync(context) }
            val normPref = SubtitleRepository.normalizeLanguage(pref)
            if (normPref.isNotBlank() && !hasUserEditedCaptions) {
                selectedCaptionLangs = setOf(normPref)
            }
        } catch (_: Exception) {}
    }

    val qualityOptions = remember(currentStreams, streamInspection) {
        buildMovieQualityOptions(currentStreams, streamInspection)
    }

    val matchedInitialQualityId = remember(initialStreamUrl, qualityOptions, currentStreams) {
        val targetUrl = initialStreamUrl?.trim()?.takeIf { it.isNotBlank() } ?: return@remember null
        qualityOptions.firstOrNull { opt ->
            val u = opt.streamUrl?.trim() ?: return@firstOrNull false
            u == targetUrl
        }?.id ?: currentStreams.firstOrNull {
            it.streamUrl.trim() == targetUrl || it.downloadUrl?.trim() == targetUrl
        }?.let { matched ->
            val matchUrl = matched.downloadUrl?.takeIf { it.isNotBlank() } ?: matched.streamUrl
            qualityOptions.firstOrNull { it.streamUrl == matchUrl }?.id
                ?: qualityOptions.firstOrNull { it.id.equals(matched.quality, ignoreCase = true) }?.id
        }
    }

    val savedAudio = remember { storage.getLastDownloadAudio() }
    val savedQuality = remember { storage.getLastDownloadQuality() }
    var hasUserPickedQuality by remember(selectedServerId, movieId, activeBatchSeason, scanEpisode) {
        mutableStateOf(false)
    }
    var selectedQuality by remember {
        mutableStateOf(
            matchedInitialQualityId
                ?: initialQuality?.takeIf { iq -> qualityOptions.any { it.id.equals(iq, ignoreCase = true) } }
                ?: savedQuality?.takeIf { sq -> qualityOptions.any { it.id.equals(sq, ignoreCase = true) } }
                ?: qualityOptions.firstOrNull { !it.id.equals("Auto HD", ignoreCase = true) }?.id
                ?: qualityOptions.firstOrNull()?.id
                ?: "1080p"
        )
    }

    LaunchedEffect(qualityOptions, hasUserPickedQuality, matchedInitialQualityId) {
        if (qualityOptions.isEmpty()) return@LaunchedEffect
        val stillExists = qualityOptions.any { it.id.equals(selectedQuality, ignoreCase = true) }
        if (!stillExists) {
            hasUserPickedQuality = false
        }
        if (!hasUserPickedQuality) {
            selectedQuality = matchedInitialQualityId
                ?: initialQuality?.takeIf { iq -> qualityOptions.any { it.id.equals(iq, ignoreCase = true) } }
                ?: savedQuality?.takeIf { sq -> qualityOptions.any { it.id.equals(sq, ignoreCase = true) } }
                ?: qualityOptions.firstOrNull { !it.id.equals("Auto HD", ignoreCase = true) }?.id
                ?: qualityOptions.first().id
        }
    }

    val effectiveFetchDubKey = remember(selectedServerId, selectedDub) {
        if (selectedServerId.equals("moviebox", ignoreCase = true)) {
            DownloadAudioInspector.stripHlsAudioTokenForMovieBox(selectedDub)
        } else null
    }
    val initialFetchDubKey = remember(initialServerId, initialDubId) {
        if (initialServerId.equals("moviebox", ignoreCase = true)) {
            DownloadAudioInspector.stripHlsAudioTokenForMovieBox(initialDubId)
        } else null
    }
    val activeExtReq = remember(initialPinnedExtensionReq, initialExtensionToken) {
        initialPinnedExtensionReq ?: initialExtensionToken?.let { ExtensionBrowseRepository.getLaunchRequest(it) }
    }
    val activeExtToken = activeExtReq?.token ?: initialExtensionToken

    LaunchedEffect(selectedServerId, effectiveFetchDubKey, movieId, type, activeBatchSeason, scanEpisode, rescanNonce) {
        val reusePlayerStreams = !availableStreams.isNullOrEmpty() &&
            rescanNonce == 0 &&
            selectedServerId.equals(initialServerId, ignoreCase = true) &&
            activeBatchSeason == season &&
            scanEpisode == episode &&
            effectiveFetchDubKey == initialFetchDubKey
        isLoadingStreams = !reusePlayerStreams
        isScanningCaptions = true
        val fetchServerId = selectedServerId
        withContext(Dispatchers.IO) {
            try {
                coroutineScope {
                    val streamJob = if (reusePlayerStreams) null else async {
                        try {
                            val cand = initialPinnedCandidate?.takeIf { it.sourceServerId.equals(fetchServerId, ignoreCase = true) }
                            when {
                                cand != null -> MovieRepository.resolveManualCandidate(
                                    candidate = cand,
                                    fallbackTmdbId = movieId,
                                    fallbackType = type,
                                    season = activeBatchSeason,
                                    episode = scanEpisode,
                                    dubId = effectiveFetchDubKey,
                                    fallbackImdbId = imdbId,
                                    serverId = fetchServerId,
                                    onPartialResult = { partial ->
                                        if (partial.streams.isNotEmpty()) {
                                            uiScope.launch(Dispatchers.Main) {
                                                if (selectedServerId == fetchServerId) {
                                                    currentStreams = (currentStreams + partial.streams)
                                                        .distinctBy { it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl }
                                                }
                                            }
                                        }
                                    }
                                )
                                activeExtReq != null && fetchServerId.equals(activeExtReq.item.serverId, ignoreCase = true) ->
                                    ExtensionBrowseRepository.resolveExtensionPlayback(
                                        req = activeExtReq,
                                        season = activeBatchSeason,
                                        episode = scanEpisode,
                                        dubId = effectiveFetchDubKey,
                                        fallbackTmdbId = movieId,
                                        fallbackImdbId = imdbId,
                                        onPartialResult = { partial ->
                                            if (partial.streams.isNotEmpty()) {
                                                uiScope.launch(Dispatchers.Main) {
                                                    if (selectedServerId == fetchServerId) {
                                                        currentStreams = (currentStreams + partial.streams)
                                                            .distinctBy { it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                else -> MovieRepository.fetchMovieStream(
                                    id = movieId,
                                    type = type,
                                    season = activeBatchSeason,
                                    episode = scanEpisode,
                                    title = title,
                                    year = year,
                                    dubId = effectiveFetchDubKey,
                                    imdbId = imdbId,
                                    serverId = fetchServerId,
                                    onPartialResult = { partial ->
                                        if (partial.streams.isNotEmpty()) {
                                            uiScope.launch(Dispatchers.Main) {
                                                if (selectedServerId == fetchServerId) {
                                                    currentStreams = (currentStreams + partial.streams)
                                                        .distinctBy { it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl }
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        } catch (_: Exception) { null }
                    }
                    val osJob = async {
                        try {
                            if (movieId > 0 || !imdbId.isNullOrBlank()) {
                                SubtitleRepository.fetchOpenSubtitlesByTmdb(
                                    tmdbId = movieId,
                                    type = type,
                                    title = title,
                                    season = activeBatchSeason,
                                    episode = scanEpisode,
                                    imdbId = imdbId
                                )
                            } else emptyList()
                        } catch (_: Exception) { emptyList() }
                    }
                    val streamRes = streamJob?.await()
                    val osSubs = osJob.await()
                    val mbSubs = streamRes?.subtitles?.mapIndexed { idx, s ->
                        SubtitleTrack(
                            id = s.id,
                            label = s.label,
                            language = SubtitleRepository.normalizeLanguage(s.language),
                            url = s.url,
                            isDefault = s.language.equals("English", ignoreCase = true) && idx == 0,
                            source = streamRes.server.ifBlank { "Server" }
                        )
                    }.orEmpty()
                    val combinedSubs = (mbSubs + osSubs).distinctBy { it.url }

                    withContext(Dispatchers.Main) {
                        if (selectedServerId == fetchServerId && streamRes != null) {
                            if (fetchServerId.equals("moviebox", ignoreCase = true) && resolvedDubs.isEmpty() && streamRes.dubs.isNotEmpty()) {
                                resolvedDubs = streamRes.dubs
                            }
                            val combinedDownloadables = (streamRes.streams + streamRes.downloadableFiles)
                                .distinctBy { it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl }
                            if (combinedDownloadables.isNotEmpty()) {
                                currentStreams = combinedDownloadables
                            }
                        }
                        availableSubtitles = combinedSubs
                        if (!hasUserEditedCaptions && combinedSubs.isNotEmpty()) {
                            val availLangs = combinedSubs.map { SubtitleRepository.normalizeLanguage(it.language.ifBlank { it.label }) }.distinct()
                            val curPref = selectedCaptionLangs.firstOrNull()
                            if (curPref == null || availLangs.none { it.equals(curPref, ignoreCase = true) }) {
                                val eng = availLangs.firstOrNull { it.equals("English", ignoreCase = true) }
                                selectedCaptionLangs = setOfNotNull(eng ?: availLangs.firstOrNull())
                            }
                        }
                        isLoadingDubs = false
                        isLoadingStreams = false
                        isScanningCaptions = false
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    isLoadingDubs = false
                    isLoadingStreams = false
                    isScanningCaptions = false
                }
            }
        }
    }

    LaunchedEffect(currentStreams, selectedQuality, qualityOptions) {
        val pickedOpt = qualityOptions.firstOrNull { it.id.equals(selectedQuality, ignoreCase = true) }
        val target = pickedOpt?.streamUrl?.let { optUrl ->
            currentStreams.firstOrNull { (it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl) == optUrl }
        } ?: currentStreams.find { it.quality.equals(selectedQuality, ignoreCase = true) }
            ?: currentStreams.firstOrNull()
        val targetUrl = target?.downloadUrl?.takeIf { it.startsWith("http") }
            ?: target?.streamUrl?.takeIf { it.startsWith("http") }
        if (target == null || targetUrl.isNullOrBlank()) {
            streamInspection = null
            isInspectingAudio = false
            return@LaunchedEffect
        }
        isInspectingAudio = true
        val inspected = DownloadAudioInspector.inspectDownloadStream(
            streamUrl = targetUrl,
            headers = target.headers,
            formatHint = target.format,
            qualityLabel = target.quality,
            specTag = target.downloadFileName.orEmpty()
        )
        streamInspection = inspected
        if (inspected.hlsAudioTracks.isNotEmpty()) {
            val hlsIds = inspected.hlsAudioTracks.map { it.id }.toSet()
            if (selectedDub != DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN && selectedDub !in hlsIds) {
                selectedDub = if (DownloadAudioInspector.shouldDefaultToAllHlsAudio(
                        inspected.hlsAudioTracks,
                        selectedDub ?: initialDubId
                    )
                ) {
                    DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                } else {
                    DownloadAudioInspector.selectDefaultSingleHlsTrack(
                        inspected.hlsAudioTracks,
                        selectedDub ?: initialDubId ?: savedAudio
                    )?.id ?: DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                }
            }
        }
        isInspectingAudio = false
    }

    val activeSeasonEpList: List<Int> = remember(showSeasonScope, downloadAllSeasons, activeBatchSeason, availableSeasons, episodesRange) {
        if (showSeasonScope) {
            val sObj = availableSeasons.find { it.seasonNumber == activeBatchSeason }
            val count = sObj?.episodeCount ?: episodesRange?.count() ?: 1
            (1..count).toList()
        } else {
            episodesRange?.toList() ?: listOf(episode)
        }
    }

    val totalSeriesEpisodes = remember(availableSeasons) {
        availableSeasons.sumOf { it.episodeCount.coerceAtLeast(0) }.coerceAtLeast(1)
    }

    val headerTitle = when {
        !isTv -> "Download Movie"
        downloadAllSeasons -> "Download Entire Series"
        episodesRange != null && activeSeasonEpList.size > 1 -> "Download Episodes ${activeSeasonEpList.first()}–${activeSeasonEpList.last()}"
        else -> "Download Episode $episode"
    }
    val subtitleText = when {
        !isTv -> "$title${if (!year.isNullOrBlank()) " ($year)" else ""}"
        downloadAllSeasons -> "${availableSeasons.size} seasons · $totalSeriesEpisodes episodes · $title"
        episodesRange != null && activeSeasonEpList.size > 1 -> "${activeSeasonEpList.size} episodes · Season $activeBatchSeason · $title"
        else -> "S$season E$episode · $title"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MonoObsidian,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 2.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0x33FFFFFF))
            )
        }
    ) {
        CompositionLocalProvider(LocalOverscrollFactory provides null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                val bobT = rememberInfiniteTransition(label = "bob")
                val bob by bobT.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "bobY"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer { translationY = (bob - 0.5f) * 4.dp.toPx() }
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MonoSurface)
                            .border(1.dp, MonoBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Download, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = headerTitle,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitleText,
                            color = MonoMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MonoSurface)
                            .border(1.dp, MonoBorder, CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }

                // Series Scope / Season Picker
                if (showSeasonScope) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "DOWNLOAD SCOPE",
                            color = MonoMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (availableSeasons.size > 1) {
                                item(key = "scope_all") {
                                    MonoChip(
                                        selected = downloadAllSeasons,
                                        onClick = { downloadAllSeasons = true }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "All Seasons ($totalSeriesEpisodes)",
                                                color = if (downloadAllSeasons) Color.Black else MonoSilver,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (downloadAllSeasons) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                            items(availableSeasons, key = { "scope_s_${it.seasonNumber}" }) { sItem ->
                                val isSel = !downloadAllSeasons && activeBatchSeason == sItem.seasonNumber
                                MonoChip(
                                    selected = isSel,
                                    onClick = {
                                        downloadAllSeasons = false
                                        activeBatchSeason = sItem.seasonNumber
                                    }
                                ) {
                                    Text(
                                        text = "Season ${sItem.seasonNumber} (${sItem.episodeCount})",
                                        color = if (isSel) Color.Black else MonoSilver,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Server Selection
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "SERVER",
                        color = MonoMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(directServers, key = { "dl_srv_${it.first}" }) { (srvKey, srvLabel) ->
                            val isSel = selectedServerId.equals(srvKey, ignoreCase = true)
                            MonoChip(
                                selected = isSel,
                                onClick = {
                                    if (!isSel) {
                                        selectedServerId = srvKey
                                        currentStreams = emptyList()
                                        resolvedDubs = emptyList()
                                        selectedDub = null
                                        streamInspection = null
                                        onServerChange(srvKey)
                                    }
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = srvLabel,
                                        color = if (isSel) Color.Black else MonoSilver,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (isSel) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                // Audio Track Selection
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.GraphicEq, null, tint = MonoMuted, modifier = Modifier.size(15.dp))
                            Text(
                                text = "AUDIO TRACK",
                                color = MonoMuted,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        if (isLoadingDubs || isInspectingAudio) {
                            CircularProgressIndicator(color = MonoSilver, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        }
                    }

                    val hlsAudioTracks = streamInspection?.hlsAudioTracks.orEmpty()
                    val containerTracks = streamInspection?.containerAudioTracks.orEmpty()

                    if (hlsAudioTracks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (selectedDub == DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN && hlsAudioTracks.size > 1) {
                                    "HLS Audio (${hlsAudioTracks.size} tracks) · all tracks selected"
                                } else {
                                    "HLS Audio (${hlsAudioTracks.size} tracks)"
                                },
                                color = MonoSilver,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(hlsAudioTracks, key = { it.id }) { track ->
                                    val isSel = selectedDub == track.id
                                    val subMeta = listOfNotNull(
                                        track.language?.let { DownloadAudioInspector.normalizeAudioLangName(it) }?.takeIf { !it.equals(track.name, true) },
                                        track.channels,
                                        if (track.isDefault) "Default" else null
                                    ).joinToString(" · ").ifBlank { "Single track" }
                                    MonoChip(
                                        selected = isSel,
                                        onClick = { selectedDub = track.id }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = track.name,
                                                color = if (isSel) Color.Black else MonoSilver,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = subMeta,
                                                color = if (isSel) Color(0xFF474750) else MonoMuted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                                item(key = "hls_all") {
                                    val isSel = selectedDub == DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                                    MonoChip(
                                        selected = isSel,
                                        onClick = { selectedDub = DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "All Audio",
                                                color = if (isSel) Color.Black else MonoSilver,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "All ${hlsAudioTracks.size} tracks",
                                                color = if (isSel) Color(0xFF474750) else MonoMuted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (resolvedDubs.isEmpty() && !isLoadingDubs) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MonoSurface)
                                    .border(1.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (containerTracks.size > 1) "${containerTracks.size} Audio Tracks Available" else "Original Audio",
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = when {
                                                containerTracks.size > 1 -> "Muxed in ${(streamInspection?.format ?: "mkv").uppercase()}"
                                                containerTracks.size == 1 -> containerTracks.first().label
                                                else -> "Default track"
                                            },
                                            color = MonoSilver,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (containerTracks.size > 1) {
                                        Text(
                                            text = containerTracks.joinToString(" · ") { "Track ${it.trackIndex}: ${it.label}" },
                                            color = MonoMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    val isSelected = selectedDub == null
                                    MonoChip(
                                        selected = isSelected,
                                        onClick = { selectedDub = null }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Original",
                                                color = if (isSelected) Color.Black else MonoSilver,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Default",
                                                color = if (isSelected) Color(0xFF474750) else MonoMuted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }

                                items(resolvedDubs, key = { it.id }) { dub ->
                                    val isSelected = selectedDub == dub.id
                                    MonoChip(
                                        selected = isSelected,
                                        onClick = { selectedDub = dub.id }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = dub.label,
                                                color = if (isSelected) Color.Black else MonoSilver,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Dubbed",
                                                color = if (isSelected) Color(0xFF474750) else MonoMuted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                            if (containerTracks.size > 1) {
                                Text(
                                    text = "Available audio in ${(streamInspection?.format ?: "MP4").uppercase()}: ${containerTracks.joinToString(" · ") { it.label }}",
                                    color = MonoSilver,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Video Quality Selection (shows EVERY MKV / direct encode / downloadable archive clearly)
                val concreteCount = qualityOptions.count { !it.id.equals("Auto HD", true) }
                val isDownloadOnlySelection = currentStreams.isNotEmpty() && currentStreams.all { it.isDownloadOnly }
                val useDetailedQualityList = currentStreams.isNotEmpty() &&
                    qualityOptions.any { it.formatTag in setOf("MKV", "ZIP", "RAR", "7Z", "MP4") || it.specTag.isNotBlank() }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.HighQuality, null, tint = MonoMuted, modifier = Modifier.size(15.dp))
                            Text(
                                text = "VIDEO QUALITY",
                                color = MonoMuted,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        if (isLoadingStreams) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CircularProgressIndicator(color = MonoSilver, strokeWidth = 1.8.dp, modifier = Modifier.size(13.dp))
                                Text("Scanning qualities...", color = MonoMuted, fontSize = 10.5.sp)
                            }
                        } else if (currentStreams.isNotEmpty()) {
                            Text(
                                text = "$concreteCount ${if (concreteCount == 1) "quality" else "qualities"} ready",
                                color = MonoSilver,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (isLoadingStreams && qualityOptions.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MonoSurface)
                                        .border(1.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                                )
                            }
                        }
                    } else if (qualityOptions.isEmpty()) {
                        val srvIdx = directServers.indexOfFirst { it.first.equals(selectedServerId, ignoreCase = true) }
                        val nextSrv = if (directServers.size > 1 && srvIdx >= 0) directServers[(srvIdx + 1) % directServers.size] else null
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MonoSurface)
                                .border(1.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No downloadable streams found on this server",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Try switching to another server or retry scanning links.",
                                color = MonoMuted,
                                fontSize = 11.5.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (nextSrv != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White)
                                            .clickable {
                                                selectedServerId = nextSrv.first
                                                currentStreams = emptyList()
                                                resolvedDubs = emptyList()
                                                selectedDub = null
                                                streamInspection = null
                                                onServerChange(nextSrv.first)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Switch to ${nextSrv.second}",
                                            color = Color.Black,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, MonoBorder, RoundedCornerShape(10.dp))
                                        .clickable { rescanNonce++ }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("Retry Scan", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else if (useDetailedQualityList) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isDownloadOnlySelection) {
                                Text(
                                    text = "Not streamable directly — verified archive/file(s) below can be downloaded.",
                                    color = Color(0xFF4ADE80),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                                )
                            }
                            qualityOptions.forEach { opt ->
                                val isSel = selectedQuality.equals(opt.id, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSel) Color(0x1EFFFFFF) else MonoSurface)
                                        .border(
                                            width = if (isSel) 1.2.dp else 1.dp,
                                            color = if (isSel) Color.White else MonoBorderSubtle,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            hasUserPickedQuality = true
                                            selectedQuality = opt.id
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = opt.label,
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (opt.formatTag.isNotBlank()) {
                                                Text(
                                                    text = opt.formatTag,
                                                    color = MonoSilver,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x18FFFFFF))
                                                        .border(0.8.dp, MonoBorderSubtle, RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        val subSpec = opt.specTag.ifBlank { opt.resolution }
                                        Text(
                                            text = subSpec,
                                            color = if (isSel) MonoSilver else MonoMuted,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = opt.approxSize,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (isSel) Color.White else Color.Transparent)
                                            .border(1.2.dp, if (isSel) Color.White else Color(0x40FFFFFF), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSel) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(qualityOptions, key = { it.id }) { opt ->
                                val isSel = selectedQuality.equals(opt.id, ignoreCase = true)
                                MonoChip(
                                    selected = isSel,
                                    onClick = {
                                        hasUserPickedQuality = true
                                        selectedQuality = opt.id
                                    }
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = opt.label,
                                            color = if (isSel) Color.Black else MonoSilver,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = opt.approxSize,
                                            color = if (isSel) Color(0xFF474750) else MonoMuted,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Captions / Subtitle Languages Selector
                CaptionLanguageSelectorSection(
                    availableSubtitles = availableSubtitles,
                    isLoading = isScanningCaptions,
                    selectedLanguages = selectedCaptionLangs,
                    onToggleLanguage = { lang ->
                        hasUserEditedCaptions = true
                        selectedCaptionLangs = if (selectedCaptionLangs.any { it.equals(lang, ignoreCase = true) }) {
                            selectedCaptionLangs.filterNot { it.equals(lang, ignoreCase = true) }.toSet()
                        } else {
                            selectedCaptionLangs + lang
                        }
                    },
                    onClearAll = {
                        hasUserEditedCaptions = true
                        selectedCaptionLangs = emptySet()
                    }
                )

                Spacer(Modifier.height(6.dp))
            }

            // Sticky Two-Line Footer (Primary Download + 1DM / Link Handoff)
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.97f else 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                label = "dlPress"
            )

            val selectedDubLabel = resolvedDubs.firstOrNull { it.id == selectedDub }?.label
                ?: DownloadAudioInspector.formatDownloadAudioDisplay(selectedDub)
            val selectedQualityLabelShort = qualityOptions.firstOrNull { it.id.equals(selectedQuality, true) }?.label ?: selectedQuality
            val storageLoc = DownloadPreferences.getStorageLocation(context)
            val defaultTree = com.nyyrox.aniverse.data.download.DownloadExporter.defaultTree(context)
            val askEachTime = com.nyyrox.aniverse.data.download.DownloadExporter.askEveryTime(context)
            val extMode = DownloadPreferences.getExternalDownloaderMode(context)
            val saveDestLabel = when {
                extMode == ExternalDownloaderMode.ASK_EXTERNAL -> "External Downloader (1DM / ADM)"
                askEachTime -> "Ask folder every time"
                defaultTree != null -> "Folder: ${com.nyyrox.aniverse.data.download.DownloadExporter.folderLabel(context, defaultTree) ?: "Custom"}"
                storageLoc == com.nyyrox.aniverse.data.download.DownloadStorageLocation.EXTERNAL_PUBLIC -> "Movies / Zenkai (Public)"
                else -> "App Storage (Private)"
            }
            var pendingDispatch by remember { mutableStateOf<((Uri?) -> Unit)?>(null) }
            val folderPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { picked ->
                val act = pendingDispatch
                pendingDispatch = null
                if (picked != null && act != null) {
                    com.nyyrox.aniverse.data.download.DownloadExporter.persistTree(context, picked)
                    act(picked)
                    onDismiss()
                }
            }

            val pickedOpt = qualityOptions.firstOrNull { it.id.equals(selectedQuality, ignoreCase = true) }
            val targetStream = pickedOpt?.streamUrl?.let { optUrl ->
                currentStreams.firstOrNull { (it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl) == optUrl }
            } ?: com.nyyrox.aniverse.data.download.DownloadManager.matchBestStreamForQuality(
                streams = currentStreams,
                requestedQuality = selectedQuality,
                expectsMultiAudio = streamInspection?.multiAudioDetected == true
            ) ?: currentStreams.firstOrNull()
            val resolvedDirectUrl = targetStream?.downloadUrl?.takeIf { it.startsWith("http") }
                ?: targetStream?.streamUrl?.takeIf { it.startsWith("http") }
            val resolvedDirectHeaders = targetStream?.headers.orEmpty()
            val hasStreamReady = currentStreams.isNotEmpty() || qualityOptions.isNotEmpty()

            val triggerExternalHandoff: () -> Unit = {
                val url = resolvedDirectUrl
                if (url != null) {
                    DownloadPreferences.launchExternalDownloader(
                        context = context,
                        url = url,
                        title = "$title ($selectedQualityLabelShort)",
                        headers = resolvedDirectHeaders
                    )
                } else {
                    android.widget.Toast.makeText(context, "Select a server with an available stream first", android.widget.Toast.LENGTH_SHORT).show()
                }
            }

            HorizontalDivider(color = MonoBorderSubtle)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MonoObsidian)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saving to: $saveDestLabel",
                        color = MonoMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedDubLabel.isNotBlank()) {
                        Text(
                            text = "$selectedDubLabel · $selectedQualityLabelShort",
                            color = MonoSilver,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                val isBatchRequest = downloadAllSeasons || (episodesRange != null && activeSeasonEpList.size > 1)
                val actionLabel = when {
                    isLoadingStreams && !hasStreamReady -> "Scanning Streams..."
                    !hasStreamReady -> "No Stream Found"
                    downloadAllSeasons -> "Download All $totalSeriesEpisodes Eps"
                    episodesRange != null && activeSeasonEpList.size > 1 -> "Download ${activeSeasonEpList.size} Eps"
                    extMode == ExternalDownloaderMode.ASK_EXTERNAL -> "Send to 1DM / External"
                    else -> "Download ($selectedQualityLabelShort)"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (hasStreamReady) 1f else 0.45f }
                            .clip(RoundedCornerShape(25.dp))
                            .background(Color.White)
                            .zenkaiFocus(shape = RoundedCornerShape(25.dp), interactionSource = source)
                            .clickable(enabled = hasStreamReady, interactionSource = source, indication = null) {
                                if (!isBatchRequest && extMode == ExternalDownloaderMode.ASK_EXTERNAL && resolvedDirectUrl != null) {
                                    storage.saveDownloadSettings(selectedDubLabel, selectedQuality, selectedServerId)
                                    triggerExternalHandoff()
                                    onDismiss()
                                    return@clickable
                                }
                                val dispatch: (Uri?) -> Unit = { chosenTree ->
                                    val inspectedContainerTracks = streamInspection?.containerAudioTracks.orEmpty()
                                    val inspectedHlsTracks = streamInspection?.hlsAudioTracks.orEmpty()
                                    val expectsMultiAudio = (streamInspection?.multiAudioDetected == true) ||
                                        inspectedContainerTracks.size > 1 ||
                                        inspectedHlsTracks.size > 1 ||
                                        targetStream?.quality?.contains("multi", ignoreCase = true) == true ||
                                        targetStream?.downloadFileName?.contains("multi", ignoreCase = true) == true
                                    val effectiveDub = when {
                                        !selectedDub.isNullOrBlank() -> selectedDub
                                        inspectedHlsTracks.size > 1 -> DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                                        inspectedHlsTracks.isNotEmpty() ->
                                            DownloadAudioInspector.selectDefaultSingleHlsTrack(
                                                inspectedHlsTracks,
                                                initialDubId ?: savedAudio ?: "Original"
                                            )?.id ?: DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                                        inspectedContainerTracks.size > 1 -> DownloadAudioInspector.encodeContainerMultiAudio(inspectedContainerTracks.size)
                                        else -> selectedDub
                                    }
                                    val effectiveAudioSaveLabel = DownloadAudioInspector.formatDownloadAudioDisplay(effectiveDub)
                                        .takeIf { it.isNotBlank() && it != "Original Audio" }
                                        ?: selectedDubLabel
                                    storage.saveDownloadSettings(effectiveAudioSaveLabel, selectedQuality, selectedServerId)
                                    val activePinnedCand = initialPinnedCandidate?.takeIf {
                                        it.sourceServerId.equals(selectedServerId, ignoreCase = true)
                                    }
                                    val activePinnedExtToken = activeExtToken?.takeIf {
                                        activeExtReq?.item?.serverId.equals(selectedServerId, ignoreCase = true)
                                    }
                                    onSelectionHint?.invoke(
                                        com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint(
                                            season = activeBatchSeason,
                                            episode = scanEpisode,
                                            streamUrl = resolvedDirectUrl,
                                            headers = resolvedDirectHeaders,
                                            format = targetStream?.format ?: streamInspection?.format,
                                            expectsMultiAudio = expectsMultiAudio,
                                            preferredHostTag = targetStream?.quality,
                                            pinnedCandidate = activePinnedCand,
                                            pinnedExtensionToken = activePinnedExtToken,
                                            pinnedEpisodeDataUrl = activeExtReq?.episodeDataUrl
                                        )
                                    )
                                    when {
                                        downloadAllSeasons && onStartAllSeasonsDownload != null -> {
                                            onStartAllSeasonsDownload(availableSeasons, selectedQuality, effectiveDub, selectedCaptionLangs, chosenTree)
                                        }
                                        episodesRange != null && onStartBatchDownload != null -> {
                                            onStartBatchDownload(activeBatchSeason, activeSeasonEpList, selectedQuality, effectiveDub, selectedCaptionLangs, chosenTree)
                                        }
                                        else -> {
                                            onStartDownload(selectedQuality, effectiveDub, selectedCaptionLangs, chosenTree)
                                        }
                                    }
                                }
                                if (com.nyyrox.aniverse.data.download.DownloadExporter.askEveryTime(context)) {
                                    pendingDispatch = dispatch
                                    folderPickerLauncher.launch(com.nyyrox.aniverse.data.download.DownloadExporter.lastTree(context))
                                } else {
                                    dispatch(null)
                                    onDismiss()
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Default.Download, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Text(
                            text = actionLabel,
                            color = Color.Black,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(50.dp)
                            .graphicsLayer { alpha = if (resolvedDirectUrl != null) 1f else 0.4f }
                            .clip(RoundedCornerShape(25.dp))
                            .background(MonoSurface)
                            .border(1.dp, MonoBorder, RoundedCornerShape(25.dp))
                            .clickable(enabled = resolvedDirectUrl != null) { triggerExternalHandoff() }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("1DM / Link", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MonoChip(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color.White else MonoSurface)
            .border(
                width = 1.dp,
                color = if (selected) Color.White else MonoBorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
